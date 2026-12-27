package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LightningStrike;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;

public class LightningStrikeFactoryTest {

    private static WeatherSimulation simulation() {
        return new WeatherSimulation(
            17L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStorms(4)
                .build(),
            new ConstantStormEnvironment(0.0D, 0.0D, 0.8D, 0.8D, 0.9D));
    }

    private static LightningFlashRequest flash(long sequence, double charge, double power) {
        return new LightningFlashRequest(1L, sequence, charge, power, 0.5D);
    }

    private static LightningConfig config(LightningType type) {
        return LightningConfig.builder()
            .icChance(type == LightningType.INTRA_CLOUD ? 1.0D : 0.0D)
            .ccChance(type == LightningType.CLOUD_TO_CLOUD ? 1.0D : 0.0D)
            .cgChance(type == LightningType.CLOUD_TO_GROUND ? 1.0D : 0.0D)
            .leaderSegments(6)
            .maxBranches(3)
            .build();
    }

    @Test
    public void cloudToGroundTargetStaysInsideStormAndGeometryIsBoundedDeterministic() {
        WeatherSimulation sim = simulation();
        Storm storm = sim.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(storm);
        LightningConfig config = config(LightningType.CLOUD_TO_GROUND);
        List<LightningStrike> first = LightningStrikeFactory
            .createFlash(99L, 7L, storm, flash(1L, 0.8D, 0.85D), Collections.singletonList(storm), config, null, 12.0D);
        List<LightningStrike> second = LightningStrikeFactory
            .createFlash(99L, 7L, storm, flash(1L, 0.8D, 0.85D), Collections.singletonList(storm), config, null, 12.0D);
        assertEquals(1, first.size());
        LightningStrike strike = first.get(0);
        assertEquals(7L, strike.id);
        assertEquals(storm.id(), strike.stormId);
        assertEquals(LightningType.CLOUD_TO_GROUND, strike.type);
        assertTrue(strike.isCloudToGround());
        assertEquals(12.0D, strike.timeSeconds, 0.0D);
        assertEquals(0.85D, strike.power, 1.0E-9D);
        assertTrue(Math.hypot(strike.x - storm.x(), strike.z - storm.z()) <= storm.radiusMeters() + 1.0E-9D);
        assertEquals(strike.x, strike.endX, 0.0D);
        assertEquals(strike.z, strike.endZ, 0.0D);
        assertEquals(0.0D, strike.startAltitude01, 0.0D);
        assertEquals(1.0D, strike.endAltitude01, 0.0D);
        assertEquals(7, strike.channel.size());
        assertTrue(strike.branches.size() <= 3);
        assertTrue(strike.channelLengthMeters() > 0.0D);
        for (LightningPoint point : strike.channel) assertTrue(point.isFinite());
        for (LightningBranch branch : strike.branches) {
            assertTrue(branch.pointCount() >= 2);
            for (LightningPoint point : branch.points) assertTrue(point.isFinite());
        }
        LightningStrike repeat = second.get(0);
        assertEquals(strike.x, repeat.x, 0.0D);
        assertEquals(strike.z, repeat.z, 0.0D);
        assertEquals(strike.channel.size(), repeat.channel.size());
        assertEquals(strike.channel.get(3).x, repeat.channel.get(3).x, 0.0D);
        assertEquals(strike.channel.get(3).altitude01, repeat.channel.get(3).altitude01, 0.0D);
        assertEquals(strike.branches.size(), repeat.branches.size());

        List<LightningStrike> differentSequence = LightningStrikeFactory
            .createFlash(99L, 8L, storm, flash(2L, 0.8D, 0.85D), Collections.singletonList(storm), config, null, 13.0D);
        assertFalse(
            strike.x == differentSequence.get(0).x && strike.z == differentSequence.get(0).z
                && strike.channel.get(3).x == differentSequence.get(0).channel.get(3).x);
    }

    @Test
    public void intraCloudAndCloudToCloudAreDistinctAndRemainInCloudFootprints() {
        WeatherSimulation sim = simulation();
        Storm first = sim.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Storm second = sim.spawnMatureStorm(StormMode.SUPERCELL, 180.0D, 0.0D);
        List<Storm> storms = Arrays.asList(first, second);
        LightningStrike ic = LightningStrikeFactory
            .createFlash(5L, 1L, first, flash(1L, 0.7D, 0.8D), storms, config(LightningType.INTRA_CLOUD), null, 1.0D)
            .get(0);
        assertEquals(LightningType.INTRA_CLOUD, ic.type);
        assertTrue(ic.isCloudFlash());
        assertTrue(Math.hypot(ic.startX - first.x(), ic.startZ - first.z()) <= first.radiusMeters() + 1.0E-9D);
        assertTrue(Math.hypot(ic.endX - first.x(), ic.endZ - first.z()) <= first.radiusMeters() + 1.0E-9D);
        assertTrue(ic.startAltitude01 >= 0.0D && ic.startAltitude01 <= 1.0D);
        assertTrue(ic.endAltitude01 >= 0.0D && ic.endAltitude01 <= 1.0D);
        assertTrue(ic.channelLengthMeters() > 0.0D);

        LightningStrike cc = LightningStrikeFactory
            .createFlash(5L, 2L, first, flash(1L, 0.7D, 0.8D), storms, config(LightningType.CLOUD_TO_CLOUD), null, 1.0D)
            .get(0);
        assertEquals(LightningType.CLOUD_TO_CLOUD, cc.type);
        assertTrue(cc.isCloudFlash());
        assertTrue(Math.hypot(cc.startX - first.x(), cc.startZ - first.z()) <= first.radiusMeters() + 1.0E-9D);
        assertTrue(Math.hypot(cc.endX - second.x(), cc.endZ - second.z()) <= second.radiusMeters() + 1.0E-9D);
        for (LightningPoint point : cc.channel) {
            assertTrue(inEitherStorm(point, first, second));
        }
        for (LightningBranch branch : cc.branches) {
            for (LightningPoint point : branch.points) {
                assertTrue(inEitherStorm(point, first, second));
            }
        }

        LightningStrike solo = LightningStrikeFactory
            .createFlash(
                5L,
                3L,
                first,
                flash(1L, 0.7D, 0.8D),
                Collections.singletonList(first),
                config(LightningType.CLOUD_TO_CLOUD),
                null,
                1.0D)
            .get(0);
        assertTrue(Math.hypot(solo.startX - first.x(), solo.startZ - first.z()) <= first.radiusMeters() + 1.0E-9D);
        assertTrue(Math.hypot(solo.endX - first.x(), solo.endZ - first.z()) <= first.radiusMeters() + 1.0E-9D);
        for (LightningPoint point : solo.channel) {
            assertTrue(Math.hypot(point.x - first.x(), point.z - first.z()) <= first.radiusMeters() + 1.0E-9D);
        }
        for (LightningBranch branch : solo.branches) {
            for (LightningPoint point : branch.points) {
                assertTrue(Math.hypot(point.x - first.x(), point.z - first.z()) <= first.radiusMeters() + 1.0E-9D);
            }
        }
    }

