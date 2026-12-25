package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Immutable aggregate storm kinematics diagnostics derived from a vertical wind profile.
 *
 * <p>
 * Profiles without at least 1 km of depth or without measurable wind shear degrade to legacy semantics: unavailable,
 * fallback/surface winds for every displayed vector, zero SRH and directional shear, and no preferred mover hand.
 * Available diagnostics are computed over the profile top capped at 6000 m AGL.
 * </p>
 */
public final class StormKinematics {

    public static final double DEFAULT_BUNKERS_DEVIATION_MPS = StormMotion.DEFAULT_DEVIATION_MPS;

    private static final double MAX_DIAGNOSTIC_DEPTH_METERS = 6000.0D;
    private static final double LOW_LAYER_DEPTH_METERS = 1000.0D;
    private static final double MID_LAYER_DEPTH_METERS = 3000.0D;
    private static final double ZERO_SRH_THRESHOLD = 1.0D;

    public final boolean available;
    public final double profileDepthMeters;
    public final WindVector surfaceWind;
    public final WindVector meanWind0to6;
    public final WindVector shearVector0to6;
    public final double bulkShear0to6Mps;
    public final WindVector meanLow;
    public final WindVector meanUpper;
    public final WindVector lowMean;
    public final WindVector upperMean;
    public final double directionalShearDegrees;
    public final WindVector bunkersRightMover;
    public final WindVector bunkersLeftMover;
    public final double srhRight01;
    public final double srhRight03;
    public final double srhLeft01;
    public final double srhLeft03;
    public final MoverHand preferredHand;
    public final double bunkersDeviationD;

    public StormKinematics(VerticalWindProfile profile, WindVector fallbackSurfaceWind, double bunkersDeviationD) {
        this(computeSnapshot(profile, fallbackSurfaceWind, bunkersDeviationD));
    }

    public StormKinematics(VerticalWindProfile profile, WindVector fallbackSurfaceWind) {
        this(profile, fallbackSurfaceWind, DEFAULT_BUNKERS_DEVIATION_MPS);
    }

    private StormKinematics(Snapshot snapshot) {
        this.available = snapshot.available;
        this.profileDepthMeters = snapshot.profileDepthMeters;
        this.surfaceWind = snapshot.surfaceWind;
        this.meanWind0to6 = snapshot.meanWind0to6;
        this.shearVector0to6 = snapshot.shearVector0to6;
        this.bulkShear0to6Mps = snapshot.bulkShear0to6Mps;
        this.meanLow = snapshot.meanLow;
        this.meanUpper = snapshot.meanUpper;
        this.lowMean = snapshot.meanLow;
        this.upperMean = snapshot.meanUpper;
        this.directionalShearDegrees = snapshot.directionalShearDegrees;
        this.bunkersRightMover = snapshot.bunkersRightMover;
        this.bunkersLeftMover = snapshot.bunkersLeftMover;
        this.srhRight01 = snapshot.srhRight01;
        this.srhRight03 = snapshot.srhRight03;
        this.srhLeft01 = snapshot.srhLeft01;
        this.srhLeft03 = snapshot.srhLeft03;
        this.preferredHand = snapshot.preferredHand;
        this.bunkersDeviationD = snapshot.bunkersDeviationD;
    }

    public static StormKinematics compute(VerticalWindProfile profile, WindVector fallbackSurfaceWind,
        double bunkersDeviationD) {
        return new StormKinematics(computeSnapshot(profile, fallbackSurfaceWind, bunkersDeviationD));
    }

    public static StormKinematics analyze(VerticalWindProfile profile, WindVector fallbackSurfaceWind,
        double bunkersDeviationD) {
        return compute(profile, fallbackSurfaceWind, bunkersDeviationD);
    }

    public static StormKinematics from(VerticalWindProfile profile, WindVector fallbackSurfaceWind,
        double bunkersDeviationD) {
        return compute(profile, fallbackSurfaceWind, bunkersDeviationD);
    }

    public static StormKinematics of(VerticalWindProfile profile, WindVector fallbackSurfaceWind,
        double bunkersDeviationD) {
        return compute(profile, fallbackSurfaceWind, bunkersDeviationD);
    }

