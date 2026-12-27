package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.AirMass;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassField;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassFrontField;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfileFactory;
import com.mrfuzzihead.fuzziweatherplus.climate.BaroclinicModel;
import com.mrfuzzihead.fuzziweatherplus.climate.BoundaryLayer;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeModel;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolFrontSource;
import com.mrfuzzihead.fuzziweatherplus.climate.CompositeFrontSource;
import com.mrfuzzihead.fuzziweatherplus.climate.ConvectiveDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.FrontField;
import com.mrfuzzihead.fuzziweatherplus.climate.FrontSource;
import com.mrfuzzihead.fuzziweatherplus.climate.JetAwareAtmosphericProfileFactory;
import com.mrfuzzihead.fuzziweatherplus.climate.JetCoupledFrontSource;
import com.mrfuzzihead.fuzziweatherplus.climate.JetStreamConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.JetStreamWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.LayeredWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.MoistureGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.MoistureSource;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureField;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonClock;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonTracker;
import com.mrfuzzihead.fuzziweatherplus.climate.SinusoidalWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticCoupledWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticDynamicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticJetWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.Temperature;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ConservationConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridBackground;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridStormInput;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.TerrainConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningTargetProvider;

/**
 * Pure-core assembly for the M2 coherent atmosphere.
 *
 * <p>
 * One runtime owns the moving air masses, explicit and derived fronts, pressure systems, shared cold pools, moisture
 * grid, layered wind and convective environment. All fields advance from one deterministic clock and one dt. The
 * composed {@link #sample(double, double)} result is the single input used by the storm simulation, so fronts,
 * pressure, moisture, outflow and wind cannot silently disagree about the environment.
 * </p>
 *
 * <p>
 * This class deliberately has no Minecraft, packet or rendering imports. It is the backend seam that a future
 * adapter can drive.
 * </p>
 */
public final class AtmosphericRuntime {

    private static final double DEFAULT_MAX_STEP_SECONDS = 1.0D;
    private static final double DEFAULT_MOISTURE_FRONT_GAIN = 0.25D;

    private final long seed;
    private final ClimateConfig climateConfig;
    private final SimulationConfig simulationConfig;
    private final ClimateMode mode;
    private final ClimateTuning tuning;
    private final SeasonClock seasonClock;
    private final WindSource baseWind;
    private final WindSource upperWind;
    private final WindSource surfaceWind;
    private WindSource wind;
    private final JetStreamConfig jetConfig;
    private final SynopticDynamicsConfig synopticDynamicsConfig;
    private final ConservationConfig conservationConfig;
    private final ResolvedConvectionConfig resolvedConvectionConfig;
    private final StormFidelityConfig stormFidelityConfig;
    private final StormClimatologyConfig stormClimatologyConfig;
    private final ClimateRegimeConfig climateRegimeConfig;
    private final ClimateRegimeModel climateRegimeModel;
    private final OceanMemoryConfig oceanMemoryConfig;
    private final HydrologyConfig hydrologyConfig;
    private final SeasonTracker seasonTracker;
    private ClimateRegimeModel.Envelope lastRegimeEnvelope = ClimateRegimeModel.DISABLED;
    private final BaroclinicModel baroclinicModel;
    private final SynopticJetWindSource synopticJet;
    private final boolean jetCoupled;
    private final AtmosphereGridConfig gridConfig;
    private final BoundaryLayerConfig boundaryConfig;
    private final SurfaceConfig surfaceConfig;
    private final TerrainConfig terrainConfig;
    private final MicrophysicsConfig microphysicsConfig;
    private final LightningConfig lightningConfig;
    private final AtmosphereGrid grid;
    private final GridBackground gridBackground;
    private final WindSource gridSteeringWind;
    private final AirMassField airMasses = new AirMassField();
    private final FrontField explicitFronts = new FrontField();
    private final AirMassFrontField derivedFronts;
    private final CompositeFrontSource fronts;
    private final PressureField pressureSystems = new PressureField();
    private final ColdPoolField coldPools = new ColdPoolField();
    private final MoistureGrid moisture;
    private final ClimateProvider climate;
    private final ClimateStormEnvironment stormClimate;
    private final ClimateConvectiveEnvironment environment;
    private final WeatherSimulation simulation;
    private final double maxStepSeconds;
    // Volatile so lock-free readers see the latest clock even between synchronized advances; all
    // writes happen while holding this runtime's monitor, in the same lock order (runtime -> simulation)
    // used by the synchronized mutating/reading methods below.
    private volatile long worldTimeTicks;
    private volatile double timeSeconds;

