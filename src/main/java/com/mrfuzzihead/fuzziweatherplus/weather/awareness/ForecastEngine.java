package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.util.Locale;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

/**
 * Deterministic, Minecraft-free forecast math.
 *
 * <p>
 * The engine never extrapolates from a spawn time and never fabricates an arrival time. It treats the supplied
 * {@link StormTrack} as the storm state at {@code nowSeconds}, solves the straight-line intercept with the storm
 * radius,
 * and refuses an ETA whenever the state is not simulated, the storm recedes, never reaches the observer, or arrives
 * beyond the requested horizon.
 * </p>
 *
 * <p>
 * The implementation has no shared mutable state, uses no randomness, and does not consult dates, clocks or Minecraft
 * classes, so the same inputs always produce the same forecast. Supercell rotation/morphology fields are report-only
 * metadata: they never change ETA, hazard or confidence, and split/occlusion outcomes are not forecast.
 * </p>
 */
public final class ForecastEngine {

    /** Severity threshold at which a track reports {@link HazardLevel#LOW}. */
    public static final double HAZARD_LOW_THRESHOLD = 0.20D;

    /** Severity threshold at which a track reports {@link HazardLevel#MEDIUM}. */
    public static final double HAZARD_MEDIUM_THRESHOLD = 0.45D;

    /** Severity threshold at which a track reports {@link HazardLevel#HIGH}. */
    public static final double HAZARD_HIGH_THRESHOLD = 0.75D;

    private static final double NOWCAST_BASE_CONFIDENCE = 0.90D;
    private static final double OUTLOOK_BASE_CONFIDENCE = 0.40D;
    private static final double PAUSED_CONFIDENCE = 0.05D;
    private static final double OUTLOOK_DISTANCE_SCALE_FLOOR = 60.0D;
    private static final double MIN_SPEED_MPS = 1.0E-9D;
    private static final double HORIZON_CONFIDENCE_PENALTY = 0.35D;
    private static final double LIFE_CONFIDENCE_FLOOR = 0.25D;

    private ForecastEngine() {}

    /**
     * Builds a forecast for one storm relative to a stationary observer.
     *
     * @param track          current storm state, or null when no storm is known
     * @param observerX      observer position on the world X axis
     * @param observerZ      observer position on the world Z axis
     * @param nowSeconds     evaluation instant; the track is assumed to describe the storm at this instant
     * @param horizonSeconds how far ahead an arrival time may be claimed
     * @return a forecast with finite range, normalized bearing and no NaN or infinity
     */
    public static WeatherForecast forecast(StormTrack track, double observerX, double observerZ, double nowSeconds,
        double horizonSeconds) {
        double horizon = sanitizeHorizon(horizonSeconds);

        if (!isUsable(track) || !isFinite(observerX) || !isFinite(observerZ) || !isFinite(nowSeconds)) {
            return unknownForecast(track, horizon);
        }

        double dx = track.x - observerX;
        double dz = track.z - observerZ;
        double range = Math.hypot(dx, dz);
        if (!isFinite(range)) {
            return unknownForecast(track, horizon);
        }

        double bearing = bearingDegrees(dx, dz);
        double radius = track.radiusMeters;

        if (!track.simulated) {
            return new WeatherForecast(
                ForecastBasis.OUTLOOK,
                HazardLevel.NONE,
                bearing,
                range,
                WeatherForecast.UNKNOWN_ETA_SECONDS,
                track.precipitationType,
                track.mode,
                track.stage,
                (float) PAUSED_CONFIDENCE,
                horizon,
                "Storm data unavailable (paused or offscreen).");
        }

        HazardLevel hazard = hazardFor(track);
        boolean insideRadius = range <= radius;
        double eta = insideRadius ? 0.0D : interceptSeconds(dx, dz, track.velocityXMps, track.velocityZMps, radius);
        boolean withinHorizon = eta >= 0.0D && eta <= horizon;

        if (withinHorizon) {
            return new WeatherForecast(
                ForecastBasis.NOWCAST,
                hazard,
                bearing,
                range,
                eta,
                track.precipitationType,
                track.mode,
                track.stage,
                (float) nowcastConfidence(track, eta, horizon),
                horizon,
                nowcastSummary(hazard, bearing, eta));
        }

        return new WeatherForecast(
            ForecastBasis.OUTLOOK,
            hazard,
            bearing,
            range,
            WeatherForecast.UNKNOWN_ETA_SECONDS,
            track.precipitationType,
            track.mode,
            track.stage,
            (float) outlookConfidence(range, horizon),
            horizon,
            outlookSummary(hazard, range));
    }

