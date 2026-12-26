package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;

/**
 * Background forcing seam supplied by {@code AtmosphericRuntime} to the bounded atmosphere grid. The grid uses the
 * background to initialize columns and to compute slow boundary-layer relaxation targets; inside the grid the grid
 * state itself is authoritative.
 */
public interface GridBackground {

    ClimateSample surfaceSample(double x, double z, double timeSeconds);

    AtmosphericProfile profileAt(double x, double z, double timeSeconds);

    /** Target pressure perturbation in hPa (analytic background pressure anomaly relative to a standard atmosphere). */
    double pressurePerturbTargetHpa(double x, double z, double timeSeconds);

    /** Normalized upper-level jet-streak proxy, 0..1, used for jet-streak ascent/lift coupling. */
    double jetStreak01(double x, double z, double timeSeconds);

    /** Terrain/land-cover properties supplied by the background adapter; defaults to the sample elevation as land. */
    default GridSurfaceProperties surfacePropertiesAt(double x, double z, double timeSeconds) {
        ClimateSample sample = surfaceSample(x, z, timeSeconds);
        return GridSurfaceProperties.simple(sample == null ? 64.0D : sample.elevationMeters);
    }

    /** Annual season fraction 0..1 for solar declination; 0 (northern spring) by default. */
    default double yearFraction(double timeSeconds) {
        return 0.0D;
    }

    GridBackground NONE = new GridBackground() {

        @Override
        public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
            return new ClimateSample(15.0D, 0.5D, 0.5D, 64.0D);
        }

        @Override
        public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
            return new com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory()
                .profileAt(surfaceSample(x, z, timeSeconds), x, z, timeSeconds);
        }

        @Override
        public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
            return 0.0D;
        }

        @Override
        public double jetStreak01(double x, double z, double timeSeconds) {
            return 0.0D;
        }
    };
}
