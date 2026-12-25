package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;

public class AtmosphereGridTest {

    private static AtmosphereGridConfig.Builder testConfig() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(64.0D)
            .updateIntervalSeconds(5.0D)
            .diffusionM2PerSec(0.0D)
            .thermalWindCoupling(0.0D)
            .frontogenesisGain(0.0D)
            .jetVerticalMps(0.0D);
    }

    private static BoundaryLayerConfig.Builder calmBoundary() {
        return BoundaryLayerConfig.builder()
            .heatingCPerHour(0.0D)
            .coolingCPerHour(0.0D)
            .moistureFluxPerHour(0.0D)
            .frictionPerHour(0.0D)
            .mixingPerHour(0.0D);
    }

    private static GridBackground constant(final double temperature, final double humidity, final double windX,
        final double windZ) {
        final ClimateSample sample = new ClimateSample(temperature, 0.5D, humidity, 64.0D);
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

    @Test
    public void configClampsAndCapsBoundedDimensions() {
        AtmosphereGridConfig config = AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(999)
            .heightCells(-2)
            .cellSizeMeters(Double.NaN)
            .updateIntervalSeconds(0.0D)
            .maxAdvectionSubsteps(99)
            .maxWindMps(9999.0D)
            .maxVerticalMps(-5.0D)
            .pressureSteering(9.0D)
            .stormFeedbackMax(999)
            .build();
        assertTrue(config.enabled);
        assertEquals(AtmosphereGridConfig.MAX_CELLS_PER_AXIS, config.widthCells);
        assertEquals(8, config.heightCells);
        assertEquals(128.0D, config.cellSizeMeters, 0.0D);
        assertEquals(1.0D, config.updateIntervalSeconds, 0.0D);
        assertEquals(8, config.maxAdvectionSubsteps);
        assertEquals(200.0D, config.maxWindMps, 0.0D);
        assertEquals(0.5D, config.maxVerticalMps, 0.0D);
        assertEquals(1.0D, config.pressureSteering, 0.0D);
        assertEquals(32, config.stormFeedbackMax);
        assertTrue(config.pointCount() <= 64 * 64 * 8);

        BoundaryLayerConfig badBoundary;
        try {
            badBoundary = BoundaryLayerConfig.builder()
                .pblMinMeters(800.0D)
                .pblMaxMeters(300.0D)
                .build();
            fail("expected pbl max < min to be rejected");
        } catch (IllegalArgumentException expected) {
            badBoundary = BoundaryLayerConfig.defaults();
        }
        assertTrue(badBoundary.pblMinMeters <= badBoundary.pblMaxMeters);
    }

    @Test
    public void initAndSampleAreFiniteBoundedAndMultilevel() {
        AtmosphereGrid grid = new AtmosphereGrid(testConfig().build(), calmBoundary().build(), -512.0D, -512.0D);
        GridBackground background = constant(25.0D, 0.8D, 10.0D, 0.0D);
        grid.initialize(background, 0.0D);

        GridColumnSample column = grid.sampleColumn(0.0D, 0.0D);
        AtmosphericProfile profile = grid.profileAt(0.0D, 0.0D, 0.0D);
        assertEquals(
            AtmosphereGridConfig.LEVEL_COUNT,
            profile.levels()
                .size());
        assertEquals(64.0D, profile.surface().heightMeters, 1.0E-6D);
        assertEquals(9064.0D, profile.topHeightMeters(), 1.0E-6D);
        assertTrue(Double.isFinite(column.temperatureCelsius));
        assertTrue(Double.isFinite(column.pressureHpa));
        assertTrue(column.relativeHumidity >= 0.0D && column.relativeHumidity <= 1.0D);
        assertTrue(column.initiationFactor01 >= 0.0D && column.initiationFactor01 <= 1.0D);
        assertTrue(column.pblDepthMeters >= 150.0D && column.pblDepthMeters <= 1800.0D);

        grid.advance(5.0D, 5.0D, 0.25D, background, Collections.<GridStormInput>emptyList());
        GridColumnSample after = grid.sampleColumn(0.0D, 0.0D);
        GridDiagnostics diagnostics = grid.diagnostics();
        assertTrue(diagnostics.enabled);
        assertTrue(diagnostics.initialized);
        assertEquals(1L, diagnostics.updateCount);
        assertEquals(16, diagnostics.widthCells);
        assertEquals(8, diagnostics.levelCount);
        assertTrue(Double.isFinite(diagnostics.meanTemperatureC));
        assertTrue(diagnostics.minTemperatureC <= diagnostics.meanTemperatureC);
        assertTrue(diagnostics.maxTemperatureC >= diagnostics.meanTemperatureC);
        assertTrue(Double.isFinite(after.capeJPerKg));
        assertTrue(after.capeJPerKg >= 0.0D);
    }

    @Test
    public void horizontalAdvectionShiftsLinearTemperatureField() {
        AtmosphereGridConfig config = testConfig().build();
        BoundaryLayerConfig boundary = calmBoundary().build();
        AtmosphereGrid grid = new AtmosphereGrid(config, boundary, -512.0D, -512.0D);
        GridBackground linear = new GridBackground() {

            private final StandardAtmosphericProfileFactory factory = new StandardAtmosphericProfileFactory();

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return new ClimateSample(10.0D + 0.01D * x, 0.5D, 0.5D, 64.0D, 0.0D, 1013.25D, 20.0D, 0.0D);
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
        grid.initialize(linear, 0.0D);
        double before = grid.surfaceTemperatureCelsius(0.0D, 0.0D);
        // Uniform 20 m/s eastward wind for 5 s shifts the field 100 m east, so f(0) -> f(-100) = before - 1 C.
        grid.advance(5.0D, 5.0D, 0.0D, linear, Collections.<GridStormInput>emptyList());
        double after = grid.surfaceTemperatureCelsius(0.0D, 0.0D);
        assertEquals(before - 1.0D, after, 0.2D);
        assertEquals(20.0D, grid.surfaceWindXMps(0.0D, 0.0D), 0.5D);
    }

    @Test
    public void snapshotRestoreRoundTripsStateAndFuture() {
        AtmosphereGridConfig config = testConfig().build();
        BoundaryLayerConfig boundary = calmBoundary().build();
        GridBackground background = constant(22.0D, 0.75D, 8.0D, 3.0D);
        AtmosphereGrid original = new AtmosphereGrid(config, boundary, -512.0D, -512.0D);
        original.initialize(background, 0.0D);
        original.advance(5.0D, 5.0D, 0.25D, background, Collections.<GridStormInput>emptyList());
        AtmosphereGrid.Snapshot snapshot = original.snapshot();

        AtmosphereGrid restored = new AtmosphereGrid(config, boundary, -512.0D, -512.0D);
        restored.restore(snapshot);
        assertEquals(original.timeSeconds(), restored.timeSeconds(), 0.0D);
        assertEquals(original.updateCount(), restored.updateCount());
        assertArrayEquals(snapshot.temperatureC, restored.snapshot().temperatureC, 0.0D);
        assertEquals(
            original.sampleColumn(0.0D, 0.0D).temperatureCelsius,
            restored.sampleColumn(0.0D, 0.0D).temperatureCelsius,
            1.0E-12D);

        original.advance(5.0D, 10.0D, 0.5D, background, Collections.<GridStormInput>emptyList());
        restored.advance(5.0D, 10.0D, 0.5D, background, Collections.<GridStormInput>emptyList());
        assertEquals(
            original.sampleColumn(40.0D, -30.0D).temperatureCelsius,
            restored.sampleColumn(40.0D, -30.0D).temperatureCelsius,
            1.0E-12D);
        assertEquals(
            original.sampleColumn(40.0D, -30.0D).windXMps,
            restored.sampleColumn(40.0D, -30.0D).windXMps,
            1.0E-12D);

        // Mismatched topology and non-finite snapshots are rejected.
        AtmosphereGrid otherTopology = new AtmosphereGrid(
            testConfig().widthCells(8)
                .build(),
            boundary,
            -512.0D,
            -512.0D);
        try {
            otherTopology.restore(snapshot);
            fail("expected topology mismatch");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        double[] bad = snapshot.temperatureC.clone();
        bad[0] = Double.NaN;
        AtmosphereGrid.Snapshot malformed = new AtmosphereGrid.Snapshot(
            snapshot.widthCells,
            snapshot.heightCells,
            snapshot.cellSizeMeters,
            snapshot.originX,
            snapshot.originZ,
            snapshot.initialized,
            snapshot.timeSeconds,
            snapshot.pendingSeconds,
            snapshot.updateCount,
            snapshot.feedbackStormCount,
            snapshot.feedbackMoistureSink,
            snapshot.feedbackCoolingC,
            snapshot.feedbackEvapReturn,
            snapshot.feedbackColdPoolAddedMeters,
            snapshot.feedbackWindPeakMps,
            bad,
            snapshot.humidity01,
            snapshot.pressurePerturbHpa,
            snapshot.windXMps,
            snapshot.windZMps,
            snapshot.verticalMps,
            snapshot.cloud01,
            snapshot.basePressureHpa,
            snapshot.elevationMeters,
            snapshot.normalizedTemperature,
            snapshot.pblDepthMeters,
            snapshot.coldPoolDepthMeters,
            snapshot.coldPoolStrength01,
            snapshot.frontogenesis01,
            snapshot.jetLift01,
            snapshot.frontLift01);
        try {
            restored.restore(malformed);
            fail("expected non-finite snapshot rejection");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        AtmosphereGrid.Snapshot badScalar = new AtmosphereGrid.Snapshot(
            snapshot.widthCells,
            snapshot.heightCells,
            snapshot.cellSizeMeters,
            snapshot.originX,
            snapshot.originZ,
            snapshot.initialized,
            snapshot.timeSeconds,
            Double.NaN,
            snapshot.updateCount,
            snapshot.feedbackStormCount,
            snapshot.feedbackMoistureSink,
            snapshot.feedbackCoolingC,
            snapshot.feedbackEvapReturn,
            snapshot.feedbackColdPoolAddedMeters,
            snapshot.feedbackWindPeakMps,
            snapshot.temperatureC,
            snapshot.humidity01,
            snapshot.pressurePerturbHpa,
            snapshot.windXMps,
            snapshot.windZMps,
            snapshot.verticalMps,
            snapshot.cloud01,
            snapshot.basePressureHpa,
            snapshot.elevationMeters,
            snapshot.normalizedTemperature,
            snapshot.pblDepthMeters,
            snapshot.coldPoolDepthMeters,
            snapshot.coldPoolStrength01,
            snapshot.frontogenesis01,
            snapshot.jetLift01,
            snapshot.frontLift01);
        try {
            restored.restore(badScalar);
            fail("expected invalid scalar snapshot rejection");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        AtmosphereGrid.Snapshot negativePending = new AtmosphereGrid.Snapshot(
            snapshot.widthCells,
            snapshot.heightCells,
            snapshot.cellSizeMeters,
            snapshot.originX,
            snapshot.originZ,
            snapshot.initialized,
            snapshot.timeSeconds,
            -5.0D,
            snapshot.updateCount,
            snapshot.feedbackStormCount,
            snapshot.feedbackMoistureSink,
            snapshot.feedbackCoolingC,
            snapshot.feedbackEvapReturn,
            snapshot.feedbackColdPoolAddedMeters,
            snapshot.feedbackWindPeakMps,
            snapshot.temperatureC,
            snapshot.humidity01,
            snapshot.pressurePerturbHpa,
            snapshot.windXMps,
            snapshot.windZMps,
            snapshot.verticalMps,
            snapshot.cloud01,
            snapshot.basePressureHpa,
            snapshot.elevationMeters,
            snapshot.normalizedTemperature,
            snapshot.pblDepthMeters,
            snapshot.coldPoolDepthMeters,
            snapshot.coldPoolStrength01,
            snapshot.frontogenesis01,
            snapshot.jetLift01,
            snapshot.frontLift01);
        try {
            restored.restore(negativePending);
            fail("expected negative pending snapshot rejection");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    @Test
    public void disabledGridHasNoRuntimeSideEffects() {
        AtmosphereGridConfig disabled = AtmosphereGridConfig.defaults();
        assertFalse(disabled.enabled);
        assertEquals(AtmosphereGridConfig.DEFAULT_WIDTH_CELLS, disabled.widthCells);
        assertEquals(AtmosphereGridConfig.DEFAULT_HEIGHT_CELLS, disabled.heightCells);
        // Explicit grid construction with disabled config remains deterministic and safe; runtime simply skips it.
        AtmosphereGrid grid = new AtmosphereGrid(disabled, BoundaryLayerConfig.defaults(), -2048.0D, -2048.0D);
        grid.initialize(constant(15.0D, 0.5D, 0.0D, 0.0D), 0.0D);
        assertTrue(grid.isInitialized());
        assertTrue(grid.contains(0.0D, 0.0D));
        assertFalse(grid.contains(9000.0D, 9000.0D));
    }
}
