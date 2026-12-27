package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;

public class ConfigLightningMappingTest {

    @Test
    public void defaultsMapMasterSwitchAndDocumentedLightningDefaults() {
        LightningConfig config = Config.lightningConfig();
        assertEquals(Config.enableLightning, config.enabled);
        assertEquals(0.12D, config.chargeBuildRate, 0.0D);
        assertEquals(0.08D, config.chargeDecayRate, 0.0D);
        assertEquals(0.30D, config.onsetCharge01, 0.0D);
        assertEquals(0.15D, config.shutdownCharge01, 0.0D);
        assertEquals(0.35D, config.minIntensity01, 0.0D);
        assertEquals(0.20D, config.minMoisture01, 0.0D);
        assertEquals(0.45D, config.updraftWeight, 0.0D);
        assertEquals(0.35D, config.iceWeight, 0.0D);
        assertEquals(0.20D, config.instabilityWeight, 0.0D);
        assertEquals(0.65D, config.icChance, 0.0D);
        assertEquals(0.20D, config.ccChance, 0.0D);
        assertEquals(0.15D, config.cgChance, 0.0D);
        assertEquals(1.5D, config.minFlashIntervalSeconds, 0.0D);
        assertEquals(8.0D, config.maxFlashIntervalSeconds, 0.0D);
        assertEquals(0.85D, config.groundStrikeRadiusFraction, 0.0D);
        assertEquals(0.65D, config.cloudStrikeSpreadFactor, 0.0D);
        assertEquals(8, config.leaderSegments);
        assertEquals(4, config.maxBranches);
        assertEquals(0.35D, config.branchLengthFraction, 0.0D);
        assertEquals(64, config.maxResidentStrikes);
        assertTrue(Config.lightningGameplayEffects);
        assertEquals(0.12D, Config.lightningEntityTargetChance, 0.0D);
        assertTrue(Config.lightningPreferHighGround);
        assertTrue(Config.lightningConductorBlockTokens.contains("lightning_rod"));
    }

