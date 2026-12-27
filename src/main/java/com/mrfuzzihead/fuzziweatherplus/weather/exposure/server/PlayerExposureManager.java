package com.mrfuzzihead.fuzziweatherplus.weather.exposure.server;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.BiomeGenBase;

import com.mrfuzzihead.fuzziweatherplus.CommonProxy;
import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.network.MessageExposureSync;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherTruth;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureInput;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureModel;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureState;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterSample;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Server-authoritative per-player wetness/chill state, effects and client sync. */
public final class PlayerExposureManager {

    public static final PlayerExposureManager INSTANCE = new PlayerExposureManager();

    private static final double TICK_SECONDS = 0.05D;
    private final Map<String, PlayerExposureData> players = new HashMap<String, PlayerExposureData>();

    private PlayerExposureManager() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.world == null || event.world.isRemote) return;
        if (!(event.world instanceof WorldServer)) return;
        WorldServer world = (WorldServer) event.world;
        ExposureConfig config = Config.exposureConfig();
        if (!Config.enableExposure || !Config.isLocalizedWeatherEnabled()) {
            clearWorld(world, true);
            return;
        }
        tickWorld(world, world.getTotalWorldTime(), config);
    }

    private void tickWorld(WorldServer world, long tick, ExposureConfig config) {
        if (world.playerEntities.isEmpty()) {
            removeStaleWorld(world.provider.dimensionId);
            return;
        }

        List<EntityPlayer> ordered = new ArrayList<EntityPlayer>(world.playerEntities);
        ordered.sort(new Comparator<EntityPlayer>() {

            @Override
            public int compare(EntityPlayer left, EntityPlayer right) {
                return key(left).compareTo(key(right));
            }
        });

        int[] scanBudget = new int[] { Math.max(1, config.getMaxSamplingScansPerTick()) };
        for (EntityPlayer player : ordered) {
            if (!(player instanceof EntityPlayerMP)) continue;
            tickPlayer(world, player, tick, config, scanBudget, false);
        }
    }

    private ExposureReading tickPlayer(WorldServer world, EntityPlayer player, long tick, ExposureConfig config,
        int[] scanBudget, boolean forceSample) {
        String key = key(player);
        PlayerExposureData data = players.get(key);
        if (data == null) {
            data = new PlayerExposureData(world.provider.dimensionId);
            players.put(key, data);
        }
        if (forceSample) data.testProbe = true;
        if (data.dimension != world.provider.dimensionId) {
            ExposureEffectApplier.removeMovement(player);
            data.reset(world.provider.dimensionId);
        }

        boolean moved = !Double.isNaN(data.lastX)
            && (Math.abs(player.posX - data.lastX) > 1.0D || Math.abs(player.posZ - data.lastZ) > 1.0D
                || Math.abs(player.posY - data.lastY) > 1.0D);
        boolean sampleDue = forceSample || data.input == null
            || data.lastSampleTick == Long.MIN_VALUE
            || tick - data.lastSampleTick >= config.getSampleIntervalTicks()
            || moved;
        if (sampleDue && scanBudget[0] > 0) {
            scanBudget[0]--;
            data.sample(world, player, config);
            data.lastSampleTick = tick;
            data.lastX = player.posX;
            data.lastY = player.posY;
            data.lastZ = player.posZ;
        }

        ExposureInput input = data.input == null ? neutralInput(world, player) : data.input;
        data.reading = ExposureModel.step(data.state, input, config, TICK_SECONDS);
        data.state = data.reading.getState();

        boolean effectsAllowed = config.isEffectsEnabled() && !player.isDead
            && !player.capabilities.isCreativeMode
            && !player.capabilities.disableDamage;
        ExposureEffectApplier.applyMovement(player, effectsAllowed ? data.reading.getMovementPenalty01() : 0.0D);

        if (data.lastSyncTick == Long.MIN_VALUE || tick - data.lastSyncTick >= config.getSyncIntervalTicks()) {
            sync(player, world, data, config);
            data.lastSyncTick = tick;
        }
        return data.reading;
    }

    /** Test seam used by server game tests; does not add the probe player to the world player list. */
    public static ExposureReading tickPlayerForTest(WorldServer world, EntityPlayer player, long tick,
        ExposureConfig config) {
        if (world == null || player == null) return null;
        ExposureConfig cfg = config == null ? Config.exposureConfig() : config;
        return INSTANCE.tickPlayer(world, player, tick, cfg, new int[] { 1 }, true);
    }

    private ExposureInput neutralInput(WorldServer world, EntityPlayer player) {
        ShelterSample shelter = WorldShelterSampler
            .sample(world, player.posX, player.posY, player.posZ, Config.exposureConfig());
        return ExposureInput.of(
            fallbackTemperature(world, player.posX, player.posZ),
            0.0D,
            0.0D,
            PrecipitationType.RAIN,
            shelter,
            WorldShelterSampler.daylight01(world));
    }

    private void sync(EntityPlayer player, WorldServer world, PlayerExposureData data, ExposureConfig config) {
        if (!(player instanceof EntityPlayerMP) || ((EntityPlayerMP) player).playerNetServerHandler == null
            || CommonProxy.NETWORK == null
            || data.reading == null) return;
        data.sequence++;
        boolean precipitating = data.reading.getPrecipitationIntensity01() >= WeatherTruth.PRECIPITATION_THRESHOLD;
        MessageExposureSync message = MessageExposureSync.snapshot(
            world.provider.dimensionId,
            data.sequence,
            data.reading,
            config.isEffectsEnabled(),
            Config.isLocalizedWeatherEnabled(),
            precipitating);
        CommonProxy.NETWORK.sendTo(message, (EntityPlayerMP) player);
    }

    private static ExposureInput buildInput(WorldServer world, EntityPlayer player, ExposureConfig config) {
        double x = player.posX;
        double z = player.posZ;
        float intensity = WeatherTruth.getIntensityAt(world, x, z);
        if (!Float.isFinite(intensity) || intensity < WeatherTruth.PRECIPITATION_THRESHOLD) intensity = 0.0F;
        PrecipitationType type = WeatherTruth.getPrecipitationTypeAt(world, x, z);
        double temperature = fallbackTemperature(world, x, z);
        double windMps = 0.0D;
        ServerWeatherRuntime runtime = WeatherRuntimeManager.runtime(world);
        if (runtime != null) {
            ClimateSample climate = runtime.climateAt(x, z);
            if (climate != null) {
                temperature = climate.temperatureCelsius;
                windMps = Math.hypot(climate.windXMps, climate.windZMps);
            }
        }
        ShelterSample shelter = WorldShelterSampler.sample(world, x, player.posY, z, config);
        return ExposureInput.of(temperature, windMps, intensity, type, shelter, WorldShelterSampler.daylight01(world));
    }

    private static double fallbackTemperature(WorldServer world, double x, double z) {
        BiomeGenBase biome = null;
        try {
            biome = world.getBiomeGenForCoords((int) Math.floor(x), (int) Math.floor(z));
        } catch (RuntimeException ignored) {
            // Unloaded chunk during teardown; use the neutral baseline below.
        }
        if (biome == null) return 15.0D;
        double normalized = Math.max(0.0D, Math.min(1.0D, biome.temperature));
        return Config.climateMinTemperatureCelsius
            + normalized * (Config.climateMaxTemperatureCelsius - Config.climateMinTemperatureCelsius);
    }

    private static String key(EntityPlayer player) {
        return player.getUniqueID() == null ? "name:" + player.getCommandSenderName()
            : player.getUniqueID()
                .toString();
    }

    public static ExposureReading getReading(EntityPlayer player) {
        if (player == null) return null;
        PlayerExposureData data = INSTANCE.players.get(key(player));
        return data == null ? null : data.reading;
    }

    public static ShelterSample getSample(EntityPlayer player) {
        if (player == null) return null;
        PlayerExposureData data = INSTANCE.players.get(key(player));
        return data == null ? null : data.shelter;
    }

    public static int trackedCount(net.minecraft.world.World world) {
        if (world == null) return 0;
        int count = 0;
        int dimension = world.provider.dimensionId;
        for (PlayerExposureData data : INSTANCE.players.values()) {
            if (data.dimension == dimension) count++;
        }
        return count;
    }

    public static boolean clearPlayer(EntityPlayer player, boolean notifyClient) {
        if (player == null) return false;
        String key = key(player);
        PlayerExposureData data = INSTANCE.players.remove(key);
        ExposureEffectApplier.removeMovement(player);
        if (notifyClient && data != null
            && player instanceof EntityPlayerMP
            && CommonProxy.NETWORK != null
            && ((EntityPlayerMP) player).playerNetServerHandler != null) {
            CommonProxy.NETWORK.sendTo(
                MessageExposureSync.clear(player.worldObj.provider.dimensionId, data.sequence + 1),
                (EntityPlayerMP) player);
        }
        return data != null;
    }

    public static int clearWorld(WorldServer world, boolean notifyClient) {
        if (world == null) return 0;
        int cleared = 0;
        List<EntityPlayer> copy = new ArrayList<EntityPlayer>(world.playerEntities);
        for (EntityPlayer player : copy) {
            if (clearPlayer(player, notifyClient)) cleared++;
        }
        removeStaleWorld(world.provider.dimensionId);
        return cleared;
    }

    private static void removeStaleWorld(int dimension) {
        Iterator<Map.Entry<String, PlayerExposureData>> iterator = INSTANCE.players.entrySet()
            .iterator();
        while (iterator.hasNext()) {
            PlayerExposureData data = iterator.next()
                .getValue();
            if (data.dimension == dimension && !data.testProbe) iterator.remove();
        }
    }

    public static void shutdown() {
        MinecraftServer server = MinecraftServer.getServer();
        if (server != null) {
            for (WorldServer world : server.worldServers) {
                if (world == null) continue;
                for (EntityPlayer player : new ArrayList<EntityPlayer>(world.playerEntities)) {
                    ExposureEffectApplier.removeMovement(player);
                }
            }
        }
        INSTANCE.players.clear();
    }

    @SubscribeEvent
    public void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event != null && event.player != null) clearPlayer(event.player, false);
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event != null && event.player != null) clearPlayer(event.player, true);
    }

    @SubscribeEvent
    public void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event != null && event.player != null) clearPlayer(event.player, true);
    }

    private static final class PlayerExposureData {

        private ExposureState state = ExposureState.neutral();
        private ExposureInput input;
        private ExposureReading reading;
        private ShelterSample shelter = ShelterSample.open();
        private int dimension;
        private long lastSampleTick = Long.MIN_VALUE;
        private long lastSyncTick = Long.MIN_VALUE;
        private int sequence;
        private double lastX = Double.NaN;
        private double lastY = Double.NaN;
        private double lastZ = Double.NaN;
        private boolean testProbe;

        private PlayerExposureData(int dimension) {
            this.dimension = dimension;
        }

        private void reset(int dimension) {
            this.state = ExposureState.neutral();
            this.input = null;
            this.reading = null;
            this.shelter = ShelterSample.open();
            this.dimension = dimension;
            this.lastSampleTick = Long.MIN_VALUE;
            this.lastSyncTick = Long.MIN_VALUE;
            this.lastX = Double.NaN;
            this.lastY = Double.NaN;
            this.lastZ = Double.NaN;
        }

        private void sample(WorldServer world, EntityPlayer player, ExposureConfig config) {
            this.input = buildInput(world, player, config);
            this.shelter = this.input.getShelter();
        }
    }
}
