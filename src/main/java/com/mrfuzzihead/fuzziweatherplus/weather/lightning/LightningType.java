package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

/** Deterministic lightning discharge classes. */
public enum LightningType {

    /** Discharge between charge centers inside one cloud. */
    INTRA_CLOUD,
    /** Discharge between two cloud regions or neighboring storm clouds. */
    CLOUD_TO_CLOUD,
    /** Discharge from a thundercloud to the ground. */
    CLOUD_TO_GROUND;

    public boolean isCloudToGround() {
        return this == CLOUD_TO_GROUND;
    }

    public boolean isCloudFlash() {
        return this != CLOUD_TO_GROUND;
    }

    public String label() {
        switch (this) {
            case INTRA_CLOUD:
                return "IC";
            case CLOUD_TO_CLOUD:
                return "CC";
            case CLOUD_TO_GROUND:
            default:
                return "CG";
        }
    }

    public static LightningType fromOrdinal(int ordinal) {
        LightningType[] values = values();
        if (ordinal < 0 || ordinal >= values.length) {
            throw new IllegalArgumentException("invalid lightning type ordinal: " + ordinal);
        }
        return values[ordinal];
    }
}
