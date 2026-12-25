package com.mrfuzzihead.fuzziweatherplus.weather.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReport;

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
            null);
    }

    /** Full constructor carrying the shared {@link WeatherReport} view built from the same final state. */
    public WeatherAppReport(Scenario scenario, List<WeatherAppEffectiveConfig.Row> effectiveConfig,
        CurrentConditions current, JetSummary jet, List<WindLevel> windProfile, ShearSummary shear,
        List<PressureRow> pressureSystems, List<FrontRow> fronts, List<StormRow> storms, List<TornadoRow> tornadoes,
        List<EventRow> events, List<TimelineSlot> timeline, List<OutlookRow> outlook, List<String> notes,
        WeatherReport weatherReport) {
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

        public TimelineSlot(int slotIndex, double startSeconds, double endSeconds, boolean observerPresent,
            int sampleCount, double minTemperatureCelsius, double maxTemperatureCelsius, double maxWindSpeedMps,
            double maxJetSpeedMps, int activeStormCount, double maxStormIntensity, List<Long> stormIds,
            List<Long> tornadoIds) {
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
}
