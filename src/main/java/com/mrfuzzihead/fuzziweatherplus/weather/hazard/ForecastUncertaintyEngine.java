package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;

/**
 * Deterministic storm-only uncertainty windows derived from existing {@link ForecastEngine}/{@link StormTrack} math by
 * evaluating bounded perturbations of velocity, heading, lateral position and radius. It never changes the nominal
 * ForecastEngine result and never introduces tornado prediction fields.
 */
public final class ForecastUncertaintyEngine {

    private ForecastUncertaintyEngine() {}

    public static ForecastUncertainty window(StormTrack track, double observerX, double observerZ, double nowSeconds,
        double horizonSeconds, VerificationConfig config) {
        VerificationConfig safeConfig = config == null ? VerificationConfig.defaults() : config;
        if (track == null) {
            WeatherForecast nominal = ForecastEngine.forecast(null, observerX, observerZ, nowSeconds, horizonSeconds);
            return new ForecastUncertainty(
                0L,
                false,
                nominal,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                WeatherForecast.UNKNOWN_ETA_SECONDS,
                WeatherForecast.UNKNOWN_ETA_SECONDS,
                0.0D,
                1,
                "Storm forecast unavailable; no uncertainty window.");
        }
        WeatherForecast nominal = ForecastEngine.forecast(track, observerX, observerZ, nowSeconds, horizonSeconds);
        double spread = safeConfig.uncertaintyHeadingSpreadDegrees;
        double minBearing;
        double maxBearing;
        if (spread >= 180.0D || nominal.bearingDegrees - spread < 0.0D || nominal.bearingDegrees + spread >= 360.0D) {
            // An envelope crossing north wraps around 0/360; report the bounded full compass span so ordering
            // min <= nominal <= max and [0,360] endpoint bounds remain honest.
            minBearing = 0.0D;
            maxBearing = 360.0D;
        } else {
            minBearing = nominal.bearingDegrees - spread;
            maxBearing = nominal.bearingDegrees + spread;
        }
        if (!track.simulated || nominal.basis == ForecastBasis.UNKNOWN || nominal.basis == ForecastBasis.OUTLOOK) {
            return new ForecastUncertainty(
                track.id,
                track.simulated,
                nominal,
                minBearing,
                maxBearing,
                nominal.rangeBlocks,
                nominal.rangeBlocks,
                WeatherForecast.UNKNOWN_ETA_SECONDS,
                WeatherForecast.UNKNOWN_ETA_SECONDS,
                nominal.confidence01,
                1,
                "Storm data unavailable or beyond horizon; no ETA window claimed.");
        }

        List<StormTrack> variants = new ArrayList<StormTrack>();
        variants.add(track);
        double speed = Math.hypot(track.velocityXMps, track.velocityZMps);
        double dirX = speed > 1.0E-9D ? track.velocityXMps / speed : 1.0D;
        double dirZ = speed > 1.0E-9D ? track.velocityZMps / speed : 0.0D;
        double perpX = -dirZ;
        double perpZ = dirX;
        double lateral = Math.min(safeConfig.uncertaintyLateralMeters, safeConfig.maxUncertaintyMeters);
        if (lateral > 0.0D) {
            variants.add(
                withKinematics(
                    track,
                    track.x + perpX * lateral,
                    track.z + perpZ * lateral,
                    track.velocityXMps,
                    track.velocityZMps,
                    track.radiusMeters));
            variants.add(
                withKinematics(
                    track,
                    track.x - perpX * lateral,
                    track.z - perpZ * lateral,
                    track.velocityXMps,
                    track.velocityZMps,
                    track.radiusMeters));
        }
        double speedFraction = safeConfig.uncertaintySpeedFraction;
        if (speedFraction > 0.0D) {
            variants.add(
                withKinematics(
                    track,
                    track.x,
                    track.z,
                    track.velocityXMps * (1.0D - speedFraction),
                    track.velocityZMps * (1.0D - speedFraction),
                    track.radiusMeters));
            variants.add(
                withKinematics(
                    track,
                    track.x,
                    track.z,
                    track.velocityXMps * (1.0D + speedFraction),
                    track.velocityZMps * (1.0D + speedFraction),
                    track.radiusMeters));
        }
        double radiusFraction = safeConfig.uncertaintyRadiusFraction;
        if (radiusFraction > 0.0D) {
            variants.add(
                withKinematics(
                    track,
                    track.x,
                    track.z,
                    track.velocityXMps,
                    track.velocityZMps,
                    track.radiusMeters * (1.0D - radiusFraction)));
            variants.add(
                withKinematics(
                    track,
                    track.x,
                    track.z,
                    track.velocityXMps,
                    track.velocityZMps,
                    track.radiusMeters * (1.0D + radiusFraction)));
        }
        if (spread > 0.0D && speed > 1.0E-9D) {
            for (int sign = -1; sign <= 1; sign += 2) {
                double angle = Math.toRadians(spread * sign);
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);
                double vx = track.velocityXMps * cos - track.velocityZMps * sin;
                double vz = track.velocityXMps * sin + track.velocityZMps * cos;
                variants.add(withKinematics(track, track.x, track.z, vx, vz, track.radiusMeters));
            }
        }

        double minRange = nominal.rangeBlocks;
        double maxRange = nominal.rangeBlocks;
        double minEta = nominal.etaSeconds >= 0.0D ? nominal.etaSeconds : WeatherForecast.UNKNOWN_ETA_SECONDS;
        double maxEta = minEta;
        int members = 0;
        for (StormTrack variant : variants) {
            WeatherForecast forecast = ForecastEngine
                .forecast(variant, observerX, observerZ, nowSeconds, horizonSeconds);
            members++;
            if (Double.isFinite(forecast.rangeBlocks)) {
                minRange = Math.min(minRange, forecast.rangeBlocks);
                maxRange = Math.max(maxRange, forecast.rangeBlocks);
            }
            if (nominal.etaSeconds >= 0.0D && forecast.basis == ForecastBasis.NOWCAST
                && forecast.etaSeconds >= 0.0D
                && Double.isFinite(forecast.etaSeconds)) {
                minEta = Math.min(minEta, forecast.etaSeconds);
                maxEta = Math.max(maxEta, forecast.etaSeconds);
            }
        }
        String summary = String.format(
            Locale.ROOT,
            "Storm-only uncertainty window: %d members, range %.0f-%.0f blocks, ETA %.0f-%.0f s.",
            members,
            minRange,
            maxRange,
            minEta,
            maxEta);
        return new ForecastUncertainty(
            track.id,
            track.simulated,
            nominal,
            minBearing,
            maxBearing,
            minRange,
            maxRange,
            minEta,
            maxEta,
            nominal.confidence01,
            members,
            summary);
    }

    private static StormTrack withKinematics(StormTrack track, double x, double z, double vx, double vz,
        double radius) {
        return new StormTrack(
            track.id,
            x,
            z,
            vx,
            vz,
            radius,
            track.intensity,
            track.mode,
            track.stage,
            track.precipitationType,
            track.remainingSeconds,
            track.hazard01,
            track.simulated,
            track.moverHand,
            track.mesocycloneStage,
            track.rotation01,
            track.mesocycloneRadiusMeters,
            track.srh0to1,
            track.occlusion01,
            track.hookEcho01,
            track.rfdNotch01,
            track.wallCloud01,
            track.overshootingTop01);
    }

    private static double clamp(double value, double min, double max) {
        if (!(value > min)) return min;
        if (value > max) return max;
        return value;
    }
}
