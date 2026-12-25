package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class TornadoTest {

    private static final double EPS = 1.0E-9D;

    private static Tornado.Input.Builder active(double forcing) {
        return Tornado.Input.builder()
            .parentAvailable(true)
            .parentSimulated(true)
            .parentMode(StormMode.SUPERCELL)
            .kinematicsAvailable(true)
            .supercellDynamicsEnabled(true)
            .tornadoesEnabled(true)
            .forcing01(forcing)
            .mesocycloneRadiusMeters(400.0D)
            .parentTiltX(20.0D)
            .parentTiltZ(0.0D)
            .parentX(0.0D)
            .parentZ(0.0D)
            .parentVx(1.0D)
            .parentVz(0.0D)
            .orientationRadians(0.0D)
            .moverHand(MoverHand.RIGHT)
            .hookEcho01(0.6D)
            .occlusion01(0.2D)
            .rfdNotch01(0.4D)
            .inflow01(0.6D)
            .stormRadiusMeters(800.0D)
            .parentStage(LifecycleStage.MATURE)
            .moisture01(0.8D);
    }

    private static void advance(Tornado tornado, double dt, double seconds, Tornado.Input input) {
        int steps = (int) Math.round(seconds / dt);
        for (int i = 0; i < steps; i++) {
            tornado.update(dt, input);
        }
    }

    private static void advanceActive(Tornado tornado, double dt, double seconds, double forcing) {
        advance(tornado, dt, seconds, active(forcing).build());
    }

    private static void advanceToMature(Tornado tornado, double dt, double forcing) {
        Tornado.Input input = active(forcing).build();
        for (int i = 0; i < 400 && tornado.stage() != TornadoStage.MATURE; i++) {
            tornado.update(dt, input);
        }
        assertEquals(TornadoStage.MATURE, tornado.stage());
    }

    @Test
    public void lifecycleTransitionsInOrderWithRequiredDwell() {
        Tornado tornado = new Tornado(1L, 10L, 0.0D, 0.0D);
        assertEquals(TornadoStage.NASCENT, tornado.stage());
        assertTrue(tornado.simulated());
        assertFalse(tornado.finished());

        List<TornadoStage> transitions = new ArrayList<TornadoStage>();
        List<Double> times = new ArrayList<Double>();
        List<Double> strengths = new ArrayList<Double>();
        TornadoStage previous = tornado.stage();
        double dt = 0.5D;
        Tornado.Input input = active(0.9D).build();
        for (int i = 0; i < 300; i++) {
            tornado.update(dt, input);
            if (tornado.stage() != previous) {
                transitions.add(tornado.stage());
                times.add(tornado.ageSeconds());
                strengths.add(tornado.strength());
                previous = tornado.stage();
            }
        }

        assertEquals(2, transitions.size());
        assertEquals(TornadoStage.ORGANIZING, transitions.get(0));
        assertEquals(TornadoStage.MATURE, transitions.get(1));
        assertEquals(2, tornado.transitionCount());
        assertEquals(TornadoStage.MATURE, tornado.stage());
        assertTrue(times.get(0) >= Tornado.NASCENT_DWELL - EPS);
        assertTrue(strengths.get(0) >= Tornado.NASCENT_MIN_STRENGTH - EPS);
        assertTrue(times.get(1) - times.get(0) >= Tornado.ORGANIZING_DWELL - EPS);
        assertTrue(strengths.get(1) >= Tornado.MATURE_MIN_STRENGTH - EPS);
        assertTrue(tornado.stageSeconds() < 120.0D);
    }

    @Test
    public void hysteresisPreventsPrematureForwardTransitionAndDecay() {
        Tornado nascent = new Tornado(1L, 10L, 0.0D, 0.0D);
        // Between decay (0.24) and maintain (0.42): no forward progress, no decay dwell.
        advanceActive(nascent, 0.5D, 25.0D, 0.35D);
        assertEquals(TornadoStage.NASCENT, nascent.stage());
        assertEquals(0.0D, nascent.conditionSeconds(), 0.0D);
        assertEquals(0, nascent.transitionCount());

        // Rising into the maintain band unlocks the dwell already accumulated once strength reaches 0.20.
        advanceActive(nascent, 0.5D, 2.0D, 0.9D);
        assertEquals(TornadoStage.ORGANIZING, nascent.stage());
        assertEquals(1, nascent.transitionCount());

        Tornado mature = new Tornado(2L, 11L, 0.0D, 0.0D);
        advanceToMature(mature, 0.5D, 0.9D);
        double matureWeak = 0.30D;
        advanceActive(mature, 0.5D, 30.0D, matureWeak);
        assertEquals(TornadoStage.MATURE, mature.stage());
        assertEquals(0.0D, mature.conditionSeconds(), 0.0D);

        // Below decay threshold: dwell accumulates and transitions at 20 s for a mature tornado.
        advanceActive(mature, 0.5D, 19.5D, 0.10D);
        assertEquals(TornadoStage.MATURE, mature.stage());
        advanceActive(mature, 0.5D, 0.5D, 0.10D);
        assertEquals(TornadoStage.DECAYING, mature.stage());
    }

    @Test
    public void nascentAbortDwellIsFifteenSeconds() {
        Tornado tornado = new Tornado(1L, 10L, 0.0D, 0.0D);
        advanceActive(tornado, 0.5D, 5.0D, 0.9D);
        Tornado.Input lost = active(0.9D).parentAvailable(false)
            .build();
        advance(tornado, 0.5D, 14.5D, lost);
        assertEquals(TornadoStage.NASCENT, tornado.stage());
        advance(tornado, 0.5D, 0.5D, lost);
        assertEquals(TornadoStage.DECAYING, tornado.stage());
    }

    @Test
    public void decayingCanRecoverAfterTwentySecondsOfMaintainForcing() {
        Tornado tornado = new Tornado(1L, 10L, 0.0D, 0.0D);
        advanceToMature(tornado, 0.5D, 0.9D);
        // Build a strong mature vortex so the 20 s recovery window can elapse above the rope threshold.
        advanceActive(tornado, 0.5D, 300.0D, 0.9D);

        // Force a mature decay with forcing below the decay threshold.
        advanceActive(tornado, 0.5D, 20.0D, 0.20D);
        assertEquals(TornadoStage.DECAYING, tornado.stage());
        assertTrue(tornado.strength() > Tornado.ROPE_START_STRENGTH);

        // Below-maintain forcing does not accumulate recovery time; maintain forcing then needs 20 continuous s.
        advanceActive(tornado, 0.5D, 1.0D, 0.30D);
        assertEquals(TornadoStage.DECAYING, tornado.stage());
        advanceActive(tornado, 0.5D, 19.0D, 0.90D);
        assertEquals(TornadoStage.DECAYING, tornado.stage());
        advanceActive(tornado, 0.5D, 1.0D, 0.90D);
        assertEquals(TornadoStage.ORGANIZING, tornado.stage());
        assertEquals("recovered-organizing", tornado.lastReason());
    }

    @Test
    public void parentLossDecaysMatureThenRopesOutAndStopsMotion() {
        Tornado tornado = new Tornado(1L, 10L, 0.0D, 0.0D);
        advanceToMature(tornado, 0.5D, 0.9D);
        advanceActive(tornado, 0.5D, 10.0D, 0.9D);
        double speedBeforeLoss = Math.hypot(tornado.vxBlocksPerSecond(), tornado.vzBlocksPerSecond());
        assertTrue(speedBeforeLoss > 0.0D);

        Tornado.Input lost = active(0.9D).parentAvailable(false)
            .build();
        advance(tornado, 0.5D, 19.5D, lost);
        assertEquals(TornadoStage.MATURE, tornado.stage());
        advance(tornado, 0.5D, 0.5D, lost);
        assertEquals(TornadoStage.DECAYING, tornado.stage());
        assertTrue(Math.hypot(tornado.vxBlocksPerSecond(), tornado.vzBlocksPerSecond()) < speedBeforeLoss);

        advance(tornado, 0.5D, 20.0D, lost);
        assertEquals(TornadoStage.ROPE_OUT, tornado.stage());
        assertEquals("to-rope-out-parent-lost", tornado.lastReason());
        assertTrue(tornado.strength() < 0.65D);
    }

    @Test
    public void ropeOutFinishesAtMinimumStrengthDurationOrRopeMaximum() {
        // Low forcing from birth: abort at 15 s, rope at 15 s, finish at 20 s when strength <= 0.05.
        Tornado quick = new Tornado(1L, 10L, 0.0D, 0.0D);
        advanceActive(quick, 0.5D, 15.0D, 0.10D);
        assertEquals(TornadoStage.DECAYING, quick.stage());
        advanceActive(quick, 0.5D, 15.0D, 0.10D);
        assertEquals(TornadoStage.ROPE_OUT, quick.stage());
        assertTrue(quick.strength() <= Tornado.ROPE_START_STRENGTH);
        advanceActive(quick, 0.5D, 20.0D, 0.10D);
        assertTrue(quick.finished());
        assertEquals("rope-out", quick.finishReason());
        assertFalse(quick.simulated());
        assertEquals(Tornado.ROPE_MIN, quick.stageSeconds(), EPS);

        // Healthy vortex lost at parent: decays, ropes at 40 s, then ends by ROPE_MAX (45 s).
        Tornado slow = new Tornado(2L, 11L, 0.0D, 0.0D);
        advanceToMature(slow, 0.5D, 0.9D);
        advanceActive(slow, 0.5D, 10.0D, 0.9D);
        Tornado.Input lost = active(0.9D).parentAvailable(false)
            .build();
        advance(slow, 0.5D, 40.0D, lost);
        assertEquals(TornadoStage.ROPE_OUT, slow.stage());
        advance(slow, 0.5D, 45.0D, lost);
        assertTrue(slow.finished());
        assertEquals("rope-out", slow.finishReason());
        assertEquals(Tornado.ROPE_MAX, slow.stageSeconds(), EPS);

        double frozenAge = slow.ageSeconds();
        double frozenX = slow.x();
        slow.update(1.0D, lost);
        assertEquals(frozenAge, slow.ageSeconds(), 0.0D);
        assertEquals(frozenX, slow.x(), 0.0D);
    }

    @Test
    public void decayingMaxDurationForcesRopeOut() {
        Tornado seeded = new Tornado(1L, 10L, 0.0D, 0.0D);
        advanceActive(seeded, 0.5D, 5.0D, 0.9D);
        Tornado.Snapshot base = seeded.snapshot();
        Tornado.Snapshot decaying = withStage(base, TornadoStage.DECAYING, 59.5D, 0.9D, 0.0D, 0.0D);
        Tornado tornado = Tornado.fromSnapshot(decaying);
        tornado.update(0.5D, active(0.9D).build());
        assertEquals(TornadoStage.ROPE_OUT, tornado.stage());
        assertEquals("to-rope-out-max", tornado.lastReason());
        assertEquals(1, tornado.transitionCount());
    }

    @Test
    public void hardMaxLifetimeAndEndNowFinishTornado() {
        SimulationConfig config = SimulationConfig.builder()
            .tornadoMaxLifetimeSeconds(100.0D)
            .build();
        Tornado tornado = new Tornado(1L, 10L, 0.0D, 0.0D, config);
        Tornado.Input input = Tornado.Input.builder(config)
            .parentAvailable(true)
            .parentSimulated(true)
            .parentMode(StormMode.SUPERCELL)
            .kinematicsAvailable(true)
            .forcing01(0.9D)
            .mesocycloneRadiusMeters(400.0D)
            .parentVx(1.0D)
            .moverHand(MoverHand.RIGHT)
            .hookEcho01(0.6D)
            .occlusion01(0.2D)
            .rfdNotch01(0.4D)
            .inflow01(0.6D)
            .stormRadiusMeters(800.0D)
            .moisture01(0.8D)
            .build();
        advance(tornado, 0.5D, 99.5D, input);
        assertFalse(tornado.finished());
        advance(tornado, 0.5D, 0.5D, input);
        assertTrue(tornado.finished());
        assertEquals("max-lifetime", tornado.finishReason());
        assertFalse(tornado.simulated());
        assertTrue(tornado.ageSeconds() >= 100.0D - EPS);

        Tornado.Snapshot finishedSnapshot = tornado.snapshot();
        Tornado restored = Tornado.fromSnapshot(finishedSnapshot);
        assertTrue(restored.finished());
        assertEquals("max-lifetime", restored.finishReason());
        assertSnapshotEquals(finishedSnapshot, restored.snapshot());

        Tornado manual = new Tornado(2L, 11L, 0.0D, 0.0D);
        manual.endNow();
        assertTrue(manual.finished());
        assertEquals("ended", manual.finishReason());
        assertFalse(manual.simulated());
        double age = manual.ageSeconds();
        manual.update(1.0D, active(0.9D).build());
        assertEquals(age, manual.ageSeconds(), 0.0D);

        Tornado custom = new Tornado(3L, 12L, 0.0D, 0.0D);
        custom.endNow("merged");
        assertEquals("merged", custom.finishReason());
    }

    @Test
    public void nonFiniteAndExtremeInputsStayBoundedAndFinite() {
        Tornado tornado = new Tornado(1L, 10L, Double.NaN, Double.POSITIVE_INFINITY, Double.NaN);
        assertEquals(0.0D, tornado.x(), 0.0D);
        assertEquals(0.0D, tornado.z(), 0.0D);
        assertEquals(Tornado.DEFAULT_MAX_LIFETIME_SECONDS, tornado.maxLifetimeSeconds(), 0.0D);

        Tornado.Input extreme = Tornado.Input.builder()
            .parentAvailable(true)
            .parentSimulated(true)
            .parentMode(StormMode.SUPERCELL)
            .kinematicsAvailable(true)
            .supercellDynamicsEnabled(true)
            .tornadoesEnabled(true)
            .forcing01(Double.NaN)
            .mesocycloneRadiusMeters(Double.POSITIVE_INFINITY)
            .parentTiltX(Double.NaN)
            .parentTiltZ(Double.NEGATIVE_INFINITY)
            .parentX(Double.NaN)
            .parentZ(Double.POSITIVE_INFINITY)
            .parentVx(Double.NaN)
            .parentVz(Double.POSITIVE_INFINITY)
            .orientationRadians(Double.NaN)
            .moverHand(null)
            .hookEcho01(Double.NaN)
            .occlusion01(Double.POSITIVE_INFINITY)
            .rfdNotch01(Double.NEGATIVE_INFINITY)
            .inflow01(Double.NaN)
            .stormRadiusMeters(Double.NaN)
            .parentStage(null)
            .moisture01(Double.NaN)
            .kinematics(null)
            .maintainForcingThreshold(Double.NaN)
            .decayForcingThreshold(Double.POSITIVE_INFINITY)
            .maxSpeedBlocksPerSecond(Double.POSITIVE_INFINITY)
            .maxRadiusMeters(Double.NaN)
            .maxLifetimeSeconds(Double.NaN)
            .build();
        tornado.update(1.0D, extreme);
        assertBounds(tornado, 4.0D);

        // Invalid timesteps and null inputs are ignored without changing state.
        double age = tornado.ageSeconds();
        tornado.update(Double.NaN, extreme);
        tornado.update(-1.0D, extreme);
        tornado.update(0.0D, extreme);
        tornado.update(1.0D, null);
        assertEquals(age, tornado.ageSeconds(), 0.0D);

        Tornado big = new Tornado(2L, 11L, 0.0D, 0.0D);
        Tornado.Input huge = active(1.0E9D).mesocycloneRadiusMeters(1.0E12D)
            .parentTiltX(1.0E9D)
            .parentTiltZ(-1.0E9D)
            .stormRadiusMeters(1.0E12D)
            .moisture01(1.0E9D)
            .occlusion01(1.0E9D)
            .rfdNotch01(1.0E9D)
            .inflow01(1.0E9D)
            .maxSpeedBlocksPerSecond(1.0E9D)
            .maxRadiusMeters(120.0D)
            .maxLifetimeSeconds(1200.0D)
            .build();
        for (int i = 0; i < 200; i++) {
            big.update(0.5D, huge);
            assertBounds(big, 120.0D);
        }
        assertTrue(big.strength() <= 1.0D + EPS);
        assertTrue(big.radiusMeters() >= 4.0D - EPS && big.radiusMeters() <= 120.0D + EPS);
        assertTrue(big.heightMeters() >= 4.0D - EPS && big.heightMeters() <= 160.0D + EPS);
        assertTrue(Math.hypot(big.tiltX(), big.tiltZ()) <= 90.0D + EPS);
        assertTrue(big.windMps() >= 0.0D && big.peakWindMps() >= big.windMps());
    }

    @Test
    public void targetsScaleMonotonicallyAndRespectBounds() {
        double[] forcings = new double[] { 0.50D, 0.70D, 0.90D };
        double previousStrength = -1.0D;
        double previousRadius = -1.0D;
        double previousHeight = -1.0D;
        double previousCondensation = -1.0D;
        double previousWind = -1.0D;
        int previousEfOrdinal = -1;
        Tornado last = null;
        for (int i = 0; i < forcings.length; i++) {
            Tornado tornado = new Tornado(1L + i, 10L, 0.0D, 0.0D);
            Tornado.Input input = active(forcings[i]).build();
            advance(tornado, 0.5D, 300.0D, input);
            assertTrue(
                tornado.stage() == TornadoStage.NASCENT || tornado.stage() == TornadoStage.ORGANIZING
                    || tornado.stage() == TornadoStage.MATURE);
            assertBounds(tornado, 120.0D);
            assertTrue(tornado.strength() > previousStrength);
            assertTrue(tornado.radiusMeters() > previousRadius);
            assertTrue(tornado.heightMeters() > previousHeight);
            assertTrue(tornado.condensation01() > previousCondensation);
            assertTrue(tornado.windMps() > previousWind);
            assertTrue(
                tornado.intensity()
                    .ordinal() >= previousEfOrdinal);
            assertEquals(TornadoIntensity.fromPeakWindMps(tornado.peakWindMps()), tornado.intensity());
            assertEquals(TornadoIntensity.fromPeakWindMps(tornado.windMps()), tornado.currentIntensity());
            previousStrength = tornado.strength();
            previousRadius = tornado.radiusMeters();
            previousHeight = tornado.heightMeters();
            previousCondensation = tornado.condensation01();
            previousWind = tornado.windMps();
            previousEfOrdinal = tornado.intensity()
                .ordinal();
            last = tornado;
        }
        assertTrue(last.peakWindMps() >= last.windMps());

        // Weakening lowers current wind while the lifetime peak and EF proxy never regress.
        double peakBefore = last.peakWindMps();
        TornadoIntensity intensityBefore = last.intensity();
        advanceActive(last, 0.5D, 40.0D, 0.10D);
        assertTrue(last.windMps() < 92.0D);
        assertTrue(last.windMps() < peakBefore);
        assertEquals(peakBefore, last.peakWindMps(), 0.0D);
        assertEquals(intensityBefore, last.intensity());
    }

    @Test
    public void pathAndMotionStayBoundedAndRespectSpeedCap() {
        Tornado tornado = new Tornado(1L, 10L, 0.0D, 0.0D);
        double dt = 0.5D;
        double parentX = 0.0D;
        double parentZ = 0.0D;
        double parentVx = 2.0D;
        double parentVz = 0.5D;
        double maxSpeed = 6.0D;
        double stormRadius = 300.0D;
        double meso = 200.0D;
        double maxTrack = Math.min(0.85D * stormRadius, 1.25D * meso + 40.0D);
        double hardTrack = 1.15D * maxTrack;
        double previousPath = 0.0D;
        double previousPhase = 0.0D;
        for (int i = 0; i < 1000; i++) {
            parentX += parentVx * dt;
            parentZ += parentVz * dt;
            Tornado.Input input = active(0.85D).parentX(parentX)
                .parentZ(parentZ)
                .parentVx(parentVx)
                .parentVz(parentVz)
                .stormRadiusMeters(stormRadius)
                .mesocycloneRadiusMeters(meso)
                .maxSpeedBlocksPerSecond(maxSpeed)
                .build();
            tornado.update(dt, input);
            double speed = Math.hypot(tornado.vxBlocksPerSecond(), tornado.vzBlocksPerSecond());
            assertTrue(speed <= maxSpeed + EPS);
            double offset = Math.hypot(tornado.x() - parentX, tornado.z() - parentZ);
            assertTrue(offset <= hardTrack + 1.0E-6D);
            assertTrue(Double.isFinite(tornado.x()) && Double.isFinite(tornado.z()));
            assertTrue(Double.isFinite(tornado.pathPhase()) && Double.isFinite(tornado.pathDistanceMeters()));
            assertTrue(tornado.pathDistanceMeters() >= previousPath - EPS);
            assertTrue(tornado.pathPhase() >= previousPhase - EPS);
            previousPath = tornado.pathDistanceMeters();
            previousPhase = tornado.pathPhase();
        }
        assertTrue(tornado.pathDistanceMeters() > 0.0D);
        assertTrue(tornado.pathDistanceMeters() <= maxSpeed * 1000.0D * dt + 1.0E-6D);
        assertTrue(tornado.pathPhase() > 0.0D);
    }

    @Test
    public void snapshotRoundTripsAllFieldsAndContinuesIdentically() {
        Tornado tornado = new Tornado(42L, 99L, 10.0D, -5.0D);
        Tornado.Input input = active(0.85D).build();
        advance(tornado, 0.5D, 80.0D, input);
        advance(tornado, 0.5D, 5.0D, active(0.10D).build());
        assertEquals(TornadoStage.MATURE, tornado.stage());

        Tornado.Snapshot snapshot = tornado.snapshot();
        Tornado restored = Tornado.fromSnapshot(snapshot);
        assertSnapshotEquals(snapshot, restored.snapshot());

        Tornado copyA = Tornado.fromSnapshot(snapshot);
        Tornado copyB = Tornado.fromSnapshot(snapshot);
        Tornado.Input follow = active(0.85D).build();
        for (int i = 0; i < 120; i++) {
            copyA.update(0.5D, follow);
            copyB.update(0.5D, follow);
        }
        assertSnapshotEquals(copyA.snapshot(), copyB.snapshot());

        Tornado fresh = Tornado.fromSnapshot(null);
        assertSnapshotEquals(new Tornado().snapshot(), fresh.snapshot());

        Tornado cycle = Tornado.Snapshot.fresh()
            .restore();
        assertSnapshotEquals(Tornado.Snapshot.fresh(), cycle.snapshot());
        assertSnapshotEquals(
            new Tornado().snapshot(),
            Tornado.Snapshot.fresh()
                .toTornado()
                .snapshot());
    }

    @Test
    public void offscreenParentPausesGrowthAndResetClearsState() {
        Tornado tornado = new Tornado(1L, 10L, 0.0D, 0.0D);
        advanceActive(tornado, 0.5D, 10.0D, 0.9D);
        double age = tornado.ageSeconds();
        double x = tornado.x();
        double z = tornado.z();
        double strength = tornado.strength();
        double stageSeconds = tornado.stageSeconds();
        double path = tornado.pathDistanceMeters();
        int transitions = tornado.transitionCount();

        Tornado.Input offscreen = active(0.9D).parentSimulated(false)
            .build();
        tornado.update(2.0D, offscreen);
        assertEquals(2.0D, tornado.offscreenSeconds(), EPS);
        assertFalse(tornado.simulated());
        assertEquals("parent-offscreen", tornado.lastReason());
        assertEquals(age, tornado.ageSeconds(), 0.0D);
        assertEquals(x, tornado.x(), 0.0D);
        assertEquals(z, tornado.z(), 0.0D);
        assertEquals(strength, tornado.strength(), 0.0D);
        assertEquals(stageSeconds, tornado.stageSeconds(), 0.0D);
        assertEquals(path, tornado.pathDistanceMeters(), 0.0D);
        assertEquals(transitions, tornado.transitionCount());

        tornado.update(1.5D, offscreen);
        assertEquals(3.5D, tornado.offscreenSeconds(), EPS);
        assertEquals(age, tornado.ageSeconds(), 0.0D);

        // Returning to the parent's interest clears the marker and resumes growth.
        tornado.update(0.5D, active(0.9D).build());
        assertEquals(0.0D, tornado.offscreenSeconds(), 0.0D);
        assertTrue(tornado.simulated());
        assertEquals(age + 0.5D, tornado.ageSeconds(), EPS);

        tornado.markOffscreen(2.5D);
        assertEquals(2.5D, tornado.offscreenSeconds(), EPS);
        assertFalse(tornado.simulated());
        tornado.markInInterest();
        assertTrue(tornado.simulated());
        tornado.markOffscreen();
        assertEquals(1.0D, tornado.offscreenSeconds(), EPS);

        tornado.reset();
        Tornado fresh = new Tornado();
        assertSnapshotEquals(fresh.snapshot(), tornado.snapshot());
        assertEquals(TornadoStage.NASCENT, tornado.stage());
        assertEquals(0.0D, tornado.ageSeconds(), 0.0D);
        assertEquals(0.0D, tornado.offscreenSeconds(), 0.0D);
        assertTrue(tornado.simulated());
        assertFalse(tornado.finished());
    }

    @Test
    public void deterministicRepeatedSequencesProduceIdenticalState() {
        Tornado first = new Tornado(7L, 8L, 3.0D, 4.0D, 1200.0D);
        Tornado second = new Tornado(7L, 8L, 3.0D, 4.0D, 1200.0D);
        double dt = 0.25D;
        double parentX = 0.0D;
        double parentZ = 0.0D;
        for (int i = 0; i < 400; i++) {
            parentX += 1.5D * dt;
            parentZ += 0.25D * dt;
            double forcing = 0.55D + 0.25D * Math.sin(i * 0.03D);
            double occlusion = 0.2D + 0.1D * Math.sin(i * 0.02D);
            Tornado.Input input = active(forcing).parentX(parentX)
                .parentZ(parentZ)
                .parentVx(1.5D)
                .parentVz(0.25D)
                .occlusion01(occlusion)
                .build();
            first.update(dt, input);
            second.update(dt, input);
        }
        assertEquals(first.transitionCount(), second.transitionCount());
        assertSnapshotEquals(first.snapshot(), second.snapshot());
    }

    @Test
    public void inputFromStormDefaultsAndGettersAreSafe() {
        Tornado.Input defaults = Tornado.Input.builder()
            .build();
        assertFalse(defaults.parentAvailable());
        assertFalse(defaults.parentSimulated());
        assertEquals(StormMode.SINGLE_CELL, defaults.parentMode());
        assertFalse(defaults.kinematicsAvailable());
        assertTrue(defaults.supercellDynamicsEnabled());
        assertTrue(defaults.tornadoesEnabled());
        assertEquals(0.0D, defaults.forcing01(), 0.0D);
        assertEquals(MoverHand.NONE, defaults.moverHand());
        assertEquals(LifecycleStage.FORMING, defaults.parentStage());
        assertEquals(
            SimulationConfig.defaults()
                .tornadoMaintainForcingThreshold(),
            defaults.maintainForcingThreshold(),
            0.0D);
        assertEquals(
            SimulationConfig.defaults()
                .tornadoDecayForcingThreshold(),
            defaults.decayForcingThreshold(),
            0.0D);
        assertEquals(
            SimulationConfig.defaults()
                .tornadoMaxSpeedBlocksPerSecond(),
            defaults.maxSpeedBlocksPerSecond(),
            0.0D);
        assertEquals(
            SimulationConfig.defaults()
                .tornadoMaxRadiusMeters(),
            defaults.maxRadiusMeters(),
            0.0D);
        assertEquals(
            SimulationConfig.defaults()
                .tornadoMaxLifetimeSeconds(),
            defaults.maxLifetimeSeconds(),
            0.0D);

        Tornado.Input nullStorm = Tornado.Input.fromStorm(null, null, null);
        assertFalse(nullStorm.parentAvailable());
        assertFalse(nullStorm.parentSimulated());
        assertEquals(0.0D, nullStorm.forcing01(), 0.0D);

        Tornado.Input built = Tornado.Input.builder(SimulationConfig.defaults())
            .parentAvailable(true)
            .build();
        assertTrue(built.parentAvailable());
        assertTrue(built.supercellDynamicsEnabled());
        assertEquals(
            SimulationConfig.defaults()
                .tornadoMaxLifetimeSeconds(),
            built.maxLifetimeSeconds(),
            0.0D);
    }

    private static Tornado.Snapshot withStage(Tornado.Snapshot base, TornadoStage stage, double stageSeconds,
        double strength, double conditionSeconds, double parentLostSeconds) {
        return new Tornado.Snapshot(
            base.id,
            base.parentStormId,
            base.x,
            base.z,
            base.vxBlocksPerSecond,
            base.vzBlocksPerSecond,
            base.ageSeconds,
            stage,
            stageSeconds,
            conditionSeconds,
            parentLostSeconds,
            strength,
            base.radiusMeters,
            base.heightMeters,
            base.tiltX,
            base.tiltZ,
            base.condensation01,
            base.windMps,
            base.peakWindMps,
            base.forcing01,
            base.pathDistanceMeters,
            base.pathPhase,
            base.transitionCount,
            base.offscreenSeconds,
            base.maxLifetimeSeconds,
            base.lastReason,
            base.finished,
            base.finishReason);
    }

    private static void assertBounds(Tornado tornado, double maxRadius) {
        assertTrue(Double.isFinite(tornado.x()));
        assertTrue(Double.isFinite(tornado.z()));
        assertTrue(Double.isFinite(tornado.vxBlocksPerSecond()));
        assertTrue(Double.isFinite(tornado.vzBlocksPerSecond()));
        assertTrue(Double.isFinite(tornado.ageSeconds()) && tornado.ageSeconds() >= 0.0D);
        assertTrue(Double.isFinite(tornado.stageSeconds()) && tornado.stageSeconds() >= 0.0D);
        assertTrue(Double.isFinite(tornado.conditionSeconds()) && tornado.conditionSeconds() >= 0.0D);
        assertTrue(Double.isFinite(tornado.strength()) && tornado.strength() >= 0.0D && tornado.strength() <= 1.0D);
        assertTrue(
            Double.isFinite(tornado.radiusMeters()) && tornado.radiusMeters() >= 4.0D - EPS
                && tornado.radiusMeters() <= maxRadius + EPS);
        assertTrue(
            Double.isFinite(tornado.heightMeters()) && tornado.heightMeters() >= 4.0D - EPS
                && tornado.heightMeters() <= 160.0D + EPS);
        assertTrue(Double.isFinite(tornado.tiltX()) && Double.isFinite(tornado.tiltZ()));
        assertTrue(Math.hypot(tornado.tiltX(), tornado.tiltZ()) <= 90.0D + EPS);
        assertTrue(
            Double.isFinite(tornado.condensation01()) && tornado.condensation01() >= 0.0D
                && tornado.condensation01() <= 1.0D);
        assertTrue(Double.isFinite(tornado.windMps()) && tornado.windMps() >= 0.0D);
        assertTrue(Double.isFinite(tornado.peakWindMps()) && tornado.peakWindMps() >= tornado.windMps());
        assertTrue(Double.isFinite(tornado.forcing01()) && tornado.forcing01() >= 0.0D && tornado.forcing01() <= 1.0D);
        assertTrue(Double.isFinite(tornado.pathDistanceMeters()) && tornado.pathDistanceMeters() >= 0.0D);
        assertTrue(Double.isFinite(tornado.pathPhase()) && tornado.pathPhase() >= 0.0D);
        assertTrue(tornado.transitionCount() >= 0);
        assertTrue(Double.isFinite(tornado.offscreenSeconds()) && tornado.offscreenSeconds() >= 0.0D);
        assertTrue(Double.isFinite(tornado.maxLifetimeSeconds()) && tornado.maxLifetimeSeconds() > 0.0D);
    }

    private static void assertSnapshotEquals(Tornado.Snapshot expected, Tornado.Snapshot actual) {
        assertEquals(expected.id, actual.id);
        assertEquals(expected.parentStormId, actual.parentStormId);
        assertEquals(expected.x, actual.x, 0.0D);
        assertEquals(expected.z, actual.z, 0.0D);
        assertEquals(expected.vxBlocksPerSecond, actual.vxBlocksPerSecond, 0.0D);
        assertEquals(expected.vzBlocksPerSecond, actual.vzBlocksPerSecond, 0.0D);
        assertEquals(expected.ageSeconds, actual.ageSeconds, 0.0D);
        assertEquals(expected.stage, actual.stage);
        assertEquals(expected.stageSeconds, actual.stageSeconds, 0.0D);
        assertEquals(expected.conditionSeconds, actual.conditionSeconds, 0.0D);
        assertEquals(expected.parentLostSeconds, actual.parentLostSeconds, 0.0D);
        assertEquals(expected.strength, actual.strength, 0.0D);
        assertEquals(expected.radiusMeters, actual.radiusMeters, 0.0D);
        assertEquals(expected.heightMeters, actual.heightMeters, 0.0D);
        assertEquals(expected.tiltX, actual.tiltX, 0.0D);
        assertEquals(expected.tiltZ, actual.tiltZ, 0.0D);
        assertEquals(expected.condensation01, actual.condensation01, 0.0D);
        assertEquals(expected.windMps, actual.windMps, 0.0D);
        assertEquals(expected.peakWindMps, actual.peakWindMps, 0.0D);
        assertEquals(expected.forcing01, actual.forcing01, 0.0D);
        assertEquals(expected.pathDistanceMeters, actual.pathDistanceMeters, 0.0D);
        assertEquals(expected.pathPhase, actual.pathPhase, 0.0D);
        assertEquals(expected.transitionCount, actual.transitionCount);
        assertEquals(expected.offscreenSeconds, actual.offscreenSeconds, 0.0D);
        assertEquals(expected.maxLifetimeSeconds, actual.maxLifetimeSeconds, 0.0D);
        assertEquals(expected.lastReason, actual.lastReason);
        assertEquals(expected.finished, actual.finished);
        assertEquals(expected.finishReason, actual.finishReason);
    }
}
