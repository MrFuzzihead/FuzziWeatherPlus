package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericLevel;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;

/**
 * Immutable height-sorted vertical wind profile in metres AGL.
 *
 * <p>
 * Heights are sanitized and stored in ascending order. Wind components are sanitized through {@link WindVector}.
 * Interpolation is linear and clamped at the bottom and top of the profile; layer means use the exact piecewise-linear
 * integral. Storm-relative helicity uses the standard discrete layer formula over interpolated layer endpoints plus
 * every profile level inside the layer.
 * </p>
 */
public final class VerticalWindProfile {

    private static final double HEIGHT_EPSILON = 1.0E-9D;
    private static final double SHEAR_EPSILON = 1.0E-6D;
    private static final double MIN_SHEAR_DEPTH_METERS = 1000.0D;

    private final double[] heightsMeters;
    private final WindVector[] winds;
    private final double bottomHeightMeters;
    private final double topHeightMeters;
    private final double depthMeters;

    public VerticalWindProfile(AtmosphericProfile profile) {
        this(normalizeFromProfile(profile));
    }

    public VerticalWindProfile(double[] heightsMeters, WindVector[] winds) {
        this(normalizeExplicit(heightsMeters, winds));
    }

    public VerticalWindProfile(double[] heightsMeters, double[] windXMps, double[] windZMps) {
        this(normalizeExplicitComponents(heightsMeters, windXMps, windZMps));
    }

    private VerticalWindProfile(Normalized normalized) {
        this.heightsMeters = normalized.heightsMeters;
        this.winds = normalized.winds;
        this.bottomHeightMeters = heightsMeters[0];
        this.topHeightMeters = heightsMeters[heightsMeters.length - 1];
        this.depthMeters = Math.max(0.0D, topHeightMeters - bottomHeightMeters);
    }

    public static VerticalWindProfile fromAtmosphericProfile(AtmosphericProfile profile) {
        return new VerticalWindProfile(profile);
    }

    public static VerticalWindProfile surfaceOnly(WindVector wind) {
        WindVector surface = wind == null ? WindVector.ZERO : wind;
        return new VerticalWindProfile(new Normalized(new double[] { 0.0D }, new WindVector[] { surface }));
    }

    public static VerticalWindProfile fromSnapshot(Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        return new VerticalWindProfile(snapshot.heightsMeters(), snapshot.winds());
    }

    public Snapshot snapshot() {
        return new Snapshot(heightsMeters, winds);
    }

    public int levelCount() {
        return heightsMeters.length;
    }

    public double[] heightsMeters() {
        return heightsMeters.clone();
    }

    public WindVector[] winds() {
        return winds.clone();
    }

    public WindVector surface() {
        return winds[0];
    }

    public double topHeight() {
        return topHeightMeters;
    }

    public double profileDepthMeters() {
        return depthMeters;
    }

    public WindVector atHeight(double heightMeters) {
        double h = sanitizeQuery(heightMeters);
        if (h <= heightsMeters[0]) return winds[0];
        int last = heightsMeters.length - 1;
        if (h >= heightsMeters[last]) return winds[last];
        for (int i = 1; i < heightsMeters.length; i++) {
            if (h <= heightsMeters[i]) {
                int lower = i - 1;
                double span = heightsMeters[i] - heightsMeters[lower];
                if (span <= HEIGHT_EPSILON) return winds[i];
                double t = (h - heightsMeters[lower]) / span;
                return new WindVector(lerp(winds[lower].x, winds[i].x, t), lerp(winds[lower].z, winds[i].z, t));
            }
        }
        return winds[last];
    }

    /** Exact height-weighted mean wind over the [z0, z1] layer, clamped to the profile. */
    public WindVector layerMean(double z0, double z1) {
        double a = sanitizeQuery(z0);
        double b = sanitizeQuery(z1);
        double lo = Math.min(a, b);
        double hi = Math.max(a, b);
        double span = hi - lo;
        if (span <= HEIGHT_EPSILON) return atHeight(lo);

        List<Double> breaks = new ArrayList<Double>();
        breaks.add(Double.valueOf(lo));
        for (int i = 0; i < heightsMeters.length; i++) {
            double h = heightsMeters[i];
            if (h > lo + HEIGHT_EPSILON && h < hi - HEIGHT_EPSILON) {
                breaks.add(Double.valueOf(h));
            }
        }
        breaks.add(Double.valueOf(hi));

        double integralX = 0.0D;
        double integralZ = 0.0D;
        for (int i = 0; i < breaks.size() - 1; i++) {
            double start = breaks.get(i)
                .doubleValue();
            double end = breaks.get(i + 1)
                .doubleValue();
            double dz = end - start;
            if (dz <= 0.0D) continue;
            WindVector startWind = atHeight(start);
            WindVector endWind = atHeight(end);
            integralX += 0.5D * (startWind.x + endWind.x) * dz;
            integralZ += 0.5D * (startWind.z + endWind.z) * dz;
        }
        return new WindVector(integralX / span, integralZ / span);
    }

