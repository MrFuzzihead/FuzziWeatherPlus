package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;

import org.junit.Test;

public class WarningMonitorTest {

    private static ObservedHazard hazard(long id, double x, double z, double intensity, HazardSeverity severity,
        double observedAt, double expiresAt, long stormId) {
        return new ObservedHazard(
            id,
            HazardType.DOWNBURST_WIND,
            severity,
            intensity,
            x,
            z,
            x - 50.0D,
            z,
            x + 50.0D,
            z,
            100.0D,
            100.0D,
            0.0D,
            observedAt,
            observedAt,
            expiresAt,
            true,
            stormId,
            -1L);
    }

    private static WarningConfig config(double issueCooldown, double updateCooldown, double duration) {
        return WarningConfig.builder()
            .enabled(true)
            .issueCooldownSeconds(issueCooldown)
            .updateCooldownSeconds(updateCooldown)
            .warningDurationSeconds(duration)
            .minIntensity01(0.2D)
            .minConfidence01(0.4D)
            .build();
    }

    @Test
    public void warningLifecycleIssuesUpdatesAndExpiresFromObservedHazard() {
        WarningMonitor monitor = new WarningMonitor(config(30.0D, 5.0D, 20.0D));
        ObservedHazard active = hazard(1L, 0.0D, 0.0D, 0.85D, HazardSeverity.SEVERE, 0.0D, 100.0D, 11L);
        monitor.update(0.0D, Collections.singletonList(active));
        assertEquals(1, monitor.issueCount());
        assertEquals(0, monitor.updateCount());
        assertEquals(0, monitor.expireCount());
        WarningAlert issued = monitor.warnings()
            .get(0);
        assertEquals(WarningState.ISSUED, issued.state);
        assertTrue(issued.active);
        assertTrue(issued.issuedAtSeconds == 0.0D);
        assertTrue(issued.expiresAtSeconds >= 20.0D);
        assertTrue(issued.polygonX.length >= 4 && issued.polygonZ.length == issued.polygonX.length);
        assertTrue(issued.coversPoint(0.0D, 0.0D));
        assertTrue(issued.radiusMeters >= 100.0D);
        assertTrue(issued.confidence01 >= 0.4D && issued.confidence01 <= 1.0D);
        assertTrue(issued.summary.contains("downburst_wind"));

        // Inside update cooldown: no update yet.
        monitor.update(3.0D, Collections.singletonList(active));
        assertEquals(0, monitor.updateCount());
        assertEquals(
            WarningState.ISSUED,
            monitor.warnings()
                .get(0).state);

        // After update cooldown: warning updates while observed hazard persists.
        monitor.update(6.0D, Collections.singletonList(active));
        assertEquals(1, monitor.updateCount());
        WarningAlert updated = monitor.warnings()
            .get(0);
        assertEquals(WarningState.UPDATED, updated.state);
        assertEquals(1, updated.transitions);
        assertEquals(updated.id, issued.id);
        assertEquals(updated.issuedAtSeconds, issued.issuedAtSeconds, 0.0D);
        assertEquals(updated.updatedAtSeconds, 6.0D, 0.0D);

        // Hazard disappears; warning expires after its validity window.
        monitor.update(27.0D, Collections.<ObservedHazard>emptyList());
        assertEquals(1, monitor.expireCount());
        WarningAlert expired = monitor.warnings()
            .get(0);
        assertEquals(WarningState.EXPIRED, expired.state);
        assertFalse(expired.active);
        assertEquals(0, monitor.activeCount(27.0D));
    }

    @Test
    public void issueCooldownPreventsSpamButAllowsReissueAfterCooldown() {
        WarningMonitor monitor = new WarningMonitor(config(60.0D, 5.0D, 10.0D));
        ObservedHazard active = hazard(2L, 0.0D, 0.0D, 0.9D, HazardSeverity.SEVERE, 0.0D, 200.0D, 12L);
        monitor.update(0.0D, Collections.singletonList(active));
        assertEquals(1, monitor.issueCount());
        // Warning expires at t>10; cooldown (60s) blocks a new warning for the same source.
        monitor.update(15.0D, Collections.singletonList(active));
        assertEquals(1, monitor.issueCount());
        assertEquals(1, monitor.expireCount());
        assertEquals(0, monitor.activeCount(15.0D));
        monitor.update(50.0D, Collections.singletonList(active));
        assertEquals(1, monitor.issueCount());
        monitor.update(61.0D, Collections.singletonList(active));
        assertEquals(2, monitor.issueCount());
        assertEquals(1, monitor.activeCount(61.0D));
        assertEquals(
            WarningState.ISSUED,
            monitor.warnings()
                .get(
                    monitor.warnings()
                        .size() - 1).state);
    }

