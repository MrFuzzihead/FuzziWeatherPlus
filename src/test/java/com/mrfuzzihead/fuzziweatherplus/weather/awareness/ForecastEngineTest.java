package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Locale;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoIntensity;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;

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
    public void pausedSupercellWithRotationIsStillHonest() {
        StormTrack paused = new StormTrack(
            9L,
            900.0D,
            0.0D,
            -40.0D,
            0.0D,
            RADIUS,
            0.95F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            LIFE,
            0.95F,
            false,
            MoverHand.RIGHT,
            StormRotation.Stage.MATURE,
            0.85F,
            260.0D,
            240.0D,
            0.35F,
            0.45F,
            0.25F,
            0.40F,
            0.55F);

        assertEquals(MoverHand.RIGHT, paused.moverHand());
        assertEquals(StormRotation.Stage.MATURE, paused.mesocycloneStage());
        assertEquals(0.85F, paused.rotation01(), 0.0F);
        assertEquals(260.0D, paused.mesocycloneRadiusMeters(), TOLERANCE);
        assertEquals(240.0D, paused.srh0to1(), TOLERANCE);
        assertEquals(0.35F, paused.occlusion01(), 0.0F);
        assertEquals(0.45F, paused.hookEcho01(), 0.0F);
        assertEquals(0.25F, paused.rfdNotch01(), 0.0F);
        assertEquals(0.40F, paused.wallCloud01(), 0.0F);
        assertEquals(0.55F, paused.overshootingTop01(), 0.0F);

        WeatherForecast forecast = ForecastEngine.forecast(paused, OBSERVER_X, OBSERVER_Z, 0.0D, HORIZON);

        assertEquals(ForecastBasis.OUTLOOK, forecast.basis);
        assertEquals(HazardLevel.NONE, forecast.hazard);
        assertEquals(WeatherForecast.UNKNOWN_ETA_SECONDS, forecast.etaSeconds, TOLERANCE);
        assertEquals(900.0D, forecast.rangeBlocks, TOLERANCE);
        assertTrue(forecast.confidence01 <= 0.1F);
        assertTrue(forecast.summary.contains("unavailable"));
        assertFalse(forecast.summary.contains("ETA"));
        assertFalse(forecast.summary.contains("approaching"));
        assertFinite(forecast);
    }

    @Test
    public void bunkersMovedSupercellUsesTrackVelocityAndIgnoresRotationForForecastMath() {
        StormTrack bunkersLeft = new StormTrack(
            10L,
            2000.0D,
            0.0D,
            -20.0D,
            0.0D,
            RADIUS,
            0.8F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            LIFE,
            0.2F,
            true,
            MoverHand.LEFT,
            StormRotation.Stage.ORGANIZING,
            0.65F,
            180.0D,
            220.0D,
            0.10F,
            0.20F,
            0.10F,
            0.30F,
            0.40F);
        StormTrack sameWithoutRotation = new StormTrack(
            10L,
            2000.0D,
            0.0D,
            -20.0D,
            0.0D,
            RADIUS,
            0.8F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            LIFE,
            0.2F,
            true,
            MoverHand.LEFT,
            0.65F,
            0.10F);

        WeatherForecast moved = ForecastEngine.forecast(bunkersLeft, OBSERVER_X, OBSERVER_Z, 0.0D, HORIZON);
        WeatherForecast plain = ForecastEngine.forecast(sameWithoutRotation, OBSERVER_X, OBSERVER_Z, 0.0D, HORIZON);
        double expectedEta = ForecastEngine.interceptSeconds(2000.0D, 0.0D, -20.0D, 0.0D, RADIUS);

        assertEquals(MoverHand.LEFT, bunkersLeft.moverHand());
        assertEquals(ForecastBasis.NOWCAST, moved.basis);
        assertTrue(moved.etaSeconds > 0.0D);
        assertEquals(expectedEta, moved.etaSeconds, TOLERANCE);
        assertEquals(plain.etaSeconds, moved.etaSeconds, TOLERANCE);
        assertEquals(plain.hazard, moved.hazard);
        assertEquals(plain.bearingDegrees, moved.bearingDegrees, TOLERANCE);
        assertFinite(moved);
    }

    @Test
    public void stormTrackFactoryMapsSyncedSupercellFieldsAndHandlesNull() {
        assertNull(StormTrackFactory.fromSynced(null));
        assertNull(StormTrackFactory.fromStorm(null));

        SyncedStorm synced = new SyncedStorm(
            12L,
            400.0D,
            -300.0D,
            220.0D,
            0.8F,
            PrecipitationType.RAIN,
            StormMode.SUPERCELL,
            0.35F,
            1.2F,
            0.4F,
            LifecycleStage.MATURE,
            -18.0D,
            6.0D,
            600.0D,
            0.55F,
            false,
            0.6F,
            0.0F,
            0.2F,
            1200.0D,
            24.0D,
            MoverHand.LEFT,
            StormRotation.Stage.OCCLUDING,
            0.67F,
            210.0F,
            12.0F,
            -8.0F,
            0.44F,
            0.33F,
            0.22F,
            0.11F,
            0.5F,
            0.3F,
            0.25F);

        StormTrack track = StormTrackFactory.fromSynced(synced);

        assertNotNull(track);
        assertEquals(12L, track.id);
        assertEquals(400.0D, track.x, TOLERANCE);
        assertEquals(-300.0D, track.z, TOLERANCE);
        assertEquals(MoverHand.LEFT, track.moverHand());
        assertEquals(StormRotation.Stage.OCCLUDING, track.mesocycloneStage());
        assertEquals(0.67F, track.rotation01(), 1.0E-4F);
        assertEquals(210.0D, track.mesocycloneRadiusMeters(), 1.0E-3D);
        assertEquals(0.0D, track.srh0to1(), TOLERANCE);
        assertEquals(0.44F, track.occlusion01(), 1.0E-4F);
        assertEquals(0.22F, track.hookEcho01(), 1.0E-4F);
        assertEquals(0.33F, track.rfdNotch01(), 1.0E-4F);
        assertEquals(0.11F, track.wallCloud01(), 1.0E-4F);
        assertEquals(0.25F, track.overshootingTop01(), 1.0E-4F);
        assertFalse(track.simulated);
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

    @Test
    public void forecastNeverPredictsTornadoesPathsOrEf() {
        StormTrack supercell = new StormTrack(
            9L,
            1200.0D,
            0.0D,
            -20.0D,
            0.0D,
            RADIUS,
            0.9F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            LIFE,
            0.85F,
            true,
            MoverHand.RIGHT,
            StormRotation.Stage.MATURE,
            0.9F,
            200.0D,
            240.0D,
            0.25F,
            0.6F,
            0.3F,
            0.5F,
            0.4F);

        WeatherForecast forecast = ForecastEngine.forecast(supercell, OBSERVER_X, OBSERVER_Z, 100.0D, HORIZON);
        String summary = forecast.summary.toLowerCase(Locale.ROOT);
        assertFalse(summary.contains("tornado"));
        assertFalse(summary.contains("ef"));
        assertFalse(summary.contains("genesis"));
        assertEquals(ForecastBasis.NOWCAST, forecast.basis);
        assertEquals((1200.0D - RADIUS) / 20.0D, forecast.etaSeconds, TOLERANCE);
        assertEquals(HazardLevel.HIGH, forecast.hazard);
        assertFinite(forecast);

        // A paused supercell (and any linked tornado state) still cannot supply an ETA or hazard claim.
        StormTrack pausedSupercell = new StormTrack(
            9L,
            1200.0D,
            0.0D,
            -20.0D,
            0.0D,
            RADIUS,
            0.9F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            LIFE,
            0.85F,
            false,
            MoverHand.RIGHT,
            StormRotation.Stage.MATURE,
            0.9F,
            200.0D,
            240.0D,
            0.25F,
            0.6F,
            0.3F,
            0.5F,
            0.4F);
        WeatherForecast pausedForecast = ForecastEngine
            .forecast(pausedSupercell, OBSERVER_X, OBSERVER_Z, 100.0D, HORIZON);
        assertEquals(ForecastBasis.OUTLOOK, pausedForecast.basis);
        assertEquals(HazardLevel.NONE, pausedForecast.hazard);
        assertEquals(WeatherForecast.UNKNOWN_ETA_SECONDS, pausedForecast.etaSeconds, TOLERANCE);
        assertFalse(
            pausedForecast.summary.toLowerCase(Locale.ROOT)
                .contains("tornado"));

        TornadoTrack activeTornado = new TornadoTrack(
            3L,
            9L,
            1200.0D,
            0.0D,
            -20.0D,
            0.0D,
            30.0D,
            TornadoStage.ORGANIZING,
            0.7F,
            30.0F,
            20.0F,
            0.8F,
            45.0F,
            60.0F,
            TornadoIntensity.EF1,
            true);
        assertTrue(activeTornado.simulated());
        assertEquals(TornadoIntensity.EF1, activeTornado.efProxy());
        assertEquals(
            forecast.etaSeconds,
            ForecastEngine.forecast(supercell, OBSERVER_X, OBSERVER_Z, 100.0D, HORIZON).etaSeconds,
            0.0D);
        assertFinite(pausedForecast);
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
