package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeModel;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonTracker;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodClimatology;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodConfig;

/**
 * M6.3g multi-day regime statistics, seasonal storm-climatology envelopes, self-climatology return periods and
 * nearby-seed spread invariants. All are model-internal design proxies, not observations or calibrated real-world
 * climatology.
 */
public class M63gMultiDayClimatologyTest {

    private static final double SECONDS_PER_DAY = 86400.0D;

    private static ClimateRegimeConfig regimeConfig() {
        return ClimateRegimeConfig.builder()
            .enabled(true)
            .ensoPeriodDays(180.0D)
            .naoPeriodDays(28.0D)
            .monsoonPeriodDays(90.0D)
            .blockingPeriodDays(12.0D)
            .jetRegimePeriodDays(8.0D)
            .stormTrackShiftPeriodDays(30.0D)
            .wetDrySpellPeriodDays(10.0D)
            .regimeRelaxationSeconds(1800.0D)
            .wetDryMemoryTauSeconds(43200.0D)
            .wetDryMemoryAmplitude(1.0D)
            .build();
    }

    private static final class RegimeTrace {

        double minEnso = Double.POSITIVE_INFINITY;
        double maxEnso = Double.NEGATIVE_INFINITY;
        double minNao = Double.POSITIVE_INFINITY;
        double maxNao = Double.NEGATIVE_INFINITY;
        double minSpawn = Double.POSITIVE_INFINITY;
        double maxSpawn = Double.NEGATIVE_INFINITY;
        double maxWetSpell = 0.0D;
        double maxDrySpell = 0.0D;
        double minJet = Double.POSITIVE_INFINITY;
        double maxJet = Double.NEGATIVE_INFINITY;
        int wetDrySignTransitions = 0;
        int lastSign = 0;
        int seasonTransitions = 0;
        int lastSeason = -1;
        final StringBuilder digest = new StringBuilder();
    }

    private static RegimeTrace traceRegimes(long seed, int days, double dtSeconds) {
        ClimateRegimeConfig config = regimeConfig();
        ClimateRegimeModel model = new ClimateRegimeModel(config, seed);
        SeasonTracker tracker = new SeasonTracker(5.0D, false);
        RegimeTrace trace = new RegimeTrace();
        double totalSeconds = days * SECONDS_PER_DAY;
        for (double time = 0.0D; time <= totalSeconds + 1.0E-6D; time += dtSeconds) {
            SeasonTracker.SeasonState season = tracker.sample(Math.round(time * 20.0D));
            ClimateRegimeModel.Envelope env = model.advance(dtSeconds, time, season);
            assertFiniteRegime(env, config);
            trace.minEnso = Math.min(trace.minEnso, env.ensoIndex);
            trace.maxEnso = Math.max(trace.maxEnso, env.ensoIndex);
            trace.minNao = Math.min(trace.minNao, env.naoIndex);
            trace.maxNao = Math.max(trace.maxNao, env.naoIndex);
            trace.minSpawn = Math.min(trace.minSpawn, env.stormFrequencyMultiplier);
            trace.maxSpawn = Math.max(trace.maxSpawn, env.stormFrequencyMultiplier);
            trace.minJet = Math.min(trace.minJet, env.jetSpeedFactor);
            trace.maxJet = Math.max(trace.maxJet, env.jetSpeedFactor);
            trace.maxWetSpell = Math.max(trace.maxWetSpell, env.wetSpellSeconds);
            trace.maxDrySpell = Math.max(trace.maxDrySpell, env.drySpellSeconds);
            int sign = env.wetDryIndex >= 0.25D ? 1 : (env.wetDryIndex <= -0.25D ? -1 : 0);
            if (sign != 0 && trace.lastSign != 0 && sign != trace.lastSign) trace.wetDrySignTransitions++;
            if (sign != 0) trace.lastSign = sign;
            if (env.seasonIndex != trace.lastSeason) {
                if (trace.lastSeason >= 0) trace.seasonTransitions++;
                trace.lastSeason = env.seasonIndex;
            }
            if (Math.abs(time % (SECONDS_PER_DAY * 10.0D)) < dtSeconds * 0.5D) {
                trace.digest.append(
                    String.format(
                        java.util.Locale.ROOT,
                        "%.4f,%.4f,%.4f,%.4f;",
                        env.ensoIndex,
                        env.naoIndex,
                        env.stormFrequencyMultiplier,
                        env.wetDryIndex));
            }
        }
        assertEquals(model.advanceCount(), (long) Math.floor(totalSeconds / dtSeconds) + 1L);
        return trace;
    }

