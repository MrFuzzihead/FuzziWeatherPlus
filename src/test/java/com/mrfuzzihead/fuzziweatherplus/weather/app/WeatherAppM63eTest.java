package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

public class WeatherAppM63eTest {

    private static final WeatherAppFormatter FORMATTER = new WeatherAppFormatter();

    @Test
    public void effectiveConfigExposesM63eKnobsDefaultsProvenanceAndOverrides() {
        WeatherAppEffectiveConfig baseline = new WeatherAppEffectiveConfig(
            WeatherAppPreset.BASELINE,
            Collections.<String, String>emptyMap());
        assertFalse(baseline.ensembleForecastConfig().enabled);
        assertFalse(baseline.assimilationConfig().enabled);
        assertFalse(baseline.returnPeriodConfig().enabled);
        assertFalse(baseline.predictiveWarningConfig().enabled);
        assertEquals("12", baseline.effectiveValue("ensemble.memberCount"));
        assertEquals("250", baseline.effectiveValue("assimilation.maxInnovationMeters"));
        assertEquals("8", baseline.effectiveValue("calibration.minSamples"));
        assertEquals("0.35", baseline.effectiveValue("predictive.minProbability01"));

        WeatherAppEffectiveConfig preset = new WeatherAppEffectiveConfig(
            WeatherAppPreset.ENSEMBLE,
            Collections.<String, String>emptyMap());
        assertTrue(preset.ensembleForecastConfig().enabled);
        assertTrue(preset.assimilationConfig().enabled);
        assertTrue(preset.returnPeriodConfig().enabled);
        assertTrue(preset.predictiveWarningConfig().enabled);
        assertEquals(12, preset.ensembleForecastConfig().memberCount);
        assertEquals(0.40D, preset.assimilationConfig().observationWeight, 0.0D);

        Map<String, String> overrides = new HashMap<String, String>();
        overrides.put("ensemble.memberCount", "20");
        overrides.put("assimilation.observationWeight", "0.65");
        overrides.put("calibration.reliabilityBins", "7");
        overrides.put("predictive.minProbability01", "0.5");
        WeatherAppEffectiveConfig overridden = new WeatherAppEffectiveConfig(WeatherAppPreset.ENSEMBLE, overrides);
        assertEquals(20, overridden.ensembleForecastConfig().memberCount);
        assertEquals(0.65D, overridden.assimilationConfig().observationWeight, 0.0D);
        assertEquals(7, overridden.returnPeriodConfig().reliabilityBins);
        assertEquals(0.5D, overridden.predictiveWarningConfig().minProbability01, 0.0D);
        assertEquals(
            "override",
            overridden.rows()
                .stream()
                .filter(row -> "ensemble.memberCount".equals(row.key()))
                .findFirst()
                .get()
                .source());
    }

