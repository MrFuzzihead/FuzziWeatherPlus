package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormKinematics;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoForcing;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornadogenesis;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WindVector;

public class WeatherSavedDataTest {

    @Test
    public void nbtRoundTripPreservesTheSnapshot() {
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .build(),
            new ConstantStormEnvironment(8.0D, 2.0D, 0.8D));
        simulation.spawnStorm(StormMode.SINGLE_CELL, 12.5D, -7.5D);
        com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm parent = simulation
            .spawnMatureStorm(StormMode.SUPERCELL, 500.0D, 0.0D);
        simulation.tickSeconds(100.0D);
        TornadoForcing.Result favorable = new TornadoForcing.Result(
            1.0D,
            1.0D,
            1.0D,
            1.0D,
            1.0D,
            1.0D,
            1.0D,
            1.0D,
            0.9D,
            0.9D,
            0.9D,
            true,
            "eligible");
        parent.tornadogenesis()
            .update(60.0D, new Tornadogenesis.Input(favorable, simulation.config()));
        assertTrue(
            parent.tornadogenesis()
                .commit());
        assertNotNull(simulation.forceTornadoGenesis(parent));
        simulation.tickSeconds(10.0D);
        WeatherSnapshot original = simulation.snapshot();
        assertEquals(1, original.tornados.size());
        assertTrue(original.nextTornadoId >= 2L);

