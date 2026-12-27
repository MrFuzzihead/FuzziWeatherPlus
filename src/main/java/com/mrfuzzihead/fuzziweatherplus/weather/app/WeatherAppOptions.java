package com.mrfuzzihead.fuzziweatherplus.weather.app;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Immutable parsed command-line options for the headless weather app.
 *
 * <p>
 * Parsing is pure and deterministic: no wall clock, environment variables or random sources are consulted. Invalid
 * flags, unknown keys, malformed values, unknown presets and out-of-range overrides throw
 * {@link IllegalArgumentException} with a concise message. Validation of key ranges and types is delegated to
 * {@link WeatherAppKnobOverrides}, while cross-field constraints are enforced when
 * {@link WeatherAppEffectiveConfig} builds the runtime configuration.
 * </p>
 */
public final class WeatherAppOptions {

    public enum Timeline {

        HOURLY,
        DAILY,
        NONE;

        public static Timeline parse(String value) {
            if (value == null) throw new IllegalArgumentException("Timeline must not be null");
            String normalized = value.trim()
                .toLowerCase(Locale.ROOT);
            if ("hourly".equals(normalized)) return HOURLY;
            if ("daily".equals(normalized)) return DAILY;
            if ("none".equals(normalized)) return NONE;
            throw new IllegalArgumentException("Invalid timeline '" + value + "'; expected hourly, daily or none");
        }

        public String flagName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum OutputFormat {

        TEXT,
        JSON,
        CSV,
        ALL;

        public static OutputFormat parse(String value) {
            if (value == null) throw new IllegalArgumentException("Format must not be null");
            String normalized = value.trim()
                .toLowerCase(Locale.ROOT);
            if ("text".equals(normalized)) return TEXT;
            if ("json".equals(normalized)) return JSON;
            if ("csv".equals(normalized)) return CSV;
            if ("all".equals(normalized)) return ALL;
            throw new IllegalArgumentException("Invalid format '" + value + "'; expected text, json, csv or all");
        }

        public boolean includesText() {
            return this == TEXT || this == ALL;
        }

        public boolean includesJson() {
            return this == JSON || this == ALL;
        }

        public boolean includesCsv() {
            return this == CSV || this == ALL;
        }
    }

    public static final String DEFAULT_PRESET = "synoptic";
    public static final long DEFAULT_SEED = 42L;
    public static final double DEFAULT_POSITION = 0.0D;
    public static final int DEFAULT_STEP_SECONDS = 5;
    public static final double DEFAULT_HORIZON_SECONDS = 1800.0D;
    public static final Timeline DEFAULT_TIMELINE = Timeline.HOURLY;
    public static final OutputFormat DEFAULT_FORMAT = OutputFormat.TEXT;
    public static final String DEFAULT_OUTPUT = "build/reports/weather-app";
    public static final long HOURLY_SLOT_SECONDS = 3600L;
    public static final long DAILY_SLOT_SECONDS = 86400L;

    private final WeatherAppPreset preset;
    private final long seed;
    private final double x;
    private final double z;
    private final long durationSeconds;
    private final int stepSeconds;
    private final double horizonSeconds;
    private final Timeline timeline;
    private final long slotSeconds;
    private final Long pauseAtSeconds;
    private final Long resumeAtSeconds;
    private final OutputFormat format;
    private final String output;
    private final Map<String, String> overrides;
    private final boolean listPresets;
    private final boolean help;
    private final boolean spatialSnapshots;

    private WeatherAppOptions(WeatherAppPreset preset, long seed, double x, double z, long durationSeconds,
        int stepSeconds, double horizonSeconds, Timeline timeline, long slotSeconds, Long pauseAtSeconds,
        Long resumeAtSeconds, OutputFormat format, String output, Map<String, String> overrides, boolean listPresets,
        boolean help, boolean spatialSnapshots) {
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
        this.format = format;
        this.output = output;
        this.overrides = Collections.unmodifiableMap(new LinkedHashMap<String, String>(overrides));
        this.listPresets = listPresets;
        this.help = help;
        this.spatialSnapshots = spatialSnapshots;
    }

