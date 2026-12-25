package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormKinematics;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;

/**
 * Executes a {@link WeatherScenario} against the pure-core {@link WeatherSimulation} and returns a
 * {@link WeatherReport}.
 *
 * <p>
 * The runner talks to the simulation directly because that class is already Minecraft-free, deterministic and free of
 * platform APIs. It spawns storms only through public methods: {@link WeatherSimulation#spawnStorm} and
 * {@link WeatherSimulation#spawnMatureStorm}. Mature-stage forcing therefore needs no test-only production helper.
 * FORMING and DISSIPATING stages are reached by advancing simulated time, not by forcing stage fields.
 * </p>
 *
 * <p>
 * Advances are split into whole {@code stepSeconds} chunks plus a final remainder so a scenario run is independent of
 * how a caller batches wall time. Environment checkpoints are taken only when scripted, plus one automatic
 * {@code final} checkpoint so every report describes the end state.
 * </p>
 */
public final class WeatherScenarioRunner {

    private static final double STEP_EPSILON = 1.0E-9D;

    /** Runs the scenario and captures the end state. */
    public WeatherReport run(WeatherScenario scenario) {
        if (scenario == null) throw new IllegalArgumentException("scenario");

        WeatherSimulation simulation = new WeatherSimulation(
            scenario.seed(),
            scenario.config(),
            scenario.environment());
        List<String> notes = new ArrayList<String>(scenario.notes());
        List<WeatherReport.EnvironmentRow> environments = new ArrayList<WeatherReport.EnvironmentRow>();

        for (WeatherScenario.Action action : scenario.actions()) {
            switch (action.kind()) {
                case SPAWN:
                    Storm storm = action.mature() ? simulation.spawnMatureStorm(action.mode(), action.x(), action.z())
                        : simulation.spawnStorm(action.mode(), action.x(), action.z());
                    if (storm == null) {
                        throw new IllegalStateException(
                            "scenario " + scenario.name() + " exceeded the storm cap while spawning " + action.mode());
                    }
                    break;
                case ADVANCE:
                    advanceFixed(simulation, action.seconds(), scenario.stepSeconds());
                    break;
                case CAPTURE:
                    environments.add(environmentRow(simulation, action.label()));
                    break;
                default:
                    throw new IllegalStateException("unsupported action " + action.kind());
            }
        }

        environments.add(environmentRow(simulation, "final"));

        List<WeatherReport.StormRow> storms = new ArrayList<WeatherReport.StormRow>();
        Map<Long, Storm> stormsById = new HashMap<Long, Storm>();
        for (Storm storm : simulation.field()
            .storms()) {
            storms.add(stormRow(storm));
            stormsById.put(Long.valueOf(storm.id()), storm);
        }

        List<WeatherReport.TornadoRow> tornados = new ArrayList<WeatherReport.TornadoRow>();
        for (Tornado tornado : simulation.tornados()) {
            tornados
                .add(WeatherReportFactory.tornadoRow(tornado, stormsById.get(Long.valueOf(tornado.parentStormId()))));
        }

        List<WeatherReport.EventRow> events = new ArrayList<WeatherReport.EventRow>();
        for (SimulationEvent event : simulation.events()) {
            events.add(
                new WeatherReport.EventRow(
                    event.type.name(),
                    event.timeSeconds,
                    event.stormId,
                    event.otherStormId,
                    event.x,
                    event.z,
                    event.detail));
        }

        return new WeatherReport(
            scenario.seed(),
            simulation.timeSeconds(),
            storms,
            events,
            environments,
            notes,
            tornados);
    }

    private static void advanceFixed(WeatherSimulation simulation, double seconds, double stepSeconds) {
        double remaining = seconds;
        while (remaining + STEP_EPSILON >= stepSeconds) {
            simulation.tickSeconds(stepSeconds);
            remaining -= stepSeconds;
        }
        if (remaining > STEP_EPSILON) simulation.tickSeconds(remaining);
    }

    private static WeatherReport.StormRow stormRow(Storm storm) {
        double velocity = Math.hypot(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond());
        String mode = storm.mode()
            .name();
        if (storm.mode() != StormMode.SUPERCELL) {
            return new WeatherReport.StormRow(
                storm.id(),
                mode,
                storm.stage()
                    .name(),
                storm.x(),
                storm.z(),
                velocity,
                storm.radiusMeters(),
                storm.intensity(),
                storm.remainingSeconds(),
                storm.precipitationType()
                    .name(),
                storm.hailIntensity(),
                storm.active());
        }
        MoverHand hand = storm.moverHand() == null ? MoverHand.NONE : storm.moverHand();
        StormRotation rotation = storm.rotation();
        StormKinematics kinematics = storm.kinematics();
        double srh0to1 = kinematics == null ? 0.0D : kinematics.srh01ForHand(hand);
        return new WeatherReport.StormRow(
            storm.id(),
            mode,
            storm.stage()
                .name(),
            storm.x(),
            storm.z(),
            velocity,
            storm.radiusMeters(),
            storm.intensity(),
            storm.remainingSeconds(),
            storm.precipitationType()
                .name(),
            storm.hailIntensity(),
            storm.active(),
            hand.name(),
            rotation == null ? 0.0D : rotation.updraftRotation01(),
            rotation == null ? 0.0D : rotation.mesocycloneRadiusMeters(),
            srh0to1,
            rotation == null ? 0.0D : rotation.occlusion01(),
            rotation == null ? 0.0D : rotation.hookEcho01(),
            rotation == null ? 0.0D : rotation.rfdNotch01(),
            rotation == null ? 0.0D : rotation.wallCloud01(),
            rotation == null ? 0.0D : rotation.overshootingTop01(),
            storm.simulated());
    }

    private static WeatherReport.EnvironmentRow environmentRow(WeatherSimulation simulation, String label) {
        int stormCount = simulation.field()
            .size();
        int activeStormCount = 0;
        double maxIntensity = 0.0D;
        for (Storm storm : simulation.field()
            .storms()) {
            if (!storm.active()) continue;
            activeStormCount++;
            maxIntensity = Math.max(maxIntensity, storm.intensity());
        }
        return new WeatherReport.EnvironmentRow(
            label,
            simulation.timeSeconds(),
            stormCount,
            activeStormCount,
            maxIntensity,
            simulation.lightningCount(),
            simulation.events()
                .size());
    }
}
