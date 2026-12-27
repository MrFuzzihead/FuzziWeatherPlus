package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecastConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ForecastAssimilationRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ProbabilisticForecastVerifier;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

public class M63ePersistenceTest {

    private static ForecastAssimilationRuntime runtime() {
        return new ForecastAssimilationRuntime(
            EnsembleForecastConfig.builder()
                .enabled(true)
                .memberCount(12)
                .horizonSeconds(600.0D)
                .forecastRecordIntervalSeconds(5.0D)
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
                .issueCooldownSeconds(5.0D)
                .updateCooldownSeconds(5.0D)
                .warningDurationSeconds(60.0D)
                .build(),
            2026L);
    }

    private static StormTrack track() {
        return new StormTrack(
            11L,
            420.0D,
            20.0D,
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

    @Test
    public void m63eSnapshotRoundTripsThroughOptionalNbtSectionAndRestoresBoundedState() {
        ForecastAssimilationRuntime original = runtime();
        for (int i = 0; i < 14; i++) original.tick(i * 5.0D, Collections.singletonList(track()));
        ForecastAssimilationRuntime.Snapshot snapshot = original.snapshot();
        NBTTagCompound tag = WeatherNbtCodec.writeM63eSnapshot(snapshot);
        ForecastAssimilationRuntime.Snapshot decoded = WeatherNbtCodec.readM63eSnapshot(tag);
        assertNotNull(decoded);
        assertEquals(snapshot.tickCount, decoded.tickCount);
        assertEquals(snapshot.ensemble.generationCount, decoded.ensemble.generationCount);
        assertEquals(snapshot.ensemble.positionSpreadMeters, decoded.ensemble.positionSpreadMeters, 1.0E-12D);
        assertEquals(snapshot.ensemble.arrivalProbability01, decoded.ensemble.arrivalProbability01, 1.0E-12D);
        assertEquals(snapshot.assimilation.updateCount, decoded.assimilation.updateCount);
        assertEquals(snapshot.assimilation.acceptedCount, decoded.assimilation.acceptedCount);
        assertEquals(snapshot.assimilation.covariance01, decoded.assimilation.covariance01, 1.0E-12D);
        assertEquals(snapshot.climatology.samples.size(), decoded.climatology.samples.size());
        assertEquals(snapshot.verifier.records.size(), decoded.verifier.records.size());
        assertEquals(snapshot.predictive.issueCount, decoded.predictive.issueCount);
        assertEquals(snapshot.predictive.warnings.size(), decoded.predictive.warnings.size());

        ForecastAssimilationRuntime restored = runtime();
        restored.restore(decoded);
        assertEquals(
            original.ensembleModel()
                .generationCount(),
            restored.ensembleModel()
                .generationCount());
        assertEquals(
            original.assimilationCycle()
                .updateCount(),
            restored.assimilationCycle()
                .updateCount());
        assertEquals(
            original.assimilationCycle()
                .covariance01(),
            restored.assimilationCycle()
                .covariance01(),
            1.0E-12D);
        assertEquals(
            original.climatology()
                .summary().mean01,
            restored.climatology()
                .summary().mean01,
            1.0E-12D);
        assertEquals(
            original.verifier()
                .summary().brierScore,
            restored.verifier()
                .summary().brierScore,
            1.0E-12D);
        assertEquals(
            original.predictiveMonitor()
                .issueCount(),
            restored.predictiveMonitor()
                .issueCount());
        assertTrue(
            restored.predictiveMonitor()
                .warnings()
                .size() <= 32);
    }

    @Test
    public void legacySaveWithoutM63eSectionLeavesRuntimeNeutralAndStable() {
        WeatherSavedData missing = new WeatherSavedData("m63e-legacy-missing");
        NBTTagCompound missingTag = new NBTTagCompound();
        missingTag.setInteger("version", 4);
        missing.readFromNBT(missingTag);
        assertTrue(missing.m63eSnapshot() == null);
        assertTrue(missing.atmosphericSnapshot() == null);

        WeatherSavedData empty = new WeatherSavedData("m63e-legacy-empty");
        NBTTagCompound emptyTag = new NBTTagCompound();
        emptyTag.setInteger("version", 4);
        emptyTag.setTag("m63e", new NBTTagCompound());
        empty.readFromNBT(emptyTag);
        assertTrue("empty optional m63e compound should decode as absent/neutral", empty.m63eSnapshot() == null);

        ForecastAssimilationRuntime runtime = runtime();
        runtime.restore(null);
        assertEquals(
            0L,
            runtime.ensembleModel()
                .generationCount());
        assertEquals(
            0,
            runtime.verifier()
                .summary().recordCount);
        assertEquals(
            0,
            runtime.predictiveMonitor()
                .issueCount());
    }

    @Test
    public void moreThan512VerifierRecordsRoundTripThroughOptionalNbtSection() {
        ReturnPeriodConfig bigConfig = ReturnPeriodConfig.builder()
            .enabled(true)
            .minSamples(8)
            .maxSamples(700)
            .calibrationRecordIntervalSeconds(5.0D)
            .build();
        ProbabilisticForecastVerifier verifier = new ProbabilisticForecastVerifier(bigConfig);
        for (int i = 0; i < 600; i++) {
            verifier.record(i * 5.0D, i, (i % 10) / 10.0D, new double[] { 0.1D, 0.5D, 0.9D }, 10.0D);
        }
        assertEquals(600, verifier.snapshot().records.size());
        ForecastAssimilationRuntime runtime = runtime();
        runtime.tick(0.0D, Collections.singletonList(track()));
        ForecastAssimilationRuntime.Snapshot base = runtime.snapshot();
        ForecastAssimilationRuntime.Snapshot snapshot = new ForecastAssimilationRuntime.Snapshot(
            base.timeSeconds,
            base.nextEnsembleForecastTime,
            base.nextAssimilationTime,
            base.nextVerificationRecordTime,
            base.tickCount,
            base.ensemble,
            base.assimilation,
            base.climatology,
            verifier.snapshot(),
            base.predictive);
        NBTTagCompound tag = WeatherNbtCodec.writeM63eSnapshot(snapshot);
        ForecastAssimilationRuntime.Snapshot decoded = WeatherNbtCodec.readM63eSnapshot(tag);
        assertNotNull(decoded);
        assertNotNull(decoded.verifier);
        assertEquals(600, decoded.verifier.records.size());
    }
}
