package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

public class ForecastEngineTest {

    private static final double OBSERVER_X = 0.0D;
    private static final double OBSERVER_Z = 0.0D;
    private static final double RADIUS = 500.0D;
    private static final float INTENSITY = 0.8F;
    private static final double LIFE = 600.0D;
    private static final double HORIZON = 900.0D;
    private static final double TOLERANCE = 1.0E-6D;

    @Test
    public void stationaryTrackOverheadIsANowcastWithZeroEta() {
        WeatherForecast forecast = ForecastEngine.forecast(
            track(0.0D, 0.0D, 0.0D, 0.0D, RADIUS, INTENSITY, StormMode.SINGLE_CELL, LifecycleStage.MATURE),
            OBSERVER_X,
            OBSERVER_Z,
            0.0D,
            HORIZON);

        assertEquals(ForecastBasis.NOWCAST, forecast.basis);
        assertEquals(0.0D, forecast.etaSeconds, TOLERANCE);
        assertEquals(0.0D, forecast.rangeBlocks, TOLERANCE);
        assertEquals(0.0D, forecast.bearingDegrees, TOLERANCE);
        assertTrue(forecast.summary.contains("overhead"));
        assertFinite(forecast);
    }

    @Test
    public void stationaryTrackAwayFromObserverNeverClaimsAnEta() {
        WeatherForecast forecast = ForecastEngine
            .forecast(stationary(2000.0D, 0.0D), OBSERVER_X, OBSERVER_Z, 0.0D, HORIZON);

        assertEquals(ForecastBasis.OUTLOOK, forecast.basis);
        assertEquals(WeatherForecast.UNKNOWN_ETA_SECONDS, forecast.etaSeconds, TOLERANCE);
        assertEquals(2000.0D, forecast.rangeBlocks, TOLERANCE);
        assertTrue(forecast.confidence01 > 0.0F);
        assertTrue(forecast.confidence01 < 0.2F);
        assertTrue(forecast.summary.contains("horizon"));
        assertFinite(forecast);
    }

    @Test
    public void approachingTrackEtaDecreasesMonotonically() {
        double previousEta = Double.MAX_VALUE;
        double previousRange = Double.MAX_VALUE;
        double[] positions = { 3000.0D, 2400.0D, 1800.0D, 1200.0D };

        for (double position : positions) {
            WeatherForecast forecast = ForecastEngine.forecast(
                track(position, 0.0D, -20.0D, 0.0D, RADIUS, INTENSITY, StormMode.SUPERCELL, LifecycleStage.MATURE),
                OBSERVER_X,
                OBSERVER_Z,
                0.0D,
                HORIZON);

            assertEquals(ForecastBasis.NOWCAST, forecast.basis);
            assertTrue(forecast.etaSeconds > 0.0D);
            assertTrue(forecast.etaSeconds < previousEta);
            assertTrue(forecast.rangeBlocks < previousRange);
            previousEta = forecast.etaSeconds;
            previousRange = forecast.rangeBlocks;
        }
    }

    @Test
    public void recedingTrackRefusesAnEta() {
        WeatherForecast forecast = ForecastEngine.forecast(
            track(1200.0D, 0.0D, 20.0D, 0.0D, RADIUS, INTENSITY, StormMode.SINGLE_CELL, LifecycleStage.MATURE),
            OBSERVER_X,
            OBSERVER_Z,
            0.0D,
            HORIZON);

        assertEquals(ForecastBasis.OUTLOOK, forecast.basis);
        assertEquals(WeatherForecast.UNKNOWN_ETA_SECONDS, forecast.etaSeconds, TOLERANCE);
        assertFinite(forecast);
    }

