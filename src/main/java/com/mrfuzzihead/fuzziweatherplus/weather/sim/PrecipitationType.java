package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Surface precipitation type. The prototype selects this at storm spawn; it does not yet change aloft. */
public enum PrecipitationType {

    RAIN,
    SNOW;

    /** Biome temperature is normalised 0..1 in 1.7.10; cold biomes use snow. */
    public static PrecipitationType fromTemperature(double temperature) {
        return temperature <= 0.25D ? SNOW : RAIN;
    }
}
