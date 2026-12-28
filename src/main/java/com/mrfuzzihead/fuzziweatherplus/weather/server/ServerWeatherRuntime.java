package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldInfo;

import com.mrfuzzihead.fuzziweatherplus.CommonProxy;
import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMass;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassType;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPool;
import com.mrfuzzihead.fuzziweatherplus.climate.ConvectiveDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.SinusoidalWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.domain.ChunkAwareClimateDomainAdapter;
import com.mrfuzzihead.fuzziweatherplus.climate.domain.ClimateDomainConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.domain.ClimateDomainId;
import com.mrfuzzihead.fuzziweatherplus.climate.domain.ClimateDomainManager;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridColumnSample;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSyncConfig;
import com.mrfuzzihead.fuzziweatherplus.network.MessageGridSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageTornadoSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWarningSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherWriteBridge;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationSummary;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.ClimateStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.GridSyncPayloadBuilder;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedGrid;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedLightning;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TruthMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TruthSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherField;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherTruthProjection;

/**
 * Server adapter for one dimension. It drives the same pure-core {@link AtmosphericRuntime} that the M2 tests use, so
 * fronts, pressure, moisture, wind, cold pools, storms and convective diagnostics share one clock and one sample.
 */
public final class ServerWeatherRuntime {

    private static final int SAVE_INTERVAL_TICKS = 200;
    private static final int SAVE_INTERVAL_MASK = SAVE_INTERVAL_TICKS - 1;
    private static final int SYNC_INTERVAL_TICKS = 10;
    private static final int WIND_SAMPLE_SPACING = 256;

    private final WorldServer world;
    private final AtmosphericRuntime atmosphere;
    private final ClimateStormEnvironment environment;
    private ClimateDomainManager climateDomainManager;
    private ChunkAwareClimateDomainAdapter climateDomainAdapter;
    private final WeatherSimulation simulation;
    private final WeatherSavedData savedData;
    private final List<WeatherObserver> observerBuffer = new ArrayList<WeatherObserver>();
    private final Map<String, WeatherSnapshot> snapshotCache = new LinkedHashMap<String, WeatherSnapshot>();
    private final Set<Long> vanillaLightningIds = new LinkedHashSet<Long>();
    private WeatherMonitorRuntime monitors;
    private int ticksSinceSave;
    private int ticksSinceSync;
    private long lastTickNanos;
    private long serverTickCounter;
    private final Map<Integer, Long> gridSyncNextTick = new LinkedHashMap<Integer, Long>();
    private final Map<Integer, Long> gridSyncLastSentTick = new LinkedHashMap<Integer, Long>();
    private long gridSyncSequence;
    private long gridSyncSent;
    private int gridSyncCellsLast;
    private int gridSyncModeLast;
    private boolean gridSyncTruncatedLast;
    private final Map<Integer, Map<Integer, SyncedGrid.Cell>> gridSyncPrevious = new LinkedHashMap<Integer, Map<Integer, SyncedGrid.Cell>>();

    public ServerWeatherRuntime(WorldServer world) {
        this(world, null);
    }

    public ServerWeatherRuntime(WorldServer world, WeatherSavedData savedData) {
        this.world = world;
        this.savedData = savedData;
        SimulationConfig config = Config.simulationConfig();
        ClimateConfig climateConfig = Config.climateConfig();
        AtmosphereGridConfig gridConfig = Config.gridConfig();
        long seed = world.getSeed() ^ (0x9E3779B97F4A7C15L * (world.provider.dimensionId + 1L));
        this.atmosphere = AtmosphericRuntime.builder(seed, new WorldClimateSource(world), climateConfig, config)
            .mode(Config.climateMode())
            .baseWind(new SinusoidalWindSource())
            .jetStream(Config.jetStreamConfig())
            .gridConfig(gridConfig)
            .boundaryConfig(Config.boundaryConfig())
            .surfaceConfig(Config.surfaceConfig())
            .terrainConfig(Config.terrainConfig())
            .microphysicsConfig(Config.microphysicsConfig())
            .synopticDynamicsConfig(Config.synopticDynamicsConfig())
            .conservationConfig(Config.conservationConfig())
            .resolvedConvectionConfig(Config.resolvedConvectionConfig())
            .stormFidelityConfig(Config.stormFidelityConfig())
            .stormClimatologyConfig(Config.stormClimatologyConfig())
            .climateRegimeConfig(Config.climateRegimeConfig())
            .oceanMemoryConfig(Config.oceanMemoryConfig())
            .hydrologyConfig(Config.hydrologyConfig())
            .lightningConfig(Config.lightningConfig())
            .lightningTargetProvider(new WorldLightningTargetProvider(world))
            .surfaceProvider(new WorldSurfaceProvider(world))
            .gridOrigin(
                world.getWorldInfo()
                    .getSpawnX() - gridConfig.extentMetersX() * 0.5D,
                world.getWorldInfo()
                    .getSpawnZ() - gridConfig.extentMetersZ() * 0.5D)
            // The adapter uses a coarser moisture lattice than the pure-core lab; it still covers the local
            // simulation area but keeps the server tick budget bounded.
            .moistureGrid(-2048.0D, -2048.0D, 64, 64, 64.0D, 0.5D, 0.25D)
            .build();
        this.environment = atmosphere.stormClimate();
        this.simulation = atmosphere.simulation();
        initializeClimateDomainAdapter();
        seedSynopticFields();
        resetMonitors();
        if (savedData != null) {
            restoreSavedState(savedData);
        }
    }