    @Test
    public void multiDayRegimeStatisticsAndTransitionsAreBoundedDeterministicAndSeedSensitive() {
        RegimeTrace first = traceRegimes(4242L, 365, 900.0D);
        RegimeTrace repeat = traceRegimes(4242L, 365, 900.0D);
        assertEquals(first.digest.toString(), repeat.digest.toString());
        assertEquals(first.maxWetSpell, repeat.maxWetSpell, 0.0D);
        assertEquals(first.maxDrySpell, repeat.maxDrySpell, 0.0D);

        assertTrue(first.maxEnso - first.minEnso > 0.05D);
        assertTrue(first.maxNao - first.minNao > 0.10D);
        assertTrue(first.maxSpawn - first.minSpawn > 0.05D);
        assertTrue(first.maxJet - first.minJet > 0.05D);
        assertTrue(
            "expected at least one persistent wet/dry spell, wet=" + first.maxWetSpell + " dry=" + first.maxDrySpell,
            first.maxWetSpell > 0.0D || first.maxDrySpell > 0.0D);
        assertTrue(
            "regimes should transition across persistent spells, got " + first.wetDrySignTransitions,
            first.wetDrySignTransitions >= 1);
        assertTrue(
            "seasons should progress across 120 days, got " + first.seasonTransitions,
            first.seasonTransitions >= 4);
        assertTrue(first.maxWetSpell <= regimeConfig().maxSpellSeconds);
        assertTrue(first.maxDrySpell <= regimeConfig().maxSpellSeconds);

        Set<String> distinct = new HashSet<String>();
        boolean sawWet = false;
        boolean sawDry = false;
        for (long seed = 5000L; seed < 5006L; seed++) {
            RegimeTrace trace = traceRegimes(seed, 180, 1800.0D);
            distinct.add(trace.digest.toString());
            sawWet |= trace.maxWetSpell > 0.0D;
            sawDry |= trace.maxDrySpell > 0.0D;
        }
        assertTrue("nearby regime seeds should produce multiple bounded trajectories", distinct.size() >= 2);
        assertTrue("multi-seed multi-day traces should include wet and dry memory spells", sawWet && sawDry);

        // Snapshot restore must continue identically over a multi-day continuation.
        ClimateRegimeModel original = new ClimateRegimeModel(regimeConfig(), 4242L);
        SeasonTracker tracker = new SeasonTracker(5.0D, false);
        double time = 0.0D;
        for (int i = 0; i < 200; i++) {
            original.advance(900.0D, time, tracker.sample(Math.round(time * 20.0D)));
            time += 900.0D;
        }
        ClimateRegimeModel.Snapshot snapshot = original.snapshot();
        ClimateRegimeModel restored = new ClimateRegimeModel(regimeConfig(), 4242L);
        restored.restore(snapshot);
        for (int i = 0; i < 400; i++) {
            tracker.sample(Math.round(time * 20.0D));
            original.advance(900.0D, time, tracker.sample(Math.round(time * 20.0D)));
            restored.advance(900.0D, time, tracker.sample(Math.round(time * 20.0D)));
            assertEquals(original.current().wetDryIndex, restored.current().wetDryIndex, 1.0E-12D);
            assertEquals(original.current().wetSpellSeconds, restored.current().wetSpellSeconds, 1.0E-9D);
            assertEquals(original.current().ensoIndex, restored.current().ensoIndex, 1.0E-12D);
            time += 900.0D;
        }
        assertEquals(original.advanceCount(), restored.advanceCount());
    }

