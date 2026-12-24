package com.mrfuzzihead.fuzziweatherplus.client.weather;

import com.mrfuzzihead.fuzziweatherplus.network.MessageExposureSync;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureEffects;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureState;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterClass;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Client-thread mirror of the server's latest local exposure reading. */
@SideOnly(Side.CLIENT)
public final class ClientExposureState {

    private static final double HUD_THRESHOLD = 0.02D;
    private static final double PENALTY_THRESHOLD = 0.005D;

    private static int dimension = Integer.MIN_VALUE;
    private static boolean hasData;
    private static ExposureReading reading;
    private static int sequence;
    private static boolean effectsEnabled;
    private static boolean localized;
    private static boolean precipitating;

    private ClientExposureState() {}

    public static void handle(MessageExposureSync message) {
        if (message == null) return;
        if (message.action == MessageExposureSync.CLEAR) {
            clear();
            dimension = message.dimension;
            return;
        }
        if (message.action != MessageExposureSync.SYNC) return;

        if (dimension != message.dimension) {
            clear();
            dimension = message.dimension;
        } else if (hasData && message.sequence <= sequence) {
            return;
        }

        ShelterClass shelter = message.shelterClass == null ? ShelterClass.OPEN : message.shelterClass;
        reading = new ExposureReading(
            new ExposureState(message.wetness01, message.chill01),
            message.effectiveTemperatureC,
            message.airTemperatureC,
            message.exposedWindMps,
            message.windBlock01,
            message.sunDry01,
            message.heatSource01,
            message.precipitationIntensity01,
            shelter.getRainBlock01(),
            shelter,
            message.movementPenalty01,
            message.miningPenalty01,
            0.0D);
        sequence = message.sequence;
        effectsEnabled = message.effectsEnabled;
        localized = message.localized;
        precipitating = message.precipitating;
        hasData = true;
    }

    public static void clear() {
        dimension = Integer.MIN_VALUE;
        hasData = false;
        reading = null;
        sequence = 0;
        effectsEnabled = false;
        localized = false;
        precipitating = false;
    }

    public static boolean hasData() {
        return hasData && reading != null;
    }

    public static ExposureReading reading() {
        return hasData ? reading : null;
    }

    public static int dimension() {
        return dimension;
    }

    public static int sequence() {
        return sequence;
    }

    public static boolean localized() {
        return localized;
    }

    public static boolean precipitating() {
        return precipitating;
    }

    public static boolean effectsEnabled() {
        return effectsEnabled;
    }

    /** Scale applied to the wind ambience loop; neutral when no exposure snapshot is present. */
    public static float windAudioFactor() {
        if (!hasData || reading == null) {
            return 1.0F;
        }
        return (float) ExposureEffects.windAudioFactor(reading);
    }

    /** Compact HUD visibility gate shared by the renderer and unit tests. */
    public static boolean shouldShowHud(ExposureConfig config) {
        if (config == null || !config.isEnabled() || !config.isHudEnabled()) return false;
        if (!hasData || reading == null) return false;
        return reading.getState()
            .getWetness01() >= HUD_THRESHOLD
            || reading.getState()
                .getChill01() >= HUD_THRESHOLD
            || reading.getMovementPenalty01() >= PENALTY_THRESHOLD
            || reading.getMiningPenalty01() >= PENALTY_THRESHOLD;
    }
}
