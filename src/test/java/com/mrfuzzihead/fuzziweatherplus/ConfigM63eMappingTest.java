package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecastConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodConfig;

public class ConfigM63eMappingTest {

    @Test
    public void defaultsEnableM63eOptOutFeaturesAndKeepBoundedTuning() {
        EnsembleForecastConfig ensemble = Config.ensembleForecastConfig();
        AssimilationConfig assimilation = Config.assimilationConfig();
        ReturnPeriodConfig calibration = Config.returnPeriodConfig();
        PredictiveWarningConfig predictive = Config.predictiveWarningConfig();
        assertTrue(ensemble.enabled);
        assertTrue(assimilation.enabled);
        assertTrue(calibration.enabled);
        assertTrue(predictive.enabled);
        assertEquals(12, ensemble.memberCount);
        assertEquals(1800.0D, ensemble.horizonSeconds, 0.0D);
        assertEquals(1500.0D, ensemble.maxSpreadMeters, 0.0D);
        assertEquals(0.35D, assimilation.observationWeight, 0.0D);
        assertEquals(250.0D, assimilation.maxInnovationMeters, 0.0D);
        assertEquals(8, calibration.minSamples);
        assertEquals(256, calibration.maxSamples);
        assertEquals(5, calibration.reliabilityBins);
        assertEquals(0.35D, predictive.minProbability01, 0.0D);
        assertEquals(180.0D, predictive.warningDurationSeconds, 0.0D);
        assertEquals("weather.ensemble", Config.CATEGORY_WEATHER_ENSEMBLE);
        assertEquals("weather.assimilation", Config.CATEGORY_WEATHER_ASSIMILATION);
        assertEquals("weather.calibration", Config.CATEGORY_WEATHER_CALIBRATION);
        assertEquals("weather.predictive", Config.CATEGORY_WEATHER_PREDICTIVE);
    }

    @Test
    public void explicitOptOutDisablesM63eFeatures() {
        boolean oldE = Config.ensembleForecastEnabled;
        boolean oldA = Config.assimilationEnabled;
        boolean oldC = Config.selfCalibrationEnabled;
        boolean oldP = Config.predictiveWarningsEnabled;
        try {
            Config.ensembleForecastEnabled = false;
            Config.assimilationEnabled = false;
            Config.selfCalibrationEnabled = false;
            Config.predictiveWarningsEnabled = false;
            assertFalse(Config.ensembleForecastConfig().enabled);
            assertFalse(Config.assimilationConfig().enabled);
            assertFalse(Config.returnPeriodConfig().enabled);
            assertFalse(Config.predictiveWarningConfig().enabled);
        } finally {
            Config.ensembleForecastEnabled = oldE;
            Config.assimilationEnabled = oldA;
            Config.selfCalibrationEnabled = oldC;
            Config.predictiveWarningsEnabled = oldP;
        }
    }

    @Test
    public void forgeFieldsMapAndClampForM63eConfigs() {
        boolean oldE = Config.ensembleForecastEnabled;
        boolean oldA = Config.assimilationEnabled;
        boolean oldC = Config.selfCalibrationEnabled;
        boolean oldP = Config.predictiveWarningsEnabled;
        int oldMembers = Config.ensembleMemberCount;
        double oldSpread = Config.ensembleMaxSpreadMeters;
        double oldWeight = Config.assimilationObservationWeight;
        int oldBins = Config.selfCalibrationReliabilityBins;
        double oldProb = Config.predictiveWarningMinProbability01;
        int oldPredMax = Config.predictiveWarningMaxWarnings;
        try {
            Config.ensembleForecastEnabled = true;
            Config.ensembleMemberCount = 20;
            Config.ensembleMaxSpreadMeters = 2500.0D;
            EnsembleForecastConfig ensemble = Config.ensembleForecastConfig();
            assertTrue(ensemble.enabled);
            assertEquals(20, ensemble.memberCount);
            assertEquals(2500.0D, ensemble.maxSpreadMeters, 0.0D);

            Config.assimilationEnabled = true;
            Config.assimilationObservationWeight = 0.6D;
            AssimilationConfig assimilation = Config.assimilationConfig();
            assertTrue(assimilation.enabled);
            assertEquals(0.6D, assimilation.observationWeight, 0.0D);

            Config.selfCalibrationEnabled = true;
            Config.selfCalibrationReliabilityBins = 8;
            ReturnPeriodConfig calibration = Config.returnPeriodConfig();
            assertTrue(calibration.enabled);
            assertEquals(8, calibration.reliabilityBins);

            Config.predictiveWarningsEnabled = true;
            Config.predictiveWarningMinProbability01 = 0.5D;
            Config.predictiveWarningMaxWarnings = 16;
            PredictiveWarningConfig predictive = Config.predictiveWarningConfig();
            assertTrue(predictive.enabled);
            assertEquals(0.5D, predictive.minProbability01, 0.0D);
            assertEquals(16, predictive.maxWarnings);

            Config.ensembleMemberCount = 999;
            Config.ensembleMaxSpreadMeters = 1.0D;
            Config.assimilationObservationWeight = 9.0D;
            Config.selfCalibrationReliabilityBins = 20;
            Config.predictiveWarningMinProbability01 = -2.0D;
            Config.predictiveWarningMaxWarnings = 0;
            EnsembleForecastConfig ce = Config.ensembleForecastConfig();
            AssimilationConfig ca = Config.assimilationConfig();
            ReturnPeriodConfig cc = Config.returnPeriodConfig();
            PredictiveWarningConfig cp = Config.predictiveWarningConfig();
            assertEquals(32, ce.memberCount);
            assertEquals(10.0D, ce.maxSpreadMeters, 0.0D);
            assertEquals(1.0D, ca.observationWeight, 0.0D);
            assertEquals(10, cc.reliabilityBins);
            assertEquals(0.0D, cp.minProbability01, 0.0D);
            assertEquals(1, cp.maxWarnings);
        } finally {
            Config.ensembleForecastEnabled = oldE;
            Config.assimilationEnabled = oldA;
            Config.selfCalibrationEnabled = oldC;
            Config.predictiveWarningsEnabled = oldP;
            Config.ensembleMemberCount = oldMembers;
            Config.ensembleMaxSpreadMeters = oldSpread;
            Config.assimilationObservationWeight = oldWeight;
            Config.selfCalibrationReliabilityBins = oldBins;
            Config.predictiveWarningMinProbability01 = oldProb;
            Config.predictiveWarningMaxWarnings = oldPredMax;
        }
    }
}
