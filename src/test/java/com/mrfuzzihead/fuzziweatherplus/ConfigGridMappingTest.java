package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;

public class ConfigGridMappingTest {

    @Test
    public void defaultsEnableOptOutGridAndKeepBoundedLegacyCompatibleConfigs() {
        AtmosphereGridConfig grid = Config.gridConfig();
        BoundaryLayerConfig boundary = Config.boundaryConfig();
        assertTrue(grid.enabled);
        assertEquals(32, grid.widthCells);
        assertEquals(32, grid.heightCells);
        assertEquals(128.0D, grid.cellSizeMeters, 0.0D);
        assertEquals(5.0D, grid.updateIntervalSeconds, 0.0D);
        assertEquals(150.0D, boundary.pblMinMeters, 0.0D);
        assertEquals(1800.0D, boundary.pblMaxMeters, 0.0D);
        assertEquals(0.25D, boundary.minInitiationFactor, 0.0D);
        boolean oldEnabled = Config.gridEnabled;
        try {
            Config.gridEnabled = false;
            assertFalse(Config.gridConfig().enabled);
        } finally {
            Config.gridEnabled = oldEnabled;
        }
    }

    @Test
    public void forgeValuesMapIntoGridAndBoundaryConfigs() {
        boolean oldEnabled = Config.gridEnabled;
        int oldWidth = Config.gridWidthCells;
        int oldHeight = Config.gridHeightCells;
        double oldCell = Config.gridCellSizeMeters;
        double oldInterval = Config.gridUpdateIntervalSeconds;
        double oldFront = Config.gridFrontogenesisGain;
        double oldSteering = Config.gridPressureSteering;
        double oldCooling = Config.gridStormCoolingCPerSec;
        double oldPblMin = Config.boundaryPblMinMeters;
        double oldPblMax = Config.boundaryPblMaxMeters;
        double oldMinInit = Config.boundaryMinInitiationFactor;
        try {
            Config.gridEnabled = true;
            Config.gridWidthCells = 24;
            Config.gridHeightCells = 20;
            Config.gridCellSizeMeters = 96.0D;
            Config.gridUpdateIntervalSeconds = 10.0D;
            Config.gridFrontogenesisGain = 2.5D;
            Config.gridPressureSteering = 0.6D;
            Config.gridStormCoolingCPerSec = 0.05D;
            Config.boundaryPblMinMeters = 100.0D;
            Config.boundaryPblMaxMeters = 2200.0D;
            Config.boundaryMinInitiationFactor = 0.4D;

            AtmosphereGridConfig grid = Config.gridConfig();
            BoundaryLayerConfig boundary = Config.boundaryConfig();
            assertTrue(grid.enabled);
            assertEquals(24, grid.widthCells);
            assertEquals(20, grid.heightCells);
            assertEquals(96.0D, grid.cellSizeMeters, 0.0D);
            assertEquals(10.0D, grid.updateIntervalSeconds, 0.0D);
            assertEquals(2.5D, grid.frontogenesisGain, 0.0D);
            assertEquals(0.6D, grid.pressureSteering, 0.0D);
            assertEquals(0.05D, grid.stormCoolingCPerSec, 0.0D);
            assertEquals(100.0D, boundary.pblMinMeters, 0.0D);
            assertEquals(2200.0D, boundary.pblMaxMeters, 0.0D);
            assertEquals(0.4D, boundary.minInitiationFactor, 0.0D);
        } finally {
            Config.gridEnabled = oldEnabled;
            Config.gridWidthCells = oldWidth;
            Config.gridHeightCells = oldHeight;
            Config.gridCellSizeMeters = oldCell;
            Config.gridUpdateIntervalSeconds = oldInterval;
            Config.gridFrontogenesisGain = oldFront;
            Config.gridPressureSteering = oldSteering;
            Config.gridStormCoolingCPerSec = oldCooling;
            Config.boundaryPblMinMeters = oldPblMin;
            Config.boundaryPblMaxMeters = oldPblMax;
            Config.boundaryMinInitiationFactor = oldMinInit;
        }
    }

    @Test
    public void invalidBoundaryOrderFallsBackToDefaults() {
        double oldMin = Config.boundaryPblMinMeters;
        double oldMax = Config.boundaryPblMaxMeters;
        try {
            Config.boundaryPblMinMeters = 900.0D;
            Config.boundaryPblMaxMeters = 400.0D;
            BoundaryLayerConfig fallback = Config.boundaryConfig();
            assertEquals(150.0D, fallback.pblMinMeters, 0.0D);
            assertEquals(1800.0D, fallback.pblMaxMeters, 0.0D);
        } finally {
            Config.boundaryPblMinMeters = oldMin;
            Config.boundaryPblMaxMeters = oldMax;
        }
    }
}
