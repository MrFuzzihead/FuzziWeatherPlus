package com.mrfuzzihead.fuzziweatherplus.climate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Opt-in bounded deterministic coupled synoptic/baroclinic model.
 *
 * <p>
 * Existing air masses, fronts, pressure systems and the synoptic jet remain bounded analytic features. When this
 * model is enabled it couples them through thermal advection across fronts, jet/thermal-wind shear, bounded
 * frontogenesis, pressure tendencies, air-mass mixing and a deterministic cyclone lifecycle
 * (wave/open-wave/occluded/dissipating/dissipated). It is intentionally a coarse design-level baroclinic proxy, not
 * a primitive-equation or CFD solver; every mutation is clamped, deterministic and persisted through its snapshot.
 * </p>
 */
public final class BaroclinicModel {

    /** Deterministic baroclinic lifecycle stages for a pressure system. */
    public enum CycloneStage {
        WAVE,
        OPEN_WAVE,
        OCCLUDED,
        DISSIPATING,
        DISSIPATED
    }

    private final SynopticDynamicsConfig config;
    private final Map<Long, WaveState> waves = new LinkedHashMap<Long, WaveState>();
    private long stepCount;
    private int coupledSystemCount;
    private int occludedSystemCount;
    private int dissipatedSystemCount;
    private double totalAbsolutePressureChangeHpa;
    private double maxWaveStrength01;
    private double lastStepMaxThermalAdvection01;
    private double lastStepMaxFrontogenesis01;
    private double lastStepMaxThermalWindMps;

    public BaroclinicModel(SynopticDynamicsConfig config) {
        this.config = config == null ? SynopticDynamicsConfig.defaults() : config;
    }

    public SynopticDynamicsConfig config() {
        return config;
    }

    public boolean enabled() {
        return config.enabled;
    }

