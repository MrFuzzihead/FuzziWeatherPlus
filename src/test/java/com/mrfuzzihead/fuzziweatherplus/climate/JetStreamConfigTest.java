package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class JetStreamConfigTest {

    @Test
    public void defaultsAreLegacyEquivalentAndBounded() {
        JetStreamConfig config = JetStreamConfig.defaults();
        assertTrue(config.isLegacyEquivalent());
        assertFalse(config.affectsSynopticFields());
        assertEquals(24.0D, config.peakSpeedMps, 0.0D);
        assertEquals(90.0D, config.directionDegrees, 0.0D);
        assertEquals(1800.0D, config.widthMeters, 0.0D);
        assertEquals(0.0D, config.meanderAmplitudeMeters, 0.0D);
        assertEquals(0.0D, config.lowPressureCoupling, 0.0D);
        assertEquals(0.0D, config.seasonalAmplitude, 0.0D);
        assertEquals(1.0D, config.intensityScale, 0.0D);
        assertEquals(0.0D, config.verticalCoupling, 0.0D);
        assertEquals(0.0D, config.frontLiftCoupling, 0.0D);
    }

    @Test
    public void constructorClampsAndNormalizesUnsafeValues() {
        JetStreamConfig config = JetStreamConfig.builder()
            .axisOffsetMeters(99999.0D)
            .directionDegrees(-90.0D)
            .peakSpeedMps(999.0D)
            .widthMeters(-4.0D)
            .wavelengthMeters(Double.NaN)
            .waveAmplitude(4.0D)
            .phaseSpeedMps(-999.0D)
            .meanderAmplitudeMeters(-20.0D)
            .meanderWavelengthMeters(1.0D)
            .phaseOffsetRadians(50.0D)
            .lowPressureCoupling(20.0D)
            .lowPressureScaleHpa(0.0D)
            .seasonalAmplitude(Double.POSITIVE_INFINITY)
            .intensityScale(-1.0D)
            .verticalCoupling(9.0D)
            .coreHeightMeters(100.0D)
            .halfWidthMeters(99999.0D)
            .frontLiftCoupling(-2.0D)
            .maxSpeedMps(500.0D)
            .crossFlowFraction(9.0D)
            .build();

        assertEquals(8192.0D, config.axisOffsetMeters, 0.0D);
        assertEquals(270.0D, config.directionDegrees, 0.0D);
        assertEquals(120.0D, config.peakSpeedMps, 0.0D);
        assertEquals(100.0D, config.widthMeters, 0.0D);
        assertEquals(JetStreamConfig.DEFAULT_WAVELENGTH_METERS, config.wavelengthMeters, 0.0D);
        assertEquals(0.8D, config.waveAmplitude, 0.0D);
        assertEquals(-100.0D, config.phaseSpeedMps, 0.0D);
        assertEquals(0.0D, config.meanderAmplitudeMeters, 0.0D);
        assertEquals(500.0D, config.meanderWavelengthMeters, 0.0D);
        assertEquals(Math.PI * 2.0D, config.phaseOffsetRadians, 1.0E-12D);
        assertEquals(2.0D, config.lowPressureCoupling, 0.0D);
        assertEquals(1.0D, config.lowPressureScaleHpa, 0.0D);
        assertEquals(0.0D, config.seasonalAmplitude, 0.0D);
        assertEquals(0.0D, config.intensityScale, 0.0D);
        assertEquals(1.0D, config.verticalCoupling, 0.0D);
        assertEquals(3000.0D, config.coreHeightMeters, 0.0D);
        assertEquals(6000.0D, config.halfWidthMeters, 0.0D);
        assertEquals(0.0D, config.frontLiftCoupling, 0.0D);
        assertEquals(200.0D, config.maxSpeedMps, 0.0D);
        assertEquals(0.25D, config.crossFlowFraction, 0.0D);
        assertFalse(config.isLegacyEquivalent());
        assertTrue(config.affectsSynopticFields());
    }

    @Test
    public void directionNormalizesIntoCompassRange() {
        assertEquals(
            90.0D,
            JetStreamConfig.builder()
                .directionDegrees(450.0D)
                .build().directionDegrees,
            1.0E-9D);
        assertEquals(
            270.0D,
            JetStreamConfig.builder()
                .directionDegrees(-90.0D)
                .build().directionDegrees,
            1.0E-9D);
        assertEquals(
            0.0D,
            JetStreamConfig.builder()
                .directionDegrees(360.0D)
                .build().directionDegrees,
            1.0E-9D);
    }
}
