package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.JetStreamConfig;

public class ConfigJetMappingTest {

    @Test
    public void defaultJetConfigIsLegacyEquivalent() {
        JetStreamConfig config = Config.jetStreamConfig();
        assertTrue(config.isLegacyEquivalent());
        assertEquals(JetStreamConfig.DEFAULT_PEAK_SPEED_MPS, config.peakSpeedMps, 0.0D);
        assertEquals(0.0D, config.meanderAmplitudeMeters, 0.0D);
        assertEquals(0.0D, config.lowPressureCoupling, 0.0D);
        assertEquals(0.0D, config.verticalCoupling, 0.0D);
        assertEquals(0.0D, config.frontLiftCoupling, 0.0D);
    }

    @Test
    public void forgeJetValuesMapIntoJetStreamConfig() {
        double oldPeak = Config.jetPeakSpeedMps;
        double oldDirection = Config.jetDirectionDegrees;
        double oldWidth = Config.jetWidthMeters;
        double oldMeander = Config.jetMeanderAmplitudeMeters;
        double oldLow = Config.jetLowPressureCoupling;
        double oldSeason = Config.jetSeasonalAmplitude;
        double oldVertical = Config.jetVerticalCoupling;
        double oldFront = Config.jetFrontLiftCoupling;
        double oldMax = Config.jetMaxSpeedMps;
        boolean oldSouth = Config.jetSouthernHemisphere;
        try {
            Config.jetPeakSpeedMps = 48.0D;
            Config.jetDirectionDegrees = 270.0D;
            Config.jetWidthMeters = 2500.0D;
            Config.jetMeanderAmplitudeMeters = 900.0D;
            Config.jetLowPressureCoupling = 0.6D;
            Config.jetSeasonalAmplitude = 0.25D;
            Config.jetVerticalCoupling = 0.8D;
            Config.jetFrontLiftCoupling = 0.5D;
            Config.jetMaxSpeedMps = 90.0D;
            Config.jetSouthernHemisphere = true;

            JetStreamConfig config = Config.jetStreamConfig();

            assertEquals(48.0D, config.peakSpeedMps, 0.0D);
            assertEquals(270.0D, config.directionDegrees, 0.0D);
            assertEquals(2500.0D, config.widthMeters, 0.0D);
            assertEquals(900.0D, config.meanderAmplitudeMeters, 0.0D);
            assertEquals(0.6D, config.lowPressureCoupling, 0.0D);
            assertEquals(0.25D, config.seasonalAmplitude, 0.0D);
            assertEquals(0.8D, config.verticalCoupling, 0.0D);
            assertEquals(0.5D, config.frontLiftCoupling, 0.0D);
            assertEquals(90.0D, config.maxSpeedMps, 0.0D);
            assertTrue(config.southernHemisphere);
            assertFalse(config.isLegacyEquivalent());
        } finally {
            Config.jetPeakSpeedMps = oldPeak;
            Config.jetDirectionDegrees = oldDirection;
            Config.jetWidthMeters = oldWidth;
            Config.jetMeanderAmplitudeMeters = oldMeander;
            Config.jetLowPressureCoupling = oldLow;
            Config.jetSeasonalAmplitude = oldSeason;
            Config.jetVerticalCoupling = oldVertical;
            Config.jetFrontLiftCoupling = oldFront;
            Config.jetMaxSpeedMps = oldMax;
            Config.jetSouthernHemisphere = oldSouth;
        }
    }

    @Test
    public void unsafeLiveJetValuesStayFiniteAndClamped() {
        double oldPeak = Config.jetPeakSpeedMps;
        double oldWidth = Config.jetWidthMeters;
        double oldMax = Config.jetMaxSpeedMps;
        try {
            Config.jetPeakSpeedMps = 9999.0D;
            Config.jetWidthMeters = -50.0D;
            Config.jetMaxSpeedMps = 5000.0D;
            JetStreamConfig config = Config.jetStreamConfig();
            assertEquals(120.0D, config.peakSpeedMps, 0.0D);
            assertEquals(100.0D, config.widthMeters, 0.0D);
            assertEquals(200.0D, config.maxSpeedMps, 0.0D);
        } finally {
            Config.jetPeakSpeedMps = oldPeak;
            Config.jetWidthMeters = oldWidth;
            Config.jetMaxSpeedMps = oldMax;
        }
    }
}
