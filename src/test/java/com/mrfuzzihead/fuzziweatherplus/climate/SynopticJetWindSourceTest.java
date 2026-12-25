package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SynopticJetWindSourceTest {

    private static final double EPS = 1.0E-9D;

    @Test
    public void defaultConfigMatchesLegacyJetBand() {
        JetStreamConfig config = JetStreamConfig.defaults();
        SynopticJetWindSource synoptic = new SynopticJetWindSource(config, null, null);
        JetStreamWindSource legacy = new JetStreamWindSource(0.0D, 0.0D, 24.0D, 0.0D, 1800.0D, 8000.0D, 12.0D);
        double[] xs = { -9000.0D, -1000.0D, 0.0D, 1234.5D, 9000.0D };
        double[] zs = { -4000.0D, -500.0D, 0.0D, 700.0D, 4000.0D };
        double[] times = { 0.0D, 37.0D, 600.0D };
        for (double x : xs) {
            for (double z : zs) {
                for (double t : times) {
                    assertEquals(legacy.windXMps(x, z, t), synoptic.windXMps(x, z, t), 1.0E-9D);
                    assertEquals(legacy.windZMps(x, z, t), synoptic.windZMps(x, z, t), 1.0E-9D);
                }
            }
        }
    }

    @Test
    public void directionAxisAndGaussianEnvelopeAreBounded() {
        JetStreamConfig north = JetStreamConfig.builder()
            .directionDegrees(0.0D)
            .axisOffsetMeters(500.0D)
            .peakSpeedMps(30.0D)
            .widthMeters(1000.0D)
            .waveAmplitude(0.0D)
            .crossFlowFraction(0.0D)
            .build();
        SynopticJetWindSource source = new SynopticJetWindSource(north, null, null);

        JetStreamSample core = source.sample(500.0D, 0.0D, 0.0D);
        JetStreamSample oneWidth = source.sample(1500.0D, 0.0D, 0.0D);
        JetStreamSample twoWidths = source.sample(2500.0D, 0.0D, 0.0D);
        JetStreamSample far = source.sample(-5000.0D, 0.0D, 0.0D);

        assertEquals(500.0D, core.axisCrossStreamMeters, EPS);
        assertEquals(1.0D, core.envelope01, EPS);
        assertEquals(30.0D, core.windZMps, EPS);
        assertEquals(0.0D, core.windXMps, EPS);
        assertEquals(Math.exp(-1.0D), oneWidth.envelope01, 1.0E-6D);
        assertEquals(Math.exp(-4.0D), twoWidths.envelope01, 1.0E-6D);
        assertTrue(far.envelope01 < 0.001D);
        assertTrue(core.windSpeedMps >= oneWidth.windSpeedMps);
        assertTrue(oneWidth.windSpeedMps >= twoWidths.windSpeedMps);
        assertTrue(twoWidths.windSpeedMps >= far.windSpeedMps);

        SynopticJetWindSource east = new SynopticJetWindSource(
            JetStreamConfig.builder()
                .directionDegrees(90.0D)
                .waveAmplitude(0.0D)
                .crossFlowFraction(0.0D)
                .build(),
            null,
            null);
        JetStreamSample eastSample = east.sample(0.0D, 0.0D, 0.0D);
        assertTrue(eastSample.windXMps > 0.0D);
        assertEquals(0.0D, eastSample.windZMps, EPS);

        SynopticJetWindSource south = new SynopticJetWindSource(
            JetStreamConfig.builder()
                .directionDegrees(180.0D)
                .waveAmplitude(0.0D)
                .crossFlowFraction(0.0D)
                .build(),
            null,
            null);
        assertTrue(south.sample(0.0D, 0.0D, 0.0D).windZMps < 0.0D);
    }

    @Test
    public void alongFlowSpeedWaveAdvectsAtPhaseSpeed() {
        JetStreamConfig config = JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(20.0D)
            .wavelengthMeters(4000.0D)
            .waveAmplitude(0.4D)
            .phaseSpeedMps(20.0D)
            .crossFlowFraction(0.0D)
            .build();
        SynopticJetWindSource source = new SynopticJetWindSource(config, null, null);

        JetStreamSample origin = source.sample(0.0D, 0.0D, 0.0D);
        // The phase term is (along + phaseSpeed * time), matching the legacy band: the crest moves upstream.
        JetStreamSample moved = source.sample(-2000.0D, 0.0D, 100.0D);
        JetStreamSample waveOneQuarter = source.sample(1000.0D, 0.0D, 0.0D);
        JetStreamSample waveThreeQuarters = source.sample(3000.0D, 0.0D, 0.0D);

        assertEquals(origin.wavePhaseRadians, moved.wavePhaseRadians, 1.0E-9D);
        assertEquals(origin.windXMps, moved.windXMps, 1.0E-9D);
        assertTrue(waveOneQuarter.waveValue > 0.99D);
        assertTrue(waveThreeQuarters.waveValue < -0.99D);
        assertEquals(20.0D * (0.6D + 0.4D), waveOneQuarter.windSpeedMps, 1.0E-6D);
        assertEquals(20.0D * (0.6D - 0.4D), waveThreeQuarters.windSpeedMps, 1.0E-6D);
        assertEquals(0.2D, waveThreeQuarters.waveFactor01, 1.0E-9D);
    }

    @Test
    public void meanderMovesTheJetAxisAndPhaseSpeedAdvectsIt() {
        JetStreamConfig config = JetStreamConfig.builder()
            .directionDegrees(0.0D)
            .peakSpeedMps(24.0D)
            .widthMeters(500.0D)
            .waveAmplitude(0.0D)
            .meanderAmplitudeMeters(1000.0D)
            .meanderWavelengthMeters(12000.0D)
            .phaseSpeedMps(20.0D)
            .crossFlowFraction(0.0D)
            .build();
        SynopticJetWindSource source = new SynopticJetWindSource(config, null, null);

        JetStreamSample atZero = source.sample(0.0D, 0.0D, 0.0D);
        JetStreamSample atQuarter = source.sample(1000.0D, 3000.0D, 0.0D);
        JetStreamSample atQuarterOldAxis = source.sample(0.0D, 3000.0D, 0.0D);
        JetStreamSample advected = source.sample(1000.0D, 12000.0D, 150.0D);

        assertEquals(0.0D, atZero.meanderOffsetMeters, 1.0E-9D);
        assertEquals(1000.0D, atQuarter.meanderOffsetMeters, 1.0E-9D);
        assertEquals(1000.0D, atQuarter.axisCrossStreamMeters, 1.0E-9D);
        assertEquals(1.0D, atQuarter.envelope01, 1.0E-9D);
        assertEquals(24.0D, atQuarter.windSpeedMps, 1.0E-6D);
        assertTrue(atQuarterOldAxis.envelope01 < 0.02D);
        // 150 s * 20 m/s = 3000 m of phase: the next quarter-wave crest is at z=12,000.
        assertEquals(1000.0D, advected.meanderOffsetMeters, 1.0E-9D);
        assertEquals(1.0D, advected.envelope01, 1.0E-9D);
    }

    @Test
    public void lowPressureSeasonAndIntensityModulatePeakWithinCap() {
        PressureSource low = new PressureSource() {

            @Override
            public double pressureOffsetHpa(double x, double z, double timeSeconds) {
                return -15.0D;
            }
        };
        JetStreamConfig pressureConfig = JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(40.0D)
            .waveAmplitude(0.0D)
            .crossFlowFraction(0.0D)
            .lowPressureCoupling(0.5D)
            .lowPressureScaleHpa(20.0D)
            .intensityScale(0.5D)
            .maxSpeedMps(50.0D)
            .build();
        SynopticJetWindSource pressured = new SynopticJetWindSource(pressureConfig, low, null);
        JetStreamSample sample = pressured.sample(0.0D, 0.0D, 0.0D);
        assertEquals(0.75D, sample.lowPressureFactor01, EPS);
        // 40 * intensity 0.5 * (1 + 0.5 * 0.75) = 27.5
        assertEquals(27.5D, sample.effectivePeakSpeedMps, 1.0E-9D);
        assertEquals(27.5D, sample.windSpeedMps, 1.0E-6D);
        assertTrue(pressured.sample(10000.0D, 10000.0D, 0.0D).envelope01 < sample.envelope01);

        JetStreamConfig cappedConfig = JetStreamConfig.builder()
            .peakSpeedMps(40.0D)
            .waveAmplitude(0.0D)
            .crossFlowFraction(0.0D)
            .lowPressureCoupling(2.0D)
            .maxSpeedMps(50.0D)
            .build();
        JetStreamSample capped = new SynopticJetWindSource(cappedConfig, low, null).sample(0.0D, 0.0D, 0.0D);
        assertEquals(50.0D, capped.effectivePeakSpeedMps, 1.0E-9D);
        assertEquals(50.0D, capped.windSpeedMps, 1.0E-6D);

        // One-second season year: full year is 4 days = 480000 ticks = 24000 s.
        SeasonClock clock = new SeasonClock(1.0D);
        JetStreamConfig seasonal = JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(40.0D)
            .waveAmplitude(0.0D)
            .crossFlowFraction(0.0D)
            .seasonalAmplitude(0.4D)
            .build();
        SynopticJetWindSource seasonalSource = new SynopticJetWindSource(seasonal, null, clock);
        double summerTime = 0.25D * 4.0D * 24000.0D / 20.0D; // 1200 s, northern summer
        double winterTime = 0.75D * 4.0D * 24000.0D / 20.0D; // 3600 s, northern winter
        JetStreamSample summer = seasonalSource.sample(0.0D, 0.0D, summerTime);
        JetStreamSample winter = seasonalSource.sample(0.0D, 0.0D, winterTime);
        assertEquals(0.6D, summer.seasonalFactor, 1.0E-6D);
        assertEquals(1.4D, winter.seasonalFactor, 1.0E-6D);
        assertEquals(24.0D, summer.windSpeedMps, 1.0E-5D);
        assertEquals(56.0D, winter.windSpeedMps, 1.0E-5D);

        JetStreamConfig southern = JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(40.0D)
            .waveAmplitude(0.0D)
            .crossFlowFraction(0.0D)
            .seasonalAmplitude(0.4D)
            .southernHemisphere(true)
            .build();
        SynopticJetWindSource southernSource = new SynopticJetWindSource(southern, null, clock);
        assertEquals(1.4D, southernSource.sample(0.0D, 0.0D, summerTime).seasonalFactor, 1.0E-6D);
        assertEquals(0.6D, southernSource.sample(0.0D, 0.0D, winterTime).seasonalFactor, 1.0E-6D);
    }

    @Test
    public void verticalCouplingShapesWeightAndFiniteExtremesStaySafe() {
        JetStreamConfig config = JetStreamConfig.builder()
            .verticalCoupling(1.0D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(3000.0D)
            .build();
        SynopticJetWindSource source = new SynopticJetWindSource(config, null, null);
        assertEquals(0.0D, source.verticalWeight(0.0D), EPS);
        assertEquals(1.0D, source.verticalWeight(6000.0D), EPS);
        assertEquals(Math.exp(-1.0D), source.verticalWeight(9000.0D), 1.0E-9D);
        assertEquals(Math.exp(-4.0D), source.verticalWeight(12000.0D), 1.0E-9D);
        assertTrue(source.verticalWeight(12000.0D) < source.verticalWeight(6000.0D));
        assertEquals(0.0D, source.windXMpsAtHeight(0.0D, 0.0D, 0.0D, 0.0D), EPS);
        assertEquals(
            source.sample(0.0D, 0.0D, 0.0D).windXMps,
            source.windXMpsAtHeight(0.0D, 0.0D, 0.0D, 6000.0D),
            1.0E-6D);

        SynopticJetWindSource legacy = new SynopticJetWindSource(JetStreamConfig.defaults(), null, null);
        assertEquals(1000.0D / 6000.0D, legacy.verticalWeight(1000.0D), EPS);
        assertEquals(0.0D, legacy.windXMpsAtHeight(0.0D, 0.0D, 0.0D, 0.0D), EPS);
        assertEquals(
            legacy.sample(0.0D, 0.0D, 0.0D).windXMps,
            legacy.windXMpsAtHeight(0.0D, 0.0D, 0.0D, 6000.0D),
            1.0E-6D);

        JetStreamConfig capped = JetStreamConfig.builder()
            .peakSpeedMps(120.0D)
            .intensityScale(2.0D)
            .lowPressureCoupling(2.0D)
            .maxSpeedMps(80.0D)
            .build();
        SynopticJetWindSource cappedSource = new SynopticJetWindSource(capped, null, null);
        JetStreamSample extreme = cappedSource.sample(1.0E12D, -1.0E12D, 1.0E12D);
        assertTrue(Double.isFinite(extreme.windXMps));
        assertTrue(Double.isFinite(extreme.windZMps));
        assertTrue(extreme.windSpeedMps <= 80.0D + EPS);
        assertTrue(extreme.envelope01 >= 0.0D && extreme.envelope01 <= 1.0D);
        JetStreamSample nonFinite = cappedSource.sample(Double.NaN, Double.POSITIVE_INFINITY, Double.NaN);
        assertTrue(Double.isFinite(nonFinite.windXMps));
        assertTrue(Double.isFinite(nonFinite.windZMps));
        assertTrue(Double.isFinite(nonFinite.windSpeedMps));
    }
}
