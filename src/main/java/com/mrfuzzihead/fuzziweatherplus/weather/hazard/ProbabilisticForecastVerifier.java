package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Bounded probabilistic forecast verification scorecard for M6.3e: Brier score, ensemble CRPS-like score and
 * reliability bins against supplied observations/outcomes. Without an observation provider outcomes are model
 * self-consistency only; no real-world calibration is claimed.
 */
public final class ProbabilisticForecastVerifier {

    private static final int MAX_ENSEMBLE_SAMPLES = 64;
    private final ReturnPeriodConfig config;
    private final List<Record> records = new ArrayList<Record>();
    private long nextId = 1L;
    private double timeSeconds;

    public ProbabilisticForecastVerifier(ReturnPeriodConfig config) {
        this.config = config == null ? ReturnPeriodConfig.defaults() : config;
    }

    public ReturnPeriodConfig config() {
        return config;
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    public synchronized Record record(double nowSeconds, long sourceId, double probability01, double[] ensembleSamples,
        double resolutionSeconds) {
        if (!config.enabled) return null;
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        timeSeconds = Math.max(timeSeconds, now);
        double[] boundedSamples;
        if (ensembleSamples == null || ensembleSamples.length == 0) {
            boundedSamples = new double[] { ObservedHazard.clamp01(probability01) };
        } else {
            int n = Math.min(MAX_ENSEMBLE_SAMPLES, ensembleSamples.length);
            boundedSamples = new double[n];
            for (int i = 0; i < n; i++) boundedSamples[i] = ObservedHazard.clamp01(ensembleSamples[i]);
        }
        Record record = new Record(
            nextId++,
            sourceId,
            now,
            ObservedHazard.clamp01(probability01),
            boundedSamples,
            Math.max(0.0D, ObservedHazard.finiteOrZero(resolutionSeconds)),
            false,
            false,
            Double.NaN,
            Double.NaN,
            Double.NaN);
        records.add(record);
        while (records.size() > config.maxSamples) records.remove(0);
        return record;
    }

    public synchronized boolean resolve(long recordId, boolean observedOutcome, double observedValue01) {
        if (!config.enabled) return false;
        for (int i = 0; i < records.size(); i++) {
            Record r = records.get(i);
            if (r.id != recordId || r.resolved) continue;
            double outcome = observedOutcome ? 1.0D : 0.0D;
            double brier = (r.probability01 - outcome) * (r.probability01 - outcome);
            double value = ObservedHazard.clamp01(observedValue01);
            double crps = crps(r.ensembleSamples, value);
            records.set(
                i,
                new Record(
                    r.id,
                    r.sourceId,
                    r.issuedAtSeconds,
                    r.probability01,
                    r.ensembleSamples,
                    r.resolutionSeconds,
                    true,
                    observedOutcome,
                    brier,
                    crps,
                    Math.abs(r.probability01 - outcome)));
            return true;
        }
        return false;
    }

    public synchronized List<Record> records() {
        return Collections.unmodifiableList(new ArrayList<Record>(records));
    }

    public synchronized Summary summary() {
        int resolved = 0;
        int hits = 0;
        int falseAlarms = 0;
        int misses = 0;
        double brierSum = 0.0D;
        double crpsSum = 0.0D;
        double calibrationAbsSum = 0.0D;
        int bins = config.reliabilityBins;
        int[] binCount = new int[bins];
        double[] binProbSum = new double[bins];
        int[] binObservedSum = new int[bins];
        for (Record r : records) {
            if (!r.resolved) continue;
            resolved++;
            if (r.observedOutcome) {
                if (r.probability01 >= 0.5D) hits++;
                else misses++;
            } else if (r.probability01 >= 0.5D) {
                falseAlarms++;
            }
            if (Double.isFinite(r.brierComponent)) brierSum += r.brierComponent;
            if (Double.isFinite(r.crpsComponent)) crpsSum += r.crpsComponent;
            if (Double.isFinite(r.calibrationErrorComponent)) calibrationAbsSum += r.calibrationErrorComponent;
            int bin = Math.min(bins - 1, Math.max(0, (int) Math.floor(r.probability01 * bins)));
            binCount[bin]++;
            binProbSum[bin] += r.probability01;
            if (r.observedOutcome) binObservedSum[bin]++;
        }
        List<ReliabilityBin> reliability = new ArrayList<ReliabilityBin>();
        for (int b = 0; b < bins; b++) {
            double meanProb = binCount[b] == 0 ? Double.NaN : binProbSum[b] / binCount[b];
            double observedFreq = binCount[b] == 0 ? Double.NaN : binObservedSum[b] / (double) binCount[b];
            reliability.add(new ReliabilityBin(b, binCount[b], meanProb, observedFreq));
        }
        int eventCount = hits + falseAlarms + misses;
        return new Summary(
            config.enabled,
            records.size(),
            resolved,
            hits,
            falseAlarms,
            misses,
            eventCount > 0 ? (hits + falseAlarms) / (double) eventCount : Double.NaN,
            eventCount > 0 ? falseAlarms / (double) eventCount : Double.NaN,
            resolved > 0 ? brierSum / resolved : Double.NaN,
            resolved > 0 ? crpsSum / resolved : Double.NaN,
            resolved > 0 ? calibrationAbsSum / resolved : Double.NaN,
            reliability);
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(config.enabled, timeSeconds, nextId, new ArrayList<Record>(records));
    }

    public synchronized void restore(Snapshot snapshot) {
        records.clear();
        if (snapshot == null || !config.enabled) {
            timeSeconds = 0.0D;
            nextId = 1L;
            return;
        }
        timeSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.timeSeconds));
        nextId = Math.max(1L, snapshot.nextId);
        if (snapshot.records != null) {
            for (Record r : snapshot.records) {
                if (r != null && records.size() < config.maxSamples) records.add(r);
            }
        }
    }

    private static double crps(double[] samples, double observed) {
        if (samples == null || samples.length == 0) return Double.NaN;
        int n = samples.length;
        double term1 = 0.0D;
        for (double s : samples) term1 += Math.abs(s - observed);
        term1 /= n;
        double term2 = 0.0D;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) term2 += Math.abs(samples[i] - samples[j]);
        }
        term2 /= (2.0D * n * n);
        return Math.max(0.0D, Math.min(1.0D, term1 - term2));
    }

    public static final class Record {

        public final long id;
        public final long sourceId;
        public final double issuedAtSeconds;
        public final double probability01;
        public final double[] ensembleSamples;
        public final double resolutionSeconds;
        public final boolean resolved;
        public final boolean observedOutcome;
        public final double brierComponent;
        public final double crpsComponent;
        public final double calibrationErrorComponent;

        public Record(long id, long sourceId, double issuedAtSeconds, double probability01, double[] ensembleSamples,
            double resolutionSeconds, boolean resolved, boolean observedOutcome, double brierComponent,
            double crpsComponent, double calibrationErrorComponent) {
            this.id = id;
            this.sourceId = sourceId;
            this.issuedAtSeconds = issuedAtSeconds;
            this.probability01 = probability01;
            this.ensembleSamples = ensembleSamples == null ? new double[0] : ensembleSamples.clone();
            this.resolutionSeconds = resolutionSeconds;
            this.resolved = resolved;
            this.observedOutcome = observedOutcome;
            this.brierComponent = brierComponent;
            this.crpsComponent = crpsComponent;
            this.calibrationErrorComponent = calibrationErrorComponent;
        }
    }

    public static final class ReliabilityBin {

        public final int index;
        public final int count;
        public final double meanProbability01;
        public final double observedFrequency01;

        ReliabilityBin(int index, int count, double meanProbability01, double observedFrequency01) {
            this.index = index;
            this.count = count;
            this.meanProbability01 = meanProbability01;
            this.observedFrequency01 = observedFrequency01;
        }
    }

    public static final class Summary {

        public final boolean enabled;
        public final int recordCount;
        public final int resolvedCount;
        public final int hits;
        public final int falseAlarms;
        public final int misses;
        public final double hitRate;
        public final double falseAlarmRate;
        public final double brierScore;
        public final double crpsScore;
        public final double meanCalibrationError;
        public final List<ReliabilityBin> reliability;

        Summary(boolean enabled, int recordCount, int resolvedCount, int hits, int falseAlarms, int misses,
            double hitRate, double falseAlarmRate, double brierScore, double crpsScore, double meanCalibrationError,
            List<ReliabilityBin> reliability) {
            this.enabled = enabled;
            this.recordCount = recordCount;
            this.resolvedCount = resolvedCount;
            this.hits = hits;
            this.falseAlarms = falseAlarms;
            this.misses = misses;
            this.hitRate = hitRate;
            this.falseAlarmRate = falseAlarmRate;
            this.brierScore = brierScore;
            this.crpsScore = crpsScore;
            this.meanCalibrationError = meanCalibrationError;
            this.reliability = Collections.unmodifiableList(new ArrayList<ReliabilityBin>(reliability));
        }
    }

    public static final class Snapshot {

        public final boolean enabled;
        public final double timeSeconds;
        public final long nextId;
        public final List<Record> records;

        public Snapshot(boolean enabled, double timeSeconds, long nextId, List<Record> records) {
            this.enabled = enabled;
            this.timeSeconds = timeSeconds;
            this.nextId = nextId;
            this.records = records == null ? Collections.<Record>emptyList()
                : Collections.unmodifiableList(new ArrayList<Record>(records));
        }
    }
}
