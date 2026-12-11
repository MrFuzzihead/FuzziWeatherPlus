package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

public class ConvectiveDiagnosticsTest {

    @Test
    public void warmMoistSurfaceWithColderAirAloftProducesCape() {
        AtmosphericProfile profile = profile(
            new AtmosphericLevel(0.0D, 25.0D, 20.0D, 1000.0D, 0.0D, 0.0D),
            new AtmosphericLevel(1000.0D, 15.0D, 10.0D, 900.0D, 10.0D, 0.0D),
            new AtmosphericLevel(3000.0D, 5.0D, 0.0D, 700.0D, 20.0D, 0.0D),
            new AtmosphericLevel(6000.0D, -20.0D, -30.0D, 500.0D, 30.0D, 0.0D));

        ConvectiveDiagnostics diagnostics = ConvectiveDiagnostics.analyze(profile);

        assertEquals(625.0D, diagnostics.lclHeightMeters, 1.0E-9D);
        assertTrue(diagnostics.capeJPerKg > 0.0D);
        assertTrue(diagnostics.bulkShearMps > 0.0D);
        assertTrue(diagnostics.bulkRichardsonNumber >= 0.0D);
    }

    @Test
    public void stableProfileHasNoPositiveCape() {
        AtmosphericProfile profile = profile(
            new AtmosphericLevel(0.0D, 10.0D, 5.0D, 1000.0D, 2.0D, 0.0D),
            new AtmosphericLevel(1000.0D, 20.0D, 10.0D, 900.0D, 2.0D, 0.0D),
            new AtmosphericLevel(3000.0D, 25.0D, 15.0D, 700.0D, 2.0D, 0.0D),
            new AtmosphericLevel(6000.0D, 10.0D, 0.0D, 500.0D, 2.0D, 0.0D));

        ConvectiveDiagnostics diagnostics = ConvectiveDiagnostics.analyze(profile);

        assertEquals(0.0D, diagnostics.capeJPerKg, 1.0E-9D);
    }

    @Test
    public void profileInterpolatesWindAndTemperature() {
        AtmosphericProfile profile = profile(
            new AtmosphericLevel(0.0D, 10.0D, 5.0D, 1000.0D, 0.0D, 0.0D),
            new AtmosphericLevel(1000.0D, 5.0D, 0.0D, 900.0D, 10.0D, 5.0D));

        assertEquals(7.5D, profile.atHeight(500.0D).temperatureCelsius, 1.0E-9D);
        assertEquals(5.0D, profile.atHeight(500.0D).windXMps, 1.0E-9D);
    }

    private static AtmosphericProfile profile(AtmosphericLevel... levels) {
        return new AtmosphericProfile(Arrays.asList(levels));
    }
}
