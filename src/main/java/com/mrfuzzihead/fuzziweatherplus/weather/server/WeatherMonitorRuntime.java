package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridColumnSample;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecastConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ForecastAssimilationRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationSummary;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;

/**
 * Minecraft-free server-side owner of the M6.2f hazard, warning and verification monitors. It consumes only current
 * simulation/runtime state and observer positions; disabled configs are no-ops and absent/offscreen observers never
 * invent hazards or warnings.
 */
public final class WeatherMonitorRuntime {

    private final HazardConfig hazardConfig;
    private final WarningConfig warningConfig;
    private final VerificationConfig verificationConfig;
    private HazardMonitor hazardMonitor;
    private WarningMonitor warningMonitor;
    private VerificationMonitor verificationMonitor;
    private final EnsembleForecastConfig ensembleForecastConfig;
    private final AssimilationConfig assimilationConfig;
    private final ReturnPeriodConfig returnPeriodConfig;
    private final PredictiveWarningConfig predictiveWarningConfig;
    private final long m63eSeed;
    private ForecastAssimilationRuntime m63eRuntime;
    private double nextForecastRecordTime;
    private double timeSeconds;

    public WeatherMonitorRuntime(HazardConfig hazardConfig, WarningConfig warningConfig,
        VerificationConfig verificationConfig) {
        this(
            hazardConfig,
            warningConfig,
            verificationConfig,
            EnsembleForecastConfig.defaults(),
            AssimilationConfig.defaults(),
            ReturnPeriodConfig.defaults(),
            PredictiveWarningConfig.defaults(),
            0L);
    }

    public WeatherMonitorRuntime(HazardConfig hazardConfig, WarningConfig warningConfig,
        VerificationConfig verificationConfig, EnsembleForecastConfig ensembleForecastConfig,
        AssimilationConfig assimilationConfig, ReturnPeriodConfig returnPeriodConfig,
        PredictiveWarningConfig predictiveWarningConfig, long m63eSeed) {
        this.hazardConfig = hazardConfig;
        this.warningConfig = warningConfig;
        this.verificationConfig = verificationConfig;
        this.ensembleForecastConfig = ensembleForecastConfig == null ? EnsembleForecastConfig.defaults()
            : ensembleForecastConfig;
        this.assimilationConfig = assimilationConfig == null ? AssimilationConfig.defaults() : assimilationConfig;
        this.returnPeriodConfig = returnPeriodConfig == null ? ReturnPeriodConfig.defaults() : returnPeriodConfig;
        this.predictiveWarningConfig = predictiveWarningConfig == null ? PredictiveWarningConfig.defaults()
            : predictiveWarningConfig;
        this.m63eSeed = m63eSeed;
        reset();
    }

    public void reset() {
        this.hazardMonitor = new HazardMonitor(hazardConfig);
        this.warningMonitor = new WarningMonitor(warningConfig);
        this.verificationMonitor = new VerificationMonitor(verificationConfig);
        this.m63eRuntime = new ForecastAssimilationRuntime(
            ensembleForecastConfig,
            assimilationConfig,
            returnPeriodConfig,
            predictiveWarningConfig,
            m63eSeed);
        this.nextForecastRecordTime = 0.0D;
    }

    public boolean hazardsEnabled() {
        return hazardMonitor.config().enabled;
    }

    public boolean warningsEnabled() {
        return warningMonitor.config().enabled;
    }

    public boolean verificationEnabled() {
        return verificationMonitor.config().enabled;
    }

    public boolean m63eEnabled() {
        return ensembleForecastConfig.enabled || assimilationConfig.enabled
            || returnPeriodConfig.enabled
            || predictiveWarningConfig.enabled;
    }

    public ForecastAssimilationRuntime m63eRuntime() {
        return m63eRuntime;
    }

    public ForecastAssimilationRuntime.Snapshot m63eSnapshot() {
        return m63eRuntime.snapshot();
    }

