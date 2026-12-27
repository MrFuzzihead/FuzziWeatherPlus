package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Pure deterministic bounded storm-track climatology envelope model for M6.3c. It maps seed, simulated time and
 * bounded seasonal/regime cycles to storm-type mix, initiation interval, intensity/hail/tornado propensities and
 * preferred motion statistics. It uses no observational storm-track data, weather model or future prediction; it is a
 * reproducible design-level climatology proxy.
 */
public final class StormClimatologyModel {

    private static final double SECONDS_PER_DAY = 86400.0D;
    private static final double TWO_PI = Math.PI * 2.0D;

    private StormClimatologyModel() {}

    /** Immutable envelope at one simulated time. */
    public static final class Envelope {

        public final double season01;
        public final double regime01;
        public final double spawnIntervalSeconds;
        public final double intensityMean01;
        public final double hailPropensity01;
        public final double tornadoPropensity01;
        public final double preferredMotionBearingDegrees;
        public final double preferredMotionSpeedMps;
        public final double lpShare01;
        public final double hpShare01;
        public final double classicShare01;
        public final double[] modeWeights;
        private final StormMode[] modes;

        private Envelope(double season01, double regime01, double spawnIntervalSeconds, double intensityMean01,
            double hailPropensity01, double tornadoPropensity01, double preferredMotionBearingDegrees,
            double preferredMotionSpeedMps, double lpShare01, double hpShare01, double classicShare01,
            double[] modeWeights, StormMode[] modes) {
            this.season01 = season01;
            this.regime01 = regime01;
            this.spawnIntervalSeconds = spawnIntervalSeconds;
            this.intensityMean01 = intensityMean01;
            this.hailPropensity01 = hailPropensity01;
            this.tornadoPropensity01 = tornadoPropensity01;
            this.preferredMotionBearingDegrees = preferredMotionBearingDegrees;
            this.preferredMotionSpeedMps = preferredMotionSpeedMps;
            this.lpShare01 = lpShare01;
            this.hpShare01 = hpShare01;
            this.classicShare01 = classicShare01;
            this.modeWeights = modeWeights;
            this.modes = modes;
        }

        public double weightOf(StormMode mode) {
            for (int i = 0; i < modes.length; i++) {
                if (modes[i] == mode) return modeWeights[i];
            }
            return 0.0D;
        }

        public double preferredMotionXMps() {
            double rad = Math.toRadians(preferredMotionBearingDegrees);
            return Math.sin(rad) * preferredMotionSpeedMps;
        }

        public double preferredMotionZMps() {
            double rad = Math.toRadians(preferredMotionBearingDegrees);
            return Math.cos(rad) * preferredMotionSpeedMps;
        }
    }

