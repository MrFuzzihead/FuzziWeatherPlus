package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Compact, client-visible atmosphere fields. The full moisture grid is deliberately not included. */
public final class SyncedAtmosphere {

    public static final int MAX_FRONTS = 24;
    public static final int MAX_COLD_POOLS = 24;
    public static final int MAX_PRESSURE_SYSTEMS = 12;
    public static final int MAX_WIND_SAMPLES = 9;

    public final List<Front> fronts;
    public final List<ColdPool> coldPools;
    public final List<Pressure> pressures;
    public final List<Wind> winds;

    public SyncedAtmosphere(List<Front> fronts, List<ColdPool> coldPools, List<Pressure> pressures, List<Wind> winds) {
        this.fronts = Collections.unmodifiableList(new ArrayList<Front>(fronts));
        this.coldPools = Collections.unmodifiableList(new ArrayList<ColdPool>(coldPools));
        this.pressures = Collections.unmodifiableList(new ArrayList<Pressure>(pressures));
        this.winds = Collections.unmodifiableList(new ArrayList<Wind>(winds));
    }

    public static SyncedAtmosphere empty() {
        return new SyncedAtmosphere(
            Collections.<Front>emptyList(),
            Collections.<ColdPool>emptyList(),
            Collections.<Pressure>emptyList(),
            Collections.<Wind>emptyList());
    }

    public static SyncedAtmosphere interpolate(SyncedAtmosphere from, SyncedAtmosphere to, double alpha) {
        if (from == null) return to;
        if (to == null) return from;
        double t = Math.max(0.0D, Math.min(1.0D, alpha));
        return new SyncedAtmosphere(
            interpolateFronts(from.fronts, to.fronts, t),
            interpolateColdPools(from.coldPools, to.coldPools, t),
            interpolatePressures(from.pressures, to.pressures, t),
            interpolateWinds(from.winds, to.winds, t));
    }

    private static List<Front> interpolateFronts(List<Front> from, List<Front> to, double t) {
        List<Front> result = new ArrayList<Front>(to.size());
        for (Front target : to) {
            Front old = findFront(from, target.id);
            if (old == null) {
                result.add(target);
            } else {
                result.add(
                    new Front(
                        target.id,
                        lerp(old.x, target.x, t),
                        lerp(old.z, target.z, t),
                        lerp(old.directionX, target.directionX, t),
                        lerp(old.directionZ, target.directionZ, t),
                        lerp(old.widthMeters, target.widthMeters, t),
                        lerp(old.halfLengthMeters, target.halfLengthMeters, t),
                        lerp(old.strength, target.strength, t),
                        target.cold));
            }
        }
        return result;
    }

    private static List<ColdPool> interpolateColdPools(List<ColdPool> from, List<ColdPool> to, double t) {
        List<ColdPool> result = new ArrayList<ColdPool>(to.size());
        for (ColdPool target : to) {
            ColdPool old = null;
            for (ColdPool candidate : from) {
                if (candidate.id == target.id) {
                    old = candidate;
                    break;
                }
            }
            if (old == null) {
                result.add(target);
            } else {
                result.add(
                    new ColdPool(
                        target.id,
                        lerp(old.x, target.x, t),
                        lerp(old.z, target.z, t),
                        lerp(old.radiusMeters, target.radiusMeters, t),
                        lerp(old.strength, target.strength, t)));
            }
        }
        return result;
    }

    private static List<Pressure> interpolatePressures(List<Pressure> from, List<Pressure> to, double t) {
        List<Pressure> result = new ArrayList<Pressure>(to.size());
        for (Pressure target : to) {
            Pressure old = null;
            for (Pressure candidate : from) {
                if (candidate.id == target.id) {
                    old = candidate;
                    break;
                }
            }
            if (old == null) {
                result.add(target);
            } else {
                result.add(
                    new Pressure(
                        target.id,
                        lerp(old.x, target.x, t),
                        lerp(old.z, target.z, t),
                        lerp(old.radiusMeters, target.radiusMeters, t),
                        lerp(old.deltaHpa, target.deltaHpa, t)));
            }
        }
        return result;
    }

    private static List<Wind> interpolateWinds(List<Wind> from, List<Wind> to, double t) {
        List<Wind> result = new ArrayList<Wind>(to.size());
        for (Wind target : to) {
            Wind old = null;
            for (Wind candidate : from) {
                if (candidate.id == target.id) {
                    old = candidate;
                    break;
                }
            }
            if (old == null) {
                result.add(target);
            } else {
                result.add(
                    new Wind(
                        target.id,
                        lerp(old.x, target.x, t),
                        lerp(old.z, target.z, t),
                        lerp(old.windXMps, target.windXMps, t),
                        lerp(old.windZMps, target.windZMps, t)));
            }
        }
        return result;
    }

    private static Front findFront(List<Front> fronts, long id) {
        for (Front front : fronts) if (front.id == id) return front;
        return null;
    }

    private static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }

    public static final class Front {

        public final long id;
        public final double x;
        public final double z;
        public final double directionX;
        public final double directionZ;
        public final double widthMeters;
        public final double halfLengthMeters;
        public final double strength;
        public final boolean cold;

        public Front(long id, double x, double z, double directionX, double directionZ, double widthMeters,
            double halfLengthMeters, double strength, boolean cold) {
            this.id = id;
            this.x = x;
            this.z = z;
            this.directionX = directionX;
            this.directionZ = directionZ;
            this.widthMeters = widthMeters;
            this.halfLengthMeters = halfLengthMeters;
            this.strength = strength;
            this.cold = cold;
        }
    }

    public static final class ColdPool {

        public final long id;
        public final double x;
        public final double z;
        public final double radiusMeters;
        public final double strength;

        public ColdPool(long id, double x, double z, double radiusMeters, double strength) {
            this.id = id;
            this.x = x;
            this.z = z;
            this.radiusMeters = radiusMeters;
            this.strength = strength;
        }
    }

    public static final class Pressure {

        public final long id;
        public final double x;
        public final double z;
        public final double radiusMeters;
        public final double deltaHpa;

        public Pressure(long id, double x, double z, double radiusMeters, double deltaHpa) {
            this.id = id;
            this.x = x;
            this.z = z;
            this.radiusMeters = radiusMeters;
            this.deltaHpa = deltaHpa;
        }
    }

    public static final class Wind {

        public final long id;
        public final double x;
        public final double z;
        public final double windXMps;
        public final double windZMps;

        public Wind(long id, double x, double z, double windXMps, double windZMps) {
            this.id = id;
            this.x = x;
            this.z = z;
            this.windXMps = windXMps;
            this.windZMps = windZMps;
        }
    }
}
