package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import net.minecraft.world.World;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProperties;

public class WorldSurfaceProviderTest {

    @Test
    public void unloadedChunkUsesFallbackElevationWithoutLoadingTerrain() {
        World world = mock(World.class);
        when(world.blockExists(0, 0, 0)).thenReturn(false);
        when(world.getHeightValue(0, 0)).thenThrow(new AssertionError("unloaded chunk height query"));
        when(world.getBlock(0, 0, 0)).thenThrow(new AssertionError("unloaded chunk block query"));
        WorldSurfaceProvider provider = new WorldSurfaceProvider(world);
        ClimateSample sample = new ClimateSample(15.0D, 0.5D, 0.5D, 72.0D);

        GridSurfaceProperties properties = provider.propertiesAt(0.5D, 0.5D, 0.0D, sample);

        assertEquals(72.0D, properties.elevationMeters, 0.0D);
    }
}