    public static Envelope envelopeAt(StormClimatologyConfig config, long seed, double timeSeconds) {
        StormClimatologyConfig cfg = config == null ? StormClimatologyConfig.defaults() : config;
        double time = Double.isFinite(timeSeconds) && timeSeconds > 0.0D ? timeSeconds : 0.0D;
        double days = time / SECONDS_PER_DAY;
        double seedPhase = unitHash(seed * 0x9E3779B97F4A7C15L ^ 0x6A09E667F3BCC909L) * TWO_PI;
        double season01 = 0.5D + 0.5D * Math.sin(TWO_PI * days / cfg.seasonPeriodDays + seedPhase);
        double regime01 = 0.5D + 0.5D * Math.sin(TWO_PI * days / cfg.regimePeriodDays + seedPhase * 1.71D + 1.1D);
        double seasonSigned = (season01 - 0.5D) * 2.0D;
        double regimeSigned = (regime01 - 0.5D) * 2.0D;
        double intervalFactor = clamp(
            1.0D - cfg.seasonalSpawnModulation * seasonSigned - cfg.regimeSpawnModulation * regimeSigned,
            0.25D,
            2.5D);
        double spawnInterval = clamp(cfg.baseSpawnIntervalSeconds * intervalFactor, 15.0D, 7200.0D);
        double intensity = clamp01(
            cfg.baseIntensity01 + cfg.seasonalIntensityModulation * seasonSigned
                - 0.08D * cfg.regimePropensityModulation * regimeSigned);
        double hail = clamp01(
            cfg.baseHailPropensity01 + cfg.seasonalPropensityModulation * seasonSigned
                + cfg.regimePropensityModulation * 0.5D * regimeSigned);
        double tornado = clamp01(
            cfg.baseTornadoPropensity01 + cfg.seasonalPropensityModulation * 0.8D * seasonSigned
                + cfg.regimePropensityModulation * 0.6D * regimeSigned);

        StormMode[] modes = StormMode.values();
        double[] weights = new double[modes.length];
        double single = cfg.singleShare * (1.0D - 0.25D * seasonSigned);
        double multicell = cfg.multicellShare;
        double squall = cfg.squallShare * (1.0D + 0.35D * seasonSigned);
        double bow = cfg.bowShare * (1.0D + 0.45D * regimeSigned + 0.25D * seasonSigned);
        double mcs = cfg.mcsShare * (1.0D - 0.35D * regimeSigned + 0.20D * seasonSigned);
        double supercell = cfg.supercellShare * (1.0D + 0.65D * seasonSigned + 0.15D * regimeSigned);
        single = Math.max(0.0D, single);
        multicell = Math.max(0.0D, multicell);
        squall = Math.max(0.0D, squall);
        bow = Math.max(0.0D, bow);
        mcs = Math.max(0.0D, mcs);
        supercell = Math.max(0.0D, supercell);
        double total = single + multicell + squall + bow + mcs + supercell;
        if (!(total > 1.0E-12D)) {
            single = 1.0D;
            total = 1.0D;
        }
        for (int i = 0; i < modes.length; i++) weights[i] = 0.0D;
        addModeWeight(modes, weights, StormMode.SINGLE_CELL, single / total);
        addModeWeight(modes, weights, StormMode.MULTICELL, multicell / total);
        addModeWeight(modes, weights, StormMode.SQUALL_LINE, squall / total);
        addModeWeight(modes, weights, StormMode.BOW_ECHO, bow / total);
        addModeWeight(modes, weights, StormMode.MCS, mcs / total);
        addModeWeight(modes, weights, StormMode.SUPERCELL, supercell / total);

        double lp = clamp01(cfg.lpShare + 0.12D * regimeSigned - 0.10D * seasonSigned);
        double hp = clamp01(cfg.hpShare - 0.10D * regimeSigned + 0.08D * seasonSigned);
        double sum = lp + hp;
        if (sum > 0.95D) {
            lp = lp * 0.95D / sum;
            hp = hp * 0.95D / sum;
            sum = 0.95D;
        }
        double classic = clamp01(1.0D - sum);
        double bearing = normalizeBearing(
            cfg.preferredMotionBearingDegrees
                + cfg.motionSpreadDegrees * (0.65D * regimeSigned + 0.35D * seasonSigned));
        double speed = Math.max(0.0D, cfg.preferredMotionSpeedMps * (0.75D + 0.35D * season01 + 0.10D * regime01));
        return new Envelope(
            season01,
            regime01,
            spawnInterval,
            intensity,
            hail,
            tornado,
            bearing,
            speed,
            lp,
            hp,
            classic,
            weights,
            modes);
    }

    /** Deterministic weighted mode selection from a normalized roll in [0,1). */
    public static StormMode selectMode(Envelope envelope, double roll) {
        if (envelope == null) return StormMode.SINGLE_CELL;
        double r = clamp01(roll);
        double cumulative = 0.0D;
        StormMode best = StormMode.SINGLE_CELL;
        double bestWeight = -1.0D;
        for (int i = 0; i < envelope.modes.length; i++) {
            StormMode mode = envelope.modes[i];
            double weight = envelope.modeWeights[i];
            if (weight > bestWeight) {
                bestWeight = weight;
                best = mode;
            }
            cumulative += weight;
            if (r < cumulative && weight > 0.0D) return mode;
        }
        return best;
    }

    public static StormSubtype selectSubtype(Envelope envelope, double roll) {
        if (envelope == null) return StormSubtype.CLASSIC;
        double r = clamp01(roll);
        if (r < envelope.lpShare01) return StormSubtype.LP;
        if (r < envelope.lpShare01 + envelope.hpShare01) return StormSubtype.HP;
        return StormSubtype.CLASSIC;
    }

    private static void addModeWeight(StormMode[] modes, double[] weights, StormMode target, double value) {
        for (int i = 0; i < modes.length; i++) {
            if (modes[i] == target) {
                weights[i] = Math.max(0.0D, value);
                return;
            }
        }
    }

    private static double unitHash(long value) {
        long x = value;
        x ^= x >>> 33;
        x *= 0xff51afd7ed558ccL;
        x ^= x >>> 33;
        x *= 0xc4ceb9fe1a85ec53L;
        x ^= x >>> 33;
        return (x >>> 11) * (1.0D / (1L << 53));
    }

