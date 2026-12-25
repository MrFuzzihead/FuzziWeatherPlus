package com.mrfuzzihead.fuzziweatherplus.client.weather;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedLightning;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedWeatherField;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Client-thread mirror of the server's production storm shapes.
 *
 * <p>
 * The server sends a shape snapshot every 10 ticks. The client keeps the previous and target shapes and
 * interpolates over the same window, so storm centres/radii/intensities do not jump at the 2 Hz packet cadence.
 * New storms fade in from zero intensity and removed storms fade out.
 * </p>
 */
@SideOnly(Side.CLIENT)
public final class ClientWeatherState {

    public static final ClientWeatherState INSTANCE = new ClientWeatherState();

    private static final int INTERPOLATION_TICKS = 10;
    private static final SyncedWeatherField FIELD = new SyncedWeatherField();
    private static final Map<Long, SyncedStorm> CURRENT = new LinkedHashMap<Long, SyncedStorm>();
    private static final Map<Long, SyncedStorm> TARGET = new LinkedHashMap<Long, SyncedStorm>();
    private static final List<SyncedLightning> LIGHTNING = new ArrayList<SyncedLightning>();
    private static final Set<String> SEEN_LIGHTNING = new HashSet<String>();
    private static SyncedAtmosphere atmosphere = SyncedAtmosphere.empty();
    private static SyncedAtmosphere targetAtmosphere = SyncedAtmosphere.empty();
    private static float flashStrength;
    private static boolean barometerPinned;
    private static int dimension = Integer.MIN_VALUE;
    private static double coreFraction = 0.55D;
    private static int interpolationTicks;
    private static boolean hasSnapshot;

