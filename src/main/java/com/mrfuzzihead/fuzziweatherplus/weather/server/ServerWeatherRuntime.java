package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldInfo;

import com.mrfuzzihead.fuzziweatherplus.CommonProxy;
import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField;
import com.mrfuzzihead.fuzziweatherplus.climate.SeasonClock;
import com.mrfuzzihead.fuzziweatherplus.climate.SinusoidalWindSource;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherWriteBridge;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.ClimateStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TruthMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TruthSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherField;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherTruthProjection;

/**
 * Prototype server adapter for one dimension.
 *
 * <p>
 * It reads real player positions, ticks the headless simulation with interest management, and projects the local
 * field onto the global vanilla rain state. It is gated by {@code Config.enableSimulationRuntime} while the older
 * debug probe remains available. Persistence and client sync are wired; the client sync is a compact snapshot packet.
 * </p>
 */
public final class ServerWeatherRuntime {

    private static final int SAVE_INTERVAL_TICKS = 200;
    private static final int SAVE_INTERVAL_MASK = SAVE_INTERVAL_TICKS - 1;
    private static final int SYNC_INTERVAL_TICKS = 10;

    private final WorldServer world;
    private final ClimateStormEnvironment environment;
    private final WeatherSimulation simulation;
    private final WeatherSavedData savedData;
    private final List<WeatherObserver> observerBuffer = new ArrayList<WeatherObserver>();
    private int ticksSinceSave;
    private int ticksSinceSync;
    private long lastTickNanos;

    public ServerWeatherRuntime(WorldServer world) {
        this(world, null);
    }

    public ServerWeatherRuntime(WorldServer world, WeatherSavedData savedData) {
        this.world = world;
        this.savedData = savedData;
        SimulationConfig config = Config.simulationConfig();
        ClimateConfig climateConfig = Config.climateConfig();
        ColdPoolField coldPools = new ColdPoolField();
        ClimateProvider climateProvider = new ClimateProvider(
            new WorldClimateSource(world),
            climateConfig,
            new SeasonClock(climateConfig.daysPerSeason()),
            new SinusoidalWindSource(),
            null,
            null,
            null,
            null,
            Config.climateMode(),
            coldPools);
        long seed = world.getSeed() ^ (0x9E3779B97F4A7C15L * (world.provider.dimensionId + 1L));
        this.environment = new ClimateStormEnvironment(
            climateProvider,
            new SinusoidalWindSource(),
            new ClimateStormEnvironment.WorldTimeSupplier() {

                @Override
                public long nowTicks() {
                    return world.getTotalWorldTime();
                }
            });
        this.simulation = new WeatherSimulation(seed, config, environment, coldPools);
        if (savedData != null && savedData.snapshot() != null) {
            try {
                simulation.restore(savedData.snapshot());
            } catch (RuntimeException e) {
                FuzziWeatherPlus.LOG.warn(
                    "Could not restore weather runtime for dimension {}; starting dry",
                    world.provider.dimensionId,
                    e);
            }
        }
    }

    public void tick() {
        tick(observersFromPlayers());
    }

    /** Test/manual entry point: run one server tick with explicit observer positions. */
    public void tick(List<WeatherObserver> observers) {
        long tickStart = System.nanoTime();
        simulation.tick(1, observers);
        TruthMode mode = Config.isProjectionAnySystem() ? TruthMode.ANY_ACTIVE_SYSTEM
            : TruthMode.ANY_ACTIVE_NEAR_OBSERVER;
        TruthSnapshot truth = WeatherTruthProjection.project(simulation.field(), observers, mode);
        apply(truth);
        lastTickNanos = System.nanoTime() - tickStart;
        if (savedData != null && (++ticksSinceSave & SAVE_INTERVAL_MASK) == 0) {
            save();
        }
        if (++ticksSinceSync >= SYNC_INTERVAL_TICKS) {
            ticksSinceSync = 0;
            syncClients();
        }
    }

