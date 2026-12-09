package com.mrfuzzihead.fuzziweatherplus.gametest;

import java.util.Arrays;

import net.minecraft.world.WorldServer;

import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;

/** Exercises the prototype WorldServer adapter without enabling the global runtime config. */
public final class ServerRuntimeGameTests {

    private static final String FAIL = "[FWP-GAMETEST] FAIL ";
    private static final String PASS = "[FWP-GAMETEST] ok   ";

    private ServerRuntimeGameTests() {}

    public static int[] run(WorldServer world) {
        int[] totals = new int[] { 0, 0 };
        ServerWeatherRuntime runtime = new ServerWeatherRuntime(world);
        runtime.simulation()
            .spawnStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        runtime.simulation()
            .tickSeconds(400.0D);
        runtime.tick(Arrays.asList(new WeatherObserver(0.0D, 0.0D)));

        check(
            "server runtime projects local rain to the global flag",
            world.getWorldInfo()
                .isRaining(),
            totals);
        check("server runtime sets a positive global rain strength", world.rainingStrength > 0.0F, totals);
        check("server runtime exposes a local field sample", runtime.intensityAt(0.0D, 0.0D) > 0.0F, totals);

        runtime.shutdown();

        check(
            "server runtime shutdown clears the global flag",
            !world.getWorldInfo()
                .isRaining(),
            totals);
        check("server runtime shutdown clears global strength", world.rainingStrength <= 0.0F, totals);
        return totals;
    }

    private static void check(String description, boolean condition, int[] totals) {
        totals[1]++;
        if (condition) {
            System.out.println(PASS + description);
        } else {
            totals[0]++;
            System.out.println(FAIL + description);
        }
    }
}
