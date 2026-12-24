package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.List;
import java.util.UUID;

import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.WorldServer;

import com.mojang.authlib.GameProfile;
import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.DebugWeather;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherTruth;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterClass;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterSample;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.SnowPlacementPlanner;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.SnowRules;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.ExposureBreakSpeedHandler;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.ExposureEffectApplier;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.PlayerExposureManager;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.ShelterBlockRegistry;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.SnowAccumulationService;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.WorldShelterSampler;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

/** Real-world server assertions for the M5 shelter, heat, daylight and snow adapters. */
public final class ExposureGameTests {

    private static final String FAIL = "[FWP-GAMETEST] FAIL ";
    private static final String PASS = "[FWP-GAMETEST] ok   ";

    private ExposureGameTests() {}

    public static int[] run(WorldServer world) {
        int[] totals = new int[] { 0, 0 };

        // Snapshot every live config field this suite may observe or temporarily alter.
        boolean oldEnableExposure = Config.enableExposure;
        boolean oldEnableExposureEffects = Config.enableExposureEffects;
        boolean oldEnableExposureHud = Config.enableExposureHud;
        boolean oldDetailedExposureHud = Config.detailedExposureHud;
        int oldExposureSampleIntervalTicks = Config.exposureSampleIntervalTicks;
        int oldExposureSyncIntervalTicks = Config.exposureSyncIntervalTicks;
        int oldExposureShelterScanHeight = Config.exposureShelterScanHeight;
        int oldExposureHeatRadiusBlocks = Config.exposureHeatRadiusBlocks;
        int oldExposureMaxSamplingScansPerTick = Config.exposureMaxSamplingScansPerTick;
        double oldExposureChillEffectThreshold = Config.exposureChillEffectThreshold;
        double oldExposureMovementPenaltyMax = Config.exposureMovementPenaltyMax;
        double oldExposureMiningPenaltyMax = Config.exposureMiningPenaltyMax;
        String oldExposureGlassBlockNames = Config.exposureGlassBlockNames;
        String oldExposureHeatBlockNames = Config.exposureHeatBlockNames;
        boolean oldEnableSnowAccumulation = Config.enableSnowAccumulation;
        boolean oldEnableSnowMelt = Config.enableSnowMelt;
        int oldSnowTickIntervalTicks = Config.snowTickIntervalTicks;
        int oldSnowMaxOpsPerTick = Config.snowMaxOpsPerTick;
        int oldSnowMeltMaxOpsPerTick = Config.snowMeltMaxOpsPerTick;
        int oldSnowRadiusBlocks = Config.snowRadiusBlocks;
        double oldSnowMinIntensity = Config.snowMinIntensity;
        double oldSnowMaxTemperatureCelsius = Config.snowMaxTemperatureCelsius;
        double oldSnowMeltMinTemperatureCelsius = Config.snowMeltMinTemperatureCelsius;
        int oldSnowAttemptsPerOperation = Config.snowAttemptsPerOperation;

        int testX = 0;
        int testZ = 0;
        int baseY = -1;
        try {
            ExposureConfig defaults = ExposureConfig.defaults();
            check(
                "exposure defaults expose the documented snow and shelter controls",
                defaults.isEnabled() && defaults.isSnowMeltEnabled()
                    && !defaults.isSnowAccumulationEnabled()
                    && defaults.getShelterScanHeight() == 24
                    && defaults.getHeatRadiusBlocks() == 4
                    && defaults.getSnowMaxOpsPerTick() == 2
                    && defaults.getSnowMeltMaxOpsPerTick() == 2,
                totals);

            ExposureConfig live = Config.exposureConfig();
            check(
                "Config exposureConfig reflects the live exposure and snow fields",
                live.isSnowAccumulationEnabled() == Config.enableSnowAccumulation
                    && live.isSnowMeltEnabled() == Config.enableSnowMelt
                    && live.getShelterScanHeight() == Config.exposureShelterScanHeight
                    && live.getHeatRadiusBlocks() == Config.exposureHeatRadiusBlocks
                    && live.getSnowMaxOpsPerTick() == Config.snowMaxOpsPerTick
                    && live.getSnowRadiusBlocks() == Config.snowRadiusBlocks,
                totals);

            boolean savedSnowAccumulation = Config.enableSnowAccumulation;
            try {
                Config.enableSnowAccumulation = true;
                check(
                    "Config exposureConfig rebuilds from changed snow flags",
                    Config.exposureConfig()
                        .isSnowAccumulationEnabled(),
                    totals);
            } finally {
                Config.enableSnowAccumulation = savedSnowAccumulation;
            }

            check(
                "vanilla glass variants are classified as glass",
                ShelterBlockRegistry.isGlass(Blocks.glass) && ShelterBlockRegistry.isGlass(Blocks.stained_glass)
                    && ShelterBlockRegistry.isGlass(Blocks.glass_pane)
                    && ShelterBlockRegistry.isGlass(Blocks.stained_glass_pane)
                    && !ShelterBlockRegistry.isGlass(Blocks.stone),
                totals);
            check(
                "vanilla leaves and solid roofs are classified distinctly",
                ShelterBlockRegistry.isLeaves(Blocks.leaves) && ShelterBlockRegistry.isSolidRoof(Blocks.stone)
                    && !ShelterBlockRegistry.isSolidRoof(Blocks.glass)
                    && !ShelterBlockRegistry.isSolidRoof(Blocks.leaves)
                    && !ShelterBlockRegistry.isSolidRoof(Blocks.torch),
                totals);
            check(
                "vanilla heat blocks are classified",
                ShelterBlockRegistry.isHeat(Blocks.fire) && ShelterBlockRegistry.isHeat(Blocks.lava)
                    && ShelterBlockRegistry.isHeat(Blocks.lit_furnace)
                    && !ShelterBlockRegistry.isHeat(Blocks.stone),
                totals);

            check(
                "SnowRules placement, increment and melt decisions stay pure",
                SnowRules.canPlace(true, true, true, 0) && !SnowRules.canPlace(true, true, true, 10)
                    && SnowRules.placementAction(true, false, true, true, 0, 0) == SnowRules.Action.PLACE
                    && SnowRules.placementAction(false, true, true, true, 3, 3) == SnowRules.Action.INCREMENT
                    && SnowRules.meltAction(true, 0, 2.0D, 1.0D) == SnowRules.Action.MELT
                    && SnowRules.meltAction(true, 3, 2.0D, 1.0D) == SnowRules.Action.DECREMENT,
                totals);
            List<SnowPlacementPlanner.Column> planA = SnowPlacementPlanner.candidates(8.5D, 8.5D, 12, 987654321L, 16);
            List<SnowPlacementPlanner.Column> planB = SnowPlacementPlanner.candidates(8.5D, 8.5D, 12, 987654321L, 16);
            boolean withinRadius = planA.size() == 16;
            for (SnowPlacementPlanner.Column column : planA) {
                double dx = column.x - 8.5D;
                double dz = column.z - 8.5D;
                if (dx * dx + dz * dz > 12.0D * 12.0D) withinRadius = false;
            }
            check(
                "SnowPlacementPlanner is deterministic and bounded by its radius",
                planA.equals(planB) && withinRadius,
                totals);

            if (world == null) {
                check("exposure tests have a server world", false, totals);
                return totals;
            }

            check(
                "exposure tests run on a non-remote world",
                !world.isRemote && world.provider != null && world.getWorldInfo() != null,
                totals);

            int spawnX = world.getWorldInfo()
                .getSpawnX();
            int spawnZ = world.getWorldInfo()
                .getSpawnZ();
            testX = (spawnX & ~15) + 8;
            testZ = (spawnZ & ~15) + 8;
            if (!world.blockExists(testX, 64, testZ)) {
                testX = 8;
                testZ = 8;
            }
            boolean loaded = world.blockExists(testX, 64, testZ);
            check("exposure test chunk near spawn is loaded", loaded, totals);
            if (!loaded) return totals;

            int surfaceY = world.getPrecipitationHeight(testX, testZ);
            baseY = Math.min(220, Math.max(100, surfaceY + 30));
            int clearMinY = Math.max(0, baseY - 3);
            int clearMaxY = Math.min(255, baseY + 34);
            clearRegion(world, testX, testZ, clearMinY, clearMaxY);

            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    world.setBlock(testX + dx, baseY, testZ + dz, Blocks.stone, 0, 3);
                }
            }

