package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfileFactory;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ConvectiveDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionCandidate;

/**
 * Derives convective diagnostics from the same composed climate sample used by the rest of the storm environment.
 *
 * <p>
 * The older {@link ConvectiveStormEnvironment} wraps a fixed sounding. This adapter builds a sounding at each point
 * from the live atmospheric sample, so surface heating, fronts, pressure, moisture and wind shear all feed the
 * CAPE/CIN and storm-mode decision through one path. A one-entry cache avoids rebuilding the profile several times
 * during a single storm query.
 * </p>
 */
public final class ClimateConvectiveEnvironment implements StormEnvironment {

    private final ClimateStormEnvironment delegate;
    private final AtmosphericProfileFactory profileFactory;
    private final ClimateMode mode;
    private final ClimateTuning.Storm tuning;
    private final AtmosphereGrid grid;

    private boolean hasCache;
    private double cacheX;
    private double cacheZ;
    private double cacheTimeSeconds;
    private AtmosphericProfile cacheProfile;
    private VerticalWindProfile cacheWindProfile;
    private ConvectiveDiagnostics cacheDiagnostics;
    private boolean cacheUsesGrid;
    private long cacheGridVersion = Long.MIN_VALUE;

    public ClimateConvectiveEnvironment(ClimateStormEnvironment delegate, AtmosphericProfileFactory profileFactory) {
        this(delegate, profileFactory, ClimateMode.SIMULATION, ClimateTuning.Storm.defaults());
    }

    public ClimateConvectiveEnvironment(ClimateStormEnvironment delegate, AtmosphericProfileFactory profileFactory,
        ClimateMode mode, ClimateTuning.Storm tuning) {
        this(delegate, profileFactory, mode, tuning, null);
    }

    public ClimateConvectiveEnvironment(ClimateStormEnvironment delegate, AtmosphericProfileFactory profileFactory,
        ClimateMode mode, ClimateTuning.Storm tuning, AtmosphereGrid grid) {
        if (delegate == null) throw new IllegalArgumentException("delegate");
        if (profileFactory == null) throw new IllegalArgumentException("profileFactory");
        if (tuning == null) throw new IllegalArgumentException("tuning");
        this.delegate = delegate;
        this.profileFactory = profileFactory;
        this.mode = mode == null ? ClimateMode.SIMULATION : mode;
        this.tuning = tuning;
        this.grid = grid;
    }

    private boolean gridActive(double x, double z) {
        return grid != null && mode != ClimateMode.SIMPLE && grid.isInitialized() && grid.contains(x, z);
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        if (gridActive(x, z)) return grid.surfaceWindXMps(x, z);
        return delegate.windXMps(x, z, timeSeconds);
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        if (gridActive(x, z)) return grid.surfaceWindZMps(x, z);
        return delegate.windZMps(x, z, timeSeconds);
    }

    @Override
    public double moistureSupplyAt(double x, double z, double timeSeconds) {
        if (gridActive(x, z)) return 0.15D + grid.moistureAt(x, z) * 0.8D;
        return delegate.moistureSupplyAt(x, z, timeSeconds);
    }

    @Override
    public double temperatureAt(double x, double z, double timeSeconds) {
        if (gridActive(x, z)) return grid.temperatureNormalizedAt(x, z);
        return delegate.temperatureAt(x, z, timeSeconds);
    }

    @Override
    public double instabilityAt(double x, double z, double timeSeconds) {
        if (gridActive(x, z)) {
            double profile = Math.min(1.0D, diagnosticsAt(x, z, timeSeconds).capeJPerKg / 3000.0D);
            return clamp01(profile);
        }
        double sampled = delegate.instabilityAt(x, z, timeSeconds);
        double profile = Math.min(1.0D, diagnosticsAt(x, z, timeSeconds).capeJPerKg / 3000.0D);
        return Math.max(sampled, profile);
    }

    @Override
    public double frontLiftAt(double x, double z, double timeSeconds) {
        if (gridActive(x, z)) return grid.frontLiftAt(x, z);
        return delegate.frontLiftAt(x, z, timeSeconds);
    }

    @Override
    public void consumeMoistureAt(double x, double z, double timeSeconds, double amount) {
        if (gridActive(x, z)) {
            grid.consumeMoistureAt(x, z, amount);
            return;
        }
        delegate.consumeMoistureAt(x, z, timeSeconds, amount);
    }

    @Override
    public double initiationFactorAt(double x, double z, double timeSeconds) {
        if (gridActive(x, z)) return grid.initiationFactorAt(x, z);
        return 1.0D;
    }

    @Override
    public boolean allowsInitiationAt(double x, double z, double timeSeconds) {
        if (gridActive(x, z)) return grid.allowsInitiationAt(x, z);
        return true;
    }

