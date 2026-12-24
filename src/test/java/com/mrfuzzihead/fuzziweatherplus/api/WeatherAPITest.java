package com.mrfuzzihead.fuzziweatherplus.api;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;

public class WeatherAPITest {

    @Test
    public void nullWorldForecastIsHonestlyUnknown() {
        WeatherForecast forecast = WeatherAPI.forecastAt(null, 0.0D, 0.0D);
        assertEquals(ForecastBasis.UNKNOWN, forecast.basis);
    }

    @Test
    public void nullWorldAnswersDryAndUnlocalized() {
        WeatherSample sample = WeatherAPI.sample(null, 0.0D, 64.0D, 0.0D);

        assertNotNull(sample);
        assertFalse(sample.raining);
        assertFalse(sample.thundering);
        assertFalse(sample.localized);
    }
}