            int sampleY = baseY + 1;
            double sampleX = testX + 0.5D;
            double sampleZ = testZ + 0.5D;
            int roofY = baseY + 2;
            ExposureConfig sampleConfig = ExposureConfig.builder()
                .withShelterScanHeight(24)
                .withHeatRadiusBlocks(2)
                .build();

            ShelterSample openSample = WorldShelterSampler.sample(world, sampleX, sampleY, sampleZ, sampleConfig);
            check(
                "open sky samples as OPEN with full sun and no roof",
                openSample.getShelterClass() == ShelterClass.OPEN && !openSample.hasRoof()
                    && openSample.getRainBlock01() <= 0.0001D
                    && openSample.getSunTransmission01() >= 0.999D,
                totals);
            check(
                "daylight is finite and within 0..1",
                WorldShelterSampler.daylight01(world) >= 0.0D && WorldShelterSampler.daylight01(world) <= 1.0D,
                totals);

            world.setBlock(testX, roofY, testZ, Blocks.stone, 0, 3);
            ShelterSample solidSample = WorldShelterSampler.sample(world, sampleX, sampleY, sampleZ, sampleConfig);
            check(
                "solid stone roof samples as SOLID with zero sun transmission",
                solidSample.getShelterClass() == ShelterClass.SOLID && solidSample.hasRoof()
                    && solidSample.getSunTransmission01() <= 0.0001D
                    && solidSample.getRainBlock01() >= 0.999D
                    && solidSample.getRoofDistanceBlocks() > 0
                    && solidSample.getRoofBlockName()
                        .contains("stone"),
                totals);

