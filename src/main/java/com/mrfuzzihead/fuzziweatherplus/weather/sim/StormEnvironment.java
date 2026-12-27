package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionCandidate;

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

    /** Normalised frontal/outflow lift, 0..1. Zero means no preferred initiation boundary. */
    default double frontLiftAt(double x, double z, double timeSeconds) {
        return 0.0D;
    }

    /** Normalized grid graupel/hail proxy used by storm electrification; zero when unavailable. */
    default double graupelProxyAt(double x, double z, double timeSeconds) {
        return 0.0D;
    }

    /** Optional environmental moisture sink for storm consumption. */
    default void consumeMoistureAt(double x, double z, double timeSeconds, double amount) {}

    /** Sounding CAPE, or zero when the environment does not expose a profile. */
    default double capeJPerKg(double x, double z, double timeSeconds) {
        return 0.0D;
    }

    /** 0-6 km bulk shear, or zero when the environment does not expose a profile. */
    default double bulkShearMps(double x, double z, double timeSeconds) {
        return 0.0D;
    }

    /** True when the environment exposes a multi-level vertical wind profile at this point. */
    default boolean hasVerticalWindProfile() {
        return false;
    }

    /**
     * Vertical wind profile at a point. Implementations without a sounding fall back to a surface-only profile built
     * from the horizontal wind fields.
     */
    default VerticalWindProfile windProfileAt(double x, double z, double timeSeconds) {
        return VerticalWindProfile
            .surfaceOnly(new WindVector(windXMps(x, z, timeSeconds), windZMps(x, z, timeSeconds)));
    }

    default StormMode preferredStormMode(double x, double z, double timeSeconds) {
        return StormModeSelector.select(capeJPerKg(x, z, timeSeconds), bulkShearMps(x, z, timeSeconds));
    }

    /**
     * Normalized initiation factor, 0..1. Legacy/simple environments return 1. A multi-level grid environment uses
     * this to express cap/CIN and shallow-boundary-layer suppression. Explicit spawn methods bypass this gate.
     */
    default double initiationFactorAt(double x, double z, double timeSeconds) {
        return 1.0D;
    }

    /** True when automatic or boundary-collision initiation is allowed at this point. */
    default boolean allowsInitiationAt(double x, double z, double timeSeconds) {
        return true;
    }

    /** True when opt-in M6.3b resolved-convection initiation replaces timer/candidate spawning. */
    default boolean resolvedConvectionInitiationEnabled() {
        return false;
    }

    /** Deterministic resolved-convection candidates from grid cells; empty when disabled/unavailable. */
    default List<ResolvedConvectionCandidate> resolvedConvectionCandidates(double timeSeconds, int maxCandidates) {
        return Collections.emptyList();
    }

    /** True when a resolved candidate could currently be consumed (initialized grid and no active cooldown). */
    default boolean canConsumeResolvedConvectionInitiation(ResolvedConvectionCandidate candidate, double timeSeconds) {
        return false;
    }

    /** Consumes grid moisture/thermal energy for a resolved candidate and records the ledger handoff. */
    default boolean consumeResolvedConvectionInitiation(ResolvedConvectionCandidate candidate, double timeSeconds) {
        return false;
    }

    /** Maximum resolved-convection storms allowed to initiate in one simulation step. */
    default int resolvedConvectionMaxTriggersPerStep() {
        return 1;
    }
}
