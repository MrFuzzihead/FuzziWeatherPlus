package com.mrfuzzihead.fuzziweatherplus.climate;

/** Target moisture/source field for a moisture grid. */
public interface MoistureSource {

    double moistureTargetAt(double x, double z, double timeSeconds);
}
