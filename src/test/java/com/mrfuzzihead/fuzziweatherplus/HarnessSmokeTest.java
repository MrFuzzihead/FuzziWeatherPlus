package com.mrfuzzihead.fuzziweatherplus;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.Test;

/**
 * Proves the unit-test harness is wired up: JUnit runs, the generated {@link Tags} class is visible,
 * and mockito-inline can mock a final type on Java 8.
 *
 * <p>
 * This is intentionally a harness smoke test, not a behavior test. Replace it with real subsystem
 * tests as the season/climate/wind code lands.
 * </p>
 */
public class HarnessSmokeTest {

    @Test
    public void modIdIsStable() {
        assertEquals("fuzziweatherplus", FuzziWeatherPlus.MODID);
    }

    @Test
    public void generatedVersionIsVisible() {
        assertNotNull(Tags.VERSION);
        assertFalse(Tags.VERSION.isEmpty());
    }

    @Test
    public void mockitoInlineCanMockFinalTypes() {
        FinalType mock = mock(FinalType.class);
        when(mock.name()).thenReturn("mock");

        assertEquals("mock", mock.name());
        verify(mock).name();
    }

    /** Deliberately final: the mockito-inline dependency must be able to mock it. */
    public static final class FinalType {

        public final String name() {
            return "real";
        }
    }
}
