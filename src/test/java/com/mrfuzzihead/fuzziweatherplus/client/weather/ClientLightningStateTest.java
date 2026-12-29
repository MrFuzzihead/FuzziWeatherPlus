package com.mrfuzzihead.fuzziweatherplus.client.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.Arrays;
import java.util.Collections;

import net.minecraft.world.World;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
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

public class ClientLightningStateTest {

    private static SyncedStorm storm(long id, double x, double radius, boolean simulated, boolean electrified) {
        return new SyncedStorm(
            id,
            x,
            0.0D,
            radius,
            0.8F,
            PrecipitationType.RAIN,
            StormMode.SUPERCELL,
            0.3F,
            1.0F,
            0.0F,
            LifecycleStage.MATURE,
            0.0D,
            0.0D,
            500.0D,
            0.7F,
            simulated,
            0.5F,
            0.0F,
            0.0F,
            0.0D,
            0.0D,
            MoverHand.RIGHT,
            StormRotation.Stage.MATURE,
            0.7F,
            300.0F,
            0.0F,
            0.0F,
            0.3F,
            0.2F,
            0.4F,
            0.5F,
            0.4F,
            0.2F,
            0.3F,
            electrified,
            0.75F,
            0.55F,
            0.4F);
    }

    @Test
    public void thunderUsesBoundedPitchAndDistanceScaledVolume() {
        assertEquals(0.8F, ClientWeatherState.thunderPitch(0.0F), 0.0F);
        assertEquals(0.9F, ClientWeatherState.thunderPitch(0.5F), 1.0E-6F);
        assertEquals(1.0F, ClientWeatherState.thunderPitch(1.0F), 1.0E-6F);
        assertEquals(0.8F, ClientWeatherState.thunderPitch(-1.0F), 0.0F);
        assertEquals(1.0F, ClientWeatherState.thunderPitch(5.0F), 0.0F);
        assertEquals(0.8F, ClientWeatherState.thunderPitch(Float.NaN), 0.0F);

        float near = ClientWeatherState.thunderVolume(0.0D, 1.0F);
        float mid = ClientWeatherState.thunderVolume(500.0D, 1.0F);
        float far = ClientWeatherState.thunderVolume(2000.0D, 1.0F);
        float veryFar = ClientWeatherState.thunderVolume(4000.0D, 1.0F);
        assertEquals(1.0F, near, 1.0E-6F);
        assertTrue(mid < near && mid > far && far > veryFar);
        assertTrue(veryFar >= 0.04F && veryFar <= 0.15F);
        assertTrue(ClientWeatherState.thunderVolume(500.0D, 0.2F) < ClientWeatherState.thunderVolume(500.0D, 1.0F));
        assertEquals(near, ClientWeatherState.thunderVolume(Double.NaN, 1.0F), 0.0F);
        assertTrue(ClientWeatherState.thunderVolume(-50.0D, 1.0F) == near);

        World world = mock(World.class);
        float power = 0.5F;
        float expectedVolume = ClientWeatherState.thunderVolume(500.0D, power);
        float expectedPitch = ClientWeatherState.thunderPitch(power);
        ClientWeatherState.playThunderSound(world, 10.0D, 20.0D, 30.0D, 500.0D, power);
        verify(world).playSound(10.0D, 20.0D, 30.0D, "ambient.weather.thunder", expectedVolume, expectedPitch, false);
    }

    @Test
    public void electrifiedStormBroadcastsThunderAcrossItsWholeRadius() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(storm(1L, 100.0D, 80.0D, true, true))));
        assertEquals(1.0F, ClientWeatherState.thunderStrengthAt(0, 100.0D, 0.0D), 0.0F);
        assertEquals(1.0F, ClientWeatherState.thunderStrengthAt(0, 150.0D, 30.0D), 0.0F);
        assertEquals(1.0F, ClientWeatherState.thunderStrengthAt(0), 0.0F);
        assertEquals(0.0F, ClientWeatherState.thunderStrengthAt(0, 300.0D, 0.0D), 0.0F);
        assertEquals(0.0F, ClientWeatherState.thunderStrengthAt(1, 100.0D, 0.0D), 0.0F);
        ClientWeatherState.clear();

        // Paused/offscreen electrified state is not broadcast as active thunder.
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(storm(1L, 100.0D, 80.0D, false, true))));
        assertEquals(0.0F, ClientWeatherState.thunderStrengthAt(0, 100.0D, 0.0D), 0.0F);
        ClientWeatherState.clear();
    }

    @Test
    public void positionalThunderRequiresStormRadiusOrNearbyStrike() {
        ClientWeatherState.clear();
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.<SyncedStorm>emptyList(),
                SyncedAtmosphere.empty(),
                Collections.singletonList(new SyncedLightning(77L, 0.0D, 0.0D, 0.8D, 5.0D))));
        assertTrue(ClientWeatherState.thunderStrengthAt(0, 0.0D, 0.0D) > 0.0F);
        assertEquals(0.0F, ClientWeatherState.thunderStrengthAt(0, 2000.0D, 0.0D), 0.0F);
        ClientWeatherState.clear();
    }

    @Test
    public void interpolationPreservesElectrifiedStormAndDetailedLightningGeometry() {
        ClientWeatherState.clear();
        SyncedStorm first = storm(5L, 0.0D, 200.0D, true, false);
        SyncedStorm target = storm(5L, 0.0D, 200.0D, true, true);
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(first),
                SyncedAtmosphere.empty(),
                Collections.<SyncedLightning>emptyList()));
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                0,
                0.55F,
                Collections.singletonList(target),
                SyncedAtmosphere.empty(),
                Collections.singletonList(
                    new SyncedLightning(
                        9L,
                        5L,
                        LightningType.CLOUD_TO_CLOUD,
                        80.0D,
                        20.0D,
                        0.8D,
                        5.0D,
                        -30.0D,
                        0.0D,
                        0.3D,
                        30.0D,
                        0.0D,
                        0.7D,
                        Arrays.asList(new LightningPoint(-30.0D, 0.0D, 0.3D), new LightningPoint(30.0D, 0.0D, 0.7D)),
                        Collections.singletonList(
                            new LightningBranch(
                                Arrays.asList(
                                    new LightningPoint(0.0D, 0.0D, 0.5D),
                                    new LightningPoint(5.0D, 0.0D, 0.55D))))))));
        ClientWeatherState.tick();
        assertEquals(1.0F, ClientWeatherState.thunderStrengthAt(0, 150.0D, 0.0D), 0.0F);
        assertTrue(ClientWeatherState.lightningFlash() > 0.0F);
        assertEquals(
            1,
            ClientWeatherState.lightning()
                .size());
        assertEquals(
            LightningType.CLOUD_TO_CLOUD,
            ClientWeatherState.lightning()
                .get(0).type);
        assertEquals(
            2,
            ClientWeatherState.lightning()
                .get(0).channel.size());
        assertEquals(
            1,
            ClientWeatherState.lightning()
                .get(0).branches.size());
        assertEquals(20, ClientWeatherState.thunderDelayTicks(343.0D));
        assertTrue(ClientWeatherState.pendingThunderCount() >= 0);
        ClientWeatherState.clear();
        assertEquals(0.0F, ClientWeatherState.thunderStrengthAt(0, 0.0D, 0.0D), 0.0F);
        assertTrue(
            ClientWeatherState.lightning()
                .isEmpty());
        assertFalse(ClientWeatherState.isActive(0));
    }
}
