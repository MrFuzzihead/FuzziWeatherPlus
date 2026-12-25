package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Immutable diagnostic sample of the upper-level jet at one position and time.
 *
 * <p>
 * All values are finite and bounded. Wind components are the unblended jet vector in m/s; the layered surface wind
 * still blends this jet with pressure-driven surface wind. Distances are in blocks/meters, angles in degrees or
 * radians as named, and modulation factors are normalized multipliers.
 * </p>
 */
public final class JetStreamSample {

    public final double x;
    public final double z;
    public final double timeSeconds;
    public final double flowDirectionDegrees;
    public final double horizontalCoordinateMeters;
    public final double crossStreamCoordinateMeters;
    public final double axisCrossStreamMeters;
    public final double meanderOffsetMeters;
    public final double crossStreamOffsetMeters;
    public final double envelope01;
    public final double wavePhaseRadians;
    public final double waveValue;
    public final double waveFactor01;
    public final double lowPressureFactor01;
    public final double seasonalFactor;
    public final double intensityScale;
    public final double effectivePeakSpeedMps;
    public final double windXMps;
    public final double windZMps;
    public final double windSpeedMps;
    public final double streak01;

    JetStreamSample(double x, double z, double timeSeconds, double flowDirectionDegrees,
        double horizontalCoordinateMeters, double crossStreamCoordinateMeters, double axisCrossStreamMeters,
        double meanderOffsetMeters, double crossStreamOffsetMeters, double envelope01, double wavePhaseRadians,
        double waveValue, double waveFactor01, double lowPressureFactor01, double seasonalFactor, double intensityScale,
        double effectivePeakSpeedMps, double windXMps, double windZMps, double windSpeedMps, double streak01) {
        this.x = x;
        this.z = z;
        this.timeSeconds = timeSeconds;
        this.flowDirectionDegrees = flowDirectionDegrees;
        this.horizontalCoordinateMeters = horizontalCoordinateMeters;
        this.crossStreamCoordinateMeters = crossStreamCoordinateMeters;
        this.axisCrossStreamMeters = axisCrossStreamMeters;
        this.meanderOffsetMeters = meanderOffsetMeters;
        this.crossStreamOffsetMeters = crossStreamOffsetMeters;
        this.envelope01 = envelope01;
        this.wavePhaseRadians = wavePhaseRadians;
        this.waveValue = waveValue;
        this.waveFactor01 = waveFactor01;
        this.lowPressureFactor01 = lowPressureFactor01;
        this.seasonalFactor = seasonalFactor;
        this.intensityScale = intensityScale;
        this.effectivePeakSpeedMps = effectivePeakSpeedMps;
        this.windXMps = windXMps;
        this.windZMps = windZMps;
        this.windSpeedMps = windSpeedMps;
        this.streak01 = streak01;
    }
}
