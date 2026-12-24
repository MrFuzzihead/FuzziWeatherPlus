package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;

/** Ensures the composed climate/elevation path can drive every storm mode without losing lifecycle state. */
public class AtmosphericElevationLifecycleTest {

    private static final ClimateConfig CLIMATE = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 0.0D, 0.0D, 7.0D);
    private static final SimulationConfig SIMULATION = SimulationConfig.builder()
        .autoSpawn(false)
        .maxStorms(12)
        .build();

    @Test
    public void everyModeSurvivesLowAndHighElevationRuntimes() {
        for (StormMode mode : StormMode.values()) {
            AtmosphericRuntime low = runtime(64.0D);
            AtmosphericRuntime high = runtime(250.0D);
            Storm lowStorm = low.spawnMatureStorm(mode, 0.0D, 0.0D);
            Storm highStorm = high.spawnMatureStorm(mode, 0.0D, 0.0D);

            low.advance(180.0D);
            high.advance(180.0D);

            assertTrue(mode + " low elevation stage", lowStorm.stage() != null);
            assertTrue(mode + " high elevation stage", highStorm.stage() != null);
            assertTrue(mode + " low radius", lowStorm.radiusMeters() >= 0.0D);
            assertTrue(mode + " high radius", highStorm.radiusMeters() >= 0.0D);
            assertTrue(
                mode + " high elevation should be colder",
                high.sample(0.0D, 0.0D).temperatureCelsius < low.sample(0.0D, 0.0D).temperatureCelsius);
        }
    }

    private static AtmosphericRuntime runtime(double elevation) {
        return AtmosphericRuntime.builder(41L, new ConstantClimateSource(0.7D, 0.7D, elevation), CLIMATE, SIMULATION)
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .maxStepSeconds(1.0D)
            .build();
    }

    private static WindSource zeroWind() {
        return new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
    }
}