    @Test
    public void bearingUsesCompassQuadrantsWithNorthAlongPositiveZ() {
        assertBearing(0.0D, 0.0D, 100.0D);
        assertBearing(90.0D, 100.0D, 0.0D);
        assertBearing(45.0D, 100.0D, 100.0D);
        assertBearing(135.0D, 100.0D, -100.0D);
        assertBearing(180.0D, 0.0D, -100.0D);
        assertBearing(225.0D, -100.0D, -100.0D);
        assertBearing(270.0D, -100.0D, 0.0D);
        assertBearing(315.0D, -100.0D, 100.0D);
    }

    @Test
    public void insideRadiusReportsZeroEtaEvenWhenMovingAway() {
        WeatherForecast forecast = ForecastEngine.forecast(
            track(300.0D, 0.0D, 30.0D, 0.0D, RADIUS, INTENSITY, StormMode.MULTICELL, LifecycleStage.MATURE),
            OBSERVER_X,
            OBSERVER_Z,
            0.0D,
            HORIZON);

        assertEquals(ForecastBasis.NOWCAST, forecast.basis);
        assertEquals(0.0D, forecast.etaSeconds, TOLERANCE);
        assertEquals(300.0D, forecast.rangeBlocks, TOLERANCE);
        assertFinite(forecast);
    }

    @Test
    public void pausedTrackIsHonestAboutBeingUnavailable() {
        StormTrack paused = new StormTrack(
            7L,
            900.0D,
            0.0D,
            -40.0D,
            0.0D,
            RADIUS,
            0.95F,
            StormMode.SQUALL_LINE,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            LIFE,
            0.95F,
            false);

        WeatherForecast forecast = ForecastEngine.forecast(paused, OBSERVER_X, OBSERVER_Z, 0.0D, HORIZON);

        assertEquals(ForecastBasis.OUTLOOK, forecast.basis);
        assertEquals(HazardLevel.NONE, forecast.hazard);
        assertEquals(WeatherForecast.UNKNOWN_ETA_SECONDS, forecast.etaSeconds, TOLERANCE);
        assertEquals(900.0D, forecast.rangeBlocks, TOLERANCE);
        assertTrue(forecast.confidence01 <= 0.1F);
        assertTrue(forecast.summary.contains("unavailable"));
        assertFalse(forecast.summary.contains("ETA"));
        assertFinite(forecast);
    }

    @Test
    public void offscreenTrackReportsDistanceButNotAnArrivalTime() {
        StormTrack offscreen = new StormTrack(
            8L,
            4000.0D,
            0.0D,
            -30.0D,
            0.0D,
            RADIUS,
            0.9F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            LIFE,
            0.9F,
            false);

        WeatherForecast forecast = ForecastEngine.forecast(offscreen, OBSERVER_X, OBSERVER_Z, 0.0D, 6000.0D);

        assertEquals(ForecastBasis.OUTLOOK, forecast.basis);
        assertEquals(4000.0D, forecast.rangeBlocks, TOLERANCE);
        assertEquals(WeatherForecast.UNKNOWN_ETA_SECONDS, forecast.etaSeconds, TOLERANCE);
        assertEquals(HazardLevel.NONE, forecast.hazard);
        assertFinite(forecast);
    }

    @Test
    public void hazardOrderingFollowsIntensityModeAndStage() {
        HazardLevel weak = ForecastEngine
            .hazardFor(track(0.0D, 0.0D, 0.0D, 0.0D, RADIUS, 0.2F, StormMode.SINGLE_CELL, LifecycleStage.FORMING));
        HazardLevel moderate = ForecastEngine
            .hazardFor(track(0.0D, 0.0D, 0.0D, 0.0D, RADIUS, 0.6F, StormMode.MULTICELL, LifecycleStage.MATURE));
        HazardLevel severe = ForecastEngine
            .hazardFor(track(0.0D, 0.0D, 0.0D, 0.0D, RADIUS, 0.7F, StormMode.SQUALL_LINE, LifecycleStage.MATURE));

        assertEquals(HazardLevel.NONE, weak);
        assertEquals(HazardLevel.MEDIUM, moderate);
        assertEquals(HazardLevel.HIGH, severe);
        assertTrue(severe.isAtLeast(moderate));
        assertTrue(moderate.isAtLeast(weak));
        assertTrue(HazardLevel.HIGH.isAtLeast(HazardLevel.HIGH));
        assertFalse(HazardLevel.LOW.isAtLeast(HazardLevel.MEDIUM));
    }

