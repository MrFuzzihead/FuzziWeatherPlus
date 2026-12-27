package com.mrfuzzihead.fuzziweatherplus.weather.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReport;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationSummary;

/**
 * Immutable value object holding every section of a headless weather-app run.
 *
 * <p>
 * The report contains no platform types and no mutable collections. Deterministic producers therefore render to
 * byte-stable text, JSON and CSV. Unavailable numeric values are represented by {@link Double#NaN} and unavailable
 * strings by {@code null}; formatters render them as {@code n/a} or JSON {@code null}.
 * </p>
 */
public final class WeatherAppReport {

    private final Scenario scenario;
    private final List<WeatherAppEffectiveConfig.Row> effectiveConfig;
    private final CurrentConditions current;
    private final JetSummary jet;
    private final List<WindLevel> windProfile;
    private final ShearSummary shear;
    private final List<PressureRow> pressureSystems;
    private final List<FrontRow> fronts;
    private final List<StormRow> storms;
    private final List<TornadoRow> tornadoes;
    private final List<EventRow> events;
    private final List<TimelineSlot> timeline;
    private final List<OutlookRow> outlook;
    private final List<String> notes;
    private final WeatherReport weatherReport;
    private final GridSummary grid;
    private final BoundarySummary boundary;
    private final List<GridLevelRow> gridProfile;
    private final List<StormFeedbackRow> stormFeedback;
    private final List<HazardRow> hazards;
    private final List<WarningRow> warnings;
    private final List<UncertaintyRow> uncertainty;
    private final VerificationSummary verification;
    private final List<VerificationMonitor.ForecastRecord> verificationForecasts;
    private final List<VerificationMonitor.WarningRecord> verificationWarnings;
    private final LightningSummary lightning;
    private final M63bSummary m63b;
    private final M63cSummary m63c;
    private final M63dSummary m63d;
    private final M63eSummary m63e;
    private final M63fSummary m63f;
    private final List<SpatialTimelineRow> spatialTimeline;

    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes) {
        this(
            scenario,
            effectiveConfig,
            current,
            jet,
            windProfile,
            shear,
            pressureSystems,
            fronts,
            storms,
            tornadoes,
            events,
            timeline,
            outlook,
            notes,
            null,
            GridSummary.disabled(AtmosphereGridConfig.defaults(), BoundaryLayerConfig.defaults()),
            BoundarySummary.disabled(BoundaryLayerConfig.defaults()),
            Collections.<GridLevelRow>emptyList(),
            Collections.<StormFeedbackRow>emptyList());
    }

    /** Constructor carrying the shared {@link WeatherReport} view and default disabled grid sections. */
    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport) {
        this(
            scenario,
            effectiveConfig,
            current,
            jet,
            windProfile,
            shear,
            pressureSystems,
            fronts,
            storms,
            tornadoes,
            events,
            timeline,
            outlook,
            notes,
            weatherReport,
            GridSummary.disabled(AtmosphereGridConfig.defaults(), BoundaryLayerConfig.defaults()),
            BoundarySummary.disabled(BoundaryLayerConfig.defaults()),
            Collections.<GridLevelRow>emptyList(),
            Collections.<StormFeedbackRow>emptyList());
    }

    /** Full constructor carrying the shared {@link WeatherReport} view and atmosphere-grid sections. */
    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport, GridSummary grid, BoundarySummary boundary, List<GridLevelRow> gridProfile,
        List<StormFeedbackRow> stormFeedback) {
        this(
            scenario,
            effectiveConfig,
            current,
            jet,
            windProfile,
            shear,
            pressureSystems,
            fronts,
            storms,
            tornadoes,
            events,
            timeline,
            outlook,
            notes,
            weatherReport,
            grid,
            boundary,
            gridProfile,
            stormFeedback,
            Collections.<HazardRow>emptyList(),
            Collections.<WarningRow>emptyList(),
            Collections.<UncertaintyRow>emptyList(),
            VerificationSummary.empty(),
            Collections.<VerificationMonitor.ForecastRecord>emptyList(),
            Collections.<VerificationMonitor.WarningRecord>emptyList());
    }

    /** Full constructor carrying M6.2f hazard, warning, uncertainty and verification sections. */
    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport, GridSummary grid, BoundarySummary boundary, List<GridLevelRow> gridProfile,
        List<StormFeedbackRow> stormFeedback, List<HazardRow> hazards, List<WarningRow> warnings,
        List<UncertaintyRow> uncertainty, VerificationSummary verification,
        List<VerificationMonitor.ForecastRecord> verificationForecasts,
        List<VerificationMonitor.WarningRecord> verificationWarnings) {
        this(
            scenario,
            effectiveConfig,
            current,
            jet,
            windProfile,
            shear,
            pressureSystems,
            fronts,
            storms,
            tornadoes,
            events,
            timeline,
            outlook,
            notes,
            weatherReport,
            grid,
            boundary,
            gridProfile,
            stormFeedback,
            hazards,
            warnings,
            uncertainty,
            verification,
            verificationForecasts,
            verificationWarnings,
            LightningSummary.disabled());
    }

    /** Full constructor carrying M6.3a lightning summary as well. */
    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport, GridSummary grid, BoundarySummary boundary, List<GridLevelRow> gridProfile,
        List<StormFeedbackRow> stormFeedback, List<HazardRow> hazards, List<WarningRow> warnings,
        List<UncertaintyRow> uncertainty, VerificationSummary verification,
        List<VerificationMonitor.ForecastRecord> verificationForecasts,
        List<VerificationMonitor.WarningRecord> verificationWarnings, LightningSummary lightning) {
        this(
            scenario,
            effectiveConfig,
            current,
            jet,
            windProfile,
            shear,
            pressureSystems,
            fronts,
            storms,
            tornadoes,
            events,
            timeline,
            outlook,
            notes,
            weatherReport,
            grid,
            boundary,
            gridProfile,
            stormFeedback,
            hazards,
            warnings,
            uncertainty,
            verification,
            verificationForecasts,
            verificationWarnings,
            lightning,
            M63bSummary.disabled());
    }

    /** Full constructor carrying M6.3b coupled synoptic, conservation and resolved-convection diagnostics. */
    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport, GridSummary grid, BoundarySummary boundary, List<GridLevelRow> gridProfile,
        List<StormFeedbackRow> stormFeedback, List<HazardRow> hazards, List<WarningRow> warnings,
        List<UncertaintyRow> uncertainty, VerificationSummary verification,
        List<VerificationMonitor.ForecastRecord> verificationForecasts,
        List<VerificationMonitor.WarningRecord> verificationWarnings, LightningSummary lightning, M63bSummary m63b) {
        this(
            scenario,
            effectiveConfig,
            current,
            jet,
            windProfile,
            shear,
            pressureSystems,
            fronts,
            storms,
            tornadoes,
            events,
            timeline,
            outlook,
            notes,
            weatherReport,
            grid,
            boundary,
            gridProfile,
            stormFeedback,
            hazards,
            warnings,
            uncertainty,
            verification,
            verificationForecasts,
            verificationWarnings,
            lightning,
            m63b,
            M63cSummary.disabled());
    }

    /** Full constructor carrying M6.3c convection/microphysics fidelity and climatology summary. */
    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport, GridSummary grid, BoundarySummary boundary, List<GridLevelRow> gridProfile,
        List<StormFeedbackRow> stormFeedback, List<HazardRow> hazards, List<WarningRow> warnings,
        List<UncertaintyRow> uncertainty, VerificationSummary verification,
        List<VerificationMonitor.ForecastRecord> verificationForecasts,
        List<VerificationMonitor.WarningRecord> verificationWarnings, LightningSummary lightning, M63bSummary m63b,
        M63cSummary m63c) {
        this(
            scenario,
            effectiveConfig,
            current,
            jet,
            windProfile,
            shear,
            pressureSystems,
            fronts,
            storms,
            tornadoes,
            events,
            timeline,
            outlook,
            notes,
            weatherReport,
            grid,
            boundary,
            gridProfile,
            stormFeedback,
            hazards,
            warnings,
            uncertainty,
            verification,
            verificationForecasts,
            verificationWarnings,
            lightning,
            m63b,
            m63c,
            M63dSummary.disabled());
    }

    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport, GridSummary grid, BoundarySummary boundary, List<GridLevelRow> gridProfile,
        List<StormFeedbackRow> stormFeedback, List<HazardRow> hazards, List<WarningRow> warnings,
        List<UncertaintyRow> uncertainty, VerificationSummary verification,
        List<VerificationMonitor.ForecastRecord> verificationForecasts,
        List<VerificationMonitor.WarningRecord> verificationWarnings, LightningSummary lightning, M63bSummary m63b,
        M63cSummary m63c, M63dSummary m63d) {
        this(
            scenario,
            effectiveConfig,
            current,
            jet,
            windProfile,
            shear,
            pressureSystems,
            fronts,
            storms,
            tornadoes,
            events,
            timeline,
            outlook,
            notes,
            weatherReport,
            grid,
            boundary,
            gridProfile,
            stormFeedback,
            hazards,
            warnings,
            uncertainty,
            verification,
            verificationForecasts,
            verificationWarnings,
            lightning,
            m63b,
            m63c,
            m63d,
            M63eSummary.disabled());
    }

    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport, GridSummary grid, BoundarySummary boundary, List<GridLevelRow> gridProfile,
        List<StormFeedbackRow> stormFeedback, List<HazardRow> hazards, List<WarningRow> warnings,
        List<UncertaintyRow> uncertainty, VerificationSummary verification,
        List<VerificationMonitor.ForecastRecord> verificationForecasts,
        List<VerificationMonitor.WarningRecord> verificationWarnings, LightningSummary lightning, M63bSummary m63b,
        M63cSummary m63c, M63dSummary m63d, M63eSummary m63e) {
        this(
            scenario,
            effectiveConfig,
            current,
            jet,
            windProfile,
            shear,
            pressureSystems,
            fronts,
            storms,
            tornadoes,
            events,
            timeline,
            outlook,
            notes,
            weatherReport,
            grid,
            boundary,
            gridProfile,
            stormFeedback,
            hazards,
            warnings,
            uncertainty,
            verification,
            verificationForecasts,
            verificationWarnings,
            lightning,
            m63b,
            m63c,
            m63d,
            m63e,
            M63fSummary.disabled());
    }

    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport, GridSummary grid, BoundarySummary boundary, List<GridLevelRow> gridProfile,
        List<StormFeedbackRow> stormFeedback, List<HazardRow> hazards, List<WarningRow> warnings,
        List<UncertaintyRow> uncertainty, VerificationSummary verification,
        List<VerificationMonitor.ForecastRecord> verificationForecasts,
        List<VerificationMonitor.WarningRecord> verificationWarnings, LightningSummary lightning, M63bSummary m63b,
        M63cSummary m63c, M63dSummary m63d, M63eSummary m63e, M63fSummary m63f) {
        this(
            scenario,
            effectiveConfig,
            current,
            jet,
            windProfile,
            shear,
            pressureSystems,
            fronts,
            storms,
            tornadoes,
            events,
            timeline,
            outlook,
            notes,
            weatherReport,
            grid,
            boundary,
            gridProfile,
            stormFeedback,
            hazards,
            warnings,
            uncertainty,
            verification,
            verificationForecasts,
            verificationWarnings,
            lightning,
            m63b,
            m63c,
            m63d,
            m63e,
            m63f,
            Collections.<SpatialTimelineRow>emptyList());
    }

    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport, GridSummary grid, BoundarySummary boundary, List<GridLevelRow> gridProfile,
        List<StormFeedbackRow> stormFeedback, List<HazardRow> hazards, List<WarningRow> warnings,
        List<UncertaintyRow> uncertainty, VerificationSummary verification,
        List<VerificationMonitor.ForecastRecord> verificationForecasts,
        List<VerificationMonitor.WarningRecord> verificationWarnings, LightningSummary lightning, M63bSummary m63b,
        M63cSummary m63c, M63dSummary m63d, M63eSummary m63e, M63fSummary m63f,
        List<SpatialTimelineRow> spatialTimeline) {
        if (scenario == null) throw new IllegalArgumentException("scenario");
        if (current == null) throw new IllegalArgumentException("current");
        if (jet == null) throw new IllegalArgumentException("jet");
        if (shear == null) throw new IllegalArgumentException("shear");
        this.scenario = scenario;
        this.effectiveConfig = copy(effectiveConfig, "effectiveConfig");
        this.current = current;
        this.jet = jet;
        this.windProfile = copy(windProfile, "windProfile");
        this.shear = shear;
        this.pressureSystems = copy(pressureSystems, "pressureSystems");
        this.fronts = copy(fronts, "fronts");
        this.storms = copy(storms, "storms");
        this.tornadoes = copy(tornadoes, "tornadoes");
        this.events = copy(events, "events");
        this.timeline = copy(timeline, "timeline");
        this.outlook = copy(outlook, "outlook");
        this.notes = copy(notes, "notes");
        this.weatherReport = weatherReport;
        if (grid == null) throw new IllegalArgumentException("grid");
        if (boundary == null) throw new IllegalArgumentException("boundary");
        this.grid = grid;
        this.boundary = boundary;
        this.gridProfile = copy(gridProfile, "gridProfile");
        this.stormFeedback = copy(stormFeedback, "stormFeedback");
        this.hazards = copy(hazards, "hazards");
        this.warnings = copy(warnings, "warnings");
        this.uncertainty = copy(uncertainty, "uncertainty");
        if (verification == null) throw new IllegalArgumentException("verification");
        this.verification = verification;
        this.verificationForecasts = copy(verificationForecasts, "verificationForecasts");
        this.verificationWarnings = copy(verificationWarnings, "verificationWarnings");
        if (lightning == null) throw new IllegalArgumentException("lightning");
        this.lightning = lightning;
        if (m63b == null) throw new IllegalArgumentException("m63b");
        this.m63b = m63b;
        if (m63c == null) throw new IllegalArgumentException("m63c");
        this.m63c = m63c;
        this.m63d = m63d == null ? M63dSummary.disabled() : m63d;
        this.m63e = m63e == null ? M63eSummary.disabled() : m63e;
        this.m63f = m63f == null ? M63fSummary.disabled() : m63f;
        this.spatialTimeline = copy(spatialTimeline, "spatialTimeline");
    }

    private static <T> List<T> copy(List<T> source, String name) {
        if (source == null) return Collections.emptyList();
        List<T> result = new ArrayList<T>(source.size());
        for (T value : source) {
            if (value == null) throw new IllegalArgumentException(name + " must not contain null");
            result.add(value);
        }
        return Collections.unmodifiableList(result);
    }

    public Scenario scenario() {
        return scenario;
    }

    public List<WeatherAppEffectiveConfig.Row> effectiveConfig() {
        return effectiveConfig;
    }

    public CurrentConditions current() {
        return current;
    }

    public JetSummary jet() {
        return jet;
    }

    public List<WindLevel> windProfile() {
        return windProfile;
    }

    public ShearSummary shear() {
        return shear;
    }

    public List<PressureRow> pressureSystems() {
        return pressureSystems;
    }

    public List<FrontRow> fronts() {
        return fronts;
    }

    public List<StormRow> storms() {
        return storms;
    }

    public List<TornadoRow> tornadoes() {
        return tornadoes;
    }

    public List<EventRow> events() {
        return events;
    }

    public List<TimelineSlot> timeline() {
        return timeline;
    }

    public List<OutlookRow> outlook() {
        return outlook;
    }

    public List<String> notes() {
        return notes;
    }

    /** Shared awareness report view built from the same final runtime state; may be null for value-object tests. */
    public WeatherReport weatherReport() {
        return weatherReport;
    }

    public GridSummary grid() {
        return grid;
    }

    public BoundarySummary boundary() {
        return boundary;
    }

    public List<GridLevelRow> gridProfile() {
        return gridProfile;
    }

    public List<StormFeedbackRow> stormFeedback() {
        return stormFeedback;
    }

    public List<HazardRow> hazards() {
        return hazards;
    }

    public List<WarningRow> warnings() {
        return warnings;
    }

    public List<UncertaintyRow> uncertainty() {
        return uncertainty;
    }

    public VerificationSummary verification() {
        return verification;
    }

    public List<VerificationMonitor.ForecastRecord> verificationForecasts() {
        return verificationForecasts;
    }

    public List<VerificationMonitor.WarningRecord> verificationWarnings() {
        return verificationWarnings;
    }

    public LightningSummary lightning() {
        return lightning;
    }

    public M63bSummary m63b() {
        return m63b;
    }

    public M63cSummary m63c() {
        return m63c;
    }

    public M63dSummary m63d() {
        return m63d;
    }

    public M63eSummary m63e() {
        return m63e;
    }

    public M63fSummary m63f() {
        return m63f;
    }

    /** Opt-in per-slot 5x5 spatial field rows; empty unless {@code --spatial-snapshots} was requested. */
    public List<SpatialTimelineRow> spatialTimeline() {
        return spatialTimeline;
    }

    /** Aggregate multi-level atmosphere-grid diagnostics plus effective grid and boundary settings. */
    public static final class GridSummary {

        public final boolean enabled;
        public final boolean initialized;
        public final boolean active;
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
        public final double minInitiationFactor;
        public final double pblMinMeters;
        public final double pblMaxMeters;
        public final double cinScaleJPerKg;
        public final double frontogenesisGain;
        public final double jetLiftGain;
        public final double pressureSteering;
        public final double stormCoolingCPerSec;
        public final double stormDowndraftMps;
        public final boolean surfaceEnabled;
        public final boolean terrainEnabled;
        public final int landCellCount;
        public final int waterCellCount;
        public final int iceCellCount;
        public final int vegetationCellCount;
        public final double meanSlope01;
        public final double maxSlope01;
        public final double meanSurfaceMoisture01;
        public final double meanRootZoneMoisture01;
        public final double meanSnowDepthMeters;
        public final double maxSnowDepthMeters;
        public final double meanSnowAlbedo01;
        public final double meanSurfaceAlbedo01;
        public final double meanAbsorbedSolarWm2;
        public final double meanLongwaveLossWm2;
        public final double minNetRadiationWm2;
        public final double meanNetRadiationWm2;
        public final double maxNetRadiationWm2;
        public final double meanSensibleHeatFluxWm2;
        public final double meanLatentHeatFluxWm2;
        public final double maxOrographicLift01;
        public final double maxRainShadow01;
        public final double maxTerrainBlocking01;
        public final double maxPrecipitationProxy01;
        public final boolean microphysicsEnabled;
        public final double meanCloudLiquid01;
        public final double meanCloudIce01;
        public final double maxRain01;
        public final double maxSnow01;
        public final double maxGraupel01;
        public final double meanPrecipitationFlux01;
        public final double maxPrecipitationFlux01;
        public final double maxSurfaceRainRate01;
        public final double maxSurfaceSnowRate01;
        public final double meanReflectivityDbz;
        public final double maxReflectivityDbz;
        public final double meanFreezingLevelMeters;
        public final double minFreezingLevelMeters;
        public final double maxFreezingLevelMeters;
        public final double meanSnowLevelMeters;
        public final double meanSubCloudEvaporation01;
        public final double maxSubCloudEvaporation01;
        public final double meanPrecipitationEfficiency01;
        public final double maxPrecipitationEfficiency01;

        public GridSummary(boolean enabled, boolean initialized, boolean active, int widthCells, int heightCells,
            int levelCount, double cellSizeMeters, double originX, double originZ, double timeSeconds, long updateCount,
            double meanTemperatureC, double minTemperatureC, double maxTemperatureC, double meanHumidity,
            double minHumidity, double maxHumidity, double meanPressurePerturbHpa, double maxWindMps,
            double meanCloud01, double maxCloud01, double meanColdPoolDepthMeters, double maxColdPoolDepthMeters,
            double meanPblDepthMeters, double minPblDepthMeters, double maxPblDepthMeters, double meanCinJPerKg,
            double maxCinJPerKg, double minInitiationFactor01, double meanInitiationFactor01, double maxFrontogenesis01,
            double maxJetLift01, double maxVerticalMps, int suppressedCellCount, int feedbackStormCount,
            double feedbackMoistureSink, double feedbackCoolingC, double feedbackEvapReturn,
            double feedbackColdPoolAddedMeters, double feedbackWindPeakMps, double minInitiationFactor,
            double pblMinMeters, double pblMaxMeters, double cinScaleJPerKg, double frontogenesisGain,
            double jetLiftGain, double pressureSteering, double stormCoolingCPerSec, double stormDowndraftMps,
            boolean surfaceEnabled, boolean terrainEnabled, int landCellCount, int waterCellCount, int iceCellCount,
            int vegetationCellCount, double meanSlope01, double maxSlope01, double meanSurfaceMoisture01,
            double meanRootZoneMoisture01, double meanSnowDepthMeters, double maxSnowDepthMeters,
            double meanSnowAlbedo01, double meanSurfaceAlbedo01, double meanAbsorbedSolarWm2,
            double meanLongwaveLossWm2, double minNetRadiationWm2, double meanNetRadiationWm2,
            double maxNetRadiationWm2, double meanSensibleHeatFluxWm2, double meanLatentHeatFluxWm2,
            double maxOrographicLift01, double maxRainShadow01, double maxTerrainBlocking01,
            double maxPrecipitationProxy01) {
            this(
                enabled,
                initialized,
                active,
                widthCells,
                heightCells,
                levelCount,
                cellSizeMeters,
                originX,
                originZ,
                timeSeconds,
                updateCount,
                meanTemperatureC,
                minTemperatureC,
                maxTemperatureC,
                meanHumidity,
                minHumidity,
                maxHumidity,
                meanPressurePerturbHpa,
                maxWindMps,
                meanCloud01,
                maxCloud01,
                meanColdPoolDepthMeters,
                maxColdPoolDepthMeters,
                meanPblDepthMeters,
                minPblDepthMeters,
                maxPblDepthMeters,
                meanCinJPerKg,
                maxCinJPerKg,
                minInitiationFactor01,
                meanInitiationFactor01,
                maxFrontogenesis01,
                maxJetLift01,
                maxVerticalMps,
                suppressedCellCount,
                feedbackStormCount,
                feedbackMoistureSink,
                feedbackCoolingC,
                feedbackEvapReturn,
                feedbackColdPoolAddedMeters,
                feedbackWindPeakMps,
                minInitiationFactor,
                pblMinMeters,
                pblMaxMeters,
                cinScaleJPerKg,
                frontogenesisGain,
                jetLiftGain,
                pressureSteering,
                stormCoolingCPerSec,
                stormDowndraftMps,
                surfaceEnabled,
                terrainEnabled,
                landCellCount,
                waterCellCount,
                iceCellCount,
                vegetationCellCount,
                meanSlope01,
                maxSlope01,
                meanSurfaceMoisture01,
                meanRootZoneMoisture01,
                meanSnowDepthMeters,
                maxSnowDepthMeters,
                meanSnowAlbedo01,
                meanSurfaceAlbedo01,
                meanAbsorbedSolarWm2,
                meanLongwaveLossWm2,
                minNetRadiationWm2,
                meanNetRadiationWm2,
                maxNetRadiationWm2,
                meanSensibleHeatFluxWm2,
                meanLatentHeatFluxWm2,
                maxOrographicLift01,
                maxRainShadow01,
                maxTerrainBlocking01,
                maxPrecipitationProxy01,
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
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN);
        }

        public GridSummary(boolean enabled, boolean initialized, boolean active, int widthCells, int heightCells,
            int levelCount, double cellSizeMeters, double originX, double originZ, double timeSeconds, long updateCount,
            double meanTemperatureC, double minTemperatureC, double maxTemperatureC, double meanHumidity,
            double minHumidity, double maxHumidity, double meanPressurePerturbHpa, double maxWindMps,
            double meanCloud01, double maxCloud01, double meanColdPoolDepthMeters, double maxColdPoolDepthMeters,
            double meanPblDepthMeters, double minPblDepthMeters, double maxPblDepthMeters, double meanCinJPerKg,
            double maxCinJPerKg, double minInitiationFactor01, double meanInitiationFactor01, double maxFrontogenesis01,
            double maxJetLift01, double maxVerticalMps, int suppressedCellCount, int feedbackStormCount,
            double feedbackMoistureSink, double feedbackCoolingC, double feedbackEvapReturn,
            double feedbackColdPoolAddedMeters, double feedbackWindPeakMps, double minInitiationFactor,
            double pblMinMeters, double pblMaxMeters, double cinScaleJPerKg, double frontogenesisGain,
            double jetLiftGain, double pressureSteering, double stormCoolingCPerSec, double stormDowndraftMps,
            boolean surfaceEnabled, boolean terrainEnabled, int landCellCount, int waterCellCount, int iceCellCount,
            int vegetationCellCount, double meanSlope01, double maxSlope01, double meanSurfaceMoisture01,
            double meanRootZoneMoisture01, double meanSnowDepthMeters, double maxSnowDepthMeters,
            double meanSnowAlbedo01, double meanSurfaceAlbedo01, double meanAbsorbedSolarWm2,
            double meanLongwaveLossWm2, double minNetRadiationWm2, double meanNetRadiationWm2,
            double maxNetRadiationWm2, double meanSensibleHeatFluxWm2, double meanLatentHeatFluxWm2,
            double maxOrographicLift01, double maxRainShadow01, double maxTerrainBlocking01,
            double maxPrecipitationProxy01, boolean microphysicsEnabled, double meanCloudLiquid01,
            double meanCloudIce01, double maxRain01, double maxSnow01, double maxGraupel01,
            double meanPrecipitationFlux01, double maxPrecipitationFlux01, double maxSurfaceRainRate01,
            double maxSurfaceSnowRate01, double meanReflectivityDbz, double maxReflectivityDbz,
            double meanFreezingLevelMeters, double minFreezingLevelMeters, double maxFreezingLevelMeters,
            double meanSnowLevelMeters, double meanSubCloudEvaporation01, double maxSubCloudEvaporation01,
            double meanPrecipitationEfficiency01, double maxPrecipitationEfficiency01) {
            this.enabled = enabled;
            this.initialized = initialized;
            this.active = active;
            this.widthCells = widthCells;
            this.heightCells = heightCells;
            this.levelCount = levelCount;
            this.cellSizeMeters = cellSizeMeters;
            this.originX = originX;
            this.originZ = originZ;
            this.timeSeconds = timeSeconds;
            this.updateCount = updateCount;
            this.meanTemperatureC = meanTemperatureC;
            this.minTemperatureC = minTemperatureC;
            this.maxTemperatureC = maxTemperatureC;
            this.meanHumidity = meanHumidity;
            this.minHumidity = minHumidity;
            this.maxHumidity = maxHumidity;
            this.meanPressurePerturbHpa = meanPressurePerturbHpa;
            this.maxWindMps = maxWindMps;
            this.meanCloud01 = meanCloud01;
            this.maxCloud01 = maxCloud01;
            this.meanColdPoolDepthMeters = meanColdPoolDepthMeters;
            this.maxColdPoolDepthMeters = maxColdPoolDepthMeters;
            this.meanPblDepthMeters = meanPblDepthMeters;
            this.minPblDepthMeters = minPblDepthMeters;
            this.maxPblDepthMeters = maxPblDepthMeters;
            this.meanCinJPerKg = meanCinJPerKg;
            this.maxCinJPerKg = maxCinJPerKg;
            this.minInitiationFactor01 = minInitiationFactor01;
            this.meanInitiationFactor01 = meanInitiationFactor01;
            this.maxFrontogenesis01 = maxFrontogenesis01;
            this.maxJetLift01 = maxJetLift01;
            this.maxVerticalMps = maxVerticalMps;
            this.suppressedCellCount = suppressedCellCount;
            this.feedbackStormCount = feedbackStormCount;
            this.feedbackMoistureSink = feedbackMoistureSink;
            this.feedbackCoolingC = feedbackCoolingC;
            this.feedbackEvapReturn = feedbackEvapReturn;
            this.feedbackColdPoolAddedMeters = feedbackColdPoolAddedMeters;
            this.feedbackWindPeakMps = feedbackWindPeakMps;
            this.minInitiationFactor = minInitiationFactor;
            this.pblMinMeters = pblMinMeters;
            this.pblMaxMeters = pblMaxMeters;
            this.cinScaleJPerKg = cinScaleJPerKg;
            this.frontogenesisGain = frontogenesisGain;
            this.jetLiftGain = jetLiftGain;
            this.pressureSteering = pressureSteering;
            this.stormCoolingCPerSec = stormCoolingCPerSec;
            this.stormDowndraftMps = stormDowndraftMps;
            this.surfaceEnabled = surfaceEnabled;
            this.terrainEnabled = terrainEnabled;
            this.landCellCount = landCellCount;
            this.waterCellCount = waterCellCount;
            this.iceCellCount = iceCellCount;
            this.vegetationCellCount = vegetationCellCount;
            this.meanSlope01 = meanSlope01;
            this.maxSlope01 = maxSlope01;
            this.meanSurfaceMoisture01 = meanSurfaceMoisture01;
            this.meanRootZoneMoisture01 = meanRootZoneMoisture01;
            this.meanSnowDepthMeters = meanSnowDepthMeters;
            this.maxSnowDepthMeters = maxSnowDepthMeters;
            this.meanSnowAlbedo01 = meanSnowAlbedo01;
            this.meanSurfaceAlbedo01 = meanSurfaceAlbedo01;
            this.meanAbsorbedSolarWm2 = meanAbsorbedSolarWm2;
            this.meanLongwaveLossWm2 = meanLongwaveLossWm2;
            this.minNetRadiationWm2 = minNetRadiationWm2;
            this.meanNetRadiationWm2 = meanNetRadiationWm2;
            this.maxNetRadiationWm2 = maxNetRadiationWm2;
            this.meanSensibleHeatFluxWm2 = meanSensibleHeatFluxWm2;
            this.meanLatentHeatFluxWm2 = meanLatentHeatFluxWm2;
            this.maxOrographicLift01 = maxOrographicLift01;
            this.maxRainShadow01 = maxRainShadow01;
            this.maxTerrainBlocking01 = maxTerrainBlocking01;
            this.maxPrecipitationProxy01 = maxPrecipitationProxy01;
            this.microphysicsEnabled = microphysicsEnabled;
            this.meanCloudLiquid01 = meanCloudLiquid01;
            this.meanCloudIce01 = meanCloudIce01;
            this.maxRain01 = maxRain01;
            this.maxSnow01 = maxSnow01;
            this.maxGraupel01 = maxGraupel01;
            this.meanPrecipitationFlux01 = meanPrecipitationFlux01;
            this.maxPrecipitationFlux01 = maxPrecipitationFlux01;
            this.maxSurfaceRainRate01 = maxSurfaceRainRate01;
            this.maxSurfaceSnowRate01 = maxSurfaceSnowRate01;
            this.meanReflectivityDbz = meanReflectivityDbz;
            this.maxReflectivityDbz = maxReflectivityDbz;
            this.meanFreezingLevelMeters = meanFreezingLevelMeters;
            this.minFreezingLevelMeters = minFreezingLevelMeters;
            this.maxFreezingLevelMeters = maxFreezingLevelMeters;
            this.meanSnowLevelMeters = meanSnowLevelMeters;
            this.meanSubCloudEvaporation01 = meanSubCloudEvaporation01;
            this.maxSubCloudEvaporation01 = maxSubCloudEvaporation01;
            this.meanPrecipitationEfficiency01 = meanPrecipitationEfficiency01;
            this.maxPrecipitationEfficiency01 = maxPrecipitationEfficiency01;
        }

        /** Convenience accessor mirroring the public field. */
        public boolean microphysicsEnabled() {
            return microphysicsEnabled;
        }

        /** Convenience accessor mirroring the public field. */
        public boolean surfaceEnabled() {
            return surfaceEnabled;
        }

        /** Convenience accessor mirroring the public field. */
        public boolean terrainEnabled() {
            return terrainEnabled;
        }

        public static GridSummary disabled(AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig) {
            AtmosphereGridConfig grid = gridConfig == null ? AtmosphereGridConfig.defaults() : gridConfig;
            BoundaryLayerConfig boundary = boundaryConfig == null ? BoundaryLayerConfig.defaults() : boundaryConfig;
            double nan = Double.NaN;
            return new GridSummary(
                false,
                false,
                false,
                grid.widthCells,
                grid.heightCells,
                AtmosphereGridConfig.LEVEL_COUNT,
                grid.cellSizeMeters,
                nan,
                nan,
                nan,
                0L,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                0,
                0,
                nan,
                nan,
                nan,
                nan,
                nan,
                boundary.minInitiationFactor,
                boundary.pblMinMeters,
                boundary.pblMaxMeters,
                boundary.cinScaleJPerKg,
                grid.frontogenesisGain,
                grid.jetLiftGain,
                grid.pressureSteering,
                grid.stormCoolingCPerSec,
                grid.stormDowndraftMps,
                false,
                false,
                0,
                0,
                0,
                0,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                false,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan);
        }
    }

    /** Aggregate boundary-layer, CIN-cap and initiation diagnostics plus effective boundary settings. */
    public static final class BoundarySummary {

        public final double pblMinMeters;
        public final double pblMeanMeters;
        public final double pblMaxMeters;
        public final double meanCinJPerKg;
        public final double maxCinJPerKg;
        public final double minInitiationFactor01;
        public final double meanInitiationFactor01;
        public final int suppressedCellCount;
        public final double boundaryMinInitiationFactor;
        public final double configPblMinMeters;
        public final double configPblMaxMeters;
        public final double cinScaleJPerKg;
        public final double moistureFluxPerHour;
        public final double frictionPerHour;
        public final double heatingCPerHour;
        public final double coolingCPerHour;
        public final double pblSuppressionWeight;

        public BoundarySummary(double pblMinMeters, double pblMeanMeters, double pblMaxMeters, double meanCinJPerKg,
            double maxCinJPerKg, double minInitiationFactor01, double meanInitiationFactor01, int suppressedCellCount,
            double boundaryMinInitiationFactor, double configPblMinMeters, double configPblMaxMeters,
            double cinScaleJPerKg, double moistureFluxPerHour, double frictionPerHour, double heatingCPerHour,
            double coolingCPerHour, double pblSuppressionWeight) {
            this.pblMinMeters = pblMinMeters;
            this.pblMeanMeters = pblMeanMeters;
            this.pblMaxMeters = pblMaxMeters;
            this.meanCinJPerKg = meanCinJPerKg;
            this.maxCinJPerKg = maxCinJPerKg;
            this.minInitiationFactor01 = minInitiationFactor01;
            this.meanInitiationFactor01 = meanInitiationFactor01;
            this.suppressedCellCount = suppressedCellCount;
            this.boundaryMinInitiationFactor = boundaryMinInitiationFactor;
            this.configPblMinMeters = configPblMinMeters;
            this.configPblMaxMeters = configPblMaxMeters;
            this.cinScaleJPerKg = cinScaleJPerKg;
            this.moistureFluxPerHour = moistureFluxPerHour;
            this.frictionPerHour = frictionPerHour;
            this.heatingCPerHour = heatingCPerHour;
            this.coolingCPerHour = coolingCPerHour;
            this.pblSuppressionWeight = pblSuppressionWeight;
        }

        public static BoundarySummary disabled(BoundaryLayerConfig boundaryConfig) {
            BoundaryLayerConfig boundary = boundaryConfig == null ? BoundaryLayerConfig.defaults() : boundaryConfig;
            double nan = Double.NaN;
            return new BoundarySummary(
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                nan,
                0,
                boundary.minInitiationFactor,
                boundary.pblMinMeters,
                boundary.pblMaxMeters,
                boundary.cinScaleJPerKg,
                boundary.moistureFluxPerHour,
                boundary.frictionPerHour,
                boundary.heatingCPerHour,
                boundary.coolingCPerHour,
                boundary.pblSuppressionWeight);
        }
    }

    /** One multi-level grid profile level at the observer column and final time. */
    public static final class GridLevelRow {

        public final int levelIndex;
        public final int index;
        public final double heightMeters;
        public final double temperatureC;
        public final double dewPointC;
        public final double pressureHpa;
        public final double humidity;
        public final double windXMps;
        public final double windZMps;
        public final double cloud01;
        public final double columnFrontogenesis01;
        public final double columnJetLift01;
        public final double columnFrontLift01;
        public final double coldPoolDepthMeters;
        public final double elevationMeters;
        public final String surfaceType;
        public final double slope01;
        public final double vegetation01;
        public final double surfaceMoisture01;
        public final double rootZoneMoisture01;
        public final double snowDepthMeters;
        public final double snowAlbedo01;
        public final double surfaceAlbedo01;
        public final double absorbedSolarWm2;
        public final double longwaveLossWm2;
        public final double netRadiationWm2;
        public final double sensibleHeatFluxWm2;
        public final double latentHeatFluxWm2;
        public final double orographicLift01;
        public final double rainShadow01;
        public final double terrainBlocking01;
        public final double precipitationProxy01;
        public final boolean microphysicsEnabled;
        public final double cloudLiquid01;
        public final double cloudIce01;
        public final double rain01;
        public final double snow01;
        public final double graupel01;
        public final double columnPrecipitationFlux01;
        public final double columnSurfaceRainRate01;
        public final double columnSurfaceSnowRate01;
        public final double columnReflectivityDbz;
        public final double columnFreezingLevelMeters;
        public final double columnSnowLevelMeters;
        public final double columnSubCloudEvaporation01;
        public final double columnPrecipitationEfficiency01;

        public GridLevelRow(int levelIndex, double heightMeters, double temperatureC, double dewPointC,
            double pressureHpa, double humidity, double windXMps, double windZMps, double cloud01,
            double columnFrontogenesis01, double columnJetLift01, double columnFrontLift01,
            double coldPoolDepthMeters) {
            this(
                levelIndex,
                heightMeters,
                temperatureC,
                dewPointC,
                pressureHpa,
                humidity,
                windXMps,
                windZMps,
                cloud01,
                columnFrontogenesis01,
                columnJetLift01,
                columnFrontLift01,
                coldPoolDepthMeters,
                Double.NaN,
                null,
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
                Double.NaN,
                Double.NaN);
        }

        public GridLevelRow(int levelIndex, double heightMeters, double temperatureC, double dewPointC,
            double pressureHpa, double humidity, double windXMps, double windZMps, double cloud01,
            double columnFrontogenesis01, double columnJetLift01, double columnFrontLift01, double coldPoolDepthMeters,
            double elevationMeters, String surfaceType, double slope01, double vegetation01, double surfaceMoisture01,
            double rootZoneMoisture01, double snowDepthMeters, double snowAlbedo01, double surfaceAlbedo01,
            double absorbedSolarWm2, double longwaveLossWm2, double netRadiationWm2, double sensibleHeatFluxWm2,
            double latentHeatFluxWm2, double orographicLift01, double rainShadow01, double terrainBlocking01,
            double precipitationProxy01) {
            this(
                levelIndex,
                heightMeters,
                temperatureC,
                dewPointC,
                pressureHpa,
                humidity,
                windXMps,
                windZMps,
                cloud01,
                columnFrontogenesis01,
                columnJetLift01,
                columnFrontLift01,
                coldPoolDepthMeters,
                elevationMeters,
                surfaceType,
                slope01,
                vegetation01,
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
                Double.NaN);
        }

        public GridLevelRow(int levelIndex, double heightMeters, double temperatureC, double dewPointC,
            double pressureHpa, double humidity, double windXMps, double windZMps, double cloud01,
            double columnFrontogenesis01, double columnJetLift01, double columnFrontLift01, double coldPoolDepthMeters,
            double elevationMeters, String surfaceType, double slope01, double vegetation01, double surfaceMoisture01,
            double rootZoneMoisture01, double snowDepthMeters, double snowAlbedo01, double surfaceAlbedo01,
            double absorbedSolarWm2, double longwaveLossWm2, double netRadiationWm2, double sensibleHeatFluxWm2,
            double latentHeatFluxWm2, double orographicLift01, double rainShadow01, double terrainBlocking01,
            double precipitationProxy01, boolean microphysicsEnabled, double cloudLiquid01, double cloudIce01,
            double rain01, double snow01, double graupel01, double columnPrecipitationFlux01,
            double columnSurfaceRainRate01, double columnSurfaceSnowRate01, double columnReflectivityDbz,
            double columnFreezingLevelMeters, double columnSnowLevelMeters, double columnSubCloudEvaporation01,
            double columnPrecipitationEfficiency01) {
            this.levelIndex = levelIndex;
            this.index = levelIndex;
            this.heightMeters = heightMeters;
            this.temperatureC = temperatureC;
            this.dewPointC = dewPointC;
            this.pressureHpa = pressureHpa;
            this.humidity = humidity;
            this.windXMps = windXMps;
            this.windZMps = windZMps;
            this.cloud01 = cloud01;
            this.columnFrontogenesis01 = columnFrontogenesis01;
            this.columnJetLift01 = columnJetLift01;
            this.columnFrontLift01 = columnFrontLift01;
            this.coldPoolDepthMeters = coldPoolDepthMeters;
            this.elevationMeters = elevationMeters;
            this.surfaceType = surfaceType;
            this.slope01 = slope01;
            this.vegetation01 = vegetation01;
            this.surfaceMoisture01 = surfaceMoisture01;
            this.rootZoneMoisture01 = rootZoneMoisture01;
            this.snowDepthMeters = snowDepthMeters;
            this.snowAlbedo01 = snowAlbedo01;
            this.surfaceAlbedo01 = surfaceAlbedo01;
            this.absorbedSolarWm2 = absorbedSolarWm2;
            this.longwaveLossWm2 = longwaveLossWm2;
            this.netRadiationWm2 = netRadiationWm2;
            this.sensibleHeatFluxWm2 = sensibleHeatFluxWm2;
            this.latentHeatFluxWm2 = latentHeatFluxWm2;
            this.orographicLift01 = orographicLift01;
            this.rainShadow01 = rainShadow01;
            this.terrainBlocking01 = terrainBlocking01;
            this.precipitationProxy01 = precipitationProxy01;
            this.microphysicsEnabled = microphysicsEnabled;
            this.cloudLiquid01 = cloudLiquid01;
            this.cloudIce01 = cloudIce01;
            this.rain01 = rain01;
            this.snow01 = snow01;
            this.graupel01 = graupel01;
            this.columnPrecipitationFlux01 = columnPrecipitationFlux01;
            this.columnSurfaceRainRate01 = columnSurfaceRainRate01;
            this.columnSurfaceSnowRate01 = columnSurfaceSnowRate01;
            this.columnReflectivityDbz = columnReflectivityDbz;
            this.columnFreezingLevelMeters = columnFreezingLevelMeters;
            this.columnSnowLevelMeters = columnSnowLevelMeters;
            this.columnSubCloudEvaporation01 = columnSubCloudEvaporation01;
            this.columnPrecipitationEfficiency01 = columnPrecipitationEfficiency01;
        }
    }

    /** Storm feedback input for one final active storm when the grid is active. */
    public static final class StormFeedbackRow {

        public final long stormId;
        public final double x;
        public final double z;
        public final double radiusMeters;
        public final double precipitation01;
        public final double downdraft01;
        public final double coldPoolStrength01;

        public StormFeedbackRow(long stormId, double x, double z, double radiusMeters, double precipitation01,
            double downdraft01, double coldPoolStrength01) {
            this.stormId = stormId;
            this.x = x;
            this.z = z;
            this.radiusMeters = radiusMeters;
            this.precipitation01 = precipitation01;
            this.downdraft01 = downdraft01;
            this.coldPoolStrength01 = coldPoolStrength01;
        }
    }

    /** Run metadata. */
    public static final class Scenario {

        public final String preset;
        public final long seed;
        public final double x;
        public final double z;
        public final long durationSeconds;
        public final int stepSeconds;
        public final double horizonSeconds;
        public final String timeline;
        public final long slotSeconds;
        public final Long pauseAtSeconds;
        public final Long resumeAtSeconds;

        public Scenario(String preset, long seed, double x, double z, long durationSeconds, int stepSeconds,
            double horizonSeconds, String timeline, long slotSeconds, Long pauseAtSeconds, Long resumeAtSeconds) {
            this.preset = preset;
            this.seed = seed;
            this.x = x;
            this.z = z;
            this.durationSeconds = durationSeconds;
            this.stepSeconds = stepSeconds;
            this.horizonSeconds = horizonSeconds;
            this.timeline = timeline;
            this.slotSeconds = slotSeconds;
            this.pauseAtSeconds = pauseAtSeconds;
            this.resumeAtSeconds = resumeAtSeconds;
        }
    }

    /** Current observer conditions sampled from the runtime at the final time. */
    public static final class CurrentConditions {

        public final double timeSeconds;
        public final double temperatureCelsius;
        public final double temperatureFahrenheit;
        public final double dewPointCelsius;
        public final double relativeHumidity;
        public final double pressureHpa;
        public final double windXMps;
        public final double windZMps;
        public final double windSpeedMps;
        public final double lift01;
        public final double capeJPerKg;
        public final double cinJPerKg;
        public final double bulkShearMps;
        public final double bulkRichardsonNumber;
        public final long dominantStormId;
        public final String dominantStormName;

        public CurrentConditions(double timeSeconds, double temperatureCelsius, double temperatureFahrenheit,
            double dewPointCelsius, double relativeHumidity, double pressureHpa, double windXMps, double windZMps,
            double windSpeedMps, double lift01, double capeJPerKg, double cinJPerKg, double bulkShearMps,
            double bulkRichardsonNumber, long dominantStormId, String dominantStormName) {
            this.timeSeconds = timeSeconds;
            this.temperatureCelsius = temperatureCelsius;
            this.temperatureFahrenheit = temperatureFahrenheit;
            this.dewPointCelsius = dewPointCelsius;
            this.relativeHumidity = relativeHumidity;
            this.pressureHpa = pressureHpa;
            this.windXMps = windXMps;
            this.windZMps = windZMps;
            this.windSpeedMps = windSpeedMps;
            this.lift01 = lift01;
            this.capeJPerKg = capeJPerKg;
            this.cinJPerKg = cinJPerKg;
            this.bulkShearMps = bulkShearMps;
            this.bulkRichardsonNumber = bulkRichardsonNumber;
            this.dominantStormId = dominantStormId;
            this.dominantStormName = dominantStormName == null ? "none" : dominantStormName;
        }
    }

    /** Upper-level jet sample at the observer and final time. */
    public static final class JetSummary {

        public final double directionDegrees;
        public final double horizontalCoordinateMeters;
        public final double crossStreamCoordinateMeters;
        public final double axisCrossStreamMeters;
        public final double meanderOffsetMeters;
        public final double crossStreamOffsetMeters;
        public final double envelope01;
        public final double wavePhaseRadians;
        public final double waveValue;
        public final double waveFactor01;
        public final double lowPressureFactor01;
        public final double seasonalFactor;
        public final double intensityScale;
        public final double effectivePeakSpeedMps;
        public final double streak01;
        public final double windXMps;
        public final double windZMps;
        public final double windSpeedMps;

        public JetSummary(double directionDegrees, double horizontalCoordinateMeters,
            double crossStreamCoordinateMeters, double axisCrossStreamMeters, double meanderOffsetMeters,
            double crossStreamOffsetMeters, double envelope01, double wavePhaseRadians, double waveValue,
            double waveFactor01, double lowPressureFactor01, double seasonalFactor, double intensityScale,
            double effectivePeakSpeedMps, double streak01, double windXMps, double windZMps, double windSpeedMps) {
            this.directionDegrees = directionDegrees;
            this.horizontalCoordinateMeters = horizontalCoordinateMeters;
            this.crossStreamCoordinateMeters = crossStreamCoordinateMeters;
            this.axisCrossStreamMeters = axisCrossStreamMeters;
            this.meanderOffsetMeters = meanderOffsetMeters;
            this.crossStreamOffsetMeters = crossStreamOffsetMeters;
            this.envelope01 = envelope01;
            this.wavePhaseRadians = wavePhaseRadians;
            this.waveValue = waveValue;
            this.waveFactor01 = waveFactor01;
            this.lowPressureFactor01 = lowPressureFactor01;
            this.seasonalFactor = seasonalFactor;
            this.intensityScale = intensityScale;
            this.effectivePeakSpeedMps = effectivePeakSpeedMps;
            this.streak01 = streak01;
            this.windXMps = windXMps;
            this.windZMps = windZMps;
            this.windSpeedMps = windSpeedMps;
        }
    }

    /** One atmospheric sounding level. */
    public static final class WindLevel {

        public final double heightMeters;
        public final double temperatureCelsius;
        public final double dewPointCelsius;
        public final double pressureHpa;
        public final double windXMps;
        public final double windZMps;
        public final double windSpeedMps;

        public WindLevel(double heightMeters, double temperatureCelsius, double dewPointCelsius, double pressureHpa,
            double windXMps, double windZMps) {
            this.heightMeters = heightMeters;
            this.temperatureCelsius = temperatureCelsius;
            this.dewPointCelsius = dewPointCelsius;
            this.pressureHpa = pressureHpa;
            this.windXMps = windXMps;
            this.windZMps = windZMps;
            this.windSpeedMps = magnitude(windXMps, windZMps);
        }

        private static double magnitude(double x, double z) {
            double value = Math.hypot(x, z);
            return Double.isFinite(value) ? value : Double.NaN;
        }
    }

    /** Low-level shear and storm-relative kinematics summary at the observer. */
    public static final class ShearSummary {

        public final boolean available;
        public final double bulkShearMps;
        public final double directionalShearDegrees;
        public final double srhRight0to1;
        public final double srhLeft0to1;
        public final double bunkersRightXMps;
        public final double bunkersRightZMps;
        public final double bunkersLeftXMps;
        public final double bunkersLeftZMps;
        public final String preferredHand;

        public ShearSummary(boolean available, double bulkShearMps, double directionalShearDegrees, double srhRight0to1,
            double srhLeft0to1, double bunkersRightXMps, double bunkersRightZMps, double bunkersLeftXMps,
            double bunkersLeftZMps, String preferredHand) {
            this.available = available;
            this.bulkShearMps = bulkShearMps;
            this.directionalShearDegrees = directionalShearDegrees;
            this.srhRight0to1 = srhRight0to1;
            this.srhLeft0to1 = srhLeft0to1;
            this.bunkersRightXMps = bunkersRightXMps;
            this.bunkersRightZMps = bunkersRightZMps;
            this.bunkersLeftXMps = bunkersLeftXMps;
            this.bunkersLeftZMps = bunkersLeftZMps;
            this.preferredHand = preferredHand;
        }
    }

    public static final class PressureRow {

        public final long id;
        public final String kind;
        public final double x;
        public final double z;
        public final double radiusMeters;
        public final double deltaHpa;

        public PressureRow(long id, String kind, double x, double z, double radiusMeters, double deltaHpa) {
            this.id = id;
            this.kind = kind;
            this.x = x;
            this.z = z;
            this.radiusMeters = radiusMeters;
            this.deltaHpa = deltaHpa;
        }
    }

    public static final class FrontRow {

        public final double x;
        public final double z;
        public final double strength;
        public final String kind;
        public final double liftAtObserver;

        public FrontRow(double x, double z, double strength, String kind, double liftAtObserver) {
            this.x = x;
            this.z = z;
            this.strength = strength;
            this.kind = kind;
            this.liftAtObserver = liftAtObserver;
        }
    }

    public static final class StormRow {

        public final long id;
        public final String mode;
        public final String stage;
        public final double x;
        public final double z;
        public final double velocityMps;
        public final double radiusMeters;
        public final double intensity;
        public final boolean active;
        public final boolean simulated;
        public final String moverHand;
        public final double rotation;
        public final double srh0to1;

        public StormRow(long id, String mode, String stage, double x, double z, double velocityMps, double radiusMeters,
            double intensity, boolean active, boolean simulated, String moverHand, double rotation, double srh0to1) {
            this.id = id;
            this.mode = mode;
            this.stage = stage;
            this.x = x;
            this.z = z;
            this.velocityMps = velocityMps;
            this.radiusMeters = radiusMeters;
            this.intensity = intensity;
            this.active = active;
            this.simulated = simulated;
            this.moverHand = moverHand;
            this.rotation = rotation;
            this.srh0to1 = srh0to1;
        }
    }

    public static final class TornadoRow {

        public final long id;
        public final long parentStormId;
        public final double x;
        public final double z;
        public final String stage;
        public final double strength;
        public final double windMps;
        public final double peakWindMps;
        public final String efProxy;
        public final boolean simulated;
        public final double ageSeconds;

        public TornadoRow(long id, long parentStormId, double x, double z, String stage, double strength,
            double windMps, double peakWindMps, String efProxy, boolean simulated, double ageSeconds) {
            this.id = id;
            this.parentStormId = parentStormId;
            this.x = x;
            this.z = z;
            this.stage = stage;
            this.strength = strength;
            this.windMps = windMps;
            this.peakWindMps = peakWindMps;
            this.efProxy = efProxy;
            this.simulated = simulated;
            this.ageSeconds = ageSeconds;
        }
    }

    public static final class EventRow {

        public final String type;
        public final double timeSeconds;
        public final long stormId;
        public final long otherStormId;
        public final double x;
        public final double z;
        public final String detail;

        public EventRow(String type, double timeSeconds, long stormId, long otherStormId, double x, double z,
            String detail) {
            this.type = type;
            this.timeSeconds = timeSeconds;
            this.stormId = stormId;
            this.otherStormId = otherStormId;
            this.x = x;
            this.z = z;
            this.detail = detail;
        }
    }

    public static final class TimelineSlot {

        public final int slotIndex;
        public final double startSeconds;
        public final double endSeconds;
        public final boolean observerPresent;
        public final int sampleCount;
        public final double minTemperatureCelsius;
        public final double maxTemperatureCelsius;
        public final double maxWindSpeedMps;
        public final double maxJetSpeedMps;
        public final int activeStormCount;
        public final double maxStormIntensity;
        public final List<Long> stormIds;
        public final List<Long> tornadoIds;
        public final double maxFrontogenesis01;
        public final double maxJetLift01;
        public final double minInitiationFactor01;
        public final double maxCinJPerKg;
        public final double maxColdPoolDepthMeters;
        public final double maxCloud01;
        public final boolean gridActive;
        public final double minNetRadiationWm2;
        public final double maxNetRadiationWm2;
        public final double maxSnowDepthMeters;
        public final double maxOrographicLift01;
        public final double maxRainShadow01;
        public final double maxTerrainBlocking01;
        public final double maxPrecipitationProxy01;
        public final double maxRain01;
        public final double maxSnow01;
        public final double maxGraupel01;
        public final double maxReflectivityDbz;
        public final double maxSubCloudEvaporation01;
        public final double meanPrecipitationEfficiency01;
        public final double minFreezingLevelMeters;
        public final double maxFreezingLevelMeters;

        public TimelineSlot(int slotIndex, double startSeconds, double endSeconds, boolean observerPresent,
            int sampleCount, double minTemperatureCelsius, double maxTemperatureCelsius, double maxWindSpeedMps,
            double maxJetSpeedMps, int activeStormCount, double maxStormIntensity, List<Long> stormIds,
            List<Long> tornadoIds) {
            this(
                slotIndex,
                startSeconds,
                endSeconds,
                observerPresent,
                sampleCount,
                minTemperatureCelsius,
                maxTemperatureCelsius,
                maxWindSpeedMps,
                maxJetSpeedMps,
                activeStormCount,
                maxStormIntensity,
                stormIds,
                tornadoIds,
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
                Double.NaN);
        }

        public TimelineSlot(int slotIndex, double startSeconds, double endSeconds, boolean observerPresent,
            int sampleCount, double minTemperatureCelsius, double maxTemperatureCelsius, double maxWindSpeedMps,
            double maxJetSpeedMps, int activeStormCount, double maxStormIntensity, List<Long> stormIds,
            List<Long> tornadoIds, double maxFrontogenesis01, double maxJetLift01, double minInitiationFactor01,
            double maxCinJPerKg, double maxColdPoolDepthMeters, double maxCloud01, boolean gridActive) {
            this(
                slotIndex,
                startSeconds,
                endSeconds,
                observerPresent,
                sampleCount,
                minTemperatureCelsius,
                maxTemperatureCelsius,
                maxWindSpeedMps,
                maxJetSpeedMps,
                activeStormCount,
                maxStormIntensity,
                stormIds,
                tornadoIds,
                maxFrontogenesis01,
                maxJetLift01,
                minInitiationFactor01,
                maxCinJPerKg,
                maxColdPoolDepthMeters,
                maxCloud01,
                gridActive,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN);
        }

        public TimelineSlot(int slotIndex, double startSeconds, double endSeconds, boolean observerPresent,
            int sampleCount, double minTemperatureCelsius, double maxTemperatureCelsius, double maxWindSpeedMps,
            double maxJetSpeedMps, int activeStormCount, double maxStormIntensity, List<Long> stormIds,
            List<Long> tornadoIds, double maxFrontogenesis01, double maxJetLift01, double minInitiationFactor01,
            double maxCinJPerKg, double maxColdPoolDepthMeters, double maxCloud01, boolean gridActive,
            double minNetRadiationWm2, double maxNetRadiationWm2, double maxSnowDepthMeters, double maxOrographicLift01,
            double maxRainShadow01, double maxTerrainBlocking01, double maxPrecipitationProxy01) {
            this(
                slotIndex,
                startSeconds,
                endSeconds,
                observerPresent,
                sampleCount,
                minTemperatureCelsius,
                maxTemperatureCelsius,
                maxWindSpeedMps,
                maxJetSpeedMps,
                activeStormCount,
                maxStormIntensity,
                stormIds,
                tornadoIds,
                maxFrontogenesis01,
                maxJetLift01,
                minInitiationFactor01,
                maxCinJPerKg,
                maxColdPoolDepthMeters,
                maxCloud01,
                gridActive,
                minNetRadiationWm2,
                maxNetRadiationWm2,
                maxSnowDepthMeters,
                maxOrographicLift01,
                maxRainShadow01,
                maxTerrainBlocking01,
                maxPrecipitationProxy01,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN);
        }

        public TimelineSlot(int slotIndex, double startSeconds, double endSeconds, boolean observerPresent,
            int sampleCount, double minTemperatureCelsius, double maxTemperatureCelsius, double maxWindSpeedMps,
            double maxJetSpeedMps, int activeStormCount, double maxStormIntensity, List<Long> stormIds,
            List<Long> tornadoIds, double maxFrontogenesis01, double maxJetLift01, double minInitiationFactor01,
            double maxCinJPerKg, double maxColdPoolDepthMeters, double maxCloud01, boolean gridActive,
            double minNetRadiationWm2, double maxNetRadiationWm2, double maxSnowDepthMeters, double maxOrographicLift01,
            double maxRainShadow01, double maxTerrainBlocking01, double maxPrecipitationProxy01, double maxRain01,
            double maxSnow01, double maxGraupel01, double maxReflectivityDbz, double maxSubCloudEvaporation01,
            double meanPrecipitationEfficiency01, double minFreezingLevelMeters, double maxFreezingLevelMeters) {
            this.slotIndex = slotIndex;
            this.startSeconds = startSeconds;
            this.endSeconds = endSeconds;
            this.observerPresent = observerPresent;
            this.sampleCount = sampleCount;
            this.minTemperatureCelsius = minTemperatureCelsius;
            this.maxTemperatureCelsius = maxTemperatureCelsius;
            this.maxWindSpeedMps = maxWindSpeedMps;
            this.maxJetSpeedMps = maxJetSpeedMps;
            this.activeStormCount = activeStormCount;
            this.maxStormIntensity = maxStormIntensity;
            this.stormIds = stormIds == null ? Collections.<Long>emptyList()
                : Collections.unmodifiableList(new ArrayList<Long>(stormIds));
            this.tornadoIds = tornadoIds == null ? Collections.<Long>emptyList()
                : Collections.unmodifiableList(new ArrayList<Long>(tornadoIds));
            this.maxFrontogenesis01 = maxFrontogenesis01;
            this.maxJetLift01 = maxJetLift01;
            this.minInitiationFactor01 = minInitiationFactor01;
            this.maxCinJPerKg = maxCinJPerKg;
            this.maxColdPoolDepthMeters = maxColdPoolDepthMeters;
            this.maxCloud01 = maxCloud01;
            this.gridActive = gridActive;
            this.minNetRadiationWm2 = minNetRadiationWm2;
            this.maxNetRadiationWm2 = maxNetRadiationWm2;
            this.maxSnowDepthMeters = maxSnowDepthMeters;
            this.maxOrographicLift01 = maxOrographicLift01;
            this.maxRainShadow01 = maxRainShadow01;
            this.maxTerrainBlocking01 = maxTerrainBlocking01;
            this.maxPrecipitationProxy01 = maxPrecipitationProxy01;
            this.maxRain01 = maxRain01;
            this.maxSnow01 = maxSnow01;
            this.maxGraupel01 = maxGraupel01;
            this.maxReflectivityDbz = maxReflectivityDbz;
            this.maxSubCloudEvaporation01 = maxSubCloudEvaporation01;
            this.meanPrecipitationEfficiency01 = meanPrecipitationEfficiency01;
            this.minFreezingLevelMeters = minFreezingLevelMeters;
            this.maxFreezingLevelMeters = maxFreezingLevelMeters;
        }
    }

    public static final class OutlookRow {

        public final long stormId;
        public final String basis;
        public final String hazard;
        public final double bearingDegrees;
        public final double rangeBlocks;
        public final double etaSeconds;
        public final String summary;
        public final boolean simulated;

        public OutlookRow(long stormId, String basis, String hazard, double bearingDegrees, double rangeBlocks,
            double etaSeconds, String summary, boolean simulated) {
            this.stormId = stormId;
            this.basis = basis;
            this.hazard = hazard;
            this.bearingDegrees = bearingDegrees;
            this.rangeBlocks = rangeBlocks;
            this.etaSeconds = etaSeconds;
            this.summary = summary;
            this.simulated = simulated;
        }
    }

    /** Observed/current hazard footprint row; never a forecast. */
    public static final class HazardRow {

        public final long id;
        public final String type;
        public final String severity;
        public final boolean active;
        public final double intensity01;
        public final double centerX;
        public final double centerZ;
        public final double startX;
        public final double startZ;
        public final double endX;
        public final double endZ;
        public final double radiusMeters;
        public final double lengthMeters;
        public final double widthMeters;
        public final double bearingDegrees;
        public final double firstObservedAtSeconds;
        public final double lastObservedAtSeconds;
        public final double expiresAtSeconds;
        public final long sourceStormId;
        public final long sourceTornadoId;

        public HazardRow(long id, String type, String severity, boolean active, double intensity01, double centerX,
            double centerZ, double startX, double startZ, double endX, double endZ, double radiusMeters,
            double lengthMeters, double widthMeters, double bearingDegrees, double firstObservedAtSeconds,
            double lastObservedAtSeconds, double expiresAtSeconds, long sourceStormId, long sourceTornadoId) {
            this.id = id;
            this.type = type;
            this.severity = severity;
            this.active = active;
            this.intensity01 = intensity01;
            this.centerX = centerX;
            this.centerZ = centerZ;
            this.startX = startX;
            this.startZ = startZ;
            this.endX = endX;
            this.endZ = endZ;
            this.radiusMeters = radiusMeters;
            this.lengthMeters = lengthMeters;
            this.widthMeters = widthMeters;
            this.bearingDegrees = bearingDegrees;
            this.firstObservedAtSeconds = firstObservedAtSeconds;
            this.lastObservedAtSeconds = lastObservedAtSeconds;
            this.expiresAtSeconds = expiresAtSeconds;
            this.sourceStormId = sourceStormId;
            this.sourceTornadoId = sourceTornadoId;
        }
    }

    /** Observed-hazard warning/alert lifecycle row with polygon/radius geometry. */
    public static final class WarningRow {

        public final long id;
        public final String type;
        public final String severity;
        public final String state;
        public final boolean active;
        public final double confidence01;
        public final double centerX;
        public final double centerZ;
        public final double radiusMeters;
        public final double issuedAtSeconds;
        public final double updatedAtSeconds;
        public final double expiresAtSeconds;
        public final long sourceHazardId;
        public final long sourceStormId;
        public final long sourceTornadoId;
        public final int transitions;
        public final List<Double> polygonX;
        public final List<Double> polygonZ;
        public final String summary;

        public WarningRow(long id, String type, String severity, String state, boolean active, double confidence01,
            double centerX, double centerZ, double radiusMeters, double issuedAtSeconds, double updatedAtSeconds,
            double expiresAtSeconds, long sourceHazardId, long sourceStormId, long sourceTornadoId, int transitions,
            List<Double> polygonX, List<Double> polygonZ, String summary) {
            this.id = id;
            this.type = type;
            this.severity = severity;
            this.state = state;
            this.active = active;
            this.confidence01 = confidence01;
            this.centerX = centerX;
            this.centerZ = centerZ;
            this.radiusMeters = radiusMeters;
            this.issuedAtSeconds = issuedAtSeconds;
            this.updatedAtSeconds = updatedAtSeconds;
            this.expiresAtSeconds = expiresAtSeconds;
            this.sourceHazardId = sourceHazardId;
            this.sourceStormId = sourceStormId;
            this.sourceTornadoId = sourceTornadoId;
            this.transitions = transitions;
            this.polygonX = polygonX == null ? Collections.<Double>emptyList()
                : Collections.unmodifiableList(new ArrayList<Double>(polygonX));
            this.polygonZ = polygonZ == null ? Collections.<Double>emptyList()
                : Collections.unmodifiableList(new ArrayList<Double>(polygonZ));
            this.summary = summary == null ? "" : summary;
        }
    }

    /** Storm-only forecast uncertainty window row; never predicts tornado genesis/path/EF/ETA. */
    public static final class UncertaintyRow {

        public final long stormId;
        public final String nominalBasis;
        public final String nominalHazard;
        public final boolean simulated;
        public final double minRangeBlocks;
        public final double nominalRangeBlocks;
        public final double maxRangeBlocks;
        public final double minEtaSeconds;
        public final double nominalEtaSeconds;
        public final double maxEtaSeconds;
        public final double minBearingDegrees;
        public final double maxBearingDegrees;
        public final double confidence01;
        public final int memberCount;
        public final boolean hasEtaWindow;
        public final String summary;

        public UncertaintyRow(long stormId, String nominalBasis, String nominalHazard, boolean simulated,
            double minRangeBlocks, double nominalRangeBlocks, double maxRangeBlocks, double minEtaSeconds,
            double nominalEtaSeconds, double maxEtaSeconds, double minBearingDegrees, double maxBearingDegrees,
            double confidence01, int memberCount, boolean hasEtaWindow, String summary) {
            this.stormId = stormId;
            this.nominalBasis = nominalBasis;
            this.nominalHazard = nominalHazard;
            this.simulated = simulated;
            this.minRangeBlocks = minRangeBlocks;
            this.nominalRangeBlocks = nominalRangeBlocks;
            this.maxRangeBlocks = maxRangeBlocks;
            this.minEtaSeconds = minEtaSeconds;
            this.nominalEtaSeconds = nominalEtaSeconds;
            this.maxEtaSeconds = maxEtaSeconds;
            this.minBearingDegrees = minBearingDegrees;
            this.maxBearingDegrees = maxBearingDegrees;
            this.confidence01 = confidence01;
            this.memberCount = memberCount;
            this.hasEtaWindow = hasEtaWindow;
            this.summary = summary == null ? "" : summary;
        }
    }

    /** Final-state storm electrification and IC/CC/CG strike counters for the run. */
    public static final class LightningSummary {

        public final long totalStrikes;
        public final long intraCloudStrikes;
        public final long cloudToCloudStrikes;
        public final long cloudToGroundStrikes;
        public final int electrifiedStorms;
        public final double maxCharge01;
        public final double maxChargeSeparation01;
        public final double maxFlashRatePerSecond;

        public LightningSummary(long totalStrikes, long intraCloudStrikes, long cloudToCloudStrikes,
            long cloudToGroundStrikes, int electrifiedStorms, double maxCharge01, double maxChargeSeparation01,
            double maxFlashRatePerSecond) {
            this.totalStrikes = Math.max(0L, totalStrikes);
            this.intraCloudStrikes = Math.max(0L, intraCloudStrikes);
            this.cloudToCloudStrikes = Math.max(0L, cloudToCloudStrikes);
            this.cloudToGroundStrikes = Math.max(0L, cloudToGroundStrikes);
            this.electrifiedStorms = Math.max(0, electrifiedStorms);
            this.maxCharge01 = finiteOrZero(maxCharge01);
            this.maxChargeSeparation01 = finiteOrZero(maxChargeSeparation01);
            this.maxFlashRatePerSecond = finiteOrZero(maxFlashRatePerSecond);
        }

        public static LightningSummary disabled() {
            return new LightningSummary(0L, 0L, 0L, 0L, 0, 0.0D, 0.0D, 0.0D);
        }

        private static double finiteOrZero(double value) {
            return Double.isFinite(value) ? Math.max(0.0D, value) : 0.0D;
        }
    }

    /** M6.3b coupled baroclinic, conservative-budget and resolved-convection diagnostics. */
    public static final class M63bSummary {

        public final boolean synopticEnabled;
        public final boolean conservationEnabled;
        public final boolean resolvedConvectionEnabled;
        public final int baroclinicWaveCount;
        public final int coupledSystemCount;
        public final int occludedSystemCount;
        public final int dissipatedSystemCount;
        public final double totalAbsolutePressureChangeHpa;
        public final double maxWaveStrength01;
        public final double maxThermalAdvection01;
        public final double maxFrontogenesis01;
        public final double maxThermalWindMps;
        public final double dryAirMass;
        public final double moisture;
        public final double thermalEnergy;
        public final double massClosureError;
        public final double moistureClosureError;
        public final double thermalEnergyClosureError;
        public final double boundaryMassFlux;
        public final double boundaryMoistureFlux;
        public final double boundaryThermalEnergyFlux;
        public final double surfaceMoistureFlux;
        public final double surfaceThermalEnergyFlux;
        public final double microphysicsMoistureSource;
        public final double stormHandoffMoisture;
        public final double synopticExchangeMoisture;
        public final double resolvedConvectionMoisture;
        public final double numericalDissipationMoisture;
        public final int resolvedCandidateCount;
        public final int resolvedTriggerCount;
        public final double resolvedConsumedMoisture;
        public final double resolvedConsumedEnergyC;
        public final double observerCapeJPerKg;
        public final double observerCinJPerKg;
        public final double observerConvergence01;
        public final double observerMoistureFluxConvergence01;
        public final double observerMoisture01;
        public final double observerLift01;
        public final double observerScore01;
        public final boolean observerTriggerable;
        public final List<BaroclinicWaveRow> baroclinicWaves;

        public M63bSummary(boolean synopticEnabled, boolean conservationEnabled, boolean resolvedConvectionEnabled,
            int baroclinicWaveCount, int coupledSystemCount, int occludedSystemCount, int dissipatedSystemCount,
            double totalAbsolutePressureChangeHpa, double maxWaveStrength01, double maxThermalAdvection01,
            double maxFrontogenesis01, double maxThermalWindMps, double dryAirMass, double moisture,
            double thermalEnergy, double massClosureError, double moistureClosureError,
            double thermalEnergyClosureError, double boundaryMassFlux, double boundaryMoistureFlux,
            double boundaryThermalEnergyFlux, double surfaceMoistureFlux, double surfaceThermalEnergyFlux,
            double microphysicsMoistureSource, double stormHandoffMoisture, double synopticExchangeMoisture,
            double resolvedConvectionMoisture, double numericalDissipationMoisture, int resolvedCandidateCount,
            int resolvedTriggerCount, double resolvedConsumedMoisture, double resolvedConsumedEnergyC,
            double observerCapeJPerKg, double observerCinJPerKg, double observerConvergence01,
            double observerMoistureFluxConvergence01, double observerMoisture01, double observerLift01,
            double observerScore01, boolean observerTriggerable, List<BaroclinicWaveRow> baroclinicWaves) {
            this.synopticEnabled = synopticEnabled;
            this.conservationEnabled = conservationEnabled;
            this.resolvedConvectionEnabled = resolvedConvectionEnabled;
            this.baroclinicWaveCount = Math.max(0, baroclinicWaveCount);
            this.coupledSystemCount = Math.max(0, coupledSystemCount);
            this.occludedSystemCount = Math.max(0, occludedSystemCount);
            this.dissipatedSystemCount = Math.max(0, dissipatedSystemCount);
            this.totalAbsolutePressureChangeHpa = finite(totalAbsolutePressureChangeHpa);
            this.maxWaveStrength01 = finite(maxWaveStrength01);
            this.maxThermalAdvection01 = finite(maxThermalAdvection01);
            this.maxFrontogenesis01 = finite(maxFrontogenesis01);
            this.maxThermalWindMps = finite(maxThermalWindMps);
            this.dryAirMass = finite(dryAirMass);
            this.moisture = finite(moisture);
            this.thermalEnergy = finite(thermalEnergy);
            this.massClosureError = finite(massClosureError);
            this.moistureClosureError = finite(moistureClosureError);
            this.thermalEnergyClosureError = finite(thermalEnergyClosureError);
            this.boundaryMassFlux = finite(boundaryMassFlux);
            this.boundaryMoistureFlux = finite(boundaryMoistureFlux);
            this.boundaryThermalEnergyFlux = finite(boundaryThermalEnergyFlux);
            this.surfaceMoistureFlux = finite(surfaceMoistureFlux);
            this.surfaceThermalEnergyFlux = finite(surfaceThermalEnergyFlux);
            this.microphysicsMoistureSource = finite(microphysicsMoistureSource);
            this.stormHandoffMoisture = finite(stormHandoffMoisture);
            this.synopticExchangeMoisture = finite(synopticExchangeMoisture);
            this.resolvedConvectionMoisture = finite(resolvedConvectionMoisture);
            this.numericalDissipationMoisture = finite(numericalDissipationMoisture);
            this.resolvedCandidateCount = Math.max(0, resolvedCandidateCount);
            this.resolvedTriggerCount = Math.max(0, resolvedTriggerCount);
            this.resolvedConsumedMoisture = finite(resolvedConsumedMoisture);
            this.resolvedConsumedEnergyC = finite(resolvedConsumedEnergyC);
            this.observerCapeJPerKg = finite(observerCapeJPerKg);
            this.observerCinJPerKg = finite(observerCinJPerKg);
            this.observerConvergence01 = finite(observerConvergence01);
            this.observerMoistureFluxConvergence01 = finite(observerMoistureFluxConvergence01);
            this.observerMoisture01 = finite(observerMoisture01);
            this.observerLift01 = finite(observerLift01);
            this.observerScore01 = finite(observerScore01);
            this.observerTriggerable = observerTriggerable;
            this.baroclinicWaves = copy(baroclinicWaves, "baroclinicWaves");
        }

        public static M63bSummary disabled() {
            return new M63bSummary(
                false,
                false,
                false,
                0,
                0,
                0,
                0,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0,
                0,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                false,
                Collections.<BaroclinicWaveRow>emptyList());
        }

        private static double finite(double value) {
            return Double.isFinite(value) ? value : 0.0D;
        }
    }

    /** One deterministic baroclinic wave/cyclone row for weather-app diagnostics. */
    public static final class BaroclinicWaveRow {

        public final long pressureSystemId;
        public final String kind;
        public final String stage;
        public final double strength01;
        public final double occlusion01;
        public final double ageSeconds;
        public final double frontStrength01;
        public final double thermalAdvection01;
        public final double frontogenesis01;
        public final double thermalWindMps;
        public final double jetCoupling01;
        public final double baroclinicPotential01;
        public final double pressureTendencyHpaPerSecond;
        public final double lastPressureDeltaHpa;
        public final boolean dissipated;

        public BaroclinicWaveRow(long pressureSystemId, String kind, String stage, double strength01,
            double occlusion01, double ageSeconds, double frontStrength01, double thermalAdvection01,
            double frontogenesis01, double thermalWindMps, double jetCoupling01, double baroclinicPotential01,
            double pressureTendencyHpaPerSecond, double lastPressureDeltaHpa, boolean dissipated) {
            this.pressureSystemId = pressureSystemId;
            this.kind = kind == null ? "" : kind;
            this.stage = stage == null ? "" : stage;
            this.strength01 = strength01;
            this.occlusion01 = occlusion01;
            this.ageSeconds = ageSeconds;
            this.frontStrength01 = frontStrength01;
            this.thermalAdvection01 = thermalAdvection01;
            this.frontogenesis01 = frontogenesis01;
            this.thermalWindMps = thermalWindMps;
            this.jetCoupling01 = jetCoupling01;
            this.baroclinicPotential01 = baroclinicPotential01;
            this.pressureTendencyHpaPerSecond = pressureTendencyHpaPerSecond;
            this.lastPressureDeltaHpa = lastPressureDeltaHpa;
            this.dissipated = dissipated;
        }
    }

    /** M6.3c convection/microphysics fidelity and deterministic storm-climatology diagnostics. */
    public static final class M63cSummary {

        public final boolean fidelityEnabled;
        public final boolean climatologyEnabled;
        public final boolean microphysicsFidelityEnabled;
        public final int lpStormCount;
        public final int hpStormCount;
        public final int classicStormCount;
        public final double meanAnvil01;
        public final double maxAnvil01;
        public final double meanOutflow01;
        public final double maxOutflow01;
        public final double meanPrecipitationEfficiency01;
        public final double meanColdPoolCoupling01;
        public final double maxStormHailSizeMm;
        public final double gridMeanHailMass01;
        public final double gridMaxHailMass01;
        public final double gridMeanHailDiameterMm;
        public final double gridMaxHailDiameterMm;
        public final double gridMeanAnvilIce01;
        public final double gridMaxAnvilIce01;
        public final double gridMeanOutflow01;
        public final double gridMaxOutflow01;
        public final double season01;
        public final double regime01;
        public final double spawnIntervalSeconds;
        public final double intensityMean01;
        public final double hailPropensity01;
        public final double tornadoPropensity01;
        public final double preferredMotionBearingDegrees;
        public final double preferredMotionSpeedMps;
        public final long longRunSpawnCount;
        public final long longRunTornadoCount;
        public final double longRunMeanIntensity;
        public final double longRunMeanHail;
        public final double longRunTrackDistanceMeters;
        public final long singleCellSpawns;
        public final long multicellSpawns;
        public final long squallSpawns;
        public final long bowSpawns;
        public final long mcsSpawns;
        public final long supercellSpawns;
        public final long lpSubtypeSpawns;
        public final long classicSubtypeSpawns;
        public final long hpSubtypeSpawns;
        public final int maxTornadoCycleIndex;
        public final int activeTornadoCount;

        public M63cSummary(boolean fidelityEnabled, boolean climatologyEnabled, boolean microphysicsFidelityEnabled,
            int lpStormCount, int hpStormCount, int classicStormCount, double meanAnvil01, double maxAnvil01,
            double meanOutflow01, double maxOutflow01, double meanPrecipitationEfficiency01,
            double meanColdPoolCoupling01, double maxStormHailSizeMm, double gridMeanHailMass01,
            double gridMaxHailMass01, double gridMeanHailDiameterMm, double gridMaxHailDiameterMm,
            double gridMeanAnvilIce01, double gridMaxAnvilIce01, double gridMeanOutflow01, double gridMaxOutflow01,
            double season01, double regime01, double spawnIntervalSeconds, double intensityMean01,
            double hailPropensity01, double tornadoPropensity01, double preferredMotionBearingDegrees,
            double preferredMotionSpeedMps, long longRunSpawnCount, long longRunTornadoCount,
            double longRunMeanIntensity, double longRunMeanHail, double longRunTrackDistanceMeters,
            long singleCellSpawns, long multicellSpawns, long squallSpawns, long bowSpawns, long mcsSpawns,
            long supercellSpawns, long lpSubtypeSpawns, long classicSubtypeSpawns, long hpSubtypeSpawns,
            int maxTornadoCycleIndex, int activeTornadoCount) {
            this.fidelityEnabled = fidelityEnabled;
            this.climatologyEnabled = climatologyEnabled;
            this.microphysicsFidelityEnabled = microphysicsFidelityEnabled;
            this.lpStormCount = lpStormCount;
            this.hpStormCount = hpStormCount;
            this.classicStormCount = classicStormCount;
            this.meanAnvil01 = meanAnvil01;
            this.maxAnvil01 = maxAnvil01;
            this.meanOutflow01 = meanOutflow01;
            this.maxOutflow01 = maxOutflow01;
            this.meanPrecipitationEfficiency01 = meanPrecipitationEfficiency01;
            this.meanColdPoolCoupling01 = meanColdPoolCoupling01;
            this.maxStormHailSizeMm = maxStormHailSizeMm;
            this.gridMeanHailMass01 = gridMeanHailMass01;
            this.gridMaxHailMass01 = gridMaxHailMass01;
            this.gridMeanHailDiameterMm = gridMeanHailDiameterMm;
            this.gridMaxHailDiameterMm = gridMaxHailDiameterMm;
            this.gridMeanAnvilIce01 = gridMeanAnvilIce01;
            this.gridMaxAnvilIce01 = gridMaxAnvilIce01;
            this.gridMeanOutflow01 = gridMeanOutflow01;
            this.gridMaxOutflow01 = gridMaxOutflow01;
            this.season01 = season01;
            this.regime01 = regime01;
            this.spawnIntervalSeconds = spawnIntervalSeconds;
            this.intensityMean01 = intensityMean01;
            this.hailPropensity01 = hailPropensity01;
            this.tornadoPropensity01 = tornadoPropensity01;
            this.preferredMotionBearingDegrees = preferredMotionBearingDegrees;
            this.preferredMotionSpeedMps = preferredMotionSpeedMps;
            this.longRunSpawnCount = longRunSpawnCount;
            this.longRunTornadoCount = longRunTornadoCount;
            this.longRunMeanIntensity = longRunMeanIntensity;
            this.longRunMeanHail = longRunMeanHail;
            this.longRunTrackDistanceMeters = longRunTrackDistanceMeters;
            this.singleCellSpawns = singleCellSpawns;
            this.multicellSpawns = multicellSpawns;
            this.squallSpawns = squallSpawns;
            this.bowSpawns = bowSpawns;
            this.mcsSpawns = mcsSpawns;
            this.supercellSpawns = supercellSpawns;
            this.lpSubtypeSpawns = lpSubtypeSpawns;
            this.classicSubtypeSpawns = classicSubtypeSpawns;
            this.hpSubtypeSpawns = hpSubtypeSpawns;
            this.maxTornadoCycleIndex = maxTornadoCycleIndex;
            this.activeTornadoCount = activeTornadoCount;
        }

        public static M63cSummary disabled() {
            return new M63cSummary(
                false,
                false,
                false,
                0,
                0,
                0,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0L,
                0L,
                0.0D,
                0.0D,
                0.0D,
                0L,
                0L,
                0L,
                0L,
                0L,
                0L,
                0L,
                0L,
                0L,
                0,
                0);
        }
    }

    /** M6.3d backend season, multi-day climate-regime, ocean-memory and land-hydrology diagnostics. */
    public static final class M63dSummary {

        public final String seasonName;
        public final int seasonIndex;
        public final double seasonProgress01;
        public final double seasonalPhase01;
        public final long yearIndex;
        public final String hemisphere;
        public final boolean regimesEnabled;
        public final double ensoIndex;
        public final double naoIndex;
        public final double monsoonIndex;
        public final double blocking01;
        public final double jetRegimeIndex;
        public final double jetSpeedFactor;
        public final double stormTrackShiftX;
        public final double stormTrackShiftZ;
        public final double stormFrequencyMultiplier;
        public final double wetDryIndex;
        public final double temperatureAnomalyC;
        public final double moistureAnomaly01;
        public final double wetSpellSeconds;
        public final double drySpellSeconds;
        public final boolean oceanEnabled;
        public final double meanSstAnomalyC;
        public final double maxAbsSstAnomalyC;
        public final double meanOceanHeatTransport01;
        public final double maxOceanCurrentMps;
        public final double meanLandOceanRecycling01;
        public final double maxLandOceanRecycling01;
        public final double oceanRecycledMoistureTotal01;
        public final boolean hydrologyEnabled;
        public final double meanRunoff01;
        public final double maxRunoff01;
        public final double meanRiverFlow01;
        public final double maxRiverFlow01;
        public final double meanFloodStorage01;
        public final double maxFloodStorage01;
        public final double maxWetSpellSeconds;
        public final double maxDrySpellSeconds;
        public final double meanWetDryMemory01;
        public final double hydrologyRoutedTotal01;
        public final double hydrologyLateralTotal01;
        public final double hydrologyFloodSpillTotal01;

        public M63dSummary(String seasonName, int seasonIndex, double seasonProgress01, double seasonalPhase01,
            long yearIndex, String hemisphere, boolean regimesEnabled, double ensoIndex, double naoIndex,
            double monsoonIndex, double blocking01, double jetRegimeIndex, double jetSpeedFactor,
            double stormTrackShiftX, double stormTrackShiftZ, double stormFrequencyMultiplier, double wetDryIndex,
            double temperatureAnomalyC, double moistureAnomaly01, double wetSpellSeconds, double drySpellSeconds,
            boolean oceanEnabled, double meanSstAnomalyC, double maxAbsSstAnomalyC, double meanOceanHeatTransport01,
            double maxOceanCurrentMps, double meanLandOceanRecycling01, double maxLandOceanRecycling01,
            double oceanRecycledMoistureTotal01, boolean hydrologyEnabled, double meanRunoff01, double maxRunoff01,
            double meanRiverFlow01, double maxRiverFlow01, double meanFloodStorage01, double maxFloodStorage01,
            double maxWetSpellSeconds, double maxDrySpellSeconds, double meanWetDryMemory01,
            double hydrologyRoutedTotal01, double hydrologyLateralTotal01, double hydrologyFloodSpillTotal01) {
            this.seasonName = seasonName == null ? "Fall" : seasonName;
            this.seasonIndex = seasonIndex;
            this.seasonProgress01 = seasonProgress01;
            this.seasonalPhase01 = seasonalPhase01;
            this.yearIndex = yearIndex;
            this.hemisphere = hemisphere == null ? "NORTHERN" : hemisphere;
            this.regimesEnabled = regimesEnabled;
            this.ensoIndex = ensoIndex;
            this.naoIndex = naoIndex;
            this.monsoonIndex = monsoonIndex;
            this.blocking01 = blocking01;
            this.jetRegimeIndex = jetRegimeIndex;
            this.jetSpeedFactor = jetSpeedFactor;
            this.stormTrackShiftX = stormTrackShiftX;
            this.stormTrackShiftZ = stormTrackShiftZ;
            this.stormFrequencyMultiplier = stormFrequencyMultiplier;
            this.wetDryIndex = wetDryIndex;
            this.temperatureAnomalyC = temperatureAnomalyC;
            this.moistureAnomaly01 = moistureAnomaly01;
            this.wetSpellSeconds = wetSpellSeconds;
            this.drySpellSeconds = drySpellSeconds;
            this.oceanEnabled = oceanEnabled;
            this.meanSstAnomalyC = meanSstAnomalyC;
            this.maxAbsSstAnomalyC = maxAbsSstAnomalyC;
            this.meanOceanHeatTransport01 = meanOceanHeatTransport01;
            this.maxOceanCurrentMps = maxOceanCurrentMps;
            this.meanLandOceanRecycling01 = meanLandOceanRecycling01;
            this.maxLandOceanRecycling01 = maxLandOceanRecycling01;
            this.oceanRecycledMoistureTotal01 = oceanRecycledMoistureTotal01;
            this.hydrologyEnabled = hydrologyEnabled;
            this.meanRunoff01 = meanRunoff01;
            this.maxRunoff01 = maxRunoff01;
            this.meanRiverFlow01 = meanRiverFlow01;
            this.maxRiverFlow01 = maxRiverFlow01;
            this.meanFloodStorage01 = meanFloodStorage01;
            this.maxFloodStorage01 = maxFloodStorage01;
            this.maxWetSpellSeconds = maxWetSpellSeconds;
            this.maxDrySpellSeconds = maxDrySpellSeconds;
            this.meanWetDryMemory01 = meanWetDryMemory01;
            this.hydrologyRoutedTotal01 = hydrologyRoutedTotal01;
            this.hydrologyLateralTotal01 = hydrologyLateralTotal01;
            this.hydrologyFloodSpillTotal01 = hydrologyFloodSpillTotal01;
        }

        public static M63dSummary disabled() {
            return new M63dSummary(
                "Fall",
                2,
                0.0D,
                0.0D,
                0L,
                "NORTHERN",
                false,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                1.0D,
                0.0D,
                0.0D,
                1.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                false,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                false,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D);
        }
    }

    /** M6.3e bounded ensemble/assimilation/self-calibration/predictive warning diagnostics. */
    public static final class M63eSummary {

        public final boolean ensembleEnabled;
        public final int memberCount;
        public final int forecastCount;
        public final double positionSpreadMeters;
        public final double spread01;
        public final double covarianceXXMeters2;
        public final double covarianceXZMeters2;
        public final double covarianceZZMeters2;
        public final double arrivalProbability01;
        public final double hazardProbability01;
        public final double impactProbability01;
        public final double severeProbability01;
        public final double meanSeverity01;
        public final boolean assimilationEnabled;
        public final long assimilationUpdates;
        public final long assimilationAccepted;
        public final long assimilationRejected;
        public final double assimilationCovariance01;
        public final double assimilationSpread01;
        public final double assimilationGain01;
        public final double assimilationInnovationMeters;
        public final double assimilationInnovationMps;
        public final double environmentInnovation;
        public final double analyzedTemperatureAnomalyC;
        public final double analyzedMoistureAnomaly01;
        public final double analyzedPressureAnomalyHpa;
        public final boolean calibrationEnabled;
        public final int climatologySampleCount;
        public final long climatologyTotalSamples;
        public final double climatologyMean01;
        public final double climatologyStd01;
        public final double returnLevel2y01;
        public final double returnLevel10y01;
        public final double returnLevel100y01;
        public final int verificationRecordCount;
        public final int verificationResolvedCount;
        public final double brierScore;
        public final double crpsScore;
        public final double calibrationError;
        public final double probabilisticHitRate;
        public final double probabilisticFalseAlarmRate;
        public final boolean predictiveWarningsEnabled;
        public final int predictiveIssueCount;
        public final int predictiveUpdateCount;
        public final int predictiveExpireCount;
        public final int predictiveActiveCount;
        public final double predictiveMinProbability01;
        public final double predictiveMinConfidence01;
        public final String observationSource;
        public final boolean observationSynthetic;

        public M63eSummary(boolean ensembleEnabled, int memberCount, int forecastCount, double positionSpreadMeters,
            double spread01, double covarianceXXMeters2, double covarianceXZMeters2, double covarianceZZMeters2,
            double arrivalProbability01, double hazardProbability01, double impactProbability01,
            double severeProbability01, double meanSeverity01, boolean assimilationEnabled, long assimilationUpdates,
            long assimilationAccepted, long assimilationRejected, double assimilationCovariance01,
            double assimilationSpread01, double assimilationGain01, double assimilationInnovationMeters,
            double assimilationInnovationMps, double environmentInnovation, double analyzedTemperatureAnomalyC,
            double analyzedMoistureAnomaly01, double analyzedPressureAnomalyHpa, boolean calibrationEnabled,
            int climatologySampleCount, long climatologyTotalSamples, double climatologyMean01, double climatologyStd01,
            double returnLevel2y01, double returnLevel10y01, double returnLevel100y01, int verificationRecordCount,
            int verificationResolvedCount, double brierScore, double crpsScore, double calibrationError,
            double probabilisticHitRate, double probabilisticFalseAlarmRate, boolean predictiveWarningsEnabled,
            int predictiveIssueCount, int predictiveUpdateCount, int predictiveExpireCount, int predictiveActiveCount,
            double predictiveMinProbability01, double predictiveMinConfidence01, String observationSource,
            boolean observationSynthetic) {
            this.ensembleEnabled = ensembleEnabled;
            this.memberCount = memberCount;
            this.forecastCount = forecastCount;
            this.positionSpreadMeters = positionSpreadMeters;
            this.spread01 = spread01;
            this.covarianceXXMeters2 = covarianceXXMeters2;
            this.covarianceXZMeters2 = covarianceXZMeters2;
            this.covarianceZZMeters2 = covarianceZZMeters2;
            this.arrivalProbability01 = arrivalProbability01;
            this.hazardProbability01 = hazardProbability01;
            this.impactProbability01 = impactProbability01;
            this.severeProbability01 = severeProbability01;
            this.meanSeverity01 = meanSeverity01;
            this.assimilationEnabled = assimilationEnabled;
            this.assimilationUpdates = assimilationUpdates;
            this.assimilationAccepted = assimilationAccepted;
            this.assimilationRejected = assimilationRejected;
            this.assimilationCovariance01 = assimilationCovariance01;
            this.assimilationSpread01 = assimilationSpread01;
            this.assimilationGain01 = assimilationGain01;
            this.assimilationInnovationMeters = assimilationInnovationMeters;
            this.assimilationInnovationMps = assimilationInnovationMps;
            this.environmentInnovation = environmentInnovation;
            this.analyzedTemperatureAnomalyC = analyzedTemperatureAnomalyC;
            this.analyzedMoistureAnomaly01 = analyzedMoistureAnomaly01;
            this.analyzedPressureAnomalyHpa = analyzedPressureAnomalyHpa;
            this.calibrationEnabled = calibrationEnabled;
            this.climatologySampleCount = climatologySampleCount;
            this.climatologyTotalSamples = climatologyTotalSamples;
            this.climatologyMean01 = climatologyMean01;
            this.climatologyStd01 = climatologyStd01;
            this.returnLevel2y01 = returnLevel2y01;
            this.returnLevel10y01 = returnLevel10y01;
            this.returnLevel100y01 = returnLevel100y01;
            this.verificationRecordCount = verificationRecordCount;
            this.verificationResolvedCount = verificationResolvedCount;
            this.brierScore = brierScore;
            this.crpsScore = crpsScore;
            this.calibrationError = calibrationError;
            this.probabilisticHitRate = probabilisticHitRate;
            this.probabilisticFalseAlarmRate = probabilisticFalseAlarmRate;
            this.predictiveWarningsEnabled = predictiveWarningsEnabled;
            this.predictiveIssueCount = predictiveIssueCount;
            this.predictiveUpdateCount = predictiveUpdateCount;
            this.predictiveExpireCount = predictiveExpireCount;
            this.predictiveActiveCount = predictiveActiveCount;
            this.predictiveMinProbability01 = predictiveMinProbability01;
            this.predictiveMinConfidence01 = predictiveMinConfidence01;
            this.observationSource = observationSource == null ? "none" : observationSource;
            this.observationSynthetic = observationSynthetic;
        }

        public static M63eSummary disabled() {
            return new M63eSummary(
                false,
                0,
                0,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                false,
                0L,
                0L,
                0L,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                false,
                0,
                0L,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0,
                0,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                false,
                0,
                0,
                0,
                0,
                0.0D,
                0.0D,
                "none",
                false);
        }
    }

    /** M6.3f bounded grid-cell sync, climate-domain and grid-persistence scale diagnostics. */
    public static final class M63fSummary {

        public final boolean gridSyncEnabled;
        public final int gridSyncIntervalTicks;
        public final double gridSyncRangeBlocks;
        public final int gridSyncMaxColumns;
        public final int gridSyncMaxPayloadBytes;
        public final boolean gridSyncSparseEnabled;
        public final boolean gridSyncDeltaEnabled;
        public final boolean domainsEnabled;
        public final int domainMaxDomains;
        public final int domainMaxActiveRegions;
        public final double domainBlendDistanceMeters;
        public final int domainMaxChunkSamplesPerStep;
        public final long gridPersistLastWriteNanos;
        public final long gridPersistLastReadNanos;
        public final long gridPersistLastEncodedBytes;
        public final long gridPersistMaxEncodedBytes;
        public final int gridPersistLastArrays;
        public final int gridPersistLastSparseArrays;
        public final int gridPersistColumns;
        public final int gridPersistPoints;
        public final long gridPersistWrites;
        public final long gridPersistReads;

        public M63fSummary(boolean gridSyncEnabled, int gridSyncIntervalTicks, double gridSyncRangeBlocks,
            int gridSyncMaxColumns, int gridSyncMaxPayloadBytes, boolean gridSyncSparseEnabled,
            boolean gridSyncDeltaEnabled, boolean domainsEnabled, int domainMaxDomains, int domainMaxActiveRegions,
            double domainBlendDistanceMeters, int domainMaxChunkSamplesPerStep, long gridPersistLastWriteNanos,
            long gridPersistLastReadNanos, long gridPersistLastEncodedBytes, long gridPersistMaxEncodedBytes,
            int gridPersistLastArrays, int gridPersistLastSparseArrays, int gridPersistColumns, int gridPersistPoints,
            long gridPersistWrites, long gridPersistReads) {
            this.gridSyncEnabled = gridSyncEnabled;
            this.gridSyncIntervalTicks = gridSyncIntervalTicks;
            this.gridSyncRangeBlocks = gridSyncRangeBlocks;
            this.gridSyncMaxColumns = gridSyncMaxColumns;
            this.gridSyncMaxPayloadBytes = gridSyncMaxPayloadBytes;
            this.gridSyncSparseEnabled = gridSyncSparseEnabled;
            this.gridSyncDeltaEnabled = gridSyncDeltaEnabled;
            this.domainsEnabled = domainsEnabled;
            this.domainMaxDomains = domainMaxDomains;
            this.domainMaxActiveRegions = domainMaxActiveRegions;
            this.domainBlendDistanceMeters = domainBlendDistanceMeters;
            this.domainMaxChunkSamplesPerStep = domainMaxChunkSamplesPerStep;
            this.gridPersistLastWriteNanos = gridPersistLastWriteNanos;
            this.gridPersistLastReadNanos = gridPersistLastReadNanos;
            this.gridPersistLastEncodedBytes = gridPersistLastEncodedBytes;
            this.gridPersistMaxEncodedBytes = gridPersistMaxEncodedBytes;
            this.gridPersistLastArrays = gridPersistLastArrays;
            this.gridPersistLastSparseArrays = gridPersistLastSparseArrays;
            this.gridPersistColumns = gridPersistColumns;
            this.gridPersistPoints = gridPersistPoints;
            this.gridPersistWrites = gridPersistWrites;
            this.gridPersistReads = gridPersistReads;
        }

        public static M63fSummary disabled() {
            return new M63fSummary(
                false,
                20,
                512.0D,
                256,
                32768,
                true,
                true,
                false,
                8,
                16,
                256.0D,
                64,
                0L,
                0L,
                0L,
                0L,
                0,
                0,
                0,
                0,
                0L,
                0L);
        }
    }

    /** One sampled spatial cell at the end of a timeline slot (opt-in observability output). */
    public static final class SpatialTimelineRow {

        public final int slotIndex;
        public final double startSeconds;
        public final double endSeconds;
        public final int sampleX;
        public final int sampleZ;
        public final double x;
        public final double z;
        public final double temperatureC;
        public final double pressureHpa;
        public final double humidity;
        public final double cloud01;
        public final double windXMps;
        public final double windZMps;
        public final double capeJPerKg;
        public final double surfaceMoisture01;
        public final double rootZoneMoisture01;
        public final double snowDepthMeters;
        public final double surfaceRainRate01;
        public final double reflectivityDbz;
        public final boolean surfaceEnabled;
        public final boolean terrainEnabled;
        public final boolean microphysicsEnabled;

        public SpatialTimelineRow(int slotIndex, double startSeconds, double endSeconds, int sampleX, int sampleZ,
            double x, double z, double temperatureC, double pressureHpa, double humidity, double cloud01,
            double windXMps, double windZMps, double capeJPerKg, double surfaceMoisture01, double rootZoneMoisture01,
            double snowDepthMeters, double surfaceRainRate01, double reflectivityDbz, boolean surfaceEnabled,
            boolean terrainEnabled, boolean microphysicsEnabled) {
            this.slotIndex = slotIndex;
            this.startSeconds = startSeconds;
            this.endSeconds = endSeconds;
            this.sampleX = sampleX;
            this.sampleZ = sampleZ;
            this.x = x;
            this.z = z;
            this.temperatureC = temperatureC;
            this.pressureHpa = pressureHpa;
            this.humidity = humidity;
            this.cloud01 = cloud01;
            this.windXMps = windXMps;
            this.windZMps = windZMps;
            this.capeJPerKg = capeJPerKg;
            this.surfaceMoisture01 = surfaceMoisture01;
            this.rootZoneMoisture01 = rootZoneMoisture01;
            this.snowDepthMeters = snowDepthMeters;
            this.surfaceRainRate01 = surfaceRainRate01;
            this.reflectivityDbz = reflectivityDbz;
            this.surfaceEnabled = surfaceEnabled;
            this.terrainEnabled = terrainEnabled;
            this.microphysicsEnabled = microphysicsEnabled;
        }
    }
}
