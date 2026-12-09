package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.Locale;

/**
 * Headless trace lab for the field/lifecycle prototype.
 *
 * <p>
 * Run with {@code ./gradlew weatherLab --args="--minutes=120 --seed=42"}. It prints storm counts and a crude
 * field map, which is deliberately not a renderer: the point is to see whether multiple systems move, grow,
 * shrink, merge and die in a plausible sequence before integrating with Minecraft.
 * </p>
 */
public final class WeatherLab {

    private WeatherLab() {}

    public static void main(String[] args) {
        long seed = 42L;
        double minutes = 60.0D;
        double stepSeconds = 60.0D;
        double extent = 2500.0D;
        for (String arg : args) {
            if (arg.startsWith("--seed=")) seed = Long.parseLong(arg.substring("--seed=".length()));
            if (arg.startsWith("--minutes=")) minutes = Double.parseDouble(arg.substring("--minutes=".length()));
            if (arg.startsWith("--step=")) stepSeconds = Double.parseDouble(arg.substring("--step=".length()));
            if (arg.startsWith("--extent=")) extent = Double.parseDouble(arg.substring("--extent=".length()));
        }

        SimulationConfig config = SimulationConfig.builder()
            .maxStorms(8)
            .spawnIntervalSeconds(300.0D)
            .spawnRadiusBlocks(2048.0D)
            .build();
        StormEnvironment environment = new GradientStormEnvironment(8.0D, 2.0D, 3.0D, 1200.0D, 600.0D, 0.75D, 0.15D);
        WeatherSimulation simulation = new WeatherSimulation(seed, config, environment);

        System.out.println(
            "WeatherLab seed=" + seed
                + " minutes="
                + minutes
                + " secondsPerTick="
                + config.secondsPerTick()
                + " motionScale="
                + config.motionScale());
        System.out.println("field: '.' weak  '+' light  '*' moderate  '#' heavy");

        double nextStatus = 0.0D;
        double nextMap = 0.0D;
        for (double elapsed = 0.0D; elapsed <= minutes + 1.0E-6D; elapsed += stepSeconds / 60.0D) {
            simulation.tickSeconds(stepSeconds);
            if (elapsed >= nextStatus) {
                System.out.println(minutesLabel(elapsed) + " " + simulation.status());
                nextStatus += 5.0D;
            }
            if (elapsed >= nextMap) {
                System.out.println(renderMap(simulation.field(), extent));
                nextMap += 15.0D;
            }
        }

        System.out.println("events:");
        for (SimulationEvent event : simulation.events()) {
            if (event.type == SimulationEvent.Type.MERGED || event.type == SimulationEvent.Type.DISSIPATED) {
                System.out.println(
                    "  " + event.type
                        + " t="
                        + minutesLabel(event.timeSeconds / 60.0D)
                        + " storm="
                        + event.stormId
                        + (event.otherStormId >= 0L ? " from=" + event.otherStormId : "")
                        + " detail="
                        + event.detail);
            }
        }
    }

    private static String renderMap(WeatherField field, double extent) {
        int width = 72;
        int height = 20;
        StringBuilder builder = new StringBuilder();
        builder.append("  +");
        for (int x = 0; x < width; x++) builder.append('-');
        builder.append("+\n");
        for (int row = 0; row < height; row++) {
            double z = extent - (2.0D * extent * row / Math.max(1, height - 1));
            builder.append("  |");
            for (int column = 0; column < width; column++) {
                double x = -extent + (2.0D * extent * column / Math.max(1, width - 1));
                double intensity = field.sample(x, z).intensity;
                builder.append(symbol(intensity));
            }
            builder.append("|\n");
        }
        builder.append("  +");
        for (int x = 0; x < width; x++) builder.append('-');
        builder.append("+");
        return builder.toString();
    }

    private static char symbol(double intensity) {
        if (intensity < WeatherField.PRECIPITATION_THRESHOLD) return ' ';
        if (intensity < 0.20D) return '.';
        if (intensity < 0.45D) return '+';
        if (intensity < 0.70D) return '*';
        return '#';
    }

    private static String minutesLabel(double minutes) {
        return String.format(Locale.ROOT, "%6.1fm", minutes);
    }
}
