package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.api.WeatherAPI;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientDebugWeather;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientExposureState;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientTornadoState;
import com.mrfuzzihead.fuzziweatherplus.client.weather.ClientWeatherState;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWarningSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.DebugWeather;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.PlayerExposureManager;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardSeverity;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardType;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningState;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningBranch;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningPoint;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningType;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.CloudProxyGeometry;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationShaftGeometry;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedLightning;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoProxyGeometry;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * A real client-world dry run for the debug localized-weather path:
 *
 * <ol>
 * <li>launch an integrated server world from the client;</li>
 * <li>start a debug blob on the integrated server once the player exists;</li>
 * <li>wait for the blob to sync to the client and the debug renderer to run for a few ticks;</li>
 * <li>assert the client mirror is active and the local field is present;</li>
 * <li>request a stop, wait for the clear packet, and exit.</li>
 * </ol>
 *
 * <p>
 * This exercises the network path, {@code ClientDebugWeather}, the debug renderer, and the vanilla-rain
 * cancellation mixin. It is only enabled by {@code gameTestClientWorld}.
 * </p>
 */
@SideOnly(Side.CLIENT)
public final class ClientWorldGameTests {

    private static final String FAIL = "[FWP-GAMETEST] FAIL ";
    private static final String PASS = "[FWP-GAMETEST] ok   ";
    private static final int ACTIVATION_TIMEOUT_TICKS = 600;
    private static final int RENDER_WARMUP_TICKS = 40;
    private static final int DRY_TIMEOUT_TICKS = 200;

    private static boolean begun;
    private static boolean debugStarted;
    private static boolean startedOnce;
    private static long stopAtTick;
    private static volatile boolean stopRequested;
    private static int ticks;
    private static int activeTicks;
    private static int dryTicks;
    private static boolean checksRun;
    private static boolean productionPhase;
    private static boolean debugClearChecked;
    private static int productionTicks;
    private static int productionWaitPhase;
    private static int productionWaitTicks;
    private static int[] totals;

    private ClientWorldGameTests() {}

    public static void begin() {
        if (begun) return;
        begun = true;

        Minecraft mc = Minecraft.getMinecraft();
        WorldSettings settings = new WorldSettings(
            12345L,
            WorldSettings.GameType.CREATIVE,
            true,
            false,
            WorldType.DEFAULT);
        settings.enableCommands();
        mc.launchIntegratedServer("fwp-gametest", "FWP Game Test", settings);

        FMLCommonHandler.instance()
            .bus()
            .register(new ServerDriver());
    }

    /**
     * @return a result array when the test is finished, otherwise null
     */
    public static int[] tick() {
        ticks++;
        if (totals == null) totals = new int[] { 0, 0 };

        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) {
            if (ticks > ACTIVATION_TIMEOUT_TICKS && !checksRun) {
                check("client world loaded", false, totals);
                checksRun = true;
                return totals;
            }
            return null;
        }

        if (!checksRun) {
            if (!ClientDebugWeather.isActive(mc.theWorld)) {
                if (ticks > ACTIVATION_TIMEOUT_TICKS) {
                    check("debug blob synced to the client", false, totals);
                    checksRun = true;
                }
                return null;
            }

            activeTicks++;
            if (activeTicks < RENDER_WARMUP_TICKS) return null;

            ExposureReading exposure = ClientExposureState.reading();
            if (exposure == null || exposure.getState()
                .getWetness01() < 0.01D) {
                if (activeTicks < 100) return null;
                check("client exposure state syncs in the integrated server", exposure != null, totals);
                check(
                    "debug rain raises client-synced exposure wetness in the integrated server",
                    exposure != null && exposure.getState()
                        .getWetness01() >= 0.01D,
                    totals);
            } else {
                check("client exposure state syncs in the integrated server", true, totals);
                check("debug rain raises client-synced exposure wetness in the integrated server", true, totals);
            }

            check("client world is loaded", true, totals);
            check("client player is present", true, totals);
            check("debug blob synced to the client", true, totals);
            check(
                "client local field is precipitating at the player",
                ClientDebugWeather.intensityAt(mc.theWorld, mc.thePlayer.posX, mc.thePlayer.posZ) > 0.5F,
                totals);
            check("client world has a rain strength from the server", mc.theWorld.getRainStrength(1.0F) > 0.2F, totals);
            checksRun = true;
            stopRequested = true;
            return null;
        }

