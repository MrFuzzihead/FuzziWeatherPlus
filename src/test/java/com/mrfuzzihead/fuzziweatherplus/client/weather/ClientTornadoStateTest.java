package com.mrfuzzihead.fuzziweatherplus.client.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.network.MessageTornadoSync;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoIntensity;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;

public class ClientTornadoStateTest {

    private static final float EPSILON = 1.0E-4F;

    @Test
    public void snapshotActivatesTheMirrorAndClearRemovesIt() {
        ClientTornadoState.clear();
        assertEquals(Integer.MIN_VALUE, ClientTornadoState.dimension());
        ClientTornadoState.handle(MessageTornadoSync.snapshot(0, Collections.singletonList(full(1L, 0.0D, 0.0D))));

        assertEquals(0, ClientTornadoState.dimension());
        assertTrue(ClientTornadoState.isActive(0));
        assertFalse(ClientTornadoState.isActive(-1));
        assertFalse(ClientTornadoState.isActive((net.minecraft.world.World) null));
        assertEquals(
            1,
            ClientTornadoState.tornados()
                .size());

        ClientTornadoState.handle(MessageTornadoSync.clear(0));
        assertFalse(ClientTornadoState.isActive(0));
        assertTrue(
            ClientTornadoState.tornados()
                .isEmpty());
    }

    @Test
    public void dimensionChangeClearsPreviousTornados() {
        ClientTornadoState.clear();
        ClientTornadoState.handle(MessageTornadoSync.snapshot(0, Collections.singletonList(full(1L, 0.0D, 0.0D))));
        ClientTornadoState.handle(MessageTornadoSync.snapshot(1, Collections.singletonList(full(2L, 50.0D, 50.0D))));

        assertEquals(1, ClientTornadoState.dimension());
        assertEquals(
            1,
            ClientTornadoState.tornados()
                .size());
        assertEquals(
            2L,
            ClientTornadoState.tornados()
                .get(0).id);
        assertFalse(ClientTornadoState.isActive(0));
        assertTrue(ClientTornadoState.isActive(1));
        ClientTornadoState.clear();
    }

    @Test
    public void newTornadoFadesInFromZeroStrengthAndCondensation() {
        ClientTornadoState.clear();
        SyncedTornado first = full(1L, 0.0D, 0.0D);
        SyncedTornado incoming = full(2L, 100.0D, 0.0D);
        ClientTornadoState.handle(MessageTornadoSync.snapshot(0, Collections.singletonList(first)));
        ClientTornadoState.handle(MessageTornadoSync.snapshot(0, Arrays.asList(first, incoming)));

        SyncedTornado seeded = find(2L);
        assertNotNull(seeded);
        assertEquals(0.0F, seeded.strength01, 0.0F);
        assertEquals(0.0F, seeded.condensation01, 0.0F);

        ClientTornadoState.tick();
        SyncedTornado fading = find(2L);
        assertTrue(fading.strength01 > 0.0F && fading.strength01 < incoming.strength01);
        assertTrue(fading.condensation01 > 0.0F && fading.condensation01 < incoming.condensation01);
        assertEquals(incoming.heightMeters, fading.heightMeters, EPSILON);

        for (int i = 0; i < 9; i++) ClientTornadoState.tick();
        SyncedTornado complete = find(2L);
        assertEquals(incoming.strength01, complete.strength01, EPSILON);
        assertEquals(incoming.condensation01, complete.condensation01, EPSILON);
        assertEquals(incoming.heightMeters, complete.heightMeters, EPSILON);
        ClientTornadoState.clear();
    }