    /**
     * Advances the coupled lifecycle. Callers pass the live synoptic fields in deterministic list order; the model
     * mutates fronts, pressure anomalies and air-mass offsets in place with bounded increments. Disabled configs are
     * a no-op.
     */
    public synchronized void advance(double dtSeconds, double timeSeconds, AirMassField airMasses, FrontField fronts,
        PressureField pressureSystems, SynopticJetWindSource jet, WindSource wind) {
        if (!config.enabled || !(dtSeconds > 0.0D) || !Double.isFinite(dtSeconds)) return;
        double dt = Math.min(dtSeconds, 60.0D);
        double safeTime = Double.isFinite(timeSeconds) ? timeSeconds : 0.0D;
        List<AirMass> massList = airMasses == null ? Collections.<AirMass>emptyList() : airMasses.masses();
        List<Front> frontList = fronts == null ? Collections.<Front>emptyList() : fronts.fronts();
        List<PressureSystem> systems = pressureSystems == null ? Collections.<PressureSystem>emptyList()
            : pressureSystems.systems();
        pruneMissing(systems);

        double stepMaxAdvection = 0.0D;
        double stepMaxFrontogenesis = 0.0D;
        double stepMaxThermalWind = 0.0D;
        for (PressureSystem system : systems) {
            if (system == null) continue;
            WaveState state = waves.get(Long.valueOf(system.id()));
            if (state == null) {
                state = new WaveState(
                    system.id(),
                    system.kind(),
                    system.kind() == PressureKind.LOW ? config.initialLowStrength01 : config.initialHighStrength01);
                waves.put(Long.valueOf(system.id()), state);
                coupledSystemCount++;
            }
            if (state.dissipated && system.kind() == PressureKind.LOW) {
                // Continue relaxing a fully dissipated cyclone's pressure anomaly toward ambient.
                double relax = clamp01(config.dissipationRatePerSecond * dt * 2.0D);
                double delta = -system.peakDeltaHpa() * relax;
                delta = clamp(delta, -config.maxPressureChangeHpaPerStep, config.maxPressureChangeHpaPerStep);
                if (Math.abs(delta) > 1.0E-12D) {
                    system.adjustPeakDeltaHpa(delta, config.maxPeakDeltaMagnitudeHpa);
                    totalAbsolutePressureChangeHpa += Math.abs(delta);
                }
                state.lastPressureTendencyHpa = delta / dt;
                state.ageSeconds += dt;
                maxWaveStrength01 = Math.max(maxWaveStrength01, state.strength01);
                stepMaxAdvection = Math.max(stepMaxAdvection, Math.abs(state.thermalAdvection01));
                stepMaxFrontogenesis = Math.max(stepMaxFrontogenesis, state.frontogenesis01);
                stepMaxThermalWind = Math.max(stepMaxThermalWind, state.thermalWindMps);
                continue;
            }

            Front nearestFront = nearestFront(system, frontList);
            AirMass nearestMass = nearestMass(system, nearestFront, massList);
            double frontStrength = nearestFront == null ? 0.0D : clamp01(nearestFront.strength());
            double contrast = nearestFront == null ? 0.0D
                : Math.abs(nearestFront.warmTemperatureOffsetCelsius() - nearestFront.coldTemperatureOffsetCelsius())
                    * frontStrength;
            double frontContrast01 = clamp01(contrast / 25.0D);

            JetStreamSample jetSample = jet == null ? null : jet.sample(system.x(), system.z(), safeTime);
            double jetSpeed = jetSample == null ? 0.0D : Math.max(0.0D, jetSample.windSpeedMps);
            double jet01 = clamp01(jetSpeed / 60.0D);
            double jetIdle = clamp01(0.5D + 0.5D * config.jetCouplingGain);
            double streak01 = jetSample == null ? 0.0D : clamp01(jetSample.streak01);
            double jetCoupling = clamp01((0.55D * jet01 + 0.45D * streak01) * jetIdle);

            double advection = 0.0D;
            if (nearestFront != null && wind != null) {
                double windX = wind.windXMps(nearestFront.x(), nearestFront.z(), safeTime);
                double windZ = wind.windZMps(nearestFront.x(), nearestFront.z(), safeTime);
                double normalX = -nearestFront.directionZ();
                double normalZ = nearestFront.directionX();
                double crossFront = windX * normalX + windZ * normalZ;
                advection = clampSigned((crossFront * contrast) / 625.0D);
            }
            double thermalWindMps = clamp(
                config.thermalWindCoupling * contrast * (0.25D + 0.75D * jetCoupling),
                0.0D,
                config.maxThermalWindMps);
            double potential = clamp01(
                (0.35D * frontContrast01 + 0.25D * frontStrength + 0.20D * jetCoupling + 0.20D * Math.abs(advection))
                    * (0.5D + 0.5D * config.jetCouplingGain));

            double pressureDelta = 0.0D;
            double frontDelta = 0.0D;
            if (system.kind() == PressureKind.LOW) {
                pressureDelta = advanceLow(system, state, potential, advection, frontStrength, dt);
                frontDelta = advanceLowFront(state, potential, dt);
            } else {
                pressureDelta = advanceHigh(system, state, potential, dt);
                frontDelta = config.frontogenesisGainPerSecond * 0.25D * potential * dt;
            }

            if (Math.abs(pressureDelta) > 1.0E-12D) {
                system.adjustPeakDeltaHpa(pressureDelta, config.maxPeakDeltaMagnitudeHpa);
                totalAbsolutePressureChangeHpa += Math.abs(pressureDelta);
            }
            if (nearestFront != null && Math.abs(frontDelta) > 0.0D) {
                nearestFront.adjustStrength(frontDelta);
            }
            if (nearestMass != null) {
                applyAirMassExchange(nearestMass, nearestFront, state, potential, advection, dt);
            }

            state.ageSeconds += dt;
            state.frontStrength01 = frontStrength;
            state.thermalAdvection01 = advection;
            state.frontogenesis01 = clamp01(
                config.frontogenesisGainPerSecond * 200.0D * potential * (0.5D + 0.5D * frontStrength));
            state.thermalWindMps = thermalWindMps;
            state.jetCoupling01 = jetCoupling;
            state.baroclinicPotential01 = potential;
            state.lastPressureTendencyHpa = pressureDelta / dt;
            state.lastPressureDeltaHpa = pressureDelta;
            maxWaveStrength01 = Math.max(maxWaveStrength01, state.strength01);
            stepMaxAdvection = Math.max(stepMaxAdvection, Math.abs(advection));
            stepMaxFrontogenesis = Math.max(stepMaxFrontogenesis, state.frontogenesis01);
            stepMaxThermalWind = Math.max(stepMaxThermalWind, thermalWindMps);
        }
        stepCount++;
        lastStepMaxThermalAdvection01 = stepMaxAdvection;
        lastStepMaxFrontogenesis01 = stepMaxFrontogenesis;
        lastStepMaxThermalWindMps = stepMaxThermalWind;
    }

