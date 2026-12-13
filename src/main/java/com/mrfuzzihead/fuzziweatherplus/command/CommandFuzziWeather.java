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
import net.minecraft.world.WorldServer;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.weather.DebugWeather;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherWriteBridge;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

/**
 * {@code /fw} diagnostics and prototype weather controls.
 *
 * <p>
 * Status output is intentionally human-readable: mode, runtime storms, local field and debug-probe state are
 * separate lines so a tester can tell what is actually raining without parsing a single blob.
 * </p>
 */
public class CommandFuzziWeather extends CommandBase {

    @Override
    public String getCommandName() {
        return "fw";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/fw status | /fw climate | /fw weather status|spawn [SINGLE_CELL|MULTICELL|SQUALL_LINE|SUPERCELL]|clear | /fw debug rain start|stop|status ...";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(args, "status", "climate", "weather", "debug");
        if (args.length == 2) {
            if ("weather".equalsIgnoreCase(args[0])) {
                return getListOfStringsMatchingLastWord(args, "status", "spawn", "clear");
            }
            return getListOfStringsMatchingLastWord(args, "rain");
        }
        if (args.length == 3 && "weather".equalsIgnoreCase(args[0]) && "spawn".equalsIgnoreCase(args[1])) {
            return getListOfStringsMatchingLastWord(args, "SINGLE_CELL", "MULTICELL", "SQUALL_LINE", "SUPERCELL");
        }
        if (args.length == 3 && "debug".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, "start", "stop", "status");
        }
        if (args.length == 6 && "debug".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, "global");
        }
        if (args.length == 7 && "debug".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, "thunder");
        }
        return null;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        World world = sender.getEntityWorld();
        if (world == null || world.isRemote) {
            throw new CommandException("This command must run on the server.");
        }

        if (args.length == 1 && "status".equalsIgnoreCase(args[0])) {
            sendStatus(sender, world);
            return;
        }

        if (args.length >= 1 && "climate".equalsIgnoreCase(args[0])) {
            processClimate(sender, world);
            return;
        }

        if (args.length >= 1 && "weather".equalsIgnoreCase(args[0])) {
            processWeather(sender, world, args);
            return;
        }

        if (args.length < 3 || !"debug".equalsIgnoreCase(args[0]) || !"rain".equalsIgnoreCase(args[1])) {
            throw new CommandException(getCommandUsage(sender));
        }

        processDebugRain(sender, world, args);
    }

    private void processClimate(ICommandSender sender, World world) {
        if (!(world instanceof WorldServer)) {
            throw new CommandException("Climate runtime is server-only.");
        }
        ServerWeatherRuntime runtime = WeatherRuntimeManager.ensureRuntime((WorldServer) world);
        if (runtime == null) {
            throw new CommandException(
                "Simulation runtime is disabled or not ready. Set Enable Simulation Runtime=true and restart.");
        }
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
        ClimateSample sample = runtime.climateAt(x, z);
        sender.addChatMessage(
            new ChatComponentText(
                "Climate at " + MathHelper.floor_double(x)
                    + ", "
                    + MathHelper.floor_double(z)
                    + ": "
                    + sample.formatTemperature(
                        Config.climateConfig()
                            .temperatureUnit())
                    + " ("
                    + sample.formatDewPoint(
                        Config.climateConfig()
                            .temperatureUnit())
                    + " dew point), humidity "
                    + Math.round(sample.relativeHumidity * 100.0D)
                    + "%, pressure "
                    + Math.round(sample.pressureHpa)
                    + " hPa, elevation "
                    + Math.round(sample.elevationMeters)
                    + "m, wind "
                    + String.format(java.util.Locale.ROOT, "%.1f,%.1f m/s", sample.windXMps, sample.windZMps)));
    }

    private void processWeather(ICommandSender sender, World world, String[] args) {
        if (!(world instanceof WorldServer)) {
            throw new CommandException("Weather runtime is server-only.");
        }
        ServerWeatherRuntime runtime = WeatherRuntimeManager.ensureRuntime((WorldServer) world);
        if (runtime == null) {
            throw new CommandException(
                "Simulation runtime is disabled or not ready. Set Enable Simulation Runtime=true and restart.");
        }

        String action = args.length >= 2 ? args[1] : "status";
        if ("status".equalsIgnoreCase(action)) {
            sendWeatherStatus(sender, runtime);
            return;
        }

        if ("spawn".equalsIgnoreCase(action)) {
            StormMode mode = StormMode.SINGLE_CELL;
            if (args.length >= 3) {
                try {
                    mode = StormMode.valueOf(args[2].toUpperCase(java.util.Locale.ROOT));
                } catch (IllegalArgumentException e) {
                    throw new CommandException("Unknown storm mode: " + args[2]);
                }
            }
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
            Storm storm = runtime.spawnTestStorm(mode, x, z);
            if (storm == null) {
                // The auto-spawner may already have filled the cap. For a debug spawn, replace the current
                // field with the requested test storm instead of failing the command.
                runtime.clearWeather();
                storm = runtime.spawnTestStorm(mode, x, z);
            }
            if (storm == null) {
                throw new CommandException("Could not spawn a test storm (storm cap/config).");
            }
            sender.addChatMessage(
                new ChatComponentText(
                    "Spawned mature " + mode
                        + " storm #"
                        + storm.id()
                        + " at "
                        + MathHelper.floor_double(storm.x())
                        + ", "
                        + MathHelper.floor_double(storm.z())
                        + " radius="
                        + Math.round(storm.radiusMeters())
                        + " intensity="
                        + Math.round(storm.intensity() * 100.0D)
                        + "%"));
            sendWeatherStatus(sender, runtime);
            return;
        }

        if ("clear".equalsIgnoreCase(action) || "stop".equalsIgnoreCase(action)) {
            runtime.clearWeather();
            sender.addChatMessage(new ChatComponentText("Weather runtime cleared; global projection set dry."));
            sendWeatherStatus(sender, runtime);
            return;
        }

        throw new CommandException(getCommandUsage(sender));
    }

    private void processDebugRain(ICommandSender sender, World world, String[] args) {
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
            sendStatus(sender, world);
            return;
        }

        if ("stop".equalsIgnoreCase(action)) {
            DebugWeather.stop(world);
            sender.addChatMessage(new ChatComponentText("Debug rain stopped; runtime/vanilla state restored."));
            sendStatus(sender, world);
            return;
        }

        if ("status".equalsIgnoreCase(action)) {
            sendStatus(sender, world);
            return;
        }

        throw new CommandException(getCommandUsage(sender));
    }

    private void sendStatus(ICommandSender sender, World world) {
        String mode = Config.isLocalizedWeatherEnabled() ? "LOCALIZED" : "VANILLA/DEFERRED";
        sender.addChatMessage(
            new ChatComponentText(
                "FuzziWeatherPlus | mode=" + mode
                    + " | ownership="
                    + Config.ownership
                    + " | projection="
                    + Config.globalProjection
                    + " | writer="
                    + Config.writerMode));
        sender.addChatMessage(new ChatComponentText(WeatherWriteBridge.diagnostics()));

        ServerWeatherRuntime runtime = WeatherRuntimeManager.runtime(world);
        if (Config.enableSimulationRuntime) {
            if (runtime == null) {
                sender.addChatMessage(new ChatComponentText("Runtime: not created yet (wait for a world tick)."));
            } else {
                sender.addChatMessage(new ChatComponentText("Runtime:"));
                for (String line : runtime.status()
                    .split("\n")) {
                    sender.addChatMessage(new ChatComponentText("  " + line));
                }
                if (sender instanceof EntityPlayer) {
                    EntityPlayer player = (EntityPlayer) sender;
                    float local = runtime.intensityAt(player.posX, player.posZ);
                    sender.addChatMessage(
                        new ChatComponentText(
                            "  local at you: " + formatPercent(local)
                                + " ("
                                + (local >= 0.05F ? "raining, " + runtime.precipitationTypeAt(player.posX, player.posZ)
                                    : "dry")
                                + ")"));
                }
            }
        } else {
            sender.addChatMessage(new ChatComponentText("Runtime: disabled by config."));
        }

        if (DebugWeather.isActive(world)) {
            sender.addChatMessage(new ChatComponentText("Debug probe: " + DebugWeather.status(world)));
        } else {
            sender.addChatMessage(new ChatComponentText("Debug probe: inactive."));
        }
    }

    private void sendWeatherStatus(ICommandSender sender, ServerWeatherRuntime runtime) {
        sender.addChatMessage(new ChatComponentText("Weather runtime:"));
        for (String line : runtime.status()
            .split("\n")) {
            sender.addChatMessage(new ChatComponentText("  " + line));
        }
        if (sender instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) sender;
            float local = runtime.intensityAt(player.posX, player.posZ);
            sender.addChatMessage(
                new ChatComponentText(
                    "  local at you: " + formatPercent(local)
                        + " ("
                        + (local >= 0.05F ? "raining" : "dry")
                        + ", "
                        + runtime.precipitationTypeAt(player.posX, player.posZ)
                        + ")"));
        }
    }

    private static String formatPercent(float value) {
        return Math.round(value * 100.0F) + "%";
    }

    private static double parseDouble(String value, String label) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new CommandException("Invalid " + label + ": " + value);
        }
    }
}
