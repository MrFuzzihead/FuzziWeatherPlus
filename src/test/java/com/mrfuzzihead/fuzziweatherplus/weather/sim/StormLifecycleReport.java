package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Test-only deterministic lifecycle recorder.
 *
 * <p>
 * Runs one spawned storm to completion at a fixed simulated time step and captures the stage sequence, the
 * precipitation classification and the field bounds that {@link StormLifecycleMatrixTest} asserts on. It only uses
 * the public simulation API ({@link WeatherSimulation#spawnStorm}, {@link WeatherSimulation#spawnMatureStorm},
 * {@link WeatherSimulation#tickSeconds(double)}) and edits no production state.
 * </p>
 *
 * <p>
 * Everything here is a pure function of (mode, regime, seed, mature start). Two reports produced from the same
 * inputs must be identical, which is what the determinism check relies on. The recorder never reads wall-clock time,
 * so it cannot become time-of-day dependent.
 * </p>
 */
final class StormLifecycleReport {

    /** Fixed simulated time step for every matrix run; keeps traces comparable and the suite fast. */
    static final double STEP_SECONDS = 1.0D;
    static final double TOLERANCE = 1.0E-9D;

    /** Hard clamp applied to intensity inside {@link Storm}; the widest value the model can ever report. */
    static final double MAX_INTENSITY = 1.0D;

    /** Wetness multiplier range is [0.55, 1.0] and instability multiplier is 0.75 + 0.5 * instability. */
    static final double MAX_MOISTURE_FACTOR = 1.0D;
    static final double MAX_INSTABILITY_FACTOR = 1.25D;

    /**
     * Coarse elevation/climate regimes. The temperature is the normalized 1.7.10 biome temperature consumed by
     * {@link PrecipitationType#fromTemperature(double)}. Instability and moisture supply follow temperature so a
     * cold, stable high-altitude cell sits next to a warm, humid, unstable lowland cell.
     */
    enum Regime {

        COLD_HIGH(0.10D, 0.20D, 0.50D),
        TEMPERATE(0.50D, 0.50D, 0.70D),
        WARM_HUMID(0.90D, 0.90D, 1.00D);

        private final double temperature;
        private final double instability;
        private final double moistureSupply;

        Regime(double temperature, double instability, double moistureSupply) {
            this.temperature = temperature;
            this.instability = instability;
            this.moistureSupply = moistureSupply;
        }

        double temperature() {
            return temperature;
        }

        double instability() {
            return instability;
        }

        double moistureSupply() {
            return moistureSupply;
        }

        ConstantStormEnvironment environment() {
            return new ConstantStormEnvironment(4.0D, 0.0D, moistureSupply, temperature, instability);
        }
    }

    private final StormMode mode;
    private final Regime regime;
    private final double profileMaxRadiusMeters;
    private final double profileMaxIntensity;
    private final double profileMinLifetimeSeconds;
    private final double profileMaxLifetimeSeconds;
    private final double peakIntensity;
    private final double spawnLifetimeSeconds;
    private final List<LifecycleStage> stages = new ArrayList<LifecycleStage>();
    private final List<String> transitions = new ArrayList<String>();
    private final Set<PrecipitationType> precipitationTypes = new LinkedHashSet<PrecipitationType>();

    private double maxRadiusMeters = 0.0D;
    private double maxIntensity = 0.0D;
    private double maxMoisture = 0.0D;
    private double minRadiusMeters = Double.MAX_VALUE;
    private boolean allValuesFinite = true;
    private boolean radiusWithinProfile = true;
    private boolean intensityWithinEnvelope = true;
    private boolean stageOrderMonotonic = true;
    private boolean wentInactive;
    private boolean removedFromField;
    private double lifetimeSeconds;
    private double endAgeSeconds;
    private double endX;
    private double endZ;
    private double endRadiusMeters;
    private double endIntensity;
    private double endMoisture;
    private LifecycleStage endStage;

    private StormLifecycleReport(StormMode mode, Regime regime, Storm storm) {
        this.mode = mode;
        this.regime = regime;
        this.profileMaxRadiusMeters = storm.profile()
            .maxRadiusMeters();
        this.profileMaxIntensity = storm.profile()
            .maxPeakIntensity();
        this.profileMinLifetimeSeconds = storm.profile()
            .minLifetimeSeconds();
        this.profileMaxLifetimeSeconds = storm.profile()
            .maxLifetimeSeconds();
        this.peakIntensity = storm.peakIntensity();
        this.spawnLifetimeSeconds = storm.lifetimeSeconds();
        this.maxRadiusMeters = storm.radiusMeters();
        this.maxIntensity = storm.intensity();
        this.maxMoisture = storm.moisture();
        this.minRadiusMeters = storm.radiusMeters();
    }

    static StormLifecycleReport run(StormMode mode, Regime regime, long seed) {
        return run(mode, regime, seed, false);
    }

    static StormLifecycleReport run(StormMode mode, Regime regime, long seed, boolean matureStart) {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .maxStepSeconds(STEP_SECONDS)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(seed, config, regime.environment());
        Storm storm = matureStart ? simulation.spawnMatureStorm(mode, 0.0D, 0.0D)
            : simulation.spawnStorm(mode, 0.0D, 0.0D);
        StormLifecycleReport report = new StormLifecycleReport(mode, regime, storm);
        report.observe(simulation.timeSeconds(), storm);
        int maxSteps = (int) Math.ceil(storm.lifetimeSeconds() / STEP_SECONDS) + 32;
        for (int step = 0; step < maxSteps && storm.active(); step++) {
            simulation.tickSeconds(STEP_SECONDS);
            report.observe(simulation.timeSeconds(), storm);
        }
        report.finish(storm, simulation);
        return report;
    }

    private void observe(double timeSeconds, Storm storm) {
        LifecycleStage stage = storm.stage();
        if (stages.isEmpty() || stages.get(stages.size() - 1) != stage) {
            if (!stages.isEmpty() && stage.ordinal() < stages.get(stages.size() - 1)
                .ordinal()) {
                stageOrderMonotonic = false;
            }
            stages.add(stage);
            transitions.add("t=" + timeSeconds + "s " + stage.name());
        }

        precipitationTypes.add(storm.precipitationType());
        allValuesFinite &= Double.isFinite(storm.radiusMeters()) && Double.isFinite(storm.intensity())
            && Double.isFinite(storm.moisture());
        maxRadiusMeters = Math.max(maxRadiusMeters, storm.radiusMeters());
        minRadiusMeters = Math.min(minRadiusMeters, storm.radiusMeters());
        maxIntensity = Math.max(maxIntensity, storm.intensity());
        maxMoisture = Math.max(maxMoisture, storm.moisture());
        radiusWithinProfile &= storm.radiusMeters() <= profileMaxRadiusMeters + TOLERANCE;
        intensityWithinEnvelope &= storm.intensity() <= intensityEnvelope() + TOLERANCE;
    }

    private void finish(Storm storm, WeatherSimulation simulation) {
        lifetimeSeconds = storm.lifetimeSeconds();
        endAgeSeconds = storm.ageSeconds();
        endX = storm.x();
        endZ = storm.z();
        endRadiusMeters = storm.radiusMeters();
        endIntensity = storm.intensity();
        endMoisture = storm.moisture();
        endStage = storm.stage();
        wentInactive = !storm.active();
        removedFromField = simulation.field()
            .size() == 0;
    }

    /**
     * Widest intensity the appearance contract allows for this storm: base intensity peaks at the drawn
     * {@code peakIntensity}, then moisture and instability multipliers scale it up. The value is NOT re-clamped to
     * the profile peak; it is only clamped to [0, 1] inside {@link Storm#tick}.
     */
    double intensityEnvelope() {
        return Math.min(MAX_INTENSITY, peakIntensity * MAX_MOISTURE_FACTOR * MAX_INSTABILITY_FACTOR);
    }

    boolean maxIntensityExceededPeak() {
        return maxIntensity > peakIntensity + TOLERANCE;
    }

    StormMode mode() {
        return mode;
    }

    Regime regime() {
        return regime;
    }

    List<LifecycleStage> stages() {
        return Collections.unmodifiableList(stages);
    }

    List<String> transitions() {
        return Collections.unmodifiableList(transitions);
    }

    Set<PrecipitationType> precipitationTypes() {
        return Collections.unmodifiableSet(precipitationTypes);
    }

    double profileMaxRadiusMeters() {
        return profileMaxRadiusMeters;
    }

    double profileMaxIntensity() {
        return profileMaxIntensity;
    }

    double peakIntensity() {
        return peakIntensity;
    }

    double spawnLifetimeSeconds() {
        return spawnLifetimeSeconds;
    }

    double profileMinLifetimeSeconds() {
        return profileMinLifetimeSeconds;
    }

    double profileMaxLifetimeSeconds() {
        return profileMaxLifetimeSeconds;
    }

    double lifetimeSeconds() {
        return lifetimeSeconds;
    }

    double maxRadiusMeters() {
        return maxRadiusMeters;
    }

    double minRadiusMeters() {
        return minRadiusMeters;
    }

    double maxIntensity() {
        return maxIntensity;
    }

    double maxMoisture() {
        return maxMoisture;
    }

    boolean allValuesFinite() {
        return allValuesFinite;
    }

    boolean radiusWithinProfile() {
        return radiusWithinProfile;
    }

    boolean intensityWithinEnvelope() {
        return intensityWithinEnvelope;
    }

    boolean stageOrderMonotonic() {
        return stageOrderMonotonic;
    }

    boolean wentInactive() {
        return wentInactive;
    }

    boolean removedFromField() {
        return removedFromField;
    }

    double endAgeSeconds() {
        return endAgeSeconds;
    }

    double endX() {
        return endX;
    }

    double endZ() {
        return endZ;
    }

    double endRadiusMeters() {
        return endRadiusMeters;
    }

    double endIntensity() {
        return endIntensity;
    }

    double endMoisture() {
        return endMoisture;
    }

    LifecycleStage endStage() {
        return endStage;
    }

    /** One-line summary used in assertion messages and manual trace output. */
    String describe() {
        return "mode=" + mode
            + ", regime="
            + regime
            + ", stages="
            + stages
            + ", precip="
            + precipitationTypes
            + ", lifetime="
            + lifetimeSeconds
            + "s, maxRadius="
            + maxRadiusMeters
            + "/"
            + profileMaxRadiusMeters
            + "m, maxIntensity="
            + maxIntensity
            + ", peak="
            + peakIntensity;
    }
}
