package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecastConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardType;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;

public class WeatherMonitorRuntimeTest {

    private static final ClimateConfig CLIMATE = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);

    private static AtmosphericRuntime runtime() {
        return AtmosphericRuntime
            .builder(
                42L,
                new ConstantClimateSource(0.85D, 0.85D, 64.0D),
                CLIMATE,
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStorms(4)
                    .maxStepSeconds(1.0D)
                    .tornadoesEnabled(true)
                    .build())
            .baseWind(new WindSource() {

                @Override
                public double windXMps(double x, double z, double timeSeconds) {
                    return 4.0D;
                }

                @Override
                public double windZMps(double x, double z, double timeSeconds) {
                    return 0.0D;
                }
            })
            .upperWind(null)
            .build();
    }

    private static HazardConfig hazards() {
        return HazardConfig.builder()
            .enabled(true)
            .downburstMinDowndraft01(0.0D)
            .downburstMinWindMps(0.0D)
            .hailMinIntensity01(0.0D)
            .floodMinRainRate01(0.0D)
            .lightningRadiusMeters(300.0D)
            .build();
    }

    private static WarningConfig warnings() {
        return WarningConfig.builder()
            .enabled(true)
            .issueCooldownSeconds(0.0D)
            .updateCooldownSeconds(0.0D)
            .warningDurationSeconds(60.0D)
            .minIntensity01(0.0D)
            .minConfidence01(0.0D)
            .build();
    }

    private static VerificationConfig verification() {
        return VerificationConfig.builder()
            .enabled(true)
            .forecastRecordIntervalSeconds(5.0D)
            .arrivalToleranceSeconds(0.0D)
            .build();
    }

    @Test
    public void activeMonitorsDeriveHazardsWarningsAndVerificationFromCurrentState() {
        AtmosphericRuntime runtime = runtime();
        Storm storm = runtime.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(storm);
        WeatherMonitorRuntime monitors = new WeatherMonitorRuntime(hazards(), warnings(), verification());
        List<WeatherObserver> observers = Collections.singletonList(new WeatherObserver(0.0D, 0.0D));
        runtime.advance(1.0D, observers);
        monitors.tick(runtime, observers, 600.0D);
        assertTrue(
            "expected observed hazards from current storm",
            !monitors.activeHazards()
                .isEmpty());
        boolean hasStormHazard = false;
        for (ObservedHazard hazard : monitors.activeHazards()) {
            if (hazard.type == HazardType.DOWNBURST_WIND || hazard.type == HazardType.HAIL
                || hazard.type == HazardType.HEAVY_RAIN_FLASH_FLOOD) {
                hasStormHazard = true;
            }
            assertTrue(hazard.isActiveAt(monitors.timeSeconds()));
        }
        assertTrue("expected downburst/hail/flood hazard", hasStormHazard);
        assertTrue(
            "expected observed warnings",
            !monitors.activeWarnings()
                .isEmpty());
        for (WarningAlert warning : monitors.activeWarnings()) {
            assertTrue(warning.isActiveAt(monitors.timeSeconds()));
            assertTrue(warning.polygonX.length >= 4);
        }
        assertTrue(
            "expected verification forecasts",
            !monitors.verificationForecasts()
                .isEmpty());
        assertTrue("expected verification summary records", monitors.verificationSummary().forecastRecords > 0);

        runtime.advance(1.0D, observers);
        monitors.tick(runtime, observers, 600.0D);
        boolean verifiedWarning = false;
        for (VerificationMonitor.WarningRecord record : monitors.verificationWarnings()) {
            if (VerificationMonitor.OUTCOME_VERIFIED.equals(record.outcome)) {
                verifiedWarning = true;
                assertTrue("prior warning verifies on later tick", record.leadTimeSeconds >= 1.0D);
            }
        }
        assertTrue("expected warning verification on later tick", verifiedWarning);
    }

    @Test
    public void disabledDefaultsAndAbsentObserversNeverInventHazardsOrWarnings() {
        AtmosphericRuntime runtime = runtime();
        runtime.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        WeatherMonitorRuntime disabled = new WeatherMonitorRuntime(
            HazardConfig.defaults(),
            WarningConfig.defaults(),
            VerificationConfig.defaults());
        List<WeatherObserver> observers = Collections.singletonList(new WeatherObserver(0.0D, 0.0D));
        runtime.advance(1.0D, observers);
        disabled.tick(runtime, observers, 600.0D);
        assertTrue(
            disabled.hazards()
                .isEmpty());
        assertTrue(
            disabled.warnings()
                .isEmpty());
        assertTrue(
            disabled.verificationForecasts()
                .isEmpty());
        assertEquals(0, disabled.verificationSummary().forecastRecords);

        AtmosphericRuntime paused = runtime();
        paused.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        WeatherMonitorRuntime active = new WeatherMonitorRuntime(hazards(), warnings(), verification());
        paused.advance(1.0D, Collections.<WeatherObserver>emptyList());
        active.tick(paused, Collections.<WeatherObserver>emptyList(), 600.0D);
        assertTrue(
            "absent observers must not invent hazards",
            active.activeHazards()
                .isEmpty());
        assertTrue(
            "absent observers must not invent warnings",
            active.activeWarnings()
                .isEmpty());
        assertTrue(
            active.verificationForecasts()
                .isEmpty());
        for (ObservedHazard hazard : active.hazards()) {
            assertFalse(hazard.isActiveAt(active.timeSeconds()));
        }
    }

    @Test
    public void hazardsWithoutWarningsProvideEvidenceButSkipUnconfiguredWarningMisses() {
        AtmosphericRuntime runtime = runtime();
        runtime.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        WeatherMonitorRuntime monitors = new WeatherMonitorRuntime(hazards(), WarningConfig.defaults(), verification());
        List<WeatherObserver> observers = Collections.singletonList(new WeatherObserver(0.0D, 0.0D));
        runtime.advance(1.0D, observers);
        monitors.tick(runtime, observers, 600.0D);
        assertTrue(
            "hazards should still be observed when warnings are disabled",
            !monitors.activeHazards()
                .isEmpty());
        assertTrue(
            "verification forecasts should still record when warnings are disabled",
            monitors.verificationSummary().forecastRecords > 0);
        assertTrue(
            monitors.warnings()
                .isEmpty());
        assertEquals(
            "warnings-disabled configuration must not report unconfigured warning misses",
            0,
            monitors.verificationSummary().warningMisses);
    }

    @Test
    public void m63ePredictiveWarningsUseObserverPositionNotWorldOrigin() {
        AtmosphericRuntime runtime = runtime();
        runtime.spawnMatureStorm(StormMode.SUPERCELL, 4000.0D, 4000.0D);
        List<WeatherObserver> observers = Collections.singletonList(new WeatherObserver(4000.0D, 4000.0D));
        WeatherMonitorRuntime monitors = new WeatherMonitorRuntime(
            HazardConfig.defaults(),
            WarningConfig.defaults(),
            VerificationConfig.defaults(),
            EnsembleForecastConfig.builder()
                .enabled(true)
                .forecastRecordIntervalSeconds(5.0D)
                .horizonSeconds(600.0D)
                .build(),
            AssimilationConfig.builder()
                .enabled(true)
                .assimilationIntervalSeconds(5.0D)
                .build(),
            ReturnPeriodConfig.builder()
                .enabled(true)
                .minSamples(4)
                .calibrationRecordIntervalSeconds(5.0D)
                .build(),
            PredictiveWarningConfig.builder()
                .enabled(true)
                .minProbability01(0.2D)
                .minConfidence01(0.2D)
                .build(),
            42L);
        runtime.advance(1.0D, observers);
        monitors.tick(runtime, observers, 600.0D);
        assertTrue(
            "predictive warnings should use the actual observer position",
            monitors.m63eRuntime()
                .predictiveMonitor()
                .issueCount() >= 1);
    }

    @Test
    public void monitorSnapshotsRoundTripThroughRuntimeOwner() {
        AtmosphericRuntime runtime = runtime();
        runtime.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        List<WeatherObserver> observers = Collections.singletonList(new WeatherObserver(0.0D, 0.0D));
        WeatherMonitorRuntime original = new WeatherMonitorRuntime(hazards(), warnings(), verification());
        runtime.advance(1.0D, observers);
        original.tick(runtime, observers, 600.0D);
        WeatherMonitorRuntime restored = new WeatherMonitorRuntime(hazards(), warnings(), verification());
        restored.restoreHazards(original.hazardSnapshot());
        restored.restoreWarnings(original.warningSnapshot());
        restored.restoreVerification(original.verificationSnapshot());
        assertEquals(original.timeSeconds(), restored.timeSeconds(), 0.0D);
        assertEquals(
            original.hazards()
                .size(),
            restored.hazards()
                .size());
        assertEquals(
            original.warnings()
                .size(),
            restored.warnings()
                .size());
        assertEquals(
            original.verificationForecasts()
                .size(),
            restored.verificationForecasts()
                .size());
        assertEquals(original.verificationSummary().forecastRecords, restored.verificationSummary().forecastRecords);
        restored.reset();
        assertTrue(
            restored.hazards()
                .isEmpty());
        assertTrue(
            restored.warnings()
                .isEmpty());
        assertTrue(
            restored.verificationForecasts()
                .isEmpty());
    }
}
