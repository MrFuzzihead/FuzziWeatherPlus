package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/** Immutable aggregate diagnostics for the bounded multi-level atmosphere grid. */
public final class GridDiagnostics {

    public final boolean enabled;
    public final boolean initialized;
    public final int widthCells;
    public final int heightCells;
    public final int levelCount;
    public final double cellSizeMeters;
    public final double originX;
    public final double originZ;
    public final double timeSeconds;
    public final long updateCount;
    public final double meanTemperatureC;
    public final double minTemperatureC;
    public final double maxTemperatureC;
    public final double meanHumidity;
    public final double minHumidity;
    public final double maxHumidity;
    public final double meanPressurePerturbHpa;
    public final double maxWindMps;
    public final double meanCloud01;
    public final double maxCloud01;
    public final double meanColdPoolDepthMeters;
    public final double maxColdPoolDepthMeters;
    public final double meanPblDepthMeters;
    public final double minPblDepthMeters;
    public final double maxPblDepthMeters;
    public final double meanCinJPerKg;
    public final double maxCinJPerKg;
    public final double minInitiationFactor01;
    public final double meanInitiationFactor01;
    public final double maxFrontogenesis01;
    public final double maxJetLift01;
    public final double maxVerticalMps;
    public final int suppressedCellCount;
    public final int feedbackStormCount;
    public final double feedbackMoistureSink;
    public final double feedbackCoolingC;
    public final double feedbackEvapReturn;
    public final double feedbackColdPoolAddedMeters;
    public final double feedbackWindPeakMps;

    GridDiagnostics(AtmosphereGrid grid, boolean initialized) {
        AtmosphereGridConfig config = grid.config();
        this.enabled = config.enabled;
        this.initialized = initialized;
        this.widthCells = config.widthCells;
        this.heightCells = config.heightCells;
        this.levelCount = AtmosphereGridConfig.LEVEL_COUNT;
        this.cellSizeMeters = config.cellSizeMeters;
        this.originX = grid.originX();
        this.originZ = grid.originZ();
        this.timeSeconds = grid.timeSeconds();
        this.updateCount = grid.updateCount();
        if (!initialized) {
            this.meanTemperatureC = Double.NaN;
            this.minTemperatureC = Double.NaN;
            this.maxTemperatureC = Double.NaN;
            this.meanHumidity = Double.NaN;
            this.minHumidity = Double.NaN;
            this.maxHumidity = Double.NaN;
            this.meanPressurePerturbHpa = Double.NaN;
            this.maxWindMps = Double.NaN;
            this.meanCloud01 = Double.NaN;
            this.maxCloud01 = Double.NaN;
            this.meanColdPoolDepthMeters = Double.NaN;
            this.maxColdPoolDepthMeters = Double.NaN;
            this.meanPblDepthMeters = Double.NaN;
            this.minPblDepthMeters = Double.NaN;
            this.maxPblDepthMeters = Double.NaN;
            this.meanCinJPerKg = Double.NaN;
            this.maxCinJPerKg = Double.NaN;
            this.minInitiationFactor01 = Double.NaN;
            this.meanInitiationFactor01 = Double.NaN;
            this.maxFrontogenesis01 = Double.NaN;
            this.maxJetLift01 = Double.NaN;
            this.maxVerticalMps = Double.NaN;
            this.suppressedCellCount = 0;
        } else {
            GridDiagnosticsSnapshot d = grid.computeDiagnostics();
            this.meanTemperatureC = d.meanTemperatureC;
            this.minTemperatureC = d.minTemperatureC;
            this.maxTemperatureC = d.maxTemperatureC;
            this.meanHumidity = d.meanHumidity;
            this.minHumidity = d.minHumidity;
            this.maxHumidity = d.maxHumidity;
            this.meanPressurePerturbHpa = d.meanPressurePerturbHpa;
            this.maxWindMps = d.maxWindMps;
            this.meanCloud01 = d.meanCloud01;
            this.maxCloud01 = d.maxCloud01;
            this.meanColdPoolDepthMeters = d.meanColdPoolDepthMeters;
            this.maxColdPoolDepthMeters = d.maxColdPoolDepthMeters;
            this.meanPblDepthMeters = d.meanPblDepthMeters;
            this.minPblDepthMeters = d.minPblDepthMeters;
            this.maxPblDepthMeters = d.maxPblDepthMeters;
            this.meanCinJPerKg = d.meanCinJPerKg;
            this.maxCinJPerKg = d.maxCinJPerKg;
            this.minInitiationFactor01 = d.minInitiationFactor01;
            this.meanInitiationFactor01 = d.meanInitiationFactor01;
            this.maxFrontogenesis01 = d.maxFrontogenesis01;
            this.maxJetLift01 = d.maxJetLift01;
            this.maxVerticalMps = d.maxVerticalMps;
            this.suppressedCellCount = d.suppressedCellCount;
        }
        this.feedbackStormCount = grid.feedbackStormCount();
        this.feedbackMoistureSink = grid.feedbackMoistureSink();
        this.feedbackCoolingC = grid.feedbackCoolingC();
        this.feedbackEvapReturn = grid.feedbackEvapReturn();
        this.feedbackColdPoolAddedMeters = grid.feedbackColdPoolAddedMeters();
        this.feedbackWindPeakMps = grid.feedbackWindPeakMps();
    }
}
