package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Builds a sounding from one composed surface climate sample. The factory keeps the profile tied to the same
 * environment sample that supplies temperature, moisture, pressure, wind and frontal lift to the storm model.
 */
public interface AtmosphericProfileFactory {

    AtmosphericProfile profileAt(ClimateSample surface, double x, double z, double timeSeconds);
}
