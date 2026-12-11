package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AirMass;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassType;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPool;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.ConvectiveDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.SinusoidalWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;

public class AtmosphericRuntimeTest {

    private static final ClimateConfig CLIMATE = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);
    private static final SimulationConfig SIMULATION = SimulationConfig.builder()
        .autoSpawn(false)
        .build();

    @Test
    public void runtimeOwnsOneComposedEnvironment() {
        AtmosphericRuntime runtime = runtime(ClimateMode.SIMULATION, new SinusoidalWindSource());

        assertSame(
            runtime.coldPools(),
            runtime.simulation()
                .coldPools());
        assertNotNull(runtime.climate());
        assertNotNull(runtime.environment());
        assertNotNull(runtime.wind());
        assertNotNull(runtime.moisture());

        ClimateSample sample = runtime.sample(0.0D, 0.0D);
        assertTrue(Double.isFinite(sample.temperatureCelsius));
        assertTrue(Double.isFinite(sample.relativeHumidity));
        assertTrue(Double.isFinite(sample.pressureHpa));
        assertTrue(Double.isFinite(sample.windXMps));
        assertTrue(Double.isFinite(sample.windZMps));
    }

    @Test
    public void pressureSystemChangesBothPressureAndWind() {
        AtmosphericRuntime baseline = runtime(ClimateMode.SIMULATION, zeroWind());
        AtmosphericRuntime pressured = runtime(ClimateMode.SIMULATION, zeroWind());
        pressured.addPressureSystem(new PressureSystem(1L, PressureKind.HIGH, 0.0D, 0.0D, 500.0D, 20.0D, 0.0D, 0.0D));

        ClimateSample before = baseline.sample(100.0D, 0.0D);
        ClimateSample after = pressured.sample(100.0D, 0.0D);

        assertTrue(after.pressureHpa > before.pressureHpa);
        assertTrue(Math.abs(after.windXMps - before.windXMps) + Math.abs(after.windZMps - before.windZMps) > 0.1D);
    }

    @Test
    public void simpleModeKeepsTheBaselineWindAndAnomalyPath() {
        AtmosphericRuntime baseline = runtime(ClimateMode.SIMPLE, zeroWind());
        AtmosphericRuntime anomalous = runtime(ClimateMode.SIMPLE, zeroWind());
        anomalous.addPressureSystem(new PressureSystem(1L, PressureKind.HIGH, 0.0D, 0.0D, 500.0D, 20.0D, 0.0D, 0.0D));
        anomalous.addAirMass(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 0.0D, 0.0D, 500.0D, 0.0D, 0.0D));

        ClimateSample before = baseline.sample(100.0D, 0.0D);
        ClimateSample after = anomalous.sample(100.0D, 0.0D);

        assertEquals(before.temperatureCelsius, after.temperatureCelsius, 0.0D);
        assertEquals(before.relativeHumidity, after.relativeHumidity, 0.0D);
        assertEquals(before.pressureHpa, after.pressureHpa, 0.0D);
        assertEquals(before.windXMps, after.windXMps, 0.0D);
        assertEquals(before.windZMps, after.windZMps, 0.0D);
    }

    @Test
    public void frontMoistureAndFrontLiftReachTheComposedSample() {
        AtmosphericRuntime runtime = runtime(ClimateMode.SIMULATION, zeroWind());
        runtime.addFront(new Front(0.0D, 0.0D, 1.0D, 0.0D, 200.0D, 0.0D, -5.0D, 0.10D, 1.0D, 0.0D, 0.0D, 1.0D));

        ClimateSample atFront = runtime.sample(0.0D, 0.0D);
        ClimateSample farAway = runtime.sample(2000.0D, 2000.0D);

        assertTrue(atFront.lift01 > 0.0D);
        assertEquals(0.0D, farAway.lift01, 0.0D);
        assertTrue(
            runtime.environment()
                .frontLiftAt(0.0D, 0.0D, 0.0D) > 0.0D);

        runtime.advance(120.0D);
        assertTrue(
            runtime.moisture()
                .timeSeconds() >= 120.0D);
        assertTrue(
            runtime.moisture()
                .sample(0.0D, 0.0D)
                > runtime.moisture()
                    .sample(2000.0D, 2000.0D));
        assertTrue(
            runtime.moisture()
                .sample(0.0D, 0.0D) > 0.5D);
    }

    @Test
    public void convectiveDiagnosticsUseTheComposedProfile() {
        WindSource upper = new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 24.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return 4.0D;
            }
        };
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(7L, new ConstantClimateSource(0.9D, 0.85D, 64.0D), CLIMATE, SIMULATION)
            .baseWind(zeroWind())
            .upperWind(upper)
            .build();

        ConvectiveDiagnostics diagnostics = runtime.diagnosticsAt(0.0D, 0.0D);

        assertTrue(diagnostics.capeJPerKg > 0.0D);
        assertTrue(diagnostics.bulkShearMps > 1.0D);
        assertTrue(diagnostics.lclHeightMeters >= 64.0D);
        assertNotNull(
            runtime.environment()
                .preferredStormMode(0.0D, 0.0D, 0.0D));
    }

    @Test
    public void stormOutflowCreatesAGustFrontOnTheSharedRuntime() {
        AtmosphericRuntime runtime = runtime(ClimateMode.SIMULATION, zeroWind());
        Storm storm = runtime.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        ColdPool pool = runtime.coldPools()
            .get(storm.id());
        assertNotNull(pool);

        ClimateSample center = runtime.sample(0.0D, 0.0D);
        ClimateSample edge = runtime.sample(pool.radiusMeters(), 0.0D);

        assertTrue(edge.lift01 > center.lift01);
        assertTrue(Math.abs(edge.windXMps - center.windXMps) + Math.abs(edge.windZMps - center.windZMps) > 0.1D);
    }

    @Test
    public void coldFrontPassageChangesTheComposedSample() {
        AtmosphericRuntime runtime = runtime(ClimateMode.SIMULATION, zeroWind());
        runtime.addFront(new Front(-500.0D, 0.0D, 0.0D, 1.0D, 100.0D, 0.0D, -10.0D, 0.0D, 0.0D, 10.0D, 0.0D));

        ClimateSample before = runtime.sample(0.0D, 0.0D);
        runtime.advance(50.0D);
        ClimateSample after = runtime.sample(0.0D, 0.0D);

        assertTrue(after.temperatureCelsius < before.temperatureCelsius);
        assertEquals(
            0.0D,
            runtime.explicitFronts()
                .fronts()
                .get(0)
                .x(),
            1.0E-9D);
    }

    @Test
    public void convergingAirMassesCreateALocalFront() {
        AtmosphericRuntime runtime = runtime(ClimateMode.SIMULATION, zeroWind());
        runtime.addAirMass(new AirMass(1L, AirMassType.POLAR_CONTINENTAL, -500.0D, 0.0D, 450.0D, 2.0D, 0.0D));
        runtime.addAirMass(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 500.0D, 0.0D, 450.0D, -2.0D, 0.0D));

        runtime.advance(100.0D);

        assertTrue(
            !runtime.derivedFronts()
                .fronts()
                .isEmpty());
        assertTrue(runtime.sample(0.0D, 0.0D).lift01 > 0.0D);
    }

    @Test
    public void multiHourRunsAreDeterministic() {
        AtmosphericRuntime first = runtime(ClimateMode.SIMULATION, zeroWind());
        AtmosphericRuntime second = runtime(ClimateMode.SIMULATION, zeroWind());
        for (AtmosphericRuntime runtime : new AtmosphericRuntime[] { first, second }) {
            runtime.addAirMass(new AirMass(1L, AirMassType.POLAR_CONTINENTAL, -400.0D, 0.0D, 500.0D, 1.0D, 0.0D));
            runtime.addAirMass(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 400.0D, 0.0D, 500.0D, 1.0D, 0.0D));
            runtime.addPressureSystem(
                new PressureSystem(1L, PressureKind.LOW, 100.0D, 100.0D, 700.0D, -12.0D, 0.5D, 0.0D));
            runtime.spawnMatureStorm(StormMode.SINGLE_CELL, 200.0D, 0.0D);
        }

        first.advance(3600.0D);
        second.advance(3600.0D);

        ClimateSample firstSample = first.sample(150.0D, 50.0D);
        ClimateSample secondSample = second.sample(150.0D, 50.0D);
        assertEquals(firstSample.temperatureCelsius, secondSample.temperatureCelsius, 0.0D);
        assertEquals(firstSample.relativeHumidity, secondSample.relativeHumidity, 0.0D);
        assertEquals(firstSample.pressureHpa, secondSample.pressureHpa, 0.0D);
        assertEquals(firstSample.windXMps, secondSample.windXMps, 0.0D);
        assertEquals(firstSample.windZMps, secondSample.windZMps, 0.0D);
        assertEquals(
            first.simulation()
                .timeSeconds(),
            second.simulation()
                .timeSeconds(),
            0.0D);
        assertEquals(
            first.simulation()
                .field()
                .size(),
            second.simulation()
                .field()
                .size());
    }

    @Test
    public void synopticSnapshotRestoresDeterministicFuture() {
        AtmosphericRuntime original = runtime(ClimateMode.SIMULATION, zeroWind());
        AtmosphericRuntime restored = runtime(ClimateMode.SIMULATION, zeroWind());
        for (AtmosphericRuntime runtime : new AtmosphericRuntime[] { original, restored }) {
            runtime.addAirMass(new AirMass(1L, AirMassType.POLAR_CONTINENTAL, -400.0D, 0.0D, 500.0D, 2.0D, 0.0D));
            runtime.addAirMass(new AirMass(2L, AirMassType.TROPICAL_MARITIME, 400.0D, 0.0D, 500.0D, -2.0D, 0.0D));
            runtime.addFront(new Front(-100.0D, 0.0D, 0.0D, 1.0D, 100.0D, 0.0D, -4.0D, 0.0D, 0.0D, 2.0D, 0.0D));
            runtime.addPressureSystem(new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 500.0D, -10.0D, 0.5D, 0.0D));
            runtime.spawnMatureStorm(StormMode.SINGLE_CELL, 200.0D, 0.0D);
        }

        original.advance(600.0D);
        AtmosphericSnapshot snapshot = original.snapshot();
        restored.restore(snapshot);
        original.advance(600.0D);
        restored.advance(600.0D);

        ClimateSample expected = original.sample(150.0D, 50.0D);
        ClimateSample actual = restored.sample(150.0D, 50.0D);
        assertEquals(expected.temperatureCelsius, actual.temperatureCelsius, 0.0D);
        assertEquals(expected.relativeHumidity, actual.relativeHumidity, 0.0D);
        assertEquals(expected.pressureHpa, actual.pressureHpa, 0.0D);
        assertEquals(expected.windXMps, actual.windXMps, 0.0D);
        assertEquals(expected.windZMps, actual.windZMps, 0.0D);
        assertEquals(original.timeSeconds(), restored.timeSeconds(), 0.0D);
        assertEquals(
            original.moisture()
                .timeSeconds(),
            restored.moisture()
                .timeSeconds(),
            0.0D);
        assertEquals(
            original.simulation()
                .field()
                .size(),
            restored.simulation()
                .field()
                .size());
        assertEquals(
            original.explicitFronts()
                .fronts()
                .size(),
            restored.explicitFronts()
                .fronts()
                .size());
    }

    @Test
    public void unknownMoistureSourceWithDefaultGridStaysBounded() {
        AtmosphericRuntime runtime = runtime(ClimateMode.SIMULATION, new SinusoidalWindSource());

        runtime.advance(600.0D);

        double humidity = runtime.sample(0.0D, 0.0D).relativeHumidity;
        assertFalse(Double.isNaN(humidity));
        assertTrue(humidity >= 0.0D && humidity <= 1.0D);
    }

    private static AtmosphericRuntime runtime(ClimateMode mode, WindSource baseWind) {
        return AtmosphericRuntime.builder(42L, new ConstantClimateSource(0.5D, 0.5D, 64.0D), CLIMATE, SIMULATION)
            .mode(mode)
            .baseWind(baseWind)
            .upperWind(null)
            .build();
    }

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
}
