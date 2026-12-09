package com.mrfuzzihead.fuzziweatherplus.command;

import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.DebugWeather;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherWriteBridge;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;

/**
 * {@code /fw} debug commands. The first pass only exposes the localized-weather probe; the real
 * season/weather/wind commands will be added as those subsystems land.
 */
public class CommandFuzziWeather extends CommandBase {

    @Override
    public String getCommandName() {
        return "fw";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/fw status | /fw debug rain start <radius> <intensity> [global] [thunder] | /fw debug rain stop | /fw debug rain status";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "status", "debug");
        if (args.length == 2) return getListOfStringsMatchingLastWord(args, "rain");
        if (args.length == 3) return getListOfStringsMatchingLastWord(args, "start", "stop", "status");
        if (args.length == 6) return getListOfStringsMatchingLastWord(args, "global");
        if (args.length == 7) return getListOfStringsMatchingLastWord(args, "thunder");
        return null;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        World world = sender.getEntityWorld();
        if (world == null || world.isRemote) {
            throw new CommandException("This command must run on the server.");
        }

        if (args.length == 1 && "status".equalsIgnoreCase(args[0])) {
            sender.addChatMessage(
                new ChatComponentText(
                    "FuzziWeatherPlus: localized=" + Config.isLocalizedWeatherEnabled()
                        + " ownership="
                        + Config.ownership
                        + " projection="
                        + Config.globalProjection
                        + " writer="
                        + Config.writerMode));
            sender.addChatMessage(new ChatComponentText(WeatherWriteBridge.diagnostics()));
            sender.addChatMessage(new ChatComponentText(DebugWeather.status(world)));
            if (Config.enableSimulationRuntime) {
                ServerWeatherRuntime runtime = WeatherRuntimeManager.runtime(world);
                if (runtime == null) {
                    sender.addChatMessage(new ChatComponentText("Runtime: not created yet (wait for a world tick)."));
                } else {
                    sender.addChatMessage(new ChatComponentText("Runtime: " + runtime.status()));
                    if (sender instanceof EntityPlayer) {
                        EntityPlayer player = (EntityPlayer) sender;
                        sender.addChatMessage(new ChatComponentText(runtime.localStatus(player.posX, player.posZ)));
                    }
                }
            }
            return;
        }

        if (args.length < 3 || !"debug".equalsIgnoreCase(args[0]) || !"rain".equalsIgnoreCase(args[1])) {
            throw new CommandException(getCommandUsage(sender));
        }

        String action = args[2];
        if ("start".equalsIgnoreCase(action)) {
            if (!Config.isLocalizedWeatherEnabled()) {
                throw new CommandException("Localized weather is disabled or deferred by config.");
            }
            if (args.length < 5) throw new CommandException(getCommandUsage(sender));

            double radius = parseDouble(args[3], "radius");
            float intensity = (float) parseDouble(args[4], "intensity");
            if (radius <= 0.0D) throw new CommandException("Radius must be greater than zero.");
            if (intensity < 0.0F || intensity > 1.0F) throw new CommandException("Intensity must be between 0 and 1.");

            boolean forceGlobal = args.length >= 6
                && ("global".equalsIgnoreCase(args[5]) || "true".equalsIgnoreCase(args[5]));
            boolean thunder = args.length >= 7
                && ("thunder".equalsIgnoreCase(args[6]) || "true".equalsIgnoreCase(args[6]));

            double x;
            double z;
            if (sender instanceof EntityPlayer) {
                EntityPlayer player = (EntityPlayer) sender;
                x = player.posX;
                z = player.posZ;
            } else {
                ChunkCoordinates coordinates = sender.getPlayerCoordinates();
                x = coordinates == null ? 0.0D : coordinates.posX;
                z = coordinates == null ? 0.0D : coordinates.posZ;
            }

            DebugWeather.start(world, x, z, radius, intensity, forceGlobal, thunder);
            sender.addChatMessage(
                new ChatComponentText(
                    "Debug rain started at " + MathHelper.floor_double(x)
                        + ", "
                        + MathHelper.floor_double(z)
                        + " radius="
                        + radius
                        + " intensity="
                        + intensity
                        + (forceGlobal ? " (global)" : " (player-local)")));
            sender.addChatMessage(new ChatComponentText(DebugWeather.status(world)));
            return;
        }

        if ("stop".equalsIgnoreCase(action)) {
            DebugWeather.stop(world);
            sender.addChatMessage(new ChatComponentText("Debug rain stopped; vanilla weather restored."));
            sender.addChatMessage(new ChatComponentText(DebugWeather.status(world)));
            return;
        }

        if ("status".equalsIgnoreCase(action)) {
            sender.addChatMessage(new ChatComponentText(DebugWeather.status(world)));
            if (sender instanceof EntityPlayer) {
                EntityPlayer player = (EntityPlayer) sender;
                float local = DebugWeather.intensityAt(world, player.posX, player.posZ);
                sender.addChatMessage(new ChatComponentText("Local debug intensity at player: " + local));
            }
            return;
        }

        throw new CommandException(getCommandUsage(sender));
    }

    private static double parseDouble(String value, String label) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new CommandException("Invalid " + label + ": " + value);
        }
    }
}
