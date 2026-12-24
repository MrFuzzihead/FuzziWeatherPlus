package com.mrfuzzihead.fuzziweatherplus.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedLightning;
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
    public void codecRoundTripsTrackState() {
        MessageWeatherSync original = new MessageWeatherSync(
            MessageWeatherSync.SNAPSHOT,
            0,
            0.55F,
            Arrays.asList(
                new SyncedStorm(
                    7L,
                    10.0D,
                    20.0D,
                    300.0D,
                    0.7F,
                    PrecipitationType.SNOW,
                    StormMode.MULTICELL,
                    0.3F,
                    1.35F,
                    0.8F,
                    LifecycleStage.MATURE,
                    1.5D,
                    -0.5D,
                    420.0D,
                    0.65F,
                    false)));
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageWeatherSync decoded = new MessageWeatherSync();
        decoded.fromBytes(buffer);
        SyncedStorm storm = decoded.storms.get(0);

        assertEquals(StormMode.MULTICELL, storm.mode);
        assertEquals(LifecycleStage.MATURE, storm.stage);
        assertEquals(1.5D, storm.velocityXMps, 1.0E-6D);
        assertEquals(-0.5D, storm.velocityZMps, 1.0E-6D);
        assertEquals(420.0D, storm.remainingSeconds, 1.0E-6D);
        assertEquals(0.65F, storm.hazard, 1.0E-6F);
        assertTrue(!storm.simulated);
        assertTrue(storm.organization01 >= 0.0F);
        assertTrue(storm.bowApex01 >= 0.0F);
        assertTrue(storm.rearInflowNotch01 >= 0.0F);
        assertTrue(storm.windSwathLengthMeters >= 0.0D);
        assertTrue(storm.windSwathPeakMps >= 0.0D);
    }

    @Test
    public void codecRoundTripsAtmosphereAndLightning() {
        SyncedAtmosphere atmosphere = new SyncedAtmosphere(
            Arrays.asList(new SyncedAtmosphere.Front(9L, 1.0D, 2.0D, 0.0D, 1.0D, 32.0D, 120.0D, 0.7D, true)),
            Arrays.asList(new SyncedAtmosphere.ColdPool(1L, 3.0D, 4.0D, 90.0D, 0.5D)),
            Arrays.asList(new SyncedAtmosphere.Pressure(2L, 5.0D, 6.0D, 800.0D, -8.0D)),
            Arrays.asList(new SyncedAtmosphere.Wind(3L, 7.0D, 8.0D, 4.0D, -2.0D)));
        MessageWeatherSync original = new MessageWeatherSync(
            MessageWeatherSync.SNAPSHOT,
            0,
            0.55F,
            Arrays.asList(
                new SyncedStorm(
                    1L,
                    10.0D,
                    20.0D,
                    400.0D,
                    0.8F,
                    PrecipitationType.RAIN,
                    StormMode.SQUALL_LINE,
                    0.6F,
                    2.6F,
                    1.2F)),
            atmosphere,
            Arrays.asList(new SyncedLightning(1L, 10.0D, 20.0D, 0.9D, 123.0D)));

        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageWeatherSync decoded = new MessageWeatherSync();
        decoded.fromBytes(buffer);

        assertEquals(StormMode.SQUALL_LINE, decoded.storms.get(0).mode);
        assertEquals(0.6F, decoded.storms.get(0).hail, 0.0F);
        assertEquals(2.6F, decoded.storms.get(0).elongation, 0.0F);
        assertEquals(1, decoded.atmosphere.fronts.size());
        assertEquals(1, decoded.atmosphere.coldPools.size());
        assertEquals(1, decoded.atmosphere.pressures.size());
        assertEquals(1, decoded.atmosphere.winds.size());
        assertEquals(0.9D, decoded.lightning.get(0).power, 0.0D);
    }

    @Test
    public void maximumAtmospherePayloadStaysBounded() {
        java.util.List<SyncedAtmosphere.Front> fronts = new java.util.ArrayList<SyncedAtmosphere.Front>();
        for (int i = 0; i < SyncedAtmosphere.MAX_FRONTS; i++) {
            fronts.add(new SyncedAtmosphere.Front(i, i, i, 0.0D, 1.0D, 48.0D, 500.0D, 0.8D, i % 2 == 0));
        }
        java.util.List<SyncedAtmosphere.ColdPool> pools = new java.util.ArrayList<SyncedAtmosphere.ColdPool>();
        for (int i = 0; i < SyncedAtmosphere.MAX_COLD_POOLS; i++) {
            pools.add(new SyncedAtmosphere.ColdPool(i, i, i, 180.0D, 0.5D));
        }
        java.util.List<SyncedAtmosphere.Pressure> pressures = new java.util.ArrayList<SyncedAtmosphere.Pressure>();
        for (int i = 0; i < SyncedAtmosphere.MAX_PRESSURE_SYSTEMS; i++) {
            pressures.add(new SyncedAtmosphere.Pressure(i, i, i, 1200.0D, -8.0D));
        }
        java.util.List<SyncedAtmosphere.Wind> winds = new java.util.ArrayList<SyncedAtmosphere.Wind>();
        for (int i = 0; i < SyncedAtmosphere.MAX_WIND_SAMPLES; i++) {
            winds.add(new SyncedAtmosphere.Wind(i, i, i, 8.0D, 2.0D));
        }
        MessageWeatherSync message = new MessageWeatherSync(
            MessageWeatherSync.SNAPSHOT,
            0,
            0.55F,
            java.util.Collections.singletonList(new SyncedStorm(1L, 0.0D, 0.0D, 400.0D, 0.8F)),
            new SyncedAtmosphere(fronts, pools, pressures, winds),
            java.util.Collections.<SyncedLightning>emptyList());

        ByteBuf buffer = Unpooled.buffer();
        message.toBytes(buffer);
        assertTrue("sync payload bytes=" + buffer.readableBytes(), buffer.readableBytes() < 8192);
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
