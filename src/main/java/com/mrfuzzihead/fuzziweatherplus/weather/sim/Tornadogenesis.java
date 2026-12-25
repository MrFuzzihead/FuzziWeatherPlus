package com.mrfuzzihead.fuzziweatherplus.weather.sim;

/**
 * Pure deterministic per-storm tornado genesis state machine.
 *
 * <p>
 * The state owns a bounded dwell timer, a cooldown timer, a spawned-tornado counter and a latched pending request.
 * {@link #update(double, Input)} advances the timers and decides whether a spawn request should be raised from a
 * {@link TornadoForcing.Result}. It never creates a tornado, consumes randomness or mutates anything outside this
 * instance. A caller that accepts the request calls {@link #commit()}; a caller that cannot spawn calls
 * {@link #deny()}. Both paths apply the configured cooldown so retries remain bounded and deterministic.
 * </p>
 *
 * <p>
 * Hysteresis: forcing at or above the genesis threshold accumulates dwell. Forcing between the maintain and
 * genesis thresholds holds the accumulated dwell, while disabled gates or forcing below the maintain threshold
 * resets it and clears any latched pending request, so a latched, merged or restored request cannot spawn under
 * failed gates. A request needs both enough dwell and an inactive cooldown, room under the per-storm cap, and no
 * already-latched request. {@link #commit()} increments the spawned counter and starts the cooldown;
 * {@link #deny()} starts the cooldown and discards the dwell; {@link #onTornadoEnded(double)} can apply a cooldown
 * when an existing tornado finishes. {@link #recordForcedSpawn(double)} is the debug-hook counterpart: it records
 * a spawn without requiring a prior pending request or dwell.
 * </p>
 */
public final class Tornadogenesis {

    private double dwellSeconds;
    private double cooldownSeconds;
    private int spawnedCount;
    private boolean pendingRequest;
    private double configuredCooldownSeconds;

    /** Creates a fresh per-storm genesis state with no dwell, cooldown or spawned tornadoes. */
    public Tornadogenesis() {
        reset();
    }

    private Tornadogenesis(Snapshot snapshot) {
        this.dwellSeconds = Math.max(0.0D, finiteOrZero(snapshot.dwellSeconds));
        this.cooldownSeconds = Math.max(0.0D, finiteOrZero(snapshot.cooldownSeconds));
        this.spawnedCount = Math.max(0, snapshot.spawnedCount);
        this.pendingRequest = snapshot.pendingRequest;
        this.configuredCooldownSeconds = Math.max(0.0D, finiteOrZero(snapshot.configuredCooldownSeconds));
    }

    public static Tornadogenesis fromSnapshot(Snapshot snapshot) {
        if (snapshot == null) return new Tornadogenesis();
        return new Tornadogenesis(snapshot);
    }

    /**
     * Creates a split child's genesis state. The child starts with zero dwell, spawned tornadoes and no pending
     * request; it inherits the parent's configured cooldown and remaining cooldown so a fresh split cannot chain a
     * tornado immediately.
     */
    public static Tornadogenesis fromSplit(Tornadogenesis parent) {
        Tornadogenesis child = new Tornadogenesis();
        if (parent == null) return child;
        child.configuredCooldownSeconds = Math.max(0.0D, parent.configuredCooldownSeconds);
        child.cooldownSeconds = Math.max(0.0D, parent.cooldownSeconds);
        return child;
    }

    /** Resets to the freshly spawned state: zero dwell, cooldown, spawned count and no pending request. */
    public void reset() {
        dwellSeconds = 0.0D;
        cooldownSeconds = 0.0D;
        spawnedCount = 0;
        pendingRequest = false;
        configuredCooldownSeconds = 0.0D;
    }

