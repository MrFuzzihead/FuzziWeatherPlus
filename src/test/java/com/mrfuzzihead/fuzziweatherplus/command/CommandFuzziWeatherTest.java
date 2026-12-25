package com.mrfuzzihead.fuzziweatherplus.command;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.world.WorldServer;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.climate.TemperatureUnit;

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
        List<String> actions = command.addTabCompletionOptions(sender, new String[] { "weather", "" });
        assertTrue(
            actions != null && actions.contains("status") && actions.contains("track") && actions.contains("spawn"));
        List<String> modes = command.addTabCompletionOptions(sender, new String[] { "weather", "spawn", "SUP" });
        assertTrue(modes != null && modes.contains("SUPERCELL"));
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