    private double advanceLow(PressureSystem system, WaveState state, double potential, double advection,
        double frontStrength, double dt) {
        if (state.stage == CycloneStage.WAVE) {
            state.strength01 = clamp01(
                state.strength01 + config.cycloneGrowthGainPerSecond * potential * dt
                    - config.cycloneDecayGainPerSecond * (1.0D - potential) * dt);
            state.occlusion01 = clamp01(
                state.occlusion01 + config.occlusionGainPerSecond * potential * (0.45D + 0.55D * frontStrength) * dt);
            if (state.occlusion01 >= config.occlusionThreshold01) {
                state.stage = CycloneStage.OCCLUDED;
                occludedSystemCount++;
            } else if (state.strength01 >= 0.60D) {
                state.stage = CycloneStage.OPEN_WAVE;
            }
        } else if (state.stage == CycloneStage.OPEN_WAVE) {
            state.strength01 = clamp01(
                state.strength01 + config.cycloneGrowthGainPerSecond * 0.8D * potential * dt
                    - config.cycloneDecayGainPerSecond * 0.5D * dt);
            state.occlusion01 = clamp01(
                state.occlusion01 + config.occlusionGainPerSecond * potential * (0.5D + 0.5D * frontStrength) * dt);
            if (state.occlusion01 >= config.occlusionThreshold01) {
                state.stage = CycloneStage.OCCLUDED;
                occludedSystemCount++;
            }
        } else if (state.stage == CycloneStage.OCCLUDED) {
            state.strength01 = clamp01(
                state.strength01 - config.occludedDecayGainPerSecond * (0.6D + 0.4D * (1.0D - potential)) * dt);
            state.occlusion01 = clamp01(state.occlusion01 + config.occlusionGainPerSecond * 0.25D * dt);
            if (state.strength01 <= 0.05D) {
                state.stage = CycloneStage.DISSIPATING;
            }
        } else if (state.stage == CycloneStage.DISSIPATING) {
            state.strength01 = clamp01(state.strength01 - config.occludedDecayGainPerSecond * 2.0D * dt);
            if (state.strength01 <= 1.0E-6D) {
                state.strength01 = 0.0D;
                state.stage = CycloneStage.DISSIPATED;
                state.dissipated = true;
                dissipatedSystemCount++;
            }
        }
        if (state.stage == CycloneStage.WAVE || state.stage == CycloneStage.OPEN_WAVE) {
            double deepening = -config.pressureTendencyHpaPerSecond * potential
                * (1.0D - 0.65D * state.occlusion01)
                * dt;
            return clamp(deepening, -config.maxPressureChangeHpaPerStep, config.maxPressureChangeHpaPerStep);
        }
        if (state.stage == CycloneStage.OCCLUDED) {
            double filling = config.pressureTendencyHpaPerSecond * 0.35D * potential * dt;
            return clamp(filling, -config.maxPressureChangeHpaPerStep, config.maxPressureChangeHpaPerStep);
        }
        double relax = clamp01(config.dissipationRatePerSecond * dt * 2.0D);
        double filling = -system.peakDeltaHpa() * relax;
        return clamp(filling, -config.maxPressureChangeHpaPerStep, config.maxPressureChangeHpaPerStep);
    }

    private double advanceLowFront(WaveState state, double potential, double dt) {
        if (state.stage == CycloneStage.OCCLUDED || state.stage == CycloneStage.DISSIPATING) {
            return -config.occludedDecayGainPerSecond * dt;
        }
        if (state.stage == CycloneStage.DISSIPATED) return 0.0D;
        return config.frontogenesisGainPerSecond * (0.35D + 0.65D * potential) * dt;
    }

