package com.mrfuzzihead.fuzziweatherplus.client.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.network.MessageExposureSync;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureState;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterClass;

public class ClientExposureStateTest {

    private static final float EPSILON = 1.0E-4F;

    private static ExposureReading reading(double wetness, double chill, double windBlock, ShelterClass shelter,
        double movementPenalty, double miningPenalty) {
        return new ExposureReading(
            new ExposureState(wetness, chill),
            8.0D,
            10.0D,
            6.0D,
            windBlock,
            0.3D,
            0.1D,
            0.7D,
            0.75D,
            shelter,
            movementPenalty,
            miningPenalty,
            0.5D);
    }

    @Test
    public void clearResetsStateAndNoDataFactorIsNeutral() {
        ClientExposureState.clear();
        assertFalse(ClientExposureState.hasData());
        assertNull(ClientExposureState.reading());
        assertEquals(1.0F, ClientExposureState.windAudioFactor(), 0.0F);
        assertEquals(Integer.MIN_VALUE, ClientExposureState.dimension());

        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(0, 5, reading(0.6D, 0.3D, 0.8D, ShelterClass.GLASS, 0.06D, 0.04D), true, true, true));
        ClientExposureState.clear();
        assertFalse(ClientExposureState.hasData());
        assertNull(ClientExposureState.reading());
        assertEquals(0, ClientExposureState.sequence());
        assertFalse(ClientExposureState.localized());
        assertFalse(ClientExposureState.precipitating());
        assertFalse(ClientExposureState.effectsEnabled());
        assertEquals(1.0F, ClientExposureState.windAudioFactor(), 0.0F);
    }

    @Test
    public void syncStoresReadingFlagsAndSequence() {
        ClientExposureState.clear();
        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(0, 5, reading(0.6D, 0.3D, 0.8D, ShelterClass.GLASS, 0.06D, 0.04D), true, true, true));

        assertTrue(ClientExposureState.hasData());
        ExposureReading stored = ClientExposureState.reading();
        assertNotNull(stored);
        assertEquals(
            0.6D,
            stored.getState()
                .getWetness01(),
            1.0E-6D);
        assertEquals(
            0.3D,
            stored.getState()
                .getChill01(),
            1.0E-6D);
        assertEquals(8.0D, stored.getEffectiveTemperatureCelsius(), 1.0E-6D);
        assertEquals(ShelterClass.GLASS, stored.getShelterClass());
        assertEquals(0.06D, stored.getMovementPenalty01(), 1.0E-6D);
        assertEquals(0.04D, stored.getMiningPenalty01(), 1.0E-6D);
        assertEquals(0, ClientExposureState.dimension());
        assertEquals(5, ClientExposureState.sequence());
        assertTrue(ClientExposureState.effectsEnabled());
        assertTrue(ClientExposureState.localized());
        assertTrue(ClientExposureState.precipitating());
        assertEquals(0.2F, ClientExposureState.windAudioFactor(), EPSILON);
        assertTrue(ClientExposureState.windAudioFactor() < 1.0F);
    }

    @Test
    public void solidShelterUsesLowerWindAudioFactor() {
        ClientExposureState.clear();
        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(0, 1, reading(0.2D, 0.1D, 0.95D, ShelterClass.SOLID, 0.0D, 0.0D), false, false, false));

        assertEquals(0.05F, ClientExposureState.windAudioFactor(), EPSILON);
    }

    @Test
    public void staleSequenceIsIgnored() {
        ClientExposureState.clear();
        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(0, 10, reading(0.5D, 0.2D, 0.4D, ShelterClass.LEAVES, 0.0D, 0.0D), true, false, false));
        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(0, 9, reading(0.1D, 0.0D, 0.0D, ShelterClass.OPEN, 0.0D, 0.0D), true, false, false));

        assertEquals(10, ClientExposureState.sequence());
        assertEquals(
            0.5D,
            ClientExposureState.reading()
                .getState()
                .getWetness01(),
            1.0E-6D);

        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(0, 11, reading(0.7D, 0.4D, 0.5D, ShelterClass.GLASS, 0.0D, 0.0D), true, false, false));
        assertEquals(11, ClientExposureState.sequence());
        assertEquals(
            0.7D,
            ClientExposureState.reading()
                .getState()
                .getWetness01(),
            1.0E-6D);
    }

    @Test
    public void dimensionChangeClearsPreviousReading() {
        ClientExposureState.clear();
        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(0, 50, reading(0.5D, 0.2D, 0.4D, ShelterClass.GLASS, 0.05D, 0.0D), true, true, true));
        assertEquals(0, ClientExposureState.dimension());

        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(-1, 1, reading(0.2D, 0.05D, 0.1D, ShelterClass.LEAVES, 0.0D, 0.0D), true, false, false));

        assertEquals(-1, ClientExposureState.dimension());
        assertEquals(1, ClientExposureState.sequence());
        assertEquals(
            0.2D,
            ClientExposureState.reading()
                .getState()
                .getWetness01(),
            1.0E-6D);
        assertEquals(
            ShelterClass.LEAVES,
            ClientExposureState.reading()
                .getShelterClass());
        assertFalse(ClientExposureState.localized());
        assertFalse(ClientExposureState.precipitating());
    }

    @Test
    public void clearPacketClearsTheReading() {
        ClientExposureState.clear();
        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(0, 3, reading(0.5D, 0.2D, 0.4D, ShelterClass.GLASS, 0.05D, 0.02D), true, true, true));

        ClientExposureState.handle(MessageExposureSync.clear(0, 99));

        assertFalse(ClientExposureState.hasData());
        assertNull(ClientExposureState.reading());
        assertEquals(0, ClientExposureState.sequence());
        assertFalse(ClientExposureState.localized());
        assertFalse(ClientExposureState.precipitating());
        assertFalse(ClientExposureState.effectsEnabled());
        assertEquals(1.0F, ClientExposureState.windAudioFactor(), 0.0F);
    }

    @Test
    public void hudHidesWhenDryWarmAndUnpenalized() {
        ClientExposureState.clear();
        ExposureConfig defaults = ExposureConfig.defaults();
        assertFalse(ClientExposureState.shouldShowHud(defaults));

        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(0, 1, reading(0.0D, 0.0D, 0.0D, ShelterClass.OPEN, 0.0D, 0.0D), true, false, false));
        assertFalse(ClientExposureState.shouldShowHud(defaults));

        ClientExposureState.handle(
            MessageExposureSync
                .snapshot(0, 2, reading(0.5D, 0.0D, 0.0D, ShelterClass.OPEN, 0.0D, 0.0D), true, false, false));
        assertTrue(ClientExposureState.shouldShowHud(defaults));
        assertFalse(
            ClientExposureState.shouldShowHud(
                ExposureConfig.builder()
                    .withEnabled(false)
                    .build()));
        assertFalse(
            ClientExposureState.shouldShowHud(
                ExposureConfig.builder()
                    .withHudEnabled(false)
                    .build()));
    }
}
