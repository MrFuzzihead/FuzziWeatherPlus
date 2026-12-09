package com.mrfuzzihead.fuzziweatherplus.weather;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.common.DimensionManager;

import com.mrfuzzihead.fuzziweatherplus.CommonProxy;
import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.network.MessageDebugWeather;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerChangedDimensionEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Development-only localized weather probe.
 *
 * <p>
 * This is not the production weather system. It exists to answer one question before the real simulation is
 * written: <b>if the server says "it is raining here but not there", what breaks?</b> It creates one or more
 * circular rain blobs, drives the vanilla {@code isRaining}/{@code rainingStrength} flags from them, and exposes
 * a command so the behaviour can be inspected in a normal world.
 * </p>
 *
 * <p>
 * Two modes are deliberately supported:
 * </p>
 * <ul>
 * <li>{@code player-local} (default): the global flag is true only while a player is inside a blob. This is the
 * realistic probe: walk out of the blob and the world state should become dry.</li>
 * <li>{@code global} (debug/test only): the global flag follows the blob regardless of player position. This is
 * what the headless game test uses, because a dedicated test server has no players.</li>
 * </ul>
 *
 * <p>
 * The probe does not touch positional vanilla queries yet. That is intentional: the first run should show the
 * global-flag behaviour in isolation, then the positional patches can be added and compared.
 * </p>
 */
public final class DebugWeather {

    public static final DebugWeather INSTANCE = new DebugWeather();

    private static final float RAIN_THRESHOLD = 0.2F;
    private static final float LOCAL_PRECIP_THRESHOLD = 0.05F;
    private static final float STRENGTH_STEP = 0.01F;
    private static final long DEFAULT_DURATION_TICKS = 20L * 60L * 10L;

    private static final List<Blob> BLOBS = new ArrayList<Blob>();
    private static final Map<Integer, SavedWeather> SAVED = new HashMap<Integer, SavedWeather>();
    private static final Map<Integer, Long> CLEAR_UNTIL = new HashMap<Integer, Long>();

    /** Unsynchronised fast path for the hot positional-truth call sites. */
    private static volatile boolean anyActive;

    private DebugWeather() {}

    /**
     * Starts a debug rain blob in {@code world}.
     *
     * @param world       server world
     * @param x           blob center X
     * @param z           blob center Z
     * @param radius      horizontal radius in blocks
     * @param intensity   target rain strength, clamped to {@code [0, 1]}
     * @param forceGlobal use the blob intensity even when no player is inside (test mode)
     */
    public static void start(World world, double x, double z, double radius, float intensity, boolean forceGlobal) {
        start(world, x, z, radius, intensity, forceGlobal, false, DEFAULT_DURATION_TICKS);
    }

    public static void start(World world, double x, double z, double radius, float intensity, boolean forceGlobal,
        boolean thunder) {
        start(world, x, z, radius, intensity, forceGlobal, thunder, DEFAULT_DURATION_TICKS);
    }

    public static synchronized void start(World world, double x, double z, double radius, float intensity,
        boolean forceGlobal, boolean thunder, long durationTicks) {
        if (world == null || world.isRemote) return;
        saveVanilla(world);
        CLEAR_UNTIL.remove(world.provider.dimensionId);
        anyActive = true;
        Blob blob = new Blob(
            world.provider.dimensionId,
            x,
            z,
            Math.max(1.0D, radius),
            MathHelper.clamp_float(intensity, 0.0F, 1.0F),
            world.getTotalWorldTime() + Math.max(1L, durationTicks),
            forceGlobal,
            thunder);
        BLOBS.add(blob);
        sendAdd(world, blob);
    }

    /** Clears existing weather and creates a very large global blob for an unpositioned writer. */
    public static synchronized void startGlobal(World world, float intensity, boolean thunder, long durationTicks) {
        if (world == null || world.isRemote) return;
        clear(world);
        start(world, 0.0D, 0.0D, Math.max(512.0D, Config.globalWriterRadius), intensity, true, thunder, durationTicks);
    }

    /** Clears localized weather in a dimension without restoring the pre-probe vanilla state. */
    public static void clear(World world) {
        clear(world, 0L);
    }

