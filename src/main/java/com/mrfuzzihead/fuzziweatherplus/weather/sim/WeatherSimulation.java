package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPool;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionCandidate;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningFlashRequest;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningStrikeFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningTargetProvider;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningType;

/**
 * Headless, deterministic multi-storm lab.
 *
 * <p>
 * This is the first simulation prototype: storms spawn, move with a supplied wind, grow through a three-stage
 * lifecycle, shrink and dissipate, and absorb compatible neighbors. It deliberately has no Minecraft imports;
 * the world adapter, persistence, networking and rendering come later.
 * </p>
 *
 * <p>
 * Time is in simulated seconds. {@link #tick(int)} converts game ticks through
 * {@link SimulationConfig#secondsPerTick()}; tests and the trace lab can call {@link #tickSeconds(double)}
 * directly. Large batches are split into small integration steps.
 * </p>
 */
public final class WeatherSimulation {

    private static final int MAX_EVENTS = 4096;
    private static final double EPSILON = 1.0E-9D;
    private static final double BOUNDARY_COLLISION_GAP_METERS = 24.0D;
    private static final double BOUNDARY_COLLISION_MIN_COOLDOWN_SECONDS = 30.0D;
    private static final double BOUNDARY_SPAWN_OFFSET_METERS = 24.0D;

    private final long seed;
    private final SimulationConfig config;
    private final StormEnvironment environment;
    private final WeatherField field;
    private final ColdPoolField coldPools;
    private final ClimateTuning.Storm stormTuning;
    private final LightningConfig lightningConfig;
    private final LightningTargetProvider lightningTargetProvider;
    private final StormFidelityConfig fidelityConfig;
    private final StormClimatologyConfig climatologyConfig;
    private final StormClimatologyModel.Stats climatologyStats = new StormClimatologyModel.Stats();
    private SeededRandom spawnRandom;
    private final List<SimulationEvent> events = new ArrayList<SimulationEvent>();
    private final List<LightningStrike> lightningStrikes = new ArrayList<LightningStrike>();
    private final Map<Long, Tornado> tornados = new LinkedHashMap<Long, Tornado>();

    private volatile long nextStormId = 1L;
    private volatile long nextTornadoId = 1L;
    private volatile long nextLightningId = 1L;
    private volatile double timeSeconds;
    private double climateRegimeMotionX;
    private double climateRegimeMotionZ;
    private boolean climateRegimeMotionActive;
    private double climateRegimeStormFrequencyMultiplier = 1.0D;
    private double secondsUntilSpawn;
    private double boundaryCollisionCooldownSeconds;
    private volatile long lightningCount;
    private volatile long intraCloudCount;
    private volatile long cloudToCloudCount;
    private volatile long cloudToGroundCount;

    public WeatherSimulation(long seed, SimulationConfig config, StormEnvironment environment) {
        this(seed, config, environment, ClimateTuning.Storm.defaults(), new ColdPoolField());
    }

    public WeatherSimulation(long seed, SimulationConfig config, StormEnvironment environment,
        ClimateTuning.Storm stormTuning) {
        this(seed, config, environment, stormTuning, new ColdPoolField());
    }

    public WeatherSimulation(long seed, SimulationConfig config, StormEnvironment environment,
        ColdPoolField coldPools) {
        this(seed, config, environment, ClimateTuning.Storm.defaults(), coldPools);
    }

    public WeatherSimulation(long seed, SimulationConfig config, StormEnvironment environment,
        ClimateTuning.Storm stormTuning, ColdPoolField coldPools) {
        this(seed, config, environment, stormTuning, coldPools, LightningConfig.defaults(), null);
    }

    public WeatherSimulation(long seed, SimulationConfig config, StormEnvironment environment,
        ClimateTuning.Storm stormTuning, ColdPoolField coldPools, LightningConfig lightningConfig,
        LightningTargetProvider lightningTargetProvider) {
        this(
            seed,
            config,
            environment,
            stormTuning,
            coldPools,
            lightningConfig,
            lightningTargetProvider,
            StormFidelityConfig.defaults(),
            StormClimatologyConfig.defaults());
    }

    public WeatherSimulation(long seed, SimulationConfig config, StormEnvironment environment,
        ClimateTuning.Storm stormTuning, ColdPoolField coldPools, LightningConfig lightningConfig,
        LightningTargetProvider lightningTargetProvider, StormFidelityConfig fidelityConfig,
        StormClimatologyConfig climatologyConfig) {
        if (config == null) throw new IllegalArgumentException("config");
        if (environment == null) throw new IllegalArgumentException("environment");
        if (stormTuning == null) throw new IllegalArgumentException("stormTuning");
        if (coldPools == null) throw new IllegalArgumentException("coldPools");
        this.seed = seed;
        this.config = config;
        this.environment = environment;
        this.stormTuning = stormTuning;
        this.coldPools = coldPools;
        this.lightningConfig = lightningConfig == null ? LightningConfig.defaults() : lightningConfig;
        this.lightningTargetProvider = lightningTargetProvider == null ? LightningTargetProvider.PROPOSED
            : lightningTargetProvider;
        this.fidelityConfig = fidelityConfig == null ? StormFidelityConfig.defaults() : fidelityConfig;
        this.climatologyConfig = climatologyConfig == null ? StormClimatologyConfig.defaults() : climatologyConfig;
        this.field = new WeatherField(config.coreFraction());
        this.spawnRandom = new SeededRandom(SeededRandom.mix(seed, 0x5EED5EEDL));
        this.secondsUntilSpawn = config.initialSpawnDelaySeconds();
    }

    /** Advances a whole number of game ticks without interest management. */
    public synchronized void tick(int ticks) {
        tick(ticks, null);
    }

    /** Advances game ticks while only simulating storms near the supplied observers. */
    public synchronized void tick(int ticks, List<WeatherObserver> observers) {
        if (ticks <= 0) return;
        tickSeconds(ticks * config.secondsPerTick(), observers);
    }

    /** Advances simulated seconds without interest management. */
    public synchronized void tickSeconds(double seconds) {
        tickSeconds(seconds, null);
    }

    /**
     * Advances simulated seconds with interest management. {@code observers == null} means "simulate the whole
     * field" for the trace lab; an empty observer list means there are no players, so offscreen storms pause and
     * no new storms spawn.
     */
    public synchronized void tickSeconds(double seconds, List<WeatherObserver> observers) {
        if (Double.isNaN(seconds) || Double.isInfinite(seconds)) {
            throw new IllegalArgumentException("seconds must be finite");
        }
        if (!(seconds > 0.0D)) return;

        // Fixed-size steps make the result independent of adapter batching. The default step is one game tick
        // (0.05 s), so 600 x 1 s and 1,200 x 0.5 s produce the same sequence.
        double remaining = seconds;
        while (remaining + EPSILON >= config.maxStepSeconds()) {
            stepSeconds(config.maxStepSeconds(), observers);
            remaining -= config.maxStepSeconds();
        }
        if (remaining > EPSILON) stepSeconds(remaining, observers);
    }

