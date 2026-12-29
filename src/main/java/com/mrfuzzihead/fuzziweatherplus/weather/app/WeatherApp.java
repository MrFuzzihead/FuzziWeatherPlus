package com.mrfuzzihead.fuzziweatherplus.weather.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericLevel;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.BaroclinicModel;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ConvectiveDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.JetStreamSample;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridBudgetLedger;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridColumnSample;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.TornadoTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.TornadoTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReport;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationCycle;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ForecastAssimilationRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ForecastUncertainty;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ForecastUncertaintyEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ProbabilisticForecastVerifier;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodClimatology;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationSummary;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormClimatologyModel;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormKinematics;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSubtype;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.VerticalWindProfile;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WindVector;

/**
 * Headless weather app core: assembles the preset runtime, drives the existing physics one second at a time, collects
 * timeline samples and builds a {@link WeatherAppReport}. No Minecraft types, clocks or random sources are used.
 */
public final class WeatherApp {

    public static final String OK_MARKER = "FUZZIWEATHERPLUS_WEATHER_APP_OK";
    public static final String LIST_PRESETS_MARKER = "FUZZIWEATHERPLUS_WEATHER_APP_LIST_PRESETS";

    private static final double RUNTIME_STEP_SECONDS = 1.0D;

    private WeatherApp() {}

