package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningBranch;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningPoint;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningType;

/** Client-visible lightning flash. The server owns the strike; the client only presents it. */
public final class SyncedLightning {

    public final long id;
    public final long stormId;
    public final LightningType type;
    public final double x;
    public final double z;
    public final double power;
    public final double timeSeconds;
    public final double startX;
    public final double startZ;
    public final double startAltitude01;
    public final double endX;
    public final double endZ;
    public final double endAltitude01;
    public final List<LightningPoint> channel;
    public final List<LightningBranch> branches;

    /** Legacy cloud-to-ground constructor without channel geometry. */
    public SyncedLightning(long stormId, double x, double z, double power, double timeSeconds) {
        this(
            0L,
            stormId,
            LightningType.CLOUD_TO_GROUND,
            x,
            z,
            power,
            timeSeconds,
            x,
            z,
            0.0D,
            x,
            z,
            1.0D,
            Collections.<LightningPoint>emptyList(),
            Collections.<LightningBranch>emptyList());
    }

    public SyncedLightning(long id, long stormId, LightningType type, double x, double z, double power,
        double timeSeconds, double startX, double startZ, double startAltitude01, double endX, double endZ,
        double endAltitude01, List<LightningPoint> channel, List<LightningBranch> branches) {
        this.id = Math.max(0L, id);
        this.stormId = stormId;
        this.type = type == null ? LightningType.CLOUD_TO_GROUND : type;
        this.x = finiteOrZero(x);
        this.z = finiteOrZero(z);
        this.power = clamp01(power);
        this.timeSeconds = finiteOrZero(timeSeconds);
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
                if (safeChannel.size() >= LightningStrike.MAX_CHANNEL_POINTS) break;
            }
        }
        this.channel = Collections.unmodifiableList(safeChannel);
        List<LightningBranch> safeBranches = new ArrayList<LightningBranch>();
        if (branches != null) {
            for (LightningBranch branch : branches) {
                if (branch != null && !branch.points.isEmpty()) safeBranches.add(branch);
                if (safeBranches.size() >= LightningStrike.MAX_BRANCHES) break;
            }
        }
        this.branches = Collections.unmodifiableList(safeBranches);
    }

    public static SyncedLightning fromStrike(LightningStrike strike) {
        if (strike == null) return null;
        return new SyncedLightning(
            strike.id,
            strike.stormId,
            strike.type,
            strike.x,
            strike.z,
            strike.power,
            strike.timeSeconds,
            strike.startX,
            strike.startZ,
            strike.startAltitude01,
            strike.endX,
            strike.endZ,
            strike.endAltitude01,
            strike.channel,
            strike.branches);
    }

    public boolean isCloudToGround() {
        return type.isCloudToGround();
    }

    public boolean isCloudFlash() {
        return type.isCloudFlash();
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value) || value <= 0.0D) return 0.0D;
        if (value >= 1.0D) return 1.0D;
        return value;
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }
}
