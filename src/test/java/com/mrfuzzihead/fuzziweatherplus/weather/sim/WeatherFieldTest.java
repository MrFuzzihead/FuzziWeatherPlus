package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WeatherFieldTest {

    private static final StormEnvironment ENV = new ConstantStormEnvironment(8.0D, 0.0D, 0.8D);
    private static final SimulationConfig CONFIG = SimulationConfig.builder()
        .autoSpawn(false)
        .build();

    @Test
    public void fieldIsSmoothAndZeroOutsideTheRadius() {
        Storm storm = matureStorm(1L, 0.0D, 0.0D, CONFIG);
        WeatherField field = new WeatherField(CONFIG.coreFraction());
        field.add(storm);

        double center = field.sample(storm.x(), storm.z()).intensity;
        double coreEdge = field.sample(storm.x() + storm.radiusMeters() * 0.55D, storm.z()).intensity;
        double outer = field.sample(storm.x() + storm.radiusMeters() + 10.0D, storm.z()).intensity;

        assertTrue(center > 0.0D);
        assertTrue(coreEdge > 0.0D);
        assertEquals(0.0D, outer, 0.0D);
        assertTrue(center >= coreEdge);
    }

    @Test
    public void overlappingStormsCombineByMaximumNotSum() {
        Storm first = matureStorm(1L, 0.0D, 0.0D, CONFIG);
        Storm second = matureStorm(2L, 0.0D, 0.0D, CONFIG);
        WeatherField field = new WeatherField(CONFIG.coreFraction());
        field.add(first);
        field.add(second);

        double fieldIntensity = field.sample(first.x(), first.z()).intensity;
        double strongest = Math.max(first.intensity(), second.intensity());

        assertTrue(fieldIntensity > 0.0D);
        assertTrue(fieldIntensity <= strongest + 1.0E-6D);
    }

    @Test
    public void fieldUsesWindFromTheDominantStorm() {
        Storm storm = matureStorm(1L, 0.0D, 0.0D, CONFIG);
        WeatherField field = new WeatherField(CONFIG.coreFraction());
        field.add(storm);

        FieldSample sample = field.sample(storm.x(), storm.z());
        assertTrue(sample.steeringXMps > 0.0D);
        assertEquals(0.0D, sample.steeringZMps, 1.0E-9D);
        assertEquals(storm.id(), sample.dominantStormId);
    }

    @Test
    public void emptyFieldHasNoPrecipitation() {
        WeatherField field = new WeatherField(CONFIG.coreFraction());
        FieldSample sample = field.sample(20.0D, -40.0D);
        assertEquals(0.0D, sample.intensity, 0.0D);
        assertTrue(!sample.precipitating());
        assertEquals(-1L, sample.dominantStormId);
    }

    private static Storm matureStorm(long id, double x, double z, SimulationConfig config) {
        StormProfile profile = StormProfile.SINGLE_CELL;
        double lifetime = profile.minLifetimeSeconds();
        Storm storm = new Storm(
            id,
            profile,
            x,
            z,
            lifetime,
            profile.maxPeakIntensity(),
            profile.maxRadiusMeters(),
            0.85D,
            0.0D,
            config.coreFraction());
        storm.tick(
            lifetime
                * (profile.formingEndFraction() + (profile.matureEndFraction() - profile.formingEndFraction()) * 0.5D),
            ENV,
            config);
        return storm;
    }
}