    public static StormKinematics calculate(VerticalWindProfile profile, WindVector fallbackSurfaceWind,
        double bunkersDeviationD) {
        return compute(profile, fallbackSurfaceWind, bunkersDeviationD);
    }

    public static StormKinematics legacy(WindVector surfaceWind) {
        WindVector surface = surfaceWind == null ? WindVector.ZERO : surfaceWind;
        return new StormKinematics(unavailableSnapshot(surface, 0.0D, 0.0D));
    }

    public static StormKinematics fromSnapshot(Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        return new StormKinematics(snapshot);
    }

    public static StormKinematics restore(Snapshot snapshot) {
        return fromSnapshot(snapshot);
    }

    public Snapshot snapshot() {
        return new Snapshot(
            available,
            profileDepthMeters,
            surfaceWind,
            meanWind0to6,
            shearVector0to6,
            bulkShear0to6Mps,
            meanLow,
            meanUpper,
            directionalShearDegrees,
            bunkersRightMover,
            bunkersLeftMover,
            srhRight01,
            srhRight03,
            srhLeft01,
            srhLeft03,
            preferredHand,
            bunkersDeviationD);
    }

    private static Snapshot computeSnapshot(VerticalWindProfile profile, WindVector fallbackSurfaceWind,
        double bunkersDeviationD) {
        double deviation = finiteOrZero(bunkersDeviationD);
        WindVector fallback = fallbackSurfaceWind == null ? WindVector.ZERO : fallbackSurfaceWind;

        if (profile == null || !profile.hasWindShear()) {
            WindVector surface = profile == null ? fallback : profile.atHeight(0.0D);
            double depth = profile == null ? 0.0D : Math.max(0.0D, finiteOrZero(profile.profileDepthMeters()));
            return unavailableSnapshot(surface, depth, deviation);
        }

        double top = Math.max(0.0D, Math.min(MAX_DIAGNOSTIC_DEPTH_METERS, finiteOrZero(profile.topHeight())));
        WindVector mean = profile.layerMean(0.0D, top);
        WindVector shear = profile.shearVector(0.0D, top);
        double bulkShear = finiteOrZero(shear.magnitude());

        double lowTop = Math.min(LOW_LAYER_DEPTH_METERS, top);
        WindVector lowMean = profile.layerMean(0.0D, lowTop);
        WindVector upperMean = top > LOW_LAYER_DEPTH_METERS ? profile.layerMean(lowTop, top) : lowMean;
        double directionalShear = normalize180(bearingDegrees(upperMean) - bearingDegrees(lowMean));

        StormMotion.Result motion = StormMotion.compute(profile, deviation, top);
        WindVector rightMover = motion.right == null ? mean : motion.right;
        WindVector leftMover = motion.left == null ? mean : motion.left;

        double depth1 = Math.min(LOW_LAYER_DEPTH_METERS, top);
        double depth3 = Math.min(MID_LAYER_DEPTH_METERS, top);
        double srhRight01 = finiteOrZero(profile.stormRelativeHelicity(0.0D, depth1, rightMover));
        double srhRight03 = finiteOrZero(profile.stormRelativeHelicity(0.0D, depth3, rightMover));
        double srhLeft01 = finiteOrZero(profile.stormRelativeHelicity(0.0D, depth1, leftMover));
        double srhLeft03 = finiteOrZero(profile.stormRelativeHelicity(0.0D, depth3, leftMover));

        double rightScore = srhRight01 + srhRight03;
        double leftScore = srhLeft01 + srhLeft03;
        MoverHand preferredHand;
        if (Math.abs(rightScore) <= ZERO_SRH_THRESHOLD && Math.abs(leftScore) <= ZERO_SRH_THRESHOLD) {
            preferredHand = MoverHand.NONE;
        } else if (rightScore >= leftScore) {
            preferredHand = MoverHand.RIGHT;
        } else {
            preferredHand = MoverHand.LEFT;
        }

        double depth = Math.max(0.0D, finiteOrZero(profile.profileDepthMeters()));
        return new Snapshot(
            true,
            depth,
            profile.atHeight(0.0D),
            mean,
            shear,
            bulkShear,
            lowMean,
            upperMean,
            directionalShear,
            rightMover,
            leftMover,
            srhRight01,
            srhRight03,
            srhLeft01,
            srhLeft03,
            preferredHand,
            deviation);
    }

