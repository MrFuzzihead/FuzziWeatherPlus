package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

/** Pure distance-to-sound delay helper for thunder (speed of sound ~343 m/s, 20 ticks per second). */
public final class LightningAudioDelay {

    public static final double SPEED_OF_SOUND_MPS = 343.0D;
    public static final int MAX_DELAY_TICKS = 240;

    private LightningAudioDelay() {}

    public static int delayTicks(double distanceMeters) {
        if (!Double.isFinite(distanceMeters) || distanceMeters <= 0.0D) return 0;
        double ticks = Math.ceil(distanceMeters / SPEED_OF_SOUND_MPS * 20.0D);
        if (!(ticks > 0.0D)) return 0;
        if (ticks >= MAX_DELAY_TICKS) return MAX_DELAY_TICKS;
        return (int) ticks;
    }

    public static double delaySeconds(double distanceMeters) {
        if (!Double.isFinite(distanceMeters) || distanceMeters <= 0.0D) return 0.0D;
        return Math.min(MAX_DELAY_TICKS / 20.0D, distanceMeters / SPEED_OF_SOUND_MPS);
    }
}
