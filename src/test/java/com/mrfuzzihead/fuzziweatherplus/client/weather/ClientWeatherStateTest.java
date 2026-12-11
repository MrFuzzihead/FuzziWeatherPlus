package com.mrfuzzihead.fuzziweatherplus.client.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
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
