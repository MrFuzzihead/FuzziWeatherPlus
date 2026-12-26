package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

/**
 * Immutable verification summary. Rates/means are NaN when no resolved samples exist; formatters render unavailable
 * values as n/a/null. No future-prediction fields.
 */
public final class VerificationSummary {

    public final int forecastRecords;
    public final int forecastResolved;
    public final int forecastPending;
    public final int forecastHits;
    public final int forecastFalseAlarms;
    public final int forecastMisses;
    public final int forecastUnknown;
    public final double forecastHitRate;
    public final double forecastFalseAlarmRate;
    public final double forecastMissRate;
    public final double forecastBrierScore;
    public final double meanAbsoluteEtaErrorSeconds;
    public final double meanAbsoluteRangeErrorMeters;
    public final double meanLeadTimeSeconds;
    public final int warningRecords;
    public final int warningResolved;
    public final int warningHits;
    public final int warningFalseAlarms;
    public final int warningMisses;
    public final double warningHitRate;
    public final double warningFalseAlarmRate;
    public final double warningBrierScore;
    public final double meanWarningLeadTimeSeconds;

    /** Disabled/unavailable summary with zero counts and NaN rates/means. */
    public static VerificationSummary empty() {
        return new VerificationSummary(
            0,
            0,
            0,
            0,
            0,
            0,
            0,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            0,
            0,
            0,
            0,
            0,
            Double.NaN,
            Double.NaN,
            Double.NaN,
            Double.NaN);
    }

    VerificationSummary(int forecastRecords, int forecastResolved, int forecastPending, int forecastHits,
        int forecastFalseAlarms, int forecastMisses, int forecastUnknown, double forecastHitRate,
        double forecastFalseAlarmRate, double forecastMissRate, double forecastBrierScore,
        double meanAbsoluteEtaErrorSeconds, double meanAbsoluteRangeErrorMeters, double meanLeadTimeSeconds,
        int warningRecords, int warningResolved, int warningHits, int warningFalseAlarms, int warningMisses,
        double warningHitRate, double warningFalseAlarmRate, double warningBrierScore,
        double meanWarningLeadTimeSeconds) {
        this.forecastRecords = forecastRecords;
        this.forecastResolved = forecastResolved;
        this.forecastPending = forecastPending;
        this.forecastHits = forecastHits;
        this.forecastFalseAlarms = forecastFalseAlarms;
        this.forecastMisses = forecastMisses;
        this.forecastUnknown = forecastUnknown;
        this.forecastHitRate = forecastHitRate;
        this.forecastFalseAlarmRate = forecastFalseAlarmRate;
        this.forecastMissRate = forecastMissRate;
        this.forecastBrierScore = forecastBrierScore;
        this.meanAbsoluteEtaErrorSeconds = meanAbsoluteEtaErrorSeconds;
        this.meanAbsoluteRangeErrorMeters = meanAbsoluteRangeErrorMeters;
        this.meanLeadTimeSeconds = meanLeadTimeSeconds;
        this.warningRecords = warningRecords;
        this.warningResolved = warningResolved;
        this.warningHits = warningHits;
        this.warningFalseAlarms = warningFalseAlarms;
        this.warningMisses = warningMisses;
        this.warningHitRate = warningHitRate;
        this.warningFalseAlarmRate = warningFalseAlarmRate;
        this.warningBrierScore = warningBrierScore;
        this.meanWarningLeadTimeSeconds = meanWarningLeadTimeSeconds;
    }
}
