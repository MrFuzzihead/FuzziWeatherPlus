package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningBranch;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningPoint;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningType;

/**
 * Server-authoritative lightning event, kept long enough for client flash/thunder presentation and hazard
 * verification. Geometry is bounded and deterministic; {@code x,z} is the ground impact point for cloud-to-ground
 * strikes or the cloud-channel midpoint for intra-cloud/cloud-to-cloud flashes.
 */
public final class LightningStrike {

    public static final double VISIBLE_SECONDS = 3.0D;
    public static final int MAX_CHANNEL_POINTS = 32;
    public static final int MAX_BRANCHES = 12;

    public final long id;
    public final long stormId;
    public final LightningType type;
    public final double x;
    public final double z;
    public final double timeSeconds;
    public final double power;
    public final double startX;
    public final double startZ;
    public final double startAltitude01;
    public final double endX;
    public final double endZ;
    public final double endAltitude01;
    public final List<LightningPoint> channel;
    public final List<LightningBranch> branches;

    /** Legacy cloud-to-ground constructor without channel geometry. */
    public LightningStrike(long stormId, double x, double z, double timeSeconds, double power) {
        this(
            0L,
            stormId,
            LightningType.CLOUD_TO_GROUND,
            x,
            z,
            timeSeconds,
            power,
            x,
            z,
            0.0D,
            x,
            z,
            1.0D,
            Collections.<LightningPoint>emptyList(),
            Collections.<LightningBranch>emptyList());
    }

    public LightningStrike(long id, long stormId, LightningType type, double x, double z, double timeSeconds,
        double power, double startX, double startZ, double startAltitude01, double endX, double endZ,
        double endAltitude01, List<LightningPoint> channel, List<LightningBranch> branches) {
        this.id = Math.max(0L, id);
        this.stormId = stormId;
        this.type = type == null ? LightningType.CLOUD_TO_GROUND : type;
        this.x = finiteOrZero(x);
        this.z = finiteOrZero(z);
        this.timeSeconds = finiteOrZero(timeSeconds);
        this.power = clamp01(power);
        this.startX = finiteOrZero(startX);
        this.startZ = finiteOrZero(startZ);
        this.startAltitude01 = clamp01(startAltitude01);
        this.endX = finiteOrZero(endX);
        this.endZ = finiteOrZero(endZ);
        this.endAltitude01 = clamp01(endAltitude01);
        List<LightningPoint> safeChannel = new ArrayList<LightningPoint>();
        if (channel != null) {
            for (LightningPoint point : channel) {
                if (point != null) safeChannel.add(point);
                if (safeChannel.size() >= MAX_CHANNEL_POINTS) break;
            }
        }
        this.channel = Collections.unmodifiableList(safeChannel);
        List<LightningBranch> safeBranches = new ArrayList<LightningBranch>();
        if (branches != null) {
            for (LightningBranch branch : branches) {
                if (branch != null && !branch.points.isEmpty()) safeBranches.add(branch);
                if (safeBranches.size() >= MAX_BRANCHES) break;
            }
        }
        this.branches = Collections.unmodifiableList(safeBranches);
    }

    public boolean isCloudToGround() {
        return type.isCloudToGround();
    }

    public boolean isCloudFlash() {
        return type.isCloudFlash();
    }

    public boolean isVisibleAt(double nowSeconds) {
        return nowSeconds - timeSeconds <= VISIBLE_SECONDS;
    }

    public double ageSeconds(double nowSeconds) {
        return Math.max(0.0D, nowSeconds - timeSeconds);
    }

    public double channelLengthMeters() {
        double total = 0.0D;
        for (int i = 1; i < channel.size(); i++) {
            LightningPoint previous = channel.get(i - 1);
            LightningPoint point = channel.get(i);
            total += Math.hypot(point.x - previous.x, point.z - previous.z);
        }
        return total;
    }

    public int branchCount() {
        return branches.size();
    }

    public Snapshot snapshot() {
        return new Snapshot(
            id,
            stormId,
            type,
            x,
            z,
            timeSeconds,
            power,
            startX,
            startZ,
            startAltitude01,
            endX,
            endZ,
            endAltitude01,
            channel,
            branches);
    }

    public static LightningStrike fromSnapshot(Snapshot snapshot) {
        if (snapshot == null) return null;
        return new LightningStrike(
            snapshot.id,
            snapshot.stormId,
            snapshot.type,
            snapshot.x,
            snapshot.z,
            snapshot.timeSeconds,
            snapshot.power,
            snapshot.startX,
            snapshot.startZ,
            snapshot.startAltitude01,
            snapshot.endX,
            snapshot.endZ,
            snapshot.endAltitude01,
            snapshot.channel,
            snapshot.branches);
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    /** Portable immutable lightning event state for snapshots and NBT persistence. */
    public static final class Snapshot {

        public final long id;
        public final long stormId;
        public final LightningType type;
        public final double x;
        public final double z;
        public final double timeSeconds;
        public final double power;
        public final double startX;
        public final double startZ;
        public final double startAltitude01;
        public final double endX;
        public final double endZ;
        public final double endAltitude01;
        public final List<LightningPoint> channel;
        public final List<LightningBranch> branches;

        public Snapshot(long id, long stormId, LightningType type, double x, double z, double timeSeconds, double power,
            double startX, double startZ, double startAltitude01, double endX, double endZ, double endAltitude01,
            List<LightningPoint> channel, List<LightningBranch> branches) {
            LightningStrike safe = new LightningStrike(
                id,
                stormId,
                type,
                x,
                z,
                timeSeconds,
                power,
                startX,
                startZ,
                startAltitude01,
                endX,
                endZ,
                endAltitude01,
                channel,
                branches);
            this.id = safe.id;
            this.stormId = safe.stormId;
            this.type = safe.type;
            this.x = safe.x;
            this.z = safe.z;
            this.timeSeconds = safe.timeSeconds;
            this.power = safe.power;
            this.startX = safe.startX;
            this.startZ = safe.startZ;
            this.startAltitude01 = safe.startAltitude01;
            this.endX = safe.endX;
            this.endZ = safe.endZ;
            this.endAltitude01 = safe.endAltitude01;
            this.channel = safe.channel;
            this.branches = safe.branches;
        }
    }
}
