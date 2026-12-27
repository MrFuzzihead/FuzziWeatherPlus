package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SeededRandom;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;

/**
 * Deterministic lightning strike generator. Selects IC/CC/CG discharge type, keeps every target inside the
 * originating storm footprint (cloud-to-cloud endpoints stay inside their respective clouds), and builds bounded
 * leader/branch geometry without any nondeterministic randomness.
 */
public final class LightningStrikeFactory {

    private LightningStrikeFactory() {}

    public static List<LightningStrike> createFlash(long seed, long strikeId, Storm storm, LightningFlashRequest flash,
        List<Storm> allStorms, LightningConfig config, LightningTargetProvider provider, double timeSeconds) {
        if (storm == null || flash == null) return Collections.emptyList();
        LightningConfig safeConfig = config == null ? LightningConfig.defaults() : config;
        if (!safeConfig.enabled) return Collections.emptyList();
        double radius = Math.max(1.0D, Double.isFinite(storm.radiusMeters()) ? storm.radiusMeters() : 1.0D);
        SeededRandom random = new SeededRandom(
            SeededRandom.mix(
                SeededRandom.mix(seed, storm.id() * 31L + flash.sequence * 0xBF58476D1CE4E5B9L),
                strikeId * 0x94D049BB133111EBL));
        LightningType type = selectType(random, safeConfig);
        double power = flash.power01 > 0.0D ? flash.power01 : clamp01(0.35D + 0.65D * flash.charge01);
        double jitter = Math.max(2.0D, Math.min(30.0D, radius * 0.18D));
        int segments = safeConfig.leaderSegments;
        int branchLimit = safeConfig.maxBranches;
        double branchLength = Math.max(2.0D, radius * safeConfig.branchLengthFraction);
        if (type == LightningType.CLOUD_TO_GROUND) {
            double maxTargetRadius = radius * safeConfig.groundStrikeRadiusFraction;
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double radial = Math.sqrt(random.nextDouble()) * maxTargetRadius;
            double proposedX = storm.x() + Math.cos(angle) * radial;
            double proposedZ = storm.z() + Math.sin(angle) * radial;
            double roll = random.nextDouble();
            LightningTarget target = proposeTarget(provider, storm, proposedX, proposedZ, radius, power, roll);
            double targetX = proposedX;
            double targetZ = proposedZ;
            if (target != null && target.isFinite()
                && Math.hypot(target.x - storm.x(), target.z - storm.z()) <= radius + 1.0E-9D) {
                targetX = target.x;
                targetZ = target.z;
            }
            List<LightningPoint> channel = buildChannel(
                random,
                storm.x(),
                storm.z(),
                0.0D,
                targetX,
                targetZ,
                1.0D,
                segments,
                jitter);
            channel = constrainChannel(channel, storm.x(), storm.z(), radius * 0.98D);
            List<LightningBranch> branches = buildBranches(
                random,
                channel,
                branchLimit,
                branchLength,
                storm.x(),
                storm.z(),
                radius * 0.98D,
                true,
                true);
            return Collections.singletonList(
                new LightningStrike(
                    strikeId,
                    storm.id(),
                    type,
                    targetX,
                    targetZ,
                    timeSeconds,
                    power,
                    storm.x(),
                    storm.z(),
                    0.0D,
                    targetX,
                    targetZ,
                    1.0D,
                    channel,
                    branches));
        }

        if (type == LightningType.CLOUD_TO_CLOUD) {
            Storm targetStorm = findCloudToCloudTarget(storm, allStorms, safeConfig);
            double targetX = targetStorm != null ? targetStorm.x() : storm.x();
            double targetZ = targetStorm != null ? targetStorm.z() : storm.z();
            double targetRadius = targetStorm != null ? Math.max(1.0D, targetStorm.radiusMeters()) : radius;
            LightningPoint start = sampleCloudPoint(random, storm.x(), storm.z(), Math.max(1.0D, radius * 0.75D));
            LightningPoint end = sampleCloudPoint(random, targetX, targetZ, Math.max(1.0D, targetRadius * 0.75D));
            if (targetStorm == null && distance(start.x, start.z, end.x, end.z) < radius * 0.20D) {
                end = new LightningPoint(
                    storm.x() * 2.0D - start.x,
                    storm.z() * 2.0D - start.z,
                    clamp01(0.25D + random.nextDouble() * 0.55D));
                end = constrainToRadius(end, storm.x(), storm.z(), radius * 0.85D);
            }
            List<LightningPoint> channel = buildChannel(
                random,
                start.x,
                start.z,
                start.altitude01,
                end.x,
                end.z,
                end.altitude01,
                segments,
                jitter);
            List<LightningBranch> branches;
            if (targetStorm == null) {
                channel = constrainChannel(channel, storm.x(), storm.z(), radius * 0.98D);
                branches = buildBranches(
                    random,
                    channel,
                    branchLimit,
                    branchLength,
                    storm.x(),
                    storm.z(),
                    radius * 0.98D,
                    false,
                    true);
            } else {
                channel = constrainChannelToUnion(
                    channel,
                    storm.x(),
                    storm.z(),
                    radius * 0.98D,
                    targetX,
                    targetZ,
                    targetRadius * 0.98D);
                branches = constrainBranchesToUnion(
                    buildBranches(
                        random,
                        channel,
                        branchLimit,
                        branchLength,
                        targetX,
                        targetZ,
                        targetRadius * 0.98D,
                        false,
                        false),
                    storm.x(),
                    storm.z(),
                    radius * 0.98D,
                    targetX,
                    targetZ,
                    targetRadius * 0.98D);
            }
            double midX = (start.x + end.x) * 0.5D;
            double midZ = (start.z + end.z) * 0.5D;
            return Collections.singletonList(
                new LightningStrike(
                    strikeId,
                    storm.id(),
                    type,
                    midX,
                    midZ,
                    timeSeconds,
                    power,
                    start.x,
                    start.z,
                    start.altitude01,
                    end.x,
                    end.z,
                    end.altitude01,
                    channel,
                    branches));
        }

        LightningPoint start = sampleCloudPoint(random, storm.x(), storm.z(), Math.max(1.0D, radius * 0.75D));
        LightningPoint end = sampleCloudPoint(random, storm.x(), storm.z(), Math.max(1.0D, radius * 0.75D));
        for (int attempt = 0; attempt < 8 && distance(start.x, start.z, end.x, end.z) < radius * 0.18D; attempt++) {
            end = sampleCloudPoint(random, storm.x(), storm.z(), Math.max(1.0D, radius * 0.75D));
        }
        List<LightningPoint> channel = buildChannel(
            random,
            start.x,
            start.z,
            start.altitude01,
            end.x,
            end.z,
            end.altitude01,
            segments,
            jitter);
        channel = constrainChannel(channel, storm.x(), storm.z(), radius * 0.98D);
        List<LightningBranch> branches = buildBranches(
            random,
            channel,
            branchLimit,
            branchLength,
            storm.x(),
            storm.z(),
            radius * 0.98D,
            false,
            true);
        double midX = (start.x + end.x) * 0.5D;
        double midZ = (start.z + end.z) * 0.5D;
        return Collections.singletonList(
            new LightningStrike(
                strikeId,
                storm.id(),
                type,
                midX,
                midZ,
                timeSeconds,
                power,
                start.x,
                start.z,
                start.altitude01,
                end.x,
                end.z,
                end.altitude01,
                channel,
                branches));
    }

