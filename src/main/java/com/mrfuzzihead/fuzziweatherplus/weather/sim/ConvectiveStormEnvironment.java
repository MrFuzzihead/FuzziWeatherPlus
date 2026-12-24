package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ConvectiveDiagnostics;

/** Adds a sounding-based CAPE/shear/mode seam around an existing storm environment. */
public final class ConvectiveStormEnvironment implements StormEnvironment {

    private final StormEnvironment delegate;
    private final ConvectiveDiagnostics diagnostics;
    private final VerticalWindProfile windProfile;
    private final ClimateMode mode;
    private final ClimateTuning.Storm tuning;

    public ConvectiveStormEnvironment(StormEnvironment delegate, AtmosphericProfile profile, ClimateMode mode) {
        this(delegate, profile, mode, ClimateTuning.Storm.defaults());
    }

    public ConvectiveStormEnvironment(StormEnvironment delegate, AtmosphericProfile profile, ClimateMode mode,
        ClimateTuning.Storm tuning) {
        if (delegate == null) throw new IllegalArgumentException("delegate");
        if (profile == null) throw new IllegalArgumentException("profile");
        if (tuning == null) throw new IllegalArgumentException("tuning");
        this.delegate = delegate;
        this.diagnostics = ConvectiveDiagnostics.analyze(profile, tuning.entrainmentFractionPerKm);
        this.windProfile = VerticalWindProfile.fromAtmosphericProfile(profile);
        this.mode = mode == null ? ClimateMode.SIMULATION : mode;
        this.tuning = tuning;
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        return delegate.windXMps(x, z, timeSeconds);
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        return delegate.windZMps(x, z, timeSeconds);
    }

    @Override
    public double moistureSupplyAt(double x, double z, double timeSeconds) {
        return delegate.moistureSupplyAt(x, z, timeSeconds);
    }

    @Override
    public double temperatureAt(double x, double z, double timeSeconds) {
        return delegate.temperatureAt(x, z, timeSeconds);
    }

    @Override
    public double instabilityAt(double x, double z, double timeSeconds) {
        return Math.max(delegate.instabilityAt(x, z, timeSeconds), Math.min(1.0D, diagnostics.capeJPerKg / 3000.0D));
    }

    @Override
    public double capeJPerKg(double x, double z, double timeSeconds) {
        return diagnostics.capeJPerKg;
    }

    @Override
    public double bulkShearMps(double x, double z, double timeSeconds) {
        return diagnostics.bulkShearMps;
    }

    @Override
    public boolean hasVerticalWindProfile() {
        return mode != ClimateMode.SIMPLE;
    }

    @Override
    public VerticalWindProfile windProfileAt(double x, double z, double timeSeconds) {
        if (!hasVerticalWindProfile()) {
            return StormEnvironment.super.windProfileAt(x, z, timeSeconds);
        }
        return windProfile;
    }

    public VerticalWindProfile windProfile() {
        return windProfile;
    }

    @Override
    public StormMode preferredStormMode(double x, double z, double timeSeconds) {
        if (mode == ClimateMode.SIMPLE) return StormMode.SINGLE_CELL;
        return StormModeSelector.select(diagnostics.capeJPerKg, diagnostics.bulkShearMps, tuning);
    }

    public ConvectiveDiagnostics diagnostics() {
        return diagnostics;
    }
}
