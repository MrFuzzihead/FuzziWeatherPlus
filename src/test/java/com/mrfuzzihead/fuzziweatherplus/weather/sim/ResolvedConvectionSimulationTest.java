package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ConservationConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridBudgetLedger;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionConfig;

public class ResolvedConvectionSimulationTest {

    private static final ClimateConfig CLIMATE = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);

    private static WindSource convergingWind() {
        return new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return -0.06D * x;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return -0.06D * z;
            }
        };
    }

    private static AtmosphereGridConfig gridConfig() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .diffusionM2PerSec(0.0D)
            .frontogenesisGain(1.0D)
            .frontLiftGain(1.0D)
            .jetLiftGain(1.0D)
            .jetVerticalMps(2.0D)
            .thermalWindCoupling(0.0D)
            .stormCoolingCPerSec(0.0D)
            .stormDowndraftMps(0.0D)
            .build();
    }

    private static BoundaryLayerConfig boundary() {
        return BoundaryLayerConfig.builder()
            .heatingCPerHour(0.0D)
            .coolingCPerHour(0.0D)
            .moistureFluxPerHour(0.0D)
            .frictionPerHour(0.0D)
            .mixingPerHour(0.0D)
            .minInitiationFactor(0.2D)
            .build();
    }

    private static ResolvedConvectionConfig resolvedConfig(boolean enabled) {
        return ResolvedConvectionConfig.builder()
            .enabled(enabled)
            .minCapeJPerKg(300.0D)
            .maxCinJPerKg(400.0D)
            .minConvergence01(0.05D)
            .minMoistureFluxConvergence01(0.05D)
            .minMoisture01(0.5D)
            .minLift01(0.02D)
            .minScore01(0.20D)
            .evaluationIntervalSeconds(1.0D)
            .maxCandidatesPerEvaluation(8)
            .maxTriggersPerStep(2)
            .cooldownSeconds(60.0D)
            .consumeMoisture01(0.08D)
            .consumeEnergyC(0.4D)
            .build();
    }

    private static SimulationConfig simulation() {
        return SimulationConfig.builder()
            .autoSpawn(true)
            .maxStorms(4)
            .initialSpawnDelaySeconds(0.0D)
            .spawnIntervalSeconds(1.0D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .build();
    }

    private static AtmosphericRuntime runtime(boolean resolvedEnabled) {
        return AtmosphericRuntime.builder(77L, new ConstantClimateSource(0.80D, 0.84D, 64.0D), CLIMATE, simulation())
            .mode(ClimateMode.SIMULATION)
            .baseWind(convergingWind())
            .upperWind(convergingWind())
            .gridConfig(gridConfig())
            .boundaryConfig(boundary())
            .conservationConfig(
                ConservationConfig.builder()
                    .enabled(true)
                    .closureTolerance(1.0E-4D)
                    .build())
            .resolvedConvectionConfig(resolvedConfig(resolvedEnabled))
            .gridOrigin(-1024.0D, -1024.0D)
            .maxStepSeconds(1.0D)
            .build();
    }

    @Test
    public void resolvedInitiationEmergesFromGridCellsConsumesBudgetAndIsDeterministic() {
        AtmosphericRuntime first = runtime(true);
        WeatherObserver observer = new WeatherObserver(0.0D, 0.0D);
        for (int i = 0; i < 12; i++) {
            first.advance(1.0D, Collections.singletonList(observer));
        }
        assertTrue(
            "resolved unstable convergent cells should spawn storms",
            first.simulation()
                .field()
                .size() > 0);
        assertTrue(
            first.grid()
                .resolvedConvectionCandidateCount() > 0);
        assertTrue(
            first.grid()
                .resolvedConvectionTriggerCount() > 0);
        assertTrue(
            first.grid()
                .resolvedConvectionConsumedMoisture() > 0.0D);
        assertTrue(
            first.grid()
                .resolvedConvectionConsumedEnergyC() > 0.0D);
        GridBudgetLedger ledger = first.grid()
            .budgetLedger();
        assertTrue("resolved initiation must debit the moisture ledger", ledger.resolvedConvectionMoisture < 0.0D);
        assertTrue(
            "resolved initiation thermal handoff should be in the ledger",
            ledger.resolvedConvectionThermalEnergy < 0.0D);
        assertTrue(
            ledger.isClosed(
                first.grid()
                    .conservationConfig()));
        assertEquals(
            1,
            first.grid()
                .resolvedConvectionTriggerCount() > 0 ? 1 : 0);
        boolean resolvedEvent = false;
        for (SimulationEvent event : first.simulation()
            .events()) {
            if (event.detail != null && event.detail.contains("resolved")) resolvedEvent = true;
        }
        assertTrue("resolved spawn event should record diagnostics", resolvedEvent);

        AtmosphericRuntime second = runtime(true);
        for (int i = 0; i < 12; i++) {
            second.advance(1.0D, Collections.singletonList(observer));
        }
        assertEquals(
            first.simulation()
                .field()
                .size(),
            second.simulation()
                .field()
                .size());
        assertEquals(
            first.grid()
                .resolvedConvectionTriggerCount(),
            second.grid()
                .resolvedConvectionTriggerCount());
        assertEquals(
            first.grid()
                .resolvedConvectionConsumedMoisture(),
            second.grid()
                .resolvedConvectionConsumedMoisture(),
            1.0E-12D);
        assertEquals(
            first.grid()
                .resolvedConvectionConsumedEnergyC(),
            second.grid()
                .resolvedConvectionConsumedEnergyC(),
            1.0E-12D);
    }

    @Test
    public void disabledResolvedConvectionKeepsLegacyTimerSpawningWithoutGridHandoff() {
        AtmosphericRuntime runtime = runtime(false);
        WeatherObserver observer = new WeatherObserver(0.0D, 0.0D);
        for (int i = 0; i < 12; i++) {
            runtime.advance(1.0D, Collections.singletonList(observer));
        }
        assertFalse(
            runtime.environment()
                .resolvedConvectionInitiationEnabled());
        assertEquals(
            0,
            runtime.grid()
                .resolvedConvectionTriggerCount());
        assertEquals(
            0.0D,
            runtime.grid()
                .resolvedConvectionConsumedMoisture(),
            0.0D);
        assertEquals(
            0.0D,
            runtime.grid()
                .budgetLedger().resolvedConvectionMoisture,
            0.0D);
        assertTrue(
            runtime.grid()
                .budgetLedger()
                .isClosed(
                    runtime.grid()
                        .conservationConfig()));
        for (SimulationEvent event : runtime.simulation()
            .events()) {
            if (event.type == SimulationEvent.Type.SPAWNED && event.detail != null) {
                assertFalse("legacy timer spawn details must not say resolved", event.detail.contains("resolved"));
            }
        }
    }
}
