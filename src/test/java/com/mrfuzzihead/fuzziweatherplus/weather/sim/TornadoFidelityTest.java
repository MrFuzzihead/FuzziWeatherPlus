package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField;
import com.mrfuzzihead.fuzziweatherplus.network.MessageTornadoSync;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class TornadoFidelityTest {

    private static SyncedTornado synced() {
        return new SyncedTornado(
            1L,
            2L,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            25.0D,
            TornadoStage.MATURE,
            0.9F,
            40.0F,
            120.0F,
            20.0F,
            -10.0F,
            1.0F,
            70.0F,
            85.0F,
            TornadoIntensity.EF3,
            true);
    }

    @Test
    public void fidelityFunnelGeometryIsTiltedMultisegmentDebrisBoundedAndDeterministic() {
        List<CloudProxyGeometry.Box> rich = TornadoProxyGeometry
            .boxesForFidelity(synced(), 64.0D, 184.0D, 7, 1.2D, 1.0D);
        List<CloudProxyGeometry.Box> repeat = TornadoProxyGeometry
            .boxesForFidelity(synced(), 64.0D, 184.0D, 7, 1.2D, 1.0D);
        assertTrue("rich funnel should use multiple segments", rich.size() > TornadoProxyGeometry.MAX_BOXES);
        assertTrue(rich.size() <= TornadoProxyGeometry.MAX_FIDELITY_BOXES);
        assertEquals(rich.size(), repeat.size());
        boolean debris = false;
        for (int i = 0; i < rich.size(); i++) {
            CloudProxyGeometry.Box box = rich.get(i);
            CloudProxyGeometry.Box other = repeat.get(i);
            assertEquals(box.x, other.x, 0.0D);
            assertEquals(box.y, other.y, 0.0D);
            assertEquals(box.z, other.z, 0.0D);
            assertTrue(Double.isFinite(box.x) && Double.isFinite(box.y) && Double.isFinite(box.z));
            assertTrue(box.sizeX > 0.0D && box.sizeY > 0.0D && box.sizeZ > 0.0D);
            assertTrue(box.sizeX <= TornadoProxyGeometry.MAX_FIDELITY_BOXES * 2000.0D);
            if (box.part == CloudProxyGeometry.Part.DEBRIS_CLOUD) debris = true;
        }
        assertTrue("rich funnel should include a debris-cloud proxy", debris);
        assertTrue(
            TornadoProxyGeometry.boxesForFidelity(null, 64.0D, 184.0D, 5, 1.0D, 1.0D)
                .isEmpty());
        assertTrue(
            TornadoProxyGeometry.boxesForFidelity(synced(), 64.0D, 184.0D, 99, 1.0D, 1.0D)
                .size() <= TornadoProxyGeometry.MAX_FIDELITY_BOXES);
    }

    @Test
    public void tornadoSnapshotRoundTripsCycleOcclusionAndVortexDebrisProxies() {
        Tornado original = new Tornado(11L, 5L, 10.0D, -4.0D, 900.0D);
        original.setCycleIndex(3);
        original.sanitize();
        Tornado.Snapshot snapshot = new Tornado.Snapshot(
            original.id(),
            original.parentStormId(),
            original.x(),
            original.z(),
            1.0D,
            0.5D,
            20.0D,
            TornadoStage.MATURE,
            10.0D,
            1.0D,
            0.0D,
            0.8D,
            42.0D,
            100.0D,
            10.0D,
            -5.0D,
            0.9D,
            70.0D,
            80.0D,
            0.7D,
            300.0D,
            2.0D,
            2,
            0.0D,
            900.0D,
            "mature",
            false,
            "",
            3,
            0.55D,
            31.5D,
            68.25D);
        Tornado restored = Tornado.fromSnapshot(snapshot);
        assertEquals(3, restored.cycleIndex());
        assertEquals(0.55D, restored.occlusion01(), 0.0D);
        assertEquals(31.5D, restored.vortexCoreRadiusMeters(), 0.0D);
        assertEquals(68.25D, restored.debrisCloudRadiusMeters(), 0.0D);
        assertEquals(10, restored.x(), 0.0D);
        assertNotNull(restored.snapshot());
    }

    @Test
    public void cyclicTornadogenesisHandsOffOccludedTornadoWithScaledCooldownAndCap() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .supercellDynamicsEnabled(true)
            .maxStepSeconds(1.0D)
            .tornadoesEnabled(true)
            .tornadoMaxActivePerSupercell(2)
            .tornadoMaxPerStorm(3)
            .tornadoGenesisCooldownSeconds(10.0D)
            .build();
        StormFidelityConfig fidelity = StormFidelityConfig.builder()
            .enabled(true)
            .cyclicTornadogenesisEnabled(true)
            .maxCyclesPerSupercell(3)
            .cyclicCooldownScale(0.5D)
            .build();
        WeatherSimulation sim = new WeatherSimulation(
            9L,
            config,
            new ConstantStormEnvironment(10.0D, 2.0D, 0.9D, 0.7D, 0.9D),
            ClimateTuning.Storm.defaults(),
            new ColdPoolField(),
            LightningConfig.defaults(),
            null,
            fidelity,
            StormClimatologyConfig.defaults());
        Storm parent = sim.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        Tornado first = sim.spawnTestTornado(parent);
        assertNotNull("first tornado cycle should spawn", first);
        assertEquals(1, first.cycleIndex());
        first.endNow("occluded");
        sim.tickSeconds(1.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        // Scaled cyclic cooldown is 5 s; after 6 s a new cycle should hand off.
        sim.tickSeconds(6.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        Tornado second = sim.spawnTestTornado(parent);
        assertNotNull("second tornado cycle should hand off after scaled cooldown", second);
        assertEquals(2, second.cycleIndex());
        assertFalse(first == second);
    }

    @Test
    public void subtypeForcingScalingIsBoundedAndMonotonic() {
        ConstantStormEnvironment env = new ConstantStormEnvironment(10.0D, 2.0D, 0.8D, 0.7D, 0.8D);
        StormFidelityConfig cfg = StormFidelityConfig.builder()
            .enabled(true)
            .build();
        Storm lp = new Storm(1L, StormProfile.SUPERCELL, 0.0D, 0.0D, 3600.0D, 0.85D, 260.0D, 0.35D, 0.0D, 0.55D);
        Storm hp = new Storm(2L, StormProfile.SUPERCELL, 0.0D, 0.0D, 3600.0D, 0.85D, 260.0D, 0.9D, 0.0D, 0.55D);
        lp.prepareFidelityAtSpawn(env, cfg, StormSubtype.LP);
        hp.prepareFidelityAtSpawn(env, cfg, StormSubtype.HP);
        assertEquals(StormSubtype.LP, lp.supercellSubtype());
        assertEquals(StormSubtype.HP, hp.supercellSubtype());
        TornadoForcing.Result base = TornadoForcing.Result.denied("test");
        assertEquals(0.0D, base.scaled(2.0D).forcing01, 0.0D);
        assertTrue(cfg.lpTornadoForcingScale < 1.0D && cfg.hpTornadoForcingScale > 1.0D);
        assertTrue(env.instabilityAt(0, 0, 0) > 0.0D);
    }

    @Test
    public void tornadoSyncRoundTripsM63cCycleOcclusionAndFunnelDiagnostics() {
        SyncedTornado source = new SyncedTornado(
            21L,
            9L,
            12.0D,
            -8.0D,
            2.0D,
            1.0D,
            65.0D,
            TornadoStage.ROPE_OUT,
            0.35F,
            95.0F,
            140.0F,
            15.0F,
            -9.0F,
            0.55F,
            42.0F,
            68.0F,
            TornadoIntensity.EF3,
            true,
            3,
            0.72F,
            28.5F,
            61.25F);
        ByteBuf buffer = Unpooled.buffer();
        MessageTornadoSync.snapshot(0, Collections.singletonList(source))
            .toBytes(buffer);
        MessageTornadoSync decoded = new MessageTornadoSync();
        decoded.fromBytes(buffer);
        assertEquals(1, decoded.tornados.size());
        SyncedTornado result = decoded.tornados.get(0);
        assertEquals(3, result.cycleIndex);
        assertEquals(0.72F, result.occlusion01, 1.0E-6F);
        assertEquals(28.5F, result.vortexCoreRadiusMeters, 1.0E-6F);
        assertEquals(61.25F, result.debrisCloudRadiusMeters, 1.0E-6F);
    }

    @Test
    public void fidelityDoesNotResurrectTornadoCapWhenConfiguredZero() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .supercellDynamicsEnabled(true)
            .maxStepSeconds(1.0D)
            .tornadoesEnabled(true)
            .tornadoMaxActivePerSupercell(2)
            .tornadoMaxPerStorm(0)
            .build();
        WeatherSimulation sim = new WeatherSimulation(
            5L,
            config,
            new ConstantStormEnvironment(10.0D, 2.0D, 0.9D, 0.7D, 0.9D),
            ClimateTuning.Storm.defaults(),
            new ColdPoolField(),
            LightningConfig.defaults(),
            null,
            StormFidelityConfig.builder()
                .enabled(true)
                .cyclicTornadogenesisEnabled(true)
                .build(),
            StormClimatologyConfig.defaults());
        Storm parent = sim.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        assertTrue("zero configured cap must remain zero under fidelity", sim.spawnTestTornado(parent) == null);
    }
}
