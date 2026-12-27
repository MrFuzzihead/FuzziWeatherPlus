package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;

public class LightningModelTest {

    private static LightningConfig.Builder config() {
        return LightningConfig.builder()
            .enabled(true)
            .chargeBuildRate(0.8D)
            .chargeDecayRate(0.2D)
            .onsetCharge01(0.20D)
            .shutdownCharge01(0.08D)
            .minIntensity01(0.35D)
            .minMoisture01(0.20D)
            .minFlashIntervalSeconds(0.5D)
            .maxFlashIntervalSeconds(2.0D);
    }

    private static LightningModel.Input mature(double hail, double graupel) {
        return new LightningModel.Input(true, LifecycleStage.MATURE, 0.85D, 0.75D, 0.85D, hail, graupel, 0.15D);
    }

    @Test
    public void matureStormElectrifiesSeparatesChargeAndSchedulesDeterministicFlashes() {
        LightningConfig config = config().build();
        ElectrificationState first = ElectrificationState.initial();
        ElectrificationState second = ElectrificationState.initial();
        long firstPending = 0L;
        long firstSequence = 0L;
        for (int i = 0; i < 20; i++) {
            first = LightningModel.update(first, mature(0.5D, 0.6D), config, 0.25D);
            second = LightningModel.update(second, mature(0.5D, 0.6D), config, 0.25D);
            if (first.hasPendingFlash() && firstPending == 0L) {
                firstPending = first.pendingFlashSequence;
                firstSequence = first.flashSequence;
            }
            first = first.withPendingCleared();
            second = second.withPendingCleared();
        }
        assertTrue("expected electrification", first.electrified);
        assertTrue("expected charge build", first.charge01 > config.onsetCharge01);
        assertTrue(first.positiveCharge01 > 0.0D);
        assertTrue(first.negativeCharge01 > 0.0D);
        assertTrue(first.separation01 > 0.0D);
        assertTrue(first.charge01 <= 1.0D && first.separation01 <= 1.0D);
        assertTrue(firstPending > 0L);
        assertTrue(first.flashSequence >= firstPending);
        assertTrue(first.flashRatePerSecond >= 1.0D / config.maxFlashIntervalSeconds - 1.0E-9D);
        assertTrue(first.flashRatePerSecond <= 1.0D / config.minFlashIntervalSeconds + 1.0E-9D);
        assertTrue(firstSequence > 0L);
        assertTrue(first.flashSequence >= firstSequence);
        assertEquals(first.charge01, second.charge01, 0.0D);
        assertEquals(first.flashSequence, second.flashSequence);
        assertEquals(first.flashRatePerSecond, second.flashRatePerSecond, 0.0D);
    }

    @Test
    public void onsetAndShutdownUseHysteresisAndInactiveOrDisabledStormsStayOff() {
        LightningConfig config = config().build();
        ElectrificationState state = ElectrificationState.initial();
        for (int i = 0; i < 8; i++) {
            state = LightningModel.update(state, mature(0.4D, 0.5D), config, 0.25D);
            state = state.withPendingCleared();
        }
        assertTrue(state.electrified);
        LightningModel.Input weakening = new LightningModel.Input(
            true,
            LifecycleStage.MATURE,
            0.10D,
            0.75D,
            0.85D,
            0.0D,
            0.0D,
            0.0D);
        for (int i = 0; i < 20; i++) {
            state = LightningModel.update(state, weakening, config, 0.5D);
            state = state.withPendingCleared();
        }
        assertFalse("charge should decay below shutdown threshold", state.electrified);
        assertTrue(state.charge01 < config.shutdownCharge01 + 1.0E-9D);
        long sequenceBeforeInactive = state.flashSequence;
        assertTrue("expected an earlier flash sequence to preserve", sequenceBeforeInactive > 0L);

        ElectrificationState inactive = LightningModel.update(
            state,
            new LightningModel.Input(false, LifecycleStage.DISSIPATING, 0.9D, 0.9D, 0.9D, 0.9D, 0.9D, 0.0D),
            config,
            0.5D);
        assertEquals(0.0D, inactive.charge01, 0.0D);
        assertFalse(inactive.electrified);
        assertEquals(0L, inactive.pendingFlashSequence);
        assertEquals(sequenceBeforeInactive, inactive.flashSequence);

        ElectrificationState disabledAfterCharge = LightningModel.update(
            state,
            mature(0.9D, 0.9D),
            config.toBuilder()
                .enabled(false)
                .build(),
            1.0D);
        assertEquals(0.0D, disabledAfterCharge.charge01, 0.0D);
        assertFalse(disabledAfterCharge.electrified);
        assertEquals(sequenceBeforeInactive, disabledAfterCharge.flashSequence);

        ElectrificationState disabled = LightningModel.update(
            ElectrificationState.initial(),
            mature(0.9D, 0.9D),
            config.toBuilder()
                .enabled(false)
                .build(),
            1.0D);
        assertEquals(0.0D, disabled.charge01, 0.0D);
        assertFalse(disabled.electrified);
        assertEquals(0L, disabled.flashSequence);
    }

