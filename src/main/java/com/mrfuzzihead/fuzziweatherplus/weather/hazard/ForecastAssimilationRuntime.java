package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;

/**
 * Pure-core owner for M6.3e bounded ensemble forecasting, assimilation cycle, self-climatology/calibration verification
 * and predictive probabilistic warnings. All sub-features are opt-in; no Minecraft types, real observational datasets,
 * NWP or future tornado prediction are used.
 */
public final class ForecastAssimilationRuntime {

    private final EnsembleForecastConfig ensembleConfig;
    private final AssimilationConfig assimilationConfig;
    private final ReturnPeriodConfig calibrationConfig;
    private final PredictiveWarningConfig predictiveConfig;
    private final long seed;
    private final ObservationProvider observationProvider;
    private final EnsembleForecastModel ensembleModel;
    private final AssimilationCycle assimilationCycle;
    private final ReturnPeriodClimatology climatology;
    private final ProbabilisticForecastVerifier verifier;
    private final PredictiveWarningMonitor predictiveMonitor;
    private static final double MAX_OBSERVER_COORD_METERS = 1.0E9D;
    private List<EnsembleForecast> lastForecasts = Collections.emptyList();
    private double timeSeconds;
    private double lastForecastObserverX;
    private double lastForecastObserverZ;
    private boolean hasForecastObserver;
    private double nextEnsembleForecastTime;
    private double nextAssimilationTime;
    private double nextVerificationRecordTime;
    private long tickCount;

    public ForecastAssimilationRuntime(EnsembleForecastConfig ensembleConfig, AssimilationConfig assimilationConfig,
        ReturnPeriodConfig calibrationConfig, PredictiveWarningConfig predictiveConfig, long seed) {
        this(
            ensembleConfig,
            assimilationConfig,
            calibrationConfig,
            predictiveConfig,
            seed,
            new SyntheticModelObservationProvider(seed));
    }

    public ForecastAssimilationRuntime(EnsembleForecastConfig ensembleConfig, AssimilationConfig assimilationConfig,
        ReturnPeriodConfig calibrationConfig, PredictiveWarningConfig predictiveConfig, long seed,
        ObservationProvider observationProvider) {
        this.ensembleConfig = ensembleConfig == null ? EnsembleForecastConfig.defaults() : ensembleConfig;
        this.assimilationConfig = assimilationConfig == null ? AssimilationConfig.defaults() : assimilationConfig;
        this.calibrationConfig = calibrationConfig == null ? ReturnPeriodConfig.defaults() : calibrationConfig;
        this.predictiveConfig = predictiveConfig == null ? PredictiveWarningConfig.defaults() : predictiveConfig;
        this.seed = seed;
        this.observationProvider = observationProvider == null ? new SyntheticModelObservationProvider(seed)
            : observationProvider;
        this.ensembleModel = new EnsembleForecastModel(this.ensembleConfig, seed);
        this.assimilationCycle = new AssimilationCycle(this.assimilationConfig);
        this.climatology = new ReturnPeriodClimatology(this.calibrationConfig);
        this.verifier = new ProbabilisticForecastVerifier(this.calibrationConfig);
        this.predictiveMonitor = new PredictiveWarningMonitor(this.predictiveConfig);
    }

    public EnsembleForecastConfig ensembleConfig() {
        return ensembleConfig;
    }

    public AssimilationConfig assimilationConfig() {
        return assimilationConfig;
    }

    public ReturnPeriodConfig calibrationConfig() {
        return calibrationConfig;
    }

    public PredictiveWarningConfig predictiveConfig() {
        return predictiveConfig;
    }

    public long seed() {
        return seed;
    }

    public ObservationProvider observationProvider() {
        return observationProvider;
    }

    public EnsembleForecastModel ensembleModel() {
        return ensembleModel;
    }

    public AssimilationCycle assimilationCycle() {
        return assimilationCycle;
    }

    public ReturnPeriodClimatology climatology() {
        return climatology;
    }

