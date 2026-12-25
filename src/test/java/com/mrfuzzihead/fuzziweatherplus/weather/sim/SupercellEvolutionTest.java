package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.SupercellGoldenScenarioTest.HodographEnvironment;

/** M6.1 supercell organization state machine tests, both direct and through the cold-pool simulation. */
public class SupercellEvolutionTest {

    @Test
    public void matureSingleCellPromotesOnlyAfterSupercellDwell() {
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            SupercellGoldenScenarioTest.longSingleCellConfig(4, 1.0D),
            HodographEnvironment.clockwise());
        Storm storm = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        assertNotNull(storm);
        assertEquals(StormMode.SINGLE_CELL, storm.mode());
        assertEquals(LifecycleStage.MATURE, storm.stage());

        simulation.tickSeconds(179.0D);
        assertEquals(StormMode.SINGLE_CELL, storm.mode());
        assertEquals(
            179.0D,
            storm.evolution()
                .dwellSeconds(),
            1.0E-6D);
        assertTrue(
            storm.kinematics()
                .available());
        assertEquals(
            MoverHand.RIGHT,
            storm.kinematics()
                .preferredHand());
        assertTrue(
            Math.abs(
                storm.kinematics()
                    .directionalShearDegrees())
                >= 15.0D);

        simulation.tickSeconds(1.0D);
        assertEquals(StormMode.SUPERCELL, storm.mode());
        assertEquals(LifecycleStage.MATURE, storm.stage());
        assertEquals(
            "SINGLE_CELL->SUPERCELL",
            storm.evolution()
                .lastReason());
        assertEquals(
            0.0D,
            storm.evolution()
                .dwellSeconds(),
            1.0E-9D);
        assertEquals(MoverHand.RIGHT, storm.moverHand());
        assertEquals(
            StormMode.SUPERCELL,
            storm.profile()
                .mode());
    }

    @Test
    public void matureMulticellPromotesOnlyAfterSupercellDwell() {
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            SupercellGoldenScenarioTest.longSingleCellConfig(4, 1.0D),
            HodographEnvironment.clockwise());
        Storm storm = simulation.spawnMatureStorm(StormMode.MULTICELL, 0.0D, 0.0D);
        assertNotNull(storm);
        assertEquals(StormMode.MULTICELL, storm.mode());
        assertEquals(LifecycleStage.MATURE, storm.stage());

        simulation.tickSeconds(179.0D);
        assertEquals(StormMode.MULTICELL, storm.mode());

        simulation.tickSeconds(1.0D);
        assertEquals(StormMode.SUPERCELL, storm.mode());
        assertEquals(
            "MULTICELL->SUPERCELL",
            storm.evolution()
                .lastReason());
        assertEquals(MoverHand.RIGHT, storm.moverHand());
    }

    @Test
    public void weakOrZeroDirectionalShearDoesNotPromote() {
        assertNeverPromotes(HodographEnvironment.unidirectional());
        assertNeverPromotes(HodographEnvironment.weakDirectionalShear());
    }

    @Test
    public void maintainHysteresisKeepsSupercellBetweenEnterAndMaintainThresholds() {
        HodographEnvironment environment = HodographEnvironment.clockwise();
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .maxStepSeconds(1.0D)
            .bunkersDeviationMps(15.0D)
            .singleCellProfile(StormProfile.singleCell(3000.0D, 3600.0D, 0.20D, 0.75D, 120.0D, 300.0D, 0.60D, 0.80D))
            .build();
        WeatherSimulation simulation = new WeatherSimulation(42L, config, environment);
        Storm storm = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        simulation.tickSeconds(180.0D);
        assertEquals(StormMode.SUPERCELL, storm.mode());

        // Every value is now below the promotion threshold but above the maintenance threshold.
        environment.setProfile(
            HodographEnvironment
                .profile(HodographEnvironment.WEAK_DIRECTIONAL_X, HodographEnvironment.WEAK_DIRECTIONAL_Z));
        environment.setCapeJPerKg(1000.0D);
        environment.setBulkShearMps(17.0D);
        environment.setMoistureSupply(0.45D);

        for (int second = 0; second < 300; second++) {
            simulation.tickSeconds(1.0D);
            assertEquals("maintenance thresholds should hold the supercell", StormMode.SUPERCELL, storm.mode());
        }
        assertTrue(
            storm.kinematics()
                .available());
        assertTrue(
            Math.abs(
                storm.kinematics()
                    .directionalShearDegrees())
                < 15.0D);
        assertTrue(
            Math.abs(
                storm.kinematics()
                    .directionalShearDegrees())
                >= 10.0D);

        // Dropping below the maintenance thresholds demotes back to multicell.
        environment.setCapeJPerKg(500.0D);
        environment.setBulkShearMps(10.0D);
        simulation.tickSeconds(1.0D);
        assertEquals(StormMode.MULTICELL, storm.mode());
        assertEquals(
            "SUPERCELL->MULTICELL",
            storm.evolution()
                .lastReason());
    }

    @Test
    public void maintainFailureAndDissipatingStormDemoteToMulticell() {
        StormEvolution.EvolutionInput belowMaintain = supercellInput(
            800.0D,
            30.0D,
            0.85D,
            57.0D,
            72.0D,
            160.0D,
            LifecycleStage.MATURE,
            true,
            0.2D,
            0.2D,
            0.1D);
        StormEvolution failing = new StormEvolution(StormMode.SUPERCELL);
        assertFalse(failing.update(179.0D, belowMaintain));
        assertEquals(StormMode.SUPERCELL, failing.mode());
        assertTrue(failing.update(1.0D, belowMaintain));
        assertEquals(StormMode.MULTICELL, failing.mode());
        assertEquals("SUPERCELL->MULTICELL", failing.lastReason());

        StormEvolution.EvolutionInput dissipating = supercellInput(
            2200.0D,
            30.0D,
            0.85D,
            57.0D,
            72.0D,
            160.0D,
            LifecycleStage.DISSIPATING,
            true,
            0.2D,
            0.2D,
            0.1D);
        StormEvolution dying = new StormEvolution(StormMode.SUPERCELL);
        assertFalse(dying.update(179.0D, dissipating));
        assertEquals(StormMode.SUPERCELL, dying.mode());
        assertTrue(dying.update(1.0D, dissipating));
        assertEquals(StormMode.MULTICELL, dying.mode());
        assertEquals("SUPERCELL->MULTICELL", dying.lastReason());
    }

    @Test
    public void legacyProfileLessSupercellStaysSupercell() {
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStepSeconds(1.0D)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));
        Storm storm = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(storm);
        assertEquals(StormMode.SUPERCELL, storm.mode());
        assertEquals(MoverHand.NONE, storm.moverHand());
        assertFalse(
            storm.kinematics()
                .available());

        for (int second = 0; second < 900; second++) {
            simulation.tickSeconds(1.0D);
            assertEquals("legacy profile-less supercells keep their mode", StormMode.SUPERCELL, storm.mode());
        }
        assertFalse(
            storm.kinematics()
                .available());
        assertEquals(MoverHand.NONE, storm.moverHand());
        assertEquals(
            0.0D,
            storm.rotation()
                .strength(),
            0.0D);
        assertEquals(
            1,
            simulation.field()
                .size());
        int splitEvents = 0;
        for (SimulationEvent event : simulation.events()) {
            if (event.type == SimulationEvent.Type.SPLIT) splitEvents++;
        }
        assertEquals(0, splitEvents);

        StormEvolution.EvolutionInput legacyDissipating = new StormEvolution.EvolutionInput(
            0.0D,
            0.0D,
            0.8D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.1F,
            LifecycleStage.DISSIPATING,
            false,
            0.0D,
            0.0D,
            0.0D,
            0.0D);
        StormEvolution legacyEvolution = new StormEvolution(StormMode.SUPERCELL);
        assertFalse(legacyEvolution.update(900.0D, legacyDissipating));
        assertEquals(StormMode.SUPERCELL, legacyEvolution.mode());
    }

    @Test
    public void uniformProfileSupercellStaysSupercellWithoutRotationGrowth() {
        HodographEnvironment environment = HodographEnvironment.uniform();
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStepSeconds(1.0D)
                .build(),
            environment);
        Storm storm = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(storm);
        assertTrue("uniform profile still counts as a vertical wind profile", environment.hasVerticalWindProfile());
        assertEquals(StormMode.SUPERCELL, storm.mode());
        assertEquals(MoverHand.NONE, storm.moverHand());
        // A 6 km deep profile is present, but with no wind shear the kinematics are unavailable.
        assertTrue(
            storm.kinematics()
                .profileDepthMeters() >= 6000.0D);
        assertFalse(
            storm.kinematics()
                .available());

        for (int second = 0; second < 900; second++) {
            simulation.tickSeconds(1.0D);
            assertEquals("uniform-profile supercells keep their legacy mode", StormMode.SUPERCELL, storm.mode());
        }
        assertFalse(
            storm.kinematics()
                .available());
        assertEquals(MoverHand.NONE, storm.moverHand());
        assertEquals(
            0.0D,
            storm.rotation()
                .strength(),
            0.0D);
        assertEquals(
            0.0D,
            storm.rotation()
                .forcing01(),
            0.0D);
        assertEquals(0, storm.splitsUsed());
        int splitEvents = 0;
        for (SimulationEvent event : simulation.events()) {
            if (event.type == SimulationEvent.Type.SPLIT) splitEvents++;
        }
        assertEquals(0, splitEvents);
    }

    @Test
    public void lineModesNeverPromoteToSupercell() {
        StormEvolution.EvolutionInput favorable = supercellInput(
            2200.0D,
            30.0D,
            0.85D,
            57.0D,
            72.0D,
            160.0D,
            LifecycleStage.MATURE,
            true,
            0.2D,
            0.2D,
            0.1D);
        StormMode[] lineModes = { StormMode.SQUALL_LINE, StormMode.BOW_ECHO, StormMode.MCS };
        for (StormMode mode : lineModes) {
            StormEvolution evolution = new StormEvolution(mode);
            for (int second = 0; second < 600; second++) {
                assertFalse("line mode " + mode + " must not promote", evolution.update(1.0D, favorable));
                assertEquals("line mode " + mode + " must stay stable", mode, evolution.mode());
            }
        }
    }

    @Test
    public void existingM42ChainIsUnchanged() {
        StormEvolution evolution = new StormEvolution(StormMode.SINGLE_CELL);
        StormEvolution.EvolutionInput mature = new StormEvolution.EvolutionInput(
            1200.0D,
            25.0D,
            0.7D,
            0.5D,
            0.6D,
            0.3D,
            0.4D,
            0.7F,
            LifecycleStage.MATURE);
        assertFalse(evolution.update(179.0D, mature));
        assertTrue(evolution.update(1.0D, mature));
        assertEquals(StormMode.MULTICELL, evolution.mode());

        assertFalse(evolution.update(179.0D, mature));
        assertTrue(evolution.update(1.0D, mature));
        assertEquals(StormMode.SQUALL_LINE, evolution.mode());

        assertFalse(evolution.update(100.0D, mature));
        assertTrue(evolution.update(80.0D, mature));
        assertEquals(StormMode.BOW_ECHO, evolution.mode());
        assertTrue(evolution.bowApex01() > 0.0D);

        assertFalse(evolution.update(299.0D, mature));
        assertTrue(evolution.update(1.0D, mature));
        assertEquals(StormMode.MCS, evolution.mode());

        StormEvolution.EvolutionInput favorableWithoutDynamics = supercellInput(
            2200.0D,
            30.0D,
            0.85D,
            57.0D,
            72.0D,
            160.0D,
            LifecycleStage.MATURE,
            false,
            0.2D,
            0.2D,
            0.1D);
        StormEvolution noDynamics = new StormEvolution(StormMode.SINGLE_CELL);
        assertFalse(noDynamics.update(179.0D, favorableWithoutDynamics));
        assertEquals(StormMode.SINGLE_CELL, noDynamics.mode());
        assertTrue(noDynamics.update(1.0D, favorableWithoutDynamics));
        assertEquals(StormMode.MULTICELL, noDynamics.mode());
    }

    private static void assertNeverPromotes(HodographEnvironment environment) {
        WeatherSimulation simulation = new WeatherSimulation(
            77L,
            SupercellGoldenScenarioTest.longSingleCellConfig(4, 1.0D),
            environment);
        Storm storm = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        assertNotNull(storm);
        simulation.tickSeconds(1.0D);
        assertTrue(
            storm.kinematics()
                .available());
        assertTrue(
            "expected weak directional shear below the 15 degree promotion gate",
            Math.abs(
                storm.kinematics()
                    .directionalShearDegrees())
                < 15.0D);

        for (int second = 0; second < 900; second++) {
            simulation.tickSeconds(1.0D);
            assertTrue("must not promote under weak directional shear", storm.mode() != StormMode.SUPERCELL);
        }
        assertTrue(
            "storm should still organize without becoming a supercell",
            storm.evolution()
                .transitionCount() > 0);
        assertTrue("storm should still be alive", storm.active());
    }

    private static StormEvolution.EvolutionInput supercellInput(double cape, double shear, double moisture,
        double directionalShear, double srh0to1, double srh0to3, LifecycleStage stage, boolean dynamics,
        double coldPool, double downdraft, double occlusion) {
        return new StormEvolution.EvolutionInput(
            cape,
            shear,
            moisture,
            0.7D,
            coldPool,
            downdraft,
            0.5D,
            0.8F,
            stage,
            dynamics,
            directionalShear,
            srh0to1,
            srh0to3,
            occlusion);
    }
}
