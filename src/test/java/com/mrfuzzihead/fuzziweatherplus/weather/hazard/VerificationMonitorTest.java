package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;

public class VerificationMonitorTest {

    private static WeatherSimulation simulation() {
        SimulationConfig simConfig = SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .maxStepSeconds(1.0D)
            .build();
        return new WeatherSimulation(42L, simConfig, new ConstantStormEnvironment(4.0D, 0.0D, 0.9D, 0.7D, 0.8D));
    }

    private static VerificationConfig config() {
        return VerificationConfig.builder()
            .enabled(true)
            .arrivalToleranceSeconds(0.0D)
            .etaToleranceSeconds(0.0D)
            .rangeToleranceMeters(0.0D)
            .build();
    }

    private static StormTrack track(long id, double x, double z, double vx, double vz, double radius,
        boolean simulated) {
        return new StormTrack(
            id,
            x,
            z,
            vx,
            vz,
            radius,
            0.8F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            1200.0D,
            0.8F,
            simulated);
    }

    private static ObservedHazard hazard(long id, HazardType type, double x, double z, double intensity,
        double observed, double expires, long stormId) {
        return new ObservedHazard(
            id,
            type,
            HazardSeverity.SEVERE,
            intensity,
            x,
            z,
            x,
            z,
            x,
            z,
            100.0D,
            0.0D,
            0.0D,
            observed,
            observed,
            expires,
            true,
            stormId,
            -1L);
    }

    private static WarningAlert warning(long id, HazardType type, double x, double z, double radius, double confidence,
        double issued, double expires) {
        return new WarningAlert(
            1L,
            type,
            HazardSeverity.SEVERE,
            WarningState.ISSUED,
            confidence,
            x,
            z,
            radius,
            null,
            null,
            issued,
            issued,
            expires,
            true,
            id,
            id,
            -1L,
            0,
            "synthetic warning");
    }

    @Test
    public void forecastArrivalResolvesHitWithLeadEtaRangeAndBrierMetrics() {
        VerificationMonitor monitor = new VerificationMonitor(config());
        WeatherSimulation sim = simulation();
        Storm storm = sim.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        StormTrack track = StormTrackFactory.fromStorm(storm);
        VerificationMonitor.ForecastRecord initial = monitor.recordForecast(track, 0.0D, 0.0D, 0.0D, 600.0D);
        assertTrue(initial != null);
        assertFalse(initial.resolved);
        assertEquals(ForecastBasis.NOWCAST, initial.basis);
        assertTrue(initial.etaSeconds >= 0.0D);
        assertEquals(
            1,
            monitor.forecastRecords()
                .size());
        monitor.observe(
            10.0D,
            0.0D,
            0.0D,
            sim.field()
                .storms(),
            Collections.<ObservedHazard>emptyList());
        VerificationMonitor.ForecastRecord resolved = monitor.forecastRecords()
            .get(0);
        assertTrue(resolved.resolved);
        assertEquals(VerificationMonitor.OUTCOME_HIT, resolved.outcome);
        assertEquals(10.0D, resolved.observedArrivalSeconds, 0.0D);
        assertEquals(10.0D, resolved.leadTimeSeconds, 0.0D);
        assertEquals(10.0D - initial.etaSeconds, resolved.etaErrorSeconds, 0.0D);
        assertEquals(0.0D, resolved.rangeErrorMeters, 0.0D);
        assertEquals((initial.confidence01 - 1.0D) * (initial.confidence01 - 1.0D), resolved.brierComponent, 1.0E-9D);
        VerificationSummary summary = monitor.summary();
        assertEquals(1, summary.forecastRecords);
        assertEquals(1, summary.forecastResolved);
        assertEquals(1, summary.forecastHits);
        assertEquals(0, summary.forecastFalseAlarms);
        assertEquals(0, summary.forecastMisses);
        assertEquals(1.0D, summary.forecastHitRate, 0.0D);
        assertEquals(0.0D, summary.forecastFalseAlarmRate, 0.0D);
        assertTrue(Double.isFinite(summary.forecastBrierScore));
        assertEquals(10.0D, summary.meanLeadTimeSeconds, 0.0D);
        assertTrue(Double.isFinite(summary.meanAbsoluteEtaErrorSeconds));
        assertEquals(0.0D, summary.meanAbsoluteRangeErrorMeters, 0.0D);
    }

