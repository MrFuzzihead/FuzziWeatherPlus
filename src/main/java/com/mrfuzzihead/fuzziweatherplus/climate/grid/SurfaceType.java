package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Land-cover classification proxied by the M6.2d grid. These are bounded surface-property categories, not Minecraft
 * blocks or crop/soil gameplay.
 */
public enum SurfaceType {

    LAND(0.20D, 0.35D, 0.0D, 0.50D),
    WATER(0.06D, 1.00D, 0.0D, 1.00D),
    ICE(0.55D, 0.10D, 0.20D, 0.15D),
    VEGETATION(0.16D, 0.85D, 0.0D, 0.65D);

    public final double baseAlbedo;
    public final double moistureAvailability;
    public final double baseSnowMeters;
    public final double baseMoisture01;

    SurfaceType(double baseAlbedo, double moistureAvailability, double baseSnowMeters, double baseMoisture01) {
        this.baseAlbedo = baseAlbedo;
        this.moistureAvailability = moistureAvailability;
        this.baseSnowMeters = baseSnowMeters;
        this.baseMoisture01 = baseMoisture01;
    }

    public static SurfaceType fromName(String name) {
        if (name == null) return LAND;
        String normalized = name.trim()
            .toUpperCase(java.util.Locale.ROOT);
        for (SurfaceType type : values()) {
            if (type.name()
                .equals(normalized)) return type;
        }
        return LAND;
    }
}