    @Test
    public void ensemblePresetRunsDeterministicallyAndWritesM63eDiagnostics() throws Exception {
        WeatherAppReport first = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=ensemble", "--duration=45", "--format=all" }));
        WeatherAppReport second = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=ensemble", "--duration=45", "--format=all" }));
        String text = FORMATTER.toText(first);
        String json = FORMATTER.toJson(first);
        assertTrue(text.contains("schemaVersion: m6.3g-weather-app-1"));
        assertTrue(json.contains("\"schemaVersion\": \"m6.3g-weather-app-1\""));
        assertTrue(text.contains("M6.3e ensemble/assimilation/verification"));
        assertTrue(
            text.contains("boundary: no future tornado prediction") || text.contains("no future tornado prediction"));
        assertTrue(text.contains("no real observational/reanalysis/NWP data bundled"));
        assertTrue(text.contains("not real-world calibrated"));
        assertTrue(text.contains("separate from observed-hazard warnings"));
        assertTrue(json.contains("\"m63e\""));
        assertTrue(json.contains("\"ensembleEnabled\": true"));
        assertTrue(json.contains("\"assimilationEnabled\": true"));
        assertTrue(json.contains("\"calibrationEnabled\": true"));
        assertTrue(json.contains("\"predictiveWarningsEnabled\": true"));
        assertEquals(text, FORMATTER.toText(second));
        assertEquals(json, FORMATTER.toJson(second));

        WeatherAppReport.M63eSummary e = first.m63e();
        assertTrue(e.ensembleEnabled);
        assertTrue(e.assimilationEnabled);
        assertTrue(e.calibrationEnabled);
        assertTrue(e.predictiveWarningsEnabled);
        assertTrue(e.memberCount > 0);
        assertTrue(e.positionSpreadMeters > 0.0D);
        assertTrue(e.positionSpreadMeters <= 1500.0D + 1.0E-9D);
        assertTrue(e.spread01 >= 0.0D && e.spread01 <= 1.0D);
        assertTrue(e.arrivalProbability01 >= 0.0D && e.arrivalProbability01 <= 1.0D);
        assertTrue(e.impactProbability01 >= 0.0D && e.impactProbability01 <= 1.0D);
        assertTrue(e.assimilationUpdates >= 1L);
        assertTrue(e.assimilationAccepted >= 1L);
        assertTrue(e.assimilationCovariance01 >= 0.05D && e.assimilationCovariance01 <= 1.0D);
        assertTrue(e.assimilationGain01 >= 0.0D && e.assimilationGain01 <= 1.0D);
        assertTrue(e.climatologySampleCount > 0);
        assertTrue(e.returnLevel2y01 >= 0.0D && e.returnLevel100y01 <= 1.0D);
        assertTrue(e.verificationRecordCount >= 1);
        assertTrue(e.verificationResolvedCount >= 1);
        assertTrue(e.brierScore >= 0.0D && e.brierScore <= 1.0D);
        assertTrue(e.crpsScore >= 0.0D && e.crpsScore <= 1.0D);
        assertTrue(e.calibrationError >= 0.0D && e.calibrationError <= 1.0D);
        assertTrue(
            "predictiveIssue=" + e.predictiveIssueCount
                + " impact="
                + e.impactProbability01
                + " forecastCount="
                + e.forecastCount
                + " spread="
                + e.positionSpreadMeters
                + " hazard="
                + e.hazardProbability01,
            e.predictiveIssueCount >= 1);
        assertTrue(e.observationSynthetic);
        assertEquals(SyntheticModelObservationProviderName(), e.observationSource);
        assertTrue(
            FORMATTER.toEnsembleCsv(first)
                .startsWith(WeatherAppFormatter.ENSEMBLE_HEADER));
        assertTrue(
            FORMATTER.toAssimilationCsv(first)
                .startsWith(WeatherAppFormatter.ASSIMILATION_HEADER));
        assertTrue(
            FORMATTER.toCalibrationCsv(first)
                .startsWith(WeatherAppFormatter.CALIBRATION_HEADER));
        assertTrue(
            FORMATTER.toPredictiveWarningsCsv(first)
                .startsWith(WeatherAppFormatter.PREDICTIVE_HEADER));

        Path dir = Files.createTempDirectory("fuzzi-weather-app-m63e");
        java.util.List<Path> written = FORMATTER.writeFiles(first, WeatherAppOptions.OutputFormat.ALL, dir.toString());
        assertEquals(15, written.size());
        assertTrue(Files.exists(dir.resolve("ensemble.csv")));
        assertTrue(Files.exists(dir.resolve("assimilation.csv")));
        assertTrue(Files.exists(dir.resolve("calibration.csv")));
        assertTrue(Files.exists(dir.resolve("predictive_warnings.csv")));
    }

    @Test
    public void ensemblePresetUsesConfiguredObserverPositionForPredictiveWarnings() throws Exception {
        WeatherAppReport shifted = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=ensemble", "--position=1000,1000", "--duration=45" }));
        WeatherAppReport.M63eSummary e = shifted.m63e();
        assertTrue(
            "predictiveIssue=" + e.predictiveIssueCount + " impact=" + e.impactProbability01,
            e.predictiveIssueCount >= 1);
        assertTrue(Double.isFinite(e.positionSpreadMeters));
    }

    private static String SyntheticModelObservationProviderName() {
        return com.mrfuzzihead.fuzziweatherplus.weather.hazard.SyntheticModelObservationProvider.SOURCE;
    }

    @Test
    public void legacySmokeKeepsM63eDisabledAndExistingPresetFileCountsUnchanged() throws Exception {
        WeatherAppReport smoke = WeatherApp
            .buildReport(WeatherAppOptions.parse(new String[] { "--preset=smoke", "--duration=10", "--format=all" }));
        WeatherAppReport.M63eSummary e = smoke.m63e();
        assertFalse(e.ensembleEnabled);
        assertFalse(e.assimilationEnabled);
        assertFalse(e.calibrationEnabled);
        assertFalse(e.predictiveWarningsEnabled);
        assertEquals(0, e.memberCount);
        assertEquals(0L, e.assimilationUpdates);
        assertEquals(0, e.verificationRecordCount);
        assertEquals(0, e.predictiveActiveCount);
        assertEquals("none", e.observationSource);
        Path dir = Files.createTempDirectory("fuzzi-weather-app-m63e-smoke");
        java.util.List<Path> written = FORMATTER.writeFiles(smoke, WeatherAppOptions.OutputFormat.ALL, dir.toString());
        assertEquals(7, written.size());
        assertFalse(Files.exists(dir.resolve("ensemble.csv")));
        assertFalse(Files.exists(dir.resolve("assimilation.csv")));
        assertFalse(Files.exists(dir.resolve("calibration.csv")));
        assertFalse(Files.exists(dir.resolve("predictive_warnings.csv")));

        Path climDir = Files.createTempDirectory("fuzzi-weather-app-m63e-clim");
        WeatherAppReport climatology = WeatherApp.buildReport(
            WeatherAppOptions.parse(new String[] { "--preset=climatology", "--duration=12", "--format=all" }));
        assertEquals(
            14,
            FORMATTER.writeFiles(climatology, WeatherAppOptions.OutputFormat.ALL, climDir.toString())
                .size());
    }
}
