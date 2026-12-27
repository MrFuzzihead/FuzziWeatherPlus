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

public class AssimilationCycleTest {

    private static StormTrack track(long id, double x, double z) {
        return new StormTrack(
            id,
            x,
            z,
            -10.0D,
            2.0D,
            300.0D,
            0.7F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            1800.0D,
            0.5F,
            true);
    }

    private static AssimilationConfig config() {
        return AssimilationConfig.builder()
            .enabled(true)
            .observationWeight(0.5D)
            .maxInnovationMeters(200.0D)
            .maxVelocityInnovationMps(5.0D)
            .maxEnvironmentInnovation(0.5D)
            .initialCovariance01(0.8D)
            .covarianceFloor01(0.05D)
            .covarianceCeiling01(1.0D)
            .assimilationIntervalSeconds(5.0D)
            .build();
    }

    @Test
    public void disabledAssimilationIsNeutralAndDoesNotAdvance() {
        AssimilationCycle cycle = new AssimilationCycle(AssimilationConfig.defaults());
        AssimilationCycle.Update update = cycle.update(
            10.0D,
            Collections.singletonList(track(1L, 0.0D, 0.0D)),
            Collections.singletonList(
                ObservationSample.storm(1L, 10.0D, 1L, 10.0D, 0.0D, 0.0D, 0.0D, 300.0D, 0.7F, 0.9F, true, "test")));
        assertFalse(update.enabled);
        assertFalse(update.accepted);
        assertEquals(0L, cycle.updateCount());
        assertEquals(0.6D, cycle.covariance01(), 0.0D);
    }

    @Test
    public void syntheticProviderIsDeterministicSyntheticAndAssimilationUpdatesBoundedState() {
        SyntheticModelObservationProvider provider = new SyntheticModelObservationProvider(42L);
        assertTrue(provider.synthetic());
        assertEquals(SyntheticModelObservationProvider.SOURCE, provider.sourceName());
        List<StormTrack> tracks = Collections.singletonList(track(5L, 100.0D, 50.0D));
        List<ObservationSample> first = provider.observe(30.0D, tracks);
        List<ObservationSample> repeat = provider.observe(30.0D, tracks);
        assertEquals(first.size(), repeat.size());
        assertEquals(first.get(0).x, repeat.get(0).x, 0.0D);
        assertEquals(first.get(0).z, repeat.get(0).z, 0.0D);
        assertTrue(first.size() >= 2);
        assertTrue(
            first.get(1)
                .hasEnvironmentState());

        AssimilationCycle cycle = new AssimilationCycle(config());
        AssimilationCycle.Update update = cycle.update(30.0D, tracks, first);
        assertTrue(update.enabled);
        assertTrue(update.accepted);
        assertFalse(update.rejected);
        assertTrue(update.covariance01 >= 0.05D && update.covariance01 <= 1.0D);
        assertTrue(update.covariance01 < 0.8D);
        assertTrue(update.spread01 >= 0.0D && update.spread01 <= 1.0D);
        assertTrue(update.gain01 > 0.0D && update.gain01 <= 0.95D);
        assertTrue(update.innovationMeters <= config().maxInnovationMeters + 1.0E-9D);
        assertTrue(update.innovationMps <= config().maxVelocityInnovationMps + 1.0E-9D);
        assertTrue(
            Math.hypot(update.analyzedX - 100.0D, update.analyzedZ - 50.0D) <= config().maxInnovationMeters + 1.0E-9D);
        assertTrue(update.analyzedTemperatureAnomalyC >= -8.0D && update.analyzedTemperatureAnomalyC <= 8.0D);
        assertTrue(update.analyzedMoistureAnomaly01 >= -1.0D && update.analyzedMoistureAnomaly01 <= 1.0D);
        assertTrue(update.analyzedPressureAnomalyHpa >= -25.0D && update.analyzedPressureAnomalyHpa <= 25.0D);
        assertEquals(1L, cycle.acceptedCount());
        assertEquals(0L, cycle.rejectedCount());
        assertEquals(1L, cycle.updateCount());
        assertTrue(Double.isFinite(cycle.meanInnovationMeters()));

        AssimilationCycle.Snapshot snap = cycle.snapshot();
        AssimilationCycle restored = new AssimilationCycle(config());
        restored.restore(snap);
        assertEquals(cycle.covariance01(), restored.covariance01(), 1.0E-12D);
        assertEquals(cycle.updateCount(), restored.updateCount());
        assertEquals(cycle.acceptedCount(), restored.acceptedCount());
        assertEquals(cycle.currentUpdate().analyzedX, restored.currentUpdate().analyzedX, 1.0E-12D);
        assertEquals(
            cycle.currentUpdate().analyzedMoistureAnomaly01,
            restored.currentUpdate().analyzedMoistureAnomaly01,
            1.0E-12D);
    }

    @Test
    public void oversizedInnovationIsRejectedWithoutMutatingAnalysisAndCovarianceGrowsThenStaysBounded() {
        AssimilationCycle cycle = new AssimilationCycle(config());
        cycle.update(
            0.0D,
            Collections.singletonList(track(1L, 0.0D, 0.0D)),
            Collections.singletonList(ObservationSample.environment(1L, 0.0D, 0.4D, 0.2D, 1.0D, 0.9F, true, "test")));
        AssimilationCycle.Update acceptedEnv = cycle.currentUpdate();
        assertTrue(acceptedEnv.accepted);
        AssimilationCycle.Update rejected = cycle.update(
            5.0D,
            Collections.singletonList(track(1L, 0.0D, 0.0D)),
            Collections.singletonList(
                ObservationSample.storm(2L, 5.0D, 1L, 1000.0D, 0.0D, 50.0D, 0.0D, 300.0D, 0.7F, 0.95F, true, "test")));
        assertTrue(rejected.enabled);
        assertFalse(rejected.accepted);
        assertTrue(rejected.rejected);
        assertEquals(1L, cycle.acceptedCount());
        assertEquals(1L, cycle.rejectedCount());
        assertEquals(acceptedEnv.analyzedX, rejected.analyzedX, 0.0D);
        assertTrue(
            cycle.covariance01() >= config().covarianceFloor01 && cycle.covariance01() <= config().covarianceCeiling01);
    }
}
