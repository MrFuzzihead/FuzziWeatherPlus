package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;

public class ConservationBudgetTest {

    private static AtmosphereGridConfig gridConfig() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(64.0D)
            .updateIntervalSeconds(5.0D)
            .maxAdvectionSubsteps(8)
            .diffusionM2PerSec(0.0D)
            .frontogenesisGain(0.0D)
            .frontLiftGain(0.0D)
            .jetLiftGain(0.0D)
            .jetVerticalMps(0.0D)
            .thermalWindCoupling(0.0D)
            .pressureSteering(0.0D)
            .stormCoolingCPerSec(0.0D)
            .stormDowndraftMps(0.0D)
            .recoverySeconds(86400.0D)
            .build();
    }

    private static BoundaryLayerConfig calmBoundary() {
        return BoundaryLayerConfig.builder()
            .heatingCPerHour(0.0D)
            .coolingCPerHour(0.0D)
            .moistureFluxPerHour(0.0D)
            .frictionPerHour(0.0D)
            .mixingPerHour(0.0D)
            .build();
    }

    private static GridBackground background(final double windScale, final double gradient) {
        final StandardAtmosphericProfileFactory factory = new StandardAtmosphericProfileFactory();
        return new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                double windX = windScale * (20.0D + (gradient != 0.0D ? 0.004D * x : 0.0D));
                double temperature = 18.0D + gradient * 0.01D * x;
                double humidity = 0.65D + gradient * 0.04D * x;
                humidity = Math.max(0.05D, Math.min(0.95D, humidity));
                return new ClimateSample(temperature, 0.5D, humidity, 64.0D, 0.0D, 1013.25D, windX, 0.0D);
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
    }

    @Test
    public void disabledConservationPreservesLegacyGridBehaviorAndEmptyLedger() {
        AtmosphereGrid grid = new AtmosphereGrid(gridConfig(), calmBoundary(), -512.0D, -512.0D);
        GridBackground bg = background(1.0D, 1.0D);
        grid.initialize(bg, 0.0D);
        grid.advance(5.0D, 5.0D, 0.25D, bg, Collections.<GridStormInput>emptyList());
        GridBudgetLedger ledger = grid.budgetLedger();
        assertFalse(grid.conservationConfig().enabled);
        assertFalse(ledger.enabled);
        assertTrue(ledger.isClosed(grid.conservationConfig()));
        assertEquals(0.0D, ledger.massClosureError, 0.0D);
    }

    @Test
    public void closedNoFluxConservativeTransportClosesMassMoistureAndThermalLedger() {
        ConservationConfig conservation = ConservationConfig.builder()
            .enabled(true)
            .build();
        AtmosphereGrid grid = new AtmosphereGrid(
            gridConfig(),
            calmBoundary(),
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            MicrophysicsConfig.defaults(),
            conservation,
            ResolvedConvectionConfig.defaults(),
            -512.0D,
            -512.0D);
        GridBackground bg = background(0.0D, 1.0D);
        grid.initialize(bg, 0.0D);
        GridBudgetLedger initial = grid.budgetLedger();
        assertTrue(initial.enabled);
        assertTrue(initial.initialized);
        assertTrue(initial.dryAirMass > 0.0D);
        grid.advance(5.0D, 5.0D, 0.25D, bg, Collections.<GridStormInput>emptyList());
        GridBudgetLedger ledger = grid.budgetLedger();
        assertTrue(ledger.enabled);
        assertEquals(0.0D, ledger.boundaryMassFlux, 1.0E-12D);
        assertEquals(0.0D, ledger.boundaryMoistureFlux, 1.0E-12D);
        assertEquals(0.0D, ledger.boundaryThermalEnergyFlux, 1.0E-12D);
        assertEquals(initial.dryAirMass, ledger.dryAirMass, 1.0E-9D);
        assertTrue(
            "closed no-flux ledger closure error should be tiny",
            Math.abs(ledger.massClosureError) < 1.0E-6D && Math.abs(ledger.moistureClosureError) < 1.0E-6D
                && Math.abs(ledger.thermalEnergyClosureError) < 1.0E-6D);
        assertTrue(ledger.isClosed(conservation));
    }

    @Test
    public void openBoundaryConservativeTransportAccountsExplicitBoundaryFluxAndCloses() {
        ConservationConfig conservation = ConservationConfig.builder()
            .enabled(true)
            .closureTolerance(1.0E-5D)
            .build();
        AtmosphereGrid grid = new AtmosphereGrid(
            gridConfig(),
            calmBoundary(),
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            MicrophysicsConfig.defaults(),
            conservation,
            ResolvedConvectionConfig.defaults(),
            -512.0D,
            -512.0D);
        GridBackground bg = background(1.0D, 1.0D);
        grid.initialize(bg, 0.0D);
        for (int i = 0; i < 3; i++) {
            grid.advance(5.0D, 5.0D * (i + 1), 0.25D, bg, Collections.<GridStormInput>emptyList());
        }
        GridBudgetLedger ledger = grid.budgetLedger();
        assertTrue(ledger.enabled);
        assertTrue(
            "open boundary should record nonzero mass boundary flux",
            Math.abs(ledger.boundaryMassFlux) > 1.0E-9D);
        assertTrue(
            "open boundary should record nonzero moisture boundary flux",
            Math.abs(ledger.boundaryMoistureFlux) > 1.0E-9D);
        assertTrue(
            "open boundary should record nonzero thermal boundary flux",
            Math.abs(ledger.boundaryThermalEnergyFlux) > 1.0E-9D);
        assertTrue(
            "open-boundary closure error should stay within documented tolerance values=" + ledgerValues(ledger),
            Math.abs(ledger.massClosureError) < 1.0E-5D && Math.abs(ledger.moistureClosureError) < 1.0E-5D
                && Math.abs(ledger.thermalEnergyClosureError) < 1.0E-5D);
        assertTrue(ledger.isClosed(conservation));
    }

    @Test
    public void snapshotRestorePreservesLedgerAndFutureTransportDeterminism() {
        ConservationConfig conservation = ConservationConfig.builder()
            .enabled(true)
            .closureTolerance(1.0E-5D)
            .build();
        AtmosphereGridConfig config = gridConfig();
        BoundaryLayerConfig boundary = calmBoundary();
        GridBackground bg = background(1.0D, 1.0D);
        AtmosphereGrid original = new AtmosphereGrid(
            config,
            boundary,
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            MicrophysicsConfig.defaults(),
            conservation,
            ResolvedConvectionConfig.defaults(),
            -512.0D,
            -512.0D);
        original.initialize(bg, 0.0D);
        original.advance(5.0D, 5.0D, 0.25D, bg, Collections.<GridStormInput>emptyList());
        AtmosphereGrid.Snapshot snapshot = original.snapshot();
        AtmosphereGrid restored = new AtmosphereGrid(
            config,
            boundary,
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            MicrophysicsConfig.defaults(),
            conservation,
            ResolvedConvectionConfig.defaults(),
            -512.0D,
            -512.0D);
        restored.restore(snapshot);
        GridBudgetLedger restoredLedger = restored.budgetLedger();
        assertEquals(original.budgetLedger().boundaryMassFlux, restoredLedger.boundaryMassFlux, 1.0E-12D);
        assertEquals(original.budgetLedger().moisture, restoredLedger.moisture, 1.0E-12D);
        assertEquals(original.budgetLedger().thermalEnergy, restoredLedger.thermalEnergy, 1.0E-12D);
        assertTrue(restoredLedger.isClosed(conservation));

        original.advance(5.0D, 10.0D, 0.25D, bg, Collections.<GridStormInput>emptyList());
        restored.advance(5.0D, 10.0D, 0.25D, bg, Collections.<GridStormInput>emptyList());
        assertEquals(
            original.sampleColumn(0.0D, 0.0D).temperatureCelsius,
            restored.sampleColumn(0.0D, 0.0D).temperatureCelsius,
            1.0E-12D);
        assertEquals(
            original.budgetLedger().boundaryThermalEnergyFlux,
            restored.budgetLedger().boundaryThermalEnergyFlux,
            1.0E-12D);
        assertEquals(
            original.budgetLedger().moistureClosureError,
            restored.budgetLedger().moistureClosureError,
            1.0E-9D);
    }

    private static String ledgerValues(GridBudgetLedger l) {
        return "mass=" + l.dryAirMass
            + "/"
            + l.initialDryAirMass
            + " bm="
            + l.boundaryMassFlux
            + " dm="
            + l.numericalDissipationMass
            + " me="
            + l.massClosureError
            + " moist="
            + l.moisture
            + "/"
            + l.initialMoisture
            + " bq="
            + l.boundaryMoistureFlux
            + " dq="
            + l.numericalDissipationMoisture
            + " me="
            + l.moistureClosureError
            + " therm="
            + l.thermalEnergy
            + "/"
            + l.initialThermalEnergy
            + " be="
            + l.boundaryThermalEnergyFlux
            + " de="
            + l.numericalDissipationThermalEnergy
            + " ee="
            + l.thermalEnergyClosureError;
    }
}
