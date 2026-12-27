package com.mrfuzzihead.fuzziweatherplus.weather.app;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.List;

/**
 * Command-line entry point for the headless weather app.
 *
 * <p>
 * {@link #run(String[], PrintStream, PrintStream)} is fully testable and never calls {@code System.exit}; the
 * {@link #main(String[])} wrapper exits with its return code. Invalid arguments print a concise error to stderr and
 * return 2, while I/O failures return 1.
 * </p>
 */
public final class WeatherAppRunner {

    private WeatherAppRunner() {}

    public static int run(String[] args, PrintStream out, PrintStream err) {
        if (out == null) throw new IllegalArgumentException("out must not be null");
        if (err == null) throw new IllegalArgumentException("err must not be null");
        try {
            WeatherAppOptions options = WeatherAppOptions.parse(args);
            if (options.help()) {
                out.print(helpText());
                return 0;
            }
            if (options.listPresets()) {
                out.println(WeatherApp.LIST_PRESETS_MARKER);
                for (WeatherAppPreset preset : WeatherAppPreset.values()) {
                    out.println(
                        preset.flagName() + " (defaultDuration="
                            + preset.defaultDurationSeconds()
                            + "s): "
                            + preset.description());
                }
                return 0;
            }

            WeatherAppReport report = WeatherApp.buildReport(options);
            WeatherAppFormatter formatter = new WeatherAppFormatter();
            List<Path> written = formatter.writeFiles(report, options.format(), options.output());

            if (options.format()
                .includesText()) {
                out.print(formatter.toText(report));
            } else {
                out.println(conciseSummary(report, options, written.size()));
            }
            out.println(WeatherApp.OK_MARKER + " " + options.output());
            return 0;
        } catch (IllegalArgumentException error) {
            err.println("weather-app error: " + error.getMessage());
            return 2;
        } catch (IOException error) {
            err.println("weather-app I/O error: " + error.getMessage());
            return 1;
        }
    }

    private static String conciseSummary(WeatherAppReport report, WeatherAppOptions options, int fileCount) {
        WeatherAppReport.Scenario scenario = report.scenario();
        WeatherAppReport.CurrentConditions current = report.current();
        return "weather-app preset=" + scenario.preset
            + " seed="
            + scenario.seed
            + " position=("
            + WeatherAppKnobOverrides.formatDouble(scenario.x)
            + ","
            + WeatherAppKnobOverrides.formatDouble(scenario.z)
            + ") duration="
            + scenario.durationSeconds
            + "s step="
            + scenario.stepSeconds
            + "s horizon="
            + WeatherAppKnobOverrides.formatDouble(scenario.horizonSeconds)
            + "s format="
            + options.format()
            + " files="
            + fileCount
            + " tempC="
            + WeatherAppFormatterNumber.format(current.temperatureCelsius)
            + " dominantStorm="
            + current.dominantStormName;
    }

    private static String helpText() {
        StringBuilder out = new StringBuilder(1024);
        out.append("FuzziWeatherPlus headless weather app (M6.2d)\n");
        out.append("Usage: weather-app [options] [key=value ...]\n");
        out.append("Options:\n");
        out.append("  --preset=NAME          ")
            .append(WeatherAppPreset.validFlagNames())
            .append(" (default synoptic)\n");
        out.append("  --seed=LONG            deterministic simulation seed (default 42)\n");
        out.append("  --position=X,Z         observer position (default 0,0); --x and --z also accepted\n");
        out.append("  --duration=SECONDS     whole seconds; defaults to the preset duration\n");
        out.append("  --step=SECONDS         positive whole seconds report cadence (default 5)\n");
        out.append("  --horizon=SECONDS      forecast horizon (default 1800)\n");
        out.append("  --timeline=MODE        hourly|daily|none (default hourly)\n");
        out.append("  --slot-seconds=SECONDS optional slot length (hourly 3600, daily 86400)\n");
        out.append("  --spatial-snapshots    opt-in 5x5 per-slot spatial rows (requires grid.enabled=true)\n");
        out.append("  --pause-at=SECONDS     whole seconds; must be < --resume-at and < duration\n");
        out.append(
            "  --resume-at=SECONDS    whole seconds; must be <= duration; absent while pauseAt <= t < resumeAt\n");
        out.append("  --format=FORMAT        text|json|csv|all (default text)\n");
        out.append("  --output=PATH          output directory (default build/reports/weather-app)\n");
        out.append("  --set key=value        repeatable override (bare key=value also accepted)\n");
        out.append("  --list-presets         list available presets and exit\n");
        out.append("  --help                 show this help and exit\n");
        out.append("Override keys:\n");
        for (WeatherAppKnobOverrides.Knob knob : WeatherAppKnobOverrides.knobs()
            .values()) {
            out.append("  ")
                .append(knob.key())
                .append(" [")
                .append(knob.range())
                .append("] (")
                .append(knob.unit())
                .append(", default ")
                .append(knob.defaultValue())
                .append(") - ")
                .append(knob.description())
                .append('\n');
        }
        return out.toString();
    }

    public static void main(String[] args) {
        int code = run(args, System.out, System.err);
        if (code != 0) System.exit(code);
    }

    /** Number formatting helper for the concise stdout summary. */
    private static final class WeatherAppFormatterNumber {

        private WeatherAppFormatterNumber() {}

        static String format(double value) {
            if (Double.isNaN(value) || Double.isInfinite(value)) return "n/a";
            return String.format(java.util.Locale.ROOT, "%.3f", value);
        }
    }
}