    public static WeatherAppOptions parse(String[] args) {
        if (args == null) throw new IllegalArgumentException("Argument array must not be null");

        String presetName = DEFAULT_PRESET;
        long seed = DEFAULT_SEED;
        double x = DEFAULT_POSITION;
        double z = DEFAULT_POSITION;
        Long durationOverride = null;
        int stepSeconds = DEFAULT_STEP_SECONDS;
        double horizonSeconds = DEFAULT_HORIZON_SECONDS;
        Timeline timeline = DEFAULT_TIMELINE;
        Long slotOverride = null;
        Long pauseAt = null;
        Long resumeAt = null;
        OutputFormat format = DEFAULT_FORMAT;
        String output = DEFAULT_OUTPUT;
        LinkedHashMap<String, String> overrides = new LinkedHashMap<String, String>();
        boolean listPresets = false;
        boolean help = false;
        boolean spatialSnapshots = false;

        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg == null) throw new IllegalArgumentException("Argument must not be null");
            if (arg.isEmpty()) throw new IllegalArgumentException("Argument must not be empty");
            if ("--help".equals(arg)) {
                help = true;
                continue;
            }
            if ("--list-presets".equals(arg)) {
                listPresets = true;
                continue;
            }
            if ("--spatial-snapshots".equals(arg)) {
                spatialSnapshots = true;
                continue;
            }
            if (arg.startsWith("--")) {
                String body = arg.substring(2);
                if (body.isEmpty()) throw new IllegalArgumentException("Unknown option '--'");
                String name;
                String value;
                int eq = body.indexOf('=');
                if (eq >= 0) {
                    name = body.substring(0, eq);
                    value = body.substring(eq + 1);
                    if (value.isEmpty()) {
                        throw new IllegalArgumentException("Missing value for option '--" + name + "'");
                    }
                } else {
                    name = body;
                    if (i + 1 >= args.length) {
                        throw new IllegalArgumentException("Missing value for option '--" + name + "'");
                    }
                    value = args[++i];
                }
                if ("preset".equals(name)) {
                    presetName = value;
                } else if ("seed".equals(name)) {
                    seed = parseLong("--seed", value);
                } else if ("position".equals(name)) {
                    double[] position = parsePosition(value);
                    x = position[0];
                    z = position[1];
                } else if ("x".equals(name)) {
                    x = parseFiniteDouble("--x", value);
                } else if ("z".equals(name)) {
                    z = parseFiniteDouble("--z", value);
                } else if ("duration".equals(name)) {
                    durationOverride = parseWholeSeconds("--duration", value, true);
                } else if ("step".equals(name)) {
                    long parsed = parseWholeSeconds("--step", value, true);
                    if (parsed > Integer.MAX_VALUE) {
                        throw new IllegalArgumentException("--step is too large: " + value);
                    }
                    stepSeconds = (int) parsed;
                } else if ("horizon".equals(name)) {
                    horizonSeconds = parseFiniteDouble("--horizon", value);
                    if (!(horizonSeconds > 0.0D)) {
                        throw new IllegalArgumentException("--horizon must be positive, got " + value);
                    }
                } else if ("timeline".equals(name)) {
                    timeline = Timeline.parse(value);
                } else if ("slot-seconds".equals(name)) {
                    slotOverride = parseWholeSeconds("--slot-seconds", value, true);
                } else if ("pause-at".equals(name)) {
                    pauseAt = parseWholeSeconds("--pause-at", value, false);
                } else if ("resume-at".equals(name)) {
                    resumeAt = parseWholeSeconds("--resume-at", value, false);
                } else if ("format".equals(name)) {
                    format = OutputFormat.parse(value);
                } else if ("output".equals(name)) {
                    String trimmed = value.trim();
                    if (trimmed.isEmpty()) throw new IllegalArgumentException("--output must not be empty");
                    output = trimmed;
                } else if ("set".equals(name)) {
                    parseOverride(overrides, value, "--set");
                } else {
                    throw new IllegalArgumentException("Unknown option '--" + name + "'");
                }
                continue;
            }

            // Bare key=value override.
            int eq = arg.indexOf('=');
            if (eq <= 0 || eq == arg.length() - 1) {
                throw new IllegalArgumentException("Expected key=value override or --option, got '" + arg + "'");
            }
            parseOverride(overrides, arg, "argument");
        }

        if ((pauseAt == null) != (resumeAt == null)) {
            throw new IllegalArgumentException("--pause-at and --resume-at must be supplied together");
        }
        if (pauseAt != null && resumeAt != null && pauseAt.longValue() >= resumeAt.longValue()) {
            throw new IllegalArgumentException(
                "--pause-at (" + pauseAt + ") must be less than --resume-at (" + resumeAt + ")");
        }

        WeatherAppPreset preset = WeatherAppPreset.parse(presetName);
        long durationSeconds = durationOverride != null ? durationOverride.longValue()
            : preset.defaultDurationSeconds();
        if (durationSeconds <= 0L) {
            throw new IllegalArgumentException("--duration must be a positive whole number of seconds");
        }
        if (pauseAt != null) {
            if (pauseAt.longValue() >= durationSeconds) {
                throw new IllegalArgumentException(
                    "--pause-at (" + pauseAt + ") must be less than the effective duration (" + durationSeconds + "s)");
            }
            if (resumeAt.longValue() > durationSeconds) {
                throw new IllegalArgumentException(
                    "--resume-at (" + resumeAt + ") must not exceed the effective duration (" + durationSeconds + "s)");
            }
        }