    @Test
    public void stormClimatologyEnvelopesRemainNormalizedSeasonalAndBoundedOverAYear() {
        StormClimatologyConfig config = StormClimatologyConfig.builder()
            .enabled(true)
            .seasonPeriodDays(90.0D)
            .regimePeriodDays(14.0D)
            .build();
        double minInterval = Double.POSITIVE_INFINITY;
        double maxInterval = Double.NEGATIVE_INFINITY;
        double minIntensity = Double.POSITIVE_INFINITY;
        double maxIntensity = Double.NEGATIVE_INFINITY;
        double minTornado = Double.POSITIVE_INFINITY;
        double maxTornado = Double.NEGATIVE_INFINITY;
        double minBearing = Double.POSITIVE_INFINITY;
        double maxBearing = Double.NEGATIVE_INFINITY;
        StringBuilder digest = new StringBuilder();
        for (int day = 0; day <= 365; day++) {
            double time = day * SECONDS_PER_DAY;
            StormClimatologyModel.Envelope env = StormClimatologyModel.envelopeAt(config, 8080L, time);
            assertFiniteStormEnvelope(env);
            minInterval = Math.min(minInterval, env.spawnIntervalSeconds);
            maxInterval = Math.max(maxInterval, env.spawnIntervalSeconds);
            minIntensity = Math.min(minIntensity, env.intensityMean01);
            maxIntensity = Math.max(maxIntensity, env.intensityMean01);
            minTornado = Math.min(minTornado, env.tornadoPropensity01);
            maxTornado = Math.max(maxTornado, env.tornadoPropensity01);
            minBearing = Math.min(minBearing, env.preferredMotionBearingDegrees);
            maxBearing = Math.max(maxBearing, env.preferredMotionBearingDegrees);
            if (day % 30 == 0) {
                digest.append(
                    String.format(
                        java.util.Locale.ROOT,
                        "%.4f,%.4f,%.4f;",
                        env.season01,
                        env.spawnIntervalSeconds,
                        env.tornadoPropensity01));
            }
            if (day % 11 == 0) {
                StormClimatologyModel.Envelope repeat = StormClimatologyModel.envelopeAt(config, 8080L, time);
                assertEquals(env.spawnIntervalSeconds, repeat.spawnIntervalSeconds, 0.0D);
                assertEquals(env.preferredMotionBearingDegrees, repeat.preferredMotionBearingDegrees, 0.0D);
                assertEquals(env.weightOf(StormMode.SUPERCELL), repeat.weightOf(StormMode.SUPERCELL), 0.0D);
            }
        }
        assertTrue(maxInterval - minInterval > 1.0D);
        assertTrue(maxIntensity - minIntensity > 0.01D);
        assertTrue(maxTornado - minTornado > 0.01D);
        assertTrue("preferred bearing should vary seasonally/regime-wise", maxBearing - minBearing > 1.0D);
        assertTrue(minInterval >= 15.0D && maxInterval <= 7200.0D);
        int digestRows = 0;
        for (int i = 0; i < digest.length(); i++) {
            if (digest.charAt(i) == ';') digestRows++;
        }
        assertEquals(13, digestRows);

        Set<String> seedDigests = new HashSet<String>();
        for (long seed = 8080L; seed < 8086L; seed++) {
            StringBuilder seedDigest = new StringBuilder();
            for (int day = 0; day <= 120; day += 15) {
                StormClimatologyModel.Envelope env = StormClimatologyModel
                    .envelopeAt(config, seed, day * SECONDS_PER_DAY);
                seedDigest
                    .append(String.format(java.util.Locale.ROOT, "%.4f,%.4f;", env.season01, env.spawnIntervalSeconds));
            }
            seedDigests.add(seedDigest.toString());
        }
        assertTrue(seedDigests.size() >= 2);
    }

    @Test
    public void returnPeriodSelfClimatologyCapsHistoryOrdersLevelsAndRestores() {
        ReturnPeriodConfig config = ReturnPeriodConfig.builder()
            .enabled(true)
            .minSamples(16)
            .maxSamples(128)
            .minReturnPeriodYears(2.0D)
            .maxReturnPeriodYears(100.0D)
            .build();
        ReturnPeriodClimatology clim = new ReturnPeriodClimatology(config);
        assertEquals(0, clim.summary().sampleCount);
        for (int i = 0; i < 600; i++) {
            double time = i * (SECONDS_PER_DAY * 0.1D);
            double pulse = 0.5D + 0.35D * Math.sin(i * 0.11D) + 0.1D * Math.cos(i * 0.37D);
            clim.observe(time, pulse);
        }
        ReturnPeriodClimatology.Summary summary = clim.summary();
        assertTrue(summary.enabled);
        assertEquals(128, summary.sampleCount);
        assertEquals(600L, summary.totalSamples);
        assertTrue(summary.mean01 >= 0.0D && summary.mean01 <= 1.0D);
        assertTrue(summary.std01 >= 0.0D && summary.std01 <= 1.0D);
        assertTrue(summary.min01 <= summary.mean01 && summary.mean01 <= summary.max01);
        assertTrue(summary.min01 <= summary.max01);
        assertEquals(6, summary.returnLevels.size());
        double previousProbability = -1.0D;
        for (ReturnPeriodClimatology.ReturnLevel level : summary.returnLevels) {
            assertTrue(level.returnPeriodYears >= config.minReturnPeriodYears);
            assertTrue(level.returnPeriodYears <= config.maxReturnPeriodYears);
            assertTrue(level.level01 >= 0.0D && level.level01 <= 1.0D);
            assertTrue(level.nonExceedanceProbability > previousProbability);
            previousProbability = level.nonExceedanceProbability;
            assertTrue(level.empirical);
        }
        assertNotNull(summary.levelFor(2.0D));
        assertNotNull(summary.levelFor(100.0D));

        ReturnPeriodClimatology.Snapshot snapshot = clim.snapshot();
        ReturnPeriodClimatology restored = new ReturnPeriodClimatology(config);
        restored.restore(snapshot);
        assertEquals(summary.totalSamples, restored.summary().totalSamples);
        assertEquals(summary.mean01, restored.summary().mean01, 0.0D);
        assertEquals(summary.std01, restored.summary().std01, 0.0D);
        assertEquals(summary.max01, restored.summary().max01, 0.0D);

        ReturnPeriodClimatology disabled = new ReturnPeriodClimatology(ReturnPeriodConfig.defaults());
        disabled.observe(10.0D, 0.9D);
        assertFalse(disabled.summary().enabled);
        assertEquals(0, disabled.summary().sampleCount);
    }

