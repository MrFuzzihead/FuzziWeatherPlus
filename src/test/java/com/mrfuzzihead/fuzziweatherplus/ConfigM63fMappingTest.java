package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.domain.ClimateDomainConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSyncConfig;

public class ConfigM63fMappingTest {

    @Test
    public void defaultsEnableM63fOptOutFeaturesAndKeepBoundedTuning() {
        GridSyncConfig sync = Config.gridSyncConfig();
        ClimateDomainConfig domains = Config.climateDomainConfig();
        assertTrue(sync.enabled);
        assertEquals(20, sync.intervalTicks);
        assertEquals(512.0D, sync.rangeBlocks, 0.0D);
        assertEquals(256, sync.maxColumns);
        assertEquals(32768, sync.maxPayloadBytes);
        assertTrue(sync.sparseEnabled);
        assertTrue(sync.deltaEnabled);
        assertTrue(domains.enabled);
        assertEquals(8, domains.maxDomains);
        assertEquals(16, domains.maxActiveRegions);
        assertEquals(256.0D, domains.blendDistanceMeters, 0.0D);
        assertEquals(64, domains.maxChunkSamplesPerStep);
        assertEquals("weather.gridsync", Config.CATEGORY_WEATHER_GRIDSYNC);
        assertEquals("weather.domains", Config.CATEGORY_WEATHER_DOMAINS);
    }

    @Test
    public void explicitOptOutDisablesM63fFeatures() {
        boolean oldSync = Config.gridSyncEnabled;
        boolean oldDomains = Config.climateDomainsEnabled;
        try {
            Config.gridSyncEnabled = false;
            Config.climateDomainsEnabled = false;
            assertFalse(Config.gridSyncConfig().enabled);
            assertFalse(Config.climateDomainConfig().enabled);
        } finally {
            Config.gridSyncEnabled = oldSync;
            Config.climateDomainsEnabled = oldDomains;
        }
    }

    @Test
    public void forgeFieldsMapAndClampForM63fConfigs() {
        boolean oldSync = Config.gridSyncEnabled;
        int oldInterval = Config.gridSyncIntervalTicks;
        int oldCols = Config.gridSyncMaxColumns;
        boolean oldDomains = Config.climateDomainsEnabled;
        int oldMaxDomains = Config.climateDomainMaxDomains;
        double oldBlend = Config.climateDomainBlendDistanceMeters;
        try {
            Config.gridSyncEnabled = true;
            Config.gridSyncIntervalTicks = 40;
            Config.gridSyncMaxColumns = 128;
            GridSyncConfig sync = Config.gridSyncConfig();
            assertTrue(sync.enabled);
            assertEquals(40, sync.intervalTicks);
            assertEquals(128, sync.maxColumns);
            Config.climateDomainsEnabled = true;
            Config.climateDomainMaxDomains = 12;
            Config.climateDomainBlendDistanceMeters = 300.0D;
            ClimateDomainConfig domains = Config.climateDomainConfig();
            assertTrue(domains.enabled);
            assertEquals(12, domains.maxDomains);
            assertEquals(300.0D, domains.blendDistanceMeters, 0.0D);
            Config.gridSyncIntervalTicks = 1;
            Config.gridSyncMaxColumns = 5000;
            Config.climateDomainMaxDomains = 999;
            Config.climateDomainBlendDistanceMeters = 99999.0D;
            assertEquals(10, Config.gridSyncConfig().intervalTicks);
            assertEquals(1024, Config.gridSyncConfig().maxColumns);
            assertEquals(64, Config.climateDomainConfig().maxDomains);
            assertEquals(4096.0D, Config.climateDomainConfig().blendDistanceMeters, 0.0D);
        } finally {
            Config.gridSyncEnabled = oldSync;
            Config.gridSyncIntervalTicks = oldInterval;
            Config.gridSyncMaxColumns = oldCols;
            Config.climateDomainsEnabled = oldDomains;
            Config.climateDomainMaxDomains = oldMaxDomains;
            Config.climateDomainBlendDistanceMeters = oldBlend;
        }
    }
}
