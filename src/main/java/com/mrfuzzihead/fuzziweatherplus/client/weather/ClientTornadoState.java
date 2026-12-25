package com.mrfuzzihead.fuzziweatherplus.client.weather;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.network.MessageTornadoSync;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Client-thread mirror of the server's active tornadoes.
 *
 * <p>
 * The server sends a snapshot every sync interval. The client keeps current and target shapes keyed by tornado id
 * and interpolates continuous fields over the same ten-tick window as weather shapes. New tornadoes fade in from
 * zero strength and condensation, removed tornadoes fade out their strength, condensation and height before being
 * dropped, and discrete presentation fields (stage, EF proxy, simulated flag) come from the latest target.
 * </p>
 */
@SideOnly(Side.CLIENT)
public final class ClientTornadoState {

    public static final ClientTornadoState INSTANCE = new ClientTornadoState();

    private static final int INTERPOLATION_TICKS = 10;
    private static final float REMOVAL_STRENGTH_THRESHOLD = 0.001F;
    private static final float REMOVAL_HEIGHT_THRESHOLD = 0.01F;

    private static final Map<Long, SyncedTornado> CURRENT = new LinkedHashMap<Long, SyncedTornado>();
    private static final Map<Long, SyncedTornado> TARGET = new LinkedHashMap<Long, SyncedTornado>();
    private static int dimension = Integer.MIN_VALUE;
    private static int interpolationTicks;
    private static boolean hasSnapshot;

