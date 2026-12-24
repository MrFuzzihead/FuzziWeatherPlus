package com.mrfuzzihead.fuzziweatherplus.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterClass;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterSample;

public class WeatherApiExposureTest {

    @Test
    public void windSamplesAreImmutableSafeAndBounded() {
        WindSample calm = WindSample.zero(false);
        assertEquals(0.0D, calm.speedMps, 0.0D);
        assertEquals(0.0D, calm.bearingDegrees, 0.0D);
        assertFalse(calm.localized);

        WindSample east = WindSample.of(10.0D, 0.0D, true);
        assertEquals(10.0D, east.speedMps, 1.0E-9D);
        assertEquals(90.0D, east.bearingDegrees, 1.0E-9D);
        assertTrue(east.localized);

        WindSample south = WindSample.of(0.0D, -4.0D, true);
        assertEquals(180.0D, south.bearingDegrees, 1.0E-9D);

        WindSample sanitized = WindSample.of(Double.NaN, Double.POSITIVE_INFINITY, false);
        assertEquals(0.0D, sanitized.windXMps, 0.0D);
        assertEquals(0.0D, sanitized.windZMps, 0.0D);
        assertEquals(0.0D, sanitized.speedMps, 0.0D);
    }

    @Test
    public void nullWorldAndPlayerQueriesReturnSafeNeutralSamples() {
        WindSample wind = WeatherAPI.sampleWind(null, 0.0D, 0.0D, 0.0D);
        assertNotNull(wind);
        assertEquals(0.0D, wind.speedMps, 0.0D);

        ShelterSample shelter = WeatherAPI.sampleShelter(null, 0.0D, 0.0D, 0.0D);
        assertNotNull(shelter);
        assertEquals(ShelterClass.OPEN, shelter.getShelterClass());
        assertEquals(0.0D, shelter.getRainBlock01(), 0.0D);

        ExposureReading exposure = WeatherAPI.sampleExposure(null, 0.0D, 0.0D, 0.0D);
        assertNotNull(exposure);
        assertEquals(
            0.0D,
            exposure.getState()
                .getWetness01(),
            0.0D);
        assertEquals(
            0.0D,
            exposure.getState()
                .getChill01(),
            0.0D);

        ExposureReading playerExposure = WeatherAPI.getExposure(null, null);
        assertNotNull(playerExposure);
        assertEquals(0.0D, playerExposure.getMovementPenalty01(), 0.0D);
        assertEquals(0.0D, playerExposure.getMiningPenalty01(), 0.0D);
        assertEquals(ShelterClass.OPEN, playerExposure.getShelterClass());
    }

    @Test
    public void exposureConfigMappingReflectsLiveFieldsAndRestores() {
        boolean oldEnabled = Config.enableExposure;
        boolean oldEffects = Config.enableExposureEffects;
        boolean oldHud = Config.enableExposureHud;
        boolean oldDetailed = Config.detailedExposureHud;
        boolean oldSnow = Config.enableSnowAccumulation;
        double oldMove = Config.exposureMovementPenaltyMax;
        int oldInterval = Config.exposureSampleIntervalTicks;
        try {
            Config.enableExposure = false;
            Config.enableExposureEffects = false;
            Config.enableExposureHud = false;
            Config.detailedExposureHud = true;
            Config.enableSnowAccumulation = true;
            Config.exposureMovementPenaltyMax = 0.2D;
            Config.exposureSampleIntervalTicks = 25;

            com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig config = Config.exposureConfig();
            assertFalse(config.isEnabled());
            assertFalse(config.isEffectsEnabled());
            assertFalse(config.isHudEnabled());
            assertTrue(config.isDetailedHud());
            assertTrue(config.isSnowAccumulationEnabled());
            assertEquals(0.2D, config.getMovementPenaltyMax(), 1.0E-9D);
            assertEquals(25, config.getSampleIntervalTicks());
        } finally {
            Config.enableExposure = oldEnabled;
            Config.enableExposureEffects = oldEffects;
            Config.enableExposureHud = oldHud;
            Config.detailedExposureHud = oldDetailed;
            Config.enableSnowAccumulation = oldSnow;
            Config.exposureMovementPenaltyMax = oldMove;
            Config.exposureSampleIntervalTicks = oldInterval;
        }
    }
}
