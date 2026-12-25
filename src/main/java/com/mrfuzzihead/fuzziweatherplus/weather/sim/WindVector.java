package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/** Immutable horizontal wind vector in metres per second, with +X east and +Z north. */
public final class WindVector {

    public static final WindVector ZERO = new WindVector(0.0D, 0.0D);

    private static final double NORMALIZE_EPSILON = 1.0E-9D;

    /** Component toward +X, in metres per second. */
    public final double x;

    /** Component toward +Z, in metres per second. */
    public final double z;

    public WindVector(double x, double z) {
        this.x = sanitize(x);
        this.z = sanitize(z);
    }

    public static WindVector of(double x, double z) {
        return new WindVector(x, z);
    }

    private static double sanitize(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    public double x() {
        return x;
    }

    public double z() {
        return z;
    }

    public double getX() {
        return x;
    }

    public double getZ() {
        return z;
    }

    public WindVector add(WindVector other) {
        WindVector o = other == null ? ZERO : other;
        return new WindVector(x + o.x, z + o.z);
    }

    public WindVector subtract(WindVector other) {
        WindVector o = other == null ? ZERO : other;
        return new WindVector(x - o.x, z - o.z);
    }

    public WindVector scale(double factor) {
        return new WindVector(x * factor, z * factor);
    }

    public double dot(WindVector other) {
        WindVector o = other == null ? ZERO : other;
        return x * o.x + z * o.z;
    }

    /** Scalar cross product (x1*z2 - z1*x2) in the horizontal plane. */
    public double cross(WindVector other) {
        WindVector o = other == null ? ZERO : other;
        return x * o.z - z * o.x;
    }

    public double magnitude() {
        return Math.hypot(x, z);
    }

    public WindVector normalized() {
        double magnitude = magnitude();
        if (!(magnitude > NORMALIZE_EPSILON) || !Double.isFinite(magnitude)) {
            return ZERO;
        }
        return new WindVector(x / magnitude, z / magnitude);
    }

    /** Rotate 90 degrees to the right: (x, z) -> (z, -x). */
    public WindVector rightPerpendicular() {
        return new WindVector(z, -x);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof WindVector)) return false;
        WindVector that = (WindVector) other;
        return Double.compare(x, that.x) == 0 && Double.compare(z, that.z) == 0;
    }

    @Override
    public int hashCode() {
        long xBits = Double.doubleToLongBits(x);
        long zBits = Double.doubleToLongBits(z);
        int result = (int) (xBits ^ (xBits >>> 32));
        result = 31 * result + (int) (zBits ^ (zBits >>> 32));
        return result;
    }

    @Override
    public String toString() {
        return "WindVector[x=" + x + ", z=" + z + "]";
    }
}
