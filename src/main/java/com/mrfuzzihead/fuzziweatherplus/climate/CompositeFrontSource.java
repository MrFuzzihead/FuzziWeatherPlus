package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Combines independent front sources additively, matching {@link FrontField}'s sampling rule. */
public final class CompositeFrontSource implements FrontSource {

    private final List<FrontSource> sources;

    public CompositeFrontSource(FrontSource... sources) {
        if (sources == null) throw new IllegalArgumentException("sources");
        List<FrontSource> copy = new ArrayList<FrontSource>();
        for (FrontSource source : sources) {
            if (source != null) copy.add(source);
        }
        this.sources = Collections.unmodifiableList(copy);
    }

    @Override
    public FrontSample sample(double x, double z, double timeSeconds) {
        if (sources.isEmpty()) return FrontSample.NONE;
        double temperature = 0.0D;
        double humidity = 0.0D;
        double pressure = 0.0D;
        double lift = 0.0D;
        double windX = 0.0D;
        double windZ = 0.0D;
        for (FrontSource source : sources) {
            FrontSample sample = source.sample(x, z, timeSeconds);
            temperature += sample.temperatureOffsetCelsius;
            humidity += sample.humidityOffset;
            pressure += sample.pressureOffsetHpa;
            lift += sample.lift01;
            windX += sample.windXMps;
            windZ += sample.windZMps;
        }
        return new FrontSample(temperature, humidity, pressure, lift, windX, windZ);
    }

    public List<FrontSource> sources() {
        return sources;
    }
}
