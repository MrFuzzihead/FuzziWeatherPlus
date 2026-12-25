package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Pure Bunkers-like storm motion from a vertical wind profile. */
public final class StormMotion {

    public static final double DEFAULT_DEVIATION_MPS = 7.5D;
    private static final double MAX_DEPTH_METERS = 6000.0D;
    private static final double MIN_SHEAR_MPS = 1.0E-6D;

    private StormMotion() {}

    public static Result compute(VerticalWindProfile profile, double deviationMps) {
        if (profile == null) return new Result(WindVector.ZERO, WindVector.ZERO, WindVector.ZERO, false);
        return compute(profile, deviationMps, profile.topHeight());
    }

    public static Result compute(VerticalWindProfile profile, double deviationMps, double topMeters) {
        if (profile == null) return new Result(WindVector.ZERO, WindVector.ZERO, WindVector.ZERO, false);
        double effectiveTop = Math.max(0.0D, Math.min(MAX_DEPTH_METERS, profile.topHeight()));
        if (Double.isFinite(topMeters)) {
            effectiveTop = Math.min(effectiveTop, Math.max(0.0D, topMeters));
        }
        double deviation = Double.isFinite(deviationMps) ? deviationMps : 0.0D;
        WindVector mean = profile.layerMean(0.0D, effectiveTop);
        WindVector shear = profile.shearVector(0.0D, effectiveTop);
        if (shear.magnitude() <= MIN_SHEAR_MPS) {
            return new Result(mean, mean, mean, false);
        }
        WindVector rightPerp = shear.normalized()
            .rightPerpendicular();
        WindVector right = mean.add(rightPerp.scale(deviation));
        WindVector left = mean.subtract(rightPerp.scale(deviation));
        return new Result(mean, right, left, true);
    }

    public static Result bunkers(VerticalWindProfile profile, double deviationMps) {
        return compute(profile, deviationMps);
    }

    public static Result bunkers(VerticalWindProfile profile, double deviationMps, double topMeters) {
        return compute(profile, deviationMps, topMeters);
    }

    public static Result analyze(VerticalWindProfile profile, double deviationMps) {
        return compute(profile, deviationMps);
    }

    public static Result calculate(VerticalWindProfile profile, double deviationMps) {
        return compute(profile, deviationMps);
    }

    /** Immutable Bunkers storm-motion result. */
    public static final class Result {

        public final WindVector mean;
        public final WindVector right;
        public final WindVector left;
        public final boolean valid;

        public Result(WindVector mean, WindVector right, WindVector left, boolean valid) {
            WindVector safeMean = mean == null ? WindVector.ZERO : mean;
            this.mean = safeMean;
            this.right = right == null ? safeMean : right;
            this.left = left == null ? safeMean : left;
            this.valid = valid;
        }

        public WindVector mean() {
            return mean;
        }

        public WindVector right() {
            return right;
        }

        public WindVector left() {
            return left;
        }

        public boolean valid() {
            return valid;
        }

        public WindVector rightMover() {
            return right;
        }

        public WindVector leftMover() {
            return left;
        }
    }
}