    private double advanceHigh(PressureSystem system, WaveState state, double potential, double dt) {
        state.strength01 = clamp01(
            state.strength01 + config.cycloneGrowthGainPerSecond * 0.35D * potential * dt
                - config.cycloneDecayGainPerSecond * 0.8D * (1.0D - potential) * dt);
        state.stage = state.strength01 >= 0.55D ? CycloneStage.OPEN_WAVE : CycloneStage.WAVE;
        double build = config.pressureTendencyHpaPerSecond * 0.25D * potential * dt;
        if (potential < 0.15D) build += -system.peakDeltaHpa() * clamp01(config.dissipationRatePerSecond * dt);
        return clamp(build, -config.maxPressureChangeHpaPerStep, config.maxPressureChangeHpaPerStep);
    }

    private void applyAirMassExchange(AirMass mass, Front front, WaveState state, double potential, double advection,
        double dt) {
        double exchange = config.airMassExchangeGainPerSecond * (0.25D + 0.75D * potential) * dt;
        if (exchange <= 0.0D) return;
        double tempDelta = 0.0D;
        double humidityDelta = 0.0D;
        double pressureDelta = 0.0D;
        if (front != null) {
            tempDelta = (front.warmTemperatureOffsetCelsius() - front.coldTemperatureOffsetCelsius()) * 0.05D
                * exchange
                * front.strength();
            humidityDelta = front.coldHumidityOffset() * 0.10D * exchange;
            pressureDelta = front.coldPressureOffsetHpa() * 0.05D * exchange;
        } else {
            double sign = state.kind == PressureKind.LOW ? -1.0D : 1.0D;
            tempDelta = sign * 0.05D * exchange;
        }
        if (state.stage == CycloneStage.OCCLUDED || state.stage == CycloneStage.DISSIPATING) {
            tempDelta *= 0.3D;
        }
        mass.adjustOffsets(
            tempDelta,
            humidityDelta,
            pressureDelta,
            config.maxAirMassTemperatureOffsetC,
            config.maxAirMassHumidityOffset01,
            config.maxAirMassPressureOffsetHpa);
    }

