package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.management.ItemInWorldManager;
import net.minecraft.util.StatCollector;
import net.minecraft.world.WorldServer;

import com.mojang.authlib.GameProfile;
import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.api.WeatherAPI;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherTruth;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.SirenWarningService;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReport;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReportFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReportFormatter;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.ExposureEffectApplier;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherSavedData;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormKinematics;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;

import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;

/** Exercises the prototype WorldServer adapter without enabling the global runtime config. */
public final class ServerRuntimeGameTests {

    private static final String FAIL = "[FWP-GAMETEST] FAIL ";
    private static final String PASS = "[FWP-GAMETEST] ok   ";

    private ServerRuntimeGameTests() {}

    public static int[] run(WorldServer world) {
        int[] totals = new int[] { 0, 0 };
        check(
            "barometer item is registered",
            Item.getItemFromBlock(Block.getBlockFromName("fuzziweatherplus:barometer")) == null
                && net.minecraft.item.Item.itemRegistry.getObject("fuzziweatherplus:barometer") != null,
            totals);
        check("siren block is registered", Block.getBlockFromName("fuzziweatherplus:siren") != null, totals);
        check(
            "barometer has a localized name",
            !"item.fuzziweatherplus.barometer.name"
                .equals(StatCollector.translateToLocal("item.fuzziweatherplus.barometer.name")),
            totals);
        check(
            "siren has a localized name",
            !"tile.fuzziweatherplus.siren.name"
                .equals(StatCollector.translateToLocal("tile.fuzziweatherplus.siren.name")),
            totals);
        ServerWeatherRuntime runtime = new ServerWeatherRuntime(world);
        check(
            "server runtime seeds derived fronts from its synoptic air masses",
            runtime.atmosphere()
                .derivedFronts()
                .fronts()
                .size() > 0,
            totals);
        check(
            "server runtime seeds pressure systems for the visible atmosphere",
            runtime.atmosphere()
                .pressureSystems()
                .systems()
                .size() >= 2,
            totals);
        double beforeOutflow = runtime.climateAt(0.0D, 0.0D).temperatureCelsius;
        runtime.spawnTestStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        check(
            "server runtime shares storm outflow with its climate provider",
            runtime.climateAt(0.0D, 0.0D).temperatureCelsius < beforeOutflow - 1.0D,
            totals);
        runtime.tick(Arrays.asList(new WeatherObserver(0.0D, 0.0D)));

        check(
            "server runtime projects local rain to the global flag",
            world.getWorldInfo()
                .isRaining(),
            totals);
        check("server runtime sets a positive global rain strength", world.rainingStrength > 0.0F, totals);
        check("server runtime exposes a local field sample", runtime.intensityAt(0.0D, 0.0D) > 0.0F, totals);
        check(
            "server runtime status reports the climate mode and synoptic field counts",
            runtime.status()
                .contains("climate=SIMULATION")
                && runtime.status()
                    .contains("fronts=")
                && runtime.status()
                    .contains("pools="),
            totals);

        long tickStart = System.nanoTime();
        for (int i = 0; i < 100; i++) {
            runtime.tick(Arrays.asList(new WeatherObserver(0.0D, 0.0D)));
        }
        long tickMillis = (System.nanoTime() - tickStart) / 1_000_000L;
        System.out.println("[FWP-PERF] runtimeTicks=100 elapsed=" + tickMillis + "ms");
        check("100 server-runtime ticks stay under a loose headless budget", tickMillis < 2000L, totals);

        WeatherSavedData written = new WeatherSavedData("runtime-test");
        written.setSnapshot(
            runtime.simulation()
                .snapshot());
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);
        WeatherSavedData read = new WeatherSavedData("runtime-test");
        read.readFromNBT(tag);
        ServerWeatherRuntime restored = new ServerWeatherRuntime(world, read);
        check(
            "runtime restores its snapshot after NBT round-trip",
            restored.simulation()
                .timeSeconds()
                == runtime.simulation()
                    .timeSeconds(),
            totals);
        check("restored runtime still has a local field", restored.intensityAt(0.0D, 0.0D) > 0.0F, totals);