            world.setBlock(testX, roofY, testZ, Blocks.glass, 0, 3);
            ShelterSample glassSample = WorldShelterSampler.sample(world, sampleX, sampleY, sampleZ, sampleConfig);
            check(
                "glass roof samples as GLASS with full rain blocking",
                glassSample.getShelterClass() == ShelterClass.GLASS && glassSample.hasRoof()
                    && glassSample.getRainBlock01() >= 0.999D
                    && glassSample.getSunTransmission01() > 0.0D
                    && glassSample.getSunTransmission01() < 1.0D,
                totals);

            world.setBlock(testX, roofY, testZ, Blocks.leaves, 0, 3);
            ShelterSample leavesSample = WorldShelterSampler.sample(world, sampleX, sampleY, sampleZ, sampleConfig);
            check(
                "leaf roof samples as LEAVES with partial rain and sun blocking",
                leavesSample.getShelterClass() == ShelterClass.LEAVES && leavesSample.hasRoof()
                    && leavesSample.getRainBlock01() > 0.0D
                    && leavesSample.getRainBlock01() < 1.0D
                    && leavesSample.getSunTransmission01() > 0.0D
                    && leavesSample.getSunTransmission01() < 1.0D,
                totals);
            world.setBlockToAir(testX, roofY, testZ);

            world.setBlock(testX, baseY + 3, testZ, Blocks.stone, 0, 3);
            ExposureConfig shortScan = ExposureConfig.builder()
                .withShelterScanHeight(1)
                .withHeatRadiusBlocks(2)
                .build();
            ExposureConfig twoBlockScan = ExposureConfig.builder()
                .withShelterScanHeight(2)
                .withHeatRadiusBlocks(2)
                .build();
            ShelterSample belowScan = WorldShelterSampler.sample(world, sampleX, sampleY, sampleZ, shortScan);
            ShelterSample inScan = WorldShelterSampler.sample(world, sampleX, sampleY, sampleZ, twoBlockScan);
            check(
                "roof scan obeys the configured scan height boundary",
                !belowScan.hasRoof() && inScan.hasRoof() && inScan.getShelterClass() == ShelterClass.SOLID,
                totals);
            world.setBlockToAir(testX, baseY + 3, testZ);

