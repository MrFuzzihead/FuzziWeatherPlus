package com.mrfuzzihead.fuzziweatherplus.climate;

/** Output of a surface/boundary-layer adjustment. */
public final class BoundaryLayerSample {

    public final double temperatureCelsius;
    public final double relativeHumidity;
    public final double windXMps;
    public final double windZMps;

    public BoundaryLayerSample(double temperatureCelsius, double relativeHumidity, double windXMps, double windZMps) {
        this.temperatureCelsius = temperatureCelsius;
        this.relativeHumidity = relativeHumidity;
        this.windXMps = windXMps;
        this.windZMps = windZMps;
    }
}
