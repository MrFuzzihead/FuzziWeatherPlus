package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericLevel;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;

/** Golden arithmetic checks for the pure supercell kinematics foundation. */
public class WindKinematicsGoldenTest {

    private static final double EPS = 1.0E-6D;

    @Test
    public void straightUnidirectionalProfileIsConsistent() {
        VerticalWindProfile profile = profile(
            new double[] { 0.0D, 1000.0D, 3000.0D, 6000.0D },
            new double[] { 5.0D, 10.0D, 20.0D, 30.0D },
            new double[] { 0.0D, 0.0D, 0.0D, 0.0D });
        assertTrue(profile.hasWindShear());
        assertEquals(6000.0D, profile.profileDepthMeters(), EPS);
        assertEquals(6000.0D, profile.topHeight(), EPS);

        WindVector mean = profile.layerMean(0.0D, 6000.0D);
        assertWind(18.75D, 0.0D, mean);
        WindVector shear = profile.shearVector(0.0D, 6000.0D);
        assertWind(25.0D, 0.0D, shear);
        assertEquals(25.0D, shear.magnitude(), EPS);

        WindVector meanMotion = new WindVector(18.75D, 0.0D);
        assertEquals(0.0D, profile.stormRelativeHelicity(0.0D, 1000.0D, meanMotion), EPS);
        assertEquals(0.0D, profile.stormRelativeHelicity(0.0D, 3000.0D, meanMotion), EPS);

        StormMotion.Result bunkers = StormMotion.compute(profile, 7.5D);
        assertTrue(bunkers.valid);
        assertWind(18.75D, 0.0D, bunkers.mean);
        assertWind(18.75D, -7.5D, bunkers.right);
        assertWind(18.75D, 7.5D, bunkers.left);

        StormKinematics zeroDeviation = StormKinematics.compute(profile, new WindVector(5.0D, 0.0D), 0.0D);
        assertTrue(zeroDeviation.available());
        assertEquals(0.0D, zeroDeviation.directionalShearDegrees, EPS);
        assertEquals(0.0D, zeroDeviation.directionalShearVeering(), EPS);
        assertWind(18.75D, 0.0D, zeroDeviation.meanWind0to6);
        assertWind(25.0D, 0.0D, zeroDeviation.shearVector0to6);
        assertEquals(25.0D, zeroDeviation.bulkShear0to6Mps, EPS);
        assertWind(7.5D, 0.0D, zeroDeviation.meanLow);
        assertWind(21.0D, 0.0D, zeroDeviation.meanUpper);
        assertEquals(0.0D, zeroDeviation.srhRight01, EPS);
        assertEquals(0.0D, zeroDeviation.srhLeft03, EPS);
        assertEquals(MoverHand.NONE, zeroDeviation.preferredHand());
        assertEquals(0.0D, zeroDeviation.srhForHand(MoverHand.NONE), EPS);
    }

    @Test
    public void atmosphericProfileIsPhasedToAgl() {
        AtmosphericProfile sounding = new AtmosphericProfile(
            Arrays.asList(
                new AtmosphericLevel(250.0D, 20.0D, 10.0D, 1000.0D, 5.0D, 0.0D),
                new AtmosphericLevel(1250.0D, 10.0D, 5.0D, 900.0D, 10.0D, 0.0D),
                new AtmosphericLevel(3250.0D, -5.0D, -10.0D, 700.0D, 20.0D, 0.0D),
                new AtmosphericLevel(6250.0D, -30.0D, -40.0D, 500.0D, 30.0D, 0.0D)));
        VerticalWindProfile profile = VerticalWindProfile.fromAtmosphericProfile(sounding);
        assertWind(5.0D, 0.0D, profile.atHeight(0.0D));
        assertWind(5.0D, 0.0D, profile.surface());
        assertEquals(6000.0D, profile.profileDepthMeters(), EPS);
        assertEquals(6000.0D, profile.topHeight(), EPS);
        assertWind(18.75D, 0.0D, profile.layerMean(0.0D, 6000.0D));
    }

