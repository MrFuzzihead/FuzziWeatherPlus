package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Additive collection of moving pressure systems. */
public final class PressureField implements PressureSource {

    private final List<PressureSystem> systems = new ArrayList<PressureSystem>();

    public void add(PressureSystem system) {
        if (system != null) systems.add(system);
    }

    public void clear() {
        systems.clear();
    }

    public List<PressureSystem> systems() {
        return Collections.unmodifiableList(systems);
    }

    public void advance(double seconds) {
        for (PressureSystem system : systems) system.advance(seconds);
    }

    @Override
    public double pressureOffsetHpa(double x, double z, double timeSeconds) {
        double offset = 0.0D;
        for (PressureSystem system : systems) offset += system.pressureOffsetHpa(x, z);
        return offset;
    }
}