    /** Runs the scenario selected by the options and returns the immutable report. */
    public static WeatherAppReport buildReport(WeatherAppOptions options) {
        if (options == null) throw new IllegalArgumentException("options must not be null");

        WeatherAppPreset preset = options.presetDefinition();
        WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(preset, options.overrides());
        long seed = options.seed();
        double observerX = options.x();
        double observerZ = options.z();

        AtmosphereGridConfig gridConfig = effective.gridConfig();
        BoundaryLayerConfig boundaryConfig = effective.boundaryConfig();
        AtmosphericRuntime runtime = createRuntime(effective, seed, observerX, observerZ, preset);

        if (effective.seedSynoptic()) {
            preset.seedSynopticFields(runtime, observerX, observerZ);
        }
        for (WeatherAppPreset.StormPlan plan : preset.stormPlans()) {
            double spawnX = observerX + plan.offsetX;
            double spawnZ = observerZ + plan.offsetZ;
            if (plan.mature) runtime.spawnMatureStorm(plan.mode, spawnX, spawnZ);
            else runtime.spawnStorm(plan.mode, spawnX, spawnZ);
        }

        long durationSeconds = options.durationSeconds();
        WeatherAppOptions.Timeline timelineMode = options.timeline();
        long slotSeconds = options.slotSeconds();
        int slotCount = 0;
        if (timelineMode != WeatherAppOptions.Timeline.NONE) {
            if (slotSeconds <= 0L) throw new IllegalArgumentException("timeline slot seconds must be positive");
            long computed = (durationSeconds + slotSeconds - 1L) / slotSeconds;
            if (computed > Integer.MAX_VALUE) throw new IllegalArgumentException("timeline has too many slots");
            slotCount = (int) computed;
        }
        List<TimelineAccumulator> slots = new ArrayList<TimelineAccumulator>();
        if (timelineMode != WeatherAppOptions.Timeline.NONE) {
            for (int i = 0; i < slotCount; i++) {
                double start = (double) i * (double) slotSeconds;
                double end = Math.min((double) durationSeconds, (double) (i + 1) * (double) slotSeconds);
                slots.add(new TimelineAccumulator(i, start, end));
            }
        }

        WeatherObserver observer = new WeatherObserver(observerX, observerZ);
        List<WeatherObserver> presentObservers = Collections.singletonList(observer);
        List<WeatherObserver> absentObservers = Collections.<WeatherObserver>emptyList();
        HazardMonitor hazardMonitor = new HazardMonitor(effective.hazardConfig());
        WarningMonitor warningMonitor = new WarningMonitor(effective.warningConfig());
        VerificationMonitor verificationMonitor = new VerificationMonitor(effective.verificationConfig());
        ForecastAssimilationRuntime m63eRuntime = new ForecastAssimilationRuntime(
            effective.ensembleForecastConfig(),
            effective.assimilationConfig(),
            effective.returnPeriodConfig(),
            effective.predictiveWarningConfig(),
            seed);
        double nextForecastRecordTime = 0.0D;
        List<WeatherAppReport.SpatialTimelineRow> spatialRows = new ArrayList<WeatherAppReport.SpatialTimelineRow>();

        for (long second = 0L; second < durationSeconds; second++) {
            boolean paused = options.hasPause() && second >= options.pauseAtSeconds()
                .longValue()
                && second < options.resumeAtSeconds()
                    .longValue();
            runtime.advance(RUNTIME_STEP_SECONDS, paused ? absentObservers : presentObservers);
            double monitorTime = runtime.timeSeconds();
            List<Storm> observedStorms = new ArrayList<Storm>(
                runtime.simulation()
                    .field()
                    .storms());
            List<Tornado> observedTornados = new ArrayList<Tornado>(
                runtime.simulation()
                    .tornados());
            List<LightningStrike> observedStrikes = paused ? Collections.<LightningStrike>emptyList()
                : runtime.simulation()
                    .lightningStrikes();
            double gridReflectivityDbz = 0.0D;
            double gridRainRate01 = 0.0D;
            double gridHailProxy01 = 0.0D;
            AtmosphereGrid monitorGrid = runtime.grid();
            if (!paused && monitorGrid != null && monitorGrid.isInitialized()) {
                GridColumnSample monitorColumn = monitorGrid.sampleColumn(observerX, observerZ);
                gridReflectivityDbz = finiteOrZero(monitorColumn.reflectivityDbz);
                gridRainRate01 = finiteOrZero(monitorColumn.surfaceRainRate01);
                gridHailProxy01 = finiteOrZero(monitorColumn.graupel01);
            }
            hazardMonitor.update(
                monitorTime,
                observedStorms,
                observedTornados,
                observedStrikes,
                gridReflectivityDbz,
                gridRainRate01,
                gridHailProxy01);
            List<ObservedHazard> activeHazards = hazardMonitor.activeHazards(monitorTime);
            warningMonitor.update(monitorTime, activeHazards);
            if (effective.verificationConfig().enabled) {
                for (WarningAlert warning : warningMonitor.activeWarnings(monitorTime)) {
                    verificationMonitor.recordWarning(warning, monitorTime);
                }
                if (monitorTime >= nextForecastRecordTime) {
                    for (Storm storm : observedStorms) {
                        if (storm == null) continue;
                        StormTrack track = StormTrackFactory.fromStorm(storm);
                        verificationMonitor
                            .recordForecast(track, observerX, observerZ, monitorTime, options.horizonSeconds());
                    }
                    nextForecastRecordTime = monitorTime
                        + Math.max(1.0D, effective.verificationConfig().forecastRecordIntervalSeconds);
                }
                List<ObservedHazard> verificationHazards = effective.warningConfig().enabled ? activeHazards
                    : Collections.<ObservedHazard>emptyList();
                verificationMonitor.observe(monitorTime, observerX, observerZ, observedStorms, verificationHazards);
            }
            if (!paused) {
                java.util.List<StormTrack> m63eTracks = new ArrayList<StormTrack>();
                for (Storm storm : observedStorms) {
                    if (storm != null && storm.simulated()) m63eTracks.add(StormTrackFactory.fromStorm(storm));
                }
                m63eRuntime.tick(monitorTime, m63eTracks, observerX, observerZ);
            }
            if (timelineMode != WeatherAppOptions.Timeline.NONE) {
                int slotIndex = (int) (second / slotSeconds);
                if (slotIndex >= 0 && slotIndex < slots.size()) {
                    if (!paused) collectSample(runtime, slots.get(slotIndex), observerX, observerZ);
                    if (options.spatialSnapshots()
                        && (second + 1L == durationSeconds || (second + 1L) % slotSeconds == 0L)) {
                        double start = (double) slotIndex * (double) slotSeconds;
                        double end = Math
                            .min((double) durationSeconds, (double) (slotIndex + 1) * (double) slotSeconds);
                        // Apply pending grid updates so the end-of-slot sample reflects the timestamp exactly.
                        runtime.flushGrid();
                        collectSpatialSnapshot(runtime, slotIndex, start, end, spatialRows);
                    }
                }
            }
        }

        // Flush any pending grid update so final sampling, diagnostics and reports all see the same state.
        runtime.flushGrid();
        double finalTime = runtime.timeSeconds();
        ClimateSample sample = runtime.sample(observerX, observerZ);
        ConvectiveDiagnostics diagnostics = runtime.diagnosticsAt(observerX, observerZ);
        AtmosphericProfile profile = runtime.environment()
            .profileAt(observerX, observerZ, finalTime);
        VerticalWindProfile windProfile = runtime.environment()
            .windProfileAt(observerX, observerZ, finalTime);
        JetStreamSample jetSample = runtime.synopticJet()
            .sample(observerX, observerZ, finalTime);

        List<Storm> storms = new ArrayList<Storm>(
            runtime.simulation()
                .field()
                .storms());
        long dominantId = -1L;
        String dominantName = "none";
        Storm dominant = findDominantStorm(storms, observerX, observerZ);
        if (dominant != null) {
            dominantId = dominant.id();
            dominantName = dominant.mode()
                .name();
        }

        List<WeatherAppReport.StormRow> stormRows = new ArrayList<WeatherAppReport.StormRow>();
        Map<Long, Storm> stormsById = new HashMap<Long, Storm>();
        for (Storm storm : storms) {
            stormsById.put(Long.valueOf(storm.id()), storm);
            stormRows.add(stormRow(storm));
        }

        List<WeatherAppReport.TornadoRow> tornadoRows = new ArrayList<WeatherAppReport.TornadoRow>();
        for (Tornado tornado : runtime.simulation()
            .tornados()) {
            Storm parent = stormsById.get(Long.valueOf(tornado.parentStormId()));
            TornadoTrack track = TornadoTrackFactory.fromTornado(tornado, parent);
            if (track == null) continue;
            tornadoRows.add(
                new WeatherAppReport.TornadoRow(
                    track.id,
                    track.parentStormId,
                    track.x,
                    track.z,
                    track.stage == null ? "NASCENT" : track.stage.name(),
                    track.strength01,
                    track.windMps,
                    track.peakWindMps,
                    track.efProxy == null ? "EFU" : track.efProxy.label(),
                    track.simulated,
                    track.ageSeconds));
        }

        List<WeatherAppReport.PressureRow> pressureRows = new ArrayList<WeatherAppReport.PressureRow>();
        for (com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem system : runtime.pressureSystems()
            .systems()) {
            pressureRows.add(
                new WeatherAppReport.PressureRow(
                    system.id(),
                    system.kind() == null ? "LOW"
                        : system.kind()
                            .name(),
                    system.x(),
                    system.z(),
                    system.radiusMeters(),
                    system.peakDeltaHpa()));
        }

        List<WeatherAppReport.FrontRow> frontRows = new ArrayList<WeatherAppReport.FrontRow>();
        for (com.mrfuzzihead.fuzziweatherplus.climate.Front front : runtime.explicitFronts()
            .fronts()) {
            frontRows.add(
                new WeatherAppReport.FrontRow(
                    front.x(),
                    front.z(),
                    front.strength(),
                    front.kind() == null ? "COLD"
                        : front.kind()
                            .name(),
                    front.sample(observerX, observerZ).lift01));
        }

        List<WeatherAppReport.EventRow> eventRows = new ArrayList<WeatherAppReport.EventRow>();
        for (SimulationEvent event : runtime.simulation()
            .events()) {
            eventRows.add(
                new WeatherAppReport.EventRow(
                    event.type == null ? "SPAWNED" : event.type.name(),
                    event.timeSeconds,
                    event.stormId,
                    event.otherStormId,
                    event.x,
                    event.z,
                    event.detail == null ? "" : event.detail));
        }

        List<WeatherAppReport.WindLevel> windLevels = new ArrayList<WeatherAppReport.WindLevel>();
        for (AtmosphericLevel level : profile.levels()) {
            windLevels.add(
                new WeatherAppReport.WindLevel(
                    level.heightMeters,
                    level.temperatureCelsius,
                    level.dewPointCelsius,
                    level.pressureHpa,
                    level.windXMps,
                    level.windZMps));
        }

        List<WeatherAppReport.TimelineSlot> timelineRows = new ArrayList<WeatherAppReport.TimelineSlot>();
        for (TimelineAccumulator acc : slots) timelineRows.add(acc.toSlot());

        List<WeatherAppReport.OutlookRow> outlookRows = new ArrayList<WeatherAppReport.OutlookRow>();
        for (Storm storm : storms) {
            StormTrack track = StormTrackFactory.fromStorm(storm);
            WeatherForecast forecast = ForecastEngine
                .forecast(track, observerX, observerZ, finalTime, options.horizonSeconds());
            double eta = forecast.etaSeconds >= 0.0D ? forecast.etaSeconds : Double.NaN;
            outlookRows.add(
                new WeatherAppReport.OutlookRow(
                    storm.id(),
                    forecast.basis == null ? "UNKNOWN" : forecast.basis.name(),
                    forecast.hazard == null ? "NONE" : forecast.hazard.name(),
                    forecast.bearingDegrees,
                    forecast.rangeBlocks,
                    eta,
                    forecast.summary == null ? "" : forecast.summary,
                    track.simulated));
        }

        WindVector surfaceFallback = new WindVector(sample.windXMps, sample.windZMps);
        StormKinematics kinematics = StormKinematics.compute(
            windProfile,
            surfaceFallback,
            effective.simulationConfig()
                .bunkersDeviationMps());
        boolean kinematicsAvailable = kinematics != null && kinematics.available();
        WeatherAppReport.ShearSummary shear;
        if (kinematicsAvailable) {
            WindVector right = kinematics.bunkersRightMover();
            WindVector left = kinematics.bunkersLeftMover();
            MoverHand hand = kinematics.preferredHand();
            shear = new WeatherAppReport.ShearSummary(
                true,
                kinematics.bulkShear0to6Mps(),
                kinematics.directionalShearDegrees(),
                kinematics.srhRight01(),
                kinematics.srhLeft01(),
                right == null ? Double.NaN : right.x,
                right == null ? Double.NaN : right.z,
                left == null ? Double.NaN : left.x,
                left == null ? Double.NaN : left.z,
                hand == null ? "NONE" : hand.name());
        } else {
            shear = new WeatherAppReport.ShearSummary(
                false,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                null);
        }

        double windSpeed = Math.hypot(sample.windXMps, sample.windZMps);
        WeatherAppReport.CurrentConditions current = new WeatherAppReport.CurrentConditions(
            finalTime,
            sample.temperatureCelsius,
            sample.temperatureFahrenheit(),
            sample.dewPointCelsius,
            sample.relativeHumidity,
            sample.pressureHpa,
            sample.windXMps,
            sample.windZMps,
            windSpeed,
            sample.lift01,
            diagnostics.capeJPerKg,
            diagnostics.cinJPerKg,
            diagnostics.bulkShearMps,
            diagnostics.bulkRichardsonNumber,
            dominantId,
            dominantName);

        WeatherAppReport.JetSummary jet = new WeatherAppReport.JetSummary(
            jetSample.flowDirectionDegrees,
            jetSample.horizontalCoordinateMeters,
            jetSample.crossStreamCoordinateMeters,
            jetSample.axisCrossStreamMeters,
            jetSample.meanderOffsetMeters,
            jetSample.crossStreamOffsetMeters,
            jetSample.envelope01,
            jetSample.wavePhaseRadians,
            jetSample.waveValue,
            jetSample.waveFactor01,
            jetSample.lowPressureFactor01,
            jetSample.seasonalFactor,
            jetSample.intensityScale,
            jetSample.effectivePeakSpeedMps,
            jetSample.streak01,
            jetSample.windXMps,
            jetSample.windZMps,
            jetSample.windSpeedMps);

        WeatherAppReport.Scenario scenario = new WeatherAppReport.Scenario(
            preset.flagName(),
            seed,
            observerX,
            observerZ,
            durationSeconds,
            options.stepSeconds(),
            options.horizonSeconds(),
            timelineMode.flagName(),
            slotSeconds,
            options.pauseAtSeconds(),
            options.resumeAtSeconds());

        AtmosphereGrid grid = runtime.grid();
        boolean gridEnabled = grid != null && gridConfig.enabled;
        boolean gridActive = gridEnabled && grid.isInitialized();
        WeatherAppReport.GridSummary gridSummary;
        WeatherAppReport.BoundarySummary boundarySummary;
        List<WeatherAppReport.GridLevelRow> gridProfileRows = new ArrayList<WeatherAppReport.GridLevelRow>();
        List<WeatherAppReport.StormFeedbackRow> stormFeedbackRows = new ArrayList<WeatherAppReport.StormFeedbackRow>();
        if (gridEnabled) {
            GridDiagnostics gd = grid.diagnostics();
            gridSummary = new WeatherAppReport.GridSummary(
                true,
                gridActive,
                gridActive,
                gd.widthCells,
                gd.heightCells,
                gd.levelCount,
                gd.cellSizeMeters,
                gd.originX,
                gd.originZ,
                gd.timeSeconds,
                gd.updateCount,
                gd.meanTemperatureC,
                gd.minTemperatureC,
                gd.maxTemperatureC,
                gd.meanHumidity,
                gd.minHumidity,
                gd.maxHumidity,
                gd.meanPressurePerturbHpa,
                gd.maxWindMps,
                gd.meanCloud01,
                gd.maxCloud01,
                gd.meanColdPoolDepthMeters,
                gd.maxColdPoolDepthMeters,
                gd.meanPblDepthMeters,
                gd.minPblDepthMeters,
                gd.maxPblDepthMeters,
                gd.meanCinJPerKg,
                gd.maxCinJPerKg,
                gd.minInitiationFactor01,
                gd.meanInitiationFactor01,
                gd.maxFrontogenesis01,
                gd.maxJetLift01,
                gd.maxVerticalMps,
                gd.suppressedCellCount,
                gd.feedbackStormCount,
                gd.feedbackMoistureSink,
                gd.feedbackCoolingC,
                gd.feedbackEvapReturn,
                gd.feedbackColdPoolAddedMeters,
                gd.feedbackWindPeakMps,
                boundaryConfig.minInitiationFactor,
                boundaryConfig.pblMinMeters,
                boundaryConfig.pblMaxMeters,
                boundaryConfig.cinScaleJPerKg,
                gridConfig.frontogenesisGain,
                gridConfig.jetLiftGain,
                gridConfig.pressureSteering,
                gridConfig.stormCoolingCPerSec,
                gridConfig.stormDowndraftMps,
                gd.surfaceEnabled,
                gd.terrainEnabled,
                gd.landCellCount,
                gd.waterCellCount,
                gd.iceCellCount,
                gd.vegetationCellCount,
                gd.meanSlope01,
                gd.maxSlope01,
                gd.meanSurfaceMoisture01,
                gd.meanRootZoneMoisture01,
                gd.meanSnowDepthMeters,
                gd.maxSnowDepthMeters,
                gd.meanSnowAlbedo01,
                gd.meanSurfaceAlbedo01,
                gd.meanAbsorbedSolarWm2,
                gd.meanLongwaveLossWm2,
                gd.minNetRadiationWm2,
                gd.meanNetRadiationWm2,
                gd.maxNetRadiationWm2,
                gd.meanSensibleHeatFluxWm2,
                gd.meanLatentHeatFluxWm2,
                gd.maxOrographicLift01,
                gd.maxRainShadow01,
                gd.maxTerrainBlocking01,
                gd.maxPrecipitationProxy01,
                gd.microphysicsEnabled,
                gd.meanCloudLiquid01,
                gd.meanCloudIce01,
                gd.maxRain01,
                gd.maxSnow01,
                gd.maxGraupel01,
                gd.meanPrecipitationFlux01,
                gd.maxPrecipitationFlux01,
                gd.maxSurfaceRainRate01,
                gd.maxSurfaceSnowRate01,
                gd.meanReflectivityDbz,
                gd.maxReflectivityDbz,
                gd.meanFreezingLevelMeters,
                gd.minFreezingLevelMeters,
                gd.maxFreezingLevelMeters,
                gd.meanSnowLevelMeters,
                gd.meanSubCloudEvaporation01,
                gd.maxSubCloudEvaporation01,
                gd.meanPrecipitationEfficiency01,
                gd.maxPrecipitationEfficiency01);
            boundarySummary = new WeatherAppReport.BoundarySummary(
                gd.minPblDepthMeters,
                gd.meanPblDepthMeters,
                gd.maxPblDepthMeters,
                gd.meanCinJPerKg,
                gd.maxCinJPerKg,
                gd.minInitiationFactor01,
                gd.meanInitiationFactor01,
                gd.suppressedCellCount,
                boundaryConfig.minInitiationFactor,
                boundaryConfig.pblMinMeters,
                boundaryConfig.pblMaxMeters,
                boundaryConfig.cinScaleJPerKg,
                boundaryConfig.moistureFluxPerHour,
                boundaryConfig.frictionPerHour,
                boundaryConfig.heatingCPerHour,
                boundaryConfig.coolingCPerHour,
                boundaryConfig.pblSuppressionWeight);
            if (gridActive) {
                GridColumnSample obsColumn = grid.sampleColumn(observerX, observerZ);
                AtmosphericProfile gridProfile = grid.profileAt(observerX, observerZ, finalTime);
                List<AtmosphericLevel> gridLevels = gridProfile.levels();
                for (int level = 0; level < AtmosphereGridConfig.LEVEL_COUNT; level++) {
                    AtmosphericLevel gridLevel = level < gridLevels.size() ? gridLevels.get(level) : null;
                    double height = gridLevel == null ? Double.NaN : gridLevel.heightMeters;
                    double temperature = gridLevel == null ? Double.NaN : gridLevel.temperatureCelsius;
                    double dewPoint = gridLevel == null ? Double.NaN : gridLevel.dewPointCelsius;
                    double pressure = gridLevel == null ? Double.NaN : gridLevel.pressureHpa;
                    double windX = gridLevel == null ? Double.NaN : gridLevel.windXMps;
                    double windZ = gridLevel == null ? Double.NaN : gridLevel.windZMps;
                    double humidity = grid.humidityAtLevel(observerX, observerZ, level);
                    double cloud = grid.cloudAtLevel(observerX, observerZ, level);
                    double cloudLiquid = grid.cloudLiquidAtLevel(observerX, observerZ, level);
                    double cloudIce = grid.cloudIceAtLevel(observerX, observerZ, level);
                    double rain = grid.rainAtLevel(observerX, observerZ, level);
                    double snow = grid.snowAtLevel(observerX, observerZ, level);
                    double graupel = grid.graupelAtLevel(observerX, observerZ, level);
                    gridProfileRows.add(
                        new WeatherAppReport.GridLevelRow(
                            level,
                            height,
                            temperature,
                            dewPoint,
                            pressure,
                            humidity,
                            windX,
                            windZ,
                            cloud,
                            obsColumn.frontogenesis01,
                            obsColumn.jetLift01,
                            obsColumn.frontLift01,
                            obsColumn.coldPoolDepthMeters,
                            obsColumn.elevationMeters,
                            obsColumn.surfaceType == null ? null : obsColumn.surfaceType.name(),
                            obsColumn.slope01,
                            obsColumn.vegetation01,
                            obsColumn.surfaceMoisture01,
                            obsColumn.rootZoneMoisture01,
                            obsColumn.snowDepthMeters,
                            obsColumn.snowAlbedo01,
                            obsColumn.surfaceAlbedo01,
                            obsColumn.absorbedSolarWm2,
                            obsColumn.longwaveLossWm2,
                            obsColumn.netRadiationWm2,
                            obsColumn.sensibleHeatFluxWm2,
                            obsColumn.latentHeatFluxWm2,
                            obsColumn.orographicLift01,
                            obsColumn.rainShadow01,
                            obsColumn.terrainBlocking01,
                            obsColumn.precipitationProxy01,
                            obsColumn.microphysicsEnabled,
                            cloudLiquid,
                            cloudIce,
                            rain,
                            snow,
                            graupel,
                            obsColumn.precipitationFlux01,
                            obsColumn.surfaceRainRate01,
                            obsColumn.surfaceSnowRate01,
                            obsColumn.reflectivityDbz,
                            obsColumn.freezingLevelMeters,
                            obsColumn.snowLevelMeters,
                            obsColumn.subCloudEvaporation01,
                            obsColumn.precipitationEfficiency01));
                }
                for (Storm storm : storms) {
                    if (!storm.active()) continue;
                    com.mrfuzzihead.fuzziweatherplus.climate.ColdPool pool = runtime.coldPools()
                        .get(storm.id());
                    double coldPoolStrength = pool == null ? Double.NaN : pool.strength01();
                    if (!Double.isFinite(coldPoolStrength)) {
                        coldPoolStrength = grid.sampleColumn(storm.x(), storm.z()).coldPoolStrength01;
                    }
                    stormFeedbackRows.add(
                        new WeatherAppReport.StormFeedbackRow(
                            storm.id(),
                            storm.x(),
                            storm.z(),
                            storm.radiusMeters(),
                            finiteOrNaN(storm.precipitationRate01()),
                            finiteOrNaN(storm.downdraft01()),
                            finiteOrNaN(coldPoolStrength)));
                }
            }
        } else {
            gridSummary = WeatherAppReport.GridSummary.disabled(gridConfig, boundaryConfig);
            boundarySummary = WeatherAppReport.BoundarySummary.disabled(boundaryConfig);
        }

        List<WeatherAppReport.HazardRow> hazardRows = new ArrayList<WeatherAppReport.HazardRow>();
        for (ObservedHazard hazard : hazardMonitor.hazards()) {
            hazardRows.add(
                new WeatherAppReport.HazardRow(
                    hazard.id,
                    hazard.type == null ? "DOWNBURST_WIND" : hazard.type.name(),
                    hazard.severity == null ? "NONE" : hazard.severity.name(),
                    hazard.isActiveAt(finalTime),
                    finiteOrZero(hazard.intensity01),
                    finiteOrZero(hazard.centerX),
                    finiteOrZero(hazard.centerZ),
                    finiteOrZero(hazard.startX),
                    finiteOrZero(hazard.startZ),
                    finiteOrZero(hazard.endX),
                    finiteOrZero(hazard.endZ),
                    finiteOrZero(hazard.radiusMeters),
                    finiteOrZero(hazard.lengthMeters),
                    finiteOrZero(hazard.radiusMeters * 2.0D),
                    finiteOrZero(hazard.headingDegrees),
                    finiteOrZero(hazard.observedAtSeconds),
                    finiteOrZero(hazard.lastObservedAtSeconds),
                    finiteOrZero(hazard.expiresAtSeconds),
                    hazard.sourceStormId,
                    hazard.sourceTornadoId));
        }
        List<WeatherAppReport.WarningRow> warningRows = new ArrayList<WeatherAppReport.WarningRow>();
        for (WarningAlert warning : warningMonitor.warnings()) {
            List<Double> polygonX = new ArrayList<Double>();
            List<Double> polygonZ = new ArrayList<Double>();
            for (int i = 0; i < warning.polygonX.length; i++) polygonX.add(Double.valueOf(warning.polygonX[i]));
            for (int i = 0; i < warning.polygonZ.length; i++) polygonZ.add(Double.valueOf(warning.polygonZ[i]));
            warningRows.add(
                new WeatherAppReport.WarningRow(
                    warning.id,
                    warning.type == null ? "DOWNBURST_WIND" : warning.type.name(),
                    warning.severity == null ? "NONE" : warning.severity.name(),
                    warning.state == null ? "ISSUED" : warning.state.name(),
                    warning.active,
                    finiteOrZero(warning.confidence01),
                    finiteOrZero(warning.centerX),
                    finiteOrZero(warning.centerZ),
                    finiteOrZero(warning.radiusMeters),
                    finiteOrZero(warning.issuedAtSeconds),
                    finiteOrZero(warning.updatedAtSeconds),
                    finiteOrZero(warning.expiresAtSeconds),
                    warning.sourceHazardId,
                    warning.sourceStormId,
                    warning.sourceTornadoId,
                    warning.transitions,
                    polygonX,
                    polygonZ,
                    warning.summary));
        }
        List<WeatherAppReport.UncertaintyRow> uncertaintyRows = new ArrayList<WeatherAppReport.UncertaintyRow>();
        if (effective.verificationConfig().enabled) {
            for (Storm storm : storms) {
                StormTrack track = StormTrackFactory.fromStorm(storm);
                if (track == null) continue;
                ForecastUncertainty window = ForecastUncertaintyEngine.window(
                    track,
                    observerX,
                    observerZ,
                    finalTime,
                    options.horizonSeconds(),
                    effective.verificationConfig());
                uncertaintyRows.add(
                    new WeatherAppReport.UncertaintyRow(
                        window.stormId,
                        window.nominalBasis == null ? "UNKNOWN" : window.nominalBasis.name(),
                        window.nominalHazard == null ? "NONE" : window.nominalHazard.name(),
                        window.simulated,
                        finiteOrZero(window.minRangeBlocks),
                        finiteOrZero(window.nominalRangeBlocks),
                        finiteOrZero(window.maxRangeBlocks),
                        finiteOrZero(window.minEtaSeconds),
                        finiteOrZero(window.nominalEtaSeconds),
                        finiteOrZero(window.maxEtaSeconds),
                        finiteOrZero(window.minBearingDegrees),
                        finiteOrZero(window.maxBearingDegrees),
                        finiteOrZero(window.confidence01),
                        window.memberCount,
                        window.hasEtaWindow(),
                        window.summary));
            }
        }
        VerificationSummary verificationSummary = effective.verificationConfig().enabled ? verificationMonitor.summary()
            : VerificationSummary.empty();
        List<VerificationMonitor.ForecastRecord> verificationForecasts = effective.verificationConfig().enabled
            ? verificationMonitor.forecastRecords()
            : Collections.<VerificationMonitor.ForecastRecord>emptyList();
        List<VerificationMonitor.WarningRecord> verificationWarnings = effective.verificationConfig().enabled
            ? verificationMonitor.warningRecords()
            : Collections.<VerificationMonitor.WarningRecord>emptyList();

        int electrifiedStorms = 0;
        double maxCharge01 = 0.0D;
        double maxChargeSeparation01 = 0.0D;
        double maxFlashRatePerSecond = 0.0D;
        for (Storm storm : storms) {
            if (storm.active() && storm.isElectrified()) electrifiedStorms++;
            maxCharge01 = Math.max(maxCharge01, storm.electrificationCharge01());
            maxChargeSeparation01 = Math.max(maxChargeSeparation01, storm.chargeSeparation01());
            maxFlashRatePerSecond = Math.max(maxFlashRatePerSecond, storm.lightningFlashRatePerSecond());
        }
        WeatherAppReport.LightningSummary lightningSummary = new WeatherAppReport.LightningSummary(
            runtime.simulation()
                .lightningCount(),
            runtime.simulation()
                .intraCloudCount(),
            runtime.simulation()
                .cloudToCloudCount(),
            runtime.simulation()
                .cloudToGroundCount(),
            electrifiedStorms,
            maxCharge01,
            maxChargeSeparation01,
            maxFlashRatePerSecond);

        BaroclinicModel baroclinicModel = runtime.baroclinicModel();
        List<WeatherAppReport.BaroclinicWaveRow> baroclinicWaveRows = new ArrayList<WeatherAppReport.BaroclinicWaveRow>();
        for (BaroclinicModel.WaveDiagnostics wave : baroclinicModel.diagnostics()) {
            baroclinicWaveRows.add(
                new WeatherAppReport.BaroclinicWaveRow(
                    wave.pressureSystemId,
                    wave.kind == null ? "" : wave.kind.name(),
                    wave.stage == null ? "" : wave.stage.name(),
                    finiteOrZero(wave.strength01),
                    finiteOrZero(wave.occlusion01),
                    finiteOrZero(wave.ageSeconds),
                    finiteOrZero(wave.frontStrength01),
                    finiteOrZero(wave.thermalAdvection01),
                    finiteOrZero(wave.frontogenesis01),
                    finiteOrZero(wave.thermalWindMps),
                    finiteOrZero(wave.jetCoupling01),
                    finiteOrZero(wave.baroclinicPotential01),
                    finiteOrZero(wave.pressureTendencyHpaPerSecond),
                    finiteOrZero(wave.lastPressureDeltaHpa),
                    wave.dissipated));
        }
        GridBudgetLedger ledger = grid == null ? GridBudgetLedger.disabled() : grid.budgetLedger();
        GridDiagnostics m63bGridDiagnostics = grid == null ? null : grid.diagnostics();
        ResolvedConvectionDiagnostics observerResolved = grid != null && grid.isInitialized()
            ? grid.resolvedConvectionAt(observerX, observerZ)
            : ResolvedConvectionDiagnostics.disabled(0.0D, 0.0D);
        WeatherAppReport.M63bSummary m63bSummary = new WeatherAppReport.M63bSummary(
            effective.synopticDynamicsConfig().enabled,
            effective.conservationConfig().enabled,
            effective.resolvedConvectionConfig().enabled,
            baroclinicModel.waveCount(),
            baroclinicModel.coupledSystemCount(),
            baroclinicModel.occludedSystemCount(),
            baroclinicModel.dissipatedSystemCount(),
            baroclinicModel.totalAbsolutePressureChangeHpa(),
            baroclinicModel.maxWaveStrength01(),
            baroclinicModel.lastStepMaxThermalAdvection01(),
            baroclinicModel.lastStepMaxFrontogenesis01(),
            baroclinicModel.lastStepMaxThermalWindMps(),
            ledger.dryAirMass,
            ledger.moisture,
            ledger.thermalEnergy,
            ledger.massClosureError,
            ledger.moistureClosureError,
            ledger.thermalEnergyClosureError,
            ledger.boundaryMassFlux,
            ledger.boundaryMoistureFlux,
            ledger.boundaryThermalEnergyFlux,
            ledger.surfaceMoistureFlux,
            ledger.surfaceThermalEnergyFlux,
            ledger.microphysicsMoistureSource,
            ledger.stormHandoffMoisture,
            ledger.synopticExchangeMoisture,
            ledger.resolvedConvectionMoisture,
            ledger.numericalDissipationMoisture,
            m63bGridDiagnostics == null ? 0 : m63bGridDiagnostics.resolvedConvectionCandidateCount,
            m63bGridDiagnostics == null ? 0 : m63bGridDiagnostics.resolvedConvectionTriggerCount,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.resolvedConvectionConsumedMoisture,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.resolvedConvectionConsumedEnergyC,
            observerResolved.capeJPerKg,
            observerResolved.cinJPerKg,
            observerResolved.convergence01,
            observerResolved.moistureFluxConvergence01,
            observerResolved.moisture01,
            observerResolved.lift01,
            observerResolved.score01,
            observerResolved.triggerable,
            baroclinicWaveRows);

        int lpCount = 0;
        int hpCount = 0;
        int classicCount = 0;
        double anvilSum = 0.0D;
        double outflowSum = 0.0D;
        double precipSum = 0.0D;
        double coldPoolSum = 0.0D;
        double maxAnvil = 0.0D;
        double maxOutflow = 0.0D;
        double maxHailSize = 0.0D;
        for (Storm storm : storms) {
            if (!storm.active()) continue;
            switch (storm.supercellSubtype()) {
                case LP:
                    lpCount++;
                    break;
                case HP:
                    hpCount++;
                    break;
                case CLASSIC:
                    classicCount++;
                    break;
                default:
                    break;
            }
            anvilSum += storm.anvil01();
            outflowSum += storm.outflow01();
            precipSum += storm.precipitationEfficiency01();
            coldPoolSum += storm.coldPoolCoupling01();
            maxAnvil = Math.max(maxAnvil, storm.anvil01());
            maxOutflow = Math.max(maxOutflow, storm.outflow01());
            maxHailSize = Math.max(maxHailSize, storm.hailSizeMm());
        }
        int activeStormCount = Math.max(1, lpCount + hpCount + classicCount + countNonSupercellActive(storms));
        StormClimatologyModel.Envelope finalEnvelope = runtime.simulation()
            .climatologyEnvelopeAt(finalTime);
        StormClimatologyModel.Stats climStats = runtime.simulation()
            .climatologyStats();
        int maxTornadoCycle = 0;
        for (Tornado tornado : runtime.simulation()
            .tornados()) {
            if (tornado != null) maxTornadoCycle = Math.max(maxTornadoCycle, tornado.cycleIndex());
        }
        WeatherAppReport.M63cSummary m63cSummary = new WeatherAppReport.M63cSummary(
            effective.stormFidelityConfig().enabled,
            effective.stormClimatologyConfig().enabled,
            effective.microphysicsConfig().fidelityEnabled,
            lpCount,
            hpCount,
            classicCount,
            anvilSum / activeStormCount,
            maxAnvil,
            outflowSum / activeStormCount,
            maxOutflow,
            precipSum / activeStormCount,
            coldPoolSum / activeStormCount,
            maxHailSize,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanHailMass01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxHailMass01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanHailMeanDiameterMm,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxHailMaxDiameterMm,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanAnvilIce01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxAnvilIce01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanOutflow01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxOutflow01,
            finalEnvelope.season01,
            finalEnvelope.regime01,
            finalEnvelope.spawnIntervalSeconds,
            finalEnvelope.intensityMean01,
            finalEnvelope.hailPropensity01,
            finalEnvelope.tornadoPropensity01,
            finalEnvelope.preferredMotionBearingDegrees,
            finalEnvelope.preferredMotionSpeedMps,
            climStats.spawnCount(),
            climStats.tornadoCount(),
            climStats.meanIntensity(),
            climStats.meanHail(),
            climStats.trackDistanceMeters(),
            climStats.modeCount(StormMode.SINGLE_CELL),
            climStats.modeCount(StormMode.MULTICELL),
            climStats.modeCount(StormMode.SQUALL_LINE),
            climStats.modeCount(StormMode.BOW_ECHO),
            climStats.modeCount(StormMode.MCS),
            climStats.modeCount(StormMode.SUPERCELL),
            climStats.subtypeCount(StormSubtype.LP),
            climStats.subtypeCount(StormSubtype.CLASSIC),
            climStats.subtypeCount(StormSubtype.HP),
            maxTornadoCycle,
            runtime.simulation()
                .tornados()
                .size());

        com.mrfuzzihead.fuzziweatherplus.climate.SeasonTracker.SeasonState seasonState = runtime.seasonState();
        com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeModel.Envelope regimeEnvelope = runtime
            .climateRegimeEnvelope();
        WeatherAppReport.M63dSummary m63dSummary = new WeatherAppReport.M63dSummary(
            seasonState.seasonName,
            seasonState.seasonIndex,
            seasonState.seasonProgress01,
            seasonState.seasonalPhase01,
            seasonState.yearIndex,
            seasonState.hemisphere,
            effective.climateRegimeConfig().enabled,
            regimeEnvelope.ensoIndex,
            regimeEnvelope.naoIndex,
            regimeEnvelope.monsoonIndex,
            regimeEnvelope.blocking01,
            regimeEnvelope.jetRegimeIndex,
            regimeEnvelope.jetSpeedFactor,
            regimeEnvelope.stormTrackShiftX,
            regimeEnvelope.stormTrackShiftZ,
            regimeEnvelope.stormFrequencyMultiplier,
            regimeEnvelope.wetDryIndex,
            regimeEnvelope.temperatureAnomalyC,
            regimeEnvelope.moistureAnomaly01,
            regimeEnvelope.wetSpellSeconds,
            regimeEnvelope.drySpellSeconds,
            effective.oceanMemoryConfig().enabled,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanSstAnomalyC,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxAbsSstAnomalyC,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanOceanHeatTransport01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxOceanCurrentMps,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanLandOceanRecycling01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxLandOceanRecycling01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.oceanRecycledMoistureTotal01,
            effective.hydrologyConfig().enabled,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanRunoff01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxRunoff01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanRiverFlow01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxRiverFlow01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanFloodStorage01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxFloodStorage01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxWetSpellSeconds,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.maxDrySpellSeconds,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.meanWetDryMemory01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.hydrologyRoutedTotal01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.hydrologyLateralTotal01,
            m63bGridDiagnostics == null ? 0.0D : m63bGridDiagnostics.hydrologyFloodSpillTotal01);

        EnsembleForecast m63eLastForecast = m63eRuntime.ensembleModel()
            .lastForecast();
        AssimilationCycle.Update m63eAssim = m63eRuntime.assimilationCycle()
            .currentUpdate();
        ReturnPeriodClimatology.Summary m63eClim = m63eRuntime.climatology()
            .summary();
        ProbabilisticForecastVerifier.Summary m63eVer = m63eRuntime.verifier()
            .summary();
        PredictiveWarningMonitor m63ePred = m63eRuntime.predictiveMonitor();
        ReturnPeriodClimatology.ReturnLevel rl2 = m63eClim.levelFor(2.0D);
        ReturnPeriodClimatology.ReturnLevel rl10 = m63eClim.levelFor(10.0D);
        ReturnPeriodClimatology.ReturnLevel rl100 = m63eClim.levelFor(100.0D);
        WeatherAppReport.M63eSummary m63eSummary = new WeatherAppReport.M63eSummary(
            effective.ensembleForecastConfig().enabled,
            m63eLastForecast == null ? 0 : m63eLastForecast.memberCount,
            m63eLastForecast == null || !m63eLastForecast.enabled ? 0 : 1,
            m63eLastForecast == null ? 0.0D : m63eLastForecast.positionSpreadMeters,
            m63eLastForecast == null ? 0.0D : m63eLastForecast.spread01,
            m63eLastForecast == null ? 0.0D : m63eLastForecast.covarianceXXMeters2,
            m63eLastForecast == null ? 0.0D : m63eLastForecast.covarianceXZMeters2,
            m63eLastForecast == null ? 0.0D : m63eLastForecast.covarianceZZMeters2,
            m63eLastForecast == null ? 0.0D : m63eLastForecast.arrivalProbability01,
            m63eLastForecast == null ? 0.0D : m63eLastForecast.hazardProbability01,
            m63eLastForecast == null ? 0.0D : m63eLastForecast.impactProbability01,
            m63eLastForecast == null ? 0.0D : m63eLastForecast.severeProbability01,
            m63eLastForecast == null ? 0.0D : m63eLastForecast.meanSeverity01,
            effective.assimilationConfig().enabled,
            m63eRuntime.assimilationCycle()
                .updateCount(),
            m63eRuntime.assimilationCycle()
                .acceptedCount(),
            m63eRuntime.assimilationCycle()
                .rejectedCount(),
            m63eAssim.covariance01,
            m63eAssim.spread01,
            m63eAssim.gain01,
            m63eAssim.innovationMeters,
            m63eAssim.innovationMps,
            m63eAssim.environmentInnovation,
            m63eAssim.analyzedTemperatureAnomalyC,
            m63eAssim.analyzedMoistureAnomaly01,
            m63eAssim.analyzedPressureAnomalyHpa,
            effective.returnPeriodConfig().enabled,
            m63eClim.sampleCount,
            m63eClim.totalSamples,
            m63eClim.mean01,
            m63eClim.std01,
            rl2 == null ? 0.0D : rl2.level01,
            rl10 == null ? 0.0D : rl10.level01,
            rl100 == null ? 0.0D : rl100.level01,
            m63eVer.recordCount,
            m63eVer.resolvedCount,
            m63eVer.brierScore,
            m63eVer.crpsScore,
            m63eVer.meanCalibrationError,
            m63eVer.hitRate,
            m63eVer.falseAlarmRate,
            effective.predictiveWarningConfig().enabled,
            m63ePred.issueCount(),
            m63ePred.updateCount(),
            m63ePred.expireCount(),
            m63ePred.activeWarnings(finalTime)
                .size(),
            effective.predictiveWarningConfig().minProbability01,
            effective.predictiveWarningConfig().minConfidence01,
            effective.assimilationConfig().enabled ? m63eRuntime.observationProvider()
                .sourceName() : "none",
            effective.assimilationConfig().enabled && m63eRuntime.observationProvider()
                .synthetic());

        com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSyncConfig gridSyncCfg = effective.gridSyncConfig();
        com.mrfuzzihead.fuzziweatherplus.climate.domain.ClimateDomainConfig domainCfg = effective.climateDomainConfig();
        boolean worldScaleTelemetry = gridSyncCfg.enabled || domainCfg.enabled;
        WeatherAppReport.M63fSummary m63fSummary = new WeatherAppReport.M63fSummary(
            gridSyncCfg.enabled,
            gridSyncCfg.intervalTicks,
            gridSyncCfg.rangeBlocks,
            gridSyncCfg.maxColumns,
            gridSyncCfg.maxPayloadBytes,
            gridSyncCfg.sparseEnabled,
            gridSyncCfg.deltaEnabled,
            domainCfg.enabled,
            domainCfg.maxDomains,
            domainCfg.maxActiveRegions,
            domainCfg.blendDistanceMeters,
            domainCfg.maxChunkSamplesPerStep,
            worldScaleTelemetry
                ? com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.lastWriteNanos()
                : 0L,
            worldScaleTelemetry ? com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.lastReadNanos()
                : 0L,
            worldScaleTelemetry
                ? com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.lastEncodedBytes()
                : 0L,
            worldScaleTelemetry
                ? com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.maxEncodedBytes()
                : 0L,
            worldScaleTelemetry ? com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.lastArrays()
                : 0,
            worldScaleTelemetry
                ? com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.lastSparseArrays()
                : 0,
            worldScaleTelemetry ? com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.lastColumns()
                : 0,
            worldScaleTelemetry ? com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.lastPoints()
                : 0,
            worldScaleTelemetry ? com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.totalWrites()
                : 0L,
            worldScaleTelemetry ? com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry.totalReads()
                : 0L);

        List<String> notes = new ArrayList<String>();
        notes.add("Preset " + preset.flagName() + ": " + preset.description());
        notes.add(
            "Runtime uses the existing AtmosphericRuntime/WeatherSimulation physics with fixed 1.000 s advances; "
                + "stepSeconds is the report/timeline checkpoint cadence.");
        notes.add(
            "Outlooks are final-state straight-line storm forecasts from ForecastEngine only; they never forecast "
                + "future tornado genesis, tornado paths or tornado ETA.");
        notes.add("No ETA is reported for paused, offscreen or otherwise unavailable storm data.");
        notes.add("Tornado rows, when present, are final-state observed tracks only and are not forecasts.");
        if (effective.simulationConfig()
            .autoSpawn()) {
            notes.add(
                "Storm spawning: preset mature storm plan plus automatic spawning; effective storm.autoSpawn=true.");
        } else {
            notes.add(
                "Storm spawning: preset mature storm plan only; effective storm.autoSpawn="
                    + effective.simulationConfig()
                        .autoSpawn()
                    + ".");
        }
        notes.add(
            "Lightning: " + lightningSummary.totalStrikes
                + " strike(s) (IC="
                + lightningSummary.intraCloudStrikes
                + ", CC="
                + lightningSummary.cloudToCloudStrikes
                + ", CG="
                + lightningSummary.cloudToGroundStrikes
                + "), electrifiedStorms="
                + lightningSummary.electrifiedStorms
                + ", maxCharge="
                + fmt(lightningSummary.maxCharge01)
                + ", maxFlashRate="
                + fmt(lightningSummary.maxFlashRatePerSecond)
                + "/s; electrification drives thundering across the storm radius for its whole active period.");
        notes.add(
            "M6.3b coupled dynamics: synopticDynamics=" + (effective.synopticDynamicsConfig().enabled ? "on" : "off")
                + ", waves="
                + m63bSummary.baroclinicWaveCount
                + ", occluded="
                + m63bSummary.occludedSystemCount
                + ", dissipated="
                + m63bSummary.dissipatedSystemCount
                + ", pressureChange="
                + fmt(m63bSummary.totalAbsolutePressureChangeHpa)
                + " hPa, maxStrength="
                + fmt(m63bSummary.maxWaveStrength01)
                + ", maxThermalWind="
                + fmt(m63bSummary.maxThermalWindMps)
                + " m/s.");
        notes.add(
            "M6.3b conservation: conservation=" + (effective.conservationConfig().enabled ? "on" : "off")
                + ", closureMass="
                + fmt(m63bSummary.massClosureError)
                + ", closureMoisture="
                + fmt(m63bSummary.moistureClosureError)
                + ", closureThermal="
                + fmt(m63bSummary.thermalEnergyClosureError)
                + ", boundaryMoistureFlux="
                + fmt(m63bSummary.boundaryMoistureFlux)
                + ", numericalDissipationMoisture="
                + fmt(m63bSummary.numericalDissipationMoisture)
                + "; normalized mean-column grid inventory units.");
        notes.add(
            "M6.3b resolved convection: enabled=" + (effective.resolvedConvectionConfig().enabled ? "on" : "off")
                + ", candidates="
                + m63bSummary.resolvedCandidateCount
                + ", triggers="
                + m63bSummary.resolvedTriggerCount
                + ", observerCape="
                + fmt(m63bSummary.observerCapeJPerKg)
                + " J/kg, convergence="
                + fmt(m63bSummary.observerConvergence01)
                + ", moistureFluxConvergence="
                + fmt(m63bSummary.observerMoistureFluxConvergence01)
                + ", observerTriggerable="
                + m63bSummary.observerTriggerable
                + "; resolved cells consume grid moisture/thermal energy with ledger handoff.");
        notes.add(
            "M6.3c convection/microphysics fidelity: fidelity="
                + (effective.stormFidelityConfig().enabled ? "on" : "off")
                + ", microphysicsFidelity="
                + (effective.microphysicsConfig().fidelityEnabled ? "on" : "off")
                + ", subtypes(LP/HP/CLASSIC)="
                + m63cSummary.lpStormCount
                + "/"
                + m63cSummary.hpStormCount
                + "/"
                + m63cSummary.classicStormCount
                + ", maxAnvil="
                + fmt(m63cSummary.maxAnvil01)
                + ", maxOutflow="
                + fmt(m63cSummary.maxOutflow01)
                + ", meanPrecipitationEfficiency="
                + fmt(m63cSummary.meanPrecipitationEfficiency01)
                + ", maxHailSizeMm="
                + fmt(m63cSummary.maxStormHailSizeMm)
                + ", gridMaxHailDiameterMm="
                + fmt(m63cSummary.gridMaxHailDiameterMm)
                + ", gridMaxAnvilIce="
                + fmt(m63cSummary.gridMaxAnvilIce01)
                + ", gridMaxOutflow="
                + fmt(m63cSummary.gridMaxOutflow01)
                + ".");
        notes.add(
            "M6.3c storm climatology: enabled=" + (effective.stormClimatologyConfig().enabled ? "on" : "off")
                + ", season01="
                + fmt(m63cSummary.season01)
                + ", regime01="
                + fmt(m63cSummary.regime01)
                + ", spawnInterval="
                + fmt(m63cSummary.spawnIntervalSeconds)
                + "s, intensityMean="
                + fmt(m63cSummary.intensityMean01)
                + ", hailPropensity="
                + fmt(m63cSummary.hailPropensity01)
                + ", tornadoPropensity="
                + fmt(m63cSummary.tornadoPropensity01)
                + ", preferredBearing="
                + fmt(m63cSummary.preferredMotionBearingDegrees)
                + "deg, preferredSpeed="
                + fmt(m63cSummary.preferredMotionSpeedMps)
                + "m/s, spawns="
                + m63cSummary.longRunSpawnCount
                + ", tornadoes="
                + m63cSummary.longRunTornadoCount
                + ", trackedDistance="
                + fmt(m63cSummary.longRunTrackDistanceMeters)
                + "m, maxTornadoCycle="
                + m63cSummary.maxTornadoCycleIndex
                + "; deterministic design-level proxy only, not historical storm-track data or operational forecast skill.");
        notes.add(
            "M6.3d backend seasons/regimes/ocean/hydrology: season=" + m63dSummary.seasonName
                + " index="
                + m63dSummary.seasonIndex
                + " progress="
                + fmt(m63dSummary.seasonProgress01)
                + " year="
                + m63dSummary.yearIndex
                + " hemisphere="
                + m63dSummary.hemisphere
                + " (time-based backend foundation only; no gameplay/crop/HUD/Serene Seasons effect).");
        notes.add(
            "M6.3d multi-day regimes: enabled=" + (effective.climateRegimeConfig().enabled ? "on" : "off")
                + ", enso="
                + fmt(m63dSummary.ensoIndex)
                + ", nao="
                + fmt(m63dSummary.naoIndex)
                + ", monsoon="
                + fmt(m63dSummary.monsoonIndex)
                + ", blocking="
                + fmt(m63dSummary.blocking01)
                + ", jetRegime="
                + fmt(m63dSummary.jetRegimeIndex)
                + ", stormFrequencyMultiplier="
                + fmt(m63dSummary.stormFrequencyMultiplier)
                + ", wetDry="
                + fmt(m63dSummary.wetDryIndex)
                + ", wetSpellSeconds="
                + fmt(m63dSummary.wetSpellSeconds)
                + ", drySpellSeconds="
                + fmt(m63dSummary.drySpellSeconds)
                + "; deterministic design proxy only, no observational data, data assimilation or operational NWP skill.");
        notes.add(
            "M6.3d ocean memory: enabled=" + (effective.oceanMemoryConfig().enabled ? "on" : "off")
                + ", meanSstAnomalyC="
                + fmt(m63dSummary.meanSstAnomalyC)
                + ", maxAbsSstAnomalyC="
                + fmt(m63dSummary.maxAbsSstAnomalyC)
                + ", meanHeatTransport="
                + fmt(m63dSummary.meanOceanHeatTransport01)
                + ", maxCurrentMps="
                + fmt(m63dSummary.maxOceanCurrentMps)
                + ", meanRecycling="
                + fmt(m63dSummary.meanLandOceanRecycling01)
                + ", maxRecycling="
                + fmt(m63dSummary.maxLandOceanRecycling01)
                + "; coarse bounded ocean/land moisture proxy, not a full ocean PDE/GCM.");
        notes.add(
            "M6.3d land hydrology: enabled=" + (effective.hydrologyConfig().enabled ? "on" : "off")
                + ", meanRunoff="
                + fmt(m63dSummary.meanRunoff01)
                + ", maxRunoff="
                + fmt(m63dSummary.maxRunoff01)
                + ", meanRiverFlow="
                + fmt(m63dSummary.meanRiverFlow01)
                + ", maxRiverFlow="
                + fmt(m63dSummary.maxRiverFlow01)
                + ", maxFloodStorage="
                + fmt(m63dSummary.maxFloodStorage01)
                + ", maxWetSpellSeconds="
                + fmt(m63dSummary.maxWetSpellSeconds)
                + ", maxDrySpellSeconds="
                + fmt(m63dSummary.maxDrySpellSeconds)
                + "; bounded single-column/lateral proxy only, no Minecraft block/fluid placement or damage/crop/soil gameplay.");
        notes.add(
            "M6.3e bounded ensemble forecasting: enabled=" + (effective.ensembleForecastConfig().enabled ? "on" : "off")
                + ", members="
                + m63eSummary.memberCount
                + ", spreadMeters="
                + fmt(m63eSummary.positionSpreadMeters)
                + ", spread01="
                + fmt(m63eSummary.spread01)
                + ", cov(Pxx/Pxz/Pzz)="
                + fmt(m63eSummary.covarianceXXMeters2)
                + "/"
                + fmt(m63eSummary.covarianceXZMeters2)
                + "/"
                + fmt(m63eSummary.covarianceZZMeters2)
                + ", arrivalProb="
                + fmt(m63eSummary.arrivalProbability01)
                + ", hazardProb="
                + fmt(m63eSummary.hazardProbability01)
                + ", impactProb="
                + fmt(m63eSummary.impactProbability01)
                + ", severeProb="
                + fmt(m63eSummary.severeProbability01)
                + "; bounded storm-only ensemble proxy, not NWP/PDE and no future tornado prediction.");
        notes.add(
            "M6.3e assimilation: enabled=" + (effective.assimilationConfig().enabled ? "on" : "off")
                + ", provider="
                + m63eSummary.observationSource
                + " (synthetic="
                + m63eSummary.observationSynthetic
                + ")"
                + ", updates="
                + m63eSummary.assimilationUpdates
                + ", accepted="
                + m63eSummary.assimilationAccepted
                + ", rejected="
                + m63eSummary.assimilationRejected
                + ", covariance="
                + fmt(m63eSummary.assimilationCovariance01)
                + ", spread="
                + fmt(m63eSummary.assimilationSpread01)
                + ", gain="
                + fmt(m63eSummary.assimilationGain01)
                + ", innovationMeters="
                + fmt(m63eSummary.assimilationInnovationMeters)
                + ", innovationMps="
                + fmt(m63eSummary.assimilationInnovationMps)
                + "; bounded EK-like update with innovation/covariance gating; no real observational/reanalysis/NWP data bundled.");
        notes.add(
            "M6.3e self-climatology/verification: enabled=" + (effective.returnPeriodConfig().enabled ? "on" : "off")
                + ", samples="
                + m63eSummary.climatologySampleCount
                + ", mean="
                + fmt(m63eSummary.climatologyMean01)
                + ", std="
                + fmt(m63eSummary.climatologyStd01)
                + ", returnLevels(2/10/100y)="
                + fmt(m63eSummary.returnLevel2y01)
                + "/"
                + fmt(m63eSummary.returnLevel10y01)
                + "/"
                + fmt(m63eSummary.returnLevel100y01)
                + ", records="
                + m63eSummary.verificationRecordCount
                + ", resolved="
                + m63eSummary.verificationResolvedCount
                + ", brier="
                + fmt(m63eSummary.brierScore)
                + ", crps="
                + fmt(m63eSummary.crpsScore)
                + ", calibrationError="
                + fmt(m63eSummary.calibrationError)
                + "; return periods derived only from the model's own bounded long-run outputs and self-consistency unless an observation provider is supplied; never real-world calibrated.");
        notes.add(
            "M6.3e predictive warnings: enabled=" + (effective.predictiveWarningConfig().enabled ? "on" : "off")
                + ", issued="
                + m63eSummary.predictiveIssueCount
                + ", updated="
                + m63eSummary.predictiveUpdateCount
                + ", expired="
                + m63eSummary.predictiveExpireCount
                + ", active="
                + m63eSummary.predictiveActiveCount
                + ", minProbability="
                + fmt(m63eSummary.predictiveMinProbability01)
                + ", minConfidence="
                + fmt(m63eSummary.predictiveMinConfidence01)
                + "; forecast-derived probabilistic warning lifecycle separate from observed-hazard warnings; pure backend only and no future tornado prediction.");
        notes.add(
            "M6.3f world-scale/grid sync: gridSync=" + (m63fSummary.gridSyncEnabled ? "on" : "off")
                + ", interval="
                + m63fSummary.gridSyncIntervalTicks
                + "t"
                + ", range="
                + fmt(m63fSummary.gridSyncRangeBlocks)
                + "m"
                + ", maxColumns="
                + m63fSummary.gridSyncMaxColumns
                + ", maxPayloadBytes="
                + m63fSummary.gridSyncMaxPayloadBytes
                + ", sparse="
                + m63fSummary.gridSyncSparseEnabled
                + ", delta="
                + m63fSummary.gridSyncDeltaEnabled
                + ", domains="
                + (m63fSummary.domainsEnabled ? "on" : "off")
                + ", maxDomains="
                + m63fSummary.domainMaxDomains
                + ", maxActiveRegions="
                + m63fSummary.domainMaxActiveRegions
                + ", blend="
                + fmt(m63fSummary.domainBlendDistanceMeters)
                + "m"
                + ", chunkBudget="
                + m63fSummary.domainMaxChunkSamplesPerStep
                + "; bounded ROI/caps and chunk-aware blending/edge fallback only, never unbounded cell sync.");
        notes.add(
            "M6.3f grid persistence scale: lastWrite=" + fmt(m63fSummary.gridPersistLastWriteNanos / 1_000_000.0D)
                + "ms, lastRead="
                + fmt(m63fSummary.gridPersistLastReadNanos / 1_000_000.0D)
                + "ms, lastEncodedBytes="
                + m63fSummary.gridPersistLastEncodedBytes
                + ", maxEncodedBytes="
                + m63fSummary.gridPersistMaxEncodedBytes
                + ", arrays="
                + m63fSummary.gridPersistLastArrays
                + ", sparseArrays="
                + m63fSummary.gridPersistLastSparseArrays
                + ", columns="
                + m63fSummary.gridPersistColumns
                + ", points="
                + m63fSummary.gridPersistPoints
                + ", writes="
                + m63fSummary.gridPersistWrites
                + ", reads="
                + m63fSummary.gridPersistReads
                + "; bounded optional sparse v4-compatible encoding and scale telemetry.");
        if (!effective.seedSynoptic()) {
            notes.add("Preset synoptic fields were not seeded (weather.seedSynoptic=false).");
        } else {
            notes.add("Seeded preset synoptic air masses, pressure systems and fronts relative to the observer.");
        }
        if (options.hasPause()) {
            notes.add(
                "Observer absent during pause [" + options.pauseAtSeconds()
                    + ", "
                    + options.resumeAtSeconds()
                    + ") s; paused timeline samples are recorded as unavailable.");
        }
        if (gridEnabled && gridActive) {
            double originX = grid.originX();
            double originZ = grid.originZ();
            notes.add(
                "Atmosphere grid enabled: " + gridSummary.widthCells
                    + "x"
                    + gridSummary.heightCells
                    + " cells at "
                    + fmt(gridSummary.cellSizeMeters)
                    + " m ("
                    + gridSummary.levelCount
                    + " levels, "
                    + fmt(gridConfig.updateIntervalSeconds)
                    + " s updates) covering x=["
                    + fmt(originX)
                    + ", "
                    + fmt(originX + gridConfig.extentMetersX())
                    + "] z=["
                    + fmt(originZ)
                    + ", "
                    + fmt(originZ + gridConfig.extentMetersZ())
                    + "] m around the observer; grid state is authoritative inside its domain and the legacy analytic path is used outside.");
            notes.add(
                "Grid boundary/CIN cap: pblMin=" + fmt(boundaryConfig.pblMinMeters)
                    + " m pblMax="
                    + fmt(boundaryConfig.pblMaxMeters)
                    + " m cinScale="
                    + fmt(boundaryConfig.cinScaleJPerKg)
                    + " J/kg minInitiationFactor="
                    + fmt(boundaryConfig.minInitiationFactor)
                    + " suppressedCells="
                    + gridSummary.suppressedCellCount
                    + "; frontogenesisGain="
                    + fmt(gridConfig.frontogenesisGain)
                    + " jetLiftGain="
                    + fmt(gridConfig.jetLiftGain)
                    + " thermalWindCoupling="
                    + fmt(gridConfig.thermalWindCoupling)
                    + " pressureSteering="
                    + fmt(gridConfig.pressureSteering)
                    + "; storm feedback cooling="
                    + fmt(gridConfig.stormCoolingCPerSec)
                    + " C/s downdraft="
                    + fmt(gridConfig.stormDowndraftMps)
                    + " m/s evapFraction="
                    + fmt(gridConfig.stormEvapFraction)
                    + " coldPoolRelax="
                    + fmt(gridConfig.stormColdPoolRelaxSeconds)
                    + " s feedbackStorms="
                    + gridSummary.feedbackStormCount
                    + ".");
        } else if (gridEnabled) {
            notes.add("Atmosphere grid configured but not initialized; legacy analytic atmosphere path was sampled.");
        } else {
            notes.add(
                "Atmosphere grid disabled: legacy analytic atmosphere path only (no multi-level grid, boundary-layer cap or storm feedback).");
        }
        if (gridEnabled && gridActive) {
            if (gridSummary.surfaceEnabled) {
                notes.add(
                    "Surface energy-balance proxy enabled: deterministic solar/longwave radiation with cloud shading and longwave reduction, land/water/ice heat capacity, sensible/latent heat flux, evapotranspiration, root-zone moisture and snow accumulation/melt/albedo feedback; this is a design-level surface proxy with no crop or soil gameplay simulation.");
            } else {
                notes.add(
                    "Surface radiation/snow proxy disabled: no surface energy balance, evapotranspiration or snow/albedo feedback is applied.");
            }
            if (gridSummary.terrainEnabled) {
                notes.add(
                    "Terrain/orography proxy enabled: elevation lapse adjustment, orographic lift/cloud gain, rain-shadow drying, low-level blocking/steering and precipitation proxy are bounded design-level terrain effects, not a full mesoscale model.");
            } else {
                notes.add(
                    "Terrain/orography proxy disabled: no orographic lift, rain-shadow drying or terrain blocking/steering is applied.");
            }
            if (gridSummary.microphysicsEnabled) {
                notes.add(
                    "Cloud/moisture microphysics proxy enabled: bounded bulk cloud liquid/ice, rain, snow and graupel/graupel-hail proxies with autoconversion, accretion, riming, melting/freezing, fallout, sub-cloud evaporation and reflectivity/precipitation-efficiency proxies; this is a design-level bulk microphysics proxy, not a bin microphysics or cloud-resolving model.");
            } else {
                notes.add(
                    "Cloud/moisture microphysics disabled: legacy grid cloud proxy path only, with no hydrometeor categories, precipitation flux, reflectivity or evaporation feedback.");
            }
        } else if (effective.microphysicsConfig().enabled) {
            notes.add(
                "Cloud/moisture microphysics configured but the atmosphere grid is not active; legacy analytic atmosphere path was sampled.");
        }

        if (effective.hazardConfig().enabled) {
            notes.add(
                "Observed hazard backend enabled: tornado, downburst/straight-line wind, hail, heavy-rain/flash-flood and lightning-risk footprints are derived only from current simulated storm/tornado/strike state and expire deterministically; no gameplay hazards are created.");
        } else {
            notes.add("Observed hazard backend disabled: legacy behavior preserved and no hazards.csv is emitted.");
        }
        if (effective.warningConfig().enabled) {
            notes.add(
                "Warning/alert lifecycle enabled: warnings issue/update/expire only from active observed hazards with per-source cooldowns; paused/offscreen data never generates invented warnings.");
        } else {
            notes.add("Warning/alert lifecycle disabled: legacy behavior preserved and no warnings.csv is emitted.");
        }
        if (effective.verificationConfig().enabled) {
            notes.add(
                "Forecast uncertainty and verification enabled: storm-only arrival/range/ETA uncertainty windows and deterministic verification/hindcast metrics compare prior forecasts/warnings with observed outcomes; future tornado genesis/path/EF/ETA are never forecast.");
        } else {
            notes.add(
                "Forecast uncertainty/verification disabled: legacy behavior preserved and no verification.csv is emitted.");
        }

        WeatherReport sharedReport = buildSharedWeatherReport(seed, finalTime, storms, runtime, eventRows, notes);

        return new WeatherAppReport(
            scenario,
            effective.rows(),
            current,
            jet,
            windLevels,
            shear,
            pressureRows,
            frontRows,
            stormRows,
            tornadoRows,
            eventRows,
            timelineRows,
            outlookRows,
            notes,
            sharedReport,
            gridSummary,
            boundarySummary,
            gridProfileRows,
            stormFeedbackRows,
            hazardRows,
            warningRows,
            uncertaintyRows,
            verificationSummary,
            verificationForecasts,
            verificationWarnings,
            lightningSummary,
            m63bSummary,
            m63cSummary,
            m63dSummary,
            m63eSummary,
            m63fSummary,
            spatialRows);
    }