    private ClientTornadoState() {}

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc;
        try {
            mc = Minecraft.getMinecraft();
        } catch (Throwable ignored) {
            clear();
            return;
        }
        if (mc == null || mc.theWorld == null) {
            clear();
            return;
        }
        if (dimension != Integer.MIN_VALUE && dimension != mc.theWorld.provider.dimensionId) {
            clear();
        }
        tick();
    }

    /** Applies a server snapshot or clear message on the client thread. */
    public static void handle(MessageTornadoSync message) {
        if (message == null) return;
        if (message.action == MessageTornadoSync.CLEAR) {
            clear();
            dimension = message.dimension;
            return;
        }
        if (message.action != MessageTornadoSync.SNAPSHOT) return;

        if (dimension != message.dimension) {
            clear();
            dimension = message.dimension;
        }

        Map<Long, SyncedTornado> nextTargets = new LinkedHashMap<Long, SyncedTornado>();
        if (message.tornados != null) {
            for (SyncedTornado tornado : message.tornados) {
                if (tornado != null) nextTargets.put(tornado.id, tornado);
            }
        }

        if (!hasSnapshot || CURRENT.isEmpty()) {
            CURRENT.clear();
            CURRENT.putAll(nextTargets);
            TARGET.clear();
            TARGET.putAll(nextTargets);
            interpolationTicks = INTERPOLATION_TICKS;
            hasSnapshot = true;
            return;
        }

        // Keep a zero-strength seed for new ids so they fade in instead of popping.
        for (SyncedTornado target : nextTargets.values()) {
            if (!CURRENT.containsKey(target.id)) {
                CURRENT.put(target.id, fadingIn(target));
            }
        }
        TARGET.clear();
        TARGET.putAll(nextTargets);
        interpolationTicks = 0;
    }

    /** Advances interpolation. Called from the client tick; exposed for deterministic tests. */
    public static void tick() {
        if (!hasSnapshot) return;
        if (interpolationTicks < INTERPOLATION_TICKS) interpolationTicks++;
        double alpha = interpolationTicks / (double) INTERPOLATION_TICKS;

        Map<Long, SyncedTornado> next = new LinkedHashMap<Long, SyncedTornado>();
        for (SyncedTornado target : TARGET.values()) {
            SyncedTornado old = CURRENT.get(target.id);
            if (old == null) old = fadingIn(target);
            next.put(target.id, lerp(old, target, alpha));
        }
        for (SyncedTornado old : CURRENT.values()) {
            if (TARGET.containsKey(old.id)) continue;
            SyncedTornado faded = fadingOut(old, alpha);
            if (faded != null) next.put(old.id, faded);
        }

        CURRENT.clear();
        CURRENT.putAll(next);
        if (alpha >= 1.0D) {
            TARGET.clear();
            TARGET.putAll(CURRENT);
        }
    }

    public static void clear() {
        CURRENT.clear();
        TARGET.clear();
        dimension = Integer.MIN_VALUE;
        interpolationTicks = 0;
        hasSnapshot = false;
    }

    public static int dimension() {
        return dimension;
    }

    public static boolean isActive(World world) {
        return world != null && isActive(world.provider.dimensionId);
    }

    public static boolean isActive(int dimensionId) {
        return dimension == dimensionId && !CURRENT.isEmpty();
    }

    /** Immutable snapshot of the current interpolated tornadoes in insertion order. */
    public static List<SyncedTornado> tornados() {
        return Collections.unmodifiableList(new ArrayList<SyncedTornado>(CURRENT.values()));
    }

    public static SyncedTornado nearestTornado(double x, double z, double maxDistance) {
        if (Double.isNaN(maxDistance) || maxDistance < 0.0D) return null;
        double best = maxDistance * maxDistance;
        SyncedTornado nearest = null;
        for (SyncedTornado tornado : CURRENT.values()) {
            double dx = tornado.x - x;
            double dz = tornado.z - z;
            double distance = dx * dx + dz * dz;
            if (distance <= best) {
                best = distance;
                nearest = tornado;
            }
        }
        return nearest;
    }

    private static SyncedTornado fadingIn(SyncedTornado target) {
        return new SyncedTornado(
            target.id,
            target.parentStormId,
            target.x,
            target.z,
            target.velocityXMps,
            target.velocityZMps,
            target.ageSeconds,
            target.stage,
            0.0F,
            target.radiusMeters,
            target.heightMeters,
            target.tiltX,
            target.tiltZ,
            0.0F,
            target.windMps,
            target.peakWindMps,
            target.efProxy,
            target.simulated);
    }

    private static SyncedTornado fadingOut(SyncedTornado old, double alpha) {
        double remain = Math.max(0.0D, 1.0D - Math.max(0.0D, Math.min(1.0D, alpha)));
        float strength = (float) (old.strength01 * remain);
        float condensation = (float) (old.condensation01 * remain);
        float height = (float) (old.heightMeters * remain);
        if (strength <= REMOVAL_STRENGTH_THRESHOLD && condensation <= REMOVAL_STRENGTH_THRESHOLD
            && height <= REMOVAL_HEIGHT_THRESHOLD) {
            return null;
        }
        return new SyncedTornado(
            old.id,
            old.parentStormId,
            old.x,
            old.z,
            old.velocityXMps,
            old.velocityZMps,
            old.ageSeconds,
            old.stage,
            strength,
            old.radiusMeters,
            height,
            old.tiltX,
            old.tiltZ,
            condensation,
            old.windMps,
            old.peakWindMps,
            old.efProxy,
            old.simulated);
    }

    private static SyncedTornado lerp(SyncedTornado from, SyncedTornado to, double alpha) {
        double t = Math.max(0.0D, Math.min(1.0D, alpha));
        return new SyncedTornado(
            to.id,
            to.parentStormId,
            lerp(from.x, to.x, t),
            lerp(from.z, to.z, t),
            lerp(from.velocityXMps, to.velocityXMps, t),
            lerp(from.velocityZMps, to.velocityZMps, t),
            lerp(from.ageSeconds, to.ageSeconds, t),
            to.stage,
            (float) lerp(from.strength01, to.strength01, t),
            (float) lerp(from.radiusMeters, to.radiusMeters, t),
            (float) lerp(from.heightMeters, to.heightMeters, t),
            (float) lerp(from.tiltX, to.tiltX, t),
            (float) lerp(from.tiltZ, to.tiltZ, t),
            (float) lerp(from.condensation01, to.condensation01, t),
            (float) lerp(from.windMps, to.windMps, t),
            (float) lerp(from.peakWindMps, to.peakWindMps, t),
            to.efProxy,
            to.simulated);
    }

    private static double lerp(double from, double to, double alpha) {
        return from + (to - from) * alpha;
    }
}
