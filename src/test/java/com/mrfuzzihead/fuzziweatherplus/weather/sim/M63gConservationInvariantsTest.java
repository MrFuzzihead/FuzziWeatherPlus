package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticDynamicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ConservationConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridBudgetLedger;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProperties;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceType;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.TerrainConfig;

/**
 * M6.3g conservation-ledger invariants. These verify the auditable grid-model budget bookkeeping and closure bounds,
 * not calibrated SI conservation or a conserving global circulation model.
 */
public class M63gConservationInvariantsTest {

    private static final GridSurfaceProvider COAST = new GridSurfaceProvider() {

        @Override
        public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds, ClimateSample sample) {
            if (x < 0.0D) return new GridSurfaceProperties(32.0D, SurfaceType.WATER, 0.0D);
            return new GridSurfaceProperties(64.0D + z * 0.02D, SurfaceType.VEGETATION, 0.7D);
        }
    };

    private static final long[] SEEDS = { 11L, 202L, 4242L, 987654321L };

    private static AtmosphericRuntime runtime(long seed, ConservationConfig conservation) {
        return AtmosphericRuntime
            .builder(
                seed,
                new ConstantClimateSource(0.75D, 0.85D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 4.0D, 3.0D, 14.0D),
                SimulationConfig.builder()
                    .autoSpawn(true)
                    .maxStorms(3)
                    .spawnIntervalSeconds(40.0D)
                    .initialSpawnDelaySeconds(0.0D)
                    .maxStepSeconds(0.05D)
                    .supercellDynamicsEnabled(true)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .gridConfig(
                AtmosphereGridConfig.builder()
                    .enabled(true)
                    .widthCells(8)
                    .heightCells(8)
                    .cellSizeMeters(128.0D)
                    .updateIntervalSeconds(5.0D)
                    .build())
            .surfaceConfig(
                SurfaceConfig.builder()
                    .enabled(true)
                    .latitudeDegrees(35.0D)
                    .fieldCapacity01(0.5D)
                    .build())
            .terrainConfig(
                TerrainConfig.builder()
                    .enabled(true)
                    .build())
            .microphysicsConfig(
                MicrophysicsConfig.builder()
                    .enabled(true)
                    .build())
            .synopticDynamicsConfig(
                SynopticDynamicsConfig.builder()
                    .enabled(true)
                    .build())
            .conservationConfig(conservation)
            .resolvedConvectionConfig(
                ResolvedConvectionConfig.builder()
                    .enabled(true)
                    .build())
            .stormFidelityConfig(
                StormFidelityConfig.builder()
                    .enabled(true)
                    .build())
            .climateRegimeConfig(
                ClimateRegimeConfig.builder()
                    .enabled(true)
                    .regimeRelaxationSeconds(300.0D)
                    .wetDryMemoryTauSeconds(1800.0D)
                    .build())
            .oceanMemoryConfig(
                OceanMemoryConfig.builder()
                    .enabled(true)
                    .sstRelaxPerHour(0.5D)
                    .recyclingGain(0.7D)
                    .recyclingDistanceMeters(512.0D)
                    .build())
            .hydrologyConfig(
                HydrologyConfig.builder()
                    .enabled(true)
                    .runoffFraction(0.8D)
                    .lateralTransportPerHour(1.0D)
                    .build())
            .surfaceProvider(COAST)
            .gridOrigin(-512.0D, -512.0D)
            .maxStepSeconds(1.0D)
            .build();
    }

    @Test
    public void budgetLedgerClosesAcrossSeedsAndStormActivity() {
        ConservationConfig conservation = ConservationConfig.builder()
            .enabled(true)
            .closureTolerance(1.0E-6D)
            .build();
        for (long seed : SEEDS) {
            AtmosphericRuntime runtime = runtime(seed, conservation);
            runtime.spawnMatureStorm(StormMode.SUPERCELL, 80.0D, 40.0D);
            runtime.advance(120.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
            runtime.flushGrid();
            GridBudgetLedger ledger = runtime.grid()
                .budgetLedger();
            assertTrue(ledger.enabled);
            assertTrue(ledger.initialized);
            assertTrue(
                "ledger closure error for seed " + seed
                    + " mass="
                    + ledger.massClosureError
                    + " moisture="
                    + ledger.moistureClosureError
                    + " thermal="
                    + ledger.thermalEnergyClosureError,
                ledger.isClosed(conservation));
            assertFiniteLedger(ledger);
            GridDiagnostics diagnostics = runtime.grid()
                .diagnostics();
            assertTrue(diagnostics.conservationEnabled);
            assertEquals(ledger.massClosureError, diagnostics.massClosureError, 0.0D);
            assertEquals(ledger.moistureClosureError, diagnostics.moistureClosureError, 0.0D);
            assertEquals(ledger.thermalEnergyClosureError, diagnostics.thermalEnergyClosureError, 0.0D);
            assertTrue(ledger.dryAirMass > 0.0D);
            assertTrue(ledger.moisture >= 0.0D);
            assertTrue(diagnostics.enabled && diagnostics.initialized);
            for (double v : new double[] { diagnostics.meanTemperatureC, diagnostics.meanHumidity,
                diagnostics.meanCloud01, diagnostics.meanSurfaceMoisture01, diagnostics.meanSnowDepthMeters,
                diagnostics.meanReflectivityDbz }) {
                assertTrue(Double.isFinite(v));
            }
        }
    }

    @Test
    public void ledgerClosureAndInventorySurviveSnapshotRestoreAndContinuingAdvance() {
        ConservationConfig conservation = ConservationConfig.builder()
            .enabled(true)
            .closureTolerance(1.0E-6D)
            .build();
        AtmosphericRuntime original = runtime(202L, conservation);
        original.spawnMatureStorm(StormMode.SQUALL_LINE, 50.0D, 20.0D);
        original.advance(60.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        original.flushGrid();
        AtmosphericSnapshot snapshot = original.snapshot();
        assertNotNull(snapshot.grid);
        assertNotNull(snapshot.grid.budgetLedger);
        assertTrue(snapshot.grid.budgetLedger.enabled);

        AtmosphericRuntime restored = runtime(202L, conservation);
        restored.restore(snapshot);
        restored.advance(90.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        restored.flushGrid();
        GridBudgetLedger restoredLedger = restored.grid()
            .budgetLedger();
        assertTrue(restoredLedger.isClosed(conservation));
        assertFiniteLedger(restoredLedger);
        assertTrue(restoredLedger.dryAirMass > 0.0D);
        assertEquals(original.timeSeconds() + 90.0D, restored.timeSeconds(), 1.0E-9D);

        // A direct continuation must match the restored continuation for deterministic budgets and storm state.
        AtmosphericRuntime reference = runtime(202L, conservation);
        reference.restore(snapshot);
        reference.advance(90.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        reference.flushGrid();
        GridBudgetLedger referenceLedger = reference.grid()
            .budgetLedger();
        assertEquals(referenceLedger.dryAirMass, restoredLedger.dryAirMass, 1.0E-9D);
        assertEquals(referenceLedger.moisture, restoredLedger.moisture, 1.0E-9D);
        assertEquals(referenceLedger.thermalEnergy, restoredLedger.thermalEnergy, 1.0E-9D);
        assertEquals(referenceLedger.maxAbsoluteClosureError(), restoredLedger.maxAbsoluteClosureError(), 1.0E-12D);
        assertEquals(
            reference.grid()
                .diagnostics().updateCount,
            restored.grid()
                .diagnostics().updateCount);
    }

    private static void assertFiniteLedger(GridBudgetLedger ledger) {
        for (double value : new double[] { ledger.dryAirMass, ledger.moisture, ledger.thermalEnergy,
            ledger.initialDryAirMass, ledger.initialMoisture, ledger.initialThermalEnergy, ledger.boundaryMassFlux,
            ledger.boundaryMoistureFlux, ledger.boundaryThermalEnergyFlux, ledger.surfaceMoistureFlux,
            ledger.surfaceThermalEnergyFlux, ledger.microphysicsMoistureSource, ledger.microphysicsThermalEnergySource,
            ledger.stormHandoffMoisture, ledger.stormHandoffThermalEnergy, ledger.synopticExchangeMoisture,
            ledger.synopticExchangeThermalEnergy, ledger.resolvedConvectionMoisture,
            ledger.resolvedConvectionThermalEnergy, ledger.numericalDissipationMass,
            ledger.numericalDissipationMoisture, ledger.numericalDissipationThermalEnergy, ledger.massClosureError,
            ledger.moistureClosureError, ledger.thermalEnergyClosureError }) {
            assertTrue("non-finite ledger value " + value, Double.isFinite(value));
        }
    }
}
