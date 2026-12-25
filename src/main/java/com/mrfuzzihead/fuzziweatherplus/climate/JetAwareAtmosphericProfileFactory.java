package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds the same thermodynamic sounding as {@link StandardAtmosphericProfileFactory} but couples wind to the
 * configured jet vertical profile. With {@code verticalCoupling == 0} every level uses the legacy linear blend;
 * with coupling enabled the sounding adds 9 km and 12 km levels so a jet core near 6-12 km can shape directional
 * shear, bulk shear and storm-relative helicity through the existing kinematics.
 *
 * <p>
 * Temperature, dew point and pressure still follow the simple constant-lapse diagnostic used by the M2 profile.
 * The jet changes wind only; CAPE remains thermodynamic and is reported honestly from that same profile.
 * </p>
 */
public final class JetAwareAtmosphericProfileFactory implements AtmosphericProfileFactory {

    private static final double[] LEGACY_LEVELS = { 0.0D, 1000.0D, 3000.0D, 6000.0D };
    private static final double[] ENHANCED_LEVELS = { 0.0D, 1000.0D, 3000.0D, 6000.0D, 9000.0D, 12000.0D };
    private static final double TEMPERATURE_LAPSE_K_PER_METER = 0.0080D;
    private static final double DEW_POINT_LAPSE_K_PER_METER = 0.0020D;
    private static final double PRESSURE_SCALE_HEIGHT_METERS = 8000.0D;

    private final SynopticJetWindSource jet;
    private final JetStreamConfig config;
    private final StandardAtmosphericProfileFactory legacyFactory;

    public JetAwareAtmosphericProfileFactory(SynopticJetWindSource jet, JetStreamConfig config) {
        if (jet == null) throw new IllegalArgumentException("jet");
        if (config == null) throw new IllegalArgumentException("config");
        this.jet = jet;
        this.config = config;
        this.legacyFactory = new StandardAtmosphericProfileFactory(jet);
    }

    @Override
    public AtmosphericProfile profileAt(ClimateSample surface, double x, double z, double timeSeconds) {
        if (surface == null) throw new IllegalArgumentException("surface");
        if (config.verticalCoupling <= 0.0D) return legacyFactory.profileAt(surface, x, z, timeSeconds);

        double[] heights = ENHANCED_LEVELS;
        List<AtmosphericLevel> levels = new ArrayList<AtmosphericLevel>(heights.length);
        // Sample the raw upper-level jet once and apply the vertical core weight exactly once in the blend below.
        JetStreamSample rawJet = jet.sample(x, z, timeSeconds);
        double upperX = rawJet.windXMps;
        double upperZ = rawJet.windZMps;
        if (!Double.isFinite(upperX)) upperX = surface.windXMps;
        if (!Double.isFinite(upperZ)) upperZ = surface.windZMps;
        for (double relativeHeight : heights) {
            double height = surface.elevationMeters + relativeHeight;
            double temperature = surface.temperatureCelsius - TEMPERATURE_LAPSE_K_PER_METER * relativeHeight;
            double dewPoint = Math
                .min(temperature, surface.dewPointCelsius - DEW_POINT_LAPSE_K_PER_METER * relativeHeight);
            double pressure = surface.pressureHpa * Math.exp(-relativeHeight / PRESSURE_SCALE_HEIGHT_METERS);
            double blend = jet.verticalWeight(relativeHeight);
            double windX = surface.windXMps + (upperX - surface.windXMps) * blend;
            double windZ = surface.windZMps + (upperZ - surface.windZMps) * blend;
            double speed = Math.hypot(windX, windZ);
            if (speed > config.maxSpeedMps && speed > 1.0E-12D) {
                double scale = config.maxSpeedMps / speed;
                windX *= scale;
                windZ *= scale;
            }
            levels.add(new AtmosphericLevel(height, temperature, dewPoint, pressure, windX, windZ));
        }
        return new AtmosphericProfile(levels);
    }

    public double[] levelHeights() {
        return config.verticalCoupling <= 0.0D ? LEGACY_LEVELS.clone() : ENHANCED_LEVELS.clone();
    }
}