        boolean oldHazardsEnabled = Config.hazardsEnabled;
        boolean oldWarningsEnabled = Config.warningsEnabled;
        boolean oldVerificationEnabled = Config.verificationEnabled;
        ServerWeatherRuntime legacyMonitors = null;
        try {
            Config.hazardsEnabled = false;
            Config.warningsEnabled = false;
            Config.verificationEnabled = false;
            legacyMonitors = new ServerWeatherRuntime(world);
            legacyMonitors.spawnTestStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
            legacyMonitors.tick(Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
            check(
                "explicitly disabled M6.3 monitors preserve legacy runtime state",
                legacyMonitors.hazards()
                    .isEmpty()
                    && legacyMonitors.warnings()
                        .isEmpty()
                    && legacyMonitors.verificationSummary().forecastRecords == 0,
                totals);
        } finally {
            if (legacyMonitors != null) legacyMonitors.shutdown();
            Config.hazardsEnabled = oldHazardsEnabled;
            Config.warningsEnabled = oldWarningsEnabled;
            Config.verificationEnabled = oldVerificationEnabled;
        }
        double oldDownburstDowndraft = Config.hazardDownburstMinDowndraft01;
        double oldDownburstWind = Config.hazardDownburstMinWindMps;
        double oldHailMin = Config.hazardHailMinIntensity01;
        double oldFloodMin = Config.hazardFloodMinRainRate01;
        double oldWarningMinIntensity = Config.warningMinIntensity01;
        double oldWarningMinConfidence = Config.warningMinConfidence01;
        boolean oldEnableSiren = Config.enableSirenBlock;
        try {
            Config.hazardsEnabled = true;
            Config.warningsEnabled = true;
            Config.verificationEnabled = true;
            Config.hazardDownburstMinDowndraft01 = 0.0D;
            Config.hazardDownburstMinWindMps = 0.0D;
            Config.hazardHailMinIntensity01 = 0.0D;
            Config.hazardFloodMinRainRate01 = 0.0D;
            Config.warningMinIntensity01 = 0.0D;
            Config.warningMinConfidence01 = 0.0D;
            Config.enableSirenBlock = true;
            WeatherSavedData fullSaved = new WeatherSavedData("m63-runtime-test");
            ServerWeatherRuntime monitored = new ServerWeatherRuntime(world, fullSaved);
            monitored.spawnTestStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
            monitored.tick(Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
            check(
                "server runtime wires active observed hazards and warnings",
                !monitored.activeHazards()
                    .isEmpty()
                    && !monitored.activeWarnings()
                        .isEmpty(),
                totals);
            check(
                "server runtime status reports hazard warning and verification counts",
                monitored.status()
                    .contains("hazards=")
                    && monitored.status()
                        .contains("warnings=")
                    && monitored.status()
                        .contains("verification=on"),
                totals);
            check(
                "server runtime records verification forecasts from current storms",
                monitored.verificationSummary().forecastRecords > 0,
                totals);
            SirenWarningService.trigger(world, 0, 64, 0);
            check("siren trigger accepts observed-warning mode without throwing", true, totals);
            monitored.save();
            NBTTagCompound fullTag = new NBTTagCompound();
            fullSaved.writeToNBT(fullTag);
            WeatherSavedData fullRead = new WeatherSavedData("m63-runtime-test");
            fullRead.readFromNBT(fullTag);
            WeatherSavedData disabledRead = new WeatherSavedData("m63-disabled-restore-test");
            disabledRead.readFromNBT(fullTag);
            Config.hazardsEnabled = false;
            Config.warningsEnabled = false;
            Config.verificationEnabled = false;
            ServerWeatherRuntime disabledRestore = null;
            try {
                disabledRestore = new ServerWeatherRuntime(world, disabledRead);
                check(
                    "explicitly disabled monitors do not restore saved monitor snapshots",
                    disabledRestore.hazards()
                        .isEmpty()
                        && disabledRestore.warnings()
                            .isEmpty()
                        && disabledRestore.verificationSummary().forecastRecords == 0,
                    totals);
            } finally {
                if (disabledRestore != null) disabledRestore.shutdown();
                Config.hazardsEnabled = true;
                Config.warningsEnabled = true;
                Config.verificationEnabled = true;
            }
            ServerWeatherRuntime restoredFull = new ServerWeatherRuntime(world, fullRead);
            check(
                "full runtime save round-trip restores atmosphere synoptic state and simulation time",
                restoredFull.simulation()
                    .timeSeconds()
                    == monitored.simulation()
                        .timeSeconds()
                    && restoredFull.atmosphere()
                        .airMasses()
                        .masses()
                        .size()
                        == monitored.atmosphere()
                            .airMasses()
                            .masses()
                            .size()
                    && restoredFull.atmosphere()
                        .pressureSystems()
                        .systems()
                        .size()
                        == monitored.atmosphere()
                            .pressureSystems()
                            .systems()
                            .size(),
                totals);
            check(
                "full runtime save round-trip restores hazard warning and verification snapshots",
                restoredFull.hazards()
                    .size()
                    == monitored.hazards()
                        .size()
                    && restoredFull.warnings()
                        .size()
                        == monitored.warnings()
                            .size()
                    && restoredFull.verificationSummary().forecastRecords
                        == monitored.verificationSummary().forecastRecords,
                totals);
            WeatherSavedData pausedSaved = new WeatherSavedData("m63-paused-test");
            ServerWeatherRuntime pausedRuntime = new ServerWeatherRuntime(world, pausedSaved);
            pausedRuntime.spawnTestStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
            pausedRuntime.tick(Collections.<WeatherObserver>emptyList());
            check(
                "absent observers create no hazards warnings or forecasts",
                pausedRuntime.activeHazards()
                    .isEmpty()
                    && pausedRuntime.activeWarnings()
                        .isEmpty()
                    && pausedRuntime.verificationSummary().forecastRecords == 0,
                totals);
            pausedRuntime.shutdown();
            restoredFull.shutdown();
            monitored.shutdown();
        } finally {
            Config.hazardsEnabled = oldHazardsEnabled;
            Config.warningsEnabled = oldWarningsEnabled;
            Config.verificationEnabled = oldVerificationEnabled;
            Config.hazardDownburstMinDowndraft01 = oldDownburstDowndraft;
            Config.hazardDownburstMinWindMps = oldDownburstWind;
            Config.hazardHailMinIntensity01 = oldHailMin;
            Config.hazardFloodMinRainRate01 = oldFloodMin;
            Config.warningMinIntensity01 = oldWarningMinIntensity;
            Config.warningMinConfidence01 = oldWarningMinConfidence;
            Config.enableSirenBlock = oldEnableSiren;
        }

        double oldLightningBuild = Config.lightningChargeBuildRate;
        double oldLightningOnset = Config.lightningOnsetCharge01;
        double oldLightningShutdown = Config.lightningShutdownCharge01;
        double oldLightningMinInterval = Config.lightningMinFlashIntervalSeconds;
        double oldLightningMaxInterval = Config.lightningMaxFlashIntervalSeconds;
        double oldLightningCg = Config.lightningCgChance;
        double oldLightningIc = Config.lightningIcChance;
        double oldLightningCc = Config.lightningCcChance;
        double oldLightningGroundFraction = Config.lightningGroundStrikeRadiusFraction;
        double oldLightningEntityChance = Config.lightningEntityTargetChance;
        boolean oldLightningHighGround = Config.lightningPreferHighGround;
        String oldLightningTokens = Config.lightningConductorBlockTokens;
        boolean oldLightningGameplay = Config.lightningGameplayEffects;
        boolean oldFireTick = world.getGameRules()
            .getGameRuleBooleanValue("doFireTick");
        try {
            Config.lightningChargeBuildRate = 2.0D;
            Config.lightningOnsetCharge01 = 0.05D;
            Config.lightningShutdownCharge01 = 0.02D;
            Config.lightningMinFlashIntervalSeconds = 0.25D;
            Config.lightningMaxFlashIntervalSeconds = 0.50D;
            Config.lightningCgChance = 1.0D;
            Config.lightningIcChance = 0.0D;
            Config.lightningCcChance = 0.0D;
            Config.lightningGroundStrikeRadiusFraction = 0.05D;
            Config.lightningEntityTargetChance = 0.0D;
            Config.lightningPreferHighGround = false;
            Config.lightningConductorBlockTokens = "";
            // Keep vanilla gameplay off while the worker thread fast-forwards to a CG strike;
            // EntityLightningBolt registration must run on the server thread.
            Config.lightningGameplayEffects = false;
            world.getGameRules()
                .setOrCreateGameRule("doFireTick", "false");
            WeatherSavedData lightningSaved = new WeatherSavedData("m63a-lightning-test");
            ServerWeatherRuntime lightningRuntime = new ServerWeatherRuntime(world, lightningSaved);
            double stormX = 64.0D;
            double stormZ = 64.0D;
            Storm lightningStorm = lightningRuntime.spawnTestStorm(StormMode.SUPERCELL, stormX, stormZ);
            // Charge buildup depends on grid moisture/instability at the test seed; stop on the first
            // electrified tick, before the flash timer can produce any strike.
            for (int i = 0; i < 40 && (lightningStorm == null || !lightningStorm.isElectrified()); i++) {
                lightningRuntime.tick(Collections.singletonList(new WeatherObserver(stormX, stormZ)));
            }
            check(
                "M6.3a mature storm electrifies and broadcasts thunder across its radius before any strike",
                lightningStorm != null && lightningStorm.isElectrified()
                    && lightningRuntime.simulation()
                        .lightningCount() == 0L
                    && lightningRuntime.thunderStrengthAt(stormX, stormZ) >= 1.0F
                    && lightningRuntime.thunderStrengthAt(stormX + lightningStorm.radiusMeters() * 0.9D, stormZ)
                        >= 1.0F,
                totals);
            for (int i = 0; i < 20 && lightningRuntime.simulation()
                .cloudToGroundCount() == 0L; i++) {
                lightningRuntime.tick(Collections.singletonList(new WeatherObserver(stormX, stormZ)));
            }
            check(
                "M6.3a electrified storm produces cloud-to-ground lightning strikes",
                lightningRuntime.simulation()
                    .cloudToGroundCount() > 0L
                    && lightningRuntime.simulation()
                        .lightningCount() > 0L,
                totals);
            final int[] vanillaBolts = new int[1];
            final CountDownLatch gameplayDone = new CountDownLatch(1);
            GameTestMod.runOnServerThread(new Runnable() {

                @Override
                public void run() {
                    try {
                        Config.lightningGameplayEffects = true;
                        lightningRuntime.tick(Collections.singletonList(new WeatherObserver(stormX, stormZ)));
                        for (Entity entity : new ArrayList<Entity>(world.weatherEffects)) {
                            if (entity instanceof EntityLightningBolt) {
                                vanillaBolts[0]++;
                                entity.setDead();
                            }
                        }
                    } finally {
                        Config.lightningGameplayEffects = false;
                        gameplayDone.countDown();
                    }
                }
            });
            try {
                gameplayDone.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread()
                    .interrupt();
            }
            check(
                "M6.3a gameplay effects spawn vanilla lightning bolt entities",
                gameplayDone.getCount() == 0L && vanillaBolts[0] > 0,
                totals);
            check(
                "M6.3a server status reports lightning counters",
                lightningRuntime.status()
                    .contains("lightning=")
                    && lightningRuntime.status()
                        .contains("IC=")
                    && lightningRuntime.status()
                        .contains("CC=")
                    && lightningRuntime.status()
                        .contains("CG="),
                totals);
            check(
                "M6.3b server status reports synoptic, conservation and resolved-convection diagnostics",
                lightningRuntime.status()
                    .contains("synoptic=")
                    && lightningRuntime.status()
                        .contains("conservation=")
                    && lightningRuntime.status()
                        .contains("resolved="),
                totals);
            check(
                "M6.3c server status reports fidelity/climatology and storm subtype/anvil/outflow diagnostics",
                lightningRuntime.status()
                    .contains("fidelity=")
                    && lightningRuntime.status()
                        .contains("climatology=")
                    && lightningRuntime.status()
                        .contains("subtype=")
                    && lightningRuntime.status()
                        .contains("anvil=")
                    && lightningRuntime.status()
                        .contains("outflow=")
                    && lightningRuntime.status()
                        .contains("coldPool=")
                    && lightningRuntime.status()
                        .contains("precipEff="),
                totals);
            lightningRuntime.shutdown();
            boolean oldFidelity = Config.stormFidelityEnabled;
            boolean oldClimatology = Config.stormClimatologyEnabled;
            boolean oldMicroFidelity = Config.microphysicsFidelityEnabled;
            ServerWeatherRuntime fidelityRuntime = null;
            try {
                Config.stormFidelityEnabled = true;
                Config.stormClimatologyEnabled = true;
                Config.microphysicsFidelityEnabled = true;
                fidelityRuntime = new ServerWeatherRuntime(world);
                Storm fidelityStorm = fidelityRuntime.spawnTestStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
                fidelityRuntime.tick(Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
                fidelityRuntime.tick(Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
                check(
                    "M6.3c opt-in fidelity/climatology runtime exposes subtype and bounded morphology diagnostics",
                    fidelityStorm != null && fidelityStorm.supercellSubtype()
                        .isSupercellSubtype()
                        && fidelityStorm.anvil01() >= 0.0D
                        && fidelityStorm.anvil01() <= 1.0D
                        && fidelityStorm.outflow01() >= 0.0D
                        && fidelityStorm.outflow01() <= 1.0D
                        && fidelityStorm.coldPoolCoupling01() >= 0.0D
                        && fidelityStorm.coldPoolCoupling01() <= 1.0D
                        && fidelityStorm.precipitationEfficiency01() >= 0.0D
                        && fidelityStorm.precipitationEfficiency01() <= 1.0D
                        && Double.isFinite(fidelityStorm.hailSizeMm())
                        && fidelityRuntime.status()
                            .contains("fidelity=on")
                        && fidelityRuntime.status()
                            .contains("climatology=on"),
                    totals);
            } finally {
                if (fidelityRuntime != null) fidelityRuntime.shutdown();
                Config.stormFidelityEnabled = oldFidelity;
                Config.stormClimatologyEnabled = oldClimatology;
                Config.microphysicsFidelityEnabled = oldMicroFidelity;
            }
            boolean oldGridM63d = Config.gridEnabled;
            boolean oldSurface = Config.surfaceEnabled;
            boolean oldMicro = Config.microphysicsEnabled;
            boolean oldRegimes = Config.climateRegimeEnabled;
            boolean oldOcean = Config.oceanMemoryEnabled;
            boolean oldHydrology = Config.hydrologyEnabled;
            ServerWeatherRuntime m63dRuntime = null;
            try {
                Config.gridEnabled = true;
                Config.surfaceEnabled = true;
                Config.microphysicsEnabled = true;
                Config.climateRegimeEnabled = true;
                Config.oceanMemoryEnabled = true;
                Config.hydrologyEnabled = true;
                m63dRuntime = new ServerWeatherRuntime(world);
                m63dRuntime.spawnTestStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
                m63dRuntime.tick(Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
                m63dRuntime.tick(Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
                String status = m63dRuntime.status();
                check(
                    "M6.3d opt-in seasons/regimes/ocean/hydrology runtime exposes bounded status diagnostics",
                    status.contains("seasons=") && status.contains("regimes=on")
                        && status.contains(" enso=")
                        && status.contains("ocean=on")
                        && status.contains(" sst=")
                        && status.contains("hydrology=on")
                        && status.contains(" runoff=")
                        && status.contains(" spellWet=")
                        && m63dRuntime.atmosphere()
                            .climateRegimeModel()
                            .initialized()
                        && m63dRuntime.atmosphere()
                            .climateRegimeEnvelope().ensoIndex >= -1.0D
                        && m63dRuntime.atmosphere()
                            .climateRegimeEnvelope().stormFrequencyMultiplier >= 0.25D
                        && m63dRuntime.atmosphere()
                            .seasonState().seasonIndex >= 0
                        && m63dRuntime.atmosphere()
                            .grid() != null
                        && m63dRuntime.atmosphere()
                            .grid()
                            .diagnostics().oceanMemoryEnabled
                        && m63dRuntime.atmosphere()
                            .grid()
                            .diagnostics().hydrologyEnabled,
                    totals);
            } finally {
                if (m63dRuntime != null) m63dRuntime.shutdown();
                Config.gridEnabled = oldGridM63d;
                Config.surfaceEnabled = oldSurface;
                Config.microphysicsEnabled = oldMicro;
                Config.climateRegimeEnabled = oldRegimes;
                Config.oceanMemoryEnabled = oldOcean;
                Config.hydrologyEnabled = oldHydrology;
            }
            boolean oldEnsemble = Config.ensembleForecastEnabled;
            boolean oldAssimilation = Config.assimilationEnabled;
            boolean oldSelfCal = Config.selfCalibrationEnabled;
            boolean oldPredictive = Config.predictiveWarningsEnabled;
            boolean oldVerification = Config.verificationEnabled;
            ServerWeatherRuntime m63eRuntime = null;
            try {
                Config.ensembleForecastEnabled = true;
                Config.assimilationEnabled = true;
                Config.selfCalibrationEnabled = true;
                Config.predictiveWarningsEnabled = true;
                Config.verificationEnabled = true;
                m63eRuntime = new ServerWeatherRuntime(world);
                m63eRuntime.spawnTestStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
                m63eRuntime.tick(Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
                m63eRuntime.tick(Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
                String m63eStatus = m63eRuntime.status();
                check(
                    "M6.3e opt-in ensemble/assimilation/calibration/predictive runtime exposes bounded status diagnostics",
                    m63eStatus.contains("ensemble=on") && m63eStatus.contains("assimilation=on")
                        && m63eStatus.contains(" updates=")
                        && m63eStatus.contains("calibration=on")
                        && m63eStatus.contains(" brier=")
                        && m63eStatus.contains("predictive=on")
                        && m63eStatus.contains(" issued=")
                        && m63eRuntime.monitorRuntime()
                            .m63eRuntime()
                            .ensembleModel()
                            .generationCount() > 0L
                        && m63eRuntime.monitorRuntime()
                            .m63eRuntime()
                            .assimilationCycle()
                            .updateCount() > 0L
                        && m63eRuntime.monitorRuntime()
                            .m63eRuntime()
                            .climatology()
                            .summary().sampleCount > 0
                        && m63eRuntime.monitorRuntime()
                            .m63eRuntime()
                            .verifier()
                            .summary().recordCount > 0,
                    totals);
            } finally {
                if (m63eRuntime != null) m63eRuntime.shutdown();
                Config.ensembleForecastEnabled = oldEnsemble;
                Config.assimilationEnabled = oldAssimilation;
                Config.selfCalibrationEnabled = oldSelfCal;
                Config.predictiveWarningsEnabled = oldPredictive;
                Config.verificationEnabled = oldVerification;
            }
            boolean oldGridM63f = Config.gridEnabled;
            boolean oldSyncM63f = Config.gridSyncEnabled;
            boolean oldDomainsM63f = Config.climateDomainsEnabled;
            ServerWeatherRuntime m63fRuntime = null;
            try {
                Config.gridEnabled = true;
                Config.gridSyncEnabled = true;
                Config.climateDomainsEnabled = true;
                m63fRuntime = new ServerWeatherRuntime(world);
                m63fRuntime.spawnTestStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
                m63fRuntime.tick(Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
                m63fRuntime.tick(Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
                String status = m63fRuntime.status();
                check(
                    "M6.3f opt-in grid sync/chunk-aware domains expose bounded status diagnostics",
                    status.contains("gridSync=on") && status.contains("domains=on")
                        && status.contains("seq=")
                        && status.contains("sent=")
                        && status.split("\n").length >= 7
                        && m63fRuntime.climateDomainAdapter() != null
                        && m63fRuntime.climateDomainAdapter()
                            .manager()
                            .domainCount() >= 1
                        && m63fRuntime.climateDomainAdapter()
                            .budgetRemaining() <= Config.climateDomainMaxChunkSamplesPerStep,
                    totals);
            } finally {
                if (m63fRuntime != null) m63fRuntime.shutdown();
                Config.gridEnabled = oldGridM63f;
                Config.gridSyncEnabled = oldSyncM63f;
                Config.climateDomainsEnabled = oldDomainsM63f;
            }
        } finally {
            Config.lightningChargeBuildRate = oldLightningBuild;
            Config.lightningOnsetCharge01 = oldLightningOnset;
            Config.lightningShutdownCharge01 = oldLightningShutdown;
            Config.lightningMinFlashIntervalSeconds = oldLightningMinInterval;
            Config.lightningMaxFlashIntervalSeconds = oldLightningMaxInterval;
            Config.lightningCgChance = oldLightningCg;
            Config.lightningIcChance = oldLightningIc;
            Config.lightningCcChance = oldLightningCc;
            Config.lightningGroundStrikeRadiusFraction = oldLightningGroundFraction;
            Config.lightningEntityTargetChance = oldLightningEntityChance;
            Config.lightningPreferHighGround = oldLightningHighGround;
            Config.lightningConductorBlockTokens = oldLightningTokens;
            Config.lightningGameplayEffects = oldLightningGameplay;
            world.getGameRules()
                .setOrCreateGameRule("doFireTick", Boolean.toString(oldFireTick));
        }

        String oldClimateMode = Config.climateMode;
        Config.climateMode = Config.CLIMATE_MODE_SIMPLE;
        try {
            ServerWeatherRuntime simple = new ServerWeatherRuntime(world);
            double simpleBefore = simple.climateAt(0.0D, 0.0D).temperatureCelsius;
            simple.simulation()
                .spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
            check(
                "SIMPLE climate mode ignores storm outflow",
                Math.abs(simple.climateAt(0.0D, 0.0D).temperatureCelsius - simpleBefore) < 1.0E-9D,
                totals);
            check(
                "SIMPLE climate mode is visible in status",
                simple.status()
                    .contains("climate=SIMPLE"),
                totals);
            simple.shutdown();
        } finally {
            Config.climateMode = oldClimateMode;
        }

        runtime.shutdown();
        restored.shutdown();

        check(
            "server runtime shutdown clears the global flag",
            !world.getWorldInfo()
                .isRaining(),
            totals);
        check("server runtime shutdown clears global strength", world.rainingStrength <= 0.0F, totals);

        boolean oldRuntime = Config.enableSimulationRuntime;
        Config.enableSimulationRuntime = true;
        try {
            MinecraftServer server = MinecraftServer.getServer();
            if (server != null) {
                server.getCommandManager()
                    .executeCommand(server, "fw weather spawn");
                ServerWeatherRuntime managed = WeatherRuntimeManager.runtime(world);
                check(
                    "fw weather spawn creates a managed runtime storm",
                    managed != null && managed.hasActiveWeather(),
                    totals);
                if (managed != null && !managed.simulation()
                    .field()
                    .storms()
                    .isEmpty()) {
                    com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm storm = managed.simulation()
                        .field()
                        .storms()
                        .get(0);
                    WeatherForecast forecast = managed.forecastAt(storm.x() - 400.0D, storm.z());
                    check(
                        "runtime forecast returns a finite awareness result",
                        forecast.basis != ForecastBasis.UNKNOWN && forecast.mode == storm.mode()
                            && Double.isFinite(forecast.rangeBlocks)
                            && Double.isFinite(forecast.etaSeconds),
                        totals);
                }
                WeatherRuntimeManager.INSTANCE
                    .onWorldTick(new TickEvent.WorldTickEvent(Side.SERVER, TickEvent.Phase.END, world));
                check(
                    "runtime weather truth stays active in its storm dimension",
                    WeatherTruth.isActive(world) && WeatherTruth.getIntensityAt(world, 0.0D, 0.0D) > 0.0F,
                    totals);
                WorldServer nether = server.worldServerForDimension(-1);
                if (nether != null && nether != world) {
                    WeatherRuntimeManager.INSTANCE
                        .onWorldTick(new TickEvent.WorldTickEvent(Side.SERVER, TickEvent.Phase.END, nether));
                    check(
                        "another dimension ticking does not clear runtime weather truth",
                        WeatherTruth.isActive(world),
                        totals);
                }
                server.getCommandManager()
                    .executeCommand(server, "fw forecast");
                server.getCommandManager()
                    .executeCommand(server, "fw track");
                server.getCommandManager()
                    .executeCommand(server, "fw diagnostics");
                server.getCommandManager()
                    .executeCommand(server, "fw environment");
                server.getCommandManager()
                    .executeCommand(server, "fw events 2");
                server.getCommandManager()
                    .executeCommand(server, "fw dump csv");
                server.getCommandManager()
                    .executeCommand(server, "fw snapshot save m41");
                server.getCommandManager()
                    .executeCommand(server, "fw snapshot diff m41");
                server.getCommandManager()
                    .executeCommand(server, "fw snapshot load m41");
                check("fw awareness commands execute", true, totals);
                server.getCommandManager()
                    .executeCommand(server, "fw weather spawn SUPERCELL");
                com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm supercell = null;
                if (managed != null) {
                    for (com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm candidate : managed.simulation()
                        .field()
                        .storms()) {
                        if (candidate.mode() == StormMode.SUPERCELL) {
                            supercell = candidate;
                            break;
                        }
                    }
                }
                check("fw weather spawn SUPERCELL creates a managed runtime supercell", supercell != null, totals);
                boolean supercellRotationOk = false;
                boolean supercellKinematicsOk = false;
                if (supercell != null && supercell.rotation() != null
                    && supercell.moverHand() != null
                    && supercell.kinematics() != null) {
                    StormRotation rotation = supercell.rotation();
                    StormKinematics kinematics = supercell.kinematics();
                    supercellRotationOk = rotation.stage() != null && Double.isFinite(rotation.updraftRotation01())
                        && rotation.updraftRotation01() >= 0.0D
                        && rotation.updraftRotation01() <= 1.0D
                        && Double.isFinite(rotation.mesocycloneRadiusMeters())
                        && rotation.mesocycloneRadiusMeters() >= StormRotation.MIN_MESOCYCLONE_RADIUS_METERS
                        && rotation.mesocycloneRadiusMeters() <= StormRotation.MAX_MESOCYCLONE_RADIUS_METERS
                        && Double.isFinite(rotation.tiltX())
                        && Math.abs(rotation.tiltX()) <= StormRotation.MAX_TILT_METERS
                        && Double.isFinite(rotation.tiltZ())
                        && Math.abs(rotation.tiltZ()) <= StormRotation.MAX_TILT_METERS
                        && Double.isFinite(rotation.occlusion01())
                        && rotation.occlusion01() >= 0.0D
                        && rotation.occlusion01() <= 1.0D
                        && Double.isFinite(rotation.rfdNotch01())
                        && rotation.rfdNotch01() >= 0.0D
                        && rotation.rfdNotch01() <= 1.0D
                        && Double.isFinite(rotation.hookEcho01())
                        && rotation.hookEcho01() >= 0.0D
                        && rotation.hookEcho01() <= 1.0D
                        && Double.isFinite(rotation.wallCloud01())
                        && rotation.wallCloud01() >= 0.0D
                        && rotation.wallCloud01() <= 1.0D
                        && Double.isFinite(rotation.inflow01())
                        && rotation.inflow01() >= 0.0D
                        && rotation.inflow01() <= 1.0D
                        && Double.isFinite(rotation.outflow01())
                        && rotation.outflow01() >= 0.0D
                        && rotation.outflow01() <= 1.0D
                        && Double.isFinite(rotation.overshootingTop01())
                        && rotation.overshootingTop01() >= 0.0D
                        && rotation.overshootingTop01() <= 1.0D
                        && Double.isFinite(rotation.forcing01())
                        && rotation.forcing01() >= 0.0D
                        && rotation.forcing01() <= 1.0D;
                    supercellKinematicsOk = kinematics.preferredHand() != null
                        && Double.isFinite(kinematics.profileDepthMeters())
                        && kinematics.profileDepthMeters() >= 0.0D
                        && Double.isFinite(kinematics.bulkShear0to6Mps())
                        && kinematics.bulkShear0to6Mps() >= 0.0D
                        && Double.isFinite(kinematics.directionalShearDegrees())
                        && Math.abs(kinematics.directionalShearDegrees()) <= 180.0D
                        && Double.isFinite(kinematics.srhRight01())
                        && Double.isFinite(kinematics.srhRight03())
                        && Double.isFinite(kinematics.srhLeft01())
                        && Double.isFinite(kinematics.srhLeft03())
                        && kinematics.surfaceWind() != null
                        && Double.isFinite(kinematics.surfaceWind().x)
                        && Double.isFinite(kinematics.surfaceWind().z)
                        && kinematics.bunkersRightMover() != null
                        && Double.isFinite(kinematics.bunkersRightMover().x)
                        && Double.isFinite(kinematics.bunkersRightMover().z)
                        && kinematics.bunkersLeftMover() != null
                        && Double.isFinite(kinematics.bunkersLeftMover().x)
                        && Double.isFinite(kinematics.bunkersLeftMover().z);
                }
                check("supercell storm rotation is present, finite and bounded", supercellRotationOk, totals);
                check(
                    "supercell storm mover hand and kinematics diagnostics are finite",
                    supercellKinematicsOk,
                    totals);
                boolean supercellReportOk = false;
                String supercellReportText = null;
                if (managed != null) {
                    WeatherReport report = WeatherReportFactory.fromRuntime(managed);
                    for (WeatherReport.StormRow row : report.storms()) {
                        if ("SUPERCELL".equals(row.mode()) && row.hasSupercellMetrics()) {
                            supercellReportOk = row.moverHand() != null && !row.moverHand()
                                .isEmpty()
                                && Double.isFinite(row.rotation())
                                && row.rotation() >= 0.0D
                                && row.rotation() <= 1.0D
                                && Double.isFinite(row.mesocycloneRadius())
                                && row.mesocycloneRadius() >= 0.0D
                                && Double.isFinite(row.srh0to1())
                                && Double.isFinite(row.occlusion())
                                && row.occlusion() >= 0.0D
                                && row.occlusion() <= 1.0D
                                && Double.isFinite(row.hookEcho())
                                && row.hookEcho() >= 0.0D
                                && row.hookEcho() <= 1.0D
                                && Double.isFinite(row.rfdNotch())
                                && row.rfdNotch() >= 0.0D
                                && row.rfdNotch() <= 1.0D
                                && Double.isFinite(row.wallCloud())
                                && row.wallCloud() >= 0.0D
                                && row.wallCloud() <= 1.0D
                                && Double.isFinite(row.overshootingTop())
                                && row.overshootingTop() >= 0.0D
                                && row.overshootingTop() <= 1.0D;
                        }
                    }
                    supercellReportText = new WeatherReportFormatter().toText(report);
                }
                check(
                    "runtime report includes a supercell row with finite supercell metrics",
                    supercellReportOk,
                    totals);
                check(
                    "runtime report text includes supercell rotation",
                    supercellReportText != null && supercellReportText.contains("mode=SUPERCELL")
                        && supercellReportText.contains("supercell[")
                        && supercellReportText.contains("rotation="),
                    totals);
                server.getCommandManager()
                    .executeCommand(server, "fw hazards");
                server.getCommandManager()
                    .executeCommand(server, "fw warnings");
                server.getCommandManager()
                    .executeCommand(server, "fw verification");
                server.getCommandManager()
                    .executeCommand(server, "fw lightning");
                check("fw hazards, fw warnings, fw verification and fw lightning execute", true, totals);
                server.getCommandManager()
                    .executeCommand(server, "fw weather status");
                server.getCommandManager()
                    .executeCommand(server, "fw track");
                server.getCommandManager()
                    .executeCommand(server, "fw dump json");
                check("fw weather status, fw track and fw dump json execute for a supercell", true, totals);
                server.getCommandManager()
                    .executeCommand(server, "fw weather spawn TORNADO");
                check(
                    "fw weather spawn TORNADO creates a managed runtime tornado",
                    managed != null && !managed.simulation()
                        .tornados()
                        .isEmpty(),
                    totals);
                boolean tornadoOk = false;
                if (managed != null && !managed.simulation()
                    .tornados()
                    .isEmpty()) {
                    tornadoOk = true;
                    for (com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado tornado : managed.simulation()
                        .tornados()) {
                        boolean parentIsSupercell = false;
                        for (com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm candidate : managed.simulation()
                            .field()
                            .storms()) {
                            if (candidate.active() && candidate.mode() == StormMode.SUPERCELL
                                && candidate.id() == tornado.parentStormId()) {
                                parentIsSupercell = true;
                            }
                        }
                        tornadoOk &= !tornado.finished() && tornado.stage() != null
                            && tornado.intensity() != null
                            && parentIsSupercell
                            && Double.isFinite(tornado.x())
                            && Double.isFinite(tornado.z())
                            && Double.isFinite(tornado.strength())
                            && tornado.strength() >= 0.0D
                            && tornado.strength() <= 1.0D
                            && Double.isFinite(tornado.radiusMeters())
                            && tornado.radiusMeters()
                                >= com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado.MIN_RADIUS_METERS
                            && tornado.radiusMeters()
                                <= com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado.MAX_RADIUS_METERS
                            && Double.isFinite(tornado.heightMeters())
                            && tornado.heightMeters() >= com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado.MIN_HEIGHT
                            && tornado.heightMeters() <= com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado.MAX_HEIGHT
                            && Double.isFinite(tornado.condensation01())
                            && tornado.condensation01() >= 0.0D
                            && tornado.condensation01() <= 1.0D
                            && Double.isFinite(tornado.windMps())
                            && tornado.windMps() >= 0.0D
                            && Double.isFinite(tornado.peakWindMps())
                            && tornado.peakWindMps() >= 0.0D;
                    }
                }
                check(
                    "runtime tornadoes are linked to active supercells with finite bounded fields",
                    tornadoOk,
                    totals);
                boolean tornadoReportOk = false;
                String tornadoReportText = null;
                if (managed != null) {
                    WeatherReport report = WeatherReportFactory.fromRuntime(managed);
                    tornadoReportText = new WeatherReportFormatter().toText(report);
                    if (!report.tornadoes()
                        .isEmpty()) {
                        tornadoReportOk = true;
                        for (WeatherReport.TornadoRow row : report.tornadoes()) {
                            tornadoReportOk &= row.stage() != null && !row.stage()
                                .isEmpty()
                                && row.efProxy() != null
                                && !row.efProxy()
                                    .isEmpty()
                                && Double.isFinite(row.x())
                                && Double.isFinite(row.z())
                                && Double.isFinite(row.strength())
                                && row.strength() >= 0.0D
                                && row.strength() <= 1.0D
                                && Double.isFinite(row.radius())
                                && row.radius() >= 0.0D
                                && Double.isFinite(row.height())
                                && row.height() >= 0.0D
                                && Double.isFinite(row.condensation())
                                && row.condensation() >= 0.0D
                                && row.condensation() <= 1.0D
                                && Double.isFinite(row.windMps())
                                && row.windMps() >= 0.0D
                                && Double.isFinite(row.peakWindMps())
                                && row.peakWindMps() >= 0.0D
                                && Double.isFinite(row.ageSeconds())
                                && row.ageSeconds() >= 0.0D;
                        }
                    }
                }
                check("runtime report includes finite tornado rows", tornadoReportOk, totals);
                check(
                    "runtime report text includes tornadoes",
                    tornadoReportText != null && tornadoReportText.contains("tornado"),
                    totals);
                java.util.List<com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent> matureEventsBefore = new java.util.ArrayList<com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent>();
                if (managed != null) {
                    for (com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent event : managed.events()) {
                        if (event.type
                            == com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent.Type.TORNADO_GENESIS
                            && event.detail != null
                            && event.detail.contains("test-mature")) {
                            matureEventsBefore.add(event);
                        }
                    }
                }
                server.getCommandManager()
                    .executeCommand(server, "fw weather spawn TORNADO MATURE");
                long newMatureTornadoId = -1L;
                if (managed != null) {
                    for (com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent event : managed.events()) {
                        if (event.type
                            != com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent.Type.TORNADO_GENESIS
                            || event.detail == null
                            || !event.detail.contains("test-mature")) {
                            continue;
                        }
                        boolean seenBefore = false;
                        for (com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent old : matureEventsBefore) {
                            if (old == event) {
                                seenBefore = true;
                                break;
                            }
                        }
                        if (!seenBefore) newMatureTornadoId = event.otherStormId;
                    }
                }
                boolean createdMatureTornado = false;
                if (managed != null && newMatureTornadoId > 0L) {
                    com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado created = managed.simulation()
                        .tornadoById(newMatureTornadoId);
                    createdMatureTornado = created != null
                        && created.stage() == com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage.MATURE
                        && created.strength() >= 0.80D
                        && created.condensation01() >= 0.70D
                        && created.heightMeters() >= 50.0D;
                }
                check(
                    "fw weather spawn TORNADO MATURE creates a strong mature debug tornado",
                    createdMatureTornado,
                    totals);
                server.getCommandManager()
                    .executeCommand(server, "fw weather status");
                server.getCommandManager()
                    .executeCommand(server, "fw track");
                server.getCommandManager()
                    .executeCommand(server, "fw events 3");
                server.getCommandManager()
                    .executeCommand(server, "fw dump json");
                check("fw weather status, fw track, fw events and fw dump json execute for a tornado", true, totals);
                server.getCommandManager()
                    .executeCommand(server, "fw weather clear");
                check(
                    "fw weather clear removes the managed runtime field",
                    managed == null || managed.intensityAt(0.0D, 0.0D) <= 0.0F,
                    totals);
                check(
                    "fw weather clear removes managed tornadoes",
                    managed == null || managed.simulation()
                        .tornados()
                        .isEmpty(),
                    totals);
                server.getCommandManager()
                    .executeCommand(server, "fw exposure status");
                server.getCommandManager()
                    .executeCommand(server, "fw exposure sample");
                server.getCommandManager()
                    .executeCommand(server, "fw exposure clear");
                check("fw exposure commands execute", true, totals);

                check(
                    "WeatherAPI wind query is finite",
                    Double.isFinite(WeatherAPI.sampleWind(world, 0.5D, 64.0D, 0.5D).speedMps),
                    totals);
                check(
                    "WeatherAPI shelter query is non-null",
                    WeatherAPI.sampleShelter(world, 0.5D, 64.0D, 0.5D) != null,
                    totals);
                ExposureReading preview = WeatherAPI.sampleExposure(world, 0.5D, 64.0D, 0.5D);
                check(
                    "WeatherAPI exposure preview is finite and bounded",
                    Double.isFinite(preview.getEffectiveTemperatureCelsius()) && preview.getState()
                        .getWetness01() >= 0.0D
                        && preview.getState()
                            .getWetness01() <= 1.0D
                        && preview.getState()
                            .getChill01() >= 0.0D
                        && preview.getState()
                            .getChill01() <= 1.0D,
                    totals);
                check(
                    "WeatherAPI untracked player exposure is neutral",
                    WeatherAPI.getExposure(world, null)
                        .getState()
                        .getWetness01() == 0.0D,
                    totals);

                EntityPlayer probe = new EntityPlayerMP(
                    server,
                    world,
                    new GameProfile(UUID.randomUUID(), "m5probe"),
                    new ItemInWorldManager(world));
                double baseSpeed = probe.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                    .getAttributeValue();
                ExposureEffectApplier.applyMovement(probe, 0.10D);
                double chilledSpeed = probe.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                    .getAttributeValue();
                check(
                    "exposure movement modifier slows a player attribute",
                    chilledSpeed < baseSpeed - 1.0E-6D && ExposureEffectApplier.hasMovementModifier(probe),
                    totals);
                ExposureEffectApplier.removeMovement(probe);
                check(
                    "exposure movement modifier removes cleanly",
                    !ExposureEffectApplier.hasMovementModifier(probe) && Math.abs(
                        probe.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                            .getAttributeValue() - baseSpeed)
                        < 1.0E-6D,
                    totals);
            }
        } finally {
            Config.enableSimulationRuntime = oldRuntime;
            WeatherRuntimeManager.stopAll();
        }
        return totals;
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