    /**
     * Clears localized weather and suppresses new weather for {@code suppressTicks}. A later explicit weather
     * command overrides the suppression.
     */
    public static synchronized void clear(World world, long suppressTicks) {
        if (world == null || world.isRemote) return;
        int dimension = world.provider.dimensionId;
        if (suppressTicks > 0L) {
            CLEAR_UNTIL.put(dimension, world.getTotalWorldTime() + suppressTicks);
        } else {
            CLEAR_UNTIL.remove(dimension);
        }
        Iterator<Blob> iterator = BLOBS.iterator();
        while (iterator.hasNext()) {
            if (iterator.next().dimension == dimension) iterator.remove();
        }
        anyActive = !BLOBS.isEmpty();
        SAVED.remove(dimension);

        WeatherWriteBridge.beginInternal();
        try {
            WorldInfo info = world.getWorldInfo();
            info.setRainTime(0);
            info.setThunderTime(0);
            info.setRaining(false);
            info.setThundering(false);
            world.prevRainingStrength = world.rainingStrength;
            world.rainingStrength = 0.0F;
            world.prevThunderingStrength = world.thunderingStrength;
            world.thunderingStrength = 0.0F;
        } finally {
            WeatherWriteBridge.endInternal();
        }
        sendClear(world);
    }

    public static synchronized void clearAround(World world, double x, double z, double radius) {
        if (world == null || world.isRemote) return;
        int dimension = world.provider.dimensionId;
        double radiusSq = Math.max(1.0D, radius) * Math.max(1.0D, radius);
        Iterator<Blob> iterator = BLOBS.iterator();
        while (iterator.hasNext()) {
            Blob blob = iterator.next();
            if (blob.dimension != dimension) continue;
            double dx = blob.x - x;
            double dz = blob.z - z;
            if (dx * dx + dz * dz <= radiusSq) iterator.remove();
        }
        anyActive = !BLOBS.isEmpty();
        if (BLOBS.isEmpty()) {
            clear(world);
        } else {
            resync(world);
        }
    }

    public static synchronized void setThunderAll(World world, boolean thunder) {
        if (world == null || world.isRemote) return;
        int dimension = world.provider.dimensionId;
        boolean changed = false;
        for (Blob blob : BLOBS) {
            if (blob.dimension == dimension && blob.thunder != thunder) {
                blob.thunder = thunder;
                changed = true;
            }
        }
        if (changed) resync(world);
    }

    public static synchronized void setThunderAround(World world, double x, double z, double radius, boolean thunder) {
        if (world == null || world.isRemote) return;
        int dimension = world.provider.dimensionId;
        double radiusSq = Math.max(1.0D, radius) * Math.max(1.0D, radius);
        boolean changed = false;
        for (Blob blob : BLOBS) {
            if (blob.dimension != dimension) continue;
            double dx = blob.x - x;
            double dz = blob.z - z;
            if (dx * dx + dz * dz <= radiusSq && blob.thunder != thunder) {
                blob.thunder = thunder;
                changed = true;
            }
        }
        if (changed) resync(world);
    }

    /**
     * Removes every debug blob in {@code world} and restores the vanilla weather state that was saved when the
     * first blob started.
     */
    public static synchronized void stop(World world) {
        if (world == null || world.isRemote) return;
        int dimension = world.provider.dimensionId;
        Iterator<Blob> iterator = BLOBS.iterator();
        while (iterator.hasNext()) {
            if (iterator.next().dimension == dimension) iterator.remove();
        }
        anyActive = !BLOBS.isEmpty();
        restoreVanilla(world);
        sendClear(world);
    }

    /**
     * Removes every debug blob in every dimension and restores the saved weather state. Used on server shutdown
     * and by the game test cleanup.
     */
    public static synchronized void stopAll() {
        BLOBS.clear();
        CLEAR_UNTIL.clear();
        anyActive = false;
        for (Integer dimension : new ArrayList<Integer>(SAVED.keySet())) {
            World world = DimensionManager.getWorld(dimension);
            if (world != null) restoreVanilla(world);
        }
        SAVED.clear();
    }