    /** Package-private runtime seam shared by report generation and long-horizon coupled tests. */
    static AtmosphericRuntime createRuntime(WeatherAppEffectiveConfig effective, long seed, double observerX,
        double observerZ, WeatherAppPreset preset) {
        if (effective == null) throw new IllegalArgumentException("effective must not be null");
        if (preset == null) throw new IllegalArgumentException("preset must not be null");
        AtmosphereGridConfig gridConfig = effective.gridConfig();
        BoundaryLayerConfig boundaryConfig = effective.boundaryConfig();
        return AtmosphericRuntime
            .builder(seed, effective.climateSource(), effective.climateConfig(), effective.simulationConfig())
            .mode(effective.climateMode())
            .jetStream(effective.jetConfig())
            // Coarser than the pure-core lab but covers the same -2048..2048 m observer region while keeping
            // multi-hour app runs quick; this is the same bounded moisture lattice type used by the server.
            .moistureGrid(
                -2048.0D,
                -2048.0D,
                32,
                32,
                128.0D,
                effective.initialMoisture(),
                effective.moistureFrontGain())
            .gridConfig(gridConfig)
            .boundaryConfig(boundaryConfig)
            .surfaceConfig(effective.surfaceConfig())
            .terrainConfig(effective.terrainConfig())
            .microphysicsConfig(effective.microphysicsConfig())
            .synopticDynamicsConfig(effective.synopticDynamicsConfig())
            .conservationConfig(effective.conservationConfig())
            .resolvedConvectionConfig(effective.resolvedConvectionConfig())
            .stormFidelityConfig(effective.stormFidelityConfig())
            .stormClimatologyConfig(effective.stormClimatologyConfig())
            .climateRegimeConfig(effective.climateRegimeConfig())
            .oceanMemoryConfig(effective.oceanMemoryConfig())
            .hydrologyConfig(effective.hydrologyConfig())
            .lightningConfig(effective.lightningConfig())
            .surfaceProvider(preset.surfaceProvider())
            .gridOrigin(observerX - gridConfig.extentMetersX() / 2.0D, observerZ - gridConfig.extentMetersZ() / 2.0D)
            .maxStepSeconds(RUNTIME_STEP_SECONDS)
            .build();
    }