    /** Vector wind difference wind(z1) - wind(z0), with lower/upper ordering normalized. */
    public WindVector shearVector(double z0, double z1) {
        double a = sanitizeQuery(z0);
        double b = sanitizeQuery(z1);
        double lower = Math.min(a, b);
        double upper = Math.max(a, b);
        return atHeight(upper).subtract(atHeight(lower));
    }

    /**
     * Storm-relative helicity over [z0, z1] using the standard discrete formula
     * sum((u[i+1]-Cx)*(v[i]-Cz) - (u[i]-Cx)*(v[i+1]-Cz)), with u=x and v=z.
     */
    public double stormRelativeHelicity(double z0, double z1, WindVector stormMotion) {
        WindVector motion = stormMotion == null ? WindVector.ZERO : stormMotion;
        double a = sanitizeQuery(z0);
        double b = sanitizeQuery(z1);
        double lower = Math.min(a, b);
        double upper = Math.max(a, b);
        double start = Math.max(lower, bottomHeightMeters);
        double end = Math.min(upper, topHeightMeters);
        if (end - start <= HEIGHT_EPSILON) return 0.0D;

        List<Double> breaks = new ArrayList<Double>();
        breaks.add(Double.valueOf(start));
        for (int i = 0; i < heightsMeters.length; i++) {
            double h = heightsMeters[i];
            if (h > start + HEIGHT_EPSILON && h < end - HEIGHT_EPSILON) {
                breaks.add(Double.valueOf(h));
            }
        }
        breaks.add(Double.valueOf(end));

        double srh = 0.0D;
        WindVector previous = atHeight(start).subtract(motion);
        for (int i = 1; i < breaks.size(); i++) {
            WindVector current = atHeight(
                breaks.get(i)
                    .doubleValue()).subtract(motion);
            srh += current.x * previous.z - previous.x * current.z;
            previous = current;
        }
        return finiteOrZero(srh);
    }

    /** Returns a copy of this profile with storm motion subtracted from every level. */
    public VerticalWindProfile relativeTo(WindVector stormMotion) {
        WindVector motion = stormMotion == null ? WindVector.ZERO : stormMotion;
        WindVector[] shifted = new WindVector[winds.length];
        for (int i = 0; i < winds.length; i++) {
            shifted[i] = winds[i].subtract(motion);
        }
        return new VerticalWindProfile(new Normalized(heightsMeters.clone(), shifted));
    }

