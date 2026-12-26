package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.util.List;
import java.util.Locale;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;

/** Local, throttled siren warning. It never changes weather or damages blocks/entities. */
public final class SirenWarningService {

    private static final WarningThrottle THROTTLE = new WarningThrottle();

    private SirenWarningService() {}

    public static void trigger(World world, int x, int y, int z) {
        if (!(world instanceof WorldServer) || !Config.enableSirenBlock) return;
        long now = world.getTotalWorldTime();
        String key = world.provider.dimensionId + ":" + x + ":" + y + ":" + z;
        if (!THROTTLE.shouldTrigger(key, now, Config.sirenCooldownTicks)) return;
        double cx = x + 0.5D;
        double cz = z + 0.5D;

        ServerWeatherRuntime runtime = WeatherRuntimeManager.runtime(world);
        if (runtime == null) runtime = WeatherRuntimeManager.ensureRuntime((WorldServer) world);
        if (Config.warningConfig().enabled) {
            triggerObservedWarning(world, runtime, x, y, z, cx, cz);
            return;
        }
        Storm nearest = null;
        double best = Double.POSITIVE_INFINITY;
        if (runtime != null) {
            for (Storm storm : runtime.simulation()
                .field()
                .storms()) {
                if (!storm.active()) continue;
                double dx = storm.x() - cx;
                double dz = storm.z() - cz;
                double distance = Math.sqrt(dx * dx + dz * dz);
                if (distance < best && distance <= Config.sirenRadiusBlocks) {
                    best = distance;
                    nearest = storm;
                }
            }
        }

        world.playSoundEffect(cx, y + 0.5D, cz, "fuzziweatherplus:ambient.siren", 1.0F, 1.0F);
        String message;
        if (nearest == null) {
            message = "Siren: no active storm within " + Math.round(Config.sirenRadiusBlocks) + " blocks.";
        } else {
            double bearing = (Math.toDegrees(Math.atan2(nearest.x() - cx, cz - nearest.z())) + 360.0D) % 360.0D;
            message = String.format(
                Locale.ROOT,
                "Siren: %s %s %s, bearing %.0f°, range %.0fm, %s",
                nearest.mode(),
                nearest.precipitationType(),
                nearest.stage(),
                bearing,
                best,
                nearest.hailIntensity() > 0.2D ? "hail possible" : "no hail");
        }
        for (Object candidate : world.playerEntities) {
            if (!(candidate instanceof EntityPlayer)) continue;
            EntityPlayer player = (EntityPlayer) candidate;
            double dx = player.posX - cx;
            double dz = player.posZ - cz;
            if (dx * dx + dz * dz <= Config.sirenRadiusBlocks * Config.sirenRadiusBlocks) {
                player.addChatMessage(new ChatComponentText(message));
            }
        }
    }

    private static void triggerObservedWarning(World world, ServerWeatherRuntime runtime, int x, int y, int z,
        double cx, double cz) {
        world.playSoundEffect(cx, y + 0.5D, cz, "fuzziweatherplus:ambient.siren", 1.0F, 1.0F);
        WarningAlert warning = null;
        double distance = Double.POSITIVE_INFINITY;
        if (runtime != null) {
            double now = runtime.simulation()
                .timeSeconds();
            warning = selectObservedWarning(runtime.activeWarnings(), now, cx, cz);
            if (warning != null) {
                distance = Math.hypot(warning.centerX - cx, warning.centerZ - cz);
            }
        }
        String message;
        if (warning == null) {
            message = "Siren: no active observed warning within " + Math.round(Config.sirenRadiusBlocks) + " blocks.";
        } else {
            message = formatObservedWarningMessage(
                warning,
                distance,
                cx,
                cz,
                runtime.simulation()
                    .timeSeconds());
        }
        for (Object candidate : world.playerEntities) {
            if (!(candidate instanceof EntityPlayer)) continue;
            EntityPlayer player = (EntityPlayer) candidate;
            double dx = player.posX - cx;
            double dz = player.posZ - cz;
            if (dx * dx + dz * dz <= Config.sirenRadiusBlocks * Config.sirenRadiusBlocks) {
                player.addChatMessage(new ChatComponentText(message));
            }
        }
    }

    /** Selects the nearest active M6.2f observed warning whose footprint reaches the siren coverage range. */
    public static WarningAlert selectObservedWarning(List<WarningAlert> warnings, double nowSeconds, double cx,
        double cz) {
        if (warnings == null) return null;
        WarningAlert best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (WarningAlert warning : warnings) {
            if (warning == null || !warning.isActiveAt(nowSeconds)) continue;
            double distance = Math.hypot(warning.centerX - cx, warning.centerZ - cz);
            if (distance > Config.sirenRadiusBlocks + Math.max(0.0D, warning.radiusMeters)) continue;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = warning;
            }
        }
        return best;
    }

    /** Formats a bounded observed-warning siren message with no future hazard or tornado prediction. */
    public static String formatObservedWarningMessage(WarningAlert warning, double distanceMeters, double cx, double cz,
        double nowSeconds) {
        if (warning == null) return "Siren: no active observed warning.";
        double bearing = (Math.toDegrees(Math.atan2(warning.centerX - cx, cz - warning.centerZ)) + 360.0D) % 360.0D;
        double remaining = Math.max(0.0D, warning.expiresAtSeconds - nowSeconds);
        return String.format(
            Locale.ROOT,
            "Siren: %s %s observed warning, confidence %.0f%%, bearing %.0f°, range %.0fm, expires in %.0fs",
            warning.type.name(),
            warning.severity.name(),
            warning.confidence01 * 100.0D,
            bearing,
            Math.max(0.0D, distanceMeters),
            remaining);
    }
}
