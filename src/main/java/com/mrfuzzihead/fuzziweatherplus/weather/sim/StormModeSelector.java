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
        return select(capeJPerKg, bulkShearMps, 0.0D, tuning);
    }

    /**
     * Includes resolved lift from fronts/outflow. Lift can organize a marginal environment into a multicell or
     * line, but it cannot manufacture a supercell without the CAPE/shear support.
     */
    public static StormMode select(double capeJPerKg, double bulkShearMps, double frontLift01,
        ClimateTuning.Storm tuning) {
        double cape = Math.max(0.0D, capeJPerKg);
        double shear = Math.max(0.0D, bulkShearMps);
        double lift = Math.max(0.0D, Math.min(1.0D, frontLift01));
        if (cape < tuning.singleMaxCapeJPerKg && lift < 0.55D) return StormMode.SINGLE_CELL;
        if (cape >= tuning.supercellMinCapeJPerKg && shear >= tuning.supercellMinShearMps) {
            return StormMode.SUPERCELL;
        }
        // A strongly sheared, deep CAPE environment organizes into a line rather than an isolated multicell.
        if (cape >= tuning.multicellMinCapeJPerKg * (lift >= 0.55D ? 0.75D : 1.0D) && shear >= 22.0D) {
            return StormMode.SQUALL_LINE;
        }
        if (cape >= tuning.multicellMinCapeJPerKg || shear >= tuning.multicellMinShearMps || lift >= 0.55D) {
            return StormMode.MULTICELL;
        }
        return StormMode.SINGLE_CELL;
    }
}
