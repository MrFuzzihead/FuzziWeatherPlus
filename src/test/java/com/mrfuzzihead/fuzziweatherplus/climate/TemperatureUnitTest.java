package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TemperatureUnitTest {

    @Test
    public void celsiusAndFahrenheitRoundTrip() {
        assertEquals(32.0D, TemperatureUnit.FAHRENHEIT.fromCelsius(0.0D), 1.0E-9D);
        assertEquals(212.0D, TemperatureUnit.FAHRENHEIT.fromCelsius(100.0D), 1.0E-9D);
        assertEquals(0.0D, TemperatureUnit.FAHRENHEIT.toCelsius(32.0D), 1.0E-9D);
        assertEquals(20.0D, TemperatureUnit.FAHRENHEIT.toCelsius(68.0D), 1.0E-9D);
        assertEquals("68.0°F", TemperatureUnit.FAHRENHEIT.format(20.0D));
        assertEquals("20.0°C", TemperatureUnit.CELSIUS.format(20.0D));
    }

    @Test
    public void dewPointUsesMagnusApproximation() {
        double dewPoint = Temperature.dewPointCelsius(20.0D, 0.5D);
        assertTrue(dewPoint > 8.0D && dewPoint < 10.0D);
        assertEquals(20.0D, Temperature.dewPointCelsius(20.0D, 1.0D), 1.0E-9D);
    }

    @Test
    public void pressureFallsWithElevation() {
        double seaLevel = Temperature.pressureHpaAtElevation(0.0D, 1013.25D);
        double high = Temperature.pressureHpaAtElevation(1000.0D, 1013.25D);
        assertEquals(1013.25D, seaLevel, 1.0E-9D);
        assertTrue(high < seaLevel);
        assertTrue(high > 850.0D);
    }
}
