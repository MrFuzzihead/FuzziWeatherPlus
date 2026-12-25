package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormKinematics;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

/** Maps server and client storm state into the pure forecast track shape. */
public final class StormTrackFactory {

    private StormTrackFactory() {}

    public static StormTrack fromSynced(SyncedStorm storm) {
        if (storm == null) return null;
        MoverHand hand = storm.moverHand == null ? MoverHand.NONE : storm.moverHand;
        StormRotation.Stage mesocycloneStage = storm.mesocycloneStage == null ? StormRotation.Stage.NASCENT
            : storm.mesocycloneStage;
        return new StormTrack(
            storm.id,
            storm.x,
            storm.z,
            storm.velocityXMps,
            storm.velocityZMps,
            storm.radius,
            storm.intensity,
            storm.mode,
            storm.stage,
            storm.precipitationType,
            storm.remainingSeconds,
            storm.hazard,
            storm.simulated,
            hand,
            mesocycloneStage,
            storm.updraftRotation01,
            storm.mesocycloneRadiusMeters,
            0.0D,
            storm.occlusion01,
            storm.hookEcho01,
            storm.rfdNotch01,
            storm.wallCloud01,
            storm.overshootingTop01);
    }

    public static StormTrack fromStorm(Storm storm) {
        if (storm == null) return null;
        MoverHand hand = storm.moverHand() == null ? MoverHand.NONE : storm.moverHand();
        StormRotation rotation = storm.rotation();
        StormKinematics kinematics = storm.kinematics();
        double srh0to1 = kinematics == null ? 0.0D : kinematics.srh01ForHand(hand);
        return new StormTrack(
            storm.id(),
            storm.x(),
            storm.z(),
            storm.vxBlocksPerSecond(),
            storm.vzBlocksPerSecond(),
            storm.radiusMeters(),
            (float) storm.intensity(),
            storm.mode(),
            storm.stage(),
            storm.precipitationType(),
            storm.remainingSeconds(),
            (float) Math.max(storm.intensity(), storm.hailIntensity()),
            storm.simulated(),
            hand,
            rotation == null ? StormRotation.Stage.NASCENT : rotation.stage(),
            rotation == null ? 0.0F : (float) rotation.updraftRotation01(),
            rotation == null ? 0.0D : rotation.mesocycloneRadiusMeters(),
            srh0to1,
            rotation == null ? 0.0F : (float) rotation.occlusion01(),
            rotation == null ? 0.0F : (float) rotation.hookEcho01(),
            rotation == null ? 0.0F : (float) rotation.rfdNotch01(),
            rotation == null ? 0.0F : (float) rotation.wallCloud01(),
            rotation == null ? 0.0F : (float) rotation.overshootingTop01());
    }
}
