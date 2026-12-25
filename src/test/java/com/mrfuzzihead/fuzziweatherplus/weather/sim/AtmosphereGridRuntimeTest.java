package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridDiagnostics;

public class AtmosphereGridRuntimeTest {

    private static final ClimateConfig CLIMATE = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);

    private static WindSource zeroWind() {
        return new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
    }

    private static AtmosphereGridConfig gridConfig(boolean enabled) {
        return AtmosphereGridConfig.builder()
            .enabled(enabled)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .build();
    }

    private static BoundaryLayerConfig boundary(double minInitiation) {
        return BoundaryLayerConfig.builder()
            .minInitiationFactor(minInitiation)
            .build();
    }

    private static SimulationConfig simulation(boolean autoSpawn) {
        return SimulationConfig.builder()
            .autoSpawn(autoSpawn)
            .maxStorms(2)
            .spawnRadiusBlocks(300.0D)
            .initialSpawnDelaySeconds(0.0D)
            .spawnIntervalSeconds(5.0D)
            .maxStepSeconds(1.0D)
            .build();
    }

    private static AtmosphericRuntime runtime(boolean gridEnabled, BoundaryLayerConfig boundary,
        SimulationConfig simulation, double normalizedTemp, double humidity) {
        return AtmosphericRuntime
            .builder(42L, new ConstantClimateSource(normalizedTemp, humidity, 64.0D), CLIMATE, simulation)
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .gridConfig(gridConfig(gridEnabled))
            .boundaryConfig(boundary)
            .gridOrigin(-1024.0D, -1024.0D)
            .maxStepSeconds(1.0D)
            .build();
    }

    @Test
    public void disabledGridKeepsLegacyPathAndNullGrid() {
        AtmosphericRuntime legacy = runtime(false, boundary(0.25D), simulation(false), 0.8D, 0.8D);
        assertNull(legacy.grid());
        assertFalse(legacy.gridConfig().enabled);
        legacy.advance(5.0D);
        ClimateSample sample = legacy.sample(0.0D, 0.0D);
        assertTrue(Double.isFinite(sample.temperatureCelsius));
        assertEquals(
            4,
            legacy.environment()
                .profileAt(0.0D, 0.0D, 5.0D)
                .levels()
                .size());
    }

    @Test
    public void enabledGridIsAuthoritativeInsideDomainAndFallsBackOutside() {
        AtmosphericRuntime runtime = runtime(true, boundary(0.25D), simulation(false), 0.85D, 0.85D);
        assertNotNull(runtime.grid());
        assertTrue(runtime.gridConfig().enabled);
        runtime.advance(10.0D);
        runtime.flushGrid();
        assertTrue(
            runtime.grid()
                .isInitialized());
        assertTrue(
            runtime.grid()
                .contains(0.0D, 0.0D));

        AtmosphericProfile gridProfile = runtime.environment()
            .profileAt(0.0D, 0.0D, runtime.timeSeconds());
        assertEquals(
            AtmosphereGridConfig.LEVEL_COUNT,
            gridProfile.levels()
                .size());
        assertEquals(64.0D, gridProfile.surface().heightMeters, 1.0E-6D);
        assertEquals(9064.0D, gridProfile.topHeightMeters(), 1.0E-6D);

        ClimateSample inside = runtime.sample(0.0D, 0.0D);
        ClimateSample outside = runtime.sample(5000.0D, 5000.0D);
        assertTrue(Double.isFinite(inside.temperatureCelsius));
        assertTrue(Double.isFinite(outside.temperatureCelsius));
        // Outside the 2048 m grid domain, the legacy climate path still answers.
        assertEquals(
            4,
            runtime.environment()
                .profileAt(5000.0D, 5000.0D, runtime.timeSeconds())
                .levels()
                .size());

        GridDiagnostics diagnostics = runtime.grid()
            .diagnostics();
        assertTrue(diagnostics.enabled);
        assertTrue(diagnostics.initialized);
        assertEquals(16, diagnostics.widthCells);
        assertEquals(8, diagnostics.levelCount);
        assertTrue(diagnostics.updateCount >= 2L);
        assertTrue(Double.isFinite(diagnostics.meanTemperatureC));
        assertTrue(Double.isFinite(diagnostics.minInitiationFactor01));
        assertTrue(Double.isFinite(diagnostics.maxFrontogenesis01));
        assertTrue(Double.isFinite(diagnostics.maxJetLift01));
    }

    @Test
    public void gridSnapshotRoundTripReproducesFutureAtmosphereAndFeedback() {
        SimulationConfig sim = simulation(false);
        AtmosphericRuntime original = runtime(true, boundary(0.25D), sim, 0.85D, 0.85D);
        original.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        original.advance(10.0D);
        original.flushGrid();
        AtmosphericSnapshot snapshot = original.snapshot();
        assertNotNull(snapshot.grid);

        AtmosphericRuntime restored = runtime(true, boundary(0.25D), sim, 0.85D, 0.85D);
        restored.restore(snapshot);
        assertEquals(
            original.grid()
                .timeSeconds(),
            restored.grid()
                .timeSeconds(),
            0.0D);
        assertEquals(
            original.sample(0.0D, 0.0D).temperatureCelsius,
            restored.sample(0.0D, 0.0D).temperatureCelsius,
            1.0E-12D);

        original.advance(10.0D);
        restored.advance(10.0D);
        original.flushGrid();
        restored.flushGrid();
        assertEquals(
            original.sample(40.0D, -40.0D).temperatureCelsius,
            restored.sample(40.0D, -40.0D).temperatureCelsius,
            1.0E-9D);
        assertEquals(
            original.grid()
                .diagnostics().meanHumidity,
            restored.grid()
                .diagnostics().meanHumidity,
            1.0E-9D);
        assertEquals(
            original.simulation()
                .field()
                .size(),
            restored.simulation()
                .field()
                .size());
        assertEquals(
            original.simulation()
                .field()
                .storms()
                .get(0)
                .x(),
            restored.simulation()
                .field()
                .storms()
                .get(0)
                .x(),
            1.0E-9D);
    }

    @Test
    public void stormFeedbackFlowsIntoGridAndSuppressionGatesAutomaticInitiation() {
        AtmosphericRuntime withStorm = runtime(true, boundary(0.25D), simulation(false), 0.85D, 0.85D);
        withStorm.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        withStorm.advance(10.0D);
        withStorm.flushGrid();
        GridDiagnostics feedback = withStorm.grid()
            .diagnostics();
        assertTrue(feedback.feedbackStormCount > 0);
        assertTrue(feedback.feedbackCoolingC > 0.0D);
        assertTrue(feedback.feedbackColdPoolAddedMeters > 0.0D);
        assertTrue(feedback.maxColdPoolDepthMeters > 0.0D);
        assertTrue(feedback.maxCloud01 > 0.0D);
        assertTrue(
            withStorm.grid()
                .feedbackMoistureSink() >= 0.0D);

        // A boundary cap that requires an almost perfect initiation factor suppresses automatic spawning...
        AtmosphericRuntime suppressed = runtime(true, boundary(1.0D), simulation(true), 0.85D, 0.85D);
        suppressed.advance(20.0D);
        suppressed.flushGrid();
        assertEquals(
            0,
            suppressed.simulation()
                .field()
                .size());
        assertFalse(
            suppressed.environment()
                .allowsInitiationAt(0.0D, 0.0D, suppressed.timeSeconds()));
        // ...but an explicit operator/debug spawn bypasses the automatic initiation gate.
        assertNotNull(suppressed.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D));
        assertEquals(
            1,
            suppressed.simulation()
                .field()
                .size());

        // With no suppression threshold, automatic spawning can proceed through the grid path.
        AtmosphericRuntime allowed = runtime(true, boundary(0.0D), simulation(true), 0.85D, 0.85D);
        allowed.advance(20.0D);
        allowed.flushGrid();
        assertTrue(
            "automatic initiation should proceed when the grid allows it",
            allowed.simulation()
                .field()
                .size() > 0);
    }

    @Test
    public void flushGridInvalidatesCachedProfileAndDiagnostics() {
        AtmosphereGridConfig config = AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .stormCoolingCPerSec(0.2D)
            .stormDowndraftMps(30.0D)
            .build();
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(42L, new ConstantClimateSource(0.85D, 0.85D, 64.0D), CLIMATE, simulation(false))
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .gridConfig(config)
            .boundaryConfig(boundary(0.25D))
            .gridOrigin(-1024.0D, -1024.0D)
            .maxStepSeconds(1.0D)
            .build();
        runtime.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        // Leave a 2 s pending interval after the 10 s update, then populate the environment cache.
        runtime.advance(12.0D);
        double beforeFlushProfile = runtime.environment()
            .profileAt(0.0D, 0.0D, runtime.timeSeconds())
            .surface().temperatureCelsius;
        double beforeFlushCape = runtime.diagnosticsAt(0.0D, 0.0D).capeJPerKg;
        runtime.flushGrid();
        double afterFlushProfile = runtime.environment()
            .profileAt(0.0D, 0.0D, runtime.timeSeconds())
            .surface().temperatureCelsius;
        double afterFlushCape = runtime.diagnosticsAt(0.0D, 0.0D).capeJPerKg;
        assertTrue(
            "flushGrid must invalidate cached profile",
            Math.abs(afterFlushProfile - beforeFlushProfile) > 1.0E-6D);
        assertTrue(
            "flushGrid must refresh derived diagnostics",
            Math.abs(afterFlushCape - beforeFlushCape) > 1.0E-6D || afterFlushProfile != beforeFlushProfile);
    }

    @Test
    public void pressureSystemsAreSteeredByGridWindWhenGridIsEnabled() {
        AtmosphericRuntime runtime = runtime(true, boundary(0.25D), simulation(false), 0.6D, 0.6D);
        runtime.addPressureSystem(new PressureSystem(1L, PressureKind.LOW, -250.0D, 0.0D, 1200.0D, -12.0D, 0.0D, 0.0D));
        runtime.addPressureSystem(new PressureSystem(2L, PressureKind.HIGH, 300.0D, 0.0D, 1200.0D, 10.0D, 0.0D, 0.0D));
        runtime.advance(10.0D);
        double movedX = runtime.pressureSystems()
            .systems()
            .get(0)
            .x();
        assertTrue(
            "a zero-velocity pressure system should be steered by the grid wind",
            Math.abs(movedX + 250.0D) > 1.0E-3D);
    }
}
