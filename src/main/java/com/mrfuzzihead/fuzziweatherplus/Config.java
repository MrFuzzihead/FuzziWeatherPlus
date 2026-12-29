package com.mrfuzzihead.fuzziweatherplus;

import java.io.File;
import java.util.Locale;

import net.minecraftforge.common.config.Configuration;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.JetStreamConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticDynamicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.TemperatureUnit;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ConservationConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.TerrainConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormClimatologyConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormFidelityConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormProfile;

/**
 * Runtime configuration.
 *
 * <p>
 * The global rain/thunder state is a compatibility projection, not the weather simulation. The projection policy
 * below is a fallback for mods that cannot be made positional; tile/entity/block ticks get exact local weather from
 * the context layer.
 *
 * <p>
 * This class contains the live Forge-facing knobs and maps the simulation categories into
 * {@link com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig}. See {@code docs/CONFIGURATION.md} for the
 * human-readable catalogue, defaults and tuning recipes.
 * </p>
 * </p>
 */
public class Config {

    public static final String CATEGORY_GENERAL = "general";
    public static final String CATEGORY_WEATHER = "weather";
    public static final String CATEGORY_WEATHER_FREQUENCY = "weather.frequency";
    public static final String CATEGORY_WEATHER_LIFECYCLE = "weather.lifecycle";
    public static final String CATEGORY_WEATHER_SIZE = "weather.size";
    public static final String CATEGORY_WEATHER_MOISTURE = "weather.moisture";
    public static final String CATEGORY_WEATHER_MOVEMENT = "weather.movement";
    public static final String CATEGORY_WEATHER_MERGING = "weather.merging";
    public static final String CATEGORY_WEATHER_SUPERCELL = "weather.supercell";
    public static final String CATEGORY_WEATHER_TORNADO = "weather.tornado";
    public static final String CATEGORY_WEATHER_INTEREST = "weather.interest";
    public static final String CATEGORY_WEATHER_PROFILE = "weather.profile.single_cell";
    public static final String CATEGORY_WEATHER_SEVERE = "weather.severe";
    public static final String CATEGORY_WEATHER_VISUALS = "weather.visuals";
    public static final String CATEGORY_WEATHER_AWARENESS = "weather.awareness";
    public static final String CATEGORY_WEATHER_EXPOSURE = "weather.exposure";
    public static final String CATEGORY_WEATHER_SNOW = "weather.snow";
    public static final String CATEGORY_CLIMATE = "weather.climate";
    public static final String CATEGORY_WEATHER_JET = "weather.jet";
    public static final String CATEGORY_WEATHER_GRID = "weather.grid";
    public static final String CATEGORY_WEATHER_BOUNDARY = "weather.boundary";
    public static final String CATEGORY_WEATHER_SURFACE = "weather.surface";
    public static final String CATEGORY_WEATHER_TERRAIN = "weather.terrain";
    public static final String CATEGORY_WEATHER_MICROPHYSICS = "weather.microphysics";
    public static final String CATEGORY_WEATHER_HAZARDS = "weather.hazards";
    public static final String CATEGORY_WEATHER_WARNINGS = "weather.warnings";
    public static final String CATEGORY_WEATHER_VERIFICATION = "weather.verification";
    public static final String CATEGORY_WEATHER_LIGHTNING = "weather.lightning";
    public static final String CATEGORY_WEATHER_SYNOPTIC = "weather.synoptic";
    public static final String CATEGORY_WEATHER_CONSERVATION = "weather.conservation";
    public static final String CATEGORY_WEATHER_CONVECTION = "weather.convection";
    public static final String CATEGORY_WEATHER_FIDELITY = "weather.fidelity";
    public static final String CATEGORY_WEATHER_CLIMATOLOGY = "weather.climatology";
    public static final String CATEGORY_WEATHER_REGIMES = "weather.regimes";
    public static final String CATEGORY_WEATHER_OCEAN = "weather.ocean";
    public static final String CATEGORY_WEATHER_HYDROLOGY = "weather.hydrology";
    public static final String CATEGORY_WEATHER_ENSEMBLE = "weather.ensemble";
    public static final String CATEGORY_WEATHER_ASSIMILATION = "weather.assimilation";
    public static final String CATEGORY_WEATHER_CALIBRATION = "weather.calibration";
    public static final String CATEGORY_WEATHER_PREDICTIVE = "weather.predictive";
    public static final String CATEGORY_WEATHER_GRIDSYNC = "weather.gridsync";
    public static final String CATEGORY_WEATHER_DOMAINS = "weather.domains";
    public static final String CATEGORY_DEBUG = "debug";

    public static final String OWNERSHIP_OUR_SYSTEM = "OUR_SYSTEM";
    public static final String OWNERSHIP_DEFER = "DEFER";
    public static final String OWNERSHIP_VANILLA = "VANILLA";

    public static final String PROJECTION_NEAR_PLAYER = "ANY_ACTIVE_NEAR_PLAYER";
    public static final String PROJECTION_ANY_SYSTEM = "ANY_ACTIVE_SYSTEM";

    public static final String WRITER_BRIDGE = "BRIDGE";
    public static final String WRITER_IGNORE = "IGNORE";

    public static final String CLIMATE_MODE_SIMPLE = "SIMPLE";
    public static final String CLIMATE_MODE_SIMULATION = "SIMULATION";

    public static boolean debug = false;
    public static boolean debugStormOutlines = false;
    public static boolean enableLightning = true;
    // M6.3a lightning electrification/targeting/gameplay tuning (weather.lightning category).
    public static double lightningChargeBuildRate = 0.12D;
    public static double lightningChargeDecayRate = 0.08D;
    public static double lightningOnsetCharge01 = 0.30D;
    public static double lightningShutdownCharge01 = 0.15D;
    public static double lightningMinIntensity01 = 0.35D;
    public static double lightningMinMoisture01 = 0.20D;
    public static double lightningUpdraftWeight = 0.45D;
    public static double lightningIceWeight = 0.35D;
    public static double lightningInstabilityWeight = 0.20D;
    public static double lightningIcChance = 0.65D;
    public static double lightningCcChance = 0.20D;
    public static double lightningCgChance = 0.15D;
    public static double lightningMinFlashIntervalSeconds = 1.5D;
    public static double lightningMaxFlashIntervalSeconds = 8.0D;
    public static double lightningGroundStrikeRadiusFraction = 0.85D;
    public static double lightningCloudStrikeSpreadFactor = 0.65D;
    public static int lightningLeaderSegments = 8;
    public static int lightningMaxBranches = 4;
    public static double lightningBranchLengthFraction = 0.35D;
    public static int lightningMaxResidentStrikes = 64;
    public static boolean lightningGameplayEffects = true;
    public static double lightningEntityTargetChance = 0.12D;
    public static boolean lightningPreferHighGround = true;
    public static String lightningConductorBlockTokens = "lightning_rod,lightningrod";
    public static boolean enableHail = true;
    public static boolean enableCloudProxies = true;
    public static double cloudBaseY = 192.0D;
    public static boolean enableDistantPrecipitation = true;
    public static boolean enableWindParticles = true;
    public static boolean enableWindAudio = true;
    public static boolean enableSirenBlock = true;
    public static double sirenRadiusBlocks = 256.0D;
    public static int sirenCooldownTicks = 1200;
    public static double awarenessRangeBlocks = 2048.0D;
    public static double forecastHorizonSeconds = 1800.0D;
    public static boolean detailedBarometer = false;

    // M5 living weather interaction.
    public static boolean enableExposure = true;
    public static boolean enableExposureEffects = true;
    public static boolean enableExposureHud = true;
    public static boolean detailedExposureHud = false;
    public static int exposureSampleIntervalTicks = 10;
    public static int exposureSyncIntervalTicks = 10;
    public static int exposureShelterScanHeight = 24;
    public static int exposureHeatRadiusBlocks = 4;
    public static int exposureMaxSamplingScansPerTick = 8;
    public static double exposureChillEffectThreshold = 0.35D;
    public static double exposureMovementPenaltyMax = 0.10D;
    public static double exposureMiningPenaltyMax = 0.08D;
    public static String exposureGlassBlockNames = ExposureConfig.DEFAULT_GLASS_BLOCK_NAMES;
    public static String exposureHeatBlockNames = ExposureConfig.DEFAULT_HEAT_BLOCK_NAMES;

    public static boolean enableSnowAccumulation = false;
    public static boolean enableSnowMelt = true;
    public static int snowTickIntervalTicks = 5;
    public static int snowMaxOpsPerTick = 2;
    public static int snowMeltMaxOpsPerTick = 2;
    public static int snowRadiusBlocks = 32;
    public static double snowMinIntensity = 0.35D;
    public static double snowMaxTemperatureCelsius = 0.5D;
    public static double snowMeltMinTemperatureCelsius = 1.0D;
    public static int snowAttemptsPerOperation = 4;

    public static boolean enableLocalizedWeather = true;
    public static boolean enableSimulationRuntime = true;
    public static String ownership = OWNERSHIP_OUR_SYSTEM;
    public static String globalProjection = PROJECTION_NEAR_PLAYER;
    public static String writerMode = WRITER_BRIDGE;
    public static boolean clearStormsOnSleep = false;

    public static int writerRadius = 64;
    public static int writerDurationTicks = 6000;
    public static int globalWriterRadius = 8192;

    // Simulation knobs. These are loaded from Forge config and mapped to the headless weather runtime.
    public static boolean simAutoSpawn = true;
    public static int simMaxStorms = 12;
    public static double simSpawnIntervalSeconds = 300.0D;
    public static double simInitialSpawnDelaySeconds = 0.0D;
    public static double simSpawnRadiusBlocks = 512.0D;
    public static double simSpawnSeparationFactor = 0.8D;
    public static double simSimulationRadiusBlocks = 4096.0D;
    public static double simDespawnRadiusBlocks = 8192.0D;
    public static double simOffscreenDespawnSeconds = 7200.0D;
    public static double simSecondsPerTick = SimulationConfig.SECONDS_PER_GAME_TICK;
    public static double simMaxStepSeconds = SimulationConfig.SECONDS_PER_GAME_TICK;
    public static double simMotionScale = 0.15D;
    public static double simMaxMotionBlocksPerSecond = 3.0D;
    public static double simMoistureRelaxationSeconds = 600.0D;
    public static double simMoistureConsumptionFactor = 0.8D;
    public static double simCoreFraction = 0.55D;
    public static double simMergeContactFraction = 0.5D;

    // M6.1 supercell dynamics and split knobs.
    public static boolean simSupercellDynamicsEnabled = true;
    public static double simKinematicsRefreshSeconds = 5.0D;
    public static double simBunkersDeviationMps = 7.5D;
    public static double simMaxMesocycloneRadiusMeters = 600.0D;
    public static int simMaxSplitGeneration = 1;
    public static double simSplitCooldownSeconds = 120.0D;
    public static int simMaxSplitsPerStorm = 1;
    public static double simSplitSeparationMarginBlocks = 32.0D;

    // M6.2a tornado foundation and genesis knobs.
    public static boolean simTornadoesEnabled = true;
    public static double simTornadoGenesisForcingThreshold = 0.58D;
    public static double simTornadoMaintainForcingThreshold = 0.42D;
    public static double simTornadoDecayForcingThreshold = 0.24D;
    public static double simTornadoGenesisDwellSeconds = 60.0D;
    public static double simTornadoGenesisCooldownSeconds = 180.0D;
    public static double simTornadoMinSrh0to1 = 75.0D;
    public static double simTornadoMinBulkShearMps = 15.0D;
    public static double simTornadoMinRotation = 0.55D;
    public static double simTornadoMinRfd = 0.20D;
    public static double simTornadoMinMoisture = 0.35D;
    public static int simTornadoMaxActivePerSupercell = 1;
    public static int simTornadoMaxPerStorm = 3;
    public static double simTornadoMaxLifetimeSeconds = 1200.0D;
    public static double simTornadoMaxRadiusMeters = 120.0D;
    public static double simTornadoMaxSpeedBlocksPerSecond = 6.0D;

    public static double singleMinLifetimeSeconds = 1200.0D;
    public static double singleMaxLifetimeSeconds = 1800.0D;
    public static double singleFormingEndFraction = 0.20D;
    public static double singleMatureEndFraction = 0.75D;
    public static double singleMinRadiusMeters = 120.0D;
    public static double singleMaxRadiusMeters = 300.0D;
    public static double singleMinPeakIntensity = 0.45D;
    public static double singleMaxPeakIntensity = 0.80D;

    public static String climateMode = CLIMATE_MODE_SIMULATION;
    public static double climateMinTemperatureCelsius = -20.0D;
    public static double climateMaxTemperatureCelsius = 40.0D;
    public static double climateReferenceElevationMeters = 64.0D;
    public static double climateLapseRateCelsiusPerMeter = 0.0065D;
    public static double climateDiurnalAmplitudeCelsius = 4.0D;
    public static double climateSeasonAmplitudeCelsius = 0.0D;
    public static double climateDaysPerSeason = 7.0D;
    public static double climateSeasonHumidityAmplitude = 0.0D;
    public static boolean climateSouthernHemisphere = false;
    public static String climateTemperatureUnit = TemperatureUnit.FAHRENHEIT.name();
    public static double climateSeaLevelPressureHpa = 1013.25D;

    // M6.2b synoptic jet-stream tuning. Defaults are legacy-equivalent until a knob is changed.
    public static double jetAxisOffsetMeters = JetStreamConfig.DEFAULT_AXIS_OFFSET_METERS;
    public static double jetDirectionDegrees = JetStreamConfig.DEFAULT_DIRECTION_DEGREES;
    public static double jetPeakSpeedMps = JetStreamConfig.DEFAULT_PEAK_SPEED_MPS;
    public static double jetWidthMeters = JetStreamConfig.DEFAULT_WIDTH_METERS;
    public static double jetWavelengthMeters = JetStreamConfig.DEFAULT_WAVELENGTH_METERS;
    public static double jetWaveAmplitude = JetStreamConfig.DEFAULT_WAVE_AMPLITUDE;
    public static double jetPhaseSpeedMps = JetStreamConfig.DEFAULT_PHASE_SPEED_MPS;
    public static double jetMeanderAmplitudeMeters = JetStreamConfig.DEFAULT_MEANDER_AMPLITUDE_METERS;
    public static double jetMeanderWavelengthMeters = JetStreamConfig.DEFAULT_MEANDER_WAVELENGTH_METERS;
    public static double jetPhaseOffsetRadians = JetStreamConfig.DEFAULT_PHASE_OFFSET_RADIANS;
    public static double jetLowPressureCoupling = JetStreamConfig.DEFAULT_LOW_PRESSURE_COUPLING;
    public static double jetLowPressureScaleHpa = JetStreamConfig.DEFAULT_LOW_PRESSURE_SCALE_HPA;
    public static double jetSeasonalAmplitude = JetStreamConfig.DEFAULT_SEASONAL_AMPLITUDE;
    public static double jetIntensityScale = JetStreamConfig.DEFAULT_INTENSITY_SCALE;
    public static boolean jetSouthernHemisphere = false;
    public static double jetVerticalCoupling = JetStreamConfig.DEFAULT_VERTICAL_COUPLING;
    public static double jetCoreHeightMeters = JetStreamConfig.DEFAULT_CORE_HEIGHT_METERS;
    public static double jetHalfWidthMeters = JetStreamConfig.DEFAULT_HALF_WIDTH_METERS;
    public static double jetFrontLiftCoupling = JetStreamConfig.DEFAULT_FRONT_LIFT_COUPLING;
    public static double jetMaxSpeedMps = JetStreamConfig.DEFAULT_MAX_SPEED_MPS;
    public static double jetCrossFlowFraction = JetStreamConfig.DEFAULT_CROSS_FLOW_FRACTION;

    // M6.2c bounded multi-level atmosphere grid and boundary-layer tuning. Enabled by default (opt-out since M6.3b).
    public static boolean gridEnabled = true;
    public static int gridWidthCells = AtmosphereGridConfig.DEFAULT_WIDTH_CELLS;
    public static int gridHeightCells = AtmosphereGridConfig.DEFAULT_HEIGHT_CELLS;
    public static double gridCellSizeMeters = 128.0D;
    public static double gridUpdateIntervalSeconds = 5.0D;
    public static int gridMaxAdvectionSubsteps = 4;
    public static double gridMaxWindMps = 120.0D;
    public static double gridMaxVerticalMps = 12.0D;
    public static double gridMaxPressurePerturbHpa = 60.0D;
    public static double gridRecoverySeconds = 1800.0D;
    public static double gridCloudDecaySeconds = 180.0D;
    public static double gridMoistureRelaxSeconds = 900.0D;
    public static double gridDiffusionM2PerSec = 500.0D;
    public static double gridFrontogenesisGain = 1.0D;
    public static double gridFrontogenesisMaxCPerUpdate = 0.5D;
    public static double gridFrontLiftGain = 1.0D;
    public static double gridJetLiftGain = 1.0D;
    public static double gridJetVerticalMps = 4.0D;
    public static double gridThermalWindCoupling = 0.15D;
    public static double gridPressureSteering = 0.35D;
    public static double gridPressureSteerMaxMps = 25.0D;
    public static double gridStormCoolingCPerSec = 0.02D;
    public static double gridStormDowndraftMps = 20.0D;
    public static double gridStormEvapFraction = 0.15D;
    public static double gridStormColdPoolRelaxSeconds = 600.0D;
    public static double gridStormFeedbackRadiusFactor = 1.25D;
    public static int gridStormFeedbackMax = 16;

    // M6.3b coupled synoptic/baroclinic dynamics tuning. Enabled by default (opt-out).
    public static boolean synopticDynamicsEnabled = true;
    public static double synopticPressureTendencyHpaPerSecond = 0.0025D;
    public static double synopticMaxPressureChangeHpaPerStep = 1.5D;
    public static double synopticMaxPeakDeltaMagnitudeHpa = 140.0D;
    public static double synopticThermalWindCoupling = 0.25D;
    public static double synopticMaxThermalWindMps = 20.0D;
    public static double synopticFrontogenesisGainPerSecond = 0.0015D;
    public static double synopticCycloneGrowthGainPerSecond = 0.0025D;
    public static double synopticCycloneDecayGainPerSecond = 0.0005D;
    public static double synopticOcclusionGainPerSecond = 0.0012D;
    public static double synopticOcclusionThreshold01 = 0.65D;
    public static double synopticOccludedDecayGainPerSecond = 0.003D;
    public static double synopticDissipationRatePerSecond = 0.002D;
    public static double synopticAirMassExchangeGainPerSecond = 0.0008D;
    public static double synopticMaxAirMassTemperatureOffsetC = 18.0D;
    public static double synopticMaxAirMassHumidityOffset01 = 0.4D;
    public static double synopticMaxAirMassPressureOffsetHpa = 25.0D;
    public static double synopticJetCouplingGain = 0.5D;
    public static double synopticInitialLowStrength01 = 0.35D;
    public static double synopticInitialHighStrength01 = 0.20D;

    // M6.3b conservative grid transport and budget ledger tuning. Enabled by default (opt-out).
    public static boolean conservationEnabled = true;
    public static double conservationMinNormalizedDensity = 0.25D;
    public static double conservationMaxNormalizedDensity = 1.75D;
    public static double conservationClosureTolerance = 1.0E-6D;
    public static double conservationDissipationTolerance = 1.0E-6D;

    // M6.3b resolved-convection initiation tuning. Enabled by default (opt-out).
    public static boolean resolvedConvectionEnabled = true;
    public static double resolvedConvectionMinCapeJPerKg = 600.0D;
    public static double resolvedConvectionMaxCinJPerKg = 100.0D;
    public static double resolvedConvectionMinConvergence01 = 0.15D;
    public static double resolvedConvectionMinMoistureFluxConvergence01 = 0.10D;
    public static double resolvedConvectionMinMoisture01 = 0.50D;
    public static double resolvedConvectionMinLift01 = 0.05D;
    public static double resolvedConvectionMinScore01 = 0.30D;
    public static double resolvedConvectionEvaluationIntervalSeconds = 5.0D;
    public static int resolvedConvectionMaxCandidatesPerEvaluation = 8;
    public static int resolvedConvectionMaxTriggersPerStep = 2;
    public static double resolvedConvectionCooldownSeconds = 60.0D;
    public static double resolvedConvectionConsumeMoisture01 = 0.08D;
    public static double resolvedConvectionConsumeEnergyC = 0.4D;
    public static double boundaryPblMinMeters = 150.0D;
    public static double boundaryPblMaxMeters = 1800.0D;
    public static double boundaryHeatingCPerHour = 2.0D;
    public static double boundaryCoolingCPerHour = 1.0D;
    public static double boundaryMoistureFluxPerHour = 0.06D;
    public static double boundaryFrictionPerHour = 0.15D;
    public static double boundaryMixingPerHour = 1.0D;
    public static double boundaryCinScaleJPerKg = 200.0D;
    public static double boundaryPblSuppressionWeight = 0.2D;
    public static double boundaryMinInitiationFactor = 0.25D;

    // M6.2d land surface, radiation, snow and terrain tuning. Enabled by default (opt-out since validation).
    public static boolean surfaceEnabled = true;
    public static double surfaceLatitudeDegrees = 35.0D;
    public static double surfaceAxialTiltDegrees = 23.44D;
    public static double surfaceSolarConstantWm2 = 1361.0D;
    public static double surfaceClearSkyTransmissivity = 0.75D;
    public static double surfaceCloudShadingFraction = 0.45D;
    public static double surfaceCloudLongwaveReduction = 0.35D;
    public static double surfaceLongwaveCoolingWm2 = 60.0D;
    public static double surfaceThermalResponseCPerHourPerWm2 = 0.01D;
    public static double surfaceLandHeatCapacityFactor = 1.0D;
    public static double surfaceWaterHeatCapacityFactor = 4.0D;
    public static double surfaceIceHeatCapacityFactor = 2.0D;
    public static double surfaceSensibleFraction = 0.35D;
    public static double surfaceLatentFraction = 0.45D;
    public static double surfaceSnowAlbedoMax = 0.8D;
    public static double surfaceSnowFullDepthMeters = 0.2D;
    public static double surfaceSnowGainMetersPerSecond = 0.0002D;
    public static double surfaceSnowMeltMetersPerSecond = 0.0001D;
    public static double surfaceSnowMeltTempScaleC = 8.0D;
    public static double surfaceMoistureGainPerSecond = 0.0005D;
    public static double surfaceEvapotranspirationRatePerHour = 0.05D;
    public static double surfaceRunoffRatePerHour = 0.1D;
    public static double surfaceRootZoneExchangePerHour = 0.05D;
    public static double surfaceWindBreezeGainMpsPerK = 0.5D;
    public static double surfaceFieldCapacity01 = 0.85D;
    public static double surfaceFreezeMoisturePerHour = 0.05D;
    public static boolean terrainEnabled = true;
    public static double terrainOrographicLiftGain = 1.0D;
    public static double terrainOrographicCloudGain = 1.0D;
    public static double terrainRainShadowDryingGain = 0.5D;
    public static double terrainBlockingStrength = 0.35D;
    public static double terrainSteeringWeight = 0.25D;
    public static double terrainElevationLapseKPerMeter = 0.0065D;
    public static double terrainMaxElevationMeters = 4096.0D;
    public static double terrainOrographicWindScaleMps = 8.0D;

    // M6.2e bounded cloud/moisture microphysics and precipitation coupling. Enabled by default (opt-out).
    public static boolean microphysicsEnabled = true;
    public static double microphysicsAutoconversionPerSecond = 0.02D;
    public static double microphysicsAutoconversionThreshold = 0.05D;
    public static double microphysicsAccretionPerSecond = 0.03D;
    public static double microphysicsMeltingPerSecond = 0.03D;
    public static double microphysicsFreezingPerSecond = 0.02D;
    public static double microphysicsRimingPerSecond = 0.02D;
    public static double microphysicsGraupelFraction = 0.3D;
    public static double microphysicsColdPhaseRangeC = 12.0D;
    public static double microphysicsFallSpeedRainMps = 8.0D;
    public static double microphysicsFallSpeedSnowMps = 1.5D;
    public static double microphysicsFallSpeedGraupelMps = 6.0D;
    public static double microphysicsEvaporationPerSecond = 0.02D;
    public static double microphysicsEvaporationRhThreshold = 0.85D;
    public static double microphysicsEvaporationCoolingCPerFraction = 8.0D;
    public static double microphysicsEvaporationMoisteningGain = 1.0D;
    public static double microphysicsMeltingTempScaleC = 8.0D;
    public static double microphysicsFreezingLevelC = 0.0D;
    public static double microphysicsSnowLevelOffsetMeters = 300.0D;
    public static double microphysicsReflectivityRainCoeff = 250.0D;
    public static double microphysicsReflectivitySnowCoeff = 80.0D;
    public static double microphysicsReflectivityGraupelCoeff = 400.0D;
    public static double microphysicsMaxReflectivityDbz = 75.0D;
    public static double microphysicsMaxHydrometeor01 = 1.0D;
    public static double microphysicsStormSeedFractionPerSecond = 0.05D;
    public static double microphysicsPrecipitationEfficiencyCloudScale = 0.1D;

    // M6.3c microphysics fidelity (hail-size/two-moment-like, precip efficiency, anvil/outflow, cold pool coupling).
    public static boolean microphysicsFidelityEnabled = true;
    public static double microphysicsMaxHailDiameterMm = 80.0D;
    public static double microphysicsHailSizeGain = 1.0D;
    public static double microphysicsMassNumberCoupling = 0.5D;
    public static double microphysicsPrecipitationEfficiencyUpdraftGain = 0.35D;
    public static double microphysicsPrecipitationEfficiencyDowndraftPenalty = 0.35D;
    public static double microphysicsPrecipitationEfficiencyHumidityWeight = 0.25D;
    public static double microphysicsAnvilDetrainmentGain = 0.35D;
    public static double microphysicsOutflowDetrainmentGain = 0.35D;
    public static double microphysicsGraupelHailSeedingGain = 0.25D;
    public static double microphysicsColdPoolDowndraftFeedbackGain = 0.35D;

    // M6.3c storm morphology/subtype and cyclic tornado fidelity. Enabled by default (opt-out).
    public static boolean stormFidelityEnabled = true;
    public static double stormFidelityLpMoistureMax01 = 0.55D;
    public static double stormFidelityHpMoistureMin01 = 0.78D;
    public static double stormFidelityAnvilGain = 0.5D;
    public static double stormFidelityOutflowGain = 0.5D;
    public static double stormFidelityColdPoolUpdraftCouplingGain = 0.3D;
    public static double stormFidelityMcsBowOrganizationGain = 0.3D;
    public static double stormFidelityHailSizeGain = 1.0D;
    public static double stormFidelityMaxHailDiameterMm = 80.0D;
    public static double stormFidelityLpPrecipitationEfficiencyFactor = 0.65D;
    public static double stormFidelityHpPrecipitationEfficiencyFactor = 1.30D;
    public static double stormFidelityClassicPrecipitationEfficiencyFactor = 1.0D;
    public static boolean stormFidelityCyclicTornadogenesisEnabled = true;
    public static int stormFidelityMaxCyclesPerSupercell = 4;
    public static double stormFidelityCyclicCooldownScale = 0.5D;
    public static double stormFidelityLpTornadoForcingScale = 0.85D;
    public static double stormFidelityHpTornadoForcingScale = 1.15D;
    public static int stormFidelityTornadoFunnelSegments = 5;
    public static double stormFidelityVortexTiltGain = 1.0D;
    public static double stormFidelityDebrisCloudGain = 0.5D;

