package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;

public class HazardVerificationPerformanceTest {

    @Test
    public void boundedMonitorUpdatesStayWithinBudgetAndCaps() {
        SimulationConfig simConfig = SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .maxStepSeconds(1.0D)
            .build();
        WeatherSimulation sim = new WeatherSimulation(
            7L,
            simConfig,
            new ConstantStormEnvironment(5.0D, 0.0D, 0.9D, 0.7D, 0.9D));
        Storm storm = sim.spawnMatureStorm(StormMode.SUPERCELL, 10.0D, -20.0D);
        HazardConfig hazardConfig = HazardConfig.builder()
            .enabled(true)
            .maxHazards(16)
            .downburstDurationSeconds(20.0D)
            .hailDurationSeconds(20.0D)
            .floodDurationSeconds(20.0D)
            .lightningDurationSeconds(10.0D)
            .build();
        WarningConfig warningConfig = WarningConfig.builder()
            .enabled(true)
            .maxWarnings(12)
            .updateCooldownSeconds(1.0D)
            .issueCooldownSeconds(1.0D)
            .warningDurationSeconds(30.0D)
            .build();
        VerificationConfig verificationConfig = VerificationConfig.builder()
            .enabled(true)
            .maxForecastRecords(32)
            .maxWarningRecords(24)
            .arrivalToleranceSeconds(10.0D)
            .build();
        HazardMonitor hazards = new HazardMonitor(hazardConfig);
        WarningMonitor warnings = new WarningMonitor(warningConfig);
        VerificationMonitor verification = new VerificationMonitor(verificationConfig);
        List<Storm> storms = new ArrayList<Storm>(
            sim.field()
                .storms());
        long startNanos = System.nanoTime();
        for (int i = 0; i < 300; i++) {
            double now = i * 0.5D;
            hazards.update(now, storms, sim.tornados(), Collections.emptyList(), 35.0D, 0.8D, 0.5D);
            List<ObservedHazard> active = hazards.activeHazards(now);
            warnings.update(now, active);
            for (WarningAlert warning : warnings.activeWarnings(now)) {
                verification.recordWarning(warning, now);
            }
            if (i % 5 == 0) {
                verification.recordForecast(
                    new com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack(
                        1L,
                        -300.0D,
                        0.0D,
                        3.0D,
                        0.0D,
                        100.0D,
                        0.8F,
                        StormMode.SINGLE_CELL,
                        LifecycleStage.MATURE,
                        PrecipitationType.RAIN,
                        600.0D,
                        0.8F,
                        true),
                    0.0D,
                    0.0D,
                    now,
                    600.0D);
            }
            verification.observe(now, 0.0D, 0.0D, storms, active);
        }
        long elapsedMillis = (System.nanoTime() - startNanos) / 1_000_000L;
        assertTrue("bounded hazard/warning/verification updates took " + elapsedMillis + " ms", elapsedMillis < 8000L);
        assertTrue(
            "hazards cap exceeded: " + hazards.hazards()
                .size(),
            hazards.hazards()
                .size() <= 16);
        assertTrue(
            "warnings cap exceeded: " + warnings.warnings()
                .size(),
            warnings.warnings()
                .size() <= 12);
        assertTrue(
            "forecast verification cap exceeded",
            verification.forecastRecords()
                .size() <= 32);
        assertTrue(
            "warning verification cap exceeded",
            verification.warningRecords()
                .size() <= 24);
        VerificationSummary summary = verification.summary();
        assertTrue(summary.forecastRecords <= 32);
        assertTrue(summary.warningRecords <= 24);
        assertTrue(Double.isFinite(hazards.timeSeconds()));
        assertTrue(storm.id() > 0L);
    }
}
