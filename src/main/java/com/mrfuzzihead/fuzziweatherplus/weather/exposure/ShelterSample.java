package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

/** Immutable snapshot of the shelter and heat conditions at a sampled position. */
public final class ShelterSample {

    private final ShelterClass shelterClass;
    private final double rainBlock01;
    private final double windBlock01;
    private final double sunTransmission01;
    private final double heatSource01;
    private final int roofDistanceBlocks;
    private final String roofBlockName;

    public ShelterSample(ShelterClass shelterClass, double rainBlock01, double windBlock01, double sunTransmission01,
        double heatSource01, int roofDistanceBlocks, String roofBlockName) {
        this.shelterClass = shelterClass == null ? ShelterClass.OPEN : shelterClass;
        this.rainBlock01 = clamp01(rainBlock01);
        this.windBlock01 = clamp01(windBlock01);
        this.sunTransmission01 = clamp01(sunTransmission01);
        this.heatSource01 = clamp01(heatSource01);
        this.roofDistanceBlocks = roofDistanceBlocks < 0 ? -1 : roofDistanceBlocks;
        this.roofBlockName = roofBlockName == null ? "" : roofBlockName;
    }

    public ShelterSample(ShelterClass shelterClass, double rainBlock01, double windBlock01, double sunTransmission01,
        double heatSource01, int roofDistanceBlocks) {
        this(shelterClass, rainBlock01, windBlock01, sunTransmission01, heatSource01, roofDistanceBlocks, "");
    }

    public static ShelterSample open() {
        return new ShelterSample(
            ShelterClass.OPEN,
            ShelterClass.OPEN.getRainBlock(),
            ShelterClass.OPEN.getWindBlock(),
            ShelterClass.OPEN.getSunTransmission(),
            0.0D,
            -1,
            "");
    }

    public ShelterClass getShelterClass() {
        return shelterClass;
    }

    public double getRainBlock01() {
        return rainBlock01;
    }

    public double getWindBlock01() {
        return windBlock01;
    }

    public double getSunTransmission01() {
        return sunTransmission01;
    }

    public double getHeatSource01() {
        return heatSource01;
    }

    public int getRoofDistanceBlocks() {
        return roofDistanceBlocks;
    }

    public String getRoofBlockName() {
        return roofBlockName;
    }

    public boolean hasRoof() {
        return roofDistanceBlocks >= 0;
    }

    private static double clamp01(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0D;
        }
        if (value < 0.0D) {
            return 0.0D;
        }
        if (value > 1.0D) {
            return 1.0D;
        }
        return value;
    }
}
