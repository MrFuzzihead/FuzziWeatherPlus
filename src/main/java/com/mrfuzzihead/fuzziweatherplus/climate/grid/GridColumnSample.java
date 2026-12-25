package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/** Immutable surface and column diagnostic sampled from the multi-level atmosphere grid. */
public final class GridColumnSample {

    public final double temperatureCelsius;
    public final double normalizedTemperature;
    public final double relativeHumidity;
    public final double dewPointCelsius;
    public final double pressureHpa;
    public final double pressurePerturbHpa;
    public final double elevationMeters;
    public final double windXMps;
    public final double windZMps;
    public final double cloud01;
    public final double coldPoolDepthMeters;
    public final double coldPoolStrength01;
    public final double pblDepthMeters;
    public final double cap01;
    public final double cinJPerKg;
    public final double capeJPerKg;
    public final double bulkShearMps;
    public final double frontogenesis01;
    public final double jetLift01;
    public final double frontLift01;
    public final double initiationFactor01;

    GridColumnSample(double temperatureCelsius, double normalizedTemperature, double relativeHumidity,
        double dewPointCelsius, double pressureHpa, double pressurePerturbHpa, double elevationMeters, double windXMps,
        double windZMps, double cloud01, double coldPoolDepthMeters, double coldPoolStrength01, double pblDepthMeters,
        double cap01, double cinJPerKg, double capeJPerKg, double bulkShearMps, double frontogenesis01,
        double jetLift01, double frontLift01, double initiationFactor01) {
        this.temperatureCelsius = temperatureCelsius;
        this.normalizedTemperature = normalizedTemperature;
        this.relativeHumidity = relativeHumidity;
        this.dewPointCelsius = dewPointCelsius;
        this.pressureHpa = pressureHpa;
        this.pressurePerturbHpa = pressurePerturbHpa;
        this.elevationMeters = elevationMeters;
        this.windXMps = windXMps;
        this.windZMps = windZMps;
        this.cloud01 = cloud01;
        this.coldPoolDepthMeters = coldPoolDepthMeters;
        this.coldPoolStrength01 = coldPoolStrength01;
        this.pblDepthMeters = pblDepthMeters;
        this.cap01 = cap01;
        this.cinJPerKg = cinJPerKg;
        this.capeJPerKg = capeJPerKg;
        this.bulkShearMps = bulkShearMps;
        this.frontogenesis01 = frontogenesis01;
        this.jetLift01 = jetLift01;
        this.frontLift01 = frontLift01;
        this.initiationFactor01 = initiationFactor01;
    }
}