        if (++dryTicks < DRY_TIMEOUT_TICKS && ClientDebugWeather.isActive(mc.theWorld)) return null;

        if (!debugClearChecked) {
            debugClearChecked = true;
            check("debug blob cleared on the client after stop", !ClientDebugWeather.isActive(mc.theWorld), totals);
        }

        if (!productionPhase) {
            productionPhase = true;
            ServerDriver.requestProduction = true;
            productionTicks = 0;
            productionWaitPhase = 0;
            productionWaitTicks = 0;
            return null;
        }

        productionTicks++;
        if (productionTicks < 50) return null;
        // Wait sequentially, without running any production check, so the production conditions do not have
        // to be true on the same tick: first the core (atmosphere/storm/supercell), then exposure, then a
        // linked tornado with nonempty proxy boxes. Each phase falls through on timeout so the full suite
        // still runs once (with failures as appropriate) instead of aborting on a single readiness condition.
        productionWaitTicks++;
        if (productionWaitPhase == 0) {
            boolean supercellReady = false;
            for (SyncedStorm storm : ClientWeatherState.field()
                .storms()) {
                if (storm.mode == StormMode.SUPERCELL) {
                    supercellReady = true;
                    break;
                }
            }
            boolean coreReady = ClientWeatherState.hasAtmosphere() && ClientWeatherState.isActive(mc.theWorld)
                && supercellReady;
            if (!coreReady && productionWaitTicks < ACTIVATION_TIMEOUT_TICKS) return null;
            productionWaitPhase = 1;
            productionWaitTicks = 0;
            return null;
        } else if (productionWaitPhase == 1) {
            ExposureReading waitExposure = ClientExposureState.reading();
            boolean exposureReady = waitExposure != null && waitExposure.getState()
                .getWetness01() >= 0.01D;
            if (!exposureReady && productionWaitTicks < ACTIVATION_TIMEOUT_TICKS) return null;
            productionWaitPhase = 2;
            productionWaitTicks = 0;
            return null;
        } else if (productionWaitPhase == 2) {
            SyncedTornado readyLinkedTornado = null;
            for (SyncedTornado candidate : ClientTornadoState.tornados()) {
                for (SyncedStorm storm : ClientWeatherState.field()
                    .storms()) {
                    if (storm.id == candidate.parentStormId) {
                        readyLinkedTornado = candidate;
                        break;
                    }
                }
                if (readyLinkedTornado != null) break;
            }
            List<CloudProxyGeometry.Box> readyTornadoBoxes = null;
            if (readyLinkedTornado != null) {
                int readyTornadoGround = mc.theWorld
                    .getHeightValue((int) Math.floor(readyLinkedTornado.x), (int) Math.floor(readyLinkedTornado.z));
                readyTornadoBoxes = TornadoProxyGeometry
                    .boxesFor(readyLinkedTornado, readyTornadoGround, Config.cloudBaseY);
            }
            boolean tornadoReady = readyLinkedTornado != null && readyTornadoBoxes != null
                && !readyTornadoBoxes.isEmpty();
            if (!tornadoReady && productionWaitTicks < ACTIVATION_TIMEOUT_TICKS) return null;
            productionWaitPhase = 3;
        }
        boolean stormReady = ClientWeatherState.isActive(mc.theWorld);