    @Test
    public void clockwiseVeeringHodographFavorsRightMover() {
        VerticalWindProfile profile = profile(
            new double[] { 0.0D, 1000.0D, 3000.0D, 6000.0D },
            new double[] { 0.0D, 5.0D, 10.0D, 10.0D },
            new double[] { 10.0D, 10.0D, 5.0D, 0.0D });
        StormKinematics kinematics = StormKinematics.compute(profile, new WindVector(0.0D, 10.0D), 7.5D);
        assertTrue(kinematics.available());
        assertWind(7.9166666667D, 5.4166666667D, kinematics.meanWind0to6);
        assertWind(10.0D, -10.0D, kinematics.shearVector0to6);
        assertEquals(Math.sqrt(200.0D), kinematics.bulkShear0to6Mps, EPS);
        assertWind(2.6133658078D, 0.1133658078D, kinematics.bunkersRightMover);
        assertWind(13.2199675256D, 10.7199675256D, kinematics.bunkersLeftMover);
        assertEquals(49.398705355D, kinematics.directionalShearDegrees, 1.0E-5D);
        assertEquals(49.398705355D, kinematics.directionalShearVeering(), 1.0E-5D);
        assertEquals(49.4331709612D, kinematics.srhRight01, 1.0E-5D);
        assertEquals(110.7995128835D, kinematics.srhRight03, 1.0E-5D);
        assertEquals(-3.5998376278D, kinematics.srhLeft01, 1.0E-5D);
        assertEquals(-48.2995128835D, kinematics.srhLeft03, 1.0E-5D);
        assertTrue(kinematics.srhRight01 > 0.0D);
        assertTrue(kinematics.srhForHand(MoverHand.RIGHT) > kinematics.srhForHand(MoverHand.LEFT));
        assertEquals(MoverHand.RIGHT, kinematics.preferredHand());
        assertWind(2.6133658078D, 0.1133658078D, kinematics.bunkersRightMover());
    }

    @Test
    public void backingLowLevelsFavorLeftMover() {
        VerticalWindProfile profile = profile(
            new double[] { 0.0D, 1000.0D, 6000.0D },
            new double[] { 10.0D, 0.0D, 20.0D },
            new double[] { 0.0D, 10.0D, 0.0D });
        StormKinematics kinematics = StormKinematics.compute(profile, new WindVector(10.0D, 0.0D), 7.5D);
        assertTrue(kinematics.available());
        assertWind(9.1666666667D, 5.0D, kinematics.meanWind0to6);
        assertWind(9.1666666667D, -2.5D, kinematics.bunkersRightMover);
        assertWind(9.1666666667D, 12.5D, kinematics.bunkersLeftMover);
        assertEquals(-33.3333333333D, kinematics.srhRight01, 1.0E-5D);
        assertEquals(30.0D, kinematics.srhRight03, 1.0E-5D);
        assertEquals(116.6666666667D, kinematics.srhLeft01, 1.0E-5D);
        assertEquals(60.0D, kinematics.srhLeft03, 1.0E-5D);
        assertEquals(MoverHand.LEFT, kinematics.preferredHand());
        assertEquals(176.6666666667D, kinematics.srhForHand(MoverHand.LEFT), 1.0E-5D);
        assertEquals(
            MoverHand.LEFT,
            kinematics.preferredHand()
                .opposite()
                .opposite());
    }

    @Test
    public void analyticStormRelativeHelicityMatchesDiscreteSum() {
        VerticalWindProfile profile = profile(
            new double[] { 0.0D, 1000.0D },
            new double[] { 2.0D, 6.0D },
            new double[] { 4.0D, 8.0D });
        WindVector motion = new WindVector(1.0D, 1.0D);
        // (6-1)*(4-1) - (2-1)*(8-1) = 5*3 - 1*7 = 8
        assertEquals(8.0D, profile.stormRelativeHelicity(0.0D, 1000.0D, motion), EPS);

        VerticalWindProfile relative = profile.relativeTo(motion);
        assertWind(1.0D, 3.0D, relative.atHeight(0.0D));
        assertWind(5.0D, 7.0D, relative.atHeight(1000.0D));
        assertEquals(8.0D, relative.stormRelativeHelicity(0.0D, 1000.0D, WindVector.ZERO), EPS);
        assertEquals(0.0D, profile.stormRelativeHelicity(0.0D, 0.0D, motion), EPS);
    }

