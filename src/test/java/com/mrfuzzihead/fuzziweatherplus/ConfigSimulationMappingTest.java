package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;

public class ConfigSimulationMappingTest {

    @Test
    public void simulationRuntimeIsEnabledByDefault() {
        org.junit.Assert.assertTrue(Config.enableSimulationRuntime);
    }

    @Test
    public void climateModeDefaultsToSimulation() {
        assertEquals(ClimateMode.SIMULATION, Config.climateMode());
    }

    @Test
    public void climateModeParsesSimpleAndFallsBackToSimulation() {
        String oldMode = Config.climateMode;
        try {
            Config.climateMode = Config.CLIMATE_MODE_SIMPLE;
            assertEquals(ClimateMode.SIMPLE, Config.climateMode());

            Config.climateMode = "not-a-mode";
            assertEquals(ClimateMode.SIMULATION, Config.climateMode());

            Config.climateMode = null;
            assertEquals(ClimateMode.SIMULATION, Config.climateMode());
        } finally {
            Config.climateMode = oldMode;
        }
    }

    @Test
    public void forgeValuesMapIntoClimateConfig() {
        double oldMin = Config.climateMinTemperatureCelsius;
        double oldMax = Config.climateMaxTemperatureCelsius;
        double oldDiurnal = Config.climateDiurnalAmplitudeCelsius;
        double oldHumidity = Config.climateSeasonHumidityAmplitude;
        boolean oldSouthern = Config.climateSouthernHemisphere;
        try {
            Config.climateMinTemperatureCelsius = -10.0D;
            Config.climateMaxTemperatureCelsius = 30.0D;
            Config.climateDiurnalAmplitudeCelsius = 2.0D;
            Config.climateSeasonHumidityAmplitude = 0.2D;
            Config.climateSouthernHemisphere = true;

            ClimateConfig config = Config.climateConfig();

            assertEquals(-10.0D, config.minTemperatureCelsius(), 0.0D);
            assertEquals(30.0D, config.maxTemperatureCelsius(), 0.0D);
            assertEquals(2.0D, config.diurnalAmplitudeCelsius(), 0.0D);
            assertEquals(0.2D, config.seasonHumidityAmplitude(), 0.0D);
            assertTrue(config.southernHemisphere());
        } finally {
            Config.climateMinTemperatureCelsius = oldMin;
            Config.climateMaxTemperatureCelsius = oldMax;
            Config.climateDiurnalAmplitudeCelsius = oldDiurnal;
            Config.climateSeasonHumidityAmplitude = oldHumidity;
            Config.climateSouthernHemisphere = oldSouthern;
        }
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
