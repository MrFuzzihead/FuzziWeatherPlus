package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridColumnSample;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrackFactory;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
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
    private double nextForecastRecordTime;
    private double timeSeconds;

    public WeatherMonitorRuntime(HazardConfig hazardConfig, WarningConfig warningConfig,
        VerificationConfig verificationConfig) {
        this.hazardConfig = hazardConfig;
        this.warningConfig = warningConfig;
        this.verificationConfig = verificationConfig;
        reset();
    }

    public void reset() {
        this.hazardMonitor = new HazardMonitor(hazardConfig);
        this.warningMonitor = new WarningMonitor(warningConfig);
        this.verificationMonitor = new VerificationMonitor(verificationConfig);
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