    private void stepSeconds(double dtSeconds, List<WeatherObserver> observers) {
        timeSeconds += dtSeconds;

        StormClimatologyModel.Envelope climatologyEnvelope = climatologyConfig.enabled
            ? StormClimatologyModel.envelopeAt(climatologyConfig, seed, timeSeconds)
            : null;
        for (Storm storm : field.storms()) {
            if (shouldSimulate(storm, observers)) {
                storm.markInInterest();
                ColdPool stormPool = coldPools.get(storm.id());
                if (climatologyEnvelope != null) {
                    storm.applyClimatologyMotion(
                        climatologyEnvelope.preferredMotionXMps()
                            + (climateRegimeMotionActive ? climateRegimeMotionX : 0.0D),
                        climatologyEnvelope.preferredMotionZMps()
                            + (climateRegimeMotionActive ? climateRegimeMotionZ : 0.0D));
                } else if (climateRegimeMotionActive) {
                    storm.applyClimatologyMotion(climateRegimeMotionX, climateRegimeMotionZ);
                }
                storm.tick(
                    dtSeconds,
                    environment,
                    config,
                    stormPool == null ? 0.0D : stormPool.strength01(),
                    lightningConfig,
                    fidelityConfig);
                if (climatologyConfig.enabled) {
                    climatologyStats.recordTrackDistance(
                        Math.hypot(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond()) * dtSeconds);
                }
                LightningFlashRequest flash = storm.consumeLightningFlash();
                if (flash != null && lightningConfig.enabled) {
                    emitLightningFlash(storm, flash);
                }
                storm.applyOutflowCutoff(
                    coldPools.inflowCutoffAt(storm.x(), storm.z(), storm.id(), storm.windXMps(), storm.windZMps()),
                    dtSeconds,
                    stormTuning.outflowCutoffMoisturePerSecond,
                    stormTuning.outflowCollapseThreshold01,
                    stormTuning.outflowCollapseSeconds);
                updateColdPool(storm, dtSeconds);
            } else {
                storm.markOffscreen(dtSeconds);
                if (distanceToNearestObserver(storm, observers) > config.despawnRadiusBlocks()
                    && storm.offscreenSeconds() >= config.offscreenDespawnSeconds()) {
                    storm.deactivate(-1L);
                }
            }
        }

        processSplitRequests();
        mergeOverlappingStorms();
        removeInactiveStorms();
        processTornadoes(dtSeconds, observers);
        pruneLightning();
        maybeSpawn(dtSeconds, observers);
    }

    /**
     * Advances existing tornados and then evaluates deterministic genesis for simulated supercells. Existing
     * tornados are updated in insertion/id order; a missing or inactive parent drives decay, while an offscreen
     * parent pauses growth and marks the tornado offscreen. Genesis is gated by the storm's {@link Tornadogenesis}
     * dwell/cooldown state and the per-parent/global caps without consuming any random numbers.
     */
    private void processTornadoes(double dtSeconds, List<WeatherObserver> observers) {
        List<Tornado> active = new ArrayList<Tornado>(tornados.values());
        for (Tornado tornado : active) {
            if (tornados.get(Long.valueOf(tornado.id())) != tornado) continue;
            Storm parent = stormById(tornado.parentStormId());
            boolean parentAvailable = parent != null && parent.active();
            boolean parentSimulated = parentAvailable && parent.simulated();
            if (!tornado.finished() && parentAvailable && !parentSimulated) {
                tornado.markOffscreen(dtSeconds);
                continue;
            }
            TornadoStage previousStage = tornado.stage();
            int previousTransitions = tornado.transitionCount();
            Tornado.Input input;
            if (parentAvailable) {
                TornadoForcing.Result forcing = forcingFor(parent);
                input = Tornado.Input.fromStorm(parent, forcing, config, parentSimulated);
            } else {
                input = Tornado.Input.fromStorm(null, null, config, false);
            }
            tornado.update(dtSeconds, input);
            if (tornado.stage() != previousStage || tornado.transitionCount() != previousTransitions) {
                log(
                    new SimulationEvent(
                        SimulationEvent.Type.TORNADO_STAGE,
                        timeSeconds,
                        tornado.parentStormId(),
                        tornado.id(),
                        tornado.x(),
                        tornado.z(),
                        tornado.stage()
                            .name() + ", transitions="
                            + tornado.transitionCount()
                            + ", strength="
                            + round(tornado.strength())));
            }
            if (!tornado.finished()) continue;
            log(
                new SimulationEvent(
                    SimulationEvent.Type.TORNADO_DISSIPATED,
                    timeSeconds,
                    tornado.parentStormId(),
                    tornado.id(),
                    tornado.x(),
                    tornado.z(),
                    tornado.finishReason() + ", stage="
                        + tornado.stage()
                            .name()
                        + ", ef="
                        + tornado.intensity()
                            .label()));
            tornados.remove(Long.valueOf(tornado.id()));
            if (parentAvailable) {
                parent.tornadogenesis()
                    .onTornadoEnded(effectiveTornadoCooldownSeconds());
            }
        }

        processTornadoGenesis(dtSeconds);
    }

    private void processTornadoGenesis(double dtSeconds) {
        List<Storm> storms = new ArrayList<Storm>(field.storms());
        int globalCap = globalTornadoCap();
        for (Storm storm : storms) {
            if (!storm.active() || !storm.simulated() || storm.mode() != StormMode.SUPERCELL) continue;
            Tornadogenesis genesis = storm.tornadogenesis();
            if (genesis == null) continue;
            TornadoForcing.Result forcing = forcingFor(storm);
            int maxCycles = effectiveTornadoMaxPerStorm();
            Tornadogenesis.Decision decision = genesis.update(
                dtSeconds,
                new Tornadogenesis.Input(
                    config.tornadoesEnabled(),
                    forcing,
                    config.tornadoGenesisForcingThreshold(),
                    config.tornadoMaintainForcingThreshold(),
                    config.tornadoDecayForcingThreshold(),
                    config.tornadoGenesisDwellSeconds(),
                    effectiveTornadoCooldownSeconds(),
                    maxCycles));
            if (!decision.pending && !genesis.pendingRequest()) continue;
            if (forcing == null || !forcing.gatesOk
                || !(forcing.forcing01 >= config.tornadoMaintainForcingThreshold())) {
                genesis.deny();
                continue;
            }
            if (!config.tornadoesEnabled() || config.tornadoMaxActivePerSupercell() <= 0
                || tornados.size() >= globalCap
                || activeTornadoCount(storm.id()) >= config.tornadoMaxActivePerSupercell()
                || genesis.cooldownSeconds() > 0.0D
                || genesis.spawnedCount() >= maxCycles) {
                genesis.deny();
                continue;
            }
            Tornado tornado = spawnGenesisTornado(storm, forcing);
            if (tornado == null) {
                genesis.deny();
                continue;
            }
            tornado.setCycleIndex(genesis.spawnedCount() + 1);
            genesis.commit();
            if (climatologyConfig.enabled) climatologyStats.recordTornado();
            tornados.put(Long.valueOf(tornado.id()), tornado);
            log(
                new SimulationEvent(
                    SimulationEvent.Type.TORNADO_GENESIS,
                    timeSeconds,
                    storm.id(),
                    tornado.id(),
                    tornado.x(),
                    tornado.z(),
                    (storm.moverHand() == null ? MoverHand.NONE : storm.moverHand()).name() + ", stage="
                        + tornado.stage()
                            .name()
                        + ", forcing="
                        + round(forcing == null ? 0.0D : forcing.forcing01)
                        + ", ef="
                        + tornado.intensity()
                            .label()));
        }
    }

