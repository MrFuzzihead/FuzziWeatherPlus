package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Pure deterministic tornado path/target motion helper.
 *
 * <p>
 * Positions and velocities are in blocks (treated as metres for track offsets) and blocks per second. The target
 * point is offset from the parent storm toward the inflow flank and away from the forward-flank RFD notch, plus a
 * bounded phase-driven curl along the flank tangent. The desired velocity is the parent velocity plus a capped
 * local correction toward the target, then clamped to the configured maximum speed.
 * </p>
 *
 * <p>
 * All inputs are sanitized and all outputs are finite. When the parent is unavailable the helper returns zero
 * desired velocity and zero offset; the caller is expected to relax the tornado's actual velocity toward zero.
 * </p>
 */
public final class TornadoMotion {

    private static final double PARENT_SPEED_EPSILON = 1.0E-6D;
    private static final double LOCAL_CORRECTION_SECONDS = 12.0D;
    private static final double MAX_LOCAL_DRIFT = 2.0D;
    private static final double MIN_INFLOW_REACH = 20.0D;

    private TornadoMotion() {}

    /** Computes the bounded target and desired velocity for one step. Null input returns a zero result. */
    public static Result compute(Input input) {
        if (input == null) {
            return new Result(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D);
        }

        double x = input.x;
        double z = input.z;
        if (!input.parentAvailable) {
            // No parent reference: hold position and ask the caller to relax velocity to zero.
            return new Result(x, z, 0.0D, 0.0D, 0.0D, 0.0D);
        }

        double parentX = input.parentX;
        double parentZ = input.parentZ;
        double parentVx = input.parentVx;
        double parentVz = input.parentVz;

        double forwardX;
        double forwardZ;
        double parentSpeed = Math.hypot(parentVx, parentVz);
        if (parentSpeed > PARENT_SPEED_EPSILON && Double.isFinite(parentSpeed)) {
            forwardX = parentVx / parentSpeed;
            forwardZ = parentVz / parentSpeed;
        } else {
            double orientation = input.orientationRadians;
            forwardX = Math.sin(orientation);
            forwardZ = -Math.cos(orientation);
        }

        // Right-hand flank of forward: rotate forward by +90 degrees in X/Z; left movers mirror it.
        double handSign = input.moverHand == MoverHand.LEFT ? -1.0D : 1.0D;
        double flankX = -forwardZ * handSign;
        double flankZ = forwardX * handSign;

        double meso = input.mesocycloneRadiusMeters;
        double stormRadius = input.stormRadiusMeters;
        double hook = input.hookEcho01;
        double occlusion = input.occlusion01;
        double rfd = input.rfdNotch01;
        double strength = input.strength01;

        double inflowUpper = Math.max(0.0D, 0.65D * stormRadius);
        double inflowLower = Math.min(MIN_INFLOW_REACH, inflowUpper);
        double inflowReach = clamp(
            0.50D * meso * (0.50D + 0.50D * hook) * (1.0D - 0.35D * occlusion),
            inflowLower,
            inflowUpper);

        double rfdUpper = Math.max(0.0D, 0.40D * stormRadius);
        double rfdReach = clamp(0.35D * meso * rfd * (0.40D + 0.60D * occlusion), 0.0D, rfdUpper);

        double amplitude = 0.18D * meso * (0.40D + 0.60D * strength) * Math.sin(input.phase);
        double flankOffset = inflowReach + amplitude;
        double offsetX = flankX * flankOffset - forwardX * rfdReach;
        double offsetZ = flankZ * flankOffset - forwardZ * rfdReach;

        double[] clampedTrack = clampTrack(offsetX, offsetZ, input.maxTrackOffsetBlocks);
        offsetX = clampedTrack[0];
        offsetZ = clampedTrack[1];

        double targetX = parentX + offsetX;
        double targetZ = parentZ + offsetZ;

        double correctionX = clamp((targetX - x) / LOCAL_CORRECTION_SECONDS, -MAX_LOCAL_DRIFT, MAX_LOCAL_DRIFT);
        double correctionZ = clamp((targetZ - z) / LOCAL_CORRECTION_SECONDS, -MAX_LOCAL_DRIFT, MAX_LOCAL_DRIFT);
        double[] clampedSpeed = clampSpeed(
            parentVx + correctionX,
            parentVz + correctionZ,
            input.maxSpeedBlocksPerSecond);

        return new Result(targetX, targetZ, clampedSpeed[0], clampedSpeed[1], offsetX, offsetZ);
    }

    /** Clamps a 2D velocity vector to a non-negative maximum magnitude. Non-finite values sanitize to zero. */
    public static double[] clampSpeed(double vx, double vz, double maxSpeed) {
        double x = finiteOrZero(vx);
        double z = finiteOrZero(vz);
        double max = Math.max(0.0D, finiteOrZero(maxSpeed));
        double speed = Math.hypot(x, z);
        if (speed <= 0.0D) return new double[] { 0.0D, 0.0D };
        if (speed > max) {
            double scale = max / speed;
            x *= scale;
            z *= scale;
        }
        return new double[] { finiteOrZero(x), finiteOrZero(z) };
    }

    /** Clamps a 2D offset vector to a non-negative maximum magnitude. Non-finite values sanitize to zero. */
    public static double[] clampTrack(double offsetX, double offsetZ, double maxTrackOffset) {
        double ox = finiteOrZero(offsetX);
        double oz = finiteOrZero(offsetZ);
        double max = Math.max(0.0D, finiteOrZero(maxTrackOffset));
        double magnitude = Math.hypot(ox, oz);
        if (magnitude <= 0.0D) return new double[] { 0.0D, 0.0D };
        if (magnitude > max) {
            double scale = max / magnitude;
            ox *= scale;
            oz *= scale;
        }
        return new double[] { finiteOrZero(ox), finiteOrZero(oz) };
    }

