package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

public class ForecastAssimilationRuntimeTest {

    private static StormTrack track(long id, double x, double z) {
        return new StormTrack(
            id,
            x,
            z,
            -16.0D,
            3.0D,
            350.0D,
            0.9F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            3600.0D,
            0.75F,
            true);
    }

    private static ForecastAssimilationRuntime runtime(boolean enabled, long seed) {
        return new ForecastAssimilationRuntime(
            EnsembleForecastConfig.builder()
                .enabled(enabled)
                .memberCount(12)
                .horizonSeconds(600.0D)
                .forecastRecordIntervalSeconds(5.0D)
                .build(),
            AssimilationConfig.builder()
                .enabled(enabled)
                .assimilationIntervalSeconds(5.0D)
                .build(),
            ReturnPeriodConfig.builder()
                .enabled(enabled)
                .minSamples(4)
                .calibrationRecordIntervalSeconds(5.0D)
                .build(),
            PredictiveWarningConfig.builder()
                .enabled(enabled)
                .minProbability01(0.2D)
                .minConfidence01(0.2D)
                .issueCooldownSeconds(5.0D)
                .updateCooldownSeconds(5.0D)
                .warningDurationSeconds(60.0D)
                .build(),
            seed);
    }

    @Test
    public void runtimeExercisesEnsembleAssimilationSelfClimatologyVerificationAndPredictiveWarnings() {
        ForecastAssimilationRuntime runtime = runtime(true, 31415L);
        List<StormTrack> tracks = Collections.singletonList(track(7L, 450.0D, 0.0D));
        for (int i = 0; i < 14; i++) {
            runtime.tick(i * 5.0D, tracks);
        }
        assertFalse(
            runtime.lastForecasts()
                .isEmpty());
        EnsembleForecast forecast = runtime.lastForecasts()
            .get(0);
        assertTrue(forecast.enabled);
        assertEquals(12, forecast.memberCount);
        assertTrue(
            runtime.ensembleModel()
                .generationCount() == 14L);
        assertTrue(
            runtime.assimilationCycle()
                .updateCount() >= 2L);
        assertTrue(
            runtime.assimilationCycle()
                .acceptedCount() >= 1L);
        assertTrue(
            runtime.assimilationCycle()
                .isAssimilated());
        assertTrue(
            runtime.observationProvider()
                .synthetic());
        assertEquals(
            SyntheticModelObservationProvider.SOURCE,
            runtime.observationProvider()
                .sourceName());
        assertTrue(
            runtime.climatology()
                .summary().sampleCount > 0);
        ProbabilisticForecastVerifier.Summary ver = runtime.verifier()
            .summary();
        assertTrue(ver.recordCount >= 1);
        assertTrue(ver.resolvedCount >= 1);
        assertTrue(ver.brierScore >= 0.0D && ver.brierScore <= 1.0D);
        assertTrue(ver.crpsScore >= 0.0D && ver.crpsScore <= 1.0D);
        assertTrue(ver.meanCalibrationError >= 0.0D && ver.meanCalibrationError <= 1.0D);
        assertFalse(ver.reliability.isEmpty());
        assertTrue(
            runtime.predictiveMonitor()
                .issueCount() >= 1);
        assertTrue(
            runtime.predictiveMonitor()
                .activeWarnings(65.0D)
                .size() >= 1);
        for (PredictiveWarning warning : runtime.predictiveMonitor()
            .warnings()) {
            assertTrue(warning.type != HazardType.TORNADO);
        }

        ForecastAssimilationRuntime repeat = runtime(true, 31415L);
        for (int i = 0; i < 14; i++) repeat.tick(i * 5.0D, tracks);
        assertEquals(
            runtime.ensembleModel()
                .generationCount(),
            repeat.ensembleModel()
                .generationCount());
        assertEquals(
            runtime.ensembleModel()
                .lastForecast().positionSpreadMeters,
            repeat.ensembleModel()
                .lastForecast().positionSpreadMeters,
            0.0D);
        assertEquals(
            runtime.assimilationCycle()
                .acceptedCount(),
            repeat.assimilationCycle()
                .acceptedCount());
        assertEquals(
            runtime.verifier()
                .summary().brierScore,
            repeat.verifier()
                .summary().brierScore,
            1.0E-12D);
        assertEquals(
            runtime.predictiveMonitor()
                .issueCount(),
            repeat.predictiveMonitor()
                .issueCount());

        ForecastAssimilationRuntime.Snapshot snap = runtime.snapshot();
        ForecastAssimilationRuntime restored = runtime(true, 999L);
        restored.restore(snap);
        assertEquals(
            runtime.ensembleModel()
                .generationCount(),
            restored.ensembleModel()
                .generationCount());
        assertEquals(
            runtime.assimilationCycle()
                .covariance01(),
            restored.assimilationCycle()
                .covariance01(),
            1.0E-12D);
        assertEquals(
            runtime.assimilationCycle()
                .acceptedCount(),
            restored.assimilationCycle()
                .acceptedCount());
        assertEquals(
            runtime.climatology()
                .summary().mean01,
            restored.climatology()
                .summary().mean01,
            1.0E-12D);
        assertEquals(
            runtime.verifier()
                .summary().resolvedCount,
            restored.verifier()
                .summary().resolvedCount);
        assertEquals(
            runtime.predictiveMonitor()
                .issueCount(),
            restored.predictiveMonitor()
                .issueCount());
    }

