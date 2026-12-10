package com.mrfuzzihead.fuzziweatherplus.climate;

/** Wind input seam; a future jet-stream/climate model can replace the simple implementation. */
public interface WindSource {

    double windXMps(double x, double z, double timeSeconds);

    double windZMps(double x, double z, double timeSeconds);
}
