package com.mrfuzzihead.fuzziweatherplus.climate;

/** Pure world-time to season/day mapping. No Minecraft imports; a future SeasonSavedData can own the state. */
public final class SeasonClock {

    private final double daysPerSeason;
    private final double daysPerYear;

    public SeasonClock(double daysPerSeason) {
        this.daysPerSeason = Math.max(1.0D, daysPerSeason);
        this.daysPerYear = this.daysPerSeason * 4.0D;
    }

    public double dayOfYear(long worldTimeTicks) {
        double days = worldTimeTicks / ClimateConfig.WORLD_TICKS_PER_DAY;
        double wrapped = days % daysPerYear;
        return wrapped < 0.0D ? wrapped + daysPerYear : wrapped;
    }

    public double yearFraction(long worldTimeTicks) {
        return dayOfYear(worldTimeTicks) / daysPerYear;
    }

    public SeasonPhase phase(long worldTimeTicks) {
        int index = (int) Math.floor(dayOfYear(worldTimeTicks) / daysPerSeason) % 4;
        return SeasonPhase.values()[index];
    }

    /** Northern-hemisphere-style annual curve: spring 0, summer +A, autumn 0, winter -A. */
    public double temperatureOffsetCelsius(long worldTimeTicks, double amplitudeCelsius) {
        return amplitudeCelsius * Math.sin(yearFraction(worldTimeTicks) * Math.PI * 2.0D);
    }

    public double daysPerYear() {
        return daysPerYear;
    }
}