        long slotSeconds;
        if (slotOverride != null) {
            slotSeconds = slotOverride.longValue();
        } else if (timeline == Timeline.HOURLY) {
            slotSeconds = HOURLY_SLOT_SECONDS;
        } else if (timeline == Timeline.DAILY) {
            slotSeconds = DAILY_SLOT_SECONDS;
        } else {
            slotSeconds = 0L;
        }
        if (timeline != Timeline.NONE && slotSeconds <= 0L) {
            throw new IllegalArgumentException("--slot-seconds must be a positive whole number of seconds");
        }

        WeatherAppOptions parsed = new WeatherAppOptions(
            preset,
            seed,
            x,
            z,
            durationSeconds,
            stepSeconds,
            horizonSeconds,
            timeline,
            slotSeconds,
            pauseAt,
            resumeAt,
            format,
            output,
            overrides,
            listPresets,
            help,
            spatialSnapshots);
        // Validate cross-field constraints (for example temperature min/max or tornado threshold ordering)
        // without building a runtime, so invalid override combinations fail fast during parsing.
        if (!help && !listPresets) {
            WeatherAppEffectiveConfig effective = new WeatherAppEffectiveConfig(preset, overrides);
            if (spatialSnapshots) {
                if (timeline == Timeline.NONE) {
                    throw new IllegalArgumentException("--spatial-snapshots requires a timeline (not none)");
                }
                if (!effective.gridConfig().enabled) {
                    throw new IllegalArgumentException("--spatial-snapshots requires grid.enabled=true");
                }
            }
        }
        return parsed;
    }

    private static void parseOverride(Map<String, String> overrides, String expression, String source) {
        int eq = expression.indexOf('=');
        if (eq <= 0 || eq == expression.length() - 1) {
            throw new IllegalArgumentException(
                "Malformed override '" + expression + "' from " + source + "; expected key=value");
        }
        String key = expression.substring(0, eq)
            .trim();
        String rawValue = expression.substring(eq + 1)
            .trim();
        if (key.isEmpty() || rawValue.isEmpty()) {
            throw new IllegalArgumentException(
                "Malformed override '" + expression + "' from " + source + "; expected key=value");
        }
        String canonical = WeatherAppKnobOverrides.validateAndCanonicalize(key, rawValue);
        overrides.put(key, canonical);
    }

    private static long parseLong(String flag, String value) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(flag + " must be a whole number, got '" + value + "'");
        }
    }

    private static long parseWholeSeconds(String flag, String value, boolean mustBePositive) {
        String text = value.trim();
        long parsed;
        try {
            parsed = Long.parseLong(text);
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(flag + " must be a whole number of seconds, got '" + value + "'");
        }
        if (mustBePositive && parsed <= 0L) {
            throw new IllegalArgumentException(flag + " must be a positive whole number of seconds, got " + parsed);
        }
        if (!mustBePositive && parsed < 0L) {
            throw new IllegalArgumentException(flag + " must not be negative, got " + parsed);
        }
        return parsed;
    }

    private static double parseFiniteDouble(String flag, String value) {
        double parsed;
        try {
            parsed = Double.parseDouble(value.trim());
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException(flag + " must be a number, got '" + value + "'");
        }
        if (Double.isNaN(parsed) || Double.isInfinite(parsed)) {
            throw new IllegalArgumentException(flag + " must be finite, got '" + value + "'");
        }
        return parsed;
    }

    private static double[] parsePosition(String value) {
        String[] parts = value.split(",", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException("--position must be X,Z, got '" + value + "'");
        }
        double x = parseFiniteDouble("--position X", parts[0]);
        double z = parseFiniteDouble("--position Z", parts[1]);
        return new double[] { x, z };
    }

    public WeatherAppPreset presetDefinition() {
        return preset;
    }

    public String preset() {
        return preset.flagName();
    }

    public long seed() {
        return seed;
    }

    public double x() {
        return x;
    }

    public double z() {
        return z;
    }

    /** Effective duration, using the preset default when {@code --duration} was omitted. */
    public long durationSeconds() {
        return durationSeconds;
    }

    public int stepSeconds() {
        return stepSeconds;
    }

    public double horizonSeconds() {
        return horizonSeconds;
    }

    public Timeline timeline() {
        return timeline;
    }

    /** Slot length in seconds; zero when timeline is NONE and no explicit slot was supplied. */
    public long slotSeconds() {
        return slotSeconds;
    }

    public Long pauseAtSeconds() {
        return pauseAtSeconds;
    }

    public Long resumeAtSeconds() {
        return resumeAtSeconds;
    }

    public boolean hasPause() {
        return pauseAtSeconds != null && resumeAtSeconds != null;
    }

    public OutputFormat format() {
        return format;
    }

    public String output() {
        return output;
    }

    public Map<String, String> overrides() {
        return overrides;
    }

    public boolean listPresets() {
        return listPresets;
    }

    public boolean help() {
        return help;
    }

    /** When true, opt-in 5x5 per-slot spatial field rows are collected and written as {@code spatial_timeline.csv}. */
    public boolean spatialSnapshots() {
        return spatialSnapshots;
    }
}