    private TornadoForcing.Result forcingFor(Storm storm) {
        if (storm == null) return TornadoForcing.Result.denied("no-storm");
        StormRotation rotation = storm.rotation();
        StormKinematics kinematics = storm.kinematics();
        MoverHand hand = storm.moverHand() == null ? MoverHand.NONE : storm.moverHand();
        ColdPool pool = coldPools.get(storm.id());
        TornadoForcing.Input input = new TornadoForcing.Input(
            rotation == null ? 0.0D : rotation.strength(),
            rotation == null ? StormRotation.Stage.NASCENT : rotation.stage(),
            rotation == null ? 0.0D : rotation.occlusion01(),
            rotation == null ? 0.0D : rotation.rfdNotch01(),
            rotation == null ? 0.0D : rotation.hookEcho01(),
            rotation == null ? 0.0D : rotation.wallCloud01(),
            rotation == null ? 0.0D : rotation.inflow01(),
            rotation == null ? 0.0D : rotation.outflow01(),
            kinematics == null ? 0.0D : kinematics.srh01ForHand(hand),
            kinematics == null ? 0.0D : kinematics.bulkShear0to6Mps(),
            storm.moisture(),
            pool == null ? 0.0D : pool.strength01(),
            storm.downdraft01(),
            storm.precipitationRate01(),
            storm.intensity(),
            storm.radiusMeters(),
            storm.stage(),
            storm.simulated(),
            kinematics != null && kinematics.available(),
            hand,
            config.supercellDynamicsEnabled());
        TornadoForcing.Result result = TornadoForcing.compute(input, config);
        if (fidelityConfig.enabled && storm.supercellSubtype() != null) {
            switch (storm.supercellSubtype()) {
                case LP:
                    return result.scaled(fidelityConfig.lpTornadoForcingScale);
                case HP:
                    return result.scaled(fidelityConfig.hpTornadoForcingScale);
                default:
                    return result;
            }
        }
        return result;
    }

    private double effectiveTornadoCooldownSeconds() {
        double cooldown = config.tornadoGenesisCooldownSeconds();
        if (fidelityConfig.enabled && fidelityConfig.cyclicTornadogenesisEnabled) {
            cooldown *= fidelityConfig.cyclicCooldownScale;
        }
        return Math.max(0.0D, cooldown);
    }

    private int effectiveTornadoMaxPerStorm() {
        int configured = config.tornadoMaxPerStorm();
        if (configured <= 0) return configured;
        if (fidelityConfig.enabled && fidelityConfig.cyclicTornadogenesisEnabled) {
            return Math.min(fidelityConfig.maxCyclesPerSupercell, configured);
        }
        return configured;
    }

    private int activeTornadoCount(long parentStormId) {
        int count = 0;
        for (Tornado tornado : tornados.values()) {
            if (tornado.parentStormId() == parentStormId && !tornado.finished()) count++;
        }
        return count;
    }

    private int globalTornadoCap() {
        long product = (long) Math.max(0, config.maxStorms())
            * (long) Math.max(0, config.tornadoMaxActivePerSupercell());
        return (int) Math.min(64L, Math.max(0L, product));
    }

    private Storm stormById(long id) {
        for (Storm storm : field.storms()) {
            if (storm.id() == id) return storm;
        }
        return null;
    }

    private Tornado spawnGenesisTornado(Storm parent, TornadoForcing.Result forcing) {
        long id = nextTornadoId++;
        StormRotation rotation = parent.rotation();
        double meso = rotation == null ? StormRotation.MIN_MESOCYCLONE_RADIUS_METERS
            : rotation.mesocycloneRadiusMeters();
        double maxRadius = Math.max(Tornado.MIN_RADIUS, config.tornadoMaxRadiusMeters());
        double initialRadius = Math.max(Tornado.MIN_RADIUS, Math.min(maxRadius, 0.15D * meso));
        double tiltX = rotation == null ? 0.0D : rotation.tiltX();
        double tiltZ = rotation == null ? 0.0D : rotation.tiltZ();
        double forcing01 = forcing == null ? 0.0D : forcing.forcing01;
        Tornado.Snapshot snapshot = new Tornado.Snapshot(
            id,
            parent.id(),
            parent.x(),
            parent.z(),
            parent.vxBlocksPerSecond(),
            parent.vzBlocksPerSecond(),
            0.0D,
            TornadoStage.NASCENT,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            initialRadius,
            Tornado.MIN_HEIGHT,
            tiltX,
            tiltZ,
            0.0D,
            0.0D,
            0.0D,
            forcing01,
            0.0D,
            0.0D,
            0,
            0.0D,
            config.tornadoMaxLifetimeSeconds(),
            "genesis",
            false,
            "");
        return Tornado.fromSnapshot(snapshot);
    }

    private void emitLightningFlash(Storm storm, LightningFlashRequest flash) {
        long strikeId = nextLightningId++;
        List<LightningStrike> created = LightningStrikeFactory.createFlash(
            seed,
            strikeId,
            storm,
            flash,
            field.storms(),
            lightningConfig,
            lightningTargetProvider,
            timeSeconds);
        if (created == null || created.isEmpty()) {
            nextLightningId = Math.max(1L, nextLightningId - 1L);
            return;
        }
        for (LightningStrike strike : created) {
            lightningStrikes.add(strike);
            lightningCount++;
            if (strike.type == LightningType.INTRA_CLOUD) intraCloudCount++;
            else if (strike.type == LightningType.CLOUD_TO_CLOUD) cloudToCloudCount++;
            else cloudToGroundCount++;
        }
        while (lightningStrikes.size() > lightningConfig.maxResidentStrikes) {
            lightningStrikes.remove(0);
        }
    }

    private void pruneLightning() {
        for (int i = lightningStrikes.size() - 1; i >= 0; i--) {
            if (!lightningStrikes.get(i)
                .isVisibleAt(timeSeconds)) lightningStrikes.remove(i);
        }
    }

    private boolean shouldSimulate(Storm storm, List<WeatherObserver> observers) {
        if (observers == null) return true;
        if (observers.isEmpty()) return false;
        return distanceToNearestObserver(storm, observers) <= config.simulationRadiusBlocks();
    }

    private double distanceToNearestObserver(Storm storm, List<WeatherObserver> observers) {
        if (observers == null || observers.isEmpty()) return Double.POSITIVE_INFINITY;
        double nearest = Double.POSITIVE_INFINITY;
        for (WeatherObserver observer : observers) {
            double dx = storm.x() - observer.x;
            double dz = storm.z() - observer.z;
            nearest = Math.min(nearest, Math.sqrt(dx * dx + dz * dz));
        }
        return nearest;
    }

