package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningConfig;

public class ConfigHazardVerificationMappingTest {

    @Test
    public void defaultsEnableM62fOptOutFeaturesAndKeepTuning() {
        HazardConfig hazard = Config.hazardConfig();
        WarningConfig warning = Config.warningConfig();
        VerificationConfig verification = Config.verificationConfig();
        assertTrue(hazard.enabled);
        assertTrue(warning.enabled);
        assertTrue(verification.enabled);
        assertEquals(64, hazard.maxHazards);
        assertEquals(30.0D, warning.issueCooldownSeconds, 0.0D);
        assertEquals(15.0D, verification.forecastRecordIntervalSeconds, 0.0D);
    }

    @Test
    public void explicitOptOutDisablesHazardWarningVerification() {
        boolean oldHazards = Config.hazardsEnabled;
        boolean oldWarnings = Config.warningsEnabled;
        boolean oldVerification = Config.verificationEnabled;
        try {
            Config.hazardsEnabled = false;
            Config.warningsEnabled = false;
            Config.verificationEnabled = false;
            assertFalse(Config.hazardConfig().enabled);
            assertFalse(Config.warningConfig().enabled);
            assertFalse(Config.verificationConfig().enabled);
        } finally {
            Config.hazardsEnabled = oldHazards;
            Config.warningsEnabled = oldWarnings;
            Config.verificationEnabled = oldVerification;
        }
    }

    @Test
    public void forgeValuesMapIntoHazardWarningVerificationConfigs() {
        boolean oldHazards = Config.hazardsEnabled;
        boolean oldWarnings = Config.warningsEnabled;
        boolean oldVerification = Config.verificationEnabled;
        int oldMaxHazards = Config.hazardMaxHazards;
        double oldTornadoDuration = Config.hazardTornadoDurationSeconds;
        double oldHailMin = Config.hazardHailMinIntensity01;
        double oldLightningRadius = Config.hazardLightningRadiusMeters;
        double oldIssueCooldown = Config.warningIssueCooldownSeconds;
        double oldUpdateCooldown = Config.warningUpdateCooldownSeconds;
        double oldWarningDuration = Config.warningDurationSeconds;
        double oldRecordInterval = Config.verificationForecastRecordIntervalSeconds;
        double oldHeadingSpread = Config.verificationUncertaintyHeadingSpreadDegrees;
        double oldArrivalTolerance = Config.verificationArrivalToleranceSeconds;
        try {
            Config.hazardsEnabled = true;
            Config.warningsEnabled = true;
            Config.verificationEnabled = true;
            Config.hazardMaxHazards = 32;
            Config.hazardTornadoDurationSeconds = 240.0D;
            Config.hazardHailMinIntensity01 = 0.3D;
            Config.hazardLightningRadiusMeters = 500.0D;
            Config.warningIssueCooldownSeconds = 45.0D;
            Config.warningUpdateCooldownSeconds = 12.0D;
            Config.warningDurationSeconds = 200.0D;
            Config.verificationForecastRecordIntervalSeconds = 20.0D;
            Config.verificationUncertaintyHeadingSpreadDegrees = 20.0D;
            Config.verificationArrivalToleranceSeconds = 30.0D;

            HazardConfig hazard = Config.hazardConfig();
            WarningConfig warning = Config.warningConfig();
            VerificationConfig verification = Config.verificationConfig();
            assertTrue(hazard.enabled);
            assertTrue(warning.enabled);
            assertTrue(verification.enabled);
            assertEquals(32, hazard.maxHazards);
            assertEquals(240.0D, hazard.tornadoDurationSeconds, 0.0D);
            assertEquals(0.3D, hazard.hailMinIntensity01, 0.0D);
            assertEquals(500.0D, hazard.lightningRadiusMeters, 0.0D);
            assertEquals(45.0D, warning.issueCooldownSeconds, 0.0D);
            assertEquals(12.0D, warning.updateCooldownSeconds, 0.0D);
            assertEquals(200.0D, warning.warningDurationSeconds, 0.0D);
            assertEquals(20.0D, verification.forecastRecordIntervalSeconds, 0.0D);
            assertEquals(20.0D, verification.uncertaintyHeadingSpreadDegrees, 0.0D);
            assertEquals(30.0D, verification.arrivalToleranceSeconds, 0.0D);
        } finally {
            Config.hazardsEnabled = oldHazards;
            Config.warningsEnabled = oldWarnings;
            Config.verificationEnabled = oldVerification;
            Config.hazardMaxHazards = oldMaxHazards;
            Config.hazardTornadoDurationSeconds = oldTornadoDuration;
            Config.hazardHailMinIntensity01 = oldHailMin;
            Config.hazardLightningRadiusMeters = oldLightningRadius;
            Config.warningIssueCooldownSeconds = oldIssueCooldown;
            Config.warningUpdateCooldownSeconds = oldUpdateCooldown;
            Config.warningDurationSeconds = oldWarningDuration;
            Config.verificationForecastRecordIntervalSeconds = oldRecordInterval;
            Config.verificationUncertaintyHeadingSpreadDegrees = oldHeadingSpread;
            Config.verificationArrivalToleranceSeconds = oldArrivalTolerance;
        }
    }

    @Test
    public void unsafeHazardAndWarningValuesClampToFiniteRanges() {
        int oldMax = Config.hazardMaxHazards;
        double oldDuration = Config.hazardTornadoDurationSeconds;
        double oldRadius = Config.hazardLightningRadiusMeters;
        double oldIssue = Config.warningIssueCooldownSeconds;
        double oldWarningDuration = Config.warningDurationSeconds;
        double oldSpread = Config.verificationUncertaintyHeadingSpreadDegrees;
        try {
            Config.hazardMaxHazards = 99999;
            Config.hazardTornadoDurationSeconds = -100.0D;
            Config.hazardLightningRadiusMeters = 99999.0D;
            Config.warningIssueCooldownSeconds = -50.0D;
            Config.warningDurationSeconds = 1.0D;
            Config.verificationUncertaintyHeadingSpreadDegrees = 900.0D;
            HazardConfig hazard = Config.hazardConfig();
            WarningConfig warning = Config.warningConfig();
            VerificationConfig verification = Config.verificationConfig();
            assertEquals(256, hazard.maxHazards);
            assertEquals(10.0D, hazard.tornadoDurationSeconds, 0.0D);
            assertEquals(2000.0D, hazard.lightningRadiusMeters, 0.0D);
            assertEquals(0.0D, warning.issueCooldownSeconds, 0.0D);
            assertEquals(10.0D, warning.warningDurationSeconds, 0.0D);
            assertEquals(60.0D, verification.uncertaintyHeadingSpreadDegrees, 0.0D);
        } finally {
            Config.hazardMaxHazards = oldMax;
            Config.hazardTornadoDurationSeconds = oldDuration;
            Config.hazardLightningRadiusMeters = oldRadius;
            Config.warningIssueCooldownSeconds = oldIssue;
            Config.warningDurationSeconds = oldWarningDuration;
            Config.verificationUncertaintyHeadingSpreadDegrees = oldSpread;
        }
    }
}
