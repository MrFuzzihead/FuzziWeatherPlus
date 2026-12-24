package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StormEvolutionTest {

    @Test
    public void maturePulseBecomesMulticellThenLineThenBowThenMcsWithDwell() {
        StormEvolution evolution = new StormEvolution(StormMode.SINGLE_CELL);
        StormEvolution.EvolutionInput mature = input(1200.0D, 25.0D, 0.7D, 0.5D, 0.6D);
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
        assertTrue(evolution.windSwathLengthMeters() == 0.0D);
        evolution.recordMotion(10.0D, true);
        assertTrue(evolution.windSwathLengthMeters() > 0.0D);
    }

    @Test
    public void dwellPreventsImmediateModeOscillation() {
        StormEvolution evolution = new StormEvolution(StormMode.SINGLE_CELL);
        StormEvolution.EvolutionInput mature = input(1200.0D, 25.0D, 0.7D, 0.5D, 0.6D);

        assertFalse(evolution.update(10.0D, mature));
        assertEquals(StormMode.SINGLE_CELL, evolution.mode());
        assertFalse(evolution.update(160.0D, mature));
        assertTrue(evolution.update(10.0D, mature));
        assertEquals(StormMode.MULTICELL, evolution.mode());
    }

    @Test
    public void dissipatingLineDecaysBackTowardMulticell() {
        StormEvolution evolution = new StormEvolution(StormMode.SQUALL_LINE);
        StormEvolution.EvolutionInput dying = new StormEvolution.EvolutionInput(
            100.0D,
            0.0D,
            0.2D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.1F,
            LifecycleStage.DISSIPATING);
        assertTrue(evolution.update(180.0D, dying));
        assertEquals(StormMode.MULTICELL, evolution.mode());
        assertTrue(evolution.update(180.0D, dying));
        assertEquals(StormMode.SINGLE_CELL, evolution.mode());
    }

    @Test
    public void snapshotRoundTripReproducesState() {
        StormEvolution evolution = new StormEvolution(StormMode.SQUALL_LINE);
        StormEvolution.EvolutionInput mature = input(1200.0D, 25.0D, 0.7D, 0.5D, 0.6D);
        evolution.update(180.0D, mature);
        evolution.recordMotion(5.0D, true);

        StormEvolution restored = StormEvolution.fromSnapshot(evolution.snapshot());
        assertEquals(evolution.mode(), restored.mode());
        assertEquals(evolution.dwellSeconds(), restored.dwellSeconds(), 0.0D);
        assertEquals(evolution.organization01(), restored.organization01(), 0.0D);
        assertEquals(evolution.bowApex01(), restored.bowApex01(), 0.0D);
        assertEquals(evolution.windSwathLengthMeters(), restored.windSwathLengthMeters(), 0.0D);
        assertEquals(evolution.transitionCount(), restored.transitionCount());
    }

    @Test
    public void rkwLikeRegimesCoverUprightBowAndUndercut() {
        assertEquals(StormEvolution.RkwRegime.UPRIGHT, StormEvolution.rkwRegime(0.2D, 40.0D));
        assertEquals(StormEvolution.RkwRegime.BOW, StormEvolution.rkwRegime(0.6D, 20.0D));
        assertEquals(StormEvolution.RkwRegime.UNDERCUT, StormEvolution.rkwRegime(0.95D, 8.0D));
    }

    private static StormEvolution.EvolutionInput input(double cape, double shear, double moisture, double lift,
        double pool) {
        return new StormEvolution.EvolutionInput(
            cape,
            shear,
            moisture,
            lift,
            pool,
            0.3D,
            0.4D,
            0.7F,
            LifecycleStage.MATURE);
    }
}
