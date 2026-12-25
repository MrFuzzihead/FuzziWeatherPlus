package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Additive collection of moving pressure systems. */
public final class PressureField implements PressureSource {

    // Immutable snapshot published on every structural mutation; see FrontField for the rationale.
    private volatile List<PressureSystem> systems = Collections.emptyList();

    public synchronized void add(PressureSystem system) {
        if (system == null) return;
        ArrayList<PressureSystem> copy = new ArrayList<PressureSystem>(systems);
        copy.add(system);
        systems = Collections.unmodifiableList(copy);
    }

    public synchronized void clear() {
        systems = Collections.emptyList();
    }

    public List<PressureSystem> systems() {
        return systems;
    }

    public void advance(double seconds) {
        for (PressureSystem system : systems) system.advance(seconds);
    }

    public void advance(double seconds, WindSource wind, double steering, double maxSpeedMps, double timeSeconds) {
        if (steering <= 0.0D) {
            advance(seconds);
            return;
        }
        for (PressureSystem system : systems) {
            system.advance(seconds, wind, steering, maxSpeedMps, timeSeconds);
        }
    }

    @Override
    public double pressureOffsetHpa(double x, double z, double timeSeconds) {
        double offset = 0.0D;
        for (PressureSystem system : systems) offset += system.pressureOffsetHpa(x, z);
        return offset;
    }
}