    private AtmosphericRuntime(Builder builder) {
        this.seed = builder.seed;
        this.climateConfig = builder.climateConfig;
        this.simulationConfig = builder.simulationConfig;
        this.mode = builder.mode;
        this.tuning = builder.tuning;
        this.seasonClock = builder.seasonClock == null ? new SeasonClock(climateConfig.daysPerSeason())
            : builder.seasonClock;
        this.baseWind = builder.baseWind;
        this.jetConfig = builder.jetConfig;
        this.gridConfig = builder.gridConfig;
        this.boundaryConfig = builder.boundaryConfig;
        this.surfaceConfig = builder.surfaceConfig;
        this.terrainConfig = builder.terrainConfig;
        this.microphysicsConfig = builder.microphysicsConfig;
        this.synopticDynamicsConfig = builder.synopticDynamicsConfig;
        this.conservationConfig = builder.conservationConfig;
        this.resolvedConvectionConfig = builder.resolvedConvectionConfig;
        this.stormFidelityConfig = builder.stormFidelityConfig;
        this.stormClimatologyConfig = builder.stormClimatologyConfig;
        this.climateRegimeConfig = builder.climateRegimeConfig;
        this.climateRegimeModel = new ClimateRegimeModel(this.climateRegimeConfig, seed);
        this.oceanMemoryConfig = builder.oceanMemoryConfig;
        this.hydrologyConfig = builder.hydrologyConfig;
        this.seasonTracker = SeasonTracker.from(this.seasonClock, climateConfig);
        this.baroclinicModel = new BaroclinicModel(this.synopticDynamicsConfig);
        this.lightningConfig = builder.lightningConfig;
        this.maxStepSeconds = builder.maxStepSeconds;
        this.synopticJet = new SynopticJetWindSource(this.jetConfig, pressureSystems, this.seasonClock);
        boolean legacyDefaultJet = !builder.jetStreamConfigured && !builder.upperWindExplicit
            && this.jetConfig.isLegacyEquivalent();
        if (builder.upperWindExplicit) {
            this.upperWind = builder.upperWind;
        } else if (legacyDefaultJet) {
            // Keep the original M2 jet band exactly for untouched configs and existing tests.
            this.upperWind = new JetStreamWindSource(0.0D, 0.0D, 24.0D, 0.0D, 1800.0D, 8000.0D, 12.0D);
        } else {
            this.upperWind = this.synopticJet;
        }
        this.jetCoupled = !builder.upperWindExplicit && this.jetConfig.affectsSynopticFields()
            && this.mode != ClimateMode.SIMPLE;

        this.derivedFronts = new AirMassFrontField(
            airMasses,
            tuning.front.defaultWidthMeters,
            tuning.front.maxPairDistanceMeters);
        this.fronts = new CompositeFrontSource(
            derivedFronts,
            explicitFronts,
            new ColdPoolFrontSource(coldPools, tuning.front));

        this.surfaceWind = new PressureWindSource(
            pressureSystems,
            baseWind,
            tuning.pressure.sampleStepMeters,
            tuning.pressure.coriolisParameter,
            tuning.pressure.airDensityKgPerM3,
            tuning.pressure.maxWindMps);
        if (mode == ClimateMode.SIMPLE) {
            this.wind = baseWind;
        } else if (upperWind == null) {
            this.wind = surfaceWind;
        } else {
            this.wind = new LayeredWindSource(surfaceWind, upperWind, tuning.pressure.jetUpperWeight);
        }
        if (this.synopticDynamicsConfig.enabled && this.mode != ClimateMode.SIMPLE) {
            this.wind = new SynopticCoupledWindSource(this.wind, explicitFronts, this.baroclinicModel);
        }

        this.moisture = builder.moistureGrid == null
            ? new MoistureGrid(
                builder.moistureOriginX,
                builder.moistureOriginZ,
                builder.moistureWidth,
                builder.moistureHeight,
                builder.moistureCellSizeMeters,
                builder.initialMoisture,
                new BoundaryMoistureSource(builder.source, fronts, builder.moistureFrontGain),
                tuning.moisture.maxStepSeconds,
                tuning.moisture.sourceRelaxationSeconds)
            : builder.moistureGrid;

        FrontSource climateFronts = jetCoupled ? new JetCoupledFrontSource(fronts, synopticJet, jetConfig) : fronts;
        this.climate = new ClimateProvider(
            builder.source,
            climateConfig,
            seasonClock,
            wind,
            climateFronts,
            airMasses,
            pressureSystems,
            moisture,
            mode,
            coldPools,
            builder.boundaryLayer);
        this.stormClimate = new ClimateStormEnvironment(climate, wind, new ClimateStormEnvironment.WorldTimeSupplier() {

            @Override
            public long nowTicks() {
                return worldTimeTicks;
            }
        }, moisture);
        AtmosphericProfileFactory profileFactory;
        if (builder.profileFactory != null) {
            profileFactory = builder.profileFactory;
        } else if (!builder.upperWindExplicit && !legacyDefaultJet && this.mode != ClimateMode.SIMPLE) {
            profileFactory = new JetAwareAtmosphericProfileFactory(synopticJet, jetConfig);
        } else {
            profileFactory = new StandardAtmosphericProfileFactory(upperWind);
        }
        final AtmosphericProfileFactory backgroundProfileFactory = profileFactory;
        this.gridBackground = new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return climate.sample(x, z, Math.round(timeSeconds * 20.0D));
            }

