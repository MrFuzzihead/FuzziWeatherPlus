package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import net.minecraft.world.World;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.BiomeClimate;

public class WorldClimateSourceTest {

    @Test
    public void unloadedChunkFallsBackToTheNeutralBaseline() {
        World world = mock(World.class);
        when(world.getBiomeGenForCoords(0, 0)).thenThrow(new NullPointerException("chunk cache empty"));
        WorldClimateSource source = new WorldClimateSource(world);

        BiomeClimate sample = source.sample(0.0D, 0.0D);

        assertEquals(0.5D, sample.normalizedTemperature, 0.0D);
        assertEquals(0.5D, sample.relativeHumidity, 0.0D);
        assertEquals(64.0D, sample.elevationMeters, 0.0D);
    }

    @Test
    public void unloadedChunkDoesNotTriggerHeightGeneration() {
        World world = mock(World.class);
        when(world.blockExists(0, 0, 0)).thenReturn(false);
        when(world.getHeightValue(0, 0)).thenThrow(new AssertionError("unloaded chunk height query"));
        WorldClimateSource source = new WorldClimateSource(world);

        BiomeClimate sample = source.sample(0.0D, 0.0D);

        assertEquals(0.5D, sample.normalizedTemperature, 0.0D);
        assertEquals(0.5D, sample.relativeHumidity, 0.0D);
        assertEquals(64.0D, sample.elevationMeters, 0.0D);
    }
}