    /**
     * @return the local blob intensity at {@code x,z} in {@code world}, before any smoothing
     */
    public static synchronized float intensityAt(World world, double x, double z) {
        if (world == null || world.isRemote) return 0.0F;
        long now = world.getTotalWorldTime();
        float intensity = 0.0F;
        for (Blob blob : BLOBS) {
            if (blob.dimension == world.provider.dimensionId && now <= blob.expiresAt && blob.contains(x, z)) {
                intensity = Math.max(intensity, blob.intensity);
            }
        }
        return intensity;
    }

    public static synchronized boolean isThunderingAt(World world, double x, double z) {
        return thunderStrengthAt(world, x, z) >= 1.0F;
    }

    public static synchronized float thunderStrengthAt(World world, double x, double z) {
        if (world == null || world.isRemote) return 0.0F;
        long now = world.getTotalWorldTime();
        for (Blob blob : BLOBS) {
            if (blob.dimension == world.provider.dimensionId && now <= blob.expiresAt
                && blob.thunder
                && blob.contains(x, z)) {
                return 1.0F;
            }
        }
        return 0.0F;
    }

    /**
     * @return true when at least one unexpired debug blob exists in {@code world}
     */
    public static boolean isActive(World world) {
        return anyActive && isActiveLocked(world);
    }

    public static synchronized boolean isSuppressed(World world) {
        if (world == null || world.isRemote) return false;
        Long until = CLEAR_UNTIL.get(world.provider.dimensionId);
        if (until == null) return false;
        if (world.getTotalWorldTime() <= until) return true;
        CLEAR_UNTIL.remove(world.provider.dimensionId);
        return false;
    }

    private static synchronized boolean isActiveLocked(World world) {
        if (world == null || world.isRemote) return false;
        int dimension = world.provider.dimensionId;
        long now = world.getTotalWorldTime();
        for (Blob blob : BLOBS) {
            if (blob.dimension == dimension && now <= blob.expiresAt) return true;
        }
        return false;
    }

    /**
     * @return true when the local field at {@code x,z} is strong enough to count as precipitation
     */
    public static boolean isPrecipitatingAt(World world, double x, double z) {
        return anyActive && isPrecipitatingAtLocked(world, x, z);
    }

    private static synchronized boolean isPrecipitatingAtLocked(World world, double x, double z) {
        return isActiveLocked(world) && intensityAt(world, x, z) >= LOCAL_PRECIP_THRESHOLD;
    }

    /**
     * @return a human-readable status line for the command and diagnostics
     */
    public static synchronized String status(World world) {
        if (world == null) return "no world";
        int dimension = world.provider.dimensionId;
        int count = 0;
        float maxIntensity = 0.0F;
        for (Blob blob : BLOBS) {
            if (blob.dimension == dimension) {
                count++;
                maxIntensity = Math.max(maxIntensity, blob.intensity);
            }
        }
        WorldInfo info = world.getWorldInfo();
        return "debug rain: blobs=" + count
            + " maxIntensity="
            + maxIntensity
            + " raining="
            + info.isRaining()
            + " strength="
            + world.rainingStrength
            + " thundering="
            + info.isThundering()
            + " thunderStrength="
            + world.thunderingStrength
            + " clearUntil="
            + CLEAR_UNTIL.get(dimension)
            + " (threshold="
            + RAIN_THRESHOLD
            + ")";
    }

    /** Synchronized global-state reads for the cross-thread game test. */
    public static synchronized boolean isGlobalRaining(World world) {
        return world != null && world.isRaining();
    }

    public static synchronized boolean isGlobalThundering(World world) {
        return world != null && world.isThundering();
    }