    /**
     * Advances the genesis state in simulated seconds. Invalid timesteps or null inputs are ignored and return a
     * non-mutating decision derived from the current state.
     */
    public Decision update(double dtSeconds, Input input) {
        if (input == null) {
            return decision(false, false, 0.0D, "no-input");
        }
        if (!(dtSeconds > 0.0D) || !Double.isFinite(dtSeconds)) {
            return decision(false, input.tornadoesEnabled, forcingOf(input), "invalid-step");
        }

        double dt = dtSeconds;
        configuredCooldownSeconds = input.cooldownSeconds;
        if (cooldownSeconds > 0.0D) {
            cooldownSeconds = Math.max(0.0D, cooldownSeconds - dt);
        }

        TornadoForcing.Result forcing = input.forcingResult;
        double forcing01 = forcing == null ? 0.0D : forcing.forcing01;
        boolean requestedNow = false;
        String reason;

        if (!input.tornadoesEnabled) {
            dwellSeconds = 0.0D;
            pendingRequest = false;
            reason = "tornadoes-disabled";
        } else if (forcing == null) {
            dwellSeconds = 0.0D;
            pendingRequest = false;
            reason = "no-forcing";
        } else if (!forcing.gatesOk) {
            dwellSeconds = 0.0D;
            pendingRequest = false;
            reason = forcing.reason == null || forcing.reason.isEmpty() ? "gates-failed" : forcing.reason;
        } else if (!(forcing01 >= input.maintainThreshold)) {
            dwellSeconds = 0.0D;
            pendingRequest = false;
            reason = "forcing-below-maintain";
        } else {
            boolean accumulating = forcing01 >= input.genesisThreshold;
            if (accumulating) {
                dwellSeconds = Math.max(0.0D, dwellSeconds + dt);
                reason = "dwelling";
            } else {
                // Hysteresis band: hold accumulated dwell without adding to it.
                reason = "holding";
            }

            if (dwellSeconds >= input.genesisDwellSeconds) {
                if (pendingRequest) {
                    reason = "pending";
                } else if (!(cooldownSeconds <= 0.0D)) {
                    reason = "cooldown-active";
                } else if (!(spawnedCount < input.maxPerStorm)) {
                    reason = "spawn-cap";
                } else {
                    pendingRequest = true;
                    requestedNow = true;
                    reason = "spawn-requested";
                }
            }
        }

        return decision(requestedNow, input.tornadoesEnabled, forcing01, reason);
    }

    private Decision decision(boolean requestedNow, boolean tornadoesEnabled, double forcing01, String reason) {
        return new Decision(
            requestedNow && pendingRequest,
            tornadoesEnabled,
            forcing01,
            dwellSeconds,
            cooldownSeconds,
            spawnedCount,
            pendingRequest,
            reason);
    }

    private static double forcingOf(Input input) {
        if (input == null || input.forcingResult == null) return 0.0D;
        return input.forcingResult.forcing01;
    }

    /**
     * Records a forced (debug-hook) spawn without requiring a prior pending request or dwell. Increments the
     * spawned-tornado counter (saturating at {@link Integer#MAX_VALUE} instead of overflowing), sets both the
     * configured cooldown and the active cooldown to {@code max(0, finite(cooldownSeconds))}, resets dwell and
     * clears any pending request. Always returns true.
     */
    public boolean recordForcedSpawn(double cooldownSeconds) {
        spawnedCount = spawnedCount >= Integer.MAX_VALUE ? spawnedCount : spawnedCount + 1;
        configuredCooldownSeconds = Math.max(0.0D, finiteOrZero(cooldownSeconds));
        this.cooldownSeconds = configuredCooldownSeconds;
        dwellSeconds = 0.0D;
        pendingRequest = false;
        return true;
    }

    /**
     * Commits a pending request: increments the spawned-tornado counter, starts the configured cooldown, resets
     * dwell and clears the pending flag. Returns false when no request is pending.
     */
    public boolean commit() {
        if (!pendingRequest) return false;
        spawnedCount = spawnedCount == Integer.MAX_VALUE ? spawnedCount : spawnedCount + 1;
        cooldownSeconds = Math.max(0.0D, configuredCooldownSeconds);
        dwellSeconds = 0.0D;
        pendingRequest = false;
        return true;
    }

    /**
     * Rejects a pending or proposed request: applies the configured cooldown, resets dwell and clears the pending
     * flag. Callers may also use this after a spawn attempt is blocked by a global cap.
     */
    public void deny() {
        cooldownSeconds = Math.max(0.0D, configuredCooldownSeconds);
        dwellSeconds = 0.0D;
        pendingRequest = false;
    }

