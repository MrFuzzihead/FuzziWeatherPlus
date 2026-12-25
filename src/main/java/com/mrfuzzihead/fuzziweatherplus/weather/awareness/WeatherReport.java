package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Immutable, Minecraft-free debug snapshot of a weather scenario run.
 *
 * <p>
 * The report is a plain value object: the runner fills it, {@link WeatherReportFormatter} renders it, and the
 * command or CI adapter decides where the text goes. It deliberately contains no platform types, no clock and no
 * random source, so the same row values always format to the same bytes.
 * </p>
 *
 * <p>
 * Row order is the caller's order. Rows are copied on construction and never sorted or rewritten, so a deterministic
 * producer yields a deterministic report.
 * </p>
 */
public final class WeatherReport {

    private final long seed;
    private final double simulatedSeconds;
    private final List<StormRow> storms;
    private final List<EventRow> events;
    private final List<EnvironmentRow> environments;
    private final List<String> notes;
    private final List<TornadoRow> tornados;

    public WeatherReport(long seed, double simulatedSeconds, List<StormRow> storms, List<EventRow> events,
        List<EnvironmentRow> environments, List<String> notes) {
        this(seed, simulatedSeconds, storms, events, environments, notes, null);
    }

    /** Full constructor including optional tornado rows; {@code tornados == null} means no tornado section. */
    public WeatherReport(long seed, double simulatedSeconds, List<StormRow> storms, List<EventRow> events,
        List<EnvironmentRow> environments, List<String> notes, List<TornadoRow> tornados) {
        this.seed = seed;
        this.simulatedSeconds = simulatedSeconds;
        this.storms = copy(storms, "storms");
        this.events = copy(events, "events");
        this.environments = copy(environments, "environments");
        this.notes = copy(notes, "notes");
        this.tornados = copy(tornados, "tornados");
    }

    /** Convenience constructor for reports without environment snapshots or notes. */
    public WeatherReport(long seed, double simulatedSeconds, List<StormRow> storms, List<EventRow> events) {
        this(seed, simulatedSeconds, storms, events, null, null, null);
    }

    /** Convenience constructor for a minimal report carrying only storms, events and tornado rows. */
    public WeatherReport(long seed, double simulatedSeconds, List<StormRow> storms, List<EventRow> events,
        List<TornadoRow> tornados) {
        this(seed, simulatedSeconds, storms, events, null, null, tornados);
    }

    public long seed() {
        return seed;
    }

    public double simulatedSeconds() {
        return simulatedSeconds;
    }

    public List<StormRow> storms() {
        return storms;
    }

    public List<EventRow> events() {
        return events;
    }

    public List<EnvironmentRow> environments() {
        return environments;
    }

    public List<String> notes() {
        return notes;
    }

    public List<TornadoRow> tornados() {
        return tornados;
    }

    /** Alias matching the JSON/text section name. */
    public List<TornadoRow> tornadoes() {
        return tornados;
    }

    private static <T> List<T> copy(List<T> source, String name) {
        if (source == null) return Collections.emptyList();
        List<T> result = new ArrayList<T>(source.size());
        for (T value : source) {
            if (value == null) throw new IllegalArgumentException(name + " must not contain null");
            result.add(value);
        }
        return Collections.unmodifiableList(result);
    }

    /** One storm row. Velocities are blocks per second and radii are blocks. */
    public static final class StormRow {

        private final long id;
        private final String mode;
        private final String stage;
        private final double x;
        private final double z;
        private final double velocity;
        private final double radius;
        private final double intensity;
        private final double remainingSeconds;
        private final String type;
        private final double hail;
        private final boolean active;
        private final String moverHand;
        private final double rotation;
        private final double mesocycloneRadius;
        private final double srh0to1;
        private final double occlusion;
        private final double hookEcho;
        private final double rfdNotch;
        private final double wallCloud;
        private final double overshootingTop;
        private final boolean simulated;
        private final boolean supercellMetrics;