    private ClientWeatherState() {}

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) tick();
    }

    public static void handle(MessageWeatherSync message) {
        if (message.action == MessageWeatherSync.CLEAR) {
            clear();
            dimension = message.dimension;
            return;
        }

        if (dimension != message.dimension) {
            clear();
            dimension = message.dimension;
        }
        coreFraction = message.coreFraction;
        targetAtmosphere = message.atmosphere == null ? SyncedAtmosphere.empty() : message.atmosphere;
        LIGHTNING.clear();
        LIGHTNING.addAll(message.lightning);
        for (SyncedLightning strike : message.lightning) {
            String key = strike.stormId + ":" + strike.timeSeconds;
            if (SEEN_LIGHTNING.add(key)) {
                flashStrength = Math.max(flashStrength, (float) strike.power);
                playThunder(strike);
            }
        }

        Map<Long, SyncedStorm> nextTargets = new LinkedHashMap<Long, SyncedStorm>();
        for (SyncedStorm storm : message.storms) {
            nextTargets.put(storm.id, storm);
        }

        if (!hasSnapshot || CURRENT.isEmpty()) {
            CURRENT.clear();
            CURRENT.putAll(nextTargets);
            TARGET.clear();
            TARGET.putAll(nextTargets);
            interpolationTicks = INTERPOLATION_TICKS;
            hasSnapshot = true;
            atmosphere = targetAtmosphere;
            FIELD.update(new ArrayList<SyncedStorm>(CURRENT.values()), coreFraction);
            return;
        }

        // Keep the current shape for a new id so it fades in instead of popping.
        for (SyncedStorm target : nextTargets.values()) {
            if (!CURRENT.containsKey(target.id)) {
                CURRENT.put(target.id, fadingIn(target));
            }
        }
        TARGET.clear();
        TARGET.putAll(nextTargets);
        interpolationTicks = 0;
    }

    /** Advances interpolation. Called from the client tick; exposed for deterministic tests. */
    static void tick() {
        if (!hasSnapshot) return;
        flashStrength *= 0.82F;
        if (flashStrength < 0.01F) flashStrength = 0.0F;
        if (interpolationTicks < INTERPOLATION_TICKS) interpolationTicks++;
        double alpha = interpolationTicks / (double) INTERPOLATION_TICKS;

        Map<Long, SyncedStorm> next = new LinkedHashMap<Long, SyncedStorm>();
        for (SyncedStorm target : TARGET.values()) {
            SyncedStorm old = CURRENT.get(target.id);
            if (old == null) {
                old = fadingIn(target);
            }
            next.put(target.id, lerp(old, target, alpha));
        }
        for (SyncedStorm old : CURRENT.values()) {
            if (TARGET.containsKey(old.id)) continue;
            float faded = (float) (old.intensity * (1.0D - alpha));
            if (faded > 0.001F) {
                next.put(old.id, fadingOut(old, faded));
            }
        }

        CURRENT.clear();
        CURRENT.putAll(next);
        atmosphere = SyncedAtmosphere.interpolate(atmosphere, targetAtmosphere, alpha);
        FIELD.update(new ArrayList<SyncedStorm>(CURRENT.values()), coreFraction);
        if (alpha >= 1.0D) {
            TARGET.clear();
            TARGET.putAll(CURRENT);
        }
    }

    public static void clear() {
        CURRENT.clear();
        TARGET.clear();
        FIELD.clear();
        LIGHTNING.clear();
        SEEN_LIGHTNING.clear();
        atmosphere = SyncedAtmosphere.empty();
        targetAtmosphere = SyncedAtmosphere.empty();
        flashStrength = 0.0F;
        barometerPinned = false;
        dimension = Integer.MIN_VALUE;
        interpolationTicks = 0;
        hasSnapshot = false;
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

    public static SyncedAtmosphere atmosphere() {
        return atmosphere;
    }

    public static boolean hasAtmosphere() {
        return !atmosphere.fronts.isEmpty() || !atmosphere.coldPools.isEmpty() || !atmosphere.pressures.isEmpty();
    }

    public static void toggleBarometer() {
        barometerPinned = !barometerPinned;
    }

    public static boolean isBarometerPinned() {
        return barometerPinned;
    }

    public static List<SyncedLightning> lightning() {
        return LIGHTNING;
    }

    public static float lightningFlash() {
        return flashStrength;
    }

    public static float thunderStrengthAt(int dimensionId) {
        if (!isActive(dimensionId)) return 0.0F;
        return Math.max(flashStrength, LIGHTNING.isEmpty() ? 0.0F : 1.0F);
    }

    public static SyncedStorm nearestStorm(double x, double z, double maxDistance) {
        SyncedStorm nearest = null;
        double best = maxDistance * maxDistance;
        for (SyncedStorm storm : FIELD.storms()) {
            double dx = storm.x - x;
            double dz = storm.z - z;
            double distance = dx * dx + dz * dz;
            if (distance <= best) {
                best = distance;
                nearest = storm;
            }
        }
        return nearest;
    }

    public static SyncedAtmosphere.Wind nearestWind(double x, double z) {
        SyncedAtmosphere.Wind nearest = null;
        double best = Double.POSITIVE_INFINITY;
        for (SyncedAtmosphere.Wind wind : atmosphere.winds) {
            double dx = wind.x - x;
            double dz = wind.z - z;
            double distance = dx * dx + dz * dz;
            if (distance < best) {
                best = distance;
                nearest = wind;
            }
        }
        return nearest;
    }

    private static void playThunder(SyncedLightning strike) {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.theWorld == null || mc.thePlayer == null) return;
            mc.theWorld.playSound(
                strike.x,
                mc.thePlayer.posY + 32.0D,
                strike.z,
                "ambient.weather.thunder",
                1.0F,
                0.7F + 0.2F * (float) strike.power,
                false);
        } catch (Throwable ignored) {
            // Headless unit tests and a client that is still loading do not have an audio device yet.
        }
    }

    static PrecipitationType typeAt(int dimensionId, double x, double z) {
        if (!isActive(dimensionId)) return PrecipitationType.RAIN;
        return FIELD.typeAt(x, z);
    }

    public static PrecipitationType typeAt(World world, double x, double z) {
        if (!isActive(world)) return PrecipitationType.RAIN;
        return FIELD.typeAt(x, z);
    }

    private static SyncedStorm fadingIn(SyncedStorm target) {
        return new SyncedStorm(
            target.id,
            target.x,
            target.z,
            target.radius,
            0.0F,
            target.precipitationType,
            target.mode,
            target.hail,
            target.elongation,
            target.orientation,
            target.stage,
            target.velocityXMps,
            target.velocityZMps,
            target.remainingSeconds,
            target.hazard,
            target.simulated,
            target.organization01,
            target.bowApex01,
            target.rearInflowNotch01,
            target.windSwathLengthMeters,
            target.windSwathPeakMps,
            target.moverHand,
            target.mesocycloneStage,
            target.updraftRotation01,
            target.mesocycloneRadiusMeters,
            target.tiltX,
            target.tiltZ,
            target.occlusion01,
            target.rfdNotch01,
            target.hookEcho01,
            target.wallCloud01,
            target.inflow01,
            target.outflow01,
            target.overshootingTop01);
    }

    private static SyncedStorm fadingOut(SyncedStorm old, float faded) {
        return new SyncedStorm(
            old.id,
            old.x,
            old.z,
            old.radius,
            faded,
            old.precipitationType,
            old.mode,
            old.hail,
            old.elongation,
            old.orientation,
            old.stage,
            old.velocityXMps,
            old.velocityZMps,
            old.remainingSeconds,
            old.hazard,
            old.simulated,
            old.organization01,
            old.bowApex01,
            old.rearInflowNotch01,
            old.windSwathLengthMeters,
            old.windSwathPeakMps,
            old.moverHand,
            old.mesocycloneStage,
            old.updraftRotation01,
            old.mesocycloneRadiusMeters,
            old.tiltX,
            old.tiltZ,
            old.occlusion01,
            old.rfdNotch01,
            old.hookEcho01,
            old.wallCloud01,
            old.inflow01,
            old.outflow01,
            old.overshootingTop01);
    }

    private static SyncedStorm lerp(SyncedStorm from, SyncedStorm to, double alpha) {
        double t = Math.max(0.0D, Math.min(1.0D, alpha));
        float orientation = (float) interpolateAngle(from.orientation, to.orientation, t);
        return new SyncedStorm(
            to.id,
            from.x + (to.x - from.x) * t,
            from.z + (to.z - from.z) * t,
            from.radius + (to.radius - from.radius) * t,
            (float) (from.intensity + (to.intensity - from.intensity) * t),
            to.precipitationType,
            to.mode,
            (float) (from.hail + (to.hail - from.hail) * t),
            (float) (from.elongation + (to.elongation - from.elongation) * t),
            orientation,
            to.stage,
            from.velocityXMps + (to.velocityXMps - from.velocityXMps) * t,
            from.velocityZMps + (to.velocityZMps - from.velocityZMps) * t,
            from.remainingSeconds + (to.remainingSeconds - from.remainingSeconds) * t,
            (float) (from.hazard + (to.hazard - from.hazard) * t),
            to.simulated,
            (float) (from.organization01 + (to.organization01 - from.organization01) * t),
            (float) (from.bowApex01 + (to.bowApex01 - from.bowApex01) * t),
            (float) (from.rearInflowNotch01 + (to.rearInflowNotch01 - from.rearInflowNotch01) * t),
            from.windSwathLengthMeters + (to.windSwathLengthMeters - from.windSwathLengthMeters) * t,
            from.windSwathPeakMps + (to.windSwathPeakMps - from.windSwathPeakMps) * t,
            to.moverHand,
            to.mesocycloneStage,
            (float) (from.updraftRotation01 + (to.updraftRotation01 - from.updraftRotation01) * t),
            (float) (from.mesocycloneRadiusMeters + (to.mesocycloneRadiusMeters - from.mesocycloneRadiusMeters) * t),
            (float) (from.tiltX + (to.tiltX - from.tiltX) * t),
            (float) (from.tiltZ + (to.tiltZ - from.tiltZ) * t),
            (float) (from.occlusion01 + (to.occlusion01 - from.occlusion01) * t),
            (float) (from.rfdNotch01 + (to.rfdNotch01 - from.rfdNotch01) * t),
            (float) (from.hookEcho01 + (to.hookEcho01 - from.hookEcho01) * t),
            (float) (from.wallCloud01 + (to.wallCloud01 - from.wallCloud01) * t),
            (float) (from.inflow01 + (to.inflow01 - from.inflow01) * t),
            (float) (from.outflow01 + (to.outflow01 - from.outflow01) * t),
            (float) (from.overshootingTop01 + (to.overshootingTop01 - from.overshootingTop01) * t));
    }

    private static double interpolateAngle(float from, float to, double t) {
        double delta = Math.atan2(Math.sin(to - from), Math.cos(to - from));
        return from + delta * t;
    }
}
