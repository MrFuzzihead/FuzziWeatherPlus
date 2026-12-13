package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;

/** Local, throttled siren warning. It never changes weather or damages blocks/entities. */
public final class SirenWarningService {

    private static final Map<String, Long> LAST_TRIGGER = new HashMap<String, Long>();

    private SirenWarningService() {}

    public static void trigger(World world, int x, int y, int z) {
        if (!(world instanceof WorldServer) || !Config.enableSirenBlock) return;
        long now = world.getTotalWorldTime();
        String key = world.provider.dimensionId + ":" + x + ":" + y + ":" + z;
        Long last = LAST_TRIGGER.get(key);
        if (last != null && now - last < Config.sirenCooldownTicks) return;
        LAST_TRIGGER.put(key, now);

        ServerWeatherRuntime runtime = WeatherRuntimeManager.runtime(world);
        if (runtime == null) runtime = WeatherRuntimeManager.ensureRuntime((WorldServer) world);
        Storm nearest = null;
        double best = Double.POSITIVE_INFINITY;
        double cx = x + 0.5D;
        double cz = z + 0.5D;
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
}
