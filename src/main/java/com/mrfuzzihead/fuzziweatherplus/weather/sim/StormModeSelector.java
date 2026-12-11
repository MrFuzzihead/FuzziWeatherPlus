package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Design-level mode selector from the pure sounding diagnostics. CAPE/shear thresholds are guidance, not hard
 * meteorology: the checklist explicitly warns that one environment can support more than one mode.
 */
public final class StormModeSelector {

    private StormModeSelector() {}

    public static StormMode select(double capeJPerKg, double bulkShearMps) {
        double cape = Math.max(0.0D, capeJPerKg);
        double shear = Math.max(0.0D, bulkShearMps);
        if (cape < 500.0D) return StormMode.SINGLE_CELL;
        if (cape >= 1200.0D && shear >= 20.0D) return StormMode.SUPERCELL;
        if (cape >= 700.0D || shear >= 15.0D) return StormMode.MULTICELL;
        return StormMode.SINGLE_CELL;
    }
}
