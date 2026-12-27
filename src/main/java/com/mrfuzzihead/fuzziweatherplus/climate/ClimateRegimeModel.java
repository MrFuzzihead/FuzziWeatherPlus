package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Pure-core + stateful deterministic bounded multi-day climate-regime model for M6.3d.
 *
 * <p>
 * It produces design-level ENSO/NAO-like mode indices, a monsoon-like wet/dry seasonal regime, blocking,
 * jet-regime persistence, storm-track shifts, wet/dry spell memory and a seasonal storm-frequency envelope from
 * seed/config/simulated time only. No observational data, NWP or operational forecast skill is used or claimed.
 * </p>
 */
public final class ClimateRegimeModel {

    private static final double SECONDS_PER_DAY = 86400.0D;
    private static final double TWO_PI = Math.PI * 2.0D;

    public static final Envelope DISABLED = new Envelope(
        0.0D,
        0.0D,
        0,
        "FALL",
        0.0D,
        0.0D,
        0.0D,
        0.0D,
        0.0D,
        1.0D,
        0.0D,
        0.0D,
        1.0D,
        0.0D,
        0.0D,
        0.0D,
        0.0D,
        0.0D,
        0.0D);

    private final ClimateRegimeConfig config;
    private final long seed;
    private Envelope current = DISABLED;
    private long advanceCount;
    private boolean initialized;

    public ClimateRegimeModel(ClimateRegimeConfig config) {
        this(config, 0L);
    }

    public ClimateRegimeModel(ClimateRegimeConfig config, long seed) {
        this.config = config == null ? ClimateRegimeConfig.defaults() : config;
        this.seed = seed;
    }

    public ClimateRegimeConfig config() {
        return config;
    }

    public long seed() {
        return seed;
    }

    public boolean enabled() {
        return config.enabled;
    }

    public boolean initialized() {
        return initialized;
    }

    public long advanceCount() {
        return advanceCount;
    }

    public Envelope current() {
        return current;
    }

    public synchronized void reset() {
        current = DISABLED;
        advanceCount = 0L;
        initialized = false;
    }

    /**
     * Advances bounded regime memory toward the deterministic seed/time/season target. When disabled this is a no-op
     * and {@link #current()} remains the disabled/neutral envelope.
     */
    public synchronized Envelope advance(double dtSeconds, double timeSeconds, SeasonTracker.SeasonState season) {
        if (!config.enabled) return current;
        double time = finiteNonNegative(timeSeconds);
        Envelope target = targetEnvelope(config, seed, time, season);
        if (!initialized) {
            current = target;
            initialized = true;
            advanceCount = 1L;
            return current;
        }
        double dt = finiteNonNegative(dtSeconds);
        double alpha = 1.0D - Math.exp(-Math.min(86400.0D, dt) / config.regimeRelaxationSeconds);
        alpha = clamp(alpha, 0.0D, 1.0D);
        double memoryAlpha = 1.0D - Math.exp(-Math.min(86400.0D, dt) / config.wetDryMemoryTauSeconds);
        memoryAlpha = clamp(memoryAlpha, 0.0D, 1.0D);
        double wetDry = lerp(current.wetDryIndex, target.wetDryIndex, memoryAlpha);
        double wetSpell = current.wetSpellSeconds;
        double drySpell = current.drySpellSeconds;
        if (wetDry >= 0.25D) {
            wetSpell = Math.min(config.maxSpellSeconds, wetSpell + dt);
            drySpell = Math.max(0.0D, drySpell - dt * 0.5D);
        } else if (wetDry <= -0.25D) {
            drySpell = Math.min(config.maxSpellSeconds, drySpell + dt);
            wetSpell = Math.max(0.0D, wetSpell - dt * 0.5D);
        } else {
            wetSpell = Math.max(0.0D, wetSpell - dt * 0.25D);
            drySpell = Math.max(0.0D, drySpell - dt * 0.25D);
        }
        current = new Envelope(
            time,
            season == null ? target.season01 : clamp01(season.seasonalPhase01),
            season == null ? target.seasonIndex : season.seasonIndex,
            season == null ? target.seasonName : season.seasonName,
            lerp(current.ensoIndex, target.ensoIndex, alpha),
            lerp(current.naoIndex, target.naoIndex, alpha),
            lerp(current.monsoonIndex, target.monsoonIndex, alpha),
            lerp(current.blocking01, target.blocking01, alpha),
            lerp(current.jetRegimeIndex, target.jetRegimeIndex, alpha),
            lerp(current.jetSpeedFactor, target.jetSpeedFactor, alpha),
            lerp(current.stormTrackShiftX, target.stormTrackShiftX, alpha),
            lerp(current.stormTrackShiftZ, target.stormTrackShiftZ, alpha),
            lerp(current.stormFrequencyMultiplier, target.stormFrequencyMultiplier, alpha),
            wetDry,
            lerp(current.temperatureAnomalyC, target.temperatureAnomalyC, alpha),
            lerp(current.moistureAnomaly01, target.moistureAnomaly01, alpha),
            wetSpell,
            drySpell,
            Math.max(1.0D, config.wetDryMemoryTauSeconds));
        current = current.sanitized(config);
        advanceCount++;
        return current;
    }

