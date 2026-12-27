package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Bounded return-period/self-climatology statistics derived only from the model's own long-run bounded outputs.
 * Never claims real-world calibration; empirical/extrapolated levels are clamped to [0,1] and marked proxy levels.
 */
public final class ReturnPeriodClimatology {

    private static final double[] STANDARD_PERIODS = { 2.0D, 5.0D, 10.0D, 25.0D, 50.0D, 100.0D };
    private final ReturnPeriodConfig config;
    private final List<Double> samples = new ArrayList<Double>();
    private long totalSamples;
    private double timeSeconds;

    public ReturnPeriodClimatology(ReturnPeriodConfig config) {
        this.config = config == null ? ReturnPeriodConfig.defaults() : config;
    }

    public ReturnPeriodConfig config() {
        return config;
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    public synchronized void observe(double nowSeconds, double value01) {
        if (!config.enabled) return;
        timeSeconds = Math.max(timeSeconds, Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds)));
        samples.add(Double.valueOf(ObservedHazard.clamp01(value01)));
        totalSamples++;
        while (samples.size() > config.maxSamples) samples.remove(0);
    }

    public synchronized Summary summary() {
        int n = samples.size();
        if (n == 0) {
            return new Summary(
                false,
                0,
                0L,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Collections.<ReturnLevel>emptyList());
        }
        double sum = 0.0D;
        for (double v : samples) sum += v;
        double mean = sum / n;
        double var = 0.0D;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (double v : samples) {
            var += (v - mean) * (v - mean);
            min = Math.min(min, v);
            max = Math.max(max, v);
        }
        double std = Math.sqrt(var / n);
        List<Double> sorted = new ArrayList<Double>(samples);
        Collections.sort(sorted);
        List<ReturnLevel> levels = new ArrayList<ReturnLevel>();
        for (double years : STANDARD_PERIODS) {
            if (years < config.minReturnPeriodYears - 1.0E-9D || years > config.maxReturnPeriodYears + 1.0E-9D)
                continue;
            double level;
            boolean empirical;
            if (n >= config.minSamples) {
                double p = 1.0D - 1.0D / (years * 365.25D);
                double rawIndex = p * (n - 1);
                if (rawIndex <= n - 1) {
                    int lo = (int) Math.floor(rawIndex);
                    int hi = Math.min(n - 1, lo + 1);
                    double frac = rawIndex - lo;
                    level = sorted.get(lo) * (1.0D - frac) + sorted.get(hi) * frac;
                    empirical = true;
                } else {
                    double z = Math.sqrt(2.0D * Math.log(Math.max(2.0D, years)));
                    level = mean + std * Math.min(3.0D, z);
                    empirical = false;
                }
            } else {
                double z = Math.sqrt(2.0D * Math.log(Math.max(2.0D, years)));
                level = mean + std * Math.min(3.0D, z);
                empirical = false;
            }
            levels
                .add(new ReturnLevel(years, noExceedanceProbability(years), ObservedHazard.clamp01(level), empirical));
        }
        return new Summary(true, n, totalSamples, mean, std, min, max, levels);
    }

    private static double noExceedanceProbability(double years) {
        return 1.0D - 1.0D / (Math.max(1.0D, years) * 365.25D);
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(config.enabled, timeSeconds, totalSamples, new ArrayList<Double>(samples));
    }

    public synchronized void restore(Snapshot snapshot) {
        samples.clear();
        if (snapshot == null || !config.enabled) {
            timeSeconds = 0.0D;
            totalSamples = 0L;
            return;
        }
        timeSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.timeSeconds));
        totalSamples = Math.max(0L, snapshot.totalSamples);
        if (snapshot.samples != null) {
            int keep = Math.min(config.maxSamples, snapshot.samples.size());
            for (int i = 0; i < keep; i++) {
                samples.add(Double.valueOf(ObservedHazard.clamp01(snapshot.samples.get(i))));
            }
        }
    }

    public static final class ReturnLevel {

        public final double returnPeriodYears;
        public final double nonExceedanceProbability;
        public final double level01;
        public final boolean empirical;

        ReturnLevel(double returnPeriodYears, double nonExceedanceProbability, double level01, boolean empirical) {
            this.returnPeriodYears = returnPeriodYears;
            this.nonExceedanceProbability = nonExceedanceProbability;
            this.level01 = level01;
            this.empirical = empirical;
        }
    }

    public static final class Summary {

        public final boolean enabled;
        public final int sampleCount;
        public final long totalSamples;
        public final double mean01;
        public final double std01;
        public final double min01;
        public final double max01;
        public final List<ReturnLevel> returnLevels;

        Summary(boolean enabled, int sampleCount, long totalSamples, double mean01, double std01, double min01,
            double max01, List<ReturnLevel> returnLevels) {
            this.enabled = enabled;
            this.sampleCount = sampleCount;
            this.totalSamples = totalSamples;
            this.mean01 = mean01;
            this.std01 = std01;
            this.min01 = min01;
            this.max01 = max01;
            this.returnLevels = Collections.unmodifiableList(new ArrayList<ReturnLevel>(returnLevels));
        }

        public ReturnLevel levelFor(double years) {
            for (ReturnLevel level : returnLevels) {
                if (Math.abs(level.returnPeriodYears - years) < 1.0E-9D) return level;
            }
            return null;
        }
    }

    public static final class Snapshot {

        public final boolean enabled;
        public final double timeSeconds;
        public final long totalSamples;
        public final List<Double> samples;

        public Snapshot(boolean enabled, double timeSeconds, long totalSamples, List<Double> samples) {
            this.enabled = enabled;
            this.timeSeconds = timeSeconds;
            this.totalSamples = totalSamples;
            this.samples = samples == null ? Collections.<Double>emptyList()
                : Collections.unmodifiableList(new ArrayList<Double>(samples));
        }
    }
}