    @Test
    public void layerMeanUsesExactHeightWeightedIntegral() {
        VerticalWindProfile profile = profile(
            new double[] { 0.0D, 1000.0D, 3000.0D },
            new double[] { 0.0D, 10.0D, 10.0D },
            new double[] { 0.0D, 0.0D, 0.0D });
        assertWind(5.0D, 0.0D, profile.atHeight(500.0D));
        // 0-1000 linear average 5 over 1000 m plus 1000-3000 constant 10 over 2000 m.
        assertWind(25.0D / 3.0D, 0.0D, profile.layerMean(0.0D, 3000.0D));
        assertWind(7.5D, 0.0D, profile.layerMean(0.0D, 2000.0D));
        assertWind(10.0D, 0.0D, profile.layerMean(1000.0D, 3000.0D));
        assertWind(8.75D, 0.0D, profile.layerMean(500.0D, 1500.0D));
        assertWind(10.0D, 0.0D, profile.shearVector(0.0D, 1000.0D));
    }

    @Test
    public void surfaceOnlyProfileIsUnavailableWithLegacySemantics() {
        WindVector surface = new WindVector(3.0D, 6.0D);
        VerticalWindProfile profile = VerticalWindProfile.surfaceOnly(surface);
        assertFalse(profile.hasWindShear());
        assertEquals(0.0D, profile.profileDepthMeters(), EPS);
        assertEquals(0.0D, profile.topHeight(), EPS);
        assertWind(3.0D, 6.0D, profile.atHeight(5000.0D));
        assertWind(3.0D, 6.0D, profile.layerMean(0.0D, 5000.0D));
        assertWind(0.0D, 0.0D, profile.shearVector(0.0D, 5000.0D));
        assertEquals(0.0D, profile.stormRelativeHelicity(0.0D, 3000.0D, surface), EPS);

        StormKinematics kinematics = StormKinematics.compute(profile, surface, 7.5D);
        assertUnavailable(kinematics, surface);
        StormKinematics legacy = StormKinematics.legacy(surface);
        assertUnavailable(legacy, surface);
        StormKinematics nullProfile = StormKinematics.compute(null, surface, 7.5D);
        assertUnavailable(nullProfile, surface);
        assertWind(0.0D, 0.0D, StormKinematics.legacy(null).surfaceWind);

        VerticalWindProfile constantDeep = profile(
            new double[] { 0.0D, 6000.0D },
            new double[] { 4.0D, 4.0D },
            new double[] { 2.0D, 2.0D });
        assertFalse(constantDeep.hasWindShear());
        assertUnavailable(
            StormKinematics.compute(constantDeep, new WindVector(99.0D, 99.0D), 7.5D),
            new WindVector(4.0D, 2.0D));

        StormMotion.Result invalidMotion = StormMotion.compute(profile, 7.5D);
        assertFalse(invalidMotion.valid);
        assertWind(3.0D, 6.0D, invalidMotion.mean);
        assertWind(3.0D, 6.0D, invalidMotion.right);
        assertWind(3.0D, 6.0D, invalidMotion.left);
    }

    @Test
    public void nonFiniteInputsAreSanitizedAndDiagnosticsStayBounded() {
        WindVector sanitized = new WindVector(Double.NaN, Double.POSITIVE_INFINITY);
        assertWind(0.0D, 0.0D, sanitized);
        assertWind(1.0D, 0.0D, new WindVector(1.0D, Double.NEGATIVE_INFINITY));

        VerticalWindProfile profile = new VerticalWindProfile(
            new double[] { Double.NaN, 1200.0D },
            new WindVector[] { new WindVector(Double.NaN, Double.POSITIVE_INFINITY),
                new WindVector(10.0D, Double.NaN) });
        assertEquals(
            0.0D,
            profile.atHeight(0.0D)
                .magnitude(),
            0.0D);
        assertTrue(profile.hasWindShear());
        assertEquals(1200.0D, profile.profileDepthMeters(), EPS);

        StormKinematics kinematics = StormKinematics.compute(profile, new WindVector(Double.NaN, 1.0D), 7.5D);
        assertTrue(kinematics.available());
        assertAllFinite(kinematics);
        assertTrue(kinematics.directionalShearDegrees >= -180.0D);
        assertTrue(kinematics.directionalShearDegrees <= 180.0D);
        assertTrue(kinematics.directionalShearVeering() >= 0.0D);
        assertEquals(0.0D, kinematics.surfaceWind.magnitude(), 0.0D);

        assertEquals(0.0D, StormKinematics.bearingDegrees(new WindVector(0.0D, 1.0D)), EPS);
        assertEquals(90.0D, StormKinematics.bearingDegrees(new WindVector(1.0D, 0.0D)), EPS);
        assertEquals(180.0D, StormKinematics.bearingDegrees(new WindVector(0.0D, -1.0D)), EPS);
        assertEquals(270.0D, StormKinematics.bearingDegrees(new WindVector(-1.0D, 0.0D)), EPS);
        assertEquals(0.0D, StormKinematics.bearingDegrees(WindVector.ZERO), EPS);
        assertEquals(-90.0D, StormKinematics.normalize180(270.0D), EPS);
        assertEquals(90.0D, StormKinematics.normalize180(-270.0D), EPS);
        assertEquals(-170.0D, StormKinematics.normalize180(190.0D), EPS);
        assertEquals(0.0D, StormKinematics.normalize180(Double.NaN), EPS);
    }

