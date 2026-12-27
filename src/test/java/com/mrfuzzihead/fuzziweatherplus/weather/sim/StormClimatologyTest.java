package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;

public class StormClimatologyTest {

    private static StormClimatologyConfig config(boolean enabled) {
        return StormClimatologyConfig.builder()
            .enabled(enabled)
            .seasonPeriodDays(7.0D)
            .regimePeriodDays(2.0D)
            .baseSpawnIntervalSeconds(30.0D)
            .supercellShare(1.0D)
            .singleShare(0.0D)
            .multicellShare(0.0D)
            .squallShare(0.0D)
            .bowShare(0.0D)
            .mcsShare(0.0D)
            .lpShare(0.5D)
            .hpShare(0.3D)
            .build();
    }

    @Test
    public void envelopesAreDeterministicReproducibleBoundedAndTimeVarying() {
        StormClimatologyConfig cfg = config(true);
        StormClimatologyModel.Envelope first = StormClimatologyModel.envelopeAt(cfg, 42L, 0.0D);
        StormClimatologyModel.Envelope repeat = StormClimatologyModel.envelopeAt(cfg, 42L, 0.0D);
        StormClimatologyModel.Envelope later = StormClimatologyModel.envelopeAt(cfg, 42L, 3.5D * 86400.0D);
        assertEquals(first.season01, repeat.season01, 0.0D);
        assertEquals(first.spawnIntervalSeconds, repeat.spawnIntervalSeconds, 0.0D);
        assertEquals(first.intensityMean01, repeat.intensityMean01, 0.0D);
        assertTrue(first.spawnIntervalSeconds >= 15.0D && first.spawnIntervalSeconds <= 7200.0D);
        assertTrue(first.season01 >= 0.0D && first.season01 <= 1.0D);
        assertTrue(first.regime01 >= 0.0D && first.regime01 <= 1.0D);
        assertTrue(first.intensityMean01 >= 0.0D && first.intensityMean01 <= 1.0D);
        assertTrue(first.hailPropensity01 >= 0.0D && first.hailPropensity01 <= 1.0D);
        assertTrue(first.tornadoPropensity01 >= 0.0D && first.tornadoPropensity01 <= 1.0D);
        assertTrue(first.preferredMotionBearingDegrees >= 0.0D && first.preferredMotionBearingDegrees <= 360.0D);
        assertTrue(first.preferredMotionSpeedMps >= 0.0D && first.preferredMotionSpeedMps <= 40.0D);
        assertTrue(first.lpShare01 + first.hpShare01 + first.classicShare01 >= 0.99D);
        assertTrue(Double.isFinite(first.preferredMotionXMps()) && Double.isFinite(first.preferredMotionZMps()));
        double totalWeight = 0.0D;
        for (StormMode mode : StormMode.values()) totalWeight += first.weightOf(mode);
        assertEquals(1.0D, totalWeight, 1.0E-9D);
        assertEquals(1.0D, first.weightOf(StormMode.SUPERCELL), 1.0E-9D);
        assertTrue(
            "later time should change the deterministic seasonal/regime envelope",
            Math.abs(later.season01 - first.season01) > 1.0E-6D || Math.abs(later.regime01 - first.regime01) > 1.0E-6D
                || Math.abs(later.spawnIntervalSeconds - first.spawnIntervalSeconds) > 1.0E-6D);
        assertEquals(StormMode.SUPERCELL, StormClimatologyModel.selectMode(first, 0.45D));
        assertTrue(first.lpShare01 > 0.0D && first.hpShare01 > 0.0D && first.classicShare01 > 0.0D);
        StormSubtype lp = StormClimatologyModel.selectSubtype(first, first.lpShare01 * 0.5D);
        StormSubtype hp = StormClimatologyModel.selectSubtype(first, first.lpShare01 + first.hpShare01 * 0.5D);
        StormSubtype classic = StormClimatologyModel
            .selectSubtype(first, Math.min(0.999D, first.lpShare01 + first.hpShare01 + first.classicShare01 * 0.5D));
        assertEquals(StormSubtype.LP, lp);
        assertEquals(StormSubtype.HP, hp);
        assertEquals(StormSubtype.CLASSIC, classic);
    }

