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

    private final AtmosphereGridConfig config;
    private final BoundaryLayerConfig boundary;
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
        if (config == null) throw new IllegalArgumentException("config");
        if (boundary == null) throw new IllegalArgumentException("boundary");
        if (!Double.isFinite(originX) || !Double.isFinite(originZ)) {
            throw new IllegalArgumentException("grid origin must be finite");
        }
        this.config = config;
        this.boundary = boundary;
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
        this.basePressureHpa = new double[columns];
        this.elevationMeters = new double[columns];
        this.normalizedTemperature = new double[columns];
        this.pblDepthMeters = new double[columns];
        this.coldPoolDepthMeters = new double[columns];
        this.coldPoolStrength01 = new double[columns];
        this.frontogenesis01 = new double[columns];
        this.jetLift01 = new double[columns];
        this.frontLift01 = new double[columns];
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
                ClimateSample surface = background.surfaceSample(x, z, safeTime);
                if (surface == null) surface = new ClimateSample(15.0D, 0.5D, 0.5D, 64.0D);
                AtmosphericProfile profile = background.profileAt(x, z, safeTime);
                if (profile == null) profile = GridBackground.NONE.profileAt(x, z, safeTime);
                double elevation = finiteOrZero(surface.elevationMeters);
                elevationMeters[col] = elevation;
                basePressureHpa[col] = Temperature.pressureHpaAtElevation(elevation, 1013.25D);
                normalizedTemperature[col] = clamp01(surface.normalizedTemperature);
                pblDepthMeters[col] = boundary.pblMinMeters;
                coldPoolDepthMeters[col] = 0.0D;
                coldPoolStrength01[col] = 0.0D;
                frontogenesis01[col] = 0.0D;
                jetLift01[col] = 0.0D;
                frontLift01[col] = 0.0D;
                double targetP = background.pressurePerturbTargetHpa(x, z, safeTime);
                double surfacePerturb = clamp(
                    finiteOrZero(surface.pressureHpa - basePressureHpa[col]),
                    -config.maxPressurePerturbHpa,
                    config.maxPressurePerturbHpa);
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    AtmosphericLevel level = profile.atHeight(elevation + HEIGHTS[k]);
                    temperatureC[p] = clamp(level.temperatureCelsius, MIN_TEMP_C, MAX_TEMP_C);
                    humidity01[p] = humidityFromDewPoint(level.dewPointCelsius, level.temperatureCelsius);
                    if (k == 0) humidity01[p] = clamp01(surface.relativeHumidity);
                    pressurePerturbHpa[p] = clamp(
                        k == 0 ? surfacePerturb * 0.75D + targetP * 0.25D : targetP,
                        -config.maxPressurePerturbHpa,
                        config.maxPressurePerturbHpa);
                    windXMps[p] = finiteOrZero(level.windXMps);
                    windZMps[p] = finiteOrZero(level.windZMps);
                    clampWind(p);
                    verticalMps[p] = 0.0D;
                    cloud01[p] = 0.0D;
                }
            }
        }
        this.timeSeconds = safeTime;
        this.pendingSeconds = 0.0D;
        this.updateCount = 0L;
        this.feedbackStormCount = 0;
        this.feedbackMoistureSink = 0.0D;
        this.feedbackCoolingC = 0.0D;
        this.feedbackEvapReturn = 0.0D;
        this.feedbackColdPoolAddedMeters = 0.0D;
        this.feedbackWindPeakMps = 0.0D;
        this.initialized = true;
        stateVersion++;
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
    }

    /** Advances the grid by one bounded update interval using the current forcing and storm feedback inputs. */
    public void advance(double dtSeconds, double forcingTimeSeconds, double dayFraction, GridBackground background,
        List<GridStormInput> storms) {
        if (!(dtSeconds > 0.0D) || !Double.isFinite(dtSeconds)) return;
        if (background == null) background = GridBackground.NONE;
        if (!initialized) initialize(background, forcingTimeSeconds);
        double dt = Math.min(dtSeconds, 60.0D);
        this.timeSeconds = finiteOrZero(forcingTimeSeconds);
        int nx = config.widthCells;
        int nz = config.heightCells;

        advect(dt);
        diffuse(dt, nx, nz);
        applyBoundaryLayer(dt, dayFraction, background, nx, nz);
        applyFrontogenesisAndJetLift(dt, forcingTimeSeconds, background, nx, nz);
        applyThermalWind(nx, nz);
        applyClouds(dt, nx, nz);
        applyPressureRelaxation(dt, forcingTimeSeconds, background, nx, nz);
        applyStormFeedback(dt, storms, nx, nz);
        recoverColumns(dt, forcingTimeSeconds, background, nx, nz);
        clampAll(nx, nz);
        updateCount++;
        stateVersion++;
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
                double lift = frontLift01[col];
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    double target = clamp01((humidity01[p] - 0.55D) * 2.0D) * clamp01(0.25D + 0.75D * lift);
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
                    coldPoolDepthMeters[col] = clamp(
                        coldPoolDepthMeters[col] + addedDepth,
                        0.0D,
                        MAX_COLD_POOL_DEPTH_M);
                    coldPoolStrength01[col] = clamp01(coldPoolDepthMeters[col] / MAX_COLD_POOL_STRENGTH_DEPTH_M);
                    double evap = config.stormEvapFraction * storm.precipitation01 * influence * dt * 0.01D;
                    int surface = point(i, j, 0);
                    humidity01[surface] = clamp01(humidity01[surface] + evap);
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

    private void recoverColumns(double dt, double forcingTime, GridBackground background, int nx, int nz) {
        double coldRetain = Math.exp(-dt / config.stormColdPoolRelaxSeconds);
        double moistureBlend = Math.min(1.0D, dt / config.moistureRelaxSeconds);
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                int col = column(i, j);
                coldPoolDepthMeters[col] = clamp(coldPoolDepthMeters[col] * coldRetain, 0.0D, MAX_COLD_POOL_DEPTH_M);
                coldPoolStrength01[col] = clamp01(coldPoolDepthMeters[col] / MAX_COLD_POOL_STRENGTH_DEPTH_M);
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
                for (int k = 0; k < LEVELS; k++) {
                    int p = point(i, j, k);
                    temperatureC[p] = clamp(finiteOrDefault(temperatureC[p], 15.0D), MIN_TEMP_C, MAX_TEMP_C);
                    humidity01[p] = clamp01(finiteOrDefault(humidity01[p], 0.5D));
                    pressurePerturbHpa[p] = clamp(
                        finiteOrDefault(pressurePerturbHpa[p], 0.0D),
                        -config.maxPressurePerturbHpa,
                        config.maxPressurePerturbHpa);
                    cloud01[p] = clamp01(finiteOrDefault(cloud01[p], 0.0D));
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
            initiation);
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
        int i = clampInt((int) Math.floor((x - originX) / config.cellSizeMeters), 0, config.widthCells - 1);
        int j = clampInt((int) Math.floor((z - originZ) / config.cellSizeMeters), 0, config.heightCells - 1);
        int surface = point(i, j, 0);
        humidity01[surface] = clamp01(humidity01[surface] - amount);
        feedbackMoistureSink += amount;
        stateVersion++;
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
                GridColumnSample sample = sampleColumn(cellCenterX(i), cellCenterZ(j));
                cinSum += sample.cinJPerKg;
                if (sample.cinJPerKg > cinMax) cinMax = sample.cinJPerKg;
                initSum += sample.initiationFactor01;
                if (sample.initiationFactor01 < initMin) initMin = sample.initiationFactor01;
                if (sample.initiationFactor01 < boundary.minInitiationFactor) suppressed++;
            }
        }
        d.suppressedCellCount = suppressed;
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
            frontLift01.clone());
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
        clampAll(config.widthCells, config.heightCells);
        stateVersion++;
    }

    private static void requireLength(double[] values, int expected, String name) {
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

        public Snapshot(int widthCells, int heightCells, double cellSizeMeters, double originX, double originZ,
            boolean initialized, double timeSeconds, double pendingSeconds, long updateCount, int feedbackStormCount,
            double feedbackMoistureSink, double feedbackCoolingC, double feedbackEvapReturn,
            double feedbackColdPoolAddedMeters, double feedbackWindPeakMps, double[] temperatureC, double[] humidity01,
            double[] pressurePerturbHpa, double[] windXMps, double[] windZMps, double[] verticalMps, double[] cloud01,
            double[] basePressureHpa, double[] elevationMeters, double[] normalizedTemperature, double[] pblDepthMeters,
            double[] coldPoolDepthMeters, double[] coldPoolStrength01, double[] frontogenesis01, double[] jetLift01,
            double[] frontLift01) {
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
        }
    }
}