    /** True only for a profile at least 1 km deep with at least two wind levels differing by more than 1e-6 m/s. */
    public boolean hasWindShear() {
        if (depthMeters + HEIGHT_EPSILON < MIN_SHEAR_DEPTH_METERS) return false;
        for (int i = 0; i < winds.length; i++) {
            for (int j = i + 1; j < winds.length; j++) {
                if (winds[j].subtract(winds[i])
                    .magnitude() > SHEAR_EPSILON) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double sanitizeQuery(double heightMeters) {
        return Double.isFinite(heightMeters) ? heightMeters : 0.0D;
    }

    private static double sanitizeHeight(double heightMeters) {
        if (!Double.isFinite(heightMeters)) return 0.0D;
        return Math.max(0.0D, heightMeters);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    private static Normalized normalizeFromProfile(AtmosphericProfile profile) {
        if (profile == null) throw new IllegalArgumentException("profile");
        List<AtmosphericLevel> levels = profile.levels();
        int count = levels.size();
        double[] rawHeights = new double[count];
        WindVector[] rawWinds = new WindVector[count];
        double lowest = Double.POSITIVE_INFINITY;
        for (int i = 0; i < count; i++) {
            AtmosphericLevel level = levels.get(i);
            double height = Double.isFinite(level.heightMeters) ? level.heightMeters : 0.0D;
            rawHeights[i] = height;
            rawWinds[i] = new WindVector(level.windXMps, level.windZMps);
            if (height < lowest) lowest = height;
        }
        if (!Double.isFinite(lowest)) lowest = 0.0D;
        double[] phasedHeights = new double[count];
        for (int i = 0; i < count; i++) {
            phasedHeights[i] = Math.max(0.0D, rawHeights[i] - lowest);
        }
        return sortAndBuild(phasedHeights, rawWinds);
    }

    private static Normalized normalizeExplicit(double[] heightsMeters, WindVector[] winds) {
        if (heightsMeters == null) throw new IllegalArgumentException("heightsMeters");
        if (winds == null) throw new IllegalArgumentException("winds");
        if (heightsMeters.length < 1 || heightsMeters.length != winds.length) {
            throw new IllegalArgumentException("heightsMeters and winds must have equal non-zero length");
        }
        int count = heightsMeters.length;
        double[] sanitizedHeights = new double[count];
        WindVector[] sanitizedWinds = new WindVector[count];
        for (int i = 0; i < count; i++) {
            sanitizedHeights[i] = sanitizeHeight(heightsMeters[i]);
            sanitizedWinds[i] = winds[i] == null ? WindVector.ZERO : winds[i];
        }
        return sortAndBuild(sanitizedHeights, sanitizedWinds);
    }

    private static Normalized normalizeExplicitComponents(double[] heightsMeters, double[] windXMps,
        double[] windZMps) {
        if (heightsMeters == null) throw new IllegalArgumentException("heightsMeters");
        if (windXMps == null) throw new IllegalArgumentException("windXMps");
        if (windZMps == null) throw new IllegalArgumentException("windZMps");
        if (heightsMeters.length < 1 || heightsMeters.length != windXMps.length
            || heightsMeters.length != windZMps.length) {
            throw new IllegalArgumentException("heightsMeters, windXMps and windZMps must have equal non-zero length");
        }
        WindVector[] winds = new WindVector[heightsMeters.length];
        for (int i = 0; i < winds.length; i++) {
            winds[i] = new WindVector(windXMps[i], windZMps[i]);
        }
        return normalizeExplicit(heightsMeters, winds);
    }

    private static Normalized sortAndBuild(double[] heightsMeters, WindVector[] winds) {
        final Integer[] order = new Integer[heightsMeters.length];
        for (int i = 0; i < order.length; i++) order[i] = Integer.valueOf(i);
        final double[] sortHeights = heightsMeters;
        Collections.sort(java.util.Arrays.asList(order), new Comparator<Integer>() {

            @Override
            public int compare(Integer first, Integer second) {
                return Double.compare(sortHeights[first.intValue()], sortHeights[second.intValue()]);
            }
        });
        double[] sortedHeights = new double[heightsMeters.length];
        WindVector[] sortedWinds = new WindVector[winds.length];
        for (int i = 0; i < order.length; i++) {
            int source = order[i].intValue();
            sortedHeights[i] = sanitizeHeight(heightsMeters[source]);
            sortedWinds[i] = winds[source] == null ? WindVector.ZERO : winds[source];
        }
        return new Normalized(sortedHeights, sortedWinds);
    }

    private static final class Normalized {

        private final double[] heightsMeters;
        private final WindVector[] winds;

        private Normalized(double[] heightsMeters, WindVector[] winds) {
            this.heightsMeters = heightsMeters;
            this.winds = winds;
        }
    }

    /** Immutable serialization-friendly snapshot of a vertical wind profile. */
    public static final class Snapshot {

        private final double[] heightsMeters;
        private final WindVector[] winds;

        public Snapshot(double[] heightsMeters, WindVector[] winds) {
            if (heightsMeters == null || winds == null
                || heightsMeters.length != winds.length
                || heightsMeters.length < 1) {
                throw new IllegalArgumentException("heightsMeters and winds must have equal non-zero length");
            }
            this.heightsMeters = heightsMeters.clone();
            this.winds = winds.clone();
            for (int i = 0; i < this.winds.length; i++) {
                if (this.winds[i] == null) this.winds[i] = WindVector.ZERO;
            }
        }

        public double[] heightsMeters() {
            return heightsMeters.clone();
        }

        public WindVector[] winds() {
            return winds.clone();
        }

        public VerticalWindProfile restore() {
            return VerticalWindProfile.fromSnapshot(this);
        }
    }
}
