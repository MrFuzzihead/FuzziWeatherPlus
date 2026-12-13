package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.util.ArrayList;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;

/** Converts the live server runtime into the pure debug report shape. */
public final class WeatherReportFactory {

    private WeatherReportFactory() {}

    public static WeatherReport fromRuntime(ServerWeatherRuntime runtime) {
        if (runtime == null) throw new IllegalArgumentException("runtime");
        List<WeatherReport.StormRow> storms = new ArrayList<WeatherReport.StormRow>();
        for (Storm storm : runtime.simulation()
            .field()
            .storms()) {
            storms.add(
                new WeatherReport.StormRow(
                    storm.id(),
                    storm.mode()
                        .name(),
                    storm.stage()
                        .name(),
                    storm.x(),
                    storm.z(),
                    Math.hypot(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond()),
                    storm.radiusMeters(),
                    storm.intensity(),
                    storm.remainingSeconds(),
                    storm.precipitationType()
                        .name(),
                    storm.hailIntensity(),
                    storm.active()));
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