    /**
     * Buckets a track into a hazard level from intensity, mode, lifecycle stage and precipitation type.
     *
     * <p>
     * A paused or offscreen track, or a null or invalid track, always reports {@link HazardLevel#NONE} because severity
     * cannot be verified. The caller-supplied {@code hazard01} acts as a floor so an integration layer can raise
     * severity
     * for signals the pure track does not model, such as measured hail.
     * </p>
     */
    public static HazardLevel hazardFor(StormTrack track) {
        if (!isUsable(track) || !track.simulated) {
            return HazardLevel.NONE;
        }
        double severity = severity01(track);
        if (severity >= HAZARD_HIGH_THRESHOLD) return HazardLevel.HIGH;
        if (severity >= HAZARD_MEDIUM_THRESHOLD) return HazardLevel.MEDIUM;
        if (severity >= HAZARD_LOW_THRESHOLD) return HazardLevel.LOW;
        return HazardLevel.NONE;
    }

    /** Combined severity in {@code 0..1} from the track's modeled signals. */
    public static double severity01(StormTrack track) {
        if (!isUsable(track) || !track.simulated) {
            return 0.0D;
        }
        double severity = clamp01(track.intensity) * modeFactor(track.mode)
            * stageFactor(track.stage)
            * precipitationFactor(track.precipitationType);
        return Math.max(severity, clamp01(track.hazard01));
    }

    /** Compass bearing in degrees, clockwise from {@code +Z} (north), always in {@code [0, 360)}. */
    public static double bearingDegrees(double dx, double dz) {
        if (!isFinite(dx) || !isFinite(dz)) return 0.0D;
        double degrees = Math.toDegrees(Math.atan2(dx, dz));
        if (!isFinite(degrees)) return 0.0D;
        double normalized = degrees % 360.0D;
        if (normalized < 0.0D) normalized += 360.0D;
        if (normalized >= 360.0D) normalized -= 360.0D;
        return normalized;
    }

    /**
     * Time until the storm edge reaches the observer, given a straight-line constant velocity.
     *
     * @return {@code 0} when already inside the radius, a positive intercept time, or {@code -1} when the storm recedes
     *         or never reaches the radius
     */
    static double interceptSeconds(double dx, double dz, double velocityX, double velocityZ, double radius) {
        double range = Math.hypot(dx, dz);
        if (!isFinite(range)) return WeatherForecast.UNKNOWN_ETA_SECONDS;
        double safeRadius = isFinite(radius) && radius > 0.0D ? radius : 0.0D;
        if (range <= safeRadius) return 0.0D;

        double speed = Math.hypot(velocityX, velocityZ);
        if (!isFinite(speed) || speed <= MIN_SPEED_MPS) return WeatherForecast.UNKNOWN_ETA_SECONDS;

        double a = speed * speed;
        double b = 2.0D * (dx * velocityX + dz * velocityZ);
        double c = range * range - safeRadius * safeRadius;
        double discriminant = b * b - 4.0D * a * c;
        if (discriminant < 0.0D) return WeatherForecast.UNKNOWN_ETA_SECONDS;

        double intercept = (-b - Math.sqrt(discriminant)) / (2.0D * a);
        if (!isFinite(intercept) || intercept < 0.0D) return WeatherForecast.UNKNOWN_ETA_SECONDS;
        return intercept;
    }