    private static void collectSpatialSnapshot(AtmosphericRuntime runtime, int slotIndex, double startSeconds,
        double endSeconds, List<WeatherAppReport.SpatialTimelineRow> rows) {
        AtmosphereGrid grid = runtime.grid();
        if (grid == null || !grid.isInitialized()) return;
        AtmosphereGridConfig config = grid.config();
        double width = config.widthCells * config.cellSizeMeters;
        double height = config.heightCells * config.cellSizeMeters;
        for (int sampleZ = 0; sampleZ < 5; sampleZ++) {
            double z = grid.originZ() + ((sampleZ + 0.5D) / 5.0D) * height;
            for (int sampleX = 0; sampleX < 5; sampleX++) {
                double x = grid.originX() + ((sampleX + 0.5D) / 5.0D) * width;
                GridColumnSample column = grid.sampleColumn(x, z);
                rows.add(
                    new WeatherAppReport.SpatialTimelineRow(
                        slotIndex,
                        startSeconds,
                        endSeconds,
                        sampleX,
                        sampleZ,
                        x,
                        z,
                        finiteOrNaN(column.temperatureCelsius),
                        finiteOrNaN(column.pressureHpa),
                        finiteOrNaN(column.relativeHumidity),
                        finiteOrNaN(column.cloud01),
                        finiteOrNaN(column.windXMps),
                        finiteOrNaN(column.windZMps),
                        finiteOrNaN(column.capeJPerKg),
                        column.surfaceEnabled ? finiteOrNaN(column.surfaceMoisture01) : Double.NaN,
                        column.surfaceEnabled ? finiteOrNaN(column.rootZoneMoisture01) : Double.NaN,
                        column.surfaceEnabled ? finiteOrNaN(column.snowDepthMeters) : Double.NaN,
                        column.microphysicsEnabled ? finiteOrNaN(column.surfaceRainRate01) : Double.NaN,
                        column.microphysicsEnabled ? finiteOrNaN(column.reflectivityDbz) : Double.NaN,
                        column.surfaceEnabled,
                        column.terrainEnabled,
                        column.microphysicsEnabled));
            }
        }
    }

