package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class StormMorphologyFidelityTest {

    private static StormFidelityConfig fidelity() {
        return StormFidelityConfig.builder()
            .enabled(true)
            .build();
    }

    private static ConstantStormEnvironment env(double moisture, double instability) {
        return new ConstantStormEnvironment(8.0D, 4.0D, moisture, 0.7D, instability);
    }

    private static Storm storm(StormMode mode, double moisture) {
        StormProfile profile = StormProfile.forMode(mode);
        Storm storm = new Storm(1L, profile, 0.0D, 0.0D, 3600.0D, 0.85D, 260.0D, moisture, 0.0D, 0.55D);
        storm.forceMature();
        return storm;
    }

    @Test
    public void disabledFidelityPreservesLegacyStormAndZeroDiagnostics() {
        Storm storm = storm(StormMode.SUPERCELL, 0.9D);
        ConstantStormEnvironment env = env(0.9D, 0.8D);
        for (int i = 0; i < 5; i++) storm.tick(0.05D, env, SimulationConfig.defaults(), 0.5D);
        assertEquals(StormSubtype.NONE, storm.supercellSubtype());
        assertEquals(0.0D, storm.anvil01(), 0.0D);
        assertEquals(0.0D, storm.outflow01(), 0.0D);
        assertEquals(0.0D, storm.precipitationEfficiency01(), 0.0D);
        assertEquals(0.0D, storm.coldPoolCoupling01(), 0.0D);
        assertEquals(0.0D, storm.hailSizeMm(), 0.0D);
    }

    @Test
    public void lpHpClassicSubtypesHaveDistinctMorphologyAndBoundedDiagnostics() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .supercellDynamicsEnabled(true)
            .build();
        Storm lp = storm(StormMode.SUPERCELL, 0.35D);
        Storm classic = storm(StormMode.SUPERCELL, 0.66D);
        Storm hp = storm(StormMode.SUPERCELL, 0.92D);
        lp.prepareFidelityAtSpawn(env(0.35D, 0.75D), fidelity(), null);
        classic.prepareFidelityAtSpawn(env(0.66D, 0.75D), fidelity(), null);
        hp.prepareFidelityAtSpawn(env(0.92D, 0.75D), fidelity(), null);
        for (int i = 0; i < 4; i++) {
            lp.tick(0.25D, env(0.35D, 0.75D), config, 0.6D, null, fidelity());
            classic.tick(0.25D, env(0.66D, 0.75D), config, 0.6D, null, fidelity());
            hp.tick(0.25D, env(0.92D, 0.75D), config, 0.6D, null, fidelity());
        }
        assertEquals(StormSubtype.LP, lp.supercellSubtype());
        assertEquals(StormSubtype.CLASSIC, classic.supercellSubtype());
        assertEquals(StormSubtype.HP, hp.supercellSubtype());
        assertTrue(lp.anvil01() > hp.anvil01());
        assertTrue(
            "hail sizes lp=" + lp.hailSizeMm()
                + " classic="
                + classic.hailSizeMm()
                + " hp="
                + hp.hailSizeMm()
                + " hailIntensity lp="
                + lp.hailIntensity()
                + " classic="
                + classic.hailIntensity()
                + " hp="
                + hp.hailIntensity(),
            lp.hailSizeMm() >= classic.hailSizeMm() && classic.hailSizeMm() >= hp.hailSizeMm());
        assertTrue(hp.outflow01() >= classic.outflow01());
        assertTrue(hp.precipitationEfficiency01() >= classic.precipitationEfficiency01());
        assertTrue(classic.precipitationEfficiency01() >= lp.precipitationEfficiency01());
        assertTrue(hp.coldPoolCoupling01() > lp.coldPoolCoupling01());
        assertTrue(lp.overshootingTop01() >= hp.overshootingTop01());
        assertTrue(lp.updraft01() >= 0.0D && lp.updraft01() <= 1.0D);
        for (Storm s : new Storm[] { lp, classic, hp }) {
            assertTrue(s.anvil01() >= 0.0D && s.anvil01() <= 1.0D);
            assertTrue(s.outflow01() >= 0.0D && s.outflow01() <= 1.0D);
            assertTrue(s.overshootingTop01() >= 0.0D && s.overshootingTop01() <= 1.0D);
            assertTrue(s.coldPoolCoupling01() >= 0.0D && s.coldPoolCoupling01() <= 1.0D);
            assertTrue(s.precipitationEfficiency01() >= 0.0D && s.precipitationEfficiency01() <= 1.0D);
            assertTrue(Double.isFinite(s.hailSizeMm()) && s.hailSizeMm() >= 0.0D && s.hailSizeMm() <= 200.0D);
        }
    }

    @Test
    public void mcsBowCouplingBoostsOrganizationAndPreservesSnapshotFields() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .build();
        ConstantStormEnvironment env = env(0.8D, 0.7D);
        Storm bow = storm(StormMode.BOW_ECHO, 0.8D);
        Storm single = storm(StormMode.SINGLE_CELL, 0.8D);
        for (int i = 0; i < 8; i++) {
            bow.tick(0.25D, env, config, 0.8D, null, fidelity());
            single.tick(0.25D, env, config, 0.8D, null, fidelity());
        }
        assertTrue(bow.organizationCoupling01() > single.organizationCoupling01());
        assertTrue(bow.organization01() > single.organization01());
        assertTrue(bow.outflow01() > single.outflow01());

        StormSnapshot snapshot = bow.snapshot();
        baroclinicSnapshotCheck(snapshot);
        Storm restored = Storm.fromSnapshot(snapshot, config);
        assertEquals(bow.supercellSubtype(), restored.supercellSubtype());
        assertEquals(bow.anvil01(), restored.anvil01(), 1.0E-12D);
        assertEquals(bow.outflow01(), restored.outflow01(), 1.0E-12D);
        assertEquals(bow.coldPoolCoupling01(), restored.coldPoolCoupling01(), 1.0E-12D);
        assertEquals(bow.precipitationEfficiency01(), restored.precipitationEfficiency01(), 1.0E-12D);
        assertEquals(bow.hailSizeMm(), restored.hailSizeMm(), 1.0E-12D);
    }

    private static void baroclinicSnapshotCheck(StormSnapshot snapshot) {
        assertTrue(snapshot.outflow01 >= 0.0D && snapshot.outflow01 <= 1.0D);
        assertTrue(snapshot.anvil01 >= 0.0D && snapshot.anvil01 <= 1.0D);
        assertTrue(snapshot.hailSizeMm >= 0.0D && snapshot.hailSizeMm <= 200.0D);
    }

    @Test
    public void syncedStormCodecRoundTripsFidelityDiagnostics() {
        SyncedStorm storm = new SyncedStorm(
            9L,
            0.0D,
            0.0D,
            200.0D,
            0.8F,
            PrecipitationType.RAIN,
            StormMode.SUPERCELL,
            0.5F,
            1.0F,
            0.0F,
            LifecycleStage.MATURE,
            4.0D,
            2.0D,
            600.0D,
            0.4F,
            true,
            0.6F,
            0.5F,
            0.4F,
            1200.0D,
            25.0D,
            MoverHand.RIGHT,
            StormRotation.Stage.MATURE,
            0.6F,
            300.0F,
            10.0F,
            5.0F,
            0.2F,
            0.3F,
            0.5F,
            0.4F,
            0.2F,
            0.3F,
            0.4F,
            true,
            0.5F,
            0.4F,
            2.0F,
            StormSubtype.HP,
            0.33F,
            0.44F,
            0.88F,
            65.0F);
        MessageWeatherSync message = new MessageWeatherSync(
            MessageWeatherSync.SNAPSHOT,
            0,
            0.55F,
            Collections.singletonList(storm));
        ByteBuf buffer = Unpooled.buffer();
        message.toBytes(buffer);
        MessageWeatherSync decoded = new MessageWeatherSync();
        decoded.fromBytes(buffer);
        assertEquals(1, decoded.storms.size());
        SyncedStorm result = decoded.storms.get(0);
        assertEquals(StormSubtype.HP, result.supercellSubtype);
        assertEquals(0.33F, result.anvil01, 0.0F);
        assertEquals(0.44F, result.coldPoolCoupling01, 0.0F);
        assertEquals(0.88F, result.precipitationEfficiency01, 0.0F);
        assertEquals(65.0F, result.hailSizeMm, 0.0F);
        assertFalse(result.supercellSubtype == StormSubtype.NONE);
    }

    @Test
    public void splitChildPreservesParentSubtypeFidelityDiagnosticsAndClimatologyMotion() {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .supercellDynamicsEnabled(true)
            .build();
        Storm parent = storm(StormMode.SUPERCELL, 0.9D);
        ConstantStormEnvironment env = env(0.9D, 0.8D);
        parent.prepareFidelityAtSpawn(env, fidelity(), StormSubtype.HP);
        parent.applyClimatologyMotion(7.5D, -3.25D);
        for (int i = 0; i < 3; i++) parent.tick(0.25D, env, config, 0.8D, null, fidelity());
        assertEquals(StormSubtype.HP, parent.supercellSubtype());
        assertTrue(parent.anvil01() > 0.0D);
        Storm child = Storm.createSplitChild(99L, parent, MoverHand.LEFT, 25.0D, -15.0D, config);
        assertEquals(StormSubtype.HP, child.supercellSubtype());
        assertEquals(parent.anvil01(), child.anvil01(), 1.0E-12D);
        assertEquals(parent.outflow01(), child.outflow01(), 1.0E-12D);
        assertEquals(parent.coldPoolCoupling01(), child.coldPoolCoupling01(), 1.0E-12D);
        assertEquals(parent.precipitationEfficiency01(), child.precipitationEfficiency01(), 1.0E-12D);
        assertEquals(parent.hailSizeMm(), child.hailSizeMm(), 1.0E-12D);
        assertTrue(child.climatologyMotionActive());
        assertEquals(7.5D, child.climatologyMotionX(), 0.0D);
        assertEquals(-3.25D, child.climatologyMotionZ(), 0.0D);
    }
}
