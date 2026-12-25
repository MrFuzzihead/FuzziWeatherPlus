package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.AirMass;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassField;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassFrontField;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfileFactory;
import com.mrfuzzihead.fuzziweatherplus.climate.BoundaryLayer;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateProvider;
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
import com.mrfuzzihead.fuzziweatherplus.climate.SinusoidalWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticJetWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;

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
    private final WindSource wind;
    private final JetStreamConfig jetConfig;
    private final SynopticJetWindSource synopticJet;
    private final boolean jetCoupled;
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
        this.environment = new ClimateConvectiveEnvironment(stormClimate, profileFactory, mode, tuning.storm);
        this.simulation = new WeatherSimulation(seed, simulationConfig, environment, tuning.storm, coldPools);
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
        pressureSystems.advance(dtSeconds);
        moisture.advance(dtSeconds, wind);
        simulation.tickSeconds(dtSeconds, observers);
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
            simulation.snapshot());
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
    }

    /** Restores only the storm field, used by the Minecraft persistence adapter while synoptic fields restart. */
    public synchronized void restoreSimulation(WeatherSnapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        simulation.restore(snapshot);
        timeSeconds = snapshot.timeSeconds;
        worldTimeTicks = Math.round(timeSeconds * 20.0D);
    }

    public synchronized ClimateSample sample(double x, double z) {
        return climate.sample(x, z, worldTimeTicks);
    }

    public synchronized ConvectiveDiagnostics diagnosticsAt(double x, double z) {
        return environment.diagnosticsAt(x, z, timeSeconds);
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
