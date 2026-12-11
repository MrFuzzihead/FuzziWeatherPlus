package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A list of active storms plus smooth point sampling.
 *
 * <p>
 * A storm's influence is 1 inside its core, then a smoothstep fade to 0 at the outer radius. Multiple storms
 * combine by maximum precipitation intensity and an influence-weighted steering vector, never by summing
 * precipitation. The steering vector is not a complete wind field.
 * </p>
 */
public final class WeatherField {

    public static final double PRECIPITATION_THRESHOLD = 0.05D;

    private final List<Storm> storms = new ArrayList<Storm>();
    private final List<Storm> stormView = Collections.unmodifiableList(storms);
    private final double coreFraction;

    WeatherField(double coreFraction) {
        this.coreFraction = coreFraction;
    }

    void add(Storm storm) {
        storms.add(storm);
    }

    void remove(Storm storm) {
        storms.remove(storm);
    }

    void clear() {
        storms.clear();
    }

    public List<Storm> storms() {
        return stormView;
    }

    public int size() {
        return storms.size();
    }

    public boolean isEmpty() {
        return storms.isEmpty();
    }

    /** Samples the field at a ground position. */
    public FieldSample sample(double x, double z) {
        double maxIntensity = 0.0D;
        long dominantId = -1L;
        StormMode dominantMode = null;
        PrecipitationType dominantType = null;
        double weightedWindX = 0.0D;
        double weightedWindZ = 0.0D;
        double windWeight = 0.0D;

        for (Storm storm : storms) {
            if (!storm.active()) continue;
            double influence = influenceOf(storm, x, z);
            if (influence <= 0.0D) continue;

            if (influence > maxIntensity) {
                maxIntensity = influence;
                dominantId = storm.id();
                dominantMode = storm.mode();
                dominantType = storm.precipitationType();
            }
            weightedWindX += storm.windXMps() * influence;
            weightedWindZ += storm.windZMps() * influence;
            windWeight += influence;
        }

        if (windWeight <= 0.0D) return FieldSample.EMPTY;
        return new FieldSample(
            maxIntensity,
            maxIntensity,
            weightedWindX / windWeight,
            weightedWindZ / windWeight,
            dominantId,
            dominantMode,
            dominantType);
    }

    /** Allocation-free scalar sampling for the per-player/server projection hot path. */
    public double intensityAt(double x, double z) {
        double maxIntensity = 0.0D;
        for (Storm storm : storms) {
            double influence = influenceOf(storm, x, z);
            if (influence > maxIntensity) maxIntensity = influence;
        }
        return maxIntensity;
    }

    /** The smooth influence of one storm at a point, before combination with the rest of the field. */
    public double influenceOf(Storm storm, double x, double z) {
        if (!storm.active()) return 0.0D;
        double radius = storm.radiusMeters();
        if (radius <= 0.0D) return 0.0D;

        double dx = x - storm.x();
        double dz = z - storm.z();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance >= radius) return 0.0D;

        double coreRadius = radius * coreFraction;
        if (distance <= coreRadius) return storm.intensity();

        double t = (radius - distance) / Math.max(1.0E-6D, radius - coreRadius);
        double smooth = t * t * (3.0D - 2.0D * t);
        return storm.intensity() * smooth;
    }
}