    /** Applies a cooldown after an existing tornado ends. Negative or non-finite values become zero. */
    public void onTornadoEnded(double cooldownSeconds) {
        this.cooldownSeconds = Math.max(0.0D, finiteOrZero(cooldownSeconds));
    }

    /** True when no request is pending and the cooldown has elapsed. The per-storm spawn cap is checked on update. */
    public boolean canSpawn() {
        return !pendingRequest && cooldownSeconds <= 0.0D;
    }

    /** True when {@link #canSpawn()} holds and the spawned counter is below the supplied per-storm cap. */
    public boolean canSpawn(int maxPerStorm) {
        return canSpawn() && spawnedCount < Math.max(0, maxPerStorm);
    }

    /**
     * Merges another storm's genesis state into this one (used when a merger adopts a survivor). Timers and counters
     * take the more conservative (larger) value; a pending request on either storm remains latched.
     */
    public void merge(Tornadogenesis other) {
        if (other == null || other == this) return;
        dwellSeconds = Math.max(dwellSeconds, other.dwellSeconds);
        cooldownSeconds = Math.max(cooldownSeconds, other.cooldownSeconds);
        spawnedCount = Math.max(spawnedCount, other.spawnedCount);
        pendingRequest = pendingRequest || other.pendingRequest;
        configuredCooldownSeconds = Math.max(configuredCooldownSeconds, other.configuredCooldownSeconds);
    }

    public double dwellSeconds() {
        return dwellSeconds;
    }

    public double cooldownSeconds() {
        return cooldownSeconds;
    }

    public int spawnedCount() {
        return spawnedCount;
    }

    public boolean pendingRequest() {
        return pendingRequest;
    }

    /** Alias for {@link #pendingRequest()}. */
    public boolean pending() {
        return pendingRequest;
    }

    public double configuredCooldownSeconds() {
        return configuredCooldownSeconds;
    }

    public void sanitize() {
        dwellSeconds = Math.max(0.0D, finiteOrZero(dwellSeconds));
        cooldownSeconds = Math.max(0.0D, finiteOrZero(cooldownSeconds));
        spawnedCount = Math.max(0, spawnedCount);
        configuredCooldownSeconds = Math.max(0.0D, finiteOrZero(configuredCooldownSeconds));
    }

    public Snapshot snapshot() {
        return new Snapshot(dwellSeconds, cooldownSeconds, spawnedCount, pendingRequest, configuredCooldownSeconds);
    }