            world.setBlock(testX + 1, baseY + 1, testZ, Blocks.fire, 0, 3);
            ShelterSample heatSample = WorldShelterSampler.sample(world, sampleX, sampleY, sampleZ, sampleConfig);
            check("nearby fire raises sampled heat above zero", heatSample.getHeatSource01() > 0.0D, totals);
            world.setBlockToAir(testX + 1, baseY + 1, testZ);
            ShelterSample cooledSample = WorldShelterSampler.sample(world, sampleX, sampleY, sampleZ, sampleConfig);
            check("removing the heat source removes sampled heat", cooledSample.getHeatSource01() <= 0.0D, totals);

            int snowY = baseY + 1;
            world.setBlockToAir(testX, snowY, testZ);
            int placed = SnowAccumulationService.placeSnowAt(world, testX, snowY, testZ);
            check(
                "placeSnowAt places a fresh snow layer at meta 0",
                placed == 1 && world.getBlock(testX, snowY, testZ) == Blocks.snow_layer
                    && world.getBlockMetadata(testX, snowY, testZ) == 0,
                totals);
            int incremented = SnowAccumulationService.placeSnowAt(world, testX, snowY, testZ);
            check(
                "placeSnowAt increments an existing snow layer",
                incremented == 1 && world.getBlockMetadata(testX, snowY, testZ) == 1,
                totals);
            world.setBlock(testX, snowY, testZ, Blocks.snow_layer, SnowRules.MAX_META, 3);
            int capped = SnowAccumulationService.placeSnowAt(world, testX, snowY, testZ);
            check(
                "placeSnowAt refuses to increment max meta snow",
                capped == 0 && world.getBlockMetadata(testX, snowY, testZ) == SnowRules.MAX_META,
                totals);
            world.setBlock(testX, snowY, testZ, Blocks.snow_layer, 2, 3);
            world.setBlock(testX + 1, snowY, testZ, Blocks.torch, 0, 3);
            int brightLight = world.getSavedLightValue(EnumSkyBlock.Block, testX, snowY, testZ);
            int brightIncrement = SnowAccumulationService.placeSnowAt(world, testX, snowY, testZ);
            check(
                "placeSnowAt does not increment existing snow next to a torch",
                brightLight >= SnowRules.MIN_PLACE_LIGHT && brightIncrement == 0
                    && world.getBlockMetadata(testX, snowY, testZ) == 2,
                totals);
            world.setBlockToAir(testX + 1, snowY, testZ);
            world.setBlockToAir(testX, snowY, testZ);

            world.setBlock(testX - 1, snowY, testZ, Blocks.stone, 0, 3);
            int overStone = SnowAccumulationService.placeSnowAt(world, testX - 1, snowY, testZ);
            check(
                "placeSnowAt never replaces an occupied stone block",
                overStone == 0 && world.getBlock(testX - 1, snowY, testZ) == Blocks.stone,
                totals);
            world.setBlockToAir(testX - 1, snowY, testZ);

            world.setBlock(testX + 1, snowY, testZ, Blocks.torch, 0, 3);
            int overTorch = SnowAccumulationService.placeSnowAt(world, testX + 1, snowY, testZ);
            check(
                "placeSnowAt never replaces a non-air torch",
                overTorch == 0 && world.getBlock(testX + 1, snowY, testZ) == Blocks.torch,
                totals);
            world.setBlockToAir(testX + 1, snowY, testZ);

            world.setBlock(testX, baseY, testZ, Blocks.ice, 0, 3);
            world.setBlockToAir(testX, snowY, testZ);
            int overIce = SnowAccumulationService.placeSnowAt(world, testX, snowY, testZ);
            check(
                "placeSnowAt does not place snow on ice support",
                overIce == 0 && world.getBlock(testX, snowY, testZ) == Blocks.air,
                totals);
            world.setBlock(testX, baseY, testZ, Blocks.stone, 0, 3);