    @Override
    public boolean resolvedConvectionInitiationEnabled() {
        return grid != null && mode != ClimateMode.SIMPLE
            && grid.isInitialized()
            && grid.resolvedConvectionConfig().enabled;
    }

    @Override
    public List<ResolvedConvectionCandidate> resolvedConvectionCandidates(double timeSeconds, int maxCandidates) {
        if (!resolvedConvectionInitiationEnabled()) return Collections.emptyList();
        return grid.resolvedConvectionCandidates(timeSeconds, maxCandidates);
    }

    @Override
    public boolean canConsumeResolvedConvectionInitiation(ResolvedConvectionCandidate candidate, double timeSeconds) {
        if (!resolvedConvectionInitiationEnabled() || candidate == null) return false;
        return grid.canConsumeResolvedConvectionInitiation(candidate.x, candidate.z, timeSeconds);
    }

    @Override
    public boolean consumeResolvedConvectionInitiation(ResolvedConvectionCandidate candidate, double timeSeconds) {
        if (!resolvedConvectionInitiationEnabled() || candidate == null) return false;
        return grid.consumeResolvedConvectionInitiation(
            candidate.x,
            candidate.z,
            timeSeconds,
            candidate.consumeMoisture01,
            candidate.consumeEnergyC);
    }

    @Override
    public int resolvedConvectionMaxTriggersPerStep() {
        if (grid == null) return 1;
        return grid.resolvedConvectionConfig().maxTriggersPerStep;
    }

    @Override
    public double capeJPerKg(double x, double z, double timeSeconds) {
        return diagnosticsAt(x, z, timeSeconds).capeJPerKg;
    }

    @Override
    public double bulkShearMps(double x, double z, double timeSeconds) {
        return diagnosticsAt(x, z, timeSeconds).bulkShearMps;
    }

    @Override
    public double graupelProxyAt(double x, double z, double timeSeconds) {
        if (!gridActive(x, z)) return 0.0D;
        try {
            return grid.sampleColumn(x, z).graupel01;
        } catch (RuntimeException ignored) {
            return 0.0D;
        }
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
        ensureCache(x, z, timeSeconds);
        return cacheWindProfile;
    }

    public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
        ensureCache(x, z, timeSeconds);
        return cacheProfile;
    }

    @Override
    public StormMode preferredStormMode(double x, double z, double timeSeconds) {
        if (mode == ClimateMode.SIMPLE) return StormMode.SINGLE_CELL;
        ConvectiveDiagnostics diagnostics = diagnosticsAt(x, z, timeSeconds);
        double lift = gridActive(x, z) ? grid.frontLiftAt(x, z) : delegate.frontLiftAt(x, z, timeSeconds);
        return StormModeSelector.select(diagnostics.capeJPerKg, diagnostics.bulkShearMps, lift, tuning);
    }

    public ClimateSample climateAt(double x, double z) {
        if (grid != null && mode != ClimateMode.SIMPLE && grid.isInitialized() && grid.contains(x, z)) {
            return grid.sampleClimate(x, z, grid.timeSeconds());
        }
        return delegate.climateAt(x, z);
    }

    public AtmosphereGrid grid() {
        return grid;
    }

    public ConvectiveDiagnostics diagnosticsAt(double x, double z, double timeSeconds) {
        ensureCache(x, z, timeSeconds);
        return cacheDiagnostics;
    }

    private void ensureCache(double x, double z, double timeSeconds) {
        boolean usesGrid = gridActive(x, z);
        long gridVersion = usesGrid ? grid.stateVersion() : Long.MIN_VALUE;
        if (hasCache && cacheX == x
            && cacheZ == z
            && cacheTimeSeconds == timeSeconds
            && cacheUsesGrid == usesGrid
            && (!usesGrid || cacheGridVersion == gridVersion)) {
            return;
        }
        AtmosphericProfile profile;
        if (usesGrid) {
            profile = grid.profileAt(x, z, timeSeconds);
        } else {
            ClimateSample sample = delegate.climateAt(x, z);
            profile = profileFactory.profileAt(sample, x, z, timeSeconds);
        }
        cacheProfile = profile;
        cacheDiagnostics = ConvectiveDiagnostics.analyze(profile, tuning.entrainmentFractionPerKm);
        cacheWindProfile = VerticalWindProfile.fromAtmosphericProfile(profile);
        cacheX = x;
        cacheZ = z;
        cacheTimeSeconds = timeSeconds;
        cacheUsesGrid = usesGrid;
        cacheGridVersion = gridVersion;
        hasCache = true;
    }

    /** Drops the one-entry profile cache after runtime restore or grid reset. */
    public void invalidateCache() {
        hasCache = false;
        cacheUsesGrid = false;
        cacheGridVersion = Long.MIN_VALUE;
    }

    private static double clamp01(double value) {
        if (!(value > 0.0D)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
