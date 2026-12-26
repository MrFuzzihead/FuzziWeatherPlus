package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

public class ForecastUncertaintyEngineTest {

    private static StormTrack approachingTrack() {
        return new StormTrack(
            7L,
            -500.0D,
            0.0D,
            3.0D,
            0.0D,
            100.0D,
            0.8F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            600.0D,
            0.7F,
            true);
    }

    @Test
    public void windowIsBoundedAndContainsNominalForecast() {
        StormTrack track = approachingTrack();
        WeatherForecast nominal = ForecastEngine.forecast(track, 0.0D, 0.0D, 0.0D, 900.0D);
        assertEquals(ForecastBasis.NOWCAST, nominal.basis);
        assertTrue(nominal.etaSeconds > 0.0D);
        VerificationConfig config = VerificationConfig.builder()
            .enabled(true)
            .build();
        ForecastUncertainty window = ForecastUncertaintyEngine.window(track, 0.0D, 0.0D, 0.0D, 900.0D, config);
        assertTrue(window.simulated);
        assertEquals(nominal.basis, window.nominalBasis);
        assertEquals(nominal.hazard, window.nominalHazard);
        assertEquals(nominal.rangeBlocks, window.nominalRangeBlocks, 0.0D);
        assertEquals(nominal.etaSeconds, window.nominalEtaSeconds, 0.0D);
        assertTrue(window.minRangeBlocks <= window.nominalRangeBlocks + 1.0E-9D);
        assertTrue(window.maxRangeBlocks >= window.nominalRangeBlocks - 1.0E-9D);
        assertTrue(window.minEtaSeconds <= window.nominalEtaSeconds + 1.0E-9D);
        assertTrue(window.maxEtaSeconds >= window.nominalEtaSeconds - 1.0E-9D);
        assertTrue(window.hasEtaWindow());
        assertTrue(window.minBearingDegrees <= window.nominalBearingDegrees + 1.0E-9D);
        assertTrue(window.maxBearingDegrees >= window.nominalBearingDegrees - 1.0E-9D);
        assertTrue(window.memberCount >= 5);
        assertTrue(window.confidence01 >= 0.0D && window.confidence01 <= 1.0D);
        assertTrue(window.summary.contains("uncertainty window"));
        assertFalse(
            window.summary.toLowerCase()
                .contains("tornado"));
        // Nominal ForecastEngine behavior remains unchanged.
        assertEquals(nominal.etaSeconds, ForecastEngine.forecast(track, 0.0D, 0.0D, 0.0D, 900.0D).etaSeconds, 0.0D);
        ForecastUncertainty second = ForecastUncertaintyEngine.window(track, 0.0D, 0.0D, 0.0D, 900.0D, config);
        assertEquals(window.minEtaSeconds, second.minEtaSeconds, 0.0D);
        assertEquals(window.maxEtaSeconds, second.maxEtaSeconds, 0.0D);
        assertEquals(window.minRangeBlocks, second.minRangeBlocks, 0.0D);
        assertEquals(window.maxRangeBlocks, second.maxRangeBlocks, 0.0D);
    }

    @Test
    public void pausedOrRecedingTracksNeverInventEtaWindows() {
        StormTrack paused = new StormTrack(
            8L,
            -500.0D,
            0.0D,
            3.0D,
            0.0D,
            100.0D,
            0.8F,
            StormMode.SINGLE_CELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            300.0D,
            0.5F,
            false);
        ForecastUncertainty pausedWindow = ForecastUncertaintyEngine
            .window(paused, 0.0D, 0.0D, 0.0D, 600.0D, VerificationConfig.defaults());
        assertEquals(ForecastBasis.OUTLOOK, pausedWindow.nominalBasis);
        assertEquals(WeatherForecast.UNKNOWN_ETA_SECONDS, pausedWindow.minEtaSeconds, 0.0D);
        assertEquals(WeatherForecast.UNKNOWN_ETA_SECONDS, pausedWindow.maxEtaSeconds, 0.0D);
        assertFalse(pausedWindow.hasEtaWindow());
        assertFalse(pausedWindow.simulated);
        assertTrue(pausedWindow.summary.contains("no ETA"));

        StormTrack receding = new StormTrack(
            9L,
            -500.0D,
            0.0D,
            -3.0D,
            0.0D,
            100.0D,
            0.8F,
            StormMode.SINGLE_CELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            300.0D,
            0.5F,
            true);
        ForecastUncertainty recedingWindow = ForecastUncertaintyEngine
            .window(receding, 0.0D, 0.0D, 0.0D, 600.0D, VerificationConfig.defaults());
        assertEquals(ForecastBasis.OUTLOOK, recedingWindow.nominalBasis);
        assertEquals(WeatherForecast.UNKNOWN_ETA_SECONDS, recedingWindow.minEtaSeconds, 0.0D);
        assertFalse(recedingWindow.hasEtaWindow());
        assertEquals(
            recedingWindow.minRangeBlocks,
            ForecastEngine.forecast(receding, 0.0D, 0.0D, 0.0D, 600.0D).rangeBlocks,
            0.0D);

        ForecastUncertainty nullWindow = ForecastUncertaintyEngine
            .window(null, 0.0D, 0.0D, 0.0D, 600.0D, VerificationConfig.defaults());
        assertEquals(ForecastBasis.UNKNOWN, nullWindow.nominalBasis);
        assertFalse(nullWindow.hasEtaWindow());
        assertEquals(0L, nullWindow.stormId);
    }