        check("production atmosphere exposes synced fronts", !ClientWeatherState.atmosphere().fronts.isEmpty(), totals);
        check("production storm synced to the client", stormReady, totals);
        boolean squall = false;
        for (SyncedStorm storm : ClientWeatherState.field()
            .storms()) {
            squall |= storm.mode == StormMode.SQUALL_LINE && storm.elongation > 1.0F;
        }
        check("production squall-line mode survives client interpolation", squall, totals);
        check(
            "production field is precipitating at the player",
            ClientWeatherState.intensityAt(mc.theWorld, mc.thePlayer.posX, mc.thePlayer.posZ) > 0.05F,
            totals);
        check(
            "production atmosphere exposes synced cold pools",
            !ClientWeatherState.atmosphere().coldPools.isEmpty(),
            totals);
        boolean cloudProxy = false;
        boolean distantShaft = false;
        for (SyncedStorm storm : ClientWeatherState.field()
            .storms()) {
            int ground = mc.theWorld.getHeightValue((int) Math.floor(storm.x), (int) Math.floor(storm.z));
            cloudProxy |= !CloudProxyGeometry.boxesFor(storm, ground)
                .isEmpty();
            // The player is inside this production storm, where local precipitation quads own the view.
            // Validate the distant-shaft rule from just outside the storm instead.
            double shaftX = storm.x - Math.sin(storm.orientation) * (storm.radius + 50.0D);
            double shaftZ = storm.z + Math.cos(storm.orientation) * (storm.radius + 50.0D);
            distantShaft |= PrecipitationShaftGeometry.isVisible(storm, shaftX, shaftZ);
        }
        check("production cloud proxies have readable geometry", cloudProxy, totals);
        check("production distant precipitation shaft is visible", distantShaft, totals);
        check("production atmosphere exposes wind samples", !ClientWeatherState.atmosphere().winds.isEmpty(), totals);
        WeatherForecast forecast = WeatherAPI.forecastAt(mc.theWorld, mc.thePlayer.posX, mc.thePlayer.posZ);
        check(
            "client forecast API returns a finite awareness result",
            forecast.basis != ForecastBasis.UNKNOWN && Double.isFinite(forecast.rangeBlocks),
            totals);
        ExposureReading productionExposure = ClientExposureState.reading();
        if (productionExposure == null || productionExposure.getState()
            .getWetness01() < 0.01D) {
            System.out.println(
                "[FWP-GAMETEST] info production exposure data=" + (productionExposure != null)
                    + (productionExposure == null ? ""
                        : " wet=" + productionExposure.getState()
                            .getWetness01()
                            + " precip="
                            + productionExposure.getPrecipitationIntensity01()
                            + " shelter="
                            + productionExposure.getShelterClass()
                            + " air="
                            + productionExposure.getAirTemperatureCelsius()
                            + " wind="
                            + productionExposure.getExposedWindMps()));
            check(
                "production runtime storm raises client-synced exposure wetness",
                productionExposure != null && productionExposure.getState()
                    .getWetness01() >= 0.01D,
                totals);
        } else {
            check("production runtime storm raises client-synced exposure wetness", true, totals);
        }
        SyncedStorm supercell = null;
        for (SyncedStorm storm : ClientWeatherState.field()
            .storms()) {
            if (storm.mode == StormMode.SUPERCELL) {
                supercell = storm;
                break;
            }
        }
        check(
            "production supercell mode survives client interpolation with finite bounded supercell fields",
            supercell != null && supercell.moverHand != null
                && supercell.mesocycloneStage != null
                && Float.isFinite(supercell.updraftRotation01)
                && supercell.updraftRotation01 >= 0.0F
                && supercell.updraftRotation01 <= 1.0F
                && Float.isFinite(supercell.mesocycloneRadiusMeters)
                && supercell.mesocycloneRadiusMeters >= 0.0F
                && Float.isFinite(supercell.occlusion01)
                && supercell.occlusion01 >= 0.0F
                && supercell.occlusion01 <= 1.0F
                && Float.isFinite(supercell.hookEcho01)
                && supercell.hookEcho01 >= 0.0F
                && supercell.hookEcho01 <= 1.0F
                && Float.isFinite(supercell.rfdNotch01)
                && supercell.rfdNotch01 >= 0.0F
                && supercell.rfdNotch01 <= 1.0F
                && Float.isFinite(supercell.wallCloud01)
                && supercell.wallCloud01 >= 0.0F
                && supercell.wallCloud01 <= 1.0F
                && Float.isFinite(supercell.inflow01)
                && supercell.inflow01 >= 0.0F
                && supercell.inflow01 <= 1.0F
                && Float.isFinite(supercell.outflow01)
                && supercell.outflow01 >= 0.0F
                && supercell.outflow01 <= 1.0F
                && Float.isFinite(supercell.overshootingTop01)
                && supercell.overshootingTop01 >= 0.0F
                && supercell.overshootingTop01 <= 1.0F,
            totals);
        if (supercell != null) {
            int supercellGround = mc.theWorld
                .getHeightValue((int) Math.floor(supercell.x), (int) Math.floor(supercell.z));
            List<CloudProxyGeometry.Box> supercellBoxes = CloudProxyGeometry.boxesFor(supercell, supercellGround);
            check(
                "production supercell cloud proxies have readable geometry",
                !supercellBoxes.isEmpty() && supercellBoxes.size() <= CloudProxyGeometry.MAX_BOXES,
                totals);
        } else {
            check("production supercell cloud proxies have readable geometry", false, totals);
        }
        List<SyncedTornado> clientTornados = ClientTornadoState.tornados();
        SyncedTornado linkedTornado = null;
        for (SyncedTornado candidate : clientTornados) {
            for (SyncedStorm storm : ClientWeatherState.field()
                .storms()) {
                if (storm.id == candidate.parentStormId) {
                    linkedTornado = candidate;
                    break;
                }
            }
            if (linkedTornado != null) break;
        }
        List<CloudProxyGeometry.Box> tornadoBoxes = null;
        if (linkedTornado != null) {
            int tornadoGround = mc.theWorld
                .getHeightValue((int) Math.floor(linkedTornado.x), (int) Math.floor(linkedTornado.z));
            tornadoBoxes = TornadoProxyGeometry.boxesFor(linkedTornado, tornadoGround, Config.cloudBaseY);
        }
        check("production tornado synced to the client", !clientTornados.isEmpty(), totals);
        boolean linkedTornadoOk = linkedTornado != null && linkedTornado.stage != null
            && linkedTornado.efProxy != null
            && Float.isFinite(linkedTornado.strength01)
            && linkedTornado.strength01 >= 0.0F
            && linkedTornado.strength01 <= 1.0F
            && Float.isFinite(linkedTornado.condensation01)
            && linkedTornado.condensation01 >= 0.0F
            && linkedTornado.condensation01 <= 1.0F
            && Float.isFinite(linkedTornado.radiusMeters)
            && linkedTornado.radiusMeters >= 0.0F
            && Float.isFinite(linkedTornado.heightMeters)
            && linkedTornado.heightMeters >= 0.0F
            && Float.isFinite(linkedTornado.windMps)
            && linkedTornado.windMps >= 0.0F
            && Float.isFinite(linkedTornado.peakWindMps)
            && linkedTornado.peakWindMps >= 0.0F;
        check("production tornado is linked to a synced storm with finite bounded fields", linkedTornadoOk, totals);
        boolean tornadoBoxesOk = tornadoBoxes != null && !tornadoBoxes.isEmpty()
            && tornadoBoxes.size() <= TornadoProxyGeometry.MAX_BOXES;
        if (tornadoBoxesOk) {
            for (CloudProxyGeometry.Box box : tornadoBoxes) {
                tornadoBoxesOk &= Double.isFinite(box.x) && Double.isFinite(box.y)
                    && Double.isFinite(box.z)
                    && Double.isFinite(box.sizeX)
                    && box.sizeX > 0.0D
                    && Double.isFinite(box.sizeY)
                    && box.sizeY > 0.0D
                    && Double.isFinite(box.sizeZ)
                    && box.sizeZ > 0.0D;
            }
        }
        check("production tornado proxy geometry has readable boxes", tornadoBoxesOk, totals);
        int warningDimension = mc.theWorld.provider.dimensionId;
        WarningAlert warning = new WarningAlert(
            91L,
            HazardType.TORNADO,
            HazardSeverity.SEVERE,
            WarningState.ISSUED,
            0.82D,
            mc.thePlayer.posX,
            mc.thePlayer.posZ,
            200.0D,
            null,
            null,
            1.0D,
            1.0D,
            3600.0D,
            true,
            9L,
            7L,
            -1L,
            0,
            "Observed tornado warning.");
        ObservedHazard hazard = new ObservedHazard(
            92L,
            HazardType.DOWNBURST_WIND,
            HazardSeverity.SEVERE,
            0.75D,
            mc.thePlayer.posX,
            mc.thePlayer.posZ,
            mc.thePlayer.posX - 20.0D,
            mc.thePlayer.posZ,
            mc.thePlayer.posX + 20.0D,
            mc.thePlayer.posZ,
            60.0D,
            40.0D,
            90.0D,
            1.0D,
            2.0D,
            300.0D,
            true,
            7L,
            -1L);
        ClientWeatherState
            .handle(MessageWarningSync.snapshot(warningDimension, 0.0D, Arrays.asList(warning), Arrays.asList(hazard)));
        check(
            "client warning sync stores active warnings and hazards",
            ClientWeatherState.activeWarnings()
                .size() == 1
                && ClientWeatherState.activeWarnings(warningDimension)
                    .size() == 1
                && ClientWeatherState.activeHazards(warningDimension)
                    .size() == 1,
            totals);
        check(
            "client debug warning visibility exposes synced observed warnings",
            ClientWeatherState.debugWarningLines(warningDimension)
                .size() == 1 && ClientWeatherState.debugWarningLines(warningDimension)
                    .get(0)
                    .contains("TORNADO"),
            totals);
        ClientWeatherState.handle(MessageWarningSync.clear(warningDimension));
        check(
            "client warning clear packet removes stored warnings and hazards",
            ClientWeatherState.activeWarnings()
                .isEmpty()
                && ClientWeatherState.activeHazards()
                    .isEmpty(),
            totals);
        SyncedStorm electrifiedStorm = new SyncedStorm(
            501L,
            mc.thePlayer.posX,
            mc.thePlayer.posZ,
            120.0D,
            0.85F,
            PrecipitationType.RAIN,
            StormMode.SUPERCELL,
            0.4F,
            1.0F,
            0.0F,
            LifecycleStage.MATURE,
            0.0D,
            0.0D,
            400.0D,
            0.8F,
            true,
            0.5F,
            0.1F,
            0.0F,
            0.0D,
            0.0D,
            MoverHand.RIGHT,
            StormRotation.Stage.MATURE,
            0.75F,
            260.0F,
            0.0F,
            0.0F,
            0.3F,
            0.2F,
            0.4F,
            0.5F,
            0.4F,
            0.2F,
            0.3F,
            true,
            0.82F,
            0.61F,
            0.5F);
        SyncedLightning syncedLightning = new SyncedLightning(
            601L,
            501L,
            LightningType.INTRA_CLOUD,
            mc.thePlayer.posX,
            mc.thePlayer.posZ,
            0.9D,
            0.0D,
            mc.thePlayer.posX - 20.0D,
            mc.thePlayer.posZ,
            0.2D,
            mc.thePlayer.posX + 20.0D,
            mc.thePlayer.posZ + 10.0D,
            0.8D,
            Arrays.asList(
                new LightningPoint(mc.thePlayer.posX - 20.0D, mc.thePlayer.posZ, 0.2D),
                new LightningPoint(mc.thePlayer.posX, mc.thePlayer.posZ + 5.0D, 0.5D),
                new LightningPoint(mc.thePlayer.posX + 20.0D, mc.thePlayer.posZ + 10.0D, 0.8D)),
            Collections.singletonList(
                new LightningBranch(
                    Arrays.asList(
                        new LightningPoint(mc.thePlayer.posX, mc.thePlayer.posZ + 5.0D, 0.5D),
                        new LightningPoint(mc.thePlayer.posX + 6.0D, mc.thePlayer.posZ + 8.0D, 0.6D)))));
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                mc.theWorld.provider.dimensionId,
                0.55F,
                Collections.singletonList(electrifiedStorm),
                SyncedAtmosphere.empty(),
                Collections.singletonList(syncedLightning)));
        ClientWeatherState.tick();
        check(
            "client sync broadcasts thunder across an electrified storm radius and accepts detailed lightning geometry",
            ClientWeatherState
                .thunderStrengthAt(mc.theWorld.provider.dimensionId, mc.thePlayer.posX + 60.0D, mc.thePlayer.posZ)
                == 1.0F
                && ClientWeatherState.lightning()
                    .size() == 1
                && ClientWeatherState.lightning()
                    .get(0).type == LightningType.INTRA_CLOUD
                && ClientWeatherState.lightning()
                    .get(0).channel.size() == 3
                && ClientWeatherState.lightning()
                    .get(0).branches.size() == 1,
            totals);
        ClientWeatherState.handle(
            new MessageWeatherSync(
                MessageWeatherSync.CLEAR,
                mc.theWorld.provider.dimensionId,
                0.55F,
                Collections.<SyncedStorm>emptyList()));
        check(
            "client weather clear removes electrified thunder and lightning geometry",
            ClientWeatherState.thunderStrengthAt(mc.theWorld.provider.dimensionId, mc.thePlayer.posX, mc.thePlayer.posZ)
                == 0.0F
                && ClientWeatherState.lightning()
                    .isEmpty(),
            totals);
        ServerDriver.requestClear = true;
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

    /** Runs on the integrated server thread. */
    public static final class ServerDriver {

        private static boolean requestProduction;
        private static boolean requestClear;
        private static boolean productionStarted;

        public ServerDriver() {}

        @SubscribeEvent
        public void onServerTick(TickEvent.ServerTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            IntegratedServer server = Minecraft.getMinecraft()
                .getIntegratedServer();
            if (server == null) return;
            WorldServer world = server.worldServerForDimension(0);
            if (world == null) return;

            if (!debugStarted && !startedOnce) {
                if (world.playerEntities.isEmpty()) return;
                EntityPlayer player = world.playerEntities.get(0);
                DebugWeather.start(world, player.posX, player.posZ, 64.0D, 1.0F, false);
                debugStarted = true;
                startedOnce = true;
                stopAtTick = world.getTotalWorldTime() + 120L;
                System.out.println("[FWP-GAMETEST] info server debug start at tick " + world.getTotalWorldTime());
                return;
            }

            if (debugStarted && (stopRequested || world.getTotalWorldTime() >= stopAtTick)) {
                System.out.println(
                    "[FWP-GAMETEST] info server debug stop at tick " + world.getTotalWorldTime()
                        + " requested="
                        + stopRequested);
                DebugWeather.stop(world);
                debugStarted = false;
                stopRequested = false;
            }

            if (requestProduction && !productionStarted && !world.playerEntities.isEmpty()) {
                ServerWeatherRuntime runtime = WeatherRuntimeManager.ensureRuntime(world);
                if (runtime != null) {
                    EntityPlayer player = world.playerEntities.get(0);
                    runtime.spawnTestStorm(StormMode.SQUALL_LINE, player.posX, player.posZ);
                    // Separated so it does not merge with the squall; still inside the sync range.
                    Storm supercell = runtime.spawnTestStorm(StormMode.SUPERCELL, player.posX + 1200.0D, player.posZ);
                    if (supercell != null) {
                        Tornado tornado = runtime.simulation()
                            .spawnTestTornado(supercell);
                        if (tornado == null) {
                            System.out.println(
                                "[FWP-GAMETEST] info spawnTestTornado returned null for supercell " + supercell.id());
                        }
                    }
                    PlayerExposureManager.clearPlayer(player, true);
                    productionStarted = true;
                    requestProduction = false;
                }
            }
            if (requestClear) {
                requestClear = false;
                ServerWeatherRuntime runtime = WeatherRuntimeManager.runtime(world);
                if (runtime != null) runtime.clearWeather();
            }
        }
    }
}
