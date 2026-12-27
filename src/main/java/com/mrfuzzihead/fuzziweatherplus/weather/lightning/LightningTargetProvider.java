package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;

/**
 * Optional platform hook for refining the deterministic cloud-to-ground target point selected inside a storm.
 * Pure-core simulations use {@link #PROPOSED}, which keeps the sampled point unchanged.
 */
public interface LightningTargetProvider {

    LightningTargetProvider PROPOSED = new LightningTargetProvider() {

        @Override
        public LightningTarget selectGroundTarget(Storm storm, double proposedX, double proposedZ, double stormRadius,
            double power01, double roll) {
            return new LightningTarget(proposedX, proposedZ);
        }
    };

    /**
     * Returns a target point for a ground strike. Implementations should keep the point inside the storm footprint;
     * the strike factory falls back to the proposed in-storm point for null, non-finite or out-of-storm results.
     * {@code roll} is a deterministic value in {@code [0,1)} for optional entity/conductor weighting.
     */
    LightningTarget selectGroundTarget(Storm storm, double proposedX, double proposedZ, double stormRadius,
        double power01, double roll);
}