        public StormRow(long id, String mode, String stage, double x, double z, double velocity, double radius,
            double intensity, double remainingSeconds, String type, double hail, boolean active) {
            this.id = id;
            this.mode = required(mode, "mode");
            this.stage = required(stage, "stage");
            this.x = x;
            this.z = z;
            this.velocity = velocity;
            this.radius = radius;
            this.intensity = intensity;
            this.remainingSeconds = remainingSeconds;
            this.type = required(type, "type");
            this.hail = hail;
            this.active = active;
            this.moverHand = "NONE";
            this.rotation = 0.0D;
            this.mesocycloneRadius = 0.0D;
            this.srh0to1 = 0.0D;
            this.occlusion = 0.0D;
            this.hookEcho = 0.0D;
            this.rfdNotch = 0.0D;
            this.wallCloud = 0.0D;
            this.overshootingTop = 0.0D;
            this.simulated = true;
            this.supercellMetrics = false;
        }

        /** Extended constructor carrying optional supercell diagnostics for {@code SUPERCELL} rows. */
        public StormRow(long id, String mode, String stage, double x, double z, double velocity, double radius,
            double intensity, double remainingSeconds, String type, double hail, boolean active, String moverHand,
            double rotation, double mesocycloneRadius, double srh0to1, double occlusion, double hookEcho,
            double rfdNotch, double wallCloud, double overshootingTop, boolean simulated) {
            this.id = id;
            this.mode = required(mode, "mode");
            this.stage = required(stage, "stage");
            this.x = x;
            this.z = z;
            this.velocity = velocity;
            this.radius = radius;
            this.intensity = intensity;
            this.remainingSeconds = remainingSeconds;
            this.type = required(type, "type");
            this.hail = hail;
            this.active = active;
            this.moverHand = moverHand == null ? "NONE" : moverHand;
            this.rotation = rotation;
            this.mesocycloneRadius = mesocycloneRadius;
            this.srh0to1 = srh0to1;
            this.occlusion = occlusion;
            this.hookEcho = hookEcho;
            this.rfdNotch = rfdNotch;
            this.wallCloud = wallCloud;
            this.overshootingTop = overshootingTop;
            this.simulated = simulated;
            this.supercellMetrics = "SUPERCELL".equals(this.mode);
        }

        public long id() {
            return id;
        }

        public String mode() {
            return mode;
        }

        public String stage() {
            return stage;
        }

        public double x() {
            return x;
        }

        public double z() {
            return z;
        }

        /** Horizontal speed magnitude in blocks per second. */
        public double velocity() {
            return velocity;
        }

        public double radius() {
            return radius;
        }

        public double intensity() {
            return intensity;
        }

        public double remainingSeconds() {
            return remainingSeconds;
        }

        /** Precipitation type name, such as {@code RAIN} or {@code SNOW}. */
        public String type() {
            return type;
        }

        public double hail() {
            return hail;
        }

        public boolean active() {
            return active;
        }

        /** True when this row was built with the extended constructor for a supercell storm. */
        public boolean hasSupercellMetrics() {
            return supercellMetrics;
        }

        public String moverHand() {
            return moverHand;
        }

        /** Rotating updraft strength, normalized 0..1. */
        public double rotation() {
            return rotation;
        }

        public double mesocycloneRadius() {
            return mesocycloneRadius;
        }

        /** 0-1 km storm-relative helicity for the storm's mover hand, in m^2/s^2. */
        public double srh0to1() {
            return srh0to1;
        }

        public double occlusion() {
            return occlusion;
        }

        public double hookEcho() {
            return hookEcho;
        }

        public double rfdNotch() {
            return rfdNotch;
        }

        public double wallCloud() {
            return wallCloud;
        }

        public double overshootingTop() {
            return overshootingTop;
        }

        public boolean simulated() {
            return simulated;
        }
    }

    /** One lifecycle event row, mirroring the pure simulation event stream. */
    public static final class EventRow {

        private final String type;
        private final double timeSeconds;
        private final long stormId;
        private final long otherStormId;
        private final double x;
        private final double z;
        private final String detail;

