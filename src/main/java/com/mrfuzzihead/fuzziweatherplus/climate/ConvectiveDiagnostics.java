package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Simplified parcel diagnostics over an {@link AtmosphericProfile}.
 *
 * <p>
 * This is intended as a testable environmental index, not a full sounding model. The parcel follows a dry lapse rate
 * below an estimated LCL and a fixed moist lapse rate above it; virtual-temperature and entrainment effects are not
 * modelled yet. Thresholds and outputs must therefore be treated as prototypes.
 * </p>
 */
public final class ConvectiveDiagnostics {

    private static final double GRAVITY = 9.80665D;
    private static final double DRY_LAPSE_K_PER_METER = 0.0098D;
    private static final double MOIST_LAPSE_K_PER_METER = 0.0065D;

    public final double lclHeightMeters;
    public final double capeJPerKg;
    public final double cinJPerKg;
    public final double bulkShearMps;
    public final double bulkRichardsonNumber;

    private ConvectiveDiagnostics(double lclHeightMeters, double capeJPerKg, double cinJPerKg, double bulkShearMps,
        double bulkRichardsonNumber) {
        this.lclHeightMeters = lclHeightMeters;
        this.capeJPerKg = capeJPerKg;
        this.cinJPerKg = cinJPerKg;
        this.bulkShearMps = bulkShearMps;
        this.bulkRichardsonNumber = bulkRichardsonNumber;
    }

    public static ConvectiveDiagnostics analyze(AtmosphericProfile profile) {
        AtmosphericLevel surface = profile.surface();
        double surfaceHeight = surface.heightMeters;
        double lcl = surfaceHeight + Math.max(0.0D, 125.0D * (surface.temperatureCelsius - surface.dewPointCelsius));
        lcl = Math.min(lcl, profile.topHeightMeters());

        double cape = 0.0D;
        double cin = 0.0D;
        AtmosphericLevel previous = profile.atHeight(surfaceHeight);
        for (AtmosphericLevel level : profile.levels()) {
            if (level.heightMeters <= surfaceHeight) continue;
            double parcel = parcelTemperature(surface, level.heightMeters, lcl);
            double environmentKelvin = level.temperatureCelsius + 273.15D;
            double parcelKelvin = parcel + 273.15D;
            if (environmentKelvin <= 0.0D) continue;
            double buoyancy = GRAVITY * (parcelKelvin - environmentKelvin) / environmentKelvin;
            double dz = level.heightMeters - previous.heightMeters;
            if (level.heightMeters <= lcl) {
                if (buoyancy < 0.0D) cin += buoyancy * dz;
            } else if (buoyancy > 0.0D) {
                cape += buoyancy * dz;
            }
            previous = level;
        }

        double shear = profile.bulkShearMps(0.0D, 6000.0D);
        double brn = shear <= 1.0E-9D ? 0.0D : cape / (0.5D * shear * shear);
        return new ConvectiveDiagnostics(lcl, cape, cin, shear, brn);
    }

    private static double parcelTemperature(AtmosphericLevel surface, double heightMeters, double lcl) {
        if (heightMeters <= lcl) {
            return surface.temperatureCelsius - DRY_LAPSE_K_PER_METER * (heightMeters - surface.heightMeters);
        }
        double atLcl = surface.temperatureCelsius - DRY_LAPSE_K_PER_METER * (lcl - surface.heightMeters);
        return atLcl - MOIST_LAPSE_K_PER_METER * (heightMeters - lcl);
    }
}
