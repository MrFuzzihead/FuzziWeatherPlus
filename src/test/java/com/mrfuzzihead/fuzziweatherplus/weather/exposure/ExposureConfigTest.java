package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ExposureConfigTest {

    @Test
    public void defaultsMatchDocumentedValues() {
        ExposureConfig config = ExposureConfig.defaults();

        assertTrue(config.isEnabled());
        assertTrue(config.isEffectsEnabled());
        assertTrue(config.isHudEnabled());
        assertFalse(config.isDetailedHud());
        assertEquals(10, config.getSampleIntervalTicks());
        assertEquals(10, config.getSyncIntervalTicks());
        assertEquals(24, config.getShelterScanHeight());
        assertEquals(4, config.getHeatRadiusBlocks());
        assertEquals(8, config.getMaxSamplingScansPerTick());
        assertEquals(0.35D, config.getChillEffectThreshold(), 1.0E-9D);
        assertEquals(0.10D, config.getMovementPenaltyMax(), 1.0E-9D);
        assertEquals(0.08D, config.getMiningPenaltyMax(), 1.0E-9D);
        assertEquals(
            "minecraft:glass, minecraft:stained_glass, minecraft:glass_pane, minecraft:stained_glass_pane",
            config.getGlassBlockNames());
        assertEquals(
            "minecraft:fire, minecraft:lava, minecraft:flowing_lava, minecraft:lit_furnace",
            config.getHeatBlockNames());
        assertFalse(config.isSnowAccumulationEnabled());
        assertTrue(config.isSnowMeltEnabled());
        assertEquals(5, config.getSnowTickIntervalTicks());
        assertEquals(2, config.getSnowMaxOpsPerTick());
        assertEquals(2, config.getSnowMeltMaxOpsPerTick());
        assertEquals(32, config.getSnowRadiusBlocks());
        assertEquals(0.35D, config.getSnowMinIntensity(), 1.0E-9D);
        assertEquals(0.5D, config.getSnowMaxTemperatureCelsius(), 1.0E-9D);
        assertEquals(1.0D, config.getSnowMeltMinTemperatureCelsius(), 1.0E-9D);
        assertEquals(4, config.getSnowAttemptsPerOperation());
    }

    @Test
    public void builderClampsOutOfRangeValues() {
        ExposureConfig config = ExposureConfig.builder()
            .withSampleIntervalTicks(0)
            .withSyncIntervalTicks(-5)
            .withShelterScanHeight(-1)
            .withHeatRadiusBlocks(-2)
            .withMaxSamplingScansPerTick(-1)
            .withChillEffectThreshold(1.5D)
            .withMovementPenaltyMax(-0.2D)
            .withMiningPenaltyMax(2.0D)
            .withSnowTickIntervalTicks(0)
            .withSnowMaxOpsPerTick(-1)
            .withSnowMeltMaxOpsPerTick(1000)
            .withSnowRadiusBlocks(500)
            .withSnowMinIntensity(-1.0D)
            .withSnowAttemptsPerOperation(0)
            .build();

        assertEquals(1, config.getSampleIntervalTicks());
        assertEquals(1, config.getSyncIntervalTicks());
        assertEquals(0, config.getShelterScanHeight());
        assertEquals(0, config.getHeatRadiusBlocks());
        assertEquals(0, config.getMaxSamplingScansPerTick());
        assertEquals(1.0D, config.getChillEffectThreshold(), 1.0E-9D);
        assertEquals(0.0D, config.getMovementPenaltyMax(), 1.0E-9D);
        assertEquals(1.0D, config.getMiningPenaltyMax(), 1.0E-9D);
        assertEquals(1, config.getSnowTickIntervalTicks());
        assertEquals(0, config.getSnowMaxOpsPerTick());
        assertEquals(64, config.getSnowMeltMaxOpsPerTick());
        assertEquals(128, config.getSnowRadiusBlocks());
        assertEquals(0.0D, config.getSnowMinIntensity(), 1.0E-9D);
        assertEquals(1, config.getSnowAttemptsPerOperation());
    }

    @Test
    public void builderReplacesNonFiniteAndNullValuesWithFallbacks() {
        ExposureConfig config = ExposureConfig.builder()
            .withChillEffectThreshold(Double.NaN)
            .withMovementPenaltyMax(Double.POSITIVE_INFINITY)
            .withMiningPenaltyMax(Double.NaN)
            .withGlassBlockNames(null)
            .withHeatBlockNames(null)
            .withSnowMinIntensity(Double.NaN)
            .withSnowMaxTemperatureCelsius(Double.POSITIVE_INFINITY)
            .withSnowMeltMinTemperatureCelsius(Double.NaN)
            .build();

        assertEquals(0.35D, config.getChillEffectThreshold(), 1.0E-9D);
        assertEquals(0.10D, config.getMovementPenaltyMax(), 1.0E-9D);
        assertEquals(0.08D, config.getMiningPenaltyMax(), 1.0E-9D);
        assertEquals(ExposureConfig.DEFAULT_GLASS_BLOCK_NAMES, config.getGlassBlockNames());
        assertEquals(ExposureConfig.DEFAULT_HEAT_BLOCK_NAMES, config.getHeatBlockNames());
        assertEquals(0.35D, config.getSnowMinIntensity(), 1.0E-9D);
        assertEquals(0.5D, config.getSnowMaxTemperatureCelsius(), 1.0E-9D);
        assertEquals(1.0D, config.getSnowMeltMinTemperatureCelsius(), 1.0E-9D);
    }

    @Test
    public void builderAppliesCustomValues() {
        ExposureConfig config = ExposureConfig.builder()
            .withEnabled(false)
            .withEffectsEnabled(false)
            .withDetailedHud(true)
            .withMovementPenaltyMax(0.25D)
            .withSnowAccumulationEnabled(true)
            .withSnowRadiusBlocks(16)
            .build();

        assertFalse(config.isEnabled());
        assertFalse(config.isEffectsEnabled());
        assertTrue(config.isDetailedHud());
        assertEquals(0.25D, config.getMovementPenaltyMax(), 1.0E-9D);
        assertTrue(config.isSnowAccumulationEnabled());
        assertEquals(16, config.getSnowRadiusBlocks());
    }
}
