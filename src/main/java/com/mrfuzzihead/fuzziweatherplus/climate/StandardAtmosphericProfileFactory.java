package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a simple four-level sounding from a composed surface sample.
 *
 * <p>
 * This is a diagnostic profile, not a forecast model. Temperature follows a constant lapse rate, dew point falls
 * more slowly, pressure uses an exponential scale height, and wind is blended between the surface sample and an
 * optional upper-level source. The goal is to give the convective diagnostics a stable, testable vertical structure
 * that still comes from the same point sample as the rest of the atmosphere core.
 * </p>
 */
public final class StandardAtmosphericProfileFactory implements AtmosphericProfileFactory {

    private static final double[] DEFAULT_LEVEL_HEIGHTS = { 0.0D, 1000.0D, 3000.0D, 6000.0D };
    private static final double DEFAULT_TEMPERATURE_LAPSE_K_PER_METER = 0.0080D;
    private static final double DEFAULT_DEW_POINT_LAPSE_K_PER_METER = 0.0020D;
    private static final double DEFAULT_PRESSURE_SCALE_HEIGHT_METERS = 8000.0D;

    private final WindSource upperWind;
    private final double[] levelHeights;
    private final double temperatureLapseKPerMeter;
    private final double dewPointLapseKPerMeter;
    private final double pressureScaleHeightMeters;

    public StandardAtmosphericProfileFactory() {
        this(null);
    }

    public StandardAtmosphericProfileFactory(WindSource upperWind) {
        this(
            upperWind,
            DEFAULT_LEVEL_HEIGHTS,
            DEFAULT_TEMPERATURE_LAPSE_K_PER_METER,
            DEFAULT_DEW_POINT_LAPSE_K_PER_METER,
            DEFAULT_PRESSURE_SCALE_HEIGHT_METERS);
    }

    public StandardAtmosphericProfileFactory(WindSource upperWind, double[] levelHeights,
        double temperatureLapseKPerMeter, double dewPointLapseKPerMeter, double pressureScaleHeightMeters) {
        if (levelHeights == null || levelHeights.length < 2) {
            throw new IllegalArgumentException("levelHeights needs at least two levels");
        }
        if (!(temperatureLapseKPerMeter > 0.0D) || !Double.isFinite(temperatureLapseKPerMeter)) {
            throw new IllegalArgumentException("temperatureLapseKPerMeter must be finite and positive");
        }
        if (dewPointLapseKPerMeter < 0.0D || !Double.isFinite(dewPointLapseKPerMeter)) {
            throw new IllegalArgumentException("dewPointLapseKPerMeter must be finite and non-negative");
        }
        if (!(pressureScaleHeightMeters > 0.0D) || !Double.isFinite(pressureScaleHeightMeters)) {
            throw new IllegalArgumentException("pressureScaleHeightMeters must be finite and positive");
        }
        this.upperWind = upperWind;
        this.levelHeights = levelHeights.clone();
        this.temperatureLapseKPerMeter = temperatureLapseKPerMeter;
        this.dewPointLapseKPerMeter = dewPointLapseKPerMeter;
        this.pressureScaleHeightMeters = pressureScaleHeightMeters;
    }

    @Override
    public AtmosphericProfile profileAt(ClimateSample surface, double x, double z, double timeSeconds) {
        if (surface == null) throw new IllegalArgumentException("surface");
        List<AtmosphericLevel> levels = new ArrayList<AtmosphericLevel>(levelHeights.length);
        double topHeight = levelHeights[levelHeights.length - 1];
        for (double relativeHeight : levelHeights) {
            if (relativeHeight < 0.0D || !Double.isFinite(relativeHeight)) {
                throw new IllegalArgumentException("level heights must be finite and non-negative");
            }
            double height = surface.elevationMeters + relativeHeight;
            double temperature = surface.temperatureCelsius - temperatureLapseKPerMeter * relativeHeight;
            double dewPoint = Math.min(temperature, surface.dewPointCelsius - dewPointLapseKPerMeter * relativeHeight);
            double pressure = surface.pressureHpa * Math.exp(-relativeHeight / pressureScaleHeightMeters);
            double blend = topHeight <= 0.0D ? 0.0D : Math.min(1.0D, relativeHeight / topHeight);
            double upperX = upperWind == null ? surface.windXMps : upperWind.windXMps(x, z, timeSeconds);
            double upperZ = upperWind == null ? surface.windZMps : upperWind.windZMps(x, z, timeSeconds);
            double windX = lerp(surface.windXMps, upperX, blend);
            double windZ = lerp(surface.windZMps, upperZ, blend);
            levels.add(new AtmosphericLevel(height, temperature, dewPoint, pressure, windX, windZ));
        }
        return new AtmosphericProfile(levels);
    }

    public WindSource upperWind() {
        return upperWind;
    }

    private static double lerp(double from, double to, double alpha) {
        return from + (to - from) * alpha;
    }
}
