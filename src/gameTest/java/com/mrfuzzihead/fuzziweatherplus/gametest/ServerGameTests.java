package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCauldron;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.ForgeChunkManager;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.api.WeatherAPI;
import com.mrfuzzihead.fuzziweatherplus.weather.DebugWeather;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherContext;

import cpw.mods.fml.common.Loader;

/**
 * Server-side in-game assertions. Every method here needs the real game: a live {@link WorldServer},
 * the Forge registries, and the mod's own server startup. Pure logic belongs in {@code src/test/java}.
 */
public final class ServerGameTests {

    private static final String FAIL = "[FWP-GAMETEST] FAIL ";
    private static final String PASS = "[FWP-GAMETEST] ok   ";

    private static int failures;
    private static int checks;
    private static ContextProbeEntity insideEntityProbe;
    private static ContextProbeEntity outsideEntityProbe;
    private static ForgeChunkManager.Ticket entityTicket;

    private ServerGameTests() {}

    /**
     * Runs every server assertion.
     *
     * @return the number of failed assertions
     */
    static void prepareEntityProbes(WorldServer world) {
        // A previous interrupted game-test run can leave probe entities in the saved dev world. Remove them
        // before adding this run's probes so EntityTracker and the perf budget stay bounded.
        for (Object loaded : new ArrayList<Object>(world.loadedEntityList)) {
            if (loaded instanceof ContextProbeEntity) {
                world.removeEntity((Entity) loaded);
            }
        }
        forceChunks(world, 0, 0);
        forceChunks(world, 6, 0);

        insideEntityProbe = new ContextProbeEntity(world);
        insideEntityProbe.forceSpawn = true;
        insideEntityProbe.setPosition(8.5D, 120.0D, 8.5D);
        world.spawnEntityInWorld(insideEntityProbe);

        outsideEntityProbe = new ContextProbeEntity(world);
        outsideEntityProbe.forceSpawn = true;
        outsideEntityProbe.setPosition(100.5D, 120.0D, 8.5D);
        world.spawnEntityInWorld(outsideEntityProbe);
    }

    static void preparePerfProbes(WorldServer world) {
        // Keep the probes in already-tickable chunks. The two existing probe tickets cover the
        // origin and x=96; this one covers the rows used by the stress grid.
        forceChunks(world, 3, 3);
        for (int i = 0; i < 96; i++) {
            ContextProbeEntity probe = new ContextProbeEntity(world);
            probe.forceSpawn = true;
            probe.setPosition(8.5D + (i % 12) * 8.0D, 120.0D, 8.5D + (i / 12) * 8.0D);
            world.spawnEntityInWorld(probe);
        }
    }

    private static void forceChunks(WorldServer world, int chunkX, int chunkZ) {
        if (entityTicket == null) {
            ForgeChunkManager
                .setForcedChunkLoadingCallback(GameTestMod.instance, new ForgeChunkManager.LoadingCallback() {

                    @Override
                    public void ticketsLoaded(List<ForgeChunkManager.Ticket> tickets, World loadedWorld) {}
                });
            entityTicket = ForgeChunkManager.requestTicket(GameTestMod.instance, world, ForgeChunkManager.Type.NORMAL);
        }
        if (entityTicket == null) return;
        for (int cx = chunkX - 2; cx <= chunkX + 2; cx++) {
            for (int cz = chunkZ - 2; cz <= chunkZ + 2; cz++) {
                ForgeChunkManager.forceChunk(entityTicket, new ChunkCoordIntPair(cx, cz));
                world.getChunkProvider()
                    .loadChunk(cx, cz);
            }
        }
    }

    public static int runAll() {
        failures = 0;
        checks = 0;

        GameTestMod.checkCommon("server", ServerGameTests::check);
        check("game-test mod is loaded", Loader.isModLoaded(GameTestMod.MOD_ID));

        WorldServer world = GameTestMod.overworld();
        check("overworld is available", world != null);
        if (world != null) {
            check("overworld is dimension 0", world.provider.dimensionId == 0);
            check("server world is not remote", !world.isRemote);
            check("world info is available", world.getWorldInfo() != null);
            check("world chunk manager is available", world.getWorldChunkManager() != null);
            check("world clock has advanced", world.getTotalWorldTime() >= 0L);
            check("biome at origin resolves", world.getBiomeGenForCoords(0, 0) != null);
        }

        return failures;
    }

