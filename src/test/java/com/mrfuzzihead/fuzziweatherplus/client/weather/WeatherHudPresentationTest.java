package com.mrfuzzihead.fuzziweatherplus.client.weather;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardSeverity;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardType;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningState;

/** Deterministic presentation-string golden tests for the HUD; pixel rendering remains out of scope. */
public class WeatherHudPresentationTest {

    private static WarningAlert warning(String summary) {
        return new WarningAlert(
            7L,
            HazardType.TORNADO,
            HazardSeverity.SEVERE,
            WarningState.ISSUED,
            0.82D,
            10.0D,
            20.0D,
            200.0D,
            null,
            null,
            1.0D,
            1.0D,
            100.0D,
            true,
            9L,
            7L,
            -1L,
            0,
            summary);
    }

    @Test
    public void warningLineFormatsConciseTypeSeverityStateConfidenceAndCountdown() {
        assertEquals(
            "TORNADO SEVERE ISSUED 82% 60s",
            WeatherHudRenderer.warningLine(warning("  Observed tornado warning.  "), 40.0D));
        assertEquals("TORNADO SEVERE ISSUED 82% 0s", WeatherHudRenderer.warningLine(warning(null), 140.0D));
        assertEquals("TORNADO SEVERE ISSUED 82% 0s", WeatherHudRenderer.warningLine(warning("   "), 140.0D));
        assertEquals(
            "LIGHTNING RISK SEVERE UPDATED 95% 172s",
            WeatherHudRenderer.warningLine(
                new WarningAlert(
                    9L,
                    HazardType.LIGHTNING_RISK,
                    HazardSeverity.SEVERE,
                    WarningState.UPDATED,
                    0.95D,
                    10.0D,
                    20.0D,
                    200.0D,
                    null,
                    null,
                    1.0D,
                    2.0D,
                    200.0D,
                    true,
                    9L,
                    7L,
                    -1L,
                    2,
                    "Observed lightning_risk hazard severe; confidence 0.95; hazard id 2."),
                28.0D));
        assertEquals("DOWNBURST", WeatherHudRenderer.typeLabel(HazardType.DOWNBURST_WIND));
        assertEquals("FLASH FLOOD", WeatherHudRenderer.typeLabel(HazardType.HEAVY_RAIN_FLASH_FLOOD));
        assertEquals("HAIL", WeatherHudRenderer.typeLabel(HazardType.HAIL));
        assertEquals("WEATHER", WeatherHudRenderer.typeLabel(null));
        assertEquals(423, WeatherHudRenderer.warningTextWidth(854));
        assertEquals(46, WeatherHudRenderer.warningTextWidth(100));
        assertEquals(1, WeatherHudRenderer.warningTextWidth(4));
    }

    @Test
    public void severityColorsCardinalAndRangeBandsAreDeterministicGoldenValues() {
        assertEquals(0xFF55FF, WeatherHudRenderer.severityColor(HazardSeverity.EXTREME));
        assertEquals(0xFF5555, WeatherHudRenderer.severityColor(HazardSeverity.SEVERE));
        assertEquals(0xFFAA00, WeatherHudRenderer.severityColor(HazardSeverity.MODERATE));
        assertEquals(0xFFFF55, WeatherHudRenderer.severityColor(HazardSeverity.MINOR));
        assertEquals(0xCCCCCC, WeatherHudRenderer.severityColor(HazardSeverity.NONE));
        assertEquals(0xCCCCCC, WeatherHudRenderer.severityColor(null));

        String[] expected = { "N", "NE", "E", "SE", "S", "SW", "W", "NW" };
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], WeatherHudRenderer.cardinal(i * 45.0D));
        }
        assertEquals("N", WeatherHudRenderer.cardinal(360.0D));
        assertEquals("N", WeatherHudRenderer.cardinal(-1.0D));

        assertEquals("<300m", WeatherHudRenderer.rangeBand(0.0D));
        assertEquals("<300m", WeatherHudRenderer.rangeBand(299.9D));
        assertEquals("~300.0m", WeatherHudRenderer.rangeBand(300.0D));
        assertEquals("~1000.0m", WeatherHudRenderer.rangeBand(999.0D));
        assertEquals("~1.0km", WeatherHudRenderer.rangeBand(1000.0D));
        assertEquals("~1.3km", WeatherHudRenderer.rangeBand(1250.0D));
    }
}
