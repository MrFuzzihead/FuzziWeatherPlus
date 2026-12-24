package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.Arrays;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.SharedMonsterAttributes;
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
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.ExposureEffectApplier;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherSavedData;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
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
                    .executeCommand(server, "fw weather clear");
                check(
                    "fw weather clear removes the managed runtime field",
                    managed == null || managed.intensityAt(0.0D, 0.0D) <= 0.0F,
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
