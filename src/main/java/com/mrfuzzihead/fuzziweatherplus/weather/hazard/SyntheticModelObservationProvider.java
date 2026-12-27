package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;

/**
 * Deterministic synthetic/model-generated observation provider for tests and WeatherApp. Produces bounded perturbed
 * storm observations plus one bounded environment proxy sample; never reads external data or wall-clock time.
 */
public final class SyntheticModelObservationProvider implements ObservationProvider {

    public static final String SOURCE = "synthetic-model-observation";
    private final long seed;
    private final double noiseScale01;
    private final double environmentWaveScale;

    public SyntheticModelObservationProvider(long seed) {
        this(seed, 0.08D, 0.35D);
    }

    public SyntheticModelObservationProvider(long seed, double noiseScale01, double environmentWaveScale) {
        this.seed = seed;
        this.noiseScale01 = clamp(finite(noiseScale01, 0.08D), 0.0D, 1.0D);
        this.environmentWaveScale = clamp(finite(environmentWaveScale, 0.35D), 0.0D, 2.0D);
    }

    @Override
    public String sourceName() {
        return SOURCE;
    }

    @Override
    public boolean synthetic() {
        return true;
    }

    @Override
    public List<ObservationSample> observe(double nowSeconds, List<StormTrack> tracks) {
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        List<StormTrack> safeTracks = tracks == null ? Collections.<StormTrack>emptyList() : tracks;
        List<ObservationSample> result = new ArrayList<ObservationSample>();
        long id = 1L;
        for (StormTrack track : safeTracks) {
            if (track == null || !track.simulated) continue;
            double ux = (unitHash(seed, track.id, 0x58L, (long) Math.floor(now / 5.0D)) - 0.5D) * 2.0D;
            double uz = (unitHash(seed, track.id, 0x5AL, (long) Math.floor(now / 5.0D)) - 0.5D) * 2.0D;
            double uvx = (unitHash(seed, track.id, 0x5658L, (long) Math.floor(now / 5.0D)) - 0.5D) * 2.0D;
            double uvz = (unitHash(seed, track.id, 0x565AL, (long) Math.floor(now / 5.0D)) - 0.5D) * 2.0D;
            double posNoise = noiseScale01 * Math.max(25.0D, track.radiusMeters * 0.10D);
            double velNoise = noiseScale01 * 2.5D;
            double radiusNoise = noiseScale01 * Math.max(10.0D, track.radiusMeters * 0.05D);
            float intensityNoise = (float) (noiseScale01 * 0.15D);
            double x = track.x + ux * posNoise;
            double z = track.z + uz * posNoise;
            double vx = track.velocityXMps + uvx * velNoise;
            double vz = track.velocityZMps + uvz * velNoise;
            double radius = Math.max(1.0D, track.radiusMeters + ux * radiusNoise);
            float intensity = (float) ObservedHazard.clamp01(track.intensity + intensityNoise * (float) uvx);
            float confidence = (float) clamp(0.92D - 0.10D * noiseScale01, 0.2D, 1.0D);
            result.add(
                ObservationSample
                    .storm(id++, now, track.id, x, z, vx, vz, radius, intensity, confidence, true, SOURCE));
        }
        double phase = Math.PI * 2.0D * now / 86400.0D;
        double tempAnomaly = environmentWaveScale * 0.8D * Math.sin(phase + 0.3D);
        double moistAnomaly = environmentWaveScale * 0.15D * Math.cos(phase * 0.7D + 0.4D);
        double pressureAnomaly = environmentWaveScale * 1.2D * Math.sin(phase * 0.5D + 1.1D);
        result.add(
            ObservationSample.environment(id, now, tempAnomaly, moistAnomaly, pressureAnomaly, 0.85F, true, SOURCE));
        return result;
    }

    private static long mix(long seed, long stormId, long salt, long bucket) {
        long x = seed * 0x9E3779B97F4A7C15L ^ stormId * 0xBF58476D1CE4E5B9L
            ^ salt * 0x94D049BB133111EBL
            ^ bucket * 0xD6E8FEB86659FD93L;
        x ^= x >>> 33;
        x *= 0xff51afd7ed558ccdL;
        x ^= x >>> 33;
        x *= 0xc4ceb9fe1a85ec53L;
        x ^= x >>> 33;
        return x;
    }

    private static double unitHash(long seed, long stormId, long salt, long bucket) {
        return (mix(seed, stormId, salt, bucket) >>> 11) * (1.0D / (1L << 53));
    }

    private static double finite(double value, double fallback) {
        return Double.isFinite(value) ? value : fallback;
    }

    private static double clamp(double value, double min, double max) {
        if (!(value > min)) return min;
        if (value > max) return max;
        return value;
    }
}
