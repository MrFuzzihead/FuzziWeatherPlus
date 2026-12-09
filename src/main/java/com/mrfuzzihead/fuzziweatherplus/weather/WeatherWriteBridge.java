package com.mrfuzzihead.fuzziweatherplus.weather;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.world.World;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.DimensionManager;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;

/**
 * Translates writes to the vanilla global weather state into localized weather.
 *
 * <p>
 * Every weather write in the game ends up in {@link WorldInfo}: the {@code /weather} command, command blocks,
 * scripts, weather totems, and mods that call {@code setRaining}/{@code setThundering} directly. Intercepting those
 * writes gives one seam that covers all of them.
 * </p>
 *
 * <ul>
 * <li><b>Positioned write</b> (inside a tile/entity/block tick): create or clear a local weather field around the
 * writer.</li>
 * <li><b>Unpositioned write</b> (command, global manager, command block): create a temporary global override,
 * represented by a very large local field so the client renderer and positional queries agree.</li>
 * <li><b>IGNORE mode</b>: cancel the write and leave the localized field untouched.</li>
 * </ul>
 *
 * <p>
 * Writes performed by our own ticker are guarded with {@link #beginInternal()}/{@link #endInternal()}.
 * </p>
 */
public final class WeatherWriteBridge {

    private static final ThreadLocal<Boolean> INTERNAL = new ThreadLocal<Boolean>();
    private static final ThreadLocal<Integer> COMMAND_CLEAR_TICKS = new ThreadLocal<Integer>();

    private static final Map<Integer, Integer> PENDING_RAIN_TIME = new HashMap<Integer, Integer>();
    private static final Map<Integer, Boolean> PENDING_THUNDER = new HashMap<Integer, Boolean>();

    private static long rainWrites;
    private static long thunderWrites;
    private static long positionedWrites;
    private static long globalWrites;
    private static long ignoredWrites;

    private WeatherWriteBridge() {}

    public static void beginInternal() {
        INTERNAL.set(Boolean.TRUE);
    }

    public static void endInternal() {
        INTERNAL.remove();
    }

    public static boolean isInternal() {
        return Boolean.TRUE.equals(INTERNAL.get());
    }

    /**
     * @return true when the raw {@link WorldInfo} write should be cancelled
     */
    public static boolean handleSetRaining(WorldInfo info, boolean raining) {
        if (isInternal()) return false;
        if (!Config.isLocalizedWeatherEnabled()) return false;
        World world = worldFor(info);
        if (world == null) return false;

        rainWrites++;
        int dimension = world.provider.dimensionId;
        int duration = takeDuration(PENDING_RAIN_TIME, dimension, Config.writerDurationTicks);
        boolean thunder = Boolean.TRUE.equals(PENDING_THUNDER.remove(dimension));

        if (Config.isWriterIgnore()) {
            ignoredWrites++;
            log("ignored setRaining(" + raining + ") dim=" + dimension);
            return true;
        }

        beginInternal();
        try {
            if (raining) {
                if (isPositioned(world)) {
                    positionedWrites++;
                    DebugWeather.start(
                        world,
                        WeatherContext.currentX(),
                        WeatherContext.currentZ(),
                        Config.writerRadius,
                        1.0F,
                        false,
                        thunder,
                        duration);
                    log("positioned setRaining(true) dim=" + dimension + " radius=" + Config.writerRadius);
                } else {
                    globalWrites++;
                    DebugWeather.startGlobal(world, 1.0F, thunder, duration);
                    log("global setRaining(true) dim=" + dimension + " duration=" + duration);
                }
            } else {
                if (isPositioned(world)) {
                    positionedWrites++;
                    DebugWeather
                        .clearAround(world, WeatherContext.currentX(), WeatherContext.currentZ(), Config.writerRadius);
                    log("positioned setRaining(false) dim=" + dimension);
                } else {
                    globalWrites++;
                    DebugWeather.clear(world, clearSuppressionTicks());
                    log("global setRaining(false) dim=" + dimension);
                }
            }
        } finally {
            endInternal();
        }
        return true;
    }

    /**
     * @return true when the raw {@link WorldInfo} write should be cancelled
     */
    public static boolean handleSetThundering(WorldInfo info, boolean thundering) {
        if (isInternal()) return false;
        if (!Config.isLocalizedWeatherEnabled()) return false;
        World world = worldFor(info);
        if (world == null) return false;

        thunderWrites++;
        int dimension = world.provider.dimensionId;
        PENDING_THUNDER.put(dimension, thundering);

        if (Config.isWriterIgnore()) {
            ignoredWrites++;
            log("ignored setThundering(" + thundering + ") dim=" + dimension);
            return true;
        }

        beginInternal();
        try {
            if (isPositioned(world)) {
                positionedWrites++;
                DebugWeather.setThunderAround(
                    world,
                    WeatherContext.currentX(),
                    WeatherContext.currentZ(),
                    Config.writerRadius,
                    thundering);
            } else {
                globalWrites++;
                DebugWeather.setThunderAll(world, thundering);
            }
        } finally {
            endInternal();
        }
        log("setThundering(" + thundering + ") dim=" + dimension);
        return true;
    }

    public static boolean handleSetRainTime(WorldInfo info, int ticks) {
        if (isInternal() || !Config.isLocalizedWeatherEnabled()) return false;
        World world = worldFor(info);
        if (world == null) return false;
        PENDING_RAIN_TIME.put(world.provider.dimensionId, ticks);
        if (Config.isWriterIgnore()) {
            ignoredWrites++;
            return true;
        }
        return false;
    }

    public static boolean handleSetThunderTime(WorldInfo info, int ticks) {
        if (isInternal() || !Config.isLocalizedWeatherEnabled()) return false;
        World world = worldFor(info);
        if (world == null) return false;
        if (Config.isWriterIgnore()) {
            ignoredWrites++;
            return true;
        }
        return false;
    }

    public static void setCommandClearTicks(int ticks) {
        COMMAND_CLEAR_TICKS.set(ticks);
    }

    public static void clearCommandClearTicks() {
        COMMAND_CLEAR_TICKS.remove();
    }

    private static long clearSuppressionTicks() {
        Integer ticks = COMMAND_CLEAR_TICKS.get();
        return ticks != null && ticks > 0 ? ticks.longValue() : Config.writerDurationTicks;
    }

    public static String diagnostics() {
        return "weather writes: rain=" + rainWrites
            + " thunder="
            + thunderWrites
            + " positioned="
            + positionedWrites
            + " global="
            + globalWrites
            + " ignored="
            + ignoredWrites
            + " mode="
            + Config.writerMode;
    }

    private static boolean isPositioned(World world) {
        return WeatherContext.currentWorld() == world;
    }

    private static int takeDuration(Map<Integer, Integer> map, int dimension, int fallback) {
        Integer value = map.remove(dimension);
        return value == null || value <= 0 ? fallback : value;
    }

    private static World worldFor(WorldInfo info) {
        for (World world : DimensionManager.getWorlds()) {
            if (world != null && world.getWorldInfo() == info) return world;
        }
        return null;
    }

    private static void log(String message) {
        if (Config.debug) FuzziWeatherPlus.LOG.info("[weather-write] " + message);
    }
}
