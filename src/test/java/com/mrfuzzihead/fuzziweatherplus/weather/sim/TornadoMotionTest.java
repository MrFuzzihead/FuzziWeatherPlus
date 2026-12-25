package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TornadoMotionTest {

    private static final double EPS = 1.0E-9D;

    private static TornadoMotion.Input input(double x, double z, boolean parentAvailable, double parentX,
        double parentZ, double parentVx, double parentVz, double orientation, MoverHand hand, double meso,
        double stormRadius, double hook, double occlusion, double rfd, double inflow, double strength, double phase,
        double maxSpeed, double maxTrackOffset) {
        return new TornadoMotion.Input(
            x,
            z,
            parentAvailable,
            parentX,
            parentZ,
            parentVx,
            parentVz,
            orientation,
            hand,
            meso,
            stormRadius,
            hook,
            occlusion,
            rfd,
            inflow,
            strength,
            phase,
            maxSpeed,
            maxTrackOffset);
    }

    private static TornadoMotion.Input base(MoverHand hand, double phase, double maxTrackOffset) {
        return input(
            0.0D,
            0.0D,
            true,
            0.0D,
            0.0D,
            1.0D,
            0.0D,
            0.0D,
            hand,
            400.0D,
            800.0D,
            0.6D,
            0.2D,
            0.4D,
            0.5D,
            0.5D,
            phase,
            6.0D,
            maxTrackOffset);
    }

    @Test
    public void rightAndLeftMoversMirrorFlankOffset() {
        TornadoMotion.Result right = TornadoMotion.compute(base(MoverHand.RIGHT, 0.0D, 500.0D));
        TornadoMotion.Result left = TornadoMotion.compute(base(MoverHand.LEFT, 0.0D, 500.0D));
        TornadoMotion.Result none = TornadoMotion.compute(base(MoverHand.NONE, 0.0D, 500.0D));

        // Forward is +X: right-hand flank is +Z, left-hand flank is -Z, RFD pulls toward -X.
        assertEquals(-29.12D, right.offsetX, 1.0E-9D);
        assertEquals(148.8D, right.offsetZ, 1.0E-9D);
        assertEquals(-29.12D, left.offsetX, 1.0E-9D);
        assertEquals(-148.8D, left.offsetZ, 1.0E-9D);
        assertEquals(right.offsetX, none.offsetX, 0.0D);
        assertEquals(right.offsetZ, none.offsetZ, 0.0D);
        assertTrue(right.offsetZ > 0.0D);
        assertTrue(left.offsetZ < 0.0D);
    }

    @Test
    public void forwardAndRfdShiftOffsetAwayFromNotch() {
        TornadoMotion.Input lowRfd = input(
            0.0D,
            0.0D,
            true,
            0.0D,
            0.0D,
            1.0D,
            0.0D,
            0.0D,
            MoverHand.RIGHT,
            400.0D,
            800.0D,
            0.6D,
            0.2D,
            0.1D,
            0.5D,
            0.5D,
            0.0D,
            6.0D,
            500.0D);
        TornadoMotion.Input highRfd = input(
            0.0D,
            0.0D,
            true,
            0.0D,
            0.0D,
            1.0D,
            0.0D,
            0.0D,
            MoverHand.RIGHT,
            400.0D,
            800.0D,
            0.6D,
            0.2D,
            0.9D,
            0.5D,
            0.5D,
            0.0D,
            6.0D,
            500.0D);
        TornadoMotion.Result low = TornadoMotion.compute(lowRfd);
        TornadoMotion.Result high = TornadoMotion.compute(highRfd);
        assertTrue(high.offsetX < low.offsetX);
        assertEquals(low.offsetZ, high.offsetZ, 1.0E-9D);
    }

    @Test
    public void orientationProvidesForwardWhenParentVelocityIsZero() {
        TornadoMotion.Result north = TornadoMotion.compute(
            input(
                0.0D,
                0.0D,
                true,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                MoverHand.RIGHT,
                400.0D,
                800.0D,
                0.6D,
                0.2D,
                0.4D,
                0.5D,
                0.5D,
                0.0D,
                6.0D,
                500.0D));
        // orientation 0 -> forward (0, -1), right flank (1, 0): offset (inflow, rfd).
        assertEquals(148.8D, north.offsetX, 1.0E-9D);
        assertEquals(29.12D, north.offsetZ, 1.0E-9D);

        TornadoMotion.Result east = TornadoMotion.compute(
            input(
                0.0D,
                0.0D,
                true,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                Math.PI * 0.5D,
                MoverHand.RIGHT,
                400.0D,
                800.0D,
                0.6D,
                0.2D,
                0.4D,
                0.5D,
                0.5D,
                0.0D,
                6.0D,
                500.0D));
        assertEquals(-29.12D, east.offsetX, 1.0E-9D);
        assertEquals(148.8D, east.offsetZ, 1.0E-9D);
    }

    @Test
    public void phaseCurlOscillatesAlongTangent() {
        TornadoMotion.Result positive = TornadoMotion.compute(base(MoverHand.RIGHT, Math.PI * 0.5D, 500.0D));
        TornadoMotion.Result negative = TornadoMotion.compute(base(MoverHand.RIGHT, -Math.PI * 0.5D, 500.0D));
        assertEquals(148.8D + 50.4D, positive.offsetZ, 1.0E-9D);
        assertEquals(148.8D - 50.4D, negative.offsetZ, 1.0E-9D);
        assertEquals(positive.offsetX, negative.offsetX, 1.0E-9D);
    }

    @Test
    public void maxSpeedAndTrackOffsetClamp() {
        TornadoMotion.Result clamped = TornadoMotion.compute(
            input(
                0.0D,
                0.0D,
                true,
                0.0D,
                0.0D,
                5.0D,
                0.0D,
                0.0D,
                MoverHand.RIGHT,
                400.0D,
                800.0D,
                0.6D,
                0.2D,
                0.4D,
                0.5D,
                0.5D,
                0.0D,
                0.5D,
                100.0D));
        assertTrue(clamped.targetSpeed() <= 0.5D + EPS);
        assertTrue(clamped.offsetMagnitude() <= 100.0D + EPS);
        assertEquals(100.0D, clamped.offsetMagnitude(), 1.0E-9D);

        TornadoMotion.Result zeroSpeed = TornadoMotion.compute(
            input(
                0.0D,
                0.0D,
                true,
                0.0D,
                0.0D,
                5.0D,
                0.0D,
                0.0D,
                MoverHand.RIGHT,
                400.0D,
                800.0D,
                0.6D,
                0.2D,
                0.4D,
                0.5D,
                0.5D,
                0.0D,
                0.0D,
                100.0D));
        assertEquals(0.0D, zeroSpeed.targetVx, 0.0D);
        assertEquals(0.0D, zeroSpeed.targetVz, 0.0D);
    }

    @Test
    public void localCorrectionIsCappedAtTwoBlocksPerSecondPerAxis() {
        TornadoMotion.Result result = TornadoMotion.compute(
            input(
                0.0D,
                0.0D,
                true,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                0.0D,
                MoverHand.RIGHT,
                400.0D,
                800.0D,
                0.6D,
                0.2D,
                0.4D,
                0.5D,
                0.5D,
                0.0D,
                10.0D,
                500.0D));
        // Target is (148.8, 29.12) from the origin, so both corrections saturate at +2.
        assertEquals(2.0D, result.targetVx, 1.0E-9D);
        assertEquals(2.0D, result.targetVz, 1.0E-9D);
    }

    @Test
    public void unavailableParentReturnsZeroVelocityAndOffset() {
        TornadoMotion.Result result = TornadoMotion.compute(
            input(
                5.0D,
                6.0D,
                false,
                0.0D,
                0.0D,
                3.0D,
                0.0D,
                0.0D,
                MoverHand.RIGHT,
                400.0D,
                800.0D,
                0.6D,
                0.2D,
                0.4D,
                0.5D,
                0.5D,
                0.0D,
                6.0D,
                100.0D));
        assertEquals(5.0D, result.targetX, 0.0D);
        assertEquals(6.0D, result.targetZ, 0.0D);
        assertEquals(0.0D, result.targetVx, 0.0D);
        assertEquals(0.0D, result.targetVz, 0.0D);
        assertEquals(0.0D, result.offsetX, 0.0D);
        assertEquals(0.0D, result.offsetZ, 0.0D);

        TornadoMotion.Result nullInput = TornadoMotion.compute(null);
        assertEquals(0.0D, nullInput.targetSpeed(), 0.0D);
        assertEquals(0.0D, nullInput.offsetMagnitude(), 0.0D);
    }

    @Test
    public void helpersClampVectorsAndSanitizeNonFinite() {
        double[] speed = TornadoMotion.clampSpeed(3.0D, 4.0D, 2.0D);
        assertEquals(1.2D, speed[0], 1.0E-9D);
        assertEquals(1.6D, speed[1], 1.0E-9D);

        double[] unchanged = TornadoMotion.clampSpeed(3.0D, 4.0D, 10.0D);
        assertEquals(3.0D, unchanged[0], 0.0D);
        assertEquals(4.0D, unchanged[1], 0.0D);

        double[] badSpeed = TornadoMotion.clampSpeed(Double.NaN, Double.POSITIVE_INFINITY, 5.0D);
        assertEquals(0.0D, badSpeed[0], 0.0D);
        assertEquals(0.0D, badSpeed[1], 0.0D);

        double[] negativeCap = TornadoMotion.clampSpeed(3.0D, 4.0D, -1.0D);
        assertEquals(0.0D, negativeCap[0], 0.0D);
        assertEquals(0.0D, negativeCap[1], 0.0D);

        double[] track = TornadoMotion.clampTrack(30.0D, 40.0D, 25.0D);
        assertEquals(15.0D, track[0], 1.0E-9D);
        assertEquals(20.0D, track[1], 1.0E-9D);

        double[] badTrack = TornadoMotion.clampTrack(Double.NaN, 5.0D, 10.0D);
        assertEquals(0.0D, badTrack[0], 0.0D);
        assertEquals(5.0D, badTrack[1], 0.0D);

        double[] zeroTrack = TornadoMotion.clampTrack(3.0D, 4.0D, 0.0D);
        assertEquals(0.0D, zeroTrack[0], 0.0D);
        assertEquals(0.0D, zeroTrack[1], 0.0D);
    }

    @Test
    public void allNonFiniteInputsProduceFiniteOutputs() {
        TornadoMotion.Input input = new TornadoMotion.Input(
            Double.NaN,
            Double.POSITIVE_INFINITY,
            true,
            Double.NEGATIVE_INFINITY,
            Double.NaN,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
            null,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NaN,
            Double.NEGATIVE_INFINITY,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NaN,
            Double.POSITIVE_INFINITY);
        TornadoMotion.Result result = TornadoMotion.compute(input);
        assertFinite(result.targetX);
        assertFinite(result.targetZ);
        assertFinite(result.targetVx);
        assertFinite(result.targetVz);
        assertFinite(result.offsetX);
        assertFinite(result.offsetZ);
        assertEquals(0.0D, result.targetX, 0.0D);
        assertEquals(0.0D, result.targetZ, 0.0D);
        assertEquals(0.0D, result.targetVx, 0.0D);
        assertEquals(0.0D, result.targetVz, 0.0D);
        assertEquals(0.0D, result.offsetX, 0.0D);
        assertEquals(0.0D, result.offsetZ, 0.0D);
    }

    @Test
    public void computeIsDeterministic() {
        TornadoMotion.Input input = base(MoverHand.LEFT, 1.234D, 250.0D);
        TornadoMotion.Result first = TornadoMotion.compute(input);
        TornadoMotion.Result second = TornadoMotion.compute(input);
        assertEquals(first.targetX, second.targetX, 0.0D);
        assertEquals(first.targetZ, second.targetZ, 0.0D);
        assertEquals(first.targetVx, second.targetVx, 0.0D);
        assertEquals(first.targetVz, second.targetVz, 0.0D);
        assertEquals(first.offsetX, second.offsetX, 0.0D);
        assertEquals(first.offsetZ, second.offsetZ, 0.0D);
    }

    private static void assertFinite(double value) {
        assertTrue(Double.isFinite(value));
    }
}
