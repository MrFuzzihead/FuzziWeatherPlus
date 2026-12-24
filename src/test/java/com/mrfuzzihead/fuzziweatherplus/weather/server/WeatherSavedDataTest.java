package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;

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
        simulation.tickSeconds(100.0D);
        WeatherSnapshot original = simulation.snapshot();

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
        for (int i = 0; i < original.storms.size(); i++) {
            StormSnapshot a = original.storms.get(i);
            StormSnapshot b = restored.storms.get(i);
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
        }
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
}