        WeatherSavedData written = new WeatherSavedData("test");
        written.setSnapshot(original);
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);

        WeatherSavedData read = new WeatherSavedData("test");
        read.readFromNBT(tag);
        WeatherSnapshot restored = read.snapshot();

        assertNotNull(restored);
        assertEquals(original.seed, restored.seed);
        assertEquals(original.timeSeconds, restored.timeSeconds, 0.0D);
        assertEquals(original.nextStormId, restored.nextStormId);
        assertEquals(original.secondsUntilSpawn, restored.secondsUntilSpawn, 0.0D);
        assertEquals(original.spawnRandomState, restored.spawnRandomState);
        assertEquals(original.storms.size(), restored.storms.size());
        assertEquals(original.coldPools.size(), restored.coldPools.size());
        for (int i = 0; i < original.coldPools.size(); i++) {
            com.mrfuzzihead.fuzziweatherplus.climate.ColdPool.Snapshot a = original.coldPools.get(i);
            com.mrfuzzihead.fuzziweatherplus.climate.ColdPool.Snapshot b = restored.coldPools.get(i);
            assertEquals(a.depthMeters, b.depthMeters, 0.0D);
            assertEquals(a.leadingEdgeMps, b.leadingEdgeMps, 0.0D);
            assertEquals(a.precipitationRate01, b.precipitationRate01, 0.0D);
        }
        assertEquals(original.nextTornadoId, restored.nextTornadoId);
        assertEquals(original.tornados.size(), restored.tornados.size());
        assertEquals(1, restored.tornados.size());
        assertTornadoEquals(original.tornados.get(0), restored.tornados.get(0));
        for (int i = 0; i < original.storms.size(); i++) {
            StormSnapshot a = original.storms.get(i);
            StormSnapshot b = restored.storms.get(i);
            assertGenesisEquals(a.genesis, b.genesis);
            assertEquals(a.id, b.id);
            assertEquals(a.mode, b.mode);
            assertEquals(a.x, b.x, 0.0D);
            assertEquals(a.z, b.z, 0.0D);
            assertEquals(a.ageSeconds, b.ageSeconds, 0.0D);
            assertEquals(a.lifetimeSeconds, b.lifetimeSeconds, 0.0D);
            assertEquals(a.radiusMeters, b.radiusMeters, 0.0D);
            assertEquals(a.intensity, b.intensity, 0.0D);
            assertEquals(a.moisture, b.moisture, 0.0D);
            assertEquals(a.stage, b.stage);
            assertEquals(a.precipitationType, b.precipitationType);
            assertEquals(a.offscreenSeconds, b.offscreenSeconds, 0.0D);
            assertEquals(a.evolution.mode, b.evolution.mode);
            assertEquals(a.evolution.dwellSeconds, b.evolution.dwellSeconds, 0.0D);
            assertEquals(a.evolution.organization01, b.evolution.organization01, 0.0D);
            assertEquals(a.evolution.bowApex01, b.evolution.bowApex01, 0.0D);
            assertEquals(a.evolution.windSwathLengthMeters, b.evolution.windSwathLengthMeters, 0.0D);
            assertEquals(a.condensate.condensate, b.condensate.condensate, 0.0D);
            assertEquals(a.condensate.loading01, b.condensate.loading01, 0.0D);
            assertEquals(a.condensate.cumulativeIn, b.condensate.cumulativeIn, 0.0D);
            assertEquals(a.moverHand, b.moverHand);
            assertEquals(a.splitGeneration, b.splitGeneration);
            assertEquals(a.splitsUsed, b.splitsUsed);
            assertEquals(a.splitCooldownSeconds, b.splitCooldownSeconds, 0.0D);
            assertEquals(a.kinematicsAgeSeconds, b.kinematicsAgeSeconds, 0.0D);
            assertRotationEquals(a.rotation, b.rotation);
            assertKinematicsEquals(a.kinematics, b.kinematics);
        }
    }

    @Test
    public void supercellRoundTripPreservesRotationKinematicsAndSplitState() {
        StormSnapshot originalStorm = supercellSnapshot();
        WeatherSnapshot original = new WeatherSnapshot(
            123L,
            456.5D,
            7L,
            30.25D,
            999L,
            0.0D,
            Collections.singletonList(originalStorm));

        WeatherSavedData written = new WeatherSavedData("test");
        written.setSnapshot(original);
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);

        assertEquals(3, tag.getInteger("version"));

        WeatherSavedData read = new WeatherSavedData("test");
        read.readFromNBT(tag);
        WeatherSnapshot restored = read.snapshot();

        assertNotNull(restored);
        assertEquals(original.seed, restored.seed);
        assertEquals(original.timeSeconds, restored.timeSeconds, 0.0D);
        assertEquals(1, restored.storms.size());
        StormSnapshot restoredStorm = restored.storms.get(0);
        assertEquals(originalStorm.id, restoredStorm.id);
        assertEquals(originalStorm.mode, restoredStorm.mode);
        assertEquals(originalStorm.x, restoredStorm.x, 0.0D);
        assertEquals(originalStorm.z, restoredStorm.z, 0.0D);
        assertEquals(originalStorm.vxBlocksPerSecond, restoredStorm.vxBlocksPerSecond, 0.0D);
        assertEquals(originalStorm.vzBlocksPerSecond, restoredStorm.vzBlocksPerSecond, 0.0D);
        assertEquals(originalStorm.windXMps, restoredStorm.windXMps, 0.0D);
        assertEquals(originalStorm.windZMps, restoredStorm.windZMps, 0.0D);
        assertEquals(originalStorm.ageSeconds, restoredStorm.ageSeconds, 0.0D);
        assertEquals(originalStorm.lifetimeSeconds, restoredStorm.lifetimeSeconds, 0.0D);
        assertEquals(originalStorm.targetRadiusMeters, restoredStorm.targetRadiusMeters, 0.0D);
        assertEquals(originalStorm.peakIntensity, restoredStorm.peakIntensity, 0.0D);
        assertEquals(originalStorm.radiusMeters, restoredStorm.radiusMeters, 0.0D);
        assertEquals(originalStorm.intensity, restoredStorm.intensity, 0.0D);
        assertEquals(originalStorm.moisture, restoredStorm.moisture, 0.0D);
        assertEquals(originalStorm.phaseOffset, restoredStorm.phaseOffset, 0.0D);
        assertEquals(originalStorm.precipitationType, restoredStorm.precipitationType);
        assertEquals(originalStorm.stage, restoredStorm.stage);
        assertEquals(originalStorm.mergeCount, restoredStorm.mergeCount);
        assertEquals(originalStorm.active, restoredStorm.active);
        assertEquals(originalStorm.mergedIntoId, restoredStorm.mergedIntoId);
        assertEquals(originalStorm.lowMoistureSeconds, restoredStorm.lowMoistureSeconds, 0.0D);
        assertEquals(originalStorm.dryDissipationStarted, restoredStorm.dryDissipationStarted);
        assertEquals(originalStorm.offscreenSeconds, restoredStorm.offscreenSeconds, 0.0D);
        assertEquals(originalStorm.instability, restoredStorm.instability, 0.0D);
        assertEquals(MoverHand.RIGHT, restoredStorm.moverHand);
        assertEquals(2, restoredStorm.splitGeneration);
        assertEquals(1, restoredStorm.splitsUsed);
        assertEquals(45.5D, restoredStorm.splitCooldownSeconds, 0.0D);
        assertEquals(12.25D, restoredStorm.kinematicsAgeSeconds, 0.0D);
        assertRotationEquals(originalStorm.rotation, restoredStorm.rotation);
        assertKinematicsEquals(originalStorm.kinematics, restoredStorm.kinematics);
    }

    @Test
    public void versionOneSaveLoadsWithLegacyDefaults() {
        StormSnapshot originalStorm = supercellSnapshot();
        WeatherSnapshot original = new WeatherSnapshot(
            123L,
            456.5D,
            7L,
            30.25D,
            999L,
            0.0D,
            Collections.singletonList(originalStorm));

        WeatherSavedData written = new WeatherSavedData("test");
        written.setSnapshot(original);
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);
        tag.setInteger("version", 1);
        NBTTagCompound stormTag = tag.getTagList("storms", 10)
            .getCompoundTagAt(0);
        stormTag.removeTag("moverHand");
        stormTag.removeTag("splitGeneration");
        stormTag.removeTag("splitsUsed");
        stormTag.removeTag("splitCooldownSeconds");
        stormTag.removeTag("kinematicsAgeSeconds");
        stormTag.removeTag("rotation");
        stormTag.removeTag("kinematics");
        stormTag.removeTag("tornadoGenesis");
        tag.removeTag("nextTornadoId");
        tag.removeTag("tornadoes");

        WeatherSavedData read = new WeatherSavedData("test");
        read.readFromNBT(tag);
        WeatherSnapshot restored = read.snapshot();

        assertNotNull(restored);
        assertEquals(original.seed, restored.seed);
        assertEquals(original.timeSeconds, restored.timeSeconds, 0.0D);
        assertEquals(1, restored.storms.size());
        StormSnapshot restoredStorm = restored.storms.get(0);
        assertEquals(originalStorm.id, restoredStorm.id);
        assertEquals(originalStorm.mode, restoredStorm.mode);
        assertEquals(originalStorm.x, restoredStorm.x, 0.0D);
        assertEquals(originalStorm.z, restoredStorm.z, 0.0D);
        assertEquals(originalStorm.ageSeconds, restoredStorm.ageSeconds, 0.0D);
        assertEquals(originalStorm.intensity, restoredStorm.intensity, 0.0D);
        assertEquals(MoverHand.NONE, restoredStorm.moverHand);
        assertEquals(0, restoredStorm.splitGeneration);
        assertEquals(0, restoredStorm.splitsUsed);
        assertEquals(0.0D, restoredStorm.splitCooldownSeconds, 0.0D);
        assertEquals(0.0D, restoredStorm.kinematicsAgeSeconds, 0.0D);
        assertNotNull(restoredStorm.rotation);
        assertEquals(StormRotation.Stage.NASCENT, restoredStorm.rotation.stage);
        assertEquals(0.0D, restoredStorm.rotation.updraftRotation01, 0.0D);
        assertEquals(StormRotation.MIN_MESOCYCLONE_RADIUS_METERS, restoredStorm.rotation.mesocycloneRadiusMeters, 0.0D);
        assertEquals(0, restoredStorm.rotation.transitionCount);
        assertNull(restoredStorm.kinematics);
        assertEquals(originalStorm.evolution.mode, restoredStorm.evolution.mode);
        assertEquals(originalStorm.evolution.dwellSeconds, restoredStorm.evolution.dwellSeconds, 0.0D);
        assertEquals(originalStorm.condensate.condensate, restoredStorm.condensate.condensate, 0.0D);
        assertEquals(1L, restored.nextTornadoId);
        assertTrue(restored.tornados.isEmpty());
        assertGenesisEquals(Tornadogenesis.Snapshot.fresh(), restoredStorm.genesis);
    }

    @Test
    public void versionTwoSaveLoadsWithEmptyTornadoDefaultsAndPreservesGenesisDefaults() {
        StormSnapshot originalStorm = supercellSnapshot();
        WeatherSnapshot original = new WeatherSnapshot(
            123L,
            456.5D,
            7L,
            30.25D,
            999L,
            0.0D,
            Collections.singletonList(originalStorm));

        WeatherSavedData written = new WeatherSavedData("test");
        written.setSnapshot(original);
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);
        tag.setInteger("version", 2);
        tag.removeTag("nextTornadoId");
        tag.removeTag("tornadoes");
        tag.getTagList("storms", 10)
            .getCompoundTagAt(0)
            .removeTag("tornadoGenesis");

        WeatherSavedData read = new WeatherSavedData("test");
        read.readFromNBT(tag);
        WeatherSnapshot restored = read.snapshot();

        assertNotNull(restored);
        assertEquals(123L, restored.seed);
        assertEquals(456.5D, restored.timeSeconds, 0.0D);
        assertEquals(7L, restored.nextStormId);
        assertEquals(1L, restored.nextTornadoId);
        assertTrue(restored.tornados.isEmpty());
        assertEquals(1, restored.storms.size());
        StormSnapshot restoredStorm = restored.storms.get(0);
        assertEquals(originalStorm.id, restoredStorm.id);
        assertEquals(originalStorm.mode, restoredStorm.mode);
        assertEquals(originalStorm.x, restoredStorm.x, 0.0D);
        assertEquals(originalStorm.z, restoredStorm.z, 0.0D);
        assertEquals(originalStorm.intensity, restoredStorm.intensity, 0.0D);
        assertGenesisEquals(Tornadogenesis.Snapshot.fresh(), restoredStorm.genesis);
        assertRotationEquals(originalStorm.rotation, restoredStorm.rotation);
        assertKinematicsEquals(originalStorm.kinematics, restoredStorm.kinematics);
    }

    @Test
    public void unknownSaveVersionStartsDry() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("version", 999);
        WeatherSavedData data = new WeatherSavedData("test");

        data.readFromNBT(tag);

        assertNull(data.snapshot());
    }

    @Test
    public void emptyNbtStartsDry() {
        WeatherSavedData data = new WeatherSavedData("test");
        data.readFromNBT(new NBTTagCompound());
        assertNull(data.snapshot());
    }

    private static void assertGenesisEquals(Tornadogenesis.Snapshot expected, Tornadogenesis.Snapshot actual) {
        assertNotNull(actual);
        assertEquals(expected.dwellSeconds, actual.dwellSeconds, 0.0D);
        assertEquals(expected.cooldownSeconds, actual.cooldownSeconds, 0.0D);
        assertEquals(expected.spawnedCount, actual.spawnedCount);
        assertEquals(expected.pendingRequest, actual.pendingRequest);
        assertEquals(expected.configuredCooldownSeconds, actual.configuredCooldownSeconds, 0.0D);
    }

    private static void assertTornadoEquals(Tornado.Snapshot expected, Tornado.Snapshot actual) {
        assertEquals(expected.id, actual.id);
        assertEquals(expected.parentStormId, actual.parentStormId);
        assertEquals(expected.x, actual.x, 0.0D);
        assertEquals(expected.z, actual.z, 0.0D);
        assertEquals(expected.vxBlocksPerSecond, actual.vxBlocksPerSecond, 0.0D);
        assertEquals(expected.vzBlocksPerSecond, actual.vzBlocksPerSecond, 0.0D);
        assertEquals(expected.ageSeconds, actual.ageSeconds, 0.0D);
        assertEquals(expected.stage, actual.stage);
        assertEquals(expected.stageSeconds, actual.stageSeconds, 0.0D);
        assertEquals(expected.conditionSeconds, actual.conditionSeconds, 0.0D);
        assertEquals(expected.parentLostSeconds, actual.parentLostSeconds, 0.0D);
        assertEquals(expected.strength, actual.strength, 0.0D);
        assertEquals(expected.radiusMeters, actual.radiusMeters, 0.0D);
        assertEquals(expected.heightMeters, actual.heightMeters, 0.0D);
        assertEquals(expected.tiltX, actual.tiltX, 0.0D);
        assertEquals(expected.tiltZ, actual.tiltZ, 0.0D);
        assertEquals(expected.condensation01, actual.condensation01, 0.0D);
        assertEquals(expected.windMps, actual.windMps, 0.0D);
        assertEquals(expected.peakWindMps, actual.peakWindMps, 0.0D);
        assertEquals(expected.forcing01, actual.forcing01, 0.0D);
        assertEquals(expected.pathDistanceMeters, actual.pathDistanceMeters, 0.0D);
        assertEquals(expected.pathPhase, actual.pathPhase, 0.0D);
        assertEquals(expected.transitionCount, actual.transitionCount);
        assertEquals(expected.offscreenSeconds, actual.offscreenSeconds, 0.0D);
        assertEquals(expected.maxLifetimeSeconds, actual.maxLifetimeSeconds, 0.0D);
        assertEquals(expected.lastReason, actual.lastReason);
        assertEquals(expected.finished, actual.finished);
        assertEquals(expected.finishReason, actual.finishReason);
    }

    private static StormSnapshot supercellSnapshot() {
        StormRotation.Snapshot rotation = new StormRotation.Snapshot(
            StormRotation.Stage.MATURE,
            0.73D,
            234.5D,
            45.25D,
            -30.5D,
            0.62D,
            0.41D,
            0.33D,
            0.58D,
            0.71D,
            0.29D,
            0.44D,
            0.81D,
            12.5D,
            45.75D,
            3);
        StormKinematics.Snapshot kinematics = new StormKinematics.Snapshot(
            true,
            4500.5D,
            new WindVector(6.5D, -2.25D),
            new WindVector(12.75D, 3.5D),
            new WindVector(18.25D, -9.75D),
            20.125D,
            new WindVector(8.0D, 1.25D),
            new WindVector(15.5D, 5.75D),
            42.5D,
            new WindVector(9.25D, -4.5D),
            new WindVector(14.5D, 7.25D),
            55.5D,
            130.25D,
            -4.5D,
            -28.75D,
            MoverHand.RIGHT,
            7.5D);
        return new StormSnapshot(
            7L,
            StormMode.SUPERCELL,
            123.5D,
            -456.25D,
            2.5D,
            -1.75D,
            8.5D,
            -3.25D,
            123.5D,
            900.0D,
            450.5D,
            0.85D,
            321.25D,
            0.73D,
            0.62D,
            1.25D,
            PrecipitationType.SNOW,
            LifecycleStage.MATURE,
            1,
            true,
            -1L,
            4.5D,
            false,
            0.0D,
            0.68D,
            null,
            null,
            MoverHand.RIGHT,
            2,
            1,
            45.5D,
            12.25D,
            rotation,
            kinematics);
    }

    private static void assertRotationEquals(StormRotation.Snapshot expected, StormRotation.Snapshot actual) {
        if (expected == null) {
            assertNull(actual);
            return;
        }
        assertNotNull(actual);
        assertEquals(expected.stage, actual.stage);
        assertEquals(expected.updraftRotation01, actual.updraftRotation01, 0.0D);
        assertEquals(expected.mesocycloneRadiusMeters, actual.mesocycloneRadiusMeters, 0.0D);
        assertEquals(expected.tiltX, actual.tiltX, 0.0D);
        assertEquals(expected.tiltZ, actual.tiltZ, 0.0D);
        assertEquals(expected.occlusion01, actual.occlusion01, 0.0D);
        assertEquals(expected.rfdNotch01, actual.rfdNotch01, 0.0D);
        assertEquals(expected.hookEcho01, actual.hookEcho01, 0.0D);
        assertEquals(expected.wallCloud01, actual.wallCloud01, 0.0D);
        assertEquals(expected.inflow01, actual.inflow01, 0.0D);
        assertEquals(expected.outflow01, actual.outflow01, 0.0D);
        assertEquals(expected.overshootingTop01, actual.overshootingTop01, 0.0D);
        assertEquals(expected.forcing01, actual.forcing01, 0.0D);
        assertEquals(expected.stageSeconds, actual.stageSeconds, 0.0D);
        assertEquals(expected.favorableSeconds, actual.favorableSeconds, 0.0D);
        assertEquals(expected.transitionCount, actual.transitionCount);
    }

    private static void assertKinematicsEquals(StormKinematics.Snapshot expected, StormKinematics.Snapshot actual) {
        if (expected == null) {
            assertNull(actual);
            return;
        }
        assertNotNull(actual);
        assertEquals(expected.available, actual.available);
        assertEquals(expected.profileDepthMeters, actual.profileDepthMeters, 0.0D);
        assertWindEquals(expected.surfaceWind, actual.surfaceWind);
        assertWindEquals(expected.meanWind0to6, actual.meanWind0to6);
        assertWindEquals(expected.shearVector0to6, actual.shearVector0to6);
        assertEquals(expected.bulkShear0to6Mps, actual.bulkShear0to6Mps, 0.0D);
        assertWindEquals(expected.meanLow, actual.meanLow);
        assertWindEquals(expected.meanUpper, actual.meanUpper);
        assertEquals(expected.directionalShearDegrees, actual.directionalShearDegrees, 0.0D);
        assertWindEquals(expected.bunkersRightMover, actual.bunkersRightMover);
        assertWindEquals(expected.bunkersLeftMover, actual.bunkersLeftMover);
        assertEquals(expected.srhRight01, actual.srhRight01, 0.0D);
        assertEquals(expected.srhRight03, actual.srhRight03, 0.0D);
        assertEquals(expected.srhLeft01, actual.srhLeft01, 0.0D);
        assertEquals(expected.srhLeft03, actual.srhLeft03, 0.0D);
        assertEquals(expected.preferredHand, actual.preferredHand);
        assertEquals(expected.bunkersDeviationD, actual.bunkersDeviationD, 0.0D);
    }

    private static void assertWindEquals(WindVector expected, WindVector actual) {
        assertNotNull(actual);
        assertEquals(expected.x, actual.x, 0.0D);
        assertEquals(expected.z, actual.z, 0.0D);
    }
}
