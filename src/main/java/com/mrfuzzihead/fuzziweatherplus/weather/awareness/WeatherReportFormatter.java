package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic text, CSV and JSON rendering for {@link WeatherReport}.
 *
 * <p>
 * Output is byte-stable for a fixed report: numbers use {@link Locale#ROOT} and a fixed three-decimal form, line
 * endings are always {@code \n}, section and column order are fixed, and JSON is hand-rolled with no Gson or other
 * dependency. Non-finite numbers never reach the output; text and CSV print {@code n/a} and JSON prints
 * {@code null}.
 * </p>
 *
 * <p>
 * The CSV is one table with a fixed union schema so downstream tools can parse storms, events and environment
 * checkpoints without a mode switch. Unused cells are empty.
 * </p>
 */
public final class WeatherReportFormatter {

    /** Fixed CSV column order. Do not reorder without bumping the format version. */
    public static final List<String> CSV_COLUMNS = Collections.unmodifiableList(
        Arrays.asList(
            "seed",
            "simulated_seconds",
            "record_type",
            "label",
            "event_type",
            "time_seconds",
            "storm_id",
            "other_storm_id",
            "mode",
            "stage",
            "x",
            "z",
            "velocity",
            "radius",
            "intensity",
            "remaining_seconds",
            "precipitation_type",
            "hail",
            "active",
            "storm_count",
            "active_storm_count",
            "max_intensity",
            "lightning_count",
            "event_count",
            "detail"));

    private static final String NOT_AVAILABLE = "n/a";

    /** Renders a human-readable block for command output. */
    public String toText(WeatherReport report) {
        require(report);
        StringBuilder out = new StringBuilder(512);
        out.append("weather-report\n");
        out.append("seed=")
            .append(report.seed())
            .append('\n');
        out.append("simulatedSeconds=")
            .append(number(report.simulatedSeconds()))
            .append('\n');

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

        out.append("storms (")
            .append(
                report.storms()
                    .size())
            .append("):\n");
        for (WeatherReport.StormRow row : report.storms()) {
            out.append("  id=")
                .append(row.id())
                .append(" mode=")
                .append(row.mode())
                .append(" stage=")
                .append(row.stage())
                .append(" x=")
                .append(number(row.x()))
                .append(" z=")
                .append(number(row.z()))
                .append(" velocity=")
                .append(number(row.velocity()))
                .append(" radius=")
                .append(number(row.radius()))
                .append(" intensity=")
                .append(number(row.intensity()))
                .append(" remainingSeconds=")
                .append(number(row.remainingSeconds()))
                .append(" type=")
                .append(row.type())
                .append(" hail=")
                .append(number(row.hail()))
                .append(" active=")
                .append(row.active());
            if (row.hasSupercellMetrics()) {
                out.append(" supercell[moverHand=")
                    .append(oneLine(row.moverHand()))
                    .append(" rotation=")
                    .append(number(row.rotation()))
                    .append(" mesocycloneRadius=")
                    .append(number(row.mesocycloneRadius()))
                    .append(" srh0to1=")
                    .append(number(row.srh0to1()))
                    .append(" occlusion=")
                    .append(number(row.occlusion()))
                    .append(" hookEcho=")
                    .append(number(row.hookEcho()))
                    .append(" rfdNotch=")
                    .append(number(row.rfdNotch()))
                    .append(" wallCloud=")
                    .append(number(row.wallCloud()))
                    .append(" overshootingTop=")
                    .append(number(row.overshootingTop()));
                if (!row.simulated()) out.append(" simulated=false");
                out.append(']');
            }
            out.append('\n');
        }

        out.append("events (")
            .append(
                report.events()
                    .size())
            .append("):\n");
        for (WeatherReport.EventRow row : report.events()) {
            out.append("  type=")
                .append(row.type())
                .append(" timeSeconds=")
                .append(number(row.timeSeconds()))
                .append(" stormId=")
                .append(row.stormId())
                .append(" otherStormId=")
                .append(row.otherStormId())
                .append(" x=")
                .append(number(row.x()))
                .append(" z=")
                .append(number(row.z()))
                .append(" detail=")
                .append(oneLine(row.detail()))
                .append('\n');
        }

        out.append("environments (")
            .append(
                report.environments()
                    .size())
            .append("):\n");
        for (WeatherReport.EnvironmentRow row : report.environments()) {
            out.append("  label=")
                .append(oneLine(row.label()))
                .append(" timeSeconds=")
                .append(number(row.timeSeconds()))
                .append(" stormCount=")
                .append(row.stormCount())
                .append(" activeStormCount=")
                .append(row.activeStormCount())
                .append(" maxIntensity=")
                .append(number(row.maxIntensity()))
                .append(" lightningCount=")
                .append(row.lightningCount())
                .append(" eventCount=")
                .append(row.eventCount())
                .append('\n');
        }

        if (!report.tornados()
            .isEmpty()) {
            out.append("tornadoes (")
                .append(
                    report.tornados()
                        .size())
                .append("):\n");
            for (WeatherReport.TornadoRow row : report.tornados()) {
                out.append("  tornado id=")
                    .append(row.id())
                    .append(" parent=")
                    .append(row.parentStormId())
                    .append(" state=")
                    .append(oneLine(row.stage()))
                    .append(" x=")
                    .append(number(row.x()))
                    .append(" z=")
                    .append(number(row.z()))
                    .append(" ageSeconds=")
                    .append(number(row.ageSeconds()))
                    .append(" strength=")
                    .append(number(row.strength()))
                    .append(" radius=")
                    .append(number(row.radius()))
                    .append(" height=")
                    .append(number(row.height()))
                    .append(" condensed=")
                    .append(number(row.condensation()))
                    .append(" wind=")
                    .append(number(row.windMps()))
                    .append(" peakWind=")
                    .append(number(row.peakWindMps()))
                    .append(" ef=")
                    .append(oneLine(row.efProxy()))
                    .append(" simulated=")
                    .append(row.simulated())
                    .append('\n');
            }
        }
        return out.toString();
    }

    /** Renders a single CSV table with a stable union schema. */
    public String toCsv(WeatherReport report) {
        require(report);
        StringBuilder out = new StringBuilder(512);
        for (int i = 0; i < CSV_COLUMNS.size(); i++) {
            if (i > 0) out.append(',');
            out.append(CSV_COLUMNS.get(i));
        }
        out.append('\n');

        for (WeatherReport.StormRow row : report.storms()) {
            appendCells(
                out,
                report,
                "storm",
                "",
                "",
                NOT_AVAILABLE,
                Long.toString(row.id()),
                "",
                row.mode(),
                row.stage(),
                number(row.x()),
                number(row.z()),
                number(row.velocity()),
                number(row.radius()),
                number(row.intensity()),
                number(row.remainingSeconds()),
                row.type(),
                number(row.hail()),
                Boolean.toString(row.active()),
                "",
                "",
                "",
                "",
                "",
                stormDetail(row));
        }

        for (WeatherReport.EventRow row : report.events()) {
            appendCells(
                out,
                report,
                "event",
                "",
                row.type(),
                number(row.timeSeconds()),
                Long.toString(row.stormId()),
                Long.toString(row.otherStormId()),
                "",
                "",
                number(row.x()),
                number(row.z()),
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                row.detail());
        }

        for (WeatherReport.EnvironmentRow row : report.environments()) {
            appendCells(
                out,
                report,
                "environment",
                row.label(),
                "",
                number(row.timeSeconds()),
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                Integer.toString(row.stormCount()),
                Integer.toString(row.activeStormCount()),
                number(row.maxIntensity()),
                Long.toString(row.lightningCount()),
                Integer.toString(row.eventCount()),
                "");
        }

        for (WeatherReport.TornadoRow row : report.tornados()) {
            appendCells(
                out,
                report,
                "tornado",
                "",
                "",
                "",
                Long.toString(row.parentStormId()),
                Long.toString(row.id()),
                "",
                row.stage(),
                number(row.x()),
                number(row.z()),
                "",
                number(row.radius()),
                number(row.strength()),
                "",
                "",
                "",
                Boolean.toString(true),
                "",
                "",
                "",
                "",
                "",
                tornadoDetail(row));
        }
        return out.toString();
    }

    /** Renders a stable, pretty-printed JSON document. */
    public String toJson(WeatherReport report) {
        require(report);
        StringBuilder out = new StringBuilder(512);
        out.append("{\n");
        out.append("  \"seed\": ")
            .append(report.seed())
            .append(",\n");
        out.append("  \"simulatedSeconds\": ")
            .append(jsonNumber(report.simulatedSeconds()))
            .append(",\n");

        out.append("  \"storms\": [");
        for (int i = 0; i < report.storms()
            .size(); i++) {
            WeatherReport.StormRow row = report.storms()
                .get(i);
            out.append("\n    {\n");
            out.append("      \"id\": ")
                .append(row.id())
                .append(",\n");
            out.append("      \"mode\": ")
                .append(jsonString(row.mode()))
                .append(",\n");
            out.append("      \"stage\": ")
                .append(jsonString(row.stage()))
                .append(",\n");
            out.append("      \"x\": ")
                .append(jsonNumber(row.x()))
                .append(",\n");
            out.append("      \"z\": ")
                .append(jsonNumber(row.z()))
                .append(",\n");
            out.append("      \"velocity\": ")
                .append(jsonNumber(row.velocity()))
                .append(",\n");
            out.append("      \"radius\": ")
                .append(jsonNumber(row.radius()))
                .append(",\n");
            out.append("      \"intensity\": ")
                .append(jsonNumber(row.intensity()))
                .append(",\n");
            out.append("      \"remainingSeconds\": ")
                .append(jsonNumber(row.remainingSeconds()))
                .append(",\n");
            out.append("      \"type\": ")
                .append(jsonString(row.type()))
                .append(",\n");
            out.append("      \"hail\": ")
                .append(jsonNumber(row.hail()))
                .append(",\n");
            out.append("      \"active\": ")
                .append(row.active());
            if (row.hasSupercellMetrics()) {
                out.append(",\n");
                out.append("      \"supercell\": {\n");
                out.append("        \"moverHand\": ")
                    .append(jsonString(row.moverHand()))
                    .append(",\n");
                out.append("        \"rotation\": ")
                    .append(jsonNumber(row.rotation()))
                    .append(",\n");
                out.append("        \"mesocycloneRadius\": ")
                    .append(jsonNumber(row.mesocycloneRadius()))
                    .append(",\n");
                out.append("        \"srh0to1\": ")
                    .append(jsonNumber(row.srh0to1()))
                    .append(",\n");
                out.append("        \"occlusion\": ")
                    .append(jsonNumber(row.occlusion()))
                    .append(",\n");
                out.append("        \"hookEcho\": ")
                    .append(jsonNumber(row.hookEcho()))
                    .append(",\n");
                out.append("        \"rfdNotch\": ")
                    .append(jsonNumber(row.rfdNotch()))
                    .append(",\n");
                out.append("        \"wallCloud\": ")
                    .append(jsonNumber(row.wallCloud()))
                    .append(",\n");
                out.append("        \"overshootingTop\": ")
                    .append(jsonNumber(row.overshootingTop()));
                if (!row.simulated()) out.append(",\n        \"simulated\": false");
                out.append('\n');
                out.append("      }");
            }
            out.append('\n');
            out.append("    }");
            if (i + 1 < report.storms()
                .size()) out.append(',');
        }
        if (report.storms()
            .isEmpty()) {
            out.append("],\n");
        } else {
            out.append('\n');
            out.append("  ],\n");
        }

        out.append("  \"events\": [");
        for (int i = 0; i < report.events()
            .size(); i++) {
            WeatherReport.EventRow row = report.events()
                .get(i);
            out.append("\n    {\n");
            out.append("      \"type\": ")
                .append(jsonString(row.type()))
                .append(",\n");
            out.append("      \"timeSeconds\": ")
                .append(jsonNumber(row.timeSeconds()))
                .append(",\n");
            out.append("      \"stormId\": ")
                .append(row.stormId())
                .append(",\n");
            out.append("      \"otherStormId\": ")
                .append(row.otherStormId())
                .append(",\n");
            out.append("      \"x\": ")
                .append(jsonNumber(row.x()))
                .append(",\n");
            out.append("      \"z\": ")
                .append(jsonNumber(row.z()))
                .append(",\n");
            out.append("      \"detail\": ")
                .append(jsonString(row.detail()))
                .append('\n');
            out.append("    }");
            if (i + 1 < report.events()
                .size()) out.append(',');
        }
        if (report.events()
            .isEmpty()) {
            out.append("],\n");
        } else {
            out.append('\n');
            out.append("  ],\n");
        }

        out.append("  \"environments\": [");
        for (int i = 0; i < report.environments()
            .size(); i++) {
            WeatherReport.EnvironmentRow row = report.environments()
                .get(i);
            out.append("\n    {\n");
            out.append("      \"label\": ")
                .append(jsonString(row.label()))
                .append(",\n");
            out.append("      \"timeSeconds\": ")
                .append(jsonNumber(row.timeSeconds()))
                .append(",\n");
            out.append("      \"stormCount\": ")
                .append(row.stormCount())
                .append(",\n");
            out.append("      \"activeStormCount\": ")
                .append(row.activeStormCount())
                .append(",\n");
            out.append("      \"maxIntensity\": ")
                .append(jsonNumber(row.maxIntensity()))
                .append(",\n");
            out.append("      \"lightningCount\": ")
                .append(row.lightningCount())
                .append(",\n");
            out.append("      \"eventCount\": ")
                .append(row.eventCount())
                .append('\n');
            out.append("    }");
            if (i + 1 < report.environments()
                .size()) out.append(',');
        }
        if (report.environments()
            .isEmpty()) {
            out.append("],\n");
        } else {
            out.append('\n');
            out.append("  ],\n");
        }

        if (!report.tornados()
            .isEmpty()) {
            out.append("  \"tornadoes\": [");
            for (int i = 0; i < report.tornados()
                .size(); i++) {
                WeatherReport.TornadoRow row = report.tornados()
                    .get(i);
                out.append("\n    {\n");
                out.append("      \"id\": ")
                    .append(row.id())
                    .append(",\n");
                out.append("      \"parentStormId\": ")
                    .append(row.parentStormId())
                    .append(",\n");
                out.append("      \"x\": ")
                    .append(jsonNumber(row.x()))
                    .append(",\n");
                out.append("      \"z\": ")
                    .append(jsonNumber(row.z()))
                    .append(",\n");
                out.append("      \"stage\": ")
                    .append(jsonString(row.stage()))
                    .append(",\n");
                out.append("      \"strength\": ")
                    .append(jsonNumber(row.strength()))
                    .append(",\n");
                out.append("      \"radius\": ")
                    .append(jsonNumber(row.radius()))
                    .append(",\n");
                out.append("      \"height\": ")
                    .append(jsonNumber(row.height()))
                    .append(",\n");
                out.append("      \"condensation\": ")
                    .append(jsonNumber(row.condensation()))
                    .append(",\n");
                out.append("      \"windMps\": ")
                    .append(jsonNumber(row.windMps()))
                    .append(",\n");
                out.append("      \"peakWindMps\": ")
                    .append(jsonNumber(row.peakWindMps()))
                    .append(",\n");
                out.append("      \"efProxy\": ")
                    .append(jsonString(row.efProxy()))
                    .append(",\n");
                out.append("      \"ageSeconds\": ")
                    .append(jsonNumber(row.ageSeconds()))
                    .append(",\n");
                out.append("      \"simulated\": ")
                    .append(row.simulated())
                    .append('\n');
                out.append("    }");
                if (i + 1 < report.tornados()
                    .size()) out.append(',');
            }
            out.append("\n  ],\n");
        }

        out.append("  \"notes\": [");
        for (int i = 0; i < report.notes()
            .size(); i++) {
            out.append("\n    ")
                .append(
                    jsonString(
                        report.notes()
                            .get(i)));
            if (i + 1 < report.notes()
                .size()) out.append(',');
        }
        if (report.notes()
            .isEmpty()) {
            out.append("]\n");
        } else {
            out.append('\n');
            out.append("  ]\n");
        }
        out.append("}\n");
        return out.toString();
    }

    private static String tornadoDetail(WeatherReport.TornadoRow row) {
        return "tornado id=" + row.id()
            + " parent="
            + row.parentStormId()
            + " state="
            + row.stage()
            + " strength="
            + number(row.strength())
            + " radius="
            + number(row.radius())
            + " height="
            + number(row.height())
            + " condensed="
            + number(row.condensation())
            + " wind="
            + number(row.windMps())
            + " peakWind="
            + number(row.peakWindMps())
            + " ef="
            + row.efProxy()
            + " ageSeconds="
            + number(row.ageSeconds())
            + " simulated="
            + row.simulated();
    }

    private static String stormDetail(WeatherReport.StormRow row) {
        if (!row.hasSupercellMetrics()) return "";
        StringBuilder out = new StringBuilder(160);
        out.append("supercell moverHand=")
            .append(row.moverHand())
            .append(" rotation=")
            .append(number(row.rotation()))
            .append(" mesocycloneRadius=")
            .append(number(row.mesocycloneRadius()))
            .append(" srh0to1=")
            .append(number(row.srh0to1()))
            .append(" occlusion=")
            .append(number(row.occlusion()))
            .append(" hookEcho=")
            .append(number(row.hookEcho()))
            .append(" rfdNotch=")
            .append(number(row.rfdNotch()))
            .append(" wallCloud=")
            .append(number(row.wallCloud()))
            .append(" overshootingTop=")
            .append(number(row.overshootingTop()));
        if (!row.simulated()) out.append(" simulated=false");
        return out.toString();
    }

    private static void appendCells(StringBuilder out, WeatherReport report, String contact, String... cells) {
        out.append(report.seed())
            .append(',')
            .append(number(report.simulatedSeconds()))
            .append(',')
            .append(csv(contact));
        for (String cell : cells) {
            out.append(',')
                .append(csv(cell));
        }
        out.append('\n');
    }

    private static String number(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return NOT_AVAILABLE;
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String jsonNumber(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return "null";
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String oneLine(String value) {
        if (value == null) return "";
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

    private static String csv(String value) {
        if (value == null) return "";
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

    static String jsonString(String value) {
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

    private static void require(WeatherReport report) {
        if (report == null) throw new IllegalArgumentException("report");
    }
}
