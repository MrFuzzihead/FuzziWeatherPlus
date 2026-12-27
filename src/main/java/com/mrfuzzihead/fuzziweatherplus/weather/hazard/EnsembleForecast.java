package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastEngine;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.HazardLevel;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherForecast;

/**
 * Immutable deterministic bounded ensemble forecast result. Contains storm/field proxy members and spread/covariance
 * diagnostics only; no future tornado genesis/path/EF/ETA fields.
 */
public final class EnsembleForecast {

    public final boolean enabled;
    public final long stormId;
    public final boolean simulated;
    public final double issuedAtSeconds;
    public final double horizonSeconds;
    public final WeatherForecast nominal;
    public final int memberCount;
    public final List<Member> members;
    public final double meanXAtHorizon;
    public final double meanZAtHorizon;
    public final double meanVelocityXMps;
    public final double meanVelocityZMps;
    public final double meanEtaSeconds;
    public final double minEtaSeconds;
    public final double maxEtaSeconds;
    public final double etaStdSeconds;
    public final double meanRangeBlocks;
    public final double etaSpread01;
    public final double positionSpreadMeters;
    public final double covarianceXXMeters2;
    public final double covarianceXZMeters2;
    public final double covarianceZZMeters2;
    public final double spread01;
    public final double arrivalProbability01;
    public final double hazardProbability01;
    public final double impactProbability01;
    public final double severeProbability01;
    public final double meanSeverity01;
    public final double maxSeverity01;
    public final double meanConfidence01;
    public final String summary;

    EnsembleForecast(boolean enabled, long stormId, boolean simulated, double issuedAtSeconds, double horizonSeconds,
        WeatherForecast nominal, List<Member> members, double meanX, double meanZ, double meanVx, double meanVz,
        double meanEta, double minEta, double maxEta, double etaStd, double meanRange, double etaSpread01,
        double positionSpread, double covXX, double covXZ, double covZZ, double spread01, double arrivalProb,
        double hazardProb, double impactProb, double severeProb, double meanSeverity, double maxSeverity,
        double meanConfidence, String summary) {
        this.enabled = enabled;
        this.stormId = stormId;
        this.simulated = simulated;
        this.issuedAtSeconds = ObservedHazard.finiteOrZero(issuedAtSeconds);
        this.horizonSeconds = Math.max(0.0D, ObservedHazard.finiteOrZero(horizonSeconds));
        this.nominal = nominal;
        this.memberCount = members == null ? 0 : members.size();
        this.members = members == null ? Collections.<Member>emptyList()
            : Collections.unmodifiableList(new ArrayList<Member>(members));
        this.meanXAtHorizon = meanX;
        this.meanZAtHorizon = meanZ;
        this.meanVelocityXMps = meanVx;
        this.meanVelocityZMps = meanVz;
        this.meanEtaSeconds = meanEta;
        this.minEtaSeconds = minEta;
        this.maxEtaSeconds = maxEta;
        this.etaStdSeconds = Math.max(0.0D, etaStd);
        this.meanRangeBlocks = Math.max(0.0D, meanRange);
        this.etaSpread01 = clamp01(etaSpread01);
        this.positionSpreadMeters = Math.max(0.0D, positionSpread);
        this.covarianceXXMeters2 = Math.max(0.0D, covXX);
        this.covarianceXZMeters2 = covXZ;
        this.covarianceZZMeters2 = Math.max(0.0D, covZZ);
        this.spread01 = clamp01(spread01);
        this.arrivalProbability01 = clamp01(arrivalProb);
        this.hazardProbability01 = clamp01(hazardProb);
        this.impactProbability01 = clamp01(impactProb);
        this.severeProbability01 = clamp01(severeProb);
        this.meanSeverity01 = clamp01(meanSeverity);
        this.maxSeverity01 = clamp01(maxSeverity);
        this.meanConfidence01 = clamp01(meanConfidence);
        this.summary = summary == null ? "" : summary;
    }