    /** Pure deterministic target envelope for a seed/time/season; useful for diagnostics and reproducibility tests. */
    public static Envelope targetEnvelope(ClimateRegimeConfig config, long seed, double timeSeconds,
        SeasonTracker.SeasonState season) {
        ClimateRegimeConfig cfg = config == null ? ClimateRegimeConfig.defaults() : config;
        double t = finiteNonNegative(timeSeconds);
        double season01 = season == null ? 0.0D : clamp01(season.seasonalPhase01);
        int seasonIndex = season == null ? 2 : season.seasonIndex;
        String seasonName = season == null ? "Fall" : season.seasonName;
        double phaseRad = season == null ? Math.PI : season.seasonalPhaseRadians;
        double pEnso = phase(seed, 0xE150L);
        double pNao = phase(seed, 0x4E414FL);
        double pBlock = phase(seed, 0xB10C4BL);
        double pJet = phase(seed, 0x4A4554L);
        double pTrack = phase(seed, 0x54524143L);
        double pWet = phase(seed, 0x574554L);
        double pMonsoon = phase(seed, 0x4D4F4EL);
        double ensoWave = cycle(t, cfg.ensoPeriodDays, pEnso);
        double naoWave = cycle(t, cfg.naoPeriodDays, pNao);
        double blockWave = cycle(t, cfg.blockingPeriodDays, pBlock);
        double jetWave = cycle(t, cfg.jetRegimePeriodDays, pJet);
        double trackWave = cycle(t, cfg.stormTrackShiftPeriodDays, pTrack);
        double wetWave = cycle(t, cfg.wetDrySpellPeriodDays, pWet);
        double ensoIndex = clamp(
            cfg.ensoAmplitude
                * (0.70D * ensoWave + 0.20D * cycle(t, cfg.ensoPeriodDays * 0.5D, pEnso) + 0.10D * naoWave),
            -1.0D,
            1.0D);
        double naoIndex = clamp(
            cfg.naoAmplitude * (0.70D * naoWave + 0.20D * cycle(t, cfg.naoPeriodDays * 0.5D, pNao) + 0.10D * blockWave),
            -1.0D,
            1.0D);
        double monsoonWave = Math.sin(phaseRad + pMonsoon + 0.25D * naoIndex);
        double monsoonIndex = clamp01(0.5D + 0.5D * cfg.monsoonAmplitude * (monsoonWave + 0.20D * ensoIndex));
        double blocking01 = clamp01(
            0.5D + 0.5D * cfg.blockingAmplitude
                * (0.70D * blockWave + 0.30D * cycle(t, cfg.blockingPeriodDays * 2.0D, pBlock)) + 0.12D * naoIndex);
        double jetRegimeIndex = clamp(
            cfg.jetRegimeAmplitude * (0.70D * jetWave + 0.20D * naoIndex + 0.10D * blockWave),
            -1.0D,
            1.0D);
        double jetSpeedFactor = clamp(
            0.95D + 0.22D * jetRegimeIndex + 0.10D * naoIndex - 0.12D * blocking01,
            0.45D,
            1.60D);
        double trackX = clamp(
            cfg.stormTrackShiftAmplitude * (0.55D * trackWave + 0.30D * naoIndex + 0.15D * jetRegimeIndex),
            -1.0D,
            1.0D);
        double trackZ = clamp(
            cfg.stormTrackShiftAmplitude
                * (0.55D * cycle(t, cfg.stormTrackShiftPeriodDays, pTrack + 1.7D) + 0.25D * ensoIndex),
            -1.0D,
            1.0D);
        double wetDry = clamp(
            cfg.wetDryMemoryAmplitude
                * (0.45D * (monsoonIndex * 2.0D - 1.0D) + 0.25D * naoIndex - 0.20D * ensoIndex + 0.15D * wetWave),
            -1.0D,
            1.0D);
        double monsoonSigned = monsoonIndex * 2.0D - 1.0D;
        double stormFrequencyMultiplier = clamp(
            1.0D + cfg.stormFrequencyModulation
                * (0.45D * monsoonSigned + 0.25D * naoIndex - 0.20D * blocking01 + 0.15D * wetDry),
            0.25D,
            2.0D);
        double temperatureAnomalyC = clamp(
            cfg.temperatureAnomalyScaleC
                * (0.45D * ensoIndex + 0.25D * naoIndex + 0.15D * monsoonSigned - 0.15D * blocking01),
            -Math.abs(cfg.temperatureAnomalyScaleC),
            Math.abs(cfg.temperatureAnomalyScaleC));
        double moistureAnomaly = clamp(
            cfg.moistureAnomalyScale01
                * (0.50D * monsoonSigned + 0.25D * naoIndex - 0.20D * ensoIndex + 0.20D * wetDry),
            -Math.abs(cfg.moistureAnomalyScale01),
            Math.abs(cfg.moistureAnomalyScale01));
        return new Envelope(
            t,
            season01,
            seasonIndex,
            seasonName,
            ensoIndex,
            naoIndex,
            monsoonIndex,
            blocking01,
            jetRegimeIndex,
            jetSpeedFactor,
            trackX,
            trackZ,
            stormFrequencyMultiplier,
            wetDry,
            temperatureAnomalyC,
            moistureAnomaly,
            0.0D,
            0.0D,
            Math.max(1.0D, cfg.wetDryMemoryTauSeconds));
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(config.enabled, seed, current, advanceCount, initialized);
    }

