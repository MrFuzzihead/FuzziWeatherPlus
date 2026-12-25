package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TornadoIntensityTest {

    @Test
    public void labelsAndThresholdsMatchEfScale() {
        assertEquals("EFU", TornadoIntensity.EFU.label());
        assertEquals("EF0", TornadoIntensity.EF0.label());
        assertEquals("EF1", TornadoIntensity.EF1.label());
        assertEquals("EF2", TornadoIntensity.EF2.label());
        assertEquals("EF3", TornadoIntensity.EF3.label());
        assertEquals("EF4", TornadoIntensity.EF4.label());
        assertEquals("EF5", TornadoIntensity.EF5.label());

        assertEquals(0.0D, TornadoIntensity.EFU.minWindMps(), 0.0D);
        assertEquals(29.0D, TornadoIntensity.EF0.minWindMps(), 0.0D);
        assertEquals(38.0D, TornadoIntensity.EF1.minWindMps(), 0.0D);
        assertEquals(49.0D, TornadoIntensity.EF2.minWindMps(), 0.0D);
        assertEquals(60.0D, TornadoIntensity.EF3.minWindMps(), 0.0D);
        assertEquals(74.0D, TornadoIntensity.EF4.minWindMps(), 0.0D);
        assertEquals(89.0D, TornadoIntensity.EF5.minWindMps(), 0.0D);
    }

    @Test
    public void fromPeakWindMpsReturnsHighestClassAtOrBelowPeak() {
        assertEquals(TornadoIntensity.EFU, TornadoIntensity.fromPeakWindMps(0.0D));
        assertEquals(TornadoIntensity.EFU, TornadoIntensity.fromPeakWindMps(28.999D));
        assertEquals(TornadoIntensity.EF0, TornadoIntensity.fromPeakWindMps(29.0D));
        assertEquals(TornadoIntensity.EF0, TornadoIntensity.fromPeakWindMps(37.999D));
        assertEquals(TornadoIntensity.EF1, TornadoIntensity.fromPeakWindMps(38.0D));
        assertEquals(TornadoIntensity.EF1, TornadoIntensity.fromPeakWindMps(48.999D));
        assertEquals(TornadoIntensity.EF2, TornadoIntensity.fromPeakWindMps(49.0D));
        assertEquals(TornadoIntensity.EF2, TornadoIntensity.fromPeakWindMps(59.999D));
        assertEquals(TornadoIntensity.EF3, TornadoIntensity.fromPeakWindMps(60.0D));
        assertEquals(TornadoIntensity.EF3, TornadoIntensity.fromPeakWindMps(73.999D));
        assertEquals(TornadoIntensity.EF4, TornadoIntensity.fromPeakWindMps(74.0D));
        assertEquals(TornadoIntensity.EF4, TornadoIntensity.fromPeakWindMps(88.999D));
        assertEquals(TornadoIntensity.EF5, TornadoIntensity.fromPeakWindMps(89.0D));
        assertEquals(TornadoIntensity.EF5, TornadoIntensity.fromPeakWindMps(250.0D));
    }

    @Test
    public void fromPeakWindMpsSanitizesNegativeAndNonFinite() {
        assertEquals(TornadoIntensity.EFU, TornadoIntensity.fromPeakWindMps(-0.001D));
        assertEquals(TornadoIntensity.EFU, TornadoIntensity.fromPeakWindMps(-100.0D));
        assertEquals(TornadoIntensity.EFU, TornadoIntensity.fromPeakWindMps(Double.NaN));
        assertEquals(TornadoIntensity.EFU, TornadoIntensity.fromPeakWindMps(Double.POSITIVE_INFINITY));
        assertEquals(TornadoIntensity.EFU, TornadoIntensity.fromPeakWindMps(Double.NEGATIVE_INFINITY));
    }

    @Test
    public void toStringMatchesLabel() {
        assertEquals("EF3", TornadoIntensity.EF3.toString());
        assertEquals("EFU", TornadoIntensity.EFU.toString());
    }
}