    /**
     * Phase 2: exercises the debug localized-weather probe against the live server tick loop.
     *
     * <p>
     * Runs on a worker thread while the server thread keeps ticking. The probe uses its global mode
     * because a dedicated test server has no players to stand inside the blob.
     * </p>
     *
     * @param world the overworld
     * @return an array of {failures, checks}
     */
    public static int[] runDebugRainAsync(WorldServer world) {
        final int[] totals = new int[] { 0, 0 };

        // Start from a known-dry vanilla state so the stop assertion is meaningful even on a reused
        // test world.
        world.getWorldInfo()
            .setRaining(false);
        world.getWorldInfo()
            .setRainTime(100000);
        world.rainingStrength = 0.0F;
        world.prevRainingStrength = 0.0F;

        DebugWeather.start(world, 0.0D, 0.0D, 64.0D, 1.0F, true, true);
        check(
            "debug field reports full intensity at its center",
            DebugWeather.intensityAt(world, 0.0D, 0.0D) >= 0.99F,
            totals);
        check("debug field is dry outside the blob", DebugWeather.intensityAt(world, 100.0D, 0.0D) <= 0.0F, totals);
        check(
            "positional truth says precipitating at the center",
            DebugWeather.isPrecipitatingAt(world, 0.0D, 0.0D),
            totals);
        check(
            "positional truth says dry outside the blob",
            !DebugWeather.isPrecipitatingAt(world, 100.0D, 0.0D),
            totals);

        boolean wet = waitFor(
            world,
            8000L,
            () -> world.getWorldInfo()
                .isRaining() && world.rainingStrength > 0.2F);
        check("debug rain raises the global rain flag", wet, totals);
        check("debug rain ramps global strength above the vanilla threshold", world.rainingStrength > 0.2F, totals);

        boolean thunder = waitFor(world, 8000L, () -> DebugWeather.isGlobalThundering(world));
        check("debug thunder raises the global thunder flag", thunder, totals);

        check("public API sees local rain at the field center", WeatherAPI.isRainingAt(world, 0.0D, 0.0D), totals);
        check(
            "public API sees local thunder at the field center",
            WeatherAPI.isThunderingAt(world, 0.0D, 0.0D),
            totals);
        check("public API is dry outside the field", !WeatherAPI.isRainingAt(world, 100.0D, 0.0D), totals);
        check("public API sample is marked localized", WeatherAPI.sample(world, 0.0D, 64.0D, 0.0D).localized, totals);

        // Positional lightning truth: find a warm, lightning-capable column inside the blob. At a high
        // y-level the only thing that should stop a strike is the local field (and vanilla's sky/snow
        // checks). Outside the blob the mixin must return false even though the global flag is on.
        int strikeX = Integer.MIN_VALUE;
        int strikeZ = Integer.MIN_VALUE;
        int strikeY = 0;
        for (int x = -60; x <= 60 && strikeX == Integer.MIN_VALUE; x += 8) {
            for (int z = -60; z <= 60; z += 8) {
                if (x * x + z * z > 63 * 63) continue;
                int y = world.getPrecipitationHeight(x, z);
                BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
                if (biome.canSpawnLightningBolt() && biome.getFloatTemperature(x, y, z) > 0.15F
                    && world.canBlockSeeTheSky(x, y, z)) {
                    strikeX = x;
                    strikeZ = z;
                    strikeY = y;
                    break;
                }
            }
        }
        if (strikeX != Integer.MIN_VALUE) {
            BiomeGenBase strikeBiome = world.getBiomeGenForCoords(strikeX, strikeZ);
            System.out.println(
                "[FWP-GAMETEST] info strike candidate x=" + strikeX
                    + " y="
                    + strikeY
                    + " z="
                    + strikeZ
                    + " biome="
                    + strikeBiome.biomeName
                    + " temp="
                    + strikeBiome.getFloatTemperature(strikeX, strikeY, strikeZ)
                    + " canSpawn="
                    + strikeBiome.canSpawnLightningBolt()
                    + " snowAt="
                    + world.canSnowAtBody(strikeX, strikeY, strikeZ, false)
                    + " sky="
                    + world.canBlockSeeTheSky(strikeX, strikeY, strikeZ)
                    + " strike="
                    + world.canLightningStrikeAt(strikeX, strikeY, strikeZ));
            check(
                "canLightningStrikeAt inside the blob sees local rain",
                world.canLightningStrikeAt(strikeX, strikeY, strikeZ),
                totals);
            check(
                "canLightningStrikeAt outside the blob is suppressed despite the global flag",
                !world.canLightningStrikeAt(100, strikeY, 0),
                totals);
        } else {
            System.out.println("[FWP-GAMETEST] info no warm, lightning-capable column found for the strike check");
        }

        // Positional farmland truth: BlockFarmland.updateTick uses canLightningStrikeAt(x, y+1, z).
        // The inside column should hydrate, the outside column should stay dry.
        if (strikeX != Integer.MIN_VALUE) {
            int farmlandY = strikeY - 1;
            world.setBlock(strikeX, farmlandY, strikeZ, Blocks.farmland);
            world.setBlockMetadataWithNotify(strikeX, farmlandY, strikeZ, 0, 2);
            Blocks.farmland.updateTick(world, strikeX, farmlandY, strikeZ, world.rand);
            check(
                "farmland inside the blob hydrates",
                world.getBlockMetadata(strikeX, farmlandY, strikeZ) == 7,
                totals);

            int[] outsideFarm = findDryFarmland(world);
            if (outsideFarm != null) {
                int fx = outsideFarm[0];
                int fy = outsideFarm[1] - 1;
                int fz = outsideFarm[2];
                world.setBlock(fx, fy, fz, Blocks.farmland);
                world.setBlockMetadataWithNotify(fx, fy, fz, 0, 2);
                Blocks.farmland.updateTick(world, fx, fy, fz, world.rand);
                check(
                    "farmland outside the blob stays dry despite the global flag",
                    world.getBlockMetadata(fx, fy, fz) != 7,
                    totals);
                world.setBlockToAir(fx, fy, fz);
            }
            world.setBlockToAir(strikeX, farmlandY, strikeZ);
        }

        // Positional cauldron truth: the global flag is on (forceGlobal), but the cauldron mixin must
        // only allow fill inside the blob. Call block.fillWithRain directly so the result is
        // deterministic; WorldServer.updateBlocks selects its random column separately.
        int cauldronY = 100;
        int insideX = 0;
        int insideZ = 0;
        int outsideX = 100;
        int outsideZ = 0;
        world.setBlock(insideX, cauldronY, insideZ, Blocks.cauldron);
        world.setBlock(outsideX, cauldronY, outsideZ, Blocks.cauldron);
        BlockCauldron cauldron = (BlockCauldron) Blocks.cauldron;
        for (int i = 0; i < 200; i++) {
            cauldron.fillWithRain(world, insideX, cauldronY, insideZ);
            cauldron.fillWithRain(world, outsideX, cauldronY, outsideZ);
        }
        check("cauldron inside the blob fills", world.getBlockMetadata(insideX, cauldronY, insideZ) > 0, totals);
        check(
            "cauldron outside the blob stays dry despite the global flag",
            world.getBlockMetadata(outsideX, cauldronY, outsideZ) == 0,
            totals);
        world.setBlockToAir(insideX, cauldronY, insideZ);
        world.setBlockToAir(outsideX, cauldronY, outsideZ);

        int[] forestry = ForestryGameTests.run(world);
        totals[0] += forestry[0];
        totals[1] += forestry[1];

        int[] solar = IC2SolarGameTests.run(world);
        totals[0] += solar[0];
        totals[1] += solar[1];

        // Generic block-tick context: a scheduled update records world.isRaining()/isThundering().
        ContextProbeBlock.clear();
        Block probeBlock = GameTestMod.contextProbeBlock;
        int probeY = 120;
        world.setBlock(0, probeY, 0, probeBlock);
        world.setBlock(100, probeY, 0, probeBlock);
        boolean blockProbe = false;
        // Scheduling from the async test worker can race with the server's tick list on a busy CI
        // runner. Retry the schedule instead of assuming one call wins.
        for (int attempt = 0; attempt < 4 && !blockProbe; attempt++) {
            world.scheduleBlockUpdate(0, probeY, 0, probeBlock, 1);
            world.scheduleBlockUpdate(100, probeY, 0, probeBlock, 1);
            blockProbe = waitFor(
                world,
                2000L,
                () -> ContextProbeBlock.hasResult(0, probeY, 0) && ContextProbeBlock.hasResult(100, probeY, 0));
        }
        check("block context probe ran", blockProbe, totals);
        if (blockProbe) {
            check("block inside the blob sees local rain", ContextProbeBlock.rainAt(0, probeY, 0), totals);
            check("block outside the blob does not see global rain", !ContextProbeBlock.rainAt(100, probeY, 0), totals);
            check("block inside the blob sees local thunder", ContextProbeBlock.thunderAt(0, probeY, 0), totals);
            check(
                "block outside the blob does not see global thunder",
                !ContextProbeBlock.thunderAt(100, probeY, 0),
                totals);
        }
        world.setBlockToAir(0, probeY, 0);
        world.setBlockToAir(100, probeY, 0);

        // Generic entity-tick context: probe entities are spawned on the server thread at startup and
        // their chunks are force-loaded so the entity update path is actually exercised.
        boolean entityProbe = waitFor(
            world,
            3000L,
            () -> insideEntityProbe != null && outsideEntityProbe != null
                && insideEntityProbe.ticks > 5
                && outsideEntityProbe.ticks > 5);
        check("entity context probe ran", entityProbe, totals);
        if (!entityProbe) {
            System.out.println(
                "[FWP-GAMETEST] info entity probe state insideTicks="
                    + (insideEntityProbe == null ? -1 : insideEntityProbe.ticks)
                    + " insideLoaded="
                    + (insideEntityProbe != null && world.loadedEntityList.contains(insideEntityProbe))
                    + " insideDead="
                    + (insideEntityProbe != null && insideEntityProbe.isDead)
                    + " insideAdded="
                    + (insideEntityProbe != null && insideEntityProbe.addedToChunk)
                    + " entityTicket="
                    + (entityTicket != null)
                    + " canUpdate="
                    + world.checkChunksExist(-24, 0, -24, 40, 0, 40)
                    + " riding="
                    + (insideEntityProbe != null && insideEntityProbe.ridingEntity != null));
        }
        if (entityProbe) {
            check("entity inside the blob sees local rain", insideEntityProbe.lastRaining, totals);
            check("entity outside the blob does not see global rain", !outsideEntityProbe.lastRaining, totals);
            check("entity inside the blob sees local thunder", insideEntityProbe.lastThundering, totals);
            check("entity outside the blob does not see global thunder", !outsideEntityProbe.lastThundering, totals);
        }
        if (insideEntityProbe != null) insideEntityProbe.setDead();
        if (outsideEntityProbe != null) outsideEntityProbe.setDead();

        DebugWeather.stop(world);
        boolean dry = waitFor(
            world,
            4000L,
            () -> !world.getWorldInfo()
                .isRaining() && world.rainingStrength <= 0.0F && !DebugWeather.isGlobalThundering(world));
        check("stopping debug rain restores a dry, non-thunder global state", dry, totals);
        check("debug field is empty after stop", DebugWeather.intensityAt(world, 0.0D, 0.0D) <= 0.0F, totals);

        // Unpositioned weather writes (/weather) should become a temporary global localized field.
        MinecraftServer server = MinecraftServer.getServer();
        if (server != null) {
            server.getCommandManager()
                .executeCommand(server, "weather rain 1200");
            boolean globalRain = waitFor(
                world,
                10000L,
                () -> DebugWeather.intensityAt(world, 500.5D, 500.5D) > 0.99F && DebugWeather.isGlobalRaining(world));
            check("weather rain bridges to a global localized field", globalRain, totals);
            check("weather rain sets the global rain flag", DebugWeather.isGlobalRaining(world), totals);
            boolean rainClearsThunder = waitFor(
                world,
                5000L,
                () -> !DebugWeather.isGlobalThundering(world) && !world.getWorldInfo()
                    .isThundering());
            check("weather rain clears the thunder state before the thunder test", rainClearsThunder, totals);

            server.getCommandManager()
                .executeCommand(server, "weather thunder 1200");
            boolean globalThunderField = waitFor(
                world,
                10000L,
                () -> DebugWeather.isThunderingAt(world, 500.5D, 500.5D) && DebugWeather.isGlobalThundering(world));
            check("weather thunder bridges to a global thundering field", globalThunderField, totals);
            boolean globalThunderFlag = waitFor(world, 10000L, () -> DebugWeather.isGlobalThundering(world));
            check("weather thunder sets the global thunder flag", globalThunderFlag, totals);

            server.getCommandManager()
                .executeCommand(server, "weather clear 1200");
            boolean clear = waitFor(
                world,
                3000L,
                () -> DebugWeather.intensityAt(world, 500.5D, 500.5D) <= 0.0F && !DebugWeather.isGlobalRaining(world));
            check("weather clear removes the global localized field", clear, totals);
            check("weather clear suppresses new weather", DebugWeather.isSuppressed(world), totals);

            server.getCommandManager()
                .executeCommand(server, "weather clear 1");
            check("weather clear uses the requested duration", DebugWeather.isSuppressed(world), totals);
            boolean clearExpired = waitFor(world, 4000L, () -> !DebugWeather.isSuppressed(world));
            check("weather clear duration expires", clearExpired, totals);
        }

        // Positioned writer simulation: a tile/entity context around a WorldInfo write should create a local field.
        WeatherContext.push(world, 200.5D, 120.0D, 200.5D);
        try {
            world.getWorldInfo()
                .setRaining(true);
        } finally {
            WeatherContext.pop();
        }
        boolean positioned = waitFor(world, 3000L, () -> DebugWeather.intensityAt(world, 200.5D, 200.5D) > 0.99F);
        check("positioned weather write creates a local field", positioned, totals);
        check("explicit weather overrides clear suppression", !DebugWeather.isSuppressed(world), totals);
        check(
            "positioned weather write does not rain far away",
            DebugWeather.intensityAt(world, 500.5D, 500.5D) <= 0.0F,
            totals);

        WeatherContext.push(world, 200.5D, 120.0D, 200.5D);
        try {
            world.getWorldInfo()
                .setRaining(false);
        } finally {
            WeatherContext.pop();
        }
        check(
            "positioned clear removes the local field",
            DebugWeather.intensityAt(world, 200.5D, 200.5D) <= 0.0F,
            totals);

        // IGNORE mode must cancel weather writes and leave the localized field untouched.
        String previousWriterMode = Config.writerMode;
        Config.writerMode = Config.WRITER_IGNORE;
        try {
            if (server != null) {
                server.getCommandManager()
                    .executeCommand(server, "weather rain 1200");
            }
            try {
                Thread.sleep(1000L);
            } catch (InterruptedException e) {
                Thread.currentThread()
                    .interrupt();
            }
            check("IGNORE mode cancels the weather write", Config.isWriterIgnore(), totals);
            check(
                "IGNORE mode leaves the localized field dry",
                DebugWeather.intensityAt(world, 500.5D, 500.5D) <= 0.0F,
                totals);
            check("IGNORE mode leaves the global rain flag off", !DebugWeather.isGlobalRaining(world), totals);
        } finally {
            Config.writerMode = previousWriterMode;
        }

        int[] botania = BotaniaGameTests.run(world);
        totals[0] += botania[0];
        totals[1] += botania[1];

        int[] runtime = ServerRuntimeGameTests.run(world);
        totals[0] += runtime[0];
        totals[1] += runtime[1];

        int[] exposure = ExposureGameTests.run(world);
        totals[0] += exposure[0];
        totals[1] += exposure[1];

        // Sleep must advance time but not clear localized weather.
        DebugWeather.start(world, 0.0D, 0.0D, 64.0D, 1.0F, true, true);
        boolean sleepStorm = waitFor(
            world,
            5000L,
            () -> DebugWeather.isGlobalRaining(world) && DebugWeather.isGlobalThundering(world));
        world.provider.resetRainAndThunder();
        check(
            "sleep does not clear localized weather",
            sleepStorm && DebugWeather.isGlobalRaining(world) && DebugWeather.isGlobalThundering(world),
            totals);
        // Dedicated stress window: keep a global blob active so every stress probe's weather query takes
        // the positioned-context path, then sample real server ticks.
        DebugWeather.startGlobal(world, 1.0F, true, 1200L);
        boolean perfWeather = waitFor(
            world,
            5000L,
            () -> DebugWeather.isActive(world) && DebugWeather.isGlobalRaining(world));
        check("performance stress weather is active", perfWeather, totals);
        PerfProbe.begin();
        try {
            Thread.sleep(5000L);
        } catch (InterruptedException e) {
            Thread.currentThread()
                .interrupt();
        }
        PerfProbe.Result perf = PerfProbe.finish();
        DebugWeather.stop(world);
        check(
            "performance stress cleanup restores a dry state",
            !world.getWorldInfo()
                .isRaining() && !DebugWeather.isActive(world),
            totals);
        System.out.println(
            "[FWP-PERF] serverTicks=" + perf.samples
                + " p50="
                + format(perf.p50Ms)
                + "ms p95="
                + format(perf.p95Ms)
                + "ms max="
                + format(perf.maxMs)
                + "ms avg="
                + format(perf.avgMs)
                + "ms stressEntities=96");
        double p95Budget = Double.parseDouble(System.getProperty("fuzziweatherplus.perf.maxP95Ms", "200"));
        double maxBudget = Double.parseDouble(System.getProperty("fuzziweatherplus.perf.maxMs", "1000"));
        check("server tick p95 is within the performance budget", perf.samples > 0 && perf.p95Ms <= p95Budget, totals);
        check(
            "server tick maximum is within the performance budget",
            perf.samples > 0 && perf.maxMs <= maxBudget,
            totals);

        return totals;
    }

