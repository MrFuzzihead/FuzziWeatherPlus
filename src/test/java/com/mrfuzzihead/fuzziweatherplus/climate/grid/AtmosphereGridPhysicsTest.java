package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericLevel;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;

public class AtmosphereGridPhysicsTest {

    private static AtmosphereGridConfig.Builder baseConfig() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(64.0D)
            .updateIntervalSeconds(5.0D)
            .diffusionM2PerSec(0.0D)
            .thermalWindCoupling(0.0D)
            .frontogenesisGain(0.0D)
            .jetVerticalMps(0.0D)
            .stormCoolingCPerSec(0.0D)
            .stormDowndraftMps(0.0D);
    }

    private static BoundaryLayerConfig.Builder calmBoundary() {
        return BoundaryLayerConfig.builder()
            .heatingCPerHour(0.0D)
            .coolingCPerHour(0.0D)
            .moistureFluxPerHour(0.0D)
            .frictionPerHour(0.0D)
            .mixingPerHour(0.0D);
    }

    private static GridBackground profileBackground(final ClimateSample sample, final AtmosphericProfile profile) {
        return new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return sample;
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return profile;
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
    }

    private static GridBackground constantBackground(final double temperature, final double humidity,
        final double windX, final double windZ) {
        final ClimateSample sample = new ClimateSample(
            temperature,
            0.5D,
            humidity,
            64.0D,
            0.0D,
            1013.25D,
            windX,
            windZ);
        final StandardAtmosphericProfileFactory factory = new StandardAtmosphericProfileFactory();
        return new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return sample;
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return factory.profileAt(sample, x, z, timeSeconds);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
    }

    private static AtmosphericProfile stableCappedProfile(double elevation) {
        double[] heights = { 0.0D, 200.0D, 500.0D, 1000.0D, 2000.0D, 3500.0D, 6000.0D, 9000.0D };
        double[] temperatures = { 5.0D, 8.0D, 10.0D, 12.0D, 8.0D, 0.0D, -15.0D, -30.0D };
        double[] dewPoints = { 4.0D, 1.0D, -2.0D, -6.0D, -15.0D, -30.0D, -45.0D, -55.0D };
        List<AtmosphericLevel> levels = new java.util.ArrayList<AtmosphericLevel>();
        for (int i = 0; i < heights.length; i++) {
            double pressure = 1013.25D * Math.exp(-heights[i] / 8000.0D);
            levels
                .add(new AtmosphericLevel(elevation + heights[i], temperatures[i], dewPoints[i], pressure, 0.0D, 0.0D));
        }
        return new AtmosphericProfile(levels);
    }

    @Test
    public void boundaryLayerHeatsMixesAndDeepensDuringDayAndCoolsAtNight() {
        BoundaryLayerConfig boundary = BoundaryLayerConfig.builder()
            .heatingCPerHour(20.0D)
            .coolingCPerHour(20.0D)
            .mixingPerHour(4.0D)
            .moistureFluxPerHour(0.5D)
            .frictionPerHour(1.0D)
            .build();
        AtmosphereGridConfig config = baseConfig().build();
        final GridBackground initial = constantBackground(20.0D, 0.5D, 10.0D, 0.0D);
        GridBackground background = new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                ClimateSample base = initial.surfaceSample(x, z, timeSeconds);
                if (timeSeconds <= 1.0D) return base;
                return new ClimateSample(
                    base.temperatureCelsius,
                    base.normalizedTemperature,
                    0.9D,
                    base.elevationMeters,
                    base.dewPointCelsius,
                    base.pressureHpa,
                    base.windXMps,
                    base.windZMps);
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return initial.profileAt(x, z, timeSeconds);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };

        AtmosphereGrid day = new AtmosphereGrid(config, boundary, -512.0D, -512.0D);
        AtmosphereGrid night = new AtmosphereGrid(config, boundary, -512.0D, -512.0D);
        day.initialize(background, 0.0D);
        night.initialize(background, 0.0D);
        day.advance(60.0D, 60.0D, 0.25D, background, Collections.<GridStormInput>emptyList());
        night.advance(60.0D, 60.0D, 0.75D, background, Collections.<GridStormInput>emptyList());

        GridColumnSample dayColumn = day.sampleColumn(0.0D, 0.0D);
        GridColumnSample nightColumn = night.sampleColumn(0.0D, 0.0D);
        assertTrue(dayColumn.temperatureCelsius > nightColumn.temperatureCelsius);
        assertTrue(dayColumn.pblDepthMeters > nightColumn.pblDepthMeters);
        assertTrue(
            "daytime moisture flux should raise surface humidity above the initial 0.5",
            dayColumn.relativeHumidity > 0.5D);
        assertTrue(day.surfaceWindXMps(0.0D, 0.0D) < 10.0D);
        assertTrue(dayColumn.pblDepthMeters <= boundary.pblMaxMeters);
        assertTrue(nightColumn.pblDepthMeters >= boundary.pblMinMeters);
    }

    @Test
    public void cappedStableColumnSuppressesInitiationWhileWarmColumnAllowsIt() {
        BoundaryLayerConfig boundary = BoundaryLayerConfig.builder()
            .heatingCPerHour(0.0D)
            .coolingCPerHour(0.0D)
            .moistureFluxPerHour(0.0D)
            .frictionPerHour(0.0D)
            .mixingPerHour(0.0D)
            .minInitiationFactor(0.25D)
            .build();
        AtmosphereGridConfig config = baseConfig().build();

        ClimateSample stableSample = new ClimateSample(5.0D, 0.2D, 0.8D, 64.0D);
        AtmosphereGrid stable = new AtmosphereGrid(config, boundary, -512.0D, -512.0D);
        stable.initialize(profileBackground(stableSample, stableCappedProfile(64.0D)), 0.0D);
        stable.advance(
            5.0D,
            5.0D,
            0.0D,
            profileBackground(stableSample, stableCappedProfile(64.0D)),
            Collections.<GridStormInput>emptyList());
        GridColumnSample capped = stable.sampleColumn(0.0D, 0.0D);
        assertTrue("stable column should carry an inhibition/cap diagnostic", capped.cinJPerKg < 0.0D);
        assertTrue("stable column cap proxy should be positive", capped.cap01 > 0.0D);
        assertTrue("shallow/high-CIN column should suppress initiation", capped.initiationFactor01 < 0.25D);
        assertFalse(stable.allowsInitiationAt(0.0D, 0.0D));

        AtmosphereGrid warm = new AtmosphereGrid(config, boundary, -512.0D, -512.0D);
        GridBackground warmBackground = constantBackground(28.0D, 0.85D, 0.0D, 0.0D);
        warm.initialize(warmBackground, 0.0D);
        warm.advance(5.0D, 5.0D, 0.25D, warmBackground, Collections.<GridStormInput>emptyList());
        GridColumnSample warmColumn = warm.sampleColumn(0.0D, 0.0D);
        assertTrue(warmColumn.capeJPerKg > 0.0D);
        assertTrue(warmColumn.initiationFactor01 >= 0.25D);
        assertTrue(warm.allowsInitiationAt(0.0D, 0.0D));
    }

    @Test
    public void frontogenesisSharpensGradientAndFeedsGridLift() {
        AtmosphereGridConfig config = baseConfig().frontogenesisGain(2.0D)
            .frontLiftGain(1.0D)
            .jetLiftGain(0.0D)
            .build();
        AtmosphereGrid grid = new AtmosphereGrid(config, calmBoundary().build(), -512.0D, -512.0D);
        GridBackground convergent = new GridBackground() {

            private final StandardAtmosphericProfileFactory factory = new StandardAtmosphericProfileFactory();

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                double temperature = 10.0D + 0.006D * x;
                double windX = -0.06D * x;
                return new ClimateSample(temperature, 0.5D, 0.55D, 64.0D, 0.0D, 1013.25D, windX, 0.0D);
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return factory.profileAt(surfaceSample(x, z, timeSeconds), x, z, timeSeconds);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
        grid.initialize(convergent, 0.0D);
        double before = grid.profileAt(0.0D, 0.0D, 0.0D)
            .surface().temperatureCelsius;
        grid.advance(5.0D, 5.0D, 0.0D, convergent, Collections.<GridStormInput>emptyList());
        GridDiagnostics diagnostics = grid.diagnostics();
        assertTrue("convergent thermal gradient should produce frontogenesis", diagnostics.maxFrontogenesis01 > 0.5D);
        assertTrue("frontogenesis/convergence should produce grid lift", grid.frontLiftAt(0.0D, 0.0D) > 0.2D);
        double after = grid.profileAt(0.0D, 0.0D, 0.0D)
            .surface().temperatureCelsius;
        assertTrue("frontogenesis sharpening must stay bounded", Math.abs(after - before) < 5.0D);
    }

    @Test
    public void jetStreakAddsVerticalMotionAndFrontalLift() {
        AtmosphereGridConfig config = baseConfig().jetLiftGain(1.0D)
            .jetVerticalMps(6.0D)
            .build();
        AtmosphereGrid grid = new AtmosphereGrid(config, calmBoundary().build(), -512.0D, -512.0D);
        GridBackground jetty = new GridBackground() {

            private final StandardAtmosphericProfileFactory factory = new StandardAtmosphericProfileFactory();

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return new ClimateSample(20.0D, 0.5D, 0.7D, 64.0D);
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return factory.profileAt(surfaceSample(x, z, timeSeconds), x, z, timeSeconds);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 1.0D;
            }
        };
        grid.initialize(jetty, 0.0D);
        grid.advance(5.0D, 5.0D, 0.0D, jetty, Collections.<GridStormInput>emptyList());
        GridColumnSample column = grid.sampleColumn(0.0D, 0.0D);
        GridDiagnostics diagnostics = grid.diagnostics();
        assertTrue(column.jetLift01 > 0.5D);
        assertTrue(column.frontLift01 > 0.2D);
        assertTrue(diagnostics.maxVerticalMps > 0.0D);
    }

    @Test
    public void thermalWindCouplesBaroclinicGradientToUpperWindSign() {
        AtmosphereGridConfig config = baseConfig().thermalWindCoupling(0.5D)
            .build();
        AtmosphereGrid grid = new AtmosphereGrid(config, calmBoundary().build(), -512.0D, -512.0D);
        GridBackground baroclinic = new GridBackground() {

            private final StandardAtmosphericProfileFactory factory = new StandardAtmosphericProfileFactory();

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                // North (+Z) is warmer: dT/dz > 0, so NH thermal wind gives upper-level easterly shear.
                return new ClimateSample(10.0D + 0.004D * z, 0.5D, 0.5D, 64.0D, 0.0D, 1013.25D, 0.0D, 0.0D);
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return factory.profileAt(surfaceSample(x, z, timeSeconds), x, z, timeSeconds);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
        grid.initialize(baroclinic, 0.0D);
        grid.advance(5.0D, 5.0D, 0.0D, baroclinic, Collections.<GridStormInput>emptyList());
        AtmosphericProfile profile = grid.profileAt(0.0D, 0.0D, 0.0D);
        assertTrue(
            profile.levels()
                .get(6).windXMps < -0.05D);
        assertTrue(
            Math.abs(
                profile.levels()
                    .get(6).windXMps)
                <= config.maxWindMps);
    }

    @Test
    public void pressureSystemSteeringBlendsWindAndRespectsCap() {
        PressureSystem system = new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 1000.0D, -10.0D, 2.0D, 0.0D);
        WindSource wind = new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 100.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
        system.advance(10.0D, wind, 1.0D, 25.0D, 0.0D);
        assertEquals(250.0D, system.x(), 1.0E-9D);
        assertEquals(0.0D, system.z(), 1.0E-9D);

        PressureSystem legacy = new PressureSystem(2L, PressureKind.LOW, 0.0D, 0.0D, 1000.0D, -10.0D, 2.0D, 0.0D);
        legacy.advance(10.0D);
        assertEquals(20.0D, legacy.x(), 1.0E-9D);

        PressureSystem half = new PressureSystem(3L, PressureKind.LOW, 0.0D, 0.0D, 1000.0D, -10.0D, 2.0D, 0.0D);
        half.advance(10.0D, wind, 0.5D, 25.0D, 0.0D);
        // own 2 * 0.5 + wind 100 * 0.5 = 51, capped to 25, then 10 s = 250.
        assertEquals(250.0D, half.x(), 1.0E-9D);
    }

    @Test
    public void stormFeedbackCoolsLoadsOutflowsAndRecoversGradually() {
        AtmosphereGridConfig config = baseConfig().stormCoolingCPerSec(0.1D)
            .stormDowndraftMps(20.0D)
            .stormEvapFraction(0.15D)
            .stormColdPoolRelaxSeconds(600.0D)
            .build();
        AtmosphereGrid grid = new AtmosphereGrid(config, calmBoundary().build(), -512.0D, -512.0D);
        GridBackground background = constantBackground(20.0D, 0.5D, 0.0D, 0.0D);
        grid.initialize(background, 0.0D);
        double before = grid.sampleColumn(0.0D, 0.0D).temperatureCelsius;
        List<GridStormInput> storms = Collections
            .singletonList(new GridStormInput(1L, 0.0D, 0.0D, 220.0D, 1.0D, 1.0D, 1.0D));
        grid.advance(5.0D, 5.0D, 0.0D, background, storms);

        GridColumnSample after = grid.sampleColumn(0.0D, 0.0D);
        GridDiagnostics diagnostics = grid.diagnostics();
        assertTrue(after.temperatureCelsius < before - 0.2D);
        assertTrue(after.cloud01 > 0.0D);
        assertTrue(after.coldPoolDepthMeters > 0.0D);
        assertTrue(after.coldPoolStrength01 > 0.0D);
        assertEquals(1, diagnostics.feedbackStormCount);
        assertTrue(diagnostics.feedbackCoolingC > 0.0D);
        assertTrue(diagnostics.feedbackColdPoolAddedMeters > 0.0D);
        assertTrue(diagnostics.feedbackEvapReturn > 0.0D);
        assertTrue(diagnostics.maxVerticalMps > 0.0D);

        double humidityBeforeSink = grid.moistureAt(0.0D, 0.0D);
        grid.consumeMoistureAt(0.0D, 0.0D, 0.1D);
        assertTrue(grid.moistureAt(0.0D, 0.0D) < humidityBeforeSink);
        assertTrue(grid.feedbackMoistureSink() >= 0.1D);
        assertTrue(grid.sampleColumn(0.0D, 0.0D).initiationFactor01 >= 0.0D);

        double coldBeforeRecovery = grid.sampleColumn(0.0D, 0.0D).coldPoolDepthMeters;
        for (int i = 0; i < 5; i++) {
            grid.advance(60.0D, 5.0D + i * 60.0D, 0.0D, background, Collections.<GridStormInput>emptyList());
        }
        double coldAfterRecovery = grid.sampleColumn(0.0D, 0.0D).coldPoolDepthMeters;
        assertTrue(
            "cold pool should recover gradually without persistence input",
            coldAfterRecovery < coldBeforeRecovery);
        assertTrue(
            "grid remains finite after feedback and recovery",
            Double.isFinite(grid.sampleColumn(0.0D, 0.0D).temperatureCelsius));
    }

    @Test
    public void zeroCoolingAndDowndraftStillAllowCloudEvaporationAndColdPoolFeedback() {
        AtmosphereGridConfig config = baseConfig().stormCoolingCPerSec(0.0D)
            .stormDowndraftMps(0.0D)
            .stormEvapFraction(0.4D)
            .build();
        AtmosphereGrid grid = new AtmosphereGrid(config, calmBoundary().build(), -512.0D, -512.0D);
        GridBackground background = constantBackground(20.0D, 0.5D, 0.0D, 0.0D);
        grid.initialize(background, 0.0D);
        double humidityBefore = grid.moistureAt(0.0D, 0.0D);
        grid.advance(
            5.0D,
            5.0D,
            0.0D,
            background,
            Collections.singletonList(new GridStormInput(1L, 0.0D, 0.0D, 220.0D, 1.0D, 1.0D, 1.0D)));
        GridDiagnostics diagnostics = grid.diagnostics();
        assertEquals(1, diagnostics.feedbackStormCount);
        assertTrue(diagnostics.feedbackEvapReturn > 0.0D);
        assertTrue(diagnostics.feedbackColdPoolAddedMeters > 0.0D);
        assertTrue(grid.sampleColumn(0.0D, 0.0D).cloud01 > 0.0D);
        assertTrue(grid.moistureAt(0.0D, 0.0D) > humidityBefore);
    }

    @Test
    public void feedbackVerticalAndWindScaleWithUpdateDuration() {
        AtmosphereGridConfig config = baseConfig().stormCoolingCPerSec(0.0D)
            .stormDowndraftMps(20.0D)
            .stormColdPoolRelaxSeconds(86400.0D)
            .build();
        BoundaryLayerConfig boundary = calmBoundary().build();
        GridBackground background = constantBackground(20.0D, 0.5D, 0.0D, 0.0D);
        List<GridStormInput> storms = Collections
            .singletonList(new GridStormInput(1L, 0.0D, 0.0D, 300.0D, 1.0D, 1.0D, 1.0D));
        AtmosphereGrid shortUpdate = new AtmosphereGrid(config, boundary, -512.0D, -512.0D);
        AtmosphereGrid longUpdate = new AtmosphereGrid(config, boundary, -512.0D, -512.0D);
        shortUpdate.initialize(background, 0.0D);
        longUpdate.initialize(background, 0.0D);
        shortUpdate.advance(1.0D, 1.0D, 0.0D, background, storms);
        longUpdate.advance(20.0D, 20.0D, 0.0D, background, storms);
        double shortVertical = Math.abs(shortUpdate.diagnostics().maxVerticalMps);
        double longVertical = Math.abs(longUpdate.diagnostics().maxVerticalMps);
        assertTrue("long update vertical response should exceed a 1 s update", longVertical > shortVertical * 2.0D);
        double shortWind = shortUpdate.diagnostics().maxWindMps;
        double longWind = longUpdate.diagnostics().maxWindMps;
        assertTrue("long update radial wind response should exceed a 1 s update", longWind > shortWind * 2.0D);
    }

    @Test
    public void extremeInputsClampToFiniteBounds() {
        AtmosphereGridConfig config = baseConfig().maxWindMps(40.0D)
            .maxVerticalMps(5.0D)
            .maxPressurePerturbHpa(20.0D)
            .stormDowndraftMps(50.0D)
            .stormCoolingCPerSec(0.2D)
            .build();
        AtmosphereGrid grid = new AtmosphereGrid(config, calmBoundary().build(), -512.0D, -512.0D);
        GridBackground background = constantBackground(20.0D, 0.5D, 300.0D, -200.0D);
        grid.initialize(background, 0.0D);
        List<GridStormInput> storms = Arrays.asList(
            new GridStormInput(1L, 0.0D, 0.0D, 900.0D, 1.0D, 1.0D, 1.0D),
            new GridStormInput(2L, 50.0D, 50.0D, 900.0D, 1.0D, 1.0D, 1.0D));
        grid.advance(60.0D, 60.0D, 0.25D, background, storms);
        AtmosphericProfile profile = grid.profileAt(0.0D, 0.0D, 60.0D);
        for (AtmosphericLevel level : profile.levels()) {
            assertTrue(Double.isFinite(level.temperatureCelsius));
            assertTrue(Double.isFinite(level.pressureHpa));
            assertTrue(level.pressureHpa > 0.0D);
            assertTrue(Math.hypot(level.windXMps, level.windZMps) <= config.maxWindMps + 1.0E-6D);
        }
        GridDiagnostics diagnostics = grid.diagnostics();
        assertTrue(Double.isFinite(diagnostics.meanTemperatureC));
        assertTrue(Double.isFinite(diagnostics.maxVerticalMps));
        assertTrue(diagnostics.maxVerticalMps <= config.maxVerticalMps + 1.0E-6D);
    }
}