    @Test
    public void enabledSimulationSpawnsDeterministicallyWithLongRunClimatologyStatsAndPersistence() {
        SimulationConfig simConfig = SimulationConfig.builder()
            .autoSpawn(true)
            .maxStorms(8)
            .spawnIntervalSeconds(30.0D)
            .initialSpawnDelaySeconds(0.0D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .build();
        StormFidelityConfig fidelity = StormFidelityConfig.builder()
            .enabled(true)
            .build();
        WeatherSimulation first = new WeatherSimulation(
            123L,
            simConfig,
            new ConstantStormEnvironment(10.0D, 2.0D, 0.85D, 0.75D, 0.85D),
            ClimateTuning.Storm.defaults(),
            new com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField(),
            LightningConfig.defaults(),
            null,
            fidelity,
            config(true));
        WeatherObserver observer = new WeatherObserver(0.0D, 0.0D);
        for (int i = 0; i < 180; i++) {
            first.tickSeconds(1.0D, Collections.singletonList(observer));
        }
        StormClimatologyModel.Stats stats = first.climatologyStats();
        assertTrue("climatology should produce gusts", stats.spawnCount() > 0L);
        assertEquals(stats.spawnCount(), stats.modeCount(StormMode.SUPERCELL));
        assertTrue(stats.meanIntensity() > 0.0D && stats.meanIntensity() <= 1.0D);
        assertTrue(stats.meanHail() >= 0.0D && stats.meanHail() <= 1.0D);
        assertTrue(stats.trackDistanceMeters() >= 0.0D);
        assertEquals(
            stats.spawnCount(),
            stats.subtypeCount(StormSubtype.LP) + stats.subtypeCount(StormSubtype.CLASSIC)
                + stats.subtypeCount(StormSubtype.HP));

        WeatherSimulation second = new WeatherSimulation(
            123L,
            simConfig,
            new ConstantStormEnvironment(10.0D, 2.0D, 0.85D, 0.75D, 0.85D),
            ClimateTuning.Storm.defaults(),
            new com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField(),
            LightningConfig.defaults(),
            null,
            fidelity,
            config(true));
        for (int i = 0; i < 180; i++) {
            second.tickSeconds(1.0D, Collections.singletonList(observer));
        }
        assertEquals(
            stats.spawnCount(),
            second.climatologyStats()
                .spawnCount());
        assertEquals(
            stats.meanIntensity(),
            second.climatologyStats()
                .meanIntensity(),
            1.0E-12D);
        assertEquals(
            stats.trackDistanceMeters(),
            second.climatologyStats()
                .trackDistanceMeters(),
            1.0E-9D);
        assertEquals(
            first.field()
                .size(),
            second.field()
                .size());
        if (!first.field()
            .storms()
            .isEmpty()) {
            assertEquals(
                first.field()
                    .storms()
                    .get(0)
                    .x(),
                second.field()
                    .storms()
                    .get(0)
                    .x(),
                1.0E-12D);
        }

        WeatherSnapshot snapshot = first.snapshot();
        assertTrue(snapshot.climatology != null);
        WeatherSimulation restored = new WeatherSimulation(
            123L,
            simConfig,
            new ConstantStormEnvironment(10.0D, 2.0D, 0.85D, 0.75D, 0.85D),
            ClimateTuning.Storm.defaults(),
            new com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField(),
            LightningConfig.defaults(),
            null,
            fidelity,
            config(true));
        restored.restore(snapshot);
        assertEquals(
            stats.spawnCount(),
            restored.climatologyStats()
                .spawnCount());
        assertEquals(
            stats.trackDistanceMeters(),
            restored.climatologyStats()
                .trackDistanceMeters(),
            1.0E-12D);
    }

    @Test
    public void disabledClimatologyLeavesLegacySpawningStatsEmptyAndSnapshotNull() {
        SimulationConfig simConfig = SimulationConfig.builder()
            .autoSpawn(true)
            .maxStorms(4)
            .spawnIntervalSeconds(60.0D)
            .initialSpawnDelaySeconds(0.0D)
            .maxStepSeconds(1.0D)
            .build();
        WeatherSimulation sim = new WeatherSimulation(
            7L,
            simConfig,
            new ConstantStormEnvironment(10.0D, 2.0D, 0.8D, 0.7D, 0.7D),
            ClimateTuning.Storm.defaults(),
            new com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField(),
            LightningConfig.defaults(),
            null,
            StormFidelityConfig.defaults(),
            config(false));
        sim.tickSeconds(180.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        assertEquals(
            0L,
            sim.climatologyStats()
                .spawnCount());
        assertFalse(sim.snapshot().climatology != null);
    }
}