    /**
     * Materializes eligible split decisions from the storm tick pass. Field order is deterministic and no random
     * numbers are consumed, so split children preserve seeded reproducibility.
     */
    private void processSplitRequests() {
        List<Storm> storms = new ArrayList<Storm>(field.storms());
        StormProfile supercellProfile = config.profileForMode(StormMode.SUPERCELL);
        for (Storm storm : storms) {
            SupercellSplitPolicy.Decision decision = storm.peekPendingSplit();
            if (decision == null) continue;
            if (!storm.active() || !decision.eligible()) {
                storm.denySplit(config);
                continue;
            }
            if (field.size() >= config.maxStorms()) {
                storm.denySplit(config);
                continue;
            }
            StormKinematics kinematics = storm.kinematics();
            if (kinematics == null || !kinematics.available()) {
                storm.denySplit(config);
                continue;
            }
            WindVector shear = kinematics.shearVector0to6();
            WindVector rightPerp = shear == null ? WindVector.ZERO : new WindVector(shear.z, -shear.x).normalized();
            if (!(rightPerp.magnitude() > 1.0E-9D)) {
                storm.denySplit(config);
                continue;
            }
            MoverHand childHand = decision.childHand();
            if (childHand == MoverHand.NONE) {
                storm.denySplit(config);
                continue;
            }
            double sign = childHand == MoverHand.RIGHT ? 1.0D : -1.0D;
            double contact = config.mergeContactFraction()
                * (supercellProfile.minRadiusMeters() + storm.radiusMeters());
            double separation = Math
                .max(contact + config.splitSeparationMarginBlocks(), config.spawnSeparationFactor() * contact + 8.0D);
            double childX = storm.x() + rightPerp.x * separation * sign;
            double childZ = storm.z() + rightPerp.z * separation * sign;
            if (!hasRoom(childX, childZ, supercellProfile)) {
                storm.denySplit(config);
                continue;
            }

            long childId = nextStormId++;
            Storm child = Storm.createSplitChild(childId, storm, childHand, childX, childZ, config);
            field.add(child);
            createColdPool(child);
            storm.commitSplit(decision.favoredHand(), config);
            log(
                new SimulationEvent(
                    SimulationEvent.Type.SPLIT,
                    timeSeconds,
                    storm.id(),
                    child.id(),
                    child.x(),
                    child.z(),
                    storm.moverHand()
                        .name() + "->"
                        + child.moverHand()
                            .name()
                        + ", strength="
                        + round(
                            storm.rotation() == null ? 0.0D
                                : storm.rotation()
                                    .strength())
                        + ", gen="
                        + child.splitGeneration()));
        }
    }

    private void mergeOverlappingStorms() {
        boolean merged;
        do {
            merged = false;
            List<Storm> storms = field.storms();
            outer: for (int i = 0; i < storms.size(); i++) {
                Storm first = storms.get(i);
                if (!first.active()) continue;
                for (int j = i + 1; j < storms.size(); j++) {
                    Storm second = storms.get(j);
                    if (!second.active()) continue;
                    double dx = first.x() - second.x();
                    double dz = first.z() - second.z();
                    double contact = config.mergeContactFraction() * (first.radiusMeters() + second.radiusMeters());
                    if (dx * dx + dz * dz > contact * contact) continue;

                    Storm survivor = mass(first) >= mass(second) ? first : second;
                    Storm absorbed = survivor == first ? second : first;
                    double beforeIntensity = survivor.intensity();
                    double beforeRadius = survivor.radiusMeters();
                    survivor.absorb(absorbed, config);
                    field.remove(absorbed);
                    coldPools.remove(absorbed.id());
                    log(
                        new SimulationEvent(
                            SimulationEvent.Type.MERGED,
                            timeSeconds,
                            survivor.id(),
                            absorbed.id(),
                            survivor.x(),
                            survivor.z(),
                            "intensity " + round(beforeIntensity)
                                + "->"
                                + round(survivor.intensity())
                                + ", radius "
                                + round(beforeRadius)
                                + "->"
                                + round(survivor.radiusMeters())));
                    merged = true;
                    break outer;
                }
            }
        } while (merged);
    }

    private void removeInactiveStorms() {
        List<Storm> copy = new ArrayList<Storm>(field.storms());
        for (Storm storm : copy) {
            if (storm.active() && storm.ageSeconds() < storm.lifetimeSeconds()) continue;
            field.remove(storm);
            coldPools.remove(storm.id());
            if (storm.active()) {
                storm.deactivate(-1L);
            }
            log(
                new SimulationEvent(
                    SimulationEvent.Type.DISSIPATED,
                    timeSeconds,
                    storm.id(),
                    -1L,
                    storm.x(),
                    storm.z(),
                    storm.stage()
                        .name()));
        }
    }

    private void maybeSpawn(double dtSeconds, List<WeatherObserver> observers) {
        if (!config.autoSpawn()) return;
        if (observers != null && observers.isEmpty()) return;
        if (environment.resolvedConvectionInitiationEnabled()) {
            maybeSpawnResolved();
            return;
        }
        boundaryCollisionCooldownSeconds = Math.max(0.0D, boundaryCollisionCooldownSeconds - dtSeconds);
        if (boundaryCollisionCooldownSeconds <= 0.0D && field.size() < config.maxStorms()
            && trySpawnAtBoundaryCollision()) {
            boundaryCollisionCooldownSeconds = Math
                .max(BOUNDARY_COLLISION_MIN_COOLDOWN_SECONDS, config.spawnIntervalSeconds() * 0.5D);
            return;
        }
        secondsUntilSpawn -= dtSeconds;
        while (secondsUntilSpawn <= 0.0D && field.size() < config.maxStorms()) {
            if (!trySpawn(observers)) {
                secondsUntilSpawn = 1.0D;
                return;
            }
            double baseInterval = climatologyConfig.enabled
                ? StormClimatologyModel.envelopeAt(climatologyConfig, seed, timeSeconds).spawnIntervalSeconds
                : config.spawnIntervalSeconds();
            secondsUntilSpawn += clampSpawnInterval(
                baseInterval / Math.max(0.25D, Math.min(2.0D, climateRegimeStormFrequencyMultiplier)));
        }
        if (field.size() >= config.maxStorms() && secondsUntilSpawn <= 0.0D) {
            secondsUntilSpawn = config.spawnIntervalSeconds();
        }
    }

    /**
     * Opt-in resolved-convection initiation: deterministic candidates come from resolved grid CAPE/CIN, low-level
     * convergence, moisture-flux convergence, moisture and lift. Timer/random candidate selection is bypassed while
     * this path is enabled, and the grid ledger receives the moisture/thermal handoff for each spawned storm.
     */
    private void maybeSpawnResolved() {
        if (field.size() >= config.maxStorms()) return;
        int maxTriggers = Math.max(1, environment.resolvedConvectionMaxTriggersPerStep());
        List<ResolvedConvectionCandidate> candidates = environment
            .resolvedConvectionCandidates(timeSeconds, Math.max(maxTriggers * 2, maxTriggers));
        if (candidates == null || candidates.isEmpty()) return;
        int spawned = 0;
        for (ResolvedConvectionCandidate candidate : candidates) {
            if (spawned >= maxTriggers || field.size() >= config.maxStorms()) break;
            if (candidate == null) continue;
            StormMode mode = environment.preferredStormMode(candidate.x, candidate.z, timeSeconds);
            if (mode == null) mode = StormMode.SINGLE_CELL;
            StormProfile profile = config.profileForMode(mode);
            if (!hasRoom(candidate.x, candidate.z, profile)) continue;
            if (!environment.canConsumeResolvedConvectionInitiation(candidate, timeSeconds)) continue;
            Storm storm = spawnStormFromResolvedCandidate(mode, candidate.x, candidate.z, candidate.score01);
            if (storm == null) continue;
            if (!environment.consumeResolvedConvectionInitiation(candidate, timeSeconds)) {
                storm.deactivate(-1L);
                continue;
            }
            if (storm != null) {
                log(
                    new SimulationEvent(
                        SimulationEvent.Type.SPAWNED,
                        timeSeconds,
                        storm.id(),
                        -1L,
                        candidate.x,
                        candidate.z,
                        mode.name() + " resolved score="
                            + round(candidate.score01)
                            + " cape="
                            + round(candidate.capeJPerKg)
                            + " conv="
                            + round(candidate.convergence01)
                            + " mfc="
                            + round(candidate.moistureFluxConvergence01)));
                spawned++;
            }
        }
    }