    @Test
    public void observerPositionDrivesEnsembleImpactProbabilityAndPredictiveWarnings() {
        List<StormTrack> tracks = Collections.singletonList(track(42L, 1000.0D, 1000.0D));
        ForecastAssimilationRuntime atOrigin = runtime(true, 31415L);
        atOrigin.tick(0.0D, tracks);
        assertEquals(
            0,
            atOrigin.predictiveMonitor()
                .issueCount());

        ForecastAssimilationRuntime atObserver = runtime(true, 31415L);
        atObserver.tick(0.0D, tracks, 1000.0D, 1000.0D);
        EnsembleForecast forecast = atObserver.lastForecasts()
            .get(0);
        assertTrue(forecast.impactProbability01 >= 0.5D);
        assertTrue(
            atObserver.predictiveMonitor()
                .issueCount() >= 1);
        assertEquals(
            1,
            atObserver.predictiveMonitor()
                .activeWarnings(0.0D)
                .size());
    }

    @Test
    public void observerMovementRegeneratesForecastsBeforeTheNormalInterval() {
        ForecastAssimilationRuntime runtime = runtime(true, 31415L);
        List<StormTrack> tracks = Collections.singletonList(track(42L, 1000.0D, 1000.0D));
        runtime.tick(0.0D, tracks);
        assertEquals(
            0,
            runtime.predictiveMonitor()
                .issueCount());
        runtime.tick(1.0D, tracks, 1000.0D, 1000.0D);
        assertEquals(
            1,
            runtime.predictiveMonitor()
                .issueCount());
        assertEquals(
            1.0D,
            runtime.lastForecasts()
                .get(0).issuedAtSeconds,
            1.0E-9D);
    }

    @Test
    public void hugeObserverCoordinatesStayFinite() {
        StormTrack stationary = new StormTrack(
            9L,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            350.0D,
            0.9F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            3600.0D,
            0.75F,
            true);
        ForecastAssimilationRuntime runtime = runtime(true, 31415L);
        runtime.tick(0.0D, Collections.singletonList(stationary), Double.MAX_VALUE, 0.0D);
        EnsembleForecast forecast = runtime.lastForecasts()
            .get(0);
        assertTrue(Double.isFinite(forecast.meanRangeBlocks));
        assertTrue(Double.isFinite(forecast.positionSpreadMeters));
        assertTrue(Double.isFinite(forecast.impactProbability01));
    }

    @Test
    public void disabledRuntimeLeavesAllM63eStateNeutralAndEmpty() {
        ForecastAssimilationRuntime runtime = runtime(false, 7L);
        runtime.tick(0.0D, Collections.singletonList(track(1L, 300.0D, 0.0D)));
        runtime.tick(60.0D, Collections.singletonList(track(1L, 300.0D, 0.0D)));
        assertEquals(
            0L,
            runtime.ensembleModel()
                .generationCount());
        assertTrue(
            runtime.ensembleModel()
                .lastForecast() == null
                || !runtime.ensembleModel()
                    .lastForecast().enabled);
        assertEquals(
            0L,
            runtime.assimilationCycle()
                .updateCount());
        assertFalse(
            runtime.assimilationCycle()
                .isAssimilated());
        assertEquals(
            0,
            runtime.climatology()
                .summary().sampleCount);
        assertEquals(
            0,
            runtime.verifier()
                .summary().recordCount);
        assertTrue(
            runtime.predictiveMonitor()
                .warnings()
                .isEmpty());
        assertTrue(runtime.snapshot().ensemble != null);
        assertFalse(runtime.snapshot().ensemble.enabled);
        assertEquals(0L, runtime.snapshot().assimilation.updateCount);
    }
}
