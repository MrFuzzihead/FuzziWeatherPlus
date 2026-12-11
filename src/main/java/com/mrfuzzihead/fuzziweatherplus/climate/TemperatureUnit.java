package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.Locale;

/** Display/query unit. The simulation core always stores Celsius; this is a presentation/input conversion. */
public enum TemperatureUnit {

    CELSIUS("C"),
    FAHRENHEIT("F");

    private final String symbol;

    TemperatureUnit(String symbol) {
        this.symbol = symbol;
    }

    public double fromCelsius(double celsius) {
        return this == CELSIUS ? celsius : celsius * 9.0D / 5.0D + 32.0D;
    }

    public double toCelsius(double value) {
        return this == CELSIUS ? value : (value - 32.0D) * 5.0D / 9.0D;
    }

    public String format(double celsius) {
        return String.format(Locale.ROOT, "%.1f°%s", fromCelsius(celsius), symbol);
    }

    public String symbol() {
        return symbol;
    }
}