    public synchronized void restore(Snapshot snapshot) {
        if (snapshot == null || !config.enabled) {
            reset();
            return;
        }
        current = snapshot.envelope == null ? DISABLED : snapshot.envelope.sanitized(config);
        advanceCount = Math.max(0L, snapshot.advanceCount);
        initialized = snapshot.initialized || advanceCount > 0L;
    }

    private static double cycle(double timeSeconds, double periodDays, double phase) {
        double period = Math.max(1.0D, periodDays) * SECONDS_PER_DAY;
        return Math.sin(TWO_PI * timeSeconds / period + phase);
    }

    private static double phase(long seed, long salt) {
        long x = seed * 0x9E3779B97F4A7C15L ^ salt * 0xBF58476D1CE4E5B9L;
        x ^= x >>> 33;
        x *= 0xff51afd7ed558ccdL;
        x ^= x >>> 33;
        x *= 0xc4ceb9fe1a85ec53L;
        x ^= x >>> 33;
        double unit = (x >>> 11) * (1.0D / (1L << 53));
        return unit * TWO_PI;
    }

    private static double finiteNonNegative(double value) {
        return Double.isFinite(value) && value > 0.0D ? value : 0.0D;
    }

    private static double lerp(double from, double to, double alpha) {
        return from + (to - from) * alpha;
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static double clamp01(double value) {
        return clamp(value, 0.0D, 1.0D);
    }

    /** Immutable bounded regime envelope. */
    public static final class Envelope {

        public final double timeSeconds;
        public final double season01;
        public final int seasonIndex;
        public final String seasonName;
        public final double ensoIndex;
        public final double naoIndex;
        public final double monsoonIndex;
        public final double blocking01;
        public final double jetRegimeIndex;
        public final double jetSpeedFactor;
        public final double stormTrackShiftX;
        public final double stormTrackShiftZ;
        public final double stormFrequencyMultiplier;
        public final double wetDryIndex;
        public final double temperatureAnomalyC;
        public final double moistureAnomaly01;
        public final double wetSpellSeconds;
        public final double drySpellSeconds;
        public final double memoryTauSeconds;

        public Envelope(double timeSeconds, double season01, int seasonIndex, String seasonName, double ensoIndex,
            double naoIndex, double monsoonIndex, double blocking01, double jetRegimeIndex, double jetSpeedFactor,
            double stormTrackShiftX, double stormTrackShiftZ, double stormFrequencyMultiplier, double wetDryIndex,
            double temperatureAnomalyC, double moistureAnomaly01, double wetSpellSeconds, double drySpellSeconds,
            double memoryTauSeconds) {
            this.timeSeconds = timeSeconds;
            this.season01 = season01;
            this.seasonIndex = seasonIndex;
            this.seasonName = seasonName == null ? "Fall" : seasonName;
            this.ensoIndex = ensoIndex;
            this.naoIndex = naoIndex;
            this.monsoonIndex = monsoonIndex;
            this.blocking01 = blocking01;
            this.jetRegimeIndex = jetRegimeIndex;
            this.jetSpeedFactor = jetSpeedFactor;
            this.stormTrackShiftX = stormTrackShiftX;
            this.stormTrackShiftZ = stormTrackShiftZ;
            this.stormFrequencyMultiplier = stormFrequencyMultiplier;
            this.wetDryIndex = wetDryIndex;
            this.temperatureAnomalyC = temperatureAnomalyC;
            this.moistureAnomaly01 = moistureAnomaly01;
            this.wetSpellSeconds = wetSpellSeconds;
            this.drySpellSeconds = drySpellSeconds;
            this.memoryTauSeconds = memoryTauSeconds;
        }

        Envelope sanitized(ClimateRegimeConfig cfg) {
            return new Envelope(
                finiteNonNegative(timeSeconds),
                clamp01(season01),
                Math.max(0, Math.min(3, seasonIndex)),
                seasonName,
                clamp(ensoIndex, -1.0D, 1.0D),
                clamp(naoIndex, -1.0D, 1.0D),
                clamp01(monsoonIndex),
                clamp01(blocking01),
                clamp(jetRegimeIndex, -1.0D, 1.0D),
                clamp(jetSpeedFactor, 0.45D, 1.60D),
                clamp(stormTrackShiftX, -1.0D, 1.0D),
                clamp(stormTrackShiftZ, -1.0D, 1.0D),
                clamp(stormFrequencyMultiplier, 0.25D, 2.0D),
                clamp(wetDryIndex, -1.0D, 1.0D),
                clamp(
                    temperatureAnomalyC,
                    -Math.abs(cfg.temperatureAnomalyScaleC),
                    Math.abs(cfg.temperatureAnomalyScaleC)),
                clamp(moistureAnomaly01, -Math.abs(cfg.moistureAnomalyScale01), Math.abs(cfg.moistureAnomalyScale01)),
                clamp(wetSpellSeconds, 0.0D, cfg.maxSpellSeconds),
                clamp(drySpellSeconds, 0.0D, cfg.maxSpellSeconds),
                Math.max(1.0D, memoryTauSeconds));
        }
    }

    /** Portable optional snapshot including current envelope and wet/dry spell memory. */
    public static final class Snapshot {

        public final boolean enabled;
        public final long seed;
        public final Envelope envelope;
        public final long advanceCount;
        public final boolean initialized;

        public Snapshot(boolean enabled, long seed, Envelope envelope, long advanceCount, boolean initialized) {
            this.enabled = enabled;
            this.seed = seed;
            this.envelope = envelope;
            this.advanceCount = Math.max(0L, advanceCount);
            this.initialized = initialized;
        }
    }
}