    private static double finiteOrZero(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    /** Immutable inputs for one genesis update step. Thresholds are clamped to 0..1 and durations/caps sanitized. */
    public static final class Input {

        public final boolean tornadoesEnabled;
        public final TornadoForcing.Result forcingResult;
        public final double genesisThreshold;
        public final double maintainThreshold;
        public final double decayThreshold;
        public final double genesisDwellSeconds;
        /** Configured cooldown duration applied by {@link Tornadogenesis#commit()} and {@link #deny()}. */
        public final double cooldownSeconds;
        public final int maxPerStorm;

        public Input(boolean tornadoesEnabled, TornadoForcing.Result forcingResult, double genesisThreshold,
            double maintainThreshold, double decayThreshold, double genesisDwellSeconds, double cooldownSeconds,
            int maxPerStorm) {
            this.tornadoesEnabled = tornadoesEnabled;
            this.forcingResult = forcingResult;
            this.genesisThreshold = clamp01(genesisThreshold);
            this.maintainThreshold = clamp01(maintainThreshold);
            this.decayThreshold = clamp01(decayThreshold);
            this.genesisDwellSeconds = Math.max(0.0D, finiteOrZero(genesisDwellSeconds));
            this.cooldownSeconds = Math.max(0.0D, finiteOrZero(cooldownSeconds));
            this.maxPerStorm = Math.max(0, maxPerStorm);
        }

        /** Builds an input from the live simulation configuration and a forcing result. */
        public Input(TornadoForcing.Result forcingResult, SimulationConfig config) {
            this(
                config != null && config.tornadoesEnabled(),
                forcingResult,
                config == null ? 0.0D : config.tornadoGenesisForcingThreshold(),
                config == null ? 0.0D : config.tornadoMaintainForcingThreshold(),
                config == null ? 0.0D : config.tornadoDecayForcingThreshold(),
                config == null ? 0.0D : config.tornadoGenesisDwellSeconds(),
                config == null ? 0.0D : config.tornadoGenesisCooldownSeconds(),
                config == null ? 0 : config.tornadoMaxPerStorm());
        }

        public static Input from(SimulationConfig config, TornadoForcing.Result forcingResult) {
            return new Input(forcingResult, config);
        }
    }

    /** Immutable outcome of one update step. {@link #requestSpawn} is true only on the step a request is raised. */
    public static final class Decision {

        public final boolean requestSpawn;
        public final boolean tornadoesEnabled;
        public final double forcing01;
        public final double dwellSeconds;
        public final double cooldownSeconds;
        public final int spawnedCount;
        public final boolean pending;
        public final String reason;

        public Decision(boolean requestSpawn, boolean tornadoesEnabled, double forcing01, double dwellSeconds,
            double cooldownSeconds, int spawnedCount, boolean pending, String reason) {
            this.requestSpawn = requestSpawn;
            this.tornadoesEnabled = tornadoesEnabled;
            this.forcing01 = clamp01(forcing01);
            this.dwellSeconds = Math.max(0.0D, finiteOrZero(dwellSeconds));
            this.cooldownSeconds = Math.max(0.0D, finiteOrZero(cooldownSeconds));
            this.spawnedCount = Math.max(0, spawnedCount);
            this.pending = pending;
            this.reason = reason == null ? "" : reason;
        }

        public boolean requested() {
            return requestSpawn;
        }

        /** Alias for {@link #requested()} matching spawn-oriented call sites. */
        public boolean shouldSpawn() {
            return requestSpawn;
        }

        public boolean tornadoesEnabled() {
            return tornadoesEnabled;
        }

        public double forcing01() {
            return forcing01;
        }

        public double dwellSeconds() {
            return dwellSeconds;
        }

        public double cooldownSeconds() {
            return cooldownSeconds;
        }

        public int spawnedCount() {
            return spawnedCount;
        }

        public boolean pending() {
            return pending;
        }

        public String reason() {
            return reason;
        }

        @Override
        public String toString() {
            return "Decision[requestSpawn=" + requestSpawn
                + ", dwellSeconds="
                + dwellSeconds
                + ", cooldownSeconds="
                + cooldownSeconds
                + ", spawnedCount="
                + spawnedCount
                + ", pending="
                + pending
                + ", reason="
                + reason
                + "]";
        }
    }

    /** Immutable portable snapshot of all genesis state. */
    public static final class Snapshot {

        public final double dwellSeconds;
        public final double cooldownSeconds;
        public final int spawnedCount;
        public final boolean pendingRequest;
        public final double configuredCooldownSeconds;

        public Snapshot(double dwellSeconds, double cooldownSeconds, int spawnedCount, boolean pendingRequest,
            double configuredCooldownSeconds) {
            this.dwellSeconds = Math.max(0.0D, finiteOrZero(dwellSeconds));
            this.cooldownSeconds = Math.max(0.0D, finiteOrZero(cooldownSeconds));
            this.spawnedCount = Math.max(0, spawnedCount);
            this.pendingRequest = pendingRequest;
            this.configuredCooldownSeconds = Math.max(0.0D, finiteOrZero(configuredCooldownSeconds));
        }

        public static Snapshot fresh() {
            return new Tornadogenesis().snapshot();
        }

        public Tornadogenesis restore() {
            return Tornadogenesis.fromSnapshot(this);
        }

        public Tornadogenesis toGenesis() {
            return Tornadogenesis.fromSnapshot(this);
        }
    }

    private static double clamp01(double value) {
        double safe = finiteOrZero(value);
        if (safe < 0.0D) return 0.0D;
        if (safe > 1.0D) return 1.0D;
        return safe;
    }
}