    @Test
    public void continuousFieldsInterpolateAndDiscreteFieldsFollowTheTarget() {
        ClientTornadoState.clear();
        SyncedTornado from = new SyncedTornado(
            1L,
            5L,
            0.0D,
            0.0D,
            1.0D,
            -1.0D,
            10.0D,
            TornadoStage.NASCENT,
            0.2F,
            40.0F,
            20.0F,
            -5.0F,
            2.0F,
            0.1F,
            10.0F,
            20.0F,
            TornadoIntensity.EFU,
            true);
        SyncedTornado to = new SyncedTornado(
            1L,
            5L,
            100.0D,
            -50.0D,
            3.0D,
            1.0D,
            20.0D,
            TornadoStage.MATURE,
            0.8F,
            120.0F,
            160.0F,
            15.0F,
            -8.0F,
            0.9F,
            45.0F,
            60.0F,
            TornadoIntensity.EF3,
            false);
        ClientTornadoState.handle(MessageTornadoSync.snapshot(0, Collections.singletonList(from)));
        ClientTornadoState.handle(MessageTornadoSync.snapshot(0, Collections.singletonList(to)));

        for (int i = 0; i < 5; i++) ClientTornadoState.tick();
        SyncedTornado mid = find(1L);
        assertEquals(TornadoStage.MATURE, mid.stage);
        assertEquals(TornadoIntensity.EF3, mid.efProxy);
        assertFalse(mid.simulated);
        assertTrue(mid.x > 0.0D && mid.x < 100.0D);
        assertTrue(mid.z > -50.0D && mid.z < 0.0D);
        assertTrue(mid.velocityXMps > 1.0D && mid.velocityXMps < 3.0D);
        assertTrue(mid.velocityZMps > -1.0D && mid.velocityZMps < 1.0D);
        assertTrue(mid.ageSeconds > 10.0D && mid.ageSeconds < 20.0D);
        assertTrue(mid.strength01 > 0.2F && mid.strength01 < 0.8F);
        assertTrue(mid.radiusMeters > 40.0F && mid.radiusMeters < 120.0F);
        assertTrue(mid.heightMeters > 20.0F && mid.heightMeters < 160.0F);
        assertTrue(mid.tiltX > -5.0F && mid.tiltX < 15.0F);
        assertTrue(mid.tiltZ > -8.0F && mid.tiltZ < 2.0F);
        assertTrue(mid.condensation01 > 0.1F && mid.condensation01 < 0.9F);
        assertTrue(mid.windMps > 10.0F && mid.windMps < 45.0F);
        assertTrue(mid.peakWindMps > 20.0F && mid.peakWindMps < 60.0F);

        for (int i = 0; i < 5; i++) ClientTornadoState.tick();
        SyncedTornado end = find(1L);
        assertEquals(100.0D, end.x, 1.0E-6D);
        assertEquals(-50.0D, end.z, 1.0E-6D);
        assertEquals(3.0D, end.velocityXMps, 1.0E-6D);
        assertEquals(1.0D, end.velocityZMps, 1.0E-6D);
        assertEquals(20.0D, end.ageSeconds, 1.0E-6D);
        assertEquals(0.8F, end.strength01, EPSILON);
        assertEquals(120.0F, end.radiusMeters, EPSILON);
        assertEquals(160.0F, end.heightMeters, EPSILON);
        assertEquals(15.0F, end.tiltX, EPSILON);
        assertEquals(-8.0F, end.tiltZ, EPSILON);
        assertEquals(0.9F, end.condensation01, EPSILON);
        assertEquals(45.0F, end.windMps, EPSILON);
        assertEquals(60.0F, end.peakWindMps, EPSILON);
        ClientTornadoState.clear();
    }

    @Test
    public void removedTornadoFadesOutBeforeDisappearing() {
        ClientTornadoState.clear();
        SyncedTornado original = full(1L, 0.0D, 0.0D);
        ClientTornadoState.handle(MessageTornadoSync.snapshot(0, Collections.singletonList(original)));
        ClientTornadoState.handle(MessageTornadoSync.snapshot(0, Collections.<SyncedTornado>emptyList()));

        ClientTornadoState.tick();
        assertTrue(ClientTornadoState.isActive(0));
        SyncedTornado fading = find(1L);
        assertNotNull(fading);
        assertTrue(fading.strength01 > 0.0F && fading.strength01 < original.strength01);
        assertTrue(fading.condensation01 > 0.0F && fading.condensation01 < original.condensation01);
        assertTrue(fading.heightMeters > 0.0F && fading.heightMeters < original.heightMeters);
        assertEquals(TornadoStage.MATURE, fading.stage);
        assertEquals(TornadoIntensity.EF2, fading.efProxy);

        for (int i = 0; i < 10; i++) ClientTornadoState.tick();
        assertFalse(ClientTornadoState.isActive(0));
        assertTrue(
            ClientTornadoState.tornados()
                .isEmpty());
        ClientTornadoState.clear();
    }

    @Test
    public void nearestTornadoSelectsTheClosestWithinRange() {
        ClientTornadoState.clear();
        ClientTornadoState.handle(
            MessageTornadoSync
                .snapshot(0, Arrays.asList(full(1L, 0.0D, 0.0D), full(2L, 100.0D, 0.0D), full(3L, 50.0D, 50.0D))));

        assertEquals(1L, ClientTornadoState.nearestTornado(10.0D, 0.0D, 30.0D).id);
        assertEquals(2L, ClientTornadoState.nearestTornado(90.0D, 0.0D, 30.0D).id);
        assertEquals(3L, ClientTornadoState.nearestTornado(50.0D, 40.0D, 30.0D).id);
        assertNull(ClientTornadoState.nearestTornado(500.0D, 500.0D, 30.0D));
        assertNull(ClientTornadoState.nearestTornado(0.0D, 0.0D, -1.0D));
        ClientTornadoState.clear();
    }

    @Test
    public void tornadosViewIsImmutableAndSnapshotLike() {
        ClientTornadoState.clear();
        ClientTornadoState.handle(MessageTornadoSync.snapshot(0, Collections.singletonList(full(1L, 0.0D, 0.0D))));
        List<SyncedTornado> view = ClientTornadoState.tornados();
        assertEquals(1, view.size());
        try {
            view.add(full(2L, 10.0D, 10.0D));
            fail("expected unmodifiable tornados view");
        } catch (UnsupportedOperationException expected) {
            // expected
        }
        ClientTornadoState.clear();
        assertEquals(1, view.size());
        assertTrue(
            ClientTornadoState.tornados()
                .isEmpty());
    }

    private static SyncedTornado find(long id) {
        for (SyncedTornado tornado : ClientTornadoState.tornados()) {
            if (tornado.id == id) return tornado;
        }
        return null;
    }

    private static SyncedTornado full(long id, double x, double z) {
        return new SyncedTornado(
            id,
            4L,
            x,
            z,
            2.0D,
            -1.0D,
            30.0D,
            TornadoStage.MATURE,
            0.8F,
            100.0F,
            120.0F,
            6.0F,
            -4.0F,
            0.6F,
            35.0F,
            50.0F,
            TornadoIntensity.EF2,
            true);
    }
}
