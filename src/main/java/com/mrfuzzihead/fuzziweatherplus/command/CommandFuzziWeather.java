package com.mrfuzzihead.fuzziweatherplus.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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
import com.mrfuzzihead.fuzziweatherplus.api.WeatherAPI;
import com.mrfuzzihead.fuzziweatherplus.api.WindSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ConvectiveDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.weather.DebugWeather;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherTruth;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherWriteBridge;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.TornadoTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.TornadoTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReport;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReportFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReportFormatter;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureInput;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureModel;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterSample;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.PlayerExposureManager;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.server.WorldShelterSampler;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationSummary;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationEvent;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormKinematics;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoIntensity;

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
        return "/fw status | climate | forecast [minutes] | track [id] | diagnostics | environment | events [n] | hazards [active] | warnings [active] | verification | lightning | dump [text|csv|json] | snapshot save|load|diff <name> | weather status|track [id]|spawn [MODE|TORNADO [MATURE]]|clear | exposure status|sample [x y z]|clear | debug rain ...";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public List<String> addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) return getListOfStringsMatchingLastWord(
            args,
            "status",
            "climate",
            "forecast",
            "track",
            "diagnostics",
            "environment",
            "events",
            "hazards",
            "warnings",
            "verification",
            "lightning",
            "dump",
            "snapshot",
            "weather",
            "exposure",
            "debug");
        if (args.length == 2 && "dump".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, "text", "csv", "json");
        }
        if (args.length == 2 && "snapshot".equalsIgnoreCase(args[0])) {
            return getListOfStringsMatchingLastWord(args, "save", "load", "diff");
        }
        if (args.length == 2) {
            if ("hazards".equalsIgnoreCase(args[0]) || "warnings".equalsIgnoreCase(args[0])) {
                return getListOfStringsMatchingLastWord(args, "active", "history");
            }
            if ("weather".equalsIgnoreCase(args[0])) {
                return getListOfStringsMatchingLastWord(args, "status", "spawn", "clear", "track");
            }
            if ("exposure".equalsIgnoreCase(args[0])) {
                return getListOfStringsMatchingLastWord(args, "status", "sample", "clear");
            }
            if ("debug".equalsIgnoreCase(args[0])) {
                return getListOfStringsMatchingLastWord(args, "rain");
            }
        }
        if (args.length == 3 && "weather".equalsIgnoreCase(args[0]) && "spawn".equalsIgnoreCase(args[1])) {
            return getListOfStringsMatchingLastWord(
                args,
                "SINGLE_CELL",
                "MULTICELL",
                "SQUALL_LINE",
                "BOW_ECHO",
                "MCS",
                "SUPERCELL",
                "TORNADO");
        }
        if (args.length == 3 && "exposure".equalsIgnoreCase(args[0])
            && ("status".equalsIgnoreCase(args[1]) || "clear".equalsIgnoreCase(args[1]))) {
            List<String> names = new ArrayList<String>();
            if ("clear".equalsIgnoreCase(args[1])) names.add("all");
            net.minecraft.server.MinecraftServer server = net.minecraft.server.MinecraftServer.getServer();
            if (server != null) {
                for (String name : server.getAllUsernames()) {
                    if (name != null) names.add(name);
                }
            }
            return getListOfStringsMatchingLastWord(args, names.toArray(new String[names.size()]));
        }
        if (args.length == 4 && "weather".equalsIgnoreCase(args[0])
            && "spawn".equalsIgnoreCase(args[1])
            && "TORNADO".equalsIgnoreCase(args[2])) {
            return getListOfStringsMatchingLastWord(args, "MATURE", "STRONG");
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

        if (args.length >= 1 && "forecast".equalsIgnoreCase(args[0])) {
            processForecast(sender, world, args);
            return;
        }

        if (args.length >= 1 && "track".equalsIgnoreCase(args[0])) {
            processTrack(sender, world, args);
            return;
        }

        if (args.length >= 1 && "diagnostics".equalsIgnoreCase(args[0])) {
            processDiagnostics(sender, world);
            return;
        }

        if (args.length >= 1 && "hazards".equalsIgnoreCase(args[0])) {
            processHazards(sender, world, args);
            return;
        }

        if (args.length >= 1 && "warnings".equalsIgnoreCase(args[0])) {
            processWarnings(sender, world, args);
            return;
        }

        if (args.length >= 1 && "verification".equalsIgnoreCase(args[0])) {
            processVerification(sender, world, args);
            return;
        }

        if (args.length >= 1 && "lightning".equalsIgnoreCase(args[0])) {
            processLightning(sender, world);
            return;
        }

        if (args.length >= 1 && "environment".equalsIgnoreCase(args[0])) {
            processEnvironment(sender, world);
            return;
        }

        if (args.length >= 1 && "events".equalsIgnoreCase(args[0])) {
            processEvents(sender, world, args);
            return;
        }

        if (args.length >= 1 && "dump".equalsIgnoreCase(args[0])) {
            processDump(sender, world, args);
            return;
        }

        if (args.length >= 1 && "snapshot".equalsIgnoreCase(args[0])) {
            processSnapshot(sender, world, args);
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

        if (args.length >= 1 && "exposure".equalsIgnoreCase(args[0])) {
            processExposure(sender, world, args);
            return;
        }

        if (args.length < 3 || !"debug".equalsIgnoreCase(args[0]) || !"rain".equalsIgnoreCase(args[1])) {
            throw new CommandException(getCommandUsage(sender));
        }

        requireOp(sender);
        processDebugRain(sender, world, args);
    }

    private static void sendLines(ICommandSender sender, String text, String indent) {
        if (text == null) return;
        String safeIndent = indent == null ? "" : indent;
        for (String line : text.split("\n", -1)) {
            sender.addChatMessage(new ChatComponentText(safeIndent + line));
        }
    }

    private static void requireOp(ICommandSender sender) {
        if (!sender.canCommandSenderUseCommand(2, "fw")) {
            throw new CommandException("This /fw action requires operator permission.");
        }
    }

    private static double[] position(ICommandSender sender) {
        if (sender instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) sender;
            return new double[] { player.posX, player.posZ };
        }
        ChunkCoordinates coordinates = sender.getPlayerCoordinates();
        return coordinates == null ? new double[] { 0.0D, 0.0D } : new double[] { coordinates.posX, coordinates.posZ };
    }

    private static double bearing(double fromX, double fromZ, double toX, double toZ) {
        return (Math.toDegrees(Math.atan2(toX - fromX, fromZ - toZ)) + 360.0D) % 360.0D;
    }

    private static String stormSummary(Storm storm, double x, double z, double horizonSeconds) {
        StormTrack track = StormTrackFactory.fromStorm(storm);
        WeatherForecast forecast = ForecastEngine.forecast(track, x, z, 0.0D, horizonSeconds);
        String eta = forecast.etaSeconds == WeatherForecast.UNKNOWN_ETA_SECONDS ? forecast.basis.name()
            : Math.round(forecast.etaSeconds) + "s";
        StringBuilder summary = new StringBuilder(
            String.format(
                java.util.Locale.ROOT,
                "#%d %s | stage=%s type=%s | forecast=%s hazard=%s bearing=%.0f° range=%.0fm eta=%s conf=%.0f%% remaining=%.0fs",
                storm.id(),
                storm.mode(),
                storm.stage(),
                storm.precipitationType(),
                forecast.basis,
                forecast.hazard,
                forecast.bearingDegrees,
                forecast.rangeBlocks,
                eta,
                forecast.confidence01 * 100.0F,
                storm.remainingSeconds()));
        if (storm.mode() == StormMode.SUPERCELL) {
            MoverHand hand = storm.moverHand() == null ? MoverHand.NONE : storm.moverHand();
            StormRotation rotation = storm.rotation();
            StormKinematics kinematics = storm.kinematics();
            double srh0to1 = kinematics == null ? 0.0D : kinematics.srh01ForHand(hand);
            summary.append(
                String.format(
                    java.util.Locale.ROOT,
                    "\n  supercell: hand=%s rotation=%.2f srh0to1=%.0f mesoRadius=%.0fm stage=%s"
                        + "\n  dynamics: occlusion=%.2f hook=%.2f rfd=%.2f wall=%.2f overshoot=%.2f",
                    hand.name(),
                    rotation == null ? 0.0D : rotation.updraftRotation01(),
                    srh0to1,
                    rotation == null ? 0.0D : rotation.mesocycloneRadiusMeters(),
                    rotation == null ? StormRotation.Stage.NASCENT.name()
                        : rotation.stage()
                            .name(),
                    rotation == null ? 0.0D : rotation.occlusion01(),
                    rotation == null ? 0.0D : rotation.hookEcho01(),
                    rotation == null ? 0.0D : rotation.rfdNotch01(),
                    rotation == null ? 0.0D : rotation.wallCloud01(),
                    rotation == null ? 0.0D : rotation.overshootingTop01()));
        }
        if (!storm.simulated()) summary.append(" simulated=false");
        return summary.toString();
    }

    private void processForecast(ICommandSender sender, World world, String[] args) {
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        double[] p = position(sender);
        double horizon = Config.forecastHorizonSeconds;
        if (args.length >= 2) {
            horizon = Math.max(60.0D, Math.min(7200.0D, parseDouble(args[1], "minutes") * 60.0D));
        }
        Storm nearest = runtime.nearestStorm(p[0], p[1], Config.awarenessRangeBlocks);
        if (nearest == null) {
            sender.addChatMessage(
                new ChatComponentText(
                    "Forecast: no active storm within " + Math.round(Config.awarenessRangeBlocks) + " blocks."));
            return;
        }
        sender.addChatMessage(new ChatComponentText("Forecast (next " + Math.round(horizon / 60.0D) + "m):"));
        sendLines(sender, stormSummary(nearest, p[0], p[1], horizon), "  ");
    }

    private void processTrack(ICommandSender sender, World world, String[] args) {
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        double[] p = position(sender);
        if (args.length >= 2) {
            long id;
            try {
                id = Long.parseLong(args[1]);
            } catch (NumberFormatException e) {
                throw new CommandException("Track id must be a number.");
            }
            Storm storm = runtime.stormById(id);
            if (storm == null) throw new CommandException("No storm with id " + id + ".");
            sendLines(sender, trackSummary(runtime, storm, p[0], p[1]), "  ");
            return;
        }
        Storm nearest = runtime.nearestStorm(p[0], p[1], Config.awarenessRangeBlocks);
        if (nearest == null) {
            sender.addChatMessage(
                new ChatComponentText(
                    "Track: no active storm within " + Math.round(Config.awarenessRangeBlocks) + " blocks."));
            return;
        }
        sendLines(sender, trackSummary(runtime, nearest, p[0], p[1]), "  ");
    }

    private static String trackSummary(ServerWeatherRuntime runtime, Storm storm, double x, double z) {
        return stormSummary(storm, x, z, Config.forecastHorizonSeconds) + tornadoDiagnostics(
            storm,
            runtime.simulation()
                .tornados());
    }

    private void processLightning(ICommandSender sender, World world) {
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        double now = runtime.simulation()
            .timeSeconds();
        sender.addChatMessage(
            new ChatComponentText(
                "Lightning: total=" + runtime.simulation()
                    .lightningCount()
                    + " (IC="
                    + runtime.simulation()
                        .intraCloudCount()
                    + " CC="
                    + runtime.simulation()
                        .cloudToCloudCount()
                    + " CG="
                    + runtime.simulation()
                        .cloudToGroundCount()
                    + ") activeStrikes="
                    + runtime.simulation()
                        .lightningStrikes()
                        .size()
                    + " gameplayEffects="
                    + Config.lightningGameplayEffects
                    + " enabled="
                    + Config.enableLightning));
        boolean any = false;
        for (Storm storm : runtime.simulation()
            .field()
            .storms()) {
            if (!storm.active()) continue;
            any = true;
            sender.addChatMessage(
                new ChatComponentText(
                    String.format(
                        java.util.Locale.ROOT,
                        "  storm[%d] %s %s electrified=%s charge=%.2f positive=%.2f negative=%.2f separation=%.2f flashRate=%.2f/s flashes=%d simulated=%s",
                        storm.id(),
                        storm.mode(),
                        storm.stage(),
                        storm.isElectrified(),
                        storm.electrificationCharge01(),
                        storm.positiveCharge01(),
                        storm.negativeCharge01(),
                        storm.chargeSeparation01(),
                        storm.lightningFlashRatePerSecond(),
                        storm.lightningFlashSequence(),
                        storm.simulated())));
        }
        if (!any) sender.addChatMessage(new ChatComponentText("  no active storms at t=" + Math.round(now) + "s"));
        List<com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike> strikes = runtime.simulation()
            .lightningStrikes();
        int start = Math.max(0, strikes.size() - 6);
        for (int i = start; i < strikes.size(); i++) {
            com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike strike = strikes.get(i);
            sender.addChatMessage(
                new ChatComponentText(
                    String.format(
                        java.util.Locale.ROOT,
                        "  strike[%d] %s storm=%d x=%.1f z=%.1f power=%.2f age=%.1fs branches=%d",
                        strike.id,
                        strike.type.label(),
                        strike.stormId,
                        strike.x,
                        strike.z,
                        strike.power,
                        strike.ageSeconds(now),
                        strike.branchCount())));
        }
    }

    private void processHazards(ICommandSender sender, World world, String[] args) {
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        double[] p = position(sender);
        double now = runtime.simulation()
            .timeSeconds();
        boolean activeOnly = args.length >= 2 && "active".equalsIgnoreCase(args[1]);
        List<ObservedHazard> listed = activeOnly ? runtime.activeHazards() : runtime.hazards();
        sender.addChatMessage(
            new ChatComponentText(
                "Observed hazards (active=" + runtime.activeHazards()
                    .size()
                    + " retained="
                    + runtime.hazards()
                        .size()
                    + "):"));
        if (listed.isEmpty()) {
            sender.addChatMessage(new ChatComponentText("  none"));
            return;
        }
        int start = Math.max(0, listed.size() - 24);
        for (int i = start; i < listed.size(); i++) {
            sendLines(sender, hazardLine(listed.get(i), now, p[0], p[1]), "  ");
        }
    }

    private void processWarnings(ICommandSender sender, World world, String[] args) {
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        double[] p = position(sender);
        double now = runtime.simulation()
            .timeSeconds();
        boolean activeOnly = args.length >= 2 && "active".equalsIgnoreCase(args[1]);
        List<WarningAlert> listed = activeOnly ? runtime.activeWarnings() : runtime.warnings();
        sender.addChatMessage(
            new ChatComponentText(
                "Observed warnings (active=" + runtime.activeWarnings()
                    .size()
                    + " retained="
                    + runtime.warnings()
                        .size()
                    + ", enabled="
                    + Config.warningConfig().enabled
                    + "):"));
        if (listed.isEmpty()) {
            sender.addChatMessage(new ChatComponentText("  none"));
            return;
        }
        int start = Math.max(0, listed.size() - 24);
        for (int i = start; i < listed.size(); i++) {
            sendLines(sender, warningLine(listed.get(i), now, p[0], p[1]), "  ");
        }
    }

    private void processVerification(ICommandSender sender, World world, String[] args) {
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        boolean enabled = Config.verificationConfig().enabled;
        sender.addChatMessage(new ChatComponentText("Verification (enabled=" + enabled + "):"));
        sendLines(sender, verificationSummaryLine(runtime.verificationSummary()), "  ");
        List<VerificationMonitor.ForecastRecord> forecasts = runtime.verificationForecasts();
        List<VerificationMonitor.WarningRecord> warnings = runtime.verificationWarnings();
        if (!forecasts.isEmpty()) {
            sender.addChatMessage(new ChatComponentText("  recent forecast records:"));
            int start = Math.max(0, forecasts.size() - 8);
            for (int i = start; i < forecasts.size(); i++) {
                sendLines(sender, forecastRecordLine(forecasts.get(i)), "    ");
            }
        }
        if (!warnings.isEmpty()) {
            sender.addChatMessage(new ChatComponentText("  recent warning records:"));
            int start = Math.max(0, warnings.size() - 8);
            for (int i = start; i < warnings.size(); i++) {
                sendLines(sender, warningRecordLine(warnings.get(i)), "    ");
            }
        }
    }

    static String hazardLine(ObservedHazard hazard, double nowSeconds, double x, double z) {
        double bearing = bearing(x, z, hazard.centerX, hazard.centerZ);
        double range = Math.hypot(hazard.centerX - x, hazard.centerZ - z);
        return String.format(
            java.util.Locale.ROOT,
            "hazard[%d]=type=%s severity=%s active=%s intensity=%.2f"
                + "\n  bearing=%.0f° range=%.0fm radius=%.0fm length=%.0fm expires=%.0fs sourceStorm=%d sourceTornado=%d",
            hazard.id,
            hazard.type,
            hazard.severity,
            hazard.isActiveAt(nowSeconds),
            hazard.intensity01,
            bearing,
            range,
            hazard.radiusMeters,
            hazard.lengthMeters,
            hazard.expiresAtSeconds,
            hazard.sourceStormId,
            hazard.sourceTornadoId);
    }

    static String warningLine(WarningAlert warning, double nowSeconds, double x, double z) {
        double bearing = bearing(x, z, warning.centerX, warning.centerZ);
        double range = Math.hypot(warning.centerX - x, warning.centerZ - z);
        return String.format(
            java.util.Locale.ROOT,
            "warning[%d]=type=%s severity=%s state=%s active=%s confidence=%.2f"
                + "\n  bearing=%.0f° range=%.0fm radius=%.0fm issued=%.0fs expires=%.0fs transitions=%d vertices=%d sourceHazard=%d"
                + "\n  summary=%s",
            warning.id,
            warning.type,
            warning.severity,
            warning.state,
            warning.isActiveAt(nowSeconds),
            warning.confidence01,
            bearing,
            range,
            warning.radiusMeters,
            warning.issuedAtSeconds,
            warning.expiresAtSeconds,
            warning.transitions,
            warning.polygonX.length,
            warning.sourceHazardId,
            warning.summary == null ? "" : warning.summary);
    }

    static String verificationSummaryLine(VerificationSummary summary) {
        if (summary == null) return "summary=n/a";
        return String.format(
            java.util.Locale.ROOT,
            "forecasts=%d (hits=%d falseAlarms=%d misses=%d pending=%d) hitRate=%s falseAlarmRate=%s missRate=%s brier=%s"
                + "\n  forecast errors: etaMae=%s rangeMae=%s lead=%s"
                + "\n  warnings=%d (hits=%d falseAlarms=%d misses=%d) warningHitRate=%s warningBrier=%s warningLead=%s",
            summary.forecastRecords,
            summary.forecastHits,
            summary.forecastFalseAlarms,
            summary.forecastMisses,
            summary.forecastPending,
            metric(summary.forecastHitRate),
            metric(summary.forecastFalseAlarmRate),
            metric(summary.forecastMissRate),
            metric(summary.forecastBrierScore),
            metric(summary.meanAbsoluteEtaErrorSeconds),
            metric(summary.meanAbsoluteRangeErrorMeters),
            metric(summary.meanLeadTimeSeconds),
            summary.warningRecords,
            summary.warningHits,
            summary.warningFalseAlarms,
            summary.warningMisses,
            metric(summary.warningHitRate),
            metric(summary.warningBrierScore),
            metric(summary.meanWarningLeadTimeSeconds));
    }

    static String forecastRecordLine(VerificationMonitor.ForecastRecord record) {
        if (record == null) return "forecast=n/a";
        return String.format(
            java.util.Locale.ROOT,
            "forecast[%d] storm=%d basis=%s hazard=%s outcome=%s issued=%.0fs resolved=%s"
                + "\n  lead=%s etaError=%s rangeError=%s brier=%s simulated=%s",
            record.id,
            record.stormId,
            record.basis,
            record.hazard,
            record.outcome,
            record.issuedAtSeconds,
            secondsOrNa(record.resolvedAtSeconds),
            metric(record.leadTimeSeconds),
            metric(record.etaErrorSeconds),
            metric(record.rangeErrorMeters),
            metric(record.brierComponent),
            record.simulated);
    }

    static String warningRecordLine(VerificationMonitor.WarningRecord record) {
        if (record == null) return "warningRecord=n/a";
        return String.format(
            java.util.Locale.ROOT,
            "warningRecord[%d] warning=%d type=%s severity=%s outcome=%s issued=%.0fs resolved=%s"
                + "\n  lead=%s brier=%s",
            record.id,
            record.warningId,
            record.type,
            record.severity,
            record.outcome,
            record.issuedAtSeconds,
            secondsOrNa(record.resolvedAtSeconds),
            metric(record.leadTimeSeconds),
            metric(record.brierComponent));
    }

    private static String metric(double value) {
        return Double.isFinite(value) ? String.format(java.util.Locale.ROOT, "%.3f", value) : "n/a";
    }

    private static String secondsOrNa(double value) {
        return Double.isFinite(value) ? String.format(java.util.Locale.ROOT, "%.0fs", value) : "n/a";
    }

    private void processDiagnostics(ICommandSender sender, World world) {
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        double[] p = position(sender);
        ConvectiveDiagnostics diagnostics = runtime.diagnosticsAt(p[0], p[1]);
        sender.addChatMessage(
            new ChatComponentText(
                String.format(
                    java.util.Locale.ROOT,
                    "Diagnostics at %.0f,%.0f: CAPE %.0f J/kg, CIN %.0f J/kg, shear %.1f m/s, LCL %.0fm, BRN %.1f",
                    p[0],
                    p[1],
                    diagnostics.capeJPerKg,
                    diagnostics.cinJPerKg,
                    diagnostics.bulkShearMps,
                    diagnostics.lclHeightMeters,
                    diagnostics.bulkRichardsonNumber)));
    }

    private void processEnvironment(ICommandSender sender, World world) {
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        double[] p = position(sender);
        ClimateSample sample = runtime.climateAt(p[0], p[1]);
        sender.addChatMessage(
            new ChatComponentText(
                String.format(
                    java.util.Locale.ROOT,
                    "Environment at %.0f,%.0f: temp %s, humidity %.0f%%, pressure %.1f hPa, lift %.2f, wind %.1f,%.1f m/s",
                    p[0],
                    p[1],
                    formatTemperature(sample.temperatureCelsius),
                    sample.relativeHumidity * 100.0D,
                    sample.pressureHpa,
                    sample.lift01,
                    sample.windXMps,
                    sample.windZMps)));
    }

    private void processEvents(ICommandSender sender, World world, String[] args) {
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        int limit = args.length >= 2 ? Math.max(1, Math.min(64, parseInt(args[1], "count"))) : 8;
        java.util.List<SimulationEvent> events = runtime.events();
        int start = Math.max(0, events.size() - limit);
        sender.addChatMessage(new ChatComponentText("Events: " + (events.size() - start) + " shown."));
        for (int i = start; i < events.size(); i++) {
            SimulationEvent event = events.get(i);
            sender.addChatMessage(
                new ChatComponentText(
                    String.format(
                        java.util.Locale.ROOT,
                        "  t=%.1fs %s storm=%d other=%d at %.0f,%.0f %s",
                        event.timeSeconds,
                        event.type,
                        event.stormId,
                        event.otherStormId,
                        event.x,
                        event.z,
                        event.detail)));
        }
    }

    private void processDump(ICommandSender sender, World world, String[] args) {
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        WeatherReport report = WeatherReportFactory.fromRuntime(runtime);
        WeatherReportFormatter formatter = new WeatherReportFormatter();
        String format = args.length >= 2 ? args[1].toLowerCase(java.util.Locale.ROOT) : "text";
        String output;
        if ("csv".equals(format)) {
            output = formatter.toCsv(report);
        } else if ("json".equals(format)) {
            output = formatter.toJson(report);
        } else {
            output = formatter.toText(report);
        }
        for (String line : output.split("\n")) {
            sender.addChatMessage(new ChatComponentText(line));
        }
    }

    private void processSnapshot(ICommandSender sender, World world, String[] args) {
        requireOp(sender);
        if (args.length < 3) throw new CommandException("Usage: /fw snapshot save|load|diff <name>");
        ServerWeatherRuntime runtime = RuntimeAccess.require(sender, world);
        String action = args[1].toLowerCase(java.util.Locale.ROOT);
        String name = args[2];
        String result;
        if ("save".equals(action)) {
            result = runtime.saveSnapshot(name);
        } else if ("load".equals(action)) {
            result = runtime.loadSnapshot(name);
        } else if ("diff".equals(action)) {
            result = runtime.snapshotDiff(name);
        } else {
            throw new CommandException("Usage: /fw snapshot save|load|diff <name>");
        }
        sender.addChatMessage(new ChatComponentText(result));
    }

    private static int parseInt(String value, String label) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new CommandException("Invalid " + label + ": " + value);
        }
    }

    static String formatTemperature(double celsius) {
        try {
            return Config.climateConfig()
                .temperatureUnit()
                .format(celsius);
        } catch (RuntimeException e) {
            return String.format(Locale.ROOT, "%.1f°C", celsius);
        }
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

    private void processExposure(ICommandSender sender, World world, String[] args) {
        String action = args.length >= 2 ? args[1] : "status";
        if ("status".equalsIgnoreCase(action)) {
            EntityPlayer target = resolveExposurePlayer(sender, world, args, 2);
            if (target == null) {
                if (sender instanceof EntityPlayer) {
                    sender.addChatMessage(
                        new ChatComponentText("No exposure state for " + sender.getCommandSenderName() + "."));
                } else {
                    sender.addChatMessage(
                        new ChatComponentText(
                            "Exposure: enabled=" + Config.enableExposure
                                + " effects="
                                + Config.enableExposureEffects
                                + " trackedPlayers="
                                + PlayerExposureManager.trackedCount(world)
                                + " snowAccumulation="
                                + Config.enableSnowAccumulation));
                }
                return;
            }
            ExposureReading reading = PlayerExposureManager.getReading(target);
            ShelterSample sample = PlayerExposureManager.getSample(target);
            if (reading == null) {
                sender.addChatMessage(
                    new ChatComponentText("No exposure state for " + target.getCommandSenderName() + "."));
                return;
            }
            ExposureConfig config = Config.exposureConfig();
            sender.addChatMessage(
                new ChatComponentText(
                    String.format(
                        Locale.ROOT,
                        "Exposure %s: wetness=%d%% chill=%d%% effective=%s air=%s",
                        target.getCommandSenderName(),
                        Math.round(
                            reading.getState()
                                .getWetness01() * 100.0D),
                        Math.round(
                            reading.getState()
                                .getChill01() * 100.0D),
                        formatTemperature(reading.getEffectiveTemperatureCelsius()),
                        formatTemperature(reading.getAirTemperatureCelsius()))));
            sender.addChatMessage(
                new ChatComponentText(
                    String.format(
                        Locale.ROOT,
                        "Shelter=%s rainBlock=%d%% windBlock=%d%% sun=%d%% heat=%d%%",
                        reading.getShelterClass()
                            .getLabel(),
                        Math.round(reading.getShelterRainBlock01() * 100.0D),
                        Math.round(reading.getWindBlock01() * 100.0D),
                        Math.round(reading.getSunDry01() * 100.0D),
                        Math.round(reading.getHeatSource01() * 100.0D))));
            sender.addChatMessage(
                new ChatComponentText(
                    String.format(
                        Locale.ROOT,
                        "Effects: movement=x%.3f mining=x%.3f enabled=%s roof=%s",
                        com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureEffects.movementScale(reading),
                        com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureEffects.miningScale(reading),
                        config.isEffectsEnabled(),
                        sample == null ? "unknown"
                            : sample.getRoofDistanceBlocks() < 0 ? "none" : "+" + sample.getRoofDistanceBlocks())));
            return;
        }

        if ("sample".equalsIgnoreCase(action)) {
            double x;
            double y;
            double z;
            if (args.length >= 5) {
                x = parseDouble(sender, args[2]);
                y = parseDouble(sender, args[3]);
                z = parseDouble(sender, args[4]);
            } else {
                double[] pos = position(sender);
                x = pos[0];
                z = pos[1];
                y = sender instanceof EntityPlayer ? ((EntityPlayer) sender).posY
                    : world.getHeightValue((int) Math.floor(x), (int) Math.floor(z));
            }
            ExposureConfig config = Config.exposureConfig();
            ShelterSample shelter = WorldShelterSampler.sample(world, x, y, z, config);
            ServerWeatherRuntime runtime = WeatherRuntimeManager.runtime(world);
            double temp = 15.0D;
            double wind = 0.0D;
            if (runtime != null) {
                ClimateSample climate = runtime.climateAt(x, z);
                if (climate != null) {
                    temp = climate.temperatureCelsius;
                    wind = Math.hypot(climate.windXMps, climate.windZMps);
                }
            } else {
                WindSample windSample = WeatherAPI.sampleWind(world, x, y, z);
                wind = windSample.speedMps;
            }
            float intensity = WeatherTruth.getIntensityAt(world, x, z);
            if (!Float.isFinite(intensity) || intensity < WeatherTruth.PRECIPITATION_THRESHOLD) intensity = 0.0F;
            ExposureInput input = ExposureInput.of(
                temp,
                wind,
                intensity,
                WeatherTruth.getPrecipitationTypeAt(world, x, z),
                shelter,
                WorldShelterSampler.daylight01(world));
            ExposureReading preview = ExposureModel.preview(input, config);
            sender.addChatMessage(
                new ChatComponentText(
                    String.format(
                        Locale.ROOT,
                        "Exposure sample at %.0f, %.0f, %.0f: shelter=%s roof=%s block=%s rainBlock=%d%% windBlock=%d%% sun=%d%% heat=%d%%",
                        x,
                        y,
                        z,
                        shelter.getShelterClass(),
                        shelter.getRoofDistanceBlocks() < 0 ? "none" : "+" + shelter.getRoofDistanceBlocks(),
                        shelter.getRoofBlockName()
                            .isEmpty() ? "none" : shelter.getRoofBlockName(),
                        Math.round(shelter.getRainBlock01() * 100.0D),
                        Math.round(shelter.getWindBlock01() * 100.0D),
                        Math.round(shelter.getSunTransmission01() * 100.0D),
                        Math.round(shelter.getHeatSource01() * 100.0D))));
            sender.addChatMessage(
                new ChatComponentText(
                    String.format(
                        Locale.ROOT,
                        "weather: intensity=%d%% type=%s temp=%s wind=%.1f m/s daylight=%.2f",
                        Math.round(intensity * 100.0F),
                        WeatherTruth.getPrecipitationTypeAt(world, x, z),
                        formatTemperature(temp),
                        wind,
                        WorldShelterSampler.daylight01(world))));
            sender.addChatMessage(
                new ChatComponentText(
                    String.format(
                        Locale.ROOT,
                        "preview: effective=%s wetness=0%% chill=0%% (neutral-state preview)",
                        formatTemperature(preview.getEffectiveTemperatureCelsius()))));
            return;
        }

        if ("clear".equalsIgnoreCase(action)) {
            requireOp(sender);
            if (args.length >= 3 && !"all".equalsIgnoreCase(args[2])) {
                EntityPlayer target = findPlayer(world, args[2]);
                if (target == null) {
                    sender.addChatMessage(new ChatComponentText("No online player named " + args[2] + "."));
                    return;
                }
                boolean existed = PlayerExposureManager.clearPlayer(target, true);
                sender.addChatMessage(
                    new ChatComponentText(
                        existed ? "Exposure state cleared for " + target.getCommandSenderName() + "."
                            : "No exposure state for " + target.getCommandSenderName() + "; effects cleared."));
                return;
            }
            if (args.length >= 3 && "all".equalsIgnoreCase(args[2])) {
                int cleared = PlayerExposureManager.clearWorld((WorldServer) world, true);
                sender.addChatMessage(new ChatComponentText("Exposure state cleared for " + cleared + " player(s)."));
                return;
            }
            if (sender instanceof EntityPlayer) {
                EntityPlayer target = (EntityPlayer) sender;
                boolean existed = PlayerExposureManager.clearPlayer(target, true);
                sender.addChatMessage(
                    new ChatComponentText(
                        existed ? "Exposure state cleared for " + target.getCommandSenderName() + "."
                            : "No exposure state for " + target.getCommandSenderName() + "; effects cleared."));
                return;
            }
            int cleared = PlayerExposureManager.clearWorld((WorldServer) world, true);
            sender.addChatMessage(new ChatComponentText("Exposure state cleared for " + cleared + " player(s)."));
            return;
        }

        throw new CommandException(getCommandUsage(sender));
    }

    private static EntityPlayer resolveExposurePlayer(ICommandSender sender, World world, String[] args, int index) {
        if (args.length > index) {
            if (args[index].equalsIgnoreCase(sender.getCommandSenderName()) && sender instanceof EntityPlayer) {
                return (EntityPlayer) sender;
            }
            return findPlayer(world, args[index]);
        }
        return sender instanceof EntityPlayer ? (EntityPlayer) sender : null;
    }

    private static EntityPlayer findPlayer(World world, String name) {
        for (EntityPlayer player : world.playerEntities) {
            if (player.getCommandSenderName()
                .equalsIgnoreCase(name)) return player;
        }
        return null;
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

        if ("track".equalsIgnoreCase(action)) {
            processWeatherTrack(sender, runtime, args);
            return;
        }

        if ("spawn".equalsIgnoreCase(action)) {
            requireOp(sender);
            String requested = args.length >= 3 ? args[2].toUpperCase(java.util.Locale.ROOT) : "SINGLE_CELL";
            boolean tornadoSpawn = "TORNADO".equals(requested);
            String variant = args.length >= 4 ? args[3].toUpperCase(java.util.Locale.ROOT) : "";
            boolean matureTornado = tornadoSpawn && ("MATURE".equals(variant) || "STRONG".equals(variant));
            if (tornadoSpawn && !variant.isEmpty() && !matureTornado) {
                throw new CommandException("Unknown tornado variant: " + args[3] + " (expected MATURE)");
            }
            if (!tornadoSpawn && !variant.isEmpty()) {
                throw new CommandException("Unexpected extra argument: " + args[3]);
            }
            StormMode mode;
            if (tornadoSpawn) {
                mode = StormMode.SUPERCELL;
            } else {
                try {
                    mode = StormMode.valueOf(requested);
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
            Storm storm;
            Tornado tornado = null;
            synchronized (runtime) {
                if (tornadoSpawn && (!runtime.simulation()
                    .config()
                    .tornadoesEnabled()
                    || runtime.simulation()
                        .config()
                        .tornadoMaxActivePerSupercell() <= 0
                    || runtime.simulation()
                        .config()
                        .tornadoMaxPerStorm() <= 0)) {
                    throw new CommandException("Tornado spawning is disabled by config (weather.tornado).");
                }
                storm = runtime.spawnTestStorm(mode, x, z);
                if (storm == null) {
                    // The auto-spawner may already have filled the cap. For a debug spawn, replace the current
                    // field with the requested test storm instead of failing the command.
                    runtime.clearWeather();
                    storm = runtime.spawnTestStorm(mode, x, z);
                }
                if (storm == null) {
                    throw new CommandException("Could not spawn a test storm (storm cap/config).");
                }
                if (tornadoSpawn) {
                    tornado = matureTornado ? runtime.simulation()
                        .spawnMatureTestTornado(storm)
                        : runtime.simulation()
                            .forceTornadoGenesis(storm);
                    if (tornado == null) {
                        throw new CommandException(
                            "Could not force a linked " + (matureTornado ? "mature " : "")
                                + "tornado (weather.tornado config/caps).");
                    }
                }
            }
            if (tornado != null) {
                sender.addChatMessage(
                    new ChatComponentText(
                        "Spawned mature " + mode
                            + " storm #"
                            + storm.id()
                            + (matureTornado ? " with linked MATURE TORNADO #" : " with linked TORNADO #")
                            + tornado.id()
                            + " at "
                            + MathHelper.floor_double(tornado.x())
                            + ", "
                            + MathHelper.floor_double(tornado.z())
                            + " state="
                            + tornado.stage()
                            + " radius="
                            + Math.round(tornado.radiusMeters())
                            + " ef="
                            + tornado.intensity()
                                .label()));
            } else {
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
            }
            sendWeatherStatus(sender, runtime);
            return;
        }

        if ("clear".equalsIgnoreCase(action) || "stop".equalsIgnoreCase(action)) {
            requireOp(sender);
            runtime.clearWeather();
            sender.addChatMessage(new ChatComponentText("Weather runtime cleared; global projection set dry."));
            sendWeatherStatus(sender, runtime);
            return;
        }

        throw new CommandException(getCommandUsage(sender));
    }

    private void processWeatherTrack(ICommandSender sender, ServerWeatherRuntime runtime, String[] args) {
        double[] p = position(sender);
        if (args.length >= 3) {
            long id;
            try {
                id = Long.parseLong(args[2]);
            } catch (NumberFormatException e) {
                throw new CommandException("Track id must be a number.");
            }
            Storm storm = runtime.stormById(id);
            if (storm == null) throw new CommandException("No storm with id " + id + ".");
            sendLines(sender, trackSummary(runtime, storm, p[0], p[1]), "  ");
            return;
        }
        Storm nearest = runtime.nearestStorm(p[0], p[1], Config.awarenessRangeBlocks);
        if (nearest == null) {
            sender.addChatMessage(new ChatComponentText("No storm nearby."));
            return;
        }
        sendLines(sender, trackSummary(runtime, nearest, p[0], p[1]), "  ");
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

        sender.addChatMessage(
            new ChatComponentText(
                "M6.2f monitors: hazards=" + Config.hazardConfig().enabled
                    + " warnings="
                    + Config.warningConfig().enabled
                    + " verification="
                    + Config.verificationConfig().enabled
                    + (runtime == null ? ""
                        : " activeHazards=" + runtime.activeHazards()
                            .size()
                            + " activeWarnings="
                            + runtime.activeWarnings()
                                .size()
                            + " verificationForecasts="
                            + runtime.verificationSummary().forecastRecords)));
        if (DebugWeather.isActive(world)) {
            sender.addChatMessage(new ChatComponentText("Debug probe: " + DebugWeather.status(world)));
        } else {
            sender.addChatMessage(new ChatComponentText("Debug probe: inactive."));
        }
        sender.addChatMessage(
            new ChatComponentText(
                "Exposure: enabled=" + Config.enableExposure
                    + " effects="
                    + Config.enableExposureEffects
                    + " trackedPlayers="
                    + PlayerExposureManager.trackedCount(world)
                    + " snowAccumulation="
                    + Config.enableSnowAccumulation));
    }

    private static final class RuntimeAccess {

        private RuntimeAccess() {}

        private static ServerWeatherRuntime require(ICommandSender sender, World world) {
            if (!(world instanceof WorldServer)) throw new CommandException("Weather runtime is server-only.");
            ServerWeatherRuntime runtime = WeatherRuntimeManager.ensureRuntime((WorldServer) world);
            if (runtime == null) {
                throw new CommandException(
                    "Simulation runtime is disabled or not ready. Set Enable Simulation Runtime=true and restart.");
            }
            return runtime;
        }
    }

    private void sendWeatherStatus(ICommandSender sender, ServerWeatherRuntime runtime) {
        sender.addChatMessage(new ChatComponentText("Weather runtime:"));
        sendLines(sender, runtime.status(), "  ");
        sender.addChatMessage(new ChatComponentText(supercellStatus(runtime)));
        sender.addChatMessage(new ChatComponentText(tornadoStatus(runtime)));
        sender.addChatMessage(new ChatComponentText(lightningStatus(runtime)));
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

    private static String supercellStatus(ServerWeatherRuntime runtime) {
        int activeSupercells = 0;
        double maxRotation = 0.0D;
        StormRotation.Stage strongestStage = null;
        for (Storm storm : runtime.simulation()
            .field()
            .storms()) {
            if (!storm.active() || storm.mode() != StormMode.SUPERCELL) continue;
            activeSupercells++;
            StormRotation rotation = storm.rotation();
            double strength = rotation == null ? 0.0D : rotation.updraftRotation01();
            if (strongestStage == null || strength > maxRotation) {
                maxRotation = strength;
                strongestStage = rotation == null ? StormRotation.Stage.NASCENT : rotation.stage();
            }
        }
        int splitEvents = 0;
        for (SimulationEvent event : runtime.events()) {
            if (event.type == SimulationEvent.Type.SPLIT) splitEvents++;
        }
        return String.format(
            java.util.Locale.ROOT,
            "  supercells: active=%d maxRotation=%.2f stage=%s splitEvents=%d",
            activeSupercells,
            maxRotation,
            strongestStage == null ? "NONE" : strongestStage.name(),
            splitEvents);
    }

    private static String tornadoStatus(ServerWeatherRuntime runtime) {
        return tornadoStatus(
            runtime.simulation()
                .tornados(),
            runtime.events());
    }

    static String tornadoStatus(List<Tornado> tornados, List<SimulationEvent> events) {
        int active = 0;
        double maxStrength = 0.0D;
        double maxPeakWind = 0.0D;
        if (tornados != null) {
            for (Tornado tornado : tornados) {
                if (tornado == null || tornado.finished()) continue;
                active++;
                maxStrength = Math.max(maxStrength, tornado.strength());
                maxPeakWind = Math.max(maxPeakWind, tornado.peakWindMps());
            }
        }
        int tornadoEvents = 0;
        if (events != null) {
            for (SimulationEvent event : events) {
                if (event != null && event.isTornado()) tornadoEvents++;
            }
        }
        return String.format(
            java.util.Locale.ROOT,
            "  tornadoes: active=%d maxStrength=%.2f peakEF=%s peakWind=%.0fmps events=%d",
            active,
            maxStrength,
            TornadoIntensity.fromPeakWindMps(maxPeakWind)
                .label(),
            maxPeakWind,
            tornadoEvents);
    }

    static String lightningStatus(ServerWeatherRuntime runtime) {
        if (runtime == null) return "  lightning: n/a";
        int electrified = 0;
        double maxCharge = 0.0D;
        for (Storm storm : runtime.simulation()
            .field()
            .storms()) {
            if (!storm.active()) continue;
            if (storm.isElectrified()) electrified++;
            maxCharge = Math.max(maxCharge, storm.electrificationCharge01());
        }
        return String.format(
            java.util.Locale.ROOT,
            "  lightning: total=%d IC=%d CC=%d CG=%d electrifiedStorms=%d maxCharge=%.2f activeStrikes=%d",
            runtime.simulation()
                .lightningCount(),
            runtime.simulation()
                .intraCloudCount(),
            runtime.simulation()
                .cloudToCloudCount(),
            runtime.simulation()
                .cloudToGroundCount(),
            electrified,
            maxCharge,
            runtime.simulation()
                .lightningStrikes()
                .size());
    }

    static String tornadoDiagnostics(Storm parent, List<Tornado> tornados) {
        if (parent == null || tornados == null) return "";
        StringBuilder out = new StringBuilder();
        for (Tornado tornado : tornados) {
            if (tornado == null || tornado.parentStormId() != parent.id()) continue;
            TornadoTrack track = TornadoTrackFactory.fromTornado(tornado, parent);
            if (track == null) continue;
            out.append(
                String.format(
                    java.util.Locale.ROOT,
                    "\n  tornado[%d]=state=%s strength=%.2f radius=%.0fm height=%.0fm condensed=%.2f wind=%.0fm/s peakWind=%.0fm/s ef=%s age=%.0fs",
                    track.id,
                    track.stage,
                    track.strength01,
                    track.radiusMeters,
                    track.heightMeters,
                    track.condensation01,
                    track.windMps,
                    track.peakWindMps,
                    track.efProxy.label(),
                    track.ageSeconds));
            if (!track.simulated) out.append(" simulated=false");
        }
        return out.toString();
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