    @Test
    public void iceAndGraupelProxyIncreaseChargeProduction() {
        LightningConfig config = config().build();
        ElectrificationState dry = ElectrificationState.initial();
        ElectrificationState icy = ElectrificationState.initial();
        for (int i = 0; i < 8; i++) {
            dry = LightningModel.update(dry, mature(0.0D, 0.0D), config, 0.25D);
            icy = LightningModel.update(icy, mature(0.8D, 0.9D), config, 0.25D);
        }
        assertTrue(icy.charge01 > dry.charge01);
        assertTrue(icy.lastProduction01 > dry.lastProduction01);
        assertTrue(icy.negativeCharge01 >= dry.negativeCharge01);
    }

    @Test
    public void configClampsUnsafeValuesAndNormalizesTypeShares() {
        LightningConfig config = LightningConfig.builder()
            .chargeBuildRate(99.0D)
            .chargeDecayRate(-5.0D)
            .onsetCharge01(2.0D)
            .shutdownCharge01(9.0D)
            .minFlashIntervalSeconds(0.0D)
            .maxFlashIntervalSeconds(0.1D)
            .leaderSegments(1)
            .maxBranches(99)
            .maxResidentStrikes(0)
            .icChance(1.0D)
            .ccChance(1.0D)
            .cgChance(1.0D)
            .build();
        assertEquals(2.0D, config.chargeBuildRate, 0.0D);
        assertEquals(0.0D, config.chargeDecayRate, 0.0D);
        assertEquals(0.95D, config.onsetCharge01, 0.0D);
        assertEquals(0.94D, config.shutdownCharge01, 1.0E-9D);
        assertEquals(0.25D, config.minFlashIntervalSeconds, 0.0D);
        assertTrue(config.maxFlashIntervalSeconds >= config.minFlashIntervalSeconds);
        assertEquals(3, config.leaderSegments);
        assertEquals(12, config.maxBranches);
        assertEquals(8, config.maxResidentStrikes);
        assertEquals(1.0D / 3.0D, config.icShare(), 1.0E-9D);
        assertEquals(1.0D / 3.0D, config.ccShare(), 1.0E-9D);
        assertEquals(1.0D / 3.0D, config.cgShare(), 1.0E-9D);

        LightningConfig zero = LightningConfig.builder()
            .icChance(0.0D)
            .ccChance(0.0D)
            .cgChance(0.0D)
            .build();
        assertEquals(0.0D, zero.icShare(), 0.0D);
        assertEquals(0.0D, zero.ccShare(), 0.0D);
        assertEquals(1.0D, zero.cgShare(), 0.0D);
    }

    @Test
    public void thunderAudioDelayFollowsDistanceAndIsBounded() {
        assertEquals(0, LightningAudioDelay.delayTicks(0.0D));
        assertEquals(0, LightningAudioDelay.delayTicks(-10.0D));
        assertEquals(1, LightningAudioDelay.delayTicks(1.0D));
        assertEquals(20, LightningAudioDelay.delayTicks(343.0D));
        assertEquals(40, LightningAudioDelay.delayTicks(686.0D));
        assertEquals(LightningAudioDelay.MAX_DELAY_TICKS, LightningAudioDelay.delayTicks(100000.0D));
        assertEquals(1.0D, LightningAudioDelay.delaySeconds(343.0D), 1.0E-9D);
    }
}
