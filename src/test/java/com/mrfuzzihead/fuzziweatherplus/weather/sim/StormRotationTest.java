package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class StormRotationTest {

    private static final double EPS = 1.0E-9D;

    @Test
    public void freshAndDormantModelsStartNascentWithZeroStrength() {
        StormRotation fresh = new StormRotation();
        StormRotation dormant = StormRotation.dormant();
        for (StormRotation rotation : new StormRotation[] { fresh, dormant }) {
            assertEquals(StormRotation.Stage.NASCENT, rotation.stage());
            assertEquals(0.0D, rotation.updraftRotation01(), 0.0D);
            assertEquals(0.0D, rotation.strength(), 0.0D);
            assertEquals(StormRotation.MIN_MESOCYCLONE_RADIUS_METERS, rotation.mesocycloneRadiusMeters(), 0.0D);
            assertEquals(0.0D, rotation.occlusion01(), 0.0D);
            assertEquals(0.0D, rotation.forcing01(), 0.0D);
            assertEquals(0.0D, rotation.stageSeconds(), 0.0D);
            assertEquals(0.0D, rotation.favorableSeconds(), 0.0D);
            assertEquals(0, rotation.transitionCount());
            assertEquals(0.0D, rotation.tiltLean01(), 0.0D);
            assertBounds(rotation);
        }
        StormRotation fromNull = StormRotation.fromSnapshot(null);
        assertRotationEquals(fresh, fromNull);
    }

    @Test
    public void forcingIncreasesWithCapeShearSrhAndVeering() {
        StormKinematics baseKin = favorableKinematics();
        StormRotation.Input base = input(
            true,
            MoverHand.RIGHT,
            2200.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            baseKin);
        double baseline = forcingOf(base);
        assertTrue(baseline > 0.4D && baseline <= 1.0D);

        double capeLow = forcingOf(
            input(
                true,
                MoverHand.RIGHT,
                900.0D,
                28.0D,
                0.85D,
                0.10D,
                0.20D,
                0.35D,
                0.85D,
                900.0D,
                LifecycleStage.MATURE,
                baseKin));
        double capeMid = forcingOf(
            input(
                true,
                MoverHand.RIGHT,
                1700.0D,
                28.0D,
                0.85D,
                0.10D,
                0.20D,
                0.35D,
                0.85D,
                900.0D,
                LifecycleStage.MATURE,
                baseKin));
        double capeHigh = forcingOf(
            input(
                true,
                MoverHand.RIGHT,
                2600.0D,
                28.0D,
                0.85D,
                0.10D,
                0.20D,
                0.35D,
                0.85D,
                900.0D,
                LifecycleStage.MATURE,
                baseKin));
        double capeMax = forcingOf(
            input(
                true,
                MoverHand.RIGHT,
                3400.0D,
                28.0D,
                0.85D,
                0.10D,
                0.20D,
                0.35D,
                0.85D,
                900.0D,
                LifecycleStage.MATURE,
                baseKin));
        assertTrue(capeLow < capeMid);
        assertTrue(capeMid < capeHigh);
        assertTrue(capeHigh < capeMax);

        double shearLow = forcingOf(shearInput(14.0D));
        double shearMid = forcingOf(shearInput(22.0D));
        double shearHigh = forcingOf(shearInput(28.0D));
        double shearMax = forcingOf(shearInput(36.0D));
        assertTrue(shearLow < shearMid);
        assertTrue(shearMid < shearHigh);
        assertTrue(shearHigh < shearMax);

        double srhLow = forcingOf(srhInput(40.0D));
        double srhMid = forcingOf(srhInput(120.0D));
        double srhHigh = forcingOf(srhInput(170.0D));
        double srhMax = forcingOf(srhInput(260.0D));
        assertTrue(srhLow < srhMid);
        assertTrue(srhMid < srhHigh);
        assertTrue(srhHigh < srhMax);

        double veerLow = forcingOf(veerInput(10.0D));
        double veerMid = forcingOf(veerInput(30.0D));
        double veerHigh = forcingOf(veerInput(50.0D));
        double veerMax = forcingOf(veerInput(80.0D));
        assertTrue(veerLow < veerMid);
        assertTrue(veerMid < veerHigh);
        assertTrue(veerHigh < veerMax);
    }

    @Test
    public void forcingDecreasesWithColdPoolDowndraftAndMoistureDeficit() {
        StormKinematics kin = favorableKinematics();
        double coldLow = forcingOf(envInput(0.85D, 0.05D, 0.20D, 0.35D, kin));
        double coldMid = forcingOf(envInput(0.85D, 0.55D, 0.20D, 0.35D, kin));
        double coldHigh = forcingOf(envInput(0.85D, 0.90D, 0.20D, 0.35D, kin));
        assertTrue(coldLow > coldMid);
        assertTrue(coldMid > coldHigh);

        double loadLow = forcingOf(envInput(0.85D, 0.10D, 0.00D, 0.35D, kin));
        double loadMid = forcingOf(envInput(0.85D, 0.10D, 0.45D, 0.35D, kin));
        double loadHigh = forcingOf(envInput(0.85D, 0.10D, 0.90D, 0.35D, kin));
        assertTrue(loadLow > loadMid);
        assertTrue(loadMid > loadHigh);

        double moistHigh = forcingOf(envInput(0.95D, 0.10D, 0.20D, 0.35D, kin));
        double moistMid = forcingOf(envInput(0.58D, 0.10D, 0.20D, 0.35D, kin));
        double moistLow = forcingOf(envInput(0.42D, 0.10D, 0.20D, 0.35D, kin));
        double moistDry = forcingOf(envInput(0.25D, 0.10D, 0.20D, 0.35D, kin));
        assertTrue(moistHigh > moistMid);
        assertTrue(moistMid > moistLow);
        assertTrue(moistLow > moistDry);
        assertEquals(0.0D, moistDry, 0.0D);
    }

    @Test
    public void forcingIsZeroWithoutSupercellHandOrProfile() {
        StormKinematics kin = favorableKinematics();
        assertEquals(
            0.0D,
            forcingOf(
                input(
                    false,
                    MoverHand.RIGHT,
                    2600.0D,
                    28.0D,
                    0.85D,
                    0.10D,
                    0.20D,
                    0.35D,
                    0.85D,
                    900.0D,
                    LifecycleStage.MATURE,
                    kin)),
            0.0D);
        assertEquals(
            0.0D,
            forcingOf(
                input(
                    true,
                    MoverHand.NONE,
                    2600.0D,
                    28.0D,
                    0.85D,
                    0.10D,
                    0.20D,
                    0.35D,
                    0.85D,
                    900.0D,
                    LifecycleStage.MATURE,
                    kin)),
            0.0D);
        assertEquals(
            0.0D,
            forcingOf(
                input(
                    true,
                    MoverHand.RIGHT,
                    2600.0D,
                    28.0D,
                    0.85D,
                    0.10D,
                    0.20D,
                    0.35D,
                    0.85D,
                    900.0D,
                    LifecycleStage.MATURE,
                    StormKinematics.legacy(new WindVector(8.0D, 0.0D)))),
            0.0D);
    }

    @Test
    public void lifecycleFollowsStagesWithDwellHysteresisAndNoOscillation() {
        StormRotation rotation = new StormRotation();
        StormRotation.Input favorable = favorableInput();
        List<StormRotation.Stage> transitions = new ArrayList<StormRotation.Stage>();
        StormRotation.Stage last = rotation.stage();
        int stepsToMature = 0;
        for (int i = 0; i < 2000 && rotation.stage() != StormRotation.Stage.MATURE; i++) {
            rotation.update(1.0D, favorable);
            stepsToMature++;
            if (rotation.stage() != last) {
                assertEquals(0.0D, rotation.stageSeconds(), 0.0D);
                transitions.add(rotation.stage());
                last = rotation.stage();
            }
        }
        assertEquals(StormRotation.Stage.MATURE, rotation.stage());
        assertEquals(Arrays.asList(StormRotation.Stage.ORGANIZING, StormRotation.Stage.MATURE), transitions);
        assertEquals(2, rotation.transitionCount());
        assertTrue(stepsToMature > 60);
        assertTrue(rotation.updraftRotation01() >= 0.50D);
        assertTrue(rotation.favorableSeconds() >= 60.0D);

        // A favorable mature storm stays mature: no cold pool means no occlusion drive.
        for (int i = 0; i < 300; i++) {
            rotation.update(1.0D, favorable);
        }
        assertEquals(StormRotation.Stage.MATURE, rotation.stage());
        assertEquals(2, rotation.transitionCount());
        assertTrue(rotation.occlusion01() < 0.05D);

        // Heavy cold pool, downdraft and precipitation occlude then decay the storm.
        StormRotation.Input occluding = occludingInput();
        last = rotation.stage();
        for (int i = 0; i < 2000 && rotation.stage() != StormRotation.Stage.DECAYING; i++) {
            rotation.update(1.0D, occluding);
            if (rotation.stage() != last) {
                assertEquals(0.0D, rotation.stageSeconds(), 0.0D);
                transitions.add(rotation.stage());
                last = rotation.stage();
            }
        }
        assertEquals(StormRotation.Stage.DECAYING, rotation.stage());
        assertEquals(
            Arrays.asList(
                StormRotation.Stage.ORGANIZING,
                StormRotation.Stage.MATURE,
                StormRotation.Stage.OCCLUDING,
                StormRotation.Stage.DECAYING),
            transitions);
        assertEquals(4, rotation.transitionCount());

        // Staying in a hostile cold-pool environment never re-ignites the decayed stage.
        for (int i = 0; i < 400; i++) {
            rotation.update(1.0D, occluding);
        }
        assertEquals(StormRotation.Stage.DECAYING, rotation.stage());
        assertEquals(4, rotation.transitionCount());
    }

    @Test
    public void cyclicReorganizationOnlyAfterOcclusionFlushAndForcing() {
        StormRotation rotation = decayedRotation();
        assertEquals(StormRotation.Stage.DECAYING, rotation.stage());
        assertTrue(rotation.occlusion01() > 0.70D);

        StormRotation.Input favorable = favorableInput();
        List<StormRotation.Stage> transitions = new ArrayList<StormRotation.Stage>();
        StormRotation.Stage last = rotation.stage();
        for (int i = 0; i < 3000 && rotation.stage() != StormRotation.Stage.MATURE; i++) {
            rotation.update(1.0D, favorable);
            if (rotation.stage() != last) {
                assertEquals(0.0D, rotation.stageSeconds(), 0.0D);
                transitions.add(rotation.stage());
                last = rotation.stage();
            }
        }
        assertEquals(StormRotation.Stage.MATURE, rotation.stage());
        assertEquals(Arrays.asList(StormRotation.Stage.ORGANIZING, StormRotation.Stage.MATURE), transitions);
        assertTrue(rotation.transitionCount() >= 6);
    }

    @Test
    public void dissipatingLifecycleForcesOcclusionEvenWithoutColdPool() {
        StormRotation rotation = new StormRotation();
        StormRotation.Input favorable = favorableInput();
        for (int i = 0; i < 400; i++) {
            rotation.update(1.0D, favorable);
        }
        assertEquals(StormRotation.Stage.MATURE, rotation.stage());
        StormRotation.Input dissipating = input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.DISSIPATING,
            favorableKinematics());
        boolean sawOccluding = false;
        boolean sawDecaying = false;
        for (int i = 0; i < 1500; i++) {
            rotation.update(1.0D, dissipating);
            if (rotation.stage() == StormRotation.Stage.OCCLUDING) sawOccluding = true;
            if (rotation.stage() == StormRotation.Stage.DECAYING) {
                sawDecaying = true;
                break;
            }
        }
        assertTrue(sawOccluding);
        assertTrue(sawDecaying);
        assertEquals(StormRotation.Stage.DECAYING, rotation.stage());
    }

    @Test
    public void leavingSupercellForcesDecayAndReentryWithLowStrengthRestartsNascent() {
        StormRotation rotation = new StormRotation();
        StormRotation.Input favorable = favorableInput();
        for (int i = 0; i < 400; i++) {
            rotation.update(1.0D, favorable);
        }
        assertEquals(StormRotation.Stage.MATURE, rotation.stage());
        int transitionsBefore = rotation.transitionCount();

        StormRotation.Input nonSupercell = input(
            false,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            favorableKinematics());
        rotation.update(1.0D, nonSupercell);
        assertEquals(StormRotation.Stage.DECAYING, rotation.stage());
        assertEquals(transitionsBefore + 1, rotation.transitionCount());
        assertEquals(0.0D, rotation.forcing01(), 0.0D);

        for (int i = 0; i < 1500; i++) {
            rotation.update(1.0D, nonSupercell);
        }
        assertEquals(StormRotation.Stage.DECAYING, rotation.stage());
        assertTrue(rotation.updraftRotation01() < 0.01D);
        assertTrue(rotation.occlusion01() < 0.01D);
        assertTrue(rotation.rfdNotch01() < 0.01D);
        assertTrue(rotation.hookEcho01() < 0.01D);
        assertTrue(rotation.wallCloud01() < 0.01D);
        assertTrue(rotation.inflow01() < 0.01D);
        assertTrue(rotation.outflow01() < 0.01D);
        assertTrue(rotation.overshootingTop01() < 0.01D);
        assertTrue(Math.abs(rotation.tiltX()) < 0.01D);
        assertTrue(Math.abs(rotation.tiltZ()) < 0.01D);
        assertEquals(0.0D, rotation.forcing01(), 0.0D);

        rotation.update(1.0D, favorable);
        assertEquals(StormRotation.Stage.NASCENT, rotation.stage());
        assertEquals(transitionsBefore + 2, rotation.transitionCount());
        assertTrue(rotation.stageSeconds() <= 1.0D);
        assertBounds(rotation);
    }

    @Test
    public void losingDynamicsDecaysMorphologyToZero() {
        StormRotation rotation = new StormRotation();
        StormRotation.Input strong = highMorphologyInput();
        for (int i = 0; i < 600; i++) {
            rotation.update(1.0D, strong);
        }
        assertEquals(StormRotation.Stage.MATURE, rotation.stage());
        assertTrue(rotation.hookEcho01() > 0.10D);
        assertTrue(rotation.wallCloud01() > 0.10D);
        assertTrue(rotation.overshootingTop01() > 0.10D);
        assertTrue(rotation.inflow01() > 0.10D);
        assertTrue(rotation.outflow01() > 0.10D);

        StormRotation.Input noHand = input(
            true,
            MoverHand.NONE,
            3000.0D,
            28.0D,
            0.90D,
            0.10D,
            0.20D,
            0.85D,
            0.90D,
            900.0D,
            LifecycleStage.MATURE,
            favorableKinematics());
        for (int i = 0; i < 800; i++) {
            rotation.update(1.0D, noHand);
        }
        assertEquals(0.0D, rotation.forcing01(), 0.0D);
        assertTrue(rotation.rfdNotch01() < 0.01D);
        assertTrue(rotation.hookEcho01() < 0.01D);
        assertTrue(rotation.wallCloud01() < 0.01D);
        assertTrue(rotation.inflow01() < 0.01D);
        assertTrue(rotation.outflow01() < 0.01D);
        assertTrue(rotation.overshootingTop01() < 0.01D);
        assertTrue(Math.abs(rotation.tiltX()) < 0.05D);
        assertTrue(Math.abs(rotation.tiltZ()) < 0.05D);
        assertBounds(rotation);
    }

    @Test
    public void tiltAlignsWithDeepShearDirectionAndStaysBounded() {
        StormKinematics eastShear = kinematics(
            new WindVector(28.0D, 0.0D),
            40.0D,
            120.0D,
            200.0D,
            30.0D,
            40.0D,
            MoverHand.RIGHT);
        StormRotation rotation = new StormRotation();
        StormRotation.Input input = input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            eastShear);
        for (int i = 0; i < 2000; i++) {
            rotation.update(1.0D, input);
        }
        assertTrue(rotation.tiltX() > 100.0D);
        assertEquals(0.0D, rotation.tiltZ(), 1.0E-6D);
        assertTrue(Math.abs(rotation.tiltX()) <= StormRotation.MAX_TILT_METERS + EPS);
        double expectedLean = Math
            .min(1.0D, Math.hypot(rotation.tiltX(), rotation.tiltZ()) / StormRotation.MAX_TILT_METERS);
        assertEquals(expectedLean, rotation.tiltLean01(), 1.0E-9D);
        assertTrue(rotation.tiltLean01() > 0.5D && rotation.tiltLean01() <= 1.0D);

        StormKinematics southShear = kinematics(
            new WindVector(0.0D, -28.0D),
            40.0D,
            120.0D,
            200.0D,
            30.0D,
            40.0D,
            MoverHand.RIGHT);
        StormRotation rotated = new StormRotation();
        StormRotation.Input rotatedInput = input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            southShear);
        for (int i = 0; i < 2000; i++) {
            rotated.update(1.0D, rotatedInput);
        }
        assertTrue(rotated.tiltZ() < -100.0D);
        assertEquals(0.0D, rotated.tiltX(), 1.0E-6D);

        StormKinematics diagonalShear = kinematics(
            new WindVector(20.0D, 20.0D),
            40.0D,
            120.0D,
            200.0D,
            30.0D,
            40.0D,
            MoverHand.RIGHT);
        StormRotation diagonal = new StormRotation();
        StormRotation.Input diagonalInput = input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            20.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            diagonalShear);
        for (int i = 0; i < 2000; i++) {
            diagonal.update(1.0D, diagonalInput);
        }
        assertTrue(diagonal.tiltX() > 0.0D);
        assertTrue(diagonal.tiltZ() > 0.0D);
        assertEquals(diagonal.tiltX(), diagonal.tiltZ(), 1.0E-6D);
        assertTrue(Math.hypot(diagonal.tiltX(), diagonal.tiltZ()) <= StormRotation.MAX_TILT_METERS + EPS);

        StormRotation smallStorm = new StormRotation();
        StormRotation.Input smallInput = input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            100.0D,
            LifecycleStage.MATURE,
            eastShear);
        for (int i = 0; i < 1000; i++) {
            smallStorm.update(1.0D, smallInput);
        }
        double smallTiltMax = 0.55D * 100.0D;
        assertTrue(Math.hypot(smallStorm.tiltX(), smallStorm.tiltZ()) <= smallTiltMax + 1.0E-6D);
        assertTrue(Math.abs(smallStorm.tiltX()) <= smallTiltMax + 1.0E-6D);

        StormRotation hugeStorm = new StormRotation();
        StormRotation.Input hugeInput = input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            1.0E6D,
            LifecycleStage.MATURE,
            eastShear);
        for (int i = 0; i < 1000; i++) {
            hugeStorm.update(1.0D, hugeInput);
        }
        assertTrue(Math.hypot(hugeStorm.tiltX(), hugeStorm.tiltZ()) <= StormRotation.MAX_TILT_METERS + 1.0E-6D);
        assertBounds(hugeStorm);
    }

    @Test
    public void morphologyOrderingFollowsRotationOcclusionAndPrecipitation() {
        StormRotation rotation = new StormRotation();
        StormRotation.Input strong = highMorphologyInput();
        for (int i = 0; i < 600; i++) {
            rotation.update(1.0D, strong);
        }
        assertEquals(StormRotation.Stage.MATURE, rotation.stage());
        double strength = rotation.updraftRotation01();
        assertTrue(strength > 0.5D);
        assertTrue(rotation.outflow01() > 0.0D);
        assertTrue(rotation.inflow01() > rotation.outflow01());
        assertTrue(rotation.rfdNotch01() > 0.0D);
        assertTrue(rotation.hookEcho01() > 0.0D);
        assertTrue(rotation.wallCloud01() > 0.0D);
        assertTrue(rotation.overshootingTop01() > 0.0D);
        assertTrue(rotation.hookEcho01() > rotation.rfdNotch01());
        assertTrue(rotation.wallCloud01() > rotation.rfdNotch01());
        assertTrue(rotation.wallCloud01() > rotation.hookEcho01());
        assertTrue(rotation.overshootingTop01() > rotation.wallCloud01());
        assertTrue(rotation.rfdNotch01() <= strength + EPS);
        assertTrue(rotation.hookEcho01() <= strength + EPS);
        assertTrue(rotation.wallCloud01() <= strength + EPS);
        assertTrue(rotation.overshootingTop01() <= strength + EPS);
        assertTrue(rotation.inflow01() <= 1.0D + EPS);
        assertTrue(rotation.outflow01() <= 1.0D + EPS);

        StormRotation dryPrecip = new StormRotation();
        StormRotation.Input lowPrecip = input(
            true,
            MoverHand.RIGHT,
            3000.0D,
            28.0D,
            0.90D,
            0.10D,
            0.20D,
            0.20D,
            0.90D,
            900.0D,
            LifecycleStage.MATURE,
            favorableKinematics());
        StormRotation.Input wetPrecip = input(
            true,
            MoverHand.RIGHT,
            3000.0D,
            28.0D,
            0.90D,
            0.10D,
            0.20D,
            0.90D,
            0.90D,
            900.0D,
            LifecycleStage.MATURE,
            favorableKinematics());
        for (int i = 0; i < 600; i++) {
            dryPrecip.update(1.0D, lowPrecip);
        }
        StormRotation wet = new StormRotation();
        for (int i = 0; i < 600; i++) {
            wet.update(1.0D, wetPrecip);
        }
        assertTrue(dryPrecip.hookEcho01() < 0.01D);
        assertTrue(wet.hookEcho01() > 0.2D);
        assertTrue(wet.rfdNotch01() > dryPrecip.rfdNotch01());

        StormRotation weakCape = new StormRotation();
        StormRotation.Input lowCape = input(
            true,
            MoverHand.RIGHT,
            1200.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.30D,
            900.0D,
            LifecycleStage.MATURE,
            favorableKinematics());
        StormRotation strongCape = new StormRotation();
        StormRotation.Input highCape = input(
            true,
            MoverHand.RIGHT,
            3200.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.90D,
            900.0D,
            LifecycleStage.MATURE,
            favorableKinematics());
        for (int i = 0; i < 600; i++) {
            weakCape.update(1.0D, lowCape);
            strongCape.update(1.0D, highCape);
        }
        assertTrue(strongCape.overshootingTop01() > weakCape.overshootingTop01());
        assertTrue(weakCape.overshootingTop01() > 0.0D);
    }

    @Test
    public void higherColdPoolRaisesOutflowAndLowersInflow() {
        StormRotation lowPool = new StormRotation();
        StormRotation highPool = new StormRotation();
        StormKinematics kin = favorableKinematics();
        StormRotation.Input lowPoolInput = input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.90D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            kin);
        StormRotation.Input highPoolInput = input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.90D,
            0.80D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            kin);
        for (int i = 0; i < 400; i++) {
            lowPool.update(1.0D, lowPoolInput);
            highPool.update(1.0D, highPoolInput);
        }
        assertTrue(highPool.outflow01() > lowPool.outflow01());
        assertTrue(highPool.inflow01() < lowPool.inflow01());
    }

    @Test
    public void extremeAndInvalidInputsStayFiniteAndBounded() {
        StormRotation rotation = new StormRotation();
        StormRotation.Input bad = new StormRotation.Input(
            true,
            null,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NaN,
            Double.NEGATIVE_INFINITY,
            1.0E9D,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            -500.0D,
            null,
            null);
        assertEquals(MoverHand.NONE, bad.hand);
        assertEquals(LifecycleStage.FORMING, bad.stormStage);
        assertFalse(bad.kinematics.available());
        rotation.update(1.0D, bad);
        assertBounds(rotation);

        StormKinematics extremeKin = kinematics(
            new WindVector(1.0E9D, -1.0E9D),
            1.0E6D,
            1.0E9D,
            1.0E9D,
            -1.0E9D,
            1.0E9D,
            MoverHand.RIGHT);
        StormRotation.Input extreme = new StormRotation.Input(
            true,
            MoverHand.RIGHT,
            1.0E9D,
            1.0E6D,
            2.0D,
            -5.0D,
            10.0D,
            3.0D,
            -2.0D,
            1.0E9D,
            LifecycleStage.MATURE,
            extremeKin);
        assertEquals(1.0D, extreme.moisture01, 0.0D);
        assertEquals(0.0D, extreme.coldPool01, 0.0D);
        assertEquals(1.0D, extreme.downdraft01, 0.0D);
        assertEquals(1.0D, extreme.precipitation01, 0.0D);
        assertEquals(0.0D, extreme.intensity01, 0.0D);

        StormRotation.Snapshot before = rotation.snapshot();
        rotation.update(0.0D, extreme);
        rotation.update(-5.0D, extreme);
        rotation.update(Double.NaN, extreme);
        rotation.update(Double.POSITIVE_INFINITY, extreme);
        rotation.update(5.0D, null);
        assertRotationEquals(before, rotation.snapshot());

        for (int i = 0; i < 500; i++) {
            rotation.update(10.0D, extreme);
        }
        assertBounds(rotation);

        StormRotation.Snapshot dirty = new StormRotation.Snapshot(
            StormRotation.Stage.MATURE,
            Double.NaN,
            -100.0D,
            9999.0D,
            -9999.0D,
            5.0D,
            -1.0D,
            2.0D,
            Double.NaN,
            -5.0D,
            5.0D,
            3.0D,
            -2.0D,
            -10.0D,
            Double.POSITIVE_INFINITY,
            -3);
        StormRotation sanitized = StormRotation.fromSnapshot(dirty);
        assertBounds(sanitized);
        assertEquals(StormRotation.Stage.MATURE, sanitized.stage());
        assertEquals(StormRotation.MIN_MESOCYCLONE_RADIUS_METERS, sanitized.mesocycloneRadiusMeters(), 0.0D);
        assertEquals(StormRotation.MAX_TILT_METERS, sanitized.tiltX(), 0.0D);
        assertEquals(-StormRotation.MAX_TILT_METERS, sanitized.tiltZ(), 0.0D);
        assertEquals(0.0D, sanitized.updraftRotation01(), 0.0D);
        assertEquals(1.0D, sanitized.occlusion01(), 0.0D);
        assertEquals(0.0D, sanitized.stageSeconds(), 0.0D);
        assertEquals(0, sanitized.transitionCount());
    }

    @Test
    public void snapshotRoundTripIsExactAndResumesDeterministically() {
        StormRotation rotation = new StormRotation();
        StormRotation.Input favorable = favorableInput();
        for (int i = 0; i < 600; i++) {
            rotation.update(1.0D, favorable);
        }
        StormRotation.Snapshot snapshot = rotation.snapshot();
        StormRotation restored = StormRotation.fromSnapshot(snapshot);
        assertRotationEquals(rotation, restored);
        assertRotationEquals(rotation, snapshot.restore());
        assertRotationEquals(rotation, snapshot.toRotation());
        assertRotationEquals(
            new StormRotation(),
            StormRotation.Snapshot.dormant()
                .restore());

        assertEquals(rotation.stage(), snapshot.stage);
        assertEquals(rotation.updraftRotation01(), snapshot.updraftRotation01, 0.0D);
        assertEquals(rotation.mesocycloneRadiusMeters(), snapshot.mesocycloneRadiusMeters, 0.0D);
        assertEquals(rotation.tiltX(), snapshot.tiltX, 0.0D);
        assertEquals(rotation.tiltZ(), snapshot.tiltZ, 0.0D);
        assertEquals(rotation.occlusion01(), snapshot.occlusion01, 0.0D);
        assertEquals(rotation.rfdNotch01(), snapshot.rfdNotch01, 0.0D);
        assertEquals(rotation.hookEcho01(), snapshot.hookEcho01, 0.0D);
        assertEquals(rotation.wallCloud01(), snapshot.wallCloud01, 0.0D);
        assertEquals(rotation.inflow01(), snapshot.inflow01, 0.0D);
        assertEquals(rotation.outflow01(), snapshot.outflow01, 0.0D);
        assertEquals(rotation.overshootingTop01(), snapshot.overshootingTop01, 0.0D);
        assertEquals(rotation.forcing01(), snapshot.forcing01, 0.0D);
        assertEquals(rotation.stageSeconds(), snapshot.stageSeconds, 0.0D);
        assertEquals(rotation.favorableSeconds(), snapshot.favorableSeconds, 0.0D);
        assertEquals(rotation.transitionCount(), snapshot.transitionCount);

        StormRotation.Input occluding = occludingInput();
        for (int i = 0; i < 600; i++) {
            rotation.update(1.0D, occluding);
            restored.update(1.0D, occluding);
        }
        assertRotationEquals(rotation, restored);
        assertEquals(StormRotation.Stage.DECAYING, rotation.stage());
    }

    @Test
    public void configuredMaxMesocycloneRadiusAboveDefaultIsHonoredAndDefaultStays600() {
        assertEquals(600.0D, StormRotation.DEFAULT_MAX_MESOCYCLONE_RADIUS_METERS, 0.0D);
        assertEquals(1500.0D, StormRotation.MAX_MESOCYCLONE_RADIUS_METERS, 0.0D);

        StormRotation.Input wideInput = inputWithMaxRadius(5000.0D, 1200.0D);
        assertEquals(
            StormRotation.DEFAULT_MAX_MESOCYCLONE_RADIUS_METERS,
            input(
                true,
                MoverHand.RIGHT,
                2600.0D,
                28.0D,
                0.85D,
                0.10D,
                0.20D,
                0.35D,
                0.85D,
                5000.0D,
                LifecycleStage.MATURE,
                favorableKinematics()).maxMesocycloneRadiusMeters,
            0.0D);
        assertEquals(1200.0D, wideInput.maxMesocycloneRadiusMeters, 0.0D);
        assertEquals(1500.0D, inputWithMaxRadius(5000.0D, 9999.0D).maxMesocycloneRadiusMeters, 0.0D);
        assertEquals(80.0D, inputWithMaxRadius(5000.0D, 10.0D).maxMesocycloneRadiusMeters, 0.0D);

        StormRotation defaultRotation = new StormRotation();
        for (int i = 0; i < 2000; i++) {
            defaultRotation
                .update(1.0D, inputWithMaxRadius(5000.0D, StormRotation.DEFAULT_MAX_MESOCYCLONE_RADIUS_METERS));
        }
        assertTrue(defaultRotation.mesocycloneRadiusMeters() > 500.0D);
        assertTrue(defaultRotation.mesocycloneRadiusMeters() <= 600.0D + EPS);

        StormRotation wideRotation = new StormRotation();
        for (int i = 0; i < 2000; i++) {
            wideRotation.update(1.0D, wideInput);
        }
        assertTrue(
            "configured max radius above 600 should be honored: " + wideRotation.mesocycloneRadiusMeters(),
            wideRotation.mesocycloneRadiusMeters() > 600.0D);
        assertTrue(wideRotation.mesocycloneRadiusMeters() > 1000.0D);
        assertTrue(wideRotation.mesocycloneRadiusMeters() <= 1200.0D + EPS);
        assertBounds(wideRotation);

        StormRotation restored = StormRotation.fromSnapshot(
            new StormRotation.Snapshot(
                StormRotation.Stage.MATURE,
                0.70D,
                1200.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                30.0D,
                60.0D,
                2));
        assertEquals(1200.0D, restored.mesocycloneRadiusMeters(), 0.0D);
        StormRotation capped = StormRotation.fromSnapshot(
            new StormRotation.Snapshot(
                StormRotation.Stage.MATURE,
                0.70D,
                9999.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                30.0D,
                60.0D,
                2));
        assertEquals(1500.0D, capped.mesocycloneRadiusMeters(), 0.0D);
    }

    @Test
    public void splitChildIsBoundedReducedAndStartsNascent() {
        StormRotation parent = new StormRotation();
        StormRotation.Input strong = highMorphologyInput();
        for (int i = 0; i < 600; i++) {
            parent.update(1.0D, strong);
        }
        assertEquals(StormRotation.Stage.MATURE, parent.stage());
        assertTrue(parent.updraftRotation01() > 0.5D);

        StormRotation child = StormRotation.fromSplit(parent, 0.35D);
        assertEquals(StormRotation.Stage.NASCENT, child.stage());
        assertEquals(0.0D, child.forcing01(), 0.0D);
        assertEquals(0.0D, child.stageSeconds(), 0.0D);
        assertEquals(0.0D, child.favorableSeconds(), 0.0D);
        assertEquals(0, child.transitionCount());
        assertEquals(
            Math.max(StormRotation.MIN_SPLIT_STRENGTH, parent.updraftRotation01() * 0.35D),
            child.updraftRotation01(),
            1.0E-9D);
        assertTrue(child.updraftRotation01() >= StormRotation.MIN_SPLIT_STRENGTH - EPS);
        assertTrue(child.occlusion01() <= parent.occlusion01());
        assertTrue(child.rfdNotch01() <= parent.rfdNotch01());
        assertTrue(child.hookEcho01() <= parent.hookEcho01());
        assertTrue(child.wallCloud01() <= parent.wallCloud01());
        assertTrue(child.inflow01() <= parent.inflow01());
        assertTrue(child.outflow01() <= parent.outflow01());
        assertTrue(child.overshootingTop01() <= parent.overshootingTop01());
        assertBounds(child);

        for (int i = 0; i < 120; i++) {
            child.update(1.0D, favorableInput());
        }
        assertTrue(child.stage() != StormRotation.Stage.NASCENT);
        assertBounds(child);

        StormRotation fromNull = StormRotation.fromSplit(null, 0.35D);
        assertEquals(StormRotation.Stage.NASCENT, fromNull.stage());
        assertEquals(0.0D, fromNull.updraftRotation01(), 0.0D);
        assertBounds(StormRotation.fromSplit(parent, Double.NaN));
        StormRotation hugeScale = StormRotation.fromSplit(parent, 99.0D);
        assertBounds(hugeScale);
        assertTrue(hugeScale.updraftRotation01() <= 1.0D);
        assertBounds(StormRotation.fromSplit(parent, -1.0D));

        StormRotation adopted = new StormRotation();
        adopted.adopt(parent);
        assertRotationEquals(parent, adopted);
        adopted.adopt(null);
        assertRotationEquals(parent, adopted);
    }

    private static StormRotation decayedRotation() {
        StormRotation rotation = new StormRotation();
        StormRotation.Input favorable = favorableInput();
        for (int i = 0; i < 600; i++) {
            rotation.update(1.0D, favorable);
        }
        StormRotation.Input occluding = occludingInput();
        for (int i = 0; i < 2000 && rotation.stage() != StormRotation.Stage.DECAYING; i++) {
            rotation.update(1.0D, occluding);
        }
        return rotation;
    }

    private static double forcingOf(StormRotation.Input input) {
        StormRotation rotation = new StormRotation();
        rotation.update(1.0D, input);
        return rotation.forcing01();
    }

    private static StormRotation.Input favorableInput() {
        return input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            favorableKinematics());
    }

    private static StormRotation.Input occludingInput() {
        return input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.92D,
            0.90D,
            0.90D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            favorableKinematics());
    }

    private static StormRotation.Input highMorphologyInput() {
        return input(
            true,
            MoverHand.RIGHT,
            3000.0D,
            28.0D,
            0.90D,
            0.10D,
            0.20D,
            0.85D,
            0.90D,
            900.0D,
            LifecycleStage.MATURE,
            favorableKinematics());
    }

    private static StormRotation.Input envInput(double moisture, double coldPool, double downdraft, double precip,
        StormKinematics kinematics) {
        return input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            moisture,
            coldPool,
            downdraft,
            precip,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            kinematics);
    }

    private static StormRotation.Input shearInput(double shear) {
        StormKinematics kin = kinematics(
            new WindVector(shear, 0.0D),
            40.0D,
            120.0D,
            200.0D,
            30.0D,
            40.0D,
            MoverHand.RIGHT);
        return input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            shear,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            kin);
    }

    private static StormRotation.Input srhInput(double srhRight) {
        StormKinematics kin = kinematics(
            new WindVector(28.0D, 0.0D),
            40.0D,
            srhRight * 0.4D,
            srhRight * 0.6D,
            30.0D,
            40.0D,
            MoverHand.RIGHT);
        return input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            kin);
    }

    private static StormRotation.Input veerInput(double directionalShearDegrees) {
        StormKinematics kin = kinematics(
            new WindVector(28.0D, 0.0D),
            directionalShearDegrees,
            120.0D,
            200.0D,
            30.0D,
            40.0D,
            MoverHand.RIGHT);
        return input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            900.0D,
            LifecycleStage.MATURE,
            kin);
    }

    private static StormKinematics favorableKinematics() {
        return kinematics(new WindVector(28.0D, 0.0D), 40.0D, 120.0D, 200.0D, 30.0D, 40.0D, MoverHand.RIGHT);
    }

    private static StormKinematics kinematics(WindVector shear, double directionalShearDegrees, double srhRight01,
        double srhRight03, double srhLeft01, double srhLeft03, MoverHand preferred) {
        WindVector mean = new WindVector(10.0D, 0.0D);
        return StormKinematics.fromSnapshot(
            new StormKinematics.Snapshot(
                true,
                6000.0D,
                WindVector.ZERO,
                mean,
                shear,
                shear.magnitude(),
                mean,
                mean,
                directionalShearDegrees,
                new WindVector(5.0D, -5.0D),
                new WindVector(5.0D, 5.0D),
                srhRight01,
                srhRight03,
                srhLeft01,
                srhLeft03,
                preferred,
                7.5D));
    }

    private static StormRotation.Input inputWithMaxRadius(double stormRadius, double maxMesocycloneRadiusMeters) {
        return new StormRotation.Input(
            true,
            MoverHand.RIGHT,
            2600.0D,
            28.0D,
            0.85D,
            0.10D,
            0.20D,
            0.35D,
            0.85D,
            stormRadius,
            LifecycleStage.MATURE,
            favorableKinematics(),
            maxMesocycloneRadiusMeters);
    }

    private static StormRotation.Input input(boolean supercell, MoverHand hand, double cape, double shear,
        double moisture, double coldPool, double downdraft, double precipitation, double intensity, double stormRadius,
        LifecycleStage stormStage, StormKinematics kinematics) {
        return new StormRotation.Input(
            supercell,
            hand,
            cape,
            shear,
            moisture,
            coldPool,
            downdraft,
            precipitation,
            intensity,
            stormRadius,
            stormStage,
            kinematics);
    }

    private static void assertBounds(StormRotation rotation) {
        assertNotNull(rotation.stage());
        assertBounded01(rotation.updraftRotation01());
        assertBounded01(rotation.occlusion01());
        assertBounded01(rotation.rfdNotch01());
        assertBounded01(rotation.hookEcho01());
        assertBounded01(rotation.wallCloud01());
        assertBounded01(rotation.inflow01());
        assertBounded01(rotation.outflow01());
        assertBounded01(rotation.overshootingTop01());
        assertBounded01(rotation.forcing01());
        assertBounded01(rotation.tiltLean01());
        assertTrue(Double.isFinite(rotation.mesocycloneRadiusMeters()));
        assertTrue(rotation.mesocycloneRadiusMeters() >= StormRotation.MIN_MESOCYCLONE_RADIUS_METERS);
        assertTrue(rotation.mesocycloneRadiusMeters() <= StormRotation.MAX_MESOCYCLONE_RADIUS_METERS);
        assertTrue(Double.isFinite(rotation.tiltX()));
        assertTrue(Double.isFinite(rotation.tiltZ()));
        assertTrue(Math.abs(rotation.tiltX()) <= StormRotation.MAX_TILT_METERS + EPS);
        assertTrue(Math.abs(rotation.tiltZ()) <= StormRotation.MAX_TILT_METERS + EPS);
        assertTrue(Double.isFinite(rotation.stageSeconds()) && rotation.stageSeconds() >= 0.0D);
        assertTrue(Double.isFinite(rotation.favorableSeconds()) && rotation.favorableSeconds() >= 0.0D);
        assertTrue(rotation.transitionCount() >= 0);
    }

    private static void assertBounded01(double value) {
        assertTrue("expected finite 0..1 value but was " + value, Double.isFinite(value));
        assertTrue("expected >= 0 but was " + value, value >= 0.0D);
        assertTrue("expected <= 1 but was " + value, value <= 1.0D);
    }

    private static void assertRotationEquals(StormRotation expected, StormRotation actual) {
        assertRotationEquals(expected.snapshot(), actual.snapshot());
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
