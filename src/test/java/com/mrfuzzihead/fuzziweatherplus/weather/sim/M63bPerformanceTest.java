package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.FrontKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticDynamicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ConservationConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionConfig;

/** Bounded performance guard for M6.3b coupled dynamics + conservative ledger + resolved convection. */
public class M63bPerformanceTest {

    private static WindSource convergingWind() {
        return new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return -0.04D * x;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return -0.04D * z;
            }
        };
    }

    @Test(timeout = 30000L)
    public void coupledConservativeResolvedGridStaysInsideBoundedBudget() {
        AtmosphereGridConfig gridConfig = AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(32)
            .heightCells(32)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .build();
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(
                99L,
                new ConstantClimateSource(0.78D, 0.82D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStorms(12)
                    .maxStepSeconds(1.0D)
                    .supercellDynamicsEnabled(true)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(convergingWind())
            .upperWind(convergingWind())
            .gridConfig(gridConfig)
            .boundaryConfig(BoundaryLayerConfig.defaults())
            .synopticDynamicsConfig(
                SynopticDynamicsConfig.builder()
                    .enabled(true)
                    .pressureTendencyHpaPerSecond(0.02D)
                    .cycloneGrowthGainPerSecond(0.004D)
                    .occlusionGainPerSecond(0.002D)
                    .build())
            .conservationConfig(
                ConservationConfig.builder()
                    .enabled(true)
                    .closureTolerance(1.0E-4D)
                    .build())
            .resolvedConvectionConfig(
                ResolvedConvectionConfig.builder()
                    .enabled(true)
                    .minCapeJPerKg(300.0D)
                    .maxCinJPerKg(400.0D)
                    .minConvergence01(0.05D)
                    .minMoistureFluxConvergence01(0.05D)
                    .minLift01(0.02D)
                    .minScore01(0.20D)
                    .evaluationIntervalSeconds(5.0D)
                    .build())
            .gridOrigin(-2048.0D, -2048.0D)
            .maxStepSeconds(1.0D)
            .build();
        runtime.addPressureSystem(new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 2200.0D, -14.0D, 0.0D, 0.0D));
        runtime
            .addPressureSystem(new PressureSystem(2L, PressureKind.HIGH, -800.0D, -500.0D, 1800.0D, 8.0D, 0.0D, 0.0D));
        runtime.addFront(
            new Front(
                -100.0D,
                80.0D,
                1.0D,
                0.0D,
                1800.0D,
                4.0D,
                -7.0D,
                0.15D,
                4.0D,
                -8.0D,
                -0.4D,
                0.80D,
                0.0D,
                60000.0D,
                FrontKind.COLD,
                12000.0D));
        for (int i = 0; i < 6; i++) {
            runtime.spawnMatureStorm(StormMode.SINGLE_CELL, -1200.0D + i * 400.0D, (i % 2 == 0 ? 300.0D : -300.0D));
        }
        long start = System.nanoTime();
        runtime.advance(300.0D);
        runtime.flushGrid();
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        assertTrue(
            runtime.grid()
                .diagnostics().updateCount >= 60L);
        assertTrue("300 s coupled grid run took " + elapsedMs + "ms", elapsedMs < 15_000L);
        assertTrue(
            runtime.grid()
                .budgetLedger()
                .isClosed(
                    runtime.grid()
                        .conservationConfig()));
        assertTrue(
            runtime.baroclinicModel()
                .waveCount() >= 2);
        assertTrue(
            runtime.grid()
                .resolvedConvectionCandidateCount() >= 0);
        assertTrue(Double.isFinite(runtime.sample(0.0D, 0.0D).temperatureCelsius));
        assertTrue(
            Double.isFinite(
                runtime.grid()
                    .budgetLedger()
                    .maxAbsoluteClosureError()));
    }
}
