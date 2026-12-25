package com.mrfuzzihead.fuzziweatherplus.command;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;

import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.world.WorldServer;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.climate.TemperatureUnit;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;

public class CommandFuzziWeatherTest {

    @Test
    public void awarenessCommandsAreAvailableToNonOperators() {
        assertEquals(0, new CommandFuzziWeather().getRequiredPermissionLevel());
    }

    @Test
    public void exposureCommandAndTabCompletionAreDiscoverable() {
        CommandFuzziWeather command = new CommandFuzziWeather();
        ICommandSender sender = mock(ICommandSender.class);
        List<String> root = command.addTabCompletionOptions(sender, new String[] { "exp" });
        assertTrue(root != null && root.contains("exposure"));
        List<String> actions = command.addTabCompletionOptions(sender, new String[] { "exposure", "" });
        assertTrue(
            actions != null && actions.contains("status") && actions.contains("sample") && actions.contains("clear"));
        assertTrue(
            command.getCommandUsage(sender)
                .contains("exposure"));
    }

    @Test
    public void weatherTrackAndSupercellSpawnAreDiscoverable() {
        CommandFuzziWeather command = new CommandFuzziWeather();
        ICommandSender sender = mock(ICommandSender.class);
        String usage = command.getCommandUsage(sender);
        assertTrue(usage.contains("weather status|track"));
        assertTrue(usage.contains("TORNADO"));
        List<String> actions = command.addTabCompletionOptions(sender, new String[] { "weather", "" });
        assertTrue(
            actions != null && actions.contains("status") && actions.contains("track") && actions.contains("spawn"));
        List<String> modes = command.addTabCompletionOptions(sender, new String[] { "weather", "spawn", "SUP" });
        assertTrue(modes != null && modes.contains("SUPERCELL"));
        List<String> tornado = command.addTabCompletionOptions(sender, new String[] { "weather", "spawn", "TOR" });
        assertTrue(tornado != null && tornado.contains("TORNADO"));
    }

    @Test
    public void tornadoStatusAndTrackDiagnosticsReportHonestPauseState() {
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStorms(4)
                .maxStepSeconds(1.0D)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.75D));
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        Tornado tornado = simulation.forceTornadoGenesis(parent);
        assertNotNull(tornado);

        String status = CommandFuzziWeather.tornadoStatus(simulation.tornados(), simulation.events());
        assertTrue(status.contains("tornadoes: active=1"));
        assertTrue(status.contains("maxStrength="));
        assertTrue(status.contains("peakEF="));
        assertTrue(status.contains("events=1"));

        String active = CommandFuzziWeather.tornadoDiagnostics(parent, simulation.tornados());
        assertTrue(active.contains("tornado[" + tornado.id() + "]=state="));
        assertTrue(active.contains("strength="));
        assertTrue(active.contains("ef="));
        assertFalse(active.contains("simulated=false"));

        simulation.tickSeconds(1.0D, Collections.<WeatherObserver>emptyList());
        assertFalse(parent.simulated());
        String paused = CommandFuzziWeather.tornadoDiagnostics(parent, simulation.tornados());
        assertTrue(paused.contains("tornado[" + tornado.id() + "]=state="));
        assertTrue(paused.contains("simulated=false"));
    }

    @Test
    public void temperatureFormattingFollowsConfiguredUnit() {
        String oldUnit = Config.climateTemperatureUnit;
        try {
            Config.climateTemperatureUnit = TemperatureUnit.FAHRENHEIT.name();
            assertEquals("32.0°F", CommandFuzziWeather.formatTemperature(0.0D));
            Config.climateTemperatureUnit = TemperatureUnit.CELSIUS.name();
            assertEquals("0.0°C", CommandFuzziWeather.formatTemperature(0.0D));
        } finally {
            Config.climateTemperatureUnit = oldUnit;
        }
    }

    @Test
    public void exposureClearIsOperatorGated() {
        CommandFuzziWeather command = new CommandFuzziWeather();
        ICommandSender sender = mock(ICommandSender.class);
        WorldServer world = mock(WorldServer.class);
        when(sender.getEntityWorld()).thenReturn(world);
        when(sender.canCommandSenderUseCommand(2, "fw")).thenReturn(false);
        try {
            command.processCommand(sender, new String[] { "exposure", "clear" });
            fail("expected permission failure");
        } catch (CommandException expected) {
            // expected
        }
    }

    @Test
    public void debugMutationIsStillOperatorGated() {
        CommandFuzziWeather command = new CommandFuzziWeather();
        ICommandSender sender = mock(ICommandSender.class);
        WorldServer world = mock(WorldServer.class);
        when(sender.getEntityWorld()).thenReturn(world);
        when(sender.canCommandSenderUseCommand(2, "fw")).thenReturn(false);
        try {
            command.processCommand(sender, new String[] { "debug", "rain", "status" });
            fail("expected permission failure");
        } catch (CommandException expected) {
            // expected
        }
    }
}
