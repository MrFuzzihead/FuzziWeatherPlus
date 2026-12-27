package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

public class PredictiveWarningMonitorTest {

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

    private static PredictiveWarningConfig config() {
        return PredictiveWarningConfig.builder()
            .enabled(true)
            .minProbability01(0.2D)
            .minConfidence01(0.2D)
            .issueCooldownSeconds(30.0D)
            .updateCooldownSeconds(10.0D)
            .warningDurationSeconds(60.0D)
            .maxLeadSeconds(900.0D)
            .maxWarnings(4)
            .build();
    }

    private static EnsembleForecast forecast(long stormId) {
        EnsembleForecastModel model = new EnsembleForecastModel(
            EnsembleForecastConfig.builder()
                .enabled(true)
                .memberCount(12)
                .horizonSeconds(600.0D)
                .build(),
            55L);
        return model.forecast(track(stormId, 450.0D, 0.0D), 0.0D, 0.0D, 0.0D, 600.0D);
    }

    @Test
    public void predictiveWarningsIssueUpdateExpireWithCooldownsBoundsAndNoTornadoPrediction() {
        PredictiveWarningMonitor monitor = new PredictiveWarningMonitor(config());
        EnsembleForecast f = forecast(1L);
        assertTrue(f.impactProbability01 >= 0.2D);
        monitor.update(0.0D, Collections.singletonList(f));
        assertEquals(1, monitor.issueCount());
        assertEquals(
            1,
            monitor.activeWarnings(0.0D)
                .size());
        PredictiveWarning issued = monitor.warnings()
            .get(0);
        assertTrue(issued.type != HazardType.TORNADO);
        assertTrue(issued.probability01 >= 0.2D && issued.probability01 <= 1.0D);
        assertTrue(issued.confidence01 >= 0.2D && issued.confidence01 <= 1.0D);
        assertTrue(issued.leadTimeSeconds >= 0.0D && issued.leadTimeSeconds <= 900.0D);
        assertTrue(issued.expiresAtSeconds >= 60.0D);
        assertTrue(issued.summary.contains("no future tornado prediction"));
        assertTrue(monitor.updateCount() == 0);

        // Cooldown suppresses duplicate issue.
        monitor.update(5.0D, Collections.singletonList(f));
        assertEquals(1, monitor.issueCount());
        assertEquals(0, monitor.updateCount());

        monitor.update(15.0D, Collections.singletonList(f));
        assertEquals(1, monitor.updateCount());
        assertEquals(
            WarningState.UPDATED,
            monitor.warnings()
                .get(0).state);

        // Expire after warning expiry and allow a new issue after cooldown.
        monitor.update(500.0D, Collections.<EnsembleForecast>emptyList());
        assertEquals(1, monitor.expireCount());
        assertEquals(
            0,
            monitor.activeWarnings(500.0D)
                .size());
        assertEquals(
            WarningState.EXPIRED,
            monitor.warnings()
                .get(0).state);

        // Multiple storms are bounded by maxWarnings.
        monitor
            .update(600.0D, Arrays.asList(forecast(10L), forecast(11L), forecast(12L), forecast(13L), forecast(14L)));
        assertTrue(
            monitor.warnings()
                .size() <= 4);

        PredictiveWarningMonitor.Snapshot snap = monitor.snapshot();
        PredictiveWarningMonitor restored = new PredictiveWarningMonitor(config());
        restored.restore(snap);
        assertEquals(monitor.issueCount(), restored.issueCount());
        assertEquals(monitor.updateCount(), restored.updateCount());
        assertEquals(monitor.expireCount(), restored.expireCount());
        assertTrue(
            restored.warnings()
                .size() <= 4);
    }

    @Test
    public void disabledPredictiveMonitorIsNoOpAndTornadoNeverEmitted() {
        PredictiveWarningMonitor disabled = new PredictiveWarningMonitor(PredictiveWarningConfig.defaults());
        disabled.update(0.0D, Collections.singletonList(forecast(2L)));
        assertTrue(
            disabled.warnings()
                .isEmpty());
        assertEquals(0, disabled.issueCount());
        PredictiveWarningMonitor monitor = new PredictiveWarningMonitor(config());
        monitor.update(0.0D, Collections.singletonList(forecast(3L)));
        assertFalse(
            monitor.warnings()
                .isEmpty());
        for (PredictiveWarning warning : monitor.warnings()) assertTrue(warning.type != HazardType.TORNADO);
    }
}
