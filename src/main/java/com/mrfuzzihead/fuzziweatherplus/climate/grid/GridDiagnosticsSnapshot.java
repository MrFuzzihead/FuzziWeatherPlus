package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/** Package-private mutable scan result used to build immutable {@link GridDiagnostics}. */
final class GridDiagnosticsSnapshot {

    double meanTemperatureC;
    double minTemperatureC;
    double maxTemperatureC;
    double meanHumidity;
    double minHumidity;
    double maxHumidity;
    double meanPressurePerturbHpa;
    double maxWindMps;
    double meanCloud01;
    double maxCloud01;
    double meanColdPoolDepthMeters;
    double maxColdPoolDepthMeters;
    double meanPblDepthMeters;
    double minPblDepthMeters;
    double maxPblDepthMeters;
    double meanCinJPerKg;
    double maxCinJPerKg;
    double minInitiationFactor01;
    double meanInitiationFactor01;
    double maxFrontogenesis01;
    double maxJetLift01;
    double maxVerticalMps;
    int suppressedCellCount;
    int landCellCount;
    int waterCellCount;
    int iceCellCount;
    int vegetationCellCount;
    double meanSlope01;
    double maxSlope01;
    double meanSurfaceMoisture01;
    double meanRootZoneMoisture01;
    double meanSnowDepthMeters;
    double maxSnowDepthMeters;
    double meanSnowAlbedo01;
    double meanSurfaceAlbedo01;
    double meanAbsorbedSolarWm2;
    double meanLongwaveLossWm2;
    double minNetRadiationWm2;
    double meanNetRadiationWm2;
    double maxNetRadiationWm2;
    double meanSensibleHeatFluxWm2;
    double meanLatentHeatFluxWm2;
    double maxOrographicLift01;
    double maxRainShadow01;
    double maxTerrainBlocking01;
    double maxPrecipitationProxy01;
}
