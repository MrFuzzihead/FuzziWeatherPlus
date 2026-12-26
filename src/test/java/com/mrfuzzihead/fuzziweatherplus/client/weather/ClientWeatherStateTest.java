package com.mrfuzzihead.fuzziweatherplus.client.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import net.minecraft.world.World;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.network.MessageWarningSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardSeverity;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardType;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningState;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedLightning;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

public class ClientWeatherStateTest {

    @Test
    public void syncSnapshotActivatesTheClientFieldAndClearRemovesIt() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 400.0D, 0.8F))));

        assertTrue(ClientWeatherState.isActive(0));
        assertTrue(ClientWeatherState.intensityAt(0, 0.0D, 0.0D) > 0.5F);

        ClientWeatherState
            .handle(new MessageWeatherSync(MessageWeatherSync.CLEAR, 0, 0.0F, Collections.<SyncedStorm>emptyList()));

        assertFalse(ClientWeatherState.isActive(0));
        assertTrue(ClientWeatherState.intensityAt(0, 0.0D, 0.0D) <= 0.0F);
    }

    @Test
    public void shapesInterpolateBetweenSnapshots() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 300.0D, 0.8F))));
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(new SyncedStorm(1L, 100.0D, 0.0D, 300.0D, 0.8F))));

        ClientWeatherState.tick();
        ClientWeatherState.tick();
        ClientWeatherState.tick();
        ClientWeatherState.tick();
        ClientWeatherState.tick();

        SyncedStorm mid = ClientWeatherState.field()
            .storms()
            .get(0);
        assertTrue(mid.x > 0.0D && mid.x < 100.0D);

        for (int i = 0; i < 5; i++) ClientWeatherState.tick();
        SyncedStorm end = ClientWeatherState.field()
            .storms()
            .get(0);
        assertTrue(Math.abs(end.x - 100.0D) < 1.0E-6D);
        ClientWeatherState.clear();
    }

    @Test
    public void interpolationPreservesModeAndSquallOrientation() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(
                    new SyncedStorm(
                        1L,
                        0.0D,
                        0.0D,
                        300.0D,
                        0.8F,
                        PrecipitationType.RAIN,
                        StormMode.SQUALL_LINE,
                        0.4F,
                        2.6F,
                        1.2F))));
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(
                    new SyncedStorm(
                        1L,
                        100.0D,
                        0.0D,
                        300.0D,
                        0.8F,
                        PrecipitationType.RAIN,
                        StormMode.SQUALL_LINE,
                        0.4F,
                        2.6F,
                        1.8F))));

        for (int i = 0; i < 5; i++) ClientWeatherState.tick();
        SyncedStorm mid = ClientWeatherState.field()
            .storms()
            .get(0);
        assertTrue(mid.mode == StormMode.SQUALL_LINE);
        assertTrue(mid.elongation > 2.0F);
        assertTrue(mid.orientation > 1.2F && mid.orientation < 1.8F);
        ClientWeatherState.clear();
    }

    @Test
    public void removedStormFadesOutBeforeDisappearing() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 300.0D, 0.8F))));
        ClientWeatherState.handle(
            new MessageWeatherSync(MessageWeatherSync.SNAPSHOT, 0, 0.55F, Collections.<SyncedStorm>emptyList()));

        ClientWeatherState.tick();
        assertTrue(ClientWeatherState.isActive(0));
        assertTrue(
            ClientWeatherState.field()
                .storms()
                .get(0).intensity > 0.0F);

        for (int i = 0; i < 10; i++) ClientWeatherState.tick();
        assertFalse(ClientWeatherState.isActive(0));
        ClientWeatherState.clear();
    }

    @Test
    public void precipitationTypeComesFromTheSyncedServerStorm() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 400.0D, 0.8F, PrecipitationType.SNOW))));

        assertEquals(PrecipitationType.SNOW, ClientWeatherState.typeAt(0, 0.0D, 0.0D));
        ClientWeatherState.clear();
    }

    @Test
    public void barometerToggleIsClientLocalAndClearsWithTheField() {
        ClientWeatherState.clear();
        assertFalse(ClientWeatherState.isBarometerPinned());
        ClientWeatherState.toggleBarometer();
        assertTrue(ClientWeatherState.isBarometerPinned());
        ClientWeatherState.clear();
        assertFalse(ClientWeatherState.isBarometerPinned());
    }

    @Test
    public void atmosphereAndLightningSyncIntoTheClient() {
        ClientWeatherState.clear();
        SyncedAtmosphere atmosphere = new SyncedAtmosphere(
            Collections
                .singletonList(new SyncedAtmosphere.Front(1L, 0.0D, 0.0D, 1.0D, 0.0D, 40.0D, 200.0D, 0.7D, true)),
            Collections.<SyncedAtmosphere.ColdPool>emptyList(),
            Collections.<SyncedAtmosphere.Pressure>emptyList(),
            Collections.singletonList(new SyncedAtmosphere.Wind(1L, 0.0D, 0.0D, 8.0D, 2.0D)));
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 400.0D, 0.8F)),
                atmosphere,
                Collections.singletonList(new SyncedLightning(1L, 0.0D, 0.0D, 0.8D, 12.0D))));

        assertTrue(ClientWeatherState.atmosphere().fronts.size() == 1);
        assertTrue(ClientWeatherState.nearestWind(0.0D, 0.0D).windXMps > 7.0D);
        assertTrue(ClientWeatherState.lightningFlash() > 0.0F);
        assertTrue(ClientWeatherState.thunderStrengthAt(0) > 0.0F);

        for (int i = 0; i < 30; i++) ClientWeatherState.tick();
        assertTrue(ClientWeatherState.lightningFlash() < 0.01F);
        ClientWeatherState.clear();
    }

    @Test
    public void supercellFieldsInterpolateAndDiscreteFieldsFollowTarget() {
        ClientWeatherState.clear();
        SyncedStorm from = supercell(
            1L,
            0.0D,
            MoverHand.RIGHT,
            StormRotation.Stage.ORGANIZING,
            0.2F,
            120.0F,
            -10.0F,
            5.0F,
            0.1F,
            0.2F,
            0.3F,
            0.4F,
            0.5F,
            0.6F,
            0.1F);
        SyncedStorm to = supercell(
            1L,
            100.0D,
            MoverHand.LEFT,
            StormRotation.Stage.MATURE,
            0.8F,
            220.0F,
            30.0F,
            -15.0F,
            0.9F,
            0.6F,
            0.7F,
            0.8F,
            0.9F,
            0.4F,
            0.9F);
        ClientWeatherState
            .handle(new MessageWeatherSync(MessageWeatherSync.SNAPSHOT, 0, 0.55F, Collections.singletonList(from)));
        ClientWeatherState
            .handle(new MessageWeatherSync(MessageWeatherSync.SNAPSHOT, 0, 0.55F, Collections.singletonList(to)));

        for (int i = 0; i < 5; i++) ClientWeatherState.tick();
        SyncedStorm mid = ClientWeatherState.field()
            .storms()
            .get(0);
        assertEquals(MoverHand.LEFT, mid.moverHand);
        assertEquals(StormRotation.Stage.MATURE, mid.mesocycloneStage);
        assertTrue(mid.updraftRotation01 > 0.2F && mid.updraftRotation01 < 0.8F);
        assertTrue(mid.mesocycloneRadiusMeters > 120.0F && mid.mesocycloneRadiusMeters < 220.0F);
        assertTrue(mid.tiltX > -10.0F && mid.tiltX < 30.0F);
        assertTrue(mid.tiltZ > -15.0F && mid.tiltZ < 5.0F);
        assertTrue(mid.occlusion01 > 0.1F && mid.occlusion01 < 0.9F);
        assertTrue(mid.rfdNotch01 > 0.2F && mid.rfdNotch01 < 0.6F);
        assertTrue(mid.hookEcho01 > 0.3F && mid.hookEcho01 < 0.7F);
        assertTrue(mid.wallCloud01 > 0.4F && mid.wallCloud01 < 0.8F);
        assertTrue(mid.inflow01 > 0.5F && mid.inflow01 < 0.9F);
        assertTrue(mid.outflow01 > 0.4F && mid.outflow01 < 0.6F);
        assertTrue(mid.overshootingTop01 > 0.1F && mid.overshootingTop01 < 0.9F);

        for (int i = 0; i < 5; i++) ClientWeatherState.tick();
        SyncedStorm end = ClientWeatherState.field()
            .storms()
            .get(0);
        assertEquals(0.8F, end.updraftRotation01, 1.0E-4F);
        assertEquals(220.0F, end.mesocycloneRadiusMeters, 1.0E-4F);
        assertEquals(30.0F, end.tiltX, 1.0E-4F);
        assertEquals(-15.0F, end.tiltZ, 1.0E-4F);
        assertEquals(0.9F, end.occlusion01, 1.0E-4F);
        assertEquals(0.6F, end.rfdNotch01, 1.0E-4F);
        assertEquals(0.7F, end.hookEcho01, 1.0E-4F);
        assertEquals(0.8F, end.wallCloud01, 1.0E-4F);
        assertEquals(0.9F, end.inflow01, 1.0E-4F);
        assertEquals(0.4F, end.outflow01, 1.0E-4F);
        assertEquals(0.9F, end.overshootingTop01, 1.0E-4F);
        ClientWeatherState.clear();
    }

    @Test
    public void fadingOutStormPreservesSupercellFieldsWhileIntensityFades() {
        ClientWeatherState.clear();
        SyncedStorm original = supercell(
            1L,
            0.0D,
            MoverHand.RIGHT,
            StormRotation.Stage.ORGANIZING,
            0.3F,
            150.0F,
            8.0F,
            -4.0F,
            0.2F,
            0.3F,
            0.4F,
            0.5F,
            0.6F,
            0.4F,
            0.7F);
        ClientWeatherState
            .handle(new MessageWeatherSync(MessageWeatherSync.SNAPSHOT, 0, 0.55F, Collections.singletonList(original)));
        ClientWeatherState.handle(
            new MessageWeatherSync(MessageWeatherSync.SNAPSHOT, 0, 0.55F, Collections.<SyncedStorm>emptyList()));

        ClientWeatherState.tick();
        SyncedStorm fading = ClientWeatherState.field()
            .storms()
            .get(0);
        assertTrue(fading.intensity > 0.0F && fading.intensity < original.intensity);
        assertEquals(MoverHand.RIGHT, fading.moverHand);
        assertEquals(StormRotation.Stage.ORGANIZING, fading.mesocycloneStage);
        assertEquals(0.3F, fading.updraftRotation01, 1.0E-4F);
        assertEquals(150.0F, fading.mesocycloneRadiusMeters, 1.0E-4F);
        assertEquals(8.0F, fading.tiltX, 1.0E-4F);
        assertEquals(-4.0F, fading.tiltZ, 1.0E-4F);
        assertEquals(0.2F, fading.occlusion01, 1.0E-4F);
        assertEquals(0.3F, fading.rfdNotch01, 1.0E-4F);
        assertEquals(0.4F, fading.hookEcho01, 1.0E-4F);
        assertEquals(0.5F, fading.wallCloud01, 1.0E-4F);
        assertEquals(0.6F, fading.inflow01, 1.0E-4F);
        assertEquals(0.4F, fading.outflow01, 1.0E-4F);
        assertEquals(0.7F, fading.overshootingTop01, 1.0E-4F);
        ClientWeatherState.clear();
    }

    @Test
    public void fadingInStormCopiesSupercellFieldsFromTarget() {
        ClientWeatherState.clear();
        SyncedStorm first = new SyncedStorm(1L, 0.0D, 0.0D, 300.0D, 0.8F);
        SyncedStorm incoming = supercell(
            2L,
            200.0D,
            MoverHand.LEFT,
            StormRotation.Stage.MATURE,
            0.7F,
            200.0F,
            12.0F,
            -6.0F,
            0.8F,
            0.5F,
            0.6F,
            0.7F,
            0.8F,
            0.5F,
            0.9F);
        ClientWeatherState
            .handle(new MessageWeatherSync(MessageWeatherSync.SNAPSHOT, 0, 0.55F, Collections.singletonList(first)));
        ClientWeatherState.handle(
            new MessageWeatherSync(MessageWeatherSync.SNAPSHOT, 0, 0.55F, java.util.Arrays.asList(first, incoming)));

        ClientWeatherState.tick();
        SyncedStorm fading = null;
        for (SyncedStorm storm : ClientWeatherState.field()
            .storms()) {
            if (storm.id == 2L) fading = storm;
        }
        assertTrue(fading != null);
        assertTrue(fading.intensity > 0.0F && fading.intensity < incoming.intensity);
        assertEquals(MoverHand.LEFT, fading.moverHand);
        assertEquals(StormRotation.Stage.MATURE, fading.mesocycloneStage);
        assertEquals(0.7F, fading.updraftRotation01, 1.0E-4F);
        assertEquals(200.0F, fading.mesocycloneRadiusMeters, 1.0E-4F);
        assertEquals(12.0F, fading.tiltX, 1.0E-4F);
        assertEquals(-6.0F, fading.tiltZ, 1.0E-4F);
        assertEquals(0.8F, fading.occlusion01, 1.0E-4F);
        assertEquals(0.5F, fading.rfdNotch01, 1.0E-4F);
        assertEquals(0.6F, fading.hookEcho01, 1.0E-4F);
        assertEquals(0.7F, fading.wallCloud01, 1.0E-4F);
        assertEquals(0.8F, fading.inflow01, 1.0E-4F);
        assertEquals(0.5F, fading.outflow01, 1.0E-4F);
        assertEquals(0.9F, fading.overshootingTop01, 1.0E-4F);
        ClientWeatherState.clear();
    }

    @Test
    public void syncForAnotherDimensionIsNotActiveHere() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                1,
                0.55F,
                Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 400.0D, 0.8F))));

        assertFalse(ClientWeatherState.isActive(0));
        ClientWeatherState.clear();
    }

    @Test
    public void warningSnapshotStoresWarningsAndHazardsAndReturnsCopies() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            MessageWarningSync.snapshot(
                0,
                10.0D,
                Collections.singletonList(warning(1L, 30.0D)),
                Collections.singletonList(hazard(2L, 30.0D))));

        assertEquals(0, ClientWeatherState.warningDimension());
        assertEquals(
            1,
            ClientWeatherState.activeWarnings()
                .size());
        assertEquals(
            1,
            ClientWeatherState.activeWarnings(0)
                .size());
        assertEquals(
            1,
            ClientWeatherState.activeHazards()
                .size());
        assertEquals(
            1,
            ClientWeatherState.activeHazards(0)
                .size());
        assertTrue(ClientWeatherState.hasWarnings(0));
        assertFalse(ClientWeatherState.hasWarnings(1));

        List<WarningAlert> warningsCopy = ClientWeatherState.activeWarnings();
        warningsCopy.clear();
        assertEquals(
            1,
            ClientWeatherState.activeWarnings()
                .size());
        List<ObservedHazard> hazardsCopy = ClientWeatherState.activeHazards();
        hazardsCopy.clear();
        assertEquals(
            1,
            ClientWeatherState.activeHazards()
                .size());

        assertTrue(
            ClientWeatherState.activeWarnings(1)
                .isEmpty());
        assertTrue(
            ClientWeatherState.activeHazards(1)
                .isEmpty());
        assertTrue(
            ClientWeatherState.activeWarnings((World) null)
                .isEmpty());
        assertTrue(
            ClientWeatherState.activeHazards((World) null)
                .isEmpty());
        assertTrue(
            ClientWeatherState.debugWarningLines((World) null)
                .isEmpty());
        assertFalse(ClientWeatherState.hasWarnings((World) null));

        List<String> lines = ClientWeatherState.debugWarningLines(0);
        assertEquals(1, lines.size());
        String line = lines.get(0);
        assertTrue(line.contains("TORNADO"));
        assertTrue(line.contains("SEVERE"));
        assertTrue(line.contains("ISSUED"));
        assertTrue(line.contains("0.85"));
        assertTrue(line.contains("expires"));
        assertTrue(line.contains("Observed TORNADO warning"));
        assertTrue(
            ClientWeatherState.debugWarningLines(1)
                .isEmpty());
        ClientWeatherState.clear();
    }

    @Test
    public void warningSnapshotForAnotherDimensionReplacesStoredWarnings() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            MessageWarningSync.snapshot(
                0,
                10.0D,
                Collections.singletonList(warning(1L, 30.0D)),
                Collections.singletonList(hazard(2L, 30.0D))));
        ClientWeatherState.handle(
            MessageWarningSync.snapshot(
                5,
                4.0D,
                Collections.singletonList(
                    warning(9L, HazardType.HAIL, HazardSeverity.MINOR, WarningState.UPDATED, 0.5D, 20.0D, true)),
                Collections.<ObservedHazard>emptyList()));

        assertEquals(5, ClientWeatherState.warningDimension());
        assertEquals(4.0D, ClientWeatherState.warningTimeSeconds(), 0.0D);
        assertFalse(ClientWeatherState.hasWarnings(0));
        assertTrue(
            ClientWeatherState.activeWarnings(0)
                .isEmpty());
        assertTrue(
            ClientWeatherState.activeHazards(0)
                .isEmpty());
        assertTrue(
            ClientWeatherState.debugWarningLines(0)
                .isEmpty());
        assertEquals(
            1,
            ClientWeatherState.activeWarnings(5)
                .size());
        assertEquals(
            9L,
            ClientWeatherState.activeWarnings(5)
                .get(0).id);
        assertTrue(
            ClientWeatherState.activeHazards(5)
                .isEmpty());

        ClientWeatherState.handle(
            MessageWarningSync
                .snapshot(5, 6.0D, Collections.<WarningAlert>emptyList(), Collections.<ObservedHazard>emptyList()));
        assertEquals(5, ClientWeatherState.warningDimension());
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        assertTrue(
            ClientWeatherState.debugWarningLines(5)
                .isEmpty());
        ClientWeatherState.clear();
    }

    @Test
    public void warningClearPacketClearsStoredWarningsAndHazards() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            MessageWarningSync.snapshot(
                0,
                10.0D,
                Collections.singletonList(warning(1L, 30.0D)),
                Collections.singletonList(hazard(2L, 30.0D))));
        ClientWeatherState.handle(MessageWarningSync.clear(0));

        assertEquals(0, ClientWeatherState.warningDimension());
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        assertTrue(
            ClientWeatherState.activeHazards()
                .isEmpty());
        assertFalse(ClientWeatherState.hasWarnings(0));
        assertTrue(
            ClientWeatherState.debugWarningLines(0)
                .isEmpty());

        ClientWeatherState.handle(
            MessageWarningSync.snapshot(
                0,
                10.0D,
                Collections.singletonList(warning(1L, 30.0D)),
                Collections.singletonList(hazard(2L, 30.0D))));
        ClientWeatherState.handle(MessageWarningSync.clear(-1));
        assertEquals(-1, ClientWeatherState.warningDimension());
        assertFalse(ClientWeatherState.hasWarnings(0));
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        ClientWeatherState.clear();
    }

    @Test
    public void fullClearAndWeatherClearSyncRemoveWarningsWhileSameDimensionSnapshotKeepsThem() {
        ClientWeatherState.clear();
        MessageWarningSync snapshot = MessageWarningSync.snapshot(
            0,
            10.0D,
            Collections.singletonList(warning(1L, 30.0D)),
            Collections.singletonList(hazard(2L, 30.0D)));

        ClientWeatherState.handle(snapshot);
        ClientWeatherState.clear();
        assertEquals(Integer.MIN_VALUE, ClientWeatherState.warningDimension());
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        assertTrue(
            ClientWeatherState.activeHazards()
                .isEmpty());
        assertFalse(ClientWeatherState.hasWarnings(0));
        assertTrue(
            ClientWeatherState.debugWarningLines(0)
                .isEmpty());

        // A weather snapshot for the same dimension must not discard the warning snapshot.
        ClientWeatherState.handle(snapshot);
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 400.0D, 0.8F))));
        assertEquals(
            1,
            ClientWeatherState.activeWarnings(0)
                .size());
        assertEquals(
            1,
            ClientWeatherState.activeHazards(0)
                .size());

        // A weather clear removes warnings too.
        ClientWeatherState
            .handle(new MessageWeatherSync(MessageWeatherSync.CLEAR, 0, 0.0F, Collections.<SyncedStorm>emptyList()));
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        assertTrue(
            ClientWeatherState.activeHazards()
                .isEmpty());

        // A storm snapshot for another dimension removes warnings from the previous dimension.
        ClientWeatherState.clear();
        ClientWeatherState.handle(snapshot);
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                1,
                0.55F,
                Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 400.0D, 0.8F))));
        assertFalse(ClientWeatherState.hasWarnings(0));
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        ClientWeatherState.clear();
    }

    @Test
    public void expiredWarningsAndHazardsArePrunedWhileUnexpiredRemain() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            MessageWarningSync.snapshot(
                0,
                10.0D,
                java.util.Arrays.asList(warning(1L, 12.0D), warning(2L, 30.0D)),
                java.util.Arrays.asList(hazard(3L, 11.0D), hazard(4L, 25.0D))));

        assertEquals(
            2,
            ClientWeatherState.activeWarnings()
                .size());
        assertEquals(
            2,
            ClientWeatherState.activeHazards()
                .size());

        // 30 ticks = 1.5s -> clock 11.5: only the first hazard has expired.
        for (int i = 0; i < 30; i++) ClientWeatherState.tick();
        assertEquals(
            2,
            ClientWeatherState.activeWarnings()
                .size());
        assertEquals(
            1,
            ClientWeatherState.activeHazards()
                .size());
        assertEquals(
            4L,
            ClientWeatherState.activeHazards()
                .get(0).id);

        // 20 more ticks -> clock 12.5: the first warning (expires at 12.0) expires too.
        for (int i = 0; i < 20; i++) ClientWeatherState.tick();
        assertEquals(
            1,
            ClientWeatherState.activeWarnings()
                .size());
        assertEquals(
            2L,
            ClientWeatherState.activeWarnings()
                .get(0).id);
        assertEquals(
            1,
            ClientWeatherState.activeHazards()
                .size());

        // 400 more ticks (20s) -> clock 32.5: everything has expired.
        for (int i = 0; i < 400; i++) ClientWeatherState.tick();
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        assertTrue(
            ClientWeatherState.activeHazards()
                .isEmpty());
        assertFalse(ClientWeatherState.hasWarnings(0));
        assertTrue(
            ClientWeatherState.debugWarningLines(0)
                .isEmpty());
        ClientWeatherState.clear();
    }

    @Test
    public void warningAndHazardExpiryBoundaryRemainsActiveUntilAfterExpires() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            MessageWarningSync.snapshot(
                0,
                10.0D,
                Collections.singletonList(warning(1L, 11.0D)),
                Collections.singletonList(hazard(2L, 11.0D))));
        for (int i = 0; i < 20; i++) ClientWeatherState.tick();
        assertEquals(11.0D, ClientWeatherState.warningTimeSeconds(), 1.0E-9D);
        assertEquals(
            1,
            ClientWeatherState.activeWarnings()
                .size());
        assertEquals(
            1,
            ClientWeatherState.activeHazards()
                .size());
        ClientWeatherState.tick();
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        assertTrue(
            ClientWeatherState.activeHazards()
                .isEmpty());
        ClientWeatherState.clear();
    }

    @Test
    public void emptyOrUnavailableWarningDataProducesNoDebugLines() {
        ClientWeatherState.clear();
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        assertTrue(
            ClientWeatherState.activeHazards()
                .isEmpty());
        assertTrue(
            ClientWeatherState.debugWarningLines(0)
                .isEmpty());
        assertFalse(ClientWeatherState.hasWarnings(0));

        ClientWeatherState.handle(
            MessageWarningSync
                .snapshot(0, 5.0D, Collections.<WarningAlert>emptyList(), Collections.<ObservedHazard>emptyList()));
        assertEquals(0, ClientWeatherState.warningDimension());
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        assertTrue(
            ClientWeatherState.debugWarningLines(0)
                .isEmpty());
        assertFalse(ClientWeatherState.hasWarnings(0));

        // Inactive, already-expired and expired-state warnings are not surfaced.
        WarningAlert inactive = warning(
            1L,
            HazardType.TORNADO,
            HazardSeverity.SEVERE,
            WarningState.ISSUED,
            0.9D,
            20.0D,
            false);
        WarningAlert stale = warning(2L, HazardType.HAIL, HazardSeverity.MINOR, WarningState.ISSUED, 0.9D, 4.0D, true);
        WarningAlert expiredState = warning(
            3L,
            HazardType.TORNADO,
            HazardSeverity.SEVERE,
            WarningState.EXPIRED,
            0.9D,
            20.0D,
            true);
        ClientWeatherState.handle(
            MessageWarningSync.snapshot(
                0,
                5.0D,
                java.util.Arrays.asList(inactive, stale, expiredState),
                Collections.<ObservedHazard>emptyList()));
        assertTrue(
            ClientWeatherState.activeWarnings()
                .isEmpty());
        assertTrue(
            ClientWeatherState.debugWarningLines(0)
                .isEmpty());
        assertFalse(ClientWeatherState.hasWarnings(0));
        ClientWeatherState.clear();
    }

    private static WarningAlert warning(long id, double expiresAtSeconds) {
        return warning(
            id,
            HazardType.TORNADO,
            HazardSeverity.SEVERE,
            WarningState.ISSUED,
            0.85D,
            expiresAtSeconds,
            true);
    }

    private static WarningAlert warning(long id, HazardType type, HazardSeverity severity, WarningState state,
        double confidence01, double expiresAtSeconds, boolean active) {
        return new WarningAlert(
            id,
            type,
            severity,
            state,
            confidence01,
            0.0D,
            0.0D,
            250.0D,
            new double[] { -250.0D, 250.0D, 250.0D, -250.0D },
            new double[] { -250.0D, -250.0D, 250.0D, 250.0D },
            0.0D,
            0.0D,
            expiresAtSeconds,
            active,
            1L,
            2L,
            -1L,
            0,
            "Observed " + type.name() + " warning");
    }

    private static ObservedHazard hazard(long id, double expiresAtSeconds) {
        return new ObservedHazard(
            id,
            HazardType.HAIL,
            HazardSeverity.MODERATE,
            0.7D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            120.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            expiresAtSeconds,
            true,
            2L,
            -1L);
    }

    private static SyncedStorm supercell(long id, double x, MoverHand hand, StormRotation.Stage stage,
        float updraftRotation01, float mesocycloneRadiusMeters, float tiltX, float tiltZ, float occlusion01,
        float rfdNotch01, float hookEcho01, float wallCloud01, float inflow01, float outflow01,
        float overshootingTop01) {
        return new SyncedStorm(
            id,
            x,
            0.0D,
            400.0D,
            0.8F,
            PrecipitationType.RAIN,
            StormMode.SUPERCELL,
            0.2F,
            1.5F,
            0.3F,
            LifecycleStage.MATURE,
            1.0D,
            2.0D,
            60.0D,
            0.4F,
            true,
            0.5F,
            0.1F,
            0.2F,
            1000.0D,
            20.0D,
            hand,
            stage,
            updraftRotation01,
            mesocycloneRadiusMeters,
            tiltX,
            tiltZ,
            occlusion01,
            rfdNotch01,
            hookEcho01,
            wallCloud01,
            inflow01,
            outflow01,
            overshootingTop01);
    }
}