    private static double clamp(double value, double min, double max) {
        double safe = finiteOrZero(value);
        if (safe < min) return min;
        if (safe > max) return max;
        return safe;
    }

    private static double clamp01(double value) {
        return clamp(value, 0.0D, 1.0D);
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    /** Immutable sanitized inputs for one motion calculation. */
    public static final class Input {

        public final double x;
        public final double z;
        public final boolean parentAvailable;
        public final double parentX;
        public final double parentZ;
        public final double parentVx;
        public final double parentVz;
        public final double orientationRadians;
        public final MoverHand moverHand;
        public final double mesocycloneRadiusMeters;
        public final double stormRadiusMeters;
        public final double hookEcho01;
        public final double occlusion01;
        public final double rfdNotch01;
        public final double inflow01;
        public final double strength01;
        public final double phase;
        public final double maxSpeedBlocksPerSecond;
        public final double maxTrackOffsetBlocks;

        public Input(double x, double z, boolean parentAvailable, double parentX, double parentZ, double parentVx,
            double parentVz, double orientationRadians, MoverHand moverHand, double mesocycloneRadiusMeters,
            double stormRadiusMeters, double hookEcho01, double occlusion01, double rfdNotch01, double inflow01,
            double strength01, double phase, double maxSpeedBlocksPerSecond, double maxTrackOffsetBlocks) {
            this.x = finiteOrZero(x);
            this.z = finiteOrZero(z);
            this.parentAvailable = parentAvailable;
            this.parentX = finiteOrZero(parentX);
            this.parentZ = finiteOrZero(parentZ);
            this.parentVx = finiteOrZero(parentVx);
            this.parentVz = finiteOrZero(parentVz);
            this.orientationRadians = finiteOrZero(orientationRadians);
            this.moverHand = moverHand == null ? MoverHand.NONE : moverHand;
            this.mesocycloneRadiusMeters = Math.max(0.0D, finiteOrZero(mesocycloneRadiusMeters));
            this.stormRadiusMeters = Math.max(0.0D, finiteOrZero(stormRadiusMeters));
            this.hookEcho01 = clamp01(hookEcho01);
            this.occlusion01 = clamp01(occlusion01);
            this.rfdNotch01 = clamp01(rfdNotch01);
            this.inflow01 = clamp01(inflow01);
            this.strength01 = clamp01(strength01);
            this.phase = finiteOrZero(phase);
            this.maxSpeedBlocksPerSecond = Math.max(0.0D, finiteOrZero(maxSpeedBlocksPerSecond));
            this.maxTrackOffsetBlocks = Math.max(0.0D, finiteOrZero(maxTrackOffsetBlocks));
        }

        public double x() {
            return x;
        }

        public double z() {
            return z;
        }

        public boolean parentAvailable() {
            return parentAvailable;
        }

        public double parentX() {
            return parentX;
        }

        public double parentZ() {
            return parentZ;
        }

        public double parentVx() {
            return parentVx;
        }

        public double parentVz() {
            return parentVz;
        }

        public double orientationRadians() {
            return orientationRadians;
        }

        public MoverHand moverHand() {
            return moverHand;
        }

        public double mesocycloneRadiusMeters() {
            return mesocycloneRadiusMeters;
        }

        public double stormRadiusMeters() {
            return stormRadiusMeters;
        }

        public double hookEcho01() {
            return hookEcho01;
        }

        public double occlusion01() {
            return occlusion01;
        }

        public double rfdNotch01() {
            return rfdNotch01;
        }

        public double inflow01() {
            return inflow01;
        }

        public double strength01() {
            return strength01;
        }

        public double phase() {
            return phase;
        }

        public double maxSpeedBlocksPerSecond() {
            return maxSpeedBlocksPerSecond;
        }

        public double maxTrackOffsetBlocks() {
            return maxTrackOffsetBlocks;
        }
    }

    /** Immutable finite result of one motion calculation. */
    public static final class Result {

        public final double targetX;
        public final double targetZ;
        public final double targetVx;
        public final double targetVz;
        public final double offsetX;
        public final double offsetZ;

        public Result(double targetX, double targetZ, double targetVx, double targetVz, double offsetX,
            double offsetZ) {
            this.targetX = finiteOrZero(targetX);
            this.targetZ = finiteOrZero(targetZ);
            this.targetVx = finiteOrZero(targetVx);
            this.targetVz = finiteOrZero(targetVz);
            this.offsetX = finiteOrZero(offsetX);
            this.offsetZ = finiteOrZero(offsetZ);
        }

        public double targetX() {
            return targetX;
        }

        public double targetZ() {
            return targetZ;
        }

        public double targetVx() {
            return targetVx;
        }

        public double targetVz() {
            return targetVz;
        }

        public double offsetX() {
            return offsetX;
        }

        public double offsetZ() {
            return offsetZ;
        }

        public double targetSpeed() {
            return Math.hypot(targetVx, targetVz);
        }

        public double offsetMagnitude() {
            return Math.hypot(offsetX, offsetZ);
        }

        @Override
        public String toString() {
            return "Result[target=(" + targetX
                + ","
                + targetZ
                + "), velocity=("
                + targetVx
                + ","
                + targetVz
                + "), offset=("
                + offsetX
                + ","
                + offsetZ
                + ")]";
        }
    }
}
