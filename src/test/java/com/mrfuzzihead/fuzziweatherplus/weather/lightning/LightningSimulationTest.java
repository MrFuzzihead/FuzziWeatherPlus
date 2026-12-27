package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;

public class LightningSimulationTest {

    private static SimulationConfig simConfig() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .maxStepSeconds(0.5D)
            .build();
    }

    private static LightningConfig fastConfig() {
        return LightningConfig.builder()
            .enabled(true)
            .chargeBuildRate(2.0D)
            .chargeDecayRate(0.5D)
            .onsetCharge01(0.05D)
            .shutdownCharge01(0.02D)
            .minFlashIntervalSeconds(0.25D)
            .maxFlashIntervalSeconds(0.75D)
            .leaderSegments(5)
            .maxBranches(2)
            .icChance(0.40D)
            .ccChance(0.30D)
            .cgChance(0.30D)
            .maxResidentStrikes(64)
            .build();
    }

    private static WeatherSimulation simulation(LightningConfig config) {
        return new WeatherSimulation(
            23L,
            simConfig(),
            new ConstantStormEnvironment(0.0D, 0.0D, 0.85D, 0.8D, 0.9D),
            ClimateTuning.Storm.defaults(),
            new ColdPoolField(),
            config,
            null);
    }

    @Test
    public void electrifiedStormProducesTypedInsideStormStrikesDeterministically() {
        WeatherSimulation first = simulation(fastConfig());
        WeatherSimulation second = simulation(fastConfig());
        Storm storm = first.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        second.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(storm);
        first.tickSeconds(10.0D);
        second.tickSeconds(10.0D);
        assertTrue("storm should be electrified", storm.isElectrified());
        assertTrue(storm.electrificationCharge01() > 0.0D);
        assertTrue(storm.positiveCharge01() > 0.0D);
        assertTrue(storm.negativeCharge01() > 0.0D);
        assertTrue(storm.chargeSeparation01() > 0.0D);
        assertTrue(storm.lightningFlashRatePerSecond() > 0.0D);

        assertTrue("expected lightning strikes", first.lightningCount() > 0L);
        assertEquals(first.lightningCount(), second.lightningCount());
        assertEquals(first.intraCloudCount(), second.intraCloudCount());
        assertEquals(first.cloudToCloudCount(), second.cloudToCloudCount());
        assertEquals(first.cloudToGroundCount(), second.cloudToGroundCount());
        assertEquals(
            first.lightningCount(),
            first.intraCloudCount() + first.cloudToCloudCount() + first.cloudToGroundCount());
        assertTrue(
            "expected mixed IC/CC/CG strikes under configured weights",
            first.intraCloudCount() > 0L && first.cloudToCloudCount() > 0L && first.cloudToGroundCount() > 0L);
        List<LightningStrike> strikes = first.lightningStrikes();
        assertFalse(strikes.isEmpty());
        for (LightningStrike strike : strikes) {
            assertTrue(strike.id > 0L);
            assertEquals(storm.id(), strike.stormId);
            assertTrue(strike.channel.size() >= 4);
            assertTrue(strike.branches.size() <= 2);
            for (LightningPoint point : strike.channel) {
                assertTrue(point.isFinite());
                assertTrue(Math.hypot(point.x - storm.x(), point.z - storm.z()) <= storm.radiusMeters() + 1.0E-6D);
            }
            if (strike.isCloudToGround()) {
                assertTrue(Math.hypot(strike.x - storm.x(), strike.z - storm.z()) <= storm.radiusMeters() + 1.0E-6D);
            } else {
                assertTrue(
                    Math.hypot(strike.startX - storm.x(), strike.startZ - storm.z()) <= storm.radiusMeters() + 1.0E-6D);
                assertTrue(
                    Math.hypot(strike.endX - storm.x(), strike.endZ - storm.z()) <= storm.radiusMeters() + 1.0E-6D);
            }
        }
        List<LightningStrike> secondStrikes = second.lightningStrikes();
        assertEquals(strikes.size(), secondStrikes.size());
        for (int i = 0; i < strikes.size(); i++) {
            LightningStrike a = strikes.get(i);
            LightningStrike b = secondStrikes.get(i);
            assertEquals(a.id, b.id);
            assertEquals(a.type, b.type);
            assertEquals(a.x, b.x, 0.0D);
            assertEquals(a.z, b.z, 0.0D);
            assertEquals(a.channel.size(), b.channel.size());
            assertEquals(a.channel.get(0).altitude01, b.channel.get(0).altitude01, 0.0D);
        }
    }

    @Test
    public void pausedObserversAndDisabledConfigurationProduceNoStrikes() {
        WeatherSimulation paused = simulation(fastConfig());
        Storm storm = paused.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        paused.tickSeconds(1.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        long beforeCount = paused.lightningCount();
        int beforeResident = paused.lightningStrikes()
            .size();
        assertTrue(storm.isElectrified());
        paused.tickSeconds(3.0D, Collections.<WeatherObserver>emptyList());
        assertFalse(storm.simulated());
        assertEquals(beforeCount, paused.lightningCount());
        assertTrue(
            paused.lightningStrikes()
                .size() <= beforeResident);

        WeatherSimulation disabled = simulation(
            fastConfig().toBuilder()
                .enabled(false)
                .build());
        Storm dormant = disabled.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        disabled.tickSeconds(20.0D);
        assertFalse(dormant.isElectrified());
        assertEquals(0.0D, dormant.electrificationCharge01(), 0.0D);
        assertEquals(0L, disabled.lightningCount());
        assertTrue(
            disabled.lightningStrikes()
                .isEmpty());
    }

    @Test
    public void snapshotRestoreContinuesLightningDeterministically() {
        LightningConfig config = fastConfig();
        WeatherSimulation original = simulation(config);
        original.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        original.tickSeconds(4.0D);
        assertTrue(original.lightningCount() > 0L);
        WeatherSnapshot snapshot = original.snapshot();
        assertTrue(snapshot.nextLightningId > 1L);
        assertEquals(original.lightningCount(), snapshot.lightningCount);

        WeatherSimulation restored = simulation(config);
        restored.restore(snapshot);
        assertEquals(original.nextLightningId(), restored.nextLightningId());
        assertEquals(original.lightningCount(), restored.lightningCount());
        assertEquals(original.intraCloudCount(), restored.intraCloudCount());
        assertEquals(original.cloudToCloudCount(), restored.cloudToCloudCount());
        assertEquals(original.cloudToGroundCount(), restored.cloudToGroundCount());
        Storm restoredStorm = restored.field()
            .storms()
            .get(0);
        assertTrue(restoredStorm.isElectrified());
        assertEquals(
            original.field()
                .storms()
                .get(0)
                .electrificationCharge01(),
            restoredStorm.electrificationCharge01(),
            0.0D);
        assertEquals(
            original.lightningStrikes()
                .size(),
            restored.lightningStrikes()
                .size());

        original.tickSeconds(6.0D);
        restored.tickSeconds(6.0D);
        assertEquals(original.lightningCount(), restored.lightningCount());
        assertEquals(original.intraCloudCount(), restored.intraCloudCount());
        assertEquals(original.cloudToCloudCount(), restored.cloudToCloudCount());
        assertEquals(original.cloudToGroundCount(), restored.cloudToGroundCount());
        assertEquals(original.nextLightningId(), restored.nextLightningId());
        List<LightningStrike> a = original.lightningStrikes();
        List<LightningStrike> b = restored.lightningStrikes();
        assertEquals(a.size(), b.size());
        for (int i = 0; i < a.size(); i++) {
            assertEquals(a.get(i).id, b.get(i).id);
            assertEquals(a.get(i).type, b.get(i).type);
            assertEquals(a.get(i).x, b.get(i).x, 0.0D);
            assertEquals(a.get(i).z, b.get(i).z, 0.0D);
        }
    }

    @Test
    public void gridGraupelProxyFeedsElectrificationProduction() {
        LightningConfig config = LightningConfig.builder()
            .enabled(true)
            .chargeBuildRate(0.2D)
            .onsetCharge01(0.9D)
            .minIntensity01(0.1D)
            .build();
        StormEnvironment noGraupel = environmentWithGraupel(0.0D);
        StormEnvironment graupel = environmentWithGraupel(1.0D);
        WeatherSimulation dry = new WeatherSimulation(
            5L,
            simConfig(),
            noGraupel,
            ClimateTuning.Storm.defaults(),
            new ColdPoolField(),
            config,
            null);
        WeatherSimulation icy = new WeatherSimulation(
            5L,
            simConfig(),
            graupel,
            ClimateTuning.Storm.defaults(),
            new ColdPoolField(),
            config,
            null);
        Storm dryStorm = dry.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Storm icyStorm = icy.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        dry.tickSeconds(1.0D);
        icy.tickSeconds(1.0D);
        assertTrue(icyStorm.electrificationCharge01() > dryStorm.electrificationCharge01());
        assertTrue(icyStorm.negativeCharge01() >= dryStorm.negativeCharge01());
    }

    private static StormEnvironment environmentWithGraupel(final double graupel) {
        return new StormEnvironment() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double moistureSupplyAt(double x, double z, double timeSeconds) {
                return 0.85D;
            }

            @Override
            public double temperatureAt(double x, double z, double timeSeconds) {
                return 0.8D;
            }

            @Override
            public double instabilityAt(double x, double z, double timeSeconds) {
                return 0.9D;
            }

            @Override
            public double graupelProxyAt(double x, double z, double timeSeconds) {
                return graupel;
            }
        };
    }
}
