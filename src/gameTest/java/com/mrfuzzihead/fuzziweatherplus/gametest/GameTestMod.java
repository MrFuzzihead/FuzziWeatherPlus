package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import net.minecraft.block.Block;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;

import com.mrfuzzihead.fuzziweatherplus.CommonProxy;
import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.Tags;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.EntityRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

/**
 * Test-only mod: a separate, non-shipped {@code @Mod} that asserts FuzziWeatherPlus works against the
 * real game.
 *
 * <p>
 * It lives in the {@code gameTest} source set and is only put on the classpath by
 * {@code ./gradlew gameTestServer} / {@code gameTestClient} (or {@code -PgameTest}), so it never
 * reaches the published jar. Run the server suite with:
 * </p>
 *
 * <pre>
 * ./gradlew gameTestServer
 * </pre>
 *
 * <p>
 * The server assertions run on the server thread at {@link FMLServerStartedEvent}, where the overworld
 * exists and block mutations are legal without a tick-loop hand-off. The client assertions run on the
 * first client tick after a short warm-up; they currently cover startup, side/proxy wiring and the
 * mod's own registration, not a live world. World/renderer tests will be added once those systems exist.
 * </p>
 */
@Mod(
    modid = GameTestMod.MOD_ID,
    name = "FuzziWeatherPlus Game Tests",
    version = "1.0",
    acceptableRemoteVersions = "*",
    dependencies = "required-after:fuzziweatherplus")
public class GameTestMod {

    public static final String MOD_ID = "fuzziweatherplusgametest";
    public static Block contextProbeBlock;
    public static GameTestMod instance;
    static final String OK_MARKER = "FWP_GAMETEST_OK";
    static final String FAIL_MARKER = "FWP_GAMETEST_FAILED";
    private static final String ENABLE_PROPERTY = "fuzziweatherplus.gameTest";
    private static final String WORLD_PROPERTY = "fuzziweatherplus.gameTest.world";
    private static final int CLIENT_WARMUP_TICKS = 20;
    private static final Queue<Runnable> SERVER_THREAD_TASKS = new ConcurrentLinkedQueue<Runnable>();

    private boolean serverRan;
    private boolean clientRan;
    private boolean worldTestStarted;
    private int clientTicks;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        instance = this;
        contextProbeBlock = new ContextProbeBlock();
        EntityRegistry.registerModEntity(ContextProbeEntity.class, "context_probe_entity", 0, this, 64, 1, false);
        GameRegistry.registerBlock(contextProbeBlock, "context_probe");

        // TickEvent lives on FML's bus in 1.7.10, not on the Forge bus.
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @Mod.EventHandler
    public void onServerStarted(FMLServerStartedEvent event) {
        if (!Boolean.getBoolean(ENABLE_PROPERTY) || this.serverRan) return;
        if (FMLCommonHandler.instance()
            .getSide() != Side.SERVER) return;
        this.serverRan = true;

        final int failures;
        final int checks;
        try {
            failures = ServerGameTests.runAll();
            checks = ServerGameTests.checkCount();
        } catch (Throwable t) {
            t.printStackTrace();
            System.out.println(FAIL_MARKER + ": " + t);
            exit(1);
            return;
        }

        if (failures > 0) {
            finish("server", failures, checks);
            return;
        }

        final WorldServer world = overworld();
        if (world == null) {
            // The synchronous suite already recorded this as a failure; the guard is here so the
            // worker below never sees a null world.
            finish("server", failures + 1, checks + 1);
            return;
        }

        ServerGameTests.prepareEntityProbes(world);
        ServerGameTests.preparePerfProbes(world);

        // Phase 2 needs the server tick loop to run, so it waits on a worker thread while the server
        // thread returns to ticking. This is the same split the PeripheralsPlusPlus harness uses.
        Thread worker = new Thread(new Runnable() {

            @Override
            public void run() {
                int[] result;
                try {
                    result = ServerGameTests.runDebugRainAsync(world);
                } catch (Throwable t) {
                    t.printStackTrace();
                    System.out.println(FAIL_MARKER + ": " + t);
                    exit(1);
                    return;
                }

                finish("server", failures + result[0], checks + result[1]);
            }
        }, "FWP-game-test");
        worker.setDaemon(true);
        worker.start();
    }

    /** Queues a task to run on the server thread during the next tick boundary. */
    static void runOnServerThread(Runnable task) {
        if (task != null) SERVER_THREAD_TASKS.add(task);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            Runnable task;
            while ((task = SERVER_THREAD_TASKS.poll()) != null) {
                try {
                    task.run();
                } catch (Throwable t) {
                    t.printStackTrace();
                }
            }
            PerfProbe.onTickStart();
        } else {
            PerfProbe.onTickEnd();
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!Boolean.getBoolean(ENABLE_PROPERTY) || this.clientRan) return;
        if (FMLCommonHandler.instance()
            .getSide() != Side.CLIENT) return;

        if (Boolean.getBoolean(WORLD_PROPERTY)) {
            if (!this.worldTestStarted) {
                this.worldTestStarted = true;
                ClientWorldGameTests.begin();
            }
            int[] result = ClientWorldGameTests.tick();
            if (result != null) {
                this.clientRan = true;
                finish("client-world", result[0], result[1]);
            }
            return;
        }

        if (++this.clientTicks < CLIENT_WARMUP_TICKS) return;
        this.clientRan = true;

        int[] result;
        try {
            result = ClientGameTests.runAll();
        } catch (Throwable t) {
            t.printStackTrace();
            System.out.println(FAIL_MARKER + ": " + t);
            exit(1);
            return;
        }

        finish("client", result[0], result[1]);
    }

    private static void finish(String side, int failures, int checks) {
        System.out.println("[FWP-GAMETEST] " + (checks - failures) + "/" + checks + " " + side + " checks passed");
        if (failures > 0) {
            System.out.println(FAIL_MARKER + ": " + failures + " assertion(s) failed, see above");
            exit(1);
        } else {
            System.out.println(OK_MARKER);
            exit(0);
        }
    }

    private static void exit(int status) {
        FMLCommonHandler.instance()
            .exitJava(status, false);
    }

    /**
     * Shared startup checks used by both sides. Kept here so the server and client suites assert the
     * same mod-level contracts without duplicating them.
     */
    static void checkCommon(String side, Checker checker) {
        checker.check(side + ": mod is loaded", Loader.isModLoaded(FuzziWeatherPlus.MODID));
        checker.check(side + ": mod id is stable", FuzziWeatherPlus.MODID.equals("fuzziweatherplus"));
        checker.check(side + ": version is injected", Tags.VERSION != null && !Tags.VERSION.isEmpty());
        checker.check(side + ": config loaded", Config.ownership != null && Config.writerMode != null);
        checker.check(side + ": proxy is a CommonProxy", FuzziWeatherPlus.proxy instanceof CommonProxy);
    }

    /** Tiny assertion collector shared by the server and client suites. */
    interface Checker {

        void check(String description, boolean condition);
    }

    /**
     * Resolves the overworld, or null when the server has not created it yet. Exposed for the server
     * suite; kept out of the suite itself so the failure is a normal assertion rather than an NPE.
     */
    static WorldServer overworld() {
        MinecraftServer server = MinecraftServer.getServer();
        return server == null ? null : server.worldServerForDimension(0);
    }
}
