package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import org.junit.Test;

/**
 * Deterministic lifecycle matrix for every {@link StormMode} across elevation/climate regimes.
 *
 * <p>
 * Every scenario is driven by simulated seconds only: {@link StormLifecycleReport} spawns one storm through the
 * public simulation API, ticks a fixed step and records the observations. There are no waits on wall-clock time and
 * no renderer, command or config involvement.
 * </p>
 */
public class StormLifecycleMatrixTest {

    private static final long SEED = 20260417L;
    private static final double TOLERANCE = StormLifecycleReport.TOLERANCE;

    private static final List<LifecycleStage> FULL_SEQUENCE = Arrays
        .asList(LifecycleStage.FORMING, LifecycleStage.MATURE, LifecycleStage.DISSIPATING);

    @Test
    public void everyStormModeObservesAllThreeStagesInOrder() {
        for (StormMode mode : StormMode.values()) {
            for (StormLifecycleReport.Regime regime : StormLifecycleReport.Regime.values()) {
                StormLifecycleReport report = StormLifecycleReport.run(mode, regime, SEED);

                assertEquals(
                    "stage sequence for " + mode + " in " + regime + ": " + report.describe(),
                    FULL_SEQUENCE,
                    report.stages());
                assertTrue("stage order must not regress for " + mode + " in " + regime, report.stageOrderMonotonic());
            }
        }
    }

    @Test
    public void everyStormModeAndRegimeStaysInsideProfileBoundsAndExpires() {
        for (StormMode mode : StormMode.values()) {
            for (StormLifecycleReport.Regime regime : StormLifecycleReport.Regime.values()) {
                String label = "lifecycle bounds for " + mode + " in " + regime;
                StormLifecycleReport report = StormLifecycleReport.run(mode, regime, SEED);

                assertTrue(label + " (non-finite sample): " + report.describe(), report.allValuesFinite());
                assertTrue(label + " (negative radius)", report.minRadiusMeters() >= 0.0D);
                assertTrue(label + " (radius grows)", report.maxRadiusMeters() > 0.0D);
                assertTrue(label + " (radius above profile max): " + report.describe(), report.radiusWithinProfile());
                assertTrue(
                    label + " (intensity above envelope): " + report.describe(),
                    report.intensityWithinEnvelope());
                assertTrue(
                    label + " (intensity above hard clamp)",
                    report.maxIntensity() <= StormLifecycleReport.MAX_INTENSITY + TOLERANCE);
                assertTrue(
                    label + " (intensity above profile envelope)",
                    report.maxIntensity()
                        <= Math.min(StormLifecycleReport.MAX_INTENSITY, report.profileMaxIntensity() * 1.25D)
                            + TOLERANCE);

                assertTrue(
                    label + " (spawn lifetime below profile min): " + report.describe(),
                    report.spawnLifetimeSeconds() >= report.profileMinLifetimeSeconds() - TOLERANCE);
                assertTrue(
                    label + " (spawn lifetime above profile max): " + report.describe(),
                    report.spawnLifetimeSeconds() <= report.profileMaxLifetimeSeconds() + TOLERANCE);
                assertTrue(
                    label + " (lifetime grew past the spawn value): " + report.describe(),
                    report.lifetimeSeconds() <= report.spawnLifetimeSeconds() + TOLERANCE
                        && report.lifetimeSeconds() > 0.0D);

                assertTrue(label + " (never deactivated)", report.wentInactive());
                assertTrue(label + " (still in the field)", report.removedFromField());
                assertEquals(label + " (end stage)", LifecycleStage.DISSIPATING, report.endStage());
                assertEquals(label + " (end intensity)", 0.0D, report.endIntensity(), TOLERANCE);
                assertEquals(label + " (end radius)", 0.0D, report.endRadiusMeters(), TOLERANCE);
                assertTrue(
                    label + " (expired before its lifetime)",
                    report.endAgeSeconds() >= report.lifetimeSeconds() - TOLERANCE);
                assertTrue(
                    label + " (expired long after its lifetime)",
                    report.endAgeSeconds() <= report.lifetimeSeconds() + StormLifecycleReport.STEP_SECONDS + TOLERANCE);
            }
        }
    }

    @Test
    public void coldHighRegimeSnowsAndWarmHumidRegimeRains() {
        for (StormMode mode : StormMode.values()) {
            StormLifecycleReport cold = StormLifecycleReport.run(mode, StormLifecycleReport.Regime.COLD_HIGH, SEED);
            StormLifecycleReport warm = StormLifecycleReport.run(mode, StormLifecycleReport.Regime.WARM_HUMID, SEED);

            assertEquals(
                "cold/high precipitation for " + mode,
                EnumSet.of(PrecipitationType.SNOW),
                cold.precipitationTypes());
            assertEquals(
                "warm/humid precipitation for " + mode,
                EnumSet.of(PrecipitationType.RAIN),
                warm.precipitationTypes());
        }
    }