    @Test
    public void modeAndStageShiftHazardAtEqualIntensity() {
        HazardLevel singleMature = ForecastEngine
            .hazardFor(track(0.0D, 0.0D, 0.0D, 0.0D, RADIUS, 0.7F, StormMode.SINGLE_CELL, LifecycleStage.MATURE));
        HazardLevel squallMature = ForecastEngine
            .hazardFor(track(0.0D, 0.0D, 0.0D, 0.0D, RADIUS, 0.7F, StormMode.SQUALL_LINE, LifecycleStage.MATURE));
        HazardLevel multicellMature = ForecastEngine
            .hazardFor(track(0.0D, 0.0D, 0.0D, 0.0D, RADIUS, 0.6F, StormMode.MULTICELL, LifecycleStage.MATURE));
        HazardLevel multicellDissipating = ForecastEngine
            .hazardFor(track(0.0D, 0.0D, 0.0D, 0.0D, RADIUS, 0.6F, StormMode.MULTICELL, LifecycleStage.DISSIPATING));

        assertTrue(squallMature.ordinal() > singleMature.ordinal());
        assertTrue(multicellMature.ordinal() > multicellDissipating.ordinal());
        assertEquals(HazardLevel.LOW, multicellDissipating);
    }

    @Test
    public void snowLowersModeledSeverityAtEqualIntensity() {
        StormTrack rain = track(0.0D, 0.0D, 0.0D, 0.0D, RADIUS, 0.6F, StormMode.SINGLE_CELL, LifecycleStage.MATURE);
        StormTrack snow = new StormTrack(
            rain.id,
            rain.x,
            rain.z,
            rain.velocityXMps,
            rain.velocityZMps,
            rain.radiusMeters,
            rain.intensity,
            StormMode.SINGLE_CELL,
            LifecycleStage.MATURE,
            PrecipitationType.SNOW,
            rain.remainingSeconds,
            rain.hazard01,
            true);

        assertTrue(ForecastEngine.severity01(rain) > ForecastEngine.severity01(snow));
    }

    @Test
    public void confidenceDecaysWithDistanceAndWithRemainingLife() {
        WeatherForecast nearOutlook = ForecastEngine
            .forecast(stationary(2000.0D, 0.0D), OBSERVER_X, OBSERVER_Z, 0.0D, 300.0D);
        WeatherForecast farOutlook = ForecastEngine
            .forecast(stationary(20000.0D, 0.0D), OBSERVER_X, OBSERVER_Z, 0.0D, 300.0D);
        WeatherForecast healthyNowcast = ForecastEngine.forecast(
            track(600.0D, 0.0D, -20.0D, 0.0D, RADIUS, INTENSITY, StormMode.SINGLE_CELL, LifecycleStage.MATURE),
            OBSERVER_X,
            OBSERVER_Z,
            0.0D,
            HORIZON);
        WeatherForecast dyingNowcast = ForecastEngine.forecast(
            new StormTrack(
                1L,
                600.0D,
                0.0D,
                -20.0D,
                0.0D,
                RADIUS,
                INTENSITY,
                StormMode.SINGLE_CELL,
                LifecycleStage.DISSIPATING,
                PrecipitationType.RAIN,
                0.0D,
                0.1F,
                true),
            OBSERVER_X,
            OBSERVER_Z,
            0.0D,
            HORIZON);

        assertEquals(ForecastBasis.OUTLOOK, nearOutlook.basis);
        assertEquals(ForecastBasis.OUTLOOK, farOutlook.basis);
        assertEquals(ForecastBasis.NOWCAST, healthyNowcast.basis);
        assertEquals(ForecastBasis.NOWCAST, dyingNowcast.basis);
        assertTrue(nearOutlook.confidence01 > farOutlook.confidence01);
        assertTrue(healthyNowcast.confidence01 > nearOutlook.confidence01);
        assertTrue(healthyNowcast.confidence01 > dyingNowcast.confidence01);
        assertTrue(farOutlook.confidence01 > 0.0F);
    }

