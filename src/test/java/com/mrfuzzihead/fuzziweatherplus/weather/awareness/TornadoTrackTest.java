package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoIntensity;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;

/** Contract tests for the Minecraft-free tornado diagnostic track. */
public class TornadoTrackTest {

    @Test
    public void mapsLiveTornadoAndRespectsOffscreenAndParentPause() {
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStorms(4)
                .maxStepSeconds(1.0D)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.75D));
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        Tornado tornado = simulation.forceTornadoGenesis(parent);
        assertNotNull(tornado);

        TornadoTrack active = TornadoTrackFactory.fromTornado(tornado, parent);
        assertNotNull(active);
        assertEquals(tornado.id(), active.id());
        assertEquals(parent.id(), active.parentStormId());
        assertEquals(tornado.x(), active.x(), 1.0E-9D);
        assertEquals(tornado.z(), active.z(), 1.0E-9D);
        assertEquals(TornadoStage.NASCENT, active.stage());
        assertTrue(active.simulated());
        assertFalse(active.paused());
        assertEquals(TornadoIntensity.fromPeakWindMps(tornado.peakWindMps()), active.efProxy());

        tornado.markOffscreen(1.0D);
        TornadoTrack offscreen = TornadoTrackFactory.fromTornado(tornado);
        assertFalse(offscreen.simulated());
        assertTrue(offscreen.paused());

        simulation.tickSeconds(1.0D);
        assertTrue(tornado.simulated());
        simulation.tickSeconds(1.0D, Collections.<WeatherObserver>emptyList());
        assertFalse(parent.simulated());
        assertFalse(tornado.simulated());
        TornadoTrack pausedParent = TornadoTrackFactory.fromTornado(tornado, parent);
        assertFalse(pausedParent.simulated());
        assertTrue(pausedParent.paused());
    }

    @Test
    public void missingParentReportsNotSimulated() {
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStorms(4)
                .maxStepSeconds(1.0D)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.75D));
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        Tornado tornado = simulation.forceTornadoGenesis(parent);
        assertNotNull(tornado);
        assertTrue(tornado.simulated());
        assertTrue(parent.simulated());

        TornadoTrack missingParent = TornadoTrackFactory.fromTornado(tornado, null);
        assertNotNull(missingParent);
        assertFalse(missingParent.simulated());
        assertTrue(missingParent.paused());

        TornadoTrack noParentOverload = TornadoTrackFactory.fromTornado(tornado);
        assertFalse(noParentOverload.simulated());
        assertTrue(noParentOverload.paused());

        TornadoTrack withParent = TornadoTrackFactory.fromTornado(tornado, parent);
        assertTrue(withParent.simulated());
        assertFalse(withParent.paused());
    }

    @Test
    public void mapsSyncedTornadoAndPausedFlag() {
        SyncedTornado synced = new SyncedTornado(
            5L,
            2L,
            120.0D,
            -40.0D,
            3.0D,
            -1.0D,
            45.0D,
            TornadoStage.MATURE,
            0.8F,
            32.0F,
            60.0F,
            1.0F,
            -2.0F,
            0.75F,
            55.0F,
            89.0F,
            TornadoIntensity.EF5,
            true);
        TornadoTrack track = TornadoTrackFactory.fromSynced(synced);
        assertNotNull(track);
        assertEquals(5L, track.id);
        assertEquals(2L, track.parentStormId);
        assertEquals(120.0D, track.x, 1.0E-9D);
        assertEquals(-40.0D, track.z, 1.0E-9D);
        assertEquals(3.0D, track.velocityXMps, 1.0E-9D);
        assertEquals(-1.0D, track.velocityZMps, 1.0E-9D);
        assertEquals(45.0D, track.ageSeconds, 1.0E-9D);
        assertEquals(TornadoStage.MATURE, track.stage());
        assertEquals(0.8F, track.strength01, 1.0E-6F);
        assertEquals(32.0F, track.radiusMeters, 1.0E-6F);
        assertEquals(60.0F, track.heightMeters, 1.0E-6F);
        assertEquals(0.75F, track.condensation01, 1.0E-6F);
        assertEquals(55.0F, track.windMps, 1.0E-6F);
        assertEquals(89.0F, track.peakWindMps, 1.0E-6F);
        assertEquals(TornadoIntensity.EF5, track.efProxy());
        assertTrue(track.simulated());

        SyncedTornado pausedExplicit = new SyncedTornado(
            5L,
            2L,
            120.0D,
            -40.0D,
            0.0D,
            0.0D,
            45.0D,
            TornadoStage.MATURE,
            0.8F,
            32.0F,
            60.0F,
            0.0F,
            0.0F,
            0.75F,
            0.0F,
            0.0F,
            TornadoIntensity.EFU,
            false);
        TornadoTrack pausedTrack = TornadoTrackFactory.fromSynced(pausedExplicit);
        assertNotNull(pausedTrack);
        assertFalse(pausedTrack.simulated());
        assertTrue(pausedTrack.paused());
    }

    @Test
    public void nullsAndInvalidNumbersSanitize() {
        assertNull(TornadoTrackFactory.fromTornado(null));
        assertNull(TornadoTrackFactory.fromSynced(null));

        TornadoTrack track = new TornadoTrack(
            1L,
            2L,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
            Double.NaN,
            -5.0D,
            null,
            Float.NaN,
            Float.POSITIVE_INFINITY,
            -3.0F,
            Float.NaN,
            Float.POSITIVE_INFINITY,
            Float.NEGATIVE_INFINITY,
            null,
            false);
        assertEquals(0.0D, track.x, 0.0D);
        assertEquals(0.0D, track.z, 0.0D);
        assertEquals(0.0D, track.velocityXMps, 0.0D);
        assertEquals(0.0D, track.velocityZMps, 0.0D);
        assertEquals(0.0D, track.ageSeconds, 0.0D);
        assertEquals(TornadoStage.NASCENT, track.stage());
        assertEquals(0.0F, track.strength01, 0.0F);
        assertEquals(0.0F, track.radiusMeters, 0.0F);
        assertEquals(0.0F, track.heightMeters, 0.0F);
        assertEquals(0.0F, track.condensation01, 0.0F);
        assertEquals(0.0F, track.windMps, 0.0F);
        assertEquals(0.0F, track.peakWindMps, 0.0F);
        assertEquals(TornadoIntensity.EFU, track.efProxy());
        assertFalse(track.simulated());
        assertTrue(track.paused());
        assertFalse(Double.isNaN(track.x));
    }
}