    public static LightningType selectType(SeededRandom random, LightningConfig config) {
        double total = config.icShare() + config.ccShare() + config.cgShare();
        if (!(total > 0.0D)) return LightningType.CLOUD_TO_GROUND;
        double roll = random.nextDouble();
        double ic = config.icShare();
        if (roll < ic) return LightningType.INTRA_CLOUD;
        if (roll < ic + config.ccShare()) return LightningType.CLOUD_TO_CLOUD;
        return LightningType.CLOUD_TO_GROUND;
    }

    private static LightningTarget proposeTarget(LightningTargetProvider provider, Storm storm, double proposedX,
        double proposedZ, double radius, double power, double roll) {
        LightningTargetProvider safeProvider = provider == null ? LightningTargetProvider.PROPOSED : provider;
        try {
            return safeProvider.selectGroundTarget(storm, proposedX, proposedZ, radius, power, roll);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static Storm findCloudToCloudTarget(Storm source, List<Storm> allStorms, LightningConfig config) {
        if (allStorms == null || allStorms.isEmpty()) return null;
        Storm best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        double reachFactor = 0.5D + config.cloudStrikeSpreadFactor;
        for (Storm candidate : allStorms) {
            if (candidate == null || candidate == source || !candidate.active() || !candidate.simulated()) continue;
            double distance = distance(source.x(), source.z(), candidate.x(), candidate.z());
            double maxDistance = (Math.max(1.0D, source.radiusMeters()) + Math.max(1.0D, candidate.radiusMeters()))
                * reachFactor;
            if (distance > maxDistance) continue;
            if (distance < bestDistance || (distance == bestDistance && best != null && candidate.id() < best.id())) {
                bestDistance = distance;
                best = candidate;
            }
        }
        return best;
    }

    private static LightningPoint sampleCloudPoint(SeededRandom random, double centerX, double centerZ, double radius) {
        double angle = random.nextDouble() * Math.PI * 2.0D;
        double radial = Math.sqrt(random.nextDouble()) * Math.max(1.0D, radius);
        double altitude = 0.15D + random.nextDouble() * 0.70D;
        return new LightningPoint(centerX + Math.cos(angle) * radial, centerZ + Math.sin(angle) * radial, altitude);
    }

    private static List<LightningPoint> buildChannel(SeededRandom random, double startX, double startZ,
        double startAltitude, double endX, double endZ, double endAltitude, int segments, double jitter) {
        int safeSegments = Math.max(3, Math.min(32, segments));
        List<LightningPoint> points = new ArrayList<LightningPoint>(safeSegments + 1);
        points.add(new LightningPoint(startX, startZ, startAltitude));
        double dx = endX - startX;
        double dz = endZ - startZ;
        double length = Math.hypot(dx, dz);
        double perpX = length > 1.0E-9D ? -dz / length : 0.0D;
        double perpZ = length > 1.0E-9D ? dx / length : 0.0D;
        double offsetX = 0.0D;
        double offsetZ = 0.0D;
        for (int index = 1; index < safeSegments; index++) {
            double t = index / (double) safeSegments;
            double envelope = Math.sin(Math.PI * t);
            offsetX += (random.nextDouble() - 0.5D) * jitter;
            offsetZ += (random.nextDouble() - 0.5D) * jitter;
            double lateral = (offsetX * perpX + offsetZ * perpZ) * 0.55D;
            double lateralX = perpX * lateral;
            double lateralZ = perpZ * lateral;
            double x = startX + dx * t + lateralX + offsetX * 0.25D;
            double z = startZ + dz * t + lateralZ + offsetZ * 0.25D;
            double altitude = startAltitude + (endAltitude - startAltitude) * t;
            if (envelope > 0.0D) {
                altitude += Math.sin(index * 2.37D + random.nextDouble() * 0.8D) * 0.02D * envelope;
            }
            points.add(new LightningPoint(x, z, clamp01(altitude)));
        }
        points.add(new LightningPoint(endX, endZ, endAltitude));
        return points;
    }

    private static List<LightningBranch> buildBranches(SeededRandom random, List<LightningPoint> channel,
        int branchLimit, double branchLength, double centerX, double centerZ, double radius, boolean groundBranches,
        boolean constrain) {
        if (branchLimit <= 0 || channel.size() < 4) return Collections.emptyList();
        int count = random.nextInt(branchLimit + 1);
        List<LightningBranch> branches = new ArrayList<LightningBranch>(count);
        int maxFork = channel.size() - 2;
        for (int branchIndex = 0; branchIndex < count; branchIndex++) {
            int fork = 1 + random.nextInt(Math.max(1, maxFork));
            LightningPoint origin = channel.get(fork);
            double angle = random.nextDouble() * Math.PI * 2.0D;
            double reach = branchLength * (0.35D + 0.65D * random.nextDouble());
            int branchSegments = 2 + random.nextInt(3);
            List<LightningPoint> points = new ArrayList<LightningPoint>(branchSegments + 1);
            points.add(origin);
            double x = origin.x;
            double z = origin.z;
            double altitude = origin.altitude01;
            double altitudeStep = groundBranches ? (1.0D - origin.altitude01) * 0.35D / branchSegments
                : (random.nextDouble() - 0.5D) * 0.12D / branchSegments;
            double direction = angle;
            for (int step = 1; step <= branchSegments; step++) {
                direction += (random.nextDouble() - 0.5D) * 0.9D;
                double stepLength = reach / branchSegments;
                x += Math.cos(direction) * stepLength;
                z += Math.sin(direction) * stepLength;
                altitude = clamp01(altitude + altitudeStep + (random.nextDouble() - 0.5D) * 0.04D);
                LightningPoint point = new LightningPoint(x, z, altitude);
                if (constrain) {
                    point = constrainToRadius(point, centerX, centerZ, radius);
                    x = point.x;
                    z = point.z;
                }
                points.add(point);
            }
            branches.add(new LightningBranch(points));
        }
        return branches;
    }

    private static List<LightningPoint> constrainChannel(List<LightningPoint> points, double centerX, double centerZ,
        double maxRadius) {
        List<LightningPoint> constrained = new ArrayList<LightningPoint>(points.size());
        for (LightningPoint point : points) {
            constrained.add(constrainToRadius(point, centerX, centerZ, maxRadius));
        }
        return constrained;
    }

    private static List<LightningPoint> constrainChannelToUnion(List<LightningPoint> points, double firstX,
        double firstZ, double firstRadius, double secondX, double secondZ, double secondRadius) {
        List<LightningPoint> constrained = new ArrayList<LightningPoint>(points.size());
        for (LightningPoint point : points) {
            constrained.add(constrainToUnion(point, firstX, firstZ, firstRadius, secondX, secondZ, secondRadius));
        }
        return constrained;
    }

    private static List<LightningBranch> constrainBranchesToUnion(List<LightningBranch> branches, double firstX,
        double firstZ, double firstRadius, double secondX, double secondZ, double secondRadius) {
        List<LightningBranch> constrained = new ArrayList<LightningBranch>(branches.size());
        for (LightningBranch branch : branches) {
            List<LightningPoint> points = new ArrayList<LightningPoint>(branch.points.size());
            for (LightningPoint point : branch.points) {
                points.add(constrainToUnion(point, firstX, firstZ, firstRadius, secondX, secondZ, secondRadius));
            }
            constrained.add(new LightningBranch(points));
        }
        return constrained;
    }

    private static LightningPoint constrainToUnion(LightningPoint point, double firstX, double firstZ,
        double firstRadius, double secondX, double secondZ, double secondRadius) {
        double firstDistance = Math.hypot(point.x - firstX, point.z - firstZ);
        double secondDistance = Math.hypot(point.x - secondX, point.z - secondZ);
        if (firstDistance <= firstRadius || secondDistance <= secondRadius) return point;
        if (firstDistance - firstRadius <= secondDistance - secondRadius) {
            return constrainToRadius(point, firstX, firstZ, firstRadius);
        }
        return constrainToRadius(point, secondX, secondZ, secondRadius);
    }

    private static LightningPoint constrainToRadius(LightningPoint point, double centerX, double centerZ,
        double maxRadius) {
        double dx = point.x - centerX;
        double dz = point.z - centerZ;
        double distance = Math.hypot(dx, dz);
        if (!(distance > maxRadius) || distance <= 1.0E-9D) return point;
        double scale = maxRadius / distance;
        return new LightningPoint(centerX + dx * scale, centerZ + dz * scale, point.altitude01);
    }

    private static double distance(double x1, double z1, double x2, double z2) {
        return Math.hypot(x1 - x2, z1 - z2);
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }
}
