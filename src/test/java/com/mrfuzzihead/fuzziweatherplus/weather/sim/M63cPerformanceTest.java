package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;

/** Bounded performance guard for M6.3c storm fidelity, climatology and grid microphysics fidelity. */
public class M63cPerformanceTest {

    @Test(timeout = 30000L)
    public void fidelityClimatologyAndGridMicrophysicsStayInsideBoundedBudget() {
        SimulationConfig simConfig = SimulationConfig.builder()
            .autoSpawn(true)
            .maxStorms(12)
            .spawnIntervalSeconds(30.0D)
            .initialSpawnDelaySeconds(0.0D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .tornadoesEnabled(true)
            .tornadoMaxPerStorm(4)
            .build();
        StormFidelityConfig fidelity = StormFidelityConfig.builder()
            .enabled(true)
            .cyclicTornadogenesisEnabled(true)
            .maxCyclesPerSupercell(4)
            .tornadoFunnelSegments(7)
            .build();
        StormClimatologyConfig climatology = StormClimatologyConfig.builder()
            .enabled(true)
            .baseSpawnIntervalSeconds(30.0D)
            .seasonPeriodDays(30.0D)
            .regimePeriodDays(7.0D)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(
            77L,
            simConfig,
            new ConstantStormEnvironment(10.0D, 2.0D, 0.85D, 0.7D, 0.85D),
            ClimateTuning.Storm.defaults(),
            new ColdPoolField(),
            LightningConfig.defaults(),
            null,
            fidelity,
            climatology);
        long start = System.nanoTime();
        for (int i = 0; i < 180; i++) {
            simulation.tickSeconds(1.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        }
        long stormMs = (System.nanoTime() - start) / 1_000_000L;
        assertTrue("180 s fidelity/climatology simulation took " + stormMs + "ms", stormMs < 10_000L);
        assertTrue(
            simulation.climatologyStats()
                .spawnCount() > 0L);
        for (Storm storm : simulation.field()
            .storms()) {
            assertTrue(storm.anvil01() >= 0.0D && storm.anvil01() <= 1.0D);
            assertTrue(storm.outflow01() >= 0.0D && storm.outflow01() <= 1.0D);
            assertTrue(storm.coldPoolCoupling01() >= 0.0D && storm.coldPoolCoupling01() <= 1.0D);
            assertTrue(storm.precipitationEfficiency01() >= 0.0D && storm.precipitationEfficiency01() <= 1.0D);
            assertTrue(Double.isFinite(storm.hailSizeMm()) && storm.hailSizeMm() <= 200.0D);
        }

        AtmosphereGridConfig gridConfig = AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .build();
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .fidelityEnabled(true)
            .maxHailDiameterMm(80.0D)
            .build();
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(
                77L,
                new ConstantClimateSource(0.75D, 0.85D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D),
                simConfig)
            .mode(ClimateMode.SIMULATION)
            .gridConfig(gridConfig)
            .boundaryConfig(BoundaryLayerConfig.defaults())
            .microphysicsConfig(micro)
            .stormFidelityConfig(fidelity)
            .stormClimatologyConfig(climatology)
            .maxStepSeconds(1.0D)
            .build();
        runtime.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        runtime.spawnMatureStorm(StormMode.BOW_ECHO, 300.0D, 200.0D);
        long gridStart = System.nanoTime();
        runtime.advance(120.0D);
        runtime.flushGrid();
        long gridMs = (System.nanoTime() - gridStart) / 1_000_000L;
        assertTrue("120 s fidelity grid run took " + gridMs + "ms", gridMs < 15_000L);
        assertTrue(
            runtime.grid()
                .microphysicsConfig().fidelityEnabled);
        assertTrue(
            Double.isFinite(
                runtime.grid()
                    .maxHailMaxDiameterMm()));
        assertTrue(
            Double.isFinite(
                runtime.grid()
                    .maxAnvilIce01()));
        assertTrue(
            Double.isFinite(
                runtime.grid()
                    .maxOutflow01()));
        assertTrue(
            runtime.grid()
                .maxHailMaxDiameterMm() <= 200.0D);
        assertTrue(
            runtime.grid()
                .maxAnvilIce01() <= 1.0D);
        assertTrue(
            runtime.grid()
                .maxOutflow01() <= 1.0D);
    }
}