    private static int countNonSupercellActive(List<Storm> storms) {
        int count = 0;
        for (Storm storm : storms) {
            if (storm.active() && storm.supercellSubtype() == StormSubtype.NONE) count++;
        }
        return count;
    }

    /**
     * Projects the same final runtime state into the shared M4/M6 {@link WeatherReport} value object so the app can
     * render the existing deterministic report format without duplicating any simulation or forecast logic.
     */
    private static WeatherReport buildSharedWeatherReport(long seed, double finalTime, List<Storm> storms,
        AtmosphericRuntime runtime, List<WeatherAppReport.EventRow> eventRows, List<String> notes) {
        List<WeatherReport.StormRow> sharedStorms = new ArrayList<WeatherReport.StormRow>();
        int active = 0;
        double maxIntensity = 0.0D;
        for (Storm storm : storms) {
            if (storm.active()) active++;
            maxIntensity = Math.max(maxIntensity, storm.intensity());
            sharedStorms.add(sharedStormRow(storm));
        }
        List<WeatherReport.TornadoRow> sharedTornados = new ArrayList<WeatherReport.TornadoRow>();
        Map<Long, Storm> byId = new HashMap<Long, Storm>();
        for (Storm storm : storms) byId.put(Long.valueOf(storm.id()), storm);
        for (Tornado tornado : runtime.simulation()
            .tornados()) {
            Storm parent = byId.get(Long.valueOf(tornado.parentStormId()));
            TornadoTrack track = TornadoTrackFactory.fromTornado(tornado, parent);
            if (track == null) continue;
            sharedTornados.add(
                new WeatherReport.TornadoRow(
                    track.id,
                    track.parentStormId,
                    track.x,
                    track.z,
                    track.stage == null ? "NASCENT" : track.stage.name(),
                    track.strength01,
                    track.radiusMeters,
                    track.heightMeters,
                    track.condensation01,
                    track.windMps,
                    track.peakWindMps,
                    track.efProxy == null ? "EFU" : track.efProxy.label(),
                    track.ageSeconds,
                    track.simulated));
        }
        List<WeatherReport.EventRow> sharedEvents = new ArrayList<WeatherReport.EventRow>();
        for (WeatherAppReport.EventRow row : eventRows) {
            sharedEvents.add(
                new WeatherReport.EventRow(
                    row.type,
                    row.timeSeconds,
                    row.stormId,
                    row.otherStormId,
                    row.x,
                    row.z,
                    row.detail));
        }
        List<WeatherReport.EnvironmentRow> environments = new ArrayList<WeatherReport.EnvironmentRow>();
        environments.add(
            new WeatherReport.EnvironmentRow(
                "weather-app-final",
                finalTime,
                storms.size(),
                active,
                maxIntensity,
                runtime.simulation()
                    .lightningCount(),
                sharedEvents.size()));
        List<String> sharedNotes = new ArrayList<String>(notes);
        sharedNotes.add("Shared WeatherReport view generated from the same headless WeatherApp runtime state.");
        return new WeatherReport(
            seed,
            finalTime,
            sharedStorms,
            sharedEvents,
            environments,
            sharedNotes,
            sharedTornados);
    }

