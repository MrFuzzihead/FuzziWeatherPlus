package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Immutable, height-sorted sounding used by the pure convective diagnostics. */
public final class AtmosphericProfile {

    private final List<AtmosphericLevel> levels;

    public AtmosphericProfile(List<AtmosphericLevel> levels) {
        if (levels == null || levels.size() < 2) {
            throw new IllegalArgumentException("profile needs at least two levels");
        }
        List<AtmosphericLevel> sorted = new ArrayList<AtmosphericLevel>(levels);
        Collections.sort(sorted, new Comparator<AtmosphericLevel>() {

            @Override
            public int compare(AtmosphericLevel first, AtmosphericLevel second) {
                return Double.compare(first.heightMeters, second.heightMeters);
            }
        });
        this.levels = Collections.unmodifiableList(sorted);
    }

    public List<AtmosphericLevel> levels() {
        return levels;
    }

    public AtmosphericLevel surface() {
        return levels.get(0);
    }

    public double topHeightMeters() {
        return levels.get(levels.size() - 1).heightMeters;
    }

    public AtmosphericLevel atHeight(double heightMeters) {
        if (heightMeters <= levels.get(0).heightMeters) return levels.get(0);
        for (int i = 1; i < levels.size(); i++) {
            AtmosphericLevel upper = levels.get(i);
            if (heightMeters <= upper.heightMeters) {
                AtmosphericLevel lower = levels.get(i - 1);
                double span = upper.heightMeters - lower.heightMeters;
                double t = span <= 1.0E-9D ? 0.0D : (heightMeters - lower.heightMeters) / span;
                return new AtmosphericLevel(
                    heightMeters,
                    lerp(lower.temperatureCelsius, upper.temperatureCelsius, t),
                    lerp(lower.dewPointCelsius, upper.dewPointCelsius, t),
                    lerp(lower.pressureHpa, upper.pressureHpa, t),
                    lerp(lower.windXMps, upper.windXMps, t),
                    lerp(lower.windZMps, upper.windZMps, t));
            }
        }
        return levels.get(levels.size() - 1);
    }

    /** Vector wind difference between two heights in m/s. */
    public double bulkShearMps(double lowerHeightMeters, double upperHeightMeters) {
        AtmosphericLevel lower = atHeight(lowerHeightMeters);
        AtmosphericLevel upper = atHeight(upperHeightMeters);
        double dx = upper.windXMps - lower.windXMps;
        double dz = upper.windZMps - lower.windZMps;
        return Math.sqrt(dx * dx + dz * dz);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
