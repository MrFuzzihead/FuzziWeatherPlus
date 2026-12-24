package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

/** Headless CI entry point for deterministic weather reports. */
public final class WeatherReportCli {

    private WeatherReportCli() {}

    public static void main(String[] args) throws IOException {
        WeatherScenario scenario = WeatherScenario.builder("m4.1-golden")
            .seed(424242L)
            .spawnMature(StormMode.SINGLE_CELL, 0.0D, 0.0D)
            .spawnMature(StormMode.MULTICELL, 900.0D, 0.0D)
            .spawnMature(StormMode.SQUALL_LINE, -900.0D, 0.0D)
            .spawnMature(StormMode.SUPERCELL, 0.0D, 900.0D)
            .spawnMature(StormMode.BOW_ECHO, 900.0D, 900.0D)
            .spawnMature(StormMode.MCS, -900.0D, 900.0D)
            .advance(120.0D)
            .capture("mature+120s")
            .note("Headless M4.1 golden report; no game boot.")
            .build();

        WeatherReport report = new WeatherScenarioRunner().run(scenario);
        WeatherReportFormatter formatter = new WeatherReportFormatter();
        Path output = Paths.get("build", "reports", "weather");
        Files.createDirectories(output);
        Files.write(
            output.resolve("report.txt"),
            formatter.toText(report)
                .getBytes(StandardCharsets.UTF_8));
        Files.write(
            output.resolve("report.csv"),
            formatter.toCsv(report)
                .getBytes(StandardCharsets.UTF_8));
        Files.write(
            output.resolve("report.json"),
            formatter.toJson(report)
                .getBytes(StandardCharsets.UTF_8));
        System.out.println("FUZZIWEATHERPLUS_WEATHER_REPORT_OK " + output.toAbsolutePath());
    }
}