    @Test
    public void lowIntensityInactiveOrPausedHazardsDoNotIssueWarnings() {
        WarningMonitor monitor = new WarningMonitor(config(30.0D, 10.0D, 60.0D));
        ObservedHazard weak = hazard(3L, 0.0D, 0.0D, 0.1D, HazardSeverity.MINOR, 0.0D, 100.0D, 13L);
        monitor.update(0.0D, Collections.singletonList(weak));
        assertEquals(0, monitor.issueCount());
        assertEquals(
            0,
            monitor.warnings()
                .size());
        ObservedHazard inactive = new ObservedHazard(
            4L,
            HazardType.HAIL,
            HazardSeverity.SEVERE,
            0.9D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            10.0D,
            0.0D,
            100.0D,
            10.0D,
            0.0D,
            0.0D,
            0.0D,
            100.0D,
            false,
            14L,
            -1L);
        monitor.update(1.0D, Collections.singletonList(inactive));
        assertEquals(0, monitor.issueCount());
        monitor.update(2.0D, Collections.<ObservedHazard>emptyList());
        assertEquals(0, monitor.issueCount());
    }

    @Test
    public void warningSnapshotRoundTripsAndRejectsMalformedState() {
        WarningMonitor monitor = new WarningMonitor(config(30.0D, 5.0D, 30.0D));
        ObservedHazard active = hazard(5L, 10.0D, -10.0D, 0.8D, HazardSeverity.SEVERE, 0.0D, 100.0D, 15L);
        monitor.update(0.0D, Collections.singletonList(active));
        monitor.update(8.0D, Collections.singletonList(active));
        WarningMonitor.Snapshot snapshot = monitor.snapshot();
        WarningMonitor restored = new WarningMonitor(config(30.0D, 5.0D, 30.0D));
        restored.restore(snapshot);
        assertEquals(monitor.issueCount(), restored.issueCount());
        assertEquals(monitor.updateCount(), restored.updateCount());
        assertEquals(
            monitor.warnings()
                .size(),
            restored.warnings()
                .size());
        assertEquals(
            monitor.warnings()
                .get(0).state,
            restored.warnings()
                .get(0).state);
        assertEquals(
            monitor.warnings()
                .get(0).radiusMeters,
            restored.warnings()
                .get(0).radiusMeters,
            0.0D);
        assertTrue(
            restored.activeWarnings(8.0D)
                .size() == 1);
        // Restored cooldown state still blocks spam for same source.
        restored.update(14.0D, Collections.singletonList(active));
        assertEquals(1, restored.issueCount());
        assertEquals(2, restored.updateCount());
        int keptWarnings = restored.warnings()
            .size();
        double keptTime = restored.timeSeconds();
        try {
            restored.restore(
                new WarningMonitor.Snapshot(
                    99.0D,
                    9L,
                    0,
                    0,
                    0,
                    java.util.Arrays.asList(
                        restored.warnings()
                            .get(0),
                        null),
                    Collections.<String, Double>emptyMap()));
            fail("expected null warning entry rejection");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        assertEquals(
            "failed restore must not mutate previous warnings",
            keptWarnings,
            restored.warnings()
                .size());
        assertEquals(keptTime, restored.timeSeconds(), 0.0D);
        try {
            restored.restore(
                new WarningMonitor.Snapshot(
                    Double.NaN,
                    1L,
                    0,
                    0,
                    0,
                    Collections.<WarningAlert>emptyList(),
                    Collections.<String, Double>emptyMap()));
            fail("expected non-finite warning snapshot rejection");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        try {
            restored
                .restore(new WarningMonitor.Snapshot(0.0D, 1L, 0, 0, 0, null, Collections.<String, Double>emptyMap()));
            fail("expected null warning list rejection");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }
}
