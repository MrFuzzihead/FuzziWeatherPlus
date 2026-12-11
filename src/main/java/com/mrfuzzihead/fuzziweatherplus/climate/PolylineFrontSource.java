package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A finite-segment front chain; use {@link #arc} for a circular arc approximation. */
public final class PolylineFrontSource implements FrontSource {

    private final List<Front> segments;

    public PolylineFrontSource(List<Front> segments) {
        if (segments == null) throw new IllegalArgumentException("segments");
        this.segments = Collections.unmodifiableList(new ArrayList<Front>(segments));
    }

    /**
     * Builds a simple arc from start to end angle. The segments are chords; more segments make a smoother curve.
     */
    public static PolylineFrontSource arc(double centerX, double centerZ, double radiusMeters, double startRadians,
        double endRadians, int segmentCount, double widthMeters, double warmTemperatureOffsetCelsius,
        double coldTemperatureOffsetCelsius, double coldHumidityOffset, double coldPressureOffsetHpa, double strength,
        FrontKind kind) {
        if (radiusMeters <= 0.0D) throw new IllegalArgumentException("radiusMeters must be positive");
        if (segmentCount < 1) throw new IllegalArgumentException("segmentCount must be positive");
        List<Front> segments = new ArrayList<Front>(segmentCount);
        double[] xs = new double[segmentCount + 1];
        double[] zs = new double[segmentCount + 1];
        for (int i = 0; i <= segmentCount; i++) {
            double angle = startRadians + (endRadians - startRadians) * i / segmentCount;
            xs[i] = centerX + Math.cos(angle) * radiusMeters;
            zs[i] = centerZ + Math.sin(angle) * radiusMeters;
        }
        for (int i = 0; i < segmentCount; i++) {
            double dx = xs[i + 1] - xs[i];
            double dz = zs[i + 1] - zs[i];
            double length = Math.sqrt(dx * dx + dz * dz);
            if (length <= 1.0E-9D) continue;
            segments.add(
                new Front(
                    (xs[i] + xs[i + 1]) * 0.5D,
                    (zs[i] + zs[i + 1]) * 0.5D,
                    dx,
                    dz,
                    widthMeters,
                    warmTemperatureOffsetCelsius,
                    coldTemperatureOffsetCelsius,
                    coldHumidityOffset,
                    coldPressureOffsetHpa,
                    0.0D,
                    0.0D,
                    strength,
                    0.0D,
                    Double.POSITIVE_INFINITY,
                    kind,
                    length * 0.5D));
        }
        return new PolylineFrontSource(segments);
    }

    @Override
    public FrontSample sample(double x, double z, double timeSeconds) {
        double temperature = 0.0D;
        double humidity = 0.0D;
        double pressure = 0.0D;
        double lift = 0.0D;
        for (Front segment : segments) {
            FrontSample sample = segment.sample(x, z);
            temperature += sample.temperatureOffsetCelsius;
            humidity += sample.humidityOffset;
            pressure += sample.pressureOffsetHpa;
            lift += sample.lift01;
        }
        return new FrontSample(temperature, humidity, pressure, lift);
    }

    public List<Front> segments() {
        return segments;
    }
}
