package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.util.ArrayList;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormKinematics;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;

/** Converts the live server runtime into the pure debug report shape. */
public final class WeatherReportFactory {

    private WeatherReportFactory() {}

    public static WeatherReport fromRuntime(ServerWeatherRuntime runtime) {
        if (runtime == null) throw new IllegalArgumentException("runtime");
        // Hold the runtime monitor for the whole multi-field read so Storm/rotation/report reads are
        // coherent with ServerWeatherRuntime.tick, which is synchronized on the same monitor. Runtime
        // and simulation accessors are reentrant synchronized, so this cannot deadlock on itself.
        synchronized (runtime) {
            List<WeatherReport.StormRow> storms = new ArrayList<WeatherReport.StormRow>();
            for (Storm storm : runtime.simulation()
                .field()
                .storms()) {
                storms.add(stormRow(storm));
            }
            List<WeatherReport.EventRow> events = new ArrayList<WeatherReport.EventRow>();
            for (SimulationEvent event : runtime.events()) {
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
            int active = 0;
            double maxIntensity = 0.0D;
            for (Storm storm : runtime.simulation()
                .field()
                .storms()) {
                if (!storm.active()) continue;
                active++;
                maxIntensity = Math.max(maxIntensity, storm.intensity());
            }
            List<WeatherReport.EnvironmentRow> environments = new ArrayList<WeatherReport.EnvironmentRow>();
            environments.add(
                new WeatherReport.EnvironmentRow(
                    "runtime",
                    runtime.simulation()
                        .timeSeconds(),
                    runtime.simulation()
                        .field()
                        .size(),
                    active,
                    maxIntensity,
                    runtime.simulation()
                        .lightningCount(),
                    runtime.events()
                        .size()));
            return new WeatherReport(
                runtime.simulation()
                    .seed(),
                runtime.simulation()
                    .timeSeconds(),
                storms,
                events,
                environments,
                java.util.Collections.singletonList("live server runtime"));
        }
    }

    private static WeatherReport.StormRow stormRow(Storm storm) {
        String mode = storm.mode()
            .name();
        double velocity = Math.hypot(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond());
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
}
