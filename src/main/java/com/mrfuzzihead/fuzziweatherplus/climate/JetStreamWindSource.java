package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Pure prototype jet-stream band. It is a smooth fast band with a slow wave and a weak cross-stream component;
 * it is not yet coupled to pressure gradients.
 */
public final class JetStreamWindSource implements WindSource {

    private final double baseWindXMps;
    private final double baseWindZMps;
    private final double jetSpeedMps;
    private final double centerZ;
    private final double widthMeters;
    private final double waveLengthMeters;
    private final double waveSpeedMps;

    public JetStreamWindSource(double baseWindXMps, double baseWindZMps, double jetSpeedMps, double centerZ,
        double widthMeters, double waveLengthMeters, double waveSpeedMps) {
        this.baseWindXMps = baseWindXMps;
        this.baseWindZMps = baseWindZMps;
        this.jetSpeedMps = jetSpeedMps;
        this.centerZ = centerZ;
        this.widthMeters = Math.max(1.0D, widthMeters);
        this.waveLengthMeters = Math.max(1.0D, waveLengthMeters);
        this.waveSpeedMps = waveSpeedMps;
    }

    @Override
    public double windXMps(double x, double z, double timeSeconds) {
        double offset = (z - centerZ) / widthMeters;
        double envelope = Math.exp(-offset * offset);
        double wave = Math.sin((x + timeSeconds * waveSpeedMps) / waveLengthMeters * Math.PI * 2.0D);
        return baseWindXMps + jetSpeedMps * envelope * (0.85D + 0.15D * wave);
    }

    @Override
    public double windZMps(double x, double z, double timeSeconds) {
        double offset = (z - centerZ) / widthMeters;
        double envelope = Math.exp(-offset * offset);
        return baseWindZMps + jetSpeedMps * 0.08D * envelope;
    }
}