    private void initializeClimateDomainAdapter() {
        ClimateDomainConfig domainConfig = Config.climateDomainConfig();
        if (!domainConfig.enabled) {
            this.climateDomainManager = null;
            this.climateDomainAdapter = null;
            return;
        }
        this.climateDomainManager = new ClimateDomainManager(domainConfig);
        ClimateDomainId id = ClimateDomainId.of(world.provider.dimensionId);
        ClimateSource edge = new ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double timeSeconds) {
                return atmosphere.climate()
                    .sample(x, z, Math.round(atmosphere.timeSeconds() * 20.0D));
            }
        };
        ClimateSource local = new ClimateSource() {

            @Override
            public ClimateSample sample(double x, double z, double timeSeconds) {
                return atmosphere.sample(x, z);
            }
        };
        climateDomainManager.registerDomain(id, edge);
        double centerX = world.getWorldInfo()
            .getSpawnX();
        double centerZ = world.getWorldInfo()
            .getSpawnZ();
        double localRadius = Math.max(
            512.0D,
            atmosphere.gridConfig()
                .extentMetersX() * 0.5D);
        climateDomainManager.addRegion(id, 1L, centerX, centerZ, localRadius, local, true);
        climateDomainManager.addRegion(id, 2L, centerX + localRadius + 1024.0D, centerZ, localRadius, local, false);
        this.climateDomainAdapter = new ChunkAwareClimateDomainAdapter(
            domainConfig,
            climateDomainManager,
            id,
            new WorldChunkQuery(world));
    }

    /** Interface alias to avoid importing climate source internals into server field declarations. */
    private interface ClimateSource extends ClimateDomainManager.ClimateSource {
    }

    public synchronized ChunkAwareClimateDomainAdapter climateDomainAdapter() {
        return climateDomainAdapter;
    }

    private void resetMonitors() {
        this.monitors = new WeatherMonitorRuntime(
            Config.hazardConfig(),
            Config.warningConfig(),
            Config.verificationConfig(),
            Config.ensembleForecastConfig(),
            Config.assimilationConfig(),
            Config.returnPeriodConfig(),
            Config.predictiveWarningConfig(),
            world.getSeed());
    }

    private void restoreSavedState(WeatherSavedData data) {
        AtmosphericSnapshot full = data.atmosphericSnapshot();
        boolean restored = false;
        if (full != null) {
            try {
                atmosphere.restore(full);
                restored = true;
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn(
                    "Could not restore full atmosphere snapshot for dimension {}; trying legacy snapshot",
                    world.provider.dimensionId,
                    e);
            }
        }
        if (!restored && data.snapshot() != null) {
            try {
                atmosphere.restoreSimulation(data.snapshot());
                restored = true;
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn(
                    "Could not restore weather runtime for dimension {}; starting dry",
                    world.provider.dimensionId,
                    e);
            }
        }
        if (!restored) seedSynopticFields();
        if (data.hazardSnapshot() != null) {
            try {
                monitors.restoreHazards(data.hazardSnapshot());
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn(
                    "Could not restore hazard snapshot for dimension {}; starting with empty hazards",
                    world.provider.dimensionId,
                    e);
            }
        }
        if (data.warningSnapshot() != null) {
            try {
                monitors.restoreWarnings(data.warningSnapshot());
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn(
                    "Could not restore warning snapshot for dimension {}; starting with empty warnings",
                    world.provider.dimensionId,
                    e);
            }
        }
        if (data.verificationSnapshot() != null) {
            try {
                monitors.restoreVerification(data.verificationSnapshot());
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn(
                    "Could not restore verification snapshot for dimension {}; starting with empty verification",
                    world.provider.dimensionId,
                    e);
            }
        }
        if (data.m63eSnapshot() != null) {
            try {
                monitors.restoreM63e(data.m63eSnapshot());
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn(
                    "Could not restore M6.3e forecast/assimilation snapshot for dimension {}; starting neutral",
                    world.provider.dimensionId,
                    e);
            }
        }
    }

    /**
     * Seeds a small, deterministic synoptic stage so the first playable session already has a boundary and pressure
     * couplet to observe. The fields then move on their own; this is not a scripted weather event.
     */
    private void seedSynopticFields() {
        if (!atmosphere.airMasses()
            .masses()
            .isEmpty()) return;
        double centerX = world.getWorldInfo()
            .getSpawnX();
        double centerZ = world.getWorldInfo()
            .getSpawnZ();
        atmosphere
            .addAirMass(new AirMass(1L, AirMassType.POLAR_CONTINENTAL, centerX - 300.0D, centerZ, 700.0D, 2.0D, 0.0D));
        atmosphere
            .addAirMass(new AirMass(2L, AirMassType.TROPICAL_MARITIME, centerX + 300.0D, centerZ, 700.0D, -2.0D, 0.0D));
        atmosphere.addPressureSystem(
            new PressureSystem(1L, PressureKind.HIGH, centerX - 700.0D, centerZ + 500.0D, 1500.0D, 7.0D, 0.4D, 0.0D));
        atmosphere.addPressureSystem(
            new PressureSystem(2L, PressureKind.LOW, centerX + 700.0D, centerZ - 500.0D, 1500.0D, -9.0D, -0.4D, 0.0D));
    }

    public synchronized void tick() {
        tick(observersFromPlayers());
    }

    /** Test/manual entry point: run one server tick with explicit observer positions. */
    public synchronized void tick(List<WeatherObserver> observers) {
        if (observers != observerBuffer) {
            observerBuffer.clear();
            if (observers != null) observerBuffer.addAll(observers);
        }
        long tickStart = System.nanoTime();
        serverTickCounter++;
        if (climateDomainAdapter != null) climateDomainAdapter.beginStep();
        atmosphere.advance(
            simulation.config()
                .secondsPerTick(),
            observers);
        TruthMode mode = Config.isProjectionAnySystem() ? TruthMode.ANY_ACTIVE_SYSTEM
            : TruthMode.ANY_ACTIVE_NEAR_OBSERVER;
        monitors.tick(atmosphere, observers, Config.forecastHorizonSeconds);
        processVanillaLightning();
        TruthSnapshot projected = WeatherTruthProjection.project(simulation.field(), observers, mode);
        TruthSnapshot truth = withLightning(projected, observers);
        apply(truth);
        lastTickNanos = System.nanoTime() - tickStart;
        if (savedData != null && (++ticksSinceSave & SAVE_INTERVAL_MASK) == 0) {
            save();
        }
        if (++ticksSinceSync >= SYNC_INTERVAL_TICKS) {
            ticksSinceSync = 0;
            syncClients();
        }
    }

    private TruthSnapshot withLightning(TruthSnapshot projected, List<WeatherObserver> observers) {
        if (!Config.enableLightning) return projected;
        double strength = 0.0D;
        double now = simulation.timeSeconds();
        if (observers != null) {
            for (Storm storm : simulation.field()
                .storms()) {
                if (!storm.active() || !storm.simulated() || !storm.isElectrified()) continue;
                double radius = Math.max(1.0D, storm.radiusMeters());
                for (WeatherObserver observer : observers) {
                    double dx = observer.x - storm.x();
                    double dz = observer.z - storm.z();
                    if (dx * dx + dz * dz <= radius * radius) {
                        strength = 1.0D;
                        break;
                    }
                }
                if (strength >= 1.0D) break;
            }
        }
        if (strength < 1.0D && observers != null) {
            for (LightningStrike strike : simulation.lightningStrikes()) {
                if (!strike.isVisibleAt(now)) continue;
                for (WeatherObserver observer : observers) {
                    double dx = observer.x - strike.x;
                    double dz = observer.z - strike.z;
                    if (dx * dx + dz * dz <= 768.0D * 768.0D) {
                        strength = Math.max(strength, strike.power);
                        break;
                    }
                }
            }
        }
        if (strength <= 0.0D) return projected;
        return new TruthSnapshot(projected.raining, true, projected.rainStrength, strength, projected.dominantStormId);
    }

    private void processVanillaLightning() {
        if (!Config.enableLightning || !Config.lightningGameplayEffects) return;
        double now = simulation.timeSeconds();
        Set<Long> current = new LinkedHashSet<Long>();
        for (LightningStrike strike : simulation.lightningStrikes()) {
            if (!strike.isVisibleAt(now)) continue;
            current.add(Long.valueOf(strike.id));
            if (strike.id <= 0L || vanillaLightningIds.contains(Long.valueOf(strike.id))) continue;
            if (!strike.isCloudToGround()) continue;
            if (spawnVanillaLightning(strike)) {
                vanillaLightningIds.add(Long.valueOf(strike.id));
            }
        }
        vanillaLightningIds.retainAll(current);
    }

    private boolean spawnVanillaLightning(LightningStrike strike) {
        if (world == null || world.isRemote || strike == null || !strike.isCloudToGround()) return false;
        double x = strike.endX;
        double z = strike.endZ;
        int blockX = net.minecraft.util.MathHelper.floor_double(x);
        int blockZ = net.minecraft.util.MathHelper.floor_double(z);
        if (!world.blockExists(blockX, 0, blockZ)) return false;
        int y = world.getPrecipitationHeight(blockX, blockZ);
        try {
            EntityLightningBolt bolt = new EntityLightningBolt(world, x, y, z);
            return world.addWeatherEffect(bolt);
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Could not spawn vanilla lightning at {},{};", blockX, blockZ, e);
            return false;
        }
    }

    private void syncClients() {
        pruneGridSyncPlayers();
        if (CommonProxy.NETWORK == null || world.playerEntities.isEmpty()) return;
        List<SyncedStorm> storms = new ArrayList<SyncedStorm>();
        for (Storm storm : simulation.field()
            .storms()) {
            if (!storm.active()) continue;
            StormRotation rotation = storm.rotation();
            MoverHand moverHand = storm.moverHand();
            if (rotation == null) rotation = StormRotation.dormant();
            if (moverHand == null) moverHand = MoverHand.NONE;
            storms.add(
                new SyncedStorm(
                    storm.id(),
                    storm.x(),
                    storm.z(),
                    storm.radiusMeters(),
                    (float) storm.intensity(),
                    storm.precipitationType(),
                    storm.mode(),
                    (float) storm.hailIntensity(),
                    (float) storm.elongation(),
                    (float) storm.orientationRadians(),
                    storm.stage(),
                    storm.vxBlocksPerSecond(),
                    storm.vzBlocksPerSecond(),
                    storm.remainingSeconds(),
                    (float) Math.max(storm.intensity(), storm.hailIntensity()),
                    storm.simulated(),
                    (float) storm.organization01(),
                    (float) storm.bowApex01(),
                    (float) storm.rearInflowNotch01(),
                    storm.windSwathLengthMeters(),
                    storm.windSwathPeakMps(),
                    moverHand,
                    rotation.stage(),
                    (float) rotation.updraftRotation01(),
                    (float) rotation.mesocycloneRadiusMeters(),
                    (float) rotation.tiltX(),
                    (float) rotation.tiltZ(),
                    (float) rotation.occlusion01(),
                    (float) rotation.rfdNotch01(),
                    (float) rotation.hookEcho01(),
                    (float) rotation.wallCloud01(),
                    (float) rotation.inflow01(),
                    (float) rotation.outflow01(),
                    (float) rotation.overshootingTop01(),
                    storm.isElectrified(),
                    (float) storm.electrificationCharge01(),
                    (float) storm.chargeSeparation01(),
                    (float) storm.lightningFlashRatePerSecond(),
                    storm.supercellSubtype(),
                    (float) storm.anvil01(),
                    (float) storm.coldPoolCoupling01(),
                    (float) storm.precipitationEfficiency01(),
                    (float) storm.hailSizeMm()));
        }
        SyncedAtmosphere syncedAtmosphere = buildSyncedAtmosphere();
        List<SyncedTornado> tornados = new ArrayList<SyncedTornado>();
        for (Tornado tornado : simulation.tornados()) {
            if (tornado == null || tornado.finished()) continue;
            tornados.add(
                new SyncedTornado(
                    tornado.id(),
                    tornado.parentStormId(),
                    tornado.x(),
                    tornado.z(),
                    tornado.vxBlocksPerSecond(),
                    tornado.vzBlocksPerSecond(),
                    tornado.ageSeconds(),
                    tornado.stage(),
                    (float) tornado.strength(),
                    (float) tornado.radiusMeters(),
                    (float) tornado.heightMeters(),
                    (float) tornado.tiltX(),
                    (float) tornado.tiltZ(),
                    (float) tornado.condensation01(),
                    (float) tornado.windMps(),
                    (float) tornado.peakWindMps(),
                    tornado.intensity(),
                    tornado.simulated(),
                    tornado.cycleIndex(),
                    (float) tornado.occlusion01(),
                    (float) tornado.vortexCoreRadiusMeters(),
                    (float) tornado.debrisCloudRadiusMeters()));
        }
        List<SyncedLightning> lightning = new ArrayList<SyncedLightning>();
        if (Config.enableLightning) {
            List<LightningStrike> strikes = simulation.lightningStrikes();
            int start = Math.max(0, strikes.size() - MessageWeatherSync.MAX_LIGHTNING);
            for (int i = start; i < strikes.size(); i++) {
                LightningStrike strike = strikes.get(i);
                if (!strike.isVisibleAt(simulation.timeSeconds())) continue;
                SyncedLightning synced = SyncedLightning.fromStrike(strike);
                if (synced != null) lightning.add(synced);
            }
        }
        for (EntityPlayer player : world.playerEntities) {
            if (!(player instanceof EntityPlayerMP)) continue;
            List<SyncedStorm> visibleStorms = new ArrayList<SyncedStorm>();
            for (SyncedStorm storm : storms) {
                double dx = storm.x - player.posX;
                double dz = storm.z - player.posZ;
                if (dx * dx + dz * dz <= Config.awarenessRangeBlocks * Config.awarenessRangeBlocks) {
                    visibleStorms.add(storm);
                }
            }
            List<SyncedLightning> visibleLightning = new ArrayList<SyncedLightning>();
            for (SyncedLightning strike : lightning) {
                if (vanillaLightningIds.contains(Long.valueOf(strike.id))) {
                    double dx = strike.x - player.posX;
                    double dz = strike.z - player.posZ;
                    if (dx * dx + dz * dz <= 512.0D * 512.0D) continue;
                }
                visibleLightning.add(strike);
            }
            MessageWeatherSync message = new MessageWeatherSync(
                MessageWeatherSync.SNAPSHOT,
                world.provider.dimensionId,
                (float) simulation.config()
                    .coreFraction(),
                visibleStorms,
                syncedAtmosphere,
                visibleLightning);
            CommonProxy.NETWORK.sendTo(message, (EntityPlayerMP) player);
            List<SyncedTornado> visibleTornados = new ArrayList<SyncedTornado>();
            double tornadoRange = Config.awarenessRangeBlocks;
            for (SyncedTornado tornado : tornados) {
                double dx = tornado.x - player.posX;
                double dz = tornado.z - player.posZ;
                if (dx * dx + dz * dz <= tornadoRange * tornadoRange) {
                    visibleTornados.add(tornado);
                }
            }
            MessageTornadoSync tornadoMessage = MessageTornadoSync
                .snapshot(world.provider.dimensionId, visibleTornados);
            CommonProxy.NETWORK.sendTo(tornadoMessage, (EntityPlayerMP) player);
            if (monitors.hazardsEnabled() || monitors.warningsEnabled()) {
                double now = simulation.timeSeconds();
                List<WarningAlert> visibleWarnings = new ArrayList<WarningAlert>();
                if (monitors.warningsEnabled()) {
                    for (WarningAlert warning : monitors.activeWarnings()) {
                        if (warningVisibleTo(warning, player.posX, player.posZ)) {
                            visibleWarnings.add(warning);
                            if (visibleWarnings.size() >= MessageWarningSync.MAX_WARNINGS) break;
                        }
                    }
                }
                List<ObservedHazard> visibleHazards = new ArrayList<ObservedHazard>();
                if (monitors.hazardsEnabled()) {
                    for (ObservedHazard hazard : monitors.activeHazards()) {
                        if (hazardVisibleTo(hazard, player.posX, player.posZ)) {
                            visibleHazards.add(hazard);
                            if (visibleHazards.size() >= MessageWarningSync.MAX_HAZARDS) break;
                        }
                    }
                }
                CommonProxy.NETWORK.sendTo(
                    MessageWarningSync.snapshot(world.provider.dimensionId, now, visibleWarnings, visibleHazards),
                    (EntityPlayerMP) player);
            }
            if (Config.gridSyncConfig().enabled) {
                sendGridSync((EntityPlayerMP) player, Config.gridSyncConfig());
            }
        }
        pruneGridSyncPlayers();
        if (!Config.gridSyncConfig().enabled) {
            gridSyncPrevious.clear();
            gridSyncNextTick.clear();
            gridSyncLastSentTick.clear();
        }
    }

    private void pruneGridSyncPlayers() {
        java.util.Set<Integer> online = new LinkedHashSet<Integer>();
        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP) online.add(Integer.valueOf(player.getEntityId()));
        }
        gridSyncPrevious.keySet()
            .retainAll(online);
        gridSyncNextTick.keySet()
            .retainAll(online);
        gridSyncLastSentTick.keySet()
            .retainAll(online);
    }

    private void sendGridSync(EntityPlayerMP player, GridSyncConfig config) {
        if (atmosphere.grid() == null || !atmosphere.grid()
            .isInitialized()) return;
        Integer playerKey = Integer.valueOf(player.getEntityId());
        Long due = gridSyncNextTick.get(playerKey);
        if (due != null && serverTickCounter < due.longValue()) return;
        int interval = Math.max(10, config.intervalTicks);
        gridSyncNextTick.put(playerKey, Long.valueOf(serverTickCounter + interval));
        Long lastSent = gridSyncLastSentTick.get(playerKey);
        boolean staleBaseline = lastSent == null || serverTickCounter - lastSent.longValue() > interval * 2L;
        com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGrid grid = atmosphere.grid();
        com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig gc = grid.config();
        List<SyncedGrid.Cell> cells = new ArrayList<SyncedGrid.Cell>();
        for (int j = 0; j < gc.heightCells; j++) {
            for (int i = 0; i < gc.widthCells; i++) {
                double x = grid.originX() + (i + 0.5D) * gc.cellSizeMeters;
                double z = grid.originZ() + (j + 0.5D) * gc.cellSizeMeters;
                GridColumnSample sample = grid.sampleColumn(x, z);
                cells.add(
                    new SyncedGrid.Cell(
                        j * gc.widthCells + i,
                        sample.surfaceType == null ? 0 : sample.surfaceType.ordinal(),
                        (float) sample.temperatureCelsius,
                        (float) sample.relativeHumidity,
                        (float) sample.pressurePerturbHpa,
                        (float) sample.elevationMeters,
                        (float) sample.windXMps,
                        (float) sample.windZMps,
                        (float) sample.cloud01,
                        (float) sample.precipitationProxy01,
                        (float) sample.surfaceMoisture01,
                        (float) sample.reflectivityDbz,
                        (float) sample.precipitationEfficiency01,
                        (float) sample.snowDepthMeters));
            }
        }
        Map<Integer, SyncedGrid.Cell> previous = staleBaseline ? null : gridSyncPrevious.get(playerKey);
        long sequence = ++gridSyncSequence;
        SyncedGrid payload = GridSyncPayloadBuilder.build(
            world.provider.dimensionId,
            sequence,
            grid.originX(),
            grid.originZ(),
            gc.widthCells,
            gc.heightCells,
            gc.cellSizeMeters,
            cells,
            player.posX,
            player.posZ,
            simulation.timeSeconds(),
            config,
            previous);
        Map<Integer, SyncedGrid.Cell> next = new LinkedHashMap<Integer, SyncedGrid.Cell>();
        if (payload.mode == SyncedGrid.MODE_DELTA && previous != null) {
            next.putAll(previous);
            for (int removed : payload.removedIndices) next.remove(Integer.valueOf(removed));
        }
        for (SyncedGrid.Cell cell : payload.cells) next.put(Integer.valueOf(cell.index), cell);
        gridSyncPrevious.put(playerKey, next);
        gridSyncLastSentTick.put(playerKey, Long.valueOf(serverTickCounter));
        gridSyncSent++;
        gridSyncCellsLast = payload.cells.size();
        gridSyncModeLast = payload.mode;
        gridSyncTruncatedLast = payload.truncated;
        CommonProxy.NETWORK.sendTo(MessageGridSync.snapshot(world.provider.dimensionId, payload), player);
    }

    private static boolean warningVisibleTo(WarningAlert warning, double x, double z) {
        double range = Config.awarenessRangeBlocks + Math.max(0.0D, warning.radiusMeters);
        return Math.hypot(warning.centerX - x, warning.centerZ - z) <= range;
    }

    private static boolean hazardVisibleTo(ObservedHazard hazard, double x, double z) {
        double range = Config.awarenessRangeBlocks + Math.max(0.0D, hazard.radiusMeters + hazard.lengthMeters * 0.5D);
        return Math.hypot(hazard.centerX - x, hazard.centerZ - z) <= range;
    }

    private SyncedAtmosphere buildSyncedAtmosphere() {
        List<SyncedAtmosphere.Front> fronts = new ArrayList<SyncedAtmosphere.Front>();
        for (Front front : atmosphere.derivedFronts()
            .fronts()) {
            if (!front.isAlive() || front.strength() <= 0.01D) continue;
            fronts.add(
                new SyncedAtmosphere.Front(
                    System.identityHashCode(front),
                    front.x(),
                    front.z(),
                    front.directionX(),
                    front.directionZ(),
                    front.widthMeters(),
                    front.halfLengthMeters(),
                    front.strength(),
                    front.kind() == com.mrfuzzihead.fuzziweatherplus.climate.FrontKind.COLD));
        }
        for (Front front : atmosphere.explicitFronts()
            .fronts()) {
            if (!front.isAlive() || front.strength() <= 0.01D) continue;
            fronts.add(
                new SyncedAtmosphere.Front(
                    System.identityHashCode(front),
                    front.x(),
                    front.z(),
                    front.directionX(),
                    front.directionZ(),
                    front.widthMeters(),
                    front.halfLengthMeters(),
                    front.strength(),
                    front.kind() == com.mrfuzzihead.fuzziweatherplus.climate.FrontKind.COLD));
        }
        List<SyncedAtmosphere.ColdPool> pools = new ArrayList<SyncedAtmosphere.ColdPool>();
        for (ColdPool pool : atmosphere.coldPools()
            .pools()) {
            pools.add(
                new SyncedAtmosphere.ColdPool(
                    pool.stormId(),
                    pool.x(),
                    pool.z(),
                    pool.radiusMeters(),
                    Math.min(1.0D, Math.abs(pool.temperatureOffsetCelsius()) / 8.0D)));
        }
        List<SyncedAtmosphere.Pressure> pressures = new ArrayList<SyncedAtmosphere.Pressure>();
        for (PressureSystem pressure : atmosphere.pressureSystems()
            .systems()) {
            pressures.add(
                new SyncedAtmosphere.Pressure(
                    pressure.id(),
                    pressure.x(),
                    pressure.z(),
                    pressure.radiusMeters(),
                    pressure.peakDeltaHpa()));
        }
        List<SyncedAtmosphere.Wind> winds = new ArrayList<SyncedAtmosphere.Wind>();
        long windId = 1L;
        for (WeatherObserver observer : observerBuffer) {
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    double x = observer.x + ox * WIND_SAMPLE_SPACING;
                    double z = observer.z + oz * WIND_SAMPLE_SPACING;
                    winds.add(
                        new SyncedAtmosphere.Wind(
                            windId++,
                            x,
                            z,
                            atmosphere.wind()
                                .windXMps(x, z, atmosphere.timeSeconds()),
                            atmosphere.wind()
                                .windZMps(x, z, atmosphere.timeSeconds())));
                    if (winds.size() >= SyncedAtmosphere.MAX_WIND_SAMPLES) break;
                }
                if (winds.size() >= SyncedAtmosphere.MAX_WIND_SAMPLES) break;
            }
            if (winds.size() >= SyncedAtmosphere.MAX_WIND_SAMPLES) break;
        }
        return new SyncedAtmosphere(fronts, pools, pressures, winds);
    }

    private void clearClients() {
        if (CommonProxy.NETWORK == null || world.playerEntities.isEmpty()) return;
        MessageWeatherSync message = new MessageWeatherSync(
            MessageWeatherSync.CLEAR,
            world.provider.dimensionId,
            0.0F,
            new ArrayList<SyncedStorm>(),
            SyncedAtmosphere.empty(),
            new ArrayList<SyncedLightning>());
        MessageTornadoSync tornadoMessage = MessageTornadoSync.clear(world.provider.dimensionId);
        boolean sendWarningClear = monitors.hazardsEnabled() || monitors.warningsEnabled();
        boolean sendGridClear = Config.gridSyncConfig().enabled;
        MessageGridSync gridClear = sendGridClear ? MessageGridSync.clear(world.provider.dimensionId) : null;
        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP) {
                CommonProxy.NETWORK.sendTo(message, (EntityPlayerMP) player);
                CommonProxy.NETWORK.sendTo(tornadoMessage, (EntityPlayerMP) player);
                if (sendGridClear) CommonProxy.NETWORK.sendTo(gridClear, (EntityPlayerMP) player);
                if (sendWarningClear) {
                    CommonProxy.NETWORK
                        .sendTo(MessageWarningSync.clear(world.provider.dimensionId), (EntityPlayerMP) player);
                }
            }
        }
    }

    private List<WeatherObserver> observersFromPlayers() {
        observerBuffer.clear();
        for (EntityPlayer player : world.playerEntities) {
            observerBuffer.add(new WeatherObserver(player.posX, player.posZ));
        }
        return observerBuffer;
    }

    private void apply(TruthSnapshot truth) {
        WeatherWriteBridge.beginInternal();
        try {
            WorldInfo info = world.getWorldInfo();
            info.setRainTime(0);
            info.setThunderTime(0);
            info.setRaining(truth.raining);
            info.setThundering(truth.thundering);
            world.prevRainingStrength = world.rainingStrength;
            world.rainingStrength = (float) truth.rainStrength;
            world.prevThunderingStrength = world.thunderingStrength;
            world.thunderingStrength = (float) truth.thunderStrength;
        } finally {
            WeatherWriteBridge.endInternal();
        }
    }

    public synchronized WeatherMonitorRuntime monitorRuntime() {
        return monitors;
    }

    public synchronized List<ObservedHazard> activeHazards() {
        return monitors.activeHazards();
    }

    public synchronized List<ObservedHazard> hazards() {
        return monitors.hazards();
    }

    public synchronized List<WarningAlert> activeWarnings() {
        return monitors.activeWarnings();
    }

    public synchronized List<WarningAlert> warnings() {
        return monitors.warnings();
    }

    public synchronized VerificationSummary verificationSummary() {
        return monitors.verificationSummary();
    }

    public synchronized List<VerificationMonitor.ForecastRecord> verificationForecasts() {
        return monitors.verificationForecasts();
    }

    public synchronized List<VerificationMonitor.WarningRecord> verificationWarnings() {
        return monitors.verificationWarnings();
    }

    public synchronized HazardMonitor.Snapshot hazardSnapshot() {
        return monitors.hazardSnapshot();
    }

    public synchronized WarningMonitor.Snapshot warningSnapshot() {
        return monitors.warningSnapshot();
    }

    public synchronized VerificationMonitor.Snapshot verificationSnapshot() {
        return monitors.verificationSnapshot();
    }

    public synchronized String saveSnapshot(String name) {
        if (name == null || name.trim()
            .isEmpty()) throw new IllegalArgumentException("name");
        WeatherSnapshot snapshot = simulation.snapshot();
        snapshotCache.put(name, snapshot);
        return "Saved snapshot '" + name
            + "' at t="
            + Math.round(snapshot.timeSeconds)
            + "s with "
            + snapshot.storms.size()
            + " storm(s).";
    }

    public synchronized String loadSnapshot(String name) {
        WeatherSnapshot snapshot = snapshotCache.get(name);
        if (snapshot == null) return "No snapshot named '" + name + "'.";
        atmosphere.restoreSimulation(snapshot);
        vanillaLightningIds.clear();
        resetMonitors();
        return "Loaded snapshot '" + name + "' at t=" + Math.round(snapshot.timeSeconds) + "s.";
    }

    public synchronized String snapshotDiff(String name) {
        WeatherSnapshot snapshot = snapshotCache.get(name);
        if (snapshot == null) return "No snapshot named '" + name + "'.";
        WeatherSnapshot current = simulation.snapshot();
        return "Snapshot '" + name
            + "': t "
            + Math.round(snapshot.timeSeconds)
            + " -> "
            + Math.round(current.timeSeconds)
            + "s, storms "
            + snapshot.storms.size()
            + " -> "
            + current.storms.size()
            + ".";
    }

    public synchronized WeatherField field() {
        return simulation.field();
    }

    public synchronized WeatherSimulation simulation() {
        return simulation;
    }

    public synchronized AtmosphericRuntime atmosphere() {
        return atmosphere;
    }

    public synchronized boolean hasActiveWeather() {
        return !simulation.field()
            .isEmpty();
    }

    private int countElectrifiedStorms() {
        int count = 0;
        for (Storm storm : simulation.field()
            .storms()) {
            if (storm.active() && storm.isElectrified()) count++;
        }
        return count;
    }

    public synchronized String status() {
        StringBuilder builder = new StringBuilder();
        builder.append("simulation: t=")
            .append(Math.round(simulation.timeSeconds()))
            .append("s storms=")
            .append(
                simulation.field()
                    .size())
            .append(" fronts=")
            .append(
                atmosphere.derivedFronts()
                    .fronts()
                    .size()
                    + atmosphere.explicitFronts()
                        .fronts()
                        .size())
            .append(" pools=")
            .append(
                atmosphere.coldPools()
                    .pools()
                    .size())
            .append(" climate=")
            .append(Config.climateMode())
            .append(" step=")
            .append(
                simulation.config()
                    .secondsPerTick())
            .append("s s/tick=")
            .append(Math.round(lastTickNanos / 10_000.0D) / 100.0D)
            .append("ms");
        builder.append("\nmonitors: hazards=")
            .append(activeHazards().size())
            .append("/")
            .append(hazards().size())
            .append(" warnings=")
            .append(activeWarnings().size())
            .append("/")
            .append(warnings().size())
            .append(" verification=")
            .append(monitors.verificationEnabled() ? "on" : "off")
            .append(" forecasts=")
            .append(
                monitors.verificationForecasts()
                    .size())
            .append(" lightning=")
            .append(simulation.lightningCount())
            .append(" (IC=")
            .append(simulation.intraCloudCount())
            .append(" CC=")
            .append(simulation.cloudToCloudCount())
            .append(" CG=")
            .append(simulation.cloudToGroundCount())
            .append(") electrified=")
            .append(countElectrifiedStorms());
        builder.append("\ngrid/transport: synoptic=")
            .append(atmosphere.synopticDynamicsConfig().enabled ? "on" : "off")
            .append(" waves=")
            .append(
                atmosphere.baroclinicModel()
                    .waveCount())
            .append(" occluded=")
            .append(
                atmosphere.baroclinicModel()
                    .occludedSystemCount())
            .append(" dP=")
            .append(
                Math.round(
                    atmosphere.baroclinicModel()
                        .totalAbsolutePressureChangeHpa() * 1000.0D)
                    / 1000.0D)
            .append(" | conservation=")
            .append(atmosphere.conservationConfig().enabled ? "on" : "off")
            .append(" closure=")
            .append(
                atmosphere.grid() == null ? 0.0D
                    : Math.round(
                        atmosphere.grid()
                            .budgetLedger()
                            .maxAbsoluteClosureError() * 1.0E6D)
                        / 1.0E6D)
            .append(" | resolved=")
            .append(atmosphere.resolvedConvectionConfig().enabled ? "on" : "off")
            .append(" triggers=")
            .append(
                atmosphere.grid() == null ? 0
                    : atmosphere.grid()
                        .resolvedConvectionTriggerCount());
        builder.append("\nworld-scale: domains=")
            .append(climateDomainAdapter == null ? "off loaded=0" : "on " + climateDomainAdapter.summary())
            .append(" | gridSync=")
            .append(Config.gridSyncConfig().enabled ? "on" : "off")
            .append(" seq=")
            .append(gridSyncSequence)
            .append(" sent=")
            .append(gridSyncSent)
            .append(" cells=")
            .append(gridSyncCellsLast)
            .append(" mode=")
            .append(gridSyncModeLast)
            .append(" truncated=")
            .append(gridSyncTruncatedLast)
            .append(" | gridPersist=")
            .append(
                Math.round(
                    com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.lastWriteNanos() / 10_000.0D)
                    / 100.0D)
            .append("ms/")
            .append(com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.lastEncodedBytes())
            .append("B/sparse=")
            .append(com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.lastSparseArrays());
        builder.append("\nclimate: fidelity=")
            .append(simulation.fidelityConfig().enabled ? "on" : "off")
            .append(" | climatology=")
            .append(simulation.climatologyConfig().enabled ? "on" : "off")
            .append(" spawns=")
            .append(
                simulation.climatologyStats()
                    .spawnCount())
            .append(" tornadoes=")
            .append(
                simulation.climatologyStats()
                    .tornadoCount())
            .append(" season=")
            .append(Math.round(simulation.climatologyEnvelopeAt(simulation.timeSeconds()).season01 * 100.0D) / 100.0D)
            .append(" regime=")
            .append(Math.round(simulation.climatologyEnvelopeAt(simulation.timeSeconds()).regime01 * 100.0D) / 100.0D)
            .append(" | seasons=")
            .append(atmosphere.seasonState().seasonName)
            .append("/")
            .append(atmosphere.seasonState().seasonIndex)
            .append("/")
            .append(Math.round(atmosphere.seasonState().seasonProgress01 * 100.0D) / 100.0D)
            .append("/year=")
            .append(atmosphere.seasonState().yearIndex)
            .append("/")
            .append(atmosphere.seasonState().hemisphere);
        builder.append("\nregimes: regimes=")
            .append(atmosphere.climateRegimeConfig().enabled ? "on" : "off")
            .append(" enso=")
            .append(Math.round(atmosphere.climateRegimeEnvelope().ensoIndex * 1000.0D) / 1000.0D)
            .append(" nao=")
            .append(Math.round(atmosphere.climateRegimeEnvelope().naoIndex * 1000.0D) / 1000.0D)
            .append(" monsoon=")
            .append(Math.round(atmosphere.climateRegimeEnvelope().monsoonIndex * 1000.0D) / 1000.0D)
            .append(" blocking=")
            .append(Math.round(atmosphere.climateRegimeEnvelope().blocking01 * 1000.0D) / 1000.0D)
            .append(" wetDry=")
            .append(Math.round(atmosphere.climateRegimeEnvelope().wetDryIndex * 1000.0D) / 1000.0D)
            .append(" stormFreq=")
            .append(Math.round(atmosphere.climateRegimeEnvelope().stormFrequencyMultiplier * 1000.0D) / 1000.0D);
        builder.append("\nocean/hydrology: ocean=")
            .append(atmosphere.oceanMemoryConfig().enabled ? "on" : "off")
            .append(" sst=")
            .append(
                atmosphere.grid() == null ? 0.0D
                    : Math.round(
                        atmosphere.grid()
                            .meanSstAnomalyC() * 1000.0D)
                        / 1000.0D)
            .append(" recycling=")
            .append(
                atmosphere.grid() == null ? 0.0D
                    : Math.round(
                        atmosphere.grid()
                            .maxLandOceanRecycling01() * 1000.0D)
                        / 1000.0D)
            .append(" | hydrology=")
            .append(atmosphere.hydrologyConfig().enabled ? "on" : "off")
            .append(" runoff=")
            .append(
                atmosphere.grid() == null ? 0.0D
                    : Math.round(
                        atmosphere.grid()
                            .maxRunoff01() * 1000.0D)
                        / 1000.0D)
            .append(" river=")
            .append(
                atmosphere.grid() == null ? 0.0D
                    : Math.round(
                        atmosphere.grid()
                            .maxRiverFlow01() * 1000.0D)
                        / 1000.0D)
            .append(" flood=")
            .append(
                atmosphere.grid() == null ? 0.0D
                    : Math.round(
                        atmosphere.grid()
                            .maxFloodStorage01() * 1000.0D)
                        / 1000.0D)
            .append(" spellWet=")
            .append(
                atmosphere.grid() == null ? 0.0D
                    : Math.round(
                        atmosphere.grid()
                            .maxWetSpellSeconds()))
            .append("s spellDry=")
            .append(
                atmosphere.grid() == null ? 0.0D
                    : Math.round(
                        atmosphere.grid()
                            .maxDrySpellSeconds()))
            .append("s");
        builder.append("\nforecast/assimilation: ensemble=")
            .append(
                monitors.m63eRuntime()
                    .ensembleConfig().enabled ? "on" : "off")
            .append(" spread=")
            .append(
                monitors.m63eRuntime()
                    .ensembleModel()
                    .lastForecast() == null ? 0.0D
                        : Math.round(
                            monitors.m63eRuntime()
                                .ensembleModel()
                                .lastForecast().positionSpreadMeters * 100.0D)
                            / 100.0D)
            .append(" | assimilation=")
            .append(
                monitors.m63eRuntime()
                    .assimilationConfig().enabled ? "on" : "off")
            .append(" updates=")
            .append(
                monitors.m63eRuntime()
                    .assimilationCycle()
                    .updateCount())
            .append(" acc=")
            .append(
                monitors.m63eRuntime()
                    .assimilationCycle()
                    .acceptedCount())
            .append(" cov=")
            .append(
                Math.round(
                    monitors.m63eRuntime()
                        .assimilationCycle()
                        .covariance01() * 1000.0D)
                    / 1000.0D)
            .append(" | calibration=")
            .append(
                monitors.m63eRuntime()
                    .calibrationConfig().enabled ? "on" : "off")
            .append(" samples=")
            .append(
                monitors.m63eRuntime()
                    .climatology()
                    .summary().sampleCount)
            .append(" brier=")
            .append(
                Double.isFinite(
                    monitors.m63eRuntime()
                        .verifier()
                        .summary().brierScore) ? Math.round(
                            monitors.m63eRuntime()
                                .verifier()
                                .summary().brierScore * 1000.0D)
                            / 1000.0D : 0.0D)
            .append(" | predictive=")
            .append(
                monitors.m63eRuntime()
                    .predictiveConfig().enabled ? "on" : "off")
            .append(" issued=")
            .append(
                monitors.m63eRuntime()
                    .predictiveMonitor()
                    .issueCount())
            .append(" active=")
            .append(
                monitors.m63eRuntime()
                    .predictiveMonitor()
                    .activeWarnings(
                        atmosphere.simulation()
                            .timeSeconds())
                    .size());
        for (Storm storm : simulation.field()
            .storms()) {
            builder.append("\nstorm #")
                .append(storm.id())
                .append(" ")
                .append(storm.mode())
                .append(" | stage=")
                .append(storm.stage())
                .append(" type=")
                .append(storm.precipitationType())
                .append(" pos=")
                .append(Math.round(storm.x()))
                .append(",")
                .append(Math.round(storm.z()))
                .append(" | r=")
                .append(Math.round(storm.radiusMeters()))
                .append(" i=")
                .append(Math.round(storm.intensity() * 100.0D) / 100.0D)
                .append(" hail=")
                .append(Math.round(storm.hailIntensity() * 100.0D) / 100.0D)
                .append(" age=")
                .append(Math.round(storm.ageSeconds()))
                .append("/")
                .append(Math.round(storm.lifetimeSeconds()))
                .append("s");
            builder.append("\n  subtype=")
                .append(storm.supercellSubtype())
                .append(" anvil=")
                .append(Math.round(storm.anvil01() * 100.0D) / 100.0D)
                .append(" outflow=")
                .append(Math.round(storm.outflow01() * 100.0D) / 100.0D)
                .append(" coldPool=")
                .append(Math.round(storm.coldPoolCoupling01() * 100.0D) / 100.0D)
                .append(" precipEff=")
                .append(Math.round(storm.precipitationEfficiency01() * 100.0D) / 100.0D)
                .append(" hailMm=")
                .append(Math.round(storm.hailSizeMm() * 10.0D) / 10.0D);
        }
        return builder.toString();
    }

    public synchronized String localStatus(double x, double z) {
        return "local field at " + Math
            .round(x) + "," + Math.round(z) + " = " + intensityAt(x, z) + " (" + precipitationTypeAt(x, z) + ")";
    }

    public synchronized float intensityAt(double x, double z) {
        return (float) simulation.field()
            .intensityAt(x, z);
    }

    public synchronized ClimateSample climateAt(double x, double z) {
        if (climateDomainAdapter != null) {
            return climateDomainAdapter.sample(x, z, simulation.timeSeconds());
        }
        return environment.climateAt(x, z);
    }

    public synchronized Storm nearestStorm(double x, double z, double maxDistance) {
        Storm nearest = null;
        double best = maxDistance * maxDistance;
        for (Storm storm : simulation.field()
            .storms()) {
            if (!storm.active()) continue;
            double dx = storm.x() - x;
            double dz = storm.z() - z;
            double distance = dx * dx + dz * dz;
            if (distance <= best) {
                best = distance;
                nearest = storm;
            }
        }
        return nearest;
    }

    public synchronized WeatherForecast forecastAt(double x, double z) {
        Storm nearest = nearestStorm(x, z, Config.awarenessRangeBlocks);
        return ForecastEngine.forecast(
            StormTrackFactory.fromStorm(nearest),
            x,
            z,
            simulation.timeSeconds(),
            Config.forecastHorizonSeconds);
    }

    public synchronized Storm stormById(long id) {
        for (Storm storm : simulation.field()
            .storms()) {
            if (storm.id() == id) return storm;
        }
        return null;
    }

    public synchronized ConvectiveDiagnostics diagnosticsAt(double x, double z) {
        return atmosphere.diagnosticsAt(x, z);
    }

    public synchronized java.util.List<SimulationEvent> events() {
        return simulation.events();
    }

    public synchronized PrecipitationType precipitationTypeAt(double x, double z) {
        return PrecipitationType.fromTemperature(environment.temperatureAt(x, z, simulation.timeSeconds()));
    }

    public synchronized float thunderStrengthAt(double x, double z) {
        if (!Config.enableLightning) return 0.0F;
        for (Storm storm : simulation.field()
            .storms()) {
            if (!storm.active() || !storm.simulated() || !storm.isElectrified()) continue;
            double dx = storm.x() - x;
            double dz = storm.z() - z;
            double radius = Math.max(1.0D, storm.radiusMeters());
            if (dx * dx + dz * dz <= radius * radius) return 1.0F;
        }
        float max = 0.0F;
        for (LightningStrike strike : simulation.lightningStrikes()) {
            if (!strike.isVisibleAt(simulation.timeSeconds())) continue;
            double dx = strike.x - x;
            double dz = strike.z - z;
            if (dx * dx + dz * dz <= 768.0D * 768.0D) max = Math.max(max, (float) strike.power);
        }
        return max;
    }

    /** Debug/test helper: create an immediately visible storm at a position. */
    public synchronized Storm spawnTestStorm(StormMode mode, double x, double z) {
        return atmosphere.spawnMatureStorm(mode, x, z);
    }

    public synchronized void clearWeather() {
        atmosphere.simulation()
            .clear();
        vanillaLightningIds.clear();
        resetMonitors();
        clearClients();
        gridSyncPrevious.clear();
        gridSyncNextTick.clear();
        gridSyncLastSentTick.clear();
        gridSyncSequence = 0L;
        apply(new TruthSnapshot(false, false, 0.0D, 0.0D, -1L));
    }

    public synchronized void save() {
        if (savedData != null) {
            savedData.setRuntimeState(
                atmosphere.snapshot(),
                monitors.hazardSnapshot(),
                monitors.warningSnapshot(),
                monitors.verificationSnapshot(),
                monitors.m63eSnapshot());
        }
    }

    /** Saves and stops the prototype runtime, leaving the world dry. */
    public synchronized void shutdown() {
        save();
        clearClients();
        simulation.clear();
        vanillaLightningIds.clear();
        resetMonitors();
        gridSyncPrevious.clear();
        gridSyncNextTick.clear();
        gridSyncLastSentTick.clear();
        gridSyncSequence = 0L;
        apply(new TruthSnapshot(false, false, 0.0D, 0.0D, -1L));
    }
}