            world.setBlock(testX, snowY, testZ, Blocks.snow_layer, 2, 3);
            int meltDecrement = SnowAccumulationService.meltSnowAt(world, testX, snowY, testZ);
            check(
                "meltSnowAt decrements a multi-layer snow stack",
                meltDecrement == 1 && world.getBlock(testX, snowY, testZ) == Blocks.snow_layer
                    && world.getBlockMetadata(testX, snowY, testZ) == 1,
                totals);
            int meltSecond = SnowAccumulationService.meltSnowAt(world, testX, snowY, testZ);
            check(
                "meltSnowAt keeps the base layer at meta 0",
                meltSecond == 1 && world.getBlock(testX, snowY, testZ) == Blocks.snow_layer
                    && world.getBlockMetadata(testX, snowY, testZ) == 0,
                totals);
            int meltRemove = SnowAccumulationService.meltSnowAt(world, testX, snowY, testZ);
            check(
                "meltSnowAt removes the last snow layer",
                meltRemove == 1 && world.getBlock(testX, snowY, testZ) == Blocks.air,
                totals);

            world.setBlock(testX - 1, snowY, testZ, Blocks.stone, 0, 3);
            int meltStone = SnowAccumulationService.meltSnowAt(world, testX - 1, snowY, testZ);
            check(
                "meltSnowAt never modifies non-snow blocks",
                meltStone == 0 && world.getBlock(testX - 1, snowY, testZ) == Blocks.stone,
                totals);
            world.setBlockToAir(testX - 1, snowY, testZ);

            SnowAccumulationService.clearTracking();
            check(
                "snow service owns vanilla snow placement while localized weather is enabled",
                SnowAccumulationService.suppressesVanillaSnowPlacement() == Config.isLocalizedWeatherEnabled(),
                totals);
            check(
                "snow service tracking can be cleared for tests",
                SnowAccumulationService.trackedCount(world) == 0,
                totals);
            SnowAccumulationService.tickWorld(
                world,
                0L,
                ExposureConfig.builder()
                    .withSnowAccumulationEnabled(false)
                    .build());
            check(
                "disabled snow service leaves tracking empty",
                SnowAccumulationService.trackedCount(world) == 0,
                totals);

