package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Simplified parcel diagnostics over an {@link AtmosphericProfile}.
 *
 * <p>
 * The parcel follows a dry lapse rate below an estimated LCL and a fixed moist lapse rate above it. Buoyancy uses
 * virtual temperature so moisture contributes to density, and a small entrainment rate mixes environmental
 * temperature into the parcel as it rises. This is still a testable environmental index, not a full sounding model:
 * ice phase, condensate loading, pressure perturbation and momentum entrainment are not included.
 * </p>
 */
public final class ConvectiveDiagnostics {

    private static final double GRAVITY = 9.80665D;
    private static final double DRY_LAPSE_K_PER_METER = 0.0098D;
    private static final double MOIST_LAPSE_K_PER_METER = 0.0065D;
    private static final double VIRTUAL_TEMPERATURE_MOISTURE_COEFFICIENT = 0.608D;
    private static final double DEFAULT_ENTRAINMENT_FRACTION_PER_KM = 0.05D;

    public final double lclHeightMeters;
    public final double capeJPerKg;
    public final double cinJPerKg;
    public final double bulkShearMps;
    public final double bulkRichardsonNumber;
    public final double entrainmentFractionPerKm;

    private ConvectiveDiagnostics(double lclHeightMeters, double capeJPerKg, double cinJPerKg, double bulkShearMps,
        double bulkRichardsonNumber, double entrainmentFractionPerKm) {
        this.lclHeightMeters = lclHeightMeters;
        this.capeJPerKg = capeJPerKg;
        this.cinJPerKg = cinJPerKg;
        this.bulkShearMps = bulkShearMps;
        this.bulkRichardsonNumber = bulkRichardsonNumber;
        this.entrainmentFractionPerKm = entrainmentFractionPerKm;
    }

    public static ConvectiveDiagnostics analyze(AtmosphericProfile profile) {
        return analyze(profile, DEFAULT_ENTRAINMENT_FRACTION_PER_KM);
    }

    /**
     * @param entrainmentFractionPerKm fraction of the parcel/environment temperature difference mixed in per
     *                                 kilometre of ascent. Zero reproduces the older no-entrainment parcel.
     */
    public static ConvectiveDiagnostics analyze(AtmosphericProfile profile, double entrainmentFractionPerKm) {
        if (profile == null) throw new IllegalArgumentException("profile");
        if (entrainmentFractionPerKm < 0.0D || !Double.isFinite(entrainmentFractionPerKm)) {
            throw new IllegalArgumentException("entrainmentFractionPerKm must be finite and non-negative");
        }

        AtmosphericLevel surface = profile.surface();
        double surfaceHeight = surface.heightMeters;
        double lcl = surfaceHeight + Math.max(0.0D, 125.0D * (surface.temperatureCelsius - surface.dewPointCelsius));
        lcl = Math.min(lcl, profile.topHeightMeters());
        double parcelMixingRatioKg = mixingRatioKg(surface.dewPointCelsius, surface.pressureHpa);

        double cape = 0.0D;
        double cin = 0.0D;
        double parcelTemperature = surface.temperatureCelsius;
        double previousHeight = surfaceHeight;
        for (AtmosphericLevel level : profile.levels()) {
            if (level.heightMeters <= surfaceHeight) continue;
            double dz = level.heightMeters - previousHeight;
            if (dz <= 0.0D) continue;

            parcelTemperature -= (level.heightMeters <= lcl ? DRY_LAPSE_K_PER_METER : MOIST_LAPSE_K_PER_METER) * dz;
            double entrainment = Math.min(1.0D, entrainmentFractionPerKm * dz / 1000.0D);
            parcelTemperature += entrainment * (level.temperatureCelsius - parcelTemperature);

            double parcelMixingRatio = level.heightMeters <= lcl ? parcelMixingRatioKg
                : mixingRatioKg(parcelTemperature, level.pressureHpa);
            double environmentMixingRatio = mixingRatioKg(level.dewPointCelsius, level.pressureHpa);
            double environmentKelvin = virtualTemperatureKelvin(level.temperatureCelsius, environmentMixingRatio);
            double parcelKelvin = virtualTemperatureKelvin(parcelTemperature, parcelMixingRatio);
            if (environmentKelvin <= 0.0D) {
                previousHeight = level.heightMeters;
                continue;
            }

            double buoyancy = GRAVITY * (parcelKelvin - environmentKelvin) / environmentKelvin;
            if (level.heightMeters <= lcl) {
                if (buoyancy < 0.0D) cin += buoyancy * dz;
            } else if (buoyancy > 0.0D) {
                cape += buoyancy * dz;
            }
            previousHeight = level.heightMeters;
        }

        double shear = profile.bulkShearMps(0.0D, 6000.0D);
        double brn = shear <= 1.0E-9D ? 0.0D : cape / (0.5D * shear * shear);
        return new ConvectiveDiagnostics(lcl, cape, cin, shear, brn, entrainmentFractionPerKm);
    }

    private static double virtualTemperatureKelvin(double temperatureCelsius, double mixingRatioKgPerKg) {
        return (temperatureCelsius + 273.15D) * (1.0D + VIRTUAL_TEMPERATURE_MOISTURE_COEFFICIENT * mixingRatioKgPerKg);
    }

    private static double mixingRatioKg(double temperatureCelsius, double pressureHpa) {
        return Math.max(0.0D, Humidity.mixingRatioGPerKg(temperatureCelsius, 1.0D, pressureHpa) / 1000.0D);
    }
}
