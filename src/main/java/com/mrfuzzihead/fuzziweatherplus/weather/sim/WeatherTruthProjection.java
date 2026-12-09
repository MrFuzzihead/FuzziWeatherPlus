package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.List;

/**
 * Pure projection from the local field to the global vanilla rain flag.
 *
 * <p>
 * Prototype 2 only projects rain. Thunder is represented in the result but stays false until the storm model
 * carries an explicit lightning/thunder state. The projection is deliberately separate from the field so the
 * adapter can choose {@link TruthMode} without changing sampling.
 * </p>
 */
public final class WeatherTruthProjection {

    public static final double DEFAULT_RAIN_THRESHOLD = 0.05D;

    private WeatherTruthProjection() {}

    public static TruthSnapshot project(WeatherField field, List<WeatherObserver> observers, TruthMode mode) {
        return project(field, observers, mode, DEFAULT_RAIN_THRESHOLD);
    }

    public static TruthSnapshot project(WeatherField field, List<WeatherObserver> observers, TruthMode mode,
        double rainThreshold) {
        if (field == null) throw new IllegalArgumentException("field");
        if (mode == null) throw new IllegalArgumentException("mode");
        if (observers == null) throw new IllegalArgumentException("observers");

        if (mode == TruthMode.ANY_ACTIVE_SYSTEM) {
            double max = 0.0D;
            long id = -1L;
            for (Storm storm : field.storms()) {
                if (!storm.active()) continue;
                if (storm.intensity() > max) {
                    max = storm.intensity();
                    id = storm.id();
                }
            }
            return new TruthSnapshot(max >= rainThreshold, false, max, 0.0D, id);
        }

        double max = 0.0D;
        long id = -1L;
        for (WeatherObserver observer : observers) {
            FieldSample sample = field.sample(observer.x, observer.z);
            if (sample.intensity > max) {
                max = sample.intensity;
                id = sample.dominantStormId;
            }
        }
        return new TruthSnapshot(max >= rainThreshold, false, max, 0.0D, id);
    }
}