            MinecraftServer server = MinecraftServer.getServer();
            if (server != null) {
                EntityPlayerMP probe = new EntityPlayerMP(
                    server,
                    world,
                    new GameProfile(UUID.randomUUID(), "m5probe"),
                    new ItemInWorldManager(world));
                probe.setPosition(sampleX, baseY + 1.0D, sampleZ);
                boolean oldCreative = probe.capabilities.isCreativeMode;
                boolean oldDisableDamage = probe.capabilities.disableDamage;
                boolean oldDead = probe.isDead;
                try {
                    check(
                        "mining penalty helper rejects a null player",
                        !ExposureBreakSpeedHandler.canReceiveMiningPenalty(null),
                        totals);
                    check(
                        "mining penalty helper allows a normal living survival probe",
                        ExposureBreakSpeedHandler.canReceiveMiningPenalty(probe),
                        totals);
                    probe.capabilities.isCreativeMode = true;
                    check(
                        "mining penalty helper rejects a creative probe",
                        !ExposureBreakSpeedHandler.canReceiveMiningPenalty(probe),
                        totals);
                    probe.capabilities.isCreativeMode = oldCreative;
                    probe.capabilities.disableDamage = true;
                    check(
                        "mining penalty helper rejects a disableDamage probe",
                        !ExposureBreakSpeedHandler.canReceiveMiningPenalty(probe),
                        totals);
                    probe.capabilities.disableDamage = oldDisableDamage;
                    probe.isDead = true;
                    check(
                        "mining penalty helper rejects a dead probe",
                        !ExposureBreakSpeedHandler.canReceiveMiningPenalty(probe),
                        totals);
                } finally {
                    probe.capabilities.isCreativeMode = oldCreative;
                    probe.capabilities.disableDamage = oldDisableDamage;
                    probe.isDead = oldDead;
                }
                // Clear any leftover blocks above the probe from earlier runs before sampling open sky.
                clearRegion(world, testX, testZ, baseY + 2, Math.min(255, baseY + 34));
                probe.setPosition(sampleX, baseY + 1.0D, sampleZ);
                ExposureConfig managerConfig = ExposureConfig.builder()
                    .withSampleIntervalTicks(1)
                    .withSyncIntervalTicks(1)
                    .withEffectsEnabled(true)
                    .build();
                ExposureReading first = PlayerExposureManager.tickPlayerForTest(world, probe, 0L, managerConfig);
                check(
                    "server exposure manager tracks a per-player reading",
                    first != null && PlayerExposureManager.getReading(probe) != null
                        && PlayerExposureManager.getSample(probe) != null,
                    totals);
                check(
                    "tracked player appears in the dimension count",
                    PlayerExposureManager.trackedCount(world) >= 1,
                    totals);

                try {
                    DebugWeather.start(world, sampleX, sampleZ, 8.0D, 1.0F, false, false);
                    for (int i = 0; i < 20; i++) {
                        PlayerExposureManager.tickPlayerForTest(world, probe, i, managerConfig);
                    }
                    ExposureReading wet = PlayerExposureManager.getReading(probe);
                    check(
                        "live localized rain raises per-player wetness",
                        wet != null && wet.getState()
                            .getWetness01() > 0.01D && wet.getPrecipitationIntensity01() > 0.0D,
                        totals);
                    world.setBlock(testX, baseY + 2, testZ, Blocks.stone, 0, 3);
                    for (int i = 20; i < 60; i++) {
                        PlayerExposureManager.tickPlayerForTest(world, probe, i, managerConfig);
                    }
                    ExposureReading sheltered = PlayerExposureManager.getReading(probe);
                    check(
                        "solid roof reverses wetness under live rain",
                        wet != null && sheltered != null
                            && sheltered.getState()
                                .getWetness01()
                                < wet.getState()
                                    .getWetness01()
                            && sheltered.getShelterClass() == ShelterClass.SOLID,
                        totals);
                    world.setBlockToAir(testX, baseY + 2, testZ);
                } finally {
                    DebugWeather.stop(world);
                }

                PlayerExposureManager.clearPlayer(probe, false);
                check(
                    "clearing a player removes exposure state and modifiers",
                    PlayerExposureManager.getReading(probe) == null
                        && !ExposureEffectApplier.hasMovementModifier(probe),
                    totals);
                IAttributeInstance speed = probe
                    .getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.movementSpeed);
                check(
                    "cleared player attribute has no exposure modifier",
                    speed != null && speed.getModifier(ExposureEffectApplier.MOVEMENT_MODIFIER_ID) == null,
                    totals);

