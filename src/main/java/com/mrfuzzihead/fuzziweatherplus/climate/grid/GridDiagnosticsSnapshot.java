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
}
