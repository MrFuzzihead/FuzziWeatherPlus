package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import java.util.Locale;

/**
 * Immutable terrain/land-cover sample supplied by the pure background seam or a future Minecraft/weather-app
 * adapter. Elevation is in meters/blocks; vegetation is normalized 0..1.
 */
public final class GridSurfaceProperties {

    public final double elevationMeters;
    public final SurfaceType surfaceType;
    public final double vegetation01;

    public GridSurfaceProperties(double elevationMeters, SurfaceType surfaceType, double vegetation01) {
        this.elevationMeters = finiteOrDefault(elevationMeters, 64.0D);
        this.surfaceType = surfaceType == null ? SurfaceType.LAND : surfaceType;
        this.vegetation01 = clamp01(vegetation01);
    }

    public static GridSurfaceProperties simple(double elevationMeters) {
        return new GridSurfaceProperties(elevationMeters, SurfaceType.LAND, 0.0D);
    }

    public GridSurfaceProperties withElevation(double value) {
        return new GridSurfaceProperties(value, surfaceType, vegetation01);
    }

    public GridSurfaceProperties withType(SurfaceType value) {
        return new GridSurfaceProperties(elevationMeters, value, vegetation01);
    }

    public GridSurfaceProperties withVegetation(double value) {
        return new GridSurfaceProperties(elevationMeters, surfaceType, value);
    }

    public String surfaceTypeName() {
        return surfaceType.name()
            .toLowerCase(Locale.ROOT);
    }

    private static double finiteOrDefault(double value, double fallback) {
        return Double.isNaN(value) || Double.isInfinite(value) ? fallback : value;
    }

    private static double clamp01(double value) {
        if (!(value > 0.0D)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
