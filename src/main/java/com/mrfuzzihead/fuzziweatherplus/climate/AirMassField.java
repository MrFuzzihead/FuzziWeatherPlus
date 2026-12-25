package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Small pure collection of moving air masses. The strongest influence wins at a point. */
public final class AirMassField implements AirMassSource {

    // Immutable snapshot published on every structural mutation; see FrontField for the rationale.
    private volatile List<AirMass> masses = Collections.emptyList();

    public synchronized void add(AirMass mass) {
        if (mass == null) return;
        ArrayList<AirMass> copy = new ArrayList<AirMass>(masses);
        copy.add(mass);
        masses = Collections.unmodifiableList(copy);
    }

    public synchronized void clear() {
        masses = Collections.emptyList();
    }

    public List<AirMass> masses() {
        return masses;
    }

    public void advance(double seconds) {
        for (AirMass mass : masses) mass.advance(seconds);
    }

    public void advance(double seconds, WindSource wind, double windScale) {
        for (AirMass mass : masses) mass.advance(seconds, wind, windScale);
    }

    public void advance(double seconds, WindSource wind, double windScale, double timeSeconds) {
        for (AirMass mass : masses) mass.advance(seconds, wind, windScale, timeSeconds);
    }

    @Override
    public AirMassSample sample(double x, double z, double timeSeconds) {
        AirMass strongest = null;
        double strongestInfluence = 0.0D;
        for (AirMass mass : masses) {
            double influence = mass.influenceAt(x, z);
            if (influence > strongestInfluence) {
                strongestInfluence = influence;
                strongest = mass;
            }
        }
        return strongest == null ? AirMassSample.NONE : strongest.sample(x, z);
    }
}
