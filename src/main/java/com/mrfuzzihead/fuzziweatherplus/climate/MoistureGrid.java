package com.mrfuzzihead.fuzziweatherplus.climate;

/**
 * Pure 2D semi-Lagrangian moisture grid.
 *
 * <p>
 * This is a transport prototype, not a cloud/microphysics model. Humidity is a normalized scalar advected by the
 * supplied wind source and relaxed toward an optional source target. It exists so fronts, jets and storm moisture
 * can eventually share one environmental field.
 * </p>
 */
public final class MoistureGrid implements HumiditySource {

    private final double originX;
    private final double originZ;
    private final int width;
    private final int height;
    private final double cellSizeMeters;
    private final double maxStepSeconds;
    private final double sourceRelaxationSeconds;
    private final MoistureSource source;

    private double[] humidity;
    private double[] next;
    private double timeSeconds;

    public MoistureGrid(double originX, double originZ, int width, int height, double cellSizeMeters,
        double initialHumidity) {
        this(originX, originZ, width, height, cellSizeMeters, initialHumidity, null, 5.0D, 600.0D);
    }

    public MoistureGrid(double originX, double originZ, int width, int height, double cellSizeMeters,
        double initialHumidity, MoistureSource source, double maxStepSeconds, double sourceRelaxationSeconds) {
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("grid dimensions must be positive");
        if (cellSizeMeters <= 0.0D) throw new IllegalArgumentException("cellSizeMeters must be positive");
        if (maxStepSeconds <= 0.0D) throw new IllegalArgumentException("maxStepSeconds must be positive");
        if (sourceRelaxationSeconds <= 0.0D) {
            throw new IllegalArgumentException("sourceRelaxationSeconds must be positive");
        }
        this.originX = originX;
        this.originZ = originZ;
        this.width = width;
        this.height = height;
        this.cellSizeMeters = cellSizeMeters;
        this.maxStepSeconds = maxStepSeconds;
        this.sourceRelaxationSeconds = sourceRelaxationSeconds;
        this.source = source;
        this.humidity = new double[width * height];
        this.next = new double[width * height];
        double initial = clamp01(initialHumidity);
        for (int i = 0; i < humidity.length; i++) humidity[i] = initial;
    }

    public void advance(double seconds, WindSource wind) {
        if (!(seconds > 0.0D)) return;
        double remaining = seconds;
        while (remaining > 1.0E-9D) {
            double step = Math.min(remaining, maxStepSeconds);
            advanceStep(step, wind);
            remaining -= step;
        }
    }

    private void advanceStep(double seconds, WindSource wind) {
        for (int zIndex = 0; zIndex < height; zIndex++) {
            double z = originZ + (zIndex + 0.5D) * cellSizeMeters;
            for (int xIndex = 0; xIndex < width; xIndex++) {
                double x = originX + (xIndex + 0.5D) * cellSizeMeters;
                double windX = wind.windXMps(x, z, timeSeconds);
                double windZ = wind.windZMps(x, z, timeSeconds);
                double value = sampleArray(humidity, x - windX * seconds, z - windZ * seconds);
                if (source != null) {
                    double target = clamp01(source.moistureTargetAt(x, z, timeSeconds));
                    double blend = Math.min(1.0D, seconds / sourceRelaxationSeconds);
                    value += (target - value) * blend;
                }
                next[zIndex * width + xIndex] = clamp01(value);
            }
        }
        double[] swap = humidity;
        humidity = next;
        next = swap;
        timeSeconds += seconds;
    }

    @Override
    public double humidityAt(double x, double z, double timeSeconds) {
        return sample(x, z);
    }

    public double sample(double x, double z) {
        return sampleArray(humidity, x, z);
    }

    /**
     * Removes moisture from the nearest cell. Storm consumption is a local sink; the normal source relaxation
     * restores the environmental target on later steps.
     */
    public void consume(double x, double z, double amount) {
        if (!(amount > 0.0D) || !Double.isFinite(amount)) return;
        int xIndex = (int) Math.floor((x - originX) / cellSizeMeters);
        int zIndex = (int) Math.floor((z - originZ) / cellSizeMeters);
        if (xIndex < 0 || zIndex < 0 || xIndex >= width || zIndex >= height) return;
        int index = zIndex * width + xIndex;
        humidity[index] = clamp01(humidity[index] - amount);
    }

    /** Sets the nearest cell; intended for tests, sources and debug setup. */
    public void set(double x, double z, double value) {
        int xIndex = (int) Math.floor((x - originX) / cellSizeMeters);
        int zIndex = (int) Math.floor((z - originZ) / cellSizeMeters);
        if (xIndex < 0 || zIndex < 0 || xIndex >= width || zIndex >= height) return;
        humidity[zIndex * width + xIndex] = clamp01(value);
    }

    public double timeSeconds() {
        return timeSeconds;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public double cellSizeMeters() {
        return cellSizeMeters;
    }

    public Snapshot snapshot() {
        return new Snapshot(humidity.clone(), timeSeconds);
    }

    public void restore(Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        if (snapshot.humidity.length != humidity.length) {
            throw new IllegalArgumentException("moisture snapshot dimensions do not match");
        }
        for (int i = 0; i < humidity.length; i++) {
            humidity[i] = clamp01(snapshot.humidity[i]);
        }
        for (int i = 0; i < next.length; i++) {
            next[i] = 0.0D;
        }
        timeSeconds = snapshot.timeSeconds;
    }

    public static final class Snapshot {

        public final double[] humidity;
        public final double timeSeconds;

        public Snapshot(double[] humidity, double timeSeconds) {
            this.humidity = humidity.clone();
            this.timeSeconds = timeSeconds;
        }
    }

    private double sampleArray(double[] values, double x, double z) {
        double gridX = (x - originX) / cellSizeMeters - 0.5D;
        double gridZ = (z - originZ) / cellSizeMeters - 0.5D;
        int x0 = (int) Math.floor(gridX);
        int z0 = (int) Math.floor(gridZ);
        double tx = gridX - x0;
        double tz = gridZ - z0;

        double top = lerp(cell(values, x0, z0), cell(values, x0 + 1, z0), tx);
        double bottom = lerp(cell(values, x0, z0 + 1), cell(values, x0 + 1, z0 + 1), tx);
        return lerp(top, bottom, tz);
    }

    private double cell(double[] values, int xIndex, int zIndex) {
        int clampedX = Math.max(0, Math.min(width - 1, xIndex));
        int clampedZ = Math.max(0, Math.min(height - 1, zIndex));
        return values[clampedZ * width + clampedX];
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    private static double clamp01(double value) {
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
