package com.mrfuzzihead.fuzziweatherplus.command;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CommandFuzziWeatherTest {

    @Test
    public void awarenessCommandsAreAvailableToNonOperators() {
        assertEquals(0, new CommandFuzziWeather().getRequiredPermissionLevel());
    }
}
