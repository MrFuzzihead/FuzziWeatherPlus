package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormClimatologyConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormFidelityConfig;

public class ConfigM63cMappingTest {

    @Test
    public void defaultsEnableM63cOptOutFeaturesAndKeepBoundedTuning() {
        StormFidelityConfig fidelity = Config.stormFidelityConfig();
        StormClimatologyConfig climatology = Config.stormClimatologyConfig();
        MicrophysicsConfig micro = Config.microphysicsConfig();
        assertTrue(fidelity.enabled);
        assertTrue(climatology.enabled);
        assertTrue(micro.fidelityEnabled);
        assertEquals(0.55D, fidelity.lpMoistureMax01, 0.0D);
        assertEquals(0.78D, fidelity.hpMoistureMin01, 0.0D);
        assertEquals(0.5D, fidelity.anvilGain, 0.0D);
        assertTrue(fidelity.cyclicTornadogenesisEnabled);
        assertEquals(4, fidelity.maxCyclesPerSupercell);
        assertEquals(5, fidelity.tornadoFunnelSegments);
        assertEquals(90.0D, climatology.seasonPeriodDays, 0.0D);
        assertEquals(14.0D, climatology.regimePeriodDays, 0.0D);
        assertEquals(300.0D, climatology.baseSpawnIntervalSeconds, 0.0D);
        assertEquals(80.0D, micro.maxHailDiameterMm, 0.0D);
        assertEquals(0.5D, micro.massNumberCoupling, 0.0D);
        assertEquals("weather.fidelity", Config.CATEGORY_WEATHER_FIDELITY);
        assertEquals("weather.climatology", Config.CATEGORY_WEATHER_CLIMATOLOGY);
    }

    @Test
    public void explicitOptOutDisablesM63cFeatures() {
        boolean oldFid = Config.stormFidelityEnabled;
        boolean oldClim = Config.stormClimatologyEnabled;
        boolean oldMicro = Config.microphysicsFidelityEnabled;
        try {
            Config.stormFidelityEnabled = false;
            Config.stormClimatologyEnabled = false;
            Config.microphysicsFidelityEnabled = false;
            assertFalse(Config.stormFidelityConfig().enabled);
            assertFalse(Config.stormClimatologyConfig().enabled);
            assertFalse(Config.microphysicsConfig().fidelityEnabled);
        } finally {
            Config.stormFidelityEnabled = oldFid;
            Config.stormClimatologyEnabled = oldClim;
            Config.microphysicsFidelityEnabled = oldMicro;
        }
    }

    @Test
    public void forgeFieldsMapAndClampForM63cConfigs() {
        boolean oldFid = Config.stormFidelityEnabled;
        boolean oldClim = Config.stormClimatologyEnabled;
        boolean oldMicro = Config.microphysicsFidelityEnabled;
        double oldLp = Config.stormFidelityLpMoistureMax01;
        double oldHp = Config.stormFidelityHpMoistureMin01;
        int oldCycles = Config.stormFidelityMaxCyclesPerSupercell;
        int oldSegments = Config.stormFidelityTornadoFunnelSegments;
        double oldSeason = Config.stormClimatologySeasonPeriodDays;
        double oldSpawn = Config.stormClimatologyBaseSpawnIntervalSeconds;
        double oldHail = Config.microphysicsMaxHailDiameterMm;
        double oldMass = Config.microphysicsMassNumberCoupling;
        try {
            Config.stormFidelityEnabled = true;
            Config.stormFidelityLpMoistureMax01 = 0.40D;
            Config.stormFidelityMaxCyclesPerSupercell = 6;
            Config.stormFidelityTornadoFunnelSegments = 7;
            StormFidelityConfig fidelity = Config.stormFidelityConfig();
            assertTrue(fidelity.enabled);
            assertEquals(0.40D, fidelity.lpMoistureMax01, 0.0D);
            assertEquals(6, fidelity.maxCyclesPerSupercell);
            assertEquals(7, fidelity.tornadoFunnelSegments);

            Config.stormClimatologyEnabled = true;
            Config.stormClimatologySeasonPeriodDays = 30.0D;
            Config.stormClimatologyBaseSpawnIntervalSeconds = 120.0D;
            StormClimatologyConfig climatology = Config.stormClimatologyConfig();
            assertTrue(climatology.enabled);
            assertEquals(30.0D, climatology.seasonPeriodDays, 0.0D);
            assertEquals(120.0D, climatology.baseSpawnIntervalSeconds, 0.0D);

            Config.microphysicsFidelityEnabled = true;
            Config.microphysicsMaxHailDiameterMm = 120.0D;
            Config.microphysicsMassNumberCoupling = 0.7D;
            MicrophysicsConfig micro = Config.microphysicsConfig();
            assertTrue(micro.fidelityEnabled);
            assertEquals(120.0D, micro.maxHailDiameterMm, 0.0D);
            assertEquals(0.7D, micro.massNumberCoupling, 0.0D);

            Config.stormFidelityLpMoistureMax01 = 99.0D;
            Config.stormFidelityHpMoistureMin01 = 0.0D;
            Config.stormFidelityMaxCyclesPerSupercell = 99;
            Config.stormFidelityTornadoFunnelSegments = 1;
            Config.stormClimatologySeasonPeriodDays = 9999.0D;
            Config.stormClimatologyBaseSpawnIntervalSeconds = 1.0D;
            Config.microphysicsMaxHailDiameterMm = 9999.0D;
            Config.microphysicsMassNumberCoupling = -1.0D;
            StormFidelityConfig clampedFid = Config.stormFidelityConfig();
            StormClimatologyConfig clampedClim = Config.stormClimatologyConfig();
            MicrophysicsConfig clampedMicro = Config.microphysicsConfig();
            assertEquals(0.75D, clampedFid.lpMoistureMax01, 0.0D);
            assertTrue(clampedFid.hpMoistureMin01 >= clampedFid.lpMoistureMax01 + 0.05D - 1.0E-9D);
            assertEquals(8, clampedFid.maxCyclesPerSupercell);
            assertEquals(3, clampedFid.tornadoFunnelSegments);
            assertEquals(365.0D, clampedClim.seasonPeriodDays, 0.0D);
            assertEquals(30.0D, clampedClim.baseSpawnIntervalSeconds, 0.0D);
            assertEquals(200.0D, clampedMicro.maxHailDiameterMm, 0.0D);
            assertEquals(0.0D, clampedMicro.massNumberCoupling, 0.0D);
        } finally {
            Config.stormFidelityEnabled = oldFid;
            Config.stormClimatologyEnabled = oldClim;
            Config.microphysicsFidelityEnabled = oldMicro;
            Config.stormFidelityLpMoistureMax01 = oldLp;
            Config.stormFidelityMaxCyclesPerSupercell = oldCycles;
            Config.stormFidelityTornadoFunnelSegments = oldSegments;
            Config.stormClimatologySeasonPeriodDays = oldSeason;
            Config.stormClimatologyBaseSpawnIntervalSeconds = oldSpawn;
            Config.stormFidelityHpMoistureMin01 = oldHp;
            Config.microphysicsMaxHailDiameterMm = oldHail;
            Config.microphysicsMassNumberCoupling = oldMass;
        }
    }
}