    private void syncClients() {
        if (CommonProxy.NETWORK == null || world.playerEntities.isEmpty()) return;
        List<SyncedStorm> storms = new ArrayList<SyncedStorm>();
        for (Storm storm : simulation.field()
            .storms()) {
            if (!storm.active()) continue;
            storms.add(
                new SyncedStorm(
                    storm.id(),
                    storm.x(),
                    storm.z(),
                    storm.radiusMeters(),
                    (float) storm.intensity(),
                    storm.precipitationType()));
        }
        MessageWeatherSync message = new MessageWeatherSync(
            MessageWeatherSync.SNAPSHOT,
            world.provider.dimensionId,
            (float) simulation.config()
                .coreFraction(),
            storms);
        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP) {
                CommonProxy.NETWORK.sendTo(message, (EntityPlayerMP) player);
            }
        }
    }

    private void clearClients() {
        if (CommonProxy.NETWORK == null || world.playerEntities.isEmpty()) return;
        MessageWeatherSync message = new MessageWeatherSync(
            MessageWeatherSync.CLEAR,
            world.provider.dimensionId,
            0.0F,
            new ArrayList<SyncedStorm>());
        for (EntityPlayer player : world.playerEntities) {
            if (player instanceof EntityPlayerMP) {
                CommonProxy.NETWORK.sendTo(message, (EntityPlayerMP) player);
            }
        }
    }

    private List<WeatherObserver> observersFromPlayers() {
        observerBuffer.clear();
        for (EntityPlayer player : world.playerEntities) {
            observerBuffer.add(new WeatherObserver(player.posX, player.posZ));
        }
        return observerBuffer;
    }

    private void apply(TruthSnapshot truth) {
        WeatherWriteBridge.beginInternal();
        try {
            WorldInfo info = world.getWorldInfo();
            info.setRainTime(0);
            info.setThunderTime(0);
            info.setRaining(truth.raining);
            info.setThundering(truth.thundering);
            world.prevRainingStrength = world.rainingStrength;
            world.rainingStrength = (float) truth.rainStrength;
            world.prevThunderingStrength = world.thunderingStrength;
            world.thunderingStrength = (float) truth.thunderStrength;
        } finally {
            WeatherWriteBridge.endInternal();
        }
    }

    public WeatherField field() {
        return simulation.field();
    }

    public WeatherSimulation simulation() {
        return simulation;
    }

    public boolean hasActiveWeather() {
        return !simulation.field()
            .isEmpty();
    }

    public String status() {
        StringBuilder builder = new StringBuilder("simulation t=");
        builder.append(Math.round(simulation.timeSeconds()))
            .append("s storms=")
            .append(
                simulation.field()
                    .size())
            .append(" climate=")
            .append(Config.climateMode())
            .append(" step=")
            .append(
                simulation.config()
                    .secondsPerTick())
            .append("s/tick last=")
            .append(lastTickNanos / 1_000_000.0D)
            .append("ms");
        for (Storm storm : simulation.field()
            .storms()) {
            builder.append("\n  #")
                .append(storm.id())
                .append(" ")
                .append(Math.round(storm.x()))
                .append(",")
                .append(Math.round(storm.z()))
                .append(" r=")
                .append(Math.round(storm.radiusMeters()))
                .append(" i=")
                .append(Math.round(storm.intensity() * 100.0D) / 100.0D)
                .append(" ")
                .append(storm.precipitationType())
                .append(" ")
                .append(storm.stage());
        }
        return builder.toString();
    }

    public String localStatus(double x, double z) {
        return "local field at " + Math
            .round(x) + "," + Math.round(z) + " = " + intensityAt(x, z) + " (" + precipitationTypeAt(x, z) + ")";
    }

    public float intensityAt(double x, double z) {
        return (float) simulation.field()
            .intensityAt(x, z);
    }

    public ClimateSample climateAt(double x, double z) {
        return environment.climateAt(x, z);
    }

    public PrecipitationType precipitationTypeAt(double x, double z) {
        // Per-column type: a storm centre may be in a warm biome while its cold-biome edge still snows.
        return PrecipitationType.fromTemperature(environment.temperatureAt(x, z, simulation.timeSeconds()));
    }

    /** Saves the current snapshot. The NBT write is deferred to the normal MapStorage/world save. */
    /** Debug/test helper: create an immediately visible storm at a position. */
    public Storm spawnTestStorm(StormMode mode, double x, double z) {
        return simulation.spawnMatureStorm(mode, x, z);
    }

    public void clearWeather() {
        simulation.clear();
        clearClients();
        apply(new TruthSnapshot(false, false, 0.0D, 0.0D, -1L));
    }

    public void save() {
        if (savedData != null) {
            savedData.setSnapshot(simulation.snapshot());
        }
    }

    /** Saves and stops the prototype runtime, leaving the world dry. */
    public void shutdown() {
        save();
        clearClients();
        simulation.clear();
        apply(new TruthSnapshot(false, false, 0.0D, 0.0D, -1L));
    }
}
