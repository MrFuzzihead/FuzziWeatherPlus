package com.mrfuzzihead.fuzziweatherplus.climate;

/** Optional pressure anomaly source for the climate provider. */
public interface PressureSource {

    double pressureOffsetHpa(double x, double z, double timeSeconds);
}