    @Test
    public void invalidInputDegradesToAnUnknownForecast() {
        WeatherForecast nullTrack = ForecastEngine.forecast(null, OBSERVER_X, OBSERVER_Z, 0.0D, HORIZON);
        assertEquals(ForecastBasis.UNKNOWN, nullTrack.basis);
        assertEquals(HazardLevel.NONE, nullTrack.hazard);
        assertEquals(0.0F, nullTrack.confidence01, 0.0F);
        assertNotNull(nullTrack.summary);
        assertSame(ForecastBasis.UNKNOWN, nullTrack.basis);
        assertFinite(nullTrack);

        WeatherForecast badObserver = ForecastEngine
            .forecast(stationary(100.0D, 0.0D), Double.NaN, 0.0D, 0.0D, HORIZON);
        assertEquals(ForecastBasis.UNKNOWN, badObserver.basis);
        assertEquals(HazardLevel.NONE, badObserver.hazard);
        assertFinite(badObserver);

        WeatherForecast badHorizon = ForecastEngine
            .forecast(stationary(100.0D, 0.0D), OBSERVER_X, OBSERVER_Z, 0.0D, Double.NEGATIVE_INFINITY);
        assertEquals(0.0D, badHorizon.horizonSeconds, TOLERANCE);
        assertFinite(badHorizon);
    }

    @Test
    public void invalidTrackFieldsAreNormalizedBeforeUse() {
        StormTrack track = new StormTrack(
            1L,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NaN,
            Double.NEGATIVE_INFINITY,
            -50.0D,
            Float.NaN,
            null,
            null,
            null,
            Double.NaN,
            Float.POSITIVE_INFINITY,
            true);

        assertEquals(0.0D, track.x, TOLERANCE);
        assertEquals(0.0D, track.z, TOLERANCE);
        assertEquals(0.0D, track.velocityXMps, TOLERANCE);
        assertEquals(0.0D, track.velocityZMps, TOLERANCE);
        assertEquals(0.0D, track.radiusMeters, TOLERANCE);
        assertEquals(0.0F, track.intensity, 0.0F);
        assertEquals(HazardLevel.NONE, ForecastEngine.hazardFor(track));
        assertSame(StormMode.SINGLE_CELL, track.mode);
        assertSame(LifecycleStage.FORMING, track.stage);
        assertSame(PrecipitationType.RAIN, track.precipitationType);
        assertEquals(0.0D, track.remainingSeconds, TOLERANCE);
        assertEquals(0.0F, track.hazard01, 0.0F);

        WeatherForecast forecast = ForecastEngine.forecast(track, OBSERVER_X, OBSERVER_Z, 0.0D, HORIZON);
        assertEquals(ForecastBasis.NOWCAST, forecast.basis);
        assertEquals(0.0D, forecast.etaSeconds, TOLERANCE);
        assertFinite(forecast);
    }