    private static WeatherForecast unknownForecast(StormTrack track, double horizon) {
        if (track == null) {
            return new WeatherForecast(
                ForecastBasis.UNKNOWN,
                HazardLevel.NONE,
                0.0D,
                0.0D,
                WeatherForecast.UNKNOWN_ETA_SECONDS,
                PrecipitationType.RAIN,
                StormMode.SINGLE_CELL,
                LifecycleStage.FORMING,
                0.0F,
                horizon,
                "Forecast unavailable.");
        }
        return new WeatherForecast(
            ForecastBasis.UNKNOWN,
            HazardLevel.NONE,
            0.0D,
            0.0D,
            WeatherForecast.UNKNOWN_ETA_SECONDS,
            track.precipitationType,
            track.mode,
            track.stage,
            0.0F,
            horizon,
            "Forecast unavailable.");
    }

    private static double nowcastConfidence(StormTrack track, double eta, double horizon) {
        double lifeRatio = track.remainingSeconds / Math.max(60.0D, eta + 60.0D);
        double lifeFactor = LIFE_CONFIDENCE_FLOOR + (1.0D - LIFE_CONFIDENCE_FLOOR) * clamp01(lifeRatio);
        double horizonFactor = horizon <= 0.0D ? 1.0D : clamp01(1.0D - HORIZON_CONFIDENCE_PENALTY * (eta / horizon));
        return clamp01(NOWCAST_BASE_CONFIDENCE * lifeFactor * horizonFactor);
    }

    private static double outlookConfidence(double range, double horizon) {
        double scale = Math.max(horizon, OUTLOOK_DISTANCE_SCALE_FLOOR);
        double distanceFactor = 1.0D / (1.0D + Math.max(0.0D, range) / scale);
        return clamp01(OUTLOOK_BASE_CONFIDENCE * distanceFactor);
    }

    private static String nowcastSummary(HazardLevel hazard, double bearing, double eta) {
        String hazardWord = hazardWord(hazard);
        if (eta <= 0.0D) {
            return String.format(Locale.ROOT, "Storm overhead: %s hazard.", hazardWord);
        }
        return String.format(
            Locale.ROOT,
            "Storm approaching from %.0f degrees, ETA %d s, %s hazard.",
            bearing,
            Math.round(eta),
            hazardWord);
    }

    private static String outlookSummary(HazardLevel hazard, double range) {
        return String.format(
            Locale.ROOT,
            "Storm beyond forecast horizon: %s hazard at %d blocks.",
            hazardWord(hazard),
            Math.round(range));
    }

    private static String hazardWord(HazardLevel hazard) {
        switch (hazard) {
            case HIGH:
                return "high";
            case MEDIUM:
                return "medium";
            case LOW:
                return "low";
            default:
                return "no";
        }
    }

    private static double modeFactor(StormMode mode) {
        switch (mode) {
            case SQUALL_LINE:
                return 1.15D;
            case BOW_ECHO:
                return 1.20D;
            case MCS:
                return 1.30D;
            case SUPERCELL:
                return 1.25D;
            case MULTICELL:
                return 1.05D;
            default:
                return 1.0D;
        }
    }

    private static double stageFactor(LifecycleStage stage) {
        switch (stage) {
            case MATURE:
                return 1.0D;
            case FORMING:
                return 0.75D;
            default:
                return 0.60D;
        }
    }

    private static double precipitationFactor(PrecipitationType type) {
        return type == PrecipitationType.SNOW ? 0.85D : 1.0D;
    }

    private static double sanitizeHorizon(double horizonSeconds) {
        if (!isFinite(horizonSeconds) || horizonSeconds <= 0.0D) return 0.0D;
        return horizonSeconds;
    }

    private static boolean isUsable(StormTrack track) {
        return track != null && isFinite(track.x)
            && isFinite(track.z)
            && isFinite(track.velocityXMps)
            && isFinite(track.velocityZMps)
            && isFinite(track.radiusMeters);
    }

    private static double clamp01(double value) {
        if (!isFinite(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }
}
