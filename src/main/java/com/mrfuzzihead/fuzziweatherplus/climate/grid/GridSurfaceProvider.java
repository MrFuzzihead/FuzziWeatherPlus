package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;

/**
 * Pure adapter seam that supplies terrain elevation and land-cover properties to the grid. A Minecraft adapter can
 * map world height/biome/water data into {@link GridSurfaceProperties}; the headless weather app supplies deterministic
 * terrain/coast/snow profiles. No gameplay/block mutation belongs here.
 */
public interface GridSurfaceProvider {

    GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds, ClimateSample backgroundSample);

    GridSurfaceProvider SIMPLE = new GridSurfaceProvider() {

        @Override
        public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
            ClimateSample backgroundSample) {
            double elevation = backgroundSample == null ? 64.0D : backgroundSample.elevationMeters;
            return GridSurfaceProperties.simple(elevation);
        }
    };
}