    private static void assertFiniteRegime(ClimateRegimeModel.Envelope env, ClimateRegimeConfig config) {
        assertTrue(env.ensoIndex >= -1.0D && env.ensoIndex <= 1.0D);
        assertTrue(env.naoIndex >= -1.0D && env.naoIndex <= 1.0D);
        assertTrue(env.monsoonIndex >= 0.0D && env.monsoonIndex <= 1.0D);
        assertTrue(env.blocking01 >= 0.0D && env.blocking01 <= 1.0D);
        assertTrue(env.jetRegimeIndex >= -1.0D && env.jetRegimeIndex <= 1.0D);
        assertTrue(env.stormFrequencyMultiplier >= 0.25D && env.stormFrequencyMultiplier <= 2.0D);
        assertTrue(env.wetDryIndex >= -1.0D && env.wetDryIndex <= 1.0D);
        assertTrue(env.wetSpellSeconds >= 0.0D && env.wetSpellSeconds <= config.maxSpellSeconds);
        assertTrue(env.drySpellSeconds >= 0.0D && env.drySpellSeconds <= config.maxSpellSeconds);
        for (double value : new double[] { env.jetSpeedFactor, env.stormTrackShiftX, env.stormTrackShiftZ,
            env.temperatureAnomalyC, env.moistureAnomaly01 }) {
            assertTrue(Double.isFinite(value));
        }
    }

    private static void assertFiniteStormEnvelope(StormClimatologyModel.Envelope env) {
        assertTrue(env.season01 >= 0.0D && env.season01 <= 1.0D);
        assertTrue(env.regime01 >= 0.0D && env.regime01 <= 1.0D);
        assertTrue(env.spawnIntervalSeconds >= 15.0D && env.spawnIntervalSeconds <= 7200.0D);
        assertTrue(env.intensityMean01 >= 0.0D && env.intensityMean01 <= 1.0D);
        assertTrue(env.hailPropensity01 >= 0.0D && env.hailPropensity01 <= 1.0D);
        assertTrue(env.tornadoPropensity01 >= 0.0D && env.tornadoPropensity01 <= 1.0D);
        assertTrue(env.preferredMotionBearingDegrees >= 0.0D && env.preferredMotionBearingDegrees < 360.0D);
        assertTrue(env.preferredMotionSpeedMps >= 0.0D && env.preferredMotionSpeedMps <= 40.0D);
        assertTrue(env.lpShare01 >= 0.0D && env.lpShare01 <= 1.0D);
        assertTrue(env.hpShare01 >= 0.0D && env.hpShare01 <= 1.0D);
        assertTrue(env.classicShare01 >= 0.0D && env.classicShare01 <= 1.0D);
        double sum = env.lpShare01 + env.hpShare01 + env.classicShare01;
        assertEquals(1.0D, sum, 1.0E-9D);
        double weightSum = 0.0D;
        for (StormMode mode : new StormMode[] { StormMode.SINGLE_CELL, StormMode.MULTICELL, StormMode.SQUALL_LINE,
            StormMode.BOW_ECHO, StormMode.MCS, StormMode.SUPERCELL }) {
            double weight = env.weightOf(mode);
            assertTrue(weight >= 0.0D && weight <= 1.0D);
            weightSum += weight;
        }
        assertEquals(1.0D, weightSum, 1.0E-9D);
        assertTrue(Double.isFinite(env.preferredMotionXMps()));
        assertTrue(Double.isFinite(env.preferredMotionZMps()));
    }
}