    @Test
    public void forgeFieldsMapAndClampIntoLightningConfig() {
        boolean oldEnable = Config.enableLightning;
        double oldBuild = Config.lightningChargeBuildRate;
        double oldDecay = Config.lightningChargeDecayRate;
        double oldOnset = Config.lightningOnsetCharge01;
        double oldShutdown = Config.lightningShutdownCharge01;
        double oldMinIntensity = Config.lightningMinIntensity01;
        double oldMinMoisture = Config.lightningMinMoisture01;
        double oldUpdraft = Config.lightningUpdraftWeight;
        double oldIce = Config.lightningIceWeight;
        double oldInstability = Config.lightningInstabilityWeight;
        double oldIc = Config.lightningIcChance;
        double oldCc = Config.lightningCcChance;
        double oldCg = Config.lightningCgChance;
        double oldMinInterval = Config.lightningMinFlashIntervalSeconds;
        double oldMaxInterval = Config.lightningMaxFlashIntervalSeconds;
        double oldGround = Config.lightningGroundStrikeRadiusFraction;
        double oldCloud = Config.lightningCloudStrikeSpreadFactor;
        int oldSegments = Config.lightningLeaderSegments;
        int oldBranches = Config.lightningMaxBranches;
        double oldBranchLength = Config.lightningBranchLengthFraction;
        int oldResident = Config.lightningMaxResidentStrikes;
        try {
            Config.enableLightning = true;
            Config.lightningChargeBuildRate = 0.5D;
            Config.lightningChargeDecayRate = 0.25D;
            Config.lightningOnsetCharge01 = 0.4D;
            Config.lightningShutdownCharge01 = 0.2D;
            Config.lightningMinIntensity01 = 0.5D;
            Config.lightningMinMoisture01 = 0.3D;
            Config.lightningUpdraftWeight = 0.5D;
            Config.lightningIceWeight = 0.3D;
            Config.lightningInstabilityWeight = 0.2D;
            Config.lightningIcChance = 0.5D;
            Config.lightningCcChance = 0.3D;
            Config.lightningCgChance = 0.2D;
            Config.lightningMinFlashIntervalSeconds = 1.0D;
            Config.lightningMaxFlashIntervalSeconds = 4.0D;
            Config.lightningGroundStrikeRadiusFraction = 0.6D;
            Config.lightningCloudStrikeSpreadFactor = 0.9D;
            Config.lightningLeaderSegments = 12;
            Config.lightningMaxBranches = 6;
            Config.lightningBranchLengthFraction = 0.5D;
            Config.lightningMaxResidentStrikes = 96;
            LightningConfig config = Config.lightningConfig();
            assertTrue(config.enabled);
            assertEquals(0.5D, config.chargeBuildRate, 0.0D);
            assertEquals(0.25D, config.chargeDecayRate, 0.0D);
            assertEquals(0.4D, config.onsetCharge01, 0.0D);
            assertEquals(0.2D, config.shutdownCharge01, 0.0D);
            assertEquals(0.5D, config.minIntensity01, 0.0D);
            assertEquals(0.3D, config.minMoisture01, 0.0D);
            assertEquals(0.5D, config.updraftWeight, 0.0D);
            assertEquals(0.3D, config.iceWeight, 0.0D);
            assertEquals(0.2D, config.instabilityWeight, 0.0D);
            assertEquals(0.5D, config.icChance, 0.0D);
            assertEquals(0.3D, config.ccChance, 0.0D);
            assertEquals(0.2D, config.cgChance, 0.0D);
            assertEquals(1.0D, config.minFlashIntervalSeconds, 0.0D);
            assertEquals(4.0D, config.maxFlashIntervalSeconds, 0.0D);
            assertEquals(0.6D, config.groundStrikeRadiusFraction, 0.0D);
            assertEquals(0.9D, config.cloudStrikeSpreadFactor, 0.0D);
            assertEquals(12, config.leaderSegments);
            assertEquals(6, config.maxBranches);
            assertEquals(0.5D, config.branchLengthFraction, 0.0D);
            assertEquals(96, config.maxResidentStrikes);

            Config.lightningChargeBuildRate = 99.0D;
            Config.lightningOnsetCharge01 = 0.05D;
            Config.lightningShutdownCharge01 = 0.9D;
            Config.lightningMaxFlashIntervalSeconds = 0.1D;
            Config.lightningLeaderSegments = 0;
            Config.lightningMaxBranches = 99;
            Config.lightningMaxResidentStrikes = 99999;
            LightningConfig clamped = Config.lightningConfig();
            assertEquals(2.0D, clamped.chargeBuildRate, 0.0D);
            assertEquals(0.05D, clamped.onsetCharge01, 0.0D);
            assertEquals(0.04D, clamped.shutdownCharge01, 1.0E-9D);
            assertTrue(clamped.maxFlashIntervalSeconds >= clamped.minFlashIntervalSeconds);
            assertEquals(3, clamped.leaderSegments);
            assertEquals(12, clamped.maxBranches);
            assertEquals(256, clamped.maxResidentStrikes);

            Config.enableLightning = false;
            assertFalse(Config.lightningConfig().enabled);
        } finally {
            Config.enableLightning = oldEnable;
            Config.lightningChargeBuildRate = oldBuild;
            Config.lightningChargeDecayRate = oldDecay;
            Config.lightningOnsetCharge01 = oldOnset;
            Config.lightningShutdownCharge01 = oldShutdown;
            Config.lightningMinIntensity01 = oldMinIntensity;
            Config.lightningMinMoisture01 = oldMinMoisture;
            Config.lightningUpdraftWeight = oldUpdraft;
            Config.lightningIceWeight = oldIce;
            Config.lightningInstabilityWeight = oldInstability;
            Config.lightningIcChance = oldIc;
            Config.lightningCcChance = oldCc;
            Config.lightningCgChance = oldCg;
            Config.lightningMinFlashIntervalSeconds = oldMinInterval;
            Config.lightningMaxFlashIntervalSeconds = oldMaxInterval;
            Config.lightningGroundStrikeRadiusFraction = oldGround;
            Config.lightningCloudStrikeSpreadFactor = oldCloud;
            Config.lightningLeaderSegments = oldSegments;
            Config.lightningMaxBranches = oldBranches;
            Config.lightningBranchLengthFraction = oldBranchLength;
            Config.lightningMaxResidentStrikes = oldResident;
        }
    }
}
