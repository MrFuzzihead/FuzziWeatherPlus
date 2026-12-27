package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Pure deterministic time-based backend season tracker for M6.3d.
 *
 * <p>
 * This is intentionally a small core foundation for future seasonal systems: it maps world time to season
 * index/name/progress, calendar year, hemisphere and a smooth seasonal phase. It does not alter gameplay, crop growth,
 * blocks, HUD, commands or Serene Seasons integration, and uses no external data or wall clock.
 * </p>
 */
public final class SeasonTracker {

    private final double daysPerSeason;
    private final double daysPerYear;
    private final boolean southernHemisphere;

    public SeasonTracker(double daysPerSeason, boolean southernHemisphere) {
        this.daysPerSeason = Double.isFinite(daysPerSeason) ? Math.max(1.0D, daysPerSeason) : 7.0D;
        this.daysPerYear = this.daysPerSeason * 4.0D;
        this.southernHemisphere = southernHemisphere;
    }

    public static SeasonTracker from(SeasonClock clock, ClimateConfig config) {
        double daysPerSeason = clock == null ? (config == null ? 7.0D : config.daysPerSeason())
            : Math.max(1.0D, clock.daysPerYear() / 4.0D);
        boolean southern = config != null && config.southernHemisphere();
        return new SeasonTracker(daysPerSeason, southern);
    }

    public static SeasonTracker defaults() {
        return new SeasonTracker(7.0D, false);
    }

    public double daysPerSeason() {
        return daysPerSeason;
    }

    public double daysPerYear() {
        return daysPerYear;
    }

    public boolean southernHemisphere() {
        return southernHemisphere;
    }

    public String hemisphereName() {
        return southernHemisphere ? "SOUTHERN" : "NORTHERN";
    }

    public SeasonState sample(long worldTimeTicks) {
        double days = worldTimeTicks / ClimateConfig.WORLD_TICKS_PER_DAY;
        double dayOfYear = days % daysPerYear;
        if (dayOfYear < 0.0D) dayOfYear += daysPerYear;
        long yearIndex = (long) Math.floor(days / daysPerYear);
        double yearFraction = dayOfYear / daysPerYear;
        double shifted = (yearFraction + (southernHemisphere ? 0.5D : 0.0D)) % 1.0D;
        if (shifted < 0.0D) shifted += 1.0D;
        double position = shifted * 4.0D;
        int seasonIndex = ((int) Math.floor(position)) % 4;
        if (seasonIndex < 0) seasonIndex += 4;
        double progress = position - Math.floor(position);
        Season season = Season.fromIndex(seasonIndex);
        double phaseRadians = shifted * Math.PI * 2.0D;
        double temperatureFactor = Math.sin(phaseRadians);
        double humidityFactor = Math.sin((shifted + 0.25D) * Math.PI * 2.0D);
        return new SeasonState(
            worldTimeTicks,
            dayOfYear,
            yearIndex,
            yearFraction,
            seasonIndex,
            season,
            progress,
            southernHemisphere,
            hemisphereName(),
            shifted,
            phaseRadians,
            temperatureFactor,
            humidityFactor);
    }

    public Snapshot snapshot(long worldTimeTicks) {
        return new Snapshot(sample(worldTimeTicks));
    }

    public String describe(long worldTimeTicks) {
        SeasonState state = sample(worldTimeTicks);
        return "season=" + state.seasonName
            + " index="
            + state.seasonIndex
            + " progress="
            + round3(state.seasonProgress01)
            + " year="
            + state.yearIndex
            + " yearFraction="
            + round3(state.yearFraction)
            + " hemisphere="
            + state.hemisphere
            + " phaseRad="
            + round3(state.seasonalPhaseRadians);
    }

    private static double round3(double value) {
        return Math.round(value * 1000.0D) / 1000.0D;
    }

    /** Immutable sampled season diagnostics. */
    public static final class SeasonState {

        public final long worldTimeTicks;
        public final double dayOfYear;
        public final long yearIndex;
        public final double yearFraction;
        public final int seasonIndex;
        public final Season season;
        public final String seasonName;
        public final double seasonProgress01;
        public final boolean southernHemisphere;
        public final String hemisphere;
        public final double seasonalPhase01;
        public final double seasonalPhaseRadians;
        public final double temperatureFactor;
        public final double humidityFactor;

        SeasonState(long worldTimeTicks, double dayOfYear, long yearIndex, double yearFraction, int seasonIndex,
            Season season, double seasonProgress01, boolean southernHemisphere, String hemisphere,
            double seasonalPhase01, double seasonalPhaseRadians, double temperatureFactor, double humidityFactor) {
            this.worldTimeTicks = worldTimeTicks;
            this.dayOfYear = dayOfYear;
            this.yearIndex = yearIndex;
            this.yearFraction = yearFraction;
            this.seasonIndex = seasonIndex;
            this.season = season;
            this.seasonName = season == null ? "FALL" : season.displayName();
            this.seasonProgress01 = seasonProgress01;
            this.southernHemisphere = southernHemisphere;
            this.hemisphere = hemisphere;
            this.seasonalPhase01 = seasonalPhase01;
            this.seasonalPhaseRadians = seasonalPhaseRadians;
            this.temperatureFactor = temperatureFactor;
            this.humidityFactor = humidityFactor;
        }
    }

    /** Portable snapshot of the time-derived season state; older saves can reconstruct it from world time. */
    public static final class Snapshot {

        public final long worldTimeTicks;
        public final double dayOfYear;
        public final long yearIndex;
        public final double yearFraction;
        public final int seasonIndex;
        public final Season season;
        public final double seasonProgress01;
        public final boolean southernHemisphere;
        public final String hemisphere;
        public final double seasonalPhase01;
        public final double seasonalPhaseRadians;

        public Snapshot(SeasonState state) {
            if (state == null) throw new IllegalArgumentException("state");
            this.worldTimeTicks = state.worldTimeTicks;
            this.dayOfYear = state.dayOfYear;
            this.yearIndex = state.yearIndex;
            this.yearFraction = state.yearFraction;
            this.seasonIndex = state.seasonIndex;
            this.season = state.season;
            this.seasonProgress01 = state.seasonProgress01;
            this.southernHemisphere = state.southernHemisphere;
            this.hemisphere = state.hemisphere;
            this.seasonalPhase01 = state.seasonalPhase01;
            this.seasonalPhaseRadians = state.seasonalPhaseRadians;
        }

        public String seasonName() {
            return season == null ? "FALL" : season.displayName();
        }
    }
}