    @Test
    public void predictedNowcastThatNeverArrivesIsFalseAlarm() {
        VerificationMonitor monitor = new VerificationMonitor(config());
        StormTrack approaching = track(11L, -1000.0D, 0.0D, 3.0D, 0.0D, 100.0D, true);
        VerificationMonitor.ForecastRecord record = monitor.recordForecast(approaching, 0.0D, 0.0D, 0.0D, 600.0D);
        assertEquals(ForecastBasis.NOWCAST, record.basis);
        assertTrue(record.etaSeconds > 0.0D);
        monitor.observe(601.0D, 0.0D, 0.0D, Collections.<Storm>emptyList(), Collections.<ObservedHazard>emptyList());
        VerificationMonitor.ForecastRecord resolved = monitor.forecastRecords()
            .get(0);
        assertTrue(resolved.resolved);
        assertEquals(VerificationMonitor.OUTCOME_FALSE_ALARM, resolved.outcome);
        assertEquals(record.confidence01 * record.confidence01, resolved.brierComponent, 1.0E-9D);
        VerificationSummary summary = monitor.summary();
        assertEquals(1, summary.forecastFalseAlarms);
        assertEquals(0, summary.forecastHits);
        assertEquals(0.0D, summary.forecastHitRate, 0.0D);
        assertEquals(1.0D, summary.forecastFalseAlarmRate, 0.0D);
        assertTrue(Double.isNaN(summary.meanAbsoluteEtaErrorSeconds));
    }

    @Test
    public void unforecastStormArrivalCountsAsMiss() {
        VerificationMonitor monitor = new VerificationMonitor(config());
        WeatherSimulation sim = simulation();
        sim.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        monitor.observe(
            5.0D,
            0.0D,
            0.0D,
            sim.field()
                .storms(),
            Collections.<ObservedHazard>emptyList());
        assertEquals(1, monitor.forecastMisses());
        VerificationSummary summary = monitor.summary();
        assertEquals(1, summary.forecastMisses);
        assertEquals(0, summary.forecastHits);
        assertEquals(1.0D, summary.forecastMissRate, 0.0D);
        // Repeated observation of the same arrived storm does not double count.
        monitor.observe(
            6.0D,
            0.0D,
            0.0D,
            sim.field()
                .storms(),
            Collections.<ObservedHazard>emptyList());
        assertEquals(1, monitor.forecastMisses());
    }

    @Test
    public void warningVerificationMatchesObservedHazardAndDetectsFalseAlarmAndMiss() {
        VerificationMonitor hitMonitor = new VerificationMonitor(config());
        ObservedHazard active = hazard(1L, HazardType.DOWNBURST_WIND, 0.0D, 0.0D, 0.8D, 0.0D, 100.0D, 12L);
        WarningAlert warning = warning(1L, HazardType.DOWNBURST_WIND, 0.0D, 0.0D, 150.0D, 0.8D, 0.0D, 30.0D);
        hitMonitor.recordWarning(warning, 0.0D);
        hitMonitor.observe(5.0D, Collections.<Storm>emptyList(), Collections.singletonList(active));
        VerificationMonitor.WarningRecord hitRecord = hitMonitor.warningRecords()
            .get(0);
        assertTrue(hitRecord.resolved);
        assertEquals(VerificationMonitor.OUTCOME_VERIFIED, hitRecord.outcome);
        assertEquals(5.0D, hitRecord.leadTimeSeconds, 0.0D);
        assertTrue(Double.isFinite(hitRecord.brierComponent));
        VerificationSummary hitSummary = hitMonitor.summary();
        assertEquals(1, hitSummary.warningHits);
        assertEquals(0, hitSummary.warningFalseAlarms);
        assertEquals(1.0D, hitSummary.warningHitRate, 0.0D);
        assertEquals(5.0D, hitSummary.meanWarningLeadTimeSeconds, 0.0D);

        VerificationMonitor falseAlarmMonitor = new VerificationMonitor(config());
        falseAlarmMonitor.recordWarning(warning(2L, HazardType.HAIL, 500.0D, 500.0D, 100.0D, 0.7D, 0.0D, 5.0D), 0.0D);
        falseAlarmMonitor.observe(6.0D, Collections.<Storm>emptyList(), Collections.<ObservedHazard>emptyList());
        VerificationMonitor.WarningRecord falseAlarm = falseAlarmMonitor.warningRecords()
            .get(0);
        assertTrue(falseAlarm.resolved);
        assertEquals(VerificationMonitor.OUTCOME_FALSE_ALARM, falseAlarm.outcome);
        VerificationSummary falseSummary = falseAlarmMonitor.summary();
        assertEquals(1, falseSummary.warningFalseAlarms);
        assertEquals(1.0D, falseSummary.warningFalseAlarmRate, 0.0D);

        VerificationMonitor missMonitor = new VerificationMonitor(config());
        missMonitor.observe(
            2.0D,
            Collections.<Storm>emptyList(),
            Collections.singletonList(hazard(3L, HazardType.LIGHTNING_RISK, 200.0D, 0.0D, 0.8D, 0.0D, 100.0D, 13L)));
        assertEquals(1, missMonitor.warningMisses());
        assertEquals(1, missMonitor.summary().warningMisses);
        missMonitor.observe(
            3.0D,
            Collections.<Storm>emptyList(),
            Collections.singletonList(hazard(3L, HazardType.LIGHTNING_RISK, 200.0D, 0.0D, 0.8D, 0.0D, 100.0D, 13L)));
        assertEquals(1, missMonitor.warningMisses());
    }

