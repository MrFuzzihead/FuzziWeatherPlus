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