    // M6.3c deterministic bounded storm-track climatology envelopes. Enabled by default (opt-out).
    public static boolean stormClimatologyEnabled = true;
    public static double stormClimatologySeasonPeriodDays = 90.0D;
    public static double stormClimatologyRegimePeriodDays = 14.0D;
    public static double stormClimatologyBaseSpawnIntervalSeconds = 300.0D;
    public static double stormClimatologySeasonalSpawnModulation = 0.35D;
    public static double stormClimatologyRegimeSpawnModulation = 0.25D;
    public static double stormClimatologySingleShare = 0.10D;
    public static double stormClimatologyMulticellShare = 0.25D;
    public static double stormClimatologySquallShare = 0.15D;
    public static double stormClimatologyBowShare = 0.15D;
    public static double stormClimatologyMcsShare = 0.10D;
    public static double stormClimatologySupercellShare = 0.25D;
    public static double stormClimatologyLpShare = 0.30D;
    public static double stormClimatologyHpShare = 0.35D;
    public static double stormClimatologyBaseIntensity01 = 0.65D;
    public static double stormClimatologySeasonalIntensityModulation = 0.15D;
    public static double stormClimatologyBaseHailPropensity01 = 0.50D;
    public static double stormClimatologyBaseTornadoPropensity01 = 0.40D;
    public static double stormClimatologySeasonalPropensityModulation = 0.20D;
    public static double stormClimatologyRegimePropensityModulation = 0.15D;
    public static double stormClimatologyPreferredMotionBearingDegrees = 70.0D;
    public static double stormClimatologyPreferredMotionSpeedMps = 10.0D;
    public static double stormClimatologyMotionSpreadDegrees = 40.0D;

    // M6.3d multi-day climate regimes (ENSO/NAO-like, monsoon, blocking, jet regimes, storm-track/spells).
    public static boolean climateRegimeEnabled = true;
    public static double climateRegimeEnsoPeriodDays = 1400.0D;
    public static double climateRegimeNaoPeriodDays = 28.0D;
    public static double climateRegimeMonsoonPeriodDays = 180.0D;
    public static double climateRegimeBlockingPeriodDays = 20.0D;
    public static double climateRegimeJetRegimePeriodDays = 12.0D;
    public static double climateRegimeStormTrackShiftPeriodDays = 45.0D;
    public static double climateRegimeWetDrySpellPeriodDays = 18.0D;
    public static double climateRegimeEnsoAmplitude = 0.80D;
    public static double climateRegimeNaoAmplitude = 0.70D;
    public static double climateRegimeMonsoonAmplitude = 0.75D;
    public static double climateRegimeBlockingAmplitude = 0.60D;
    public static double climateRegimeJetRegimeAmplitude = 0.60D;
    public static double climateRegimeStormTrackShiftAmplitude = 0.50D;
    public static double climateRegimeWetDryMemoryAmplitude = 0.60D;
    public static double climateRegimeStormFrequencyModulation = 0.35D;
    public static double climateRegimeTemperatureAnomalyScaleC = 2.5D;
    public static double climateRegimeMoistureAnomalyScale01 = 0.25D;
    public static double climateRegimeRelaxationSeconds = 1800.0D;
    public static double climateRegimeWetDryMemoryTauSeconds = 86400.0D;
    public static double climateRegimeMaxSpellSeconds = 5184000.0D;

    // M6.3d ocean memory/coupling proxies.
    public static boolean oceanMemoryEnabled = true;
    public static double oceanMemoryMixedLayerDepthMeters = 50.0D;
    public static double oceanMemorySstRelaxPerHour = 0.02D;
    public static double oceanMemoryMaxSstAnomalyC = 4.0D;
    public static double oceanMemorySstSeedAmplitudeC = 1.5D;
    public static double oceanMemoryHeatTransportGain = 0.15D;
    public static double oceanMemoryCurrentSpeedMps = 0.25D;
    public static double oceanMemoryMaxCurrentMps = 1.0D;
    public static double oceanMemoryCurrentMeanderGain = 0.30D;
    public static double oceanMemoryCurrentPeriodDays = 40.0D;
    public static double oceanMemoryRecyclingGain = 0.40D;
    public static double oceanMemoryRecyclingDistanceMeters = 1024.0D;
    public static double oceanMemoryRecyclingMoisturePerSecond = 0.0004D;
    public static double oceanMemoryMaxRecycling01 = 0.50D;

    // M6.3d land memory/surface hydrology proxies.
    public static boolean hydrologyEnabled = true;
    public static double hydrologyRunoffFraction = 0.35D;
    public static double hydrologyLateralTransportPerHour = 0.15D;
    public static double hydrologyRiverRoutingGain = 0.40D;
    public static double hydrologyFloodThreshold01 = 0.75D;
    public static double hydrologyFloodSpillPerHour = 0.20D;
    public static double hydrologyFloodDrainPerHour = 0.05D;
    public static double hydrologyWetDryMemoryPerHour = 0.03D;
    public static double hydrologySpellMemoryPerHour = 0.05D;
    public static double hydrologyWetThreshold01 = 0.55D;
    public static double hydrologyDryThreshold01 = 0.35D;
    public static double hydrologyMaxSpellSeconds = 2592000.0D;

    // M6.3e evolving ensemble forecasting, assimilation, self-calibration and predictive warnings.
    public static boolean ensembleForecastEnabled = true;
    public static int ensembleMemberCount = 12;
    public static double ensembleHorizonSeconds = 1800.0D;
    public static double ensemblePerturbationScale01 = 0.15D;
    public static double ensembleSpeedPerturbationFraction = 0.20D;
    public static double ensembleRadiusPerturbationFraction = 0.15D;
    public static double ensembleHeadingSpreadDegrees = 20.0D;
    public static double ensembleSpreadInflation = 0.05D;
    public static double ensembleMaxSpreadMeters = 1500.0D;
    public static double ensembleCovarianceRelaxPerSecond = 0.002D;
    public static double ensembleHazardProbabilityThreshold01 = 0.35D;
    public static double ensembleForecastRecordIntervalSeconds = 10.0D;
    public static boolean assimilationEnabled = true;
    public static double assimilationObservationWeight = 0.35D;
    public static double assimilationMaxInnovationMeters = 250.0D;
    public static double assimilationMaxVelocityInnovationMps = 8.0D;
    public static double assimilationMaxEnvironmentInnovation = 0.5D;
    public static double assimilationInitialCovariance01 = 0.6D;
    public static double assimilationCovarianceFloor01 = 0.05D;
    public static double assimilationCovarianceCeiling01 = 1.0D;
    public static double assimilationCovarianceGrowthPerSecond = 0.0005D;
    public static double assimilationIntervalSeconds = 10.0D;
    public static boolean selfCalibrationEnabled = true;
    public static int selfCalibrationMinSamples = 8;
    public static int selfCalibrationMaxSamples = 256;
    public static double selfCalibrationMinReturnPeriodYears = 2.0D;
    public static double selfCalibrationMaxReturnPeriodYears = 100.0D;
    public static double selfCalibrationRecordIntervalSeconds = 10.0D;
    public static int selfCalibrationReliabilityBins = 5;
    public static boolean predictiveWarningsEnabled = true;
    public static double predictiveWarningMinProbability01 = 0.35D;
    public static double predictiveWarningMinConfidence01 = 0.35D;
    public static double predictiveWarningIssueCooldownSeconds = 30.0D;
    public static double predictiveWarningUpdateCooldownSeconds = 10.0D;
    public static double predictiveWarningDurationSeconds = 180.0D;
    public static double predictiveWarningMaxLeadSeconds = 1800.0D;
    public static int predictiveWarningMaxWarnings = 32;

    // M6.3f bounded full grid-cell client sync and chunk-aware multi-dimension climate domains.
    public static boolean gridSyncEnabled = true;
    public static int gridSyncIntervalTicks = 20;
    public static double gridSyncRangeBlocks = 512.0D;
    public static int gridSyncMaxColumns = 256;
    public static int gridSyncMaxPayloadBytes = 32768;
    public static boolean gridSyncSparseEnabled = true;
    public static boolean gridSyncDeltaEnabled = true;
    public static boolean climateDomainsEnabled = true;
    public static int climateDomainMaxDomains = 8;
    public static int climateDomainMaxActiveRegions = 16;
    public static double climateDomainBlendDistanceMeters = 256.0D;
    public static int climateDomainMaxChunkSamplesPerStep = 64;

    // M6.2f observed hazards, warning lifecycle and forecast/warning verification. Enabled by default (opt-out).
    public static boolean hazardsEnabled = true;
    public static int hazardMaxHazards = 64;
    public static double hazardTornadoDurationSeconds = 180.0D;
    public static double hazardDownburstDurationSeconds = 120.0D;
    public static double hazardHailDurationSeconds = 150.0D;
    public static double hazardFloodDurationSeconds = 300.0D;
    public static double hazardLightningDurationSeconds = 90.0D;
    public static double hazardDownburstMinDowndraft01 = 0.35D;
    public static double hazardDownburstMinWindMps = 15.0D;
    public static double hazardDownburstLengthFactor = 2.5D;
    public static double hazardDownburstWidthFactor = 0.8D;
    public static double hazardHailMinIntensity01 = 0.15D;
    public static double hazardHailLengthFactor = 2.0D;
    public static double hazardHailWidthFactor = 0.6D;
    public static double hazardFloodMinRainRate01 = 0.45D;
    public static double hazardFloodRadiusFactor = 1.0D;
    public static double hazardLightningRadiusMeters = 300.0D;
    public static double hazardTornadoRadiusScale = 1.0D;
    public static double hazardTornadoMinPeakWindMps = 18.0D;
    public static double hazardMaxRadiusMeters = 4096.0D;
    public static double hazardMaxLengthMeters = 16384.0D;
    public static boolean warningsEnabled = true;
    public static int warningMaxWarnings = 64;
    public static double warningIssueCooldownSeconds = 30.0D;
    public static double warningUpdateCooldownSeconds = 10.0D;
    public static double warningDurationSeconds = 180.0D;
    public static double warningMinIntensity01 = 0.3D;
    public static double warningMinConfidence01 = 0.45D;
    public static double warningPolygonPaddingMeters = 25.0D;
    public static double warningBaseConfidence = 0.4D;
    public static double warningIntensityConfidenceWeight = 0.4D;
    public static double warningSeverityConfidenceWeight = 0.2D;
    public static boolean verificationEnabled = true;
    public static double verificationForecastRecordIntervalSeconds = 15.0D;
    public static int verificationMaxForecastRecords = 256;
    public static int verificationMaxWarningRecords = 128;
    public static double verificationArrivalToleranceSeconds = 60.0D;
    public static double verificationEtaToleranceSeconds = 120.0D;
    public static double verificationRangeToleranceMeters = 150.0D;
    public static double verificationUncertaintyHeadingSpreadDegrees = 15.0D;
    public static double verificationUncertaintySpeedFraction = 0.2D;
    public static double verificationUncertaintyLateralMeters = 150.0D;
    public static double verificationUncertaintyRadiusFraction = 0.15D;
    public static double verificationMaxUncertaintyMeters = 4096.0D;

