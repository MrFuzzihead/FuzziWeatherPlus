package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

/**
 * Declarative, Minecraft-free scenario script executed by {@link WeatherScenarioRunner}.
 *
 * <p>
 * A scenario is a fixed seed plus an ordered list of actions: spawn a storm, advance simulated time in fixed steps,
 * or capture an environment checkpoint. Auto-spawn is off by default so a scenario contains exactly the storms it
 * names, which keeps reports reproducible. Nothing here reads a clock or a random source.
 * </p>
 */
public final class WeatherScenario {

    /** Default integration chunk; the simulation still splits it into its own fixed steps. */
    public static final double DEFAULT_STEP_SECONDS = 1.0D;

    private final String name;
    private final long seed;
    private final double stepSeconds;
    private final SimulationConfig config;
    private final StormEnvironment environment;
    private final List<Action> actions;
    private final List<String> notes;

    private WeatherScenario(Builder builder) {
        this.name = builder.name;
        this.seed = builder.seed;
        this.stepSeconds = builder.stepSeconds;
        this.config = builder.config == null ? defaultConfig() : builder.config;
        this.environment = builder.environment == null ? new ConstantStormEnvironment(8.0D, 0.0D, 0.75D)
            : builder.environment;
        this.actions = Collections.unmodifiableList(new ArrayList<Action>(builder.actions));
        this.notes = Collections.unmodifiableList(new ArrayList<String>(builder.notes));
    }

    public static Builder builder(String name) {
        return new Builder(name);
    }

    /** Config with auto-spawn disabled and room for every storm mode. */
    public static SimulationConfig defaultConfig() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(8)
            .build();
    }

    public String name() {
        return name;
    }

    public long seed() {
        return seed;
    }

    public double stepSeconds() {
        return stepSeconds;
    }

    public SimulationConfig config() {
        return config;
    }

    public StormEnvironment environment() {
        return environment;
    }

    public List<Action> actions() {
        return actions;
    }

    public List<String> notes() {
        return notes;
    }

    /** One scripted action. Instances come from the builder helpers. */
    public static final class Action {

        public enum Kind {
            SPAWN,
            ADVANCE,
            CAPTURE
        }

        private final Kind kind;
        private final StormMode mode;
        private final double x;
        private final double z;
        private final boolean mature;
        private final double seconds;
        private final String label;

        private Action(Kind kind, StormMode mode, double x, double z, boolean mature, double seconds, String label) {
            this.kind = kind;
            this.mode = mode;
            this.x = x;
            this.z = z;
            this.mature = mature;
            this.seconds = seconds;
            this.label = label;
        }

        public Kind kind() {
            return kind;
        }

        /** Storm mode for {@link Kind#SPAWN}; null otherwise. */
        public StormMode mode() {
            return mode;
        }

        public double x() {
            return x;
        }

        public double z() {
            return z;
        }

        /** True when the spawned storm should be forced into its mature stage. */
        public boolean mature() {
            return mature;
        }

        /** Seconds to advance for {@link Kind#ADVANCE}; zero otherwise. */
        public double seconds() {
            return seconds;
        }

        /** Checkpoint label for {@link Kind#CAPTURE}; null otherwise. */
        public String label() {
            return label;
        }
    }

    public static final class Builder {

        private final String name;
        private long seed;
        private double stepSeconds = DEFAULT_STEP_SECONDS;
        private SimulationConfig config;
        private StormEnvironment environment;
        private final List<Action> actions = new ArrayList<Action>();
        private final List<String> notes = new ArrayList<String>();

        private Builder(String name) {
            if (name == null) throw new IllegalArgumentException("name");
            this.name = name;
        }

        public Builder seed(long value) {
            this.seed = value;
            return this;
        }

        public Builder stepSeconds(double value) {
            if (!(value > 0.0D) || Double.isInfinite(value) || Double.isNaN(value)) {
                throw new IllegalArgumentException("stepSeconds must be finite and positive");
            }
            this.stepSeconds = value;
            return this;
        }

        public Builder config(SimulationConfig value) {
            this.config = value;
            return this;
        }

        public Builder environment(StormEnvironment value) {
            this.environment = value;
            return this;
        }

        /** Spawns a storm in its normal forming stage. */
        public Builder spawn(StormMode mode, double x, double z) {
            return spawnInternal(mode, x, z, false);
        }

        /** Spawns a storm already forced into its mature stage. */
        public Builder spawnMature(StormMode mode, double x, double z) {
            return spawnInternal(mode, x, z, true);
        }

        private Builder spawnInternal(StormMode mode, double x, double z, boolean mature) {
            if (mode == null) throw new IllegalArgumentException("mode");
            requireFinite("x", x);
            requireFinite("z", z);
            actions.add(new Action(Action.Kind.SPAWN, mode, x, z, mature, 0.0D, null));
            return this;
        }

        public Builder advance(double seconds) {
            requireFinite("seconds", seconds);
            if (!(seconds > 0.0D)) throw new IllegalArgumentException("seconds must be positive");
            actions.add(new Action(Action.Kind.ADVANCE, null, 0.0D, 0.0D, false, seconds, null));
            return this;
        }

        public Builder capture(String label) {
            if (label == null) throw new IllegalArgumentException("label");
            actions.add(new Action(Action.Kind.CAPTURE, null, 0.0D, 0.0D, false, 0.0D, label));
            return this;
        }

        public Builder note(String note) {
            if (note == null) throw new IllegalArgumentException("note");
            notes.add(note);
            return this;
        }

        public WeatherScenario build() {
            return new WeatherScenario(this);
        }

        private static void requireFinite(String name, double value) {
            if (Double.isNaN(value) || Double.isInfinite(value)) {
                throw new IllegalArgumentException(name + " must be finite");
            }
        }
    }
}
