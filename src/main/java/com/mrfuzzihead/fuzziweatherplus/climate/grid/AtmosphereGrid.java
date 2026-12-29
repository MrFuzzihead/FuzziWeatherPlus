package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import java.util.ArrayList;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericLevel;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ConvectiveDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.Temperature;

/**
 * Bounded deterministic multi-level atmosphere grid.
 *
 * <p>
 * The grid stores temperature, relative humidity, pressure perturbation, horizontal and vertical wind, a cloud /
 * condensate proxy and column cold-pool/boundary-layer state on a finite horizontal lattice with eight fixed vertical
 * levels. It is intentionally coarse and bounded (at most 64x64x8 points), uses semi-Lagrangian horizontal advection
 * with bounded substeps, simple vertical transport, diffusion, a single-column boundary-layer/CIN model,
 * frontogenesis/thermal-wind/jet-lift diagnostics and storm feedback. It is not a primitive-equation solver or a
 * microphysics model.
 * </p>
 *
 * <p>
 * When the grid is enabled, its state is authoritative inside its horizontal domain; callers fall back to the legacy
 * analytic climate path outside. Every mutation and restore clamps to finite safe bounds, and all loops are in fixed
 * index order so runs are deterministic.
 * </p>
 */
public final class AtmosphereGrid {

    private static final int LEVELS = AtmosphereGridConfig.LEVEL_COUNT;
    private static final double[] HEIGHTS = AtmosphereGridConfig.LEVEL_HEIGHTS_AGL_METERS;
    private static final double MAX_HEIGHT_METERS = HEIGHTS[HEIGHTS.length - 1];
    private static final double MIN_TEMP_C = -90.0D;
    private static final double MAX_TEMP_C = 60.0D;
    private static final double MAX_COLD_POOL_DEPTH_M = 1200.0D;
    private static final double MAX_COLD_POOL_STRENGTH_DEPTH_M = 600.0D;
    private static final double PRESSURE_SCALE_HEIGHT_M = 8000.0D;
    private static final double CORIOLIS_F = 1.0E-4D;
    private static final double GRAVITY = 9.80665D;
    private static final double FRONTOGENESIS_REFERENCE = 1.0E-5D;
    private static final double DIVERGENCE_SCALE = 0.04D;
    private static final double THERMAL_WIND_SHEAR_CAP = 0.015D;
    private static final double MAX_SNOW_DEPTH_M = 2.0D;
    private static final double MAX_RADIATION_WM2 = 2500.0D;
    /** Fixed layer thickness weights used by the conservative mass/moisture/thermal ledger (meters). */
    private static final double[] LAYER_THICKNESS_M = { 100.0D, 250.0D, 400.0D, 750.0D, 1250.0D, 2000.0D, 2750.0D,
        3000.0D };
    private static final double DIVERGENCE_SCALE_MOISTURE_FLUX = 0.04D * 0.6D;

    private final AtmosphereGridConfig config;
    private final BoundaryLayerConfig boundary;
    private final SurfaceConfig surface;
    private final TerrainConfig terrain;
    private final MicrophysicsConfig microphysics;
    private final ConservationConfig conservation;
    private final ResolvedConvectionConfig resolvedConvection;
    private final double originX;
    private final double originZ;

    // Flattened point arrays: index = (level * heightCells + zIndex) * widthCells + xIndex.
    private final double[] temperatureC;
    private final double[] humidity01;
    private final double[] pressurePerturbHpa;
    private final double[] windXMps;
    private final double[] windZMps;
    private final double[] verticalMps;
    private final double[] cloud01;
    /** Normalized cell dry-air density for opt-in conservative transport (1.0 at initialization). */
    private final double[] airMass;
    private final double[] airMassNext;
    private final double[] massFluxX;
    private final double[] massFluxZ;
    private final double[] massFluxV;
    private final double[] advectScalarNext;
    private final double[] advectRawMass;
    private final GridBudgetLedger.Accumulator budgetLedger = new GridBudgetLedger.Accumulator();
    private final double[] resolvedConvectionCooldownUntil;
    private List<ResolvedConvectionCandidate> resolvedConvectionCache = java.util.Collections.emptyList();
    private double lastResolvedConvectionEvaluationSeconds = Double.NEGATIVE_INFINITY;
    private int resolvedConvectionCandidateCount;
    private int resolvedConvectionTriggerCount;
    private double resolvedConvectionConsumedMoisture;
    private double resolvedConvectionConsumedEnergyC;
    private double lastAdvectBoundaryMassFlux;
    private double lastAdvectBoundaryMoistureFlux;
    private double lastAdvectBoundaryThermalFlux;
    private double lastAdvectDissipationMass;
    private double lastAdvectDissipationMoisture;
    private double lastAdvectDissipationThermal;

    // Per-column arrays: index = zIndex * widthCells + xIndex.
    private final double[] basePressureHpa;
    private final double[] elevationMeters;
    private final double[] normalizedTemperature;
    private final double[] pblDepthMeters;
    private final double[] coldPoolDepthMeters;
    private final double[] coldPoolStrength01;
    private final double[] frontogenesis01;
    private final double[] jetLift01;
    private final double[] frontLift01;

    // M6.2d per-column surface/terrain state.
    private final int[] surfaceTypeOrdinal;
    private final double[] vegetation01;
    private final double[] terrainSlope01;
    private final double[] surfaceMoisture01;
    private final double[] rootZoneMoisture01;
    private final double[] snowDepthMeters;
    private final double[] snowAlbedo01;
    private final double[] surfaceAlbedo01;
    private final double[] absorbedSolarWm2;
    private final double[] longwaveLossWm2;
    private final double[] netRadiationWm2;
    private final double[] sensibleHeatFluxWm2;
    private final double[] latentHeatFluxWm2;
    private final double[] orographicLift01;
    private final double[] rainShadow01;
    private final double[] terrainBlocking01;
    private final double[] precipitationProxy01;

    // M6.2e microphysics/hydrometeor state (per point) and column diagnostics.
    private final double[] cloudLiquid01;
    private final double[] cloudIce01;
    private final double[] rain01;
    private final double[] snow01;
    private final double[] graupel01;
    private final double[] precipitationFlux01;
    private final double[] surfaceRainRate01;
    private final double[] surfaceSnowRate01;
    private final double[] reflectivityDbz;
    private final double[] freezingLevelMeters;
    private final double[] snowLevelMeters;
    private final double[] subCloudEvaporation01;
    private final double[] precipitationEfficiency01;

    // M6.3c opt-in microphysics fidelity proxies (zero when microphysics.fidelityEnabled is false).
    private final double[] hailMass01;
    private final double[] hailNumber01;
    private final double[] hailMeanDiameterMm;
    private final double[] hailMaxDiameterMm;
    private final double[] anvilIce01;
    private final double[] outflow01;

    // M6.3d opt-in ocean-memory/coupling and land-memory/hydrology proxies.
    private final OceanMemoryConfig ocean;
    private final HydrologyConfig hydrology;
    private final double[] oceanSstAnomalyC;
    private final double[] oceanCurrentXMps;
    private final double[] oceanCurrentZMps;
    private final double[] oceanHeatTransport01;
    private final double[] landOceanRecycling01;
    private final double[] runoff01;
    private final double[] riverFlow01;
    private final double[] floodStorage01;
    private final double[] wetSpellSeconds;
    private final double[] drySpellSeconds;
    private final double[] wetDryMemory01;
    private long climateSeed;
    private double oceanRecycledMoistureTotal01;
    private double hydrologyRoutedTotal01;
    private double hydrologyLateralTotal01;
    private double hydrologyFloodSpillTotal01;
    private double lastRegimeEnsoIndex;
    private double lastRegimeNaoIndex;
    private double lastRegimeMonsoonIndex;
    private double lastRegimeBlocking01;
    private double lastRegimeJetRegimeIndex;
    private double lastRegimeJetSpeedFactor = 1.0D;
    private double lastRegimeStormTrackShiftX;
    private double lastRegimeStormTrackShiftZ;
    private double lastRegimeWetDryIndex;
    private double lastRegimeTemperatureAnomalyC;
    private double lastRegimeMoistureAnomaly01;
    private double lastRegimeStormFrequencyMultiplier = 1.0D;

    // Advection scratch arrays.
    private final double[] tempNext;
    private final double[] humidityNext;
    private final double[] pressureNext;
    private final double[] windXNext;
    private final double[] windZNext;
    private final double[] verticalNext;
    private final double[] cloudNext;

    private boolean initialized;
    private long stateVersion;
    private double timeSeconds;
    private double pendingSeconds;
    private long updateCount;
    private int feedbackStormCount;
    private double feedbackMoistureSink;
    private double feedbackCoolingC;
    private double feedbackEvapReturn;
    private double feedbackColdPoolAddedMeters;
    private double feedbackWindPeakMps;

    public AtmosphereGrid(AtmosphereGridConfig config, BoundaryLayerConfig boundary, double originX, double originZ) {
        this(
            config,
            boundary,
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            mixDefault(),
            ConservationConfig.defaults(),
            ResolvedConvectionConfig.defaults(),
            originX,
            originZ);
    }

    public AtmosphereGrid(AtmosphereGridConfig config, BoundaryLayerConfig boundary, SurfaceConfig surface,
        TerrainConfig terrain, double originX, double originZ) {
        this(
            config,
            boundary,
            surface,
            terrain,
            MicrophysicsConfig.defaults(),
            ConservationConfig.defaults(),
            ResolvedConvectionConfig.defaults(),
            originX,
            originZ);
    }

    private static MicrophysicsConfig mixDefault() {
        return MicrophysicsConfig.defaults();
    }

    public AtmosphereGrid(AtmosphereGridConfig config, BoundaryLayerConfig boundary, SurfaceConfig surface,
        TerrainConfig terrain, MicrophysicsConfig microphysics, double originX, double originZ) {
        this(
            config,
            boundary,
            surface,
            terrain,
            microphysics,
            ConservationConfig.defaults(),
            ResolvedConvectionConfig.defaults(),
            originX,
            originZ);
    }

    public AtmosphereGrid(AtmosphereGridConfig config, BoundaryLayerConfig boundary, SurfaceConfig surface,
        TerrainConfig terrain, MicrophysicsConfig microphysics, ConservationConfig conservation,
        ResolvedConvectionConfig resolvedConvection, double originX, double originZ) {
        this(
            config,
            boundary,
            surface,
            terrain,
            microphysics,
            conservation,
            resolvedConvection,
            OceanMemoryConfig.defaults(),
            HydrologyConfig.defaults(),
            originX,
            originZ);
    }

    public AtmosphereGrid(AtmosphereGridConfig config, BoundaryLayerConfig boundary, SurfaceConfig surface,
        TerrainConfig terrain, MicrophysicsConfig microphysics, ConservationConfig conservation,
        ResolvedConvectionConfig resolvedConvection, OceanMemoryConfig ocean, HydrologyConfig hydrology, double originX,
        double originZ) {
        if (config == null) throw new IllegalArgumentException("config");
        if (boundary == null) throw new IllegalArgumentException("boundary");
        if (surface == null) throw new IllegalArgumentException("surface");
        if (terrain == null) throw new IllegalArgumentException("terrain");
        if (microphysics == null) throw new IllegalArgumentException("microphysics");
        if (conservation == null) throw new IllegalArgumentException("conservation");
        if (resolvedConvection == null) throw new IllegalArgumentException("resolvedConvection");
        if (ocean == null) throw new IllegalArgumentException("ocean");
        if (hydrology == null) throw new IllegalArgumentException("hydrology");
        if (!Double.isFinite(originX) || !Double.isFinite(originZ)) {
            throw new IllegalArgumentException("grid origin must be finite");
        }
        this.config = config;
        this.boundary = boundary;
        this.surface = surface;
        this.terrain = terrain;
        this.microphysics = microphysics;
        this.conservation = conservation;
        this.resolvedConvection = resolvedConvection;
        this.ocean = ocean;
        this.hydrology = hydrology;
        this.originX = originX;
        this.originZ = originZ;
        int points = config.pointCount();
        int columns = config.columnCount();
        this.temperatureC = new double[points];
        this.humidity01 = new double[points];
        this.pressurePerturbHpa = new double[points];
        this.windXMps = new double[points];
        this.windZMps = new double[points];
        this.verticalMps = new double[points];
        this.cloud01 = new double[points];
        this.airMass = new double[points];
        java.util.Arrays.fill(this.airMass, 1.0D);
        this.airMassNext = new double[points];
        this.massFluxX = new double[AtmosphereGridConfig.LEVEL_COUNT * config.heightCells * (config.widthCells + 1)];
        this.massFluxZ = new double[AtmosphereGridConfig.LEVEL_COUNT * (config.heightCells + 1) * config.widthCells];
        this.massFluxV = new double[(AtmosphereGridConfig.LEVEL_COUNT + 1) * config.heightCells * config.widthCells];
        this.advectScalarNext = new double[points];
        this.advectRawMass = new double[points];
        this.resolvedConvectionCooldownUntil = new double[columns];
        this.basePressureHpa = new double[columns];
        this.elevationMeters = new double[columns];
        this.normalizedTemperature = new double[columns];
        this.pblDepthMeters = new double[columns];
        this.coldPoolDepthMeters = new double[columns];
        this.coldPoolStrength01 = new double[columns];
        this.frontogenesis01 = new double[columns];
        this.jetLift01 = new double[columns];
        this.frontLift01 = new double[columns];
        this.surfaceTypeOrdinal = new int[columns];
        this.vegetation01 = new double[columns];
        this.terrainSlope01 = new double[columns];
        this.surfaceMoisture01 = new double[columns];
        this.rootZoneMoisture01 = new double[columns];
        this.snowDepthMeters = new double[columns];
        this.snowAlbedo01 = new double[columns];
        this.surfaceAlbedo01 = new double[columns];
        this.absorbedSolarWm2 = new double[columns];
        this.longwaveLossWm2 = new double[columns];
        this.netRadiationWm2 = new double[columns];
        this.sensibleHeatFluxWm2 = new double[columns];
        this.latentHeatFluxWm2 = new double[columns];
        this.orographicLift01 = new double[columns];
        this.rainShadow01 = new double[columns];
        this.terrainBlocking01 = new double[columns];
        this.precipitationProxy01 = new double[columns];
        this.cloudLiquid01 = new double[points];
        this.cloudIce01 = new double[points];
        this.rain01 = new double[points];
        this.snow01 = new double[points];
        this.graupel01 = new double[points];
        this.precipitationFlux01 = new double[columns];
        this.surfaceRainRate01 = new double[columns];
        this.surfaceSnowRate01 = new double[columns];
        this.reflectivityDbz = new double[columns];
        this.freezingLevelMeters = new double[columns];
        this.snowLevelMeters = new double[columns];
        this.subCloudEvaporation01 = new double[columns];
        this.precipitationEfficiency01 = new double[columns];
        this.hailMass01 = new double[points];
        this.hailNumber01 = new double[points];
        this.hailMeanDiameterMm = new double[columns];
        this.hailMaxDiameterMm = new double[columns];
        this.anvilIce01 = new double[columns];
        this.outflow01 = new double[columns];
        this.oceanSstAnomalyC = new double[columns];
        this.oceanCurrentXMps = new double[columns];
        this.oceanCurrentZMps = new double[columns];
        this.oceanHeatTransport01 = new double[columns];
        this.landOceanRecycling01 = new double[columns];
        this.runoff01 = new double[columns];
        this.riverFlow01 = new double[columns];
        this.floodStorage01 = new double[columns];
        this.wetSpellSeconds = new double[columns];
        this.drySpellSeconds = new double[columns];
        this.wetDryMemory01 = new double[columns];
        this.tempNext = new double[points];
        this.humidityNext = new double[points];
        this.pressureNext = new double[points];
        this.windXNext = new double[points];
        this.windZNext = new double[points];
        this.verticalNext = new double[points];
        this.cloudNext = new double[points];
    }

    public AtmosphereGridConfig config() {
        return config;
    }

    public BoundaryLayerConfig boundary() {
        return boundary;
    }

    public SurfaceConfig surfaceConfig() {
        return surface;
    }

    public TerrainConfig terrainConfig() {
        return terrain;
    }

    public MicrophysicsConfig microphysicsConfig() {
        return microphysics;
    }

    public ConservationConfig conservationConfig() {
        return conservation;
    }

    public ResolvedConvectionConfig resolvedConvectionConfig() {
        return resolvedConvection;
    }

    public OceanMemoryConfig oceanMemoryConfig() {
        return ocean;
    }

    public HydrologyConfig hydrologyConfig() {
        return hydrology;
    }

    public void setClimateSeed(long seed) {
        this.climateSeed = seed;
    }

    public long climateSeed() {
        return climateSeed;
    }

    public double lastRegimeEnsoIndex() {
        return lastRegimeEnsoIndex;
    }

    public double lastRegimeNaoIndex() {
        return lastRegimeNaoIndex;
    }

    public double lastRegimeMonsoonIndex() {
        return lastRegimeMonsoonIndex;
    }

    public double lastRegimeBlocking01() {
        return lastRegimeBlocking01;
    }

    public double lastRegimeJetRegimeIndex() {
        return lastRegimeJetRegimeIndex;
    }

    public double lastRegimeJetSpeedFactor() {
        return lastRegimeJetSpeedFactor;
    }

    public double lastRegimeStormTrackShiftX() {
        return lastRegimeStormTrackShiftX;
    }

    public double lastRegimeStormTrackShiftZ() {
        return lastRegimeStormTrackShiftZ;
    }

    public double lastRegimeWetDryIndex() {
        return lastRegimeWetDryIndex;
    }

    public double lastRegimeTemperatureAnomalyC() {
        return lastRegimeTemperatureAnomalyC;
    }

    public double lastRegimeMoistureAnomaly01() {
        return lastRegimeMoistureAnomaly01;
    }

    public double lastRegimeStormFrequencyMultiplier() {
        return lastRegimeStormFrequencyMultiplier;
    }

    public GridBudgetLedger budgetLedger() {
        return budgetLedger.build();
    }

    public double originX() {
        return originX;
    }

    public double originZ() {
        return originZ;
    }

    public double extentMetersX() {
        return config.extentMetersX();
    }

    public double extentMetersZ() {
        return config.extentMetersZ();
    }

    public double centerX() {
        return originX + extentMetersX() * 0.5D;
    }

    public double centerZ() {
        return originZ + extentMetersZ() * 0.5D;
    }

    public boolean contains(double x, double z) {
        return Double.isFinite(x) && Double.isFinite(z)
            && x >= originX
            && x <= originX + extentMetersX()
            && z >= originZ
            && z <= originZ + extentMetersZ();
    }

