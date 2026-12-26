package com.mrfuzzihead.fuzziweatherplus.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningBranch;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningPoint;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedLightning;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class LightningSyncCodecTest {

    private static SyncedStorm electrifiedStorm(boolean electrified, float charge) {
        return new SyncedStorm(
            42L,
            10.0D,
            20.0D,
            400.0D,
            0.8F,
            PrecipitationType.RAIN,
            StormMode.SUPERCELL,
            0.5F,
            1.6F,
            0.3F,
            LifecycleStage.MATURE,
            4.0D,
            -2.0D,
            300.0D,
            0.7F,
            true,
            0.6F,
            0.2F,
            0.1F,
            800.0D,
            25.0D,
            MoverHand.RIGHT,
            StormRotation.Stage.MATURE,
            0.72F,
            320.0F,
            -20.0F,
            15.0F,
            0.42F,
            0.31F,
            0.55F,
            0.66F,
            0.44F,
            0.22F,
            0.35F,
            electrified,
            charge,
            0.62F,
            0.45F);
    }

    private static SyncedLightning detailedLightning() {
        List<LightningPoint> channel = Arrays.asList(
            new LightningPoint(1.0D, 2.0D, 0.0D),
            new LightningPoint(3.0D, 4.0D, 0.5D),
            new LightningPoint(6.0D, 8.0D, 1.0D));
        List<LightningBranch> branches = Collections.singletonList(
            new LightningBranch(
                Arrays.asList(new LightningPoint(3.0D, 4.0D, 0.5D), new LightningPoint(5.0D, 5.0D, 0.75D))));
        return new SyncedLightning(
            77L,
            42L,
            LightningType.INTRA_CLOUD,
            4.5D,
            5.0D,
            0.91D,
            123.5D,
            1.0D,
            2.0D,
            0.15D,
            6.0D,
            8.0D,
            0.85D,
            channel,
            branches);
    }

    @Test
    public void weatherSyncRoundTripsStormElectrificationAndDetailedLightningGeometry() {
        MessageWeatherSync original = new MessageWeatherSync(
            MessageWeatherSync.SNAPSHOT,
            -1,
            0.55F,
            Collections.singletonList(electrifiedStorm(true, 0.78F)),
            SyncedAtmosphere.empty(),
            Collections.singletonList(detailedLightning()));
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        assertTrue("payload bytes=" + buffer.readableBytes(), buffer.readableBytes() < 4096);
        MessageWeatherSync decoded = new MessageWeatherSync();
        decoded.fromBytes(buffer);
        SyncedStorm storm = decoded.storms.get(0);
        assertTrue(storm.electrified);
        assertEquals(0.78F, storm.electrificationCharge01, 0.0F);
        assertEquals(0.62F, storm.chargeSeparation01, 0.0F);
        assertEquals(0.45F, storm.lightningFlashRate, 0.0F);
        SyncedLightning lightning = decoded.lightning.get(0);
        assertEquals(77L, lightning.id);
        assertEquals(42L, lightning.stormId);
        assertEquals(LightningType.INTRA_CLOUD, lightning.type);
        assertEquals(0.91D, lightning.power, 0.0D);
        assertEquals(123.5D, lightning.timeSeconds, 0.0D);
        assertEquals(1.0D, lightning.startX, 0.0D);
        assertEquals(2.0D, lightning.startZ, 0.0D);
        assertEquals(0.15D, lightning.startAltitude01, 0.0D);
        assertEquals(6.0D, lightning.endX, 0.0D);
        assertEquals(8.0D, lightning.endZ, 0.0D);
        assertEquals(0.85D, lightning.endAltitude01, 0.0D);
        assertEquals(3, lightning.channel.size());
        assertEquals(3.0D, lightning.channel.get(1).x, 0.0D);
        assertEquals(0.5D, lightning.channel.get(1).altitude01, 0.0D);
        assertEquals(1, lightning.branches.size());
        assertEquals(2, lightning.branches.get(0).points.size());
        assertEquals(5.0D, lightning.branches.get(0).points.get(1).x, 0.0D);
    }

    @Test
    public void legacyLightningConstructorsDefaultSafelyAndOutgoingCapTruncates() {
        SyncedLightning legacy = new SyncedLightning(1L, 10.0D, 20.0D, 0.9D, 12.0D);
        assertEquals(LightningType.CLOUD_TO_GROUND, legacy.type);
        assertTrue(legacy.isCloudToGround());
        assertTrue(legacy.channel.isEmpty());
        assertTrue(legacy.branches.isEmpty());
        assertEquals(0L, legacy.id);
        SyncedStorm plainStorm = new SyncedStorm(1L, 0.0D, 0.0D, 100.0D, 0.5F);
        assertFalse(plainStorm.electrified);
        assertEquals(0.0F, plainStorm.electrificationCharge01, 0.0F);
        assertEquals(0.0F, plainStorm.lightningFlashRate, 0.0F);

        List<SyncedLightning> many = new ArrayList<SyncedLightning>();
        for (int i = 1; i <= MessageWeatherSync.MAX_LIGHTNING + 5; i++) {
            many.add(new SyncedLightning(i, 0.0D, 0.0D, 0.5D, i));
        }
        MessageWeatherSync original = new MessageWeatherSync(
            MessageWeatherSync.SNAPSHOT,
            0,
            0.55F,
            Collections.<SyncedStorm>emptyList(),
            SyncedAtmosphere.empty(),
            many);
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageWeatherSync decoded = new MessageWeatherSync();
        decoded.fromBytes(buffer);
        assertEquals(MessageWeatherSync.MAX_LIGHTNING, decoded.lightning.size());
        assertEquals(1L, decoded.lightning.get(0).stormId);
        assertEquals(
            MessageWeatherSync.MAX_LIGHTNING,
            decoded.lightning.get(MessageWeatherSync.MAX_LIGHTNING - 1).stormId);
    }
}
