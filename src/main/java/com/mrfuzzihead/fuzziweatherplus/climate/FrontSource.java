package com.mrfuzzihead.fuzziweatherplus.climate;

/** Optional front/air-mass anomaly source for the climate provider. */
public interface FrontSource {

    FrontSample sample(double x, double z, double timeSeconds);
}
