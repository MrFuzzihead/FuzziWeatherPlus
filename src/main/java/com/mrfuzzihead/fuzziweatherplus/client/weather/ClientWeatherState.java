package com.mrfuzzihead.fuzziweatherplus.client.weather;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonClock;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WorldClimateSource;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedWeatherField;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Client-thread mirror of the server's production storm shapes.
 *
 * <p>
 * The server sends a shape snapshot every 10 ticks. The client keeps the previous and target shapes and
 * interpolates over the same window, so storm centres/radii/intensities do not jump at the 2 Hz packet cadence.
 * New storms fade in from zero intensity and removed storms fade out.
 * </p>
 */
@SideOnly(Side.CLIENT)
public final class ClientWeatherState {

    public static final ClientWeatherState INSTANCE = new ClientWeatherState();

    private static final int INTERPOLATION_TICKS = 10;
    private static final SyncedWeatherField FIELD = new SyncedWeatherField();
    private static final Map<Long, SyncedStorm> CURRENT = new LinkedHashMap<Long, SyncedStorm>();
    private static final Map<Long, SyncedStorm> TARGET = new LinkedHashMap<Long, SyncedStorm>();
    private static final Map<Long, PrecipitationType> TYPE_CACHE = new HashMap<Long, PrecipitationType>();

    private static World climateWorld;
    private static ClimateProvider climateProvider;
    private static int cacheTicks;
    private static int dimension = Integer.MIN_VALUE;
    private static double coreFraction = 0.55D;
    private static int interpolationTicks;
    private static boolean hasSnapshot;

    private ClientWeatherState() {}

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) tick();
    }

    public static void handle(MessageWeatherSync message) {
        if (message.action == MessageWeatherSync.CLEAR) {
            clear();
            dimension = message.dimension;
            return;
        }

        if (dimension != message.dimension) {
            clear();
            dimension = message.dimension;
        }
        coreFraction = message.coreFraction;

        Map<Long, SyncedStorm> nextTargets = new LinkedHashMap<Long, SyncedStorm>();
        for (SyncedStorm storm : message.storms) {
            nextTargets.put(storm.id, storm);
        }

        if (!hasSnapshot || CURRENT.isEmpty()) {
            CURRENT.clear();
            CURRENT.putAll(nextTargets);
            TARGET.clear();
            TARGET.putAll(nextTargets);
            interpolationTicks = INTERPOLATION_TICKS;
            hasSnapshot = true;
            FIELD.update(new ArrayList<SyncedStorm>(CURRENT.values()), coreFraction);
            return;
        }

        // Keep the current shape for a new id so it fades in instead of popping.
        for (SyncedStorm target : nextTargets.values()) {
            if (!CURRENT.containsKey(target.id)) {
                CURRENT.put(
                    target.id,
                    new SyncedStorm(target.id, target.x, target.z, target.radius, 0.0F, target.precipitationType));
            }
        }
        TARGET.clear();
        TARGET.putAll(nextTargets);
        interpolationTicks = 0;
    }

    /** Advances interpolation. Called from the client tick; exposed for deterministic tests. */
    static void tick() {
        if (!hasSnapshot) return;
        if (++cacheTicks >= 20) {
            cacheTicks = 0;
            TYPE_CACHE.clear();
        }
        if (interpolationTicks < INTERPOLATION_TICKS) interpolationTicks++;
        double alpha = interpolationTicks / (double) INTERPOLATION_TICKS;

        Map<Long, SyncedStorm> next = new LinkedHashMap<Long, SyncedStorm>();
        for (SyncedStorm target : TARGET.values()) {
            SyncedStorm old = CURRENT.get(target.id);
            if (old == null) {
                old = new SyncedStorm(target.id, target.x, target.z, target.radius, 0.0F, target.precipitationType);
            }
            next.put(target.id, lerp(old, target, alpha));
        }
        for (SyncedStorm old : CURRENT.values()) {
            if (TARGET.containsKey(old.id)) continue;
            float faded = (float) (old.intensity * (1.0D - alpha));
            if (faded > 0.001F) {
                next.put(old.id, new SyncedStorm(old.id, old.x, old.z, old.radius, faded, old.precipitationType));
            }
        }

        CURRENT.clear();
        CURRENT.putAll(next);
        FIELD.update(new ArrayList<SyncedStorm>(CURRENT.values()), coreFraction);
        if (alpha >= 1.0D) {
            TARGET.clear();
            TARGET.putAll(CURRENT);
        }
    }

    public static void clear() {
        CURRENT.clear();
        TARGET.clear();
        FIELD.clear();
        dimension = Integer.MIN_VALUE;
        interpolationTicks = 0;
        hasSnapshot = false;
        climateWorld = null;
        climateProvider = null;
        TYPE_CACHE.clear();
        cacheTicks = 0;
    }

    public static boolean isActive(World world) {
        return world != null && isActive(world.provider.dimensionId);
    }

    static boolean isActive(int dimensionId) {
        return dimension == dimensionId && FIELD.isActive();
    }

    public static float intensityAt(World world, double x, double z) {
        return world == null ? 0.0F : intensityAt(world.provider.dimensionId, x, z);
    }

    static float intensityAt(int dimensionId, double x, double z) {
        if (!isActive(dimensionId)) return 0.0F;
        return (float) FIELD.intensityAt(x, z);
    }

    public static SyncedWeatherField field() {
        return FIELD;
    }

    static PrecipitationType typeAt(int dimensionId, double x, double z) {
        if (!isActive(dimensionId)) return PrecipitationType.RAIN;
        return FIELD.typeAt(x, z);
    }

    public static PrecipitationType typeAt(World world, double x, double z) {
        if (!isActive(world)) return PrecipitationType.RAIN;
        if (climateWorld != world) {
            climateWorld = world;
            climateProvider = new ClimateProvider(
                new WorldClimateSource(world),
                Config.climateConfig(),
                new SeasonClock(Config.climateDaysPerSeason),
                Config.climateMode());
            TYPE_CACHE.clear();
        }
        long key = (((long) (int) Math.floor(x)) << 32) ^ (int) Math.floor(z);
        PrecipitationType cached = TYPE_CACHE.get(key);
        if (cached != null) return cached;
        PrecipitationType type = PrecipitationType
            .fromTemperature(climateProvider.sample(x, z, world.getTotalWorldTime()).normalizedTemperature);
        if (TYPE_CACHE.size() < 8192) TYPE_CACHE.put(key, type);
        return type;
    }

    private static SyncedStorm lerp(SyncedStorm from, SyncedStorm to, double alpha) {
        double t = Math.max(0.0D, Math.min(1.0D, alpha));
        return new SyncedStorm(
            to.id,
            from.x + (to.x - from.x) * t,
            from.z + (to.z - from.z) * t,
            from.radius + (to.radius - from.radius) * t,
            (float) (from.intensity + (to.intensity - from.intensity) * t),
            to.precipitationType);
    }
}