    private static boolean inEitherStorm(LightningPoint point, Storm first, Storm second) {
        return Math.hypot(point.x - first.x(), point.z - first.z()) <= first.radiusMeters() + 1.0E-9D
            || Math.hypot(point.x - second.x(), point.z - second.z()) <= second.radiusMeters() + 1.0E-9D;
    }

    @Test
    public void targetProviderCanRefineInsideStormAndInvalidProviderFallsBackInsideStorm() {
        WeatherSimulation sim = simulation();
        Storm storm = sim.spawnMatureStorm(StormMode.SINGLE_CELL, 10.0D, -20.0D);
        LightningConfig config = config(LightningType.CLOUD_TO_GROUND);
        LightningTargetProvider inside = new LightningTargetProvider() {

            @Override
            public LightningTarget selectGroundTarget(Storm ignored, double proposedX, double proposedZ,
                double stormRadius, double power01, double roll) {
                return new LightningTarget(10.0D + stormRadius * 0.20D, -20.0D - stormRadius * 0.15D);
            }
        };
        LightningStrike refined = LightningStrikeFactory
            .createFlash(3L, 1L, storm, flash(1L, 0.6D, 0.7D), Collections.singletonList(storm), config, inside, 0.0D)
            .get(0);
        assertEquals(10.0D + storm.radiusMeters() * 0.20D, refined.x, 0.0D);
        assertEquals(-20.0D - storm.radiusMeters() * 0.15D, refined.z, 0.0D);

        LightningTargetProvider outside = new LightningTargetProvider() {

            @Override
            public LightningTarget selectGroundTarget(Storm ignored, double proposedX, double proposedZ,
                double stormRadius, double power01, double roll) {
                return new LightningTarget(10000.0D, 10000.0D);
            }
        };
        LightningStrike fallback = LightningStrikeFactory
            .createFlash(3L, 2L, storm, flash(1L, 0.6D, 0.7D), Collections.singletonList(storm), config, outside, 0.0D)
            .get(0);
        assertTrue(Math.hypot(fallback.x - storm.x(), fallback.z - storm.z()) <= storm.radiusMeters() + 1.0E-9D);

        LightningTargetProvider broken = new LightningTargetProvider() {

            @Override
            public LightningTarget selectGroundTarget(Storm ignored, double proposedX, double proposedZ,
                double stormRadius, double power01, double roll) {
                throw new IllegalStateException("boom");
            }
        };
        LightningStrike safe = LightningStrikeFactory
            .createFlash(3L, 3L, storm, flash(1L, 0.6D, 0.7D), Collections.singletonList(storm), config, broken, 0.0D)
            .get(0);
        assertTrue(Math.hypot(safe.x - storm.x(), safe.z - storm.z()) <= storm.radiusMeters() + 1.0E-9D);
    }

    @Test
    public void disabledConfigProducesNoStrikeAndSnapshotGeometryRoundTrips() {
        WeatherSimulation sim = simulation();
        Storm storm = sim.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        List<LightningStrike> disabled = LightningStrikeFactory.createFlash(
            4L,
            1L,
            storm,
            flash(1L, 0.8D, 0.8D),
            Collections.singletonList(storm),
            config(LightningType.CLOUD_TO_GROUND).toBuilder()
                .enabled(false)
                .build(),
            null,
            0.0D);
        assertTrue(disabled.isEmpty());
        LightningStrike strike = LightningStrikeFactory
            .createFlash(
                4L,
                2L,
                storm,
                flash(1L, 0.8D, 0.8D),
                Collections.singletonList(storm),
                config(LightningType.CLOUD_TO_GROUND),
                null,
                0.0D)
            .get(0);
        LightningStrike restored = LightningStrike.fromSnapshot(strike.snapshot());
        assertNotNull(restored);
        assertEquals(strike.id, restored.id);
        assertEquals(strike.type, restored.type);
        assertEquals(strike.x, restored.x, 0.0D);
        assertEquals(strike.z, restored.z, 0.0D);
        assertEquals(strike.channel.size(), restored.channel.size());
        assertEquals(strike.branches.size(), restored.branches.size());
        assertEquals(strike.channel.get(2).x, restored.channel.get(2).x, 0.0D);
    }
}