    @Test
    public void northCrossingBearingEnvelopeIsBoundedAndWrapHonest() {
        VerificationConfig config = VerificationConfig.builder()
            .enabled(true)
            .build();
        StormTrack dueNorth = new StormTrack(
            12L,
            0.0D,
            500.0D,
            0.0D,
            -3.0D,
            100.0D,
            0.8F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            600.0D,
            0.7F,
            true);
        ForecastUncertainty window = ForecastUncertaintyEngine.window(dueNorth, 0.0D, 0.0D, 0.0D, 900.0D, config);
        assertEquals(ForecastBasis.NOWCAST, window.nominalBasis);
        assertEquals(0.0D, window.nominalBearingDegrees, 1.0E-6D);
        assertTrue(window.minBearingDegrees >= 0.0D && window.maxBearingDegrees <= 360.0D);
        assertTrue(window.minBearingDegrees <= window.nominalBearingDegrees + 1.0E-9D);
        assertTrue(window.nominalBearingDegrees <= window.maxBearingDegrees + 1.0E-9D);
        assertEquals(0.0D, window.minBearingDegrees, 0.0D);
        assertEquals(360.0D, window.maxBearingDegrees, 0.0D);

        StormTrack northwest = new StormTrack(
            13L,
            -86.824D,
            492.404D,
            3.0D * 86.824D / 500.0D,
            -3.0D * 492.404D / 500.0D,
            100.0D,
            0.8F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            600.0D,
            0.7F,
            true);
        ForecastUncertainty wrapped = ForecastUncertaintyEngine.window(northwest, 0.0D, 0.0D, 0.0D, 900.0D, config);
        assertTrue(
            "expected northwest bearing near 350, got " + wrapped.nominalBearingDegrees,
            wrapped.nominalBearingDegrees >= 349.0D && wrapped.nominalBearingDegrees <= 351.0D);
        assertEquals(0.0D, wrapped.minBearingDegrees, 0.0D);
        assertEquals(360.0D, wrapped.maxBearingDegrees, 0.0D);
        assertTrue(wrapped.minBearingDegrees <= wrapped.nominalBearingDegrees);
        assertTrue(wrapped.nominalBearingDegrees <= wrapped.maxBearingDegrees);
    }

    @Test
    public void extremeConfigAndInputsStayFiniteAndBounded() {
        VerificationConfig config = VerificationConfig.builder()
            .enabled(true)
            .uncertaintyHeadingSpreadDegrees(999.0D)
            .uncertaintySpeedFraction(-5.0D)
            .uncertaintyLateralMeters(999999.0D)
            .uncertaintyRadiusFraction(99.0D)
            .maxUncertaintyMeters(999999.0D)
            .build();
        assertEquals(60.0D, config.uncertaintyHeadingSpreadDegrees, 0.0D);
        assertEquals(0.0D, config.uncertaintySpeedFraction, 0.0D);
        assertEquals(4096.0D, config.uncertaintyLateralMeters, 0.0D);
        assertEquals(0.8D, config.uncertaintyRadiusFraction, 0.0D);
        assertEquals(20000.0D, config.maxUncertaintyMeters, 0.0D);
        StormTrack wild = new StormTrack(
            10L,
            -100000.0D,
            50000.0D,
            1000.0D,
            -1000.0D,
            100000.0D,
            0.8F,
            StormMode.SQUALL_LINE,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            5000.0D,
            0.8F,
            true);
        ForecastUncertainty window = ForecastUncertaintyEngine.window(wild, 0.0D, 0.0D, 0.0D, 3600.0D, config);
        assertTrue(Double.isFinite(window.minRangeBlocks));
        assertTrue(Double.isFinite(window.maxRangeBlocks));
        assertTrue(window.minRangeBlocks <= window.maxRangeBlocks);
        assertTrue(window.minBearingDegrees >= 0.0D && window.maxBearingDegrees <= 360.0D);
        assertTrue(Double.isFinite(window.nominalRangeBlocks));
        assertTrue(window.memberCount <= 9);
    }
}