    public static void synchronizeConfiguration(File configFile) {
        Configuration configuration = new Configuration(configFile);
        configuration.load();

        debug = configuration.getBoolean(
            "Debug Logging",
            CATEGORY_DEBUG,
            debug,
            "Log weather-write bridging, projection changes, and compatibility decisions. Intended for diagnosing "
                + "pack behaviour; leave disabled for normal play.");

        debugStormOutlines = configuration.getBoolean(
            "Show Storm Outlines",
            CATEGORY_DEBUG,
            debugStormOutlines,
            "Draw a teal ring around every synced production storm. Diagnostic only; leave disabled for normal play.");

        enableLocalizedWeather = configuration.getBoolean(
            "Enable Localized Weather",
            CATEGORY_WEATHER,
            enableLocalizedWeather,
            "Master switch for the localized weather system. When false, the mod leaves vanilla weather in charge. "
                + "Restart required.");

        enableSimulationRuntime = configuration.getBoolean(
            "Enable Simulation Runtime",
            CATEGORY_WEATHER,
            enableSimulationRuntime,
            "Runs the multi-storm simulation runtime. It consumes the weather.frequency/lifecycle/size/moisture/"
                + "movement/merging/interest settings and writes the global projection. Set false to fall back to the "
                + "legacy debug/vanilla path. Restart required.");

        ownership = normalize(
            configuration.getString(
                "Weather Ownership",
                CATEGORY_WEATHER,
                ownership,
                "OUR_SYSTEM: this mod owns weather. DEFER: another weather mod owns it. VANILLA: vanilla owns it. "
                    + "DEFER/VANILLA disable the localized weather simulation but leave other subsystems alone. "
                    + "Restart required.",
                new String[] { OWNERSHIP_OUR_SYSTEM, OWNERSHIP_DEFER, OWNERSHIP_VANILLA }),
            OWNERSHIP_OUR_SYSTEM,
            new String[] { OWNERSHIP_OUR_SYSTEM, OWNERSHIP_DEFER, OWNERSHIP_VANILLA });

        globalProjection = normalize(
            configuration.getString(
                "Global Rain Projection",
                CATEGORY_WEATHER,
                globalProjection,
                "Fallback used by mods that read the global rain flag without a position. "
                    + "ANY_ACTIVE_NEAR_PLAYER: global rain/thunder is true only while a player is in local rain. "
                    + "ANY_ACTIVE_SYSTEM: global rain/thunder is true while any weather system exists in the "
                    + "dimension. This is a compatibility approximation, not the local truth.",
                new String[] { PROJECTION_NEAR_PLAYER, PROJECTION_ANY_SYSTEM }),
            PROJECTION_NEAR_PLAYER,
            new String[] { PROJECTION_NEAR_PLAYER, PROJECTION_ANY_SYSTEM });

        writerMode = normalize(
            configuration.getString(
                "Weather Writer Mode",
                CATEGORY_WEATHER,
                writerMode,
                "How writes to WorldInfo rain/thunder state are handled. "
                    + "BRIDGE: convert them into local/global weather (recommended). "
                    + "IGNORE: cancel writes and keep the localized field in charge.",
                new String[] { WRITER_BRIDGE, WRITER_IGNORE }),
            WRITER_BRIDGE,
            new String[] { WRITER_BRIDGE, WRITER_IGNORE });

        clearStormsOnSleep = configuration.getBoolean(
            "Clear Storms on Sleep",
            CATEGORY_WEATHER,
            clearStormsOnSleep,
            "When false (default), sleeping only advances time and does not clear localized weather. "
                + "When true, active storms fade when all players sleep.");

        writerRadius = configuration.getInt(
            "Writer Radius",
            CATEGORY_WEATHER,
            writerRadius,
            8,
            1024,
            "Radius of the local weather created by a positioned weather writer (a block/entity that sets "
                + "WorldInfo rain/thunder, such as a weather totem).");

        writerDurationTicks = configuration.getInt(
            "Writer Duration",
            CATEGORY_WEATHER,
            writerDurationTicks,
            20,
            24000,
            "Default duration in ticks for a weather write when the writer does not provide rainTime/thunderTime.");

        globalWriterRadius = configuration.getInt(
            "Global Writer Radius",
            CATEGORY_WEATHER,
            globalWriterRadius,
            512,
            30000,
            "Radius used when an unpositioned writer (for example /weather) requests global rain. "
                + "This is intentionally large so the compatibility projection and client visuals cover the "
                + "loaded area.");

        loadSimulationConfig(configuration);
        loadInteractionConfig(configuration);

        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    private static void loadSimulationConfig(Configuration configuration) {
        simAutoSpawn = configuration.getBoolean(
            "Auto Spawn",
            CATEGORY_WEATHER_FREQUENCY,
            simAutoSpawn,
            "Allow the simulation to create storms automatically. Disable for scripted or test worlds.");

        simMaxStorms = configuration.getInt(
            "Max Storms",
            CATEGORY_WEATHER_FREQUENCY,
            simMaxStorms,
            1,
            64,
            "Hard cap on simultaneously active storms in one dimension. Lower this first if server tick time "
                + "or field sampling is too expensive.");

        simSpawnIntervalSeconds = configuration.getFloat(
            "Spawn Interval Seconds",
            CATEGORY_WEATHER_FREQUENCY,
            (float) simSpawnIntervalSeconds,
            1.0F,
            86400.0F,
            "Simulated seconds between automatic spawn attempts. At the default 1:1 time scale, 300 means one "
                + "attempt every 5 real minutes. Lower for more storms.");

        simInitialSpawnDelaySeconds = configuration.getFloat(
            "Initial Spawn Delay Seconds",
            CATEGORY_WEATHER_FREQUENCY,
            (float) simInitialSpawnDelaySeconds,
            0.0F,
            86400.0F,
            "Quiet period in simulated seconds before the first automatic spawn attempt.");

        simSpawnRadiusBlocks = configuration.getFloat(
            "Spawn Radius Blocks",
            CATEGORY_WEATHER_FREQUENCY,
            (float) simSpawnRadiusBlocks,
            64.0F,
            32768.0F,
            "Minimum upwind lead distance from an observer where new storms may form. The actual lead is at least the "
                + "profile max radius + 128, so a new storm does not appear on top of the player.");

        simSpawnSeparationFactor = configuration.getFloat(
            "Spawn Separation Factor",
            CATEGORY_WEATHER_FREQUENCY,
            (float) simSpawnSeparationFactor,
            0.0F,
            4.0F,
            "Extra spawn clearance beyond the merge contact distance. Higher values reduce close spawns and "
                + "first-step mergers.");

        simSimulationRadiusBlocks = configuration.getFloat(
            "Simulation Radius Blocks",
            CATEGORY_WEATHER_INTEREST,
            (float) simSimulationRadiusBlocks,
            64.0F,
            32768.0F,
            "Storms within this distance of any player are simulated. Storms outside pause until a player returns.");

        simDespawnRadiusBlocks = configuration.getFloat(
            "Despawn Radius Blocks",
            CATEGORY_WEATHER_INTEREST,
            (float) simDespawnRadiusBlocks,
            64.0F,
            65536.0F,
            "Offscreen storms beyond this distance become eligible for removal. Must be at least the simulation "
                + "radius.");

        simOffscreenDespawnSeconds = configuration.getFloat(
            "Offscreen Despawn Seconds",
            CATEGORY_WEATHER_INTEREST,
            (float) simOffscreenDespawnSeconds,
            0.0F,
            86400.0F,
            "How long a storm remains eligible offscreen before removal. Higher values preserve storms for players "
                + "who travel away and return.");

        simSecondsPerTick = configuration.getFloat(
            "Seconds Per Tick",
            CATEGORY_WEATHER_LIFECYCLE,
            (float) simSecondsPerTick,
            0.05F,
            1.0F,
            "Simulated seconds advanced by one game tick. 0.05 is 1:1 real time; 0.1 makes weather twice as fast "
                + "in wall-clock terms; 1.0 is 20x compression.");

        simMaxStepSeconds = configuration.getFloat(
            "Max Integration Step Seconds",
            CATEGORY_WEATHER_LIFECYCLE,
            (float) simMaxStepSeconds,
            0.01F,
            1.0F,
            "Internal fixed-step size. Keep at 0.05 for one simulation step per game tick. Changing this is for "
                + "debugging, not normal tuning.");

        simMotionScale = configuration.getFloat(
            "Motion Scale",
            CATEGORY_WEATHER_MOVEMENT,
            (float) simMotionScale,
            0.01F,
            2.0F,
            "Converts environmental wind (m/s) into storm drift (blocks per simulated second). A 10 m/s wind at "
                + "0.15 becomes 1.5 blocks/s.");

        simMaxMotionBlocksPerSecond = configuration.getFloat(
            "Max Motion Blocks Per Second",
            CATEGORY_WEATHER_MOVEMENT,
            (float) simMaxMotionBlocksPerSecond,
            0.1F,
            20.0F,
            "Hard cap on storm drift so storms cannot outrun players or cross the world instantly.");

        simMoistureRelaxationSeconds = configuration.getFloat(
            "Moisture Relaxation Seconds",
            CATEGORY_WEATHER_MOISTURE,
            (float) simMoistureRelaxationSeconds,
            1.0F,
            86400.0F,
            "Time scale for moisture source/sink changes. Larger values make wetting and drying slower.");

        simMoistureConsumptionFactor = configuration.getFloat(
            "Moisture Consumption Factor",
            CATEGORY_WEATHER_MOISTURE,
            (float) simMoistureConsumptionFactor,
            0.0F,
            10.0F,
            "How strongly storm intensity consumes moisture. Higher values produce smaller/weaker storms and "
                + "earlier dry dissipation.");

        simCoreFraction = configuration.getFloat(
            "Core Fraction",
            CATEGORY_WEATHER_SIZE,
            (float) simCoreFraction,
            0.05F,
            0.95F,
            "Inner fraction of a storm radius with full intensity. Outside it a smoothstep fades to zero. Lower "
                + "values give softer edges; higher values give sharper edges.");

        enableLightning = configuration.getBoolean(
            "Enable Lightning",
            CATEGORY_WEATHER_SEVERE,
            enableLightning,
            "Master switch for storm electrification, lightning strikes, thunder truth and presentation. Disable "
                + "for no simulated lightning at all.");

        enableHail = configuration.getBoolean(
            "Enable Hail",
            CATEGORY_WEATHER_SEVERE,
            enableHail,
            "Render cosmetic hail inside strong updraft cores. Hail is visual only and does not damage blocks or "
                + "entities by default.");

        enableCloudProxies = configuration.getBoolean(
            "Enable Cloud Proxies",
            CATEGORY_WEATHER_VISUALS,
            enableCloudProxies,
            "Draw the temporary translucent box-cloud bodies over active storms. These are readability placeholders, "
                + "not the final cloud renderer.");

        cloudBaseY = configuration.getFloat(
            "Cloud Base Y",
            CATEGORY_WEATHER_VISUALS,
            (float) cloudBaseY,
            80.0F,
            240.0F,
            "Fixed cloud-base altitude for placeholder storm clouds and shafts. Keeping this fixed prevents clouds "
                + "from jumping vertically as a storm crosses hills or mountains.");

        enableDistantPrecipitation = configuration.getBoolean(
            "Enable Distant Precipitation Shafts",
            CATEGORY_WEATHER_VISUALS,
            enableDistantPrecipitation,
            "Draw visible rain, snow or hail shafts beneath storm cloud bases so players can see precipitation from "
                + "outside the local rain area.");

        enableWindParticles = configuration.getBoolean(
            "Enable Wind Particles",
            CATEGORY_WEATHER_VISUALS,
            enableWindParticles,
            "Draw small wind-driven debris/leaf particles near the player. This is a readability cue, not a full "
                + "particle system.");

        enableWindAudio = configuration.getBoolean(
            "Enable Wind Audio",
            CATEGORY_WEATHER_VISUALS,
            enableWindAudio,
            "Play a low-volume weather ambience that scales with the local synced wind speed.");

        enableSirenBlock = configuration.getBoolean(
            "Enable Siren Block",
            CATEGORY_WEATHER_AWARENESS,
            enableSirenBlock,
            "Allow the craftable siren block to issue local storm warnings and all-clear messages.");

        sirenRadiusBlocks = configuration.getFloat(
            "Siren Radius Blocks",
            CATEGORY_WEATHER_AWARENESS,
            (float) sirenRadiusBlocks,
            32.0F,
            2048.0F,
            "Maximum distance from a siren to a storm and to affected players.");

        sirenCooldownTicks = configuration.getInt(
            "Siren Cooldown Ticks",
            CATEGORY_WEATHER_AWARENESS,
            sirenCooldownTicks,
            20,
            24000,
            "Minimum ticks between warnings from the same siren block.");

        awarenessRangeBlocks = configuration.getFloat(
            "Awareness Range Blocks",
            CATEGORY_WEATHER_AWARENESS,
            (float) awarenessRangeBlocks,
            128.0F,
            8192.0F,
            "Maximum distance for player tracking and coarse forecast output.");

        forecastHorizonSeconds = configuration.getFloat(
            "Forecast Horizon Seconds",
            CATEGORY_WEATHER_AWARENESS,
            (float) forecastHorizonSeconds,
            60.0F,
            7200.0F,
            "Maximum forecast look-ahead in simulated seconds.");

        simMergeContactFraction = configuration.getFloat(
            "Merge Contact Fraction",
            CATEGORY_WEATHER_MERGING,
            (float) simMergeContactFraction,
            0.05F,
            1.0F,
            "Merge when centre distance is below this fraction of the two radii. Higher values merge more readily.");

        loadSingleCellProfile(configuration);
        loadSupercellConfig(configuration);
        loadTornadoConfig(configuration);
        loadClimateConfig(configuration);
        loadJetConfig(configuration);
        loadGridConfig(configuration);
        loadSynopticDynamicsConfig(configuration);
        loadConservationConfig(configuration);
        loadResolvedConvectionConfig(configuration);
        loadBoundaryConfig(configuration);
        loadSurfaceConfig(configuration);
        loadTerrainConfig(configuration);
        loadMicrophysicsConfig(configuration);
        loadStormFidelityConfig(configuration);
        loadStormClimatologyConfig(configuration);
        loadClimateRegimeConfig(configuration);
        loadOceanMemoryConfig(configuration);
        loadHydrologyConfig(configuration);
        loadEnsembleForecastConfig(configuration);
        loadAssimilationConfig(configuration);
        loadSelfCalibrationConfig(configuration);
        loadPredictiveWarningConfig(configuration);
        loadGridSyncConfig(configuration);
        loadClimateDomainsConfig(configuration);
        loadHazardConfig(configuration);
        loadWarningConfig(configuration);
        loadVerificationConfig(configuration);
        loadLightningConfig(configuration);
    }

    private static void loadSupercellConfig(Configuration configuration) {
        simSupercellDynamicsEnabled = configuration.getBoolean(
            "Enable Supercell Dynamics",
            CATEGORY_WEATHER_SUPERCELL,
            simSupercellDynamicsEnabled,
            "Enable vertical wind-profile kinematics, mesocyclone rotation and supercell splitting. Disabling falls "
                + "back to the legacy wind-only storm motion for every storm.");

        simKinematicsRefreshSeconds = configuration.getFloat(
            "Kinematics Refresh Seconds",
            CATEGORY_WEATHER_SUPERCELL,
            (float) simKinematicsRefreshSeconds,
            0.05F,
            60.0F,
            "Simulated seconds between vertical-profile kinematics refreshes for a storm. Lower values track "
                + "changing soundings more closely at a small sampling cost.");

        simBunkersDeviationMps = configuration.getFloat(
            "Bunkers Deviation Mps",
            CATEGORY_WEATHER_SUPERCELL,
            (float) simBunkersDeviationMps,
            0.0F,
            15.0F,
            "Cross-storm deviation used by the Bunkers right/left mover motion estimate, in metres per second.");

        simMaxMesocycloneRadiusMeters = configuration.getFloat(
            "Max Mesocyclone Radius Meters",
            CATEGORY_WEATHER_SUPERCELL,
            (float) simMaxMesocycloneRadiusMeters,
            80.0F,
            1500.0F,
            "Upper bound for the supercell mesocyclone radius proxy in blocks/meters.");

        simMaxSplitGeneration = configuration.getInt(
            "Max Split Generation",
            CATEGORY_WEATHER_SUPERCELL,
            simMaxSplitGeneration,
            0,
            4,
            "Maximum split generation allowed. 0 disables splits, 1 allows parent supercells to split once, and "
                + "higher values permit children to split again.");

        simSplitCooldownSeconds = configuration.getFloat(
            "Split Cooldown Seconds",
            CATEGORY_WEATHER_SUPERCELL,
            (float) simSplitCooldownSeconds,
            0.0F,
            3600.0F,
            "Simulated seconds a storm waits before another split may be attempted, whether the split succeeded or "
                + "was blocked.");

        simMaxSplitsPerStorm = configuration.getInt(
            "Max Splits Per Storm",
            CATEGORY_WEATHER_SUPERCELL,
            simMaxSplitsPerStorm,
            0,
            4,
            "Maximum successful splits one storm may produce over its lifetime.");

        simSplitSeparationMarginBlocks = configuration.getFloat(
            "Split Separation Margin Blocks",
            CATEGORY_WEATHER_SUPERCELL,
            (float) simSplitSeparationMarginBlocks,
            8.0F,
            256.0F,
            "Extra separation beyond the merge-contact distance for a split child, so it does not merge on birth.");
    }

    private static void loadTornadoConfig(Configuration configuration) {
        simTornadoesEnabled = configuration.getBoolean(
            "Enable Tornadoes",
            CATEGORY_WEATHER_TORNADO,
            simTornadoesEnabled,
            "Allow tornado genesis, lifecycle and vortex proxies. Disabling keeps tornado forcing "
                + "diagnostics available but blocks every new tornado.");

        simTornadoGenesisForcingThreshold = configuration.getFloat(
            "Genesis Forcing Threshold",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoGenesisForcingThreshold,
            0.0F,
            1.0F,
            "Tornado forcing (0..1) at or above which an eligible supercell accumulates genesis dwell.");

        simTornadoMaintainForcingThreshold = configuration.getFloat(
            "Maintain Forcing Threshold",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoMaintainForcingThreshold,
            0.0F,
            1.0F,
            "Forcing floor below which genesis dwell resets. Values between maintain and genesis hold dwell.");

        simTornadoDecayForcingThreshold = configuration.getFloat(
            "Decay Forcing Threshold",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoDecayForcingThreshold,
            0.0F,
            1.0F,
            "Forcing floor below which an existing tornado begins decay in later lifecycle phases.");

        simTornadoGenesisDwellSeconds = configuration.getFloat(
            "Genesis Dwell Seconds",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoGenesisDwellSeconds,
            0.0F,
            600.0F,
            "Simulated seconds of at-or-above-genesis forcing required before requesting a tornado spawn.");

        simTornadoGenesisCooldownSeconds = configuration.getFloat(
            "Genesis Cooldown Seconds",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoGenesisCooldownSeconds,
            0.0F,
            3600.0F,
            "Simulated seconds after a committed or denied tornado request before another request may be made.");

        simTornadoMinSrh0to1 = configuration.getFloat(
            "Min 0-1 km SRH",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoMinSrh0to1,
            0.0F,
            500.0F,
            "Minimum 0-1 km storm-relative helicity for the storm's mover hand, in square meters per second squared.");

        simTornadoMinBulkShearMps = configuration.getFloat(
            "Min Bulk Shear Mps",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoMinBulkShearMps,
            0.0F,
            60.0F,
            "Minimum 0-6 km bulk wind shear required for tornado eligibility, in meters per second.");

        simTornadoMinRotation = configuration.getFloat(
            "Min Parent Rotation",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoMinRotation,
            0.0F,
            1.0F,
            "Minimum normalized parent mesocyclone rotation required for tornado eligibility.");

        simTornadoMinRfd = configuration.getFloat(
            "Min RFD",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoMinRfd,
            0.0F,
            1.0F,
            "Minimum normalized rear-flank downdraft notch proxy required for tornado eligibility.");

        simTornadoMinMoisture = configuration.getFloat(
            "Min Moisture",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoMinMoisture,
            0.0F,
            1.0F,
            "Minimum normalized storm moisture required for tornado eligibility.");

        simTornadoMaxActivePerSupercell = configuration.getInt(
            "Max Active Per Supercell",
            CATEGORY_WEATHER_TORNADO,
            simTornadoMaxActivePerSupercell,
            0,
            4,
            "Maximum simultaneous tornadoes a supercell may maintain. 0 disables tornado spawning.");

        simTornadoMaxPerStorm = configuration.getInt(
            "Max Per Storm",
            CATEGORY_WEATHER_TORNADO,
            simTornadoMaxPerStorm,
            0,
            8,
            "Maximum successful tornadoes one storm may produce over its lifetime.");

        simTornadoMaxLifetimeSeconds = configuration.getFloat(
            "Max Lifetime Seconds",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoMaxLifetimeSeconds,
            60.0F,
            3600.0F,
            "Upper bound on a tornado's simulated lifetime in seconds.");

        simTornadoMaxRadiusMeters = configuration.getFloat(
            "Max Radius Meters",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoMaxRadiusMeters,
            20.0F,
            600.0F,
            "Upper bound on the tornado vortex radius proxy in blocks/meters.");

        simTornadoMaxSpeedBlocksPerSecond = configuration.getFloat(
            "Max Speed Blocks Per Second",
            CATEGORY_WEATHER_TORNADO,
            (float) simTornadoMaxSpeedBlocksPerSecond,
            0.5F,
            32.0F,
            "Upper bound on tornado translation speed in blocks per second.");
    }

    private static void loadInteractionConfig(Configuration configuration) {
        enableExposure = configuration.getBoolean(
            "Enable Exposure",
            CATEGORY_WEATHER_EXPOSURE,
            enableExposure,
            "Master switch for player wetness/chill exposure sampling, client sync and HUD state.");
        enableExposureEffects = configuration.getBoolean(
            "Enable Exposure Effects",
            CATEGORY_WEATHER_EXPOSURE,
            enableExposureEffects,
            "Apply mild movement and mining slowdown when chilled. Exposure state and HUD still update when false.");
        enableExposureHud = configuration.getBoolean(
            "Enable Exposure HUD",
            CATEGORY_WEATHER_EXPOSURE,
            enableExposureHud,
            "Show the compact wetness/chill/shelter HUD while the player is affected or sheltered.");
        detailedExposureHud = configuration.getBoolean(
            "Detailed Exposure HUD",
            CATEGORY_WEATHER_EXPOSURE,
            detailedExposureHud,
            "Add exposed wind, sun dry, heat and penalty detail to the exposure HUD.");
        exposureSampleIntervalTicks = configuration.getInt(
            "Sample Interval Ticks",
            CATEGORY_WEATHER_EXPOSURE,
            exposureSampleIntervalTicks,
            1,
            200,
            "Ticks between shelter/weather refresh scans for each player. Exposure still steps every game tick.");
        exposureSyncIntervalTicks = configuration.getInt(
            "Sync Interval Ticks",
            CATEGORY_WEATHER_EXPOSURE,
            exposureSyncIntervalTicks,
            1,
            200,
            "Ticks between exposure state packets sent to the owning client.");
        exposureShelterScanHeight = configuration.getInt(
            "Shelter Scan Height",
            CATEGORY_WEATHER_EXPOSURE,
            exposureShelterScanHeight,
            4,
            128,
            "Maximum blocks above the player scanned for a solid, glass or leaf roof.");
        exposureHeatRadiusBlocks = configuration.getInt(
            "Heat Radius Blocks",
            CATEGORY_WEATHER_EXPOSURE,
            exposureHeatRadiusBlocks,
            0,
            12,
            "Radius around the player scanned for heat sources such as fire, lava and lit furnaces.");
        exposureMaxSamplingScansPerTick = configuration.getInt(
            "Max Sampling Scans Per Tick",
            CATEGORY_WEATHER_EXPOSURE,
            exposureMaxSamplingScansPerTick,
            1,
            64,
            "Per-world budget for player shelter/weather scans; extra players defer to the next tick deterministically.");
        exposureChillEffectThreshold = configuration.getFloat(
            "Chill Effect Threshold",
            CATEGORY_WEATHER_EXPOSURE,
            (float) exposureChillEffectThreshold,
            0.0F,
            0.95F,
            "Chill level above which mild movement/mining penalties begin.");
        exposureMovementPenaltyMax = configuration.getFloat(
            "Movement Penalty Max",
            CATEGORY_WEATHER_EXPOSURE,
            (float) exposureMovementPenaltyMax,
            0.0F,
            0.5F,
            "Maximum movement speed reduction at full effect. 0.10 is a mild 10% slowdown.");
        exposureMiningPenaltyMax = configuration.getFloat(
            "Mining Penalty Max",
            CATEGORY_WEATHER_EXPOSURE,
            (float) exposureMiningPenaltyMax,
            0.0F,
            0.5F,
            "Maximum mining speed reduction at full effect. 0.08 is a mild 8% slowdown.");
        exposureGlassBlockNames = configuration.getString(
            "Glass Block Names",
            CATEGORY_WEATHER_EXPOSURE,
            exposureGlassBlockNames,
            "Comma-separated registry names treated as glass/greenhouse roofs in addition to vanilla glass.");
        exposureHeatBlockNames = configuration.getString(
            "Heat Block Names",
            CATEGORY_WEATHER_EXPOSURE,
            exposureHeatBlockNames,
            "Comma-separated registry names treated as heat sources in addition to vanilla fire/lava/lit furnace.");

        enableSnowAccumulation = configuration.getBoolean(
            "Enable Snow Accumulation",
            CATEGORY_WEATHER_SNOW,
            enableSnowAccumulation,
            "Opt-in terrain-changing M5 interaction. Places thin snow layers only in exposed cold precipitation "
                + "columns near players; disabled by default and never replaces non-air blocks.");
        enableSnowMelt = configuration.getBoolean(
            "Enable Snow Melt",
            CATEGORY_WEATHER_SNOW,
            enableSnowMelt,
            "Allow accumulated snow layers tracked by this service to melt in warm/non-snow conditions.");
        snowTickIntervalTicks = configuration.getInt(
            "Tick Interval Ticks",
            CATEGORY_WEATHER_SNOW,
            snowTickIntervalTicks,
            1,
            100,
            "Ticks between snow accumulation/melt service runs.");
        snowMaxOpsPerTick = configuration.getInt(
            "Accumulation Max Ops Per Tick",
            CATEGORY_WEATHER_SNOW,
            snowMaxOpsPerTick,
            0,
            16,
            "Maximum successful snow placement/increment operations per service run per dimension.");
        snowMeltMaxOpsPerTick = configuration.getInt(
            "Melt Max Ops Per Tick",
            CATEGORY_WEATHER_SNOW,
            snowMeltMaxOpsPerTick,
            0,
            16,
            "Maximum successful snow melt operations per service run per dimension.");
        snowRadiusBlocks = configuration.getInt(
            "Radius Blocks",
            CATEGORY_WEATHER_SNOW,
            snowRadiusBlocks,
            8,
            128,
            "Radius around players searched for snow candidate columns.");
        snowMinIntensity = configuration.getFloat(
            "Min Intensity",
            CATEGORY_WEATHER_SNOW,
            (float) snowMinIntensity,
            0.0F,
            1.0F,
            "Minimum local snow precipitation intensity required for accumulation.");
        snowMaxTemperatureCelsius = configuration.getFloat(
            "Max Temperature Celsius",
            CATEGORY_WEATHER_SNOW,
            (float) snowMaxTemperatureCelsius,
            -50.0F,
            10.0F,
            "Maximum local climate temperature at which snow accumulates.");
        snowMeltMinTemperatureCelsius = configuration.getFloat(
            "Melt Min Temperature Celsius",
            CATEGORY_WEATHER_SNOW,
            (float) snowMeltMinTemperatureCelsius,
            -20.0F,
            30.0F,
            "Local climate temperature at or above which tracked snow layers melt.");
        snowAttemptsPerOperation = configuration.getInt(
            "Attempts Per Operation",
            CATEGORY_WEATHER_SNOW,
            snowAttemptsPerOperation,
            1,
            16,
            "Candidate-column attempts allowed per successful snow operation.");
    }

    /** Builds the current validated exposure/snow interaction config from live Forge config values. */
    public static ExposureConfig exposureConfig() {
        ExposureConfig.Builder builder = ExposureConfig.builder();
        builder.enabled = enableExposure;
        builder.effectsEnabled = enableExposureEffects;
        builder.hudEnabled = enableExposureHud;
        builder.detailedHud = detailedExposureHud;
        builder.sampleIntervalTicks = exposureSampleIntervalTicks;
        builder.syncIntervalTicks = exposureSyncIntervalTicks;
        builder.shelterScanHeight = exposureShelterScanHeight;
        builder.heatRadiusBlocks = exposureHeatRadiusBlocks;
        builder.maxSamplingScansPerTick = exposureMaxSamplingScansPerTick;
        builder.chillEffectThreshold = exposureChillEffectThreshold;
        builder.movementPenaltyMax = exposureMovementPenaltyMax;
        builder.miningPenaltyMax = exposureMiningPenaltyMax;
        builder.glassBlockNames = exposureGlassBlockNames;
        builder.heatBlockNames = exposureHeatBlockNames;
        builder.snowAccumulationEnabled = enableSnowAccumulation;
        builder.snowMeltEnabled = enableSnowMelt;
        builder.snowTickIntervalTicks = snowTickIntervalTicks;
        builder.snowMaxOpsPerTick = snowMaxOpsPerTick;
        builder.snowMeltMaxOpsPerTick = snowMeltMaxOpsPerTick;
        builder.snowRadiusBlocks = snowRadiusBlocks;
        builder.snowMinIntensity = snowMinIntensity;
        builder.snowMaxTemperatureCelsius = snowMaxTemperatureCelsius;
        builder.snowMeltMinTemperatureCelsius = snowMeltMinTemperatureCelsius;
        builder.snowAttemptsPerOperation = snowAttemptsPerOperation;
        return builder.build();
    }

    private static void loadClimateConfig(Configuration configuration) {
        climateMode = normalize(
            configuration.getString(
                "Climate Mode",
                CATEGORY_CLIMATE,
                climateMode,
                "SIMULATION (default) composes fronts, air masses, pressure and storm outflow where available. "
                    + "SIMPLE keeps the baseline biome/elevation/diurnal/season climate and ignores those advanced "
                    + "anomalies. Both sides must use the same value for server/client consistency. Restart required.",
                new String[] { CLIMATE_MODE_SIMPLE, CLIMATE_MODE_SIMULATION }),
            CLIMATE_MODE_SIMULATION,
            new String[] { CLIMATE_MODE_SIMPLE, CLIMATE_MODE_SIMULATION });

        climateMinTemperatureCelsius = configuration.getFloat(
            "Minimum Temperature Celsius",
            CATEGORY_CLIMATE,
            (float) climateMinTemperatureCelsius,
            -100.0F,
            0.0F,
            "Temperature mapped from a biome normalised temperature of 0. This is the cold end of the scale.");

        climateMaxTemperatureCelsius = configuration.getFloat(
            "Maximum Temperature Celsius",
            CATEGORY_CLIMATE,
            (float) climateMaxTemperatureCelsius,
            0.0F,
            100.0F,
            "Temperature mapped from a biome normalised temperature of 1. This is the warm end of the scale.");

        climateReferenceElevationMeters = configuration.getFloat(
            "Reference Elevation Meters",
            CATEGORY_CLIMATE,
            (float) climateReferenceElevationMeters,
            -100.0F,
            512.0F,
            "Elevation at which the baseline temperature is unmodified. Higher columns cool with the lapse rate.");

        climateLapseRateCelsiusPerMeter = configuration.getFloat(
            "Lapse Rate Celsius Per Meter",
            CATEGORY_CLIMATE,
            (float) climateLapseRateCelsiusPerMeter,
            0.0F,
            0.05F,
            "Temperature drop per metre above the reference elevation. 0.0065 is the standard tropospheric rate.");

        climateDiurnalAmplitudeCelsius = configuration.getFloat(
            "Diurnal Amplitude Celsius",
            CATEGORY_CLIMATE,
            (float) climateDiurnalAmplitudeCelsius,
            0.0F,
            30.0F,
            "Peak day/night temperature swing. Set 0 to disable the diurnal cycle.");

        climateSeasonAmplitudeCelsius = configuration.getFloat(
            "Season Amplitude Celsius",
            CATEGORY_CLIMATE,
            (float) climateSeasonAmplitudeCelsius,
            0.0F,
            30.0F,
            "Annual seasonal temperature swing. The season clock is currently a pure stub; set 0 until seasons are wired.");

        climateDaysPerSeason = configuration.getFloat(
            "Days Per Season",
            CATEGORY_CLIMATE,
            (float) climateDaysPerSeason,
            1.0F,
            365.0F,
            "Game days per season for the pure season clock hook.");

        climateSeasonHumidityAmplitude = configuration.getFloat(
            "Season Humidity Amplitude",
            CATEGORY_CLIMATE,
            (float) climateSeasonHumidityAmplitude,
            0.0F,
            0.5F,
            "Peak seasonal humidity offset (0..0.5). Set 0 until a season calendar is active.");

        climateSouthernHemisphere = configuration.getBoolean(
            "Southern Hemisphere",
            CATEGORY_CLIMATE,
            climateSouthernHemisphere,
            "Shift the pure season clock by six months for the Southern Hemisphere.");

        climateTemperatureUnit = normalize(
            configuration.getString(
                "Temperature Unit",
                CATEGORY_CLIMATE,
                climateTemperatureUnit,
                "Display/query unit for temperatures. The climate core always stores Celsius; this controls "
                    + "commands, API formatting and future UI.",
                new String[] { TemperatureUnit.CELSIUS.name(), TemperatureUnit.FAHRENHEIT.name() }),
            TemperatureUnit.FAHRENHEIT.name(),
            new String[] { TemperatureUnit.CELSIUS.name(), TemperatureUnit.FAHRENHEIT.name() });

        climateSeaLevelPressureHpa = configuration.getFloat(
            "Sea Level Pressure HPA",
            CATEGORY_CLIMATE,
            (float) climateSeaLevelPressureHpa,
            800.0F,
            1100.0F,
            "Reference sea-level pressure used by the barometric pressure approximation.");
    }

    private static void loadJetConfig(Configuration configuration) {
        jetAxisOffsetMeters = configuration.getFloat(
            "Axis Offset Meters",
            CATEGORY_WEATHER_JET,
            (float) jetAxisOffsetMeters,
            -8192.0F,
            8192.0F,
            "Cross-stream offset of the jet axis from the world origin in blocks/meters.");
        jetDirectionDegrees = configuration.getFloat(
            "Direction Degrees",
            CATEGORY_WEATHER_JET,
            (float) jetDirectionDegrees,
            0.0F,
            360.0F,
            "Compass flow direction of the upper jet: 0 north (+Z), 90 east (+X), 180 south, 270 west.");
        jetPeakSpeedMps = configuration.getFloat(
            "Peak Speed Mps",
            CATEGORY_WEATHER_JET,
            (float) jetPeakSpeedMps,
            0.0F,
            120.0F,
            "Base upper-level jet peak speed at the center of the band, in m/s.");
        jetWidthMeters = configuration.getFloat(
            "Width Meters",
            CATEGORY_WEATHER_JET,
            (float) jetWidthMeters,
            100.0F,
            20000.0F,
            "Gaussian cross-stream half-width of the jet envelope in blocks/meters.");
        jetWavelengthMeters = configuration.getFloat(
            "Wavelength Meters",
            CATEGORY_WEATHER_JET,
            (float) jetWavelengthMeters,
            500.0F,
            100000.0F,
            "Along-flow wavelength of the jet speed wave in blocks/meters.");
        jetWaveAmplitude = configuration.getFloat(
            "Wave Amplitude",
            CATEGORY_WEATHER_JET,
            (float) jetWaveAmplitude,
            0.0F,
            0.8F,
            "Along-flow speed modulation fraction (0 retains a steady peak).");
        jetPhaseSpeedMps = configuration.getFloat(
            "Phase Speed Mps",
            CATEGORY_WEATHER_JET,
            (float) jetPhaseSpeedMps,
            -100.0F,
            100.0F,
            "Along-flow translation speed of the jet speed wave and meander in m/s.");
        jetMeanderAmplitudeMeters = configuration.getFloat(
            "Meander Amplitude Meters",
            CATEGORY_WEATHER_JET,
            (float) jetMeanderAmplitudeMeters,
            0.0F,
            8192.0F,
            "Cross-stream meander amplitude of the jet axis in blocks/meters; 0 is a straight axis.");
        jetMeanderWavelengthMeters = configuration.getFloat(
            "Meander Wavelength Meters",
            CATEGORY_WEATHER_JET,
            (float) jetMeanderWavelengthMeters,
            500.0F,
            100000.0F,
            "Along-flow wavelength of the jet-axis meander in blocks/meters.");
        jetPhaseOffsetRadians = configuration.getFloat(
            "Phase Offset Radians",
            CATEGORY_WEATHER_JET,
            (float) jetPhaseOffsetRadians,
            -6.2832F,
            6.2832F,
            "Phase offset for the speed wave and meander, in radians.");
        jetLowPressureCoupling = configuration.getFloat(
            "Low Pressure Coupling",
            CATEGORY_WEATHER_JET,
            (float) jetLowPressureCoupling,
            0.0F,
            2.0F,
            "Fractional jet peak boost per unit normalized low-pressure anomaly (0 disables coupling).");
        jetLowPressureScaleHpa = configuration.getFloat(
            "Low Pressure Scale Hpa",
            CATEGORY_WEATHER_JET,
            (float) jetLowPressureScaleHpa,
            1.0F,
            100.0F,
            "Low-pressure anomaly depth in hPa that maps to full pressure-coupling strength.");
        jetSeasonalAmplitude = configuration.getFloat(
            "Seasonal Amplitude",
            CATEGORY_WEATHER_JET,
            (float) jetSeasonalAmplitude,
            0.0F,
            0.5F,
            "Fractional seasonal jet peak swing; positive values strengthen the jet in local winter.");
        jetIntensityScale = configuration.getFloat(
            "Intensity Scale",
            CATEGORY_WEATHER_JET,
            (float) jetIntensityScale,
            0.0F,
            2.0F,
            "Explicit multiplicative intensity scale for the jet peak speed.");
        jetSouthernHemisphere = configuration.getBoolean(
            "Southern Hemisphere",
            CATEGORY_WEATHER_JET,
            jetSouthernHemisphere,
            "Flip the jet seasonal curve by six months for the Southern Hemisphere.");
        jetVerticalCoupling = configuration.getFloat(
            "Vertical Coupling",
            CATEGORY_WEATHER_JET,
            (float) jetVerticalCoupling,
            0.0F,
            1.0F,
            "0 uses the legacy linear blend to 6 km; 1 couples the sounding to a Gaussian jet core.");
        jetCoreHeightMeters = configuration.getFloat(
            "Core Height Meters",
            CATEGORY_WEATHER_JET,
            (float) jetCoreHeightMeters,
            3000.0F,
            12000.0F,
            "Height of the coupled jet core above the surface in blocks/meters.");
        jetHalfWidthMeters = configuration.getFloat(
            "Half Width Meters",
            CATEGORY_WEATHER_JET,
            (float) jetHalfWidthMeters,
            500.0F,
            6000.0F,
            "Vertical Gaussian half-width of the coupled jet core in blocks/meters.");
        jetFrontLiftCoupling = configuration.getFloat(
            "Front Lift Coupling",
            CATEGORY_WEATHER_JET,
            (float) jetFrontLiftCoupling,
            0.0F,
            1.0F,
            "Extra frontal lift fraction near an active jet streak (0 disables the jet-front coupling).");
        jetMaxSpeedMps = configuration.getFloat(
            "Max Speed Mps",
            CATEGORY_WEATHER_JET,
            (float) jetMaxSpeedMps,
            0.0F,
            200.0F,
            "Hard cap for the effective jet wind vector magnitude in m/s.");
        jetCrossFlowFraction = configuration.getFloat(
            "Cross Flow Fraction",
            CATEGORY_WEATHER_JET,
            (float) jetCrossFlowFraction,
            0.0F,
            0.25F,
            "Cross-stream wind component as a fraction of the local jet peak speed.");
    }

    private static void loadGridConfig(Configuration configuration) {
        gridEnabled = configuration.getBoolean(
            "Enable Atmosphere Grid",
            CATEGORY_WEATHER_GRID,
            gridEnabled,
            "Enables the bounded multi-level atmosphere grid (default true; set false to opt out to the legacy analytic path). Restart required.");
        gridWidthCells = configuration.getInt(
            "Width Cells",
            CATEGORY_WEATHER_GRID,
            gridWidthCells,
            8,
            64,
            "Horizontal grid width in columns (8..64); capped at 64 for bounded memory/step budgets.");
        gridHeightCells = configuration.getInt(
            "Height Cells",
            CATEGORY_WEATHER_GRID,
            gridHeightCells,
            8,
            64,
            "Horizontal grid height in columns (8..64); capped at 64 for bounded memory/step budgets.");
        gridCellSizeMeters = configuration.getFloat(
            "Cell Size Meters",
            CATEGORY_WEATHER_GRID,
            (float) gridCellSizeMeters,
            32.0F,
            512.0F,
            "Grid cell size in blocks/meters (32..512).");
        gridUpdateIntervalSeconds = configuration.getFloat(
            "Update Interval Seconds",
            CATEGORY_WEATHER_GRID,
            (float) gridUpdateIntervalSeconds,
            1.0F,
            60.0F,
            "Simulated seconds between bounded grid updates (1..60).");
        gridMaxAdvectionSubsteps = configuration.getInt(
            "Max Advection Substeps",
            CATEGORY_WEATHER_GRID,
            gridMaxAdvectionSubsteps,
            1,
            8,
            "Maximum semi-Lagrangian substeps per grid update (1..8).");
        gridMaxWindMps = configuration.getFloat(
            "Max Wind Mps",
            CATEGORY_WEATHER_GRID,
            (float) gridMaxWindMps,
            10.0F,
            200.0F,
            "Hard cap on horizontal wind magnitude in the grid (10..200).");
        gridMaxVerticalMps = configuration.getFloat(
            "Max Vertical Mps",
            CATEGORY_WEATHER_GRID,
            (float) gridMaxVerticalMps,
            0.5F,
            40.0F,
            "Hard cap on vertical motion magnitude in the grid (0.5..40).");
        gridMaxPressurePerturbHpa = configuration.getFloat(
            "Max Pressure Perturb Hpa",
            CATEGORY_WEATHER_GRID,
            (float) gridMaxPressurePerturbHpa,
            5.0F,
            200.0F,
            "Hard cap on pressure perturbation hPa (5..200).");
        gridRecoverySeconds = configuration.getFloat(
            "Recovery Seconds",
            CATEGORY_WEATHER_GRID,
            (float) gridRecoverySeconds,
            30.0F,
            86400.0F,
            "Relaxation/recovery timescale for grid anomalies (30..86400).");
        gridCloudDecaySeconds = configuration.getFloat(
            "Cloud Decay Seconds",
            CATEGORY_WEATHER_GRID,
            (float) gridCloudDecaySeconds,
            10.0F,
            3600.0F,
            "Cloud/condensate proxy formation/decay timescale (10..3600).");
        gridMoistureRelaxSeconds = configuration.getFloat(
            "Moisture Relax Seconds",
            CATEGORY_WEATHER_GRID,
            (float) gridMoistureRelaxSeconds,
            30.0F,
            86400.0F,
            "Moisture recovery timescale toward the background source (30..86400).");
        gridDiffusionM2PerSec = configuration.getFloat(
            "Diffusion M2 Per Sec",
            CATEGORY_WEATHER_GRID,
            (float) gridDiffusionM2PerSec,
            0.0F,
            20000.0F,
            "Horizontal scalar diffusion coefficient (0..20000).");
        gridFrontogenesisGain = configuration.getFloat(
            "Frontogenesis Gain",
            CATEGORY_WEATHER_GRID,
            (float) gridFrontogenesisGain,
            0.0F,
            5.0F,
            "Strength of thermal-gradient frontogenesis sharpening (0..5).");
        gridFrontogenesisMaxCPerUpdate = configuration.getFloat(
            "Frontogenesis Max C Per Update",
            CATEGORY_WEATHER_GRID,
            (float) gridFrontogenesisMaxCPerUpdate,
            0.0F,
            5.0F,
            "Maximum temperature sharpening per grid update in Celsius (0..5).");
        gridFrontLiftGain = configuration.getFloat(
            "Front Lift Gain",
            CATEGORY_WEATHER_GRID,
            (float) gridFrontLiftGain,
            0.0F,
            3.0F,
            "Gain on grid convergence/frontogenesis lift (0..3).");
        gridJetLiftGain = configuration.getFloat(
            "Jet Lift Gain",
            CATEGORY_WEATHER_GRID,
            (float) gridJetLiftGain,
            0.0F,
            3.0F,
            "Gain on jet-streak ascent/frontal lift coupling (0..3).");
        gridJetVerticalMps = configuration.getFloat(
            "Jet Vertical Mps",
            CATEGORY_WEATHER_GRID,
            (float) gridJetVerticalMps,
            0.0F,
            20.0F,
            "Vertical motion proxy from an active upper jet streak in m/s (0..20).");
        gridThermalWindCoupling = configuration.getFloat(
            "Thermal Wind Coupling",
            CATEGORY_WEATHER_GRID,
            (float) gridThermalWindCoupling,
            0.0F,
            0.5F,
            "Blend of thermal-wind shear adjustment into upper-level wind (0..0.5).");
        gridPressureSteering = configuration.getFloat(
            "Pressure Steering",
            CATEGORY_WEATHER_GRID,
            (float) gridPressureSteering,
            0.0F,
            1.0F,
            "Fraction of pressure-system motion replaced by steering wind (0..1).");
        gridPressureSteerMaxMps = configuration.getFloat(
            "Pressure Steer Max Mps",
            CATEGORY_WEATHER_GRID,
            (float) gridPressureSteerMaxMps,
            0.0F,
            80.0F,
            "Cap on steered pressure-system speed in m/s (0..80).");
        gridStormCoolingCPerSec = configuration.getFloat(
            "Storm Cooling C Per Sec",
            CATEGORY_WEATHER_GRID,
            (float) gridStormCoolingCPerSec,
            0.0F,
            0.2F,
            "Precipitation/evaporation cooling rate from storm feedback (0..0.2).");
        gridStormDowndraftMps = configuration.getFloat(
            "Storm Downdraft Mps",
            CATEGORY_WEATHER_GRID,
            (float) gridStormDowndraftMps,
            0.0F,
            50.0F,
            "Downdraft/downburst wind proxy strength in m/s (0..50).");
        gridStormEvapFraction = configuration.getFloat(
            "Storm Evap Fraction",
            CATEGORY_WEATHER_GRID,
            (float) gridStormEvapFraction,
            0.0F,
            1.0F,
            "Fraction of storm precipitation returned as moisture evaporation (0..1).");
        gridStormColdPoolRelaxSeconds = configuration.getFloat(
            "Storm Cold Pool Relax Seconds",
            CATEGORY_WEATHER_GRID,
            (float) gridStormColdPoolRelaxSeconds,
            30.0F,
            86400.0F,
            "Cold-pool depth recovery timescale in seconds (30..86400).");
        gridStormFeedbackRadiusFactor = configuration.getFloat(
            "Storm Feedback Radius Factor",
            CATEGORY_WEATHER_GRID,
            (float) gridStormFeedbackRadiusFactor,
            1.0F,
            2.0F,
            "Feedback influence radius as a factor of storm radius (1..2).");
        gridStormFeedbackMax = configuration.getInt(
            "Storm Feedback Max",
            CATEGORY_WEATHER_GRID,
            gridStormFeedbackMax,
            1,
            32,
            "Maximum storms contributing to one grid update (1..32).");
    }

    private static void loadSynopticDynamicsConfig(Configuration configuration) {
        synopticDynamicsEnabled = configuration.getBoolean(
            "Enable Synoptic Dynamics",
            CATEGORY_WEATHER_SYNOPTIC,
            synopticDynamicsEnabled,
            "Enables the bounded coupled synoptic/baroclinic lifecycle (default true; set false to opt out to legacy analytic synoptic behavior). Restart required.");
        synopticPressureTendencyHpaPerSecond = configuration.getFloat(
            "Pressure Tendency Hpa Per Second",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticPressureTendencyHpaPerSecond,
            0.0F,
            0.05F,
            "Baroclinic pressure tendency magnitude hPa/s (0..0.05).");
        synopticMaxPressureChangeHpaPerStep = configuration.getFloat(
            "Max Pressure Change Hpa Per Step",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticMaxPressureChangeHpaPerStep,
            0.0F,
            20.0F,
            "Hard cap on pressure anomaly change per model step in hPa (0..20).");
        synopticMaxPeakDeltaMagnitudeHpa = configuration.getFloat(
            "Max Peak Delta Magnitude Hpa",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticMaxPeakDeltaMagnitudeHpa,
            10.0F,
            300.0F,
            "Hard cap on pressure-system peak anomaly magnitude in hPa (10..300).");
        synopticThermalWindCoupling = configuration.getFloat(
            "Thermal Wind Coupling",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticThermalWindCoupling,
            0.0F,
            1.0F,
            "Thermal-wind feedback gain into the coupled wind field (0..1).");
        synopticMaxThermalWindMps = configuration.getFloat(
            "Max Thermal Wind Mps",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticMaxThermalWindMps,
            0.0F,
            80.0F,
            "Cap on thermal-wind contribution in m/s (0..80).");
        synopticFrontogenesisGainPerSecond = configuration.getFloat(
            "Frontogenesis Gain Per Second",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticFrontogenesisGainPerSecond,
            0.0F,
            0.05F,
            "Frontogenesis strength gain per second (0..0.05).");
        synopticCycloneGrowthGainPerSecond = configuration.getFloat(
            "Cyclone Growth Gain Per Second",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticCycloneGrowthGainPerSecond,
            0.0F,
            0.05F,
            "Baroclinic wave/cyclone growth gain per second (0..0.05).");
        synopticCycloneDecayGainPerSecond = configuration.getFloat(
            "Cyclone Decay Gain Per Second",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticCycloneDecayGainPerSecond,
            0.0F,
            0.05F,
            "Weak/decoupled cyclone decay gain per second (0..0.05).");
        synopticOcclusionGainPerSecond = configuration.getFloat(
            "Occlusion Gain Per Second",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticOcclusionGainPerSecond,
            0.0F,
            0.05F,
            "Cyclone occlusion progress gain per second (0..0.05).");
        synopticOcclusionThreshold01 = configuration.getFloat(
            "Occlusion Threshold 01",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticOcclusionThreshold01,
            0.2F,
            0.95F,
            "Occlusion fraction that transitions a cyclone to occluded (0.2..0.95).");
        synopticOccludedDecayGainPerSecond = configuration.getFloat(
            "Occluded Decay Gain Per Second",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticOccludedDecayGainPerSecond,
            0.0F,
            0.05F,
            "Occluded/dissipating cyclone decay gain per second (0..0.05).");
        synopticDissipationRatePerSecond = configuration.getFloat(
            "Dissipation Rate Per Second",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticDissipationRatePerSecond,
            0.0F,
            0.05F,
            "Residual pressure-anomaly relaxation rate per second (0..0.05).");
        synopticAirMassExchangeGainPerSecond = configuration.getFloat(
            "Air Mass Exchange Gain Per Second",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticAirMassExchangeGainPerSecond,
            0.0F,
            0.05F,
            "Bounded air-mass thermal/humidity/pressure mixing gain per second (0..0.05).");
        synopticMaxAirMassTemperatureOffsetC = configuration.getFloat(
            "Max Air Mass Temperature Offset C",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticMaxAirMassTemperatureOffsetC,
            5.0F,
            40.0F,
            "Cap on absolute air-mass temperature offset in Celsius (5..40).");
        synopticMaxAirMassHumidityOffset01 = configuration.getFloat(
            "Max Air Mass Humidity Offset 01",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticMaxAirMassHumidityOffset01,
            0.05F,
            1.0F,
            "Cap on absolute air-mass humidity offset (0.05..1).");
        synopticMaxAirMassPressureOffsetHpa = configuration.getFloat(
            "Max Air Mass Pressure Offset Hpa",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticMaxAirMassPressureOffsetHpa,
            5.0F,
            100.0F,
            "Cap on absolute air-mass pressure offset in hPa (5..100).");
        synopticJetCouplingGain = configuration.getFloat(
            "Jet Coupling Gain",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticJetCouplingGain,
            0.0F,
            2.0F,
            "Gain of jet/streak coupling into baroclinic growth potential (0..2).");
        synopticInitialLowStrength01 = configuration.getFloat(
            "Initial Low Strength 01",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticInitialLowStrength01,
            0.05F,
            1.0F,
            "Initial low-pressure wave strength (0.05..1).");
        synopticInitialHighStrength01 = configuration.getFloat(
            "Initial High Strength 01",
            CATEGORY_WEATHER_SYNOPTIC,
            (float) synopticInitialHighStrength01,
            0.05F,
            1.0F,
            "Initial high-pressure wave strength (0.05..1).");
    }

    private static void loadConservationConfig(Configuration configuration) {
        conservationEnabled = configuration.getBoolean(
            "Enable Conservative Transport",
            CATEGORY_WEATHER_CONSERVATION,
            conservationEnabled,
            "Enables M6.3b flux-form mass-conservative grid transport and the auditable budget ledger (default true; set false to opt out to legacy semi-Lagrangian behavior). Requires atmosphere grid. Restart required.");
        conservationMinNormalizedDensity = configuration.getFloat(
            "Min Normalized Density",
            CATEGORY_WEATHER_CONSERVATION,
            (float) conservationMinNormalizedDensity,
            0.05F,
            0.9F,
            "Lower bound on normalized cell air density before explicit dissipation is recorded (0.05..0.9).");
        conservationMaxNormalizedDensity = configuration.getFloat(
            "Max Normalized Density",
            CATEGORY_WEATHER_CONSERVATION,
            (float) conservationMaxNormalizedDensity,
            0.26F,
            5.0F,
            "Upper bound on normalized cell air density before explicit dissipation is recorded (0.26..5).");
        conservationClosureTolerance = configuration.getFloat(
            "Closure Tolerance",
            CATEGORY_WEATHER_CONSERVATION,
            (float) conservationClosureTolerance,
            1.0E-12F,
            1.0E-2F,
            "Absolute normalized closure tolerance used by budget diagnostics (1e-12..1e-2).");
        conservationDissipationTolerance = configuration.getFloat(
            "Dissipation Tolerance",
            CATEGORY_WEATHER_CONSERVATION,
            (float) conservationDissipationTolerance,
            0.0F,
            1.0E-2F,
            "Absolute normalized numerical-dissipation tolerance (0..1e-2).");
    }

    private static void loadResolvedConvectionConfig(Configuration configuration) {
        resolvedConvectionEnabled = configuration.getBoolean(
            "Enable Resolved Convection",
            CATEGORY_WEATHER_CONVECTION,
            resolvedConvectionEnabled,
            "Enables resolved-convection storm initiation from grid CAPE/CIN, convergence/lift and moisture-flux convergence instead of timer/random spawning (default true; set false to opt out to legacy spawning). Requires atmosphere grid. Restart required.");
        resolvedConvectionMinCapeJPerKg = configuration.getFloat(
            "Min Cape J Per Kg",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionMinCapeJPerKg,
            0.0F,
            6000.0F,
            "Minimum grid CAPE in J/kg for resolved initiation (0..6000).");
        resolvedConvectionMaxCinJPerKg = configuration.getFloat(
            "Max Cin J Per Kg",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionMaxCinJPerKg,
            0.0F,
            2000.0F,
            "Maximum inhibition magnitude in J/kg (0..2000).");
        resolvedConvectionMinConvergence01 = configuration.getFloat(
            "Min Convergence 01",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionMinConvergence01,
            0.0F,
            1.0F,
            "Minimum low-level convergence fraction (0..1).");
        resolvedConvectionMinMoistureFluxConvergence01 = configuration.getFloat(
            "Min Moisture Flux Convergence 01",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionMinMoistureFluxConvergence01,
            0.0F,
            1.0F,
            "Minimum moisture-flux convergence fraction (0..1).");
        resolvedConvectionMinMoisture01 = configuration.getFloat(
            "Min Moisture 01",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionMinMoisture01,
            0.0F,
            1.0F,
            "Minimum surface relative humidity for resolved initiation (0..1).");
        resolvedConvectionMinLift01 = configuration.getFloat(
            "Min Lift 01",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionMinLift01,
            0.0F,
            1.0F,
            "Minimum resolved lift fraction (0..1).");
        resolvedConvectionMinScore01 = configuration.getFloat(
            "Min Score 01",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionMinScore01,
            0.0F,
            1.0F,
            "Minimum combined resolved-convection score (0..1).");
        resolvedConvectionEvaluationIntervalSeconds = configuration.getFloat(
            "Evaluation Interval Seconds",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionEvaluationIntervalSeconds,
            0.0F,
            120.0F,
            "Seconds between bounded grid candidate scans (0..120).");
        resolvedConvectionMaxCandidatesPerEvaluation = configuration.getInt(
            "Max Candidates Per Evaluation",
            CATEGORY_WEATHER_CONVECTION,
            resolvedConvectionMaxCandidatesPerEvaluation,
            1,
            32,
            "Maximum resolved-convection candidates retained per scan (1..32).");
        resolvedConvectionMaxTriggersPerStep = configuration.getInt(
            "Max Triggers Per Step",
            CATEGORY_WEATHER_CONVECTION,
            resolvedConvectionMaxTriggersPerStep,
            1,
            8,
            "Maximum resolved-convection storms allowed per simulation step (1..8).");
        resolvedConvectionCooldownSeconds = configuration.getFloat(
            "Cooldown Seconds",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionCooldownSeconds,
            0.0F,
            3600.0F,
            "Per-cell initiation cooldown in seconds (0..3600).");
        resolvedConvectionConsumeMoisture01 = configuration.getFloat(
            "Consume Moisture 01",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionConsumeMoisture01,
            0.0F,
            1.0F,
            "Grid moisture consumed by one resolved storm handoff (0..1).");
        resolvedConvectionConsumeEnergyC = configuration.getFloat(
            "Consume Energy C",
            CATEGORY_WEATHER_CONVECTION,
            (float) resolvedConvectionConsumeEnergyC,
            0.0F,
            20.0F,
            "Grid thermal energy consumed by one resolved storm handoff in Celsius proxy (0..20).");
    }

    private static void loadStormFidelityConfig(Configuration configuration) {
        stormFidelityEnabled = configuration.getBoolean(
            "Enable Storm Fidelity",
            CATEGORY_WEATHER_FIDELITY,
            stormFidelityEnabled,
            "Enables bounded M6.3c LP/HP/classic supercell morphology, anvil/outflow/cold-pool coupling and cyclic tornadogenesis proxies (default true; set false to opt out to legacy/M6.3b behavior). Restart required.");
        stormFidelityCyclicTornadogenesisEnabled = configuration.getBoolean(
            "Enable Cyclic Tornadogenesis",
            CATEGORY_WEATHER_FIDELITY,
            stormFidelityCyclicTornadogenesisEnabled,
            "Allows bounded occlusion-to-new-cycle tornado handoff with scaled cooldown and cycle cap when storm fidelity is enabled.");
        stormFidelityMaxCyclesPerSupercell = configuration.getInt(
            "Max Cycles Per Supercell",
            CATEGORY_WEATHER_FIDELITY,
            stormFidelityMaxCyclesPerSupercell,
            1,
            8,
            "Maximum tornado cycles per supercell when cyclic tornadogenesis is enabled (1..8).");
        stormFidelityTornadoFunnelSegments = configuration.getInt(
            "Tornado Funnel Segments",
            CATEGORY_WEATHER_FIDELITY,
            stormFidelityTornadoFunnelSegments,
            3,
            9,
            "Multi-segment fidelity funnel geometry segments (3..9).");
        stormFidelityLpMoistureMax01 = configuration.getFloat(
            "Lp Moisture Max 01",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityLpMoistureMax01,
            0.25F,
            0.75F,
            "Low-precipitation supercell moisture threshold (0.25..0.75).");
        stormFidelityHpMoistureMin01 = configuration.getFloat(
            "Hp Moisture Min 01",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityHpMoistureMin01,
            0.5F,
            0.95F,
            "High-precipitation supercell moisture threshold (0.5..0.95).");
        stormFidelityAnvilGain = configuration.getFloat(
            "Anvil Gain",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityAnvilGain,
            0.0F,
            2.0F,
            "Anvil proxy gain (0..2).");
        stormFidelityOutflowGain = configuration.getFloat(
            "Outflow Gain",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityOutflowGain,
            0.0F,
            2.0F,
            "Outflow proxy gain (0..2).");
        stormFidelityColdPoolUpdraftCouplingGain = configuration.getFloat(
            "Cold Pool Updraft Coupling Gain",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityColdPoolUpdraftCouplingGain,
            0.0F,
            1.5F,
            "Cold-pool/updraft coupling gain (0..1.5).");
        stormFidelityMcsBowOrganizationGain = configuration.getFloat(
            "Mcs Bow Organization Gain",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityMcsBowOrganizationGain,
            0.0F,
            1.5F,
            "MCS/bow organization enhancement gain (0..1.5).");
        stormFidelityHailSizeGain = configuration.getFloat(
            "Hail Size Gain",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityHailSizeGain,
            0.0F,
            3.0F,
            "Storm hail size proxy gain (0..3).");
        stormFidelityMaxHailDiameterMm = configuration.getFloat(
            "Max Hail Diameter Mm",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityMaxHailDiameterMm,
            5.0F,
            200.0F,
            "Storm hail diameter proxy cap mm (5..200).");
        stormFidelityLpPrecipitationEfficiencyFactor = configuration.getFloat(
            "Lp Precipitation Efficiency Factor",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityLpPrecipitationEfficiencyFactor,
            0.1F,
            2.0F,
            "LP precipitation efficiency factor (0.1..2).");
        stormFidelityHpPrecipitationEfficiencyFactor = configuration.getFloat(
            "Hp Precipitation Efficiency Factor",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityHpPrecipitationEfficiencyFactor,
            0.1F,
            2.0F,
            "HP precipitation efficiency factor (0.1..2).");
        stormFidelityClassicPrecipitationEfficiencyFactor = configuration.getFloat(
            "Classic Precipitation Efficiency Factor",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityClassicPrecipitationEfficiencyFactor,
            0.1F,
            2.0F,
            "Classic precipitation efficiency factor (0.1..2).");
        stormFidelityCyclicCooldownScale = configuration.getFloat(
            "Cyclic Cooldown Scale",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityCyclicCooldownScale,
            0.0F,
            1.0F,
            "Cyclic tornadogenesis cooldown scale (0..1).");
        stormFidelityLpTornadoForcingScale = configuration.getFloat(
            "Lp Tornado Forcing Scale",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityLpTornadoForcingScale,
            0.0F,
            2.0F,
            "LP tornado forcing scale (0..2).");
        stormFidelityHpTornadoForcingScale = configuration.getFloat(
            "Hp Tornado Forcing Scale",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityHpTornadoForcingScale,
            0.0F,
            2.0F,
            "HP tornado forcing scale (0..2).");
        stormFidelityVortexTiltGain = configuration.getFloat(
            "Vortex Tilt Gain",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityVortexTiltGain,
            0.0F,
            2.0F,
            "Tornado vortex/funnel tilt gain (0..2).");
        stormFidelityDebrisCloudGain = configuration.getFloat(
            "Debris Cloud Gain",
            CATEGORY_WEATHER_FIDELITY,
            (float) stormFidelityDebrisCloudGain,
            0.0F,
            2.0F,
            "Tornado debris-cloud proxy gain (0..2).");
    }

    private static void loadStormClimatologyConfig(Configuration configuration) {
        stormClimatologyEnabled = configuration.getBoolean(
            "Enable Storm Climatology",
            CATEGORY_WEATHER_CLIMATOLOGY,
            stormClimatologyEnabled,
            "Enables deterministic bounded seasonal/regime storm-track climatology envelopes (default true; set false to opt out to legacy spawning/tracks). Restart required.");
        stormClimatologySeasonPeriodDays = configuration.getFloat(
            "Season Period Days",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologySeasonPeriodDays,
            7.0F,
            365.0F,
            "Seasonal cycle period in simulated days (7..365).");
        stormClimatologyRegimePeriodDays = configuration.getFloat(
            "Regime Period Days",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyRegimePeriodDays,
            1.0F,
            120.0F,
            "Regime cycle period in simulated days (1..120).");
        stormClimatologyBaseSpawnIntervalSeconds = configuration.getFloat(
            "Base Spawn Interval Seconds",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyBaseSpawnIntervalSeconds,
            30.0F,
            3600.0F,
            "Base climatology spawn interval seconds (30..3600).");
        stormClimatologySeasonalSpawnModulation = configuration.getFloat(
            "Seasonal Spawn Modulation",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologySeasonalSpawnModulation,
            0.0F,
            0.9F,
            "Seasonal spawn interval modulation fraction (0..0.9).");
        stormClimatologyRegimeSpawnModulation = configuration.getFloat(
            "Regime Spawn Modulation",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyRegimeSpawnModulation,
            0.0F,
            0.9F,
            "Regime spawn interval modulation fraction (0..0.9).");
        stormClimatologySingleShare = configuration.getFloat(
            "Single Share",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologySingleShare,
            0.0F,
            1.0F,
            "Single-cell share weight (0..1).");
        stormClimatologyMulticellShare = configuration.getFloat(
            "Multicell Share",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyMulticellShare,
            0.0F,
            1.0F,
            "Multicell share weight (0..1).");
        stormClimatologySquallShare = configuration.getFloat(
            "Squall Share",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologySquallShare,
            0.0F,
            1.0F,
            "Squall-line share weight (0..1).");
        stormClimatologyBowShare = configuration.getFloat(
            "Bow Share",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyBowShare,
            0.0F,
            1.0F,
            "Bow-echo share weight (0..1).");
        stormClimatologyMcsShare = configuration.getFloat(
            "Mcs Share",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyMcsShare,
            0.0F,
            1.0F,
            "MCS share weight (0..1).");
        stormClimatologySupercellShare = configuration.getFloat(
            "Supercell Share",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologySupercellShare,
            0.0F,
            1.0F,
            "Supercell share weight (0..1).");
        stormClimatologyLpShare = configuration.getFloat(
            "Lp Share",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyLpShare,
            0.0F,
            0.95F,
            "LP share within supercells (0..0.95).");
        stormClimatologyHpShare = configuration.getFloat(
            "Hp Share",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyHpShare,
            0.0F,
            0.95F,
            "HP share within supercells (0..0.95).");
        stormClimatologyBaseIntensity01 = configuration.getFloat(
            "Base Intensity 01",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyBaseIntensity01,
            0.0F,
            1.0F,
            "Base mean intensity envelope (0..1).");
        stormClimatologySeasonalIntensityModulation = configuration.getFloat(
            "Seasonal Intensity Modulation",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologySeasonalIntensityModulation,
            0.0F,
            0.5F,
            "Seasonal intensity envelope modulation (0..0.5).");
        stormClimatologyBaseHailPropensity01 = configuration.getFloat(
            "Base Hail Propensity 01",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyBaseHailPropensity01,
            0.0F,
            1.0F,
            "Base hail propensity envelope (0..1).");
        stormClimatologyBaseTornadoPropensity01 = configuration.getFloat(
            "Base Tornado Propensity 01",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyBaseTornadoPropensity01,
            0.0F,
            1.0F,
            "Base tornado propensity envelope (0..1).");
        stormClimatologySeasonalPropensityModulation = configuration.getFloat(
            "Seasonal Propensity Modulation",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologySeasonalPropensityModulation,
            0.0F,
            0.5F,
            "Seasonal hail/tornado propensity modulation (0..0.5).");
        stormClimatologyRegimePropensityModulation = configuration.getFloat(
            "Regime Propensity Modulation",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyRegimePropensityModulation,
            0.0F,
            0.5F,
            "Regime hail/tornado propensity modulation (0..0.5).");
        stormClimatologyPreferredMotionBearingDegrees = configuration.getFloat(
            "Preferred Motion Bearing Degrees",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyPreferredMotionBearingDegrees,
            0.0F,
            360.0F,
            "Preferred storm motion bearing degrees (0..360).");
        stormClimatologyPreferredMotionSpeedMps = configuration.getFloat(
            "Preferred Motion Speed Mps",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyPreferredMotionSpeedMps,
            0.0F,
            40.0F,
            "Preferred storm motion speed m/s (0..40).");
        stormClimatologyMotionSpreadDegrees = configuration.getFloat(
            "Motion Spread Degrees",
            CATEGORY_WEATHER_CLIMATOLOGY,
            (float) stormClimatologyMotionSpreadDegrees,
            0.0F,
            180.0F,
            "Deterministic motion bearing spread degrees (0..180).");
    }

    private static void loadBoundaryConfig(Configuration configuration) {
        boundaryPblMinMeters = configuration.getFloat(
            "Pbl Min Meters",
            CATEGORY_WEATHER_BOUNDARY,
            (float) boundaryPblMinMeters,
            50.0F,
            1000.0F,
            "Minimum planetary boundary-layer depth in meters (50..1000).");
        boundaryPblMaxMeters = configuration.getFloat(
            "Pbl Max Meters",
            CATEGORY_WEATHER_BOUNDARY,
            (float) boundaryPblMaxMeters,
            300.0F,
            5000.0F,
            "Maximum planetary boundary-layer depth in meters (300..5000).");
        boundaryHeatingCPerHour = configuration.getFloat(
            "Heating C Per Hour",
            CATEGORY_WEATHER_BOUNDARY,
            (float) boundaryHeatingCPerHour,
            0.0F,
            20.0F,
            "Daytime surface heating rate in Celsius per hour (0..20).");
        boundaryCoolingCPerHour = configuration.getFloat(
            "Cooling C Per Hour",
            CATEGORY_WEATHER_BOUNDARY,
            (float) boundaryCoolingCPerHour,
            0.0F,
            20.0F,
            "Nighttime surface cooling rate in Celsius per hour (0..20).");
        boundaryMoistureFluxPerHour = configuration.getFloat(
            "Moisture Flux Per Hour",
            CATEGORY_WEATHER_BOUNDARY,
            (float) boundaryMoistureFluxPerHour,
            0.0F,
            1.0F,
            "Surface moisture exchange rate toward the background source per hour (0..1).");
        boundaryFrictionPerHour = configuration.getFloat(
            "Friction Per Hour",
            CATEGORY_WEATHER_BOUNDARY,
            (float) boundaryFrictionPerHour,
            0.0F,
            2.0F,
            "Boundary-layer surface friction rate per hour (0..2).");
        boundaryMixingPerHour = configuration.getFloat(
            "Mixing Per Hour",
            CATEGORY_WEATHER_BOUNDARY,
            (float) boundaryMixingPerHour,
            0.0F,
            10.0F,
            "Boundary-layer heat/moisture mixing rate per hour (0..10).");
        boundaryCinScaleJPerKg = configuration.getFloat(
            "Cin Scale J Per Kg",
            CATEGORY_WEATHER_BOUNDARY,
            (float) boundaryCinScaleJPerKg,
            20.0F,
            2000.0F,
            "CIN magnitude mapped to full cap suppression in J/kg (20..2000).");
        boundaryPblSuppressionWeight = configuration.getFloat(
            "Pbl Suppression Weight",
            CATEGORY_WEATHER_BOUNDARY,
            (float) boundaryPblSuppressionWeight,
            0.0F,
            1.0F,
            "Weight of shallow boundary-layer depth in cap suppression (0..1).");
        boundaryMinInitiationFactor = configuration.getFloat(
            "Min Initiation Factor",
            CATEGORY_WEATHER_BOUNDARY,
            (float) boundaryMinInitiationFactor,
            0.0F,
            1.0F,
            "Minimum initiation factor required for automatic/boundary-collision spawning (0..1).");
    }

    private static void loadSurfaceConfig(Configuration configuration) {
        surfaceEnabled = configuration.getBoolean(
            "Enable Surface Physics",
            CATEGORY_WEATHER_SURFACE,
            surfaceEnabled,
            "Enables M6.2d radiation/energy balance, land/water/ice heat capacity, evapotranspiration and snow/albedo physics (default true; set false to opt out to M6.2c boundary behavior). Restart required.");
        surfaceLatitudeDegrees = configuration.getFloat(
            "Latitude Degrees",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceLatitudeDegrees,
            -90.0F,
            90.0F,
            "Latitude for solar declination/insolation in degrees (-90..90).");
        surfaceAxialTiltDegrees = configuration.getFloat(
            "Axial Tilt Degrees",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceAxialTiltDegrees,
            0.0F,
            45.0F,
            "Axial tilt used for seasonal solar declination in degrees (0..45).");
        surfaceSolarConstantWm2 = configuration.getFloat(
            "Solar Constant Wm2",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceSolarConstantWm2,
            0.0F,
            2000.0F,
            "Top-of-atmosphere solar constant in W/m2 (0..2000).");
        surfaceClearSkyTransmissivity = configuration.getFloat(
            "Clear Sky Transmissivity",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceClearSkyTransmissivity,
            0.0F,
            1.0F,
            "Fraction of solar constant reaching the surface under clear skies (0..1).");
        surfaceCloudShadingFraction = configuration.getFloat(
            "Cloud Shading Fraction",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceCloudShadingFraction,
            0.0F,
            1.0F,
            "Fraction of solar radiation shaded at full cloud cover (0..1).");
        surfaceCloudLongwaveReduction = configuration.getFloat(
            "Cloud Longwave Reduction",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceCloudLongwaveReduction,
            0.0F,
            1.0F,
            "Fraction of longwave cooling reduced at full cloud cover (0..1).");
        surfaceLongwaveCoolingWm2 = configuration.getFloat(
            "Longwave Cooling Wm2",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceLongwaveCoolingWm2,
            0.0F,
            300.0F,
            "Clear-sky longwave cooling flux in W/m2 (0..300).");
        surfaceThermalResponseCPerHourPerWm2 = configuration.getFloat(
            "Thermal Response C Per Hour Per Wm2",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceThermalResponseCPerHourPerWm2,
            0.0F,
            0.1F,
            "Surface temperature response Celsius per hour per W/m2 before heat-capacity division (0..0.1).");
        surfaceLandHeatCapacityFactor = configuration.getFloat(
            "Land Heat Capacity Factor",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceLandHeatCapacityFactor,
            0.2F,
            10.0F,
            "Relative thermal inertia factor for land surfaces (0.2..10).");
        surfaceWaterHeatCapacityFactor = configuration.getFloat(
            "Water Heat Capacity Factor",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceWaterHeatCapacityFactor,
            0.2F,
            10.0F,
            "Relative thermal inertia factor for water surfaces (0.2..10; higher slows temperature change).");
        surfaceIceHeatCapacityFactor = configuration.getFloat(
            "Ice Heat Capacity Factor",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceIceHeatCapacityFactor,
            0.2F,
            10.0F,
            "Relative thermal inertia factor for ice surfaces (0.2..10).");
        surfaceSensibleFraction = configuration.getFloat(
            "Sensible Fraction",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceSensibleFraction,
            0.0F,
            1.0F,
            "Fraction of net surface radiation reported/applied as sensible heat flux (0..1).");
        surfaceLatentFraction = configuration.getFloat(
            "Latent Fraction",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceLatentFraction,
            0.0F,
            1.0F,
            "Fraction of positive net radiation as latent heat/evapotranspiration (0..1; clamped with sensible).");
        surfaceSnowAlbedoMax = configuration.getFloat(
            "Snow Albedo Max",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceSnowAlbedoMax,
            0.0F,
            1.0F,
            "Maximum surface albedo at full snow cover (0..1).");
        surfaceSnowFullDepthMeters = configuration.getFloat(
            "Snow Full Depth Meters",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceSnowFullDepthMeters,
            0.01F,
            2.0F,
            "Snow depth in meters mapped to full snow cover/albedo (0.01..2).");
        surfaceSnowGainMetersPerSecond = configuration.getFloat(
            "Snow Gain Meters Per Second",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceSnowGainMetersPerSecond,
            0.0F,
            0.01F,
            "Snow accumulation meters per second of normalized precipitation influence (0..0.01).");
        surfaceSnowMeltMetersPerSecond = configuration.getFloat(
            "Snow Melt Meters Per Second",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceSnowMeltMetersPerSecond,
            0.0F,
            0.01F,
            "Snow melt meters per second at the melt temperature scale (0..0.01).");
        surfaceSnowMeltTempScaleC = configuration.getFloat(
            "Snow Melt Temp Scale C",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceSnowMeltTempScaleC,
            1.0F,
            30.0F,
            "Temperature above freezing scaling snow melt rate in Celsius (1..30).");
        surfaceMoistureGainPerSecond = configuration.getFloat(
            "Moisture Gain Per Second",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceMoistureGainPerSecond,
            0.0F,
            0.01F,
            "Liquid precipitation surface moisture gain per second of influence (0..0.01).");
        surfaceEvapotranspirationRatePerHour = configuration.getFloat(
            "Evapotranspiration Rate Per Hour",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceEvapotranspirationRatePerHour,
            0.0F,
            1.0F,
            "Surface/root moisture removal rate per hour scaled by latent flux (0..1).");
        surfaceRunoffRatePerHour = configuration.getFloat(
            "Runoff Rate Per Hour",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceRunoffRatePerHour,
            0.0F,
            2.0F,
            "Runoff rate for surface moisture above field capacity per hour (0..2).");
        surfaceRootZoneExchangePerHour = configuration.getFloat(
            "Root Zone Exchange Per Hour",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceRootZoneExchangePerHour,
            0.0F,
            1.0F,
            "Surface/root-zone moisture exchange rate per hour (0..1).");
        surfaceWindBreezeGainMpsPerK = configuration.getFloat(
            "Wind Breeze Gain Mps Per K",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceWindBreezeGainMpsPerK,
            0.0F,
            3.0F,
            "Low-level wind response to horizontal surface temperature contrasts in m/s per K (0..3).");
        surfaceFieldCapacity01 = configuration.getFloat(
            "Field Capacity",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceFieldCapacity01,
            0.1F,
            1.0F,
            "Surface moisture capacity above which runoff starts (0.1..1).");
        surfaceFreezeMoisturePerHour = configuration.getFloat(
            "Freeze Moisture Per Hour",
            CATEGORY_WEATHER_SURFACE,
            (float) surfaceFreezeMoisturePerHour,
            0.0F,
            1.0F,
            "Fraction of surface moisture frozen toward snow per hour below freezing (0..1).");
    }

    private static void loadTerrainConfig(Configuration configuration) {
        terrainEnabled = configuration.getBoolean(
            "Enable Terrain Physics",
            CATEGORY_WEATHER_TERRAIN,
            terrainEnabled,
            "Enables M6.2d terrain elevation lapse, orographic lift/rain shadow and low-level blocking/steering (default true; set false to opt out to M6.2c behavior). Restart required.");
        terrainOrographicLiftGain = configuration.getFloat(
            "Orographic Lift Gain",
            CATEGORY_WEATHER_TERRAIN,
            (float) terrainOrographicLiftGain,
            0.0F,
            3.0F,
            "Gain on upslope orographic lift/cloud/feedback proxy (0..3).");
        terrainOrographicCloudGain = configuration.getFloat(
            "Orographic Cloud Gain",
            CATEGORY_WEATHER_TERRAIN,
            (float) terrainOrographicCloudGain,
            0.0F,
            3.0F,
            "Gain on orographic cloud coverage contribution (0..3).");
        terrainRainShadowDryingGain = configuration.getFloat(
            "Rain Shadow Drying Gain",
            CATEGORY_WEATHER_TERRAIN,
            (float) terrainRainShadowDryingGain,
            0.0F,
            2.0F,
            "Gain on downslope lee-side drying/rain shadow (0..2).");
        terrainBlockingStrength = configuration.getFloat(
            "Blocking Strength",
            CATEGORY_WEATHER_TERRAIN,
            (float) terrainBlockingStrength,
            0.0F,
            1.0F,
            "Fraction of cross-ridge low-level wind removed by terrain blocking (0..1).");
        terrainSteeringWeight = configuration.getFloat(
            "Terrain Steering Weight",
            CATEGORY_WEATHER_TERRAIN,
            (float) terrainSteeringWeight,
            0.0F,
            1.0F,
            "Along-contour low-level wind steering weight on steep terrain (0..1).");
        terrainElevationLapseKPerMeter = configuration.getFloat(
            "Elevation Lapse K Per Meter",
            CATEGORY_WEATHER_TERRAIN,
            (float) terrainElevationLapseKPerMeter,
            0.0F,
            0.02F,
            "Temperature adjustment per meter of terrain elevation difference from background in C/m (0..0.02).");
        terrainMaxElevationMeters = configuration.getFloat(
            "Max Elevation Meters",
            CATEGORY_WEATHER_TERRAIN,
            (float) terrainMaxElevationMeters,
            100.0F,
            8192.0F,
            "Hard clamp on terrain elevation in meters (100..8192).");
        terrainOrographicWindScaleMps = configuration.getFloat(
            "Orographic Wind Scale Mps",
            CATEGORY_WEATHER_TERRAIN,
            (float) terrainOrographicWindScaleMps,
            1.0F,
            30.0F,
            "Upslope wind speed in m/s mapped to full orographic lift (1..30).");
    }

    private static void loadMicrophysicsConfig(Configuration configuration) {
        microphysicsEnabled = configuration.getBoolean(
            "Enable Microphysics",
            CATEGORY_WEATHER_MICROPHYSICS,
            microphysicsEnabled,
            "Enables M6.2e bounded cloud/condensate microphysics and precipitation coupling (default true; set false to opt out to M6.2d cloud proxy behavior). Restart required.");
        microphysicsAutoconversionPerSecond = configuration.getFloat(
            "Autoconversion Per Second",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsAutoconversionPerSecond,
            0.0F,
            0.2F,
            "Cloud-to-rain/snow autoconversion rate per second (0..0.2).");
        microphysicsAutoconversionThreshold = configuration.getFloat(
            "Autoconversion Threshold",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsAutoconversionThreshold,
            0.0F,
            0.8F,
            "Cloud condensate threshold before autoconversion starts (0..0.8).");
        microphysicsAccretionPerSecond = configuration.getFloat(
            "Accretion Per Second",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsAccretionPerSecond,
            0.0F,
            0.5F,
            "Collection/accretion of cloud by existing precipitation rate (0..0.5).");
        microphysicsMeltingPerSecond = configuration.getFloat(
            "Melting Per Second",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsMeltingPerSecond,
            0.0F,
            0.5F,
            "Warm snow/graupel melting rate per second (0..0.5).");
        microphysicsFreezingPerSecond = configuration.getFloat(
            "Freezing Per Second",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsFreezingPerSecond,
            0.0F,
            0.5F,
            "Cold rain freezing rate per second (0..0.5).");
        microphysicsRimingPerSecond = configuration.getFloat(
            "Riming Per Second",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsRimingPerSecond,
            0.0F,
            0.3F,
            "Supercooled cloud riming into graupel/hail proxy rate (0..0.3).");
        microphysicsGraupelFraction = configuration.getFloat(
            "Graupel Fraction",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsGraupelFraction,
            0.0F,
            1.0F,
            "Share of riming/freezing converted to graupel/hail proxy versus snow (0..1).");
        microphysicsColdPhaseRangeC = configuration.getFloat(
            "Cold Phase Range C",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsColdPhaseRangeC,
            1.0F,
            40.0F,
            "Temperature range below freezing over which cloud shifts from liquid to ice (1..40).");
        microphysicsFallSpeedRainMps = configuration.getFloat(
            "Fall Speed Rain Mps",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsFallSpeedRainMps,
            0.5F,
            30.0F,
            "Rain fallout speed proxy in m/s (0.5..30).");
        microphysicsFallSpeedSnowMps = configuration.getFloat(
            "Fall Speed Snow Mps",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsFallSpeedSnowMps,
            0.1F,
            15.0F,
            "Snow fallout speed proxy in m/s (0.1..15).");
        microphysicsFallSpeedGraupelMps = configuration.getFloat(
            "Fall Speed Graupel Mps",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsFallSpeedGraupelMps,
            0.5F,
            30.0F,
            "Graupel/hail fallout speed proxy in m/s (0.5..30).");
        microphysicsEvaporationPerSecond = configuration.getFloat(
            "Evaporation Per Second",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsEvaporationPerSecond,
            0.0F,
            0.3F,
            "Sub-cloud evaporation/sublimation rate per second (0..0.3).");
        microphysicsEvaporationRhThreshold = configuration.getFloat(
            "Evaporation Rh Threshold",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsEvaporationRhThreshold,
            0.0F,
            1.0F,
            "Relative humidity below which hydrometeors evaporate/sublimate (0..1).");
        microphysicsEvaporationCoolingCPerFraction = configuration.getFloat(
            "Evaporation Cooling C Per Fraction",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsEvaporationCoolingCPerFraction,
            0.0F,
            40.0F,
            "Cooling Celsius per evaporated hydrometeor fraction (0..40).");
        microphysicsEvaporationMoisteningGain = configuration.getFloat(
            "Evaporation Moistening Gain",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsEvaporationMoisteningGain,
            0.0F,
            3.0F,
            "Humidity gain per evaporated hydrometeor fraction (0..3).");
        microphysicsMeltingTempScaleC = configuration.getFloat(
            "Melting Temp Scale C",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsMeltingTempScaleC,
            1.0F,
            40.0F,
            "Warm temperature scaling for melting rate in Celsius (1..40).");
        microphysicsFreezingLevelC = configuration.getFloat(
            "Freezing Level C",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsFreezingLevelC,
            -10.0F,
            10.0F,
            "Temperature threshold for freezing level and phase partition (C).");
        microphysicsSnowLevelOffsetMeters = configuration.getFloat(
            "Snow Level Offset Meters",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsSnowLevelOffsetMeters,
            0.0F,
            3000.0F,
            "Snow-level proxy offset below the freezing level in meters (0..3000).");
        microphysicsReflectivityRainCoeff = configuration.getFloat(
            "Reflectivity Rain Coeff",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsReflectivityRainCoeff,
            0.0F,
            2000.0F,
            "Rain contribution coefficient to reflectivity proxy (0..2000).");
        microphysicsReflectivitySnowCoeff = configuration.getFloat(
            "Reflectivity Snow Coeff",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsReflectivitySnowCoeff,
            0.0F,
            2000.0F,
            "Snow contribution coefficient to reflectivity proxy (0..2000).");
        microphysicsReflectivityGraupelCoeff = configuration.getFloat(
            "Reflectivity Graupel Coeff",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsReflectivityGraupelCoeff,
            0.0F,
            3000.0F,
            "Graupel/hail contribution coefficient to reflectivity proxy (0..3000).");
        microphysicsMaxReflectivityDbz = configuration.getFloat(
            "Max Reflectivity Dbz",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsMaxReflectivityDbz,
            10.0F,
            100.0F,
            "Hard cap on reflectivity proxy in dBZ (10..100).");
        microphysicsMaxHydrometeor01 = configuration.getFloat(
            "Max Hydrometeor",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsMaxHydrometeor01,
            0.1F,
            2.0F,
            "Hard cap on each normalized hydrometeor proxy (0.1..2).");
        microphysicsStormSeedFractionPerSecond = configuration.getFloat(
            "Storm Seed Fraction Per Second",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsStormSeedFractionPerSecond,
            0.0F,
            0.5F,
            "Hydrometeor seeding fraction per second from storm precipitation feedback (0..0.5).");
        microphysicsPrecipitationEfficiencyCloudScale = configuration.getFloat(
            "Precipitation Efficiency Cloud Scale",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsPrecipitationEfficiencyCloudScale,
            0.001F,
            10.0F,
            "Cloud loading scale in precipitation-efficiency denominator (0.001..10).");
        microphysicsFidelityEnabled = configuration.getBoolean(
            "Enable Microphysics Fidelity",
            CATEGORY_WEATHER_MICROPHYSICS,
            microphysicsFidelityEnabled,
            "Enables bounded M6.3c hail-size/two-moment-like, coupled precipitation efficiency, anvil/outflow detrainment and cold-pool feedback proxies (default true; set false to opt out to legacy bulk microphysics).");
        microphysicsMaxHailDiameterMm = configuration.getFloat(
            "Max Hail Diameter Mm",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsMaxHailDiameterMm,
            5.0F,
            200.0F,
            "Maximum modeled hail diameter proxy in mm (5..200).");
        microphysicsHailSizeGain = configuration.getFloat(
            "Hail Size Gain",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsHailSizeGain,
            0.0F,
            3.0F,
            "Hail size proxy response gain (0..3).");
        microphysicsMassNumberCoupling = configuration.getFloat(
            "Mass Number Coupling",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsMassNumberCoupling,
            0.0F,
            1.0F,
            "Two-moment-like hail mass/number coupling (0..1).");
        microphysicsPrecipitationEfficiencyUpdraftGain = configuration.getFloat(
            "Precipitation Efficiency Updraft Gain",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsPrecipitationEfficiencyUpdraftGain,
            0.0F,
            1.0F,
            "Updraft coupling gain for precipitation efficiency (0..1).");
        microphysicsPrecipitationEfficiencyDowndraftPenalty = configuration.getFloat(
            "Precipitation Efficiency Downdraft Penalty",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsPrecipitationEfficiencyDowndraftPenalty,
            0.0F,
            1.0F,
            "Downdraft coupling penalty for precipitation efficiency (0..1).");
        microphysicsPrecipitationEfficiencyHumidityWeight = configuration.getFloat(
            "Precipitation Efficiency Humidity Weight",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsPrecipitationEfficiencyHumidityWeight,
            0.0F,
            1.0F,
            "Humidity coupling weight for precipitation efficiency (0..1).");
        microphysicsAnvilDetrainmentGain = configuration.getFloat(
            "Anvil Detrainment Gain",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsAnvilDetrainmentGain,
            0.0F,
            2.0F,
            "Anvil ice detrainment gain (0..2).");
        microphysicsOutflowDetrainmentGain = configuration.getFloat(
            "Outflow Detrainment Gain",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsOutflowDetrainmentGain,
            0.0F,
            2.0F,
            "Outflow detrainment gain (0..2).");
        microphysicsGraupelHailSeedingGain = configuration.getFloat(
            "Graupel Hail Seeding Gain",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsGraupelHailSeedingGain,
            0.0F,
            1.0F,
            "Storm-to-grid graupel/hail seeding gain (0..1).");
        microphysicsColdPoolDowndraftFeedbackGain = configuration.getFloat(
            "Cold Pool Downdraft Feedback Gain",
            CATEGORY_WEATHER_MICROPHYSICS,
            (float) microphysicsColdPoolDowndraftFeedbackGain,
            0.0F,
            1.0F,
            "Microphysics precipitation-efficiency to cold-pool/downdraft feedback gain (0..1).");
    }

    private static void loadLightningConfig(Configuration configuration) {
        lightningChargeBuildRate = configuration.getFloat(
            "Charge Build Rate",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningChargeBuildRate,
            0.0F,
            2.0F,
            "Electrification charge build rate multiplier (0..2).");
        lightningChargeDecayRate = configuration.getFloat(
            "Charge Decay Rate",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningChargeDecayRate,
            0.0F,
            2.0F,
            "Electrification charge decay rate per second (0..2).");
        lightningOnsetCharge01 = configuration.getFloat(
            "Onset Charge",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningOnsetCharge01,
            0.05F,
            0.95F,
            "Charge threshold at which lightning begins striking (0.05..0.95).");
        lightningShutdownCharge01 = configuration.getFloat(
            "Shutdown Charge",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningShutdownCharge01,
            0.0F,
            0.94F,
            "Charge threshold below which electrified storms stop discharging (0..0.94; clamped below onset).");
        lightningMinIntensity01 = configuration.getFloat(
            "Min Intensity",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningMinIntensity01,
            0.0F,
            1.0F,
            "Minimum storm intensity for charge production (0..1).");
        lightningMinMoisture01 = configuration.getFloat(
            "Min Moisture",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningMinMoisture01,
            0.0F,
            1.0F,
            "Minimum storm moisture for charge production (0..1).");
        lightningUpdraftWeight = configuration.getFloat(
            "Updraft Weight",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningUpdraftWeight,
            0.0F,
            1.0F,
            "Weight of updraft proxy in charge production (0..1).");
        lightningIceWeight = configuration.getFloat(
            "Ice Weight",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningIceWeight,
            0.0F,
            1.0F,
            "Weight of hail/graupel ice proxy in charge production (0..1).");
        lightningInstabilityWeight = configuration.getFloat(
            "Instability Weight",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningInstabilityWeight,
            0.0F,
            1.0F,
            "Weight of instability in charge production (0..1).");
        lightningIcChance = configuration.getFloat(
            "IC Chance",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningIcChance,
            0.0F,
            1.0F,
            "Relative weight of intra-cloud lightning flashes (0..1).");
        lightningCcChance = configuration.getFloat(
            "CC Chance",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningCcChance,
            0.0F,
            1.0F,
            "Relative weight of cloud-to-cloud lightning flashes (0..1).");
        lightningCgChance = configuration.getFloat(
            "CG Chance",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningCgChance,
            0.0F,
            1.0F,
            "Relative weight of cloud-to-ground lightning flashes (0..1).");
        lightningMinFlashIntervalSeconds = configuration.getFloat(
            "Min Flash Interval Seconds",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningMinFlashIntervalSeconds,
            0.25F,
            60.0F,
            "Fastest storm flash interval in seconds (0.25..60).");
        lightningMaxFlashIntervalSeconds = configuration.getFloat(
            "Max Flash Interval Seconds",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningMaxFlashIntervalSeconds,
            0.25F,
            120.0F,
            "Slowest storm flash interval in seconds (0.25..120).");
        lightningGroundStrikeRadiusFraction = configuration.getFloat(
            "Ground Strike Radius Fraction",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningGroundStrikeRadiusFraction,
            0.05F,
            1.0F,
            "Fraction of storm radius used for inside-storm cloud-to-ground targets (0.05..1).");
        lightningCloudStrikeSpreadFactor = configuration.getFloat(
            "Cloud Strike Spread Factor",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningCloudStrikeSpreadFactor,
            0.05F,
            1.5F,
            "Cloud-to-cloud reach factor for nearby storm centers (0.05..1.5).");
        lightningLeaderSegments = configuration.getInt(
            "Leader Segments",
            CATEGORY_WEATHER_LIGHTNING,
            lightningLeaderSegments,
            3,
            32,
            "Number of deterministic leader segments per strike (3..32).");
        lightningMaxBranches = configuration.getInt(
            "Max Branches",
            CATEGORY_WEATHER_LIGHTNING,
            lightningMaxBranches,
            0,
            12,
            "Maximum deterministic branches per strike (0..12).");
        lightningBranchLengthFraction = configuration.getFloat(
            "Branch Length Fraction",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningBranchLengthFraction,
            0.05F,
            1.0F,
            "Branch reach as a fraction of storm radius (0.05..1).");
        lightningMaxResidentStrikes = configuration.getInt(
            "Max Resident Strikes",
            CATEGORY_WEATHER_LIGHTNING,
            lightningMaxResidentStrikes,
            8,
            256,
            "Maximum retained active lightning events (8..256).");
        lightningGameplayEffects = configuration.getBoolean(
            "Enable Lightning Gameplay Effects",
            CATEGORY_WEATHER_LIGHTNING,
            lightningGameplayEffects,
            "Spawns vanilla Minecraft lightning bolts for cloud-to-ground strikes, preserving vanilla visuals, sound, fire and entity effects governed by world rules/difficulty; false keeps lightning presentation-only.");
        lightningEntityTargetChance = configuration.getFloat(
            "Entity Target Chance",
            CATEGORY_WEATHER_LIGHTNING,
            (float) lightningEntityTargetChance,
            0.0F,
            1.0F,
            "Deterministic chance that a ground strike targets a nearby living entity inside the storm footprint (0..1).");
        lightningPreferHighGround = configuration.getBoolean(
            "Prefer High Ground",
            CATEGORY_WEATHER_LIGHTNING,
            lightningPreferHighGround,
            "Bias cloud-to-ground targeting toward the highest loaded terrain candidate inside the storm footprint.");
        lightningConductorBlockTokens = configuration.getString(
            "Conductor Block Tokens",
            CATEGORY_WEATHER_LIGHTNING,
            lightningConductorBlockTokens,
            "Comma-separated lowercase block-name/class tokens treated as lightning conductors/rods during target weighting; vanilla 1.7.10 has no lightning rod block.");
    }

    private static void loadClimateRegimeConfig(Configuration configuration) {
        climateRegimeEnabled = configuration.getBoolean(
            "Enable Climate Regimes",
            CATEGORY_WEATHER_REGIMES,
            climateRegimeEnabled,
            "Enables bounded deterministic multi-day climate-regime envelopes and wet/dry spell memory (default true; set false to opt out to legacy/M6.3c behavior). Restart required.");
        climateRegimeEnsoPeriodDays = configuration.getFloat(
            "Enso Period Days",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeEnsoPeriodDays,
            180.0F,
            3650.0F,
            "ENSO-like mode period in days (180..3650).");
        climateRegimeNaoPeriodDays = configuration.getFloat(
            "Nao Period Days",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeNaoPeriodDays,
            3.0F,
            180.0F,
            "NAO-like mode period in days (3..180).");
        climateRegimeMonsoonPeriodDays = configuration.getFloat(
            "Monsoon Period Days",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeMonsoonPeriodDays,
            30.0F,
            365.0F,
            "Monsoon seasonal cycle period in days (30..365).");
        climateRegimeBlockingPeriodDays = configuration.getFloat(
            "Blocking Period Days",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeBlockingPeriodDays,
            3.0F,
            90.0F,
            "Blocking regime persistence period in days (3..90).");
        climateRegimeJetRegimePeriodDays = configuration.getFloat(
            "Jet Regime Period Days",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeJetRegimePeriodDays,
            2.0F,
            60.0F,
            "Jet-regime persistence period in days (2..60).");
        climateRegimeStormTrackShiftPeriodDays = configuration.getFloat(
            "Storm Track Shift Period Days",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeStormTrackShiftPeriodDays,
            7.0F,
            180.0F,
            "Storm-track shift period in days (7..180).");
        climateRegimeWetDrySpellPeriodDays = configuration.getFloat(
            "Wet Dry Spell Period Days",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeWetDrySpellPeriodDays,
            3.0F,
            90.0F,
            "Wet/dry spell memory period in days (3..90).");
        climateRegimeEnsoAmplitude = configuration.getFloat(
            "Enso Amplitude",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeEnsoAmplitude,
            0.0F,
            1.0F,
            "ENSO-like mode amplitude (0..1).");
        climateRegimeNaoAmplitude = configuration.getFloat(
            "Nao Amplitude",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeNaoAmplitude,
            0.0F,
            1.0F,
            "NAO-like mode amplitude (0..1).");
        climateRegimeMonsoonAmplitude = configuration.getFloat(
            "Monsoon Amplitude",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeMonsoonAmplitude,
            0.0F,
            1.0F,
            "Monsoon wet/dry amplitude (0..1).");
        climateRegimeBlockingAmplitude = configuration.getFloat(
            "Blocking Amplitude",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeBlockingAmplitude,
            0.0F,
            1.0F,
            "Blocking regime amplitude (0..1).");
        climateRegimeJetRegimeAmplitude = configuration.getFloat(
            "Jet Regime Amplitude",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeJetRegimeAmplitude,
            0.0F,
            1.0F,
            "Jet-regime amplitude (0..1).");
        climateRegimeStormTrackShiftAmplitude = configuration.getFloat(
            "Storm Track Shift Amplitude",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeStormTrackShiftAmplitude,
            0.0F,
            1.0F,
            "Storm-track shift amplitude (0..1).");
        climateRegimeWetDryMemoryAmplitude = configuration.getFloat(
            "Wet Dry Memory Amplitude",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeWetDryMemoryAmplitude,
            0.0F,
            1.0F,
            "Wet/dry spell memory amplitude (0..1).");
        climateRegimeStormFrequencyModulation = configuration.getFloat(
            "Storm Frequency Modulation",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeStormFrequencyModulation,
            0.0F,
            0.9F,
            "Seasonal storm-frequency modulation (0..0.9).");
        climateRegimeTemperatureAnomalyScaleC = configuration.getFloat(
            "Temperature Anomaly Scale C",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeTemperatureAnomalyScaleC,
            0.0F,
            8.0F,
            "Bounded regime temperature anomaly scale C (0..8).");
        climateRegimeMoistureAnomalyScale01 = configuration.getFloat(
            "Moisture Anomaly Scale 01",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeMoistureAnomalyScale01,
            0.0F,
            1.0F,
            "Bounded regime moisture anomaly scale (0..1).");
        climateRegimeRelaxationSeconds = configuration.getFloat(
            "Regime Relaxation Seconds",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeRelaxationSeconds,
            60.0F,
            86400.0F,
            "Regime relaxation timescale seconds (60..86400).");
        climateRegimeWetDryMemoryTauSeconds = configuration.getFloat(
            "Wet Dry Memory Tau Seconds",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeWetDryMemoryTauSeconds,
            3600.0F,
            604800.0F,
            "Wet/dry memory timescale seconds (3600..604800).");
        climateRegimeMaxSpellSeconds = configuration.getFloat(
            "Max Spell Seconds",
            CATEGORY_WEATHER_REGIMES,
            (float) climateRegimeMaxSpellSeconds,
            3600.0F,
            31536000.0F,
            "Hard cap on wet/dry spell memory seconds.");
    }

    private static void loadOceanMemoryConfig(Configuration configuration) {
        oceanMemoryEnabled = configuration.getBoolean(
            "Enable Ocean Memory",
            CATEGORY_WEATHER_OCEAN,
            oceanMemoryEnabled,
            "Enables bounded ocean SST-anomaly, current/heat-transport and land-ocean moisture recycling proxies (default true; set false to opt out to legacy/M6.3c behavior). Restart required.");
        oceanMemoryMixedLayerDepthMeters = configuration.getFloat(
            "Mixed Layer Depth Meters",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryMixedLayerDepthMeters,
            5.0F,
            500.0F,
            "Ocean mixed-layer depth proxy in meters (5..500).");
        oceanMemorySstRelaxPerHour = configuration.getFloat(
            "Sst Relax Per Hour",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemorySstRelaxPerHour,
            0.0F,
            0.5F,
            "SST anomaly relaxation per hour (0..0.5).");
        oceanMemoryMaxSstAnomalyC = configuration.getFloat(
            "Max Sst Anomaly C",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryMaxSstAnomalyC,
            0.05F,
            12.0F,
            "Hard cap on SST anomaly in C (0.05..12).");
        oceanMemorySstSeedAmplitudeC = configuration.getFloat(
            "Sst Seed Amplitude C",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemorySstSeedAmplitudeC,
            0.0F,
            8.0F,
            "Seeded spatial SST anomaly amplitude C (0..8).");
        oceanMemoryHeatTransportGain = configuration.getFloat(
            "Heat Transport Gain",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryHeatTransportGain,
            0.0F,
            1.0F,
            "Ocean heat-transport coupling gain (0..1).");
        oceanMemoryCurrentSpeedMps = configuration.getFloat(
            "Current Speed Mps",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryCurrentSpeedMps,
            0.0F,
            3.0F,
            "Ocean surface current speed in m/s (0..3).");
        oceanMemoryMaxCurrentMps = configuration.getFloat(
            "Max Current Mps",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryMaxCurrentMps,
            0.0F,
            10.0F,
            "Hard cap on ocean current speed m/s (0..10).");
        oceanMemoryCurrentMeanderGain = configuration.getFloat(
            "Current Meander Gain",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryCurrentMeanderGain,
            0.0F,
            1.0F,
            "Regime-coupled current meander gain (0..1).");
        oceanMemoryCurrentPeriodDays = configuration.getFloat(
            "Current Period Days",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryCurrentPeriodDays,
            2.0F,
            365.0F,
            "Ocean current/gyre period in days (2..365).");
        oceanMemoryRecyclingGain = configuration.getFloat(
            "Recycling Gain",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryRecyclingGain,
            0.0F,
            1.0F,
            "Large-scale land-ocean moisture recycling gain (0..1).");
        oceanMemoryRecyclingDistanceMeters = configuration.getFloat(
            "Recycling Distance Meters",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryRecyclingDistanceMeters,
            128.0F,
            8192.0F,
            "Land-ocean recycling radius meters (128..8192).");
        oceanMemoryRecyclingMoisturePerSecond = configuration.getFloat(
            "Recycling Moisture Per Second",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryRecyclingMoisturePerSecond,
            0.0F,
            0.01F,
            "Recycled land moisture gain per second (0..0.01).");
        oceanMemoryMaxRecycling01 = configuration.getFloat(
            "Max Recycling 01",
            CATEGORY_WEATHER_OCEAN,
            (float) oceanMemoryMaxRecycling01,
            0.0F,
            1.0F,
            "Hard cap on land-ocean recycling proxy (0..1).");
    }

    private static void loadHydrologyConfig(Configuration configuration) {
        hydrologyEnabled = configuration.getBoolean(
            "Enable Hydrology",
            CATEGORY_WEATHER_HYDROLOGY,
            hydrologyEnabled,
            "Enables bounded runoff, lateral soil-water/river routing, flood-storage and wet/dry spell memory proxies (default true; set false to opt out to legacy/M6.3c behavior). Restart required.");
        hydrologyRunoffFraction = configuration.getFloat(
            "Runoff Fraction",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologyRunoffFraction,
            0.0F,
            1.0F,
            "Runoff generation fraction (0..1).");
        hydrologyLateralTransportPerHour = configuration.getFloat(
            "Lateral Transport Per Hour",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologyLateralTransportPerHour,
            0.0F,
            2.0F,
            "Lateral soil-water transport rate per hour (0..2).");
        hydrologyRiverRoutingGain = configuration.getFloat(
            "River Routing Gain",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologyRiverRoutingGain,
            0.0F,
            2.0F,
            "River routing gain (0..2).");
        hydrologyFloodThreshold01 = configuration.getFloat(
            "Flood Threshold 01",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologyFloodThreshold01,
            0.05F,
            1.0F,
            "River/flood threshold proxy (0.05..1).");
        hydrologyFloodSpillPerHour = configuration.getFloat(
            "Flood Spill Per Hour",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologyFloodSpillPerHour,
            0.0F,
            2.0F,
            "Flood spill rate per hour (0..2).");
        hydrologyFloodDrainPerHour = configuration.getFloat(
            "Flood Drain Per Hour",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologyFloodDrainPerHour,
            0.0F,
            1.0F,
            "Flood storage drain/infiltration rate per hour (0..1).");
        hydrologyWetDryMemoryPerHour = configuration.getFloat(
            "Wet Dry Memory Per Hour",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologyWetDryMemoryPerHour,
            0.0F,
            0.5F,
            "Wet/dry memory relaxation per hour (0..0.5).");
        hydrologySpellMemoryPerHour = configuration.getFloat(
            "Spell Memory Per Hour",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologySpellMemoryPerHour,
            0.0F,
            0.5F,
            "Opposite-spell decay per hour (0..0.5).");
        hydrologyWetThreshold01 = configuration.getFloat(
            "Wet Threshold 01",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologyWetThreshold01,
            0.2F,
            0.95F,
            "Wet-spell moisture threshold (0.2..0.95).");
        hydrologyDryThreshold01 = configuration.getFloat(
            "Dry Threshold 01",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologyDryThreshold01,
            0.05F,
            0.8F,
            "Dry-spell moisture threshold (0.05..0.8).");
        hydrologyMaxSpellSeconds = configuration.getFloat(
            "Max Spell Seconds",
            CATEGORY_WEATHER_HYDROLOGY,
            (float) hydrologyMaxSpellSeconds,
            3600.0F,
            31536000.0F,
            "Hard cap on local wet/dry spell memory seconds.");
    }

    private static void loadEnsembleForecastConfig(Configuration configuration) {
        ensembleForecastEnabled = configuration.getBoolean(
            "Enable Ensemble Forecast",
            CATEGORY_WEATHER_ENSEMBLE,
            ensembleForecastEnabled,
            "Enables deterministic bounded ensemble forecasting proxies (default true; set false to opt out to legacy/M6.3d forecasts). Restart required.");
        ensembleMemberCount = configuration.getInt(
            "Member Count",
            CATEGORY_WEATHER_ENSEMBLE,
            ensembleMemberCount,
            2,
            32,
            "Deterministic ensemble member count (2..32).");
        ensembleHorizonSeconds = configuration.getFloat(
            "Horizon Seconds",
            CATEGORY_WEATHER_ENSEMBLE,
            (float) ensembleHorizonSeconds,
            60.0F,
            7200.0F,
            "Ensemble forecast horizon seconds (60..7200).");
        ensemblePerturbationScale01 = configuration.getFloat(
            "Perturbation Scale 01",
            CATEGORY_WEATHER_ENSEMBLE,
            (float) ensemblePerturbationScale01,
            0.0F,
            1.0F,
            "Ensemble perturbation scale (0..1).");
        ensembleSpeedPerturbationFraction = configuration.getFloat(
            "Speed Perturbation Fraction",
            CATEGORY_WEATHER_ENSEMBLE,
            (float) ensembleSpeedPerturbationFraction,
            0.0F,
            1.0F,
            "Member speed perturbation fraction (0..1).");
        ensembleRadiusPerturbationFraction = configuration.getFloat(
            "Radius Perturbation Fraction",
            CATEGORY_WEATHER_ENSEMBLE,
            (float) ensembleRadiusPerturbationFraction,
            0.0F,
            1.0F,
            "Member radius perturbation fraction (0..1).");
        ensembleHeadingSpreadDegrees = configuration.getFloat(
            "Heading Spread Degrees",
            CATEGORY_WEATHER_ENSEMBLE,
            (float) ensembleHeadingSpreadDegrees,
            0.0F,
            90.0F,
            "Member heading spread degrees (0..90).");
        ensembleSpreadInflation = configuration.getFloat(
            "Spread Inflation",
            CATEGORY_WEATHER_ENSEMBLE,
            (float) ensembleSpreadInflation,
            0.0F,
            0.5F,
            "Bounded spread inflation (0..0.5).");
        ensembleMaxSpreadMeters = configuration.getFloat(
            "Max Spread Meters",
            CATEGORY_WEATHER_ENSEMBLE,
            (float) ensembleMaxSpreadMeters,
            10.0F,
            10000.0F,
            "Hard cap on ensemble position spread/covariance scale meters (10..10000).");
        ensembleCovarianceRelaxPerSecond = configuration.getFloat(
            "Covariance Relax Per Second",
            CATEGORY_WEATHER_ENSEMBLE,
            (float) ensembleCovarianceRelaxPerSecond,
            0.0F,
            0.1F,
            "Ensemble covariance relaxation per second (0..0.1).");
        ensembleHazardProbabilityThreshold01 = configuration.getFloat(
            "Hazard Probability Threshold 01",
            CATEGORY_WEATHER_ENSEMBLE,
            (float) ensembleHazardProbabilityThreshold01,
            0.0F,
            1.0F,
            "Ensemble hazard probability threshold (0..1).");
        ensembleForecastRecordIntervalSeconds = configuration.getFloat(
            "Forecast Record Interval Seconds",
            CATEGORY_WEATHER_ENSEMBLE,
            (float) ensembleForecastRecordIntervalSeconds,
            1.0F,
            3600.0F,
            "Ensemble forecast record interval seconds (1..3600).");
    }

    private static void loadAssimilationConfig(Configuration configuration) {
        assimilationEnabled = configuration.getBoolean(
            "Enable Assimilation",
            CATEGORY_WEATHER_ASSIMILATION,
            assimilationEnabled,
            "Enables bounded EK-like assimilation cycle with observation-provider seam (default true; set false to opt out to legacy behavior). Restart required.");
        assimilationObservationWeight = configuration.getFloat(
            "Observation Weight",
            CATEGORY_WEATHER_ASSIMILATION,
            (float) assimilationObservationWeight,
            0.0F,
            1.0F,
            "Bounded observation update weight (0..1).");
        assimilationMaxInnovationMeters = configuration.getFloat(
            "Max Innovation Meters",
            CATEGORY_WEATHER_ASSIMILATION,
            (float) assimilationMaxInnovationMeters,
            1.0F,
            5000.0F,
            "Innovation gate/cap meters (1..5000).");
        assimilationMaxVelocityInnovationMps = configuration.getFloat(
            "Max Velocity Innovation Mps",
            CATEGORY_WEATHER_ASSIMILATION,
            (float) assimilationMaxVelocityInnovationMps,
            0.0F,
            100.0F,
            "Velocity innovation gate/cap m/s (0..100).");
        assimilationMaxEnvironmentInnovation = configuration.getFloat(
            "Max Environment Innovation",
            CATEGORY_WEATHER_ASSIMILATION,
            (float) assimilationMaxEnvironmentInnovation,
            0.0F,
            5.0F,
            "Bounded environment innovation scale (0..5).");
        assimilationInitialCovariance01 = configuration.getFloat(
            "Initial Covariance 01",
            CATEGORY_WEATHER_ASSIMILATION,
            (float) assimilationInitialCovariance01,
            0.01F,
            1.0F,
            "Initial analysis covariance (0.01..1).");
        assimilationCovarianceFloor01 = configuration.getFloat(
            "Covariance Floor 01",
            CATEGORY_WEATHER_ASSIMILATION,
            (float) assimilationCovarianceFloor01,
            0.0F,
            0.5F,
            "Covariance floor (0..0.5).");
        assimilationCovarianceCeiling01 = configuration.getFloat(
            "Covariance Ceiling 01",
            CATEGORY_WEATHER_ASSIMILATION,
            (float) assimilationCovarianceCeiling01,
            0.05F,
            1.0F,
            "Covariance ceiling (0.05..1).");
        assimilationCovarianceGrowthPerSecond = configuration.getFloat(
            "Covariance Growth Per Second",
            CATEGORY_WEATHER_ASSIMILATION,
            (float) assimilationCovarianceGrowthPerSecond,
            0.0F,
            0.05F,
            "Covariance growth per second (0..0.05).");
        assimilationIntervalSeconds = configuration.getFloat(
            "Assimilation Interval Seconds",
            CATEGORY_WEATHER_ASSIMILATION,
            (float) assimilationIntervalSeconds,
            1.0F,
            3600.0F,
            "Assimilation cycle interval seconds (1..3600).");
    }

    private static void loadSelfCalibrationConfig(Configuration configuration) {
        selfCalibrationEnabled = configuration.getBoolean(
            "Enable Self Calibration",
            CATEGORY_WEATHER_CALIBRATION,
            selfCalibrationEnabled,
            "Enables model-output return-period/self-climatology and probabilistic verification scores (default true; set false to opt out to legacy behavior). Restart required.");
        selfCalibrationMinSamples = configuration.getInt(
            "Min Samples",
            CATEGORY_WEATHER_CALIBRATION,
            selfCalibrationMinSamples,
            2,
            1000,
            "Minimum self-climatology samples before empirical return levels (2..1000).");
        selfCalibrationMaxSamples = configuration.getInt(
            "Max Samples",
            CATEGORY_WEATHER_CALIBRATION,
            selfCalibrationMaxSamples,
            8,
            5000,
            "Maximum retained self-climatology samples (8..5000).");
        selfCalibrationMinReturnPeriodYears = configuration.getFloat(
            "Min Return Period Years",
            CATEGORY_WEATHER_CALIBRATION,
            (float) selfCalibrationMinReturnPeriodYears,
            1.0F,
            100.0F,
            "Minimum return period years shown (1..100).");
        selfCalibrationMaxReturnPeriodYears = configuration.getFloat(
            "Max Return Period Years",
            CATEGORY_WEATHER_CALIBRATION,
            (float) selfCalibrationMaxReturnPeriodYears,
            1.0F,
            10000.0F,
            "Maximum return period years shown (1..10000).");
        selfCalibrationRecordIntervalSeconds = configuration.getFloat(
            "Record Interval Seconds",
            CATEGORY_WEATHER_CALIBRATION,
            (float) selfCalibrationRecordIntervalSeconds,
            1.0F,
            3600.0F,
            "Probabilistic verification record interval seconds (1..3600).");
        selfCalibrationReliabilityBins = configuration.getInt(
            "Reliability Bins",
            CATEGORY_WEATHER_CALIBRATION,
            selfCalibrationReliabilityBins,
            2,
            10,
            "Reliability scorecard bin count (2..10).");
    }

    private static void loadPredictiveWarningConfig(Configuration configuration) {
        predictiveWarningsEnabled = configuration.getBoolean(
            "Enable Predictive Warnings",
            CATEGORY_WEATHER_PREDICTIVE,
            predictiveWarningsEnabled,
            "Enables forecast-derived probabilistic predictive warnings separate from observed-hazard warnings (default true; set false to opt out to legacy behavior). Restart required.");
        predictiveWarningMinProbability01 = configuration.getFloat(
            "Min Probability 01",
            CATEGORY_WEATHER_PREDICTIVE,
            (float) predictiveWarningMinProbability01,
            0.0F,
            1.0F,
            "Minimum ensemble probability to issue/update predictive warning (0..1).");
        predictiveWarningMinConfidence01 = configuration.getFloat(
            "Min Confidence 01",
            CATEGORY_WEATHER_PREDICTIVE,
            (float) predictiveWarningMinConfidence01,
            0.0F,
            1.0F,
            "Minimum confidence to issue/update predictive warning (0..1).");
        predictiveWarningIssueCooldownSeconds = configuration.getFloat(
            "Issue Cooldown Seconds",
            CATEGORY_WEATHER_PREDICTIVE,
            (float) predictiveWarningIssueCooldownSeconds,
            0.0F,
            3600.0F,
            "Issue cooldown seconds (0..3600).");
        predictiveWarningUpdateCooldownSeconds = configuration.getFloat(
            "Update Cooldown Seconds",
            CATEGORY_WEATHER_PREDICTIVE,
            (float) predictiveWarningUpdateCooldownSeconds,
            0.0F,
            3600.0F,
            "Update cooldown seconds (0..3600).");
        predictiveWarningDurationSeconds = configuration.getFloat(
            "Warning Duration Seconds",
            CATEGORY_WEATHER_PREDICTIVE,
            (float) predictiveWarningDurationSeconds,
            10.0F,
            3600.0F,
            "Predictive warning validity/duration seconds (10..3600).");
        predictiveWarningMaxLeadSeconds = configuration.getFloat(
            "Max Lead Seconds",
            CATEGORY_WEATHER_PREDICTIVE,
            (float) predictiveWarningMaxLeadSeconds,
            30.0F,
            7200.0F,
            "Maximum predictive warning lead/expiry horizon seconds (30..7200).");
        predictiveWarningMaxWarnings = configuration.getInt(
            "Max Warnings",
            CATEGORY_WEATHER_PREDICTIVE,
            predictiveWarningMaxWarnings,
            1,
            128,
            "Hard cap on retained predictive warnings (1..128).");
    }

    private static void loadGridSyncConfig(Configuration configuration) {
        gridSyncEnabled = configuration.getBoolean(
            "Enable Grid Sync",
            CATEGORY_WEATHER_GRIDSYNC,
            gridSyncEnabled,
            "Enables bounded versioned full grid-cell client sync (default true; set false to opt out to legacy summary-only sync). Restart required.");
        gridSyncIntervalTicks = configuration.getInt(
            "Interval Ticks",
            CATEGORY_WEATHER_GRIDSYNC,
            gridSyncIntervalTicks,
            10,
            1200,
            "Grid sync interval ticks (10..1200).");
        gridSyncRangeBlocks = configuration.getFloat(
            "Range Blocks",
            CATEGORY_WEATHER_GRIDSYNC,
            (float) gridSyncRangeBlocks,
            64.0F,
            8192.0F,
            "Grid sync ROI range from observer blocks (64..8192).");
        gridSyncMaxColumns = configuration.getInt(
            "Max Columns",
            CATEGORY_WEATHER_GRIDSYNC,
            gridSyncMaxColumns,
            1,
            1024,
            "Hard cap on synced grid columns per payload (1..1024).");
        gridSyncMaxPayloadBytes = configuration.getInt(
            "Max Payload Bytes",
            CATEGORY_WEATHER_GRIDSYNC,
            gridSyncMaxPayloadBytes,
            1024,
            65536,
            "Bounded grid sync payload byte budget (1024..65536).");
        gridSyncSparseEnabled = configuration.getBoolean(
            "Sparse Enabled",
            CATEGORY_WEATHER_GRIDSYNC,
            gridSyncSparseEnabled,
            "Allow sparse initial/full grid payload encoding.");
        gridSyncDeltaEnabled = configuration.getBoolean(
            "Delta Enabled",
            CATEGORY_WEATHER_GRIDSYNC,
            gridSyncDeltaEnabled,
            "Allow delta grid updates relative to the previous per-player payload.");
    }

    private static void loadClimateDomainsConfig(Configuration configuration) {
        climateDomainsEnabled = configuration.getBoolean(
            "Enable Climate Domains",
            CATEGORY_WEATHER_DOMAINS,
            climateDomainsEnabled,
            "Enables chunk-aware multi-dimension climate domains with bounded blending/budget (default true; set false to opt out to legacy local fixed-grid behavior). Restart required.");
        climateDomainMaxDomains = configuration.getInt(
            "Max Domains",
            CATEGORY_WEATHER_DOMAINS,
            climateDomainMaxDomains,
            1,
            64,
            "Hard cap on lazily loaded climate domains (1..64).");
        climateDomainMaxActiveRegions = configuration.getInt(
            "Max Active Regions",
            CATEGORY_WEATHER_DOMAINS,
            climateDomainMaxActiveRegions,
            1,
            128,
            "Hard cap on active regions per domain (1..128).");
        climateDomainBlendDistanceMeters = configuration.getFloat(
            "Blend Distance Meters",
            CATEGORY_WEATHER_DOMAINS,
            (float) climateDomainBlendDistanceMeters,
            0.0F,
            4096.0F,
            "Bounded blending distance outside region radii meters (0..4096).");
        climateDomainMaxChunkSamplesPerStep = configuration.getInt(
            "Max Chunk Samples Per Step",
            CATEGORY_WEATHER_DOMAINS,
            climateDomainMaxChunkSamplesPerStep,
            1,
            1024,
            "Bounded chunk-aware sampling budget per step (1..1024).");
    }

    private static void loadHazardConfig(Configuration configuration) {
        hazardsEnabled = configuration.getBoolean(
            "Enable Hazard Observations",
            CATEGORY_WEATHER_HAZARDS,
            hazardsEnabled,
            "Enables M6.2f observed/current hazard footprints and swaths (default true; set false to opt out to legacy behavior/report outputs). Restart required.");
        hazardMaxHazards = configuration.getInt(
            "Max Hazards",
            CATEGORY_WEATHER_HAZARDS,
            hazardMaxHazards,
            8,
            256,
            "Maximum retained observed hazard rows (8..256).");
        hazardTornadoDurationSeconds = configuration.getFloat(
            "Tornado Duration Seconds",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardTornadoDurationSeconds,
            10.0F,
            3600.0F,
            "Observed tornado hazard swath retention seconds (10..3600).");
        hazardDownburstDurationSeconds = configuration.getFloat(
            "Downburst Duration Seconds",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardDownburstDurationSeconds,
            10.0F,
            3600.0F,
            "Observed downburst wind swath retention seconds (10..3600).");
        hazardHailDurationSeconds = configuration.getFloat(
            "Hail Duration Seconds",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardHailDurationSeconds,
            10.0F,
            3600.0F,
            "Observed hail swath retention seconds (10..3600).");
        hazardFloodDurationSeconds = configuration.getFloat(
            "Flood Duration Seconds",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardFloodDurationSeconds,
            10.0F,
            3600.0F,
            "Observed heavy-rain/flood area retention seconds (10..3600).");
        hazardLightningDurationSeconds = configuration.getFloat(
            "Lightning Duration Seconds",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardLightningDurationSeconds,
            10.0F,
            3600.0F,
            "Observed lightning-risk area retention seconds (10..3600).");
        hazardDownburstMinDowndraft01 = configuration.getFloat(
            "Downburst Min Downdraft",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardDownburstMinDowndraft01,
            0.0F,
            1.0F,
            "Minimum storm downdraft proxy for downburst hazard observation (0..1).");
        hazardDownburstMinWindMps = configuration.getFloat(
            "Downburst Min Wind Mps",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardDownburstMinWindMps,
            0.0F,
            100.0F,
            "Minimum downburst wind proxy in m/s (0..100).");
        hazardDownburstLengthFactor = configuration.getFloat(
            "Downburst Length Factor",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardDownburstLengthFactor,
            0.5F,
            8.0F,
            "Downburst swath length as a multiple of storm radius (0.5..8).");
        hazardDownburstWidthFactor = configuration.getFloat(
            "Downburst Width Factor",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardDownburstWidthFactor,
            0.2F,
            4.0F,
            "Downburst swath half-width as a multiple of storm radius (0.2..4).");
        hazardHailMinIntensity01 = configuration.getFloat(
            "Hail Min Intensity",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardHailMinIntensity01,
            0.0F,
            1.0F,
            "Minimum storm hail proxy for hail swath observation (0..1).");
        hazardHailLengthFactor = configuration.getFloat(
            "Hail Length Factor",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardHailLengthFactor,
            0.5F,
            8.0F,
            "Hail swath length as a multiple of storm radius (0.5..8).");
        hazardHailWidthFactor = configuration.getFloat(
            "Hail Width Factor",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardHailWidthFactor,
            0.2F,
            4.0F,
            "Hail swath half-width as a multiple of storm radius (0.2..4).");
        hazardFloodMinRainRate01 = configuration.getFloat(
            "Flood Min Rain Rate",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardFloodMinRainRate01,
            0.0F,
            1.0F,
            "Minimum rain-rate proxy for heavy-rain/flash-flood observation (0..1).");
        hazardFloodRadiusFactor = configuration.getFloat(
            "Flood Radius Factor",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardFloodRadiusFactor,
            0.2F,
            4.0F,
            "Flood area radius as a multiple of storm radius (0.2..4).");
        hazardLightningRadiusMeters = configuration.getFloat(
            "Lightning Radius Meters",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardLightningRadiusMeters,
            50.0F,
            2000.0F,
            "Lightning-risk radius around observed strikes in meters (50..2000).");
        hazardTornadoRadiusScale = configuration.getFloat(
            "Tornado Radius Scale",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardTornadoRadiusScale,
            0.1F,
            4.0F,
            "Tornado hazard footprint radius scale (0.1..4).");
        hazardTornadoMinPeakWindMps = configuration.getFloat(
            "Tornado Min Peak Wind Mps",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardTornadoMinPeakWindMps,
            0.0F,
            100.0F,
            "Minimum observed tornado peak wind proxy for hazard recording in m/s (0..100).");
        hazardMaxRadiusMeters = configuration.getFloat(
            "Max Hazard Radius Meters",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardMaxRadiusMeters,
            100.0F,
            20000.0F,
            "Hard cap on hazard radius in meters (100..20000).");
        hazardMaxLengthMeters = configuration.getFloat(
            "Max Hazard Length Meters",
            CATEGORY_WEATHER_HAZARDS,
            (float) hazardMaxLengthMeters,
            100.0F,
            50000.0F,
            "Hard cap on hazard swath length in meters (100..50000).");
    }

    private static void loadWarningConfig(Configuration configuration) {
        warningsEnabled = configuration.getBoolean(
            "Enable Warning Alerts",
            CATEGORY_WEATHER_WARNINGS,
            warningsEnabled,
            "Enables M6.2f observed-hazard warning/alert lifecycle (default true; set false to opt out to legacy behavior/report outputs). Restart required.");
        warningMaxWarnings = configuration.getInt(
            "Max Warnings",
            CATEGORY_WEATHER_WARNINGS,
            warningMaxWarnings,
            8,
            256,
            "Maximum retained warning rows (8..256).");
        warningIssueCooldownSeconds = configuration.getFloat(
            "Issue Cooldown Seconds",
            CATEGORY_WEATHER_WARNINGS,
            (float) warningIssueCooldownSeconds,
            0.0F,
            3600.0F,
            "Minimum seconds between new warnings for one source/type (0..3600).");
        warningUpdateCooldownSeconds = configuration.getFloat(
            "Update Cooldown Seconds",
            CATEGORY_WEATHER_WARNINGS,
            (float) warningUpdateCooldownSeconds,
            0.0F,
            3600.0F,
            "Minimum seconds between warning updates for one source/type (0..3600).");
        warningDurationSeconds = configuration.getFloat(
            "Warning Duration Seconds",
            CATEGORY_WEATHER_WARNINGS,
            (float) warningDurationSeconds,
            10.0F,
            3600.0F,
            "Warning/alert validity duration seconds (10..3600).");
        warningMinIntensity01 = configuration.getFloat(
            "Warning Min Intensity",
            CATEGORY_WEATHER_WARNINGS,
            (float) warningMinIntensity01,
            0.0F,
            1.0F,
            "Minimum observed hazard intensity for warning issuance (0..1).");
        warningMinConfidence01 = configuration.getFloat(
            "Warning Min Confidence",
            CATEGORY_WEATHER_WARNINGS,
            (float) warningMinConfidence01,
            0.0F,
            1.0F,
            "Minimum warning confidence for issuance/update (0..1).");
        warningPolygonPaddingMeters = configuration.getFloat(
            "Polygon Padding Meters",
            CATEGORY_WEATHER_WARNINGS,
            (float) warningPolygonPaddingMeters,
            0.0F,
            500.0F,
            "Padding added around observed hazard geometry for warning polygon/radius (0..500).");
        warningBaseConfidence = configuration.getFloat(
            "Base Confidence",
            CATEGORY_WEATHER_WARNINGS,
            (float) warningBaseConfidence,
            0.0F,
            1.0F,
            "Base warning confidence offset (0..1).");
        warningIntensityConfidenceWeight = configuration.getFloat(
            "Intensity Confidence Weight",
            CATEGORY_WEATHER_WARNINGS,
            (float) warningIntensityConfidenceWeight,
            0.0F,
            1.0F,
            "Hazard intensity weight in warning confidence (0..1).");
        warningSeverityConfidenceWeight = configuration.getFloat(
            "Severity Confidence Weight",
            CATEGORY_WEATHER_WARNINGS,
            (float) warningSeverityConfidenceWeight,
            0.0F,
            1.0F,
            "Hazard severity weight in warning confidence (0..1).");
    }

    private static void loadVerificationConfig(Configuration configuration) {
        verificationEnabled = configuration.getBoolean(
            "Enable Verification",
            CATEGORY_WEATHER_VERIFICATION,
            verificationEnabled,
            "Enables M6.2f forecast uncertainty windows and forecast/warning verification (default true; set false to opt out to legacy outputs). Restart required.");
        verificationForecastRecordIntervalSeconds = configuration.getFloat(
            "Forecast Record Interval Seconds",
            CATEGORY_WEATHER_VERIFICATION,
            (float) verificationForecastRecordIntervalSeconds,
            1.0F,
            3600.0F,
            "Seconds between recorded storm forecasts for verification (1..3600).");
        verificationMaxForecastRecords = configuration.getInt(
            "Max Forecast Records",
            CATEGORY_WEATHER_VERIFICATION,
            verificationMaxForecastRecords,
            16,
            2048,
            "Maximum retained forecast verification records (16..2048).");
        verificationMaxWarningRecords = configuration.getInt(
            "Max Warning Records",
            CATEGORY_WEATHER_VERIFICATION,
            verificationMaxWarningRecords,
            16,
            1024,
            "Maximum retained warning verification records (16..1024).");
        verificationArrivalToleranceSeconds = configuration.getFloat(
            "Arrival Tolerance Seconds",
            CATEGORY_WEATHER_VERIFICATION,
            (float) verificationArrivalToleranceSeconds,
            0.0F,
            3600.0F,
            "Tolerance for arrival/expiry resolution seconds (0..3600).");
        verificationEtaToleranceSeconds = configuration.getFloat(
            "Eta Tolerance Seconds",
            CATEGORY_WEATHER_VERIFICATION,
            (float) verificationEtaToleranceSeconds,
            0.0F,
            7200.0F,
            "ETA verification tolerance seconds (0..7200).");
        verificationRangeToleranceMeters = configuration.getFloat(
            "Range Tolerance Meters",
            CATEGORY_WEATHER_VERIFICATION,
            (float) verificationRangeToleranceMeters,
            0.0F,
            8192.0F,
            "Range verification tolerance meters (0..8192).");
        verificationUncertaintyHeadingSpreadDegrees = configuration.getFloat(
            "Uncertainty Heading Spread Degrees",
            CATEGORY_WEATHER_VERIFICATION,
            (float) verificationUncertaintyHeadingSpreadDegrees,
            0.0F,
            60.0F,
            "Heading spread for storm-only uncertainty cone/window (0..60).");
        verificationUncertaintySpeedFraction = configuration.getFloat(
            "Uncertainty Speed Fraction",
            CATEGORY_WEATHER_VERIFICATION,
            (float) verificationUncertaintySpeedFraction,
            0.0F,
            0.8F,
            "Velocity perturbation fraction for uncertainty windows (0..0.8).");
        verificationUncertaintyLateralMeters = configuration.getFloat(
            "Uncertainty Lateral Meters",
            CATEGORY_WEATHER_VERIFICATION,
            (float) verificationUncertaintyLateralMeters,
            0.0F,
            4096.0F,
            "Lateral position perturbation meters for uncertainty windows (0..4096).");
        verificationUncertaintyRadiusFraction = configuration.getFloat(
            "Uncertainty Radius Fraction",
            CATEGORY_WEATHER_VERIFICATION,
            (float) verificationUncertaintyRadiusFraction,
            0.0F,
            0.8F,
            "Radius perturbation fraction for uncertainty windows (0..0.8).");
        verificationMaxUncertaintyMeters = configuration.getFloat(
            "Max Uncertainty Meters",
            CATEGORY_WEATHER_VERIFICATION,
            (float) verificationMaxUncertaintyMeters,
            100.0F,
            20000.0F,
            "Hard cap on uncertainty lateral spread meters (100..20000).");
    }

    private static void loadSingleCellProfile(Configuration configuration) {
        singleMinLifetimeSeconds = configuration.getFloat(
            "Min Lifetime Seconds",
            CATEGORY_WEATHER_PROFILE,
            (float) singleMinLifetimeSeconds,
            60.0F,
            86400.0F,
            "Lower bound of an ordinary single-cell lifetime in simulated seconds. 1200 is 20 minutes.");

        singleMaxLifetimeSeconds = configuration.getFloat(
            "Max Lifetime Seconds",
            CATEGORY_WEATHER_PROFILE,
            (float) singleMaxLifetimeSeconds,
            60.0F,
            86400.0F,
            "Upper bound of an ordinary single-cell lifetime in simulated seconds. 1800 is 30 minutes.");

        singleFormingEndFraction = configuration.getFloat(
            "Forming End Fraction",
            CATEGORY_WEATHER_PROFILE,
            (float) singleFormingEndFraction,
            0.01F,
            0.98F,
            "Fraction of lifetime where the forming stage ends. The storm ramps up before this point.");

        singleMatureEndFraction = configuration.getFloat(
            "Mature End Fraction",
            CATEGORY_WEATHER_PROFILE,
            (float) singleMatureEndFraction,
            0.02F,
            0.99F,
            "Fraction of lifetime where the mature stage ends. The dissipating stage follows.");

        singleMinRadiusMeters = configuration.getFloat(
            "Min Radius Meters",
            CATEGORY_WEATHER_PROFILE,
            (float) singleMinRadiusMeters,
            16.0F,
            8192.0F,
            "Lower bound of the random ordinary-cell radius in blocks/meters.");

        singleMaxRadiusMeters = configuration.getFloat(
            "Max Radius Meters",
            CATEGORY_WEATHER_PROFILE,
            (float) singleMaxRadiusMeters,
            16.0F,
            8192.0F,
            "Upper bound of the random ordinary-cell radius in blocks/meters.");

        singleMinPeakIntensity = configuration.getFloat(
            "Min Peak Intensity",
            CATEGORY_WEATHER_PROFILE,
            (float) singleMinPeakIntensity,
            0.0F,
            1.0F,
            "Lower bound of the random ordinary-cell peak intensity (0..1).");

        singleMaxPeakIntensity = configuration.getFloat(
            "Max Peak Intensity",
            CATEGORY_WEATHER_PROFILE,
            (float) singleMaxPeakIntensity,
            0.0F,
            1.0F,
            "Upper bound of the random ordinary-cell peak intensity (0..1).");
    }

    /** Builds the current simulation config from the live Forge config values. */
    public static ClimateConfig climateConfig() {
        try {
            return new ClimateConfig(
                climateMinTemperatureCelsius,
                climateMaxTemperatureCelsius,
                climateReferenceElevationMeters,
                climateLapseRateCelsiusPerMeter,
                climateDiurnalAmplitudeCelsius,
                climateSeasonAmplitudeCelsius,
                climateDaysPerSeason,
                TemperatureUnit.valueOf(climateTemperatureUnit),
                climateSeaLevelPressureHpa,
                climateSeasonHumidityAmplitude,
                climateSouthernHemisphere);
        } catch (IllegalArgumentException e) {
            FuzziWeatherPlus.LOG.warn("Invalid climate config; using defaults", e);
            return ClimateConfig.defaults();
        }
    }

    /** Builds the bounded synoptic jet config; invalid live values fall back to legacy-compatible defaults. */
    public static JetStreamConfig jetStreamConfig() {
        try {
            return JetStreamConfig.builder()
                .axisOffsetMeters(jetAxisOffsetMeters)
                .directionDegrees(jetDirectionDegrees)
                .peakSpeedMps(jetPeakSpeedMps)
                .widthMeters(jetWidthMeters)
                .wavelengthMeters(jetWavelengthMeters)
                .waveAmplitude(jetWaveAmplitude)
                .phaseSpeedMps(jetPhaseSpeedMps)
                .meanderAmplitudeMeters(jetMeanderAmplitudeMeters)
                .meanderWavelengthMeters(jetMeanderWavelengthMeters)
                .phaseOffsetRadians(jetPhaseOffsetRadians)
                .lowPressureCoupling(jetLowPressureCoupling)
                .lowPressureScaleHpa(jetLowPressureScaleHpa)
                .seasonalAmplitude(jetSeasonalAmplitude)
                .intensityScale(jetIntensityScale)
                .southernHemisphere(jetSouthernHemisphere)
                .verticalCoupling(jetVerticalCoupling)
                .coreHeightMeters(jetCoreHeightMeters)
                .halfWidthMeters(jetHalfWidthMeters)
                .frontLiftCoupling(jetFrontLiftCoupling)
                .maxSpeedMps(jetMaxSpeedMps)
                .crossFlowFraction(jetCrossFlowFraction)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid jet config; using defaults", e);
            return JetStreamConfig.defaults();
        }
    }

    /** Builds the bounded atmosphere grid config; builder clamps invalid values and defaults to disabled. */
    public static AtmosphereGridConfig gridConfig() {
        try {
            return AtmosphereGridConfig.builder()
                .enabled(gridEnabled)
                .widthCells(gridWidthCells)
                .heightCells(gridHeightCells)
                .cellSizeMeters(gridCellSizeMeters)
                .updateIntervalSeconds(gridUpdateIntervalSeconds)
                .maxAdvectionSubsteps(gridMaxAdvectionSubsteps)
                .maxWindMps(gridMaxWindMps)
                .maxVerticalMps(gridMaxVerticalMps)
                .maxPressurePerturbHpa(gridMaxPressurePerturbHpa)
                .recoverySeconds(gridRecoverySeconds)
                .cloudDecaySeconds(gridCloudDecaySeconds)
                .moistureRelaxSeconds(gridMoistureRelaxSeconds)
                .diffusionM2PerSec(gridDiffusionM2PerSec)
                .frontogenesisGain(gridFrontogenesisGain)
                .frontogenesisMaxCPerUpdate(gridFrontogenesisMaxCPerUpdate)
                .frontLiftGain(gridFrontLiftGain)
                .jetLiftGain(gridJetLiftGain)
                .jetVerticalMps(gridJetVerticalMps)
                .thermalWindCoupling(gridThermalWindCoupling)
                .pressureSteering(gridPressureSteering)
                .pressureSteerMaxMps(gridPressureSteerMaxMps)
                .stormCoolingCPerSec(gridStormCoolingCPerSec)
                .stormDowndraftMps(gridStormDowndraftMps)
                .stormEvapFraction(gridStormEvapFraction)
                .stormColdPoolRelaxSeconds(gridStormColdPoolRelaxSeconds)
                .stormFeedbackRadiusFactor(gridStormFeedbackRadiusFactor)
                .stormFeedbackMax(gridStormFeedbackMax)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid grid config; using defaults", e);
            return AtmosphereGridConfig.defaults();
        }
    }

    /** Builds the boundary-layer/CIN config; builder clamps invalid values to safe finite ranges. */
    public static BoundaryLayerConfig boundaryConfig() {
        try {
            return BoundaryLayerConfig.builder()
                .pblMinMeters(boundaryPblMinMeters)
                .pblMaxMeters(boundaryPblMaxMeters)
                .heatingCPerHour(boundaryHeatingCPerHour)
                .coolingCPerHour(boundaryCoolingCPerHour)
                .moistureFluxPerHour(boundaryMoistureFluxPerHour)
                .frictionPerHour(boundaryFrictionPerHour)
                .mixingPerHour(boundaryMixingPerHour)
                .cinScaleJPerKg(boundaryCinScaleJPerKg)
                .pblSuppressionWeight(boundaryPblSuppressionWeight)
                .minInitiationFactor(boundaryMinInitiationFactor)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid boundary-layer config; using defaults", e);
            return BoundaryLayerConfig.defaults();
        }
    }

    /** Builds the bounded surface radiation/energy/snow config; defaults are disabled/legacy-compatible. */
    public static SurfaceConfig surfaceConfig() {
        try {
            return SurfaceConfig.builder()
                .enabled(surfaceEnabled)
                .latitudeDegrees(surfaceLatitudeDegrees)
                .axialTiltDegrees(surfaceAxialTiltDegrees)
                .solarConstantWm2(surfaceSolarConstantWm2)
                .clearSkyTransmissivity(surfaceClearSkyTransmissivity)
                .cloudShadingFraction(surfaceCloudShadingFraction)
                .cloudLongwaveReduction(surfaceCloudLongwaveReduction)
                .longwaveCoolingWm2(surfaceLongwaveCoolingWm2)
                .thermalResponseCPerHourPerWm2(surfaceThermalResponseCPerHourPerWm2)
                .landHeatCapacityFactor(surfaceLandHeatCapacityFactor)
                .waterHeatCapacityFactor(surfaceWaterHeatCapacityFactor)
                .iceHeatCapacityFactor(surfaceIceHeatCapacityFactor)
                .sensibleFraction(surfaceSensibleFraction)
                .latentFraction(surfaceLatentFraction)
                .snowAlbedoMax(surfaceSnowAlbedoMax)
                .snowFullDepthMeters(surfaceSnowFullDepthMeters)
                .snowGainMetersPerSecond(surfaceSnowGainMetersPerSecond)
                .snowMeltMetersPerSecond(surfaceSnowMeltMetersPerSecond)
                .snowMeltTempScaleC(surfaceSnowMeltTempScaleC)
                .moistureGainPerSecond(surfaceMoistureGainPerSecond)
                .evapotranspirationRatePerHour(surfaceEvapotranspirationRatePerHour)
                .runoffRatePerHour(surfaceRunoffRatePerHour)
                .rootZoneExchangePerHour(surfaceRootZoneExchangePerHour)
                .windBreezeGainMpsPerK(surfaceWindBreezeGainMpsPerK)
                .fieldCapacity01(surfaceFieldCapacity01)
                .freezeMoisturePerHour(surfaceFreezeMoisturePerHour)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid surface config; using defaults", e);
            return SurfaceConfig.defaults();
        }
    }

    /** Builds the bounded terrain/orography config; defaults are disabled/legacy-compatible. */
    public static TerrainConfig terrainConfig() {
        try {
            return TerrainConfig.builder()
                .enabled(terrainEnabled)
                .orographicLiftGain(terrainOrographicLiftGain)
                .orographicCloudGain(terrainOrographicCloudGain)
                .rainShadowDryingGain(terrainRainShadowDryingGain)
                .blockingStrength(terrainBlockingStrength)
                .terrainSteeringWeight(terrainSteeringWeight)
                .elevationLapseKPerMeter(terrainElevationLapseKPerMeter)
                .maxElevationMeters(terrainMaxElevationMeters)
                .orographicWindScaleMps(terrainOrographicWindScaleMps)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid terrain config; using defaults", e);
            return TerrainConfig.defaults();
        }
    }

    /** Builds the bounded cloud/moisture microphysics config; defaults are disabled/legacy-compatible. */
    public static MicrophysicsConfig microphysicsConfig() {
        try {
            return MicrophysicsConfig.builder()
                .enabled(microphysicsEnabled)
                .autoconversionPerSecond(microphysicsAutoconversionPerSecond)
                .autoconversionThreshold(microphysicsAutoconversionThreshold)
                .accretionPerSecond(microphysicsAccretionPerSecond)
                .meltingPerSecond(microphysicsMeltingPerSecond)
                .freezingPerSecond(microphysicsFreezingPerSecond)
                .rimingPerSecond(microphysicsRimingPerSecond)
                .graupelFraction(microphysicsGraupelFraction)
                .coldPhaseRangeC(microphysicsColdPhaseRangeC)
                .fallSpeedRainMps(microphysicsFallSpeedRainMps)
                .fallSpeedSnowMps(microphysicsFallSpeedSnowMps)
                .fallSpeedGraupelMps(microphysicsFallSpeedGraupelMps)
                .evaporationPerSecond(microphysicsEvaporationPerSecond)
                .evaporationRhThreshold(microphysicsEvaporationRhThreshold)
                .evaporationCoolingCPerFraction(microphysicsEvaporationCoolingCPerFraction)
                .evaporationMoisteningGain(microphysicsEvaporationMoisteningGain)
                .meltingTempScaleC(microphysicsMeltingTempScaleC)
                .freezingLevelC(microphysicsFreezingLevelC)
                .snowLevelOffsetMeters(microphysicsSnowLevelOffsetMeters)
                .reflectivityRainCoeff(microphysicsReflectivityRainCoeff)
                .reflectivitySnowCoeff(microphysicsReflectivitySnowCoeff)
                .reflectivityGraupelCoeff(microphysicsReflectivityGraupelCoeff)
                .maxReflectivityDbz(microphysicsMaxReflectivityDbz)
                .maxHydrometeor01(microphysicsMaxHydrometeor01)
                .stormSeedFractionPerSecond(microphysicsStormSeedFractionPerSecond)
                .precipitationEfficiencyCloudScale(microphysicsPrecipitationEfficiencyCloudScale)
                .fidelityEnabled(microphysicsFidelityEnabled && microphysicsEnabled)
                .maxHailDiameterMm(microphysicsMaxHailDiameterMm)
                .hailSizeGain(microphysicsHailSizeGain)
                .massNumberCoupling(microphysicsMassNumberCoupling)
                .precipitationEfficiencyUpdraftGain(microphysicsPrecipitationEfficiencyUpdraftGain)
                .precipitationEfficiencyDowndraftPenalty(microphysicsPrecipitationEfficiencyDowndraftPenalty)
                .precipitationEfficiencyHumidityWeight(microphysicsPrecipitationEfficiencyHumidityWeight)
                .anvilDetrainmentGain(microphysicsAnvilDetrainmentGain)
                .outflowDetrainmentGain(microphysicsOutflowDetrainmentGain)
                .graupelHailSeedingGain(microphysicsGraupelHailSeedingGain)
                .coldPoolDowndraftFeedbackGain(microphysicsColdPoolDowndraftFeedbackGain)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid microphysics config; using defaults", e);
            return MicrophysicsConfig.defaults();
        }
    }

    /** Builds the opt-in coupled synoptic/baroclinic dynamics config; disabled by default. */
    public static SynopticDynamicsConfig synopticDynamicsConfig() {
        try {
            return SynopticDynamicsConfig.builder()
                .enabled(synopticDynamicsEnabled)
                .pressureTendencyHpaPerSecond(synopticPressureTendencyHpaPerSecond)
                .maxPressureChangeHpaPerStep(synopticMaxPressureChangeHpaPerStep)
                .maxPeakDeltaMagnitudeHpa(synopticMaxPeakDeltaMagnitudeHpa)
                .thermalWindCoupling(synopticThermalWindCoupling)
                .maxThermalWindMps(synopticMaxThermalWindMps)
                .frontogenesisGainPerSecond(synopticFrontogenesisGainPerSecond)
                .cycloneGrowthGainPerSecond(synopticCycloneGrowthGainPerSecond)
                .cycloneDecayGainPerSecond(synopticCycloneDecayGainPerSecond)
                .occlusionGainPerSecond(synopticOcclusionGainPerSecond)
                .occlusionThreshold01(synopticOcclusionThreshold01)
                .occludedDecayGainPerSecond(synopticOccludedDecayGainPerSecond)
                .dissipationRatePerSecond(synopticDissipationRatePerSecond)
                .airMassExchangeGainPerSecond(synopticAirMassExchangeGainPerSecond)
                .maxAirMassTemperatureOffsetC(synopticMaxAirMassTemperatureOffsetC)
                .maxAirMassHumidityOffset01(synopticMaxAirMassHumidityOffset01)
                .maxAirMassPressureOffsetHpa(synopticMaxAirMassPressureOffsetHpa)
                .jetCouplingGain(synopticJetCouplingGain)
                .initialLowStrength01(synopticInitialLowStrength01)
                .initialHighStrength01(synopticInitialHighStrength01)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid synoptic dynamics config; using defaults", e);
            return SynopticDynamicsConfig.defaults();
        }
    }

    /** Builds the opt-in conservative grid transport/budget config; disabled by default. */
    public static ConservationConfig conservationConfig() {
        try {
            return ConservationConfig.builder()
                .enabled(conservationEnabled)
                .minNormalizedDensity(conservationMinNormalizedDensity)
                .maxNormalizedDensity(conservationMaxNormalizedDensity)
                .closureTolerance(conservationClosureTolerance)
                .dissipationTolerance(conservationDissipationTolerance)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid conservation config; using defaults", e);
            return ConservationConfig.defaults();
        }
    }

    /** Builds the opt-in resolved-convection initiation config; disabled by default. */
    public static ResolvedConvectionConfig resolvedConvectionConfig() {
        try {
            return ResolvedConvectionConfig.builder()
                .enabled(resolvedConvectionEnabled)
                .minCapeJPerKg(resolvedConvectionMinCapeJPerKg)
                .maxCinJPerKg(resolvedConvectionMaxCinJPerKg)
                .minConvergence01(resolvedConvectionMinConvergence01)
                .minMoistureFluxConvergence01(resolvedConvectionMinMoistureFluxConvergence01)
                .minMoisture01(resolvedConvectionMinMoisture01)
                .minLift01(resolvedConvectionMinLift01)
                .minScore01(resolvedConvectionMinScore01)
                .evaluationIntervalSeconds(resolvedConvectionEvaluationIntervalSeconds)
                .maxCandidatesPerEvaluation(resolvedConvectionMaxCandidatesPerEvaluation)
                .maxTriggersPerStep(resolvedConvectionMaxTriggersPerStep)
                .cooldownSeconds(resolvedConvectionCooldownSeconds)
                .consumeMoisture01(resolvedConvectionConsumeMoisture01)
                .consumeEnergyC(resolvedConvectionConsumeEnergyC)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid resolved convection config; using defaults", e);
            return ResolvedConvectionConfig.defaults();
        }
    }

    /** Builds opt-in M6.3c storm morphology/subtype and cyclic-tornado fidelity config; disabled by default. */
    public static StormFidelityConfig stormFidelityConfig() {
        try {
            return StormFidelityConfig.builder()
                .enabled(stormFidelityEnabled)
                .lpMoistureMax01(stormFidelityLpMoistureMax01)
                .hpMoistureMin01(stormFidelityHpMoistureMin01)
                .anvilGain(stormFidelityAnvilGain)
                .outflowGain(stormFidelityOutflowGain)
                .coldPoolUpdraftCouplingGain(stormFidelityColdPoolUpdraftCouplingGain)
                .mcsBowOrganizationGain(stormFidelityMcsBowOrganizationGain)
                .hailSizeGain(stormFidelityHailSizeGain)
                .maxHailDiameterMm(stormFidelityMaxHailDiameterMm)
                .lpPrecipitationEfficiencyFactor(stormFidelityLpPrecipitationEfficiencyFactor)
                .hpPrecipitationEfficiencyFactor(stormFidelityHpPrecipitationEfficiencyFactor)
                .classicPrecipitationEfficiencyFactor(stormFidelityClassicPrecipitationEfficiencyFactor)
                .cyclicTornadogenesisEnabled(stormFidelityCyclicTornadogenesisEnabled)
                .maxCyclesPerSupercell(stormFidelityMaxCyclesPerSupercell)
                .cyclicCooldownScale(stormFidelityCyclicCooldownScale)
                .lpTornadoForcingScale(stormFidelityLpTornadoForcingScale)
                .hpTornadoForcingScale(stormFidelityHpTornadoForcingScale)
                .tornadoFunnelSegments(stormFidelityTornadoFunnelSegments)
                .vortexTiltGain(stormFidelityVortexTiltGain)
                .debrisCloudGain(stormFidelityDebrisCloudGain)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid storm fidelity config; using defaults", e);
            return StormFidelityConfig.defaults();
        }
    }

    /** Builds opt-in M6.3c deterministic bounded storm-track climatology config; disabled by default. */
    public static StormClimatologyConfig stormClimatologyConfig() {
        try {
            return StormClimatologyConfig.builder()
                .enabled(stormClimatologyEnabled)
                .seasonPeriodDays(stormClimatologySeasonPeriodDays)
                .regimePeriodDays(stormClimatologyRegimePeriodDays)
                .baseSpawnIntervalSeconds(stormClimatologyBaseSpawnIntervalSeconds)
                .seasonalSpawnModulation(stormClimatologySeasonalSpawnModulation)
                .regimeSpawnModulation(stormClimatologyRegimeSpawnModulation)
                .singleShare(stormClimatologySingleShare)
                .multicellShare(stormClimatologyMulticellShare)
                .squallShare(stormClimatologySquallShare)
                .bowShare(stormClimatologyBowShare)
                .mcsShare(stormClimatologyMcsShare)
                .supercellShare(stormClimatologySupercellShare)
                .lpShare(stormClimatologyLpShare)
                .hpShare(stormClimatologyHpShare)
                .baseIntensity01(stormClimatologyBaseIntensity01)
                .seasonalIntensityModulation(stormClimatologySeasonalIntensityModulation)
                .baseHailPropensity01(stormClimatologyBaseHailPropensity01)
                .baseTornadoPropensity01(stormClimatologyBaseTornadoPropensity01)
                .seasonalPropensityModulation(stormClimatologySeasonalPropensityModulation)
                .regimePropensityModulation(stormClimatologyRegimePropensityModulation)
                .preferredMotionBearingDegrees(stormClimatologyPreferredMotionBearingDegrees)
                .preferredMotionSpeedMps(stormClimatologyPreferredMotionSpeedMps)
                .motionSpreadDegrees(stormClimatologyMotionSpreadDegrees)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid storm climatology config; using defaults", e);
            return StormClimatologyConfig.defaults();
        }
    }

    /** Builds M6.3d opt-in multi-day climate-regime config; disabled by default. */
    public static com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig climateRegimeConfig() {
        try {
            return com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig.builder()
                .enabled(climateRegimeEnabled)
                .ensoPeriodDays(climateRegimeEnsoPeriodDays)
                .naoPeriodDays(climateRegimeNaoPeriodDays)
                .monsoonPeriodDays(climateRegimeMonsoonPeriodDays)
                .blockingPeriodDays(climateRegimeBlockingPeriodDays)
                .jetRegimePeriodDays(climateRegimeJetRegimePeriodDays)
                .stormTrackShiftPeriodDays(climateRegimeStormTrackShiftPeriodDays)
                .wetDrySpellPeriodDays(climateRegimeWetDrySpellPeriodDays)
                .ensoAmplitude(climateRegimeEnsoAmplitude)
                .naoAmplitude(climateRegimeNaoAmplitude)
                .monsoonAmplitude(climateRegimeMonsoonAmplitude)
                .blockingAmplitude(climateRegimeBlockingAmplitude)
                .jetRegimeAmplitude(climateRegimeJetRegimeAmplitude)
                .stormTrackShiftAmplitude(climateRegimeStormTrackShiftAmplitude)
                .wetDryMemoryAmplitude(climateRegimeWetDryMemoryAmplitude)
                .stormFrequencyModulation(climateRegimeStormFrequencyModulation)
                .temperatureAnomalyScaleC(climateRegimeTemperatureAnomalyScaleC)
                .moistureAnomalyScale01(climateRegimeMoistureAnomalyScale01)
                .regimeRelaxationSeconds(climateRegimeRelaxationSeconds)
                .wetDryMemoryTauSeconds(climateRegimeWetDryMemoryTauSeconds)
                .maxSpellSeconds(climateRegimeMaxSpellSeconds)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid climate regime config; using defaults", e);
            return com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig.defaults();
        }
    }

    /** Builds M6.3d opt-in ocean-memory/coupling config; disabled by default. */
    public static com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig oceanMemoryConfig() {
        try {
            return com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig.builder()
                .enabled(oceanMemoryEnabled)
                .mixedLayerDepthMeters(oceanMemoryMixedLayerDepthMeters)
                .sstRelaxPerHour(oceanMemorySstRelaxPerHour)
                .maxSstAnomalyC(oceanMemoryMaxSstAnomalyC)
                .sstSeedAmplitudeC(oceanMemorySstSeedAmplitudeC)
                .heatTransportGain(oceanMemoryHeatTransportGain)
                .currentSpeedMps(oceanMemoryCurrentSpeedMps)
                .maxCurrentMps(oceanMemoryMaxCurrentMps)
                .currentMeanderGain(oceanMemoryCurrentMeanderGain)
                .currentPeriodDays(oceanMemoryCurrentPeriodDays)
                .recyclingGain(oceanMemoryRecyclingGain)
                .recyclingDistanceMeters(oceanMemoryRecyclingDistanceMeters)
                .recyclingMoisturePerSecond(oceanMemoryRecyclingMoisturePerSecond)
                .maxRecycling01(oceanMemoryMaxRecycling01)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid ocean memory config; using defaults", e);
            return com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig.defaults();
        }
    }

    /** Builds M6.3d opt-in land-memory/surface-hydrology config; disabled by default. */
    public static com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig hydrologyConfig() {
        try {
            return com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig.builder()
                .enabled(hydrologyEnabled)
                .runoffFraction(hydrologyRunoffFraction)
                .lateralTransportPerHour(hydrologyLateralTransportPerHour)
                .riverRoutingGain(hydrologyRiverRoutingGain)
                .floodThreshold01(hydrologyFloodThreshold01)
                .floodSpillPerHour(hydrologyFloodSpillPerHour)
                .floodDrainPerHour(hydrologyFloodDrainPerHour)
                .wetDryMemoryPerHour(hydrologyWetDryMemoryPerHour)
                .spellMemoryPerHour(hydrologySpellMemoryPerHour)
                .wetThreshold01(hydrologyWetThreshold01)
                .dryThreshold01(hydrologyDryThreshold01)
                .maxSpellSeconds(hydrologyMaxSpellSeconds)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid hydrology config; using defaults", e);
            return com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig.defaults();
        }
    }

    /** Builds M6.3e bounded ensemble forecast config (enabled by default; explicit false opts out). */
    public static com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecastConfig ensembleForecastConfig() {
        try {
            return com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecastConfig.builder()
                .enabled(ensembleForecastEnabled)
                .memberCount(ensembleMemberCount)
                .horizonSeconds(ensembleHorizonSeconds)
                .perturbationScale01(ensemblePerturbationScale01)
                .speedPerturbationFraction(ensembleSpeedPerturbationFraction)
                .radiusPerturbationFraction(ensembleRadiusPerturbationFraction)
                .headingSpreadDegrees(ensembleHeadingSpreadDegrees)
                .spreadInflation(ensembleSpreadInflation)
                .maxSpreadMeters(ensembleMaxSpreadMeters)
                .covarianceRelaxPerSecond(ensembleCovarianceRelaxPerSecond)
                .hazardProbabilityThreshold01(ensembleHazardProbabilityThreshold01)
                .forecastRecordIntervalSeconds(ensembleForecastRecordIntervalSeconds)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid ensemble forecast config; using defaults", e);
            return com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecastConfig.defaults();
        }
    }

    /** Builds M6.3e bounded assimilation config (enabled by default; explicit false opts out). */
    public static com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationConfig assimilationConfig() {
        try {
            return com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationConfig.builder()
                .enabled(assimilationEnabled)
                .observationWeight(assimilationObservationWeight)
                .maxInnovationMeters(assimilationMaxInnovationMeters)
                .maxVelocityInnovationMps(assimilationMaxVelocityInnovationMps)
                .maxEnvironmentInnovation(assimilationMaxEnvironmentInnovation)
                .initialCovariance01(assimilationInitialCovariance01)
                .covarianceFloor01(assimilationCovarianceFloor01)
                .covarianceCeiling01(assimilationCovarianceCeiling01)
                .covarianceGrowthPerSecond(assimilationCovarianceGrowthPerSecond)
                .assimilationIntervalSeconds(assimilationIntervalSeconds)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid assimilation config; using defaults", e);
            return com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationConfig.defaults();
        }
    }

    /** Builds M6.3e self-calibration/return-period config (enabled by default/opt-out). */
    public static com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodConfig returnPeriodConfig() {
        try {
            return com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodConfig.builder()
                .enabled(selfCalibrationEnabled)
                .minSamples(selfCalibrationMinSamples)
                .maxSamples(selfCalibrationMaxSamples)
                .minReturnPeriodYears(selfCalibrationMinReturnPeriodYears)
                .maxReturnPeriodYears(selfCalibrationMaxReturnPeriodYears)
                .calibrationRecordIntervalSeconds(selfCalibrationRecordIntervalSeconds)
                .reliabilityBins(selfCalibrationReliabilityBins)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid self calibration config; using defaults", e);
            return com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodConfig.defaults();
        }
    }

    /** Builds M6.3e predictive probabilistic warning config (enabled by default; explicit false opts out). */
    public static com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningConfig predictiveWarningConfig() {
        try {
            return com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningConfig.builder()
                .enabled(predictiveWarningsEnabled)
                .minProbability01(predictiveWarningMinProbability01)
                .minConfidence01(predictiveWarningMinConfidence01)
                .issueCooldownSeconds(predictiveWarningIssueCooldownSeconds)
                .updateCooldownSeconds(predictiveWarningUpdateCooldownSeconds)
                .warningDurationSeconds(predictiveWarningDurationSeconds)
                .maxLeadSeconds(predictiveWarningMaxLeadSeconds)
                .maxWarnings(predictiveWarningMaxWarnings)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid predictive warning config; using defaults", e);
            return com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningConfig.defaults();
        }
    }

    /** Builds M6.3f opt-in bounded full grid-cell sync config; disabled by default. */
    public static com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSyncConfig gridSyncConfig() {
        try {
            return com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSyncConfig.builder()
                .enabled(gridSyncEnabled)
                .intervalTicks(gridSyncIntervalTicks)
                .rangeBlocks(gridSyncRangeBlocks)
                .maxColumns(gridSyncMaxColumns)
                .maxPayloadBytes(gridSyncMaxPayloadBytes)
                .sparseEnabled(gridSyncSparseEnabled)
                .deltaEnabled(gridSyncDeltaEnabled)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid grid sync config; using defaults", e);
            return com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSyncConfig.defaults();
        }
    }

    /** Builds M6.3f opt-in chunk-aware climate domain config; disabled by default. */
    public static com.mrfuzzihead.fuzziweatherplus.climate.domain.ClimateDomainConfig climateDomainConfig() {
        try {
            return com.mrfuzzihead.fuzziweatherplus.climate.domain.ClimateDomainConfig.builder()
                .enabled(climateDomainsEnabled)
                .maxDomains(climateDomainMaxDomains)
                .maxActiveRegions(climateDomainMaxActiveRegions)
                .blendDistanceMeters(climateDomainBlendDistanceMeters)
                .maxChunkSamplesPerStep(climateDomainMaxChunkSamplesPerStep)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid climate domain config; using defaults", e);
            return com.mrfuzzihead.fuzziweatherplus.climate.domain.ClimateDomainConfig.defaults();
        }
    }

    /** Builds storm-electrification and lightning-strike tuning; enabled follows the master Enable Lightning switch. */
    public static LightningConfig lightningConfig() {
        try {
            return LightningConfig.builder()
                .enabled(enableLightning)
                .chargeBuildRate(lightningChargeBuildRate)
                .chargeDecayRate(lightningChargeDecayRate)
                .onsetCharge01(lightningOnsetCharge01)
                .shutdownCharge01(lightningShutdownCharge01)
                .minIntensity01(lightningMinIntensity01)
                .minMoisture01(lightningMinMoisture01)
                .updraftWeight(lightningUpdraftWeight)
                .iceWeight(lightningIceWeight)
                .instabilityWeight(lightningInstabilityWeight)
                .icChance(lightningIcChance)
                .ccChance(lightningCcChance)
                .cgChance(lightningCgChance)
                .minFlashIntervalSeconds(lightningMinFlashIntervalSeconds)
                .maxFlashIntervalSeconds(lightningMaxFlashIntervalSeconds)
                .groundStrikeRadiusFraction(lightningGroundStrikeRadiusFraction)
                .cloudStrikeSpreadFactor(lightningCloudStrikeSpreadFactor)
                .leaderSegments(lightningLeaderSegments)
                .maxBranches(lightningMaxBranches)
                .branchLengthFraction(lightningBranchLengthFraction)
                .maxResidentStrikes(lightningMaxResidentStrikes)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid lightning config; using defaults", e);
            return LightningConfig.defaults();
        }
    }

    /** Builds observed-hazard tuning (enabled by default/opt-out; explicit false preserves legacy behavior). */
    public static HazardConfig hazardConfig() {
        try {
            return HazardConfig.builder()
                .enabled(hazardsEnabled)
                .maxHazards(hazardMaxHazards)
                .tornadoDurationSeconds(hazardTornadoDurationSeconds)
                .downburstDurationSeconds(hazardDownburstDurationSeconds)
                .hailDurationSeconds(hazardHailDurationSeconds)
                .floodDurationSeconds(hazardFloodDurationSeconds)
                .lightningDurationSeconds(hazardLightningDurationSeconds)
                .downburstMinDowndraft01(hazardDownburstMinDowndraft01)
                .downburstMinWindMps(hazardDownburstMinWindMps)
                .downburstLengthFactor(hazardDownburstLengthFactor)
                .downburstWidthFactor(hazardDownburstWidthFactor)
                .hailMinIntensity01(hazardHailMinIntensity01)
                .hailLengthFactor(hazardHailLengthFactor)
                .hailWidthFactor(hazardHailWidthFactor)
                .floodMinRainRate01(hazardFloodMinRainRate01)
                .floodRadiusFactor(hazardFloodRadiusFactor)
                .lightningRadiusMeters(hazardLightningRadiusMeters)
                .tornadoRadiusScale(hazardTornadoRadiusScale)
                .tornadoMinPeakWindMps(hazardTornadoMinPeakWindMps)
                .maxRadiusMeters(hazardMaxRadiusMeters)
                .maxLengthMeters(hazardMaxLengthMeters)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid hazard config; using defaults", e);
            return HazardConfig.defaults();
        }
    }

    /** Builds warning/alert tuning (enabled by default/opt-out; explicit false preserves legacy behavior). */
    public static WarningConfig warningConfig() {
        try {
            return WarningConfig.builder()
                .enabled(warningsEnabled)
                .maxWarnings(warningMaxWarnings)
                .issueCooldownSeconds(warningIssueCooldownSeconds)
                .updateCooldownSeconds(warningUpdateCooldownSeconds)
                .warningDurationSeconds(warningDurationSeconds)
                .minIntensity01(warningMinIntensity01)
                .minConfidence01(warningMinConfidence01)
                .polygonPaddingMeters(warningPolygonPaddingMeters)
                .baseConfidence(warningBaseConfidence)
                .intensityConfidenceWeight(warningIntensityConfidenceWeight)
                .severityConfidenceWeight(warningSeverityConfidenceWeight)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid warning config; using defaults", e);
            return WarningConfig.defaults();
        }
    }

    /** Builds forecast uncertainty/verification tuning (enabled by default/opt-out). */
    public static VerificationConfig verificationConfig() {
        try {
            return VerificationConfig.builder()
                .enabled(verificationEnabled)
                .forecastRecordIntervalSeconds(verificationForecastRecordIntervalSeconds)
                .maxForecastRecords(verificationMaxForecastRecords)
                .maxWarningRecords(verificationMaxWarningRecords)
                .arrivalToleranceSeconds(verificationArrivalToleranceSeconds)
                .etaToleranceSeconds(verificationEtaToleranceSeconds)
                .rangeToleranceMeters(verificationRangeToleranceMeters)
                .uncertaintyHeadingSpreadDegrees(verificationUncertaintyHeadingSpreadDegrees)
                .uncertaintySpeedFraction(verificationUncertaintySpeedFraction)
                .uncertaintyLateralMeters(verificationUncertaintyLateralMeters)
                .uncertaintyRadiusFraction(verificationUncertaintyRadiusFraction)
                .maxUncertaintyMeters(verificationMaxUncertaintyMeters)
                .build();
        } catch (RuntimeException e) {
            FuzziWeatherPlus.LOG.warn("Invalid verification config; using defaults", e);
            return VerificationConfig.defaults();
        }
    }

    public static SimulationConfig simulationConfig() {
        try {
            StormProfile singleCell = StormProfile.singleCell(
                singleMinLifetimeSeconds,
                singleMaxLifetimeSeconds,
                singleFormingEndFraction,
                singleMatureEndFraction,
                singleMinRadiusMeters,
                singleMaxRadiusMeters,
                singleMinPeakIntensity,
                singleMaxPeakIntensity);
            return SimulationConfig.builder()
                .autoSpawn(simAutoSpawn)
                .maxStorms(simMaxStorms)
                .spawnIntervalSeconds(simSpawnIntervalSeconds)
                .initialSpawnDelaySeconds(simInitialSpawnDelaySeconds)
                .spawnRadiusBlocks(simSpawnRadiusBlocks)
                .spawnSeparationFactor(simSpawnSeparationFactor)
                .simulationRadiusBlocks(simSimulationRadiusBlocks)
                .despawnRadiusBlocks(simDespawnRadiusBlocks)
                .offscreenDespawnSeconds(simOffscreenDespawnSeconds)
                .secondsPerTick(simSecondsPerTick)
                .maxStepSeconds(simMaxStepSeconds)
                .motionScale(simMotionScale)
                .maxMotionBlocksPerSecond(simMaxMotionBlocksPerSecond)
                .moistureRelaxationSeconds(simMoistureRelaxationSeconds)
                .moistureConsumptionFactor(simMoistureConsumptionFactor)
                .coreFraction(simCoreFraction)
                .mergeContactFraction(simMergeContactFraction)
                .singleCellProfile(singleCell)
                .supercellDynamicsEnabled(simSupercellDynamicsEnabled)
                .kinematicsRefreshSeconds(simKinematicsRefreshSeconds)
                .bunkersDeviationMps(simBunkersDeviationMps)
                .maxMesocycloneRadiusMeters(simMaxMesocycloneRadiusMeters)
                .maxSplitGeneration(simMaxSplitGeneration)
                .splitCooldownSeconds(simSplitCooldownSeconds)
                .maxSplitsPerStorm(simMaxSplitsPerStorm)
                .splitSeparationMarginBlocks(simSplitSeparationMarginBlocks)
                .tornadoesEnabled(simTornadoesEnabled)
                .tornadoGenesisForcingThreshold(simTornadoGenesisForcingThreshold)
                .tornadoMaintainForcingThreshold(simTornadoMaintainForcingThreshold)
                .tornadoDecayForcingThreshold(simTornadoDecayForcingThreshold)
                .tornadoGenesisDwellSeconds(simTornadoGenesisDwellSeconds)
                .tornadoGenesisCooldownSeconds(simTornadoGenesisCooldownSeconds)
                .tornadoMinSrh0to1(simTornadoMinSrh0to1)
                .tornadoMinBulkShearMps(simTornadoMinBulkShearMps)
                .tornadoMinRotation(simTornadoMinRotation)
                .tornadoMinRfd(simTornadoMinRfd)
                .tornadoMinMoisture(simTornadoMinMoisture)
                .tornadoMaxActivePerSupercell(simTornadoMaxActivePerSupercell)
                .tornadoMaxPerStorm(simTornadoMaxPerStorm)
                .tornadoMaxLifetimeSeconds(simTornadoMaxLifetimeSeconds)
                .tornadoMaxRadiusMeters(simTornadoMaxRadiusMeters)
                .tornadoMaxSpeedBlocksPerSecond(simTornadoMaxSpeedBlocksPerSecond)
                .build();
        } catch (IllegalArgumentException e) {
            FuzziWeatherPlus.LOG.warn("Invalid weather simulation config; using defaults", e);
            return SimulationConfig.defaults();
        }
    }

    /** Parses the live climate mode, falling back to SIMULATION if a caller put an unknown value in the field. */
    public static ClimateMode climateMode() {
        if (climateMode == null) return ClimateMode.SIMULATION;
        try {
            return ClimateMode.valueOf(climateMode);
        } catch (IllegalArgumentException e) {
            return ClimateMode.SIMULATION;
        }
    }

    public static boolean isLocalizedWeatherEnabled() {
        return enableLocalizedWeather && OWNERSHIP_OUR_SYSTEM.equalsIgnoreCase(ownership);
    }

    public static boolean isProjectionAnySystem() {
        return PROJECTION_ANY_SYSTEM.equalsIgnoreCase(globalProjection);
    }

    public static boolean isWriterBridge() {
        return WRITER_BRIDGE.equalsIgnoreCase(writerMode);
    }

    public static boolean isWriterIgnore() {
        return WRITER_IGNORE.equalsIgnoreCase(writerMode);
    }

    private static String normalize(String value, String fallback, String[] allowed) {
        if (value == null) return fallback;
        String upper = value.trim()
            .toUpperCase(Locale.ENGLISH);
        for (String candidate : allowed) {
            if (candidate.equals(upper)) return upper;
        }
        FuzziWeatherPlus.LOG.warn("Unknown weather config value '{}'; using '{}'", value, fallback);
        return fallback;
    }
}
