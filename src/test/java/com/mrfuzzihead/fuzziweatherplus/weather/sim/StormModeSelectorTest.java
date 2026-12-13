package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;

public class StormModeSelectorTest {

    @Test
    public void modesFollowCapeAndShearGuidance() {
        assertEquals(StormMode.SINGLE_CELL, StormModeSelector.select(300.0D, 30.0D));
        assertEquals(StormMode.MULTICELL, StormModeSelector.select(900.0D, 5.0D));
        assertEquals(StormMode.SUPERCELL, StormModeSelector.select(2000.0D, 25.0D));
        assertEquals(StormMode.SQUALL_LINE, StormModeSelector.select(900.0D, 25.0D));
        assertEquals(StormMode.MULTICELL, StormModeSelector.select(300.0D, 5.0D, 0.8D, ClimateTuning.Storm.defaults()));
    }
}
