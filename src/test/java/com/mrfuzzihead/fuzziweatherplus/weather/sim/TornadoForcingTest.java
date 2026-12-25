package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TornadoForcingTest {

    private static final double EPS = 1.0E-9D;

    @Test
    public void inputSanitizesNormalizedAndPhysicalFields() {
        TornadoForcing.Input input = new TornadoForcing.Input(
            Double.NaN,
            null,
            -0.5D,
            2.0D,
            4.0D,
            -1.0D,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            -10.0D,
            Double.NaN,
            5.0D,
            -2.0D,
            Double.POSITIVE_INFINITY,
            Double.NaN,
            9.0D,
            -5.0D,
            null,
            true,
            false,
            null,
            true);

        assertEquals(0.0D, input.parentRotation01, 0.0D);
        assertEquals(StormRotation.Stage.NASCENT, input.mesocycloneStage);
        assertEquals(0.0D, input.occlusion01, 0.0D);
        assertEquals(1.0D, input.rfdNotch01, 0.0D);
        assertEquals(1.0D, input.hookEcho01, 0.0D);
        assertEquals(0.0D, input.wallCloud01, 0.0D);
        assertEquals(0.0D, input.inflow01, 0.0D);
        assertEquals(0.0D, input.outflow01, 0.0D);
        assertEquals(0.0D, input.srh0to1, 0.0D);
        assertEquals(0.0D, input.bulkShearMps, 0.0D);
        assertEquals(1.0D, input.moisture01, 0.0D);
        assertEquals(0.0D, input.coldPool01, 0.0D);
        assertEquals(0.0D, input.downdraft01, 0.0D);
        assertEquals(0.0D, input.precipitation01, 0.0D);
        assertEquals(1.0D, input.intensity01, 0.0D);
        assertEquals(0.0D, input.stormRadiusMeters, 0.0D);
        assertEquals(LifecycleStage.FORMING, input.stormStage);
        assertEquals(MoverHand.NONE, input.hand);
        assertTrue(input.stormSimulated);
        assertFalse(input.kinematicsAvailable);
        assertTrue(input.supercellDynamicsEnabled);

        TornadoForcing.Result result = TornadoForcing.compute(input);
        assertFinite(result);
        assertFalse(result.gatesOk);
        assertFalse(result.reason.isEmpty());
    }

    @Test
    public void exactFormulaMatchesDocumentedMidpointTerms() {
        TornadoForcing.Input input = new TornadoForcing.Input(
            0.675D,
            StormRotation.Stage.MATURE,
            0.0D,
            0.45D,
            0.0D,
            0.0D,
            0.40D,
            0.0D,
            125.0D,
            21.0D,
            0.525D,
            0.675D,
            0.40D,
            0.50D,
            0.70D,
            200.0D,
            LifecycleStage.MATURE,
            true,
            true,
            MoverHand.RIGHT,
            true);

        TornadoForcing.Result result = TornadoForcing.compute(input);

        assertEquals(0.5D, result.srhTerm, EPS);
        assertEquals(0.5D, result.shearTerm, EPS);
        assertEquals(0.5D, result.moistTerm, EPS);
        assertEquals(0.5D, result.mesoTerm, EPS);
        assertEquals(0.5D, result.rfdTerm, EPS);
        assertEquals(0.5D, result.lowLevel, EPS);
        assertEquals(0.0D, result.occlusionWindow, EPS);
        assertEquals(0.725D, result.coldPenalty, EPS);
        assertEquals(0.825D, result.downdraftBoost, EPS);
        assertEquals(0.725D, result.inflowTerm, EPS);
        assertEquals(0.190801875D, result.forcing01, EPS);
        assertEquals(0.5D, result.srhTerm(), EPS);
        assertTrue(result.gatesOk);
        assertTrue(result.gatesOk());
        assertEquals("eligible", result.reason);
        assertEquals("eligible", result.reason());
        assertTrue(
            result.toString()
                .contains("0.190801875"));
    }

    @Test
    public void favorableInputsSaturateAndOcclusionWindowPeaksThenFades() {
        TornadoForcing.Result peak = TornadoForcing.compute(saturatedInput(0.55D));
        assertEquals(1.0D, peak.srhTerm, EPS);
        assertEquals(1.0D, peak.shearTerm, EPS);
        assertEquals(1.0D, peak.moistTerm, EPS);
        assertEquals(1.0D, peak.mesoTerm, EPS);
        assertEquals(1.0D, peak.rfdTerm, EPS);
        assertEquals(1.0D, peak.lowLevel, EPS);
        assertEquals(1.0D, peak.occlusionWindow, EPS);
        assertEquals(1.0D, peak.coldPenalty, EPS);
        assertEquals(1.0D, peak.downdraftBoost, EPS);
        assertEquals(1.0D, peak.inflowTerm, EPS);
        assertEquals(1.0D, peak.forcing01, EPS);
        assertTrue(peak.gatesOk);

        assertEquals(1.0D, TornadoForcing.compute(saturatedInput(0.80D)).occlusionWindow, EPS);
        assertEquals(0.45D, TornadoForcing.compute(saturatedInput(1.0D)).occlusionWindow, EPS);
        double beforePeak = TornadoForcing.compute(saturatedInput(0.35D)).occlusionWindow;
        assertTrue(beforePeak > 0.0D && beforePeak < 1.0D);
        assertTrue(TornadoForcing.compute(saturatedInput(1.0D)).forcing01 < peak.forcing01);

        TornadoForcing.Input cold = input(
            0.85D,
            StormRotation.Stage.MATURE,
            0.55D,
            0.70D,
            0.65D,
            200.0D,
            30.0D,
            0.70D,
            0.90D,
            0.65D,
            0.80D,
            200.0D,
            LifecycleStage.MATURE,
            true,
            true,
            MoverHand.RIGHT,
            true);
        TornadoForcing.Result coldResult = TornadoForcing.compute(cold);
        assertEquals(0.45D, coldResult.coldPenalty, EPS);
        assertTrue(coldResult.forcing01 < 1.0D);
    }

    @Test
    public void forcingRisesWithEachFavorableIngredientAndFallsWithColdPool() {
        assertTrue(
            forcing(variant(0.65D, 0.35D, 0.50D, 100.0D, 30.0D, 0.50D, 0.20D, 0.40D))
                > forcing(variant(0.65D, 0.35D, 0.50D, 100.0D, 12.0D, 0.50D, 0.20D, 0.40D)));
        assertTrue(
            forcing(variant(0.65D, 0.35D, 0.50D, 200.0D, 20.0D, 0.50D, 0.20D, 0.40D))
                > forcing(variant(0.65D, 0.35D, 0.50D, 50.0D, 20.0D, 0.50D, 0.20D, 0.40D)));
        assertTrue(
            forcing(variant(0.65D, 0.35D, 0.50D, 100.0D, 20.0D, 0.70D, 0.20D, 0.40D))
                > forcing(variant(0.65D, 0.35D, 0.50D, 100.0D, 20.0D, 0.35D, 0.20D, 0.40D)));
        assertTrue(
            forcing(variant(0.85D, 0.35D, 0.50D, 100.0D, 20.0D, 0.50D, 0.20D, 0.40D))
                > forcing(variant(0.50D, 0.35D, 0.50D, 100.0D, 20.0D, 0.50D, 0.20D, 0.40D)));
        assertTrue(
            forcing(variant(0.65D, 0.70D, 0.50D, 100.0D, 20.0D, 0.50D, 0.20D, 0.40D))
                > forcing(variant(0.65D, 0.20D, 0.50D, 100.0D, 20.0D, 0.50D, 0.20D, 0.40D)));
        assertTrue(
            forcing(variant(0.65D, 0.35D, 0.65D, 100.0D, 20.0D, 0.50D, 0.20D, 0.40D))
                > forcing(variant(0.65D, 0.35D, 0.15D, 100.0D, 20.0D, 0.50D, 0.20D, 0.40D)));
        assertTrue(
            forcing(variant(0.65D, 0.35D, 0.50D, 100.0D, 20.0D, 0.50D, 0.20D, 0.65D))
                > forcing(variant(0.65D, 0.35D, 0.50D, 100.0D, 20.0D, 0.50D, 0.20D, 0.15D)));
        assertTrue(
            forcing(variant(0.65D, 0.35D, 0.50D, 100.0D, 20.0D, 0.50D, 0.45D, 0.40D))
                > forcing(variant(0.65D, 0.35D, 0.50D, 100.0D, 20.0D, 0.50D, 0.90D, 0.40D)));
    }

    @Test
    public void allGatesMustPassForEligibility() {
        SimulationConfig config = SimulationConfig.defaults();
        TornadoForcing.Result good = TornadoForcing.compute(goodInput(), config);
        assertTrue(good.gatesOk);
        assertEquals("eligible", good.reason);

        assertDenied(TornadoForcing.compute(goodInput(), null), "tornadoes-disabled");
        assertDenied(
            TornadoForcing.compute(
                input(
                    0.65D,
                    StormRotation.Stage.MATURE,
                    0.0D,
                    0.35D,
                    0.50D,
                    100.0D,
                    20.0D,
                    0.50D,
                    0.20D,
                    0.40D,
                    0.70D,
                    200.0D,
                    LifecycleStage.MATURE,
                    true,
                    true,
                    MoverHand.RIGHT,
                    false),
                config),
            "supercell-dynamics-disabled");
        assertDenied(
            TornadoForcing.compute(
                input(
                    0.65D,
                    StormRotation.Stage.MATURE,
                    0.0D,
                    0.35D,
                    0.50D,
                    100.0D,
                    20.0D,
                    0.50D,
                    0.20D,
                    0.40D,
                    0.70D,
                    200.0D,
                    LifecycleStage.MATURE,
                    true,
                    false,
                    MoverHand.RIGHT,
                    true),
                config),
            "kinematics-unavailable");

        for (StormRotation.Stage stage : StormRotation.Stage.values()) {
            TornadoForcing.Result result = TornadoForcing.compute(
                input(
                    0.65D,
                    stage,
                    0.0D,
                    0.35D,
                    0.50D,
                    100.0D,
                    20.0D,
                    0.50D,
                    0.20D,
                    0.40D,
                    0.70D,
                    200.0D,
                    LifecycleStage.MATURE,
                    true,
                    true,
                    MoverHand.RIGHT,
                    true),
                config);
            boolean allowed = stage == StormRotation.Stage.MATURE || stage == StormRotation.Stage.OCCLUDING;
            assertEquals("stage " + stage, allowed, result.gatesOk);
            if (!allowed) assertEquals("mesocyclone-not-mature-or-occluding", result.reason);
        }

        assertDenied(
            TornadoForcing.compute(
                input(
                    0.65D,
                    StormRotation.Stage.MATURE,
                    0.0D,
                    0.35D,
                    0.50D,
                    100.0D,
                    20.0D,
                    0.50D,
                    0.20D,
                    0.40D,
                    0.70D,
                    200.0D,
                    LifecycleStage.FORMING,
                    true,
                    true,
                    MoverHand.RIGHT,
                    true),
                config),
            "lifecycle-not-mature");
        assertDenied(
            TornadoForcing.compute(
                input(
                    0.65D,
                    StormRotation.Stage.MATURE,
                    0.0D,
                    0.35D,
                    0.50D,
                    100.0D,
                    20.0D,
                    0.50D,
                    0.20D,
                    0.40D,
                    0.70D,
                    200.0D,
                    LifecycleStage.DISSIPATING,
                    true,
                    true,
                    MoverHand.RIGHT,
                    true),
                config),
            "lifecycle-not-mature");
        assertDenied(
            TornadoForcing.compute(
                input(
                    0.65D,
                    StormRotation.Stage.MATURE,
                    0.0D,
                    0.35D,
                    0.50D,
                    100.0D,
                    20.0D,
                    0.50D,
                    0.20D,
                    0.40D,
                    0.70D,
                    200.0D,
                    LifecycleStage.MATURE,
                    false,
                    true,
                    MoverHand.RIGHT,
                    true),
                config),
            "storm-not-simulated");
        assertDenied(
            TornadoForcing.compute(
                input(
                    0.65D,
                    StormRotation.Stage.MATURE,
                    0.0D,
                    0.35D,
                    0.50D,
                    100.0D,
                    20.0D,
                    0.50D,
                    0.20D,
                    0.40D,
                    0.70D,
                    200.0D,
                    LifecycleStage.MATURE,
                    true,
                    true,
                    MoverHand.NONE,
                    true),
                config),
            "no-hand");
    }

    @Test
    public void thresholdAndGeometryGatesEnforceExactBoundaries() {
        SimulationConfig config = SimulationConfig.defaults();
        assertThresholdBoundary(config, "parent-rotation-too-low", config.tornadoMinRotation());
        assertThresholdBoundary(config, "rfd-too-low", config.tornadoMinRfd());
        assertThresholdBoundary(config, "srh-too-low", config.tornadoMinSrh0to1());
        assertThresholdBoundary(config, "bulk-shear-too-low", config.tornadoMinBulkShearMps());
        assertThresholdBoundary(config, "moisture-too-low", config.tornadoMinMoisture());

        TornadoForcing.Result smallRadius = TornadoForcing.compute(
            input(
                0.65D,
                StormRotation.Stage.MATURE,
                0.0D,
                0.35D,
                0.50D,
                100.0D,
                20.0D,
                0.50D,
                0.20D,
                0.40D,
                0.70D,
                79.999D,
                LifecycleStage.MATURE,
                true,
                true,
                MoverHand.RIGHT,
                true),
            config);
        assertDenied(smallRadius, "storm-radius-too-small");
        assertTrue(
            TornadoForcing.compute(
                input(
                    0.65D,
                    StormRotation.Stage.MATURE,
                    0.0D,
                    0.35D,
                    0.50D,
                    100.0D,
                    20.0D,
                    0.50D,
                    0.20D,
                    0.40D,
                    0.70D,
                    80.0D,
                    LifecycleStage.MATURE,
                    true,
                    true,
                    MoverHand.RIGHT,
                    true),
                config).gatesOk);

        TornadoForcing.Result weakIntensity = TornadoForcing.compute(
            input(
                0.65D,
                StormRotation.Stage.MATURE,
                0.0D,
                0.35D,
                0.50D,
                100.0D,
                20.0D,
                0.50D,
                0.20D,
                0.40D,
                0.449D,
                200.0D,
                LifecycleStage.MATURE,
                true,
                true,
                MoverHand.RIGHT,
                true),
            config);
        assertDenied(weakIntensity, "intensity-too-low");
        assertTrue(
            TornadoForcing.compute(
                input(
                    0.65D,
                    StormRotation.Stage.MATURE,
                    0.0D,
                    0.35D,
                    0.50D,
                    100.0D,
                    20.0D,
                    0.50D,
                    0.20D,
                    0.40D,
                    0.45D,
                    200.0D,
                    LifecycleStage.MATURE,
                    true,
                    true,
                    MoverHand.RIGHT,
                    true),
                config).gatesOk);
    }

    @Test
    public void forcingIsStillComputedWhenGatesFail() {
        TornadoForcing.Result disabled = TornadoForcing
            .compute(saturatedInput(0.55D), false, 0.55D, 0.20D, 75.0D, 15.0D, 0.35D);
        assertFalse(disabled.gatesOk);
        assertEquals("tornadoes-disabled", disabled.reason);
        assertEquals(1.0D, disabled.forcing01, EPS);
    }

    @Test
    public void nullInputAndDeniedResultsAreSafe() {
        TornadoForcing.Result nullInput = TornadoForcing.compute(null, SimulationConfig.defaults());
        assertFalse(nullInput.gatesOk);
        assertEquals("no-input", nullInput.reason);
        assertFinite(nullInput);

        TornadoForcing.Result denied = TornadoForcing.Result.denied("custom");
        assertFalse(denied.gatesOk);
        assertEquals("custom", denied.reason);
        assertEquals(0.0D, denied.forcing01, EPS);
        assertEquals(1.0D, denied.coldPenalty, EPS);
        assertNotEquals("eligible", denied.reason);
    }

    private static void assertThresholdBoundary(SimulationConfig config, String reason, double boundary) {
        TornadoForcing.Result atBoundary = TornadoForcing.compute(thresholdInput(reason, boundary), config);
        assertTrue("expected " + reason + " boundary to pass", atBoundary.gatesOk);
        TornadoForcing.Result below = TornadoForcing.compute(thresholdInput(reason, Math.nextDown(boundary)), config);
        assertDenied(below, reason);
    }

    private static TornadoForcing.Input thresholdInput(String reason, double value) {
        double parent = "parent-rotation-too-low".equals(reason) ? value : 0.65D;
        double rfd = "rfd-too-low".equals(reason) ? value : 0.35D;
        double srh = "srh-too-low".equals(reason) ? value : 100.0D;
        double shear = "bulk-shear-too-low".equals(reason) ? value : 20.0D;
        double moisture = "moisture-too-low".equals(reason) ? value : 0.50D;
        return input(
            parent,
            StormRotation.Stage.MATURE,
            0.0D,
            rfd,
            0.50D,
            srh,
            shear,
            moisture,
            0.20D,
            0.40D,
            0.70D,
            200.0D,
            LifecycleStage.MATURE,
            true,
            true,
            MoverHand.RIGHT,
            true);
    }

    private static double forcing(TornadoForcing.Input input) {
        return TornadoForcing.compute(input, SimulationConfig.defaults()).forcing01;
    }

    private static TornadoForcing.Input saturatedInput(double occlusion01) {
        return input(
            0.85D,
            StormRotation.Stage.MATURE,
            occlusion01,
            0.70D,
            0.65D,
            200.0D,
            30.0D,
            0.70D,
            0.45D,
            0.65D,
            0.80D,
            200.0D,
            LifecycleStage.MATURE,
            true,
            true,
            MoverHand.RIGHT,
            true);
    }

    private static TornadoForcing.Input goodInput() {
        return input(
            0.65D,
            StormRotation.Stage.MATURE,
            0.0D,
            0.35D,
            0.50D,
            100.0D,
            20.0D,
            0.50D,
            0.20D,
            0.40D,
            0.70D,
            200.0D,
            LifecycleStage.MATURE,
            true,
            true,
            MoverHand.RIGHT,
            true);
    }

    private static TornadoForcing.Input variant(double parentRotation, double rfd, double inflow, double srh,
        double shear, double moisture, double coldPool, double downdraft) {
        return input(
            parentRotation,
            StormRotation.Stage.MATURE,
            0.0D,
            rfd,
            inflow,
            srh,
            shear,
            moisture,
            coldPool,
            downdraft,
            0.70D,
            200.0D,
            LifecycleStage.MATURE,
            true,
            true,
            MoverHand.RIGHT,
            true);
    }

    private static TornadoForcing.Input input(double parentRotation, StormRotation.Stage mesoStage, double occlusion,
        double rfd, double inflow, double srh, double shear, double moisture, double coldPool, double downdraft,
        double intensity, double radius, LifecycleStage lifecycle, boolean simulated, boolean kinematics,
        MoverHand hand, boolean supercell) {
        return new TornadoForcing.Input(
            parentRotation,
            mesoStage,
            occlusion,
            rfd,
            0.20D,
            0.20D,
            inflow,
            0.10D,
            srh,
            shear,
            moisture,
            coldPool,
            downdraft,
            0.50D,
            intensity,
            radius,
            lifecycle,
            simulated,
            kinematics,
            hand,
            supercell);
    }

    private static void assertDifferenceInRange(double value) {
        assertTrue(Double.isFinite(value));
        assertTrue(value >= 0.0D && value <= 1.0D);
    }

    private static void assertFinite(TornadoForcing.Result result) {
        assertDifferenceInRange(result.srhTerm);
        assertDifferenceInRange(result.shearTerm);
        assertDifferenceInRange(result.moistTerm);
        assertDifferenceInRange(result.mesoTerm);
        assertDifferenceInRange(result.rfdTerm);
        assertDifferenceInRange(result.lowLevel);
        assertDifferenceInRange(result.occlusionWindow);
        assertDifferenceInRange(result.coldPenalty);
        assertDifferenceInRange(result.downdraftBoost);
        assertDifferenceInRange(result.inflowTerm);
        assertDifferenceInRange(result.forcing01);
    }

    private static void assertDenied(TornadoForcing.Result result, String reason) {
        assertFalse(reason, result.gatesOk);
        assertEquals(reason, result.reason);
    }
}
