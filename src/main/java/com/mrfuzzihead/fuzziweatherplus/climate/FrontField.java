package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Small pure list of fronts; anomalies combine additively. */
public final class FrontField implements FrontSource {

    private final List<Front> fronts = new ArrayList<Front>();

    public void add(Front front) {
        if (front != null) fronts.add(front);
    }

    public void clear() {
        fronts.clear();
    }

    public List<Front> fronts() {
        return Collections.unmodifiableList(fronts);
    }

    public void advance(double seconds) {
        for (Front front : fronts) front.advance(seconds);
        removeDead();
    }

    public void advance(double seconds, WindSource wind, double windScale) {
        for (Front front : fronts) front.advance(seconds, wind, windScale);
        removeDead();
    }

    private void removeDead() {
        for (int i = fronts.size() - 1; i >= 0; i--) {
            if (!fronts.get(i)
                .isAlive()) fronts.remove(i);
        }
    }

    @Override
    public FrontSample sample(double x, double z, double timeSeconds) {
        if (fronts.isEmpty()) return FrontSample.NONE;
        double temperature = 0.0D;
        double humidity = 0.0D;
        double pressure = 0.0D;
        for (Front front : fronts) {
            FrontSample sample = front.sample(x, z);
            temperature += sample.temperatureOffsetCelsius;
            humidity += sample.humidityOffset;
            pressure += sample.pressureOffsetHpa;
        }
        return new FrontSample(temperature, humidity, pressure);
    }
}
