package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Pure deterministic eligibility policy for supercell splitting.
 *
 * <p>
 * The policy never mutates state, never consumes randomness and never spawns storms. It only answers whether a
 * supercell may split on this step and which hand the favored parent and the opposite-handed child receive. All
 * thresholds are explicit constants so callers, reports and tests share the same definition.
 * </p>
 */
public final class SupercellSplitPolicy {

    public static final double MIN_ROTATION_STRENGTH = 0.60D;
    public static final double MIN_DIRECTIONAL_SHEAR_DEGREES = 25.0D;
    public static final double MIN_SRH_0TO3_M2S2 = 80.0D;
    public static final double MIN_BULK_SHEAR_MPS = 20.0D;
    public static final double MIN_AGE_SECONDS = 180.0D;
    public static final double MIN_REMAINING_LIFETIME_SECONDS = 900.0D;
    public static final double MIN_PRECIPITATION01 = 0.35D;
    public static final double MIN_COLD_POOL01 = 0.20D;
    public static final double MAX_COLD_POOL01 = 0.80D;

    private static final String REASON_ELIGIBLE = "eligible";

    private SupercellSplitPolicy() {}

    /**
     * Evaluates split eligibility from immutable inputs. Returns a decision with {@code eligible=false} and
     * {@code NONE} hands whenever any threshold fails.
     */
    public static Decision evaluate(boolean dynamicsEnabled, StormMode mode, StormRotation rotation,
        StormKinematics kinematics, MoverHand hand, LifecycleStage lifecycleStage, double ageSeconds,
        double remainingLifetimeSeconds, double precipitation01, double coldPool01, double splitCooldownSeconds,
        int splitGeneration, int maxSplitGeneration, int splitsUsed, int maxSplitsPerStorm) {
        if (!dynamicsEnabled) return Decision.denied("dynamics-disabled");
        if (mode != StormMode.SUPERCELL) return Decision.denied("mode-not-supercell");
        if (rotation == null) return Decision.denied("no-rotation");
        if (rotation.stage() != StormRotation.Stage.MATURE) return Decision.denied("rotation-not-mature");
        if (!(rotation.updraftRotation01() >= MIN_ROTATION_STRENGTH)) return Decision.denied("rotation-too-weak");
        if (kinematics == null || !kinematics.available()) return Decision.denied("kinematics-unavailable");

        MoverHand currentHand = hand == null ? MoverHand.NONE : hand;
        MoverHand preferred = kinematics.preferredHand();
        if (currentHand == MoverHand.NONE) return Decision.denied("no-hand");
        if (preferred == null || preferred == MoverHand.NONE) return Decision.denied("no-preferred-hand");

        double veering = Math.abs(kinematics.directionalShearDegrees());
        if (!(veering >= MIN_DIRECTIONAL_SHEAR_DEGREES)) return Decision.denied("directional-shear-too-low");

        double srh0to3 = Math.max(kinematics.srh03ForHand(preferred), 0.0D);
        if (!(srh0to3 >= MIN_SRH_0TO3_M2S2)) return Decision.denied("srh-too-low");
        if (!(kinematics.bulkShear0to6Mps() >= MIN_BULK_SHEAR_MPS)) return Decision.denied("bulk-shear-too-low");

        if (lifecycleStage != LifecycleStage.MATURE) return Decision.denied("lifecycle-not-mature");
        if (!(ageSeconds >= MIN_AGE_SECONDS)) return Decision.denied("too-young");
        if (!(remainingLifetimeSeconds >= MIN_REMAINING_LIFETIME_SECONDS)) {
            return Decision.denied("remaining-lifetime-too-low");
        }
        if (!(precipitation01 >= MIN_PRECIPITATION01)) return Decision.denied("precipitation-too-low");
        if (!(coldPool01 >= MIN_COLD_POOL01 && coldPool01 <= MAX_COLD_POOL01)) {
            return Decision.denied("cold-pool-out-of-range");
        }
        if (!(splitCooldownSeconds <= 0.0D)) return Decision.denied("split-cooldown-active");

        int generation = Math.max(0, splitGeneration);
        int generationCap = Math.max(0, maxSplitGeneration);
        int used = Math.max(0, splitsUsed);
        int perStormCap = Math.max(0, maxSplitsPerStorm);
        if (generation >= generationCap) return Decision.denied("generation-cap");
        if (used >= perStormCap) return Decision.denied("split-cap");

        MoverHand child = preferred.opposite();
        return new Decision(true, preferred, child, REASON_ELIGIBLE);
    }

    /** Immutable result of one split policy evaluation. */
    public static final class Decision {

        public final boolean eligible;
        public final MoverHand favoredHand;
        public final MoverHand childHand;
        public final String reason;

        public Decision(boolean eligible, MoverHand favoredHand, MoverHand childHand, String reason) {
            this.eligible = eligible;
            this.favoredHand = eligible && favoredHand != null ? favoredHand : MoverHand.NONE;
            this.childHand = eligible && childHand != null ? childHand : MoverHand.NONE;
            this.reason = reason == null ? "" : reason;
        }

        public static Decision denied(String reason) {
            return new Decision(false, MoverHand.NONE, MoverHand.NONE, reason);
        }

        public boolean eligible() {
            return eligible;
        }

        public MoverHand favoredHand() {
            return favoredHand;
        }

        public MoverHand childHand() {
            return childHand;
        }

        public String reason() {
            return reason;
        }

        @Override
        public String toString() {
            return "Decision[eligible=" + eligible
                + ", favoredHand="
                + favoredHand
                + ", childHand="
                + childHand
                + ", reason="
                + reason
                + "]";
        }
    }
}
