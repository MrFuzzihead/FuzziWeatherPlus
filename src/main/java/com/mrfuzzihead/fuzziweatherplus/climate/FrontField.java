package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Small pure list of fronts; anomalies combine additively. */
public final class FrontField implements FrontSource {

    // Immutable snapshot published on every structural mutation. Readers capture this local reference and
    // iterate it lock-free; mutations build a fresh copy under the lock so a previously returned snapshot
    // never changes and iteration cannot throw ConcurrentModificationException.
    private volatile List<Front> fronts = Collections.emptyList();

    public synchronized void add(Front front) {
        if (front == null) return;
        ArrayList<Front> copy = new ArrayList<Front>(fronts);
        copy.add(front);
        fronts = Collections.unmodifiableList(copy);
    }

    public synchronized void clear() {
        fronts = Collections.emptyList();
    }

    public List<Front> fronts() {
        return fronts;
    }

    public void advance(double seconds) {
        for (Front front : fronts) front.advance(seconds);
        removeDead();
    }

    public void advance(double seconds, WindSource wind, double windScale) {
        for (Front front : fronts) front.advance(seconds, wind, windScale);
        removeDead();
    }

    public void advance(double seconds, WindSource wind, double windScale, double timeSeconds) {
        for (Front front : fronts) front.advance(seconds, wind, windScale, timeSeconds);
        removeDead();
    }

    /**
     * Collapses intersecting cold/warm fronts into one occluded front. This is a geometric first approximation,
     * not a full occlusion solver.
     */
    public synchronized void mergeCollidingFronts(double maxDistanceMeters) {
        if (maxDistanceMeters <= 0.0D) return;
        ArrayList<Front> work = new ArrayList<Front>(fronts);
        boolean merged;
        boolean changed = false;
        do {
            merged = false;
            outer: for (int i = 0; i < work.size(); i++) {
                Front first = work.get(i);
                for (int j = i + 1; j < work.size(); j++) {
                    Front second = work.get(j);
                    if (first.kind() == second.kind()) continue;
                    if (!isColdWarmPair(first.kind(), second.kind())) continue;
                    double dx = first.x() - second.x();
                    double dz = first.z() - second.z();
                    if (dx * dx + dz * dz > maxDistanceMeters * maxDistanceMeters) continue;

                    double directionX = first.directionX() + second.directionX();
                    double directionZ = first.directionZ() + second.directionZ();
                    if (Math.abs(directionX) + Math.abs(directionZ) < 1.0E-9D) {
                        directionX = first.directionX();
                        directionZ = first.directionZ();
                    }
                    Front occluded = new Front(
                        (first.x() + second.x()) * 0.5D,
                        (first.z() + second.z()) * 0.5D,
                        directionX,
                        directionZ,
                        Math.max(first.widthMeters(), second.widthMeters()),
                        Math.max(first.warmTemperatureOffsetCelsius(), second.warmTemperatureOffsetCelsius()),
                        Math.min(first.coldTemperatureOffsetCelsius(), second.coldTemperatureOffsetCelsius()),
                        Math.min(first.coldHumidityOffset(), second.coldHumidityOffset()),
                        Math.max(first.coldPressureOffsetHpa(), second.coldPressureOffsetHpa()),
                        (first.velocityXMps() + second.velocityXMps()) * 0.5D,
                        (first.velocityZMps() + second.velocityZMps()) * 0.5D,
                        Math.max(first.strength(), second.strength()),
                        0.0D,
                        Math.min(first.lifetimeSeconds(), second.lifetimeSeconds()),
                        FrontKind.OCCLUDED,
                        Math.min(first.halfLengthMeters(), second.halfLengthMeters()));
                    work.remove(second);
                    work.remove(first);
                    work.add(occluded);
                    merged = true;
                    changed = true;
                    break outer;
                }
            }
        } while (merged);
        if (changed) fronts = Collections.unmodifiableList(work);
    }

    private static boolean isColdWarmPair(FrontKind first, FrontKind second) {
        return (first == FrontKind.COLD && second == FrontKind.WARM)
            || (first == FrontKind.WARM && second == FrontKind.COLD);
    }

    private synchronized void removeDead() {
        ArrayList<Front> alive = new ArrayList<Front>();
        for (Front front : fronts) {
            if (front.isAlive()) alive.add(front);
        }
        if (alive.size() != fronts.size()) fronts = Collections.unmodifiableList(alive);
    }

    @Override
    public FrontSample sample(double x, double z, double timeSeconds) {
        List<Front> snapshot = fronts;
        if (snapshot.isEmpty()) return FrontSample.NONE;
        double temperature = 0.0D;
        double humidity = 0.0D;
        double pressure = 0.0D;
        double lift = 0.0D;
        double windX = 0.0D;
        double windZ = 0.0D;
        for (Front front : snapshot) {
            FrontSample sample = front.sample(x, z);
            temperature += sample.temperatureOffsetCelsius;
            humidity += sample.humidityOffset;
            pressure += sample.pressureOffsetHpa;
            lift += sample.lift01;
            windX += sample.windXMps;
            windZ += sample.windZMps;
        }
        return new FrontSample(temperature, humidity, pressure, lift, windX, windZ);
    }
}