    /**
     * Server world tick. Keeps the debug blobs alive and drives the vanilla rain fields.
     */
    @SubscribeEvent
    public void onPlayerLogin(PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP) syncTo((EntityPlayerMP) event.player);
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerChangedDimensionEvent event) {
        if (event.player instanceof EntityPlayerMP) syncTo((EntityPlayerMP) event.player);
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        World world = event.world;
        if (world == null || world.isRemote) return;
        tick(world);
    }

    private static synchronized void tick(World world) {
        if (!Config.isLocalizedWeatherEnabled()) {
            stopAll();
            return;
        }

        int dimension = world.provider.dimensionId;
        boolean anyBlob = false;
        float maxIntensity = 0.0F;
        boolean anyThunder = false;

        Iterator<Blob> iterator = BLOBS.iterator();
        while (iterator.hasNext()) {
            Blob blob = iterator.next();
            if (blob.dimension != dimension) continue;
            if (world.getTotalWorldTime() > blob.expiresAt) {
                iterator.remove();
                continue;
            }
            anyBlob = true;
            maxIntensity = Math.max(maxIntensity, blob.intensity);
            anyThunder |= blob.thunder;
        }

        if (!anyBlob) {
            if (isSuppressed(world)) {
                enforceDry(world);
                return;
            }
            if (SAVED.containsKey(dimension)) {
                restoreVanilla(world);
                sendClear(world);
            }
            anyActive = !BLOBS.isEmpty();
            return;
        }

        float localIntensity = 0.0F;
        boolean localThunder = false;
        boolean forceGlobal = false;
        for (Blob blob : BLOBS) {
            if (blob.dimension != dimension) continue;
            if (blob.forceGlobal) forceGlobal = true;
            for (EntityPlayer player : world.playerEntities) {
                if (blob.contains(player.posX, player.posZ)) {
                    localIntensity = Math.max(localIntensity, blob.intensity);
                    localThunder |= blob.thunder;
                }
            }
        }

        boolean anySystem = Config.isProjectionAnySystem();
        float target = forceGlobal || anySystem ? maxIntensity : localIntensity;
        boolean thunder = forceGlobal || anySystem ? anyThunder : localThunder;
        WorldInfo info = world.getWorldInfo();

        WeatherWriteBridge.beginInternal();
        try {
            // Keep vanilla from toggling its own rain state underneath the probe.
            info.setRainTime(1000000);
            info.setThunderTime(1000000);
            info.setThundering(thunder);
            info.setRaining(target > RAIN_THRESHOLD);

            world.prevRainingStrength = world.rainingStrength;
            world.rainingStrength = approach(world.rainingStrength, target);
            world.prevThunderingStrength = world.thunderingStrength;
            world.thunderingStrength = approach(world.thunderingStrength, thunder ? 1.0F : 0.0F);
        } finally {
            WeatherWriteBridge.endInternal();
        }
    }

    private static void enforceDry(World world) {
        WeatherWriteBridge.beginInternal();
        try {
            WorldInfo info = world.getWorldInfo();
            info.setRainTime(0);
            info.setThunderTime(0);
            info.setRaining(false);
            info.setThundering(false);
            world.prevRainingStrength = world.rainingStrength;
            world.rainingStrength = 0.0F;
            world.prevThunderingStrength = world.thunderingStrength;
            world.thunderingStrength = 0.0F;
        } finally {
            WeatherWriteBridge.endInternal();
        }
    }

    private static void resync(World world) {
        sendClear(world);
        for (Blob blob : BLOBS) {
            if (blob.dimension == world.provider.dimensionId) sendAdd(world, blob);
        }
    }

    private static void sendAdd(World world, Blob blob) {
        if (CommonProxy.NETWORK == null) return;
        MessageDebugWeather message = new MessageDebugWeather(
            MessageDebugWeather.ADD,
            blob.dimension,
            blob.x,
            blob.z,
            Math.sqrt(blob.radiusSq),
            blob.intensity,
            blob.forceGlobal,
            blob.thunder);
        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP) {
                CommonProxy.NETWORK.sendTo(message, (EntityPlayerMP) player);
            }
        }
    }

    private static void sendClear(World world) {
        if (CommonProxy.NETWORK == null) return;
        MessageDebugWeather message = new MessageDebugWeather(
            MessageDebugWeather.CLEAR,
            world.provider.dimensionId,
            0.0D,
            0.0D,
            0.0D,
            0.0F,
            false,
            false);
        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP) {
                CommonProxy.NETWORK.sendTo(message, (EntityPlayerMP) player);
            }
        }
    }

    private static void syncTo(EntityPlayerMP player) {
        if (CommonProxy.NETWORK == null) return;
        // Clear every dimension first; the client may still hold blobs from the previous one.
        CommonProxy.NETWORK.sendTo(
            new MessageDebugWeather(MessageDebugWeather.CLEAR, Integer.MIN_VALUE, 0.0D, 0.0D, 0.0D, 0.0F, false, false),
            player);
        int dimension = player.worldObj.provider.dimensionId;
        for (Blob blob : BLOBS) {
            if (blob.dimension == dimension) {
                CommonProxy.NETWORK.sendTo(
                    new MessageDebugWeather(
                        MessageDebugWeather.ADD,
                        blob.dimension,
                        blob.x,
                        blob.z,
                        Math.sqrt(blob.radiusSq),
                        blob.intensity,
                        blob.forceGlobal,
                        blob.thunder),
                    player);
            }
        }
    }

    private static float approach(float current, float target) {
        if (current < target) return Math.min(target, current + STRENGTH_STEP);
        if (current > target) return Math.max(target, current - STRENGTH_STEP);
        return current;
    }

    private static void saveVanilla(World world) {
        int dimension = world.provider.dimensionId;
        if (SAVED.containsKey(dimension)) return;
        WorldInfo info = world.getWorldInfo();
        SAVED.put(
            dimension,
            new SavedWeather(
                info.isRaining(),
                info.getRainTime(),
                info.isThundering(),
                info.getThunderTime(),
                world.rainingStrength,
                world.prevRainingStrength,
                world.thunderingStrength,
                world.prevThunderingStrength));
    }

    private static void restoreVanilla(World world) {
        int dimension = world.provider.dimensionId;
        SavedWeather saved = SAVED.remove(dimension);
        if (saved == null) return;

        WorldInfo info = world.getWorldInfo();
        WeatherWriteBridge.beginInternal();
        try {
            info.setRaining(saved.raining);
            info.setRainTime(saved.rainTime);
            info.setThundering(saved.thundering);
            info.setThunderTime(saved.thunderTime);
            world.rainingStrength = saved.rainingStrength;
            world.prevRainingStrength = saved.prevRainingStrength;
            world.thunderingStrength = saved.thunderingStrength;
            world.prevThunderingStrength = saved.prevThunderingStrength;
        } finally {
            WeatherWriteBridge.endInternal();
        }
    }

    private static final class Blob {

        private final int dimension;
        private final double x;
        private final double z;
        private final double radiusSq;
        private final float intensity;
        private final long expiresAt;
        private final boolean forceGlobal;
        private boolean thunder;

        private Blob(int dimension, double x, double z, double radius, float intensity, long expiresAt,
            boolean forceGlobal, boolean thunder) {
            this.dimension = dimension;
            this.x = x;
            this.z = z;
            this.radiusSq = radius * radius;
            this.intensity = intensity;
            this.expiresAt = expiresAt;
            this.forceGlobal = forceGlobal;
            this.thunder = thunder;
        }

        private boolean contains(double otherX, double otherZ) {
            double dx = otherX - this.x;
            double dz = otherZ - this.z;
            return dx * dx + dz * dz <= this.radiusSq;
        }
    }

    private static final class SavedWeather {

        private final boolean raining;
        private final int rainTime;
        private final boolean thundering;
        private final int thunderTime;
        private final float rainingStrength;
        private final float prevRainingStrength;
        private final float thunderingStrength;
        private final float prevThunderingStrength;

        private SavedWeather(boolean raining, int rainTime, boolean thundering, int thunderTime, float rainingStrength,
            float prevRainingStrength, float thunderingStrength, float prevThunderingStrength) {
            this.raining = raining;
            this.rainTime = rainTime;
            this.thundering = thundering;
            this.thunderTime = thunderTime;
            this.rainingStrength = rainingStrength;
            this.prevRainingStrength = prevRainingStrength;
            this.thunderingStrength = thunderingStrength;
            this.prevThunderingStrength = prevThunderingStrength;
        }
    }
}
