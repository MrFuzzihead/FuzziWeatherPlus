package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Minimal environment inputs for the headless prototype. A Minecraft adapter will eventually supply these from
 * climate/biome/terrain data; the core deliberately does not know about worlds or biomes.
 */
public interface StormEnvironment {

    /** Wind toward +X at a position, in metres per second. */
    double windXMps(double x, double z, double timeSeconds);

    /** Wind toward +Z at a position, in metres per second. */
    double windZMps(double x, double z, double timeSeconds);

    /** Normalised moisture supply at a position, 0..1. */
    double moistureSupplyAt(double x, double z, double timeSeconds);

    /** Normalised biome/surface temperature at a position, 0..1 in the current adapter. */
    double temperatureAt(double x, double z, double timeSeconds);

    /** Normalised instability proxy, 0..1. Defaults to neutral for simple test environments. */
    default double instabilityAt(double x, double z, double timeSeconds) {
        return 0.5D;
    }
}
