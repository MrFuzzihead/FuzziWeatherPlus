package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericLevel;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;

public class ResolvedConvectionTest {

    private static AtmosphereGridConfig.Builder gridConfig() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(64.0D)
            .updateIntervalSeconds(5.0D)
            .maxAdvectionSubsteps(4)
            .diffusionM2PerSec(0.0D)
            .frontogenesisGain(1.0D)
            .frontLiftGain(1.0D)
            .jetLiftGain(1.0D)
            .jetVerticalMps(2.0D)
            .thermalWindCoupling(0.0D)
            .stormCoolingCPerSec(0.0D)
            .stormDowndraftMps(0.0D);
    }

    private static BoundaryLayerConfig calmBoundary() {
        return BoundaryLayerConfig.builder()
            .heatingCPerHour(0.0D)
            .coolingCPerHour(0.0D)
            .moistureFluxPerHour(0.0D)
            .frictionPerHour(0.0D)
            .mixingPerHour(0.0D)
            .minInitiationFactor(0.2D)
            .build();
    }

    private static ResolvedConvectionConfig resolvedConfig() {
        return ResolvedConvectionConfig.builder()
            .enabled(true)
            .minCapeJPerKg(300.0D)
            .maxCinJPerKg(400.0D)
            .minConvergence01(0.05D)
            .minMoistureFluxConvergence01(0.05D)
            .minMoisture01(0.5D)
            .minLift01(0.02D)
            .minScore01(0.20D)
            .evaluationIntervalSeconds(0.0D)
            .maxCandidatesPerEvaluation(8)
            .maxTriggersPerStep(2)
            .cooldownSeconds(60.0D)
            .consumeMoisture01(0.08D)
            .consumeEnergyC(0.4D)
            .build();
    }

    private static AtmosphericProfile stableCappedProfile(double elevation) {
        double[] heights = { 0.0D, 200.0D, 500.0D, 1000.0D, 2000.0D, 3500.0D, 6000.0D, 9000.0D };
        double[] temperatures = { 5.0D, 8.0D, 10.0D, 12.0D, 8.0D, 0.0D, -15.0D, -30.0D };
        double[] dewPoints = { 4.0D, 1.0D, -2.0D, -6.0D, -15.0D, -30.0D, -45.0D, -55.0D };
        List<AtmosphericLevel> levels = new ArrayList<AtmosphericLevel>();
        for (int i = 0; i < heights.length; i++) {
            double pressure = 1013.25D * Math.exp(-heights[i] / 8000.0D);
            levels
                .add(new AtmosphericLevel(elevation + heights[i], temperatures[i], dewPoints[i], pressure, 0.0D, 0.0D));
        }
        return new AtmosphericProfile(levels);
    }

    private static GridBackground steadyBackground(final ClimateSample sample, final AtmosphericProfile profile) {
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
                return 0.8D;
            }
        };
    }

    private static GridBackground convergentBackground(final double temp) {
        final StandardAtmosphericProfileFactory factory = new StandardAtmosphericProfileFactory();
        return new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                double windX = -0.06D * x;
                double windZ = -0.06D * z;
                return new ClimateSample(temp, 0.6D, 0.82D, 64.0D, 0.0D, 1013.25D, windX, windZ);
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
                return 0.8D;
            }
        };
    }

    @Test
    public void disabledResolvedConvectionKeepsLegacyGridDiagnosticsAndNoCandidates() {
        AtmosphereGrid grid = new AtmosphereGrid(gridConfig().build(), calmBoundary(), -512.0D, -512.0D);
        GridBackground bg = convergentBackground(28.0D);
        grid.initialize(bg, 0.0D);
        grid.advance(5.0D, 5.0D, 0.25D, bg, Collections.<GridStormInput>emptyList());
        assertFalse(grid.resolvedConvectionConfig().enabled);
        assertFalse(grid.resolvedConvectionAt(0.0D, 0.0D).enabled);
        assertTrue(
            grid.resolvedConvectionCandidates(5.0D, 8)
                .isEmpty());
        assertEquals(0, grid.resolvedConvectionCandidateCount());
        expectNoSpawnConsumption(grid);
    }

    @Test
    public void stableCappedColumnProducesNoResolvedCandidates() {
        AtmosphereGrid grid = new AtmosphereGrid(
            gridConfig().build(),
            calmBoundary(),
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            MicrophysicsConfig.defaults(),
            ConservationConfig.defaults(),
            resolvedConfig(),
            -512.0D,
            -512.0D);
        ClimateSample sample = new ClimateSample(5.0D, 0.2D, 0.8D, 64.0D);
        GridBackground bg = steadyBackground(sample, stableCappedProfile(64.0D));
        grid.initialize(bg, 0.0D);
        grid.advance(5.0D, 5.0D, 0.0D, bg, Collections.<GridStormInput>emptyList());
        ResolvedConvectionDiagnostics diag = grid.resolvedConvectionAt(0.0D, 0.0D);
        assertTrue(diag.enabled);
        assertFalse(diag.triggerable);
        assertTrue("stable profile should fail CAPE/CIN trigger", diag.capeJPerKg < 300.0D || diag.cinJPerKg < -400.0D);
        assertTrue(
            grid.resolvedConvectionCandidates(5.0D, 8)
                .isEmpty());
    }

    @Test
    public void moistConvergentUnstableGridYieldsDeterministicCandidatesAndLedgerHandoff() {
        ConservationConfig conservation = ConservationConfig.builder()
            .enabled(true)
            .closureTolerance(1.0E-4D)
            .build();
        AtmosphereGridConfig config = gridConfig().build();
        AtmosphereGrid grid = new AtmosphereGrid(
            config,
            calmBoundary(),
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            MicrophysicsConfig.defaults(),
            conservation,
            resolvedConfig(),
            -512.0D,
            -512.0D);
        GridBackground bg = convergentBackground(28.0D);
        grid.initialize(bg, 0.0D);
        grid.advance(5.0D, 5.0D, 0.25D, bg, Collections.<GridStormInput>emptyList());
        ResolvedConvectionDiagnostics diag = grid.resolvedConvectionAt(0.0D, 0.0D);
        assertTrue(diag.enabled);
        assertTrue("warm moist sounding should have CAPE", diag.capeJPerKg > 0.0D);
        assertTrue("convergent wind field should have low-level convergence", diag.convergence01 > 0.05D);
        assertTrue(
            "convergent moist wind should have moisture flux convergence",
            diag.moistureFluxConvergence01 > 0.05D);
        assertTrue("jet/front forcing should supply lift", diag.lift01 > 0.02D);
        assertTrue("moist convergent unstable cell should be triggerable", diag.triggerable);

        List<ResolvedConvectionCandidate> first = grid.resolvedConvectionCandidates(5.0D, 8);
        List<ResolvedConvectionCandidate> second = grid.resolvedConvectionCandidates(5.0D, 8);
        assertFalse(first.isEmpty());
        assertEquals(first.size(), second.size());
        for (int i = 0; i < first.size(); i++) {
            assertEquals(first.get(i).x, second.get(i).x, 0.0D);
            assertEquals(first.get(i).z, second.get(i).z, 0.0D);
            assertEquals(first.get(i).score01, second.get(i).score01, 0.0D);
            assertTrue(Double.isFinite(first.get(i).x) && Double.isFinite(first.get(i).z));
            assertTrue(first.get(i).score01 >= 0.0D && first.get(i).score01 <= 1.0D);
        }
        ResolvedConvectionCandidate chosen = first.get(0);
        double beforeMoisture = grid.sampleColumn(chosen.x, chosen.z).relativeHumidity;
        double beforeTemp = grid.sampleColumn(chosen.x, chosen.z).temperatureCelsius;
        assertTrue(
            grid.consumeResolvedConvectionInitiation(
                chosen.x,
                chosen.z,
                5.0D,
                chosen.consumeMoisture01,
                chosen.consumeEnergyC));
        assertTrue(grid.sampleColumn(chosen.x, chosen.z).relativeHumidity < beforeMoisture);
        assertTrue(grid.sampleColumn(chosen.x, chosen.z).temperatureCelsius < beforeTemp);
        assertEquals(1, grid.resolvedConvectionTriggerCount());
        assertTrue(grid.resolvedConvectionConsumedMoisture() > 0.0D);
        assertTrue(grid.resolvedConvectionConsumedEnergyC() > 0.0D);
        GridBudgetLedger ledger = grid.budgetLedger();
        assertTrue(ledger.resolvedConvectionMoisture < 0.0D);
        assertTrue(ledger.resolvedConvectionThermalEnergy < 0.5D);
        assertTrue(
            "resolved handoff should stay in the ledger mass=" + ledger.massClosureError
                + " moist="
                + ledger.moistureClosureError
                + " therm="
                + ledger.thermalEnergyClosureError
                + " resM="
                + ledger.resolvedConvectionMoisture
                + " resE="
                + ledger.resolvedConvectionThermalEnergy,
            ledger.isClosed(conservation));
        assertFalse(
            "cooldown should prevent immediate duplicate trigger",
            grid.consumeResolvedConvectionInitiation(
                chosen.x,
                chosen.z,
                6.0D,
                chosen.consumeMoisture01,
                chosen.consumeEnergyC));
    }

    private static void expectNoSpawnConsumption(AtmosphereGrid grid) {
        assertFalse(grid.consumeResolvedConvectionInitiation(0.0D, 0.0D, 5.0D, 0.1D, 0.5D));
        assertEquals(0, grid.resolvedConvectionTriggerCount());
        assertEquals(0.0D, grid.resolvedConvectionConsumedMoisture(), 0.0D);
        assertEquals(0.0D, grid.resolvedConvectionConsumedEnergyC(), 0.0D);
    }
}