    private static WeatherReport.StormRow sharedStormRow(Storm storm) {
        String mode = storm.mode()
            .name();
        double velocity = Math.hypot(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond());
        if (storm.mode() != com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode.SUPERCELL) {
            return new WeatherReport.StormRow(
                storm.id(),
                mode,
                storm.stage()
                    .name(),
                storm.x(),
                storm.z(),
                velocity,
                storm.radiusMeters(),
                storm.intensity(),
                storm.remainingSeconds(),
                storm.precipitationType()
                    .name(),
                storm.hailIntensity(),
                storm.active());
        }
        MoverHand hand = storm.moverHand() == null ? MoverHand.NONE : storm.moverHand();
        StormRotation rotation = storm.rotation();
        StormKinematics kinematics = storm.kinematics();
        double srh0to1 = kinematics == null ? 0.0D : kinematics.srh01ForHand(hand);
        return new WeatherReport.StormRow(
            storm.id(),
            mode,
            storm.stage()
                .name(),
            storm.x(),
            storm.z(),
            velocity,
            storm.radiusMeters(),
            storm.intensity(),
            storm.remainingSeconds(),
            storm.precipitationType()
                .name(),
            storm.hailIntensity(),
            storm.active(),
            hand.name(),
            rotation == null ? 0.0D : rotation.updraftRotation01(),
            rotation == null ? 0.0D : rotation.mesocycloneRadiusMeters(),
            srh0to1,
            rotation == null ? 0.0D : rotation.occlusion01(),
            rotation == null ? 0.0D : rotation.hookEcho01(),
            rotation == null ? 0.0D : rotation.rfdNotch01(),
            rotation == null ? 0.0D : rotation.wallCloud01(),
            rotation == null ? 0.0D : rotation.overshootingTop01(),
            storm.simulated());
    }

