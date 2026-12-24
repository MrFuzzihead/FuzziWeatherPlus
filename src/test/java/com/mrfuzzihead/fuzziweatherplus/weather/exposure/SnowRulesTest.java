package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SnowRulesTest {

    @Test
    public void canPlaceRequiresAirSupportSkyAndLowLight() {
        assertTrue(SnowRules.canPlace(true, true, true, 0));
        assertTrue(SnowRules.canPlace(true, true, true, 9));
        assertFalse(SnowRules.canPlace(true, true, true, 10));
        assertFalse(SnowRules.canPlace(false, true, true, 0));
        assertFalse(SnowRules.canPlace(true, false, true, 0));
        assertFalse(SnowRules.canPlace(true, true, false, 0));
    }

    @Test
    public void canIncrementOnlyForSnowBelowMaxMeta() {
        assertTrue(SnowRules.canIncrement(true, 0));
        assertTrue(SnowRules.canIncrement(true, 6));
        assertFalse(SnowRules.canIncrement(true, 7));
        assertFalse(SnowRules.canIncrement(false, 3));
        assertFalse(SnowRules.canIncrement(true, -1));
    }

    @Test
    public void metaTransitionsAreClampedAndDepleteToMelt() {
        assertEquals(0, SnowRules.nextPlacedMeta());
        assertEquals(1, SnowRules.nextIncrementedMeta(0));
        assertEquals(7, SnowRules.nextIncrementedMeta(6));
        assertEquals(7, SnowRules.nextIncrementedMeta(7));
        assertEquals(SnowRules.DEPLETED_META, SnowRules.nextDecrementedMeta(0));
        assertEquals(2, SnowRules.nextDecrementedMeta(3));
        assertEquals(SnowRules.DEPLETED_META, SnowRules.nextMeltedMeta(0));
        assertEquals(1, SnowRules.nextMeltedMeta(2));
    }

    @Test
    public void actionClassification() {
        assertTrue(SnowRules.isPlacementAction(SnowRules.Action.PLACE));
        assertTrue(SnowRules.isPlacementAction(SnowRules.Action.INCREMENT));
        assertFalse(SnowRules.isPlacementAction(SnowRules.Action.DECREMENT));
        assertFalse(SnowRules.isPlacementAction(SnowRules.Action.NONE));
        assertTrue(SnowRules.isMeltAction(SnowRules.Action.DECREMENT));
        assertTrue(SnowRules.isMeltAction(SnowRules.Action.MELT));
        assertFalse(SnowRules.isMeltAction(SnowRules.Action.PLACE));
        assertFalse(SnowRules.isMeltAction(SnowRules.Action.NONE));
    }

    @Test
    public void placementActionNeverReplacesNonAirNonSnow() {
        assertEquals(SnowRules.Action.PLACE, SnowRules.placementAction(true, false, true, true, 0, 0));
        assertEquals(SnowRules.Action.INCREMENT, SnowRules.placementAction(false, true, true, true, 3, 3));
        assertEquals(SnowRules.Action.NONE, SnowRules.placementAction(false, true, true, true, 7, 7));
        assertEquals(SnowRules.Action.NONE, SnowRules.placementAction(false, false, true, true, 0, 0));
        assertEquals(SnowRules.Action.NONE, SnowRules.placementAction(false, false, true, true, 5, 0));
    }

    @Test
    public void placementActionRejectsBadConditions() {
        assertEquals(SnowRules.Action.NONE, SnowRules.placementAction(true, false, false, true, 0, 0));
        assertEquals(SnowRules.Action.NONE, SnowRules.placementAction(true, false, true, false, 0, 0));
        assertEquals(SnowRules.Action.NONE, SnowRules.placementAction(true, false, true, true, 10, 0));
        assertEquals(SnowRules.Action.NONE, SnowRules.placementAction(false, true, false, true, 3, 3));
    }

    @Test
    public void meltActionRespectsThresholdAndMeta() {
        assertEquals(SnowRules.Action.MELT, SnowRules.meltAction(true, 0, 2.0D, 1.0D));
        assertEquals(SnowRules.Action.DECREMENT, SnowRules.meltAction(true, 3, 2.0D, 1.0D));
        assertEquals(SnowRules.Action.NONE, SnowRules.meltAction(true, 3, 0.5D, 1.0D));
        assertEquals(SnowRules.Action.NONE, SnowRules.meltAction(false, 0, 2.0D, 1.0D));
        assertEquals(SnowRules.Action.NONE, SnowRules.meltAction(true, 0, Double.NaN, 1.0D));
        assertTrue(SnowRules.canMelt(true, 2.0D, 1.0D));
        assertFalse(SnowRules.canMelt(true, 0.5D, 1.0D));
        assertFalse(SnowRules.canMelt(false, 2.0D, 1.0D));
    }
}