    @Test
    public void snapshotRoundTripPreservesAllDiagnostics() {
        VerticalWindProfile profile = profile(
            new double[] { 0.0D, 1000.0D, 3000.0D, 6000.0D },
            new double[] { 0.0D, 5.0D, 10.0D, 10.0D },
            new double[] { 10.0D, 10.0D, 5.0D, 0.0D });
        StormKinematics original = StormKinematics.compute(profile, new WindVector(0.0D, 10.0D), 7.5D);
        StormKinematics.Snapshot snapshot = original.snapshot();
        StormKinematics restored = StormKinematics.fromSnapshot(snapshot);
        StormKinematics restoredViaSnapshot = snapshot.restore();
        StormKinematics restoredViaStatic = StormKinematics.restore(snapshot);
        assertKinematicsEquals(original, restored);
        assertKinematicsEquals(original, restoredViaSnapshot);
        assertKinematicsEquals(original, restoredViaStatic);

        VerticalWindProfile.Snapshot profileSnapshot = profile.snapshot();
        VerticalWindProfile restoredProfile = VerticalWindProfile.fromSnapshot(profileSnapshot);
        assertWind(profile.atHeight(1500.0D).x, profile.atHeight(1500.0D).z, restoredProfile.atHeight(1500.0D));
        assertWind(
            profile.layerMean(0.0D, 6000.0D).x,
            profile.layerMean(0.0D, 6000.0D).z,
            restoredProfile.layerMean(0.0D, 6000.0D));
        assertEquals(profile.topHeight(), restoredProfile.topHeight(), 0.0D);
        assertEquals(profile.profileDepthMeters(), restoredProfile.profileDepthMeters(), 0.0D);
    }

    @Test
    public void moverHandHelpersAndGeometry() {
        assertEquals(MoverHand.LEFT, MoverHand.RIGHT.opposite());
        assertEquals(MoverHand.RIGHT, MoverHand.LEFT.opposite());
        assertEquals(MoverHand.NONE, MoverHand.NONE.opposite());
        assertEquals(MoverHand.RIGHT, MoverHand.sanitizeOrdinal(1));
        assertEquals(MoverHand.NONE, MoverHand.sanitizeOrdinal(-1));
        assertEquals(MoverHand.NONE, MoverHand.sanitizeOrdinal(99));

        WindVector east = new WindVector(3.0D, 4.0D);
        assertEquals(5.0D, east.magnitude(), EPS);
        assertWind(4.0D, -3.0D, east.rightPerpendicular());
        assertEquals(0.0D, east.dot(east.rightPerpendicular()), EPS);
        assertEquals(15.0D, east.cross(new WindVector(0.0D, 5.0D)), EPS);
        assertEquals(-15.0D, new WindVector(0.0D, 5.0D).cross(east), EPS);
        assertWind(0.6D, 0.8D, east.normalized());
        assertEquals(
            0.0D,
            WindVector.ZERO.normalized()
                .magnitude(),
            0.0D);
        assertWind(2.0D, 1.0D, new WindVector(1.0D, 2.0D).subtract(new WindVector(-1.0D, 1.0D)));
    }

