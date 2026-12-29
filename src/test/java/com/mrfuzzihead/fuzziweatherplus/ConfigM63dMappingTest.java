package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig;

public class ConfigM63dMappingTest {

    @Test
    public void defaultsEnableM63dOptOutFeaturesAndKeepBoundedTuning() {
        ClimateRegimeConfig regimes = Config.climateRegimeConfig();
        OceanMemoryConfig ocean = Config.oceanMemoryConfig();
        HydrologyConfig hydrology = Config.hydrologyConfig();
        assertTrue(regimes.enabled);
        assertTrue(ocean.enabled);
        assertTrue(hydrology.enabled);
        assertEquals(1400.0D, regimes.ensoPeriodDays, 0.0D);
        assertEquals(28.0D, regimes.naoPeriodDays, 0.0D);
        assertEquals(0.80D, regimes.ensoAmplitude, 0.0D);
        assertEquals(0.35D, regimes.stormFrequencyModulation, 0.0D);
        assertEquals(50.0D, ocean.mixedLayerDepthMeters, 0.0D);
        assertEquals(4.0D, ocean.maxSstAnomalyC, 0.0D);
        assertEquals(1024.0D, ocean.recyclingDistanceMeters, 0.0D);
        assertEquals(0.35D, hydrology.runoffFraction, 0.0D);
        assertEquals(0.75D, hydrology.floodThreshold01, 0.0D);
        assertEquals("weather.regimes", Config.CATEGORY_WEATHER_REGIMES);
        assertEquals("weather.ocean", Config.CATEGORY_WEATHER_OCEAN);
        assertEquals("weather.hydrology", Config.CATEGORY_WEATHER_HYDROLOGY);
    }

    @Test
    public void explicitOptOutDisablesM63dFeatures() {
        boolean oldReg = Config.climateRegimeEnabled;
        boolean oldOcean = Config.oceanMemoryEnabled;
        boolean oldHydro = Config.hydrologyEnabled;
        try {
            Config.climateRegimeEnabled = false;
            Config.oceanMemoryEnabled = false;
            Config.hydrologyEnabled = false;
            assertFalse(Config.climateRegimeConfig().enabled);
            assertFalse(Config.oceanMemoryConfig().enabled);
            assertFalse(Config.hydrologyConfig().enabled);
        } finally {
            Config.climateRegimeEnabled = oldReg;
            Config.oceanMemoryEnabled = oldOcean;
            Config.hydrologyEnabled = oldHydro;
        }
    }

    @Test
    public void forgeFieldsMapAndClampForM63dConfigs() {
        boolean oldReg = Config.climateRegimeEnabled;
        boolean oldOcean = Config.oceanMemoryEnabled;
        boolean oldHydro = Config.hydrologyEnabled;
        double oldEnsoPeriod = Config.climateRegimeEnsoPeriodDays;
        double oldNaoAmp = Config.climateRegimeNaoAmplitude;
        double oldRegTau = Config.climateRegimeWetDryMemoryTauSeconds;
        double oldOceanDepth = Config.oceanMemoryMixedLayerDepthMeters;
        double oldOceanSst = Config.oceanMemoryMaxSstAnomalyC;
        double oldHydroRunoff = Config.hydrologyRunoffFraction;
        double oldHydroFlood = Config.hydrologyFloodThreshold01;
        double oldHydroWet = Config.hydrologyWetThreshold01;
        double oldHydroDry = Config.hydrologyDryThreshold01;
        try {
            Config.climateRegimeEnabled = true;
            Config.climateRegimeEnsoPeriodDays = 2000.0D;
            Config.climateRegimeNaoAmplitude = 0.25D;
            Config.climateRegimeWetDryMemoryTauSeconds = 43200.0D;
            ClimateRegimeConfig regimes = Config.climateRegimeConfig();
            assertTrue(regimes.enabled);
            assertEquals(2000.0D, regimes.ensoPeriodDays, 0.0D);
            assertEquals(0.25D, regimes.naoAmplitude, 0.0D);
            assertEquals(43200.0D, regimes.wetDryMemoryTauSeconds, 0.0D);

            Config.oceanMemoryEnabled = true;
            Config.oceanMemoryMixedLayerDepthMeters = 120.0D;
            Config.oceanMemoryMaxSstAnomalyC = 6.5D;
            OceanMemoryConfig ocean = Config.oceanMemoryConfig();
            assertTrue(ocean.enabled);
            assertEquals(120.0D, ocean.mixedLayerDepthMeters, 0.0D);
            assertEquals(6.5D, ocean.maxSstAnomalyC, 0.0D);

            Config.hydrologyEnabled = true;
            Config.hydrologyRunoffFraction = 0.6D;
            Config.hydrologyFloodThreshold01 = 0.5D;
            HydrologyConfig hydrology = Config.hydrologyConfig();
            assertTrue(hydrology.enabled);
            assertEquals(0.6D, hydrology.runoffFraction, 0.0D);
            assertEquals(0.5D, hydrology.floodThreshold01, 0.0D);

            Config.climateRegimeEnsoPeriodDays = 99999.0D;
            Config.climateRegimeNaoAmplitude = 5.0D;
            Config.oceanMemoryMixedLayerDepthMeters = 1.0D;
            Config.oceanMemoryMaxSstAnomalyC = 99.0D;
            Config.hydrologyRunoffFraction = 9.0D;
            Config.hydrologyFloodThreshold01 = 0.0D;
            Config.hydrologyWetThreshold01 = 0.9D;
            Config.hydrologyDryThreshold01 = 0.8D;
            ClimateRegimeConfig clampedReg = Config.climateRegimeConfig();
            OceanMemoryConfig clampedOcean = Config.oceanMemoryConfig();
            HydrologyConfig clampedHydro = Config.hydrologyConfig();
            assertEquals(3650.0D, clampedReg.ensoPeriodDays, 0.0D);
            assertEquals(1.0D, clampedReg.naoAmplitude, 0.0D);
            assertEquals(5.0D, clampedOcean.mixedLayerDepthMeters, 0.0D);
            assertEquals(12.0D, clampedOcean.maxSstAnomalyC, 0.0D);
            assertEquals(1.0D, clampedHydro.runoffFraction, 0.0D);
            assertEquals(0.05D, clampedHydro.floodThreshold01, 0.0D);
            assertTrue(clampedHydro.dryThreshold01 < clampedHydro.wetThreshold01);
        } finally {
            Config.climateRegimeEnabled = oldReg;
            Config.oceanMemoryEnabled = oldOcean;
            Config.hydrologyEnabled = oldHydro;
            Config.climateRegimeEnsoPeriodDays = oldEnsoPeriod;
            Config.climateRegimeNaoAmplitude = oldNaoAmp;
            Config.climateRegimeWetDryMemoryTauSeconds = oldRegTau;
            Config.oceanMemoryMixedLayerDepthMeters = oldOceanDepth;
            Config.oceanMemoryMaxSstAnomalyC = oldOceanSst;
            Config.hydrologyRunoffFraction = oldHydroRunoff;
            Config.hydrologyFloodThreshold01 = oldHydroFlood;
            Config.hydrologyWetThreshold01 = oldHydroWet;
            Config.hydrologyDryThreshold01 = oldHydroDry;
        }
    }
}
