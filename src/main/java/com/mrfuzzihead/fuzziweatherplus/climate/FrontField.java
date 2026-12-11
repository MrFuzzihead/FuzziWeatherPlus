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

    /**
     * Collapses intersecting cold/warm fronts into one occluded front. This is a geometric first approximation,
     * not a full occlusion solver.
     */
    public void mergeCollidingFronts(double maxDistanceMeters) {
        if (maxDistanceMeters <= 0.0D) return;
        boolean merged;
        do {
            merged = false;
            outer: for (int i = 0; i < fronts.size(); i++) {
                Front first = fronts.get(i);
                for (int j = i + 1; j < fronts.size(); j++) {
                    Front second = fronts.get(j);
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
                    fronts.remove(second);
                    fronts.remove(first);
                    fronts.add(occluded);
                    merged = true;
                    break outer;
                }
            }
        } while (merged);
    }

    private static boolean isColdWarmPair(FrontKind first, FrontKind second) {
        return (first == FrontKind.COLD && second == FrontKind.WARM)
            || (first == FrontKind.WARM && second == FrontKind.COLD);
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
        double lift = 0.0D;
        double windX = 0.0D;
        double windZ = 0.0D;
        for (Front front : fronts) {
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
