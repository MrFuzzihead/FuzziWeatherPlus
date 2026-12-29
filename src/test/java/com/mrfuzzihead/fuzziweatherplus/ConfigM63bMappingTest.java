package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.SynopticDynamicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ConservationConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionConfig;

public class ConfigM63bMappingTest {

    @Test
    public void defaultsEnableM63bOptOutFeaturesAndKeepLegacyTuningValues() {
        SynopticDynamicsConfig synoptic = Config.synopticDynamicsConfig();
        ConservationConfig conservation = Config.conservationConfig();
        ResolvedConvectionConfig resolved = Config.resolvedConvectionConfig();
        assertTrue(synoptic.enabled);
        assertTrue(conservation.enabled);
        assertTrue(resolved.enabled);
        assertEquals(0.0025D, synoptic.pressureTendencyHpaPerSecond, 0.0D);
        assertEquals(0.25D, synoptic.thermalWindCoupling, 0.0D);
        assertEquals(20.0D, synoptic.maxThermalWindMps, 0.0D);
        assertEquals(0.65D, synoptic.occlusionThreshold01, 0.0D);
        assertEquals(0.25D, conservation.minNormalizedDensity, 0.0D);
        assertEquals(1.75D, conservation.maxNormalizedDensity, 0.0D);
        assertEquals(1.0E-6D, conservation.closureTolerance, 0.0D);
        assertEquals(600.0D, resolved.minCapeJPerKg, 0.0D);
        assertEquals(100.0D, resolved.maxCinJPerKg, 0.0D);
        assertEquals(0.15D, resolved.minConvergence01, 0.0D);
        assertEquals(0.10D, resolved.minMoistureFluxConvergence01, 0.0D);
        assertEquals(5.0D, resolved.evaluationIntervalSeconds, 0.0D);
        assertEquals(8, resolved.maxCandidatesPerEvaluation);
        assertTrue(Config.CATEGORY_WEATHER_SYNOPTIC.equals("weather.synoptic"));
        assertTrue(Config.CATEGORY_WEATHER_CONSERVATION.equals("weather.conservation"));
        assertTrue(Config.CATEGORY_WEATHER_CONVECTION.equals("weather.convection"));
    }

