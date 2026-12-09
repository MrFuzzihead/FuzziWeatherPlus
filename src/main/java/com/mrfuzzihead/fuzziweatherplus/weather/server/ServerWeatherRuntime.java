package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldInfo;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherWriteBridge;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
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
 * debug probe remains available. Persistence and client sync are not part of this slice yet.
 * </p>
 */
public final class ServerWeatherRuntime {

    private final WorldServer world;
    private final WeatherSimulation simulation;

    public ServerWeatherRuntime(WorldServer world) {
        this.world = world;
        SimulationConfig config = Config.simulationConfig();
        long seed = world.getSeed() ^ (0x9E3779B97F4A7C15L * (world.provider.dimensionId + 1L));
        this.simulation = new WeatherSimulation(seed, config, new WorldStormEnvironment(world));
    }

    public void tick() {
        tick(observersFromPlayers());
    }

    /** Test/manual entry point: run one server tick with explicit observer positions. */
    public void tick(List<WeatherObserver> observers) {
        simulation.tick(1, observers);
        TruthMode mode = Config.isProjectionAnySystem() ? TruthMode.ANY_ACTIVE_SYSTEM
            : TruthMode.ANY_ACTIVE_NEAR_OBSERVER;
        TruthSnapshot truth = WeatherTruthProjection.project(simulation.field(), observers, mode);
        apply(truth);
    }

    private List<WeatherObserver> observersFromPlayers() {
        List<WeatherObserver> observers = new ArrayList<WeatherObserver>();
        for (EntityPlayer player : world.playerEntities) {
            observers.add(new WeatherObserver(player.posX, player.posZ));
        }
        return observers;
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

    public float intensityAt(double x, double z) {
        return (float) simulation.field()
            .sample(x, z).intensity;
    }

    /** Stops the prototype runtime and leaves the world dry. */
    public void shutdown() {
        simulation.clear();
        apply(new TruthSnapshot(false, false, 0.0D, 0.0D, -1L));
    }
}
