package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Enhanced Fujita intensity class used as a tornado presentation/diagnostic proxy.
 *
 * <p>
 * The class is derived from peak wind speed only; it is not a damage survey. Thresholds are the operational EF
 * lower bounds in metres per second (EF0 29, EF1 38, EF2 49, EF3 60, EF4 74, EF5 89). Anything below EF0 is
 * reported as {@link #EFU}.
 * </p>
 */
public enum TornadoIntensity {

    EFU("EFU", 0.0D),
    EF0("EF0", 29.0D),
    EF1("EF1", 38.0D),
    EF2("EF2", 49.0D),
    EF3("EF3", 60.0D),
    EF4("EF4", 74.0D),
    EF5("EF5", 89.0D);

    private final String label;
    private final double minWindMps;

    TornadoIntensity(String label, double minWindMps) {
        this.label = label;
        this.minWindMps = minWindMps;
    }

    public String label() {
        return label;
    }

    public double minWindMps() {
        return minWindMps;
    }

    /**
     * Returns the highest EF class whose lower wind threshold is at or below the supplied peak wind. Non-finite
     * and negative values sanitize to zero and return {@link #EFU}.
     */
    public static TornadoIntensity fromPeakWindMps(double peakWindMps) {
        double peak = Double.isFinite(peakWindMps) && peakWindMps > 0.0D ? peakWindMps : 0.0D;
        TornadoIntensity result = EFU;
        for (TornadoIntensity intensity : values()) {
            if (peak >= intensity.minWindMps) {
                result = intensity;
            } else {
                break;
            }
        }
        return result;
    }

    @Override
    public String toString() {
        return label;
    }
}
