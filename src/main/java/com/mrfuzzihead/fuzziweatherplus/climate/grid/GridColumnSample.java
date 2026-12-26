package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/** Immutable surface, terrain and column diagnostic sampled from the multi-level atmosphere grid. */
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
    public final SurfaceType surfaceType;
    public final double slope01;
    public final double vegetation01;
    public final double surfaceMoisture01;
    public final double rootZoneMoisture01;
    public final double snowDepthMeters;
    public final double snowAlbedo01;
    public final double surfaceAlbedo01;
    public final double absorbedSolarWm2;
    public final double longwaveLossWm2;
    public final double netRadiationWm2;
    public final double sensibleHeatFluxWm2;
    public final double latentHeatFluxWm2;
    public final double orographicLift01;
    public final double rainShadow01;
    public final double terrainBlocking01;
    public final double precipitationProxy01;
    public final boolean surfaceEnabled;
    public final boolean terrainEnabled;
    public final boolean microphysicsEnabled;
    public final double cloudLiquid01;
    public final double cloudIce01;
    public final double rain01;
    public final double snow01;
    public final double graupel01;
    public final double precipitationFlux01;
    public final double surfaceRainRate01;
    public final double surfaceSnowRate01;
    public final double reflectivityDbz;
    public final double freezingLevelMeters;
    public final double snowLevelMeters;
    public final double subCloudEvaporation01;
    public final double precipitationEfficiency01;

    GridColumnSample(double temperatureCelsius, double normalizedTemperature, double relativeHumidity,
        double dewPointCelsius, double pressureHpa, double pressurePerturbHpa, double elevationMeters, double windXMps,
        double windZMps, double cloud01, double coldPoolDepthMeters, double coldPoolStrength01, double pblDepthMeters,
        double cap01, double cinJPerKg, double capeJPerKg, double bulkShearMps, double frontogenesis01,
        double jetLift01, double frontLift01, double initiationFactor01, SurfaceType surfaceType, double slope01,
        double vegetation01, double surfaceMoisture01, double rootZoneMoisture01, double snowDepthMeters,
        double snowAlbedo01, double surfaceAlbedo01, double absorbedSolarWm2, double longwaveLossWm2,
        double netRadiationWm2, double sensibleHeatFluxWm2, double latentHeatFluxWm2, double orographicLift01,
        double rainShadow01, double terrainBlocking01, double precipitationProxy01, boolean surfaceEnabled,
        boolean terrainEnabled, boolean microphysicsEnabled, double cloudLiquid01, double cloudIce01, double rain01,
        double snow01, double graupel01, double precipitationFlux01, double surfaceRainRate01, double surfaceSnowRate01,
        double reflectivityDbz, double freezingLevelMeters, double snowLevelMeters, double subCloudEvaporation01,
        double precipitationEfficiency01) {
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
        this.surfaceType = surfaceType == null ? SurfaceType.LAND : surfaceType;
        this.slope01 = slope01;
        this.vegetation01 = vegetation01;
        this.surfaceMoisture01 = surfaceMoisture01;
        this.rootZoneMoisture01 = rootZoneMoisture01;
        this.snowDepthMeters = snowDepthMeters;
        this.snowAlbedo01 = snowAlbedo01;
        this.surfaceAlbedo01 = surfaceAlbedo01;
        this.absorbedSolarWm2 = absorbedSolarWm2;
        this.longwaveLossWm2 = longwaveLossWm2;
        this.netRadiationWm2 = netRadiationWm2;
        this.sensibleHeatFluxWm2 = sensibleHeatFluxWm2;
        this.latentHeatFluxWm2 = latentHeatFluxWm2;
        this.orographicLift01 = orographicLift01;
        this.rainShadow01 = rainShadow01;
        this.terrainBlocking01 = terrainBlocking01;
        this.precipitationProxy01 = precipitationProxy01;
        this.surfaceEnabled = surfaceEnabled;
        this.terrainEnabled = terrainEnabled;
        this.microphysicsEnabled = microphysicsEnabled;
        this.cloudLiquid01 = cloudLiquid01;
        this.cloudIce01 = cloudIce01;
        this.rain01 = rain01;
        this.snow01 = snow01;
        this.graupel01 = graupel01;
        this.precipitationFlux01 = precipitationFlux01;
        this.surfaceRainRate01 = surfaceRainRate01;
        this.surfaceSnowRate01 = surfaceSnowRate01;
        this.reflectivityDbz = reflectivityDbz;
        this.freezingLevelMeters = freezingLevelMeters;
        this.snowLevelMeters = snowLevelMeters;
        this.subCloudEvaporation01 = subCloudEvaporation01;
        this.precipitationEfficiency01 = precipitationEfficiency01;
    }
}
