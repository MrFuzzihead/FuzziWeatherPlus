package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.TerrainConfig;

public class ConfigSurfaceTerrainMappingTest {

    @Test
    public void defaultsEnableSurfaceAndTerrainOptOut() {
        SurfaceConfig surface = Config.surfaceConfig();
        TerrainConfig terrain = Config.terrainConfig();
        assertTrue(surface.enabled);
        assertTrue(terrain.enabled);
        assertEquals(35.0D, surface.latitudeDegrees, 0.0D);
        assertEquals(1361.0D, surface.solarConstantWm2, 0.0D);
        assertEquals(4.0D, surface.waterHeatCapacityFactor, 0.0D);
        assertEquals(1.0D, terrain.orographicLiftGain, 0.0D);
        assertEquals(4096.0D, terrain.maxElevationMeters, 0.0D);
        boolean oldSurface = Config.surfaceEnabled;
        boolean oldTerrain = Config.terrainEnabled;
        try {
            Config.surfaceEnabled = false;
            Config.terrainEnabled = false;
            assertFalse(Config.surfaceConfig().enabled);
            assertFalse(Config.terrainConfig().enabled);
        } finally {
            Config.surfaceEnabled = oldSurface;
            Config.terrainEnabled = oldTerrain;
        }
    }

    @Test
    public void forgeValuesMapIntSurfaceAndTerrainConfigs() {
        boolean oldSurface = Config.surfaceEnabled;
        boolean oldTerrain = Config.terrainEnabled;
        double oldLatitude = Config.surfaceLatitudeDegrees;
        double oldSolar = Config.surfaceSolarConstantWm2;
        double oldWaterCap = Config.surfaceWaterHeatCapacityFactor;
        double oldShading = Config.surfaceCloudShadingFraction;
        double oldSnow = Config.surfaceSnowAlbedoMax;
        double oldLift = Config.terrainOrographicLiftGain;
        double oldShadow = Config.terrainRainShadowDryingGain;
        double oldBlock = Config.terrainBlockingStrength;
        double oldLapse = Config.terrainElevationLapseKPerMeter;
        try {
            Config.surfaceEnabled = true;
            Config.terrainEnabled = true;
            Config.surfaceLatitudeDegrees = 50.0D;
            Config.surfaceSolarConstantWm2 = 1400.0D;
            Config.surfaceWaterHeatCapacityFactor = 5.0D;
            Config.surfaceCloudShadingFraction = 0.6D;
            Config.surfaceSnowAlbedoMax = 0.9D;
            Config.terrainOrographicLiftGain = 2.0D;
            Config.terrainRainShadowDryingGain = 1.2D;
            Config.terrainBlockingStrength = 0.7D;
            Config.terrainElevationLapseKPerMeter = 0.008D;

            SurfaceConfig surface = Config.surfaceConfig();
            TerrainConfig terrain = Config.terrainConfig();
            assertTrue(surface.enabled);
            assertTrue(terrain.enabled);
            assertEquals(50.0D, surface.latitudeDegrees, 0.0D);
            assertEquals(1400.0D, surface.solarConstantWm2, 0.0D);
            assertEquals(5.0D, surface.waterHeatCapacityFactor, 0.0D);
            assertEquals(0.6D, surface.cloudShadingFraction, 0.0D);
            assertEquals(0.9D, surface.snowAlbedoMax, 0.0D);
            assertEquals(2.0D, terrain.orographicLiftGain, 0.0D);
            assertEquals(1.2D, terrain.rainShadowDryingGain, 0.0D);
            assertEquals(0.7D, terrain.blockingStrength, 0.0D);
            assertEquals(0.008D, terrain.elevationLapseKPerMeter, 0.0D);
        } finally {
            Config.surfaceEnabled = oldSurface;
            Config.terrainEnabled = oldTerrain;
            Config.surfaceLatitudeDegrees = oldLatitude;
            Config.surfaceSolarConstantWm2 = oldSolar;
            Config.surfaceWaterHeatCapacityFactor = oldWaterCap;
            Config.surfaceCloudShadingFraction = oldShading;
            Config.surfaceSnowAlbedoMax = oldSnow;
            Config.terrainOrographicLiftGain = oldLift;
            Config.terrainRainShadowDryingGain = oldShadow;
            Config.terrainBlockingStrength = oldBlock;
            Config.terrainElevationLapseKPerMeter = oldLapse;
        }
    }

    @Test
    public void unsafeSurfaceAndTerrainValuesClampToFiniteRanges() {
        double oldLat = Config.surfaceLatitudeDegrees;
        double oldSolar = Config.surfaceSolarConstantWm2;
        double oldCap = Config.surfaceWaterHeatCapacityFactor;
        double oldSensible = Config.surfaceSensibleFraction;
        double oldLatent = Config.surfaceLatentFraction;
        double oldMaxElev = Config.terrainMaxElevationMeters;
        double oldBlock = Config.terrainBlockingStrength;
        try {
            Config.surfaceLatitudeDegrees = 999.0D;
            Config.surfaceSolarConstantWm2 = -100.0D;
            Config.surfaceWaterHeatCapacityFactor = 99.0D;
            Config.surfaceSensibleFraction = 0.8D;
            Config.surfaceLatentFraction = 0.9D;
            Config.terrainMaxElevationMeters = 99999.0D;
            Config.terrainBlockingStrength = -3.0D;
            SurfaceConfig surface = Config.surfaceConfig();
            TerrainConfig terrain = Config.terrainConfig();
            assertEquals(90.0D, surface.latitudeDegrees, 0.0D);
            assertEquals(0.0D, surface.solarConstantWm2, 0.0D);
            assertEquals(10.0D, surface.waterHeatCapacityFactor, 0.0D);
            assertTrue(surface.latentFraction + surface.sensibleFraction <= 1.0D + 1.0E-9D);
            assertEquals(TerrainConfig.MAX_HARD_ELEVATION_METERS, terrain.maxElevationMeters, 0.0D);
            assertEquals(0.0D, terrain.blockingStrength, 0.0D);
        } finally {
            Config.surfaceLatitudeDegrees = oldLat;
            Config.surfaceSolarConstantWm2 = oldSolar;
            Config.surfaceWaterHeatCapacityFactor = oldCap;
            Config.surfaceSensibleFraction = oldSensible;
            Config.surfaceLatentFraction = oldLatent;
            Config.terrainMaxElevationMeters = oldMaxElev;
            Config.terrainBlockingStrength = oldBlock;
        }
    }
}
