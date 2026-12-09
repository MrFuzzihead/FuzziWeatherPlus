package com.mrfuzzihead.fuzziweatherplus;

import java.io.File;
import java.util.Locale;

import net.minecraftforge.common.config.Configuration;

/**
 * Runtime configuration.
 *
 * <p>
 * The global rain/thunder state is a compatibility projection, not the weather simulation. The projection policy
 * below is a fallback for mods that cannot be made positional; tile/entity/block ticks get exact local weather from
 * the context layer.
 *
 * <p>
 * This class contains the live Forge-facing knobs. The weather simulation's lifecycle/frequency/moisture/merge knobs
 * are currently prototype values in {@link com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig}; see
 * {@code docs/CONFIGURATION.md} for the human-readable catalogue and the live-vs-code-only distinction.
 * </p>
 * </p>
 */
public class Config {

    public static final String CATEGORY_GENERAL = "general";
    public static final String CATEGORY_WEATHER = "weather";
    public static final String CATEGORY_DEBUG = "debug";

    public static final String OWNERSHIP_OUR_SYSTEM = "OUR_SYSTEM";
    public static final String OWNERSHIP_DEFER = "DEFER";
    public static final String OWNERSHIP_VANILLA = "VANILLA";

    public static final String PROJECTION_NEAR_PLAYER = "ANY_ACTIVE_NEAR_PLAYER";
    public static final String PROJECTION_ANY_SYSTEM = "ANY_ACTIVE_SYSTEM";

    public static final String WRITER_BRIDGE = "BRIDGE";
    public static final String WRITER_IGNORE = "IGNORE";

    public static boolean debug = false;

    public static boolean enableLocalizedWeather = true;
    public static String ownership = OWNERSHIP_OUR_SYSTEM;
    public static String globalProjection = PROJECTION_NEAR_PLAYER;
    public static String writerMode = WRITER_BRIDGE;
    public static boolean clearStormsOnSleep = false;

    public static int writerRadius = 64;
    public static int writerDurationTicks = 6000;
    public static int globalWriterRadius = 8192;

    public static void synchronizeConfiguration(File configFile) {
        Configuration configuration = new Configuration(configFile);
        configuration.load();

        debug = configuration.getBoolean(
            "Debug Logging",
            CATEGORY_DEBUG,
            debug,
            "Log weather-write bridging, projection changes, and compatibility decisions. Intended for diagnosing "
                + "pack behaviour; leave disabled for normal play.");

        enableLocalizedWeather = configuration.getBoolean(
            "Enable Localized Weather",
            CATEGORY_WEATHER,
            enableLocalizedWeather,
            "Master switch for the localized weather system. When false, the mod leaves vanilla weather in charge. "
                + "Restart required.");

        ownership = normalize(
            configuration.getString(
                "Weather Ownership",
                CATEGORY_WEATHER,
                ownership,
                "OUR_SYSTEM: this mod owns weather. DEFER: another weather mod owns it. VANILLA: vanilla owns it. "
                    + "DEFER/VANILLA disable the localized weather simulation but leave other subsystems alone. "
                    + "Restart required.",
                new String[] { OWNERSHIP_OUR_SYSTEM, OWNERSHIP_DEFER, OWNERSHIP_VANILLA }),
            OWNERSHIP_OUR_SYSTEM,
            new String[] { OWNERSHIP_OUR_SYSTEM, OWNERSHIP_DEFER, OWNERSHIP_VANILLA });

        globalProjection = normalize(
            configuration.getString(
                "Global Rain Projection",
                CATEGORY_WEATHER,
                globalProjection,
                "Fallback used by mods that read the global rain flag without a position. "
                    + "ANY_ACTIVE_NEAR_PLAYER: global rain/thunder is true only while a player is in local rain. "
                    + "ANY_ACTIVE_SYSTEM: global rain/thunder is true while any weather system exists in the "
                    + "dimension. This is a compatibility approximation, not the local truth.",
                new String[] { PROJECTION_NEAR_PLAYER, PROJECTION_ANY_SYSTEM }),
            PROJECTION_NEAR_PLAYER,
            new String[] { PROJECTION_NEAR_PLAYER, PROJECTION_ANY_SYSTEM });

        writerMode = normalize(
            configuration.getString(
                "Weather Writer Mode",
                CATEGORY_WEATHER,
                writerMode,
                "How writes to WorldInfo rain/thunder state are handled. "
                    + "BRIDGE: convert them into local/global weather (recommended). "
                    + "IGNORE: cancel writes and keep the localized field in charge.",
                new String[] { WRITER_BRIDGE, WRITER_IGNORE }),
            WRITER_BRIDGE,
            new String[] { WRITER_BRIDGE, WRITER_IGNORE });

        clearStormsOnSleep = configuration.getBoolean(
            "Clear Storms on Sleep",
            CATEGORY_WEATHER,
            clearStormsOnSleep,
            "When false (default), sleeping only advances time and does not clear localized weather. "
                + "When true, active storms fade when all players sleep.");

        writerRadius = configuration.getInt(
            "Writer Radius",
            CATEGORY_WEATHER,
            writerRadius,
            8,
            1024,
            "Radius of the local weather created by a positioned weather writer (a block/entity that sets "
                + "WorldInfo rain/thunder, such as a weather totem).");

        writerDurationTicks = configuration.getInt(
            "Writer Duration",
            CATEGORY_WEATHER,
            writerDurationTicks,
            20,
            24000,
            "Default duration in ticks for a weather write when the writer does not provide rainTime/thunderTime.");

        globalWriterRadius = configuration.getInt(
            "Global Writer Radius",
            CATEGORY_WEATHER,
            globalWriterRadius,
            512,
            30000,
            "Radius used when an unpositioned writer (for example /weather) requests global rain. "
                + "This is intentionally large so the compatibility projection and client visuals cover the "
                + "loaded area.");

        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    public static boolean isLocalizedWeatherEnabled() {
        return enableLocalizedWeather && OWNERSHIP_OUR_SYSTEM.equalsIgnoreCase(ownership);
    }

    public static boolean isProjectionAnySystem() {
        return PROJECTION_ANY_SYSTEM.equalsIgnoreCase(globalProjection);
    }

    public static boolean isWriterBridge() {
        return WRITER_BRIDGE.equalsIgnoreCase(writerMode);
    }

    public static boolean isWriterIgnore() {
        return WRITER_IGNORE.equalsIgnoreCase(writerMode);
    }

    private static String normalize(String value, String fallback, String[] allowed) {
        if (value == null) return fallback;
        String upper = value.trim()
            .toUpperCase(Locale.ENGLISH);
        for (String candidate : allowed) {
            if (candidate.equals(upper)) return upper;
        }
        FuzziWeatherPlus.LOG.warn("Unknown weather config value '{}'; using '{}'", value, fallback);
        return fallback;
    }
}
