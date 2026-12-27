package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

/** Bounded performance guard for M6.3e ensemble + assimilation + verification + predictive warning runtime. */
public class M63ePerformanceTest {

    @Test(timeout = 30000L)
    public void ensembleAssimilationVerificationRuntimeStaysInsideBoundedBudget() {
        ForecastAssimilationRuntime runtime = new ForecastAssimilationRuntime(
            EnsembleForecastConfig.builder()
                .enabled(true)
                .memberCount(32)
                .horizonSeconds(1800.0D)
                .forecastRecordIntervalSeconds(2.0D)
                .build(),
            AssimilationConfig.builder()
                .enabled(true)
                .assimilationIntervalSeconds(2.0D)
                .build(),
            ReturnPeriodConfig.builder()
                .enabled(true)
                .minSamples(8)
                .maxSamples(256)
                .calibrationRecordIntervalSeconds(2.0D)
                .reliabilityBins(5)
                .build(),
            PredictiveWarningConfig.builder()
                .enabled(true)
                .build(),
            2026L);
        List<StormTrack> tracks = Arrays.asList(
            new StormTrack(
                1L,
                500.0D,
                0.0D,
                -16.0D,
                3.0D,
                350.0D,
                0.9F,
                StormMode.SUPERCELL,
                LifecycleStage.MATURE,
                PrecipitationType.RAIN,
                3600.0D,
                0.75F,
                true),
            new StormTrack(
                2L,
                900.0D,
                200.0D,
                -14.0D,
                -2.0D,
                300.0D,
                0.8F,
                StormMode.BOW_ECHO,
                LifecycleStage.MATURE,
                PrecipitationType.RAIN,
                3600.0D,
                0.65F,
                true),
            new StormTrack(
                3L,
                1200.0D,
                -300.0D,
                -12.0D,
                1.0D,
                500.0D,
                0.7F,
                StormMode.MCS,
                LifecycleStage.MATURE,
                PrecipitationType.RAIN,
                3600.0D,
                0.6F,
                true));
        long start = System.nanoTime();
        for (int i = 0; i < 300; i++) runtime.tick(i * 2.0D, tracks);
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        assertTrue("300 M6.3e runtime ticks took " + elapsedMs + "ms", elapsedMs < 15_000L);
        assertTrue(
            runtime.ensembleModel()
                .generationCount() == 900L);
        assertTrue(
            runtime.assimilationCycle()
                .updateCount() >= 1L);
        assertTrue(
            runtime.climatology()
                .summary().sampleCount > 0);
        assertTrue(
            runtime.verifier()
                .summary().recordCount > 0);
        assertTrue(
            runtime.predictiveMonitor()
                .issueCount() > 0);
        assertTrue(
            Double.isFinite(
                runtime.verifier()
                    .summary().brierScore));
    }
}