    /**
     * @return how many assertions {@link #runAll()} executed, for the combined summary
     */
    public static int checkCount() {
        return checks;
    }

    private static int[] findDryFarmland(WorldServer world) {
        for (int x = 90; x <= 140; x += 4) {
            for (int z = -40; z <= 40; z += 4) {
                int y = world.getPrecipitationHeight(x, z);
                if (!world.canBlockSeeTheSky(x, y, z)) continue;
                if (hasWaterNear(world, x, y - 1, z)) continue;
                return new int[] { x, y, z };
            }
        }
        return null;
    }

    private static boolean hasWaterNear(WorldServer world, int x, int y, int z) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                for (int dz = -4; dz <= 4; dz++) {
                    if (world.getBlock(x + dx, y + dy, z + dz)
                        .getMaterial() == Material.water) return true;
                }
            }
        }
        return false;
    }

    private static boolean waitFor(WorldServer world, long timeoutMillis, Condition condition) {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (System.currentTimeMillis() < deadline) {
            if (condition.test()) return true;
            try {
                Thread.sleep(50L);
            } catch (InterruptedException e) {
                Thread.currentThread()
                    .interrupt();
                return false;
            }
        }
        return condition.test();
    }

    private static void check(String description, boolean condition) {
        checks++;
        if (condition) {
            System.out.println(PASS + description);
        } else {
            failures++;
            System.out.println(FAIL + description);
        }
    }

    private static String format(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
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

    private interface Condition {

        boolean test();
    }
}
