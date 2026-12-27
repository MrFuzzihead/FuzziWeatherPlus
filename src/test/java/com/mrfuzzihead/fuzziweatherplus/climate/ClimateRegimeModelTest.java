package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ClimateRegimeModelTest {

    private static ClimateRegimeConfig config(boolean enabled) {
        return ClimateRegimeConfig.builder()
            .enabled(enabled)
            .ensoAmplitude(1.0D)
            .naoAmplitude(1.0D)
            .monsoonAmplitude(1.0D)
            .blockingAmplitude(1.0D)
            .jetRegimeAmplitude(1.0D)
            .stormTrackShiftAmplitude(1.0D)
            .wetDryMemoryAmplitude(1.0D)
            .regimeRelaxationSeconds(600.0D)
            .wetDryMemoryTauSeconds(3600.0D)
            .build();
    }

    @Test
    public void targetEnvelopeIsDeterministicReproducibleBoundedAndSeedDependent() {
        ClimateRegimeConfig cfg = config(true);
        SeasonTracker tracker = new SeasonTracker(14.0D, false);
        SeasonTracker.SeasonState season = tracker.sample((long) (20.0D * ClimateConfig.WORLD_TICKS_PER_DAY));
        ClimateRegimeModel.Envelope a = ClimateRegimeModel.targetEnvelope(cfg, 42L, 15.0D * 86400.0D, season);
        ClimateRegimeModel.Envelope b = ClimateRegimeModel.targetEnvelope(cfg, 42L, 15.0D * 86400.0D, season);
        ClimateRegimeModel.Envelope otherSeed = ClimateRegimeModel.targetEnvelope(cfg, 43L, 15.0D * 86400.0D, season);
        ClimateRegimeModel.Envelope later = ClimateRegimeModel.targetEnvelope(cfg, 42L, 90.0D * 86400.0D, season);
        assertEquals(a.ensoIndex, b.ensoIndex, 0.0D);
        assertEquals(a.naoIndex, b.naoIndex, 0.0D);
        assertEquals(a.monsoonIndex, b.monsoonIndex, 0.0D);
        assertEquals(a.stormFrequencyMultiplier, b.stormFrequencyMultiplier, 0.0D);
        assertTrue(
            "different seed should change the deterministic regime envelope",
            Math.abs(a.ensoIndex - otherSeed.ensoIndex) > 1.0E-6D || Math.abs(a.naoIndex - otherSeed.naoIndex) > 1.0E-6D
                || Math.abs(a.blocking01 - otherSeed.blocking01) > 1.0E-6D);
        assertTrue(
            "later time should evolve the multi-day/seasonal envelope",
            Math.abs(a.ensoIndex - later.ensoIndex) > 1.0E-6D || Math.abs(a.wetDryIndex - later.wetDryIndex) > 1.0E-6D
                || Math.abs(a.jetRegimeIndex - later.jetRegimeIndex) > 1.0E-6D);
        assertTrue(a.ensoIndex >= -1.0D && a.ensoIndex <= 1.0D);
        assertTrue(a.naoIndex >= -1.0D && a.naoIndex <= 1.0D);
        assertTrue(a.monsoonIndex >= 0.0D && a.monsoonIndex <= 1.0D);
        assertTrue(a.blocking01 >= 0.0D && a.blocking01 <= 1.0D);
        assertTrue(a.jetRegimeIndex >= -1.0D && a.jetRegimeIndex <= 1.0D);
        assertTrue(a.jetSpeedFactor >= 0.45D && a.jetSpeedFactor <= 1.60D);
        assertTrue(a.stormTrackShiftX >= -1.0D && a.stormTrackShiftX <= 1.0D);
        assertTrue(a.stormTrackShiftZ >= -1.0D && a.stormTrackShiftZ <= 1.0D);
        assertTrue(a.stormFrequencyMultiplier >= 0.25D && a.stormFrequencyMultiplier <= 2.0D);
        assertTrue(a.wetDryIndex >= -1.0D && a.wetDryIndex <= 1.0D);
        assertTrue(Math.abs(a.temperatureAnomalyC) <= cfg.temperatureAnomalyScaleC + 1.0E-9D);
        assertTrue(Math.abs(a.moistureAnomaly01) <= cfg.moistureAnomalyScale01 + 1.0E-9D);
        assertEquals(season.seasonName, a.seasonName);
        assertEquals(season.seasonIndex, a.seasonIndex);
    }

    @Test
    public void disabledModelStaysNeutralAndStatefulModelAccumulatesWetDrySpellMemoryWithBounds() {
        SeasonTracker tracker = new SeasonTracker(14.0D, false);
        ClimateRegimeModel disabled = new ClimateRegimeModel(config(false), 7L);
        for (int i = 1; i <= 20; i++) {
            ClimateRegimeModel.Envelope env = disabled
                .advance(60.0D, i * 60.0D, tracker.sample((long) (i * 60.0D * 20.0D)));
            assertFalse(disabled.initialized());
            assertEquals(1.0D, env.stormFrequencyMultiplier, 0.0D);
            assertEquals(0.0D, env.ensoIndex, 0.0D);
            assertEquals(0.0D, env.wetSpellSeconds, 0.0D);
        }

        ClimateRegimeConfig cfg = config(true);
        ClimateRegimeModel model = new ClimateRegimeModel(cfg, 99L);
        ClimateRegimeModel.Snapshot snapshot = null;
        double maxWet = 0.0D;
        double maxDry = 0.0D;
        double time = 0.0D;
        for (int i = 0; i < 500; i++) {
            time += 3600.0D;
            ClimateRegimeModel.Envelope env = model.advance(3600.0D, time, tracker.sample(Math.round(time * 20.0D)));
            maxWet = Math.max(maxWet, env.wetSpellSeconds);
            maxDry = Math.max(maxDry, env.drySpellSeconds);
            assertTrue(env.wetSpellSeconds >= 0.0D && env.wetSpellSeconds <= cfg.maxSpellSeconds);
            assertTrue(env.drySpellSeconds >= 0.0D && env.drySpellSeconds <= cfg.maxSpellSeconds);
            assertTrue(env.wetDryIndex >= -1.0D && env.wetDryIndex <= 1.0D);
            if (i == 250) snapshot = model.snapshot();
        }
        assertTrue("model should accumulate wet or dry spell memory", maxWet > 0.0D || maxDry > 0.0D);
        assertTrue(model.advanceCount() == 500L);
        ClimateRegimeModel restored = new ClimateRegimeModel(cfg, 123L);
        restored.restore(snapshot);
        assertEquals(snapshot.envelope.wetDryIndex, restored.current().wetDryIndex, 1.0E-12D);
        assertEquals(snapshot.envelope.ensoIndex, restored.current().ensoIndex, 1.0E-12D);
        assertEquals(snapshot.envelope.wetSpellSeconds, restored.current().wetSpellSeconds, 1.0E-12D);
        assertEquals(snapshot.envelope.drySpellSeconds, restored.current().drySpellSeconds, 1.0E-12D);
        assertEquals(snapshot.advanceCount, restored.advanceCount());
        assertEquals(snapshot.envelope.stormFrequencyMultiplier, restored.current().stormFrequencyMultiplier, 1.0E-12D);
    }
}
