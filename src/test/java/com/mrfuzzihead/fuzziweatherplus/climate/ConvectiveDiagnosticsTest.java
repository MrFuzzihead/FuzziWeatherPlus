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
    public void moistureIncreasesCapeThroughVirtualTemperature() {
        AtmosphericProfile dry = profile(
            new AtmosphericLevel(0.0D, 25.0D, 5.0D, 1000.0D, 0.0D, 0.0D),
            new AtmosphericLevel(1000.0D, 15.0D, 0.0D, 900.0D, 10.0D, 0.0D),
            new AtmosphericLevel(3000.0D, 5.0D, -10.0D, 700.0D, 20.0D, 0.0D),
            new AtmosphericLevel(6000.0D, -20.0D, -35.0D, 500.0D, 30.0D, 0.0D));
        AtmosphericProfile moist = profile(
            new AtmosphericLevel(0.0D, 25.0D, 20.0D, 1000.0D, 0.0D, 0.0D),
            new AtmosphericLevel(1000.0D, 15.0D, 10.0D, 900.0D, 10.0D, 0.0D),
            new AtmosphericLevel(3000.0D, 5.0D, 0.0D, 700.0D, 20.0D, 0.0D),
            new AtmosphericLevel(6000.0D, -20.0D, -30.0D, 500.0D, 30.0D, 0.0D));

        assertTrue(ConvectiveDiagnostics.analyze(moist).capeJPerKg > ConvectiveDiagnostics.analyze(dry).capeJPerKg);
    }

    @Test
    public void stableMarginalAndUnstableProfilesHaveOrderedCape() {
        AtmosphericProfile stable = profile(
            new AtmosphericLevel(0.0D, 10.0D, 5.0D, 1000.0D, 2.0D, 0.0D),
            new AtmosphericLevel(1000.0D, 20.0D, 10.0D, 900.0D, 2.0D, 0.0D),
            new AtmosphericLevel(3000.0D, 25.0D, 15.0D, 700.0D, 2.0D, 0.0D),
            new AtmosphericLevel(6000.0D, 10.0D, 0.0D, 500.0D, 2.0D, 0.0D));
        AtmosphericProfile marginal = profile(
            new AtmosphericLevel(0.0D, 22.0D, 17.0D, 1000.0D, 2.0D, 0.0D),
            new AtmosphericLevel(1000.0D, 16.0D, 11.0D, 900.0D, 8.0D, 0.0D),
            new AtmosphericLevel(3000.0D, 8.0D, 2.0D, 700.0D, 16.0D, 0.0D),
            new AtmosphericLevel(6000.0D, -12.0D, -25.0D, 500.0D, 24.0D, 0.0D));
        AtmosphericProfile unstable = profile(
            new AtmosphericLevel(0.0D, 25.0D, 20.0D, 1000.0D, 0.0D, 0.0D),
            new AtmosphericLevel(1000.0D, 15.0D, 10.0D, 900.0D, 10.0D, 0.0D),
            new AtmosphericLevel(3000.0D, 5.0D, 0.0D, 700.0D, 20.0D, 0.0D),
            new AtmosphericLevel(6000.0D, -20.0D, -30.0D, 500.0D, 30.0D, 0.0D));

        double stableCape = ConvectiveDiagnostics.analyze(stable).capeJPerKg;
        double marginalCape = ConvectiveDiagnostics.analyze(marginal).capeJPerKg;
        double unstableCape = ConvectiveDiagnostics.analyze(unstable).capeJPerKg;

        assertTrue(stableCape <= marginalCape);
        assertTrue(marginalCape <= unstableCape);
        assertTrue(unstableCape > 0.0D);
    }

    @Test
    public void entrainmentReducesCape() {
        AtmosphericProfile profile = profile(
            new AtmosphericLevel(0.0D, 28.0D, 23.0D, 1000.0D, 0.0D, 0.0D),
            new AtmosphericLevel(1000.0D, 17.0D, 12.0D, 900.0D, 10.0D, 0.0D),
            new AtmosphericLevel(3000.0D, 3.0D, -2.0D, 700.0D, 20.0D, 0.0D),
            new AtmosphericLevel(6000.0D, -25.0D, -35.0D, 500.0D, 30.0D, 0.0D));

        double noEntrainment = ConvectiveDiagnostics.analyze(profile, 0.0D).capeJPerKg;
        double strongEntrainment = ConvectiveDiagnostics.analyze(profile, 0.5D).capeJPerKg;

        assertTrue(noEntrainment > 0.0D);
        assertTrue(strongEntrainment < noEntrainment);
        assertEquals(0.5D, ConvectiveDiagnostics.analyze(profile, 0.5D).entrainmentFractionPerKm, 0.0D);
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

    @Test(expected = IllegalArgumentException.class)
    public void negativeEntrainmentIsRejected() {
        AtmosphericProfile profile = profile(
            new AtmosphericLevel(0.0D, 10.0D, 5.0D, 1000.0D, 0.0D, 0.0D),
            new AtmosphericLevel(1000.0D, 5.0D, 0.0D, 900.0D, 0.0D, 0.0D));
        ConvectiveDiagnostics.analyze(profile, -0.1D);
    }

    private static AtmosphericProfile profile(AtmosphericLevel... levels) {
        return new AtmosphericProfile(Arrays.asList(levels));
    }
}
