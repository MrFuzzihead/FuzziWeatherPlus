package com.mrfuzzihead.fuzziweatherplus.weather.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic rendering for {@link WeatherAppReport}.
 *
 * <p>
 * Text, JSON and CSV output use fixed section and column order, {@code \n} line endings and {@link Locale#ROOT}
 * number formatting. Non-finite numbers render as {@code n/a} in text/CSV and {@code null} in JSON; unavailable
 * strings render as {@code n/a} or {@code null}. JSON is hand-rolled with no external dependency.
 * </p>
 */
public final class WeatherAppFormatter {

    public static final String SCHEMA_VERSION = "m6.2b-weather-app-1";

    private static final String NA = "n/a";

    public static final String EFFECTIVE_CONFIG_HEADER = "key,effective_value,default_value,preset_value,source,unit,range,description";
    public static final String TIMELINE_HEADER = "slot_index,start_seconds,end_seconds,observer_present,sample_count,min_temperature_c,max_temperature_c,"
        + "max_wind_speed_mps,max_jet_speed_mps,active_storm_count,max_storm_intensity,storm_ids,tornado_ids";
    public static final String WIND_PROFILE_HEADER = "height_m,temperature_c,dew_point_c,pressure_hpa,wind_x_mps,wind_z_mps,wind_speed_mps";
    public static final String TRACKS_HEADER = "record_type,id,parent_storm_id,mode,stage,x,z,velocity,radius,intensity,active,simulated,mover_hand,"
        + "rotation,srh_0to1,wind,peak_wind,ef_proxy,age_seconds";

    /** Renders a human-readable dashboard report. */
    public String toText(WeatherAppReport report) {
        require(report);
        WeatherAppReport.Scenario s = report.scenario();
        StringBuilder out = new StringBuilder(4096);
        out.append("FUZZIWEATHERPLUS WEATHER APP REPORT\n");
        out.append("schemaVersion: ")
            .append(SCHEMA_VERSION)
            .append('\n');
        out.append("scenario:\n");
        out.append("  preset=")
            .append(s.preset)
            .append(" seed=")
            .append(s.seed)
            .append(" x=")
            .append(number(s.x))
            .append(" z=")
            .append(number(s.z))
            .append('\n');
        out.append("  duration=")
            .append(s.durationSeconds)
            .append("s step=")
            .append(s.stepSeconds)
            .append("s horizon=")
            .append(number(s.horizonSeconds))
            .append("s\n");
        out.append("  timeline=")
            .append(s.timeline)
            .append(" slot=")
            .append(s.slotSeconds)
            .append("s pauseAt=")
            .append(s.pauseAtSeconds == null ? NA : s.pauseAtSeconds.toString())
            .append(" resumeAt=")
            .append(s.resumeAtSeconds == null ? NA : s.resumeAtSeconds.toString())
            .append('\n');

        out.append("effectiveConfig (")
            .append(
                report.effectiveConfig()
                    .size())
            .append("):\n");
        for (WeatherAppEffectiveConfig.Row row : report.effectiveConfig()) {
            out.append("  ")
                .append(row.key())
                .append('=')
                .append(row.effectiveValue())
                .append(" source=")
                .append(row.source())
                .append(" default=")
                .append(row.defaultValue())
                .append(" preset=")
                .append(row.presetValue())
                .append(" unit=")
                .append(oneLine(row.unit()))
                .append(" range=")
                .append(oneLine(row.range()))
                .append(" desc=")
                .append(oneLine(row.description()))
                .append('\n');
        }

        WeatherAppReport.CurrentConditions c = report.current();
        out.append("current:\n");
        out.append("  time=")
            .append(number(c.timeSeconds))
            .append("s temperature=")
            .append(number(c.temperatureCelsius))
            .append("C (")
            .append(number(c.temperatureFahrenheit))
            .append("F) dewPoint=")
            .append(number(c.dewPointCelsius))
            .append("C humidity=")
            .append(number(c.relativeHumidity))
            .append(" pressure=")
            .append(number(c.pressureHpa))
            .append("hPa\n");
        out.append("  wind=(")
            .append(number(c.windXMps))
            .append(", ")
            .append(number(c.windZMps))
            .append(")m/s speed=")
            .append(number(c.windSpeedMps))
            .append("m/s lift=")
            .append(number(c.lift01))
            .append(" CAPE=")
            .append(number(c.capeJPerKg))
            .append("J/kg CIN=")
            .append(number(c.cinJPerKg))
            .append("J/kg bulkShear=")
            .append(number(c.bulkShearMps))
            .append("m/s BRN=")
            .append(number(c.bulkRichardsonNumber))
            .append(" dominantStorm=")
            .append(oneLine(c.dominantStormName));
        if (c.dominantStormId >= 0L) out.append(" (id=")
            .append(c.dominantStormId)
            .append(')');
        out.append('\n');

        WeatherAppReport.JetSummary j = report.jet();
        out.append("jet:\n");
        out.append("  direction=")
            .append(number(j.directionDegrees))
            .append("deg axis=")
            .append(number(j.axisCrossStreamMeters))
            .append("m meander=")
            .append(number(j.meanderOffsetMeters))
            .append("m envelope=")
            .append(number(j.envelope01))
            .append(" wave=")
            .append(number(j.waveValue))
            .append(" waveFactor=")
            .append(number(j.waveFactor01))
            .append(" effectivePeak=")
            .append(number(j.effectivePeakSpeedMps))
            .append("m/s lowPressureFactor=")
            .append(number(j.lowPressureFactor01))
            .append(" seasonalFactor=")
            .append(number(j.seasonalFactor))
            .append(" streak=")
            .append(number(j.streak01))
            .append(" wind=(")
            .append(number(j.windXMps))
            .append(", ")
            .append(number(j.windZMps))
            .append(")m/s speed=")
            .append(number(j.windSpeedMps))
            .append("m/s\n");

        WeatherAppReport.ShearSummary sh = report.shear();
        out.append("shear:\n");
        out.append("  available=")
            .append(sh.available)
            .append(" bulkShear=")
            .append(number(sh.bulkShearMps))
            .append("m/s directionalShear=")
            .append(number(sh.directionalShearDegrees))
            .append("deg srhRight0to1=")
            .append(number(sh.srhRight0to1))
            .append(" srhLeft0to1=")
            .append(number(sh.srhLeft0to1))
            .append(" bunkersRight=(")
            .append(number(sh.bunkersRightXMps))
            .append(", ")
            .append(number(sh.bunkersRightZMps))
            .append(") bunkersLeft=(")
            .append(number(sh.bunkersLeftXMps))
            .append(", ")
            .append(number(sh.bunkersLeftZMps))
            .append(") preferredHand=")
            .append(sh.available && sh.preferredHand != null ? sh.preferredHand : NA)
            .append('\n');

        out.append("windProfile (")
            .append(
                report.windProfile()
                    .size())
            .append("):\n");
        for (WeatherAppReport.WindLevel level : report.windProfile()) {
            out.append("  height=")
                .append(number(level.heightMeters))
                .append("m temp=")
                .append(number(level.temperatureCelsius))
                .append("C dew=")
                .append(number(level.dewPointCelsius))
                .append("C pressure=")
                .append(number(level.pressureHpa))
                .append("hPa wind=(")
                .append(number(level.windXMps))
                .append(", ")
                .append(number(level.windZMps))
                .append(")m/s speed=")
                .append(number(level.windSpeedMps))
                .append("m/s\n");
        }

        out.append("pressureSystems (")
            .append(
                report.pressureSystems()
                    .size())
            .append("):\n");
        for (WeatherAppReport.PressureRow row : report.pressureSystems()) {
            out.append("  id=")
                .append(row.id)
                .append(" kind=")
                .append(oneLine(row.kind))
                .append(" x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" radius=")
                .append(number(row.radiusMeters))
                .append("m delta=")
                .append(number(row.deltaHpa))
                .append("hPa\n");
        }

        out.append("fronts (")
            .append(
                report.fronts()
                    .size())
            .append("):\n");
        for (WeatherAppReport.FrontRow row : report.fronts()) {
            out.append("  x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" strength=")
                .append(number(row.strength))
                .append(" kind=")
                .append(oneLine(row.kind))
                .append(" liftAtObserver=")
                .append(number(row.liftAtObserver))
                .append('\n');
        }

        out.append("storms (")
            .append(
                report.storms()
                    .size())
            .append("):\n");
        for (WeatherAppReport.StormRow row : report.storms()) {
            out.append("  id=")
                .append(row.id)
                .append(" mode=")
                .append(oneLine(row.mode))
                .append(" stage=")
                .append(oneLine(row.stage))
                .append(" x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" velocity=")
                .append(number(row.velocityMps))
                .append(" radius=")
                .append(number(row.radiusMeters))
                .append(" intensity=")
                .append(number(row.intensity))
                .append(" active=")
                .append(row.active)
                .append(" simulated=")
                .append(row.simulated)
                .append(" moverHand=")
                .append(oneLine(row.moverHand))
                .append(" rotation=")
                .append(number(row.rotation))
                .append(" srh0to1=")
                .append(number(row.srh0to1))
                .append('\n');
        }

        out.append("tornadoes (")
            .append(
                report.tornadoes()
                    .size())
            .append("):\n");
        for (WeatherAppReport.TornadoRow row : report.tornadoes()) {
            out.append("  id=")
                .append(row.id)
                .append(" parent=")
                .append(row.parentStormId)
                .append(" x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" stage=")
                .append(oneLine(row.stage))
                .append(" strength=")
                .append(number(row.strength))
                .append(" wind=")
                .append(number(row.windMps))
                .append("m/s peakWind=")
                .append(number(row.peakWindMps))
                .append("m/s efProxy=")
                .append(oneLine(row.efProxy))
                .append(" simulated=")
                .append(row.simulated)
                .append(" age=")
                .append(number(row.ageSeconds))
                .append("s\n");
        }

        out.append("timeline (")
            .append(
                report.timeline()
                    .size())
            .append("):\n");
        for (WeatherAppReport.TimelineSlot slot : report.timeline()) {
            out.append("  slot=")
                .append(slot.slotIndex)
                .append(" start=")
                .append(number(slot.startSeconds))
                .append(" end=")
                .append(number(slot.endSeconds))
                .append(" observerPresent=")
                .append(slot.observerPresent)
                .append(" samples=")
                .append(slot.sampleCount)
                .append(" minTemp=")
                .append(number(slot.minTemperatureCelsius))
                .append(" maxTemp=")
                .append(number(slot.maxTemperatureCelsius))
                .append(" maxWind=")
                .append(number(slot.maxWindSpeedMps))
                .append(" maxJet=")
                .append(number(slot.maxJetSpeedMps))
                .append(" activeStorms=")
                .append(slot.activeStormCount < 0 ? NA : Integer.toString(slot.activeStormCount))
                .append(" maxIntensity=")
                .append(number(slot.maxStormIntensity))
                .append(" stormIds=")
                .append(idsText(slot.stormIds, slot.sampleCount))
                .append(" tornadoIds=")
                .append(idsText(slot.tornadoIds, slot.sampleCount))
                .append('\n');
        }

        out.append("outlook (")
            .append(
                report.outlook()
                    .size())
            .append("):\n");
        for (WeatherAppReport.OutlookRow row : report.outlook()) {
            out.append("  stormId=")
                .append(row.stormId)
                .append(" basis=")
                .append(oneLine(row.basis))
                .append(" hazard=")
                .append(oneLine(row.hazard))
                .append(" bearing=")
                .append(number(row.bearingDegrees))
                .append("deg range=")
                .append(number(row.rangeBlocks))
                .append(" eta=")
                .append(etaText(row.etaSeconds))
                .append(" simulated=")
                .append(row.simulated)
                .append(" summary=")
                .append(oneLine(row.summary))
                .append('\n');
        }

        out.append("events (")
            .append(
                report.events()
                    .size())
            .append("):\n");
        for (WeatherAppReport.EventRow row : report.events()) {
            out.append("  time=")
                .append(number(row.timeSeconds))
                .append("s type=")
                .append(oneLine(row.type))
                .append(" storm=")
                .append(row.stormId)
                .append(" other=")
                .append(row.otherStormId)
                .append(" x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" detail=")
                .append(oneLine(row.detail))
                .append('\n');
        }

        out.append("notes (")
            .append(
                report.notes()
                    .size())
            .append("):\n");
        for (String note : report.notes()) {
            out.append("  - ")
                .append(oneLine(note))
                .append('\n');
        }
        return out.toString();
    }

    /** Renders a stable, pretty-printed JSON document. */
    public String toJson(WeatherAppReport report) {
        require(report);
        Json json = new Json();
        json.beginObject();
        json.name("schemaVersion")
            .value(SCHEMA_VERSION);

        WeatherAppReport.Scenario s = report.scenario();
        json.name("scenario")
            .beginObject();
        json.name("preset")
            .value(s.preset);
        json.name("seed")
            .value(s.seed);
        json.name("x")
            .value(s.x);
        json.name("z")
            .value(s.z);
        json.name("durationSeconds")
            .value(s.durationSeconds);
        json.name("stepSeconds")
            .value(s.stepSeconds);
        json.name("horizonSeconds")
            .value(s.horizonSeconds);
        json.name("timeline")
            .value(s.timeline);
        json.name("slotSeconds")
            .value(s.slotSeconds);
        if (s.pauseAtSeconds == null) json.name("pauseAtSeconds")
            .nullValue();
        else json.name("pauseAtSeconds")
            .value(s.pauseAtSeconds.longValue());
        if (s.resumeAtSeconds == null) json.name("resumeAtSeconds")
            .nullValue();
        else json.name("resumeAtSeconds")
            .value(s.resumeAtSeconds.longValue());
        json.endObject();

        json.name("effectiveConfig")
            .beginArray();
        for (WeatherAppEffectiveConfig.Row row : report.effectiveConfig()) {
            json.beginObject();
            json.name("key")
                .value(row.key());
            json.name("effectiveValue")
                .value(row.effectiveValue());
            json.name("defaultValue")
                .value(row.defaultValue());
            json.name("presetValue")
                .value(row.presetValue());
            json.name("source")
                .value(row.source());
            json.name("unit")
                .value(row.unit());
            json.name("range")
                .value(row.range());
            json.name("description")
                .value(row.description());
            json.endObject();
        }
        json.endArray();

        WeatherAppReport.CurrentConditions c = report.current();
        json.name("current")
            .beginObject();
        json.name("timeSeconds")
            .value(c.timeSeconds);
        json.name("temperatureCelsius")
            .value(c.temperatureCelsius);
        json.name("temperatureFahrenheit")
            .value(c.temperatureFahrenheit);
        json.name("dewPointCelsius")
            .value(c.dewPointCelsius);
        json.name("relativeHumidity")
            .value(c.relativeHumidity);
        json.name("pressureHpa")
            .value(c.pressureHpa);
        json.name("windXMps")
            .value(c.windXMps);
        json.name("windZMps")
            .value(c.windZMps);
        json.name("windSpeedMps")
            .value(c.windSpeedMps);
        json.name("lift01")
            .value(c.lift01);
        json.name("capeJPerKg")
            .value(c.capeJPerKg);
        json.name("cinJPerKg")
            .value(c.cinJPerKg);
        json.name("bulkShearMps")
            .value(c.bulkShearMps);
        json.name("bulkRichardsonNumber")
            .value(c.bulkRichardsonNumber);
        if (c.dominantStormId >= 0L) json.name("dominantStormId")
            .value(c.dominantStormId);
        else json.name("dominantStormId")
            .nullValue();
        json.name("dominantStormName")
            .value(c.dominantStormName);
        json.endObject();

        WeatherAppReport.JetSummary j = report.jet();
        json.name("jet")
            .beginObject();
        json.name("directionDegrees")
            .value(j.directionDegrees);
        json.name("horizontalCoordinateMeters")
            .value(j.horizontalCoordinateMeters);
        json.name("crossStreamCoordinateMeters")
            .value(j.crossStreamCoordinateMeters);
        json.name("axisCrossStreamMeters")
            .value(j.axisCrossStreamMeters);
        json.name("meanderOffsetMeters")
            .value(j.meanderOffsetMeters);
        json.name("crossStreamOffsetMeters")
            .value(j.crossStreamOffsetMeters);
        json.name("envelope01")
            .value(j.envelope01);
        json.name("wavePhaseRadians")
            .value(j.wavePhaseRadians);
        json.name("waveValue")
            .value(j.waveValue);
        json.name("waveFactor01")
            .value(j.waveFactor01);
        json.name("lowPressureFactor01")
            .value(j.lowPressureFactor01);
        json.name("seasonalFactor")
            .value(j.seasonalFactor);
        json.name("intensityScale")
            .value(j.intensityScale);
        json.name("effectivePeakSpeedMps")
            .value(j.effectivePeakSpeedMps);
        json.name("streak01")
            .value(j.streak01);
        json.name("windXMps")
            .value(j.windXMps);
        json.name("windZMps")
            .value(j.windZMps);
        json.name("windSpeedMps")
            .value(j.windSpeedMps);
        json.endObject();

        json.name("windProfile")
            .beginArray();
        for (WeatherAppReport.WindLevel level : report.windProfile()) {
            json.beginObject();
            json.name("heightMeters")
                .value(level.heightMeters);
            json.name("temperatureCelsius")
                .value(level.temperatureCelsius);
            json.name("dewPointCelsius")
                .value(level.dewPointCelsius);
            json.name("pressureHpa")
                .value(level.pressureHpa);
            json.name("windXMps")
                .value(level.windXMps);
            json.name("windZMps")
                .value(level.windZMps);
            json.name("windSpeedMps")
                .value(level.windSpeedMps);
            json.endObject();
        }
        json.endArray();

        WeatherAppReport.ShearSummary sh = report.shear();
        json.name("shear")
            .beginObject();
        json.name("available")
            .value(sh.available);
        json.name("bulkShearMps")
            .value(sh.bulkShearMps);
        json.name("directionalShearDegrees")
            .value(sh.directionalShearDegrees);
        json.name("srhRight0to1")
            .value(sh.srhRight0to1);
        json.name("srhLeft0to1")
            .value(sh.srhLeft0to1);
        json.name("bunkersRightXMps")
            .value(sh.bunkersRightXMps);
        json.name("bunkersRightZMps")
            .value(sh.bunkersRightZMps);
        json.name("bunkersLeftXMps")
            .value(sh.bunkersLeftXMps);
        json.name("bunkersLeftZMps")
            .value(sh.bunkersLeftZMps);
        if (sh.available && sh.preferredHand != null) json.name("preferredHand")
            .value(sh.preferredHand);
        else json.name("preferredHand")
            .nullValue();
        json.endObject();

        json.name("pressureSystems")
            .beginArray();
        for (WeatherAppReport.PressureRow row : report.pressureSystems()) {
            json.beginObject();
            json.name("id")
                .value(row.id);
            json.name("kind")
                .value(row.kind);
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("radiusMeters")
                .value(row.radiusMeters);
            json.name("deltaHpa")
                .value(row.deltaHpa);
            json.endObject();
        }
        json.endArray();

        json.name("fronts")
            .beginArray();
        for (WeatherAppReport.FrontRow row : report.fronts()) {
            json.beginObject();
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("strength")
                .value(row.strength);
            json.name("kind")
                .value(row.kind);
            json.name("liftAtObserver")
                .value(row.liftAtObserver);
            json.endObject();
        }
        json.endArray();

        json.name("storms")
            .beginArray();
        for (WeatherAppReport.StormRow row : report.storms()) {
            json.beginObject();
            json.name("id")
                .value(row.id);
            json.name("mode")
                .value(row.mode);
            json.name("stage")
                .value(row.stage);
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("velocityMps")
                .value(row.velocityMps);
            json.name("radiusMeters")
                .value(row.radiusMeters);
            json.name("intensity")
                .value(row.intensity);
            json.name("active")
                .value(row.active);
            json.name("simulated")
                .value(row.simulated);
            json.name("moverHand")
                .value(row.moverHand);
            json.name("rotation")
                .value(row.rotation);
            json.name("srh0to1")
                .value(row.srh0to1);
            json.endObject();
        }
        json.endArray();

        json.name("tornadoes")
            .beginArray();
        for (WeatherAppReport.TornadoRow row : report.tornadoes()) {
            json.beginObject();
            json.name("id")
                .value(row.id);
            json.name("parentStormId")
                .value(row.parentStormId);
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("stage")
                .value(row.stage);
            json.name("strength")
                .value(row.strength);
            json.name("windMps")
                .value(row.windMps);
            json.name("peakWindMps")
                .value(row.peakWindMps);
            json.name("efProxy")
                .value(row.efProxy);
            json.name("simulated")
                .value(row.simulated);
            json.name("ageSeconds")
                .value(row.ageSeconds);
            json.endObject();
        }
        json.endArray();

        json.name("events")
            .beginArray();
        for (WeatherAppReport.EventRow row : report.events()) {
            json.beginObject();
            json.name("type")
                .value(row.type);
            json.name("timeSeconds")
                .value(row.timeSeconds);
            json.name("stormId")
                .value(row.stormId);
            json.name("otherStormId")
                .value(row.otherStormId);
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("detail")
                .value(row.detail);
            json.endObject();
        }
        json.endArray();

        json.name("timeline")
            .beginArray();
        for (WeatherAppReport.TimelineSlot slot : report.timeline()) {
            json.beginObject();
            json.name("slotIndex")
                .value(slot.slotIndex);
            json.name("startSeconds")
                .value(slot.startSeconds);
            json.name("endSeconds")
                .value(slot.endSeconds);
            json.name("observerPresent")
                .value(slot.observerPresent);
            json.name("sampleCount")
                .value(slot.sampleCount);
            json.name("minTemperatureCelsius")
                .value(slot.minTemperatureCelsius);
            json.name("maxTemperatureCelsius")
                .value(slot.maxTemperatureCelsius);
            json.name("maxWindSpeedMps")
                .value(slot.maxWindSpeedMps);
            json.name("maxJetSpeedMps")
                .value(slot.maxJetSpeedMps);
            if (slot.activeStormCount < 0) json.name("activeStormCount")
                .nullValue();
            else json.name("activeStormCount")
                .value(slot.activeStormCount);
            json.name("maxStormIntensity")
                .value(slot.maxStormIntensity);
            json.name("stormIds")
                .beginArray();
            for (Long id : slot.stormIds) json.value(id.longValue());
            json.endArray();
            json.name("tornadoIds")
                .beginArray();
            for (Long id : slot.tornadoIds) json.value(id.longValue());
            json.endArray();
            json.endObject();
        }
        json.endArray();

        json.name("outlook")
            .beginArray();
        for (WeatherAppReport.OutlookRow row : report.outlook()) {
            json.beginObject();
            json.name("stormId")
                .value(row.stormId);
            json.name("basis")
                .value(row.basis);
            json.name("hazard")
                .value(row.hazard);
            json.name("bearingDegrees")
                .value(row.bearingDegrees);
            json.name("rangeBlocks")
                .value(row.rangeBlocks);
            json.name("etaSeconds")
                .value(row.etaSeconds);
            json.name("summary")
                .value(row.summary);
            json.name("simulated")
                .value(row.simulated);
            json.endObject();
        }
        json.endArray();

        json.name("notes")
            .beginArray();
        for (String note : report.notes()) json.value(note);
        json.endArray();

        json.endObject();
        return json.finish();
    }

    public String toEffectiveConfigCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(EFFECTIVE_CONFIG_HEADER)
            .append('\n');
        for (WeatherAppEffectiveConfig.Row row : report.effectiveConfig()) {
            out.append(csv(row.key()))
                .append(',')
                .append(csv(row.effectiveValue()))
                .append(',')
                .append(csv(row.defaultValue()))
                .append(',')
                .append(csv(row.presetValue()))
                .append(',')
                .append(csv(row.source()))
                .append(',')
                .append(csv(row.unit()))
                .append(',')
                .append(csv(row.range()))
                .append(',')
                .append(csv(row.description()))
                .append('\n');
        }
        return out.toString();
    }

    public String toTimelineCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(TIMELINE_HEADER)
            .append('\n');
        for (WeatherAppReport.TimelineSlot slot : report.timeline()) {
            boolean unavailable = slot.sampleCount <= 0;
            out.append(slot.slotIndex)
                .append(',')
                .append(number(slot.startSeconds))
                .append(',')
                .append(number(slot.endSeconds))
                .append(',')
                .append(slot.observerPresent)
                .append(',')
                .append(slot.sampleCount)
                .append(',')
                .append(number(slot.minTemperatureCelsius))
                .append(',')
                .append(number(slot.maxTemperatureCelsius))
                .append(',')
                .append(number(slot.maxWindSpeedMps))
                .append(',')
                .append(number(slot.maxJetSpeedMps))
                .append(',')
                .append(slot.activeStormCount < 0 ? NA : Integer.toString(slot.activeStormCount))
                .append(',')
                .append(number(slot.maxStormIntensity))
                .append(',')
                .append(csv(unavailable ? NA : joinIds(slot.stormIds)))
                .append(',')
                .append(csv(unavailable ? NA : joinIds(slot.tornadoIds)))
                .append('\n');
        }
        return out.toString();
    }

    public String toWindProfileCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(WIND_PROFILE_HEADER)
            .append('\n');
        for (WeatherAppReport.WindLevel level : report.windProfile()) {
            out.append(number(level.heightMeters))
                .append(',')
                .append(number(level.temperatureCelsius))
                .append(',')
                .append(number(level.dewPointCelsius))
                .append(',')
                .append(number(level.pressureHpa))
                .append(',')
                .append(number(level.windXMps))
                .append(',')
                .append(number(level.windZMps))
                .append(',')
                .append(number(level.windSpeedMps))
                .append('\n');
        }
        return out.toString();
    }

    public String toTracksCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(TRACKS_HEADER)
            .append('\n');
        for (WeatherAppReport.StormRow row : report.storms()) {
            out.append("storm,")
                .append(row.id)
                .append(',')
                .append(NA)
                .append(',')
                .append(csvOrNa(row.mode))
                .append(',')
                .append(csvOrNa(row.stage))
                .append(',')
                .append(number(row.x))
                .append(',')
                .append(number(row.z))
                .append(',')
                .append(number(row.velocityMps))
                .append(',')
                .append(number(row.radiusMeters))
                .append(',')
                .append(number(row.intensity))
                .append(',')
                .append(row.active)
                .append(',')
                .append(row.simulated)
                .append(',')
                .append(csvOrNa(row.moverHand))
                .append(',')
                .append(number(row.rotation))
                .append(',')
                .append(number(row.srh0to1))
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append('\n');
        }
        for (WeatherAppReport.TornadoRow row : report.tornadoes()) {
            out.append("tornado,")
                .append(row.id)
                .append(',')
                .append(row.parentStormId)
                .append(',')
                .append(NA)
                .append(',')
                .append(csvOrNa(row.stage))
                .append(',')
                .append(number(row.x))
                .append(',')
                .append(number(row.z))
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(number(row.strength))
                .append(',')
                .append(NA)
                .append(',')
                .append(row.simulated)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(number(row.windMps))
                .append(',')
                .append(number(row.peakWindMps))
                .append(',')
                .append(csvOrNa(row.efProxy))
                .append(',')
                .append(number(row.ageSeconds))
                .append('\n');
        }
        return out.toString();
    }

    /**
     * Renders the shared M4/M6 deterministic weather-report text from the app's final runtime state.
     */
    public String toSharedWeatherReportText(WeatherAppReport report) {
        require(report);
        if (report.weatherReport() == null) {
            throw new IllegalArgumentException("report does not carry a shared WeatherReport view");
        }
        return new com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReportFormatter()
            .toText(report.weatherReport());
    }

    /**
     * Writes the selected output files into {@code outputDir}, creating directories as needed. File order is fixed:
     * report.txt, weather-report.txt (shared WeatherReport text), report.json, effective-config.csv, timeline.csv,
     * wind-profile.csv, tracks.csv.
     */
    public List<Path> writeFiles(WeatherAppReport report, WeatherAppOptions.OutputFormat format, String outputDir)
        throws IOException {
        require(report);
        if (format == null) throw new IllegalArgumentException("format must not be null");
        if (outputDir == null) throw new IllegalArgumentException("output directory must not be null");
        Path directory = Paths.get(outputDir);
        Files.createDirectories(directory);
        List<Path> written = new ArrayList<Path>();
        if (format.includesText()) {
            Path path = directory.resolve("report.txt");
            writeUtf8(path, toText(report));
            written.add(path);
            if (report.weatherReport() != null) {
                path = directory.resolve("weather-report.txt");
                writeUtf8(path, toSharedWeatherReportText(report));
                written.add(path);
            }
        }
        if (format.includesJson()) {
            Path path = directory.resolve("report.json");
            writeUtf8(path, toJson(report));
            written.add(path);
        }
        if (format.includesCsv()) {
            Path path = directory.resolve("effective-config.csv");
            writeUtf8(path, toEffectiveConfigCsv(report));
            written.add(path);
            path = directory.resolve("timeline.csv");
            writeUtf8(path, toTimelineCsv(report));
            written.add(path);
            path = directory.resolve("wind-profile.csv");
            writeUtf8(path, toWindProfileCsv(report));
            written.add(path);
            path = directory.resolve("tracks.csv");
            writeUtf8(path, toTracksCsv(report));
            written.add(path);
        }
        return written;
    }

    private static void writeUtf8(Path path, String content) throws IOException {
        Files.write(path, content.getBytes(StandardCharsets.UTF_8));
    }

    private static String number(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return NA;
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String jsonNumber(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return "null";
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String etaText(double etaSeconds) {
        if (Double.isNaN(etaSeconds) || Double.isInfinite(etaSeconds) || etaSeconds < 0.0D) return NA;
        return number(etaSeconds);
    }

    private static String idsText(List<Long> ids, int sampleCount) {
        if (sampleCount <= 0) return NA;
        return joinIds(ids);
    }

    private static String joinIds(List<Long> ids) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) out.append(';');
            out.append(
                ids.get(i)
                    .longValue());
        }
        return out.toString();
    }

    private static String oneLine(String value) {
        if (value == null) return NA;
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\n') out.append("\\n");
            else if (c == '\r') out.append("\\r");
            else if (c == '\t') out.append("\\t");
            else out.append(c);
        }
        return out.toString();
    }

    private static String csvOrNa(String value) {
        return value == null ? NA : csv(value);
    }

    private static String csv(String value) {
        if (value == null) return NA;
        boolean quote = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == ',' || c == '"' || c == '\n' || c == '\r') {
                quote = true;
                break;
            }
        }
        if (!quote) return value;
        StringBuilder out = new StringBuilder(value.length() + 8);
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"') out.append("\"\"");
            else out.append(c);
        }
        out.append('"');
        return out.toString();
    }

    private static String jsonString(String value) {
        if (value == null) return "null";
        StringBuilder out = new StringBuilder(value.length() + 8);
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':
                    out.append("\\\"");
                    break;
                case '\\':
                    out.append("\\\\");
                    break;
                case '\b':
                    out.append("\\b");
                    break;
                case '\f':
                    out.append("\\f");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    out.append("\\r");
                    break;
                case '\t':
                    out.append("\\t");
                    break;
                default:
                    if (c < 0x20 || c > 0x7E) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                    break;
            }
        }
        out.append('"');
        return out.toString();
    }

    private static void require(WeatherAppReport report) {
        if (report == null) throw new IllegalArgumentException("report must not be null");
    }

    private static final class Json {

        private final StringBuilder out = new StringBuilder(4096);
        private final List<Container> stack = new ArrayList<Container>();
        private int depth;
        private boolean afterName;

        private static final class Container {

            final boolean array;
            boolean first = true;

            Container(boolean array) {
                this.array = array;
            }
        }

        void beginObject() {
            beforeValue();
            out.append('{');
            stack.add(new Container(false));
            depth++;
        }

        void endObject() {
            Container container = pop();
            if (!container.array) {
                // expected
            }
            depth--;
            if (!container.first) indent();
            out.append('}');
        }

        void beginArray() {
            beforeValue();
            out.append('[');
            stack.add(new Container(true));
            depth++;
        }

        void endArray() {
            Container container = pop();
            depth--;
            if (!container.first) indent();
            out.append(']');
        }

        Json name(String name) {
            if (stack.isEmpty()) throw new IllegalStateException("no object context");
            Container container = stack.get(stack.size() - 1);
            if (container.array) throw new IllegalStateException("name inside array");
            if (!container.first) out.append(',');
            container.first = false;
            indent();
            out.append(jsonString(name))
                .append(": ");
            afterName = true;
            return this;
        }

        Json value(String value) {
            beforeValue();
            out.append(jsonString(value));
            return this;
        }

        Json value(long value) {
            beforeValue();
            out.append(value);
            return this;
        }

        Json value(double value) {
            beforeValue();
            out.append(jsonNumber(value));
            return this;
        }

        Json value(boolean value) {
            beforeValue();
            out.append(value ? "true" : "false");
            return this;
        }

        Json nullValue() {
            beforeValue();
            out.append("null");
            return this;
        }

        String finish() {
            if (!stack.isEmpty()) throw new IllegalStateException("unclosed json container");
            out.append('\n');
            return out.toString();
        }

        private void beforeValue() {
            if (afterName) {
                afterName = false;
                return;
            }
            if (stack.isEmpty()) return;
            Container container = stack.get(stack.size() - 1);
            if (!container.first) out.append(',');
            container.first = false;
            if (container.array) indent();
        }

        private Container pop() {
            if (stack.isEmpty()) throw new IllegalStateException("unbalanced json container");
            return stack.remove(stack.size() - 1);
        }

        private void indent() {
            out.append('\n');
            for (int i = 0; i < depth; i++) out.append("  ");
        }
    }
}
