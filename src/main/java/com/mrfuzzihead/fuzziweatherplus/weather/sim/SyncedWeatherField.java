package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Client-side sample field built from synced storm shapes. It mirrors the server's smooth core/fade math so a
 * client sees roughly the same local precipitation without receiving the full simulation state.
 */
public final class SyncedWeatherField {

    public static final double PRECIPITATION_THRESHOLD = 0.05D;

    private List<SyncedStorm> storms = Collections.emptyList();
    private double coreFraction = 0.55D;

    public void update(List<SyncedStorm> syncedStorms, double coreFraction) {
        this.storms = Collections.unmodifiableList(new ArrayList<SyncedStorm>(syncedStorms));
        this.coreFraction = clamp(coreFraction, 0.05D, 0.95D);
    }

    public void clear() {
        storms = Collections.emptyList();
    }

    public List<SyncedStorm> storms() {
        return storms;
    }

    public boolean isEmpty() {
        return storms.isEmpty();
    }

    public double intensityAt(double x, double z) {
        double max = 0.0D;
        for (SyncedStorm storm : storms) {
            double distance = storm.distanceTo(x, z);
            if (distance >= storm.radius || storm.radius <= 0.0D) continue;

            double coreRadius = storm.radius * coreFraction;
            double influence;
            if (distance <= coreRadius) {
                influence = storm.intensity;
            } else {
                double t = (storm.radius - distance) / Math.max(1.0E-6D, storm.radius - coreRadius);
                influence = storm.intensity * t * t * (3.0D - 2.0D * t);
            }
            if (influence > max) max = influence;
        }
        return max;
    }

    public double hailAt(double x, double z) {
        double max = 0.0D;
        for (SyncedStorm storm : storms) {
            double influence = influenceAt(storm, x, z);
            if (influence > 0.0D) max = Math.max(max, influence * storm.hail);
        }
        return max;
    }

    public PrecipitationType typeAt(double x, double z) {
        double max = 0.0D;
        PrecipitationType type = PrecipitationType.RAIN;
        for (SyncedStorm storm : storms) {
            double influence = influenceAt(storm, x, z);
            if (influence > max) {
                max = influence;
                type = storm.precipitationType;
            }
        }
        return type;
    }

    public boolean isActive() {
        return !storms.isEmpty();
    }

    private double influenceAt(SyncedStorm storm, double x, double z) {
        double distance = storm.distanceTo(x, z);
        if (distance >= storm.radius || storm.radius <= 0.0D) return 0.0D;
        double coreRadius = storm.radius * coreFraction;
        if (distance <= coreRadius) return storm.intensity;
        double t = (storm.radius - distance) / Math.max(1.0E-6D, storm.radius - coreRadius);
        return storm.intensity * t * t * (3.0D - 2.0D * t);
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