    private static Snapshot unavailableSnapshot(WindVector surfaceWind, double profileDepthMeters,
        double bunkersDeviationD) {
        WindVector surface = surfaceWind == null ? WindVector.ZERO : surfaceWind;
        return new Snapshot(
            false,
            profileDepthMeters,
            surface,
            surface,
            WindVector.ZERO,
            0.0D,
            surface,
            surface,
            0.0D,
            surface,
            surface,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            MoverHand.NONE,
            bunkersDeviationD);
    }

    public boolean available() {
        return available;
    }

    public double profileDepthMeters() {
        return profileDepthMeters;
    }

    public WindVector surfaceWind() {
        return surfaceWind;
    }

    public WindVector meanWind0to6() {
        return meanWind0to6;
    }

    public WindVector shearVector0to6() {
        return shearVector0to6;
    }

    public double bulkShear0to6Mps() {
        return bulkShear0to6Mps;
    }

    public WindVector meanLow() {
        return meanLow;
    }

    public WindVector lowMean() {
        return meanLow;
    }

    public WindVector meanUpper() {
        return meanUpper;
    }

    public WindVector upperMean() {
        return meanUpper;
    }

    public double directionalShearDegrees() {
        return directionalShearDegrees;
    }

    /** Absolute directional turning in degrees over the low-to-mid layer. */
    public double directionalShearVeering() {
        return Math.abs(directionalShearDegrees);
    }

    public double directionalShearSignedDegrees() {
        return directionalShearDegrees;
    }

    public WindVector bunkersRightMover() {
        return bunkersRightMover;
    }

    public WindVector bunkersLeftMover() {
        return bunkersLeftMover;
    }

    public double srhRight01() {
        return srhRight01;
    }

    public double srhRight03() {
        return srhRight03;
    }

    public double srhLeft01() {
        return srhLeft01;
    }

    public double srhLeft03() {
        return srhLeft03;
    }

    public double srhRight0to1() {
        return srhRight01;
    }

    public double srhRight0to3() {
        return srhRight03;
    }

    public double srhLeft0to1() {
        return srhLeft01;
    }

    public double srhLeft0to3() {
        return srhLeft03;
    }

    public MoverHand preferredHand() {
        return preferredHand;
    }

    public MoverHand preferredMoverHand() {
        return preferredHand;
    }

    /** Combined 0-1 km plus 0-3 km SRH for the requested hand; NONE returns the larger positive score. */
    public double srhForHand(MoverHand hand) {
        MoverHand target = hand == null ? MoverHand.NONE : hand;
        if (target == MoverHand.RIGHT) return srhRight01 + srhRight03;
        if (target == MoverHand.LEFT) return srhLeft01 + srhLeft03;
        return Math.max(0.0D, Math.max(srhRight01 + srhRight03, srhLeft01 + srhLeft03));
    }

    public double srh01ForHand(MoverHand hand) {
        MoverHand target = hand == null ? MoverHand.NONE : hand;
        if (target == MoverHand.RIGHT) return srhRight01;
        if (target == MoverHand.LEFT) return srhLeft01;
        return Math.max(0.0D, Math.max(srhRight01, srhLeft01));
    }

    public double srh03ForHand(MoverHand hand) {
        MoverHand target = hand == null ? MoverHand.NONE : hand;
        if (target == MoverHand.RIGHT) return srhRight03;
        if (target == MoverHand.LEFT) return srhLeft03;
        return Math.max(0.0D, Math.max(srhRight03, srhLeft03));
    }

    /** Bearing in degrees with 0 north (+Z), 90 east (+X), normalized to [0, 360). */
    public static double bearingDegrees(WindVector wind) {
        if (wind == null) return 0.0D;
        double magnitude = Math.hypot(wind.x, wind.z);
        if (!(magnitude > 1.0E-12D) || !Double.isFinite(magnitude)) return 0.0D;
        double degrees = Math.toDegrees(Math.atan2(wind.x, wind.z));
        degrees = degrees % 360.0D;
        if (degrees < 0.0D) degrees += 360.0D;
        if (degrees >= 360.0D) degrees -= 360.0D;
        return finiteOrZero(degrees);
    }