    @Test
    public void forgeFieldsMapAndClampIntoBoundedM63bConfigs() {
        boolean oldSynoptic = Config.synopticDynamicsEnabled;
        double oldPressure = Config.synopticPressureTendencyHpaPerSecond;
        double oldThermalWind = Config.synopticThermalWindCoupling;
        double oldMaxThermal = Config.synopticMaxThermalWindMps;
        double oldOcclusion = Config.synopticOcclusionThreshold01;
        boolean oldConservation = Config.conservationEnabled;
        double oldMinDensity = Config.conservationMinNormalizedDensity;
        double oldMaxDensity = Config.conservationMaxNormalizedDensity;
        double oldClosure = Config.conservationClosureTolerance;
        boolean oldResolved = Config.resolvedConvectionEnabled;
        double oldCape = Config.resolvedConvectionMinCapeJPerKg;
        double oldCin = Config.resolvedConvectionMaxCinJPerKg;
        double oldConv = Config.resolvedConvectionMinConvergence01;
        double oldMfc = Config.resolvedConvectionMinMoistureFluxConvergence01;
        int oldCandidates = Config.resolvedConvectionMaxCandidatesPerEvaluation;
        int oldTriggers = Config.resolvedConvectionMaxTriggersPerStep;
        try {
            Config.synopticDynamicsEnabled = true;
            Config.synopticPressureTendencyHpaPerSecond = 0.02D;
            Config.synopticThermalWindCoupling = 0.4D;
            Config.synopticMaxThermalWindMps = 32.0D;
            Config.synopticOcclusionThreshold01 = 0.55D;
            SynopticDynamicsConfig synoptic = Config.synopticDynamicsConfig();
            assertTrue(synoptic.enabled);
            assertEquals(0.02D, synoptic.pressureTendencyHpaPerSecond, 0.0D);
            assertEquals(0.4D, synoptic.thermalWindCoupling, 0.0D);
            assertEquals(32.0D, synoptic.maxThermalWindMps, 0.0D);
            assertEquals(0.55D, synoptic.occlusionThreshold01, 0.0D);

            Config.conservationEnabled = true;
            Config.conservationMinNormalizedDensity = 0.3D;
            Config.conservationMaxNormalizedDensity = 2.5D;
            Config.conservationClosureTolerance = 1.0E-4D;
            ConservationConfig conservation = Config.conservationConfig();
            assertTrue(conservation.enabled);
            assertEquals(0.3D, conservation.minNormalizedDensity, 0.0D);
            assertEquals(2.5D, conservation.maxNormalizedDensity, 0.0D);
            assertEquals(1.0E-4D, conservation.closureTolerance, 0.0D);

            Config.resolvedConvectionEnabled = true;
            Config.resolvedConvectionMinCapeJPerKg = 300.0D;
            Config.resolvedConvectionMaxCinJPerKg = 400.0D;
            Config.resolvedConvectionMinConvergence01 = 0.05D;
            Config.resolvedConvectionMinMoistureFluxConvergence01 = 0.08D;
            Config.resolvedConvectionMaxCandidatesPerEvaluation = 12;
            Config.resolvedConvectionMaxTriggersPerStep = 3;
            ResolvedConvectionConfig resolved = Config.resolvedConvectionConfig();
            assertTrue(resolved.enabled);
            assertEquals(300.0D, resolved.minCapeJPerKg, 0.0D);
            assertEquals(400.0D, resolved.maxCinJPerKg, 0.0D);
            assertEquals(0.05D, resolved.minConvergence01, 0.0D);
            assertEquals(0.08D, resolved.minMoistureFluxConvergence01, 0.0D);
            assertEquals(12, resolved.maxCandidatesPerEvaluation);
            assertEquals(3, resolved.maxTriggersPerStep);

            Config.synopticOcclusionThreshold01 = 99.0D;
            Config.synopticMaxThermalWindMps = -5.0D;
            Config.conservationMinNormalizedDensity = 0.99D;
            Config.conservationMaxNormalizedDensity = 0.0D;
            Config.resolvedConvectionMinCapeJPerKg = -20.0D;
            Config.resolvedConvectionMaxCinJPerKg = 99999.0D;
            Config.resolvedConvectionMaxCandidatesPerEvaluation = 999;
            Config.resolvedConvectionMaxTriggersPerStep = 0;
            SynopticDynamicsConfig clampedSynoptic = Config.synopticDynamicsConfig();
            ConservationConfig clampedConservation = Config.conservationConfig();
            ResolvedConvectionConfig clampedResolved = Config.resolvedConvectionConfig();
            assertEquals(0.95D, clampedSynoptic.occlusionThreshold01, 0.0D);
            assertEquals(0.0D, clampedSynoptic.maxThermalWindMps, 0.0D);
            assertTrue(clampedConservation.minNormalizedDensity <= clampedConservation.maxNormalizedDensity);
            assertEquals(0.0D, clampedResolved.minCapeJPerKg, 0.0D);
            assertEquals(2000.0D, clampedResolved.maxCinJPerKg, 0.0D);
            assertEquals(32, clampedResolved.maxCandidatesPerEvaluation);
            assertEquals(1, clampedResolved.maxTriggersPerStep);
        } finally {
            Config.synopticDynamicsEnabled = oldSynoptic;
            Config.synopticPressureTendencyHpaPerSecond = oldPressure;
            Config.synopticThermalWindCoupling = oldThermalWind;
            Config.synopticMaxThermalWindMps = oldMaxThermal;
            Config.synopticOcclusionThreshold01 = oldOcclusion;
            Config.conservationEnabled = oldConservation;
            Config.conservationMinNormalizedDensity = oldMinDensity;
            Config.conservationMaxNormalizedDensity = oldMaxDensity;
            Config.conservationClosureTolerance = oldClosure;
            Config.resolvedConvectionEnabled = oldResolved;
            Config.resolvedConvectionMinCapeJPerKg = oldCape;
            Config.resolvedConvectionMaxCinJPerKg = oldCin;
            Config.resolvedConvectionMinConvergence01 = oldConv;
            Config.resolvedConvectionMinMoistureFluxConvergence01 = oldMfc;
            Config.resolvedConvectionMaxCandidatesPerEvaluation = oldCandidates;
            Config.resolvedConvectionMaxTriggersPerStep = oldTriggers;
        }
    }

    @Test
    public void explicitOptOutDisablesM63bFeatures() {
        boolean oldSynoptic = Config.synopticDynamicsEnabled;
        boolean oldConservation = Config.conservationEnabled;
        boolean oldResolved = Config.resolvedConvectionEnabled;
        try {
            Config.synopticDynamicsEnabled = false;
            Config.conservationEnabled = false;
            Config.resolvedConvectionEnabled = false;
            assertFalse(Config.synopticDynamicsConfig().enabled);
            assertFalse(Config.conservationConfig().enabled);
            assertFalse(Config.resolvedConvectionConfig().enabled);
        } finally {
            Config.synopticDynamicsEnabled = oldSynoptic;
            Config.conservationEnabled = oldConservation;
            Config.resolvedConvectionEnabled = oldResolved;
        }
    }
}
