package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupercellSplitPolicyTest {

    @Test
    public void eligibleWhenAllConditionsHold() {
        StormRotation rotation = rotation(StormRotation.Stage.MATURE, 0.70D);
        StormKinematics kinematics = kinematics(MoverHand.RIGHT, 25.0D, 30.0D, 100.0D, 20.0D);
        SupercellSplitPolicy.Decision decision = eligible(rotation, kinematics, MoverHand.RIGHT);
        assertTrue(decision.eligible);
        assertTrue(decision.eligible());
        assertEquals(MoverHand.RIGHT, decision.favoredHand);
        assertEquals(MoverHand.LEFT, decision.childHand);
        assertEquals(decision.favoredHand, decision.favoredHand());
        assertEquals(decision.childHand, decision.childHand());
        assertNotNull(decision.reason);
        assertFalse(decision.reason.isEmpty());
        assertEquals(decision.reason, decision.reason());
        assertTrue(
            decision.toString()
                .contains("eligible"));
    }

    @Test
    public void mirroredHandsFollowLatchedHand() {
        StormRotation rotation = rotation(StormRotation.Stage.MATURE, 0.70D);
        SupercellSplitPolicy.Decision right = eligible(
            rotation,
            kinematics(MoverHand.RIGHT, 26.0D, 35.0D, 110.0D, 15.0D),
            MoverHand.RIGHT);
        assertTrue(right.eligible);
        assertEquals(MoverHand.RIGHT, right.favoredHand);
        assertEquals(MoverHand.LEFT, right.childHand);

        SupercellSplitPolicy.Decision left = eligible(
            rotation,
            kinematics(MoverHand.LEFT, 26.0D, 35.0D, 15.0D, 110.0D),
            MoverHand.LEFT);
        assertTrue(left.eligible);
        assertEquals(MoverHand.LEFT, left.favoredHand);
        assertEquals(MoverHand.RIGHT, left.childHand);

        // Backing flow gives negative directional shear; eligibility uses the absolute turn.
        SupercellSplitPolicy.Decision backingLeft = eligible(
            rotation,
            kinematics(MoverHand.LEFT, 26.0D, -35.0D, 15.0D, 110.0D),
            MoverHand.LEFT);
        assertTrue(backingLeft.eligible);
        assertEquals(MoverHand.LEFT, backingLeft.favoredHand);
        assertEquals(MoverHand.RIGHT, backingLeft.childHand);
    }

    @Test
    public void eachThresholdIsEnforcedExactly() {
        StormRotation mature = rotation(StormRotation.Stage.MATURE, 0.70D);
        StormKinematics goodKin = kinematics(MoverHand.RIGHT, 25.0D, 30.0D, 100.0D, 20.0D);

        assertFalse(
            evaluate(
                false,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        for (StormMode mode : StormMode.values()) {
            if (mode == StormMode.SUPERCELL) continue;
            assertFalse(
                "mode " + mode,
                evaluate(
                    true,
                    mode,
                    mature,
                    goodKin,
                    MoverHand.RIGHT,
                    LifecycleStage.MATURE,
                    200.0D,
                    1200.0D,
                    0.50D,
                    0.50D,
                    0.0D,
                    0,
                    1,
                    0,
                    1).eligible);
        }
        for (StormRotation.Stage stage : StormRotation.Stage.values()) {
            if (stage == StormRotation.Stage.MATURE) continue;
            assertFalse("stage " + stage, eligible(rotation(stage, 0.70D), goodKin, MoverHand.RIGHT).eligible);
        }

        assertFalse(eligible(rotation(StormRotation.Stage.MATURE, 0.599D), goodKin, MoverHand.RIGHT).eligible);
        assertTrue(eligible(rotation(StormRotation.Stage.MATURE, 0.60D), goodKin, MoverHand.RIGHT).eligible);
        assertFalse(eligible(null, goodKin, MoverHand.RIGHT).eligible);

        assertFalse(eligible(mature, null, MoverHand.RIGHT).eligible);
        assertFalse(eligible(mature, StormKinematics.legacy(new WindVector(5.0D, 0.0D)), MoverHand.RIGHT).eligible);
        assertFalse(eligible(mature, goodKin, MoverHand.NONE).eligible);
        assertFalse(eligible(mature, goodKin, null).eligible);
        // A latched hand is sufficient even when the kinematics prefers no hand.
        assertTrue(eligible(mature, kinematics(MoverHand.NONE, 25.0D, 30.0D, 100.0D, 20.0D), MoverHand.RIGHT).eligible);

        assertFalse(
            eligible(mature, kinematics(MoverHand.RIGHT, 19.9D, 30.0D, 100.0D, 20.0D), MoverHand.RIGHT).eligible);
        assertTrue(
            eligible(mature, kinematics(MoverHand.RIGHT, 20.0D, 30.0D, 100.0D, 20.0D), MoverHand.RIGHT).eligible);
        assertFalse(
            eligible(mature, kinematics(MoverHand.RIGHT, 25.0D, 24.9D, 100.0D, 20.0D), MoverHand.RIGHT).eligible);
        assertTrue(
            eligible(mature, kinematics(MoverHand.RIGHT, 25.0D, 25.0D, 100.0D, 20.0D), MoverHand.RIGHT).eligible);
        assertFalse(
            eligible(mature, kinematics(MoverHand.RIGHT, 25.0D, -24.9D, 100.0D, 20.0D), MoverHand.RIGHT).eligible);
        assertTrue(
            eligible(mature, kinematics(MoverHand.RIGHT, 25.0D, -25.0D, 100.0D, 20.0D), MoverHand.RIGHT).eligible);
        assertFalse(
            eligible(mature, kinematics(MoverHand.RIGHT, 25.0D, 30.0D, 79.9D, 20.0D), MoverHand.RIGHT).eligible);
        assertTrue(eligible(mature, kinematics(MoverHand.RIGHT, 25.0D, 30.0D, 80.0D, 20.0D), MoverHand.RIGHT).eligible);
        // The preferred hand's 0-3 km SRH is checked, not the other hand's larger value.
        assertFalse(
            eligible(mature, kinematics(MoverHand.RIGHT, 25.0D, 30.0D, 79.0D, 400.0D), MoverHand.RIGHT).eligible);
        assertFalse(eligible(mature, kinematics(MoverHand.LEFT, 25.0D, 30.0D, 400.0D, 79.0D), MoverHand.LEFT).eligible);

        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.FORMING,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.DISSIPATING,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                null,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);

        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                179.9D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertTrue(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                180.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                899.9D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertTrue(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                900.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);

        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.349D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertTrue(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.35D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);

        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.199D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertTrue(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.20D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertTrue(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.80D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.801D,
                0.0D,
                0,
                1,
                0,
                1).eligible);

        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.01D,
                0,
                1,
                0,
                1).eligible);
        assertTrue(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertTrue(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                -5.0D,
                0,
                1,
                0,
                1).eligible);

        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                1,
                1,
                0,
                1).eligible);
        assertTrue(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                0,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                2,
                2,
                0,
                1).eligible);

        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                1,
                1).eligible);
        assertTrue(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                0).eligible);

        // Non-finite numeric inputs never pass.
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                Double.NaN,
                1200.0D,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                Double.NaN,
                0.50D,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                Double.NaN,
                0.50D,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                Double.NaN,
                0.0D,
                0,
                1,
                0,
                1).eligible);
        assertFalse(
            evaluate(
                true,
                StormMode.SUPERCELL,
                mature,
                goodKin,
                MoverHand.RIGHT,
                LifecycleStage.MATURE,
                200.0D,
                1200.0D,
                0.50D,
                0.50D,
                Double.NaN,
                0,
                1,
                0,
                1).eligible);
    }

    @Test
    public void noSplitWithoutProfileHandOrVeering() {
        StormRotation mature = rotation(StormRotation.Stage.MATURE, 0.70D);

        SupercellSplitPolicy.Decision noProfile = eligible(
            mature,
            StormKinematics.legacy(new WindVector(6.0D, 0.0D)),
            MoverHand.RIGHT);
        assertFalse(noProfile.eligible);
        assertEquals(MoverHand.NONE, noProfile.favoredHand);
        assertEquals(MoverHand.NONE, noProfile.childHand);
        assertFalse(noProfile.reason.isEmpty());

        SupercellSplitPolicy.Decision noHand = eligible(
            mature,
            kinematics(MoverHand.RIGHT, 25.0D, 30.0D, 100.0D, 20.0D),
            MoverHand.NONE);
        assertFalse(noHand.eligible);
        assertEquals(MoverHand.NONE, noHand.favoredHand);
        assertEquals(MoverHand.NONE, noHand.childHand);

        // No preferred hand in the kinematics does not deny a latched hand; the latched hand is favored.
        SupercellSplitPolicy.Decision noPreferred = eligible(
            mature,
            kinematics(MoverHand.NONE, 25.0D, 30.0D, 100.0D, 100.0D),
            MoverHand.RIGHT);
        assertTrue(noPreferred.eligible);
        assertEquals(MoverHand.RIGHT, noPreferred.favoredHand);
        assertEquals(MoverHand.LEFT, noPreferred.childHand);

        SupercellSplitPolicy.Decision noVeering = eligible(
            mature,
            kinematics(MoverHand.RIGHT, 25.0D, 0.0D, 100.0D, 20.0D),
            MoverHand.RIGHT);
        assertFalse(noVeering.eligible);

        SupercellSplitPolicy.Decision noSrh = eligible(
            mature,
            kinematics(MoverHand.RIGHT, 25.0D, 30.0D, 0.0D, 0.0D),
            MoverHand.RIGHT);
        assertFalse(noSrh.eligible);
    }

    @Test
    public void latchedHandGovernsFavoredChildAndSrhWhenPreferredDiffers() {
        StormRotation rotation = rotation(StormRotation.Stage.MATURE, 0.70D);
        // Kinematics prefers LEFT, but the latched mover hand is RIGHT. The right-hand SRH (100) is sufficient
        // while the left-hand SRH (20) would not be.
        SupercellSplitPolicy.Decision rightLatched = eligible(
            rotation,
            kinematics(MoverHand.LEFT, 25.0D, 30.0D, 100.0D, 20.0D),
            MoverHand.RIGHT);
        assertTrue(rightLatched.eligible);
        assertEquals(MoverHand.RIGHT, rightLatched.favoredHand);
        assertEquals(MoverHand.LEFT, rightLatched.childHand);

        // With the right-hand SRH just below the threshold, the much larger left-hand SRH must not rescue it.
        SupercellSplitPolicy.Decision weakRight = eligible(
            rotation,
            kinematics(MoverHand.LEFT, 25.0D, 30.0D, 79.9D, 400.0D),
            MoverHand.RIGHT);
        assertFalse(weakRight.eligible);
        assertEquals(MoverHand.NONE, weakRight.favoredHand);
        assertEquals(MoverHand.NONE, weakRight.childHand);

        // Mirrored: latched LEFT with a LEFT-preferring profile ignored in favor of the latch itself.
        SupercellSplitPolicy.Decision leftLatched = eligible(
            rotation,
            kinematics(MoverHand.RIGHT, 25.0D, 30.0D, 20.0D, 110.0D),
            MoverHand.LEFT);
        assertTrue(leftLatched.eligible);
        assertEquals(MoverHand.LEFT, leftLatched.favoredHand);
        assertEquals(MoverHand.RIGHT, leftLatched.childHand);
    }

    @Test
    public void evaluateIsDeterministicAndDoesNotMutateState() {
        StormRotation rotation = rotation(StormRotation.Stage.MATURE, 0.70D);
        StormRotation.Snapshot rotationBefore = rotation.snapshot();
        StormKinematics kinematics = kinematics(MoverHand.RIGHT, 25.0D, 30.0D, 100.0D, 20.0D);
        StormKinematics.Snapshot kinematicsBefore = kinematics.snapshot();

        SupercellSplitPolicy.Decision first = eligible(rotation, kinematics, MoverHand.RIGHT);
        assertTrue(first.eligible);
        for (int i = 0; i < 100; i++) {
            SupercellSplitPolicy.Decision again = eligible(rotation, kinematics, MoverHand.RIGHT);
            assertEquals(first.eligible, again.eligible);
            assertEquals(first.favoredHand, again.favoredHand);
            assertEquals(first.childHand, again.childHand);
            assertEquals(first.reason, again.reason);
        }

        assertRotationEquals(rotationBefore, rotation.snapshot());
        StormKinematics.Snapshot kinematicsAfter = kinematics.snapshot();
        assertEquals(kinematicsBefore.available, kinematicsAfter.available);
        assertEquals(kinematicsBefore.bulkShear0to6Mps, kinematicsAfter.bulkShear0to6Mps, 0.0D);
        assertEquals(kinematicsBefore.directionalShearDegrees, kinematicsAfter.directionalShearDegrees, 0.0D);
        assertEquals(kinematicsBefore.srhRight03, kinematicsAfter.srhRight03, 0.0D);
        assertEquals(kinematicsBefore.srhLeft03, kinematicsAfter.srhLeft03, 0.0D);
        assertEquals(kinematicsBefore.preferredHand, kinematicsAfter.preferredHand);
    }

    @Test
    public void decisionSanitizesNulls() {
        SupercellSplitPolicy.Decision denied = new SupercellSplitPolicy.Decision(
            false,
            MoverHand.RIGHT,
            MoverHand.LEFT,
            null);
        assertFalse(denied.eligible);
        assertEquals(MoverHand.NONE, denied.favoredHand);
        assertEquals(MoverHand.NONE, denied.childHand);
        assertEquals("", denied.reason);

        SupercellSplitPolicy.Decision eligible = new SupercellSplitPolicy.Decision(
            true,
            MoverHand.RIGHT,
            MoverHand.LEFT,
            "ok");
        assertTrue(eligible.eligible);
        assertEquals(MoverHand.RIGHT, eligible.favoredHand);
        assertEquals(MoverHand.LEFT, eligible.childHand);
        assertEquals("ok", eligible.reason);

        SupercellSplitPolicy.Decision directDenied = SupercellSplitPolicy.Decision.denied(null);
        assertFalse(directDenied.eligible);
        assertEquals("", directDenied.reason);
    }

    private static SupercellSplitPolicy.Decision eligible(StormRotation rotation, StormKinematics kinematics,
        MoverHand hand) {
        return evaluate(
            true,
            StormMode.SUPERCELL,
            rotation,
            kinematics,
            hand,
            LifecycleStage.MATURE,
            200.0D,
            1200.0D,
            0.50D,
            0.50D,
            0.0D,
            0,
            1,
            0,
            1);
    }

    private static SupercellSplitPolicy.Decision evaluate(boolean dynamicsEnabled, StormMode mode,
        StormRotation rotation, StormKinematics kinematics, MoverHand hand, LifecycleStage lifecycleStage,
        double ageSeconds, double remainingSeconds, double precipitation01, double coldPool01,
        double splitCooldownSeconds, int splitGeneration, int maxSplitGeneration, int splitsUsed,
        int maxSplitsPerStorm) {
        return SupercellSplitPolicy.evaluate(
            dynamicsEnabled,
            mode,
            rotation,
            kinematics,
            hand,
            lifecycleStage,
            ageSeconds,
            remainingSeconds,
            precipitation01,
            coldPool01,
            splitCooldownSeconds,
            splitGeneration,
            maxSplitGeneration,
            splitsUsed,
            maxSplitsPerStorm);
    }

    private static StormRotation rotation(StormRotation.Stage stage, double strength) {
        return StormRotation.fromSnapshot(
            new StormRotation.Snapshot(
                stage,
                strength,
                220.0D,
                12.0D,
                -8.0D,
                0.25D,
                0.20D,
                0.30D,
                0.25D,
                0.45D,
                0.35D,
                0.30D,
                0.70D,
                120.0D,
                90.0D,
                2));
    }

    private static StormKinematics kinematics(MoverHand preferred, double bulkShearMps, double directionalShearDegrees,
        double srhRight03, double srhLeft03) {
        WindVector shear = new WindVector(bulkShearMps, 0.0D);
        WindVector mean = new WindVector(10.0D, 0.0D);
        return StormKinematics.fromSnapshot(
            new StormKinematics.Snapshot(
                true,
                6000.0D,
                WindVector.ZERO,
                mean,
                shear,
                bulkShearMps,
                mean,
                mean,
                directionalShearDegrees,
                new WindVector(5.0D, -5.0D),
                new WindVector(5.0D, 5.0D),
                srhRight03 * 0.5D,
                srhRight03,
                srhLeft03 * 0.5D,
                srhLeft03,
                preferred,
                7.5D));
    }

    private static void assertRotationEquals(StormRotation.Snapshot expected, StormRotation.Snapshot actual) {
        assertEquals(expected.stage, actual.stage);
        assertEquals(expected.updraftRotation01, actual.updraftRotation01, 0.0D);
        assertEquals(expected.mesocycloneRadiusMeters, actual.mesocycloneRadiusMeters, 0.0D);
        assertEquals(expected.tiltX, actual.tiltX, 0.0D);
        assertEquals(expected.tiltZ, actual.tiltZ, 0.0D);
        assertEquals(expected.occlusion01, actual.occlusion01, 0.0D);
        assertEquals(expected.rfdNotch01, actual.rfdNotch01, 0.0D);
        assertEquals(expected.hookEcho01, actual.hookEcho01, 0.0D);
        assertEquals(expected.wallCloud01, actual.wallCloud01, 0.0D);
        assertEquals(expected.inflow01, actual.inflow01, 0.0D);
        assertEquals(expected.outflow01, actual.outflow01, 0.0D);
        assertEquals(expected.overshootingTop01, actual.overshootingTop01, 0.0D);
        assertEquals(expected.forcing01, actual.forcing01, 0.0D);
        assertEquals(expected.stageSeconds, actual.stageSeconds, 0.0D);
        assertEquals(expected.favorableSeconds, actual.favorableSeconds, 0.0D);
        assertEquals(expected.transitionCount, actual.transitionCount);
    }
}
