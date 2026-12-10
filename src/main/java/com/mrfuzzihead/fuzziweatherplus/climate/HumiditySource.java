package com.mrfuzzihead.fuzziweatherplus.climate;

/** Optional moving/evolving humidity field consulted by the climate provider. */
public interface HumiditySource {

    double humidityAt(double x, double z, double timeSeconds);
}
