package com.mrfuzzihead.fuzziweatherplus.client.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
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
}