    static EnsembleForecast disabled(StormTrack track, WeatherForecast nominal, double horizonSeconds,
        double issuedAtSeconds) {
        Member nominalMember = new Member(
            track == null ? 0L : track.id,
            0,
            track == null ? 0.0D : track.x,
            track == null ? 0.0D : track.z,
            track == null ? 0.0D : track.velocityXMps,
            track == null ? 0.0D : track.velocityZMps,
            track == null ? 0.0D : track.radiusMeters,
            track == null ? 0.0F : track.intensity,
            track == null ? 0.0D : track.hazard01,
            track == null ? 0.0D : track.x,
            track == null ? 0.0D : track.z,
            nominal == null ? WeatherForecast.UNKNOWN_ETA_SECONDS : nominal.etaSeconds,
            nominal == null ? 0.0D : nominal.rangeBlocks,
            nominal == null ? HazardLevel.NONE : nominal.hazard,
            nominal == null ? ForecastBasis.UNKNOWN : nominal.basis,
            track == null ? 0.0D : ForecastEngine.severity01(track),
            nominal == null ? 0.0D : nominal.confidence01);
        List<Member> list = new ArrayList<Member>();
        list.add(nominalMember);
        return new EnsembleForecast(
            false,
            track == null ? 0L : track.id,
            track != null && track.simulated,
            issuedAtSeconds,
            horizonSeconds,
            nominal,
            list,
            nominalMember.xAtHorizon,
            nominalMember.zAtHorizon,
            nominalMember.velocityXMps,
            nominalMember.velocityZMps,
            nominal == null ? WeatherForecast.UNKNOWN_ETA_SECONDS : nominal.etaSeconds,
            nominal == null ? WeatherForecast.UNKNOWN_ETA_SECONDS : nominal.etaSeconds,
            nominal == null ? WeatherForecast.UNKNOWN_ETA_SECONDS : nominal.etaSeconds,
            0.0D,
            nominalMember.rangeBlocks,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            nominalMember.severity01,
            nominalMember.severity01,
            nominal == null ? 0.0D : nominal.confidence01,
            "Ensemble forecasting disabled; nominal straight-line forecast only.");
    }

    private static double clamp01(double value) {
        if (!(value > 0.0D)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }

    /** One deterministic ensemble member at the current time and forecast horizon. */
    public static final class Member {

        public final long stormId;
        public final int memberIndex;
        public final double x;
        public final double z;
        public final double velocityXMps;
        public final double velocityZMps;
        public final double radiusMeters;
        public final float intensity01;
        public final double hazard01;
        public final double xAtHorizon;
        public final double zAtHorizon;
        public final double etaSeconds;
        public final double rangeBlocks;
        public final HazardLevel hazard;
        public final ForecastBasis basis;
        public final double severity01;
        public final double confidence01;

        Member(long stormId, int memberIndex, double x, double z, double velocityXMps, double velocityZMps,
            double radiusMeters, float intensity01, double hazard01, double xAtHorizon, double zAtHorizon,
            double etaSeconds, double rangeBlocks, HazardLevel hazard, ForecastBasis basis, double severity01,
            double confidence01) {
            this.stormId = stormId;
            this.memberIndex = memberIndex;
            this.x = ObservedHazard.finiteOrZero(x);
            this.z = ObservedHazard.finiteOrZero(z);
            this.velocityXMps = ObservedHazard.finiteOrZero(velocityXMps);
            this.velocityZMps = ObservedHazard.finiteOrZero(velocityZMps);
            this.radiusMeters = Math.max(0.0D, ObservedHazard.finiteOrZero(radiusMeters));
            this.intensity01 = (float) ObservedHazard.clamp01(intensity01);
            this.hazard01 = ObservedHazard.clamp01(hazard01);
            this.xAtHorizon = ObservedHazard.finiteOrZero(xAtHorizon);
            this.zAtHorizon = ObservedHazard.finiteOrZero(zAtHorizon);
            this.etaSeconds = etaSeconds;
            this.rangeBlocks = Math.max(0.0D, ObservedHazard.finiteOrZero(rangeBlocks));
            this.hazard = hazard == null ? HazardLevel.NONE : hazard;
            this.basis = basis == null ? ForecastBasis.UNKNOWN : basis;
            this.severity01 = ObservedHazard.clamp01(severity01);
            this.confidence01 = ObservedHazard.clamp01(confidence01);
        }
    }
}