    private static double normalizeBearing(double degrees) {
        double value = degrees % 360.0D;
        if (value < 0.0D) value += 360.0D;
        return value;
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return min;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static double clamp01(double value) {
        return clamp(value, 0.0D, 1.0D);
    }

    /** Mutable long-run deterministic climatology counters, persisted optionally with the weather snapshot. */
    public static final class Stats {

        private long spawnCount;
        private long tornadoCount;
        private double intensitySum;
        private double hailSum;
        private double trackDistanceMeters;
        private final long[] modeCounts = new long[StormMode.values().length];
        private final long[] subtypeCounts = new long[StormSubtype.values().length];

        public long spawnCount() {
            return spawnCount;
        }

        public long tornadoCount() {
            return tornadoCount;
        }

        public double intensitySum() {
            return intensitySum;
        }

        public double hailSum() {
            return hailSum;
        }

        public double trackDistanceMeters() {
            return trackDistanceMeters;
        }

        public long modeCount(StormMode mode) {
            if (mode == null) return 0L;
            return modeCounts[mode.ordinal()];
        }

        public long subtypeCount(StormSubtype subtype) {
            if (subtype == null) return 0L;
            return subtypeCounts[subtype.ordinal()];
        }

        public double meanIntensity() {
            return spawnCount <= 0L ? 0.0D : intensitySum / spawnCount;
        }

        public double meanHail() {
            return spawnCount <= 0L ? 0.0D : hailSum / spawnCount;
        }

        public void recordSpawn(StormMode mode, StormSubtype subtype, double intensity01, double hail01) {
            spawnCount++;
            if (mode != null) modeCounts[mode.ordinal()]++;
            if (subtype != null) subtypeCounts[subtype.ordinal()]++;
            intensitySum += clamp01(intensity01);
            hailSum += clamp01(hail01);
        }

        public void recordTornado() {
            tornadoCount++;
        }

        public void recordTrackDistance(double meters) {
            if (Double.isFinite(meters) && meters > 0.0D) trackDistanceMeters += meters;
        }

        public void restore(Snapshot snapshot) {
            spawnCount = 0L;
            tornadoCount = 0L;
            intensitySum = 0.0D;
            hailSum = 0.0D;
            trackDistanceMeters = 0.0D;
            for (int i = 0; i < modeCounts.length; i++) modeCounts[i] = 0L;
            for (int i = 0; i < subtypeCounts.length; i++) subtypeCounts[i] = 0L;
            if (snapshot == null) return;
            spawnCount = Math.max(0L, snapshot.spawnCount);
            tornadoCount = Math.max(0L, snapshot.tornadoCount);
            intensitySum = nonNegative(snapshot.intensitySum);
            hailSum = nonNegative(snapshot.hailSum);
            trackDistanceMeters = nonNegative(snapshot.trackDistanceMeters);
            for (int i = 0; i < modeCounts.length && i < snapshot.modeCounts.length; i++) {
                modeCounts[i] = Math.max(0L, snapshot.modeCounts[i]);
            }
            for (int i = 0; i < subtypeCounts.length && i < snapshot.subtypeCounts.length; i++) {
                subtypeCounts[i] = Math.max(0L, snapshot.subtypeCounts[i]);
            }
        }

        public Snapshot snapshot() {
            return new Snapshot(
                spawnCount,
                tornadoCount,
                intensitySum,
                hailSum,
                trackDistanceMeters,
                modeCounts.clone(),
                subtypeCounts.clone());
        }

        private static double nonNegative(double value) {
            return Double.isFinite(value) && value > 0.0D ? value : 0.0D;
        }
    }

    /** Portable persisted long-run climatology statistics. */
    public static final class Snapshot {

        public final long spawnCount;
        public final long tornadoCount;
        public final double intensitySum;
        public final double hailSum;
        public final double trackDistanceMeters;
        public final long[] modeCounts;
        public final long[] subtypeCounts;

        public Snapshot(long spawnCount, long tornadoCount, double intensitySum, double hailSum,
            double trackDistanceMeters, long[] modeCounts, long[] subtypeCounts) {
            this.spawnCount = Math.max(0L, spawnCount);
            this.tornadoCount = Math.max(0L, tornadoCount);
            this.intensitySum = Stats.nonNegative(intensitySum);
            this.hailSum = Stats.nonNegative(hailSum);
            this.trackDistanceMeters = Stats.nonNegative(trackDistanceMeters);
            this.modeCounts = modeCounts == null ? new long[StormMode.values().length] : modeCounts.clone();
            this.subtypeCounts = subtypeCounts == null ? new long[StormSubtype.values().length] : subtypeCounts.clone();
        }
    }
}