    private static double finiteOrNaN(double value) {
        return Double.isFinite(value) ? value : Double.NaN;
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    private static String fmt(double value) {
        return WeatherAppKnobOverrides.formatDouble(value);
    }

    private static void collectSample(AtmosphericRuntime runtime, TimelineAccumulator acc, double x, double z) {
        ClimateSample sample = runtime.sample(x, z);
        double windSpeed = Math.hypot(sample.windXMps, sample.windZMps);
        if (!Double.isFinite(windSpeed)) windSpeed = 0.0D;
        double jetSpeed = runtime.synopticJet()
            .sample(x, z, runtime.timeSeconds()).windSpeedMps;
        if (!Double.isFinite(jetSpeed)) jetSpeed = 0.0D;
        boolean gridActive = false;
        double maxFrontogenesis = Double.NaN;
        double maxJetLift = Double.NaN;
        double minInitiation = Double.NaN;
        double maxCin = Double.NaN;
        double maxColdPool = Double.NaN;
        double maxCloud = Double.NaN;
        boolean surfaceActive = false;
        boolean terrainActive = false;
        double netRadiation = Double.NaN;
        double snowDepth = Double.NaN;
        double orographicLift = Double.NaN;
        double rainShadow = Double.NaN;
        double terrainBlocking = Double.NaN;
        double precipitationProxy = Double.NaN;
        boolean microphysicsActive = false;
        double rain01 = Double.NaN;
        double snow01 = Double.NaN;
        double graupel01 = Double.NaN;
        double reflectivityDbz = Double.NaN;
        double subCloudEvaporation01 = Double.NaN;
        double precipitationEfficiency01 = Double.NaN;
        double freezingLevelMeters = Double.NaN;
        AtmosphereGrid grid = runtime.grid();
        if (grid != null && grid.isInitialized()) {
            GridColumnSample column = grid.sampleColumn(x, z);
            gridActive = true;
            maxFrontogenesis = column.frontogenesis01;
            maxJetLift = column.jetLift01;
            minInitiation = column.initiationFactor01;
            maxCin = column.cinJPerKg;
            maxColdPool = column.coldPoolDepthMeters;
            maxCloud = column.cloud01;
            surfaceActive = column.surfaceEnabled;
            terrainActive = column.terrainEnabled;
            if (surfaceActive) {
                netRadiation = column.netRadiationWm2;
                snowDepth = column.snowDepthMeters;
            }
            if (terrainActive) {
                orographicLift = column.orographicLift01;
                rainShadow = column.rainShadow01;
                terrainBlocking = column.terrainBlocking01;
                precipitationProxy = column.precipitationProxy01;
            }
            if (column.microphysicsEnabled) {
                microphysicsActive = true;
                rain01 = column.rain01;
                snow01 = column.snow01;
                graupel01 = column.graupel01;
                reflectivityDbz = column.reflectivityDbz;
                subCloudEvaporation01 = column.subCloudEvaporation01;
                precipitationEfficiency01 = column.precipitationEfficiency01;
                freezingLevelMeters = column.freezingLevelMeters;
            }
        }

        int activeCount = 0;
        double maxIntensity = 0.0D;
        TreeSet<Long> stormIds = new TreeSet<Long>();
        for (Storm storm : runtime.simulation()
            .field()
            .storms()) {
            if (!storm.active()) continue;
            activeCount++;
            double intensity = Double.isFinite(storm.intensity()) ? storm.intensity() : 0.0D;
            if (intensity > maxIntensity) maxIntensity = intensity;
            stormIds.add(Long.valueOf(storm.id()));
        }
        TreeSet<Long> tornadoIds = new TreeSet<Long>();
        for (Tornado tornado : runtime.simulation()
            .tornados()) {
            tornadoIds.add(Long.valueOf(tornado.id()));
        }
        acc.add(
            sample.temperatureCelsius,
            windSpeed,
            jetSpeed,
            activeCount,
            maxIntensity,
            stormIds,
            tornadoIds,
            gridActive,
            maxFrontogenesis,
            maxJetLift,
            minInitiation,
            maxCin,
            maxColdPool,
            maxCloud,
            surfaceActive,
            terrainActive,
            netRadiation,
            snowDepth,
            orographicLift,
            rainShadow,
            terrainBlocking,
            precipitationProxy,
            microphysicsActive,
            rain01,
            snow01,
            graupel01,
            reflectivityDbz,
            subCloudEvaporation01,
            precipitationEfficiency01,
            freezingLevelMeters);
    }

    private static Storm findDominantStorm(List<Storm> storms, double x, double z) {
        Storm withinRadius = null;
        double withinDistance = Double.POSITIVE_INFINITY;
        for (Storm storm : storms) {
            if (!storm.active() || !storm.simulated()) continue;
            double distance = distance(storm, x, z);
            if (distance <= storm.radiusMeters() && distance < withinDistance) {
                withinRadius = storm;
                withinDistance = distance;
            }
        }
        if (withinRadius != null) return withinRadius;
        Storm nearestActive = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (Storm storm : storms) {
            if (!storm.active()) continue;
            double distance = distance(storm, x, z);
            if (distance < nearestDistance) {
                nearestActive = storm;
                nearestDistance = distance;
            }
        }
        return nearestActive;
    }

    private static double distance(Storm storm, double x, double z) {
        double dx = storm.x() - x;
        double dz = storm.z() - z;
        double value = Math.hypot(dx, dz);
        return Double.isFinite(value) ? value : Double.POSITIVE_INFINITY;
    }

    private static WeatherAppReport.StormRow stormRow(Storm storm) {
        MoverHand hand = storm.moverHand() == null ? MoverHand.NONE : storm.moverHand();
        StormRotation rotation = storm.rotation();
        StormKinematics kinematics = storm.kinematics();
        double srh0to1 = kinematics == null ? 0.0D : kinematics.srh01ForHand(hand);
        if (!Double.isFinite(srh0to1)) srh0to1 = 0.0D;
        double rotation01 = rotation == null ? 0.0D : rotation.updraftRotation01();
        if (!Double.isFinite(rotation01)) rotation01 = 0.0D;
        double velocity = Math.hypot(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond());
        if (!Double.isFinite(velocity)) velocity = 0.0D;
        return new WeatherAppReport.StormRow(
            storm.id(),
            storm.mode() == null ? "UNKNOWN"
                : storm.mode()
                    .name(),
            storm.stage() == null ? "FORMING"
                : storm.stage()
                    .name(),
            storm.x(),
            storm.z(),
            velocity,
            storm.radiusMeters(),
            storm.intensity(),
            storm.active(),
            storm.simulated(),
            hand.name(),
            rotation01,
            srh0to1);
    }

    private static final class TimelineAccumulator {

        private final int slotIndex;
        private final double startSeconds;
        private final double endSeconds;
        private int sampleCount;
        private double minTemperature = Double.POSITIVE_INFINITY;
        private double maxTemperature = Double.NEGATIVE_INFINITY;
        private double maxWindSpeed = Double.NEGATIVE_INFINITY;
        private double maxJetSpeed = Double.NEGATIVE_INFINITY;
        private int maxActiveStorms = -1;
        private double maxStormIntensity = Double.NEGATIVE_INFINITY;
        private boolean gridActive;
        private double maxFrontogenesis = Double.NEGATIVE_INFINITY;
        private double maxJetLift = Double.NEGATIVE_INFINITY;
        private double minInitiationFactor = Double.POSITIVE_INFINITY;
        private double maxCin = Double.NEGATIVE_INFINITY;
        private double maxColdPoolDepth = Double.NEGATIVE_INFINITY;
        private double maxCloud = Double.NEGATIVE_INFINITY;
        private boolean surfaceActive;
        private boolean terrainActive;
        private double minNetRadiation = Double.POSITIVE_INFINITY;
        private double maxNetRadiation = Double.NEGATIVE_INFINITY;
        private double maxSnowDepth = Double.NEGATIVE_INFINITY;
        private double maxOrographicLift = Double.NEGATIVE_INFINITY;
        private double maxRainShadow = Double.NEGATIVE_INFINITY;
        private double maxTerrainBlocking = Double.NEGATIVE_INFINITY;
        private double maxPrecipitationProxy = Double.NEGATIVE_INFINITY;
        private boolean microphysicsActive;
        private double maxRain = Double.NEGATIVE_INFINITY;
        private double maxSnow = Double.NEGATIVE_INFINITY;
        private double maxGraupel = Double.NEGATIVE_INFINITY;
        private double maxReflectivity = Double.NEGATIVE_INFINITY;
        private double maxSubCloudEvaporation = Double.NEGATIVE_INFINITY;
        private double precipitationEfficiencySum;
        private int precipitationEfficiencyCount;
        private double minFreezingLevel = Double.POSITIVE_INFINITY;
        private double maxFreezingLevel = Double.NEGATIVE_INFINITY;
        private final TreeSet<Long> stormIds = new TreeSet<Long>();
        private final TreeSet<Long> tornadoIds = new TreeSet<Long>();

        private TimelineAccumulator(int slotIndex, double startSeconds, double endSeconds) {
            this.slotIndex = slotIndex;
            this.startSeconds = startSeconds;
            this.endSeconds = endSeconds;
        }

        private void add(double temperature, double windSpeed, double jetSpeed, int activeStorms, double maxIntensity,
            TreeSet<Long> observedStormIds, TreeSet<Long> observedTornadoIds, boolean observedGridActive,
            double observedMaxFrontogenesis, double observedMaxJetLift, double observedMinInitiation,
            double observedMaxCin, double observedMaxColdPool, double observedMaxCloud, boolean observedSurfaceActive,
            boolean observedTerrainActive, double observedNetRadiation, double observedSnowDepth,
            double observedOrographicLift, double observedRainShadow, double observedTerrainBlocking,
            double observedPrecipitationProxy, boolean observedMicrophysicsActive, double observedRain01,
            double observedSnow01, double observedGraupel01, double observedReflectivityDbz,
            double observedSubCloudEvaporation01, double observedPrecipitationEfficiency01,
            double observedFreezingLevelMeters) {
            sampleCount++;
            if (observedGridActive) {
                if (observedSurfaceActive) {
                    surfaceActive = true;
                    if (Double.isFinite(observedNetRadiation)) {
                        if (observedNetRadiation < minNetRadiation) minNetRadiation = observedNetRadiation;
                        if (observedNetRadiation > maxNetRadiation) maxNetRadiation = observedNetRadiation;
                    }
                    if (Double.isFinite(observedSnowDepth) && observedSnowDepth > maxSnowDepth) {
                        maxSnowDepth = observedSnowDepth;
                    }
                }
                if (observedTerrainActive) {
                    terrainActive = true;
                    if (Double.isFinite(observedOrographicLift) && observedOrographicLift > maxOrographicLift) {
                        maxOrographicLift = observedOrographicLift;
                    }
                    if (Double.isFinite(observedRainShadow) && observedRainShadow > maxRainShadow) {
                        maxRainShadow = observedRainShadow;
                    }
                    if (Double.isFinite(observedTerrainBlocking) && observedTerrainBlocking > maxTerrainBlocking) {
                        maxTerrainBlocking = observedTerrainBlocking;
                    }
                    if (Double.isFinite(observedPrecipitationProxy)
                        && observedPrecipitationProxy > maxPrecipitationProxy) {
                        maxPrecipitationProxy = observedPrecipitationProxy;
                    }
                }
                gridActive = true;
                if (Double.isFinite(observedMaxFrontogenesis) && observedMaxFrontogenesis > maxFrontogenesis) {
                    maxFrontogenesis = observedMaxFrontogenesis;
                }
                if (Double.isFinite(observedMaxJetLift) && observedMaxJetLift > maxJetLift) {
                    maxJetLift = observedMaxJetLift;
                }
                if (Double.isFinite(observedMinInitiation) && observedMinInitiation < minInitiationFactor) {
                    minInitiationFactor = observedMinInitiation;
                }
                if (Double.isFinite(observedMaxCin) && observedMaxCin > maxCin) maxCin = observedMaxCin;
                if (Double.isFinite(observedMaxColdPool) && observedMaxColdPool > maxColdPoolDepth) {
                    maxColdPoolDepth = observedMaxColdPool;
                }
                if (Double.isFinite(observedMaxCloud) && observedMaxCloud > maxCloud) maxCloud = observedMaxCloud;
                if (observedMicrophysicsActive) {
                    microphysicsActive = true;
                    if (Double.isFinite(observedRain01) && observedRain01 > maxRain) maxRain = observedRain01;
                    if (Double.isFinite(observedSnow01) && observedSnow01 > maxSnow) maxSnow = observedSnow01;
                    if (Double.isFinite(observedGraupel01) && observedGraupel01 > maxGraupel) {
                        maxGraupel = observedGraupel01;
                    }
                    if (Double.isFinite(observedReflectivityDbz) && observedReflectivityDbz > maxReflectivity) {
                        maxReflectivity = observedReflectivityDbz;
                    }
                    if (Double.isFinite(observedSubCloudEvaporation01)
                        && observedSubCloudEvaporation01 > maxSubCloudEvaporation) {
                        maxSubCloudEvaporation = observedSubCloudEvaporation01;
                    }
                    if (Double.isFinite(observedPrecipitationEfficiency01)) {
                        precipitationEfficiencySum += observedPrecipitationEfficiency01;
                        precipitationEfficiencyCount++;
                    }
                    if (Double.isFinite(observedFreezingLevelMeters)) {
                        if (observedFreezingLevelMeters < minFreezingLevel) {
                            minFreezingLevel = observedFreezingLevelMeters;
                        }
                        if (observedFreezingLevelMeters > maxFreezingLevel) {
                            maxFreezingLevel = observedFreezingLevelMeters;
                        }
                    }
                }
            }
            if (Double.isFinite(temperature)) {
                if (temperature < minTemperature) minTemperature = temperature;
                if (temperature > maxTemperature) maxTemperature = temperature;
            }
            if (Double.isFinite(windSpeed) && windSpeed > maxWindSpeed) maxWindSpeed = windSpeed;
            if (Double.isFinite(jetSpeed) && jetSpeed > maxJetSpeed) maxJetSpeed = jetSpeed;
            if (activeStorms > maxActiveStorms) maxActiveStorms = activeStorms;
            if (Double.isFinite(maxIntensity) && maxIntensity > maxStormIntensity) {
                maxStormIntensity = maxIntensity;
            }
            stormIds.addAll(observedStormIds);
            tornadoIds.addAll(observedTornadoIds);
        }

        private WeatherAppReport.TimelineSlot toSlot() {
            if (sampleCount <= 0) {
                return new WeatherAppReport.TimelineSlot(
                    slotIndex,
                    startSeconds,
                    endSeconds,
                    false,
                    0,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    -1,
                    Double.NaN,
                    Collections.<Long>emptyList(),
                    Collections.<Long>emptyList(),
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    false,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN,
                    Double.NaN);
            }
            double minTemp = Double.isInfinite(minTemperature) ? Double.NaN : minTemperature;
            double maxTemp = Double.isInfinite(maxTemperature) ? Double.NaN : maxTemperature;
            double maxWind = Double.isInfinite(maxWindSpeed) ? Double.NaN : maxWindSpeed;
            double maxJet = Double.isInfinite(maxJetSpeed) ? Double.NaN : maxJetSpeed;
            double maxIntensity = Double.isInfinite(maxStormIntensity) ? 0.0D : maxStormIntensity;
            double fg = gridActive && Double.isFinite(maxFrontogenesis) ? maxFrontogenesis : Double.NaN;
            double jetLift = gridActive && Double.isFinite(maxJetLift) ? maxJetLift : Double.NaN;
            double init = gridActive && Double.isFinite(minInitiationFactor) ? minInitiationFactor : Double.NaN;
            double cin = gridActive && Double.isFinite(maxCin) ? maxCin : Double.NaN;
            double cold = gridActive && Double.isFinite(maxColdPoolDepth) ? maxColdPoolDepth : Double.NaN;
            double cloud = gridActive && Double.isFinite(maxCloud) ? maxCloud : Double.NaN;
            double netMin = gridActive && surfaceActive && Double.isFinite(minNetRadiation) ? minNetRadiation
                : Double.NaN;
            double netMax = gridActive && surfaceActive && Double.isFinite(maxNetRadiation) ? maxNetRadiation
                : Double.NaN;
            double snow = gridActive && surfaceActive && Double.isFinite(maxSnowDepth) ? maxSnowDepth : Double.NaN;
            double oro = gridActive && terrainActive && Double.isFinite(maxOrographicLift) ? maxOrographicLift
                : Double.NaN;
            double shadow = gridActive && terrainActive && Double.isFinite(maxRainShadow) ? maxRainShadow : Double.NaN;
            double block = gridActive && terrainActive && Double.isFinite(maxTerrainBlocking) ? maxTerrainBlocking
                : Double.NaN;
            double precip = gridActive && terrainActive && Double.isFinite(maxPrecipitationProxy)
                ? maxPrecipitationProxy
                : Double.NaN;
            boolean micro = gridActive && microphysicsActive;
            double microRain = micro && Double.isFinite(maxRain) ? maxRain : Double.NaN;
            double microSnow = micro && Double.isFinite(maxSnow) ? maxSnow : Double.NaN;
            double microGraupel = micro && Double.isFinite(maxGraupel) ? maxGraupel : Double.NaN;
            double microReflectivity = micro && Double.isFinite(maxReflectivity) ? maxReflectivity : Double.NaN;
            double microEvap = micro && Double.isFinite(maxSubCloudEvaporation) ? maxSubCloudEvaporation : Double.NaN;
            double microEfficiency = micro && precipitationEfficiencyCount > 0
                ? precipitationEfficiencySum / precipitationEfficiencyCount
                : Double.NaN;
            double freezingMin = micro && Double.isFinite(minFreezingLevel) ? minFreezingLevel : Double.NaN;
            double freezingMax = micro && Double.isFinite(maxFreezingLevel) ? maxFreezingLevel : Double.NaN;
            return new WeatherAppReport.TimelineSlot(
                slotIndex,
                startSeconds,
                endSeconds,
                true,
                sampleCount,
                minTemp,
                maxTemp,
                maxWind,
                maxJet,
                maxActiveStorms < 0 ? 0 : maxActiveStorms,
                maxIntensity,
                new ArrayList<Long>(stormIds),
                new ArrayList<Long>(tornadoIds),
                fg,
                jetLift,
                init,
                cin,
                cold,
                cloud,
                gridActive,
                netMin,
                netMax,
                snow,
                oro,
                shadow,
                block,
                precip,
                microRain,
                microSnow,
                microGraupel,
                microReflectivity,
                microEvap,
                microEfficiency,
                freezingMin,
                freezingMax);
        }
    }

    /**
     * Convenience entry point matching
     * {@link WeatherAppRunner#run(String[], java.io.PrintStream, java.io.PrintStream)}.
     */
    public static int run(String[] args, java.io.PrintStream out, java.io.PrintStream err) {
        return WeatherAppRunner.run(args, out, err);
    }

    public static void main(String[] args) {
        int code = WeatherAppRunner.run(args, System.out, System.err);
        if (code != 0) System.exit(code);
    }
}