            @Override
            public com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile profileAt(double x, double z,
                double timeSeconds) {
                ClimateSample sample = surfaceSample(x, z, timeSeconds);
                return backgroundProfileFactory.profileAt(sample, x, z, timeSeconds);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                ClimateSample sample = surfaceSample(x, z, timeSeconds);
                double standard = Temperature
                    .pressureHpaAtElevation(sample.elevationMeters, climateConfig.seaLevelPressureHpa());
                return sample.pressureHpa - standard;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return synopticJet.sample(x, z, timeSeconds).streak01;
            }

            @Override
            public com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProperties surfacePropertiesAt(double x,
                double z, double timeSeconds) {
                if (builder.surfaceProvider != null) {
                    return builder.surfaceProvider.propertiesAt(x, z, timeSeconds, surfaceSample(x, z, timeSeconds));
                }
                ClimateSample sample = surfaceSample(x, z, timeSeconds);
                return com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProperties
                    .simple(sample == null ? 64.0D : sample.elevationMeters);
            }

            @Override
            public double yearFraction(double timeSeconds) {
                return seasonClock.yearFraction(Math.round(timeSeconds * 20.0D));
            }
        };
        boolean gridEnabled = this.gridConfig.enabled && this.mode != ClimateMode.SIMPLE;
        double gridOriginX = builder.gridOriginExplicit ? builder.gridOriginX : -this.gridConfig.extentMetersX() * 0.5D;
        double gridOriginZ = builder.gridOriginExplicit ? builder.gridOriginZ : -this.gridConfig.extentMetersZ() * 0.5D;
        this.grid = gridEnabled
            ? new AtmosphereGrid(
                this.gridConfig,
                this.boundaryConfig,
                this.surfaceConfig,
                this.terrainConfig,
                this.microphysicsConfig,
                this.conservationConfig,
                this.resolvedConvectionConfig,
                this.oceanMemoryConfig,
                this.hydrologyConfig,
                gridOriginX,
                gridOriginZ)
            : null;
        if (this.grid != null) this.grid.setClimateSeed(seed);
        final WindSource legacyWind = this.wind;
        this.gridSteeringWind = this.grid == null ? legacyWind : new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                if (grid != null && grid.isInitialized() && grid.contains(x, z)) {
                    return grid.surfaceWindXMps(x, z);
                }
                return legacyWind.windXMps(x, z, timeSeconds);
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                if (grid != null && grid.isInitialized() && grid.contains(x, z)) {
                    return grid.surfaceWindZMps(x, z);
                }
                return legacyWind.windZMps(x, z, timeSeconds);
            }
        };
        this.environment = new ClimateConvectiveEnvironment(
            stormClimate,
            profileFactory,
            mode,
            tuning.storm,
            this.grid);
        this.simulation = new WeatherSimulation(
            seed,
            simulationConfig,
            environment,
            tuning.storm,
            coldPools,
            lightningConfig,
            builder.lightningTargetProvider,
            this.stormFidelityConfig,
            this.stormClimatologyConfig);
    }

    public static Builder builder(long seed, ClimateSource source, ClimateConfig climateConfig,
        SimulationConfig simulationConfig) {
        return new Builder(seed, source, climateConfig, simulationConfig);
    }

    /** Advances the atmosphere and the storm field with no interest management. */
    public synchronized void advance(double seconds) {
        advance(seconds, null);
    }

    /**
     * Advances the atmosphere and the storm field. A null observer list means "simulate the whole field"; an empty
     * list means no players are present, so the storm simulation pauses offscreen cells.
     */
    public synchronized void advance(double seconds, List<WeatherObserver> observers) {
        if (Double.isNaN(seconds) || Double.isInfinite(seconds)) {
            throw new IllegalArgumentException("seconds must be finite");
        }
        if (!(seconds > 0.0D)) return;

        double remaining = seconds;
        while (remaining > 1.0E-9D) {
            double step = Math.min(remaining, maxStepSeconds);
            step(step, observers);
            remaining -= step;
        }
    }

    private void step(double dtSeconds, List<WeatherObserver> observers) {
        timeSeconds += dtSeconds;
        worldTimeTicks = Math.round(timeSeconds * 20.0D);
        ensureGridInitialized();
        SeasonTracker.SeasonState seasonState = seasonTracker.sample(worldTimeTicks);
        ClimateRegimeModel.Envelope regime = climateRegimeConfig.enabled
            ? climateRegimeModel.advance(dtSeconds, timeSeconds, seasonState)
            : ClimateRegimeModel.DISABLED;
        lastRegimeEnvelope = regime;
        simulation.setClimateRegimeForcing(
            regime.stormTrackShiftX * 1.5D,
            regime.stormTrackShiftZ * 1.5D,
            regime.stormFrequencyMultiplier);

        // Coupled baroclinic feedback mutates bounded pressure/front/air-mass anomalies before advection and uses
        // the jet/thermal wind and surface flow sampled from the current step. Disabled configs are a no-op.
        baroclinicModel
            .advance(dtSeconds, timeSeconds, airMasses, explicitFronts, pressureSystems, synopticJet, surfaceWind);
        // Move the synoptic fields before sampling the new step. The wind field itself is derived from pressure, so
        // the order is deliberate: advect the masses/fronts, rebuild boundaries, then move the pressure systems.
        if (jetCoupled) {
            airMasses.advance(dtSeconds, wind, 1.0D, timeSeconds);
            explicitFronts.advance(dtSeconds, wind, 1.0D, timeSeconds);
        } else {
            airMasses.advance(dtSeconds, wind, 1.0D);
            explicitFronts.advance(dtSeconds, wind, 1.0D);
        }
        explicitFronts.mergeCollidingFronts(tuning.front.occlusionDistanceMeters);
        derivedFronts.rebuild(dtSeconds);
        if (grid != null) {
            pressureSystems.advance(
                dtSeconds,
                gridSteeringWind,
                gridConfig.pressureSteering,
                gridConfig.pressureSteerMaxMps,
                timeSeconds);
        } else {
            pressureSystems.advance(dtSeconds);
        }
        moisture.advance(dtSeconds, wind);
        simulation.tickSeconds(dtSeconds, observers);
        if (grid != null) {
            grid.accumulate(dtSeconds);
            double interval = gridConfig.updateIntervalSeconds;
            if (grid.pendingSeconds() >= interval - 1.0E-9D) {
                double updateSeconds = grid.takePending();
                grid.advance(
                    updateSeconds,
                    timeSeconds,
                    ClimateProvider.dayFraction(worldTimeTicks),
                    gridBackground,
                    stormInputs(),
                    climateRegimeConfig.enabled ? lastRegimeEnvelope : null);
            }
        }
    }

    private void ensureGridInitialized() {
        if (grid != null && !grid.isInitialized()) {
            grid.initialize(gridBackground, timeSeconds);
        }
    }

    private List<GridStormInput> stormInputs() {
        List<GridStormInput> inputs = new ArrayList<GridStormInput>();
        for (Storm storm : simulation.field()
            .storms()) {
            if (!storm.active()) continue;
            com.mrfuzzihead.fuzziweatherplus.climate.ColdPool pool = coldPools.get(storm.id());
            inputs.add(
                new GridStormInput(
                    storm.id(),
                    storm.x(),
                    storm.z(),
                    storm.radiusMeters(),
                    storm.precipitationRate01(),
                    storm.downdraft01(),
                    pool == null ? 0.0D : pool.strength01(),
                    storm.anvil01(),
                    storm.outflow01(),
                    storm.precipitationEfficiency01(),
                    storm.hailSizeMm()));
        }
        return inputs;
    }

    /** Applies any pending grid update before a caller samples or reports final state. */
    public synchronized void flushGrid() {
        if (grid == null) return;
        ensureGridInitialized();
        double pending = grid.takePending();
        if (pending > 1.0E-9D) {
            grid.advance(
                pending,
                timeSeconds,
                ClimateProvider.dayFraction(worldTimeTicks),
                gridBackground,
                stormInputs(),
                climateRegimeConfig.enabled ? lastRegimeEnvelope : null);
        }
    }

    public synchronized AtmosphericSnapshot snapshot() {
        java.util.List<AirMass.Snapshot> airMassSnapshots = new java.util.ArrayList<AirMass.Snapshot>();
        for (AirMass mass : airMasses.masses()) airMassSnapshots.add(mass.snapshot());
        java.util.List<Front.Snapshot> frontSnapshots = new java.util.ArrayList<Front.Snapshot>();
        for (Front front : explicitFronts.fronts()) frontSnapshots.add(front.snapshot());
        java.util.List<PressureSystem.Snapshot> pressureSnapshots = new java.util.ArrayList<PressureSystem.Snapshot>();
        for (PressureSystem system : pressureSystems.systems()) pressureSnapshots.add(system.snapshot());
        return new AtmosphericSnapshot(
            timeSeconds,
            worldTimeTicks,
            airMassSnapshots,
            frontSnapshots,
            derivedFronts.snapshot(),
            pressureSnapshots,
            moisture.snapshot(),
            simulation.snapshot(),
            grid == null ? null : grid.snapshot(),
            synopticDynamicsConfig.enabled ? baroclinicModel.snapshot() : null,
            climateRegimeConfig.enabled ? climateRegimeModel.snapshot() : null);
    }

    public synchronized void restore(AtmosphericSnapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        timeSeconds = snapshot.timeSeconds;
        worldTimeTicks = snapshot.worldTimeTicks;
        airMasses.clear();
        for (AirMass.Snapshot mass : snapshot.airMasses) airMasses.add(AirMass.fromSnapshot(mass));
        explicitFronts.clear();
        for (Front.Snapshot front : snapshot.fronts) explicitFronts.add(Front.fromSnapshot(front));
        pressureSystems.clear();
        for (PressureSystem.Snapshot system : snapshot.pressureSystems) {
            pressureSystems.add(PressureSystem.fromSnapshot(system));
        }
        moisture.restore(snapshot.moisture);
        derivedFronts.restore(snapshot.derivedFronts);
        simulation.restore(snapshot.simulation);
        if (grid != null) {
            if (snapshot.grid != null) {
                grid.restore(snapshot.grid);
            } else {
                grid.reset();
            }
        }
        baroclinicModel.restore(snapshot.baroclinic);
        if (climateRegimeConfig.enabled) {
            climateRegimeModel.restore(snapshot.climateRegime);
            lastRegimeEnvelope = climateRegimeModel.current();
        } else {
            climateRegimeModel.reset();
            lastRegimeEnvelope = ClimateRegimeModel.DISABLED;
        }
        environment.invalidateCache();
    }

    /** Restores only the storm field, used by the Minecraft persistence adapter while synoptic fields restart. */
    public synchronized void restoreSimulation(WeatherSnapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        simulation.restore(snapshot);
        timeSeconds = snapshot.timeSeconds;
        worldTimeTicks = Math.round(timeSeconds * 20.0D);
        if (grid != null) grid.reset();
        environment.invalidateCache();
    }

    public synchronized ClimateSample sample(double x, double z) {
        ensureGridInitialized();
        if (grid != null && grid.contains(x, z)) {
            return grid.sampleClimate(x, z, timeSeconds);
        }
        return climate.sample(x, z, worldTimeTicks);
    }

    public synchronized ConvectiveDiagnostics diagnosticsAt(double x, double z) {
        ensureGridInitialized();
        return environment.diagnosticsAt(x, z, timeSeconds);
    }

    public synchronized GridStormInput[] gridStormInputs() {
        return stormInputs().toArray(new GridStormInput[0]);
    }

    public SeasonTracker seasonTracker() {
        return seasonTracker;
    }

    public synchronized SeasonTracker.SeasonState seasonState() {
        return seasonTracker.sample(worldTimeTicks);
    }

    public ClimateRegimeConfig climateRegimeConfig() {
        return climateRegimeConfig;
    }

    public synchronized ClimateRegimeModel climateRegimeModel() {
        return climateRegimeModel;
    }

    public synchronized ClimateRegimeModel.Envelope climateRegimeEnvelope() {
        if (!climateRegimeConfig.enabled) return ClimateRegimeModel.DISABLED;
        return climateRegimeModel.initialized() ? climateRegimeModel.current() : lastRegimeEnvelope;
    }

    public OceanMemoryConfig oceanMemoryConfig() {
        return oceanMemoryConfig;
    }

    public HydrologyConfig hydrologyConfig() {
        return hydrologyConfig;
    }

    public synchronized void addAirMass(AirMass mass) {
        airMasses.add(mass);
        derivedFronts.rebuild();
    }

    public synchronized void addFront(Front front) {
        explicitFronts.add(front);
    }

    public synchronized void addPressureSystem(PressureSystem system) {
        pressureSystems.add(system);
    }

    public synchronized Storm spawnStorm(StormMode mode, double x, double z) {
        return simulation.spawnStorm(mode, x, z);
    }

    public synchronized Storm spawnMatureStorm(StormMode mode, double x, double z) {
        return simulation.spawnMatureStorm(mode, x, z);
    }

    public AirMassField airMasses() {
        return airMasses;
    }

    public FrontField explicitFronts() {
        return explicitFronts;
    }

    public FrontField derivedFronts() {
        return derivedFronts.fronts();
    }

    public PressureField pressureSystems() {
        return pressureSystems;
    }

    public ColdPoolField coldPools() {
        return coldPools;
    }

    public MoistureGrid moisture() {
        return moisture;
    }

    public WindSource wind() {
        return wind;
    }

    public WindSource surfaceWind() {
        return surfaceWind;
    }

    public WindSource upperWind() {
        return upperWind;
    }

    /** Configured jet-stream tuning, whether or not the legacy-compatible path is active. */
    public JetStreamConfig jetConfig() {
        return jetConfig;
    }

    /** Pure jet sampler used for diagnostics and by the coupled wind/profile/front path. */
    public SynopticJetWindSource synopticJet() {
        return synopticJet;
    }

    /** True when the enhanced jet is driving synoptic advection, frontal lift and vertical profiles. */
    public boolean jetCoupled() {
        return jetCoupled;
    }

    public AtmosphereGrid grid() {
        return grid;
    }

    public AtmosphereGridConfig gridConfig() {
        return gridConfig;
    }

    public BoundaryLayerConfig boundaryConfig() {
        return boundaryConfig;
    }

    public SurfaceConfig surfaceConfig() {
        return surfaceConfig;
    }

    public TerrainConfig terrainConfig() {
        return terrainConfig;
    }

    public MicrophysicsConfig microphysicsConfig() {
        return microphysicsConfig;
    }

    public LightningConfig lightningConfig() {
        return lightningConfig;
    }

    public SynopticDynamicsConfig synopticDynamicsConfig() {
        return synopticDynamicsConfig;
    }

    public ConservationConfig conservationConfig() {
        return conservationConfig;
    }

    public ResolvedConvectionConfig resolvedConvectionConfig() {
        return resolvedConvectionConfig;
    }

    public BaroclinicModel baroclinicModel() {
        return baroclinicModel;
    }

    public StormFidelityConfig stormFidelityConfig() {
        return stormFidelityConfig;
    }

    public StormClimatologyConfig stormClimatologyConfig() {
        return stormClimatologyConfig;
    }

    public ClimateProvider climate() {
        return climate;
    }

    public ClimateStormEnvironment stormClimate() {
        return stormClimate;
    }

    public ClimateConvectiveEnvironment environment() {
        return environment;
    }

    public WeatherSimulation simulation() {
        return simulation;
    }

    public long seed() {
        return seed;
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    public long worldTimeTicks() {
        return worldTimeTicks;
    }

    public double maxStepSeconds() {
        return maxStepSeconds;
    }

    public static final class Builder {

        private final long seed;
        private final ClimateSource source;
        private final ClimateConfig climateConfig;
        private final SimulationConfig simulationConfig;
        private ClimateMode mode = ClimateMode.SIMULATION;
        private ClimateTuning tuning = ClimateTuning.defaults();
        private SeasonClock seasonClock;
        private BoundaryLayer boundaryLayer = BoundaryLayer.none();
        private WindSource baseWind = new SinusoidalWindSource();
        private WindSource upperWind = new JetStreamWindSource(0.0D, 0.0D, 24.0D, 0.0D, 1800.0D, 8000.0D, 12.0D);
        private boolean upperWindExplicit;
        private JetStreamConfig jetConfig = JetStreamConfig.defaults();
        private boolean jetStreamConfigured;
        private AtmosphereGridConfig gridConfig = AtmosphereGridConfig.defaults();
        private BoundaryLayerConfig boundaryConfig = BoundaryLayerConfig.defaults();
        private SurfaceConfig surfaceConfig = SurfaceConfig.defaults();
        private TerrainConfig terrainConfig = TerrainConfig.defaults();
        private MicrophysicsConfig microphysicsConfig = MicrophysicsConfig.defaults();
        private SynopticDynamicsConfig synopticDynamicsConfig = SynopticDynamicsConfig.defaults();
        private ConservationConfig conservationConfig = ConservationConfig.defaults();
        private ResolvedConvectionConfig resolvedConvectionConfig = ResolvedConvectionConfig.defaults();
        private StormFidelityConfig stormFidelityConfig = StormFidelityConfig.defaults();
        private StormClimatologyConfig stormClimatologyConfig = StormClimatologyConfig.defaults();
        private ClimateRegimeConfig climateRegimeConfig = ClimateRegimeConfig.defaults();
        private OceanMemoryConfig oceanMemoryConfig = OceanMemoryConfig.defaults();
        private HydrologyConfig hydrologyConfig = HydrologyConfig.defaults();
        private LightningConfig lightningConfig = LightningConfig.defaults();
        private LightningTargetProvider lightningTargetProvider = LightningTargetProvider.PROPOSED;
        private GridSurfaceProvider surfaceProvider;
        private boolean gridOriginExplicit;
        private double gridOriginX;
        private double gridOriginZ;
        private MoistureGrid moistureGrid;
        private AtmosphericProfileFactory profileFactory;
        private double maxStepSeconds = DEFAULT_MAX_STEP_SECONDS;
        private double moistureOriginX = -2048.0D;
        private double moistureOriginZ = -2048.0D;
        private int moistureWidth = 128;
        private int moistureHeight = 128;
        private double moistureCellSizeMeters = 32.0D;
        private double initialMoisture = 0.5D;
        private double moistureFrontGain = DEFAULT_MOISTURE_FRONT_GAIN;

        private Builder(long seed, ClimateSource source, ClimateConfig climateConfig,
            SimulationConfig simulationConfig) {
            if (source == null) throw new IllegalArgumentException("source");
            if (climateConfig == null) throw new IllegalArgumentException("climateConfig");
            if (simulationConfig == null) throw new IllegalArgumentException("simulationConfig");
            this.seed = seed;
            this.source = source;
            this.climateConfig = climateConfig;
            this.simulationConfig = simulationConfig;
        }

        public Builder mode(ClimateMode mode) {
            this.mode = mode == null ? ClimateMode.SIMULATION : mode;
            return this;
        }

        public Builder tuning(ClimateTuning tuning) {
            if (tuning == null) throw new IllegalArgumentException("tuning");
            this.tuning = tuning;
            return this;
        }

        public Builder seasonClock(SeasonClock seasonClock) {
            this.seasonClock = seasonClock;
            return this;
        }

        public Builder boundaryLayer(BoundaryLayer boundaryLayer) {
            this.boundaryLayer = boundaryLayer == null ? BoundaryLayer.none() : boundaryLayer;
            return this;
        }

        public Builder baseWind(WindSource baseWind) {
            if (baseWind == null) throw new IllegalArgumentException("baseWind");
            this.baseWind = baseWind;
            return this;
        }

        public Builder upperWind(WindSource upperWind) {
            this.upperWind = upperWind;
            this.upperWindExplicit = true;
            return this;
        }

        /**
         * Enables the bounded synoptic jet model. An explicit {@link #upperWind(WindSource)} still wins, and the
         * default config remains equivalent to the original M2 jet band.
         */
        public Builder jetStream(JetStreamConfig jetConfig) {
            if (jetConfig == null) throw new IllegalArgumentException("jetConfig");
            this.jetConfig = jetConfig;
            this.jetStreamConfigured = true;
            return this;
        }

        public Builder moistureGrid(MoistureGrid moistureGrid) {
            this.moistureGrid = moistureGrid;
            return this;
        }

        /** Enables/configures the optional bounded multi-level atmosphere grid (disabled by default). */
        public Builder gridConfig(AtmosphereGridConfig gridConfig) {
            if (gridConfig == null) throw new IllegalArgumentException("gridConfig");
            this.gridConfig = gridConfig;
            return this;
        }

        public Builder boundaryConfig(BoundaryLayerConfig boundaryConfig) {
            if (boundaryConfig == null) throw new IllegalArgumentException("boundaryConfig");
            this.boundaryConfig = boundaryConfig;
            return this;
        }

        public Builder surfaceConfig(SurfaceConfig surfaceConfig) {
            if (surfaceConfig == null) throw new IllegalArgumentException("surfaceConfig");
            this.surfaceConfig = surfaceConfig;
            return this;
        }

        public Builder terrainConfig(TerrainConfig terrainConfig) {
            if (terrainConfig == null) throw new IllegalArgumentException("terrainConfig");
            this.terrainConfig = terrainConfig;
            return this;
        }

        public Builder microphysicsConfig(MicrophysicsConfig microphysicsConfig) {
            if (microphysicsConfig == null) throw new IllegalArgumentException("microphysicsConfig");
            this.microphysicsConfig = microphysicsConfig;
            return this;
        }

        public Builder synopticDynamicsConfig(SynopticDynamicsConfig synopticDynamicsConfig) {
            if (synopticDynamicsConfig == null) throw new IllegalArgumentException("synopticDynamicsConfig");
            this.synopticDynamicsConfig = synopticDynamicsConfig;
            return this;
        }

        public Builder conservationConfig(ConservationConfig conservationConfig) {
            if (conservationConfig == null) throw new IllegalArgumentException("conservationConfig");
            this.conservationConfig = conservationConfig;
            return this;
        }

        public Builder resolvedConvectionConfig(ResolvedConvectionConfig resolvedConvectionConfig) {
            if (resolvedConvectionConfig == null) throw new IllegalArgumentException("resolvedConvectionConfig");
            this.resolvedConvectionConfig = resolvedConvectionConfig;
            return this;
        }

        public Builder stormFidelityConfig(StormFidelityConfig stormFidelityConfig) {
            if (stormFidelityConfig == null) throw new IllegalArgumentException("stormFidelityConfig");
            this.stormFidelityConfig = stormFidelityConfig;
            return this;
        }

        public Builder stormClimatologyConfig(StormClimatologyConfig stormClimatologyConfig) {
            if (stormClimatologyConfig == null) throw new IllegalArgumentException("stormClimatologyConfig");
            this.stormClimatologyConfig = stormClimatologyConfig;
            return this;
        }

        public Builder climateRegimeConfig(ClimateRegimeConfig climateRegimeConfig) {
            if (climateRegimeConfig == null) throw new IllegalArgumentException("climateRegimeConfig");
            this.climateRegimeConfig = climateRegimeConfig;
            return this;
        }

        public Builder oceanMemoryConfig(OceanMemoryConfig oceanMemoryConfig) {
            if (oceanMemoryConfig == null) throw new IllegalArgumentException("oceanMemoryConfig");
            this.oceanMemoryConfig = oceanMemoryConfig;
            return this;
        }

        public Builder hydrologyConfig(HydrologyConfig hydrologyConfig) {
            if (hydrologyConfig == null) throw new IllegalArgumentException("hydrologyConfig");
            this.hydrologyConfig = hydrologyConfig;
            return this;
        }

        public Builder lightningConfig(LightningConfig lightningConfig) {
            if (lightningConfig == null) throw new IllegalArgumentException("lightningConfig");
            this.lightningConfig = lightningConfig;
            return this;
        }

        public Builder lightningTargetProvider(LightningTargetProvider lightningTargetProvider) {
            this.lightningTargetProvider = lightningTargetProvider == null ? LightningTargetProvider.PROPOSED
                : lightningTargetProvider;
            return this;
        }

        public Builder surfaceProvider(GridSurfaceProvider surfaceProvider) {
            this.surfaceProvider = surfaceProvider;
            return this;
        }

        public Builder gridOrigin(double originX, double originZ) {
            if (!Double.isFinite(originX) || !Double.isFinite(originZ)) {
                throw new IllegalArgumentException("grid origin must be finite");
            }
            this.gridOriginX = originX;
            this.gridOriginZ = originZ;
            this.gridOriginExplicit = true;
            return this;
        }

        public Builder profileFactory(AtmosphericProfileFactory profileFactory) {
            this.profileFactory = profileFactory;
            return this;
        }

        public Builder maxStepSeconds(double maxStepSeconds) {
            if (!(maxStepSeconds > 0.0D) || !Double.isFinite(maxStepSeconds)) {
                throw new IllegalArgumentException("maxStepSeconds must be finite and positive");
            }
            this.maxStepSeconds = maxStepSeconds;
            return this;
        }

        public Builder moistureGrid(double originX, double originZ, int width, int height, double cellSizeMeters,
            double initialHumidity, double frontGain) {
            if (!(initialHumidity >= 0.0D) || initialHumidity > 1.0D) {
                throw new IllegalArgumentException("initialHumidity must be in 0..1");
            }
            if (!(frontGain >= 0.0D) || !Double.isFinite(frontGain)) {
                throw new IllegalArgumentException("frontGain must be finite and non-negative");
            }
            this.moistureOriginX = originX;
            this.moistureOriginZ = originZ;
            this.moistureWidth = width;
            this.moistureHeight = height;
            this.moistureCellSizeMeters = cellSizeMeters;
            this.initialMoisture = initialHumidity;
            this.moistureFrontGain = frontGain;
            return this;
        }

        public AtmosphericRuntime build() {
            return new AtmosphericRuntime(this);
        }
    }

    private static final class BoundaryMoistureSource implements MoistureSource {

        private final ClimateSource source;
        private final FrontSource fronts;
        private final double frontGain;

        private BoundaryMoistureSource(ClimateSource source, FrontSource fronts, double frontGain) {
            this.source = source;
            this.fronts = fronts;
            this.frontGain = frontGain;
        }

        @Override
        public double moistureTargetAt(double x, double z, double timeSeconds) {
            double base = source.sample(x, z).relativeHumidity;
            double lift = fronts.sample(x, z, timeSeconds).lift01;
            double target = base + lift * frontGain;
            if (target < 0.0D) return 0.0D;
            if (target > 1.0D) return 1.0D;
            return target;
        }
    }
}
