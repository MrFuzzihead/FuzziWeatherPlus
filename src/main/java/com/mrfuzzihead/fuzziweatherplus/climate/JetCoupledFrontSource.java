package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Jet-front interaction wrapper. It leaves frontal temperature, humidity, pressure and wind anomalies untouched and
 * only scales frontal lift near an active jet streak, representing upper-level divergence ahead of a jet maximum.
 * This is a bounded diagnostic coupling, not a frontogenesis solver.
 */
public final class JetCoupledFrontSource implements FrontSource {

    private final FrontSource delegate;
    private final SynopticJetWindSource jet;
    private final double liftCoupling;

    public JetCoupledFrontSource(FrontSource delegate, SynopticJetWindSource jet, JetStreamConfig config) {
        if (delegate == null) throw new IllegalArgumentException("delegate");
        if (jet == null) throw new IllegalArgumentException("jet");
        if (config == null) throw new IllegalArgumentException("config");
        this.delegate = delegate;
        this.jet = jet;
        this.liftCoupling = config.frontLiftCoupling;
    }

    @Override
    public FrontSample sample(double x, double z, double timeSeconds) {
        FrontSample base = delegate.sample(x, z, timeSeconds);
        if (base == null || liftCoupling <= 0.0D) return base;
        JetStreamSample jetSample = jet.sample(x, z, timeSeconds);
        double lift = clamp01(base.lift01 * (1.0D + liftCoupling * jetSample.streak01));
        return new FrontSample(
            base.temperatureOffsetCelsius,
            base.humidityOffset,
            base.pressureOffsetHpa,
            lift,
            base.windXMps,
            base.windZMps);
    }

    private static double clamp01(double value) {
        if (!(value > 0.0D)) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