                // Make sure no prior debug/roof block remains above the probe before the runtime-storm check.
                world.setBlockToAir(testX, baseY + 2, testZ);
                clearRegion(world, testX, testZ, baseY + 2, Math.min(255, baseY + 34));
                probe.setPosition(sampleX, baseY + 1.0D, sampleZ);
                boolean oldSimulationRuntime = Config.enableSimulationRuntime;
                Config.enableSimulationRuntime = true;
                try {
                    ServerWeatherRuntime runtime = WeatherRuntimeManager.ensureRuntime(world);
                    if (runtime != null) {
                        runtime.clearWeather();
                        runtime.spawnTestStorm(StormMode.SINGLE_CELL, sampleX, sampleZ);
                        long deadline = System.currentTimeMillis() + 2000L;
                        while (System.currentTimeMillis() < deadline) {
                            if (WeatherTruth.isActive(world)
                                && WeatherTruth.getIntensityAt(world, sampleX, sampleZ) > 0.05F) break;
                            try {
                                Thread.sleep(25L);
                            } catch (InterruptedException e) {
                                Thread.currentThread()
                                    .interrupt();
                                break;
                            }
                        }
                        float stormIntensity = WeatherTruth.getIntensityAt(world, sampleX, sampleZ);
                        check(
                            "runtime SINGLE_CELL is visible through server WeatherTruth at its center",
                            WeatherTruth.isActive(world) && stormIntensity > 0.05F,
                            totals);
                        ExposureConfig liveConfig = Config.exposureConfig();
                        for (int i = 0; i < 60; i++) {
                            PlayerExposureManager.tickPlayerForTest(world, probe, i, liveConfig);
                        }
                        ExposureReading liveWet = PlayerExposureManager.getReading(probe);
                        check(
                            "runtime storm rain at cell center raises exposed wetness",
                            liveWet != null && liveWet.getState()
                                .getWetness01() > 0.01D
                                && liveWet.getPrecipitationIntensity01() >= WeatherTruth.PRECIPITATION_THRESHOLD,
                            totals);
                        check(
                            "runtime storm center sample is open sky",
                            PlayerExposureManager.getSample(probe) != null && PlayerExposureManager.getSample(probe)
                                .getShelterClass() == ShelterClass.OPEN,
                            totals);
                        WeatherRuntimeManager.stopAll();
                        PlayerExposureManager.clearPlayer(probe, false);
                    }
                } finally {
                    Config.enableSimulationRuntime = oldSimulationRuntime;
                }
            }
        } finally {
            if (world != null && baseY >= 0) {
                clearRegion(world, testX, testZ, Math.max(0, baseY - 3), Math.min(255, baseY + 34));
            }
            SnowAccumulationService.clearTracking();

            Config.enableExposure = oldEnableExposure;
            Config.enableExposureEffects = oldEnableExposureEffects;
            Config.enableExposureHud = oldEnableExposureHud;
            Config.detailedExposureHud = oldDetailedExposureHud;
            Config.exposureSampleIntervalTicks = oldExposureSampleIntervalTicks;
            Config.exposureSyncIntervalTicks = oldExposureSyncIntervalTicks;
            Config.exposureShelterScanHeight = oldExposureShelterScanHeight;
            Config.exposureHeatRadiusBlocks = oldExposureHeatRadiusBlocks;
            Config.exposureMaxSamplingScansPerTick = oldExposureMaxSamplingScansPerTick;
            Config.exposureChillEffectThreshold = oldExposureChillEffectThreshold;
            Config.exposureMovementPenaltyMax = oldExposureMovementPenaltyMax;
            Config.exposureMiningPenaltyMax = oldExposureMiningPenaltyMax;
            Config.exposureGlassBlockNames = oldExposureGlassBlockNames;
            Config.exposureHeatBlockNames = oldExposureHeatBlockNames;
            Config.enableSnowAccumulation = oldEnableSnowAccumulation;
            Config.enableSnowMelt = oldEnableSnowMelt;
            Config.snowTickIntervalTicks = oldSnowTickIntervalTicks;
            Config.snowMaxOpsPerTick = oldSnowMaxOpsPerTick;
            Config.snowMeltMaxOpsPerTick = oldSnowMeltMaxOpsPerTick;
            Config.snowRadiusBlocks = oldSnowRadiusBlocks;
            Config.snowMinIntensity = oldSnowMinIntensity;
            Config.snowMaxTemperatureCelsius = oldSnowMaxTemperatureCelsius;
            Config.snowMeltMinTemperatureCelsius = oldSnowMeltMinTemperatureCelsius;
            Config.snowAttemptsPerOperation = oldSnowAttemptsPerOperation;
            ShelterBlockRegistry.refresh(Config.exposureConfig());
        }
        return totals;
    }

    private static void clearRegion(WorldServer world, int centerX, int centerZ, int minY, int maxY) {
        for (int x = centerX - 2; x <= centerX + 3; x++) {
            for (int z = centerZ - 2; z <= centerZ + 2; z++) {
                for (int y = minY; y <= maxY; y++) {
                    world.setBlock(x, y, z, Blocks.air, 0, 3);
                }
            }
        }
    }

    private static void check(String description, boolean condition, int[] totals) {
        totals[1]++;
        if (condition) {
            System.out.println(PASS + description);
        } else {
            totals[0]++;
            System.out.println(FAIL + description);
        }
    }
}
