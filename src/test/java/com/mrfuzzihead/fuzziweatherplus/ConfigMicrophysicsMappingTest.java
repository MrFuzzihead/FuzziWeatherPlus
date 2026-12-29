package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;

public class ConfigMicrophysicsMappingTest {

    @Test
    public void defaultsEnableOptOutAndKeepTuning() {
        MicrophysicsConfig config = Config.microphysicsConfig();
        assertTrue(config.enabled);
        assertEquals(0.02D, config.autoconversionPerSecond, 0.0D);
        assertEquals(0.3D, config.graupelFraction, 0.0D);
        assertEquals(8.0D, config.fallSpeedRainMps, 0.0D);
        assertEquals(75.0D, config.maxReflectivityDbz, 0.0D);
        assertEquals(1.0D, config.maxHydrometeor01, 0.0D);
    }

    @Test
    public void explicitOptOutDisablesMicrophysics() {
        boolean oldEnabled = Config.microphysicsEnabled;
        try {
            Config.microphysicsEnabled = false;
            assertFalse(Config.microphysicsConfig().enabled);
        } finally {
            Config.microphysicsEnabled = oldEnabled;
        }
    }

    @Test
    public void forgeValuesMapIntoMicrophysicsConfig() {
        boolean oldEnabled = Config.microphysicsEnabled;
        double oldAuto = Config.microphysicsAutoconversionPerSecond;
        double oldGraupel = Config.microphysicsGraupelFraction;
        double oldFall = Config.microphysicsFallSpeedRainMps;
        double oldEvap = Config.microphysicsEvaporationPerSecond;
        double oldFreezing = Config.microphysicsFreezingLevelC;
        double oldRefl = Config.microphysicsMaxReflectivityDbz;
        double oldSeed = Config.microphysicsStormSeedFractionPerSecond;
        try {
            Config.microphysicsEnabled = true;
            Config.microphysicsAutoconversionPerSecond = 0.08D;
            Config.microphysicsGraupelFraction = 0.6D;
            Config.microphysicsFallSpeedRainMps = 12.0D;
            Config.microphysicsEvaporationPerSecond = 0.05D;
            Config.microphysicsFreezingLevelC = -2.0D;
            Config.microphysicsMaxReflectivityDbz = 80.0D;
            Config.microphysicsStormSeedFractionPerSecond = 0.15D;
            MicrophysicsConfig config = Config.microphysicsConfig();
            assertTrue(config.enabled);
            assertEquals(0.08D, config.autoconversionPerSecond, 0.0D);
            assertEquals(0.6D, config.graupelFraction, 0.0D);
            assertEquals(12.0D, config.fallSpeedRainMps, 0.0D);
            assertEquals(0.05D, config.evaporationPerSecond, 0.0D);
            assertEquals(-2.0D, config.freezingLevelC, 0.0D);
            assertEquals(80.0D, config.maxReflectivityDbz, 0.0D);
            assertEquals(0.15D, config.stormSeedFractionPerSecond, 0.0D);
        } finally {
            Config.microphysicsEnabled = oldEnabled;
            Config.microphysicsAutoconversionPerSecond = oldAuto;
            Config.microphysicsGraupelFraction = oldGraupel;
            Config.microphysicsFallSpeedRainMps = oldFall;
            Config.microphysicsEvaporationPerSecond = oldEvap;
            Config.microphysicsFreezingLevelC = oldFreezing;
            Config.microphysicsMaxReflectivityDbz = oldRefl;
            Config.microphysicsStormSeedFractionPerSecond = oldSeed;
        }
    }

    @Test
    public void unsafeMicrophysicsValuesClampToFiniteRanges() {
        double oldAuto = Config.microphysicsAutoconversionPerSecond;
        double oldMaxH = Config.microphysicsMaxHydrometeor01;
        double oldRefl = Config.microphysicsMaxReflectivityDbz;
        double oldCool = Config.microphysicsEvaporationCoolingCPerFraction;
        double oldGraupel = Config.microphysicsGraupelFraction;
        try {
            Config.microphysicsAutoconversionPerSecond = 99.0D;
            Config.microphysicsMaxHydrometeor01 = 50.0D;
            Config.microphysicsMaxReflectivityDbz = 500.0D;
            Config.microphysicsEvaporationCoolingCPerFraction = -50.0D;
            Config.microphysicsGraupelFraction = 5.0D;
            MicrophysicsConfig config = Config.microphysicsConfig();
            assertEquals(0.2D, config.autoconversionPerSecond, 0.0D);
            assertEquals(2.0D, config.maxHydrometeor01, 0.0D);
            assertEquals(100.0D, config.maxReflectivityDbz, 0.0D);
            assertEquals(0.0D, config.evaporationCoolingCPerFraction, 0.0D);
            assertEquals(1.0D, config.graupelFraction, 0.0D);
        } finally {
            Config.microphysicsAutoconversionPerSecond = oldAuto;
            Config.microphysicsMaxHydrometeor01 = oldMaxH;
            Config.microphysicsMaxReflectivityDbz = oldRefl;
            Config.microphysicsEvaporationCoolingCPerFraction = oldCool;
            Config.microphysicsGraupelFraction = oldGraupel;
        }
    }
}
