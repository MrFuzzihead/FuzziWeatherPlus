package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Small normalized warm-cloud budget used by the organized-convection prototype. It is not a microphysics scheme:
 * condensate is a single bulk category, and loading/evaporation/downdraft are bounded indices derived from that
 * category. The ledger is explicit so mass closure can be asserted deterministically.
 */
public final class CondensateBudget {

    private static final double MAX_CONDENSATE = 4.0D;

    // Volatile so lock-free readers (precipitationRate, reports) do not see stale or torn state while a
    // synchronized Storm tick mutates these fields. The final constant stays final.
    private volatile double condensate;
    private volatile double precipitationFlux;
    private volatile double evaporationRate;
    private volatile double loading01;
    private volatile double downdraft01;
    private volatile double cumulativeIn;
    private volatile double cumulativeOut;

    /** Advances the budget in simulated seconds. Inputs are normalized 0..1 indices. */
    public void update(double dtSeconds, double updraft01, double moisture01, double dryAir01) {
        if (!(dtSeconds > 0.0D) || !Double.isFinite(dtSeconds)) return;
        double updraft = clamp01(updraft01);
        double moisture = clamp01(moisture01);
        double dryAir = clamp01(dryAir01);

        double inflow = updraft * (0.35D + 0.65D * moisture) * 0.10D * dtSeconds;
        double available = condensate + inflow;
        double precipitation = Math.min(available, (0.025D + 0.22D * Math.min(1.5D, available)) * dtSeconds);
        double evaporation = Math
            .min(available - precipitation, (0.015D + 0.18D * dryAir) * (0.35D + 0.65D * updraft) * dtSeconds);
        double next = available - precipitation - evaporation;
        if (next > MAX_CONDENSATE) {
            // Keep the field bounded without hiding the excess from the ledger: it is treated as fallout.
            precipitation += next - MAX_CONDENSATE;
            next = MAX_CONDENSATE;
        }

        condensate = Math.max(0.0D, next);
        precipitationFlux = precipitation / dtSeconds;
        evaporationRate = evaporation / dtSeconds;
        cumulativeIn += inflow;
        cumulativeOut += precipitation + evaporation;
        loading01 = clamp01(condensate / (0.45D + condensate));
        downdraft01 = clamp01(evaporation / dtSeconds * 4.0D + loading01 * 0.20D);
    }

    public double condensate() {
        return condensate;
    }

    public double precipitationFlux() {
        return precipitationFlux;
    }

    public double evaporationRate() {
        return evaporationRate;
    }

    public double loading01() {
        return loading01;
    }

    public double downdraft01() {
        return downdraft01;
    }

    public double cumulativeIn() {
        return cumulativeIn;
    }

    public double cumulativeOut() {
        return cumulativeOut;
    }

    /** Absolute ledger imbalance; a correct update stays within floating-point noise. */
    public double closureError() {
        return Math.abs(cumulativeIn - (condensate + cumulativeOut));
    }

    public Snapshot snapshot() {
        return new Snapshot(
            condensate,
            precipitationFlux,
            evaporationRate,
            loading01,
            downdraft01,
            cumulativeIn,
            cumulativeOut);
    }

    public void restore(Snapshot snapshot) {
        if (snapshot == null) {
            reset();
            return;
        }
        condensate = snapshot.condensate;
        precipitationFlux = snapshot.precipitationFlux;
        evaporationRate = snapshot.evaporationRate;
        loading01 = snapshot.loading01;
        downdraft01 = snapshot.downdraft01;
        cumulativeIn = snapshot.cumulativeIn;
        cumulativeOut = snapshot.cumulativeOut;
    }

    public static final class Snapshot {

        public final double condensate;
        public final double precipitationFlux;
        public final double evaporationRate;
        public final double loading01;
        public final double downdraft01;
        public final double cumulativeIn;
        public final double cumulativeOut;

        public Snapshot(double condensate, double precipitationFlux, double evaporationRate, double loading01,
            double downdraft01, double cumulativeIn, double cumulativeOut) {
            this.condensate = condensate;
            this.precipitationFlux = precipitationFlux;
            this.evaporationRate = evaporationRate;
            this.loading01 = loading01;
            this.downdraft01 = downdraft01;
            this.cumulativeIn = cumulativeIn;
            this.cumulativeOut = cumulativeOut;
        }
    }

    public void reset() {
        condensate = 0.0D;
        precipitationFlux = 0.0D;
        evaporationRate = 0.0D;
        loading01 = 0.0D;
        downdraft01 = 0.0D;
        cumulativeIn = 0.0D;
        cumulativeOut = 0.0D;
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value)) return 0.0D;
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
