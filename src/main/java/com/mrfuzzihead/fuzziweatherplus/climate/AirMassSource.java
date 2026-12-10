package com.mrfuzzihead.fuzziweatherplus.climate;

/** Optional air-mass anomaly source for the climate provider. */
public interface AirMassSource {

    AirMassSample sample(double x, double z, double timeSeconds);
}
