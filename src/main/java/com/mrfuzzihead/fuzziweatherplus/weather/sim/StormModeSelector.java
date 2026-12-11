package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;

/**
 * Design-level mode selector from the pure sounding diagnostics. CAPE/shear thresholds are guidance, not hard
 * meteorology: the checklist explicitly warns that one environment can support more than one mode.
 */
public final class StormModeSelector {

    private StormModeSelector() {}

    public static StormMode select(double capeJPerKg, double bulkShearMps) {
        return select(capeJPerKg, bulkShearMps, ClimateTuning.Storm.defaults());
    }

    public static StormMode select(double capeJPerKg, double bulkShearMps, ClimateTuning.Storm tuning) {
        double cape = Math.max(0.0D, capeJPerKg);
        double shear = Math.max(0.0D, bulkShearMps);
        if (cape < tuning.singleMaxCapeJPerKg) return StormMode.SINGLE_CELL;
        if (cape >= tuning.supercellMinCapeJPerKg && shear >= tuning.supercellMinShearMps) {
            return StormMode.SUPERCELL;
        }
        if (cape >= tuning.multicellMinCapeJPerKg || shear >= tuning.multicellMinShearMps) {
            return StormMode.MULTICELL;
        }
        return StormMode.SINGLE_CELL;
    }
}
