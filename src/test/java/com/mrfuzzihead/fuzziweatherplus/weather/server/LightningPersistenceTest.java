package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;

public class LightningPersistenceTest {

    private static LightningConfig fastConfig() {
        return LightningConfig.builder()
            .enabled(true)
            .chargeBuildRate(2.0D)
            .chargeDecayRate(0.5D)
            .onsetCharge01(0.05D)
            .shutdownCharge01(0.02D)
            .minFlashIntervalSeconds(0.25D)
            .maxFlashIntervalSeconds(0.75D)
            .icChance(0.4D)
            .ccChance(0.3D)
            .cgChance(0.3D)
            .maxResidentStrikes(64)
            .build();
    }

    private static SimulationConfig simConfig() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .maxStepSeconds(0.5D)
            .build();
    }

    @Test
    public void legacySimulationSaveRoundTripsElectrificationAndLightningGeometry() {
        WeatherSimulation simulation = new WeatherSimulation(
            29L,
            simConfig(),
            new ConstantStormEnvironment(0.0D, 0.0D, 0.85D, 0.8D, 0.9D),
            ClimateTuning.Storm.defaults(),
            new ColdPoolField(),
            fastConfig(),
            null);
        Storm storm = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        simulation.tickSeconds(4.0D);
        WeatherSnapshot original = simulation.snapshot();
        assertTrue(original.lightningCount > 0L);
        assertTrue(original.nextLightningId > 1L);
        assertFalse(original.lightningStrikes.isEmpty());
        assertTrue(original.storms.get(0).electrification.electrified);
        assertTrue(original.storms.get(0).electrification.charge01 > 0.0D);
        assertEquals(storm.id(), original.storms.get(0).id);

        WeatherSavedData written = new WeatherSavedData("lightning-test");
        written.setSnapshot(original);
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);
        WeatherSavedData read = new WeatherSavedData("lightning-test");
        read.readFromNBT(tag);
        WeatherSnapshot restored = read.snapshot();
        assertNotNull(restored);
        assertEquals(original.nextLightningId, restored.nextLightningId);
        assertEquals(original.lightningCount, restored.lightningCount);
        assertEquals(original.intraCloudCount, restored.intraCloudCount);
        assertEquals(original.cloudToCloudCount, restored.cloudToCloudCount);
        assertEquals(original.cloudToGroundCount, restored.cloudToGroundCount);
        assertEquals(original.lightningStrikes.size(), restored.lightningStrikes.size());
        assertEquals(
            original.storms.get(0).electrification.charge01,
            restored.storms.get(0).electrification.charge01,
            0.0D);
        assertEquals(
            original.storms.get(0).electrification.flashSequence,
            restored.storms.get(0).electrification.flashSequence);
        assertEquals(
            original.storms.get(0).electrification.pendingFlashSequence,
            restored.storms.get(0).electrification.pendingFlashSequence);
        for (int i = 0; i < original.lightningStrikes.size(); i++) {
            LightningStrike.Snapshot a = original.lightningStrikes.get(i);
            LightningStrike.Snapshot b = restored.lightningStrikes.get(i);
            assertEquals(a.id, b.id);
            assertEquals(a.stormId, b.stormId);
            assertEquals(a.type, b.type);
            assertEquals(a.x, b.x, 0.0D);
            assertEquals(a.z, b.z, 0.0D);
            assertEquals(a.power, b.power, 0.0D);
            assertEquals(a.timeSeconds, b.timeSeconds, 0.0D);
            assertEquals(a.startX, b.startX, 0.0D);
            assertEquals(a.startAltitude01, b.startAltitude01, 0.0D);
            assertEquals(a.endX, b.endX, 0.0D);
            assertEquals(a.endZ, b.endZ, 0.0D);
            assertEquals(a.endAltitude01, b.endAltitude01, 0.0D);
            assertEquals(a.channel.size(), b.channel.size());
            assertEquals(a.branches.size(), b.branches.size());
            for (int p = 0; p < a.channel.size(); p++) {
                assertEquals(a.channel.get(p).x, b.channel.get(p).x, 0.0D);
                assertEquals(a.channel.get(p).z, b.channel.get(p).z, 0.0D);
                assertEquals(a.channel.get(p).altitude01, b.channel.get(p).altitude01, 0.0D);
            }
        }
    }

    @Test
    public void versionFourAtmosphereSectionRoundTripsLightningStateAndOldTagsDefault() {
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(
                31L,
                new ConstantClimateSource(0.85D, 0.85D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
                simConfig())
            .mode(ClimateMode.SIMULATION)
            .lightningConfig(fastConfig())
            .moistureGrid(-512.0D, -512.0D, 16, 16, 32.0D, 0.5D, 0.25D)
            .build();
        runtime.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        runtime.advance(3.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        AtmosphericSnapshot atmospheric = runtime.snapshot();
        assertTrue(atmospheric.simulation.lightningCount > 0L);

        WeatherSavedData written = new WeatherSavedData("lightning-v4-test");
        written.setRuntimeState(atmospheric, null, null, null);
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);
        assertEquals(4, tag.getInteger("version"));
        WeatherSavedData read = new WeatherSavedData("lightning-v4-test");
        read.readFromNBT(tag);
        assertNotNull("v4 atmosphere section should decode", read.atmosphericSnapshot());
        WeatherSnapshot restored = read.snapshot();
        assertNotNull(restored);
        assertEquals(atmospheric.simulation.lightningCount, restored.lightningCount);
        assertEquals(atmospheric.simulation.intraCloudCount, restored.intraCloudCount);
        assertEquals(atmospheric.simulation.cloudToCloudCount, restored.cloudToCloudCount);
        assertEquals(atmospheric.simulation.cloudToGroundCount, restored.cloudToGroundCount);
        assertEquals(atmospheric.simulation.nextLightningId, restored.nextLightningId);
        assertEquals(atmospheric.simulation.lightningStrikes.size(), restored.lightningStrikes.size());
        assertEquals(
            atmospheric.simulation.storms.get(0).electrification.charge01,
            restored.storms.get(0).electrification.charge01,
            0.0D);
        assertEquals(
            atmospheric.simulation.storms.get(0).electrification.electrified,
            restored.storms.get(0).electrification.electrified);

        // Simulate an older v4 save without the optional lightning keys on the nested storm.
        NBTTagCompound nested = tag.getCompoundTag("atmosphere");
        NBTTagCompound simulationTag = nested.getCompoundTag("simulation");
        NBTTagCompound stormTag = simulationTag.getTagList("storms", 10)
            .getCompoundTagAt(0);
        stormTag.removeTag("lightning");
        simulationTag.removeTag("nextLightningId");
        simulationTag.removeTag("lightningCount");
        simulationTag.removeTag("intraCloudCount");
        simulationTag.removeTag("cloudToCloudCount");
        simulationTag.removeTag("cloudToGroundCount");
        simulationTag.removeTag("lightningStrikes");
        tag.removeTag("nextLightningId");
        tag.removeTag("lightningCount");
        tag.removeTag("intraCloudCount");
        tag.removeTag("cloudToCloudCount");
        tag.removeTag("cloudToGroundCount");
        tag.removeTag("lightningStrikes");
        WeatherSavedData legacy = new WeatherSavedData("lightning-v4-legacy");
        legacy.readFromNBT(tag);
        assertNotNull(legacy.snapshot());
        assertEquals(0L, legacy.snapshot().lightningCount);
        assertEquals(1L, legacy.snapshot().nextLightningId);
        assertTrue(legacy.snapshot().lightningStrikes.isEmpty());
        assertFalse(legacy.snapshot().storms.get(0).electrification.electrified);
    }
}
