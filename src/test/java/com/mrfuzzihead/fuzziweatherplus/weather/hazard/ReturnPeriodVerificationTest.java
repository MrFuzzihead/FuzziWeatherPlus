package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReturnPeriodVerificationTest {

    private static ReturnPeriodConfig config() {
        return ReturnPeriodConfig.builder()
            .enabled(true)
            .minSamples(8)
            .maxSamples(64)
            .minReturnPeriodYears(2.0D)
            .maxReturnPeriodYears(100.0D)
            .calibrationRecordIntervalSeconds(5.0D)
            .reliabilityBins(5)
            .build();
    }

    @Test
    public void returnPeriodClimatologyIsBoundedDeterministicSelfDerivedAndPersisted() {
        ReturnPeriodClimatology climatology = new ReturnPeriodClimatology(config());
        for (int i = 0; i < 40; i++) climatology.observe(i * 5.0D, (i % 10) / 10.0D);
        ReturnPeriodClimatology.Summary summary = climatology.summary();
        assertTrue(summary.enabled);
        assertEquals(40, summary.sampleCount);
        assertEquals(40L, summary.totalSamples);
        assertTrue(summary.mean01 >= 0.0D && summary.mean01 <= 1.0D);
        assertTrue(summary.std01 >= 0.0D && summary.std01 <= 1.0D);
        assertTrue(summary.min01 >= 0.0D && summary.max01 <= 1.0D);
        assertEquals(6, summary.returnLevels.size());
        ReturnPeriodClimatology.ReturnLevel l2 = summary.levelFor(2.0D);
        ReturnPeriodClimatology.ReturnLevel l100 = summary.levelFor(100.0D);
        assertNotNull(l2);
        assertNotNull(l100);
        for (ReturnPeriodClimatology.ReturnLevel level : summary.returnLevels) {
            assertTrue(level.level01 >= 0.0D && level.level01 <= 1.0D);
            assertTrue(level.nonExceedanceProbability >= 0.0D && level.nonExceedanceProbability <= 1.0D);
        }
        assertTrue(l100.level01 >= l2.level01 - 1.0E-9D);
        ReturnPeriodClimatology.Snapshot snap = climatology.snapshot();
        ReturnPeriodClimatology restored = new ReturnPeriodClimatology(config());
        restored.restore(snap);
        assertEquals(climatology.summary().mean01, restored.summary().mean01, 1.0E-12D);
        assertEquals(climatology.summary().returnLevels.size(), restored.summary().returnLevels.size());
        assertTrue(restored.summary().totalSamples == 40L);

        ReturnPeriodClimatology small = new ReturnPeriodClimatology(config());
        small.observe(0.0D, 0.2D);
        ReturnPeriodClimatology.Summary tiny = small.summary();
        assertTrue(tiny.levelFor(100.0D).level01 >= 0.0D && tiny.levelFor(100.0D).level01 <= 1.0D);
        assertFalse(tiny.levelFor(100.0D).empirical);

        ReturnPeriodClimatology disabled = new ReturnPeriodClimatology(ReturnPeriodConfig.defaults());
        disabled.observe(0.0D, 0.9D);
        assertEquals(0, disabled.summary().sampleCount);
    }

    @Test
    public void probabilisticVerifierComputesBoundedBrierCrpsReliabilityAndSnapshot() {
        ProbabilisticForecastVerifier verifier = new ProbabilisticForecastVerifier(config());
        assertTrue(verifier.record(0.0D, 1L, 0.8D, new double[] { 0.8D, 0.7D, 0.9D }, 10.0D) != null);
        ProbabilisticForecastVerifier.Record r1 = verifier.records()
            .get(0);
        assertTrue(verifier.resolve(r1.id, true, 0.85D));
        ProbabilisticForecastVerifier.Record r2 = verifier
            .record(10.0D, 2L, 0.2D, new double[] { 0.1D, 0.2D, 0.3D }, 10.0D);
        assertTrue(verifier.resolve(r2.id, false, 0.15D));
        // A second resolve is a no-op.
        assertFalse(verifier.resolve(r1.id, false, 0.0D));
        ProbabilisticForecastVerifier.Summary summary = verifier.summary();
        assertTrue(summary.enabled);
        assertEquals(2, summary.recordCount);
        assertEquals(2, summary.resolvedCount);
        assertTrue(summary.brierScore >= 0.0D && summary.brierScore <= 1.0D);
        assertTrue(summary.crpsScore >= 0.0D && summary.crpsScore <= 1.0D);
        assertTrue(summary.meanCalibrationError >= 0.0D && summary.meanCalibrationError <= 1.0D);
        assertEquals(5, summary.reliability.size());
        assertEquals(0.04D, summary.brierScore, 1.0E-12D);
        assertEquals(1, summary.hits);
        assertEquals(0, summary.falseAlarms);
        assertEquals(0, summary.misses);
        assertEquals(1.0D, summary.hitRate, 0.0D);
        assertEquals(0.0D, summary.falseAlarmRate, 0.0D);

        ProbabilisticForecastVerifier.Snapshot snap = verifier.snapshot();
        ProbabilisticForecastVerifier restored = new ProbabilisticForecastVerifier(config());
        restored.restore(snap);
        assertEquals(summary.brierScore, restored.summary().brierScore, 1.0E-12D);
        assertEquals(summary.crpsScore, restored.summary().crpsScore, 1.0E-12D);
        assertEquals(summary.resolvedCount, restored.summary().resolvedCount);
        assertEquals(
            summary.reliability.get(4).meanProbability01,
            restored.summary().reliability.get(4).meanProbability01,
            1.0E-12D);

        ProbabilisticForecastVerifier disabled = new ProbabilisticForecastVerifier(ReturnPeriodConfig.defaults());
        assertTrue(disabled.record(0.0D, 1L, 0.5D, new double[] { 0.5D }, 10.0D) == null);
        assertEquals(0, disabled.summary().recordCount);
    }
}