    /**
     * A collision between two storm outflow boundaries can initiate a new cell at the shared edge. This is a
     * deterministic pure-core interaction: pools are scanned in list order, the first pair whose edges touch wins,
     * and the normal room/profile checks still apply.
     */
    private boolean trySpawnAtBoundaryCollision() {
        List<ColdPool> pools = coldPools.pools();
        for (int i = 0; i < pools.size(); i++) {
            ColdPool first = pools.get(i);
            if (!hasActiveStorm(first.stormId())) continue;
            for (int j = i + 1; j < pools.size(); j++) {
                ColdPool second = pools.get(j);
                if (first.stormId() == second.stormId() || !hasActiveStorm(second.stormId())) continue;
                double dx = second.x() - first.x();
                double dz = second.z() - first.z();
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance <= Math.abs(first.radiusMeters() - second.radiusMeters())) continue;
                double gap = distance - (first.radiusMeters() + second.radiusMeters());
                if (gap > BOUNDARY_COLLISION_GAP_METERS) continue;

                // The midpoint is inside the merge envelope of both parents, so put the new updraft just outside
                // one of the two circle intersections. That is a real boundary bridge, not a cell spawned on top
                // of an existing storm.
                double along = (first.radiusMeters() * first.radiusMeters()
                    - second.radiusMeters() * second.radiusMeters()
                    + distance * distance) / (2.0D * distance);
                double heightSquared = first.radiusMeters() * first.radiusMeters() - along * along;
                if (heightSquared <= 0.0D) continue;
                double height = Math.sqrt(heightSquared);
                double baseX = first.x() + (second.x() - first.x()) * along / distance;
                double baseZ = first.z() + (second.z() - first.z()) * along / distance;
                double normalX = -(second.z() - first.z()) / distance;
                double normalZ = (second.x() - first.x()) / distance;
                for (int side = 0; side < 2; side++) {
                    double sign = side == 0 ? 1.0D : -1.0D;
                    double contactX = baseX + normalX * (height + BOUNDARY_SPAWN_OFFSET_METERS) * sign;
                    double contactZ = baseZ + normalZ * (height + BOUNDARY_SPAWN_OFFSET_METERS) * sign;
                    if (!environment.allowsInitiationAt(contactX, contactZ, timeSeconds)) continue;
                    StormMode mode;
                    if (climatologyConfig.enabled) {
                        mode = StormClimatologyModel.selectMode(
                            StormClimatologyModel.envelopeAt(climatologyConfig, seed, timeSeconds),
                            spawnRandom.nextDouble());
                    } else {
                        mode = environment.preferredStormMode(contactX, contactZ, timeSeconds);
                    }
                    if (mode == null) mode = StormMode.SINGLE_CELL;
                    if (!hasRoom(contactX, contactZ, config.profileForMode(mode))) continue;
                    spawnStorm(mode, contactX, contactZ);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean hasActiveStorm(long id) {
        for (Storm storm : field.storms()) {
            if (storm.active() && storm.id() == id) return true;
        }
        return false;
    }

    private boolean trySpawn(List<WeatherObserver> observers) {
        double centerX = 0.0D;
        double centerZ = 0.0D;
        if (observers != null && !observers.isEmpty()) {
            WeatherObserver observer = observers.get(spawnRandom.nextInt(observers.size()));
            centerX = observer.x;
            centerZ = observer.z;
        }
        StormMode mode;
        if (climatologyConfig.enabled) {
            StormClimatologyModel.Envelope envelope = StormClimatologyModel
                .envelopeAt(climatologyConfig, seed, timeSeconds);
            mode = StormClimatologyModel.selectMode(envelope, spawnRandom.nextDouble());
        } else {
            mode = environment.preferredStormMode(centerX, centerZ, timeSeconds);
        }
        if (mode == null) mode = StormMode.SINGLE_CELL;
        StormProfile profile = config.profileForMode(mode);

        // Put the new cell upwind and outside the observer's current storm footprint. Otherwise, every spawn
        // appears on top of the player and the weather feels global even though the field is local.
        double windX = environment.windXMps(centerX, centerZ, timeSeconds);
        double windZ = environment.windZMps(centerX, centerZ, timeSeconds);
        double windLength = Math.sqrt(windX * windX + windZ * windZ);
        double baseAngle = windLength > 1.0E-6D ? Math.atan2(windZ, windX) : spawnRandom.nextDouble() * Math.PI * 2.0D;
        double lead = Math.max(config.spawnRadiusBlocks(), profile.maxRadiusMeters() + 128.0D);

        double bestX = 0.0D;
        double bestZ = 0.0D;
        double bestLift = -1.0D;
        boolean found = false;
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = attempt == 0 ? baseAngle : baseAngle + (spawnRandom.nextDouble() - 0.5D) * Math.PI / 2.0D;
            double x = centerX - Math.cos(angle) * lead;
            double z = centerZ - Math.sin(angle) * lead;
            if (!hasRoom(x, z, profile)) continue;
            if (!environment.allowsInitiationAt(x, z, timeSeconds)) continue;
            double lift = environment.frontLiftAt(x, z, timeSeconds);
            if (!found || lift > bestLift) {
                found = true;
                bestLift = lift;
                bestX = x;
                bestZ = z;
            }
        }
        if (!found) return false;
        spawnStorm(mode, bestX, bestZ);
        return true;
    }

    private boolean hasRoom(double x, double z, StormProfile profile) {
        for (Storm storm : field.storms()) {
            if (!storm.active()) continue;
            double dx = x - storm.x();
            double dz = z - storm.z();
            // Keep the spawn point outside the contact threshold (plus a small margin), otherwise the new cell
            // can merge on its very first step.
            double contact = config.mergeContactFraction() * (profile.minRadiusMeters() + storm.radiusMeters());
            double separation = Math.max(contact + 8.0D, config.spawnSeparationFactor() * contact);
            if (dx * dx + dz * dz < separation * separation) return false;
        }
        return true;
    }

    /**
     * Spawns a storm manually. Returns null when the configured cap is already reached. The storm's lifetime,
     * radius and intensity are drawn from its profile using a seed derived from the simulation seed and storm id.
     */
    public synchronized Storm spawnStorm(StormMode mode, double x, double z) {
        return spawnStormInternal(mode, x, z, -1.0D);
    }

    private Storm spawnStormFromResolvedCandidate(StormMode mode, double x, double z, double resolvedScore01) {
        return spawnStormInternal(mode, x, z, clamp01(resolvedScore01));
    }

    private synchronized Storm spawnStormInternal(StormMode mode, double x, double z, double resolvedScore01) {
        if (mode == null) throw new IllegalArgumentException("mode");
        if (Double.isNaN(x) || Double.isInfinite(x) || Double.isNaN(z) || Double.isInfinite(z)) {
            throw new IllegalArgumentException("storm position must be finite");
        }
        if (field.size() >= config.maxStorms()) return null;

        long id = nextStormId++;
        SeededRandom random = new SeededRandom(SeededRandom.mix(seed, id));
        StormProfile profile = config.profileForMode(mode);
        double lifetime = random.nextDouble(profile.minLifetimeSeconds(), profile.maxLifetimeSeconds());
        double peakIntensity = random.nextDouble(profile.minPeakIntensity(), profile.maxPeakIntensity());
        double targetRadius = random.nextDouble(profile.minRadiusMeters(), profile.maxRadiusMeters());
        double moisture = 0.55D + 0.40D * random.nextDouble();
        double phaseOffset = random.nextDouble() * Math.PI * 2.0D;
        double instability = clamp01(environment.instabilityAt(x, z, timeSeconds));
        double climateBias = (instability - 0.5D) * 2.0D;
        lifetime = shiftTowardRange(
            lifetime,
            profile.minLifetimeSeconds(),
            profile.maxLifetimeSeconds(),
            climateBias,
            stormTuning.instabilitySpawnBias);
        peakIntensity = shiftTowardRange(
            peakIntensity,
            profile.minPeakIntensity(),
            profile.maxPeakIntensity(),
            climateBias,
            stormTuning.instabilitySpawnBias);
        targetRadius = shiftTowardRange(
            targetRadius,
            profile.minRadiusMeters(),
            profile.maxRadiusMeters(),
            climateBias,
            stormTuning.instabilitySpawnBias * 0.6D);
        if (resolvedScore01 >= 0.0D) {
            double score = clamp01(resolvedScore01);
            double intensityFraction = 0.35D + 0.65D * score;
            peakIntensity = Math.max(
                profile.minPeakIntensity(),
                Math.min(
                    profile.maxPeakIntensity(),
                    profile.minPeakIntensity()
                        + (profile.maxPeakIntensity() - profile.minPeakIntensity()) * intensityFraction));
            moisture = Math.max(0.0D, Math.min(1.0D, 0.45D + 0.45D * score));
        }
        PrecipitationType precipitationType = PrecipitationType
            .fromTemperature(environment.temperatureAt(x, z, timeSeconds));

        Storm storm = new Storm(
            id,
            profile,
            x,
            z,
            lifetime,
            peakIntensity,
            targetRadius,
            moisture,
            phaseOffset,
            config.coreFraction(),
            precipitationType);
        field.add(storm);
        storm.setInstability(instability);
        storm.setInstabilityWeight(stormTuning.instabilityMaturityWeight);
        storm.initializeSupercellDynamics(environment, config, false);
        StormClimatologyModel.Envelope spawnEnvelope = climatologyConfig.enabled
            ? StormClimatologyModel.envelopeAt(climatologyConfig, seed, timeSeconds)
            : null;
        if (fidelityConfig.enabled && mode == StormMode.SUPERCELL) {
            StormSubtype requestedSubtype = null;
            if (spawnEnvelope != null) {
                requestedSubtype = StormClimatologyModel.selectSubtype(spawnEnvelope, random.nextDouble());
            }
            storm.prepareFidelityAtSpawn(environment, fidelityConfig, requestedSubtype);
        }
        if (spawnEnvelope != null) {
            double recordedHail = Math.max(storm.hailIntensity(), spawnEnvelope.hailPropensity01);
            climatologyStats.recordSpawn(storm.mode(), storm.supercellSubtype(), storm.peakIntensity(), recordedHail);
        }
        createColdPool(storm);
        log(
            new SimulationEvent(
                SimulationEvent.Type.SPAWNED,
                timeSeconds,
                id,
                -1L,
                x,
                z,
                mode.name() + " lifetime=" + round(lifetime) + "s radius=" + round(targetRadius)));
        return storm;
    }

    /** Debug/test helper: create a storm already in its mature stage at the requested position. */
    public synchronized Storm spawnMatureStorm(StormMode mode, double x, double z) {
        Storm storm = spawnStorm(mode, x, z);
        if (storm != null) {
            storm.forceMature();
            storm.initializeSupercellDynamics(environment, config, true);
        }
        return storm;
    }

    private List<LightningStrike.Snapshot> lightningStrikeSnapshots() {
        List<LightningStrike.Snapshot> snapshots = new ArrayList<LightningStrike.Snapshot>(lightningStrikes.size());
        for (LightningStrike strike : lightningStrikes) snapshots.add(strike.snapshot());
        return snapshots;
    }

    public synchronized WeatherSnapshot snapshot() {
        List<StormSnapshot> stormSnapshots = new ArrayList<StormSnapshot>();
        for (Storm storm : field.storms()) {
            stormSnapshots.add(storm.snapshot());
        }
        List<ColdPool.Snapshot> coldPoolSnapshots = new ArrayList<ColdPool.Snapshot>();
        for (ColdPool pool : coldPools.pools()) coldPoolSnapshots.add(pool.snapshot());
        List<Tornado.Snapshot> tornadoSnapshots = new ArrayList<Tornado.Snapshot>();
        for (Tornado tornado : tornados.values()) tornadoSnapshots.add(tornado.snapshot());
        return new WeatherSnapshot(
            seed,
            timeSeconds,
            nextStormId,
            secondsUntilSpawn,
            spawnRandom.state(),
            boundaryCollisionCooldownSeconds,
            stormSnapshots,
            coldPoolSnapshots,
            nextTornadoId,
            tornadoSnapshots,
            nextLightningId,
            lightningCount,
            intraCloudCount,
            cloudToCloudCount,
            cloudToGroundCount,
            lightningStrikeSnapshots(),
            climatologyConfig.enabled ? climatologyStats.snapshot() : null);
    }

    /** Restores a snapshot produced by {@link #snapshot()}; the config and environment must be equivalent. */
    public synchronized void restore(WeatherSnapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        if (snapshot.seed != seed) throw new IllegalArgumentException("snapshot seed does not match simulation");
        field.clear();
        coldPools.clear();
        events.clear();
        lightningStrikes.clear();
        tornados.clear();
        lightningCount = 0L;
        intraCloudCount = 0L;
        cloudToCloudCount = 0L;
        cloudToGroundCount = 0L;
        nextLightningId = 1L;
        timeSeconds = snapshot.timeSeconds;
        nextStormId = snapshot.nextStormId;
        secondsUntilSpawn = snapshot.secondsUntilSpawn;
        boundaryCollisionCooldownSeconds = snapshot.boundaryCollisionCooldownSeconds;
        spawnRandom = new SeededRandom(snapshot.spawnRandomState);
        lightningCount = snapshot.lightningCount;
        intraCloudCount = snapshot.intraCloudCount;
        cloudToCloudCount = snapshot.cloudToCloudCount;
        cloudToGroundCount = snapshot.cloudToGroundCount;
        long maxLightningId = 0L;
        if (snapshot.lightningStrikes != null) {
            for (LightningStrike.Snapshot strikeSnapshot : snapshot.lightningStrikes) {
                if (strikeSnapshot == null) continue;
                LightningStrike strike = LightningStrike.fromSnapshot(strikeSnapshot);
                if (strike == null) continue;
                lightningStrikes.add(strike);
                maxLightningId = Math.max(maxLightningId, strike.id);
            }
        }
        nextLightningId = Math.max(snapshot.nextLightningId, maxLightningId + 1L);
        while (lightningStrikes.size() > lightningConfig.maxResidentStrikes) {
            lightningStrikes.remove(0);
        }
        for (StormSnapshot storm : snapshot.storms) {
            Storm restored = Storm.fromSnapshot(storm, config);
            restored.setInstabilityWeight(stormTuning.instabilityMaturityWeight);
            field.add(restored);
            if (snapshot.coldPools.isEmpty()) restoreColdPool(restored);
        }
        for (ColdPool.Snapshot pool : snapshot.coldPools) coldPools.add(ColdPool.fromSnapshot(pool));
        long maxTornadoId = 0L;
        if (snapshot.tornados != null) {
            for (Tornado.Snapshot tornadoSnapshot : snapshot.tornados) {
                if (tornadoSnapshot == null) continue;
                Tornado tornado = Tornado.fromSnapshot(tornadoSnapshot);
                if (tornado.id() <= 0L || tornados.containsKey(Long.valueOf(tornado.id()))) continue;
                tornados.put(Long.valueOf(tornado.id()), tornado);
                maxTornadoId = Math.max(maxTornadoId, tornado.id());
            }
        }
        long sanitizedNext = Math.max(1L, snapshot.nextTornadoId);
        if (maxTornadoId > 0L) {
            long afterMax = maxTornadoId == Long.MAX_VALUE ? Long.MAX_VALUE : maxTornadoId + 1L;
            sanitizedNext = Math.max(sanitizedNext, afterMax);
        }
        nextTornadoId = sanitizedNext;
        climatologyStats.restore(snapshot.climatology);
    }

    private double clampSpawnInterval(double value) {
        if (!Double.isFinite(value)) return config.spawnIntervalSeconds();
        return Math.max(1.0D, Math.min(7200.0D, value));
    }

    /** M6.3d opt-in multi-day regime forcing: bounded storm-track motion shift and seasonal frequency multiplier. */
    public synchronized void setClimateRegimeForcing(double motionX, double motionZ, double stormFrequencyMultiplier) {
        if (Double.isFinite(motionX) && Double.isFinite(motionZ)) {
            climateRegimeMotionX = Math.max(-5.0D, Math.min(5.0D, motionX));
            climateRegimeMotionZ = Math.max(-5.0D, Math.min(5.0D, motionZ));
            climateRegimeMotionActive = climateRegimeMotionX != 0.0D || climateRegimeMotionZ != 0.0D;
        } else {
            climateRegimeMotionX = 0.0D;
            climateRegimeMotionZ = 0.0D;
            climateRegimeMotionActive = false;
        }
        climateRegimeStormFrequencyMultiplier = Double.isFinite(stormFrequencyMultiplier)
            ? Math.max(0.25D, Math.min(2.0D, stormFrequencyMultiplier))
            : 1.0D;
    }

    public boolean climateRegimeMotionActive() {
        return climateRegimeMotionActive;
    }

    public double climateRegimeStormFrequencyMultiplier() {
        return climateRegimeStormFrequencyMultiplier;
    }

    public StormFidelityConfig fidelityConfig() {
        return fidelityConfig;
    }

    public StormClimatologyConfig climatologyConfig() {
        return climatologyConfig;
    }

    public StormClimatologyModel.Stats climatologyStats() {
        return climatologyStats;
    }

    public StormClimatologyModel.Envelope climatologyEnvelopeAt(double timeSeconds) {
        return StormClimatologyModel.envelopeAt(climatologyConfig, seed, timeSeconds);
    }

    /**
     * Deterministic debug/test hook that creates a linked nascent tornado for an active supercell. This hook
     * deliberately bypasses the forcing and dwell thresholds, but it respects the enabled flag, requires an
     * active, simulated, mature parent that is in the field, and respects the genesis cooldown and all
     * caps/counters (per-parent active cap, global cap, and per-storm spawned count). A successful spawn is
     * recorded through {@link Tornadogenesis#recordForcedSpawn(double)}. No random numbers are consumed.
     * Returns null when not permitted.
     */
    public synchronized Tornado spawnTestTornado(Storm parent) {
        return spawnDebugTestTornado(parent, false);
    }

    /** Debug/manual-validation helper: spawn a strong mature funnel-proxy tornado with stable forcing. */
    public synchronized Tornado spawnMatureTestTornado(Storm parent) {
        return spawnDebugTestTornado(parent, true);
    }

    private Tornado spawnDebugTestTornado(Storm parent, boolean mature) {
        if (parent == null || !parent.active() || parent.mode() != StormMode.SUPERCELL) return null;
        if (!config.tornadoesEnabled() || config.tornadoMaxActivePerSupercell() <= 0) return null;
        if (!field.storms()
            .contains(parent)) return null;
        if (parent.stage() != LifecycleStage.MATURE || !parent.simulated()) return null;
        Tornadogenesis genesis = parent.tornadogenesis();
        if (genesis == null || genesis.cooldownSeconds() > 0.0D
            || genesis.spawnedCount() >= effectiveTornadoMaxPerStorm()) return null;
        if (tornados.size() >= globalTornadoCap()) return null;
        if (activeTornadoCount(parent.id()) >= config.tornadoMaxActivePerSupercell()) return null;
        TornadoForcing.Result forcing = forcingFor(parent);
        Tornado tornado = mature ? spawnMatureDebugTornado(parent) : spawnGenesisTornado(parent, forcing);
        if (tornado == null) return null;
        tornado.setCycleIndex(genesis.spawnedCount() + 1);
        if (climatologyConfig.enabled) climatologyStats.recordTornado();
        genesis.recordForcedSpawn(effectiveTornadoCooldownSeconds());
        tornados.put(Long.valueOf(tornado.id()), tornado);
        log(
            new SimulationEvent(
                SimulationEvent.Type.TORNADO_GENESIS,
                timeSeconds,
                parent.id(),
                tornado.id(),
                tornado.x(),
                tornado.z(),
                (parent.moverHand() == null ? MoverHand.NONE : parent.moverHand()).name()
                    + (mature ? ", test-mature, stage=" : ", test, stage=")
                    + tornado.stage()
                        .name()
                    + ", forcing="
                    + round(tornado.forcing01())
                    + ", ef="
                    + tornado.intensity()
                        .label()));
        return tornado;
    }

    private Tornado spawnMatureDebugTornado(Storm parent) {
        long id = nextTornadoId++;
        StormRotation rotation = parent.rotation();
        double maxRadius = Math.max(Tornado.MIN_RADIUS, config.tornadoMaxRadiusMeters());
        double minDebugRadius = Math.min(maxRadius, Math.max(Tornado.MIN_RADIUS, 24.0D));
        double radius = clamp(0.28D * maxRadius, minDebugRadius, maxRadius);
        double tiltX = rotation == null ? 0.0D : rotation.tiltX();
        double tiltZ = rotation == null ? 0.0D : rotation.tiltZ();
        double strength = 0.85D;
        double condensation = 0.78D;
        double height = clamp(12.0D + 60.0D * strength + 20.0D, Tornado.MIN_HEIGHT, Tornado.MAX_HEIGHT);
        double wind = 20.0D + 72.0D * Math.pow(strength, 1.25D);
        double forcing = 0.80D;
        double vortexRadius = clamp(radius * (0.50D + 0.30D * condensation + 0.10D), 0.0D, 1000.0D);
        double debrisRadius = clamp(radius * (1.10D + 1.20D * strength * condensation), 0.0D, 1000.0D);
        Tornado.Snapshot snapshot = new Tornado.Snapshot(
            id,
            parent.id(),
            parent.x(),
            parent.z(),
            parent.vxBlocksPerSecond(),
            parent.vzBlocksPerSecond(),
            0.0D,
            TornadoStage.MATURE,
            0.0D,
            0.0D,
            0.0D,
            strength,
            radius,
            height,
            tiltX,
            tiltZ,
            condensation,
            wind,
            wind,
            forcing,
            0.0D,
            0.0D,
            0,
            0.0D,
            config.tornadoMaxLifetimeSeconds(),
            "debug-mature",
            false,
            "",
            1,
            0.0D,
            vortexRadius,
            debrisRadius);
        Tornado tornado = Tornado.fromSnapshot(snapshot);
        tornado.setDebugForcingOverride(forcing);
        return tornado;
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    /** Alias for {@link #spawnTestTornado(Storm)}. */
    public synchronized Tornado forceTornadoGenesis(Storm parent) {
        return spawnTestTornado(parent);
    }

    public synchronized void clear() {
        for (Storm storm : new ArrayList<Storm>(field.storms())) {
            storm.deactivate(-1L);
        }
        field.clear();
        coldPools.clear();
        events.clear();
        lightningStrikes.clear();
        tornados.clear();
        lightningCount = 0L;
        intraCloudCount = 0L;
        cloudToCloudCount = 0L;
        cloudToGroundCount = 0L;
        nextLightningId = 1L;
        timeSeconds = 0.0D;
        nextStormId = 1L;
        nextTornadoId = 1L;
        spawnRandom = new SeededRandom(SeededRandom.mix(seed, 0x5EED5EEDL));
        secondsUntilSpawn = config.initialSpawnDelaySeconds();
        boundaryCollisionCooldownSeconds = 0.0D;
    }

    private void createColdPool(Storm storm) {
        coldPools.add(
            new ColdPool(
                storm.id(),
                storm.x(),
                storm.z(),
                Math.max(32.0D, storm.targetRadiusMeters() * stormTuning.coldPoolRadiusFraction),
                stormTuning.coldPoolTemperaturePerIntensity * storm.peakIntensity(),
                stormTuning.coldPoolHumidityPerMoisture * storm.moisture(),
                stormTuning.coldPoolPressureHpa,
                0.0D,
                0.0D));
    }

    private void restoreColdPool(Storm storm) {
        coldPools.add(
            new ColdPool(
                storm.id(),
                storm.x(),
                storm.z(),
                Math.max(
                    32.0D,
                    storm.radiusMeters() * stormTuning.coldPoolRadiusFraction + storm.precipitationRate01() * 80.0D),
                stormTuning.coldPoolTemperaturePerIntensity * storm.peakIntensity(),
                stormTuning.coldPoolHumidityPerMoisture * storm.moisture(),
                stormTuning.coldPoolPressureHpa,
                0.0D,
                0.0D));
    }

    private void updateColdPool(Storm storm, double dtSeconds) {
        ColdPool pool = coldPools.get(storm.id());
        if (pool == null) return;
        pool.setPosition(storm.x(), storm.z());
        pool.updateDynamics(dtSeconds, storm.precipitationRate01(), storm.downdraft01(), storm.moisture());
        pool.setRadiusMeters(
            Math.max(
                32.0D,
                storm.radiusMeters() * stormTuning.coldPoolRadiusFraction + pool.precipitationRate01() * 80.0D));
        pool.setAnomalies(
            stormTuning.coldPoolTemperaturePerIntensity * storm.peakIntensity(),
            stormTuning.coldPoolHumidityPerMoisture * storm.moisture(),
            stormTuning.coldPoolPressureHpa);
    }

    private static double shiftTowardRange(double value, double min, double max, double bias, double weight) {
        if (bias >= 0.0D) return value + (max - value) * bias * weight;
        return value + (value - min) * bias * weight;
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    private static double mass(Storm storm) {
        return Math.max(1.0E-6D, storm.radiusMeters() * storm.radiusMeters() * storm.intensity());
    }

    private void log(SimulationEvent event) {
        if (events.size() >= MAX_EVENTS) events.remove(0);
        events.add(event);
    }

    public long seed() {
        return seed;
    }

    public SimulationConfig config() {
        return config;
    }

    public WeatherField field() {
        return field;
    }

    public ColdPoolField coldPools() {
        return coldPools;
    }

    public synchronized List<LightningStrike> lightningStrikes() {
        return Collections.unmodifiableList(new ArrayList<LightningStrike>(lightningStrikes));
    }

    /** Active tornados in deterministic insertion/id order. */
    public synchronized List<Tornado> tornados() {
        return Collections.unmodifiableList(new ArrayList<Tornado>(tornados.values()));
    }

    public synchronized Tornado tornadoById(long id) {
        return tornados.get(Long.valueOf(id));
    }

    public long lightningCount() {
        return lightningCount;
    }

    public long intraCloudCount() {
        return intraCloudCount;
    }

    public long cloudToCloudCount() {
        return cloudToCloudCount;
    }

    public long cloudToGroundCount() {
        return cloudToGroundCount;
    }

    public long nextLightningId() {
        return nextLightningId;
    }

    public LightningConfig lightningConfig() {
        return lightningConfig;
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    public synchronized List<SimulationEvent> events() {
        return Collections.unmodifiableList(new ArrayList<SimulationEvent>(events));
    }

    public long nextStormId() {
        return nextStormId;
    }

    public long nextTornadoId() {
        return nextTornadoId;
    }

    double boundaryCollisionCooldownSeconds() {
        return boundaryCollisionCooldownSeconds;
    }

    // Synchronized so the field/events/time reads below observe one coherent state. coldPools() still
    // returns the live ColdPoolField instance (StormColdPoolIntegrationTest), which is safe because
    // ColdPoolField.pools() now publishes immutable copy-on-write snapshots.
    public synchronized String status() {
        double maxIntensity = 0.0D;
        for (Storm storm : field.storms()) {
            if (!storm.active()) continue;
            maxIntensity = Math.max(maxIntensity, storm.intensity());
        }
        return "t=" + round(
            timeSeconds) + "s storms=" + field.size() + " maxI=" + round(maxIntensity) + " events=" + events.size();
    }

    private static double round(double value) {
        return Math.round(value * 100.0D) / 100.0D;
    }
}
