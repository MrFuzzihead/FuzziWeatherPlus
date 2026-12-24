package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;

/** Deterministic pure exposure simulation: wetness, chill, effective temperature and penalties. */
public final class ExposureModel {

    private ExposureModel() {}

    public static ExposureReading step(ExposureState state, ExposureInput input, ExposureConfig config,
        double dtSeconds) {
        ExposureState current = state == null ? ExposureState.neutral() : state;
        ExposureInput in = input == null ? neutralInput() : input;
        ExposureConfig cfg = config == null ? ExposureConfig.defaults() : config;
        double dt = sanitizeDt(dtSeconds);

        ShelterSample shelter = in.getShelter() == null ? ShelterSample.open() : in.getShelter();
        double rainBlock = clamp01(shelter.getRainBlock01());
        double windBlock = clamp01(shelter.getWindBlock01());
        double sunTransmission = clamp01(shelter.getSunTransmission01());
        double heat = clamp01(shelter.getHeatSource01());

        double airTemp = finiteOrZero(in.getAirTemperatureCelsius());
        double wind = Math.max(0.0D, finiteOrZero(in.getWindSpeedMps()));
        double precip = clamp01(in.getPrecipitationIntensity01());
        double daylight = clamp01(in.getDaylight01());
        PrecipitationType type = in.getPrecipitationType() == null ? PrecipitationType.RAIN : in.getPrecipitationType();

        double wetness = clamp01(current.getWetness01());
        double chill = clamp01(current.getChill01());

        double exposedPrecip = precip * (1.0D - rainBlock);
        double effectiveWind = wind * (1.0D - windBlock);
        double cloudCover = clamp01(1.0D - 1.25D * precip);
        double sun = clamp01(daylight * sunTransmission * cloudCover);

        double coldFactor = clamp01((20.0D - airTemp) / 20.0D);
        double windChillC = 0.35D * effectiveWind * coldFactor;
        double wetEvapC = Math.min(8.0D, wetness * (1.5D + 0.12D * effectiveWind));
        double heatGainC = heat * 6.0D;
        double effectiveTemp = airTemp - windChillC - wetEvapC + heatGainC;

        double coldDrive = clamp01((20.0D - effectiveTemp) / 20.0D);
        double chillTarget = clamp01(coldDrive * (0.55D + 0.45D * wetness));

        double wetGainRate = type == PrecipitationType.SNOW ? 0.075D : 0.090D;
        double wetGain = exposedPrecip * wetGainRate;
        double dryRate = 0.008D + heat * 0.160D + sun * 0.020D + effectiveWind * 0.0002D;
        double nextWetness = clamp01(wetness + dt * (wetGain - dryRate));

        double chillDelta = chillTarget - chill;
        double gainRate = 0.015D * (1.0D + 0.5D * wetness);
        double recoveryRate = 0.025D + heat * 0.080D + sun * 0.015D;
        double chillStep = clamp(chillDelta, -recoveryRate * dt, gainRate * dt);
        double nextChill = clamp01(chill + chillStep);

        double effectThreshold = clamp01(cfg.getChillEffectThreshold());
        double effect01 = clamp01((nextChill - effectThreshold) / Math.max(1.0E-6D, 1.0D - effectThreshold));
        double movementPenalty = 0.0D;
        double miningPenalty = 0.0D;
        if (cfg.isEffectsEnabled()) {
            movementPenalty = clamp01(effect01 * clamp01(cfg.getMovementPenaltyMax()));
            miningPenalty = clamp01(effect01 * clamp01(cfg.getMiningPenaltyMax()));
        }

        ExposureState nextState = new ExposureState(nextWetness, nextChill);
        return new ExposureReading(
            nextState,
            effectiveTemp,
            airTemp,
            effectiveWind,
            windBlock,
            sun,
            heat,
            precip,
            rainBlock,
            shelter.getShelterClass(),
            movementPenalty,
            miningPenalty,
            daylight);
    }

    public static ExposureReading preview(ExposureInput input, ExposureConfig config) {
        return step(ExposureState.neutral(), input, config, 0.0D);
    }

    private static ExposureInput neutralInput() {
        return new ExposureInput(0.0D, 0.0D, 0.0D, PrecipitationType.RAIN, ShelterSample.open(), 0.0D);
    }

    private static double sanitizeDt(double dtSeconds) {
        if (Double.isNaN(dtSeconds) || Double.isInfinite(dtSeconds) || dtSeconds < 0.0D) {
            return 0.0D;
        }
        return dtSeconds;
    }

    private static double finiteOrZero(double value) {
        return Double.isNaN(value) || Double.isInfinite(value) ? 0.0D : value;
    }

    private static double clamp(double value, double min, double max) {
        if (value < min) {
            return min;
        }
        if (value > max) {
            return max;
        }
        return value;
    }

    private static double clamp01(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0D;
        }
        if (value < 0.0D) {
            return 0.0D;
        }
        if (value > 1.0D) {
            return 1.0D;
        }
        return value;
    }
}
