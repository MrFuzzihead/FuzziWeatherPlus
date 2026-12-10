package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Small pure collection of moving air masses. The strongest influence wins at a point. */
public final class AirMassField implements AirMassSource {

    private final List<AirMass> masses = new ArrayList<AirMass>();

    public void add(AirMass mass) {
        if (mass != null) masses.add(mass);
    }

    public void clear() {
        masses.clear();
    }

    public List<AirMass> masses() {
        return Collections.unmodifiableList(masses);
    }

    public void advance(double seconds) {
        for (AirMass mass : masses) mass.advance(seconds);
    }

    public void advance(double seconds, WindSource wind, double windScale) {
        for (AirMass mass : masses) mass.advance(seconds, wind, windScale);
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
