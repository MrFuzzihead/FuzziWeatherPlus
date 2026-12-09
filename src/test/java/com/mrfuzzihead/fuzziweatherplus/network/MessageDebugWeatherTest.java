package com.mrfuzzihead.fuzziweatherplus.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

/**
 * Pins the debug-weather packet codec. This is pure Netty; it does not need a game.
 */
public class MessageDebugWeatherTest {

    @Test
    public void addRoundTrips() {
        MessageDebugWeather original = new MessageDebugWeather(
            MessageDebugWeather.ADD,
            7,
            12.5D,
            -33.25D,
            64.0D,
            0.75F,
            true,
            true);

        ByteBuf buffer = Unpooled.buffer();
        try {
            original.toBytes(buffer);
            MessageDebugWeather decoded = new MessageDebugWeather();
            decoded.fromBytes(buffer);

            assertEquals(MessageDebugWeather.ADD, decoded.action);
            assertEquals(7, decoded.dimension);
            assertEquals(12.5D, decoded.x, 0.0D);
            assertEquals(-33.25D, decoded.z, 0.0D);
            assertEquals(64.0D, decoded.radius, 0.0D);
            assertEquals(0.75F, decoded.intensity, 0.0F);
            assertTrue(decoded.forceGlobal);
            assertTrue(decoded.thunder);
        } finally {
            buffer.release();
        }
    }

    @Test
    public void clearRoundTrips() {
        MessageDebugWeather original = new MessageDebugWeather(
            MessageDebugWeather.CLEAR,
            Integer.MIN_VALUE,
            0.0D,
            0.0D,
            0.0D,
            0.0F,
            false,
            false);

        ByteBuf buffer = Unpooled.buffer();
        try {
            original.toBytes(buffer);
            MessageDebugWeather decoded = new MessageDebugWeather();
            decoded.fromBytes(buffer);

            assertEquals(MessageDebugWeather.CLEAR, decoded.action);
            assertEquals(Integer.MIN_VALUE, decoded.dimension);
            assertFalse(decoded.forceGlobal);
            assertFalse(decoded.thunder);
        } finally {
            buffer.release();
        }
    }
}
