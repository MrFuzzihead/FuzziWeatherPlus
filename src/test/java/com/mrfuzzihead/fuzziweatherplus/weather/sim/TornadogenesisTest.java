package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TornadogenesisTest {

    private static final double EPS = 1.0E-9D;

    @Test
    public void tornadoStageOrdinalsSanitizeOutOfRange() {
        assertEquals(TornadoStage.NASCENT, TornadoStage.sanitizeOrdinal(-1));
        assertEquals(TornadoStage.NASCENT, TornadoStage.sanitizeOrdinal(99));
        for (TornadoStage stage : TornadoStage.values()) {
            assertEquals(stage, TornadoStage.fromOrdinal(stage.ordinal()));
        }
        assertEquals(TornadoStage.MATURE, TornadoStage.sanitizeOrdinal(TornadoStage.MATURE.ordinal()));
        assertEquals(TornadoStage.ROPE_OUT, TornadoStage.fromOrdinal(TornadoStage.ROPE_OUT.ordinal()));
    }

    @Test
    public void freshStateIsIdleAndResetClearsEverything() {
        Tornadogenesis genesis = new Tornadogenesis();
        assertFresh(genesis);
        assertTrue(genesis.canSpawn());
        assertTrue(genesis.canSpawn(1));

        Tornadogenesis restored = Tornadogenesis.fromSnapshot(null);
        assertFresh(restored);
        Tornadogenesis rebuilt = Tornadogenesis.Snapshot.fresh()
            .restore();
        assertFresh(rebuilt);
        assertFresh(
            Tornadogenesis.Snapshot.fresh()
                .toGenesis());

        genesis.update(30.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        genesis.update(30.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertTrue(genesis.pendingRequest());
        assertTrue(genesis.commit());
        assertEquals(1, genesis.spawnedCount());
        genesis.reset();
        assertFresh(genesis);
    }

    @Test
    public void dwellAccumulatesAtGenesisHoldsInBandAndResetsBelowMaintain() {
        Tornadogenesis genesis = new Tornadogenesis();

        Tornadogenesis.Decision d1 = genesis.update(20.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertFalse(d1.requestSpawn);
        assertEquals(20.0D, d1.dwellSeconds, EPS);
        assertEquals("dwelling", d1.reason);

        Tornadogenesis.Decision d2 = genesis.update(30.0D, input(true, forcing(0.60D), 60.0D, 180.0D, 3));
        assertFalse(d2.requestSpawn);
        assertEquals(50.0D, d2.dwellSeconds, EPS);

        // Between maintain (0.42) and genesis (0.58): hold the accumulated dwell.
        Tornadogenesis.Decision hold = genesis.update(30.0D, input(true, forcing(0.50D), 60.0D, 180.0D, 3));
        assertFalse(hold.requestSpawn);
        assertEquals(50.0D, hold.dwellSeconds, EPS);
        assertEquals("holding", hold.reason);
        assertFalse(genesis.pendingRequest());

        Tornadogenesis.Decision d3 = genesis.update(5.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertFalse(d3.requestSpawn);
        assertEquals(55.0D, d3.dwellSeconds, EPS);

        Tornadogenesis.Decision reset = genesis.update(1.0D, input(true, forcing(0.419D), 60.0D, 180.0D, 3));
        assertFalse(reset.requestSpawn);
        assertEquals("forcing-below-maintain", reset.reason);
        assertEquals(0.0D, reset.dwellSeconds, EPS);
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);
    }

    @Test
    public void requestRaisesAtDwellThresholdAndLatchesUntilResolved() {
        Tornadogenesis genesis = new Tornadogenesis();
        Tornadogenesis.Decision first = genesis.update(30.0D, input(true, forcing(0.58D), 60.0D, 180.0D, 3));
        assertFalse(first.requestSpawn);
        assertEquals(30.0D, first.dwellSeconds, EPS);

        Tornadogenesis.Decision second = genesis.update(29.0D, input(true, forcing(0.58D), 60.0D, 180.0D, 3));
        assertFalse(second.requestSpawn);
        assertEquals(59.0D, second.dwellSeconds, EPS);

        Tornadogenesis.Decision request = genesis.update(1.0D, input(true, forcing(0.58D), 60.0D, 180.0D, 3));
        assertTrue(request.requestSpawn);
        assertTrue(request.requested());
        assertTrue(request.shouldSpawn());
        assertTrue(request.pending);
        assertEquals("spawn-requested", request.reason);
        assertTrue(genesis.pendingRequest());
        assertTrue(genesis.pending());
        assertFalse(genesis.canSpawn());

        Tornadogenesis.Decision latched = genesis.update(10.0D, input(true, forcing(0.58D), 60.0D, 180.0D, 3));
        assertFalse(latched.requestSpawn);
        assertTrue(latched.pending);
        assertEquals("pending", latched.reason);
        assertEquals(70.0D, latched.dwellSeconds, EPS);

        assertTrue(genesis.commit());
        assertEquals(1, genesis.spawnedCount());
        assertEquals(180.0D, genesis.cooldownSeconds(), EPS);
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);
        assertFalse(genesis.pendingRequest());
        assertFalse(genesis.commit());
        assertEquals(1, genesis.spawnedCount());
    }

    @Test
    public void cooldownTicksDownBlocksRequestsAndDenyAppliesCooldown() {
        Tornadogenesis genesis = new Tornadogenesis();
        genesis.update(60.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertTrue(genesis.pendingRequest());
        assertTrue(genesis.commit());
        assertEquals(180.0D, genesis.cooldownSeconds(), EPS);

        Tornadogenesis.Decision cooling = genesis.update(30.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertEquals(150.0D, cooling.cooldownSeconds, EPS);
        assertEquals(30.0D, cooling.dwellSeconds, EPS);

        Tornadogenesis.Decision blocked = genesis.update(30.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertFalse(blocked.requestSpawn);
        assertEquals("cooldown-active", blocked.reason);
        assertEquals(120.0D, blocked.cooldownSeconds, EPS);
        assertEquals(60.0D, blocked.dwellSeconds, EPS);
        assertFalse(genesis.pendingRequest());

        Tornadogenesis.Decision ready = genesis.update(120.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertTrue(ready.requestSpawn);
        assertEquals(0.0D, ready.cooldownSeconds, EPS);

        genesis.deny();
        assertEquals(180.0D, genesis.cooldownSeconds(), EPS);
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);
        assertFalse(genesis.pendingRequest());
        assertFalse(genesis.commit());
        assertEquals(1, genesis.spawnedCount());

        // Deny also applies the cooldown to a fresh request without a prior commit.
        Tornadogenesis fresh = new Tornadogenesis();
        fresh.update(60.0D, input(true, forcing(0.70D), 60.0D, 90.0D, 3));
        assertTrue(fresh.pendingRequest());
        fresh.deny();
        assertEquals(90.0D, fresh.cooldownSeconds(), EPS);
        assertEquals(0, fresh.spawnedCount());
    }

    @Test
    public void perStormCapBlocksFurtherRequests() {
        Tornadogenesis genesis = new Tornadogenesis();
        genesis.update(60.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 1));
        assertTrue(genesis.commit());
        assertEquals(1, genesis.spawnedCount());

        Tornadogenesis.Decision capped = genesis.update(180.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 1));
        assertFalse(capped.requestSpawn);
        assertEquals("spawn-cap", capped.reason);
        assertEquals(0.0D, capped.cooldownSeconds, EPS);
        assertEquals(1, capped.spawnedCount);
        assertFalse(capped.pending);
        assertFalse(genesis.pendingRequest());
        assertTrue(genesis.canSpawn());
        assertFalse(genesis.canSpawn(1));

        // Max zero never permits a request.
        Tornadogenesis zeroCap = new Tornadogenesis();
        Tornadogenesis.Decision denied = zeroCap.update(60.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 0));
        assertFalse(denied.requestSpawn);
        assertEquals("spawn-cap", denied.reason);
    }

    @Test
    public void disabledFailedGatesAndLowForcingResetDwell() {
        Tornadogenesis genesis = new Tornadogenesis();
        genesis.update(40.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertEquals(40.0D, genesis.dwellSeconds(), EPS);

        Tornadogenesis.Decision disabled = genesis.update(1.0D, input(false, forcing(0.70D), 60.0D, 180.0D, 3));
        assertFalse(disabled.requestSpawn);
        assertEquals("tornadoes-disabled", disabled.reason);
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);

        genesis.update(40.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        Tornadogenesis.Decision failedGates = genesis.update(
            1.0D,
            input(
                true,
                new TornadoForcing.Result(
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    0,
                    1,
                    0.65D,
                    0.45D,
                    0.70D,
                    false,
                    "mesocyclone-not-mature-or-occluding"),
                60.0D,
                180.0D,
                3));
        assertFalse(failedGates.requestSpawn);
        assertEquals("mesocyclone-not-mature-or-occluding", failedGates.reason);
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);

        genesis.update(40.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        Tornadogenesis.Decision nullForcing = genesis.update(1.0D, input(true, null, 60.0D, 180.0D, 3));
        assertFalse(nullForcing.requestSpawn);
        assertEquals("no-forcing", nullForcing.reason);
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);
    }

    @Test
    public void latchedPendingIsClearedWhenGatesFailBelowMaintainOrDisabled() {
        Tornadogenesis genesis = new Tornadogenesis();
        genesis.update(60.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertTrue(genesis.pendingRequest());

        Tornadogenesis.Decision failedGates = genesis.update(
            1.0D,
            input(
                true,
                new TornadoForcing.Result(0, 0, 0, 0, 0, 0, 0, 1, 0.65D, 0.45D, 0.70D, false, "gates-failed"),
                60.0D,
                180.0D,
                3));
        assertFalse(failedGates.requestSpawn);
        assertFalse(failedGates.pending);
        assertFalse(genesis.pendingRequest());
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);

        genesis.update(60.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertTrue(genesis.pendingRequest());
        Tornadogenesis.Decision belowMaintain = genesis.update(1.0D, input(true, forcing(0.419D), 60.0D, 180.0D, 3));
        assertFalse(belowMaintain.requestSpawn);
        assertFalse(belowMaintain.pending);
        assertFalse(genesis.pendingRequest());
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);

        genesis.update(60.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertTrue(genesis.pendingRequest());
        Tornadogenesis.Decision disabled = genesis.update(1.0D, input(false, forcing(0.70D), 60.0D, 180.0D, 3));
        assertFalse(disabled.requestSpawn);
        assertFalse(disabled.pending);
        assertFalse(genesis.pendingRequest());
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);

        genesis.update(60.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertTrue(genesis.pendingRequest());
        Tornadogenesis.Decision noForcing = genesis.update(1.0D, input(true, null, 60.0D, 180.0D, 3));
        assertFalse(noForcing.requestSpawn);
        assertFalse(noForcing.pending);
        assertFalse(genesis.pendingRequest());
    }

    @Test
    public void recordForcedSpawnIncrementsCountResetsPendingAndCooldownWithoutPriorRequest() {
        Tornadogenesis genesis = new Tornadogenesis();
        assertFalse(genesis.pendingRequest());
        assertTrue(genesis.recordForcedSpawn(90.0D));
        assertEquals(1, genesis.spawnedCount());
        assertEquals(90.0D, genesis.cooldownSeconds(), EPS);
        assertEquals(90.0D, genesis.configuredCooldownSeconds(), EPS);
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);
        assertFalse(genesis.pendingRequest());

        genesis.update(90.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertTrue(genesis.pendingRequest());
        assertTrue(genesis.recordForcedSpawn(-5.0D));
        assertEquals(2, genesis.spawnedCount());
        assertEquals(0.0D, genesis.cooldownSeconds(), EPS);
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);
        assertFalse(genesis.pendingRequest());

        assertTrue(genesis.recordForcedSpawn(Double.NaN));
        assertEquals(3, genesis.spawnedCount());
        assertEquals(0.0D, genesis.cooldownSeconds(), EPS);

        Tornadogenesis saturated = Tornadogenesis
            .fromSnapshot(new Tornadogenesis.Snapshot(10.0D, 0.0D, Integer.MAX_VALUE, true, 180.0D));
        assertTrue(saturated.recordForcedSpawn(45.0D));
        assertEquals(Integer.MAX_VALUE, saturated.spawnedCount());
        assertEquals(45.0D, saturated.cooldownSeconds(), EPS);
        assertFalse(saturated.pendingRequest());
    }

    @Test
    public void tornadoEndedAndCanSpawnFollowCooldown() {
        Tornadogenesis genesis = new Tornadogenesis();
        assertTrue(genesis.canSpawn());
        assertTrue(genesis.canSpawn(3));

        genesis.update(60.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertTrue(genesis.pendingRequest());
        assertFalse(genesis.canSpawn());

        genesis.deny();
        assertEquals(180.0D, genesis.cooldownSeconds(), EPS);
        assertFalse(genesis.canSpawn());

        // Cooldown still ticks while tornadoes are disabled.
        genesis.update(100.0D, input(false, forcing(0.70D), 60.0D, 180.0D, 3));
        assertEquals(80.0D, genesis.cooldownSeconds(), EPS);
        assertFalse(genesis.canSpawn());

        genesis.onTornadoEnded(45.0D);
        assertEquals(45.0D, genesis.cooldownSeconds(), EPS);
        genesis.onTornadoEnded(Double.NaN);
        assertEquals(0.0D, genesis.cooldownSeconds(), EPS);
        genesis.onTornadoEnded(-10.0D);
        assertEquals(0.0D, genesis.cooldownSeconds(), EPS);
        assertTrue(genesis.canSpawn());
        assertTrue(genesis.canSpawn(3));
    }

    @Test
    public void invalidStepOrNullInputLeavesStateUntouched() {
        Tornadogenesis genesis = new Tornadogenesis();
        genesis.update(25.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));

        Tornadogenesis.Decision zero = genesis.update(0.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertEquals("invalid-step", zero.reason);
        assertEquals(25.0D, genesis.dwellSeconds(), EPS);

        Tornadogenesis.Decision negative = genesis.update(-5.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertEquals("invalid-step", negative.reason);
        assertEquals(25.0D, genesis.dwellSeconds(), EPS);

        Tornadogenesis.Decision nan = genesis.update(Double.NaN, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertEquals("invalid-step", nan.reason);
        assertEquals(25.0D, genesis.dwellSeconds(), EPS);

        Tornadogenesis.Decision nullInput = genesis.update(1.0D, null);
        assertFalse(nullInput.requestSpawn);
        assertEquals("no-input", nullInput.reason);
        assertEquals(25.0D, genesis.dwellSeconds(), EPS);
    }

    @Test
    public void snapshotRestoresAllFieldsAndConfiguredCooldown() {
        Tornadogenesis genesis = new Tornadogenesis();
        genesis.update(60.0D, input(true, forcing(0.70D), 60.0D, 180.0D, 3));
        assertTrue(genesis.pendingRequest());
        Tornadogenesis.Snapshot snapshot = genesis.snapshot();
        assertEquals(60.0D, snapshot.dwellSeconds, EPS);
        assertEquals(0.0D, snapshot.cooldownSeconds, EPS);
        assertEquals(0, snapshot.spawnedCount);
        assertTrue(snapshot.pendingRequest);
        assertEquals(180.0D, snapshot.configuredCooldownSeconds, EPS);

        Tornadogenesis restored = Tornadogenesis.fromSnapshot(snapshot);
        assertEquals(60.0D, restored.dwellSeconds(), EPS);
        assertEquals(0.0D, restored.cooldownSeconds(), EPS);
        assertEquals(0, restored.spawnedCount());
        assertTrue(restored.pendingRequest());
        assertEquals(180.0D, restored.configuredCooldownSeconds(), EPS);
        assertTrue(restored.commit());
        assertEquals(1, restored.spawnedCount());
        assertEquals(180.0D, restored.cooldownSeconds(), EPS);
        assertFalse(restored.pendingRequest());

        Tornadogenesis sanitized = Tornadogenesis
            .fromSnapshot(new Tornadogenesis.Snapshot(Double.NaN, -5.0D, -2, false, Double.POSITIVE_INFINITY));
        assertEquals(0.0D, sanitized.dwellSeconds(), EPS);
        assertEquals(0.0D, sanitized.cooldownSeconds(), EPS);
        assertEquals(0, sanitized.spawnedCount());
        assertEquals(0.0D, sanitized.configuredCooldownSeconds(), EPS);
    }

    @Test
    public void mergeTakesConservativeStateAndSplitChildStartsFreshWithParentCooldown() {
        Tornadogenesis a = Tornadogenesis.fromSnapshot(new Tornadogenesis.Snapshot(30.0D, 50.0D, 1, false, 180.0D));
        Tornadogenesis b = Tornadogenesis.fromSnapshot(new Tornadogenesis.Snapshot(60.0D, 20.0D, 2, true, 120.0D));
        a.merge(b);
        assertEquals(60.0D, a.dwellSeconds(), EPS);
        assertEquals(50.0D, a.cooldownSeconds(), EPS);
        assertEquals(2, a.spawnedCount());
        assertTrue(a.pendingRequest());
        assertEquals(180.0D, a.configuredCooldownSeconds(), EPS);
        a.merge(null);
        a.merge(a);
        assertEquals(60.0D, a.dwellSeconds(), EPS);

        Tornadogenesis parent = Tornadogenesis.fromSnapshot(new Tornadogenesis.Snapshot(45.0D, 30.0D, 2, true, 180.0D));
        Tornadogenesis child = Tornadogenesis.fromSplit(parent);
        assertEquals(0.0D, child.dwellSeconds(), EPS);
        assertEquals(30.0D, child.cooldownSeconds(), EPS);
        assertEquals(0, child.spawnedCount());
        assertFalse(child.pendingRequest());
        assertEquals(180.0D, child.configuredCooldownSeconds(), EPS);
        assertEquals(45.0D, parent.dwellSeconds(), EPS);
        assertEquals(2, parent.spawnedCount());
        assertTrue(parent.pendingRequest());

        Tornadogenesis nullChild = Tornadogenesis.fromSplit(null);
        assertFresh(nullChild);
    }

    @Test
    public void inputMapsSimulationConfigAndSanitizesValues() {
        SimulationConfig config = SimulationConfig.builder()
            .tornadoesEnabled(false)
            .tornadoGenesisForcingThreshold(0.61D)
            .tornadoMaintainForcingThreshold(0.44D)
            .tornadoDecayForcingThreshold(0.25D)
            .tornadoGenesisDwellSeconds(75.0D)
            .tornadoGenesisCooldownSeconds(240.0D)
            .tornadoMaxPerStorm(2)
            .build();
        Tornadogenesis.Input mapped = Tornadogenesis.Input.from(config, forcing(0.65D));
        assertFalse(mapped.tornadoesEnabled);
        assertEquals(0.61D, mapped.genesisThreshold, EPS);
        assertEquals(0.44D, mapped.maintainThreshold, EPS);
        assertEquals(0.25D, mapped.decayThreshold, EPS);
        assertEquals(75.0D, mapped.genesisDwellSeconds, EPS);
        assertEquals(240.0D, mapped.cooldownSeconds, EPS);
        assertEquals(2, mapped.maxPerStorm);

        Tornadogenesis.Input raw = new Tornadogenesis.Input(
            true,
            null,
            2.0D,
            -1.0D,
            Double.NaN,
            Double.NaN,
            -50.0D,
            -3);
        assertEquals(1.0D, raw.genesisThreshold, EPS);
        assertEquals(0.0D, raw.maintainThreshold, EPS);
        assertEquals(0.0D, raw.decayThreshold, EPS);
        assertEquals(0.0D, raw.genesisDwellSeconds, EPS);
        assertEquals(0.0D, raw.cooldownSeconds, EPS);
        assertEquals(0, raw.maxPerStorm);

        Tornadogenesis.Input nullConfig = new Tornadogenesis.Input(forcing(0.65D), null);
        assertFalse(nullConfig.tornadoesEnabled);
        assertEquals(0, nullConfig.maxPerStorm);
        assertEquals(0.0D, nullConfig.genesisDwellSeconds, EPS);

        Tornadogenesis.Snapshot snapshot = new Tornadogenesis().snapshot();
        assertEquals(snapshot.dwellSeconds, snapshot.dwellSeconds, EPS);
        assertTrue(
            new Tornadogenesis.Decision(false, true, 0.5D, 10.0D, 0.0D, 0, false, "x").toString()
                .contains("reason=x"));
    }

    private static void assertFresh(Tornadogenesis genesis) {
        assertEquals(0.0D, genesis.dwellSeconds(), EPS);
        assertEquals(0.0D, genesis.cooldownSeconds(), EPS);
        assertEquals(0, genesis.spawnedCount());
        assertFalse(genesis.pendingRequest());
        assertFalse(genesis.pending());
        assertEquals(0.0D, genesis.configuredCooldownSeconds(), EPS);
        assertFalse(genesis.cooldownSeconds() > 0.0D);
        assertTrue(genesis.snapshot().dwellSeconds == 0.0D);
    }

    private static Tornadogenesis.Input input(boolean enabled, TornadoForcing.Result result, double dwellSeconds,
        double cooldownSeconds, int maxPerStorm) {
        return new Tornadogenesis.Input(
            enabled,
            result,
            0.58D,
            0.42D,
            0.24D,
            dwellSeconds,
            cooldownSeconds,
            maxPerStorm);
    }

    private static TornadoForcing.Result forcing(double forcing01) {
        return new TornadoForcing.Result(
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            1.0D,
            0.65D,
            0.45D,
            forcing01,
            true,
            "eligible");
    }
}