    @Test
    public void warmHumidRegimeProducesALargerAndStrongerStormThanColdHigh() {
        for (StormMode mode : StormMode.values()) {
            StormLifecycleReport cold = StormLifecycleReport.run(mode, StormLifecycleReport.Regime.COLD_HIGH, SEED);
            StormLifecycleReport warm = StormLifecycleReport.run(mode, StormLifecycleReport.Regime.WARM_HUMID, SEED);

            assertTrue(
                "warm/humid radius should exceed cold/high for " + mode
                    + ": cold="
                    + cold.describe()
                    + " warm="
                    + warm.describe(),
                warm.maxRadiusMeters() > cold.maxRadiusMeters());
            assertTrue(
                "warm/humid intensity should exceed cold/high for " + mode
                    + ": cold="
                    + cold.describe()
                    + " warm="
                    + warm.describe(),
                warm.maxIntensity() > cold.maxIntensity());
        }
    }

    @Test
    public void sameSeedAndRegimeReproducesTheStageSequenceAndFinalState() {
        for (StormMode mode : StormMode.values()) {
            StormLifecycleReport first = StormLifecycleReport.run(mode, StormLifecycleReport.Regime.TEMPERATE, SEED);
            StormLifecycleReport second = StormLifecycleReport.run(mode, StormLifecycleReport.Regime.TEMPERATE, SEED);

            assertEquals("stage transitions for " + mode, first.transitions(), second.transitions());
            assertEquals("lifetime for " + mode, first.lifetimeSeconds(), second.lifetimeSeconds(), 0.0D);
            assertEquals("end age for " + mode, first.endAgeSeconds(), second.endAgeSeconds(), 0.0D);
            assertEquals("end x for " + mode, first.endX(), second.endX(), 0.0D);
            assertEquals("end z for " + mode, first.endZ(), second.endZ(), 0.0D);
            assertEquals("end radius for " + mode, first.endRadiusMeters(), second.endRadiusMeters(), 0.0D);
            assertEquals("end intensity for " + mode, first.endIntensity(), second.endIntensity(), 0.0D);
            assertEquals("end moisture for " + mode, first.endMoisture(), second.endMoisture(), 0.0D);
            assertEquals("observed stages for " + mode, first.stages(), second.stages());
            assertEquals("precipitation for " + mode, first.precipitationTypes(), second.precipitationTypes());
            assertEquals("final stage for " + mode, first.endStage(), second.endStage());
        }
    }

    @Test
    public void matureSpawnStartsMatureAndStillDissipates() {
        for (StormMode mode : StormMode.values()) {
            StormLifecycleReport report = StormLifecycleReport
                .run(mode, StormLifecycleReport.Regime.TEMPERATE, SEED, true);

            assertEquals(
                "mature start for " + mode + ": " + report.describe(),
                Arrays.asList(LifecycleStage.MATURE, LifecycleStage.DISSIPATING),
                report.stages());
            assertTrue("mature start must still expire for " + mode, report.wentInactive());
            assertFalse("mature start must leave the field for " + mode, report.endStage() == LifecycleStage.MATURE);
        }
    }

    @Test
    public void regimeExtremesAreActuallyDistinct() {
        for (StormLifecycleReport.Regime regime : StormLifecycleReport.Regime.values()) {
            ConstantStormEnvironment environment = regime.environment();
            assertEquals(
                "temperature for " + regime,
                regime.temperature(),
                environment.temperatureAt(0.0D, 0.0D, 0.0D),
                0.0D);
            assertEquals(
                "instability for " + regime,
                regime.instability(),
                environment.instabilityAt(0.0D, 0.0D, 0.0D),
                0.0D);
            assertEquals(
                "moisture supply for " + regime,
                regime.moistureSupply(),
                environment.moistureSupplyAt(0.0D, 0.0D, 0.0D),
                0.0D);
        }

        assertEquals(
            PrecipitationType.SNOW,
            PrecipitationType.fromTemperature(StormLifecycleReport.Regime.COLD_HIGH.temperature()));
        assertEquals(
            PrecipitationType.RAIN,
            PrecipitationType.fromTemperature(StormLifecycleReport.Regime.WARM_HUMID.temperature()));
    }
}