    private Front nearestFront(PressureSystem system, List<Front> fronts) {
        Front best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (Front front : fronts) {
            if (front == null || !front.isAlive()) continue;
            double distance = Math.hypot(front.x() - system.x(), front.z() - system.z());
            double reach = system.radiusMeters() + front.widthMeters() * 2.0D;
            if (Double.isFinite(front.halfLengthMeters())) reach += front.halfLengthMeters();
            if (distance > reach) continue;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = front;
            }
        }
        return best;
    }

    private AirMass nearestMass(PressureSystem system, Front front, List<AirMass> masses) {
        AirMass best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        double targetX = front == null ? system.x() : (system.x() + front.x()) * 0.5D;
        double targetZ = front == null ? system.z() : (system.z() + front.z()) * 0.5D;
        for (AirMass mass : masses) {
            if (mass == null) continue;
            double distance = Math.hypot(mass.x() - targetX, mass.z() - targetZ);
            if (distance > mass.radiusMeters() + system.radiusMeters() * 1.5D) continue;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = mass;
            }
        }
        return best;
    }

    private void pruneMissing(List<PressureSystem> systems) {
        List<Long> present = new ArrayList<Long>(systems.size());
        for (PressureSystem system : systems) {
            if (system != null) present.add(Long.valueOf(system.id()));
        }
        waves.keySet()
            .retainAll(present);
    }

    /** Bounded along-front thermal-wind contribution for the coupled wind field. */
    public synchronized double thermalWindXMps(FrontField fronts, double x, double z) {
        if (!config.enabled || fronts == null || config.maxThermalWindMps <= 0.0D) return 0.0D;
        return thermalWindComponent(fronts, x, z, true);
    }

    public synchronized double thermalWindZMps(FrontField fronts, double x, double z) {
        if (!config.enabled || fronts == null || config.maxThermalWindMps <= 0.0D) return 0.0D;
        return thermalWindComponent(fronts, x, z, false);
    }

    private double thermalWindComponent(FrontField fronts, double x, double z, boolean xComponent) {
        double sum = 0.0D;
        double limit = config.maxThermalWindMps;
        for (Front front : fronts.fronts()) {
            if (front == null || !front.isAlive()) continue;
            double contrast = Math.abs(front.warmTemperatureOffsetCelsius() - front.coldTemperatureOffsetCelsius())
                * front.strength();
            if (contrast <= 0.0D) continue;
            double weight = front.sample(x, z).lift01;
            if (weight <= 0.0D) continue;
            double magnitude = clamp(
                config.thermalWindCoupling * contrast * 0.25D * weight,
                0.0D,
                config.maxThermalWindMps);
            sum += (xComponent ? front.directionX() : front.directionZ()) * magnitude;
            if (Math.abs(sum) >= limit) return sum < 0.0D ? -limit : limit;
        }
        return clamp(sum, -limit, limit);
    }

    public synchronized List<WaveDiagnostics> diagnostics() {
        List<WaveDiagnostics> result = new ArrayList<WaveDiagnostics>(waves.size());
        for (WaveState state : waves.values()) result.add(new WaveDiagnostics(state));
        return Collections.unmodifiableList(result);
    }

    public synchronized int waveCount() {
        return waves.size();
    }

    public synchronized int coupledSystemCount() {
        return coupledSystemCount;
    }

    public synchronized int occludedSystemCount() {
        return occludedSystemCount;
    }

    public synchronized int dissipatedSystemCount() {
        return dissipatedSystemCount;
    }

    public synchronized long stepCount() {
        return stepCount;
    }

    public synchronized double totalAbsolutePressureChangeHpa() {
        return totalAbsolutePressureChangeHpa;
    }

    public synchronized double maxWaveStrength01() {
        return maxWaveStrength01;
    }

    public synchronized double lastStepMaxThermalAdvection01() {
        return lastStepMaxThermalAdvection01;
    }

    public synchronized double lastStepMaxFrontogenesis01() {
        return lastStepMaxFrontogenesis01;
    }

    public synchronized double lastStepMaxThermalWindMps() {
        return lastStepMaxThermalWindMps;
    }

    public synchronized Snapshot snapshot() {
        List<WaveSnapshot> waveSnapshots = new ArrayList<WaveSnapshot>(waves.size());
        for (WaveState state : waves.values()) waveSnapshots.add(state.snapshot());
        return new Snapshot(
            waveSnapshots,
            stepCount,
            coupledSystemCount,
            occludedSystemCount,
            dissipatedSystemCount,
            totalAbsolutePressureChangeHpa,
            maxWaveStrength01,
            lastStepMaxThermalAdvection01,
            lastStepMaxFrontogenesis01,
            lastStepMaxThermalWindMps);
    }

    public synchronized void restore(Snapshot snapshot) {
        waves.clear();
        stepCount = 0L;
        coupledSystemCount = 0;
        occludedSystemCount = 0;
        dissipatedSystemCount = 0;
        totalAbsolutePressureChangeHpa = 0.0D;
        maxWaveStrength01 = 0.0D;
        lastStepMaxThermalAdvection01 = 0.0D;
        lastStepMaxFrontogenesis01 = 0.0D;
        lastStepMaxThermalWindMps = 0.0D;
        if (snapshot == null) return;
        stepCount = Math.max(0L, snapshot.stepCount);
        coupledSystemCount = Math.max(0, snapshot.coupledSystemCount);
        occludedSystemCount = Math.max(0, snapshot.occludedSystemCount);
        dissipatedSystemCount = Math.max(0, snapshot.dissipatedSystemCount);
        totalAbsolutePressureChangeHpa = nonNegative(snapshot.totalAbsolutePressureChangeHpa);
        maxWaveStrength01 = clamp01(snapshot.maxWaveStrength01);
        lastStepMaxThermalAdvection01 = clamp01(snapshot.lastStepMaxThermalAdvection01);
        lastStepMaxFrontogenesis01 = clamp01(snapshot.lastStepMaxFrontogenesis01);
        lastStepMaxThermalWindMps = nonNegative(snapshot.lastStepMaxThermalWindMps);
        if (snapshot.waves != null) {
            for (WaveSnapshot wave : snapshot.waves) {
                if (wave == null) continue;
                WaveState state = WaveState.fromSnapshot(wave);
                waves.put(Long.valueOf(state.id), state);
            }
        }
    }

    private static double clamp(double value, double min, double max) {
        if (!Double.isFinite(value)) return 0.0D;
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }

    private static double clamp01(double value) {
        return clamp(value, 0.0D, 1.0D);
    }

    private static double clampSigned(double value) {
        return clamp(value, -1.0D, 1.0D);
    }

    private static double nonNegative(double value) {
        return Double.isFinite(value) && value > 0.0D ? value : 0.0D;
    }

    private static final class WaveState {

        private final long id;
        private final PressureKind kind;
        private double strength01;
        private double occlusion01;
        private CycloneStage stage;
        private double ageSeconds;
        private double frontStrength01;
        private double thermalAdvection01;
        private double frontogenesis01;
        private double thermalWindMps;
        private double jetCoupling01;
        private double baroclinicPotential01;
        private double lastPressureTendencyHpa;
        private double lastPressureDeltaHpa;
        private boolean dissipated;

        private WaveState(long id, PressureKind kind, double initialStrength) {
            this.id = id;
            this.kind = kind == null ? PressureKind.LOW : kind;
            this.strength01 = clamp01(initialStrength);
            this.stage = this.kind == PressureKind.LOW ? CycloneStage.WAVE : CycloneStage.WAVE;
        }

        private WaveState(WaveSnapshot snapshot) {
            this.id = snapshot.id;
            this.kind = snapshot.kind == null ? PressureKind.LOW : snapshot.kind;
            this.strength01 = clamp01(snapshot.strength01);
            this.occlusion01 = clamp01(snapshot.occlusion01);
            this.stage = snapshot.stage == null ? CycloneStage.WAVE : snapshot.stage;
            this.ageSeconds = nonNegative(snapshot.ageSeconds);
            this.frontStrength01 = clamp01(snapshot.frontStrength01);
            this.thermalAdvection01 = clampSigned(snapshot.thermalAdvection01);
            this.frontogenesis01 = clamp01(snapshot.frontogenesis01);
            this.thermalWindMps = nonNegative(snapshot.thermalWindMps);
            this.jetCoupling01 = clamp01(snapshot.jetCoupling01);
            this.baroclinicPotential01 = clamp01(snapshot.baroclinicPotential01);
            this.lastPressureTendencyHpa = Double.isFinite(snapshot.lastPressureTendencyHpa)
                ? snapshot.lastPressureTendencyHpa
                : 0.0D;
            this.lastPressureDeltaHpa = Double.isFinite(snapshot.lastPressureDeltaHpa) ? snapshot.lastPressureDeltaHpa
                : 0.0D;
            this.dissipated = snapshot.dissipated || this.stage == CycloneStage.DISSIPATED;
        }

        private static WaveState fromSnapshot(WaveSnapshot snapshot) {
            return new WaveState(snapshot);
        }

        private WaveSnapshot snapshot() {
            return new WaveSnapshot(
                id,
                kind,
                strength01,
                occlusion01,
                stage,
                ageSeconds,
                frontStrength01,
                thermalAdvection01,
                frontogenesis01,
                thermalWindMps,
                jetCoupling01,
                baroclinicPotential01,
                lastPressureTendencyHpa,
                lastPressureDeltaHpa,
                dissipated);
        }
    }

    /** Read-only per-wave diagnostics exposed to WeatherApp, reports and status output. */
    public static final class WaveDiagnostics {

        public final long pressureSystemId;
        public final PressureKind kind;
        public final CycloneStage stage;
        public final double strength01;
        public final double occlusion01;
        public final double ageSeconds;
        public final double frontStrength01;
        public final double thermalAdvection01;
        public final double frontogenesis01;
        public final double thermalWindMps;
        public final double jetCoupling01;
        public final double baroclinicPotential01;
        public final double pressureTendencyHpaPerSecond;
        public final double lastPressureDeltaHpa;
        public final boolean dissipated;

        private WaveDiagnostics(WaveState state) {
            this.pressureSystemId = state.id;
            this.kind = state.kind;
            this.stage = state.stage;
            this.strength01 = state.strength01;
            this.occlusion01 = state.occlusion01;
            this.ageSeconds = state.ageSeconds;
            this.frontStrength01 = state.frontStrength01;
            this.thermalAdvection01 = state.thermalAdvection01;
            this.frontogenesis01 = state.frontogenesis01;
            this.thermalWindMps = state.thermalWindMps;
            this.jetCoupling01 = state.jetCoupling01;
            this.baroclinicPotential01 = state.baroclinicPotential01;
            this.pressureTendencyHpaPerSecond = state.lastPressureTendencyHpa;
            this.lastPressureDeltaHpa = state.lastPressureDeltaHpa;
            this.dissipated = state.dissipated;
        }
    }

    /** Persisted per-wave snapshot. */
    public static final class WaveSnapshot {

        public final long id;
        public final PressureKind kind;
        public final double strength01;
        public final double occlusion01;
        public final CycloneStage stage;
        public final double ageSeconds;
        public final double frontStrength01;
        public final double thermalAdvection01;
        public final double frontogenesis01;
        public final double thermalWindMps;
        public final double jetCoupling01;
        public final double baroclinicPotential01;
        public final double lastPressureTendencyHpa;
        public final double lastPressureDeltaHpa;
        public final boolean dissipated;

        public WaveSnapshot(long id, PressureKind kind, double strength01, double occlusion01, CycloneStage stage,
            double ageSeconds, double frontStrength01, double thermalAdvection01, double frontogenesis01,
            double thermalWindMps, double jetCoupling01, double baroclinicPotential01, double lastPressureTendencyHpa,
            double lastPressureDeltaHpa, boolean dissipated) {
            this.id = id;
            this.kind = kind;
            this.strength01 = strength01;
            this.occlusion01 = occlusion01;
            this.stage = stage;
            this.ageSeconds = ageSeconds;
            this.frontStrength01 = frontStrength01;
            this.thermalAdvection01 = thermalAdvection01;
            this.frontogenesis01 = frontogenesis01;
            this.thermalWindMps = thermalWindMps;
            this.jetCoupling01 = jetCoupling01;
            this.baroclinicPotential01 = baroclinicPotential01;
            this.lastPressureTendencyHpa = lastPressureTendencyHpa;
            this.lastPressureDeltaHpa = lastPressureDeltaHpa;
            this.dissipated = dissipated;
        }
    }

    /** Persisted model-wide snapshot, attached optionally to the atmospheric snapshot/NBT. */
    public static final class Snapshot {

        public final List<WaveSnapshot> waves;
        public final long stepCount;
        public final int coupledSystemCount;
        public final int occludedSystemCount;
        public final int dissipatedSystemCount;
        public final double totalAbsolutePressureChangeHpa;
        public final double maxWaveStrength01;
        public final double lastStepMaxThermalAdvection01;
        public final double lastStepMaxFrontogenesis01;
        public final double lastStepMaxThermalWindMps;

        public Snapshot(List<WaveSnapshot> waves, long stepCount, int coupledSystemCount, int occludedSystemCount,
            int dissipatedSystemCount, double totalAbsolutePressureChangeHpa, double maxWaveStrength01,
            double lastStepMaxThermalAdvection01, double lastStepMaxFrontogenesis01, double lastStepMaxThermalWindMps) {
            this.waves = waves == null ? Collections.<WaveSnapshot>emptyList()
                : Collections.unmodifiableList(new ArrayList<WaveSnapshot>(waves));
            this.stepCount = stepCount;
            this.coupledSystemCount = coupledSystemCount;
            this.occludedSystemCount = occludedSystemCount;
            this.dissipatedSystemCount = dissipatedSystemCount;
            this.totalAbsolutePressureChangeHpa = totalAbsolutePressureChangeHpa;
            this.maxWaveStrength01 = maxWaveStrength01;
            this.lastStepMaxThermalAdvection01 = lastStepMaxThermalAdvection01;
            this.lastStepMaxFrontogenesis01 = lastStepMaxFrontogenesis01;
            this.lastStepMaxThermalWindMps = lastStepMaxThermalWindMps;
        }
    }
}
