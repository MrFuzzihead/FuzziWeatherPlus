package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

/** Classification of the dominant overhead shelter above a sample position. */
public enum ShelterClass {

    OPEN("Open", 0.0D, 0.0D, 1.0D),
    LEAVES("Leaves", 0.55D, 0.45D, 0.45D),
    GLASS("Glass", 1.0D, 0.75D, 0.80D),
    SOLID("Solid", 1.0D, 0.95D, 0.0D);

    private final String label;
    private final double rainBlock;
    private final double windBlock;
    private final double sunTransmission;

    ShelterClass(String label, double rainBlock, double windBlock, double sunTransmission) {
        this.label = label;
        this.rainBlock = rainBlock;
        this.windBlock = windBlock;
        this.sunTransmission = sunTransmission;
    }

    public String getLabel() {
        return label;
    }

    public String label() {
        return label;
    }

    public double getRainBlock() {
        return rainBlock;
    }

    public double getWindBlock() {
        return windBlock;
    }

    public double getSunTransmission() {
        return sunTransmission;
    }

    public double getRainBlock01() {
        return rainBlock;
    }

    public double getWindBlock01() {
        return windBlock;
    }

    public double getSunTransmission01() {
        return sunTransmission;
    }

    public double rainBlock() {
        return rainBlock;
    }

    public double windBlock() {
        return windBlock;
    }

    public double sunTransmission() {
        return sunTransmission;
    }
}