    @Test
    public void pausedDataResolvesHonestlyWithoutFalseAlarmOrEta() {
        VerificationMonitor monitor = new VerificationMonitor(config());
        StormTrack paused = track(21L, -500.0D, 0.0D, 3.0D, 0.0D, 100.0D, false);
        VerificationMonitor.ForecastRecord record = monitor.recordForecast(paused, 0.0D, 0.0D, 0.0D, 100.0D);
        assertEquals(ForecastBasis.OUTLOOK, record.basis);
        assertEquals(-1.0D, record.etaSeconds, 0.0D);
        assertFalse(record.simulated);
        monitor.observe(101.0D, 0.0D, 0.0D, Collections.<Storm>emptyList(), Collections.<ObservedHazard>emptyList());
        VerificationMonitor.ForecastRecord resolved = monitor.forecastRecords()
            .get(0);
        assertTrue(resolved.resolved);
        assertEquals(VerificationMonitor.OUTCOME_OUTLOOK, resolved.outcome);
        VerificationSummary summary = monitor.summary();
        assertEquals(0, summary.forecastFalseAlarms);
        assertEquals(0, summary.forecastHits);
        assertEquals(1, summary.forecastUnknown);
        assertTrue(Double.isNaN(summary.forecastBrierScore));
    }

    @Test
    public void sameTickWarningObservationDoesNotSelfVerifyUntilLaterTick() {
        VerificationMonitor monitor = new VerificationMonitor(config());
        ObservedHazard active = hazard(1L, HazardType.DOWNBURST_WIND, 0.0D, 0.0D, 0.85D, 0.0D, 100.0D, 12L);
        WarningAlert warning = warning(1L, HazardType.DOWNBURST_WIND, 0.0D, 0.0D, 150.0D, 0.8D, 0.0D, 30.0D);
        monitor.recordWarning(warning, 0.0D);
        monitor.observe(0.0D, Collections.<Storm>emptyList(), Collections.singletonList(active));
        assertFalse(
            "newly issued warning must not self-verify on issuance tick",
            monitor.warningRecords()
                .get(0).resolved);
        assertEquals(0, monitor.summary().warningHits);
        monitor.observe(1.0D, Collections.<Storm>emptyList(), Collections.singletonList(active));
        VerificationMonitor.WarningRecord resolved = monitor.warningRecords()
            .get(0);
        assertTrue(resolved.resolved);
        assertEquals(VerificationMonitor.OUTCOME_VERIFIED, resolved.outcome);
        assertTrue("verified prior warning must have positive lead", resolved.leadTimeSeconds >= 1.0D);
        assertEquals(1, monitor.summary().warningHits);
    }