    private static void assertUnavailable(StormKinematics kinematics, WindVector surface) {
        assertFalse(kinematics.available());
        assertEquals(MoverHand.NONE, kinematics.preferredHand());
        assertEquals(0.0D, kinematics.bulkShear0to6Mps, EPS);
        assertEquals(0.0D, kinematics.directionalShearDegrees, EPS);
        assertEquals(0.0D, kinematics.srhRight01, EPS);
        assertEquals(0.0D, kinematics.srhRight03, EPS);
        assertEquals(0.0D, kinematics.srhLeft01, EPS);
        assertEquals(0.0D, kinematics.srhLeft03, EPS);
        assertWind(0.0D, 0.0D, kinematics.shearVector0to6);
        assertWind(surface.x, surface.z, kinematics.surfaceWind);
        assertWind(surface.x, surface.z, kinematics.meanWind0to6);
        assertWind(surface.x, surface.z, kinematics.meanLow);
        assertWind(surface.x, surface.z, kinematics.meanUpper);
        assertWind(surface.x, surface.z, kinematics.bunkersRightMover);
        assertWind(surface.x, surface.z, kinematics.bunkersLeftMover);
        assertEquals(0.0D, kinematics.srhForHand(MoverHand.RIGHT), EPS);
        assertEquals(0.0D, kinematics.srhForHand(MoverHand.LEFT), EPS);
        assertEquals(0.0D, kinematics.srhForHand(MoverHand.NONE), EPS);
    }

    private static void assertAllFinite(StormKinematics kinematics) {
        assertFinite(kinematics.profileDepthMeters);
        assertFinite(kinematics.bulkShear0to6Mps);
        assertFinite(kinematics.directionalShearDegrees);
        assertFinite(kinematics.srhRight01);
        assertFinite(kinematics.srhRight03);
        assertFinite(kinematics.srhLeft01);
        assertFinite(kinematics.srhLeft03);
        assertFiniteVector(kinematics.surfaceWind);
        assertFiniteVector(kinematics.meanWind0to6);
        assertFiniteVector(kinematics.shearVector0to6);
        assertFiniteVector(kinematics.meanLow);
        assertFiniteVector(kinematics.meanUpper);
        assertFiniteVector(kinematics.bunkersRightMover);
        assertFiniteVector(kinematics.bunkersLeftMover);
    }

    private static void assertFinite(double value) {
        assertTrue("expected finite but was " + value, Double.isFinite(value));
    }

    private static void assertFiniteVector(WindVector wind) {
        assertFinite(wind.x);
        assertFinite(wind.z);
    }

    private static void assertKinematicsEquals(StormKinematics expected, StormKinematics actual) {
        assertEquals(expected.available, actual.available);
        assertEquals(expected.profileDepthMeters, actual.profileDepthMeters, 0.0D);
        assertEquals(expected.bulkShear0to6Mps, actual.bulkShear0to6Mps, 0.0D);
        assertEquals(expected.directionalShearDegrees, actual.directionalShearDegrees, 0.0D);
        assertEquals(expected.srhRight01, actual.srhRight01, 0.0D);
        assertEquals(expected.srhRight03, actual.srhRight03, 0.0D);
        assertEquals(expected.srhLeft01, actual.srhLeft01, 0.0D);
        assertEquals(expected.srhLeft03, actual.srhLeft03, 0.0D);
        assertEquals(expected.preferredHand, actual.preferredHand);
        assertEquals(expected.bunkersDeviationD, actual.bunkersDeviationD, 0.0D);
        assertEquals(expected.surfaceWind, actual.surfaceWind);
        assertEquals(expected.meanWind0to6, actual.meanWind0to6);
        assertEquals(expected.shearVector0to6, actual.shearVector0to6);
        assertEquals(expected.meanLow, actual.meanLow);
        assertEquals(expected.meanUpper, actual.meanUpper);
        assertEquals(expected.bunkersRightMover, actual.bunkersRightMover);
        assertEquals(expected.bunkersLeftMover, actual.bunkersLeftMover);
    }

    private static void assertWind(double expectedX, double expectedZ, WindVector actual) {
        assertEquals("x component", expectedX, actual.x, EPS);
        assertEquals("z component", expectedZ, actual.z, EPS);
    }

    private static VerticalWindProfile profile(double[] heights, double[] windX, double[] windZ) {
        return new VerticalWindProfile(heights, windX, windZ);
    }
}
