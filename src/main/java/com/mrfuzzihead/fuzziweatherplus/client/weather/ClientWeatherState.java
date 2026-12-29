package com.mrfuzzihead.fuzziweatherplus.client.weather;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.network.MessageWarningSync;
import com.mrfuzzihead.fuzziweatherplus.network.MessageWeatherSync;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningState;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningAudioDelay;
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
    private static final double WARNING_TICK_SECONDS = 0.05D;
    private static final SyncedWeatherField FIELD = new SyncedWeatherField();
    private static final Map<Long, SyncedStorm> CURRENT = new LinkedHashMap<Long, SyncedStorm>();
    private static final Map<Long, SyncedStorm> TARGET = new LinkedHashMap<Long, SyncedStorm>();
    private static final List<SyncedLightning> LIGHTNING = new ArrayList<SyncedLightning>();
    private static final Set<String> SEEN_LIGHTNING = new HashSet<String>();
    private static final List<PendingThunder> THUNDER_QUEUE = new ArrayList<PendingThunder>();
    private static long clientTickCount;
    private static SyncedAtmosphere atmosphere = SyncedAtmosphere.empty();
    private static SyncedAtmosphere targetAtmosphere = SyncedAtmosphere.empty();
    private static float flashStrength;
    private static boolean barometerPinned;
    private static int dimension = Integer.MIN_VALUE;
    private static double coreFraction = 0.55D;
    private static int interpolationTicks;
    private static boolean hasSnapshot;
    private static final List<WarningAlert> WARNINGS = new ArrayList<WarningAlert>();
    private static final List<ObservedHazard> HAZARDS = new ArrayList<ObservedHazard>();
    private static int warningDimension = Integer.MIN_VALUE;
    private static double warningBaseServerTimeSeconds;
    private static double warningElapsedSeconds;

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
            if (warningDimension != message.dimension) clearWarnings();
            clearStormState();
            dimension = message.dimension;
        }
        coreFraction = message.coreFraction;
        targetAtmosphere = message.atmosphere == null ? SyncedAtmosphere.empty() : message.atmosphere;
        LIGHTNING.clear();
        LIGHTNING.addAll(message.lightning);
        for (SyncedLightning strike : message.lightning) {
            String key = strike.id > 0L ? "id:" + strike.id : strike.stormId + ":" + strike.timeSeconds;
            if (SEEN_LIGHTNING.add(key)) {
                flashStrength = Math.max(flashStrength, (float) strike.power);
                scheduleThunder(strike);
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

    /** Advances interpolation. Called from the client tick; public for deterministic tests/game-test hooks. */
    public static void tick() {
        advanceWarningClock();
        clientTickCount++;
        playDueThunder();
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
        clearStormState();
        clearWarnings();
    }

    private static void clearStormState() {
        CURRENT.clear();
        TARGET.clear();
        FIELD.clear();
        LIGHTNING.clear();
        SEEN_LIGHTNING.clear();
        THUNDER_QUEUE.clear();
        clientTickCount = 0L;
        atmosphere = SyncedAtmosphere.empty();
        targetAtmosphere = SyncedAtmosphere.empty();
        flashStrength = 0.0F;
        barometerPinned = false;
        dimension = Integer.MIN_VALUE;
        interpolationTicks = 0;
        hasSnapshot = false;
    }

    /** Clears only the stored observed warnings/hazards and their local clock. */
    public static void clearWarnings() {
        WARNINGS.clear();
        HAZARDS.clear();
        warningDimension = Integer.MIN_VALUE;
        warningBaseServerTimeSeconds = 0.0D;
        warningElapsedSeconds = 0.0D;
    }

    /** Applies a versioned observed-warning/hazard snapshot from the server on the client thread. */
    public static void handle(MessageWarningSync message) {
        if (message == null) return;
        if (message.action == MessageWarningSync.CLEAR) {
            clearWarnings();
            warningDimension = message.dimension;
            return;
        }
        if (message.action != MessageWarningSync.SNAPSHOT) return;

        if (warningDimension != message.dimension) {
            clearWarnings();
            warningDimension = message.dimension;
        }
        WARNINGS.clear();
        HAZARDS.clear();
        if (message.warnings != null) {
            int warningCount = Math.min(MessageWarningSync.MAX_WARNINGS, message.warnings.size());
            for (int i = 0; i < warningCount; i++) {
                WarningAlert warning = message.warnings.get(i);
                if (warning != null) WARNINGS.add(warning);
            }
        }
        if (message.hazards != null) {
            int hazardCount = Math.min(MessageWarningSync.MAX_HAZARDS, message.hazards.size());
            for (int i = 0; i < hazardCount; i++) {
                ObservedHazard hazard = message.hazards.get(i);
                if (hazard != null) HAZARDS.add(hazard);
            }
        }
        warningBaseServerTimeSeconds = sanitizeTime(message.serverTimeSeconds);
        warningElapsedSeconds = 0.0D;
        pruneExpiredWarnings();
    }

    /** Current warning clock: server snapshot time plus locally elapsed client seconds. */
    public static double warningTimeSeconds() {
        return warningBaseServerTimeSeconds + warningElapsedSeconds;
    }

    private static void advanceWarningClock() {
        if (warningDimension == Integer.MIN_VALUE) return;
        if (WARNINGS.isEmpty() && HAZARDS.isEmpty()) return;
        warningElapsedSeconds += WARNING_TICK_SECONDS;
        pruneExpiredWarnings();
    }

    private static void pruneExpiredWarnings() {
        double now = warningTimeSeconds();
        for (int i = WARNINGS.size() - 1; i >= 0; i--) {
            WarningAlert warning = WARNINGS.get(i);
            if (warning == null || !warning.active
                || warning.state == WarningState.EXPIRED
                || warning.expiresAtSeconds < now) {
                WARNINGS.remove(i);
            }
        }
        for (int i = HAZARDS.size() - 1; i >= 0; i--) {
            ObservedHazard hazard = HAZARDS.get(i);
            if (hazard == null || !hazard.active || hazard.expiresAtSeconds < now) {
                HAZARDS.remove(i);
            }
        }
    }

    public static int warningDimension() {
        return warningDimension;
    }

    public static List<WarningAlert> activeWarnings() {
        pruneExpiredWarnings();
        return new ArrayList<WarningAlert>(WARNINGS);
    }

    public static List<WarningAlert> activeWarnings(int dimensionId) {
        if (warningDimension != dimensionId) return new ArrayList<WarningAlert>();
        return activeWarnings();
    }

    public static List<WarningAlert> activeWarnings(World world) {
        if (world == null || world.provider == null) return new ArrayList<WarningAlert>();
        return activeWarnings(world.provider.dimensionId);
    }

    public static List<ObservedHazard> activeHazards() {
        pruneExpiredWarnings();
        return new ArrayList<ObservedHazard>(HAZARDS);
    }

    public static List<ObservedHazard> activeHazards(int dimensionId) {
        if (warningDimension != dimensionId) return new ArrayList<ObservedHazard>();
        return activeHazards();
    }

    public static List<ObservedHazard> activeHazards(World world) {
        if (world == null || world.provider == null) return new ArrayList<ObservedHazard>();
        return activeHazards(world.provider.dimensionId);
    }

    public static boolean hasWarnings(World world) {
        if (world == null || world.provider == null) return false;
        return hasWarnings(world.provider.dimensionId);
    }

    public static boolean hasWarnings(int dimensionId) {
        return !activeWarnings(dimensionId).isEmpty();
    }

    /**
     * Readable debug lines for the active observed warnings. Returns an empty list when no warning snapshot exists,
     * the world is for another dimension, or every warning has expired.
     */
    public static List<String> debugWarningLines(World world) {
        if (world == null || world.provider == null) return new ArrayList<String>();
        return debugWarningLines(world.provider.dimensionId);
    }

    public static List<String> debugWarningLines(int dimensionId) {
        List<String> lines = new ArrayList<String>();
        if (warningDimension != dimensionId) return lines;
        pruneExpiredWarnings();
        double now = warningTimeSeconds();
        for (WarningAlert warning : WARNINGS) {
            lines.add(formatWarningLine(warning, now));
        }
        return lines;
    }

    private static String formatWarningLine(WarningAlert warning, double nowSeconds) {
        double remainingSeconds = Math.max(0.0D, warning.expiresAtSeconds - nowSeconds);
        String summary = warning.summary == null ? "" : warning.summary;
        return String.format(
            Locale.ROOT,
            "#%d %s %s %s confidence=%.2f expires=%.0fs | %s",
            warning.id,
            warning.type.name(),
            warning.severity.name(),
            warning.state.name(),
            warning.confidence01,
            remainingSeconds,
            summary);
    }

    private static double sanitizeTime(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value) || value < 0.0D) return 0.0D;
        return value;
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
        if (dimension != dimensionId) return 0.0F;
        for (SyncedStorm storm : FIELD.storms()) {
            if (storm.simulated && storm.electrified) return 1.0F;
        }
        return LIGHTNING.isEmpty() && flashStrength <= 0.0F ? 0.0F : 1.0F;
    }

    public static float thunderStrengthAt(int dimensionId, double x, double z) {
        if (dimension != dimensionId) return 0.0F;
        for (SyncedStorm storm : FIELD.storms()) {
            if (!storm.simulated || !storm.electrified) continue;
            double dx = storm.x - x;
            double dz = storm.z - z;
            if (dx * dx + dz * dz <= storm.radius * storm.radius) return 1.0F;
        }
        float strength = 0.0F;
        for (SyncedLightning strike : LIGHTNING) {
            double dx = strike.x - x;
            double dz = strike.z - z;
            if (dx * dx + dz * dz <= 768.0D * 768.0D) {
                strength = Math.max(strength, (float) strike.power);
            }
        }
        return strength;
    }

    public static int thunderDelayTicks(double distanceMeters) {
        return LightningAudioDelay.delayTicks(distanceMeters);
    }

    public static int pendingThunderCount() {
        return THUNDER_QUEUE.size();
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

    private static void scheduleThunder(SyncedLightning strike) {
        if (strike == null) return;
        double distance = 0.0D;
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc != null && mc.thePlayer != null) {
                distance = Math.hypot(strike.x - mc.thePlayer.posX, strike.z - mc.thePlayer.posZ);
            }
        } catch (Throwable ignored) {
            distance = 0.0D;
        }
        int delay = LightningAudioDelay.delayTicks(distance);
        if (delay <= 0) {
            playThunder(strike, distance);
        } else {
            THUNDER_QUEUE.add(new PendingThunder(clientTickCount + delay, strike, distance));
        }
    }

    private static void playDueThunder() {
        for (int i = THUNDER_QUEUE.size() - 1; i >= 0; i--) {
            PendingThunder pending = THUNDER_QUEUE.get(i);
            if (pending.dueTick > clientTickCount) continue;
            THUNDER_QUEUE.remove(i);
            playThunder(pending.strike, pending.distanceMeters);
        }
    }

    private static void playThunder(SyncedLightning strike, double distanceMeters) {
        try {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.theWorld == null || mc.thePlayer == null) return;
            // Play at the listener's ear position so vanilla's 16-block positional attenuation does not
            // cancel the sound; desired loudness is encoded explicitly in the volume argument instead.
            playThunderSound(
                mc.theWorld,
                mc.thePlayer.posX,
                mc.thePlayer.posY + mc.thePlayer.getEyeHeight(),
                mc.thePlayer.posZ,
                distanceMeters,
                (float) strike.power);
        } catch (Throwable ignored) {
            // Headless unit tests and a client that is still loading do not have an audio device yet.
        }
    }

    /**
     * Plays thunder at the listener with explicit distance/power-scaled volume. Playing at the listener avoids
     * vanilla's 16-block positional cut-off while near strikes rumble loudly and distant storm strikes arrive quieter
     * after their speed-of-sound delay.
     */
    static void playThunderSound(net.minecraft.world.World world, double listenerX, double listenerY, double listenerZ,
        double distanceMeters, float power) {
        if (world == null) return;
        world.playSound(
            listenerX,
            listenerY,
            listenerZ,
            "ambient.weather.thunder",
            thunderVolume(distanceMeters, power),
            thunderPitch(power),
            false);
    }

    static float thunderVolume(double distanceMeters, float power) {
        double distance = Double.isFinite(distanceMeters) ? Math.max(0.0D, distanceMeters) : 0.0D;
        double powerFactor = 0.55D + 0.45D * (Float.isFinite(power) ? Math.max(0.0F, Math.min(1.0F, power)) : 0.0F);
        double distanceGain = 0.06D + 0.94D * Math.exp(-distance / 500.0D);
        double volume = distanceGain * powerFactor;
        return (float) Math.max(0.04D, Math.min(1.0D, volume));
    }

    static float thunderPitch(float power) {
        float bounded = Float.isFinite(power) ? Math.max(0.0F, Math.min(1.0F, power)) : 0.0F;
        return 0.8F + 0.2F * bounded;
    }

    private static final class PendingThunder {

        final long dueTick;
        final SyncedLightning strike;
        final double distanceMeters;

        PendingThunder(long dueTick, SyncedLightning strike, double distanceMeters) {
            this.dueTick = dueTick;
            this.strike = strike;
            this.distanceMeters = distanceMeters;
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
            target.overshootingTop01,
            target.electrified,
            target.electrificationCharge01,
            target.chargeSeparation01,
            target.lightningFlashRate,
            target.supercellSubtype,
            target.anvil01,
            target.coldPoolCoupling01,
            target.precipitationEfficiency01,
            target.hailSizeMm);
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
            old.overshootingTop01,
            old.electrified,
            old.electrificationCharge01,
            old.chargeSeparation01,
            old.lightningFlashRate,
            old.supercellSubtype,
            old.anvil01,
            old.coldPoolCoupling01,
            old.precipitationEfficiency01,
            old.hailSizeMm);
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
            (float) (from.overshootingTop01 + (to.overshootingTop01 - from.overshootingTop01) * t),
            to.electrified,
            (float) (from.electrificationCharge01 + (to.electrificationCharge01 - from.electrificationCharge01) * t),
            (float) (from.chargeSeparation01 + (to.chargeSeparation01 - from.chargeSeparation01) * t),
            (float) (from.lightningFlashRate + (to.lightningFlashRate - from.lightningFlashRate) * t),
            to.supercellSubtype,
            (float) (from.anvil01 + (to.anvil01 - from.anvil01) * t),
            (float) (from.coldPoolCoupling01 + (to.coldPoolCoupling01 - from.coldPoolCoupling01) * t),
            (float) (from.precipitationEfficiency01
                + (to.precipitationEfficiency01 - from.precipitationEfficiency01) * t),
            (float) (from.hailSizeMm + (to.hailSizeMm - from.hailSizeMm) * t));
    }

    private static double interpolateAngle(float from, float to, double t) {
        double delta = Math.atan2(Math.sin(to - from), Math.cos(to - from));
        return from + delta * t;
    }
}
