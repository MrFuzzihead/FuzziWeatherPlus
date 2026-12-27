package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

public class EnsembleForecastModelTest {

    private static StormTrack track(long id, double x, double z) {
        return new StormTrack(
            id,
            x,
            z,
            -16.0D,
            4.0D,
            400.0D,
            0.85F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            3600.0D,
            0.6F,
            true);
    }

    private static EnsembleForecastConfig config() {
        return EnsembleForecastConfig.builder()
            .enabled(true)
            .memberCount(16)
            .horizonSeconds(900.0D)
            .perturbationScale01(0.30D)
            .spreadInflation(0.10D)
            .maxSpreadMeters(1500.0D)
            .build();
    }

    @Test
    public void disabledEnsembleIsNeutralNominalProxyWithNoSpreadOrProbability() {
        EnsembleForecastModel model = new EnsembleForecastModel(EnsembleForecastConfig.defaults(), 7L);
        EnsembleForecast f = model.forecast(track(1L, 500.0D, 50.0D), 0.0D, 0.0D, 0.0D, 900.0D);
        assertFalse(f.enabled);
        assertEquals(1, f.memberCount);
        assertEquals(0.0D, f.positionSpreadMeters, 0.0D);
        assertEquals(0.0D, f.arrivalProbability01, 0.0D);
        assertEquals(0.0D, f.impactProbability01, 0.0D);
        assertEquals(0.0D, f.spread01, 0.0D);
        assertEquals(0L, model.generationCount());
        assertTrue(f.summary.contains("disabled"));
    }

    @Test
    public void enabledEnsembleEvolvesDeterministicallyBoundedSpreadCovarianceAndProbabilities() {
        EnsembleForecastConfig cfg = config();
        StormTrack t = track(2L, 700.0D, 60.0D);
        EnsembleForecastModel first = new EnsembleForecastModel(cfg, 123L);
        EnsembleForecastModel second = new EnsembleForecastModel(cfg, 123L);
        EnsembleForecast a = first.forecast(t, 0.0D, 0.0D, 0.0D, 900.0D);
        EnsembleForecast b = second.forecast(t, 0.0D, 0.0D, 0.0D, 900.0D);
        assertTrue(a.enabled);
        assertEquals(16, a.memberCount);
        assertEquals(16, a.members.size());
        assertEquals(a.positionSpreadMeters, b.positionSpreadMeters, 0.0D);
        assertEquals(a.covarianceXXMeters2, b.covarianceXXMeters2, 0.0D);
        assertEquals(a.covarianceXZMeters2, b.covarianceXZMeters2, 0.0D);
        assertEquals(a.arrivalProbability01, b.arrivalProbability01, 0.0D);
        assertEquals(a.impactProbability01, b.impactProbability01, 0.0D);
        assertTrue(a.positionSpreadMeters > 0.0D);
        assertTrue(a.positionSpreadMeters <= cfg.maxSpreadMeters + 1.0E-9D);
        assertTrue(a.spread01 >= 0.0D && a.spread01 <= 1.0D);
        assertTrue(a.covarianceXXMeters2 >= 0.0D && a.covarianceZZMeters2 >= 0.0D);
        assertTrue(
            Math.abs(a.covarianceXZMeters2) <= Math.sqrt(a.covarianceXXMeters2 * a.covarianceZZMeters2) + 1.0E-6D);
        assertTrue(a.arrivalProbability01 >= 0.0D && a.arrivalProbability01 <= 1.0D);
        assertTrue(a.hazardProbability01 >= 0.0D && a.hazardProbability01 <= 1.0D);
        assertTrue(a.impactProbability01 >= 0.0D && a.impactProbability01 <= 1.0D);
        assertTrue(a.severeProbability01 >= 0.0D && a.severeProbability01 <= 1.0D);
        assertTrue(a.impactProbability01 <= a.arrivalProbability01 + 1.0E-9D);
        assertTrue(a.impactProbability01 <= a.hazardProbability01 + 1.0E-9D);
        assertTrue(a.arrivalProbability01 > 0.0D);
        assertTrue(a.impactProbability01 > 0.0D);
        assertEquals(1L, first.generationCount());
        for (EnsembleForecast.Member m : a.members) {
            assertTrue(Double.isFinite(m.xAtHorizon) && Double.isFinite(m.zAtHorizon));
            assertTrue(m.radiusMeters > 0.0D);
            assertTrue(m.intensity01 >= 0.0F && m.intensity01 <= 1.0F);
            assertTrue(m.severity01 >= 0.0D && m.severity01 <= 1.0D);
            assertTrue(m.basis != ForecastBasis.UNKNOWN);
        }
        EnsembleForecastModel otherSeed = new EnsembleForecastModel(cfg, 124L);
        EnsembleForecast c = otherSeed.forecast(t, 0.0D, 0.0D, 0.0D, 900.0D);
        assertTrue(
            "different seed should change deterministic member perturbations",
            Math.abs(a.meanXAtHorizon - c.meanXAtHorizon) > 1.0E-9D
                || Math.abs(a.positionSpreadMeters - c.positionSpreadMeters) > 1.0E-9D);
        assertFalse(a.summary.contains("tornado forecast"));
        assertTrue(a.summary.contains("no future tornado prediction"));
    }

    @Test
    public void fartherStormRelaxesSpreadAndSnapshotRestoresBoundedDiagnostics() {
        EnsembleForecastConfig cfg = config();
        EnsembleForecastModel near = new EnsembleForecastModel(cfg, 9L);
        EnsembleForecastModel far = new EnsembleForecastModel(cfg, 9L);
        EnsembleForecast nearForecast = near.forecast(track(3L, 500.0D, 0.0D), 0.0D, 0.0D, 0.0D, 900.0D);
        EnsembleForecast farForecast = far.forecast(track(3L, 5000.0D, 0.0D), 0.0D, 0.0D, 0.0D, 900.0D);
        assertTrue(nearForecast.arrivalProbability01 >= farForecast.arrivalProbability01);
        assertTrue(farForecast.positionSpreadMeters <= cfg.maxSpreadMeters + 1.0E-9D);
        EnsembleForecastModel.Snapshot snap = near.snapshot();
        EnsembleForecastModel restored = new EnsembleForecastModel(cfg, 9L);
        restored.restore(snap);
        assertEquals(near.generationCount(), restored.generationCount());
        assertTrue(restored.lastForecast().positionSpreadMeters >= 0.0D);
        assertEquals(nearForecast.arrivalProbability01, snap.arrivalProbability01, 0.0D);
        assertEquals(nearForecast.impactProbability01, snap.impactProbability01, 0.0D);
    }
}