    public void restoreM63e(ForecastAssimilationRuntime.Snapshot snapshot) {
        this.m63eRuntime.restore(snapshot);
        if (snapshot != null) timeSeconds = Math.max(timeSeconds, snapshot.timeSeconds);
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    public void restoreHazards(HazardMonitor.Snapshot snapshot) {
        hazardMonitor.restore(snapshot);
        timeSeconds = Math.max(timeSeconds, snapshot.timeSeconds);
    }

    public void restoreWarnings(WarningMonitor.Snapshot snapshot) {
        warningMonitor.restore(snapshot);
        timeSeconds = Math.max(timeSeconds, snapshot.timeSeconds);
    }

    public void restoreVerification(VerificationMonitor.Snapshot snapshot) {
        verificationMonitor.restore(snapshot);
        timeSeconds = Math.max(timeSeconds, snapshot.timeSeconds);
    }

    public HazardMonitor.Snapshot hazardSnapshot() {
        return hazardMonitor.snapshot();
    }

    public WarningMonitor.Snapshot warningSnapshot() {
        return warningMonitor.snapshot();
    }

    public VerificationMonitor.Snapshot verificationSnapshot() {
        return verificationMonitor.snapshot();
    }

    /**
     * Advances monitors at the current simulation time from current storms/tornados/lightning/grid state. When there
     * are no observers in range, paused/offscreen data is not observed and existing hazards/warnings expire honestly.
     */
    public void tick(AtmosphericRuntime atmosphere, List<WeatherObserver> observers, double forecastHorizonSeconds) {
        if (atmosphere == null) return;
        double now = atmosphere.simulation()
            .timeSeconds();
        this.timeSeconds = now;
        boolean hasObserver = observers != null && !observers.isEmpty();
        List<Storm> currentStorms = hasObserver ? new ArrayList<Storm>(
            atmosphere.simulation()
                .field()
                .storms())
            : Collections.<Storm>emptyList();
        List<Tornado> currentTornados = hasObserver ? new ArrayList<Tornado>(
            atmosphere.simulation()
                .tornados())
            : Collections.<Tornado>emptyList();
        List<LightningStrike> currentStrikes = hasObserver ? atmosphere.simulation()
            .lightningStrikes() : Collections.<LightningStrike>emptyList();
        double gridReflectivityDbz = 0.0D;
        double gridRainRate01 = 0.0D;
        double gridHailProxy01 = 0.0D;
        AtmosphereGrid grid = atmosphere.grid();
        if (hasObserver && grid != null && grid.isInitialized()) {
            GridColumnSample column = grid.sampleColumn(observers.get(0).x, observers.get(0).z);
            gridReflectivityDbz = finiteOrZero(column.reflectivityDbz);
            gridRainRate01 = finiteOrZero(column.surfaceRainRate01);
            gridHailProxy01 = finiteOrZero(column.graupel01);
        }
        if (hazardMonitor.config().enabled) {
            hazardMonitor.update(
                now,
                currentStorms,
                currentTornados,
                currentStrikes,
                gridReflectivityDbz,
                gridRainRate01,
                gridHailProxy01);
        }
        List<ObservedHazard> activeHazards = hazardMonitor.activeHazards(now);
        if (warningMonitor.config().enabled) {
            warningMonitor.update(now, activeHazards);
        }
        if (verificationMonitor.config().enabled) {
            if (warningMonitor.config().enabled) {
                for (WarningAlert warning : warningMonitor.activeWarnings(now)) {
                    verificationMonitor.recordWarning(warning, now);
                }
            }
            if (hasObserver && now >= nextForecastRecordTime) {
                WeatherObserver observer = observers.get(0);
                for (Storm storm : currentStorms) {
                    if (storm == null) continue;
                    StormTrack track = StormTrackFactory.fromStorm(storm);
                    verificationMonitor.recordForecast(track, observer.x, observer.z, now, forecastHorizonSeconds);
                }
                nextForecastRecordTime = now
                    + Math.max(1.0D, verificationMonitor.config().forecastRecordIntervalSeconds);
            }
            double observerX = hasObserver ? observers.get(0).x : 0.0D;
            double observerZ = hasObserver ? observers.get(0).z : 0.0D;
            verificationMonitor
                .observe(now, observerX, observerZ, currentStorms, activeHazards, warningMonitor.config().enabled);
        }
        if (m63eEnabled() && hasObserver) {
            List<StormTrack> tracks = new ArrayList<StormTrack>();
            for (Storm storm : currentStorms) {
                if (storm != null && storm.simulated()) tracks.add(StormTrackFactory.fromStorm(storm));
            }
            double observerX = observers.get(0).x;
            double observerZ = observers.get(0).z;
            m63eRuntime.tick(now, tracks, observerX, observerZ);
        }
    }

    public List<ObservedHazard> activeHazards() {
        return hazardMonitor.activeHazards(timeSeconds);
    }

    public List<ObservedHazard> hazards() {
        return hazardMonitor.hazards();
    }

    public List<WarningAlert> activeWarnings() {
        return warningMonitor.activeWarnings(timeSeconds);
    }

    public List<WarningAlert> warnings() {
        return warningMonitor.warnings();
    }

    public VerificationSummary verificationSummary() {
        return verificationMonitor.summary();
    }

    public List<VerificationMonitor.ForecastRecord> verificationForecasts() {
        return verificationMonitor.forecastRecords();
    }

    public List<VerificationMonitor.WarningRecord> verificationWarnings() {
        return verificationMonitor.warningRecords();
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }
}