    public ProbabilisticForecastVerifier verifier() {
        return verifier;
    }

    public PredictiveWarningMonitor predictiveMonitor() {
        return predictiveMonitor;
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    public long tickCount() {
        return tickCount;
    }

    public synchronized List<EnsembleForecast> lastForecasts() {
        return lastForecasts;
    }

    /** Advances using the legacy origin-relative observer position (pure-core fixtures/tests). */
    public synchronized void tick(double nowSeconds, List<StormTrack> tracks) {
        tick(nowSeconds, tracks, 0.0D, 0.0D);
    }

    /** Advances using the supplied observer position for ensemble member impact probabilities. */
    public synchronized void tick(double nowSeconds, List<StormTrack> tracks, double observerX, double observerZ) {
        double now = Math.max(0.0D, ObservedHazard.finiteOrZero(nowSeconds));
        double safeObserverX = sanitizeObserver(observerX);
        double safeObserverZ = sanitizeObserver(observerZ);
        timeSeconds = Math.max(timeSeconds, now);
        tickCount++;
        List<StormTrack> safeTracks = tracks == null ? Collections.<StormTrack>emptyList() : tracks;
        List<EnsembleForecast> forecasts = new ArrayList<EnsembleForecast>();
        if (ensembleConfig.enabled) {
            boolean observerChanged = !hasForecastObserver || lastForecastObserverX != safeObserverX
                || lastForecastObserverZ != safeObserverZ;
            if (lastForecasts.isEmpty() || observerChanged || now + 1.0E-9D >= nextEnsembleForecastTime) {
                for (StormTrack track : safeTracks) {
                    if (track == null) continue;
                    forecasts.add(
                        ensembleModel
                            .forecast(track, safeObserverX, safeObserverZ, now, ensembleConfig.horizonSeconds));
                }
                lastForecasts = Collections.unmodifiableList(forecasts);
                lastForecastObserverX = safeObserverX;
                lastForecastObserverZ = safeObserverZ;
                hasForecastObserver = true;
                nextEnsembleForecastTime = now + ensembleConfig.forecastRecordIntervalSeconds;
            } else {
                forecasts = new ArrayList<EnsembleForecast>(lastForecasts);
            }
        } else {
            lastForecasts = Collections.unmodifiableList(forecasts);
        }
        if (assimilationConfig.enabled && now + 1.0E-9D >= nextAssimilationTime) {
            List<ObservationSample> observations = observationProvider.observe(now, safeTracks);
            assimilationCycle.update(now, safeTracks, observations);
            nextAssimilationTime = now + assimilationConfig.assimilationIntervalSeconds;
        }
        if (predictiveConfig.enabled) {
            predictiveMonitor.update(now, forecasts);
        }
        if (calibrationConfig.enabled) {
            for (StormTrack track : safeTracks) {
                if (track == null) continue;
                double severity = Math.max(track.hazard01, ForecastEngine.severity01(track));
                climatology.observe(now, severity);
            }
            resolveDueVerification(now, safeTracks);
            if (now + 1.0E-9D >= nextVerificationRecordTime && !forecasts.isEmpty()) {
                for (EnsembleForecast forecast : forecasts) {
                    if (forecast == null || !forecast.enabled || !forecast.simulated) continue;
                    double[] samples = new double[forecast.members.size()];
                    for (int i = 0; i < samples.length; i++) samples[i] = forecast.members.get(i).severity01;
                    double probability = forecast.impactProbability01;
                    double resolution = Math.min(
                        Math.max(5.0D, calibrationConfig.calibrationRecordIntervalSeconds * 2.0D),
                        Math.max(5.0D, forecast.horizonSeconds));
                    verifier.record(now, forecast.stormId, probability, samples, resolution);
                }
                nextVerificationRecordTime = now + calibrationConfig.calibrationRecordIntervalSeconds;
            }
        }
    }

    private void resolveDueVerification(double now, List<StormTrack> tracks) {
        List<ProbabilisticForecastVerifier.Record> records = verifier.records();
        for (ProbabilisticForecastVerifier.Record record : records) {
            if (record.resolved) continue;
            if (now - record.issuedAtSeconds < record.resolutionSeconds) continue;
            boolean outcome = false;
            double value = 0.0D;
            for (StormTrack track : tracks) {
                if (track == null || track.id != record.sourceId) continue;
                value = Math.max(value, ForecastEngine.severity01(track));
            }
            outcome = value >= 0.20D;
            verifier.resolve(record.id, outcome, value);
        }
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(
            timeSeconds,
            nextEnsembleForecastTime,
            nextAssimilationTime,
            nextVerificationRecordTime,
            tickCount,
            ensembleModel.snapshot(),
            assimilationCycle.snapshot(),
            climatology.snapshot(),
            verifier.snapshot(),
            predictiveMonitor.snapshot());
    }

    public synchronized void restore(Snapshot snapshot) {
        if (snapshot == null) {
            ensembleModel.restore(null);
            assimilationCycle.restore(null);
            climatology.restore(null);
            verifier.restore(null);
            predictiveMonitor.restore(null);
            timeSeconds = 0.0D;
            nextEnsembleForecastTime = 0.0D;
            nextAssimilationTime = 0.0D;
            nextVerificationRecordTime = 0.0D;
            tickCount = 0L;
            lastForecasts = Collections.emptyList();
            lastForecastObserverX = 0.0D;
            lastForecastObserverZ = 0.0D;
            hasForecastObserver = false;
            return;
        }
        timeSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.timeSeconds));
        nextEnsembleForecastTime = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.nextEnsembleForecastTime));
        nextAssimilationTime = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.nextAssimilationTime));
        nextVerificationRecordTime = Math.max(0.0D, ObservedHazard.finiteOrZero(snapshot.nextVerificationRecordTime));
        tickCount = Math.max(0L, snapshot.tickCount);
        ensembleModel.restore(snapshot.ensemble);
        assimilationCycle.restore(snapshot.assimilation);
        climatology.restore(snapshot.climatology);
        verifier.restore(snapshot.verifier);
        predictiveMonitor.restore(snapshot.predictive);
        lastForecasts = Collections.emptyList();
        lastForecastObserverX = 0.0D;
        lastForecastObserverZ = 0.0D;
        hasForecastObserver = false;
    }

    private static double sanitizeObserver(double value) {
        return Math
            .max(-MAX_OBSERVER_COORD_METERS, Math.min(MAX_OBSERVER_COORD_METERS, ObservedHazard.finiteOrZero(value)));
    }

    public static final class Snapshot {

        public final double timeSeconds;
        public final double nextEnsembleForecastTime;
        public final double nextAssimilationTime;
        public final double nextVerificationRecordTime;
        public final long tickCount;
        public final EnsembleForecastModel.Snapshot ensemble;
        public final AssimilationCycle.Snapshot assimilation;
        public final ReturnPeriodClimatology.Snapshot climatology;
        public final ProbabilisticForecastVerifier.Snapshot verifier;
        public final PredictiveWarningMonitor.Snapshot predictive;

        public Snapshot(double timeSeconds, double nextEnsembleForecastTime, double nextAssimilationTime,
            double nextVerificationRecordTime, long tickCount, EnsembleForecastModel.Snapshot ensemble,
            AssimilationCycle.Snapshot assimilation, ReturnPeriodClimatology.Snapshot climatology,
            ProbabilisticForecastVerifier.Snapshot verifier, PredictiveWarningMonitor.Snapshot predictive) {
            this.timeSeconds = timeSeconds;
            this.nextEnsembleForecastTime = nextEnsembleForecastTime;
            this.nextAssimilationTime = nextAssimilationTime;
            this.nextVerificationRecordTime = nextVerificationRecordTime;
            this.tickCount = tickCount;
            this.ensemble = ensemble;
            this.assimilation = assimilation;
            this.climatology = climatology;
            this.verifier = verifier;
            this.predictive = predictive;
        }
    }
}