        public EventRow(String type, double timeSeconds, long stormId, long otherStormId, double x, double z,
            String detail) {
            this.type = required(type, "type");
            this.timeSeconds = timeSeconds;
            this.stormId = stormId;
            this.otherStormId = otherStormId;
            this.x = x;
            this.z = z;
            this.detail = detail == null ? "" : detail;
        }

        public String type() {
            return type;
        }

        public double timeSeconds() {
            return timeSeconds;
        }

        public long stormId() {
            return stormId;
        }

        public long otherStormId() {
            return otherStormId;
        }

        public double x() {
            return x;
        }

        public double z() {
            return z;
        }

        public String detail() {
            return detail;
        }
    }

    /** One optional environment checkpoint taken during a scenario run. */
    public static final class EnvironmentRow {

        private final String label;
        private final double timeSeconds;
        private final int stormCount;
        private final int activeStormCount;
        private final double maxIntensity;
        private final long lightningCount;
        private final int eventCount;

        public EnvironmentRow(String label, double timeSeconds, int stormCount, int activeStormCount,
            double maxIntensity, long lightningCount, int eventCount) {
            this.label = label == null ? "" : label;
            this.timeSeconds = timeSeconds;
            this.stormCount = stormCount;
            this.activeStormCount = activeStormCount;
            this.maxIntensity = maxIntensity;
            this.lightningCount = lightningCount;
            this.eventCount = eventCount;
        }

        public String label() {
            return label;
        }

        public double timeSeconds() {
            return timeSeconds;
        }

        public int stormCount() {
            return stormCount;
        }

        public int activeStormCount() {
            return activeStormCount;
        }

        public double maxIntensity() {
            return maxIntensity;
        }

        public long lightningCount() {
            return lightningCount;
        }

        public int eventCount() {
            return eventCount;
        }
    }

    /** One tornado diagnostic row with deterministic fields and no damage or future-prediction data. */
    public static final class TornadoRow {

        private final long id;
        private final long parentStormId;
        private final double x;
        private final double z;
        private final String stage;
        private final double strength;
        private final double radius;
        private final double height;
        private final double condensation;
        private final double windMps;
        private final double peakWindMps;
        private final String efProxy;
        private final double ageSeconds;
        private final boolean simulated;

        public TornadoRow(long id, long parentStormId, double x, double z, String stage, double strength, double radius,
            double height, double condensation, double windMps, double peakWindMps, String efProxy, double ageSeconds,
            boolean simulated) {
            this.id = id;
            this.parentStormId = parentStormId;
            this.x = x;
            this.z = z;
            this.stage = required(stage, "stage");
            this.strength = strength;
            this.radius = radius;
            this.height = height;
            this.condensation = condensation;
            this.windMps = windMps;
            this.peakWindMps = peakWindMps;
            this.efProxy = required(efProxy, "efProxy");
            this.ageSeconds = ageSeconds;
            this.simulated = simulated;
        }

        public long id() {
            return id;
        }

        public long parentStormId() {
            return parentStormId;
        }

        public double x() {
            return x;
        }

        public double z() {
            return z;
        }

        public String stage() {
            return stage;
        }

        /** Normalized vortex strength, 0..1. */
        public double strength() {
            return strength;
        }

        /** Radius proxy in blocks/meters. */
        public double radius() {
            return radius;
        }

        /** Height proxy in blocks/meters. */
        public double height() {
            return height;
        }

        /** Condensation funnel proxy, 0..1. */
        public double condensation() {
            return condensation;
        }

        public double windMps() {
            return windMps;
        }

        public double peakWindMps() {
            return peakWindMps;
        }

        /** Wind-speed-derived EF class proxy, not a damage survey. */
        public String efProxy() {
            return efProxy;
        }

        public double ageSeconds() {
            return ageSeconds;
        }

        /** False while paused offscreen, paused with its parent, or finished. */
        public boolean simulated() {
            return simulated;
        }
    }

    private static String required(String value, String name) {
        if (value == null) throw new IllegalArgumentException(name + " must not be null");
        return value;
    }
}
