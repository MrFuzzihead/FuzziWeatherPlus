package com.mrfuzzihead.fuzziweatherplus.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class MessageWeatherSyncTest {

    @Test
    public void codecRoundTripsSeveralStorms() {
        MessageWeatherSync original = new MessageWeatherSync(
            MessageWeatherSync.SNAPSHOT,
            7,
            0.55F,
            Arrays.asList(
                new SyncedStorm(1L, 12.5D, -4.0D, 400.0D, 0.8F, PrecipitationType.SNOW),
                new SyncedStorm(2L, -100.0D, 3.0D, 250.0D, 0.4F, PrecipitationType.RAIN)));

        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageWeatherSync decoded = new MessageWeatherSync();
        decoded.fromBytes(buffer);

        assertEquals(MessageWeatherSync.SNAPSHOT, decoded.action);
        assertEquals(7, decoded.dimension);
        assertEquals(0.55F, decoded.coreFraction, 0.0F);
        assertEquals(2, decoded.storms.size());
        assertEquals(1L, decoded.storms.get(0).id);
        assertEquals(12.5D, decoded.storms.get(0).x, 0.0D);
        assertEquals(400.0D, decoded.storms.get(0).radius, 0.0D);
        assertEquals(0.8F, decoded.storms.get(0).intensity, 0.0F);
        assertEquals(PrecipitationType.SNOW, decoded.storms.get(0).precipitationType);
        assertEquals(PrecipitationType.RAIN, decoded.storms.get(1).precipitationType);
        assertEquals(2L, decoded.storms.get(1).id);
    }

    @Test
    public void emptySnapshotIsValidAndClearsOnTheClientPath() {
        MessageWeatherSync original = new MessageWeatherSync(
            MessageWeatherSync.SNAPSHOT,
            0,
            0.55F,
            java.util.Collections.<SyncedStorm>emptyList());
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageWeatherSync decoded = new MessageWeatherSync();
        decoded.fromBytes(buffer);

        assertEquals(0, decoded.storms.size());
        assertTrue(decoded.action == MessageWeatherSync.SNAPSHOT);
    }

    @Test
    public void clearPacketCarriesTheDimension() {
        MessageWeatherSync original = new MessageWeatherSync(
            MessageWeatherSync.CLEAR,
            -1,
            0.55F,
            java.util.Collections.<SyncedStorm>emptyList());
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageWeatherSync decoded = new MessageWeatherSync();
        decoded.fromBytes(buffer);

        assertEquals(MessageWeatherSync.CLEAR, decoded.action);
        assertEquals(-1, decoded.dimension);
        assertTrue(decoded.storms.isEmpty());
    }
}
