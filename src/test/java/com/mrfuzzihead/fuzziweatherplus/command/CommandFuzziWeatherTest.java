package com.mrfuzzihead.fuzziweatherplus.command;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.world.WorldServer;

import org.junit.Test;

public class CommandFuzziWeatherTest {

    @Test
    public void awarenessCommandsAreAvailableToNonOperators() {
        assertEquals(0, new CommandFuzziWeather().getRequiredPermissionLevel());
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