    @Test
    public void pausedOutlookForecastNeverResolvesHitWhenStormLaterSimulates() {
        VerificationMonitor monitor = new VerificationMonitor(config());
        WeatherSimulation sim = simulation();
        Storm storm = sim.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        StormTrack paused = track(storm.id(), -500.0D, 0.0D, 3.0D, 0.0D, 100.0D, false);
        VerificationMonitor.ForecastRecord record = monitor.recordForecast(paused, 0.0D, 0.0D, 0.0D, 600.0D);
        assertEquals(ForecastBasis.OUTLOOK, record.basis);
        assertFalse(record.simulated);
        monitor.observe(
            5.0D,
            0.0D,
            0.0D,
            sim.field()
                .storms(),
            Collections.<ObservedHazard>emptyList());
        VerificationMonitor.ForecastRecord after = monitor.forecastRecords()
            .get(0);
        assertFalse(after.resolved);
        assertEquals(0, monitor.summary().forecastHits);
        assertEquals("arrival without valid nowcast counts as miss", 1, monitor.forecastMisses());
        monitor.observe(601.0D, 0.0D, 0.0D, Collections.<Storm>emptyList(), Collections.<ObservedHazard>emptyList());
        assertEquals(
            VerificationMonitor.OUTCOME_OUTLOOK,
            monitor.forecastRecords()
                .get(0).outcome);
        assertEquals(0, monitor.summary().forecastHits);
        assertEquals(0, monitor.summary().forecastFalseAlarms);
    }

    @Test
    public void etaAndRangeTolerancesAffectResolutionDecisions() {
        VerificationConfig etaToleranceConfig = VerificationConfig.builder()
            .enabled(true)
            .arrivalToleranceSeconds(0.0D)
            .etaToleranceSeconds(500.0D)
            .rangeToleranceMeters(0.0D)
            .build();
        VerificationMonitor etaMonitor = new VerificationMonitor(etaToleranceConfig);
        StormTrack approaching = track(11L, -1000.0D, 0.0D, 3.0D, 0.0D, 100.0D, true);
        VerificationMonitor.ForecastRecord record = etaMonitor.recordForecast(approaching, 0.0D, 0.0D, 0.0D, 600.0D);
        assertEquals(ForecastBasis.NOWCAST, record.basis);
        assertTrue(record.etaSeconds > 0.0D);
        etaMonitor.observe(605.0D, 0.0D, 0.0D, Collections.<Storm>emptyList(), Collections.<ObservedHazard>emptyList());
        assertFalse(
            "eta tolerance keeps forecast pending past horizon",
            etaMonitor.forecastRecords()
                .get(0).resolved);
        double deadline = Math.max(600.0D, record.etaSeconds + 500.0D);
        etaMonitor.observe(
            deadline + 1.0D,
            0.0D,
            0.0D,
            Collections.<Storm>emptyList(),
            Collections.<ObservedHazard>emptyList());
        assertTrue(
            etaMonitor.forecastRecords()
                .get(0).resolved);
        assertEquals(
            VerificationMonitor.OUTCOME_FALSE_ALARM,
            etaMonitor.forecastRecords()
                .get(0).outcome);

        WeatherSimulation sim = simulation();
        Storm storm = sim.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        sim.tickSeconds(1.0D);
        double vx = storm.vxBlocksPerSecond();
        double vz = storm.vzBlocksPerSecond();
        double speed = Math.hypot(vx, vz);
        assertTrue("test storm needs nonzero motion", speed > 1.0E-6D);
        double observerX = storm.x() + vx / speed * (storm.radiusMeters() + 50.0D);
        double observerZ = storm.z() + vz / speed * (storm.radiusMeters() + 50.0D);
        double now = sim.timeSeconds();
        StormTrack liveTrack = StormTrackFactory.fromStorm(storm);
        VerificationConfig wideRange = VerificationConfig.builder()
            .enabled(true)
            .arrivalToleranceSeconds(0.0D)
            .etaToleranceSeconds(0.0D)
            .rangeToleranceMeters(100.0D)
            .build();
        VerificationMonitor wideMonitor = new VerificationMonitor(wideRange);
        wideMonitor.recordForecast(liveTrack, observerX, observerZ, now, 600.0D);
        wideMonitor.observe(
            now + 0.1D,
            observerX,
            observerZ,
            sim.field()
                .storms(),
            Collections.<ObservedHazard>emptyList());
        assertEquals(1, wideMonitor.summary().forecastHits);
        VerificationConfig narrowRange = VerificationConfig.builder()
            .enabled(true)
            .arrivalToleranceSeconds(0.0D)
            .etaToleranceSeconds(0.0D)
            .rangeToleranceMeters(0.0D)
            .build();
        VerificationMonitor narrowMonitor = new VerificationMonitor(narrowRange);
        narrowMonitor.recordForecast(liveTrack, observerX, observerZ, now, 600.0D);
        narrowMonitor.observe(
            now + 0.1D,
            observerX,
            observerZ,
            sim.field()
                .storms(),
            Collections.<ObservedHazard>emptyList());
        assertEquals(0, narrowMonitor.summary().forecastHits);
        assertFalse(
            narrowMonitor.forecastRecords()
                .get(0).resolved);
    }

