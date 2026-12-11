package com.mrfuzzihead.fuzziweatherplus.climate;

/** Broad air-mass identities. Offsets are DESIGN values for the prototype, not climatological constants. */
public enum AirMassType {

    POLAR_CONTINENTAL(-10.0D, -0.20D, 6.0D),
    POLAR_MARITIME(-5.0D, 0.15D, 2.0D),
    TROPICAL_CONTINENTAL(10.0D, -0.20D, -4.0D),
    TROPICAL_MARITIME(6.0D, 0.20D, -2.0D);

    public final double temperatureOffsetCelsius;
    public final double humidityOffset;
    public final double pressureOffsetHpa;

    AirMassType(double temperatureOffsetCelsius, double humidityOffset, double pressureOffsetHpa) {
        this.temperatureOffsetCelsius = temperatureOffsetCelsius;
        this.humidityOffset = humidityOffset;
        this.pressureOffsetHpa = pressureOffsetHpa;
    }
}
