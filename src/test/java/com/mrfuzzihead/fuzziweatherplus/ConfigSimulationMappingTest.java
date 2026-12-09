package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;

public class ConfigSimulationMappingTest {

    @Test
    public void simulationRuntimeIsEnabledByDefault() {
        org.junit.Assert.assertTrue(Config.enableSimulationRuntime);
    }

    @Test
    public void forgeValuesMapIntoSimulationConfig() {
        boolean oldAuto = Config.simAutoSpawn;
        int oldMax = Config.simMaxStorms;
        double oldRadius = Config.simSpawnRadiusBlocks;
        try {
            Config.simAutoSpawn = false;
            Config.simMaxStorms = 3;
            Config.simSpawnRadiusBlocks = 1234.0D;

            SimulationConfig config = Config.simulationConfig();

            assertEquals(false, config.autoSpawn());
            assertEquals(3, config.maxStorms());
            assertEquals(1234.0D, config.spawnRadiusBlocks(), 0.0D);
        } finally {
            Config.simAutoSpawn = oldAuto;
            Config.simMaxStorms = oldMax;
            Config.simSpawnRadiusBlocks = oldRadius;
        }
    }
}