    @Test
    public void verificationSnapshotRoundTripsAndRejectsMalformedState() {
        VerificationMonitor monitor = new VerificationMonitor(config());
        WeatherSimulation sim = simulation();
        Storm storm = sim.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        monitor.recordForecast(StormTrackFactory.fromStorm(storm), 0.0D, 0.0D, 0.0D, 600.0D);
        monitor.observe(
            5.0D,
            0.0D,
            0.0D,
            sim.field()
                .storms(),
            Collections.<ObservedHazard>emptyList());
        monitor.recordWarning(warning(1L, HazardType.DOWNBURST_WIND, 0.0D, 0.0D, 150.0D, 0.8D, 0.0D, 30.0D), 5.0D);
        VerificationMonitor.Snapshot snapshot = monitor.snapshot();
        VerificationMonitor restored = new VerificationMonitor(config());
        restored.restore(snapshot);
        VerificationSummary expected = monitor.summary();
        VerificationSummary actual = restored.summary();
        assertEquals(expected.forecastHits, actual.forecastHits);
        assertEquals(expected.forecastResolved, actual.forecastResolved);
        assertEquals(expected.forecastMisses, actual.forecastMisses);
        assertEquals(expected.forecastBrierScore, actual.forecastBrierScore, 0.0D);
        assertEquals(expected.warningRecords, actual.warningRecords);
        assertEquals(
            monitor.forecastRecords()
                .size(),
            restored.forecastRecords()
                .size());
        assertEquals(
            1,
            restored.forecastRecords()
                .get(0).outcome.equals(VerificationMonitor.OUTCOME_HIT) ? 1 : 0);

        // Deterministic repeated run from restored snapshot produces the same summary after next observation.
        monitor.observe(8.0D, Collections.<Storm>emptyList(), Collections.<ObservedHazard>emptyList());
        restored.observe(8.0D, Collections.<Storm>emptyList(), Collections.<ObservedHazard>emptyList());
        assertEquals(monitor.summary().warningResolved, restored.summary().warningResolved);

        int keptForecasts = restored.forecastRecords()
            .size();
        double keptTime = restored.timeSeconds();
        try {
            restored.restore(
                new VerificationMonitor.Snapshot(
                    99.0D,
                    9L,
                    0,
                    0,
                    java.util.Arrays.asList(
                        restored.forecastRecords()
                            .get(0),
                        null),
                    Collections.<VerificationMonitor.WarningRecord>emptyList(),
                    Collections.<Long>emptySet(),
                    Collections.<Long>emptySet()));
            fail("expected null forecast entry rejection");
        } catch (IllegalArgumentException expectedException) {
            // expected
        }
        assertEquals(
            "failed restore must not mutate previous forecast records",
            keptForecasts,
            restored.forecastRecords()
                .size());
        assertEquals(keptTime, restored.timeSeconds(), 0.0D);
        List<VerificationMonitor.ForecastRecord> emptyForecasts = Collections.emptyList();
        List<VerificationMonitor.WarningRecord> emptyWarnings = Collections.emptyList();
        try {
            restored.restore(
                new VerificationMonitor.Snapshot(
                    Double.NaN,
                    1L,
                    0,
                    0,
                    emptyForecasts,
                    emptyWarnings,
                    Collections.<Long>emptySet(),
                    Collections.<Long>emptySet()));
            fail("expected non-finite verification snapshot rejection");
        } catch (IllegalArgumentException expectedException) {
            // expected
        }
        try {
            restored.restore(
                new VerificationMonitor.Snapshot(
                    0.0D,
                    1L,
                    0,
                    0,
                    null,
                    emptyWarnings,
                    Collections.<Long>emptySet(),
                    Collections.<Long>emptySet()));
            fail("expected null forecast list rejection");
        } catch (IllegalArgumentException expectedException) {
            // expected
        }
    }
}