    @Test
    public void squallLineReachesFurtherAndHazardsMoreThanASingleCell() {
        WeatherForecast squall = ForecastEngine.forecast(
            track(2000.0D, 0.0D, -25.0D, 0.0D, RADIUS, 0.7F, StormMode.SQUALL_LINE, LifecycleStage.MATURE),
            OBSERVER_X,
            OBSERVER_Z,
            0.0D,
            HORIZON);
        WeatherForecast single = ForecastEngine.forecast(
            track(2000.0D, 0.0D, -25.0D, 0.0D, RADIUS, 0.7F, StormMode.SINGLE_CELL, LifecycleStage.MATURE),
            OBSERVER_X,
            OBSERVER_Z,
            0.0D,
            HORIZON);
        WeatherForecast multicellDissipating = ForecastEngine.forecast(
            track(2000.0D, 0.0D, -25.0D, 0.0D, RADIUS, 0.6F, StormMode.MULTICELL, LifecycleStage.DISSIPATING),
            OBSERVER_X,
            OBSERVER_Z,
            0.0D,
            HORIZON);

        assertEquals(ForecastBasis.NOWCAST, squall.basis);
        assertEquals(ForecastBasis.NOWCAST, single.basis);
        assertEquals(HazardLevel.HIGH, squall.hazard);
        assertEquals(HazardLevel.MEDIUM, single.hazard);
        assertEquals(HazardLevel.LOW, multicellDissipating.hazard);
        assertEquals(squall.mode, StormMode.SQUALL_LINE);
        assertEquals(squall.stage, LifecycleStage.MATURE);
        assertEquals(multicellDissipating.stage, LifecycleStage.DISSIPATING);
    }

    @Test
    public void forecastIsDeterministicForRepeatedCalls() {
        StormTrack track = track(
            1500.0D,
            -300.0D,
            -18.0D,
            4.0D,
            RADIUS,
            0.65F,
            StormMode.MULTICELL,
            LifecycleStage.MATURE);

        WeatherForecast first = ForecastEngine.forecast(track, 100.0D, 50.0D, 42.0D, HORIZON);
        WeatherForecast second = ForecastEngine.forecast(track, 100.0D, 50.0D, 42.0D, HORIZON);

        assertEquals(first.basis, second.basis);
        assertEquals(first.hazard, second.hazard);
        assertEquals(first.bearingDegrees, second.bearingDegrees, 0.0D);
        assertEquals(first.rangeBlocks, second.rangeBlocks, 0.0D);
        assertEquals(first.etaSeconds, second.etaSeconds, 0.0D);
        assertEquals(first.confidence01, second.confidence01, 0.0F);
        assertEquals(first.summary, second.summary);
    }

    private static void assertBearing(double expected, double dx, double dz) {
        double actual = ForecastEngine.bearingDegrees(dx, dz);
        assertEquals(expected, actual, TOLERANCE);
        assertTrue(actual >= 0.0D);
        assertTrue(actual < 360.0D);
    }

    private static StormTrack stationary(double x, double z) {
        return track(x, z, 0.0D, 0.0D, RADIUS, INTENSITY, StormMode.SINGLE_CELL, LifecycleStage.MATURE);
    }

    private static StormTrack track(double x, double z, double velocityX, double velocityZ, double radius,
        float intensity, StormMode mode, LifecycleStage stage) {
        return new StormTrack(
            1L,
            x,
            z,
            velocityX,
            velocityZ,
            radius,
            intensity,
            mode,
            stage,
            PrecipitationType.RAIN,
            LIFE,
            0.0F,
            true);
    }

    private static void assertFinite(WeatherForecast forecast) {
        assertFalse(Double.isNaN(forecast.bearingDegrees));
        assertFalse(Double.isInfinite(forecast.bearingDegrees));
        assertTrue(forecast.bearingDegrees >= 0.0D);
        assertTrue(forecast.bearingDegrees < 360.0D);
        assertFalse(Double.isNaN(forecast.rangeBlocks));
        assertFalse(Double.isInfinite(forecast.rangeBlocks));
        assertTrue(forecast.rangeBlocks >= 0.0D);
        assertFalse(Double.isNaN(forecast.etaSeconds));
        assertFalse(Float.isNaN(forecast.confidence01));
        assertTrue(forecast.confidence01 >= 0.0F);
        assertTrue(forecast.confidence01 <= 1.0F);
        assertFalse(Double.isNaN(forecast.horizonSeconds));
        assertFalse(Double.isInfinite(forecast.horizonSeconds));
        assertNotNull(forecast.summary);
    }
}
