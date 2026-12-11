package com.mrfuzzihead.fuzziweatherplus.client.weather;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.network.MessageDebugWeather;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Client-side mirror of the debug localized-weather blobs. Updated from {@link MessageDebugWeather} on the
 * client thread; read by the debug renderer.
 */
@SideOnly(Side.CLIENT)
public final class ClientDebugWeather {

    public static final float PRECIPITATION_THRESHOLD = 0.05F;

    private static final List<Blob> BLOBS = new ArrayList<Blob>();

    private ClientDebugWeather() {}

    public static void handle(MessageDebugWeather message) {
        if (message.action == MessageDebugWeather.CLEAR) {
            if (message.dimension == Integer.MIN_VALUE) {
                BLOBS.clear();
                return;
            }
            Iterator<Blob> iterator = BLOBS.iterator();
            while (iterator.hasNext()) {
                if (iterator.next().dimension == message.dimension) iterator.remove();
            }
            return;
        }

        // A login/dimension snapshot can repeat an add; dedupe the exact same blob.
        Iterator<Blob> iterator = BLOBS.iterator();
        while (iterator.hasNext()) {
            Blob blob = iterator.next();
            if (blob.sameAs(message)) iterator.remove();
        }
        BLOBS.add(new Blob(message));
    }

    public static void clear() {
        BLOBS.clear();
    }

    public static boolean isActive(World world) {
        if (world == null) return false;
        int dimension = world.provider.dimensionId;
        for (Blob blob : BLOBS) {
            if (blob.dimension == dimension) return true;
        }
        return false;
    }

    public static float intensityAt(World world, double x, double z) {
        if (world == null) return 0.0F;
        int dimension = world.provider.dimensionId;
        float intensity = 0.0F;
        for (Blob blob : BLOBS) {
            if (blob.dimension == dimension && blob.contains(x, z)) {
                intensity = Math.max(intensity, blob.intensity);
            }
        }
        return intensity;
    }

    public static boolean isThunderingAt(World world, double x, double z) {
        return thunderStrengthAt(world, x, z) >= 1.0F;
    }

    public static float thunderStrengthAt(World world, double x, double z) {
        if (world == null) return 0.0F;
        int dimension = world.provider.dimensionId;
        for (Blob blob : BLOBS) {
            if (blob.dimension == dimension && blob.thunder && blob.contains(x, z)) return 1.0F;
        }
        return 0.0F;
    }

    /**
     * @return the live client list; the renderer must not mutate it
     */
    public static List<Blob> blobs() {
        return BLOBS;
    }

    public static final class Blob {

        public final int dimension;
        public final double x;
        public final double z;
        public final double radius;
        public final double radiusSq;
        public final float intensity;
        public final boolean forceGlobal;
        public final boolean thunder;

        private Blob(MessageDebugWeather message) {
            this.dimension = message.dimension;
            this.x = message.x;
            this.z = message.z;
            this.radius = message.radius;
            this.radiusSq = message.radius * message.radius;
            this.intensity = message.intensity;
            this.forceGlobal = message.forceGlobal;
            this.thunder = message.thunder;
        }

        public boolean contains(double otherX, double otherZ) {
            double dx = otherX - this.x;
            double dz = otherZ - this.z;
            return dx * dx + dz * dz <= this.radiusSq;
        }

        private boolean sameAs(MessageDebugWeather message) {
            return this.dimension == message.dimension && Math.abs(this.x - message.x) < 0.01D
                && Math.abs(this.z - message.z) < 0.01D
                && Math.abs(this.radius - message.radius) < 0.01D
                && Math.abs(this.intensity - message.intensity) < 0.001F
                && this.thunder == message.thunder;
        }
    }
}