    /** Normalizes an angle in degrees to [-180, 180]. */
    public static double normalize180(double degrees) {
        if (!Double.isFinite(degrees)) return 0.0D;
        double value = degrees % 360.0D;
        if (value > 180.0D) value -= 360.0D;
        if (value < -180.0D) value += 360.0D;
        return value == 0.0D ? 0.0D : value;
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    /** Immutable portable snapshot of all storm kinematics diagnostics. */
    public static final class Snapshot {

        public final boolean available;
        public final double profileDepthMeters;
        public final WindVector surfaceWind;
        public final WindVector meanWind0to6;
        public final WindVector shearVector0to6;
        public final double bulkShear0to6Mps;
        public final WindVector meanLow;
        public final WindVector meanUpper;
        public final double directionalShearDegrees;
        public final WindVector bunkersRightMover;
        public final WindVector bunkersLeftMover;
        public final double srhRight01;
        public final double srhRight03;
        public final double srhLeft01;
        public final double srhLeft03;
        public final MoverHand preferredHand;
        public final double bunkersDeviationD;

        public Snapshot(boolean available, double profileDepthMeters, WindVector surfaceWind, WindVector meanWind0to6,
            WindVector shearVector0to6, double bulkShear0to6Mps, WindVector meanLow, WindVector meanUpper,
            double directionalShearDegrees, WindVector bunkersRightMover, WindVector bunkersLeftMover,
            double srhRight01, double srhRight03, double srhLeft01, double srhLeft03, MoverHand preferredHand) {
            this(
                available,
                profileDepthMeters,
                surfaceWind,
                meanWind0to6,
                shearVector0to6,
                bulkShear0to6Mps,
                meanLow,
                meanUpper,
                directionalShearDegrees,
                bunkersRightMover,
                bunkersLeftMover,
                srhRight01,
                srhRight03,
                srhLeft01,
                srhLeft03,
                preferredHand,
                0.0D);
        }

        public Snapshot(boolean available, double profileDepthMeters, WindVector surfaceWind, WindVector meanWind0to6,
            WindVector shearVector0to6, double bulkShear0to6Mps, WindVector meanLow, WindVector meanUpper,
            double directionalShearDegrees, WindVector bunkersRightMover, WindVector bunkersLeftMover,
            double srhRight01, double srhRight03, double srhLeft01, double srhLeft03, MoverHand preferredHand,
            double bunkersDeviationD) {
            WindVector safeSurface = surfaceWind == null ? WindVector.ZERO : surfaceWind;
            this.available = available;
            this.profileDepthMeters = Math.max(0.0D, finiteOrZero(profileDepthMeters));
            this.surfaceWind = safeSurface;
            this.meanWind0to6 = meanWind0to6 == null ? safeSurface : meanWind0to6;
            this.shearVector0to6 = shearVector0to6 == null ? WindVector.ZERO : shearVector0to6;
            this.bulkShear0to6Mps = Math.max(0.0D, finiteOrZero(bulkShear0to6Mps));
            this.meanLow = meanLow == null ? safeSurface : meanLow;
            this.meanUpper = meanUpper == null ? safeSurface : meanUpper;
            this.directionalShearDegrees = normalize180(directionalShearDegrees);
            this.bunkersRightMover = bunkersRightMover == null ? safeSurface : bunkersRightMover;
            this.bunkersLeftMover = bunkersLeftMover == null ? safeSurface : bunkersLeftMover;
            this.srhRight01 = finiteOrZero(srhRight01);
            this.srhRight03 = finiteOrZero(srhRight03);
            this.srhLeft01 = finiteOrZero(srhLeft01);
            this.srhLeft03 = finiteOrZero(srhLeft03);
            this.preferredHand = preferredHand == null ? MoverHand.NONE : preferredHand;
            this.bunkersDeviationD = finiteOrZero(bunkersDeviationD);
        }

        public StormKinematics restore() {
            return StormKinematics.fromSnapshot(this);
        }

        public StormKinematics toKinematics() {
            return StormKinematics.fromSnapshot(this);
        }
    }
}
