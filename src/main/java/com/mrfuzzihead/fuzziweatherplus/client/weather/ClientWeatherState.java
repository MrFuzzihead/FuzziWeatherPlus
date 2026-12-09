package com.mrfuzzihead.fuzziweatherplus.client.weather;

import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedWeatherField;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Client-thread mirror of the server's production storm shapes. */
@SideOnly(Side.CLIENT)
public final class ClientWeatherState {

    private static final SyncedWeatherField FIELD = new SyncedWeatherField();
    private static int dimension = Integer.MIN_VALUE;

    private ClientWeatherState() {}

    public static void handle(MessageWeatherSync message) {
        dimension = message.dimension;
        if (message.action == MessageWeatherSync.CLEAR) {
            FIELD.clear();
        } else {
            FIELD.update(message.storms, message.coreFraction);
        }
    }

    public static void clear() {
        FIELD.clear();
        dimension = Integer.MIN_VALUE;
    }

    public static boolean isActive(World world) {
        return world != null && isActive(world.provider.dimensionId);
    }

    static boolean isActive(int dimensionId) {
        return dimension == dimensionId && FIELD.isActive();
    }

    public static float intensityAt(World world, double x, double z) {
        return world == null ? 0.0F : intensityAt(world.provider.dimensionId, x, z);
    }

    static float intensityAt(int dimensionId, double x, double z) {
        if (!isActive(dimensionId)) return 0.0F;
        return (float) FIELD.intensityAt(x, z);
    }

    public static SyncedWeatherField field() {
        return FIELD;
    }
}