    public boolean isInitialized() {
        return initialized;
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    public long updateCount() {
        return updateCount;
    }

    /** Monotonic version incremented on any grid mutation; used to invalidate derived environment caches. */
    public long stateVersion() {
        return stateVersion;
    }

    public double pendingSeconds() {
        return pendingSeconds;
    }

    public void accumulate(double seconds) {
        if (seconds > 0.0D && Double.isFinite(seconds)) pendingSeconds += seconds;
    }

    public void clearPending() {
        pendingSeconds = 0.0D;
    }

    public double takePending() {
        double value = pendingSeconds;
        pendingSeconds = 0.0D;
        return value;
    }

    public int feedbackStormCount() {
        return feedbackStormCount;
    }

    public double feedbackMoistureSink() {
        return feedbackMoistureSink;
    }

    public double feedbackCoolingC() {
        return feedbackCoolingC;
    }

    public double feedbackEvapReturn() {
        return feedbackEvapReturn;
    }

    public double feedbackColdPoolAddedMeters() {
        return feedbackColdPoolAddedMeters;
    }

    public double feedbackWindPeakMps() {
        return feedbackWindPeakMps;
    }

    public void initialize(GridBackground background, double timeSeconds) {
        if (background == null) throw new IllegalArgumentException("background");
        double safeTime = finiteOrZero(timeSeconds);
        int nx = config.widthCells;
        int nz = config.heightCells;
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = j * nx + i;
                double x = cellCenterX(i);
                double z = cellCenterZ(j);
                ClimateSample bgSample = background.surfaceSample(x, z, safeTime);
                if (bgSample == null) bgSample = new ClimateSample(15.0D, 0.5D, 0.5D, 64.0D);
                AtmosphericProfile profile = background.profileAt(x, z, safeTime);
                if (profile == null) profile = GridBackground.NONE.profileAt(x, z, safeTime);
                GridSurfaceProperties properties = background.surfacePropertiesAt(x, z, safeTime);
                if (properties == null) properties = GridSurfaceProperties.simple(bgSample.elevationMeters);
                boolean surfaceOn = this.surface.enabled;
                double rawTerrainElevation = terrain.enabled
                    ? finiteOrDefault(properties.elevationMeters, bgSample.elevationMeters)
                    : finiteOrZero(bgSample.elevationMeters);
                double terrainElevation = terrain.enabled
                    ? clamp(rawTerrainElevation, -500.0D, terrain.maxElevationMeters)
                    : clamp(rawTerrainElevation, -500.0D, TerrainConfig.MAX_HARD_ELEVATION_METERS);
                elevationMeters[col] = terrainElevation;
                double backgroundBase = Temperature.pressureHpaAtElevation(bgSample.elevationMeters, 1013.25D);
                basePressureHpa[col] = Temperature.pressureHpaAtElevation(terrainElevation, 1013.25D);
                double lapseAdjust = terrain.enabled
                    ? -terrain.elevationLapseKPerMeter * (terrainElevation - bgSample.elevationMeters)
                    : 0.0D;
                normalizedTemperature[col] = clamp01(bgSample.normalizedTemperature + lapseAdjust / 60.0D);
                pblDepthMeters[col] = boundary.pblMinMeters;
                coldPoolDepthMeters[col] = 0.0D;
                coldPoolStrength01[col] = 0.0D;
                frontogenesis01[col] = 0.0D;
                jetLift01[col] = 0.0D;
                frontLift01[col] = 0.0D;
                SurfaceType initialType = surfaceOn ? properties.surfaceType : SurfaceType.LAND;
                surfaceTypeOrdinal[col] = initialType.ordinal();
                vegetation01[col] = surfaceOn ? clamp01(properties.vegetation01) : 0.0D;
                terrainSlope01[col] = 0.0D;
                surfaceMoisture01[col] = surfaceOn ? initialType.baseMoisture01 : 0.5D;
                rootZoneMoisture01[col] = surfaceOn ? initialType.baseMoisture01 : 0.5D;
                snowDepthMeters[col] = surfaceOn ? initialType.baseSnowMeters : 0.0D;
                snowAlbedo01[col] = surfaceOn
                    ? clamp01(0.55D + 0.3D * clamp01(snowDepthMeters[col] / surface.snowFullDepthMeters))
                    : 0.55D;
                surfaceAlbedo01[col] = surfaceOn
                    ? clamp01(
                        initialType.baseAlbedo + (surface.snowAlbedoMax - initialType.baseAlbedo)
                            * clamp01(snowDepthMeters[col] / surface.snowFullDepthMeters))
                    : SurfaceType.LAND.baseAlbedo;
                absorbedSolarWm2[col] = 0.0D;
                longwaveLossWm2[col] = 0.0D;
                netRadiationWm2[col] = 0.0D;
                sensibleHeatFluxWm2[col] = 0.0D;
                latentHeatFluxWm2[col] = 0.0D;
                orographicLift01[col] = 0.0D;
                rainShadow01[col] = 0.0D;
                terrainBlocking01[col] = 0.0D;
                precipitationProxy01[col] = 0.0D;
                precipitationFlux01[col] = 0.0D;
                surfaceRainRate01[col] = 0.0D;
                surfaceSnowRate01[col] = 0.0D;
                reflectivityDbz[col] = 0.0D;
                freezingLevelMeters[col] = 0.0D;
                snowLevelMeters[col] = 0.0D;
                subCloudEvaporation01[col] = 0.0D;
                precipitationEfficiency01[col] = 0.0D;
                hailMeanDiameterMm[col] = 0.0D;
                hailMaxDiameterMm[col] = 0.0D;
                anvilIce01[col] = 0.0D;
                outflow01[col] = 0.0D;
                oceanSstAnomalyC[col] = 0.0D;
                oceanCurrentXMps[col] = 0.0D;
                oceanCurrentZMps[col] = 0.0D;
                oceanHeatTransport01[col] = 0.0D;
                landOceanRecycling01[col] = 0.0D;
                runoff01[col] = 0.0D;
                riverFlow01[col] = 0.0D;
                floodStorage01[col] = 0.0D;
                wetSpellSeconds[col] = 0.0D;
                drySpellSeconds[col] = 0.0D;
                wetDryMemory01[col] = 0.0D;
                double targetP = background.pressurePerturbTargetHpa(x, z, safeTime);
                double surfacePerturb = clamp(
                    finiteOrZero(bgSample.pressureHpa - backgroundBase),
                    -config.maxPressurePerturbHpa,
                    config.maxPressurePerturbHpa);
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    AtmosphericLevel level = profile.atHeight(bgSample.elevationMeters + HEIGHTS[k]);
                    temperatureC[p] = clamp(level.temperatureCelsius + lapseAdjust, MIN_TEMP_C, MAX_TEMP_C);
                    humidity01[p] = humidityFromDewPoint(level.dewPointCelsius, level.temperatureCelsius);
                    if (k == 0) humidity01[p] = clamp01(bgSample.relativeHumidity);
                    pressurePerturbHpa[p] = clamp(
                        k == 0 ? surfacePerturb * 0.75D + targetP * 0.25D : targetP,
                        -config.maxPressurePerturbHpa,
                        config.maxPressurePerturbHpa);
                    windXMps[p] = finiteOrZero(level.windXMps);
                    windZMps[p] = finiteOrZero(level.windZMps);
                    clampWind(p);
                    verticalMps[p] = 0.0D;
                    cloud01[p] = 0.0D;
                    cloudLiquid01[p] = 0.0D;
                    cloudIce01[p] = 0.0D;
                    rain01[p] = 0.0D;
                    snow01[p] = 0.0D;
                    graupel01[p] = 0.0D;
                    hailMass01[p] = 0.0D;
                    hailNumber01[p] = 0.0D;
                }
            }
        }
        updateTerrainSlope(nx, nz);
        this.timeSeconds = safeTime;
        this.pendingSeconds = 0.0D;
        this.updateCount = 0L;
        this.feedbackStormCount = 0;
        this.feedbackMoistureSink = 0.0D;
        this.feedbackCoolingC = 0.0D;
        this.feedbackEvapReturn = 0.0D;
        this.feedbackColdPoolAddedMeters = 0.0D;
        this.feedbackWindPeakMps = 0.0D;
        java.util.Arrays.fill(this.hailMass01, 0.0D);
        java.util.Arrays.fill(this.hailNumber01, 0.0D);
        java.util.Arrays.fill(this.hailMeanDiameterMm, 0.0D);
        java.util.Arrays.fill(this.hailMaxDiameterMm, 0.0D);
        java.util.Arrays.fill(this.anvilIce01, 0.0D);
        java.util.Arrays.fill(this.outflow01, 0.0D);
        java.util.Arrays.fill(this.oceanSstAnomalyC, 0.0D);
        java.util.Arrays.fill(this.oceanCurrentXMps, 0.0D);
        java.util.Arrays.fill(this.oceanCurrentZMps, 0.0D);
        java.util.Arrays.fill(this.oceanHeatTransport01, 0.0D);
        java.util.Arrays.fill(this.landOceanRecycling01, 0.0D);
        java.util.Arrays.fill(this.runoff01, 0.0D);
        java.util.Arrays.fill(this.riverFlow01, 0.0D);
        java.util.Arrays.fill(this.floodStorage01, 0.0D);
        java.util.Arrays.fill(this.wetSpellSeconds, 0.0D);
        java.util.Arrays.fill(this.drySpellSeconds, 0.0D);
        java.util.Arrays.fill(this.wetDryMemory01, 0.0D);
        this.oceanRecycledMoistureTotal01 = 0.0D;
        this.hydrologyRoutedTotal01 = 0.0D;
        this.hydrologyLateralTotal01 = 0.0D;
        this.hydrologyFloodSpillTotal01 = 0.0D;
        this.lastRegimeEnsoIndex = 0.0D;
        this.lastRegimeNaoIndex = 0.0D;
        this.lastRegimeMonsoonIndex = 0.0D;
        this.lastRegimeBlocking01 = 0.0D;
        this.lastRegimeJetRegimeIndex = 0.0D;
        this.lastRegimeJetSpeedFactor = 1.0D;
        this.lastRegimeStormTrackShiftX = 0.0D;
        this.lastRegimeStormTrackShiftZ = 0.0D;
        this.lastRegimeWetDryIndex = 0.0D;
        this.lastRegimeTemperatureAnomalyC = 0.0D;
        this.lastRegimeMoistureAnomaly01 = 0.0D;
        this.lastRegimeStormFrequencyMultiplier = 1.0D;
        java.util.Arrays.fill(this.airMass, 1.0D);
        java.util.Arrays.fill(this.resolvedConvectionCooldownUntil, Double.NEGATIVE_INFINITY);
        this.resolvedConvectionCache = java.util.Collections.emptyList();
        this.lastResolvedConvectionEvaluationSeconds = Double.NEGATIVE_INFINITY;
        this.resolvedConvectionCandidateCount = 0;
        this.resolvedConvectionTriggerCount = 0;
        this.resolvedConvectionConsumedMoisture = 0.0D;
        this.resolvedConvectionConsumedEnergyC = 0.0D;
        this.initialized = true;
        if (this.conservation.enabled) {
            double[] inventory = computeInventory();
            budgetLedger.reset(true, inventory[0], inventory[1], inventory[2]);
        } else {
            budgetLedger.reset(false, 0.0D, 0.0D, 0.0D);
        }
        stateVersion++;
    }

    private void updateTerrainSlope(int nx, int nz) {
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                double west = elevationMeters[column(Math.max(0, i - 1), j)];
                double east = elevationMeters[column(Math.min(nx - 1, i + 1), j)];
                double south = elevationMeters[column(i, Math.max(0, j - 1))];
                double north = elevationMeters[column(i, Math.min(nz - 1, j + 1))];
                double dElevDx = (east - west) / (2.0D * config.cellSizeMeters);
                double dElevDz = (north - south) / (2.0D * config.cellSizeMeters);
                double gradient = Math.hypot(dElevDx, dElevDz);
                terrainSlope01[col] = clamp01(Math.atan(gradient) / (Math.PI * 0.25D));
            }
        }
    }

    public void reset() {
        initialized = false;
        stateVersion++;
        pendingSeconds = 0.0D;
        timeSeconds = 0.0D;
        updateCount = 0L;
        feedbackStormCount = 0;
        feedbackMoistureSink = 0.0D;
        feedbackCoolingC = 0.0D;
        feedbackEvapReturn = 0.0D;
        feedbackColdPoolAddedMeters = 0.0D;
        feedbackWindPeakMps = 0.0D;
        java.util.Arrays.fill(hailMass01, 0.0D);
        java.util.Arrays.fill(hailNumber01, 0.0D);
        java.util.Arrays.fill(hailMeanDiameterMm, 0.0D);
        java.util.Arrays.fill(hailMaxDiameterMm, 0.0D);
        java.util.Arrays.fill(anvilIce01, 0.0D);
        java.util.Arrays.fill(outflow01, 0.0D);
        java.util.Arrays.fill(oceanSstAnomalyC, 0.0D);
        java.util.Arrays.fill(oceanCurrentXMps, 0.0D);
        java.util.Arrays.fill(oceanCurrentZMps, 0.0D);
        java.util.Arrays.fill(oceanHeatTransport01, 0.0D);
        java.util.Arrays.fill(landOceanRecycling01, 0.0D);
        java.util.Arrays.fill(runoff01, 0.0D);
        java.util.Arrays.fill(riverFlow01, 0.0D);
        java.util.Arrays.fill(floodStorage01, 0.0D);
        java.util.Arrays.fill(wetSpellSeconds, 0.0D);
        java.util.Arrays.fill(drySpellSeconds, 0.0D);
        java.util.Arrays.fill(wetDryMemory01, 0.0D);
        oceanRecycledMoistureTotal01 = 0.0D;
        hydrologyRoutedTotal01 = 0.0D;
        hydrologyLateralTotal01 = 0.0D;
        hydrologyFloodSpillTotal01 = 0.0D;
        lastRegimeEnsoIndex = 0.0D;
        lastRegimeNaoIndex = 0.0D;
        lastRegimeMonsoonIndex = 0.0D;
        lastRegimeBlocking01 = 0.0D;
        lastRegimeJetRegimeIndex = 0.0D;
        lastRegimeJetSpeedFactor = 1.0D;
        lastRegimeStormTrackShiftX = 0.0D;
        lastRegimeStormTrackShiftZ = 0.0D;
        lastRegimeWetDryIndex = 0.0D;
        lastRegimeTemperatureAnomalyC = 0.0D;
        lastRegimeMoistureAnomaly01 = 0.0D;
        lastRegimeStormFrequencyMultiplier = 1.0D;
        java.util.Arrays.fill(airMass, 1.0D);
        java.util.Arrays.fill(resolvedConvectionCooldownUntil, Double.NEGATIVE_INFINITY);
        resolvedConvectionCache = java.util.Collections.emptyList();
        lastResolvedConvectionEvaluationSeconds = Double.NEGATIVE_INFINITY;
        resolvedConvectionCandidateCount = 0;
        resolvedConvectionTriggerCount = 0;
        resolvedConvectionConsumedMoisture = 0.0D;
        resolvedConvectionConsumedEnergyC = 0.0D;
        budgetLedger.reset(false, 0.0D, 0.0D, 0.0D);
    }

    /** Advances the grid by one bounded update interval using the current forcing and storm feedback inputs. */
    public void advance(double dtSeconds, double forcingTimeSeconds, double dayFraction, GridBackground background,
        List<GridStormInput> storms) {
        advance(dtSeconds, forcingTimeSeconds, dayFraction, background, storms, null);
    }

    public void advance(double dtSeconds, double forcingTimeSeconds, double dayFraction, GridBackground background,
        List<GridStormInput> storms, com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeModel.Envelope regime) {
        if (!(dtSeconds > 0.0D) || !Double.isFinite(dtSeconds)) return;
        if (background == null) background = GridBackground.NONE;
        if (!initialized) initialize(background, forcingTimeSeconds);
        double dt = Math.min(dtSeconds, 60.0D);
        this.timeSeconds = finiteOrZero(forcingTimeSeconds);
        int nx = config.widthCells;
        int nz = config.heightCells;

        boolean audited = conservation.enabled;
        if (audited) advectConservatively(dt);
        else advect(dt);
        double[] inventory = audited ? computeInventory() : null;
        if (audited) {
            double scale = inventoryScale();
            budgetLedger.addBoundaryFlux(
                lastAdvectBoundaryMassFlux * scale,
                lastAdvectBoundaryMoistureFlux * scale,
                lastAdvectBoundaryThermalFlux * scale);
            budgetLedger.addDissipation(
                lastAdvectDissipationMass * scale,
                lastAdvectDissipationMoisture * scale,
                lastAdvectDissipationThermal * scale);
        }
        diffuse(dt, nx, nz);
        if (audited) inventory = recordDelta(inventory, DeltaCategory.DISSIPATION);
        if (this.surface.enabled) {
            applySurfaceRadiationAndEnergy(dt, dayFraction, forcingTimeSeconds, background, nx, nz);
        }
        if (regime != null) applyClimateRegimeForcing(dt, regime, nx, nz);
        if (audited) inventory = recordDelta(inventory, DeltaCategory.SURFACE);
        applyBoundaryLayer(dt, dayFraction, background, nx, nz);
        if (audited) inventory = recordDelta(inventory, DeltaCategory.SURFACE);
        applyFrontogenesisAndJetLift(dt, forcingTimeSeconds, background, nx, nz);
        if (audited) inventory = recordDelta(inventory, DeltaCategory.SYNOPTIC);
        if (terrain.enabled) {
            applyTerrainEffects(dt, nx, nz);
        }
        if (audited) inventory = recordDelta(inventory, DeltaCategory.SURFACE);
        applyThermalWind(nx, nz);
        if (audited) inventory = recordDelta(inventory, DeltaCategory.SYNOPTIC);
        applyClouds(dt, nx, nz);
        if (audited) inventory = recordDelta(inventory, DeltaCategory.MICROPHYSICS);
        applyPressureRelaxation(dt, forcingTimeSeconds, background, nx, nz);
        if (audited) inventory = recordDelta(inventory, DeltaCategory.SYNOPTIC);
        applyStormFeedback(dt, storms, nx, nz);
        if (audited) inventory = recordDelta(inventory, DeltaCategory.STORM);
        if (microphysics.enabled) {
            applyMicrophysics(dt, nx, nz);
        }
        if (audited) inventory = recordDelta(inventory, DeltaCategory.MICROPHYSICS);
        if (ocean.enabled) {
            applyOceanMemory(dt, forcingTimeSeconds, regime, nx, nz);
        }
        if (audited) inventory = recordDelta(inventory, DeltaCategory.SURFACE);
        if (this.surface.enabled) {
            applySurfaceHydrology(dt, forcingTimeSeconds, nx, nz);
        }
        if (audited) inventory = recordDelta(inventory, DeltaCategory.SURFACE);
        recoverColumns(dt, forcingTimeSeconds, background, nx, nz);
        if (audited) inventory = recordDelta(inventory, DeltaCategory.SYNOPTIC);
        updatePrecipitationProxy(nx, nz);
        if (audited) {
            double[] beforeClamp = computeInventory();
            clampAll(nx, nz);
            double[] afterClamp = computeInventory();
            budgetLedger.addDissipation(
                beforeClamp[0] - afterClamp[0],
                beforeClamp[1] - afterClamp[1],
                beforeClamp[2] - afterClamp[2]);
            budgetLedger.setCurrent(afterClamp[0], afterClamp[1], afterClamp[2]);
        } else {
            clampAll(nx, nz);
        }
        updateCount++;
        stateVersion++;
    }

    private enum DeltaCategory {
        SURFACE,
        MICROPHYSICS,
        STORM,
        SYNOPTIC,
        DISSIPATION
    }

    private double[] recordDelta(double[] before, DeltaCategory category) {
        if (!conservation.enabled || before == null) return before;
        double[] after = computeInventory();
        double deltaMass = after[0] - before[0];
        double deltaMoisture = after[1] - before[1];
        double deltaThermal = after[2] - before[2];
        switch (category) {
            case SURFACE:
                budgetLedger.addSurfaceFlux(deltaMoisture, deltaThermal);
                break;
            case MICROPHYSICS:
                budgetLedger.addMicrophysicsSource(deltaMoisture, deltaThermal);
                break;
            case STORM:
                budgetLedger.addStormHandoff(deltaMoisture, deltaThermal);
                break;
            case SYNOPTIC:
                budgetLedger.addSynopticExchange(deltaMoisture, deltaThermal);
                break;
            case DISSIPATION:
                budgetLedger.addDissipation(-deltaMass, -deltaMoisture, -deltaThermal);
                break;
            default:
                break;
        }
        return after;
    }

    /** Normalized grid inventory: dry-air mass, moisture (vapor/cloud/hydrometeor proxies), thermal energy. */
    private double[] computeInventory() {
        int nx = config.widthCells;
        int nz = config.heightCells;
        double area = config.cellSizeMeters * config.cellSizeMeters;
        double mass = 0.0D;
        double moisture = 0.0D;
        double thermal = 0.0D;
        for (int k = 0; k < LEVELS; k++) {
            double volume = area * LAYER_THICKNESS_M[k];
            for (int j = 0; j < nz; j++) {
                for (int i = 0; i < nx; i++) {
                    int p = point(i, j, k);
                    double cellMass = airMass[p] * volume;
                    mass += cellMass;
                    moisture += cellMass * (humidity01[p] + cloud01[p] + rain01[p] + snow01[p] + graupel01[p]);
                    thermal += cellMass * temperatureC[p];
                }
            }
        }
        double scale = inventoryScale();
        return new double[] { mass * scale, moisture * scale, thermal * scale };
    }

    /** Converts total-domain inventories to normalized mean column inventories per unit cell area. */
    private double inventoryScale() {
        double denominator = config.widthCells * config.heightCells * config.cellSizeMeters * config.cellSizeMeters;
        return denominator > 0.0D ? 1.0D / denominator : 0.0D;
    }

    private void advectConservatively(double dt) {
        int nx = config.widthCells;
        int nz = config.heightCells;
        int points = config.pointCount();
        lastAdvectBoundaryMassFlux = 0.0D;
        lastAdvectBoundaryMoistureFlux = 0.0D;
        lastAdvectBoundaryThermalFlux = 0.0D;
        lastAdvectDissipationMass = 0.0D;
        lastAdvectDissipationMoisture = 0.0D;
        lastAdvectDissipationThermal = 0.0D;

        double maxSpeed = 0.0D;
        double maxW = 0.0D;
        for (int p = 0; p < points; p++) {
            double speed = Math.hypot(windXMps[p], windZMps[p]);
            if (speed > maxSpeed) maxSpeed = speed;
            double w = Math.abs(verticalMps[p]);
            if (w > maxW) maxW = w;
        }
        double cflHorizontal = maxSpeed * dt / config.cellSizeMeters;
        double cflVertical = maxW * dt / 200.0D;
        int substeps = (int) Math.ceil(Math.max(cflHorizontal, cflVertical));
        substeps = Math.max(1, Math.min(config.maxAdvectionSubsteps, substeps));
        double subDt = dt / substeps;

        for (int step = 0; step < substeps; step++) {
            computeConservativeMassFluxes(nx, nz);
            double stepMassBoundary = boundaryMassFlux(nx, nz, subDt);
            lastAdvectBoundaryMassFlux += stepMassBoundary;
            updateConservativeDensity(nx, nz, subDt);
            lastAdvectDissipationMass += accumulateDensityClampLoss(nx, nz);

            double moistureBoundary = 0.0D;
            double thermalBoundary = 0.0D;
            double moistureDissipation = 0.0D;
            double thermalDissipation = 0.0D;

            // Temperature (thermal energy proxy). Boundary flux uses the pre-update boundary donor values.
            thermalBoundary += scalarBoundaryFlux(temperatureC, nx, nz, subDt);
            double[] fieldLoss = advectConservedScalar(temperatureC, MIN_TEMP_C, MAX_TEMP_C, nx, nz, subDt);
            thermalDissipation += fieldLoss[0];

            // Moisture: vapor and condensate proxies share the same mass flux and are checked in two groups so
            // cloud01 + hydrometeors remain consistent with the moisture ledger.
            double maxHydrometeor = Math.max(1.0D, microphysics.maxHydrometeor01);
            moistureBoundary += scalarBoundaryFlux(humidity01, nx, nz, subDt);
            double[] humidityLoss = advectConservedScalar(humidity01, 0.0D, 1.0D, nx, nz, subDt);
            moistureDissipation += humidityLoss[0];
            moistureBoundary += scalarBoundaryFlux(cloud01, nx, nz, subDt);
            double[] cloudLoss = advectConservedScalar(cloud01, 0.0D, 1.0D, nx, nz, subDt);
            moistureDissipation += cloudLoss[0];
            moistureBoundary += scalarBoundaryFlux(rain01, nx, nz, subDt);
            double[] rainLoss = advectConservedScalar(rain01, 0.0D, maxHydrometeor, nx, nz, subDt);
            moistureDissipation += rainLoss[0];
            moistureBoundary += scalarBoundaryFlux(snow01, nx, nz, subDt);
            double[] snowLoss = advectConservedScalar(snow01, 0.0D, maxHydrometeor, nx, nz, subDt);
            moistureDissipation += snowLoss[0];
            moistureBoundary += scalarBoundaryFlux(graupel01, nx, nz, subDt);
            double[] graupelLoss = advectConservedScalar(graupel01, 0.0D, maxHydrometeor, nx, nz, subDt);
            moistureDissipation += graupelLoss[0];
            // Keep derived hydrometeor partition fields bounded and consistent.
            for (int p = 0; p < points; p++) {
                cloudLiquid01[p] = clamp01(cloudLiquid01[p]);
                cloudIce01[p] = clamp01(cloudIce01[p]);
            }

            lastAdvectBoundaryMoistureFlux += moistureBoundary;
            lastAdvectBoundaryThermalFlux += thermalBoundary;
            lastAdvectDissipationMoisture += moistureDissipation;
            lastAdvectDissipationThermal += thermalDissipation;
            copy(airMassNext, airMass);
        }
    }

    private int xFaceIndex(int i, int j, int k, int nz, int nx) {
        return (k * nz + j) * (nx + 1) + i;
    }

    private int zFaceIndex(int i, int j, int k, int nz, int nx) {
        return (k * (nz + 1) + j) * nx + i;
    }

    private int vFaceIndex(int i, int j, int k, int nz, int nx) {
        return (k * nz + j) * nx + i;
    }

    private void computeConservativeMassFluxes(int nx, int nz) {
        double dx = config.cellSizeMeters;
        for (int k = 0; k < LEVELS; k++) {
            double areaX = dx * LAYER_THICKNESS_M[k];
            for (int j = 0; j < nz; j++) {
                for (int i = 0; i <= nx; i++) {
                    int left = Math.max(0, i - 1);
                    int right = Math.min(nx - 1, i);
                    double u = 0.5D * (windXMps[point(left, j, k)] + windXMps[point(right, j, k)]);
                    u = clamp(u, -config.maxWindMps, config.maxWindMps);
                    double rho = u >= 0.0D ? airMass[point(left, j, k)] : airMass[point(right, j, k)];
                    massFluxX[xFaceIndex(i, j, k, nz, nx)] = rho * u * areaX;
                }
            }
            for (int j = 0; j <= nz; j++) {
                for (int i = 0; i < nx; i++) {
                    int south = Math.max(0, j - 1);
                    int north = Math.min(nz - 1, j);
                    double v = 0.5D * (windZMps[point(i, south, k)] + windZMps[point(i, north, k)]);
                    v = clamp(v, -config.maxWindMps, config.maxWindMps);
                    double rho = v >= 0.0D ? airMass[point(i, south, k)] : airMass[point(i, north, k)];
                    massFluxZ[zFaceIndex(i, j, k, nz, nx)] = rho * v * areaX;
                }
            }
        }
        double areaV = dx * dx;
        for (int k = 0; k <= LEVELS; k++) {
            int lower = Math.max(0, k - 1);
            int upper = Math.min(LEVELS - 1, k);
            for (int j = 0; j < nz; j++) {
                for (int i = 0; i < nx; i++) {
                    double w = 0.5D * (verticalMps[point(i, j, lower)] + verticalMps[point(i, j, upper)]);
                    w = clamp(w, -config.maxVerticalMps, config.maxVerticalMps);
                    double rho = w >= 0.0D ? airMass[point(i, j, lower)] : airMass[point(i, j, upper)];
                    massFluxV[vFaceIndex(i, j, k, nz, nx)] = rho * w * areaV;
                }
            }
        }
    }

    private double boundaryMassFlux(int nx, int nz, double subDt) {
        double flux = 0.0D;
        for (int k = 0; k < LEVELS; k++) {
            for (int j = 0; j < nz; j++) {
                flux += massFluxX[xFaceIndex(0, j, k, nz, nx)] - massFluxX[xFaceIndex(nx, j, k, nz, nx)];
            }
            for (int i = 0; i < nx; i++) {
                flux += massFluxZ[zFaceIndex(i, 0, k, nz, nx)] - massFluxZ[zFaceIndex(i, nz, k, nz, nx)];
            }
        }
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                flux += massFluxV[vFaceIndex(i, j, 0, nz, nx)] - massFluxV[vFaceIndex(i, j, LEVELS, nz, nx)];
            }
        }
        return flux * subDt;
    }

    private void updateConservativeDensity(int nx, int nz, double subDt) {
        double area = config.cellSizeMeters * config.cellSizeMeters;
        for (int k = 0; k < LEVELS; k++) {
            double volume = area * LAYER_THICKNESS_M[k];
            for (int j = 0; j < nz; j++) {
                for (int i = 0; i < nx; i++) {
                    int p = point(i, j, k);
                    double div = massFluxX[xFaceIndex(i + 1, j, k, nz, nx)] - massFluxX[xFaceIndex(i, j, k, nz, nx)]
                        + massFluxZ[zFaceIndex(i, j + 1, k, nz, nx)]
                        - massFluxZ[zFaceIndex(i, j, k, nz, nx)]
                        + massFluxV[vFaceIndex(i, j, k + 1, nz, nx)]
                        - massFluxV[vFaceIndex(i, j, k, nz, nx)];
                    double rawCellMass = airMass[p] * volume - subDt * div;
                    advectRawMass[p] = rawCellMass;
                    double minCell = conservation.minNormalizedDensity * volume;
                    double maxCell = conservation.maxNormalizedDensity * volume;
                    double clampedCell = rawCellMass < minCell ? minCell
                        : (rawCellMass > maxCell ? maxCell : rawCellMass);
                    airMassNext[p] = clampedCell / volume;
                }
            }
        }
    }

    private double accumulateDensityClampLoss(int nx, int nz) {
        double area = config.cellSizeMeters * config.cellSizeMeters;
        double loss = 0.0D;
        for (int k = 0; k < LEVELS; k++) {
            double volume = area * LAYER_THICKNESS_M[k];
            for (int j = 0; j < nz; j++) {
                for (int i = 0; i < nx; i++) {
                    int p = point(i, j, k);
                    double clamped = airMassNext[p] * volume;
                    loss += advectRawMass[p] - clamped;
                }
            }
        }
        return loss;
    }

    private double[] advectConservedScalar(double[] field, double minValue, double maxValue, int nx, int nz,
        double subDt) {
        double area = config.cellSizeMeters * config.cellSizeMeters;
        for (int k = 0; k < LEVELS; k++) {
            double volume = area * LAYER_THICKNESS_M[k];
            for (int j = 0; j < nz; j++) {
                for (int i = 0; i < nx; i++) {
                    int p = point(i, j, k);
                    double cellMq = airMass[p] * volume * field[p];
                    double div = 0.0D;
                    double f = massFluxX[xFaceIndex(i + 1, j, k, nz, nx)];
                    double qDonor = f >= 0.0D ? field[point(i, j, k)] : field[point(Math.min(nx - 1, i + 1), j, k)];
                    div += f * qDonor;
                    f = massFluxX[xFaceIndex(i, j, k, nz, nx)];
                    qDonor = f >= 0.0D ? field[point(Math.max(0, i - 1), j, k)] : field[point(i, j, k)];
                    div -= f * qDonor;
                    f = massFluxZ[zFaceIndex(i, j + 1, k, nz, nx)];
                    qDonor = f >= 0.0D ? field[point(i, j, k)] : field[point(i, Math.min(nz - 1, j + 1), k)];
                    div += f * qDonor;
                    f = massFluxZ[zFaceIndex(i, j, k, nz, nx)];
                    qDonor = f >= 0.0D ? field[point(i, Math.max(0, j - 1), k)] : field[point(i, j, k)];
                    div -= f * qDonor;
                    f = massFluxV[vFaceIndex(i, j, k + 1, nz, nx)];
                    qDonor = f >= 0.0D ? field[point(i, j, k)] : field[point(i, j, Math.min(LEVELS - 1, k + 1))];
                    div += f * qDonor;
                    f = massFluxV[vFaceIndex(i, j, k, nz, nx)];
                    qDonor = f >= 0.0D ? field[point(i, j, Math.max(0, k - 1))] : field[point(i, j, k)];
                    div -= f * qDonor;
                    double rawMq = cellMq - subDt * div;
                    double rawCellMass = advectRawMass[p];
                    double rawQ = rawCellMass > 1.0E-12D ? rawMq / rawCellMass : 0.0D;
                    if (!Double.isFinite(rawQ)) rawQ = 0.0D;
                    pressureNext[p] = rawMq;
                    advectScalarNext[p] = clamp(rawQ, minValue, maxValue);
                }
            }
        }
        double dissipation = 0.0D;
        for (int k = 0; k < LEVELS; k++) {
            double volume = area * LAYER_THICKNESS_M[k];
            for (int j = 0; j < nz; j++) {
                for (int i = 0; i < nx; i++) {
                    int p = point(i, j, k);
                    double finalMq = airMassNext[p] * volume * advectScalarNext[p];
                    dissipation += pressureNext[p] - finalMq;
                    field[p] = advectScalarNext[p];
                }
            }
        }
        return new double[] { dissipation };
    }

    private double scalarBoundaryFlux(double[] field, int nx, int nz, double subDt) {
        double flux = 0.0D;
        for (int k = 0; k < LEVELS; k++) {
            for (int j = 0; j < nz; j++) {
                double west = massFluxX[xFaceIndex(0, j, k, nz, nx)];
                double east = massFluxX[xFaceIndex(nx, j, k, nz, nx)];
                flux += (west >= 0.0D ? west * field[point(0, j, k)] : west * field[point(0, j, k)])
                    - (east >= 0.0D ? east * field[point(nx - 1, j, k)] : east * field[point(nx - 1, j, k)]);
            }
            for (int i = 0; i < nx; i++) {
                double south = massFluxZ[zFaceIndex(i, 0, k, nz, nx)];
                double north = massFluxZ[zFaceIndex(i, nz, k, nz, nx)];
                flux += south * field[point(i, 0, k)] - north * field[point(i, nz - 1, k)];
            }
        }
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                double bottom = massFluxV[vFaceIndex(i, j, 0, nz, nx)];
                double top = massFluxV[vFaceIndex(i, j, LEVELS, nz, nx)];
                flux += bottom * field[point(i, j, 0)] - top * field[point(i, j, LEVELS - 1)];
            }
        }
        return flux * subDt;
    }

    private void advect(double dt) {
        int nx = config.widthCells;
        int nz = config.heightCells;
        int points = config.pointCount();
        double maxSpeed = 0.0D;
        double maxW = 0.0D;
        for (int p = 0; p < points; p++) {
            double speed = Math.hypot(windXMps[p], windZMps[p]);
            if (speed > maxSpeed) maxSpeed = speed;
            double w = Math.abs(verticalMps[p]);
            if (w > maxW) maxW = w;
        }
        double minSpacing = 200.0D;
        double cflHorizontal = maxSpeed * dt / config.cellSizeMeters;
        double cflVertical = maxW * dt / minSpacing;
        int substeps = (int) Math.ceil(Math.max(cflHorizontal, cflVertical));
        substeps = Math.max(1, Math.min(config.maxAdvectionSubsteps, substeps));
        double subDt = dt / substeps;
        for (int step = 0; step < substeps; step++) {
            // Horizontal semi-Lagrangian transport, CFL-limited per substep.
            for (int k = 0; k < LEVELS; k++) {
                for (int j = 0; j < nz; j++) {
                    for (int i = 0; i < nx; i++) {
                        int p = point(i, j, k);
                        double u = clamp(windXMps[p], -config.maxWindMps, config.maxWindMps);
                        double v = clamp(windZMps[p], -config.maxWindMps, config.maxWindMps);
                        double dx = clamp(u * subDt, -config.cellSizeMeters * 0.9D, config.cellSizeMeters * 0.9D);
                        double dz = clamp(v * subDt, -config.cellSizeMeters * 0.9D, config.cellSizeMeters * 0.9D);
                        double gridX = i - dx / config.cellSizeMeters;
                        double gridZ = j - dz / config.cellSizeMeters;
                        tempNext[p] = sampleLevel(temperatureC, gridX, gridZ, k);
                        humidityNext[p] = sampleLevel(humidity01, gridX, gridZ, k);
                        pressureNext[p] = sampleLevel(pressurePerturbHpa, gridX, gridZ, k);
                        windXNext[p] = sampleLevel(windXMps, gridX, gridZ, k);
                        windZNext[p] = sampleLevel(windZMps, gridX, gridZ, k);
                        verticalNext[p] = sampleLevel(verticalMps, gridX, gridZ, k) * 0.98D;
                        cloudNext[p] = sampleLevel(cloud01, gridX, gridZ, k);
                    }
                }
            }
            copy(tempNext, temperatureC);
            copy(humidityNext, humidity01);
            copy(pressureNext, pressurePerturbHpa);
            copy(windXNext, windXMps);
            copy(windZNext, windZMps);
            copy(verticalNext, verticalMps);
            copy(cloudNext, cloud01);

            // Simple vertical semi-Lagrangian transport of scalars within each column.
            verticalAdvect(temperatureC, tempNext, subDt);
            copy(tempNext, temperatureC);
            verticalAdvect(humidity01, humidityNext, subDt);
            copy(humidityNext, humidity01);
            verticalAdvect(cloud01, cloudNext, subDt);
            copy(cloudNext, cloud01);
        }
    }

    private void verticalAdvect(double[] field, double[] output, double dt) {
        int nx = config.widthCells;
        int nz = config.heightCells;
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    double w = clamp(verticalMps[p], -config.maxVerticalMps, config.maxVerticalMps);
                    double sourceHeight = HEIGHTS[k] - w * dt;
                    output[p] = sampleVertical(field, i, j, sourceHeight);
                }
            }
        }
    }

    private double sampleVertical(double[] field, int i, int j, double heightMeters) {
        double h = clamp(heightMeters, 0.0D, MAX_HEIGHT_METERS);
        if (h <= HEIGHTS[0]) return field[point(i, j, 0)];
        for (int k = 1; k < LEVELS; k++) {
            if (h <= HEIGHTS[k]) {
                double span = HEIGHTS[k] - HEIGHTS[k - 1];
                double t = span <= 1.0E-9D ? 0.0D : (h - HEIGHTS[k - 1]) / span;
                double lower = field[point(i, j, k - 1)];
                double upper = field[point(i, j, k)];
                return lower + (upper - lower) * t;
            }
        }
        return field[point(i, j, LEVELS - 1)];
    }

    private void diffuse(double dt, int nx, int nz) {
        if (config.diffusionM2PerSec <= 0.0D) return;
        double factor = Math.min(0.2D, config.diffusionM2PerSec * dt / (config.cellSizeMeters * config.cellSizeMeters));
        if (factor <= 0.0D) return;
        diffuseField(temperatureC, tempNext, factor, nx, nz);
        copy(tempNext, temperatureC);
        diffuseField(humidity01, humidityNext, factor, nx, nz);
        copy(humidityNext, humidity01);
    }

    private void diffuseField(double[] field, double[] output, double factor, int nx, int nz) {
        for (int k = 0; k < LEVELS; k++) {
            for (int j = 0; j < nz; j++) {
                for (int i = 0; i < nx; i++) {
                    int p = point(i, j, k);
                    int west = point(Math.max(0, i - 1), j, k);
                    int east = point(Math.min(nx - 1, i + 1), j, k);
                    int south = point(i, Math.max(0, j - 1), k);
                    int north = point(i, Math.min(nz - 1, j + 1), k);
                    double average = (field[west] + field[east] + field[south] + field[north]) * 0.25D;
                    output[p] = field[p] + (average - field[p]) * factor;
                }
            }
        }
    }

    private SurfaceType surfaceTypeOf(int ordinal) {
        SurfaceType[] types = SurfaceType.values();
        if (ordinal < 0 || ordinal >= types.length) return SurfaceType.LAND;
        return types[ordinal];
    }

    private double cloudAverageAtColumn(int i, int j) {
        return clamp01((cloud01[point(i, j, 0)] + cloud01[point(i, j, 1)] + cloud01[point(i, j, 2)]) / 3.0D);
    }

    private void applySurfaceRadiationAndEnergy(double dt, double dayFraction, double forcingTime,
        GridBackground background, int nx, int nz) {
        double latitudeRad = Math.toRadians(this.surface.latitudeDegrees);
        double yearFraction = clamp01(finiteOrZero(background.yearFraction(forcingTime)));
        double declination = Math.toRadians(this.surface.axialTiltDegrees) * Math.sin(yearFraction * Math.PI * 2.0D);
        double hourAngle = (clamp01(dayFraction) - 0.25D) * Math.PI * 2.0D;
        double sinAltitude = Math.sin(latitudeRad) * Math.sin(declination)
            + Math.cos(latitudeRad) * Math.cos(declination) * Math.cos(hourAngle);
        double solarFactor = clamp(sinAltitude, 0.0D, 1.0D);
        double dtHours = dt / 3600.0D;
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                int surfacePoint = point(i, j, 0);
                SurfaceType type = surfaceTypeOf(surfaceTypeOrdinal[col]);
                double cloud = cloudAverageAtColumn(i, j);
                double albedo = clamp01(surfaceAlbedo01[col]);
                double absorbed = clamp(
                    this.surface.solarConstantWm2 * this.surface.clearSkyTransmissivity
                        * solarFactor
                        * (1.0D - this.surface.cloudShadingFraction * cloud)
                        * (1.0D - albedo),
                    0.0D,
                    MAX_RADIATION_WM2);
                double longwave = clamp(
                    this.surface.longwaveCoolingWm2 * (1.0D - this.surface.cloudLongwaveReduction * cloud),
                    0.0D,
                    MAX_RADIATION_WM2);
                double net = clamp(absorbed - longwave, -MAX_RADIATION_WM2, MAX_RADIATION_WM2);
                double moistureAvailability = type.moistureAvailability;
                if (type != SurfaceType.WATER && type != SurfaceType.ICE) {
                    moistureAvailability *= clamp01(0.25D + 0.75D * rootZoneMoisture01[col]);
                }
                double latent = net > 0.0D
                    ? clamp(net * this.surface.latentFraction * moistureAvailability, 0.0D, MAX_RADIATION_WM2)
                    : 0.0D;
                double sensible = clamp(net * this.surface.sensibleFraction, -MAX_RADIATION_WM2, MAX_RADIATION_WM2);
                double heatCapacity = this.surface.heatCapacityFactor(type);
                double deltaT = net * this.surface.thermalResponseCPerHourPerWm2 * dtHours / heatCapacity;
                temperatureC[surfacePoint] = clamp(temperatureC[surfacePoint] + deltaT, MIN_TEMP_C, MAX_TEMP_C);
                absorbedSolarWm2[col] = absorbed;
                longwaveLossWm2[col] = longwave;
                netRadiationWm2[col] = net;
                sensibleHeatFluxWm2[col] = sensible;
                latentHeatFluxWm2[col] = latent;
                double evap = clamp01(latent / 300.0D) * this.surface.evapotranspirationRatePerHour * dtHours;
                if (evap > 0.0D) {
                    if (type != SurfaceType.WATER) {
                        surfaceMoisture01[col] = clamp01(surfaceMoisture01[col] - evap * 0.5D);
                        rootZoneMoisture01[col] = clamp01(
                            rootZoneMoisture01[col] - evap * (type == SurfaceType.VEGETATION ? 0.3D : 0.1D));
                    }
                    humidity01[surfacePoint] = clamp01(humidity01[surfacePoint] + evap * 0.1D);
                }
            }
        }
        if (this.surface.windBreezeGainMpsPerK > 0.0D) {
            double breezeScale = this.surface.windBreezeGainMpsPerK * dt / 300.0D;
            for (int j = 0; j < nz; j++) {
                for (int i = 0; i < nx; i++) {
                    int west = column(Math.max(0, i - 1), j);
                    int east = column(Math.min(nx - 1, i + 1), j);
                    int south = column(i, Math.max(0, j - 1));
                    int north = column(i, Math.min(nz - 1, j + 1));
                    double dTdx = (temperatureC[point(Math.min(nx - 1, i + 1), j, 0)]
                        - temperatureC[point(Math.max(0, i - 1), j, 0)]) * 0.5D;
                    double dTdz = (temperatureC[point(i, Math.min(nz - 1, j + 1), 0)]
                        - temperatureC[point(i, Math.max(0, j - 1), 0)]) * 0.5D;
                    double du = clamp(dTdx * breezeScale, -2.0D, 2.0D);
                    double dv = clamp(dTdz * breezeScale, -2.0D, 2.0D);
                    for (int k = 0; k < 2; k++) {
                        int p = point(i, j, k);
                        windXMps[p] = clamp(windXMps[p] + du, -config.maxWindMps, config.maxWindMps);
                        windZMps[p] = clamp(windZMps[p] + dv, -config.maxWindMps, config.maxWindMps);
                        clampWind(p);
                    }
                }
            }
        }
    }

    private void applyTerrainEffects(double dt, int nx, int nz) {
        updateTerrainSlope(nx, nz);
        double dryingBlend = Math.min(1.0D, dt / 600.0D);
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                double west = elevationMeters[column(Math.max(0, i - 1), j)];
                double east = elevationMeters[column(Math.min(nx - 1, i + 1), j)];
                double south = elevationMeters[column(i, Math.max(0, j - 1))];
                double north = elevationMeters[column(i, Math.min(nz - 1, j + 1))];
                double dElevDx = (east - west) / (2.0D * config.cellSizeMeters);
                double dElevDz = (north - south) / (2.0D * config.cellSizeMeters);
                double gradient = Math.hypot(dElevDx, dElevDz);
                if (gradient <= 1.0E-12D) {
                    orographicLift01[col] = 0.0D;
                    rainShadow01[col] = 0.0D;
                    terrainBlocking01[col] = 0.0D;
                    continue;
                }
                double gx = dElevDx / gradient;
                double gz = dElevDz / gradient;
                int p0 = point(i, j, 0);
                int steeringPoint = point(i, j, 3);
                // Use the 1 km steering flow for orographic forcing; near-surface blocking below adjusts low levels
                // separately instead of decaying the same flow that drives the lift diagnostic.
                double u = windXMps[steeringPoint];
                double v = windZMps[steeringPoint];
                double upslope = u * gx + v * gz;
                double up01 = clamp01(upslope / terrain.orographicWindScaleMps);
                double down01 = clamp01(-upslope / terrain.orographicWindScaleMps);
                double orographic = clamp01(up01 * terrain.orographicLiftGain);
                double rainShadow = clamp01(down01 * terrain.rainShadowDryingGain);
                orographicLift01[col] = orographic;
                rainShadow01[col] = rainShadow;
                double block = clamp01(terrain.blockingStrength * clamp01(gradient * 4.0D));
                terrainBlocking01[col] = block;
                double contourX = -gz;
                double contourZ = gx;
                double steeringWeight = clamp01(terrain.terrainSteeringWeight);
                for (int k = 0; k < 3; k++) {
                    int p = point(i, j, k);
                    double uk = windXMps[p];
                    double vk = windZMps[p];
                    double oldUphill = uk * gx + vk * gz;
                    double contour = uk * contourX + vk * contourZ;
                    double newUphill = oldUphill > 0.0D ? oldUphill * (1.0D - block) : oldUphill;
                    double removed = Math.max(0.0D, oldUphill - newUphill);
                    double direction = contour >= 0.0D ? 1.0D : -1.0D;
                    double newContour = contour + removed * steeringWeight * direction;
                    uk = newUphill * gx + newContour * contourX;
                    vk = newUphill * gz + newContour * contourZ;
                    // Deflecting removed momentum into the contour component must never increase total wind speed.
                    double originalSpeed = Math.hypot(windXMps[p], windZMps[p]);
                    double steeredSpeed = Math.hypot(uk, vk);
                    if (steeredSpeed > originalSpeed && steeredSpeed > 1.0E-12D) {
                        double scale = originalSpeed / steeredSpeed;
                        uk *= scale;
                        vk *= scale;
                    }
                    windXMps[p] = clamp(uk, -config.maxWindMps, config.maxWindMps);
                    windZMps[p] = clamp(vk, -config.maxWindMps, config.maxWindMps);
                    clampWind(p);
                }
                frontLift01[col] = clamp01(frontLift01[col] + orographic - 0.5D * rainShadow);
                if (rainShadow > 0.0D) {
                    humidity01[p0] = clamp01(humidity01[p0] - rainShadow * dryingBlend * 0.08D);
                }
            }
        }
    }

    private void applySurfaceHydrology(double dt, double forcingTime, int nx, int nz) {
        double dtHours = dt / 3600.0D;
        double relax = Math.min(1.0D, dt / config.moistureRelaxSeconds);
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                int surfacePoint = point(i, j, 0);
                SurfaceType type = surfaceTypeOf(surfaceTypeOrdinal[col]);
                double temp = temperatureC[surfacePoint];
                double freezeThreshold = microphysics.enabled ? microphysics.freezingLevelC : 0.0D;
                double snow = clamp(snowDepthMeters[col], 0.0D, MAX_SNOW_DEPTH_M);
                double surfaceMoisture = clamp01(surfaceMoisture01[col]);
                double rootMoisture = clamp01(rootZoneMoisture01[col]);
                if (type == SurfaceType.WATER) {
                    surfaceMoisture = 1.0D;
                    rootMoisture = 1.0D;
                    snow = 0.0D;
                } else {
                    if (snow > 0.0D && temp > freezeThreshold) {
                        double melt = Math.min(
                            snow,
                            this.surface.snowMeltMetersPerSecond
                                * Math.max(0.1D, temp / this.surface.snowMeltTempScaleC)
                                * dt);
                        snow -= melt;
                        surfaceMoisture = clamp01(surfaceMoisture + melt * 2.0D);
                    }
                    if (temp <= freezeThreshold && surfaceMoisture > 0.01D) {
                        double freeze = Math
                            .min(surfaceMoisture, this.surface.freezeMoisturePerHour * dtHours * surfaceMoisture);
                        surfaceMoisture = clamp01(surfaceMoisture - freeze);
                        snow = clamp(snow + freeze * this.surface.snowFullDepthMeters * 2.0D, 0.0D, MAX_SNOW_DEPTH_M);
                    }
                    double excess = surfaceMoisture - this.surface.fieldCapacity01;
                    if (excess > 0.0D) {
                        double runoff = Math.min(
                            excess,
                            excess * clamp01(this.surface.runoffRatePerHour * dtHours) + 0.0005D * dtHours);
                        surfaceMoisture -= runoff;
                        rootMoisture = clamp01(rootMoisture + runoff * 0.25D);
                    }
                    double exchange = this.surface.rootZoneExchangePerHour * dtHours * (surfaceMoisture - rootMoisture);
                    surfaceMoisture = clamp01(surfaceMoisture - exchange);
                    rootMoisture = clamp01(rootMoisture + exchange);
                    double baseMoisture = type.baseMoisture01;
                    surfaceMoisture = clamp01(surfaceMoisture + (baseMoisture - surfaceMoisture) * relax * 0.05D);
                    rootMoisture = clamp01(rootMoisture + (baseMoisture - rootMoisture) * relax * 0.03D);
                }
                surfaceMoisture01[col] = surfaceMoisture;
                rootZoneMoisture01[col] = rootMoisture;
                snowDepthMeters[col] = snow;
                double snowCover = clamp01(snow / this.surface.snowFullDepthMeters);
                snowAlbedo01[col] = clamp01(0.55D + 0.3D * snowCover);
                surfaceAlbedo01[col] = clamp01(
                    type.baseAlbedo + (this.surface.snowAlbedoMax - type.baseAlbedo) * snowCover);
            }
        }
        if (hydrology.enabled) applyBoundedHydrology(dt, nx, nz);
    }

    private void applyClimateRegimeForcing(double dt,
        com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeModel.Envelope regime, int nx, int nz) {
        if (regime == null) return;
        this.lastRegimeEnsoIndex = clamp(regime.ensoIndex, -1.0D, 1.0D);
        this.lastRegimeNaoIndex = clamp(regime.naoIndex, -1.0D, 1.0D);
        this.lastRegimeMonsoonIndex = clamp01(regime.monsoonIndex);
        this.lastRegimeBlocking01 = clamp01(regime.blocking01);
        this.lastRegimeJetRegimeIndex = clamp(regime.jetRegimeIndex, -1.0D, 1.0D);
        this.lastRegimeJetSpeedFactor = clamp(regime.jetSpeedFactor, 0.45D, 1.60D);
        this.lastRegimeStormTrackShiftX = clamp(regime.stormTrackShiftX, -1.0D, 1.0D);
        this.lastRegimeStormTrackShiftZ = clamp(regime.stormTrackShiftZ, -1.0D, 1.0D);
        this.lastRegimeWetDryIndex = clamp(regime.wetDryIndex, -1.0D, 1.0D);
        this.lastRegimeTemperatureAnomalyC = clamp(regime.temperatureAnomalyC, -8.0D, 8.0D);
        this.lastRegimeMoistureAnomaly01 = clamp(regime.moistureAnomaly01, -1.0D, 1.0D);
        this.lastRegimeStormFrequencyMultiplier = clamp(regime.stormFrequencyMultiplier, 0.25D, 2.0D);
        double dtHours = Math.min(1.0D, dt / 3600.0D);
        double tempStep = clamp(this.lastRegimeTemperatureAnomalyC * 0.015D * dtHours, -0.05D, 0.05D);
        double moistStep = clamp(this.lastRegimeMoistureAnomaly01 * 0.02D * dtHours, -0.05D, 0.05D);
        double windStep = clamp(
            (0.12D * this.lastRegimeNaoIndex + 0.10D * this.lastRegimeJetRegimeIndex
                - 0.08D * this.lastRegimeBlocking01) * dtHours,
            -0.15D,
            0.15D);
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                if (this.surface.enabled) {
                    surfaceMoisture01[col] = clamp01(surfaceMoisture01[col] + moistStep * 0.5D);
                    rootZoneMoisture01[col] = clamp01(rootZoneMoisture01[col] + moistStep * 0.35D);
                }
                int p0 = point(i, j, 0);
                temperatureC[p0] = clamp(temperatureC[p0] + tempStep, MIN_TEMP_C, MAX_TEMP_C);
                humidity01[p0] = clamp01(humidity01[p0] + moistStep * 0.4D);
                for (int k = 0; k < 3; k++) {
                    int p = point(i, j, k);
                    windXMps[p] = clamp(windXMps[p] + windStep, -config.maxWindMps, config.maxWindMps);
                    clampWind(p);
                }
            }
        }
    }

    private void applyOceanMemory(double dt, double forcingTime,
        com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeModel.Envelope regime, int nx, int nz) {
        double dtHours = Math.min(1.0D, dt / 3600.0D);
        double period = Math.max(2.0D, ocean.currentPeriodDays) * 86400.0D;
        double timePhase = Math.PI * 2.0D * forcingTime / period;
        double layerScale = clamp(50.0D / Math.max(5.0D, ocean.mixedLayerDepthMeters), 0.25D, 2.0D);
        double relax = clamp01(dtHours * ocean.sstRelaxPerHour * layerScale * 2.0D);
        double[] sstNext = oceanSstAnomalyC.clone();
        double enso = regime == null ? 0.0D : clamp(regime.ensoIndex, -1.0D, 1.0D);
        double nao = regime == null ? 0.0D : clamp(regime.naoIndex, -1.0D, 1.0D);
        double wetDry = regime == null ? 0.0D : clamp(regime.wetDryIndex, -1.0D, 1.0D);
        double monsoon = regime == null ? 0.0D : clamp01(regime.monsoonIndex);
        int radiusCells = Math.max(
            1,
            Math.min(4, (int) Math.ceil(ocean.recyclingDistanceMeters / Math.max(1.0D, config.cellSizeMeters))));
        double maxSst = Math.max(0.05D, ocean.maxSstAnomalyC);
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                double x = cellCenterX(i);
                double z = cellCenterZ(j);
                SurfaceType type = surfaceTypeOf(surfaceTypeOrdinal[col]);
                if (type == SurfaceType.WATER) {
                    double cellPhase = Math.sin(x * 0.0017D + z * 0.0013D + climateSeed * 0.00071D);
                    double target = clamp(
                        ocean.sstSeedAmplitudeC
                            * (0.65D * Math.sin(timePhase + cellPhase)
                                + 0.35D * Math.sin(2.0D * timePhase + cellPhase * 0.5D))
                            + maxSst * (0.35D * enso + 0.20D * nao + 0.15D * wetDry),
                        -maxSst,
                        maxSst);
                    double sst = clamp(
                        oceanSstAnomalyC[col] + (target - oceanSstAnomalyC[col]) * relax,
                        -maxSst,
                        maxSst);
                    double currentX = clamp(
                        ocean.currentSpeedMps
                            * (Math.sin(timePhase + cellPhase * 0.8D) + ocean.currentMeanderGain * nao),
                        -ocean.maxCurrentMps,
                        ocean.maxCurrentMps);
                    double currentZ = clamp(
                        ocean.currentSpeedMps
                            * (Math.cos(timePhase * 0.7D + cellPhase * 1.1D) + ocean.currentMeanderGain * enso),
                        -ocean.maxCurrentMps,
                        ocean.maxCurrentMps);
                    double currentMagnitude = Math.hypot(currentX, currentZ);
                    if (currentMagnitude > ocean.maxCurrentMps && currentMagnitude > 1.0E-12D) {
                        double scale = ocean.maxCurrentMps / currentMagnitude;
                        currentX *= scale;
                        currentZ *= scale;
                    }
                    double westSst = waterSstOrZero(i - 1, j, nx, nz);
                    double eastSst = waterSstOrZero(i + 1, j, nx, nz);
                    double southSst = waterSstOrZero(i, j - 1, nx, nz);
                    double northSst = waterSstOrZero(i, j + 1, nx, nz);
                    double heatFlux = clamp(
                        ocean.heatTransportGain * (currentX * (eastSst - westSst) + currentZ * (northSst - southSst))
                            * 0.5D,
                        -1.0D,
                        1.0D);
                    sstNext[col] = clamp(sst + heatFlux * dtHours * 0.05D, -maxSst, maxSst);
                    oceanCurrentXMps[col] = currentX;
                    oceanCurrentZMps[col] = currentZ;
                    oceanHeatTransport01[col] = heatFlux;
                    landOceanRecycling01[col] = 0.0D;
                    if (this.surface.enabled) {
                        int p0 = point(i, j, 0);
                        double alpha = clamp01(dt / 3600.0D * 0.5D);
                        temperatureC[p0] = clamp(
                            temperatureC[p0] + (sstNext[col] * 0.15D + heatFlux * 0.05D) * alpha,
                            MIN_TEMP_C,
                            MAX_TEMP_C);
                        humidity01[p0] = clamp01(humidity01[p0] + (sstNext[col] * 0.01D + heatFlux * 0.02D) * alpha);
                    }
                } else if (type == SurfaceType.LAND || type == SurfaceType.VEGETATION) {
                    int waterCount = 0;
                    int totalCount = 0;
                    double sstSum = 0.0D;
                    for (int dz = -radiusCells; dz <= radiusCells; dz++) {
                        int jj = j + dz;
                        if (jj < 0 || jj >= nz) continue;
                        for (int di = -radiusCells; di <= radiusCells; di++) {
                            int ii = i + di;
                            if (ii < 0 || ii >= nx || (di == 0 && dz == 0)) continue;
                            if (di * di + dz * dz > radiusCells * radiusCells) continue;
                            int other = column(ii, jj);
                            totalCount++;
                            if (surfaceTypeOf(surfaceTypeOrdinal[other]) == SurfaceType.WATER) {
                                waterCount++;
                                sstSum += oceanSstAnomalyC[other];
                            }
                        }
                    }
                    double waterFraction = totalCount == 0 ? 0.0D : (double) waterCount / (double) totalCount;
                    double sstAvg = waterCount == 0 ? 0.0D : sstSum / (double) waterCount;
                    double recycling = clamp(
                        ocean.recyclingGain * waterFraction
                            * (0.75D + 0.25D * monsoon)
                            * (1.0D + clamp(sstAvg / Math.max(0.05D, maxSst), -1.0D, 1.0D) * 0.25D),
                        0.0D,
                        ocean.maxRecycling01);
                    oceanHeatTransport01[col] = 0.0D;
                    oceanCurrentXMps[col] = 0.0D;
                    oceanCurrentZMps[col] = 0.0D;
                    landOceanRecycling01[col] = recycling;
                    if (this.surface.enabled && recycling > 0.0D) {
                        double add = Math.min(
                            ocean.maxRecycling01 - surfaceMoisture01[col] < 0.0D ? 0.0D
                                : ocean.recyclingMoisturePerSecond * recycling * dt,
                            ocean.maxRecycling01);
                        if (add > 0.0D) {
                            surfaceMoisture01[col] = clamp01(surfaceMoisture01[col] + add);
                            rootZoneMoisture01[col] = clamp01(rootZoneMoisture01[col] + add * 0.5D);
                            humidity01[point(i, j, 0)] = clamp01(humidity01[point(i, j, 0)] + add * 0.5D);
                            oceanRecycledMoistureTotal01 += add;
                        }
                    }
                } else {
                    oceanCurrentXMps[col] = 0.0D;
                    oceanCurrentZMps[col] = 0.0D;
                    oceanHeatTransport01[col] = 0.0D;
                    landOceanRecycling01[col] = 0.0D;
                    sstNext[col] = 0.0D;
                }
            }
        }
        System.arraycopy(sstNext, 0, oceanSstAnomalyC, 0, oceanSstAnomalyC.length);
    }

    private double waterSstOrZero(int i, int j, int nx, int nz) {
        if (i < 0 || i >= nx || j < 0 || j >= nz) return 0.0D;
        int col = column(i, j);
        return surfaceTypeOf(surfaceTypeOrdinal[col]) == SurfaceType.WATER ? oceanSstAnomalyC[col] : 0.0D;
    }

    private void applyBoundedHydrology(double dt, int nx, int nz) {
        double dtHours = Math.min(1.0D, dt / 3600.0D);
        int columns = nx * nz;
        double[] surfaceNext = surfaceMoisture01.clone();
        double[] rootNext = rootZoneMoisture01.clone();
        double[] runoffNow = new double[columns];
        double[] riverAccum = new double[columns];
        double lateralTotal = 0.0D;
        double routedTotal = 0.0D;
        double floodTotal = 0.0D;
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                SurfaceType type = surfaceTypeOf(surfaceTypeOrdinal[col]);
                if (type == SurfaceType.WATER) {
                    runoff01[col] = 0.0D;
                    riverFlow01[col] = 0.0D;
                    floodStorage01[col] = 0.0D;
                    wetSpellSeconds[col] = 0.0D;
                    drySpellSeconds[col] = 0.0D;
                    wetDryMemory01[col] = 0.0D;
                    continue;
                }
                double precipInput = clamp01(
                    Math.max(surfaceRainRate01[col], precipitationFlux01[col]) + 0.25D * precipitationProxy01[col]);
                double excess = Math.max(0.0D, surfaceMoisture01[col] - this.surface.fieldCapacity01);
                double runoff = clamp01(
                    hydrology.runoffFraction
                        * (excess * 1.5D + precipInput * 0.5D + clamp01(landOceanRecycling01[col]) * 0.1D)
                        * (0.80D + 0.20D * (1.0D + clamp(wetDryMemory01[col], -1.0D, 1.0D))));
                runoffNow[col] = runoff;
                runoff01[col] = runoff;
                surfaceNext[col] = clamp01(surfaceNext[col] - Math.min(excess, runoff * 0.25D));
                rootNext[col] = clamp01(rootNext[col] + runoff * 0.10D);
                double myMoisture = Math.max(surfaceMoisture01[col], rootZoneMoisture01[col]);
                int[] nis = { i - 1, i + 1, i, i };
                int[] njs = { j, j, j - 1, j + 1 };
                int lowestCol = -1;
                double lowestElevation = elevationMeters[col];
                for (int neighbor = 0; neighbor < 4; neighbor++) {
                    int ni = nis[neighbor];
                    int nj = njs[neighbor];
                    if (ni < 0 || ni >= nx || nj < 0 || nj >= nz) continue;
                    int ncol = column(ni, nj);
                    SurfaceType ntype = surfaceTypeOf(surfaceTypeOrdinal[ncol]);
                    if (ntype == SurfaceType.WATER) continue;
                    if (elevationMeters[ncol] < lowestElevation) {
                        lowestElevation = elevationMeters[ncol];
                        lowestCol = ncol;
                    }
                    double otherMoisture = Math.max(surfaceMoisture01[ncol], rootZoneMoisture01[ncol]);
                    if (myMoisture > otherMoisture) {
                        double downgradient = 1.0D + this.hydrology.riverRoutingGain
                            * clamp01((elevationMeters[col] - elevationMeters[ncol]) / 5.0D);
                        double transfer = Math.min(
                            0.05D,
                            this.hydrology.lateralTransportPerHour * dtHours
                                * 0.25D
                                * (myMoisture - otherMoisture)
                                * downgradient);
                        if (transfer > 0.0D) {
                            surfaceNext[col] = clamp01(surfaceNext[col] - transfer);
                            surfaceNext[ncol] = clamp01(surfaceNext[ncol] + transfer);
                            lateralTotal += transfer;
                        }
                    }
                }
                double ownRunoff = runoff * (0.5D + 0.5D * clamp01(this.hydrology.riverRoutingGain));
                if (lowestCol >= 0) {
                    double routed = Math.min(0.5D, ownRunoff * clamp01(0.5D + this.hydrology.riverRoutingGain * 0.5D));
                    riverAccum[col] += ownRunoff - routed;
                    riverAccum[lowestCol] += routed;
                } else {
                    riverAccum[col] += ownRunoff;
                }
            }
        }
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                SurfaceType type = surfaceTypeOf(surfaceTypeOrdinal[col]);
                if (type == SurfaceType.WATER) continue;
                double river = clamp01(riverAccum[col]);
                double flood = clamp(floodStorage01[col], 0.0D, 1.0D);
                double spill = Math.max(0.0D, river - this.hydrology.floodThreshold01)
                    * clamp01(this.hydrology.floodSpillPerHour * Math.max(dtHours, 1.0D / 60.0D));
                if (spill > 0.0D) {
                    flood = clamp01(flood + spill);
                    surfaceNext[col] = clamp01(surfaceNext[col] + spill * 0.5D);
                    floodTotal += spill;
                }
                flood = clamp01(flood - this.hydrology.floodDrainPerHour * dtHours);
                if (flood > 0.0D) {
                    double drain = Math.min(flood, 0.02D * dtHours + 0.001D);
                    flood -= drain;
                    surfaceNext[col] = clamp01(surfaceNext[col] + drain);
                }
                surfaceMoisture01[col] = clamp01(surfaceNext[col]);
                rootZoneMoisture01[col] = clamp01(rootNext[col]);
                riverFlow01[col] = river;
                floodStorage01[col] = flood;
                double wetness = 0.5D * surfaceMoisture01[col] + 0.5D * rootZoneMoisture01[col];
                double targetMemory = 0.0D;
                if (wetness >= this.hydrology.wetThreshold01) {
                    wetSpellSeconds[col] = Math.min(this.hydrology.maxSpellSeconds, wetSpellSeconds[col] + dt);
                    drySpellSeconds[col] = Math
                        .max(0.0D, drySpellSeconds[col] - dt * this.hydrology.spellMemoryPerHour);
                    targetMemory = 1.0D;
                } else if (wetness <= this.hydrology.dryThreshold01) {
                    drySpellSeconds[col] = Math.min(this.hydrology.maxSpellSeconds, drySpellSeconds[col] + dt);
                    wetSpellSeconds[col] = Math
                        .max(0.0D, wetSpellSeconds[col] - dt * this.hydrology.spellMemoryPerHour);
                    targetMemory = -1.0D;
                } else {
                    wetSpellSeconds[col] = Math
                        .max(0.0D, wetSpellSeconds[col] - dt * this.hydrology.spellMemoryPerHour * 0.5D);
                    drySpellSeconds[col] = Math
                        .max(0.0D, drySpellSeconds[col] - dt * this.hydrology.spellMemoryPerHour * 0.5D);
                }
                double memoryAlpha = clamp01(this.hydrology.wetDryMemoryPerHour * Math.max(dtHours, 1.0D / 3600.0D));
                wetDryMemory01[col] = clamp(
                    wetDryMemory01[col] + (targetMemory - wetDryMemory01[col]) * memoryAlpha,
                    -1.0D,
                    1.0D);
                routedTotal += river;
            }
        }
        hydrologyRoutedTotal01 += routedTotal;
        hydrologyLateralTotal01 += lateralTotal;
        hydrologyFloodSpillTotal01 += floodTotal;
    }

    private void updatePrecipitationProxy(int nx, int nz) {
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                double cloud = cloudAverageAtColumn(i, j);
                double lift = frontLift01[col];
                double rh = clamp01(humidity01[point(i, j, 0)]);
                double shadow = terrain.enabled ? rainShadow01[col] : 0.0D;
                precipitationProxy01[col] = clamp01(
                    cloud * (0.2D + 0.8D * lift) * (0.4D + 0.6D * rh) * (1.0D - 0.5D * shadow));
            }
        }
    }

    private void applyMicrophysics(double dt, int nx, int nz) {
        double maxH = microphysics.maxHydrometeor01;
        double warmRange = microphysics.coldPhaseRangeC;
        double dtHours = dt / 3600.0D;
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                double columnEvap = 0.0D;
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    double temp = temperatureC[p];
                    double cloud = clamp01(cloud01[p]);
                    double warmFrac = clamp01((temp - (microphysics.freezingLevelC - warmRange)) / warmRange);
                    double liquid = cloud * warmFrac;
                    double ice = cloud * (1.0D - warmFrac);
                    double rain = clamp(rain01[p], 0.0D, maxH);
                    double snow = clamp(snow01[p], 0.0D, maxH);
                    double graupel = clamp(graupel01[p], 0.0D, maxH);

                    // Autoconversion of cloud condensate above threshold into rain/snow.
                    double cloudTotal = liquid + ice;
                    double excess = Math.max(0.0D, cloudTotal - microphysics.autoconversionThreshold);
                    double auto = Math.min(cloudTotal, excess * clamp01(microphysics.autoconversionPerSecond * dt));
                    cloud -= auto;
                    rain = clamp(rain + auto * warmFrac, 0.0D, maxH);
                    snow = clamp(snow + auto * (1.0D - warmFrac), 0.0D, maxH);

                    // Accretion/collection of remaining cloud by existing precipitation.
                    double collector = rain + snow + graupel;
                    double accrete = Math.min(cloud, cloud * collector * clamp01(microphysics.accretionPerSecond * dt));
                    cloud -= accrete;
                    rain = clamp(rain + accrete * warmFrac, 0.0D, maxH);
                    snow = clamp(snow + accrete * (1.0D - warmFrac), 0.0D, maxH);

                    // Riming of supercooled liquid cloud by rain/snow creates graupel/hail proxy.
                    double coldFactor = clamp01((microphysics.freezingLevelC - temp) / warmRange);
                    double supercooledLiquid = cloud * warmFrac;
                    double riming = Math.min(
                        supercooledLiquid,
                        supercooledLiquid * (snow + 0.5D * rain) * microphysics.rimingPerSecond * dt * coldFactor);
                    cloud -= riming;
                    graupel = clamp(graupel + riming * microphysics.graupelFraction, 0.0D, maxH);
                    snow = clamp(snow + riming * (1.0D - microphysics.graupelFraction), 0.0D, maxH);

                    // Warm melting and cold freezing.
                    if (temp > microphysics.freezingLevelC) {
                        double meltMix = clamp01(
                            microphysics.meltingPerSecond * dt
                                * Math
                                    .max(0.1D, (temp - microphysics.freezingLevelC) / microphysics.meltingTempScaleC));
                        double meltSnow = Math.min(snow, snow * meltMix);
                        snow -= meltSnow;
                        rain = clamp(rain + meltSnow, 0.0D, maxH);
                        double meltGraupel = Math.min(graupel, graupel * meltMix * 0.6D);
                        graupel -= meltGraupel;
                        rain = clamp(rain + meltGraupel, 0.0D, maxH);
                    } else {
                        double freezeMix = clamp01(microphysics.freezingPerSecond * dt * coldFactor);
                        double freezeRain = Math.min(rain, rain * freezeMix);
                        rain -= freezeRain;
                        snow = clamp(snow + freezeRain * (1.0D - microphysics.graupelFraction), 0.0D, maxH);
                        graupel = clamp(graupel + freezeRain * microphysics.graupelFraction, 0.0D, maxH);
                    }

                    // Sub-cloud evaporation/sublimation in unsaturated air cools and moistens the level.
                    double rh = clamp01(humidity01[p]);
                    double deficit = Math.max(0.0D, microphysics.evaporationRhThreshold - rh);
                    double precipAtLevel = rain + snow + graupel;
                    if (deficit > 0.0D && precipAtLevel > 0.0D && microphysics.evaporationPerSecond > 0.0D) {
                        double evapMix = clamp01(
                            microphysics.evaporationPerSecond * dt
                                * deficit
                                / Math.max(1.0E-6D, microphysics.evaporationRhThreshold));
                        double evapRain = Math.min(rain, rain * evapMix);
                        double evapSnow = Math.min(snow, snow * evapMix * 0.5D);
                        double evapGraupel = Math.min(graupel, graupel * evapMix * 0.3D);
                        rain -= evapRain;
                        snow -= evapSnow;
                        graupel -= evapGraupel;
                        double evap = evapRain + evapSnow + evapGraupel;
                        if (evap > 0.0D) {
                            humidity01[p] = clamp01(rh + evap * microphysics.evaporationMoisteningGain * 0.5D);
                            temperatureC[p] = clamp(
                                temp - evap * microphysics.evaporationCoolingCPerFraction,
                                MIN_TEMP_C,
                                MAX_TEMP_C);
                            columnEvap += evap;
                        }
                    }

                    cloud = clamp01(cloud);
                    cloud01[p] = cloud;
                    cloudLiquid01[p] = clamp01(cloud * warmFrac);
                    cloudIce01[p] = clamp01(cloud * (1.0D - warmFrac));
                    rain01[p] = clamp(rain, 0.0D, maxH);
                    snow01[p] = clamp(snow, 0.0D, maxH);
                    graupel01[p] = clamp(graupel, 0.0D, maxH);
                }

                // Deterministic fallout bottom-up: each update moves at most one level per hydrometeor class.
                for (int k = 0; k < LEVELS - 1; k++) {
                    double gap = Math.max(1.0D, HEIGHTS[k + 1] - HEIGHTS[k]);
                    int upper = point(i, j, k + 1);
                    int lower = point(i, j, k);
                    double rainMove = rain01[upper] * clamp01(microphysics.fallSpeedRainMps * dt / gap);
                    double snowMove = snow01[upper] * clamp01(microphysics.fallSpeedSnowMps * dt / gap);
                    double graupelMove = graupel01[upper] * clamp01(microphysics.fallSpeedGraupelMps * dt / gap);
                    rain01[upper] -= rainMove;
                    snow01[upper] -= snowMove;
                    graupel01[upper] -= graupelMove;
                    rain01[lower] = clamp(rain01[lower] + rainMove, 0.0D, maxH);
                    snow01[lower] = clamp(snow01[lower] + snowMove, 0.0D, maxH);
                    graupel01[lower] = clamp(graupel01[lower] + graupelMove, 0.0D, maxH);
                }

                int surfacePoint = point(i, j, 0);
                double surfaceTemp = temperatureC[surfacePoint];
                double outRain = rain01[surfacePoint] * clamp01(microphysics.fallSpeedRainMps * dt / 200.0D);
                double outSnow = snow01[surfacePoint] * clamp01(microphysics.fallSpeedSnowMps * dt / 200.0D);
                double outGraupel = graupel01[surfacePoint] * clamp01(microphysics.fallSpeedGraupelMps * dt / 200.0D);
                rain01[surfacePoint] -= outRain;
                snow01[surfacePoint] -= outSnow;
                graupel01[surfacePoint] -= outGraupel;
                double surfaceRain;
                double surfaceSnow;
                if (surfaceTemp > microphysics.freezingLevelC) {
                    surfaceRain = outRain + outSnow + outGraupel;
                    surfaceSnow = 0.0D;
                } else {
                    surfaceRain = 0.0D;
                    surfaceSnow = outRain + outSnow + outGraupel;
                }
                surfaceRainRate01[col] = clamp01(surfaceRain);
                surfaceSnowRate01[col] = clamp01(surfaceSnow);
                precipitationFlux01[col] = clamp01(surfaceRain + surfaceSnow);
                if (this.surface.enabled) {
                    double surfaceSeconds = dt;
                    if (surfaceSnow > 0.0D) {
                        snowDepthMeters[col] = clamp(
                            snowDepthMeters[col] + surfaceSnow * surfaceSeconds * this.surface.snowGainMetersPerSecond,
                            0.0D,
                            MAX_SNOW_DEPTH_M);
                    }
                    if (surfaceRain > 0.0D) {
                        surfaceMoisture01[col] = clamp01(
                            surfaceMoisture01[col] + surfaceRain * surfaceSeconds * this.surface.moistureGainPerSecond);
                    }
                }
                subCloudEvaporation01[col] = clamp(subCloudEvaporation01[col] + columnEvap, 0.0D, maxH);

                // Freezing level and snow-level proxy from the column temperature profile.
                double elevation = elevationMeters[col];
                double freezing = elevation + MAX_HEIGHT_METERS + 500.0D;
                if (temperatureC[surfacePoint] <= microphysics.freezingLevelC) {
                    freezing = elevation;
                } else {
                    for (int k = 1; k < LEVELS; k++) {
                        double prev = temperatureC[point(i, j, k - 1)];
                        double current = temperatureC[point(i, j, k)];
                        if (current <= microphysics.freezingLevelC) {
                            double span = prev - current;
                            double frac = span <= 1.0E-9D ? 0.0D : (prev - microphysics.freezingLevelC) / span;
                            freezing = elevation + HEIGHTS[k - 1] + frac * (HEIGHTS[k] - HEIGHTS[k - 1]);
                            break;
                        }
                    }
                }
                freezingLevelMeters[col] = clamp(freezing, -2000.0D, 20000.0D);
                snowLevelMeters[col] = clamp(freezing - microphysics.snowLevelOffsetMeters, -2000.0D, 20000.0D);

                // Reflectivity proxy from hydrometeor loading.
                double rainSum = 0.0D;
                double snowSum = 0.0D;
                double graupelSum = 0.0D;
                double cloudSum = 0.0D;
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    rainSum += rain01[p];
                    snowSum += snow01[p];
                    graupelSum += graupel01[p];
                    cloudSum += cloud01[p];
                }
                double linear = microphysics.reflectivityRainCoeff * rainSum
                    + microphysics.reflectivitySnowCoeff * snowSum
                    + microphysics.reflectivityGraupelCoeff * graupelSum;
                double reflectivity = linear <= 0.0D ? 0.0D : 10.0D * Math.log10(1.0D + linear);
                reflectivityDbz[col] = clamp(reflectivity, 0.0D, microphysics.maxReflectivityDbz);
                double precip = precipitationFlux01[col];
                double denom = cloudSum * microphysics.precipitationEfficiencyCloudScale + precip;
                precipitationEfficiency01[col] = denom <= 1.0E-9D ? 0.0D : clamp01(precip / denom);
                if (microphysicsFidelityActive()) updateMicrophysicsFidelityColumn(i, j, col, dt);
            }
        }
    }

    /**
     * M6.3c opt-in bounded hail-size/two-moment, precip-efficiency, anvil/outflow microphysics fidelity column step.
     */
    private void updateMicrophysicsFidelityColumn(int i, int j, int col, double dt) {
        double maxDiam = microphysics.maxHailDiameterMm * microphysics.hailSizeGain;
        maxDiam = clamp(maxDiam, 0.0D, 200.0D);
        double totalMass = 0.0D;
        double totalNumber = 0.0D;
        double maxDiameter = 0.0D;
        double maxUp = 0.0D;
        double maxDown = 0.0D;
        double upperIce = 0.0D;
        for (int k = 0; k < LEVELS; k++) {
            int p = point(i, j, k);
            double temp = temperatureC[p];
            double cold = clamp01((microphysics.freezingLevelC - temp) / Math.max(1.0D, microphysics.coldPhaseRangeC));
            double cloud = clamp01(cloud01[p]);
            double graupel = clamp01(graupel01[p]);
            double source = clamp01(graupel * 0.55D + cloud * 0.25D) * cold;
            double decay = Math.min(0.20D, 0.02D * dt);
            double mass = clamp01(
                hailMass01[p] * (1.0D - decay)
                    + source * 0.05D * dt * (0.35D + 0.65D * cloud) * (0.5D + 0.5D * microphysics.hailSizeGain));
            double number = clamp01(
                hailNumber01[p] * (1.0D - decay)
                    + source * 0.10D * dt * (0.5D + 0.5D * microphysics.massNumberCoupling));
            hailMass01[p] = mass;
            hailNumber01[p] = number;
            totalMass += mass;
            totalNumber += number;
            double meanRatio = clamp01(mass / Math.max(0.05D, number * 0.5D + 0.05D));
            double diameter = maxDiam * Math.cbrt(meanRatio) * (0.35D + 0.65D * cold);
            if (diameter > maxDiameter) maxDiameter = diameter;
            if (verticalMps[p] > maxUp) maxUp = verticalMps[p];
            if (verticalMps[p] < maxDown) maxDown = verticalMps[p];
            if (k >= 5) upperIce += clamp01(cloudIce01[p]) * 0.65D + cloud * 0.35D;
        }
        upperIce /= Math.max(1, LEVELS - 5);
        double meanDiameter = maxDiam * Math.cbrt(clamp01(totalMass / Math.max(0.05D, totalNumber * 0.5D + 0.05D)))
            * 0.65D;
        hailMeanDiameterMm[col] = clamp(meanDiameter, 0.0D, maxDiam);
        hailMaxDiameterMm[col] = clamp(maxDiameter, 0.0D, maxDiam);

        double up01 = clamp01(Math.max(0.0D, maxUp) / Math.max(0.1D, config.maxVerticalMps));
        double down01 = clamp01(Math.max(0.0D, -maxDown) / Math.max(0.1D, config.maxVerticalMps));
        double humidity = clamp01(humidity01[point(i, j, 0)]);
        double baseEfficiency = precipitationEfficiency01[col];
        double coupling = 1.0D + microphysics.precipitationEfficiencyUpdraftGain * up01
            - microphysics.precipitationEfficiencyDowndraftPenalty * down01
            + microphysics.precipitationEfficiencyHumidityWeight * (humidity - 0.5D) * 2.0D;
        precipitationEfficiency01[col] = clamp01(baseEfficiency * clamp(coupling, 0.05D, 2.0D));

        double anvilDecay = Math.exp(-dt / Math.max(30.0D, config.cloudDecaySeconds * 2.0D));
        double outflowDecay = Math.exp(-dt / Math.max(30.0D, config.recoverySeconds * 0.5D));
        double anvil = clamp01(
            anvilIce01[col] * anvilDecay + microphysics.anvilDetrainmentGain * dt * 0.02D * upperIce);
        double surfaceWind01 = clamp01(
            Math.hypot(windXMps[point(i, j, 0)], windZMps[point(i, j, 0)]) / Math.max(1.0D, config.maxWindMps));
        double outflow = clamp01(
            outflow01[col] * outflowDecay + microphysics.outflowDetrainmentGain * dt
                * 0.02D
                * (coldPoolStrength01[col] + 0.5D * surfaceWind01 + 0.5D * precipitationFlux01[col]));
        anvilIce01[col] = anvil;
        outflow01[col] = outflow;
        if (anvil > 0.0D) {
            int top = point(i, j, LEVELS - 1);
            cloudIce01[top] = clamp01(cloudIce01[top] + anvil * 0.01D * Math.min(1.0D, dt / 5.0D));
        }
    }

    private void applyBoundaryLayer(double dt, double dayFraction, GridBackground background, int nx, int nz) {
        double solar = Math.max(0.0D, Math.sin(dayFraction * Math.PI * 2.0D));
        double night = Math.max(0.0D, -Math.sin(dayFraction * Math.PI * 2.0D));
        double dtHours = dt / 3600.0D;
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                int surface = point(i, j, 0);
                int aloft = point(i, j, 4);
                double shear = Math.abs(
                    Math.hypot(windXMps[aloft], windZMps[aloft]) - Math.hypot(windXMps[surface], windZMps[surface]));
                double shear01 = clamp01(shear / 25.0D);
                double targetDepth = boundary.pblMinMeters + (boundary.pblMaxMeters - boundary.pblMinMeters)
                    * clamp01(0.7D * solar + 0.3D * shear01 - 0.35D * night);
                pblDepthMeters[col] += (targetDepth - pblDepthMeters[col]) * Math.min(1.0D, dt / 300.0D);
                pblDepthMeters[col] = clamp(pblDepthMeters[col], boundary.pblMinMeters, boundary.pblMaxMeters);

                double x = cellCenterX(i);
                double z = cellCenterZ(j);
                ClimateSample target = background.surfaceSample(x, z, timeSeconds);
                double targetHumidity = target == null ? humidity01[surface] : clamp01(target.relativeHumidity);

                if (!this.surface.enabled) {
                    double deltaT = (boundary.heatingCPerHour * solar - boundary.coolingCPerHour * night) * dtHours;
                    temperatureC[surface] = clamp(temperatureC[surface] + deltaT, MIN_TEMP_C, MAX_TEMP_C);
                    humidity01[surface] = clamp01(
                        humidity01[surface]
                            + boundary.moistureFluxPerHour * dtHours * solar * (targetHumidity - humidity01[surface]));
                    if (night > 0.0D) {
                        humidity01[surface] = clamp01(
                            humidity01[surface] + boundary.moistureFluxPerHour * 0.3D
                                * dtHours
                                * night
                                * (targetHumidity - humidity01[surface]));
                    }
                }

                // Mix heat and moisture through the boundary-layer depth.
                double mix = clamp01(boundary.mixingPerHour * dtHours * (0.25D + 0.75D * solar));
                double depth = pblDepthMeters[col];
                double tempSum = 0.0D;
                double humiditySum = 0.0D;
                double weightSum = 0.0D;
                for (int k = 0; k < LEVELS; k++) {
                    if (HEIGHTS[k] > depth) break;
                    double weight = 1.0D - HEIGHTS[k] / (depth + 1.0D);
                    int p = point(i, j, k);
                    tempSum += temperatureC[p] * weight;
                    humiditySum += humidity01[p] * weight;
                    weightSum += weight;
                }
                if (weightSum > 0.0D) {
                    double meanTemp = tempSum / weightSum;
                    double meanHumidity = humiditySum / weightSum;
                    for (int k = 0; k < LEVELS; k++) {
                        if (HEIGHTS[k] > depth) break;
                        double weight = 1.0D - HEIGHTS[k] / (depth + 1.0D);
                        int p = point(i, j, k);
                        double blend = clamp01(mix * weight);
                        temperatureC[p] = clamp(
                            temperatureC[p] + (meanTemp - temperatureC[p]) * blend,
                            MIN_TEMP_C,
                            MAX_TEMP_C);
                        humidity01[p] = clamp01(humidity01[p] + (meanHumidity - humidity01[p]) * blend);
                    }
                }

                // Surface friction decreases with height inside the boundary layer.
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    double decay = Math.exp(-boundary.frictionPerHour * dtHours * Math.exp(-HEIGHTS[k] / depth));
                    windXMps[p] *= decay;
                    windZMps[p] *= decay;
                    clampWind(p);
                }
            }
        }
    }

    private void applyFrontogenesisAndJetLift(double dt, double forcingTime, GridBackground background, int nx,
        int nz) {
        double[] meanTemp = new double[nx * nz];
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                double sum = 0.0D;
                for (int k = 0; k < 3; k++) sum += temperatureC[point(i, j, k)];
                meanTemp[column(i, j)] = sum / 3.0D;
            }
        }
        double[] frontogenesis = new double[nx * nz];
        double[] jetLift = new double[nx * nz];
        double[] lift = new double[nx * nz];
        double sharpening = clamp(
            config.frontogenesisGain * dt * FRONTOGENESIS_REFERENCE * 1000.0D,
            0.0D,
            config.frontogenesisMaxCPerUpdate);
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                int west = column(Math.max(0, i - 1), j);
                int east = column(Math.min(nx - 1, i + 1), j);
                int south = column(i, Math.max(0, j - 1));
                int north = column(i, Math.min(nz - 1, j + 1));
                double dTdx = (meanTemp[east] - meanTemp[west]) / (2.0D * config.cellSizeMeters);
                double dTdz = (meanTemp[north] - meanTemp[south]) / (2.0D * config.cellSizeMeters);
                double gradient = Math.sqrt(dTdx * dTdx + dTdz * dTdz);

                int low = point(i, j, 2);
                int lowWest = point(Math.max(0, i - 1), j, 2);
                int lowEast = point(Math.min(nx - 1, i + 1), j, 2);
                int lowSouth = point(i, Math.max(0, j - 1), 2);
                int lowNorth = point(i, Math.min(nz - 1, j + 1), 2);
                double ux = (windXMps[lowEast] - windXMps[lowWest]) / (2.0D * config.cellSizeMeters);
                double vx = (windZMps[lowEast] - windZMps[lowWest]) / (2.0D * config.cellSizeMeters);
                double uz = (windXMps[lowNorth] - windXMps[lowSouth]) / (2.0D * config.cellSizeMeters);
                double vz = (windZMps[lowNorth] - windZMps[lowSouth]) / (2.0D * config.cellSizeMeters);
                double convergence = -(ux + vz);
                double frontogenesisValue = gradient < 1.0E-9D ? 0.0D
                    : -(dTdx * dTdx * ux + dTdz * dTdz * vz + dTdx * dTdz * (uz + vx)) / gradient;
                double fg = clamp01(frontogenesisValue / FRONTOGENESIS_REFERENCE);
                frontogenesis[col] = fg;

                // Sharpen the horizontal thermal gradient in a mean-preserving, bounded pair exchange.
                if (fg > 0.0D && sharpening > 0.0D && i + 1 < nx) {
                    for (int k = 0; k < 3; k++) {
                        int left = point(i, j, k);
                        int right = point(i + 1, j, k);
                        double delta = sharpening * fg;
                        if (temperatureC[right] >= temperatureC[left]) {
                            temperatureC[left] -= delta;
                            temperatureC[right] += delta;
                        } else {
                            temperatureC[left] += delta;
                            temperatureC[right] -= delta;
                        }
                        temperatureC[left] = clamp(temperatureC[left], MIN_TEMP_C, MAX_TEMP_C);
                        temperatureC[right] = clamp(temperatureC[right], MIN_TEMP_C, MAX_TEMP_C);
                    }
                }

                int upper = point(i, j, 6);
                int upperEast = point(Math.min(nx - 1, i + 1), j, 6);
                int upperWest = point(Math.max(0, i - 1), j, 6);
                int upperNorth = point(i, Math.min(nz - 1, j + 1), 6);
                int upperSouth = point(i, Math.max(0, j - 1), 6);
                double divUpper = (windXMps[upperEast] - windXMps[upperWest]
                    + windZMps[upperNorth]
                    - windZMps[upperSouth]) / (2.0D * config.cellSizeMeters);
                double upperAscent = clamp01(divUpper / DIVERGENCE_SCALE);
                double streak = clamp01(background.jetStreak01(cellCenterX(i), cellCenterZ(j), forcingTime));
                double jet = clamp01(0.6D * streak + 0.4D * upperAscent);
                jetLift[col] = jet;
                double baseLift = clamp01(0.5D * clamp01(convergence / DIVERGENCE_SCALE) + 0.5D * fg);
                lift[col] = clamp01(baseLift * config.frontLiftGain + jet * config.jetLiftGain * 0.5D);

                // Jet-streak ascent contributes bounded vertical motion near the upper core and low-level lift.
                // The relaxation is dt-dependent so a short and long update do not apply the same saturated kick.
                double jetW = config.jetVerticalMps * jet;
                double verticalBlend = 1.0D - Math.exp(-dt / 300.0D);
                for (int k = 1; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    double coreWeight = Math.exp(-Math.pow((HEIGHTS[k] - 6000.0D) / 3000.0D, 2.0D));
                    double lowWeight = Math.exp(-HEIGHTS[k] / 1500.0D) * 0.35D;
                    double target = clamp(
                        jetW * (coreWeight + lowWeight),
                        -config.maxVerticalMps,
                        config.maxVerticalMps);
                    verticalMps[p] = clamp(
                        verticalMps[p] + (target - verticalMps[p]) * verticalBlend,
                        -config.maxVerticalMps,
                        config.maxVerticalMps);
                }
            }
        }
        System.arraycopy(frontogenesis, 0, frontogenesis01, 0, frontogenesis.length);
        System.arraycopy(jetLift, 0, jetLift01, 0, jetLift.length);
        System.arraycopy(lift, 0, frontLift01, 0, lift.length);
    }

    private void applyThermalWind(int nx, int nz) {
        if (config.thermalWindCoupling <= 0.0D) return;
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int west = column(Math.max(0, i - 1), j);
                int east = column(Math.min(nx - 1, i + 1), j);
                int south = column(i, Math.max(0, j - 1));
                int north = column(i, Math.min(nz - 1, j + 1));
                double dTdx = (meanLevelTemperature(east, 2) - meanLevelTemperature(west, 2))
                    / (2.0D * config.cellSizeMeters);
                double dTdy = (meanLevelTemperature(north, 2) - meanLevelTemperature(south, 2))
                    / (2.0D * config.cellSizeMeters);
                double surfaceT = meanLevelTemperature(column(i, j), 0);
                double upperT = meanLevelTemperature(column(i, j), LEVELS - 1);
                double meanKelvin = Math.max(220.0D, 0.5D * (surfaceT + upperT) + 273.15D);
                double shearU = clamp(
                    -(GRAVITY / (CORIOLIS_F * meanKelvin)) * dTdy,
                    -THERMAL_WIND_SHEAR_CAP,
                    THERMAL_WIND_SHEAR_CAP);
                double shearV = clamp(
                    (GRAVITY / (CORIOLIS_F * meanKelvin)) * dTdx,
                    -THERMAL_WIND_SHEAR_CAP,
                    THERMAL_WIND_SHEAR_CAP);
                int surface = point(i, j, 0);
                double baseU = windXMps[surface];
                double baseV = windZMps[surface];
                for (int k = 1; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    double heightFraction = HEIGHTS[k] / MAX_HEIGHT_METERS;
                    double targetU = baseU + shearU * HEIGHTS[k];
                    double targetV = baseV + shearV * HEIGHTS[k];
                    double blend = clamp01(config.thermalWindCoupling * heightFraction);
                    windXMps[p] += (targetU - windXMps[p]) * blend;
                    windZMps[p] += (targetV - windZMps[p]) * blend;
                    clampWind(p);
                }
            }
        }
    }

    private double meanLevelTemperature(int col, int k) {
        int nx = config.widthCells;
        int i = col % nx;
        int j = col / nx;
        return temperatureC[point(i, j, k)];
    }

    private void applyClouds(double dt, int nx, int nz) {
        double blend = Math.min(1.0D, dt / config.cloudDecaySeconds);
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                // Orographic lift is already included in frontLift01; apply only the extra cloud-gain delta.
                double lift = clamp01(frontLift01[col]);
                double shadowFactor = terrain.enabled ? 1.0D - Math.min(0.7D, 0.5D * rainShadow01[col]) : 1.0D;
                double cloudGainDelta = terrain.enabled
                    ? (terrain.orographicCloudGain - 1.0D) * orographicLift01[col] * 0.5D
                    : 0.0D;
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    double target = clamp01((humidity01[p] - 0.55D) * 2.0D) * clamp01(0.25D + 0.75D * lift)
                        * shadowFactor;
                    if (cloudGainDelta != 0.0D) target = clamp01(target + cloudGainDelta);
                    cloud01[p] = clamp01(cloud01[p] + (target - cloud01[p]) * blend);
                }
            }
        }
    }

    private void applyPressureRelaxation(double dt, double forcingTime, GridBackground background, int nx, int nz) {
        double blend = Math.min(1.0D, dt / config.recoverySeconds);
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                double target = clamp(
                    finiteOrZero(background.pressurePerturbTargetHpa(cellCenterX(i), cellCenterZ(j), forcingTime)),
                    -config.maxPressurePerturbHpa,
                    config.maxPressurePerturbHpa);
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    pressurePerturbHpa[p] += (target - pressurePerturbHpa[p]) * blend;
                    pressurePerturbHpa[p] = clamp(
                        pressurePerturbHpa[p],
                        -config.maxPressurePerturbHpa,
                        config.maxPressurePerturbHpa);
                }
            }
        }
    }

    private void applyStormFeedback(double dt, List<GridStormInput> storms, int nx, int nz) {
        feedbackStormCount = 0;
        if (storms == null || storms.isEmpty()) return;
        int processed = 0;
        for (GridStormInput storm : storms) {
            if (storm == null) continue;
            if (processed >= config.stormFeedbackMax) break;
            processed++;
            double radius = config.stormFeedbackRadiusFactor * Math.max(32.0D, storm.radiusMeters);
            if (!(radius > 0.0D)) continue;
            double x0 = Math.max(0, (int) Math.floor((storm.x - radius - originX) / config.cellSizeMeters));
            double x1 = Math.min(nx - 1, (int) Math.ceil((storm.x + radius - originX) / config.cellSizeMeters));
            double z0 = Math.max(0, (int) Math.floor((storm.z - radius - originZ) / config.cellSizeMeters));
            double z1 = Math.min(nz - 1, (int) Math.ceil((storm.z + radius - originZ) / config.cellSizeMeters));
            for (int j = (int) z0; j <= (int) z1; j++) {
                for (int i = (int) x0; i <= (int) x1; i++) {
                    double dx = cellCenterX(i) - storm.x;
                    double dz = cellCenterZ(j) - storm.z;
                    double distance = Math.sqrt(dx * dx + dz * dz);
                    if (distance >= radius) continue;
                    double t = 1.0D - distance / radius;
                    double influence = t * t * (3.0D - 2.0D * t);
                    if (influence <= 0.0D) continue;
                    int col = column(i, j);
                    double cooling = config.stormCoolingCPerSec * storm.precipitation01 * influence * dt;
                    double radialX = distance > 1.0E-6D ? dx / distance : 0.0D;
                    double radialZ = distance > 1.0E-6D ? dz / distance : 0.0D;
                    double radialSpeed = config.stormDowndraftMps * (0.6D * storm.downdraft01 + 0.4D * storm.coldPool01)
                        * influence;
                    boolean fidelityActive = microphysicsFidelityActive();
                    double fidelityEff = fidelityActive ? clamp01(storm.precipitationEfficiency01) : 0.0D;
                    double fidelityOutflow = fidelityActive ? clamp01(storm.outflow01) : 0.0D;
                    double fidelityAnvil = fidelityActive ? clamp01(storm.anvil01) : 0.0D;
                    if (fidelityOutflow > 0.0D) {
                        radialSpeed *= 1.0D + 0.35D * fidelityOutflow * influence;
                    }
                    double windBlend = 1.0D - Math.exp(-dt / 120.0D);
                    for (int k = 0; k < LEVELS; k++) {
                        int p = point(i, j, k);
                        double weight = k == 0 ? 1.0D : Math.exp(-HEIGHTS[k] / 800.0D);
                        temperatureC[p] = clamp(temperatureC[p] - cooling * weight, MIN_TEMP_C, MAX_TEMP_C);
                        cloud01[p] = clamp01(
                            cloud01[p] + storm.precipitation01 * influence * Math.min(1.0D, dt / 30.0D) * weight);
                        double downdraftTarget = clamp(
                            -config.stormDowndraftMps * 0.25D * storm.downdraft01 * influence * weight,
                            -config.maxVerticalMps,
                            config.maxVerticalMps);
                        verticalMps[p] = clamp(
                            verticalMps[p] + (downdraftTarget - verticalMps[p]) * windBlend,
                            -config.maxVerticalMps,
                            config.maxVerticalMps);
                        if (k < 3) {
                            windXMps[p] = clamp(
                                windXMps[p] + radialX * radialSpeed * weight * windBlend,
                                -config.maxWindMps,
                                config.maxWindMps);
                            windZMps[p] = clamp(
                                windZMps[p] + radialZ * radialSpeed * weight * windBlend,
                                -config.maxWindMps,
                                config.maxWindMps);
                            clampWind(p);
                        }
                    }
                    double addedDepth = (dt / 90.0D) * (storm.precipitation01 * 520.0D + storm.downdraft01 * 260.0D)
                        * influence;
                    if (fidelityActive) {
                        addedDepth *= 1.0D + microphysics.coldPoolDowndraftFeedbackGain * fidelityEff;
                    }
                    coldPoolDepthMeters[col] = clamp(
                        coldPoolDepthMeters[col] + addedDepth,
                        0.0D,
                        MAX_COLD_POOL_DEPTH_M);
                    coldPoolStrength01[col] = clamp01(coldPoolDepthMeters[col] / MAX_COLD_POOL_STRENGTH_DEPTH_M);
                    double evap = config.stormEvapFraction * storm.precipitation01 * influence * dt * 0.01D;
                    if (fidelityActive && fidelityAnvil > 0.0D) {
                        for (int k = 5; k < LEVELS; k++) {
                            int ap = point(i, j, k);
                            cloud01[ap] = clamp01(
                                cloud01[ap] + fidelityAnvil * influence * Math.min(1.0D, dt / 60.0D) * 0.05D);
                        }
                    }
                    int surface = point(i, j, 0);
                    humidity01[surface] = clamp01(humidity01[surface] + evap);
                    if (microphysics.enabled) {
                        double seed = storm.precipitation01 * influence
                            * microphysics.stormSeedFractionPerSecond
                            * dt
                            * 0.25D;
                        for (int k = 0; k < LEVELS; k++) {
                            int seedPoint = point(i, j, k);
                            double levelSeed = seed * (k == 0 ? 1.0D : Math.exp(-HEIGHTS[k] / 1500.0D));
                            if (temperatureC[seedPoint] <= microphysics.freezingLevelC) {
                                snow01[seedPoint] = clamp(
                                    snow01[seedPoint] + levelSeed,
                                    0.0D,
                                    microphysics.maxHydrometeor01);
                                if (microphysicsFidelityActive()) {
                                    double cold = clamp01(
                                        (microphysics.freezingLevelC - temperatureC[seedPoint])
                                            / Math.max(1.0D, microphysics.coldPhaseRangeC));
                                    double seeding = levelSeed * microphysics.graupelHailSeedingGain
                                        * (0.35D + 0.65D * cold);
                                    graupel01[seedPoint] = clamp(
                                        graupel01[seedPoint] + seeding,
                                        0.0D,
                                        microphysics.maxHydrometeor01);
                                    hailMass01[seedPoint] = clamp01(hailMass01[seedPoint] + seeding * 0.35D);
                                    hailNumber01[seedPoint] = clamp01(
                                        hailNumber01[seedPoint] + seeding * 0.20D * microphysics.massNumberCoupling);
                                }
                            } else {
                                rain01[seedPoint] = clamp(
                                    rain01[seedPoint] + levelSeed,
                                    0.0D,
                                    microphysics.maxHydrometeor01);
                            }
                        }
                    } else if (this.surface.enabled) {
                        double precipitationSeconds = storm.precipitation01 * influence * dt;
                        if (temperatureC[surface] <= 0.0D) {
                            snowDepthMeters[col] = clamp(
                                snowDepthMeters[col] + precipitationSeconds * this.surface.snowGainMetersPerSecond,
                                0.0D,
                                MAX_SNOW_DEPTH_M);
                        } else {
                            surfaceMoisture01[col] = clamp01(
                                surfaceMoisture01[col] + precipitationSeconds * this.surface.moistureGainPerSecond);
                        }
                    }
                    double pressureTendency = cooling * 0.2D;
                    for (int k = 0; k < LEVELS; k++) {
                        int p = point(i, j, k);
                        pressurePerturbHpa[p] = clamp(
                            pressurePerturbHpa[p] + pressureTendency,
                            -config.maxPressurePerturbHpa,
                            config.maxPressurePerturbHpa);
                    }
                    feedbackCoolingC += cooling;
                    feedbackEvapReturn += evap;
                    feedbackColdPoolAddedMeters += addedDepth;
                    double speed = Math.hypot(windXMps[surface], windZMps[surface]);
                    if (speed > feedbackWindPeakMps) feedbackWindPeakMps = speed;
                }
            }
        }
        feedbackStormCount = processed;
    }

    private boolean microphysicsFidelityActive() {
        return microphysics.enabled && microphysics.fidelityEnabled;
    }

    private void recoverColumns(double dt, double forcingTime, GridBackground background, int nx, int nz) {
        double coldRetain = Math.exp(-dt / config.stormColdPoolRelaxSeconds);
        double moistureBlend = Math.min(1.0D, dt / config.moistureRelaxSeconds);
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                coldPoolDepthMeters[col] = clamp(coldPoolDepthMeters[col] * coldRetain, 0.0D, MAX_COLD_POOL_DEPTH_M);
                coldPoolStrength01[col] = clamp01(coldPoolDepthMeters[col] / MAX_COLD_POOL_STRENGTH_DEPTH_M);
                if (microphysicsFidelityActive()) {
                    double fidelityDecay = Math.exp(-dt / Math.max(30.0D, config.cloudDecaySeconds));
                    double outflowDecay = Math.exp(-dt / Math.max(30.0D, config.recoverySeconds * 0.5D));
                    anvilIce01[col] = clamp01(anvilIce01[col] * fidelityDecay);
                    outflow01[col] = clamp01(outflow01[col] * outflowDecay);
                    for (int k = 0; k < LEVELS; k++) {
                        int fp = point(i, j, k);
                        hailMass01[fp] = clamp01(hailMass01[fp] * fidelityDecay);
                        hailNumber01[fp] = clamp01(hailNumber01[fp] * fidelityDecay);
                    }
                    hailMeanDiameterMm[col] = clamp(hailMeanDiameterMm[col] * fidelityDecay, 0.0D, 200.0D);
                    hailMaxDiameterMm[col] = clamp(hailMaxDiameterMm[col] * fidelityDecay, 0.0D, 200.0D);
                }
                ClimateSample target = background.surfaceSample(cellCenterX(i), cellCenterZ(j), forcingTime);
                if (target != null) {
                    int surface = point(i, j, 0);
                    double targetHumidity = clamp01(target.relativeHumidity);
                    humidity01[surface] = clamp01(
                        humidity01[surface] + (targetHumidity - humidity01[surface]) * moistureBlend * 0.25D);
                }
                // Normalize temperature anomaly slowly toward the current background surface temperature.
                if (target != null) {
                    int surface = point(i, j, 0);
                    temperatureC[surface] = clamp(
                        temperatureC[surface]
                            + (target.temperatureCelsius - temperatureC[surface]) * moistureBlend * 0.05D,
                        MIN_TEMP_C,
                        MAX_TEMP_C);
                }
            }
        }
    }

    private void clampAll(int nx, int nz) {
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                pblDepthMeters[col] = clamp(
                    finiteOrDefault(pblDepthMeters[col], boundary.pblMinMeters),
                    boundary.pblMinMeters,
                    boundary.pblMaxMeters);
                coldPoolDepthMeters[col] = clamp(
                    finiteOrDefault(coldPoolDepthMeters[col], 0.0D),
                    0.0D,
                    MAX_COLD_POOL_DEPTH_M);
                coldPoolStrength01[col] = clamp01(coldPoolDepthMeters[col] / MAX_COLD_POOL_STRENGTH_DEPTH_M);
                frontogenesis01[col] = clamp01(finiteOrDefault(frontogenesis01[col], 0.0D));
                jetLift01[col] = clamp01(finiteOrDefault(jetLift01[col], 0.0D));
                frontLift01[col] = clamp01(finiteOrDefault(frontLift01[col], 0.0D));
                if (surfaceTypeOrdinal[col] < 0 || surfaceTypeOrdinal[col] >= SurfaceType.values().length) {
                    surfaceTypeOrdinal[col] = SurfaceType.LAND.ordinal();
                }
                vegetation01[col] = clamp01(finiteOrDefault(vegetation01[col], 0.0D));
                terrainSlope01[col] = clamp01(finiteOrDefault(terrainSlope01[col], 0.0D));
                surfaceMoisture01[col] = clamp01(finiteOrDefault(surfaceMoisture01[col], 0.5D));
                rootZoneMoisture01[col] = clamp01(finiteOrDefault(rootZoneMoisture01[col], 0.5D));
                snowDepthMeters[col] = clamp(finiteOrDefault(snowDepthMeters[col], 0.0D), 0.0D, MAX_SNOW_DEPTH_M);
                snowAlbedo01[col] = clamp01(finiteOrDefault(snowAlbedo01[col], 0.55D));
                surfaceAlbedo01[col] = clamp01(
                    finiteOrDefault(surfaceAlbedo01[col], surfaceTypeOf(surfaceTypeOrdinal[col]).baseAlbedo));
                absorbedSolarWm2[col] = clamp(finiteOrDefault(absorbedSolarWm2[col], 0.0D), 0.0D, MAX_RADIATION_WM2);
                longwaveLossWm2[col] = clamp(finiteOrDefault(longwaveLossWm2[col], 0.0D), 0.0D, MAX_RADIATION_WM2);
                netRadiationWm2[col] = clamp(
                    finiteOrDefault(netRadiationWm2[col], 0.0D),
                    -MAX_RADIATION_WM2,
                    MAX_RADIATION_WM2);
                sensibleHeatFluxWm2[col] = clamp(
                    finiteOrDefault(sensibleHeatFluxWm2[col], 0.0D),
                    -MAX_RADIATION_WM2,
                    MAX_RADIATION_WM2);
                latentHeatFluxWm2[col] = clamp(finiteOrDefault(latentHeatFluxWm2[col], 0.0D), 0.0D, MAX_RADIATION_WM2);
                orographicLift01[col] = clamp01(finiteOrDefault(orographicLift01[col], 0.0D));
                rainShadow01[col] = clamp01(finiteOrDefault(rainShadow01[col], 0.0D));
                terrainBlocking01[col] = clamp01(finiteOrDefault(terrainBlocking01[col], 0.0D));
                precipitationProxy01[col] = clamp01(finiteOrDefault(precipitationProxy01[col], 0.0D));
                precipitationFlux01[col] = clamp(
                    finiteOrDefault(precipitationFlux01[col], 0.0D),
                    0.0D,
                    microphysics.maxHydrometeor01);
                surfaceRainRate01[col] = clamp(
                    finiteOrDefault(surfaceRainRate01[col], 0.0D),
                    0.0D,
                    microphysics.maxHydrometeor01);
                surfaceSnowRate01[col] = clamp(
                    finiteOrDefault(surfaceSnowRate01[col], 0.0D),
                    0.0D,
                    microphysics.maxHydrometeor01);
                reflectivityDbz[col] = clamp(
                    finiteOrDefault(reflectivityDbz[col], 0.0D),
                    0.0D,
                    microphysics.maxReflectivityDbz);
                freezingLevelMeters[col] = clamp(
                    finiteOrDefault(freezingLevelMeters[col], elevationMeters[col]),
                    -2000.0D,
                    20000.0D);
                snowLevelMeters[col] = clamp(
                    finiteOrDefault(snowLevelMeters[col], elevationMeters[col]),
                    -2000.0D,
                    20000.0D);
                subCloudEvaporation01[col] = clamp(
                    finiteOrDefault(subCloudEvaporation01[col], 0.0D),
                    0.0D,
                    microphysics.maxHydrometeor01);
                precipitationEfficiency01[col] = clamp01(finiteOrDefault(precipitationEfficiency01[col], 0.0D));
                oceanSstAnomalyC[col] = clamp(
                    finiteOrDefault(oceanSstAnomalyC[col], 0.0D),
                    -ocean.maxSstAnomalyC,
                    ocean.maxSstAnomalyC);
                oceanCurrentXMps[col] = clamp(
                    finiteOrDefault(oceanCurrentXMps[col], 0.0D),
                    -ocean.maxCurrentMps,
                    ocean.maxCurrentMps);
                oceanCurrentZMps[col] = clamp(
                    finiteOrDefault(oceanCurrentZMps[col], 0.0D),
                    -ocean.maxCurrentMps,
                    ocean.maxCurrentMps);
                oceanHeatTransport01[col] = clamp(finiteOrDefault(oceanHeatTransport01[col], 0.0D), -1.0D, 1.0D);
                landOceanRecycling01[col] = clamp(
                    finiteOrDefault(landOceanRecycling01[col], 0.0D),
                    0.0D,
                    ocean.maxRecycling01);
                runoff01[col] = clamp01(finiteOrDefault(runoff01[col], 0.0D));
                riverFlow01[col] = clamp01(finiteOrDefault(riverFlow01[col], 0.0D));
                floodStorage01[col] = clamp01(finiteOrDefault(floodStorage01[col], 0.0D));
                wetSpellSeconds[col] = clamp(
                    finiteOrDefault(wetSpellSeconds[col], 0.0D),
                    0.0D,
                    hydrology.maxSpellSeconds);
                drySpellSeconds[col] = clamp(
                    finiteOrDefault(drySpellSeconds[col], 0.0D),
                    0.0D,
                    hydrology.maxSpellSeconds);
                wetDryMemory01[col] = clamp(finiteOrDefault(wetDryMemory01[col], 0.0D), -1.0D, 1.0D);
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    temperatureC[p] = clamp(finiteOrDefault(temperatureC[p], 15.0D), MIN_TEMP_C, MAX_TEMP_C);
                    humidity01[p] = clamp01(finiteOrDefault(humidity01[p], 0.5D));
                    pressurePerturbHpa[p] = clamp(
                        finiteOrDefault(pressurePerturbHpa[p], 0.0D),
                        -config.maxPressurePerturbHpa,
                        config.maxPressurePerturbHpa);
                    cloud01[p] = clamp01(finiteOrDefault(cloud01[p], 0.0D));
                    cloudLiquid01[p] = clamp01(finiteOrDefault(cloudLiquid01[p], 0.0D));
                    cloudIce01[p] = clamp01(finiteOrDefault(cloudIce01[p], 0.0D));
                    rain01[p] = clamp(finiteOrDefault(rain01[p], 0.0D), 0.0D, microphysics.maxHydrometeor01);
                    snow01[p] = clamp(finiteOrDefault(snow01[p], 0.0D), 0.0D, microphysics.maxHydrometeor01);
                    graupel01[p] = clamp(finiteOrDefault(graupel01[p], 0.0D), 0.0D, microphysics.maxHydrometeor01);
                    verticalMps[p] = clamp(
                        finiteOrDefault(verticalMps[p], 0.0D),
                        -config.maxVerticalMps,
                        config.maxVerticalMps);
                    windXMps[p] = finiteOrDefault(windXMps[p], 0.0D);
                    windZMps[p] = finiteOrDefault(windZMps[p], 0.0D);
                    clampWind(p);
                }
            }
        }
        clampHydrologyAndRegimeScalars();
    }

    private void clampHydrologyAndRegimeScalars() {
        oceanRecycledMoistureTotal01 = clamp(finiteOrDefault(oceanRecycledMoistureTotal01, 0.0D), 0.0D, 1.0E9D);
        hydrologyRoutedTotal01 = clamp(finiteOrDefault(hydrologyRoutedTotal01, 0.0D), 0.0D, 1.0E12D);
        hydrologyLateralTotal01 = clamp(finiteOrDefault(hydrologyLateralTotal01, 0.0D), 0.0D, 1.0E12D);
        hydrologyFloodSpillTotal01 = clamp(finiteOrDefault(hydrologyFloodSpillTotal01, 0.0D), 0.0D, 1.0E12D);
        lastRegimeEnsoIndex = clamp(finiteOrDefault(lastRegimeEnsoIndex, 0.0D), -1.0D, 1.0D);
        lastRegimeNaoIndex = clamp(finiteOrDefault(lastRegimeNaoIndex, 0.0D), -1.0D, 1.0D);
        lastRegimeMonsoonIndex = clamp01(finiteOrDefault(lastRegimeMonsoonIndex, 0.0D));
        lastRegimeBlocking01 = clamp01(finiteOrDefault(lastRegimeBlocking01, 0.0D));
        lastRegimeJetRegimeIndex = clamp(finiteOrDefault(lastRegimeJetRegimeIndex, 0.0D), -1.0D, 1.0D);
        lastRegimeJetSpeedFactor = clamp(finiteOrDefault(lastRegimeJetSpeedFactor, 1.0D), 0.45D, 1.60D);
        lastRegimeStormTrackShiftX = clamp(finiteOrDefault(lastRegimeStormTrackShiftX, 0.0D), -1.0D, 1.0D);
        lastRegimeStormTrackShiftZ = clamp(finiteOrDefault(lastRegimeStormTrackShiftZ, 0.0D), -1.0D, 1.0D);
        lastRegimeWetDryIndex = clamp(finiteOrDefault(lastRegimeWetDryIndex, 0.0D), -1.0D, 1.0D);
        lastRegimeTemperatureAnomalyC = clamp(finiteOrDefault(lastRegimeTemperatureAnomalyC, 0.0D), -8.0D, 8.0D);
        lastRegimeMoistureAnomaly01 = clamp(finiteOrDefault(lastRegimeMoistureAnomaly01, 0.0D), -1.0D, 1.0D);
        lastRegimeStormFrequencyMultiplier = clamp(
            finiteOrDefault(lastRegimeStormFrequencyMultiplier, 1.0D),
            0.25D,
            2.0D);
    }

    private void clampWind(int pointIndex) {
        double speed = Math.hypot(windXMps[pointIndex], windZMps[pointIndex]);
        if (!Double.isFinite(speed)) {
            windXMps[pointIndex] = 0.0D;
            windZMps[pointIndex] = 0.0D;
            return;
        }
        if (speed > config.maxWindMps && speed > 1.0E-12D) {
            double scale = config.maxWindMps / speed;
            windXMps[pointIndex] *= scale;
            windZMps[pointIndex] *= scale;
        }
    }

    // ---------------------------------------------------------------------
    // Sampling / diagnostics
    // ---------------------------------------------------------------------

    public GridColumnSample sampleColumn(double x, double z) {
        if (!initialized) {
            throw new IllegalStateException("atmosphere grid is not initialized");
        }
        int nx = config.widthCells;
        int nz = config.heightCells;
        double gridX = (clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters - 0.5D;
        double gridZ = (clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters - 0.5D;
        int x0 = clampInt((int) Math.floor(gridX), 0, nx - 1);
        int z0 = clampInt((int) Math.floor(gridZ), 0, nz - 1);
        int x1 = Math.min(nx - 1, x0 + 1);
        int z1 = Math.min(nz - 1, z0 + 1);
        double tx = clamp01(gridX - Math.floor(gridX));
        double tz = clamp01(gridZ - Math.floor(gridZ));
        double temperature = bilinearColumn(temperatureC, x0, x1, z0, z1, 0, tx, tz);
        double humidity = clamp01(bilinearColumn(humidity01, x0, x1, z0, z1, 0, tx, tz));
        double pressurePerturb = bilinearColumn(pressurePerturbHpa, x0, x1, z0, z1, 0, tx, tz);
        double basePressure = bilinearArray(basePressureHpa, x0, x1, z0, z1, tx, tz);
        double elevation = bilinearArray(elevationMeters, x0, x1, z0, z1, tx, tz);
        double normalized = clamp01(bilinearArray(normalizedTemperature, x0, x1, z0, z1, tx, tz));
        double windX = bilinearColumn(windXMps, x0, x1, z0, z1, 0, tx, tz);
        double windZ = bilinearColumn(windZMps, x0, x1, z0, z1, 0, tx, tz);
        double cloud = clamp01(bilinearColumn(cloud01, x0, x1, z0, z1, 0, tx, tz));
        double coldDepth = bilinearArray(coldPoolDepthMeters, x0, x1, z0, z1, tx, tz);
        double coldStrength = bilinearArray(coldPoolStrength01, x0, x1, z0, z1, tx, tz);
        double pblDepth = bilinearArray(pblDepthMeters, x0, x1, z0, z1, tx, tz);
        double frontogenesis = bilinearArray(frontogenesis01, x0, x1, z0, z1, tx, tz);
        double jetLift = bilinearArray(jetLift01, x0, x1, z0, z1, tx, tz);
        double frontLift = bilinearArray(frontLift01, x0, x1, z0, z1, tx, tz);
        AtmosphericProfile profile = profileAt(x, z, timeSeconds);
        ConvectiveDiagnostics diagnostics = ConvectiveDiagnostics.analyze(profile);
        double lowLevelInversion = Math.max(
            0.0D,
            profile.levels()
                .get(1).temperatureCelsius
                - profile.levels()
                    .get(0).temperatureCelsius);
        double cap = clamp01(
            Math.max(0.0D, -diagnostics.cinJPerKg) / boundary.cinScaleJPerKg + lowLevelInversion / 4.0D);
        double pblDeficit = clamp01(1.0D - pblDepth / boundary.pblMaxMeters);
        double suppression = clamp01(cap + boundary.pblSuppressionWeight * pblDeficit);
        double initiation = clamp01(1.0D - suppression);
        double maxCloudLiquid = 0.0D;
        double maxCloudIce = 0.0D;
        double maxRain = 0.0D;
        double maxSnow = 0.0D;
        double maxGraupel = 0.0D;
        for (int k = 0; k < LEVELS; k++) {
            maxCloudLiquid = Math.max(maxCloudLiquid, bilinearColumn(cloudLiquid01, x0, x1, z0, z1, k, tx, tz));
            maxCloudIce = Math.max(maxCloudIce, bilinearColumn(cloudIce01, x0, x1, z0, z1, k, tx, tz));
            maxRain = Math.max(maxRain, bilinearColumn(rain01, x0, x1, z0, z1, k, tx, tz));
            maxSnow = Math.max(maxSnow, bilinearColumn(snow01, x0, x1, z0, z1, k, tx, tz));
            maxGraupel = Math.max(maxGraupel, bilinearColumn(graupel01, x0, x1, z0, z1, k, tx, tz));
        }
        int nearest = z0 * nx + x0;
        return new GridColumnSample(
            temperature,
            normalized,
            humidity,
            Temperature.dewPointCelsius(temperature, humidity),
            basePressure + pressurePerturb,
            pressurePerturb,
            elevation,
            windX,
            windZ,
            cloud,
            coldDepth,
            coldStrength,
            pblDepth,
            cap,
            diagnostics.cinJPerKg,
            diagnostics.capeJPerKg,
            diagnostics.bulkShearMps,
            frontogenesis,
            jetLift,
            frontLift,
            initiation,
            surfaceTypeOf(surfaceTypeOrdinal[nearest]),
            bilinearArray(terrainSlope01, x0, x1, z0, z1, tx, tz),
            bilinearArray(vegetation01, x0, x1, z0, z1, tx, tz),
            bilinearArray(surfaceMoisture01, x0, x1, z0, z1, tx, tz),
            bilinearArray(rootZoneMoisture01, x0, x1, z0, z1, tx, tz),
            bilinearArray(snowDepthMeters, x0, x1, z0, z1, tx, tz),
            bilinearArray(snowAlbedo01, x0, x1, z0, z1, tx, tz),
            bilinearArray(surfaceAlbedo01, x0, x1, z0, z1, tx, tz),
            bilinearArray(absorbedSolarWm2, x0, x1, z0, z1, tx, tz),
            bilinearArray(longwaveLossWm2, x0, x1, z0, z1, tx, tz),
            bilinearArray(netRadiationWm2, x0, x1, z0, z1, tx, tz),
            bilinearArray(sensibleHeatFluxWm2, x0, x1, z0, z1, tx, tz),
            bilinearArray(latentHeatFluxWm2, x0, x1, z0, z1, tx, tz),
            bilinearArray(orographicLift01, x0, x1, z0, z1, tx, tz),
            bilinearArray(rainShadow01, x0, x1, z0, z1, tx, tz),
            bilinearArray(terrainBlocking01, x0, x1, z0, z1, tx, tz),
            bilinearArray(precipitationProxy01, x0, x1, z0, z1, tx, tz),
            this.surface.enabled,
            terrain.enabled,
            microphysics.enabled,
            maxCloudLiquid,
            maxCloudIce,
            maxRain,
            maxSnow,
            maxGraupel,
            bilinearArray(precipitationFlux01, x0, x1, z0, z1, tx, tz),
            bilinearArray(surfaceRainRate01, x0, x1, z0, z1, tx, tz),
            bilinearArray(surfaceSnowRate01, x0, x1, z0, z1, tx, tz),
            bilinearArray(reflectivityDbz, x0, x1, z0, z1, tx, tz),
            microphysics.enabled ? bilinearArray(freezingLevelMeters, x0, x1, z0, z1, tx, tz) : Double.NaN,
            microphysics.enabled ? bilinearArray(snowLevelMeters, x0, x1, z0, z1, tx, tz) : Double.NaN,
            bilinearArray(subCloudEvaporation01, x0, x1, z0, z1, tx, tz),
            bilinearArray(precipitationEfficiency01, x0, x1, z0, z1, tx, tz));
    }

    public ClimateSample sampleClimate(double x, double z, double timeSeconds) {
        GridColumnSample column = sampleColumn(x, z);
        double dew = Temperature.dewPointCelsius(column.temperatureCelsius, column.relativeHumidity);
        double vapor = com.mrfuzzihead.fuzziweatherplus.climate.Humidity
            .vapourPressureHpa(column.temperatureCelsius, column.relativeHumidity);
        double mixing = com.mrfuzzihead.fuzziweatherplus.climate.Humidity
            .mixingRatioGPerKg(column.temperatureCelsius, column.relativeHumidity, column.pressureHpa);
        return new ClimateSample(
            column.temperatureCelsius,
            column.normalizedTemperature,
            column.relativeHumidity,
            column.elevationMeters,
            dew,
            column.pressureHpa,
            column.windXMps,
            column.windZMps,
            vapor,
            mixing,
            column.frontLift01);
    }

    public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
        if (!initialized) {
            throw new IllegalStateException("atmosphere grid is not initialized");
        }
        int nx = config.widthCells;
        int nz = config.heightCells;
        double gridX = (clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters - 0.5D;
        double gridZ = (clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters - 0.5D;
        int x0 = clampInt((int) Math.floor(gridX), 0, nx - 1);
        int z0 = clampInt((int) Math.floor(gridZ), 0, nz - 1);
        int x1 = Math.min(nx - 1, x0 + 1);
        int z1 = Math.min(nz - 1, z0 + 1);
        double tx = clamp01(gridX - Math.floor(gridX));
        double tz = clamp01(gridZ - Math.floor(gridZ));
        double elevation = bilinearArray(elevationMeters, x0, x1, z0, z1, tx, tz);
        double basePressure = bilinearArray(basePressureHpa, x0, x1, z0, z1, tx, tz);
        List<AtmosphericLevel> levels = new ArrayList<AtmosphericLevel>(LEVELS);
        for (int k = 0; k < LEVELS; k++) {
            double temperature = bilinearColumn(temperatureC, x0, x1, z0, z1, k, tx, tz);
            double humidity = clamp01(bilinearColumn(humidity01, x0, x1, z0, z1, k, tx, tz));
            double dew = Temperature.dewPointCelsius(temperature, humidity);
            double pressure = Math.max(
                50.0D,
                basePressure * Math.exp(-HEIGHTS[k] / PRESSURE_SCALE_HEIGHT_M)
                    + bilinearColumn(pressurePerturbHpa, x0, x1, z0, z1, k, tx, tz));
            double windX = bilinearColumn(windXMps, x0, x1, z0, z1, k, tx, tz);
            double windZ = bilinearColumn(windZMps, x0, x1, z0, z1, k, tx, tz);
            levels.add(new AtmosphericLevel(elevation + HEIGHTS[k], temperature, dew, pressure, windX, windZ));
        }
        return new AtmosphericProfile(levels);
    }

    public double windXMps(double x, double z) {
        return surfaceWindXMps(x, z);
    }

    public double windZMps(double x, double z) {
        return surfaceWindZMps(x, z);
    }

    public double surfaceWindXMps(double x, double z) {
        return bilinearPointField(windXMps, x, z, 0);
    }

    public double surfaceWindZMps(double x, double z) {
        return bilinearPointField(windZMps, x, z, 0);
    }

    public double moistureAt(double x, double z) {
        return clamp01(bilinearPointField(humidity01, x, z, 0));
    }

    public double temperatureNormalizedAt(double x, double z) {
        return clamp01(bilinearColField(normalizedTemperature, x, z));
    }

    public double surfaceTemperatureCelsius(double x, double z) {
        return bilinearPointField(temperatureC, x, z, 0);
    }

    public double frontLiftAt(double x, double z) {
        return clamp01(bilinearColField(frontLift01, x, z));
    }

    public double frontogenesisAt(double x, double z) {
        return clamp01(bilinearColField(frontogenesis01, x, z));
    }

    public double jetLiftAt(double x, double z) {
        return clamp01(bilinearColField(jetLift01, x, z));
    }

    public double coldPoolDepthAt(double x, double z) {
        return bilinearColField(coldPoolDepthMeters, x, z);
    }

    public SurfaceType surfaceTypeAt(double x, double z) {
        int nx = config.widthCells;
        int nz = config.heightCells;
        int i = clampInt(
            (int) Math.floor((clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters),
            0,
            nx - 1);
        int j = clampInt(
            (int) Math.floor((clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters),
            0,
            nz - 1);
        return surfaceTypeOf(surfaceTypeOrdinal[column(i, j)]);
    }

    public double slopeAt(double x, double z) {
        return bilinearColField(terrainSlope01, x, z);
    }

    public double surfaceMoistureAt(double x, double z) {
        return bilinearColField(surfaceMoisture01, x, z);
    }

    public double rootZoneMoistureAt(double x, double z) {
        return bilinearColField(rootZoneMoisture01, x, z);
    }

    public double snowDepthAt(double x, double z) {
        return bilinearColField(snowDepthMeters, x, z);
    }

    public double snowAlbedoAt(double x, double z) {
        return bilinearColField(snowAlbedo01, x, z);
    }

    public double surfaceAlbedoAt(double x, double z) {
        return bilinearColField(surfaceAlbedo01, x, z);
    }

    public double netRadiationAt(double x, double z) {
        return bilinearColField(netRadiationWm2, x, z);
    }

    public double absorbedSolarAt(double x, double z) {
        return bilinearColField(absorbedSolarWm2, x, z);
    }

    public double longwaveLossAt(double x, double z) {
        return bilinearColField(longwaveLossWm2, x, z);
    }

    public double orographicLiftAt(double x, double z) {
        return bilinearColField(orographicLift01, x, z);
    }

    public double rainShadowAt(double x, double z) {
        return bilinearColField(rainShadow01, x, z);
    }

    public double terrainBlockingAt(double x, double z) {
        return bilinearColField(terrainBlocking01, x, z);
    }

    public double precipitationProxyAt(double x, double z) {
        return bilinearColField(precipitationProxy01, x, z);
    }

    public double cloudLiquidAtLevel(double x, double z, int level) {
        return bilinearPointField(cloudLiquid01, x, z, clampInt(level, 0, LEVELS - 1));
    }

    public double cloudIceAtLevel(double x, double z, int level) {
        return bilinearPointField(cloudIce01, x, z, clampInt(level, 0, LEVELS - 1));
    }

    public double rainAtLevel(double x, double z, int level) {
        return bilinearPointField(rain01, x, z, clampInt(level, 0, LEVELS - 1));
    }

    public double snowAtLevel(double x, double z, int level) {
        return bilinearPointField(snow01, x, z, clampInt(level, 0, LEVELS - 1));
    }

    public double graupelAtLevel(double x, double z, int level) {
        return bilinearPointField(graupel01, x, z, clampInt(level, 0, LEVELS - 1));
    }

    public double precipitationFluxAt(double x, double z) {
        return bilinearColField(precipitationFlux01, x, z);
    }

    public double surfaceRainRateAt(double x, double z) {
        return bilinearColField(surfaceRainRate01, x, z);
    }

    public double surfaceSnowRateAt(double x, double z) {
        return bilinearColField(surfaceSnowRate01, x, z);
    }

    public double reflectivityAt(double x, double z) {
        return bilinearColField(reflectivityDbz, x, z);
    }

    public double freezingLevelAt(double x, double z) {
        return bilinearColField(freezingLevelMeters, x, z);
    }

    public double snowLevelAt(double x, double z) {
        return bilinearColField(snowLevelMeters, x, z);
    }

    public double subCloudEvaporationAt(double x, double z) {
        return bilinearColField(subCloudEvaporation01, x, z);
    }

    public double precipitationEfficiencyAt(double x, double z) {
        return bilinearColField(precipitationEfficiency01, x, z);
    }

    public double humidityAtLevel(double x, double z, int level) {
        return clamp01(bilinearPointField(humidity01, x, z, clampInt(level, 0, LEVELS - 1)));
    }

    public double cloudAtLevel(double x, double z, int level) {
        return clamp01(bilinearPointField(cloud01, x, z, clampInt(level, 0, LEVELS - 1)));
    }

    public double windXMpsAtLevel(double x, double z, int level) {
        return bilinearPointField(windXMps, x, z, clampInt(level, 0, LEVELS - 1));
    }

    public double windZMpsAtLevel(double x, double z, int level) {
        return bilinearPointField(windZMps, x, z, clampInt(level, 0, LEVELS - 1));
    }

    private double bilinearPointField(double[] field, double x, double z, int k) {
        int nx = config.widthCells;
        int nz = config.heightCells;
        double gridX = (clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters - 0.5D;
        double gridZ = (clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters - 0.5D;
        int x0 = clampInt((int) Math.floor(gridX), 0, nx - 1);
        int z0 = clampInt((int) Math.floor(gridZ), 0, nz - 1);
        int x1 = Math.min(nx - 1, x0 + 1);
        int z1 = Math.min(nz - 1, z0 + 1);
        double tx = clamp01(gridX - Math.floor(gridX));
        double tz = clamp01(gridZ - Math.floor(gridZ));
        return bilinearColumn(field, x0, x1, z0, z1, k, tx, tz);
    }

    private double bilinearColField(double[] field, double x, double z) {
        int nx = config.widthCells;
        int nz = config.heightCells;
        double gridX = (clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters - 0.5D;
        double gridZ = (clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters - 0.5D;
        int x0 = clampInt((int) Math.floor(gridX), 0, nx - 1);
        int z0 = clampInt((int) Math.floor(gridZ), 0, nz - 1);
        int x1 = Math.min(nx - 1, x0 + 1);
        int z1 = Math.min(nz - 1, z0 + 1);
        double tx = clamp01(gridX - Math.floor(gridX));
        double tz = clamp01(gridZ - Math.floor(gridZ));
        return bilinearArray(field, x0, x1, z0, z1, tx, tz);
    }

    public double initiationFactorAt(double x, double z) {
        return sampleColumn(x, z).initiationFactor01;
    }

    public boolean allowsInitiationAt(double x, double z) {
        return initiationFactorAt(x, z) >= boundary.minInitiationFactor;
    }

    /** Removes storm-consumed moisture from the nearest surface column and records the sink diagnostic. */
    public void consumeMoistureAt(double x, double z, double amount) {
        if (!initialized || !(amount > 0.0D) || !Double.isFinite(amount)) return;
        double[] before = conservation.enabled ? computeInventory() : null;
        int i = clampInt((int) Math.floor((x - originX) / config.cellSizeMeters), 0, config.widthCells - 1);
        int j = clampInt((int) Math.floor((z - originZ) / config.cellSizeMeters), 0, config.heightCells - 1);
        int surface = point(i, j, 0);
        humidity01[surface] = clamp01(humidity01[surface] - amount);
        feedbackMoistureSink += amount;
        if (conservation.enabled) {
            double[] after = computeInventory();
            budgetLedger.addStormHandoff(after[1] - before[1], after[2] - before[2]);
            budgetLedger.setCurrent(after[0], after[1], after[2]);
        }
        stateVersion++;
    }

    // ---------------------------------------------------------------------
    // Resolved convection initiation (M6.3b)
    // ---------------------------------------------------------------------

    private double convergence01AtCell(int i, int j) {
        int nx = config.widthCells;
        int nz = config.heightCells;
        int west = Math.max(0, i - 1);
        int east = Math.min(nx - 1, i + 1);
        int south = Math.max(0, j - 1);
        int north = Math.min(nz - 1, j + 1);
        double dxSpan = Math.max(1.0D, (east - west) * config.cellSizeMeters);
        double dzSpan = Math.max(1.0D, (north - south) * config.cellSizeMeters);
        double dudx = (windXMps[point(east, j, 0)] - windXMps[point(west, j, 0)]) / dxSpan;
        double dvdz = (windZMps[point(i, north, 0)] - windZMps[point(i, south, 0)]) / dzSpan;
        double divergence = dudx + dvdz;
        return clamp01(-divergence / DIVERGENCE_SCALE);
    }

    private double moistureFluxConvergence01AtCell(int i, int j) {
        int nx = config.widthCells;
        int nz = config.heightCells;
        int west = Math.max(0, i - 1);
        int east = Math.min(nx - 1, i + 1);
        int south = Math.max(0, j - 1);
        int north = Math.min(nz - 1, j + 1);
        double dxSpan = Math.max(1.0D, (east - west) * config.cellSizeMeters);
        double dzSpan = Math.max(1.0D, (north - south) * config.cellSizeMeters);
        double q = clamp01(humidity01[point(i, j, 0)]);
        double westFlux = windXMps[point(west, j, 0)] * clamp01(humidity01[point(west, j, 0)]);
        double eastFlux = windXMps[point(east, j, 0)] * clamp01(humidity01[point(east, j, 0)]);
        double southFlux = windZMps[point(i, south, 0)] * clamp01(humidity01[point(i, south, 0)]);
        double northFlux = windZMps[point(i, north, 0)] * clamp01(humidity01[point(i, north, 0)]);
        double dqdx = (eastFlux - westFlux) / dxSpan;
        double dqdz = (northFlux - southFlux) / dzSpan;
        return clamp01(-(dqdx + dqdz) / DIVERGENCE_SCALE_MOISTURE_FLUX);
    }

    private double lift01AtCell(int i, int j) {
        int col = column(i, j);
        double lift = Math.max(frontLift01[col], Math.max(jetLift01[col], orographicLift01[col]));
        double vertical = verticalMps[point(i, j, 1)] + verticalMps[point(i, j, 2)];
        if (vertical > 0.0D) {
            lift = Math.max(lift, clamp01(vertical / Math.max(0.1D, config.maxVerticalMps * 0.5D)));
        }
        return clamp01(lift);
    }

    public double lowLevelConvergence01At(double x, double z) {
        if (!initialized) return 0.0D;
        int i = clampInt(
            (int) Math.floor((clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters),
            0,
            config.widthCells - 1);
        int j = clampInt(
            (int) Math.floor((clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters),
            0,
            config.heightCells - 1);
        return convergence01AtCell(i, j);
    }

    public double moistureFluxConvergence01At(double x, double z) {
        if (!initialized) return 0.0D;
        int i = clampInt(
            (int) Math.floor((clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters),
            0,
            config.widthCells - 1);
        int j = clampInt(
            (int) Math.floor((clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters),
            0,
            config.heightCells - 1);
        return moistureFluxConvergence01AtCell(i, j);
    }

    public double lowLevelMoistureTransport01At(double x, double z) {
        if (!initialized) return 0.0D;
        int i = clampInt(
            (int) Math.floor((clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters),
            0,
            config.widthCells - 1);
        int j = clampInt(
            (int) Math.floor((clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters),
            0,
            config.heightCells - 1);
        double q = clamp01(humidity01[point(i, j, 0)]);
        return clamp01(Math.hypot(windXMps[point(i, j, 0)] * q, windZMps[point(i, j, 0)] * q) / 25.0D);
    }

    public ResolvedConvectionDiagnostics resolvedConvectionAt(double x, double z) {
        if (!initialized) {
            return ResolvedConvectionDiagnostics.disabled(0.0D, 0.0D);
        }
        int i = clampInt(
            (int) Math.floor((clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters),
            0,
            config.widthCells - 1);
        int j = clampInt(
            (int) Math.floor((clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters),
            0,
            config.heightCells - 1);
        GridColumnSample column = sampleColumn(cellCenterX(i), cellCenterZ(j));
        double convergence = convergence01AtCell(i, j);
        double fluxConvergence = moistureFluxConvergence01AtCell(i, j);
        double moisture = clamp01(humidity01[point(i, j, 0)]);
        double lift = lift01AtCell(i, j);
        double capeTerm = clamp01(column.capeJPerKg / 3000.0D);
        double cinMagnitude = Math.max(0.0D, -column.cinJPerKg);
        double cinFactor = 1.0D - clamp01(cinMagnitude / Math.max(1.0D, resolvedConvection.maxCinJPerKg));
        double score = clamp01(
            0.30D * capeTerm * cinFactor + 0.25D * convergence
                + 0.25D * fluxConvergence
                + 0.10D * moisture
                + 0.10D * lift);
        boolean triggerable = resolvedConvection.enabled && column.capeJPerKg >= resolvedConvection.minCapeJPerKg
            && cinMagnitude <= resolvedConvection.maxCinJPerKg
            && convergence >= resolvedConvection.minConvergence01
            && fluxConvergence >= resolvedConvection.minMoistureFluxConvergence01
            && moisture >= resolvedConvection.minMoisture01
            && lift >= resolvedConvection.minLift01
            && score >= resolvedConvection.minScore01;
        return new ResolvedConvectionDiagnostics(
            resolvedConvection.enabled,
            column.capeJPerKg,
            column.cinJPerKg,
            convergence,
            fluxConvergence,
            moisture,
            lift,
            score,
            triggerable);
    }

    /**
     * Deterministic resolved-convection candidates sorted by score then grid order. Evaluation is throttled by
     * {@link ResolvedConvectionConfig#evaluationIntervalSeconds}; cached candidates remain stable between updates and
     * are removed immediately when consumed by storm initiation.
     */
    public List<ResolvedConvectionCandidate> resolvedConvectionCandidates(double timeSeconds, int maxCandidates) {
        if (!resolvedConvection.enabled || !initialized) return java.util.Collections.emptyList();
        double now = Double.isFinite(timeSeconds) ? timeSeconds : this.timeSeconds;
        if (lastResolvedConvectionEvaluationSeconds == Double.NEGATIVE_INFINITY
            || now < lastResolvedConvectionEvaluationSeconds
            || now - lastResolvedConvectionEvaluationSeconds >= resolvedConvection.evaluationIntervalSeconds) {
            evaluateResolvedConvectionCandidates(now);
        }
        int limit = Math.max(1, Math.min(maxCandidates, resolvedConvectionCache.size()));
        if (limit >= resolvedConvectionCache.size())
            return new java.util.ArrayList<ResolvedConvectionCandidate>(resolvedConvectionCache);
        return new java.util.ArrayList<ResolvedConvectionCandidate>(resolvedConvectionCache.subList(0, limit));
    }

    private void evaluateResolvedConvectionCandidates(double now) {
        int nx = config.widthCells;
        int nz = config.heightCells;
        List<ResolvedConvectionCandidate> found = new ArrayList<ResolvedConvectionCandidate>();
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                if (now < resolvedConvectionCooldownUntil[col]) continue;
                double moisture = clamp01(humidity01[point(i, j, 0)]);
                if (moisture < resolvedConvection.minMoisture01) continue;
                double convergence = convergence01AtCell(i, j);
                if (convergence < resolvedConvection.minConvergence01) continue;
                double fluxConvergence = moistureFluxConvergence01AtCell(i, j);
                if (fluxConvergence < resolvedConvection.minMoistureFluxConvergence01) continue;
                double lift = lift01AtCell(i, j);
                if (lift < resolvedConvection.minLift01) continue;
                double x = cellCenterX(i);
                double z = cellCenterZ(j);
                GridColumnSample column = sampleColumn(x, z);
                double cinMagnitude = Math.max(0.0D, -column.cinJPerKg);
                if (column.capeJPerKg < resolvedConvection.minCapeJPerKg
                    || cinMagnitude > resolvedConvection.maxCinJPerKg) continue;
                double capeTerm = clamp01(column.capeJPerKg / 3000.0D);
                double cinFactor = 1.0D - clamp01(cinMagnitude / Math.max(1.0D, resolvedConvection.maxCinJPerKg));
                double score = clamp01(
                    0.30D * capeTerm * cinFactor + 0.25D * convergence
                        + 0.25D * fluxConvergence
                        + 0.10D * moisture
                        + 0.10D * lift);
                if (score < resolvedConvection.minScore01) continue;
                found.add(
                    new ResolvedConvectionCandidate(
                        i,
                        j,
                        x,
                        z,
                        score,
                        column.capeJPerKg,
                        column.cinJPerKg,
                        convergence,
                        fluxConvergence,
                        moisture,
                        lift,
                        resolvedConvection.consumeMoisture01,
                        resolvedConvection.consumeEnergyC));
            }
        }
        java.util.Collections.sort(found, new java.util.Comparator<ResolvedConvectionCandidate>() {

            @Override
            public int compare(ResolvedConvectionCandidate left, ResolvedConvectionCandidate right) {
                int score = Double.compare(right.score01, left.score01);
                if (score != 0) return score;
                int row = Integer.compare(left.cellZ, right.cellZ);
                if (row != 0) return row;
                return Integer.compare(left.cellX, right.cellX);
            }
        });
        int limit = Math.min(resolvedConvection.maxCandidatesPerEvaluation, found.size());
        List<ResolvedConvectionCandidate> limited = new ArrayList<ResolvedConvectionCandidate>(limit);
        for (int index = 0; index < limit; index++) limited.add(found.get(index));
        resolvedConvectionCache = java.util.Collections.unmodifiableList(limited);
        resolvedConvectionCandidateCount += limited.size();
        lastResolvedConvectionEvaluationSeconds = now;
    }

    /** True when resolved-convection consumption is enabled and this grid column is off cooldown. */
    public boolean canConsumeResolvedConvectionInitiation(double x, double z, double timeSeconds) {
        if (!resolvedConvection.enabled || !initialized) return false;
        int i = clampInt(
            (int) Math.floor((clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters),
            0,
            config.widthCells - 1);
        int j = clampInt(
            (int) Math.floor((clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters),
            0,
            config.heightCells - 1);
        double now = Double.isFinite(timeSeconds) ? timeSeconds : this.timeSeconds;
        return now >= resolvedConvectionCooldownUntil[column(i, j)];
    }

    /** Applies a resolved-convection initiation moisture/energy handoff to one grid cell. */
    public boolean consumeResolvedConvectionInitiation(double x, double z, double timeSeconds, double moistureAmount,
        double energyAmount) {
        if (!resolvedConvection.enabled || !initialized) return false;
        int i = clampInt(
            (int) Math.floor((clamp(x, originX, originX + extentMetersX()) - originX) / config.cellSizeMeters),
            0,
            config.widthCells - 1);
        int j = clampInt(
            (int) Math.floor((clamp(z, originZ, originZ + extentMetersZ()) - originZ) / config.cellSizeMeters),
            0,
            config.heightCells - 1);
        int col = column(i, j);
        double now = Double.isFinite(timeSeconds) ? timeSeconds : this.timeSeconds;
        if (now < resolvedConvectionCooldownUntil[col]) return false;
        double moisture = clamp01(Double.isFinite(moistureAmount) ? moistureAmount : 0.0D);
        double energy = Math.max(0.0D, Double.isFinite(energyAmount) ? energyAmount : 0.0D);
        double[] before = conservation.enabled ? computeInventory() : null;
        int surface = point(i, j, 0);
        int aloft = point(i, j, 1);
        humidity01[surface] = clamp01(humidity01[surface] - moisture * 0.65D);
        humidity01[aloft] = clamp01(humidity01[aloft] - moisture * 0.35D);
        temperatureC[surface] = clamp(temperatureC[surface] - energy * 0.6D, MIN_TEMP_C, MAX_TEMP_C);
        temperatureC[aloft] = clamp(temperatureC[aloft] - energy * 0.4D, MIN_TEMP_C, MAX_TEMP_C);
        resolvedConvectionCooldownUntil[col] = now + resolvedConvection.cooldownSeconds;
        resolvedConvectionTriggerCount++;
        resolvedConvectionConsumedMoisture += moisture;
        resolvedConvectionConsumedEnergyC += energy;
        removeCachedCandidate(i, j);
        if (conservation.enabled) {
            double[] after = computeInventory();
            budgetLedger.addResolvedConvection(after[1] - before[1], after[2] - before[2]);
            budgetLedger.setCurrent(after[0], after[1], after[2]);
        }
        stateVersion++;
        return true;
    }

    private void removeCachedCandidate(int cellX, int cellZ) {
        if (resolvedConvectionCache.isEmpty()) return;
        List<ResolvedConvectionCandidate> remaining = new ArrayList<ResolvedConvectionCandidate>(
            resolvedConvectionCache.size());
        for (ResolvedConvectionCandidate candidate : resolvedConvectionCache) {
            if (candidate.cellX != cellX || candidate.cellZ != cellZ) remaining.add(candidate);
        }
        resolvedConvectionCache = java.util.Collections.unmodifiableList(remaining);
    }

    public int resolvedConvectionCandidateCount() {
        return resolvedConvectionCandidateCount;
    }

    public int resolvedConvectionTriggerCount() {
        return resolvedConvectionTriggerCount;
    }

    public double resolvedConvectionConsumedMoisture() {
        return resolvedConvectionConsumedMoisture;
    }

    public double resolvedConvectionConsumedEnergyC() {
        return resolvedConvectionConsumedEnergyC;
    }

    public double meanHailMass01() {
        double sum = 0.0D;
        for (double v : hailMass01) sum += v;
        return hailMass01.length == 0 ? 0.0D : sum / hailMass01.length;
    }

    public double maxHailMass01() {
        double max = 0.0D;
        for (double v : hailMass01) if (v > max) max = v;
        return max;
    }

    public double meanHailMeanDiameterMm() {
        double sum = 0.0D;
        for (double v : hailMeanDiameterMm) sum += v;
        return hailMeanDiameterMm.length == 0 ? 0.0D : sum / hailMeanDiameterMm.length;
    }

    public double maxHailMaxDiameterMm() {
        double max = 0.0D;
        for (double v : hailMaxDiameterMm) if (v > max) max = v;
        return max;
    }

    public double meanAnvilIce01() {
        double sum = 0.0D;
        for (double v : anvilIce01) sum += v;
        return anvilIce01.length == 0 ? 0.0D : sum / anvilIce01.length;
    }

    public double maxAnvilIce01() {
        double max = 0.0D;
        for (double v : anvilIce01) if (v > max) max = v;
        return max;
    }

    public double meanOutflow01() {
        double sum = 0.0D;
        for (double v : outflow01) sum += v;
        return outflow01.length == 0 ? 0.0D : sum / outflow01.length;
    }

    public double maxOutflow01() {
        double max = 0.0D;
        for (double v : outflow01) if (v > max) max = v;
        return max;
    }

    public double[] oceanSstAnomalyC() {
        return oceanSstAnomalyC.clone();
    }

    public double[] oceanCurrentXMps() {
        return oceanCurrentXMps.clone();
    }

    public double[] oceanCurrentZMps() {
        return oceanCurrentZMps.clone();
    }

    public double[] oceanHeatTransport01() {
        return oceanHeatTransport01.clone();
    }

    public double[] landOceanRecycling01() {
        return landOceanRecycling01.clone();
    }

    public double[] runoff01() {
        return runoff01.clone();
    }

    public double[] riverFlow01() {
        return riverFlow01.clone();
    }

    public double[] floodStorage01() {
        return floodStorage01.clone();
    }

    public double[] wetSpellSeconds() {
        return wetSpellSeconds.clone();
    }

    public double[] drySpellSeconds() {
        return drySpellSeconds.clone();
    }

    public double[] wetDryMemory01() {
        return wetDryMemory01.clone();
    }

    public double oceanRecycledMoistureTotal01() {
        return oceanRecycledMoistureTotal01;
    }

    public double hydrologyRoutedTotal01() {
        return hydrologyRoutedTotal01;
    }

    public double hydrologyLateralTotal01() {
        return hydrologyLateralTotal01;
    }

    public double hydrologyFloodSpillTotal01() {
        return hydrologyFloodSpillTotal01;
    }

    public double meanSstAnomalyC() {
        double sum = 0.0D;
        for (double v : oceanSstAnomalyC) sum += v;
        return oceanSstAnomalyC.length == 0 ? 0.0D : sum / oceanSstAnomalyC.length;
    }

    public double maxAbsSstAnomalyC() {
        double max = 0.0D;
        for (double v : oceanSstAnomalyC) max = Math.max(max, Math.abs(v));
        return max;
    }

    public double meanOceanHeatTransport01() {
        double sum = 0.0D;
        for (double v : oceanHeatTransport01) sum += v;
        return oceanHeatTransport01.length == 0 ? 0.0D : sum / oceanHeatTransport01.length;
    }

    public double maxAbsOceanHeatTransport01() {
        double max = 0.0D;
        for (double v : oceanHeatTransport01) max = Math.max(max, Math.abs(v));
        return max;
    }

    public double maxOceanCurrentMps() {
        double max = 0.0D;
        for (int i = 0; i < oceanCurrentXMps.length; i++) {
            max = Math.max(max, Math.hypot(oceanCurrentXMps[i], oceanCurrentZMps[i]));
        }
        return max;
    }

    public double meanLandOceanRecycling01() {
        double sum = 0.0D;
        for (double v : landOceanRecycling01) sum += v;
        return landOceanRecycling01.length == 0 ? 0.0D : sum / landOceanRecycling01.length;
    }

    public double maxLandOceanRecycling01() {
        double max = 0.0D;
        for (double v : landOceanRecycling01) max = Math.max(max, v);
        return max;
    }

    public double meanRunoff01() {
        double sum = 0.0D;
        for (double v : runoff01) sum += v;
        return runoff01.length == 0 ? 0.0D : sum / runoff01.length;
    }

    public double maxRunoff01() {
        double max = 0.0D;
        for (double v : runoff01) max = Math.max(max, v);
        return max;
    }

    public double meanRiverFlow01() {
        double sum = 0.0D;
        for (double v : riverFlow01) sum += v;
        return riverFlow01.length == 0 ? 0.0D : sum / riverFlow01.length;
    }

    public double maxRiverFlow01() {
        double max = 0.0D;
        for (double v : riverFlow01) max = Math.max(max, v);
        return max;
    }

    public double meanFloodStorage01() {
        double sum = 0.0D;
        for (double v : floodStorage01) sum += v;
        return floodStorage01.length == 0 ? 0.0D : sum / floodStorage01.length;
    }

    public double maxFloodStorage01() {
        double max = 0.0D;
        for (double v : floodStorage01) max = Math.max(max, v);
        return max;
    }

    public double maxWetSpellSeconds() {
        double max = 0.0D;
        for (double v : wetSpellSeconds) max = Math.max(max, v);
        return max;
    }

    public double maxDrySpellSeconds() {
        double max = 0.0D;
        for (double v : drySpellSeconds) max = Math.max(max, v);
        return max;
    }

    public double meanWetDryMemory01() {
        double sum = 0.0D;
        for (double v : wetDryMemory01) sum += v;
        return wetDryMemory01.length == 0 ? 0.0D : sum / wetDryMemory01.length;
    }

    public GridDiagnostics diagnostics() {
        return new GridDiagnostics(this, initialized);
    }

    GridDiagnosticsSnapshot computeDiagnostics() {
        int nx = config.widthCells;
        int nz = config.heightCells;
        int points = config.pointCount();
        int columns = config.columnCount();
        GridDiagnosticsSnapshot d = new GridDiagnosticsSnapshot();
        double tempSum = 0.0D;
        double tempMin = Double.POSITIVE_INFINITY;
        double tempMax = Double.NEGATIVE_INFINITY;
        double humSum = 0.0D;
        double humMin = Double.POSITIVE_INFINITY;
        double humMax = Double.NEGATIVE_INFINITY;
        double pressureSum = 0.0D;
        double windMax = 0.0D;
        double cloudSum = 0.0D;
        double cloudMax = 0.0D;
        double verticalMax = 0.0D;
        double cloudLiquidSum = 0.0D;
        double cloudIceSum = 0.0D;
        double rainMax = 0.0D;
        double snowHydroMax = 0.0D;
        double graupelMax = 0.0D;
        for (int p = 0; p < points; p++) {
            tempSum += temperatureC[p];
            if (temperatureC[p] < tempMin) tempMin = temperatureC[p];
            if (temperatureC[p] > tempMax) tempMax = temperatureC[p];
            humSum += humidity01[p];
            if (humidity01[p] < humMin) humMin = humidity01[p];
            if (humidity01[p] > humMax) humMax = humidity01[p];
            pressureSum += pressurePerturbHpa[p];
            double wind = Math.hypot(windXMps[p], windZMps[p]);
            if (wind > windMax) windMax = wind;
            cloudSum += cloud01[p];
            if (cloud01[p] > cloudMax) cloudMax = cloud01[p];
            double vertical = Math.abs(verticalMps[p]);
            if (vertical > verticalMax) verticalMax = vertical;
            cloudLiquidSum += cloudLiquid01[p];
            cloudIceSum += cloudIce01[p];
            if (rain01[p] > rainMax) rainMax = rain01[p];
            if (snow01[p] > snowHydroMax) snowHydroMax = snow01[p];
            if (graupel01[p] > graupelMax) graupelMax = graupel01[p];
        }
        d.meanTemperatureC = tempSum / points;
        d.minTemperatureC = tempMin;
        d.maxTemperatureC = tempMax;
        d.meanHumidity = humSum / points;
        d.minHumidity = humMin;
        d.maxHumidity = humMax;
        d.meanPressurePerturbHpa = pressureSum / points;
        d.maxWindMps = windMax;
        d.meanCloud01 = cloudSum / points;
        d.maxCloud01 = cloudMax;

        double coldSum = 0.0D;
        double coldMax = 0.0D;
        double pblSum = 0.0D;
        double pblMin = Double.POSITIVE_INFINITY;
        double pblMax = Double.NEGATIVE_INFINITY;
        double cinSum = 0.0D;
        double cinMax = 0.0D;
        double initSum = 0.0D;
        double initMin = Double.POSITIVE_INFINITY;
        int suppressed = 0;
        double fgMax = 0.0D;
        double jetMax = 0.0D;
        int landCount = 0;
        int waterCount = 0;
        int iceCount = 0;
        int vegetationCount = 0;
        double slopeSum = 0.0D;
        double slopeMax = 0.0D;
        double surfaceMoistureSum = 0.0D;
        double rootMoistureSum = 0.0D;
        double snowSum = 0.0D;
        double snowMax = 0.0D;
        double snowAlbedoSum = 0.0D;
        double surfaceAlbedoSum = 0.0D;
        double absorbedSolarSum = 0.0D;
        double longwaveLossSum = 0.0D;
        double netMin = Double.POSITIVE_INFINITY;
        double netSum = 0.0D;
        double netMax = Double.NEGATIVE_INFINITY;
        double sensibleSum = 0.0D;
        double latentSum = 0.0D;
        double orographicMax = 0.0D;
        double rainShadowMax = 0.0D;
        double blockingMax = 0.0D;
        double precipitationProxyMax = 0.0D;
        double precipitationFluxSum = 0.0D;
        double precipitationFluxMax = 0.0D;
        double surfaceRainRateMax = 0.0D;
        double surfaceSnowRateMax = 0.0D;
        double reflectivitySum = 0.0D;
        double reflectivityMax = 0.0D;
        double freezingSum = 0.0D;
        double freezingMin = Double.POSITIVE_INFINITY;
        double freezingMax = Double.NEGATIVE_INFINITY;
        double snowLevelSum = 0.0D;
        double subCloudEvapSum = 0.0D;
        double subCloudEvapMax = 0.0D;
        double precipEffSum = 0.0D;
        double precipEffMax = 0.0D;
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                coldSum += coldPoolDepthMeters[col];
                if (coldPoolDepthMeters[col] > coldMax) coldMax = coldPoolDepthMeters[col];
                pblSum += pblDepthMeters[col];
                if (pblDepthMeters[col] < pblMin) pblMin = pblDepthMeters[col];
                if (pblDepthMeters[col] > pblMax) pblMax = pblDepthMeters[col];
                if (frontogenesis01[col] > fgMax) fgMax = frontogenesis01[col];
                if (jetLift01[col] > jetMax) jetMax = jetLift01[col];
                SurfaceType type = surfaceTypeOf(surfaceTypeOrdinal[col]);
                if (type == SurfaceType.LAND) landCount++;
                else if (type == SurfaceType.WATER) waterCount++;
                else if (type == SurfaceType.ICE) iceCount++;
                else if (type == SurfaceType.VEGETATION) vegetationCount++;
                slopeSum += terrainSlope01[col];
                if (terrainSlope01[col] > slopeMax) slopeMax = terrainSlope01[col];
                surfaceMoistureSum += surfaceMoisture01[col];
                rootMoistureSum += rootZoneMoisture01[col];
                snowSum += snowDepthMeters[col];
                if (snowDepthMeters[col] > snowMax) snowMax = snowDepthMeters[col];
                snowAlbedoSum += snowAlbedo01[col];
                surfaceAlbedoSum += surfaceAlbedo01[col];
                absorbedSolarSum += absorbedSolarWm2[col];
                longwaveLossSum += longwaveLossWm2[col];
                double net = netRadiationWm2[col];
                netSum += net;
                if (net < netMin) netMin = net;
                if (net > netMax) netMax = net;
                sensibleSum += sensibleHeatFluxWm2[col];
                latentSum += latentHeatFluxWm2[col];
                if (orographicLift01[col] > orographicMax) orographicMax = orographicLift01[col];
                if (rainShadow01[col] > rainShadowMax) rainShadowMax = rainShadow01[col];
                if (terrainBlocking01[col] > blockingMax) blockingMax = terrainBlocking01[col];
                if (precipitationProxy01[col] > precipitationProxyMax) {
                    precipitationProxyMax = precipitationProxy01[col];
                }
                precipitationFluxSum += precipitationFlux01[col];
                if (precipitationFlux01[col] > precipitationFluxMax) precipitationFluxMax = precipitationFlux01[col];
                if (surfaceRainRate01[col] > surfaceRainRateMax) surfaceRainRateMax = surfaceRainRate01[col];
                if (surfaceSnowRate01[col] > surfaceSnowRateMax) surfaceSnowRateMax = surfaceSnowRate01[col];
                reflectivitySum += reflectivityDbz[col];
                if (reflectivityDbz[col] > reflectivityMax) reflectivityMax = reflectivityDbz[col];
                freezingSum += freezingLevelMeters[col];
                if (freezingLevelMeters[col] < freezingMin) freezingMin = freezingLevelMeters[col];
                if (freezingLevelMeters[col] > freezingMax) freezingMax = freezingLevelMeters[col];
                snowLevelSum += snowLevelMeters[col];
                subCloudEvapSum += subCloudEvaporation01[col];
                if (subCloudEvaporation01[col] > subCloudEvapMax) {
                    subCloudEvapMax = subCloudEvaporation01[col];
                }
                precipEffSum += precipitationEfficiency01[col];
                if (precipitationEfficiency01[col] > precipEffMax) {
                    precipEffMax = precipitationEfficiency01[col];
                }
                GridColumnSample sample = sampleColumn(cellCenterX(i), cellCenterZ(j));
                cinSum += sample.cinJPerKg;
                if (sample.cinJPerKg > cinMax) cinMax = sample.cinJPerKg;
                initSum += sample.initiationFactor01;
                if (sample.initiationFactor01 < initMin) initMin = sample.initiationFactor01;
                if (sample.initiationFactor01 < boundary.minInitiationFactor) suppressed++;
            }
        }
        d.suppressedCellCount = suppressed;
        d.landCellCount = landCount;
        d.waterCellCount = waterCount;
        d.iceCellCount = iceCount;
        d.vegetationCellCount = vegetationCount;
        d.meanSlope01 = slopeSum / columns;
        d.maxSlope01 = slopeMax;
        d.meanSurfaceMoisture01 = surfaceMoistureSum / columns;
        d.meanRootZoneMoisture01 = rootMoistureSum / columns;
        d.meanSnowDepthMeters = snowSum / columns;
        d.maxSnowDepthMeters = snowMax;
        d.meanSnowAlbedo01 = snowAlbedoSum / columns;
        d.meanSurfaceAlbedo01 = surfaceAlbedoSum / columns;
        d.meanAbsorbedSolarWm2 = absorbedSolarSum / columns;
        d.meanLongwaveLossWm2 = longwaveLossSum / columns;
        d.minNetRadiationWm2 = netMin;
        d.meanNetRadiationWm2 = netSum / columns;
        d.maxNetRadiationWm2 = netMax;
        d.meanSensibleHeatFluxWm2 = sensibleSum / columns;
        d.meanLatentHeatFluxWm2 = latentSum / columns;
        d.maxOrographicLift01 = orographicMax;
        d.maxRainShadow01 = rainShadowMax;
        d.maxTerrainBlocking01 = blockingMax;
        d.maxPrecipitationProxy01 = precipitationProxyMax;
        d.meanCloudLiquid01 = cloudLiquidSum / points;
        d.meanCloudIce01 = cloudIceSum / points;
        d.maxRain01 = rainMax;
        d.maxSnow01 = snowHydroMax;
        d.maxGraupel01 = graupelMax;
        d.meanPrecipitationFlux01 = precipitationFluxSum / columns;
        d.maxPrecipitationFlux01 = precipitationFluxMax;
        d.maxSurfaceRainRate01 = surfaceRainRateMax;
        d.maxSurfaceSnowRate01 = surfaceSnowRateMax;
        d.meanReflectivityDbz = reflectivitySum / columns;
        d.maxReflectivityDbz = reflectivityMax;
        d.meanFreezingLevelMeters = freezingSum / columns;
        d.minFreezingLevelMeters = freezingMin;
        d.maxFreezingLevelMeters = freezingMax;
        d.meanSnowLevelMeters = snowLevelSum / columns;
        d.meanSubCloudEvaporation01 = subCloudEvapSum / columns;
        d.maxSubCloudEvaporation01 = subCloudEvapMax;
        d.meanPrecipitationEfficiency01 = precipEffSum / columns;
        d.maxPrecipitationEfficiency01 = precipEffMax;
        d.meanColdPoolDepthMeters = coldSum / columns;
        d.maxColdPoolDepthMeters = coldMax;
        d.meanPblDepthMeters = pblSum / columns;
        d.minPblDepthMeters = pblMin;
        d.maxPblDepthMeters = pblMax;
        d.meanCinJPerKg = cinSum / columns;
        d.maxCinJPerKg = cinMax;
        d.minInitiationFactor01 = initMin;
        d.meanInitiationFactor01 = initSum / columns;
        d.maxFrontogenesis01 = fgMax;
        d.maxJetLift01 = jetMax;
        d.maxVerticalMps = verticalMax;
        return d;
    }

    private double bilinearColumn(double[] field, int x0, int x1, int z0, int z1, int k, double tx, double tz) {
        double westSouth = field[point(x0, z0, k)];
        double eastSouth = field[point(x1, z0, k)];
        double westNorth = field[point(x0, z1, k)];
        double eastNorth = field[point(x1, z1, k)];
        double south = westSouth + (eastSouth - westSouth) * tx;
        double north = westNorth + (eastNorth - westNorth) * tx;
        return south + (north - south) * tz;
    }

    private double bilinearArray(double[] array, int x0, int x1, int z0, int z1, double tx, double tz) {
        int nx = config.widthCells;
        double westSouth = array[z0 * nx + x0];
        double eastSouth = array[z0 * nx + x1];
        double westNorth = array[z1 * nx + x0];
        double eastNorth = array[z1 * nx + x1];
        double south = westSouth + (eastSouth - westSouth) * tx;
        double north = westNorth + (eastNorth - westNorth) * tx;
        return south + (north - south) * tz;
    }

    // ---------------------------------------------------------------------
    // Snapshot / restore
    // ---------------------------------------------------------------------

    public Snapshot snapshot() {
        return new Snapshot(
            config.widthCells,
            config.heightCells,
            config.cellSizeMeters,
            originX,
            originZ,
            initialized,
            timeSeconds,
            pendingSeconds,
            updateCount,
            feedbackStormCount,
            feedbackMoistureSink,
            feedbackCoolingC,
            feedbackEvapReturn,
            feedbackColdPoolAddedMeters,
            feedbackWindPeakMps,
            temperatureC.clone(),
            humidity01.clone(),
            pressurePerturbHpa.clone(),
            windXMps.clone(),
            windZMps.clone(),
            verticalMps.clone(),
            cloud01.clone(),
            basePressureHpa.clone(),
            elevationMeters.clone(),
            normalizedTemperature.clone(),
            pblDepthMeters.clone(),
            coldPoolDepthMeters.clone(),
            coldPoolStrength01.clone(),
            frontogenesis01.clone(),
            jetLift01.clone(),
            frontLift01.clone(),
            surfaceTypeOrdinal.clone(),
            vegetation01.clone(),
            terrainSlope01.clone(),
            surfaceMoisture01.clone(),
            rootZoneMoisture01.clone(),
            snowDepthMeters.clone(),
            snowAlbedo01.clone(),
            surfaceAlbedo01.clone(),
            absorbedSolarWm2.clone(),
            longwaveLossWm2.clone(),
            netRadiationWm2.clone(),
            sensibleHeatFluxWm2.clone(),
            latentHeatFluxWm2.clone(),
            orographicLift01.clone(),
            rainShadow01.clone(),
            terrainBlocking01.clone(),
            precipitationProxy01.clone(),
            cloudLiquid01.clone(),
            cloudIce01.clone(),
            rain01.clone(),
            snow01.clone(),
            graupel01.clone(),
            precipitationFlux01.clone(),
            surfaceRainRate01.clone(),
            surfaceSnowRate01.clone(),
            reflectivityDbz.clone(),
            freezingLevelMeters.clone(),
            snowLevelMeters.clone(),
            subCloudEvaporation01.clone(),
            precipitationEfficiency01.clone(),
            airMass.clone(),
            budgetLedger.build(),
            resolvedConvectionCooldownUntil.clone(),
            resolvedConvectionCandidateCount,
            resolvedConvectionTriggerCount,
            resolvedConvectionConsumedMoisture,
            resolvedConvectionConsumedEnergyC,
            hailMass01.clone(),
            hailNumber01.clone(),
            hailMeanDiameterMm.clone(),
            hailMaxDiameterMm.clone(),
            anvilIce01.clone(),
            outflow01.clone(),
            new Snapshot.M63dState(
                oceanSstAnomalyC.clone(),
                oceanCurrentXMps.clone(),
                oceanCurrentZMps.clone(),
                oceanHeatTransport01.clone(),
                landOceanRecycling01.clone(),
                runoff01.clone(),
                riverFlow01.clone(),
                floodStorage01.clone(),
                wetSpellSeconds.clone(),
                drySpellSeconds.clone(),
                wetDryMemory01.clone(),
                oceanRecycledMoistureTotal01,
                hydrologyRoutedTotal01,
                hydrologyLateralTotal01,
                hydrologyFloodSpillTotal01,
                lastRegimeEnsoIndex,
                lastRegimeNaoIndex,
                lastRegimeMonsoonIndex,
                lastRegimeBlocking01,
                lastRegimeJetRegimeIndex,
                lastRegimeJetSpeedFactor,
                lastRegimeStormTrackShiftX,
                lastRegimeStormTrackShiftZ,
                lastRegimeWetDryIndex,
                lastRegimeTemperatureAnomalyC,
                lastRegimeMoistureAnomaly01,
                lastRegimeStormFrequencyMultiplier));
    }

    public void restore(Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        if (snapshot.widthCells != config.widthCells || snapshot.heightCells != config.heightCells
            || Math.abs(snapshot.cellSizeMeters - config.cellSizeMeters) > 1.0E-9D
            || Math.abs(snapshot.originX - originX) > 1.0E-6D
            || Math.abs(snapshot.originZ - originZ) > 1.0E-6D) {
            throw new IllegalArgumentException("atmosphere grid snapshot topology does not match");
        }
        requireLength(snapshot.temperatureC, config.pointCount(), "temperatureC");
        requireLength(snapshot.humidity01, config.pointCount(), "humidity01");
        requireLength(snapshot.pressurePerturbHpa, config.pointCount(), "pressurePerturbHpa");
        requireLength(snapshot.windXMps, config.pointCount(), "windXMps");
        requireLength(snapshot.windZMps, config.pointCount(), "windZMps");
        requireLength(snapshot.verticalMps, config.pointCount(), "verticalMps");
        requireLength(snapshot.cloud01, config.pointCount(), "cloud01");
        requireLength(snapshot.basePressureHpa, config.columnCount(), "basePressureHpa");
        requireLength(snapshot.elevationMeters, config.columnCount(), "elevationMeters");
        requireLength(snapshot.normalizedTemperature, config.columnCount(), "normalizedTemperature");
        requireLength(snapshot.pblDepthMeters, config.columnCount(), "pblDepthMeters");
        requireLength(snapshot.coldPoolDepthMeters, config.columnCount(), "coldPoolDepthMeters");
        requireLength(snapshot.coldPoolStrength01, config.columnCount(), "coldPoolStrength01");
        requireLength(snapshot.frontogenesis01, config.columnCount(), "frontogenesis01");
        requireLength(snapshot.jetLift01, config.columnCount(), "jetLift01");
        requireLength(snapshot.frontLift01, config.columnCount(), "frontLift01");
        requireLengthInt(snapshot.surfaceTypeOrdinal, config.columnCount(), "surfaceTypeOrdinal");
        requireLength(snapshot.vegetation01, config.columnCount(), "vegetation01");
        requireLength(snapshot.terrainSlope01, config.columnCount(), "terrainSlope01");
        requireLength(snapshot.surfaceMoisture01, config.columnCount(), "surfaceMoisture01");
        requireLength(snapshot.rootZoneMoisture01, config.columnCount(), "rootZoneMoisture01");
        requireLength(snapshot.snowDepthMeters, config.columnCount(), "snowDepthMeters");
        requireLength(snapshot.snowAlbedo01, config.columnCount(), "snowAlbedo01");
        requireLength(snapshot.surfaceAlbedo01, config.columnCount(), "surfaceAlbedo01");
        requireLength(snapshot.absorbedSolarWm2, config.columnCount(), "absorbedSolarWm2");
        requireLength(snapshot.longwaveLossWm2, config.columnCount(), "longwaveLossWm2");
        requireLength(snapshot.netRadiationWm2, config.columnCount(), "netRadiationWm2");
        requireLength(snapshot.sensibleHeatFluxWm2, config.columnCount(), "sensibleHeatFluxWm2");
        requireLength(snapshot.latentHeatFluxWm2, config.columnCount(), "latentHeatFluxWm2");
        requireLength(snapshot.orographicLift01, config.columnCount(), "orographicLift01");
        requireLength(snapshot.rainShadow01, config.columnCount(), "rainShadow01");
        requireLength(snapshot.terrainBlocking01, config.columnCount(), "terrainBlocking01");
        requireLength(snapshot.precipitationProxy01, config.columnCount(), "precipitationProxy01");
        requireLength(snapshot.cloudLiquid01, config.pointCount(), "cloudLiquid01");
        requireLength(snapshot.cloudIce01, config.pointCount(), "cloudIce01");
        requireLength(snapshot.rain01, config.pointCount(), "rain01");
        requireLength(snapshot.snow01, config.pointCount(), "snow01");
        requireLength(snapshot.graupel01, config.pointCount(), "graupel01");
        requireLength(snapshot.precipitationFlux01, config.columnCount(), "precipitationFlux01");
        requireLength(snapshot.surfaceRainRate01, config.columnCount(), "surfaceRainRate01");
        requireLength(snapshot.surfaceSnowRate01, config.columnCount(), "surfaceSnowRate01");
        requireLength(snapshot.reflectivityDbz, config.columnCount(), "reflectivityDbz");
        requireLength(snapshot.freezingLevelMeters, config.columnCount(), "freezingLevelMeters");
        requireLength(snapshot.snowLevelMeters, config.columnCount(), "snowLevelMeters");
        requireLength(snapshot.subCloudEvaporation01, config.columnCount(), "subCloudEvaporation01");
        requireLength(snapshot.precipitationEfficiency01, config.columnCount(), "precipitationEfficiency01");
        if (snapshot.surfaceTypeOrdinal == null || snapshot.surfaceTypeOrdinal.length != config.columnCount()) {
            throw new IllegalArgumentException("surfaceTypeOrdinal snapshot dimensions do not match");
        }
        if (!Double.isFinite(snapshot.timeSeconds) || !Double.isFinite(snapshot.pendingSeconds)
            || snapshot.pendingSeconds < 0.0D
            || snapshot.updateCount < 0L
            || snapshot.feedbackStormCount < 0
            || !Double.isFinite(snapshot.feedbackMoistureSink)
            || snapshot.feedbackMoistureSink < 0.0D
            || !Double.isFinite(snapshot.feedbackCoolingC)
            || snapshot.feedbackCoolingC < 0.0D
            || !Double.isFinite(snapshot.feedbackEvapReturn)
            || snapshot.feedbackEvapReturn < 0.0D
            || !Double.isFinite(snapshot.feedbackColdPoolAddedMeters)
            || snapshot.feedbackColdPoolAddedMeters < 0.0D
            || !Double.isFinite(snapshot.feedbackWindPeakMps)
            || snapshot.feedbackWindPeakMps < 0.0D) {
            throw new IllegalArgumentException("atmosphere grid snapshot contains invalid scalar state");
        }
        requireFinite(snapshot.temperatureC, "temperatureC");
        requireFinite(snapshot.humidity01, "humidity01");
        requireFinite(snapshot.pressurePerturbHpa, "pressurePerturbHpa");
        requireFinite(snapshot.windXMps, "windXMps");
        requireFinite(snapshot.windZMps, "windZMps");
        requireFinite(snapshot.verticalMps, "verticalMps");
        requireFinite(snapshot.cloud01, "cloud01");
        requireFinite(snapshot.basePressureHpa, "basePressureHpa");
        requireFinite(snapshot.elevationMeters, "elevationMeters");
        requireFinite(snapshot.normalizedTemperature, "normalizedTemperature");
        requireFinite(snapshot.pblDepthMeters, "pblDepthMeters");
        requireFinite(snapshot.coldPoolDepthMeters, "coldPoolDepthMeters");
        requireFinite(snapshot.coldPoolStrength01, "coldPoolStrength01");
        requireFinite(snapshot.frontogenesis01, "frontogenesis01");
        requireFinite(snapshot.jetLift01, "jetLift01");
        requireFinite(snapshot.frontLift01, "frontLift01");
        requireFinite(snapshot.vegetation01, "vegetation01");
        requireFinite(snapshot.terrainSlope01, "terrainSlope01");
        requireFinite(snapshot.surfaceMoisture01, "surfaceMoisture01");
        requireFinite(snapshot.rootZoneMoisture01, "rootZoneMoisture01");
        requireFinite(snapshot.snowDepthMeters, "snowDepthMeters");
        requireFinite(snapshot.snowAlbedo01, "snowAlbedo01");
        requireFinite(snapshot.surfaceAlbedo01, "surfaceAlbedo01");
        requireFinite(snapshot.absorbedSolarWm2, "absorbedSolarWm2");
        requireFinite(snapshot.longwaveLossWm2, "longwaveLossWm2");
        requireFinite(snapshot.netRadiationWm2, "netRadiationWm2");
        requireFinite(snapshot.sensibleHeatFluxWm2, "sensibleHeatFluxWm2");
        requireFinite(snapshot.latentHeatFluxWm2, "latentHeatFluxWm2");
        requireFinite(snapshot.orographicLift01, "orographicLift01");
        requireFinite(snapshot.rainShadow01, "rainShadow01");
        requireFinite(snapshot.terrainBlocking01, "terrainBlocking01");
        requireFinite(snapshot.precipitationProxy01, "precipitationProxy01");
        requireFinite(snapshot.cloudLiquid01, "cloudLiquid01");
        requireFinite(snapshot.cloudIce01, "cloudIce01");
        requireFinite(snapshot.rain01, "rain01");
        requireFinite(snapshot.snow01, "snow01");
        requireFinite(snapshot.graupel01, "graupel01");
        requireFinite(snapshot.precipitationFlux01, "precipitationFlux01");
        requireFinite(snapshot.surfaceRainRate01, "surfaceRainRate01");
        requireFinite(snapshot.surfaceSnowRate01, "surfaceSnowRate01");
        requireFinite(snapshot.reflectivityDbz, "reflectivityDbz");
        requireFinite(snapshot.freezingLevelMeters, "freezingLevelMeters");
        requireFinite(snapshot.snowLevelMeters, "snowLevelMeters");
        requireFinite(snapshot.subCloudEvaporation01, "subCloudEvaporation01");
        requireFinite(snapshot.precipitationEfficiency01, "precipitationEfficiency01");
        if (snapshot.airMass != null) {
            requireLength(snapshot.airMass, config.pointCount(), "airMass");
            requireFinite(snapshot.airMass, "airMass");
        }
        if (snapshot.resolvedConvectionCooldownUntil != null) {
            requireLength(
                snapshot.resolvedConvectionCooldownUntil,
                config.columnCount(),
                "resolvedConvectionCooldownUntil");
        }
        if (snapshot.hailMass01 != null) {
            requireLength(snapshot.hailMass01, config.pointCount(), "hailMass01");
            requireFinite(snapshot.hailMass01, "hailMass01");
        }
        if (snapshot.hailNumber01 != null) {
            requireLength(snapshot.hailNumber01, config.pointCount(), "hailNumber01");
            requireFinite(snapshot.hailNumber01, "hailNumber01");
        }
        if (snapshot.hailMeanDiameterMm != null) {
            requireLength(snapshot.hailMeanDiameterMm, config.columnCount(), "hailMeanDiameterMm");
            requireFinite(snapshot.hailMeanDiameterMm, "hailMeanDiameterMm");
        }
        if (snapshot.hailMaxDiameterMm != null) {
            requireLength(snapshot.hailMaxDiameterMm, config.columnCount(), "hailMaxDiameterMm");
            requireFinite(snapshot.hailMaxDiameterMm, "hailMaxDiameterMm");
        }
        if (snapshot.anvilIce01 != null) {
            requireLength(snapshot.anvilIce01, config.columnCount(), "anvilIce01");
            requireFinite(snapshot.anvilIce01, "anvilIce01");
        }
        if (snapshot.outflow01 != null) {
            requireLength(snapshot.outflow01, config.columnCount(), "outflow01");
            requireFinite(snapshot.outflow01, "outflow01");
        }
        AtmosphereGrid.Snapshot.M63dState m63d = snapshot.m63d;
        if (m63d != null) {
            requireLength(m63d.oceanSstAnomalyC, config.columnCount(), "oceanSstAnomalyC");
            requireLength(m63d.oceanCurrentXMps, config.columnCount(), "oceanCurrentXMps");
            requireLength(m63d.oceanCurrentZMps, config.columnCount(), "oceanCurrentZMps");
            requireLength(m63d.oceanHeatTransport01, config.columnCount(), "oceanHeatTransport01");
            requireLength(m63d.landOceanRecycling01, config.columnCount(), "landOceanRecycling01");
            requireLength(m63d.runoff01, config.columnCount(), "runoff01");
            requireLength(m63d.riverFlow01, config.columnCount(), "riverFlow01");
            requireLength(m63d.floodStorage01, config.columnCount(), "floodStorage01");
            requireLength(m63d.wetSpellSeconds, config.columnCount(), "wetSpellSeconds");
            requireLength(m63d.drySpellSeconds, config.columnCount(), "drySpellSeconds");
            requireLength(m63d.wetDryMemory01, config.columnCount(), "wetDryMemory01");
            requireFinite(m63d.oceanSstAnomalyC, "oceanSstAnomalyC");
            requireFinite(m63d.oceanCurrentXMps, "oceanCurrentXMps");
            requireFinite(m63d.oceanCurrentZMps, "oceanCurrentZMps");
            requireFinite(m63d.oceanHeatTransport01, "oceanHeatTransport01");
            requireFinite(m63d.landOceanRecycling01, "landOceanRecycling01");
            requireFinite(m63d.runoff01, "runoff01");
            requireFinite(m63d.riverFlow01, "riverFlow01");
            requireFinite(m63d.floodStorage01, "floodStorage01");
            requireFinite(m63d.wetSpellSeconds, "wetSpellSeconds");
            requireFinite(m63d.drySpellSeconds, "drySpellSeconds");
            requireFinite(m63d.wetDryMemory01, "wetDryMemory01");
        }

        System.arraycopy(snapshot.temperatureC, 0, temperatureC, 0, temperatureC.length);
        System.arraycopy(snapshot.humidity01, 0, humidity01, 0, humidity01.length);
        System.arraycopy(snapshot.pressurePerturbHpa, 0, pressurePerturbHpa, 0, pressurePerturbHpa.length);
        System.arraycopy(snapshot.windXMps, 0, windXMps, 0, windXMps.length);
        System.arraycopy(snapshot.windZMps, 0, windZMps, 0, windZMps.length);
        System.arraycopy(snapshot.verticalMps, 0, verticalMps, 0, verticalMps.length);
        System.arraycopy(snapshot.cloud01, 0, cloud01, 0, cloud01.length);
        System.arraycopy(snapshot.basePressureHpa, 0, basePressureHpa, 0, basePressureHpa.length);
        System.arraycopy(snapshot.elevationMeters, 0, elevationMeters, 0, elevationMeters.length);
        System.arraycopy(snapshot.normalizedTemperature, 0, normalizedTemperature, 0, normalizedTemperature.length);
        System.arraycopy(snapshot.pblDepthMeters, 0, pblDepthMeters, 0, pblDepthMeters.length);
        System.arraycopy(snapshot.coldPoolDepthMeters, 0, coldPoolDepthMeters, 0, coldPoolDepthMeters.length);
        System.arraycopy(snapshot.coldPoolStrength01, 0, coldPoolStrength01, 0, coldPoolStrength01.length);
        System.arraycopy(snapshot.frontogenesis01, 0, frontogenesis01, 0, frontogenesis01.length);
        System.arraycopy(snapshot.jetLift01, 0, jetLift01, 0, jetLift01.length);
        System.arraycopy(snapshot.frontLift01, 0, frontLift01, 0, frontLift01.length);
        System.arraycopy(snapshot.surfaceTypeOrdinal, 0, surfaceTypeOrdinal, 0, surfaceTypeOrdinal.length);
        System.arraycopy(snapshot.vegetation01, 0, vegetation01, 0, vegetation01.length);
        System.arraycopy(snapshot.terrainSlope01, 0, terrainSlope01, 0, terrainSlope01.length);
        System.arraycopy(snapshot.surfaceMoisture01, 0, surfaceMoisture01, 0, surfaceMoisture01.length);
        System.arraycopy(snapshot.rootZoneMoisture01, 0, rootZoneMoisture01, 0, rootZoneMoisture01.length);
        System.arraycopy(snapshot.snowDepthMeters, 0, snowDepthMeters, 0, snowDepthMeters.length);
        System.arraycopy(snapshot.snowAlbedo01, 0, snowAlbedo01, 0, snowAlbedo01.length);
        System.arraycopy(snapshot.surfaceAlbedo01, 0, surfaceAlbedo01, 0, surfaceAlbedo01.length);
        System.arraycopy(snapshot.absorbedSolarWm2, 0, absorbedSolarWm2, 0, absorbedSolarWm2.length);
        System.arraycopy(snapshot.longwaveLossWm2, 0, longwaveLossWm2, 0, longwaveLossWm2.length);
        System.arraycopy(snapshot.netRadiationWm2, 0, netRadiationWm2, 0, netRadiationWm2.length);
        System.arraycopy(snapshot.sensibleHeatFluxWm2, 0, sensibleHeatFluxWm2, 0, sensibleHeatFluxWm2.length);
        System.arraycopy(snapshot.latentHeatFluxWm2, 0, latentHeatFluxWm2, 0, latentHeatFluxWm2.length);
        System.arraycopy(snapshot.orographicLift01, 0, orographicLift01, 0, orographicLift01.length);
        System.arraycopy(snapshot.rainShadow01, 0, rainShadow01, 0, rainShadow01.length);
        System.arraycopy(snapshot.terrainBlocking01, 0, terrainBlocking01, 0, terrainBlocking01.length);
        System.arraycopy(snapshot.precipitationProxy01, 0, precipitationProxy01, 0, precipitationProxy01.length);
        System.arraycopy(snapshot.cloudLiquid01, 0, cloudLiquid01, 0, cloudLiquid01.length);
        System.arraycopy(snapshot.cloudIce01, 0, cloudIce01, 0, cloudIce01.length);
        System.arraycopy(snapshot.rain01, 0, rain01, 0, rain01.length);
        System.arraycopy(snapshot.snow01, 0, snow01, 0, snow01.length);
        System.arraycopy(snapshot.graupel01, 0, graupel01, 0, graupel01.length);
        System.arraycopy(snapshot.precipitationFlux01, 0, precipitationFlux01, 0, precipitationFlux01.length);
        System.arraycopy(snapshot.surfaceRainRate01, 0, surfaceRainRate01, 0, surfaceRainRate01.length);
        System.arraycopy(snapshot.surfaceSnowRate01, 0, surfaceSnowRate01, 0, surfaceSnowRate01.length);
        System.arraycopy(snapshot.reflectivityDbz, 0, reflectivityDbz, 0, reflectivityDbz.length);
        System.arraycopy(snapshot.freezingLevelMeters, 0, freezingLevelMeters, 0, freezingLevelMeters.length);
        System.arraycopy(snapshot.snowLevelMeters, 0, snowLevelMeters, 0, snowLevelMeters.length);
        System.arraycopy(snapshot.subCloudEvaporation01, 0, subCloudEvaporation01, 0, subCloudEvaporation01.length);
        System.arraycopy(
            snapshot.precipitationEfficiency01,
            0,
            precipitationEfficiency01,
            0,
            precipitationEfficiency01.length);
        this.initialized = snapshot.initialized;
        this.timeSeconds = snapshot.timeSeconds;
        this.pendingSeconds = snapshot.pendingSeconds;
        this.updateCount = snapshot.updateCount;
        this.feedbackStormCount = snapshot.feedbackStormCount;
        this.feedbackMoistureSink = snapshot.feedbackMoistureSink;
        this.feedbackCoolingC = snapshot.feedbackCoolingC;
        this.feedbackEvapReturn = snapshot.feedbackEvapReturn;
        this.feedbackColdPoolAddedMeters = snapshot.feedbackColdPoolAddedMeters;
        this.feedbackWindPeakMps = snapshot.feedbackWindPeakMps;
        if (snapshot.airMass == null) java.util.Arrays.fill(airMass, 1.0D);
        else System.arraycopy(snapshot.airMass, 0, airMass, 0, airMass.length);
        if (snapshot.hailMass01 == null) java.util.Arrays.fill(hailMass01, 0.0D);
        else System.arraycopy(snapshot.hailMass01, 0, hailMass01, 0, hailMass01.length);
        if (snapshot.hailNumber01 == null) java.util.Arrays.fill(hailNumber01, 0.0D);
        else System.arraycopy(snapshot.hailNumber01, 0, hailNumber01, 0, hailNumber01.length);
        if (snapshot.hailMeanDiameterMm == null) java.util.Arrays.fill(hailMeanDiameterMm, 0.0D);
        else System.arraycopy(snapshot.hailMeanDiameterMm, 0, hailMeanDiameterMm, 0, hailMeanDiameterMm.length);
        if (snapshot.hailMaxDiameterMm == null) java.util.Arrays.fill(hailMaxDiameterMm, 0.0D);
        else System.arraycopy(snapshot.hailMaxDiameterMm, 0, hailMaxDiameterMm, 0, hailMaxDiameterMm.length);
        if (snapshot.anvilIce01 == null) java.util.Arrays.fill(anvilIce01, 0.0D);
        else System.arraycopy(snapshot.anvilIce01, 0, anvilIce01, 0, anvilIce01.length);
        if (snapshot.outflow01 == null) java.util.Arrays.fill(outflow01, 0.0D);
        else System.arraycopy(snapshot.outflow01, 0, outflow01, 0, outflow01.length);
        if (m63d == null) {
            java.util.Arrays.fill(oceanSstAnomalyC, 0.0D);
            java.util.Arrays.fill(oceanCurrentXMps, 0.0D);
            java.util.Arrays.fill(oceanCurrentZMps, 0.0D);
            java.util.Arrays.fill(oceanHeatTransport01, 0.0D);
            java.util.Arrays.fill(landOceanRecycling01, 0.0D);
            java.util.Arrays.fill(runoff01, 0.0D);
            java.util.Arrays.fill(riverFlow01, 0.0D);
            java.util.Arrays.fill(floodStorage01, 0.0D);
            java.util.Arrays.fill(wetSpellSeconds, 0.0D);
            java.util.Arrays.fill(drySpellSeconds, 0.0D);
            java.util.Arrays.fill(wetDryMemory01, 0.0D);
            oceanRecycledMoistureTotal01 = 0.0D;
            hydrologyRoutedTotal01 = 0.0D;
            hydrologyLateralTotal01 = 0.0D;
            hydrologyFloodSpillTotal01 = 0.0D;
            lastRegimeEnsoIndex = 0.0D;
            lastRegimeNaoIndex = 0.0D;
            lastRegimeMonsoonIndex = 0.0D;
            lastRegimeBlocking01 = 0.0D;
            lastRegimeJetRegimeIndex = 0.0D;
            lastRegimeJetSpeedFactor = 1.0D;
            lastRegimeStormTrackShiftX = 0.0D;
            lastRegimeStormTrackShiftZ = 0.0D;
            lastRegimeWetDryIndex = 0.0D;
            lastRegimeTemperatureAnomalyC = 0.0D;
            lastRegimeMoistureAnomaly01 = 0.0D;
            lastRegimeStormFrequencyMultiplier = 1.0D;
        } else {
            System.arraycopy(m63d.oceanSstAnomalyC, 0, oceanSstAnomalyC, 0, oceanSstAnomalyC.length);
            System.arraycopy(m63d.oceanCurrentXMps, 0, oceanCurrentXMps, 0, oceanCurrentXMps.length);
            System.arraycopy(m63d.oceanCurrentZMps, 0, oceanCurrentZMps, 0, oceanCurrentZMps.length);
            System.arraycopy(m63d.oceanHeatTransport01, 0, oceanHeatTransport01, 0, oceanHeatTransport01.length);
            System.arraycopy(m63d.landOceanRecycling01, 0, landOceanRecycling01, 0, landOceanRecycling01.length);
            System.arraycopy(m63d.runoff01, 0, runoff01, 0, runoff01.length);
            System.arraycopy(m63d.riverFlow01, 0, riverFlow01, 0, riverFlow01.length);
            System.arraycopy(m63d.floodStorage01, 0, floodStorage01, 0, floodStorage01.length);
            System.arraycopy(m63d.wetSpellSeconds, 0, wetSpellSeconds, 0, wetSpellSeconds.length);
            System.arraycopy(m63d.drySpellSeconds, 0, drySpellSeconds, 0, drySpellSeconds.length);
            System.arraycopy(m63d.wetDryMemory01, 0, wetDryMemory01, 0, wetDryMemory01.length);
            oceanRecycledMoistureTotal01 = m63d.oceanRecycledMoistureTotal01;
            hydrologyRoutedTotal01 = m63d.hydrologyRoutedTotal01;
            hydrologyLateralTotal01 = m63d.hydrologyLateralTotal01;
            hydrologyFloodSpillTotal01 = m63d.hydrologyFloodSpillTotal01;
            lastRegimeEnsoIndex = m63d.lastRegimeEnsoIndex;
            lastRegimeNaoIndex = m63d.lastRegimeNaoIndex;
            lastRegimeMonsoonIndex = m63d.lastRegimeMonsoonIndex;
            lastRegimeBlocking01 = m63d.lastRegimeBlocking01;
            lastRegimeJetRegimeIndex = m63d.lastRegimeJetRegimeIndex;
            lastRegimeJetSpeedFactor = m63d.lastRegimeJetSpeedFactor;
            lastRegimeStormTrackShiftX = m63d.lastRegimeStormTrackShiftX;
            lastRegimeStormTrackShiftZ = m63d.lastRegimeStormTrackShiftZ;
            lastRegimeWetDryIndex = m63d.lastRegimeWetDryIndex;
            lastRegimeTemperatureAnomalyC = m63d.lastRegimeTemperatureAnomalyC;
            lastRegimeMoistureAnomaly01 = m63d.lastRegimeMoistureAnomaly01;
            lastRegimeStormFrequencyMultiplier = m63d.lastRegimeStormFrequencyMultiplier;
        }
        if (snapshot.resolvedConvectionCooldownUntil == null) {
            java.util.Arrays.fill(resolvedConvectionCooldownUntil, Double.NEGATIVE_INFINITY);
        } else {
            System.arraycopy(
                snapshot.resolvedConvectionCooldownUntil,
                0,
                resolvedConvectionCooldownUntil,
                0,
                resolvedConvectionCooldownUntil.length);
        }
        resolvedConvectionCandidateCount = Math.max(0, snapshot.resolvedConvectionCandidateCount);
        resolvedConvectionTriggerCount = Math.max(0, snapshot.resolvedConvectionTriggerCount);
        resolvedConvectionConsumedMoisture = nonNegativeSnapshot(snapshot.resolvedConvectionConsumedMoisture);
        resolvedConvectionConsumedEnergyC = nonNegativeSnapshot(snapshot.resolvedConvectionConsumedEnergyC);
        resolvedConvectionCache = java.util.Collections.emptyList();
        lastResolvedConvectionEvaluationSeconds = Double.NEGATIVE_INFINITY;
        double[] beforeClamp = conservation.enabled ? computeInventory() : null;
        clampAll(config.widthCells, config.heightCells);
        double[] afterClamp = conservation.enabled ? computeInventory() : null;
        if (conservation.enabled) {
            if (snapshot.budgetLedger != null && snapshot.budgetLedger.enabled) {
                budgetLedger.restore(snapshot.budgetLedger);
                if (beforeClamp != null && afterClamp != null) {
                    budgetLedger.addDissipation(
                        beforeClamp[0] - afterClamp[0],
                        beforeClamp[1] - afterClamp[1],
                        beforeClamp[2] - afterClamp[2]);
                    budgetLedger.setCurrent(afterClamp[0], afterClamp[1], afterClamp[2]);
                }
            } else if (afterClamp != null) {
                budgetLedger.reset(true, afterClamp[0], afterClamp[1], afterClamp[2]);
            }
        } else {
            budgetLedger.reset(false, 0.0D, 0.0D, 0.0D);
        }
        stateVersion++;
    }

    private static double nonNegativeSnapshot(double value) {
        return Double.isFinite(value) && value > 0.0D ? value : 0.0D;
    }

    private static void requireLength(double[] values, int expected, String name) {
        if (values == null || values.length != expected) {
            throw new IllegalArgumentException(name + " snapshot dimensions do not match");
        }
    }

    private static void requireLengthInt(int[] values, int expected, String name) {
        if (values == null || values.length != expected) {
            throw new IllegalArgumentException(name + " snapshot dimensions do not match");
        }
    }

    private static void requireFinite(double[] values, String name) {
        for (double value : values) {
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException(name + " snapshot contains a non-finite value");
            }
        }
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private int point(int i, int j, int k) {
        return (k * config.heightCells + j) * config.widthCells + i;
    }

    private int column(int i, int j) {
        return j * config.widthCells + i;
    }

    private double cellCenterX(int i) {
        return originX + (i + 0.5D) * config.cellSizeMeters;
    }

    private double cellCenterZ(int j) {
        return originZ + (j + 0.5D) * config.cellSizeMeters;
    }

    private double sampleLevel(double[] field, double gridX, double gridZ, int k) {
        int nx = config.widthCells;
        int nz = config.heightCells;
        int x0 = clampInt((int) Math.floor(gridX), 0, nx - 1);
        int z0 = clampInt((int) Math.floor(gridZ), 0, nz - 1);
        int x1 = Math.min(nx - 1, x0 + 1);
        int z1 = Math.min(nz - 1, z0 + 1);
        double tx = clamp01(gridX - Math.floor(gridX));
        double tz = clamp01(gridZ - Math.floor(gridZ));
        double westSouth = field[point(x0, z0, k)];
        double eastSouth = field[point(x1, z0, k)];
        double westNorth = field[point(x0, z1, k)];
        double eastNorth = field[point(x1, z1, k)];
        double south = westSouth + (eastSouth - westSouth) * tx;
        double north = westNorth + (eastNorth - westNorth) * tx;
        return south + (north - south) * tz;
    }

    private static void copy(double[] source, double[] destination) {
        System.arraycopy(source, 0, destination, 0, source.length);
    }

    private static double humidityFromDewPoint(double dewPointCelsius, double temperatureCelsius) {
        double dewKelvin = dewPointCelsius + 243.04D;
        double tempKelvin = temperatureCelsius + 243.04D;
        if (Math.abs(dewKelvin) < 1.0E-9D || Math.abs(tempKelvin) < 1.0E-9D) return 0.5D;
        double exponent = 17.625D * dewPointCelsius / dewKelvin - 17.625D * temperatureCelsius / tempKelvin;
        return clamp01(Math.exp(exponent));
    }

    private static int clampInt(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static double clamp01(double value) {
        if (!(value > 0.0D)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    private static double finiteOrZero(double value) {
        return Double.isNaN(value) || Double.isInfinite(value) ? 0.0D : value;
    }

    private static double finiteOrDefault(double value, double fallback) {
        return Double.isNaN(value) || Double.isInfinite(value) ? fallback : value;
    }

    /** Complete immutable grid snapshot including pending cadence and feedback counters. */
    public static final class Snapshot {

        public final int widthCells;
        public final int heightCells;
        public final double cellSizeMeters;
        public final double originX;
        public final double originZ;
        public final boolean initialized;
        public final double timeSeconds;
        public final double pendingSeconds;
        public final long updateCount;
        public final int feedbackStormCount;
        public final double feedbackMoistureSink;
        public final double feedbackCoolingC;
        public final double feedbackEvapReturn;
        public final double feedbackColdPoolAddedMeters;
        public final double feedbackWindPeakMps;
        public final double[] temperatureC;
        public final double[] humidity01;
        public final double[] pressurePerturbHpa;
        public final double[] windXMps;
        public final double[] windZMps;
        public final double[] verticalMps;
        public final double[] cloud01;
        public final double[] basePressureHpa;
        public final double[] elevationMeters;
        public final double[] normalizedTemperature;
        public final double[] pblDepthMeters;
        public final double[] coldPoolDepthMeters;
        public final double[] coldPoolStrength01;
        public final double[] frontogenesis01;
        public final double[] jetLift01;
        public final double[] frontLift01;
        public final int[] surfaceTypeOrdinal;
        public final double[] vegetation01;
        public final double[] terrainSlope01;
        public final double[] surfaceMoisture01;
        public final double[] rootZoneMoisture01;
        public final double[] snowDepthMeters;
        public final double[] snowAlbedo01;
        public final double[] surfaceAlbedo01;
        public final double[] absorbedSolarWm2;
        public final double[] longwaveLossWm2;
        public final double[] netRadiationWm2;
        public final double[] sensibleHeatFluxWm2;
        public final double[] latentHeatFluxWm2;
        public final double[] orographicLift01;
        public final double[] rainShadow01;
        public final double[] terrainBlocking01;
        public final double[] precipitationProxy01;
        public final double[] cloudLiquid01;
        public final double[] cloudIce01;
        public final double[] rain01;
        public final double[] snow01;
        public final double[] graupel01;
        public final double[] precipitationFlux01;
        public final double[] surfaceRainRate01;
        public final double[] surfaceSnowRate01;
        public final double[] reflectivityDbz;
        public final double[] freezingLevelMeters;
        public final double[] snowLevelMeters;
        public final double[] subCloudEvaporation01;
        public final double[] precipitationEfficiency01;
        public final double[] airMass;
        public final GridBudgetLedger budgetLedger;
        public final double[] resolvedConvectionCooldownUntil;
        public final int resolvedConvectionCandidateCount;
        public final int resolvedConvectionTriggerCount;
        public final double resolvedConvectionConsumedMoisture;
        public final double resolvedConvectionConsumedEnergyC;
        public final double[] hailMass01;
        public final double[] hailNumber01;
        public final double[] hailMeanDiameterMm;
        public final double[] hailMaxDiameterMm;
        public final double[] anvilIce01;
        public final double[] outflow01;
        /** Optional M6.3d ocean/hydrology/regime coupling state; zero defaults for older snapshots. */
        public final M63dState m63d;

        /** Optional M6.3d grid-side state bundled to keep older snapshot constructors compatible. */
        public static final class M63dState {

            public final double[] oceanSstAnomalyC;
            public final double[] oceanCurrentXMps;
            public final double[] oceanCurrentZMps;
            public final double[] oceanHeatTransport01;
            public final double[] landOceanRecycling01;
            public final double[] runoff01;
            public final double[] riverFlow01;
            public final double[] floodStorage01;
            public final double[] wetSpellSeconds;
            public final double[] drySpellSeconds;
            public final double[] wetDryMemory01;
            public final double oceanRecycledMoistureTotal01;
            public final double hydrologyRoutedTotal01;
            public final double hydrologyLateralTotal01;
            public final double hydrologyFloodSpillTotal01;
            public final double lastRegimeEnsoIndex;
            public final double lastRegimeNaoIndex;
            public final double lastRegimeMonsoonIndex;
            public final double lastRegimeBlocking01;
            public final double lastRegimeJetRegimeIndex;
            public final double lastRegimeJetSpeedFactor;
            public final double lastRegimeStormTrackShiftX;
            public final double lastRegimeStormTrackShiftZ;
            public final double lastRegimeWetDryIndex;
            public final double lastRegimeTemperatureAnomalyC;
            public final double lastRegimeMoistureAnomaly01;
            public final double lastRegimeStormFrequencyMultiplier;

            public M63dState(double[] oceanSstAnomalyC, double[] oceanCurrentXMps, double[] oceanCurrentZMps,
                double[] oceanHeatTransport01, double[] landOceanRecycling01, double[] runoff01, double[] riverFlow01,
                double[] floodStorage01, double[] wetSpellSeconds, double[] drySpellSeconds, double[] wetDryMemory01,
                double oceanRecycledMoistureTotal01, double hydrologyRoutedTotal01, double hydrologyLateralTotal01,
                double hydrologyFloodSpillTotal01, double lastRegimeEnsoIndex, double lastRegimeNaoIndex,
                double lastRegimeMonsoonIndex, double lastRegimeBlocking01, double lastRegimeJetRegimeIndex,
                double lastRegimeJetSpeedFactor, double lastRegimeStormTrackShiftX, double lastRegimeStormTrackShiftZ,
                double lastRegimeWetDryIndex, double lastRegimeTemperatureAnomalyC, double lastRegimeMoistureAnomaly01,
                double lastRegimeStormFrequencyMultiplier) {
                this.oceanSstAnomalyC = oceanSstAnomalyC == null ? new double[0] : oceanSstAnomalyC.clone();
                this.oceanCurrentXMps = oceanCurrentXMps == null ? new double[0] : oceanCurrentXMps.clone();
                this.oceanCurrentZMps = oceanCurrentZMps == null ? new double[0] : oceanCurrentZMps.clone();
                this.oceanHeatTransport01 = oceanHeatTransport01 == null ? new double[0] : oceanHeatTransport01.clone();
                this.landOceanRecycling01 = landOceanRecycling01 == null ? new double[0] : landOceanRecycling01.clone();
                this.runoff01 = runoff01 == null ? new double[0] : runoff01.clone();
                this.riverFlow01 = riverFlow01 == null ? new double[0] : riverFlow01.clone();
                this.floodStorage01 = floodStorage01 == null ? new double[0] : floodStorage01.clone();
                this.wetSpellSeconds = wetSpellSeconds == null ? new double[0] : wetSpellSeconds.clone();
                this.drySpellSeconds = drySpellSeconds == null ? new double[0] : drySpellSeconds.clone();
                this.wetDryMemory01 = wetDryMemory01 == null ? new double[0] : wetDryMemory01.clone();
                this.oceanRecycledMoistureTotal01 = oceanRecycledMoistureTotal01;
                this.hydrologyRoutedTotal01 = hydrologyRoutedTotal01;
                this.hydrologyLateralTotal01 = hydrologyLateralTotal01;
                this.hydrologyFloodSpillTotal01 = hydrologyFloodSpillTotal01;
                this.lastRegimeEnsoIndex = lastRegimeEnsoIndex;
                this.lastRegimeNaoIndex = lastRegimeNaoIndex;
                this.lastRegimeMonsoonIndex = lastRegimeMonsoonIndex;
                this.lastRegimeBlocking01 = lastRegimeBlocking01;
                this.lastRegimeJetRegimeIndex = lastRegimeJetRegimeIndex;
                this.lastRegimeJetSpeedFactor = lastRegimeJetSpeedFactor;
                this.lastRegimeStormTrackShiftX = lastRegimeStormTrackShiftX;
                this.lastRegimeStormTrackShiftZ = lastRegimeStormTrackShiftZ;
                this.lastRegimeWetDryIndex = lastRegimeWetDryIndex;
                this.lastRegimeTemperatureAnomalyC = lastRegimeTemperatureAnomalyC;
                this.lastRegimeMoistureAnomaly01 = lastRegimeMoistureAnomaly01;
                this.lastRegimeStormFrequencyMultiplier = lastRegimeStormFrequencyMultiplier;
            }

            public static M63dState zeros(int columns) {
                return new M63dState(
                    new double[columns],
                    new double[columns],
                    new double[columns],
                    new double[columns],
                    new double[columns],
                    new double[columns],
                    new double[columns],
                    new double[columns],
                    new double[columns],
                    new double[columns],
                    new double[columns],
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D,
                    1.0D,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D,
                    1.0D);
            }

            public M63dState copy() {
                return new M63dState(
                    oceanSstAnomalyC,
                    oceanCurrentXMps,
                    oceanCurrentZMps,
                    oceanHeatTransport01,
                    landOceanRecycling01,
                    runoff01,
                    riverFlow01,
                    floodStorage01,
                    wetSpellSeconds,
                    drySpellSeconds,
                    wetDryMemory01,
                    oceanRecycledMoistureTotal01,
                    hydrologyRoutedTotal01,
                    hydrologyLateralTotal01,
                    hydrologyFloodSpillTotal01,
                    lastRegimeEnsoIndex,
                    lastRegimeNaoIndex,
                    lastRegimeMonsoonIndex,
                    lastRegimeBlocking01,
                    lastRegimeJetRegimeIndex,
                    lastRegimeJetSpeedFactor,
                    lastRegimeStormTrackShiftX,
                    lastRegimeStormTrackShiftZ,
                    lastRegimeWetDryIndex,
                    lastRegimeTemperatureAnomalyC,
                    lastRegimeMoistureAnomaly01,
                    lastRegimeStormFrequencyMultiplier);
            }
        }

        /** Legacy M6.2c snapshot constructor; new surface/terrain microphysics state is initialized safely. */
        public Snapshot(int widthCells, int heightCells, double cellSizeMeters, double originX, double originZ,
            boolean initialized, double timeSeconds, double pendingSeconds, long updateCount, int feedbackStormCount,
            double feedbackMoistureSink, double feedbackCoolingC, double feedbackEvapReturn,
            double feedbackColdPoolAddedMeters, double feedbackWindPeakMps, double[] temperatureC, double[] humidity01,
            double[] pressurePerturbHpa, double[] windXMps, double[] windZMps, double[] verticalMps, double[] cloud01,
            double[] basePressureHpa, double[] elevationMeters, double[] normalizedTemperature, double[] pblDepthMeters,
            double[] coldPoolDepthMeters, double[] coldPoolStrength01, double[] frontogenesis01, double[] jetLift01,
            double[] frontLift01) {
            this(
                widthCells,
                heightCells,
                cellSizeMeters,
                originX,
                originZ,
                initialized,
                timeSeconds,
                pendingSeconds,
                updateCount,
                feedbackStormCount,
                feedbackMoistureSink,
                feedbackCoolingC,
                feedbackEvapReturn,
                feedbackColdPoolAddedMeters,
                feedbackWindPeakMps,
                temperatureC,
                humidity01,
                pressurePerturbHpa,
                windXMps,
                windZMps,
                verticalMps,
                cloud01,
                basePressureHpa,
                elevationMeters,
                normalizedTemperature,
                pblDepthMeters,
                coldPoolDepthMeters,
                coldPoolStrength01,
                frontogenesis01,
                jetLift01,
                frontLift01,
                defaultSurfaceTypes(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultValue(widthCells * heightCells, 0.5D),
                defaultValue(widthCells * heightCells, 0.5D),
                defaultZeros(widthCells * heightCells),
                defaultValue(widthCells * heightCells, 0.55D),
                defaultValue(widthCells * heightCells, SurfaceType.LAND.baseAlbedo),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells));
        }

        /** Full M6.2d snapshot including surface/terrain state; microphysics arrays default to zero. */
        public Snapshot(int widthCells, int heightCells, double cellSizeMeters, double originX, double originZ,
            boolean initialized, double timeSeconds, double pendingSeconds, long updateCount, int feedbackStormCount,
            double feedbackMoistureSink, double feedbackCoolingC, double feedbackEvapReturn,
            double feedbackColdPoolAddedMeters, double feedbackWindPeakMps, double[] temperatureC, double[] humidity01,
            double[] pressurePerturbHpa, double[] windXMps, double[] windZMps, double[] verticalMps, double[] cloud01,
            double[] basePressureHpa, double[] elevationMeters, double[] normalizedTemperature, double[] pblDepthMeters,
            double[] coldPoolDepthMeters, double[] coldPoolStrength01, double[] frontogenesis01, double[] jetLift01,
            double[] frontLift01, int[] surfaceTypeOrdinal, double[] vegetation01, double[] terrainSlope01,
            double[] surfaceMoisture01, double[] rootZoneMoisture01, double[] snowDepthMeters, double[] snowAlbedo01,
            double[] surfaceAlbedo01, double[] absorbedSolarWm2, double[] longwaveLossWm2, double[] netRadiationWm2,
            double[] sensibleHeatFluxWm2, double[] latentHeatFluxWm2, double[] orographicLift01, double[] rainShadow01,
            double[] terrainBlocking01, double[] precipitationProxy01) {
            this(
                widthCells,
                heightCells,
                cellSizeMeters,
                originX,
                originZ,
                initialized,
                timeSeconds,
                pendingSeconds,
                updateCount,
                feedbackStormCount,
                feedbackMoistureSink,
                feedbackCoolingC,
                feedbackEvapReturn,
                feedbackColdPoolAddedMeters,
                feedbackWindPeakMps,
                temperatureC,
                humidity01,
                pressurePerturbHpa,
                windXMps,
                windZMps,
                verticalMps,
                cloud01,
                basePressureHpa,
                elevationMeters,
                normalizedTemperature,
                pblDepthMeters,
                coldPoolDepthMeters,
                coldPoolStrength01,
                frontogenesis01,
                jetLift01,
                frontLift01,
                surfaceTypeOrdinal,
                vegetation01,
                terrainSlope01,
                surfaceMoisture01,
                rootZoneMoisture01,
                snowDepthMeters,
                snowAlbedo01,
                surfaceAlbedo01,
                absorbedSolarWm2,
                longwaveLossWm2,
                netRadiationWm2,
                sensibleHeatFluxWm2,
                latentHeatFluxWm2,
                orographicLift01,
                rainShadow01,
                terrainBlocking01,
                precipitationProxy01,
                defaultZeros(widthCells * heightCells * AtmosphereGridConfig.LEVEL_COUNT),
                defaultZeros(widthCells * heightCells * AtmosphereGridConfig.LEVEL_COUNT),
                defaultZeros(widthCells * heightCells * AtmosphereGridConfig.LEVEL_COUNT),
                defaultZeros(widthCells * heightCells * AtmosphereGridConfig.LEVEL_COUNT),
                defaultZeros(widthCells * heightCells * AtmosphereGridConfig.LEVEL_COUNT),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells),
                defaultZeros(widthCells * heightCells));
        }

        /** Full M6.2e snapshot including hydrometeor and precipitation state. */
        public Snapshot(int widthCells, int heightCells, double cellSizeMeters, double originX, double originZ,
            boolean initialized, double timeSeconds, double pendingSeconds, long updateCount, int feedbackStormCount,
            double feedbackMoistureSink, double feedbackCoolingC, double feedbackEvapReturn,
            double feedbackColdPoolAddedMeters, double feedbackWindPeakMps, double[] temperatureC, double[] humidity01,
            double[] pressurePerturbHpa, double[] windXMps, double[] windZMps, double[] verticalMps, double[] cloud01,
            double[] basePressureHpa, double[] elevationMeters, double[] normalizedTemperature, double[] pblDepthMeters,
            double[] coldPoolDepthMeters, double[] coldPoolStrength01, double[] frontogenesis01, double[] jetLift01,
            double[] frontLift01, int[] surfaceTypeOrdinal, double[] vegetation01, double[] terrainSlope01,
            double[] surfaceMoisture01, double[] rootZoneMoisture01, double[] snowDepthMeters, double[] snowAlbedo01,
            double[] surfaceAlbedo01, double[] absorbedSolarWm2, double[] longwaveLossWm2, double[] netRadiationWm2,
            double[] sensibleHeatFluxWm2, double[] latentHeatFluxWm2, double[] orographicLift01, double[] rainShadow01,
            double[] terrainBlocking01, double[] precipitationProxy01, double[] cloudLiquid01, double[] cloudIce01,
            double[] rain01, double[] snow01, double[] graupel01, double[] precipitationFlux01,
            double[] surfaceRainRate01, double[] surfaceSnowRate01, double[] reflectivityDbz,
            double[] freezingLevelMeters, double[] snowLevelMeters, double[] subCloudEvaporation01,
            double[] precipitationEfficiency01) {
            this(
                widthCells,
                heightCells,
                cellSizeMeters,
                originX,
                originZ,
                initialized,
                timeSeconds,
                pendingSeconds,
                updateCount,
                feedbackStormCount,
                feedbackMoistureSink,
                feedbackCoolingC,
                feedbackEvapReturn,
                feedbackColdPoolAddedMeters,
                feedbackWindPeakMps,
                temperatureC,
                humidity01,
                pressurePerturbHpa,
                windXMps,
                windZMps,
                verticalMps,
                cloud01,
                basePressureHpa,
                elevationMeters,
                normalizedTemperature,
                pblDepthMeters,
                coldPoolDepthMeters,
                coldPoolStrength01,
                frontogenesis01,
                jetLift01,
                frontLift01,
                surfaceTypeOrdinal,
                vegetation01,
                terrainSlope01,
                surfaceMoisture01,
                rootZoneMoisture01,
                snowDepthMeters,
                snowAlbedo01,
                surfaceAlbedo01,
                absorbedSolarWm2,
                longwaveLossWm2,
                netRadiationWm2,
                sensibleHeatFluxWm2,
                latentHeatFluxWm2,
                orographicLift01,
                rainShadow01,
                terrainBlocking01,
                precipitationProxy01,
                cloudLiquid01,
                cloudIce01,
                rain01,
                snow01,
                graupel01,
                precipitationFlux01,
                surfaceRainRate01,
                surfaceSnowRate01,
                reflectivityDbz,
                freezingLevelMeters,
                snowLevelMeters,
                subCloudEvaporation01,
                precipitationEfficiency01,
                null,
                null,
                null,
                0,
                0,
                0.0D,
                0.0D);
        }

        /** Full M6.3b snapshot including conservative air-mass density, ledger and resolved-convection state. */
        public Snapshot(int widthCells, int heightCells, double cellSizeMeters, double originX, double originZ,
            boolean initialized, double timeSeconds, double pendingSeconds, long updateCount, int feedbackStormCount,
            double feedbackMoistureSink, double feedbackCoolingC, double feedbackEvapReturn,
            double feedbackColdPoolAddedMeters, double feedbackWindPeakMps, double[] temperatureC, double[] humidity01,
            double[] pressurePerturbHpa, double[] windXMps, double[] windZMps, double[] verticalMps, double[] cloud01,
            double[] basePressureHpa, double[] elevationMeters, double[] normalizedTemperature, double[] pblDepthMeters,
            double[] coldPoolDepthMeters, double[] coldPoolStrength01, double[] frontogenesis01, double[] jetLift01,
            double[] frontLift01, int[] surfaceTypeOrdinal, double[] vegetation01, double[] terrainSlope01,
            double[] surfaceMoisture01, double[] rootZoneMoisture01, double[] snowDepthMeters, double[] snowAlbedo01,
            double[] surfaceAlbedo01, double[] absorbedSolarWm2, double[] longwaveLossWm2, double[] netRadiationWm2,
            double[] sensibleHeatFluxWm2, double[] latentHeatFluxWm2, double[] orographicLift01, double[] rainShadow01,
            double[] terrainBlocking01, double[] precipitationProxy01, double[] cloudLiquid01, double[] cloudIce01,
            double[] rain01, double[] snow01, double[] graupel01, double[] precipitationFlux01,
            double[] surfaceRainRate01, double[] surfaceSnowRate01, double[] reflectivityDbz,
            double[] freezingLevelMeters, double[] snowLevelMeters, double[] subCloudEvaporation01,
            double[] precipitationEfficiency01, double[] airMass, GridBudgetLedger budgetLedger,
            double[] resolvedConvectionCooldownUntil, int resolvedConvectionCandidateCount,
            int resolvedConvectionTriggerCount, double resolvedConvectionConsumedMoisture,
            double resolvedConvectionConsumedEnergyC) {
            this(
                widthCells,
                heightCells,
                cellSizeMeters,
                originX,
                originZ,
                initialized,
                timeSeconds,
                pendingSeconds,
                updateCount,
                feedbackStormCount,
                feedbackMoistureSink,
                feedbackCoolingC,
                feedbackEvapReturn,
                feedbackColdPoolAddedMeters,
                feedbackWindPeakMps,
                temperatureC,
                humidity01,
                pressurePerturbHpa,
                windXMps,
                windZMps,
                verticalMps,
                cloud01,
                basePressureHpa,
                elevationMeters,
                normalizedTemperature,
                pblDepthMeters,
                coldPoolDepthMeters,
                coldPoolStrength01,
                frontogenesis01,
                jetLift01,
                frontLift01,
                surfaceTypeOrdinal,
                vegetation01,
                terrainSlope01,
                surfaceMoisture01,
                rootZoneMoisture01,
                snowDepthMeters,
                snowAlbedo01,
                surfaceAlbedo01,
                absorbedSolarWm2,
                longwaveLossWm2,
                netRadiationWm2,
                sensibleHeatFluxWm2,
                latentHeatFluxWm2,
                orographicLift01,
                rainShadow01,
                terrainBlocking01,
                precipitationProxy01,
                cloudLiquid01,
                cloudIce01,
                rain01,
                snow01,
                graupel01,
                precipitationFlux01,
                surfaceRainRate01,
                surfaceSnowRate01,
                reflectivityDbz,
                freezingLevelMeters,
                snowLevelMeters,
                subCloudEvaporation01,
                precipitationEfficiency01,
                airMass,
                budgetLedger,
                resolvedConvectionCooldownUntil,
                resolvedConvectionCandidateCount,
                resolvedConvectionTriggerCount,
                resolvedConvectionConsumedMoisture,
                resolvedConvectionConsumedEnergyC,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
        }

        /** Full M6.3c snapshot including optional microphysics fidelity arrays. */
        public Snapshot(int widthCells, int heightCells, double cellSizeMeters, double originX, double originZ,
            boolean initialized, double timeSeconds, double pendingSeconds, long updateCount, int feedbackStormCount,
            double feedbackMoistureSink, double feedbackCoolingC, double feedbackEvapReturn,
            double feedbackColdPoolAddedMeters, double feedbackWindPeakMps, double[] temperatureC, double[] humidity01,
            double[] pressurePerturbHpa, double[] windXMps, double[] windZMps, double[] verticalMps, double[] cloud01,
            double[] basePressureHpa, double[] elevationMeters, double[] normalizedTemperature, double[] pblDepthMeters,
            double[] coldPoolDepthMeters, double[] coldPoolStrength01, double[] frontogenesis01, double[] jetLift01,
            double[] frontLift01, int[] surfaceTypeOrdinal, double[] vegetation01, double[] terrainSlope01,
            double[] surfaceMoisture01, double[] rootZoneMoisture01, double[] snowDepthMeters, double[] snowAlbedo01,
            double[] surfaceAlbedo01, double[] absorbedSolarWm2, double[] longwaveLossWm2, double[] netRadiationWm2,
            double[] sensibleHeatFluxWm2, double[] latentHeatFluxWm2, double[] orographicLift01, double[] rainShadow01,
            double[] terrainBlocking01, double[] precipitationProxy01, double[] cloudLiquid01, double[] cloudIce01,
            double[] rain01, double[] snow01, double[] graupel01, double[] precipitationFlux01,
            double[] surfaceRainRate01, double[] surfaceSnowRate01, double[] reflectivityDbz,
            double[] freezingLevelMeters, double[] snowLevelMeters, double[] subCloudEvaporation01,
            double[] precipitationEfficiency01, double[] airMass, GridBudgetLedger budgetLedger,
            double[] resolvedConvectionCooldownUntil, int resolvedConvectionCandidateCount,
            int resolvedConvectionTriggerCount, double resolvedConvectionConsumedMoisture,
            double resolvedConvectionConsumedEnergyC, double[] hailMass01, double[] hailNumber01,
            double[] hailMeanDiameterMm, double[] hailMaxDiameterMm, double[] anvilIce01, double[] outflow01,
            M63dState m63d) {
            this.widthCells = widthCells;
            this.heightCells = heightCells;
            this.cellSizeMeters = cellSizeMeters;
            this.originX = originX;
            this.originZ = originZ;
            this.initialized = initialized;
            this.timeSeconds = timeSeconds;
            this.pendingSeconds = pendingSeconds;
            this.updateCount = updateCount;
            this.feedbackStormCount = feedbackStormCount;
            this.feedbackMoistureSink = feedbackMoistureSink;
            this.feedbackCoolingC = feedbackCoolingC;
            this.feedbackEvapReturn = feedbackEvapReturn;
            this.feedbackColdPoolAddedMeters = feedbackColdPoolAddedMeters;
            this.feedbackWindPeakMps = feedbackWindPeakMps;
            this.temperatureC = temperatureC == null ? null : temperatureC.clone();
            this.humidity01 = humidity01 == null ? null : humidity01.clone();
            this.pressurePerturbHpa = pressurePerturbHpa == null ? null : pressurePerturbHpa.clone();
            this.windXMps = windXMps == null ? null : windXMps.clone();
            this.windZMps = windZMps == null ? null : windZMps.clone();
            this.verticalMps = verticalMps == null ? null : verticalMps.clone();
            this.cloud01 = cloud01 == null ? null : cloud01.clone();
            this.basePressureHpa = basePressureHpa == null ? null : basePressureHpa.clone();
            this.elevationMeters = elevationMeters == null ? null : elevationMeters.clone();
            this.normalizedTemperature = normalizedTemperature == null ? null : normalizedTemperature.clone();
            this.pblDepthMeters = pblDepthMeters == null ? null : pblDepthMeters.clone();
            this.coldPoolDepthMeters = coldPoolDepthMeters == null ? null : coldPoolDepthMeters.clone();
            this.coldPoolStrength01 = coldPoolStrength01 == null ? null : coldPoolStrength01.clone();
            this.frontogenesis01 = frontogenesis01 == null ? null : frontogenesis01.clone();
            this.jetLift01 = jetLift01 == null ? null : jetLift01.clone();
            this.frontLift01 = frontLift01 == null ? null : frontLift01.clone();
            this.surfaceTypeOrdinal = surfaceTypeOrdinal == null ? null : surfaceTypeOrdinal.clone();
            this.vegetation01 = vegetation01 == null ? null : vegetation01.clone();
            this.terrainSlope01 = terrainSlope01 == null ? null : terrainSlope01.clone();
            this.surfaceMoisture01 = surfaceMoisture01 == null ? null : surfaceMoisture01.clone();
            this.rootZoneMoisture01 = rootZoneMoisture01 == null ? null : rootZoneMoisture01.clone();
            this.snowDepthMeters = snowDepthMeters == null ? null : snowDepthMeters.clone();
            this.snowAlbedo01 = snowAlbedo01 == null ? null : snowAlbedo01.clone();
            this.surfaceAlbedo01 = surfaceAlbedo01 == null ? null : surfaceAlbedo01.clone();
            this.absorbedSolarWm2 = absorbedSolarWm2 == null ? null : absorbedSolarWm2.clone();
            this.longwaveLossWm2 = longwaveLossWm2 == null ? null : longwaveLossWm2.clone();
            this.netRadiationWm2 = netRadiationWm2 == null ? null : netRadiationWm2.clone();
            this.sensibleHeatFluxWm2 = sensibleHeatFluxWm2 == null ? null : sensibleHeatFluxWm2.clone();
            this.latentHeatFluxWm2 = latentHeatFluxWm2 == null ? null : latentHeatFluxWm2.clone();
            this.orographicLift01 = orographicLift01 == null ? null : orographicLift01.clone();
            this.rainShadow01 = rainShadow01 == null ? null : rainShadow01.clone();
            this.terrainBlocking01 = terrainBlocking01 == null ? null : terrainBlocking01.clone();
            this.precipitationProxy01 = precipitationProxy01 == null ? null : precipitationProxy01.clone();
            this.cloudLiquid01 = cloudLiquid01 == null ? null : cloudLiquid01.clone();
            this.cloudIce01 = cloudIce01 == null ? null : cloudIce01.clone();
            this.rain01 = rain01 == null ? null : rain01.clone();
            this.snow01 = snow01 == null ? null : snow01.clone();
            this.graupel01 = graupel01 == null ? null : graupel01.clone();
            this.precipitationFlux01 = precipitationFlux01 == null ? null : precipitationFlux01.clone();
            this.surfaceRainRate01 = surfaceRainRate01 == null ? null : surfaceRainRate01.clone();
            this.surfaceSnowRate01 = surfaceSnowRate01 == null ? null : surfaceSnowRate01.clone();
            this.reflectivityDbz = reflectivityDbz == null ? null : reflectivityDbz.clone();
            this.freezingLevelMeters = freezingLevelMeters == null ? null : freezingLevelMeters.clone();
            this.snowLevelMeters = snowLevelMeters == null ? null : snowLevelMeters.clone();
            this.subCloudEvaporation01 = subCloudEvaporation01 == null ? null : subCloudEvaporation01.clone();
            this.precipitationEfficiency01 = precipitationEfficiency01 == null ? null
                : precipitationEfficiency01.clone();
            int columns = widthCells * heightCells;
            int points = columns * AtmosphereGridConfig.LEVEL_COUNT;
            this.airMass = airMass == null ? defaultOnes(points) : airMass.clone();
            this.budgetLedger = budgetLedger;
            this.resolvedConvectionCooldownUntil = resolvedConvectionCooldownUntil == null
                ? defaultNegativeInfinity(columns)
                : resolvedConvectionCooldownUntil.clone();
            this.resolvedConvectionCandidateCount = Math.max(0, resolvedConvectionCandidateCount);
            this.resolvedConvectionTriggerCount = Math.max(0, resolvedConvectionTriggerCount);
            this.resolvedConvectionConsumedMoisture = nonNegativeSnapshot(resolvedConvectionConsumedMoisture);
            this.resolvedConvectionConsumedEnergyC = nonNegativeSnapshot(resolvedConvectionConsumedEnergyC);
            this.hailMass01 = hailMass01 == null ? defaultZeros(points) : hailMass01.clone();
            this.hailNumber01 = hailNumber01 == null ? defaultZeros(points) : hailNumber01.clone();
            this.hailMeanDiameterMm = hailMeanDiameterMm == null ? defaultZeros(columns) : hailMeanDiameterMm.clone();
            this.hailMaxDiameterMm = hailMaxDiameterMm == null ? defaultZeros(columns) : hailMaxDiameterMm.clone();
            this.anvilIce01 = anvilIce01 == null ? defaultZeros(columns) : anvilIce01.clone();
            this.outflow01 = outflow01 == null ? defaultZeros(columns) : outflow01.clone();
            this.m63d = m63d == null ? M63dState.zeros(columns) : m63d.copy();
        }

        private static double[] defaultOnes(int length) {
            double[] values = new double[length];
            java.util.Arrays.fill(values, 1.0D);
            return values;
        }

        private static double[] defaultNegativeInfinity(int length) {
            double[] values = new double[length];
            java.util.Arrays.fill(values, Double.NEGATIVE_INFINITY);
            return values;
        }

        private static int[] defaultSurfaceTypes(int columns) {
            int[] values = new int[columns];
            java.util.Arrays.fill(values, SurfaceType.LAND.ordinal());
            return values;
        }

        private static double[] defaultZeros(int columns) {
            return new double[columns];
        }

        private static double[] defaultValue(int columns, double value) {
            double[] values = new double[columns];
            java.util.Arrays.fill(values, value);
            return values;
        }
    }
}
