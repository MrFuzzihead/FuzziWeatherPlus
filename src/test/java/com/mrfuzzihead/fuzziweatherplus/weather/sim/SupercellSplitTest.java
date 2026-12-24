package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.SupercellGoldenScenarioTest.HodographEnvironment;

/** M6.1 supercell split integration tests through the real WeatherSimulation and cold-pool field. */
public class SupercellSplitTest {

    private static final long SEED = 42L;

    @Test
    public void clockwiseAndBackingHodographsProduceMirroredHandSplitsDeterministically() {
        SplitObservation clockwise = observeHandSplit(HodographEnvironment.clockwise(), 800);
        assertHandSplit(clockwise, MoverHand.RIGHT, MoverHand.LEFT);
        SplitObservation clockwiseAgain = observeHandSplit(HodographEnvironment.clockwise(), 800);
        assertSameSplit(clockwise, clockwiseAgain);

        SplitObservation backing = observeHandSplit(HodographEnvironment.backing(), 900);
        assertHandSplit(backing, MoverHand.LEFT, MoverHand.RIGHT);
        SplitObservation backingAgain = observeHandSplit(HodographEnvironment.backing(), 900);
        assertSameSplit(backing, backingAgain);

        assertEquals(
            clockwise.parentHand()
                .opposite(),
            backing.parentHand());
        assertEquals(
            clockwise.childHand()
                .opposite(),
            backing.childHand());
        assertEquals(
            backing.parentHand(),
            backing.childHand()
                .opposite());
        assertEquals(
            clockwise.parentHand(),
            clockwise.childHand()
                .opposite());
    }

    @Test
    public void splitCountersGenerationsAndEventMatchTheNewChild() {
        SimulationConfig config = matureSupercellConfig();
        WeatherSimulation simulation = new WeatherSimulation(SEED, config, HodographEnvironment.clockwise());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        SimulationEvent split = runUntilFirstSplit(simulation, parent.id(), 200);
        assertNotNull("expected a split", split);
        Storm child = stormById(simulation, split.otherStormId);
        assertNotNull(child);

        assertEquals(parent.id(), split.stormId);
        assertEquals(child.id(), split.otherStormId);
        assertEquals(simulation.timeSeconds(), split.timeSeconds, 1.0E-9D);
        assertEquals(child.x(), split.x, 1.0E-9D);
        assertEquals(child.z(), split.z, 1.0E-9D);
        assertTrue(split.isSplit());
        assertTrue(split.detail.contains("RIGHT->LEFT"));
        assertTrue(split.detail.contains("strength="));
        assertTrue(split.detail.contains("gen=1"));

        assertEquals(StormMode.SUPERCELL, parent.mode());
        assertEquals(StormMode.SUPERCELL, child.mode());
        assertEquals(LifecycleStage.FORMING, child.stage());
        assertEquals(0, parent.splitGeneration());
        assertEquals(1, parent.splitsUsed());
        assertEquals(1, child.splitGeneration());
        assertEquals(0, child.splitsUsed());
        assertEquals(0.0D, child.splitCooldownSeconds(), 0.0D);
        assertEquals(config.splitCooldownSeconds(), parent.splitCooldownSeconds(), 0.0D);
        assertEquals(MoverHand.RIGHT, parent.moverHand());
        assertEquals(MoverHand.LEFT, child.moverHand());
        assertEquals(
            parent.moverHand()
                .opposite(),
            child.moverHand());
        assertEquals(
            StormRotation.Stage.NASCENT,
            child.rotation()
                .stage());
        assertTrue(
            child.rotation()
                .strength() >= StormRotation.MIN_SPLIT_STRENGTH - 1.0E-9D);
        assertTrue(
            child.rotation()
                .strength()
                <= parent.rotation()
                    .strength() + 1.0E-9D);
        assertEquals(
            2,
            simulation.field()
                .size());
    }

    @Test
    public void splitChildInheritsParentRemainingLifetimeNotFullLifetime() {
        SimulationConfig config = matureSupercellConfig();
        Storm parent = new Storm(
            1L,
            StormProfile.forMode(StormMode.SUPERCELL),
            0.0D,
            0.0D,
            3600.0D,
            0.85D,
            300.0D,
            0.85D,
            0.0D,
            0.5D);
        parent.forceMature();
        assertEquals(3600.0D * 0.45D, parent.ageSeconds(), 1.0E-9D);
        assertTrue("parent must be old for this check", parent.ageSeconds() > 1000.0D);
        double parentRemaining = parent.remainingSeconds();
        assertTrue(parentRemaining < parent.lifetimeSeconds());

        Storm child = Storm.createSplitChild(2L, parent, MoverHand.LEFT, 100.0D, 0.0D, config);

        assertEquals(0.0D, child.ageSeconds(), 0.0D);
        assertEquals(Math.max(60.0D, parentRemaining), child.lifetimeSeconds(), 1.0E-9D);
        assertTrue(
            "child lifetime must not exceed parent remaining plus tolerance",
            child.lifetimeSeconds() <= parentRemaining + 1.0E-9D);
        assertTrue(
            "child remaining must not exceed parent remaining plus tolerance",
            child.remainingSeconds() <= parentRemaining + 1.0E-9D);
        assertTrue(
            "old parent's child must not inherit the parent's full lifetime",
            child.lifetimeSeconds() < parent.lifetimeSeconds());
        assertEquals(MoverHand.LEFT, child.moverHand());
        assertEquals(1, child.splitGeneration());
    }

    @Test
    public void splitChildIsPlacedOutsideMergeContactAndDoesNotMergeImmediately() {
        SimulationConfig config = matureSupercellConfig();
        WeatherSimulation simulation = new WeatherSimulation(SEED, config, HodographEnvironment.clockwise());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        SimulationEvent split = runUntilFirstSplit(simulation, parent.id(), 200);
        assertNotNull(split);
        Storm child = stormById(simulation, split.otherStormId);
        assertNotNull(child);

        double dx = child.x() - parent.x();
        double dz = child.z() - parent.z();
        double distance = Math.hypot(dx, dz);
        double mergeContact = config.mergeContactFraction() * (parent.radiusMeters() + child.radiusMeters());
        assertTrue(
            "child should be outside the merge envelope: " + distance + " vs " + mergeContact,
            distance > mergeContact);

        double placementContact = config.mergeContactFraction() * (config.profileForMode(StormMode.SUPERCELL)
            .minRadiusMeters() + parent.radiusMeters());
        double expectedSeparation = Math.max(
            placementContact + config.splitSeparationMarginBlocks(),
            config.spawnSeparationFactor() * placementContact + 8.0D);
        assertEquals(expectedSeparation, distance, 1.0E-6D);

        int mergesBefore = countEvents(simulation, SimulationEvent.Type.MERGED);
        for (int i = 0; i < 10; i++) {
            simulation.tickSeconds(1.0D);
            assertEquals(
                "split child must not merge immediately",
                mergesBefore,
                countEvents(simulation, SimulationEvent.Type.MERGED));
        }
        assertTrue(child.active());
        assertNotNull(stormById(simulation, child.id()));
        assertEquals(
            2,
            simulation.field()
                .size());
    }

    @Test
    public void noSplitWithoutVerticalWindProfile() {
        WeatherSimulation simulation = new WeatherSimulation(
            SEED,
            matureSupercellConfig(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.8D));
        Storm storm = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertEquals(MoverHand.NONE, storm.moverHand());
        assertTrue(
            !storm.kinematics()
                .available());

        for (int second = 0; second < 600; second++) {
            simulation.tickSeconds(1.0D);
        }
        assertEquals(0, countEvents(simulation, SimulationEvent.Type.SPLIT));
        assertEquals(
            1,
            simulation.field()
                .size());
        assertEquals(StormMode.SUPERCELL, storm.mode());
        assertEquals(MoverHand.NONE, storm.moverHand());
        assertTrue(
            !storm.kinematics()
                .available());
        assertEquals(
            0.0D,
            storm.rotation()
                .strength(),
            0.0D);
        assertEquals(0, storm.splitsUsed());
        assertEquals(0.0D, storm.splitCooldownSeconds(), 0.0D);
    }

    @Test
    public void noSplitWithoutVeering() {
        HodographEnvironment environment = HodographEnvironment.weakVeering();
        SimulationConfig config = matureSupercellBuilder().bunkersDeviationMps(15.0D)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(SEED, config, environment);
        Storm storm = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);

        for (int second = 0; second < 500; second++) {
            simulation.tickSeconds(1.0D);
        }
        assertTrue(
            storm.kinematics()
                .available());
        double veering = Math.abs(
            storm.kinematics()
                .directionalShearDegrees());
        assertTrue(
            "weak veering must stay below split threshold: " + veering,
            veering < SupercellSplitPolicy.MIN_DIRECTIONAL_SHEAR_DEGREES);
        assertTrue("weak veering must still maintain supercell: " + veering, veering >= 10.0D);
        assertEquals(
            StormRotation.Stage.MATURE,
            storm.rotation()
                .stage());
        assertTrue(
            "rotation should be strong enough to split if veering allowed it",
            storm.rotation()
                .strength() >= SupercellSplitPolicy.MIN_ROTATION_STRENGTH - 1.0E-9D);
        assertEquals(StormMode.SUPERCELL, storm.mode());
        assertEquals(0, countEvents(simulation, SimulationEvent.Type.SPLIT));
        assertEquals(0, storm.splitsUsed());
        assertEquals(
            1,
            simulation.field()
                .size());
    }

    @Test
    public void noSplitWithoutRotationStrength() {
        WeatherSimulation simulation = new WeatherSimulation(
            SEED,
            matureSupercellConfig(),
            HodographEnvironment.clockwise());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        for (int second = 0; second < 30; second++) {
            simulation.tickSeconds(1.0D);
            assertTrue(
                "no split while rotation is below the threshold",
                parent.rotation()
                    .strength() < SupercellSplitPolicy.MIN_ROTATION_STRENGTH);
            assertEquals(0, countEvents(simulation, SimulationEvent.Type.SPLIT));
        }
        SimulationEvent split = runUntilFirstSplit(simulation, parent.id(), 200);
        assertNotNull(split);
        assertTrue(
            parent.rotation()
                .strength() >= SupercellSplitPolicy.MIN_ROTATION_STRENGTH - 1.0E-9D);
        assertEquals(1, parent.splitsUsed());
    }

    @Test
    public void noSplitWithoutEnoughStormRelativeHelicity() {
        WeatherSimulation simulation = new WeatherSimulation(
            SEED,
            matureSupercellConfig(),
            HodographEnvironment.lowSrh());
        Storm storm = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        for (int second = 0; second < 600; second++) {
            simulation.tickSeconds(1.0D);
        }
        assertTrue(
            storm.kinematics()
                .available());
        double srh03 = storm.kinematics()
            .srh03ForHand(storm.moverHand());
        assertTrue(
            "expected low 0-3 km SRH below split threshold but was " + srh03,
            srh03 < SupercellSplitPolicy.MIN_SRH_0TO3_M2S2);
        assertTrue(
            "expected 0-1 km SRH to still maintain the supercell",
            storm.kinematics()
                .srh01ForHand(storm.moverHand()) >= 35.0D);
        assertTrue(
            Math.abs(
                storm.kinematics()
                    .directionalShearDegrees())
                >= SupercellSplitPolicy.MIN_DIRECTIONAL_SHEAR_DEGREES);
        assertTrue(
            storm.kinematics()
                .bulkShear0to6Mps() >= SupercellSplitPolicy.MIN_BULK_SHEAR_MPS);
        assertEquals(
            StormRotation.Stage.MATURE,
            storm.rotation()
                .stage());
        assertTrue(
            "rotation should exceed the split threshold so only SRH blocks the split",
            storm.rotation()
                .strength() >= SupercellSplitPolicy.MIN_ROTATION_STRENGTH - 1.0E-9D);
        assertEquals(StormMode.SUPERCELL, storm.mode());
        assertEquals(0, countEvents(simulation, SimulationEvent.Type.SPLIT));
        assertEquals(0, storm.splitsUsed());
        assertEquals(
            1,
            simulation.field()
                .size());
    }

    @Test
    public void splitCooldownBlocksRepeatedSplits() {
        SimulationConfig config = matureSupercellBuilder().maxSplitsPerStorm(2)
            .splitCooldownSeconds(120.0D)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(SEED, config, HodographEnvironment.clockwise());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        List<Integer> splitSeconds = new ArrayList<Integer>();
        for (int second = 1; second <= 250; second++) {
            int eventStart = simulation.events()
                .size();
            simulation.tickSeconds(1.0D);
            for (int i = eventStart; i < simulation.events()
                .size(); i++) {
                if (simulation.events()
                    .get(i).type == SimulationEvent.Type.SPLIT) splitSeconds.add(Integer.valueOf(second));
            }
        }
        assertEquals(2, splitSeconds.size());
        int first = splitSeconds.get(0)
            .intValue();
        int second = splitSeconds.get(1)
            .intValue();
        assertTrue(first > 0);
        assertTrue("second split must wait out the cooldown", second - first >= 120);
        assertEquals(2, parent.splitsUsed());
        assertEquals(
            3,
            simulation.field()
                .size());
    }

    @Test
    public void zeroGenerationCapBlocksSplits() {
        SimulationConfig config = matureSupercellBuilder().maxSplitGeneration(0)
            .maxSplitsPerStorm(4)
            .splitCooldownSeconds(0.0D)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(SEED, config, HodographEnvironment.clockwise());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        for (int second = 0; second < 200; second++) {
            simulation.tickSeconds(1.0D);
        }
        assertTrue(
            parent.rotation()
                .strength() >= SupercellSplitPolicy.MIN_ROTATION_STRENGTH - 1.0E-9D);
        assertEquals(0, countEvents(simulation, SimulationEvent.Type.SPLIT));
        assertEquals(0, parent.splitsUsed());
        assertEquals(
            1,
            simulation.field()
                .size());
    }

    @Test
    public void perStormSplitCapExhaustionStopsExtraSplits() {
        SimulationConfig config = matureSupercellBuilder().maxSplitGeneration(3)
            .maxSplitsPerStorm(1)
            .splitCooldownSeconds(0.0D)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(SEED, config, HodographEnvironment.clockwise());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        for (int second = 0; second < 400; second++) {
            simulation.tickSeconds(1.0D);
        }
        int splitEvents = 0;
        for (SimulationEvent event : simulation.events()) {
            if (event.type != SimulationEvent.Type.SPLIT) continue;
            splitEvents++;
            assertEquals(parent.id(), event.stormId);
        }
        assertEquals(1, splitEvents);
        assertEquals(1, parent.splitsUsed());
        assertTrue(parent.active());
        assertEquals(
            2,
            simulation.field()
                .size());
        for (Storm storm : simulation.field()
            .storms()) {
            assertTrue(storm.splitsUsed() <= 1);
            assertTrue(storm.splitGeneration() <= 1);
        }
    }

    @Test
    public void capReachedDenialSetsCooldownWithoutIncrementOrEvent() {
        SimulationConfig config = matureSupercellBuilder().maxStorms(1)
            .splitCooldownSeconds(45.0D)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(SEED, config, HodographEnvironment.clockwise());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        int denialSecond = -1;
        double cooldownAtDenial = -1.0D;
        for (int second = 1; second <= 200; second++) {
            simulation.tickSeconds(1.0D);
            assertEquals(0, countEvents(simulation, SimulationEvent.Type.SPLIT));
            assertEquals(0, parent.splitsUsed());
            assertEquals(
                1,
                simulation.field()
                    .size());
            if (parent.splitCooldownSeconds() > 0.0D) {
                denialSecond = second;
                cooldownAtDenial = parent.splitCooldownSeconds();
                break;
            }
        }
        assertTrue("denial should happen once a split is otherwise eligible", denialSecond > 0);
        assertEquals(45.0D, cooldownAtDenial, 0.0D);
        assertTrue(
            parent.rotation()
                .strength() >= SupercellSplitPolicy.MIN_ROTATION_STRENGTH - 1.0E-9D);
        assertEquals(0, parent.splitsUsed());
        assertEquals(0, countEvents(simulation, SimulationEvent.Type.SPLIT));

        for (int second = 0; second < 20; second++) {
            simulation.tickSeconds(1.0D);
        }
        assertTrue(parent.splitCooldownSeconds() > 0.0D);
        assertTrue(parent.splitCooldownSeconds() <= 45.0D);
        assertEquals(0, parent.splitsUsed());
        assertEquals(
            1,
            simulation.field()
                .size());
    }

    @Test
    public void bunkersMotionIsDirectionalAndCappedByMaxMotionBlocksPerSecond() {
        HodographEnvironment clockwise = HodographEnvironment.clockwise();
        SimulationConfig uncappedConfig = matureSupercellConfig();
        WeatherSimulation uncappedSimulation = new WeatherSimulation(SEED, uncappedConfig, clockwise);
        Storm storm = uncappedSimulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        uncappedSimulation.tickSeconds(1.0D);
        assertEquals(MoverHand.RIGHT, storm.moverHand());
        WindVector right = storm.kinematics()
            .bunkersRightMover();
        double expectedVx = right.x * uncappedConfig.motionScale();
        double expectedVz = right.z * uncappedConfig.motionScale();
        double expectedSpeed = Math.hypot(expectedVx, expectedVz);
        assertTrue(expectedSpeed < uncappedConfig.maxMotionBlocksPerSecond());
        assertEquals(expectedVx, storm.vxBlocksPerSecond(), 1.0E-9D);
        assertEquals(expectedVz, storm.vzBlocksPerSecond(), 1.0E-9D);

        double speed = Math.hypot(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond());
        double surfaceX = clockwise.windXMps(0.0D, 0.0D, 0.0D);
        double surfaceZ = clockwise.windZMps(0.0D, 0.0D, 0.0D);
        double deviation = Math.abs(storm.vxBlocksPerSecond() * surfaceZ - storm.vzBlocksPerSecond() * surfaceX)
            / (speed * Math.hypot(surfaceX, surfaceZ));
        assertTrue("Bunkers motion should deviate from the surface wind direction", deviation > 0.5D);
        double alignment = Math.abs(storm.vxBlocksPerSecond() * right.z - storm.vzBlocksPerSecond() * right.x)
            / (speed * right.magnitude());
        assertTrue("motion should align with the Bunkers right mover", alignment < 1.0E-9D);

        WindVector left = storm.kinematics()
            .bunkersLeftMover();
        SimulationConfig cappedConfig = matureSupercellBuilder().maxMotionBlocksPerSecond(0.5D)
            .build();
        WeatherSimulation cappedSimulation = new WeatherSimulation(SEED, cappedConfig, clockwise);
        Storm capped = cappedSimulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        cappedSimulation.tickSeconds(1.0D);
        double cappedSpeed = Math.hypot(capped.vxBlocksPerSecond(), capped.vzBlocksPerSecond());
        assertEquals(0.5D, cappedSpeed, 1.0E-9D);
        assertEquals(right.x / right.magnitude() * 0.5D, capped.vxBlocksPerSecond(), 1.0E-9D);
        assertEquals(right.z / right.magnitude() * 0.5D, capped.vzBlocksPerSecond(), 1.0E-9D);

        HodographEnvironment backing = HodographEnvironment.backing();
        WeatherSimulation backingSimulation = new WeatherSimulation(SEED, matureSupercellConfig(), backing);
        Storm backingStorm = backingSimulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        backingSimulation.tickSeconds(1.0D);
        assertEquals(MoverHand.LEFT, backingStorm.moverHand());
        WindVector backingLeft = backingStorm.kinematics()
            .bunkersLeftMover();
        assertEquals(backingLeft.x * uncappedConfig.motionScale(), backingStorm.vxBlocksPerSecond(), 1.0E-9D);
        assertEquals(backingLeft.z * uncappedConfig.motionScale(), backingStorm.vzBlocksPerSecond(), 1.0E-9D);
        assertTrue(left.magnitude() > 0.0D);
    }

    @Test
    public void fixedStepBatchingReproducesSplitOutcome() {
        SimulationConfig config = matureSupercellBuilder().maxStepSeconds(0.1D)
            .build();
        WeatherSimulation coarse = new WeatherSimulation(SEED, config, HodographEnvironment.clockwise());
        WeatherSimulation fine = new WeatherSimulation(SEED, config, HodographEnvironment.clockwise());
        coarse.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        fine.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);

        coarse.tickSeconds(120.0D);
        for (int i = 0; i < 1200; i++) {
            fine.tickSeconds(0.1D);
        }

        int coarseSplits = countEvents(coarse, SimulationEvent.Type.SPLIT);
        assertEquals(coarseSplits, countEvents(fine, SimulationEvent.Type.SPLIT));
        assertTrue(coarseSplits >= 1);
        assertEquals(
            coarse.field()
                .size(),
            fine.field()
                .size());
        assertEquals(
            coarse.events()
                .size(),
            fine.events()
                .size());
        for (int i = 0; i < coarse.events()
            .size(); i++) {
            SimulationEvent a = coarse.events()
                .get(i);
            SimulationEvent b = fine.events()
                .get(i);
            assertEquals(a.type, b.type);
            assertEquals(a.timeSeconds, b.timeSeconds, 1.0E-9D);
            assertEquals(a.stormId, b.stormId);
            assertEquals(a.otherStormId, b.otherStormId);
            assertEquals(a.x, b.x, 1.0E-9D);
            assertEquals(a.z, b.z, 1.0E-9D);
            assertEquals(a.detail, b.detail);
        }
        for (Storm a : coarse.field()
            .storms()) {
            Storm b = stormById(fine, a.id());
            assertNotNull(b);
            assertEquals(a.mode(), b.mode());
            assertEquals(a.stage(), b.stage());
            assertEquals(a.moverHand(), b.moverHand());
            assertEquals(a.splitGeneration(), b.splitGeneration());
            assertEquals(a.splitsUsed(), b.splitsUsed());
            assertEquals(a.x(), b.x(), 1.0E-9D);
            assertEquals(a.z(), b.z(), 1.0E-9D);
            assertEquals(
                a.rotation()
                    .stage(),
                b.rotation()
                    .stage());
            assertEquals(
                a.rotation()
                    .strength(),
                b.rotation()
                    .strength(),
                1.0E-9D);
            assertEquals(
                a.rotation()
                    .hookEcho01(),
                b.rotation()
                    .hookEcho01(),
                1.0E-9D);
            assertEquals(
                a.rotation()
                    .rfdNotch01(),
                b.rotation()
                    .rfdNotch01(),
                1.0E-9D);
            assertEquals(
                a.rotation()
                    .wallCloud01(),
                b.rotation()
                    .wallCloud01(),
                1.0E-9D);
            assertEquals(
                a.rotation()
                    .overshootingTop01(),
                b.rotation()
                    .overshootingTop01(),
                1.0E-9D);
            assertEquals(
                a.evolution()
                    .transitionCount(),
                b.evolution()
                    .transitionCount());
        }
    }

    @Test
    public void splitDoesNotConsumeSpawnRandomState() {
        SimulationConfig config = matureSupercellConfig();
        WeatherSimulation simulation = new WeatherSimulation(SEED, config, HodographEnvironment.clockwise());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        simulation.tickSeconds(50.0D);
        assertEquals(0, countEvents(simulation, SimulationEvent.Type.SPLIT));
        WeatherSnapshot before = simulation.snapshot();

        simulation.tickSeconds(10.0D);
        assertEquals(1, countEvents(simulation, SimulationEvent.Type.SPLIT));
        WeatherSnapshot after = simulation.snapshot();

        assertEquals(before.spawnRandomState, after.spawnRandomState);
        assertEquals(before.secondsUntilSpawn, after.secondsUntilSpawn, 0.0D);
        assertEquals(before.nextStormId + 1L, after.nextStormId);
    }

    @Test
    public void longRunSplitsRespectCapAndKeepIdsUnique() {
        SimulationConfig config = matureSupercellBuilder().maxSplitGeneration(3)
            .maxSplitsPerStorm(4)
            .splitCooldownSeconds(1.0D)
            .build();
        WeatherSimulation simulation = new WeatherSimulation(11L, config, HodographEnvironment.clockwise());
        for (int i = 0; i < 4; i++) {
            simulation.spawnMatureStorm(StormMode.SUPERCELL, i * 3000.0D, 0.0D);
        }
        int maxObservedSize = 0;
        for (int minute = 0; minute < 60; minute++) {
            simulation.tickSeconds(60.0D);
            int size = simulation.field()
                .size();
            maxObservedSize = Math.max(maxObservedSize, size);
            assertTrue("storm count must stay capped", size <= config.maxStorms());
            Set<Long> activeIds = new HashSet<Long>();
            for (Storm storm : simulation.field()
                .storms()) {
                assertTrue("active storm ids must be unique", activeIds.add(Long.valueOf(storm.id())));
                assertFiniteStorm(storm, config.maxMotionBlocksPerSecond());
                assertTrue(storm.splitGeneration() <= config.maxSplitGeneration());
                assertTrue(storm.splitsUsed() <= config.maxSplitsPerStorm());
            }
        }
        Set<Long> splitChildIds = new HashSet<Long>();
        int splits = 0;
        for (SimulationEvent event : simulation.events()) {
            if (event.type != SimulationEvent.Type.SPLIT) continue;
            splits++;
            assertTrue("split child ids must be unique", splitChildIds.add(Long.valueOf(event.otherStormId)));
            assertTrue(event.stormId != event.otherStormId);
        }
        assertTrue(splits > 0);
        assertTrue(
            simulation.events()
                .size() <= 4096);
        assertTrue("split count should stay bounded", splits <= 128);
        assertTrue(maxObservedSize <= config.maxStorms());
    }

    private static void assertHandSplit(SplitObservation observation, MoverHand expectedParent,
        MoverHand expectedChild) {
        assertNotNull("expected a split event", observation.event);
        assertNotNull("expected a split child", observation.child);
        assertEquals(expectedParent, observation.parentHand());
        assertEquals(expectedChild, observation.childHand());
        assertEquals(
            expectedParent,
            observation.childHand()
                .opposite());
        assertEquals(StormMode.SUPERCELL, observation.parent.mode());
        assertEquals(StormMode.SUPERCELL, observation.child.mode());
        assertEquals(1, observation.parent.splitsUsed());
        assertEquals(1, observation.child.splitGeneration());
        assertTrue(observation.event.detail.startsWith(expectedParent.name() + "->" + expectedChild.name()));
        assertTrue(observation.event.detail.contains("gen=1"));
    }

    private static void assertSameSplit(SplitObservation first, SplitObservation second) {
        assertNotNull(first.event);
        assertNotNull(second.event);
        assertEquals(first.second, second.second);
        assertEquals(first.event.type, second.event.type);
        assertEquals(first.event.timeSeconds, second.event.timeSeconds, 0.0D);
        assertEquals(first.event.stormId, second.event.stormId);
        assertEquals(first.event.otherStormId, second.event.otherStormId);
        assertEquals(first.event.x, second.event.x, 1.0E-9D);
        assertEquals(first.event.z, second.event.z, 1.0E-9D);
        assertEquals(first.event.detail, second.event.detail);
        assertEquals(first.parent.x(), second.parent.x(), 1.0E-9D);
        assertEquals(first.parent.z(), second.parent.z(), 1.0E-9D);
    }

    private static SplitObservation observeHandSplit(HodographEnvironment environment, int maxSeconds) {
        WeatherSimulation simulation = new WeatherSimulation(
            SEED,
            SupercellGoldenScenarioTest.longSingleCellConfig(12, 1.0D),
            environment);
        Storm parent = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        SimulationEvent split = null;
        Storm child = null;
        int splitSecond = -1;
        for (int second = 1; second <= maxSeconds && split == null; second++) {
            int eventStart = simulation.events()
                .size();
            simulation.tickSeconds(1.0D);
            for (int i = eventStart; i < simulation.events()
                .size(); i++) {
                SimulationEvent event = simulation.events()
                    .get(i);
                if (event.type != SimulationEvent.Type.SPLIT) continue;
                split = event;
                splitSecond = second;
                child = stormById(simulation, event.otherStormId);
                break;
            }
        }
        return new SplitObservation(parent, child, split, splitSecond);
    }

    private static SimulationEvent runUntilFirstSplit(WeatherSimulation simulation, long parentId, int maxSeconds) {
        for (int second = 1; second <= maxSeconds; second++) {
            int eventStart = simulation.events()
                .size();
            simulation.tickSeconds(1.0D);
            for (int i = eventStart; i < simulation.events()
                .size(); i++) {
                SimulationEvent event = simulation.events()
                    .get(i);
                if (event.type == SimulationEvent.Type.SPLIT && event.stormId == parentId) return event;
            }
        }
        return null;
    }

    private static int countEvents(WeatherSimulation simulation, SimulationEvent.Type type) {
        int count = 0;
        for (SimulationEvent event : simulation.events()) {
            if (event.type == type) count++;
        }
        return count;
    }

    private static Storm stormById(WeatherSimulation simulation, long id) {
        for (Storm storm : simulation.field()
            .storms()) {
            if (storm.id() == id) return storm;
        }
        return null;
    }

    private static SimulationConfig.Builder matureSupercellBuilder() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(12)
            .maxStepSeconds(1.0D);
    }

    private static SimulationConfig matureSupercellConfig() {
        return matureSupercellBuilder().build();
    }

    private static void assertFiniteStorm(Storm storm, double maxMotion) {
        assertTrue(Double.isFinite(storm.x()));
        assertTrue(Double.isFinite(storm.z()));
        assertTrue(Double.isFinite(storm.radiusMeters()));
        assertTrue(Double.isFinite(storm.intensity()));
        assertTrue(
            Double.isFinite(
                storm.rotation()
                    .strength()));
        assertTrue(
            Double.isFinite(
                storm.rotation()
                    .mesocycloneRadiusMeters()));
        assertTrue(
            storm.rotation()
                .strength() >= 0.0D
                && storm.rotation()
                    .strength() <= 1.0D);
        assertTrue(Double.isFinite(storm.vxBlocksPerSecond()));
        assertTrue(Double.isFinite(storm.vzBlocksPerSecond()));
        assertTrue(Math.hypot(storm.vxBlocksPerSecond(), storm.vzBlocksPerSecond()) <= maxMotion + 1.0E-9D);
        assertTrue(Double.isFinite(storm.splitCooldownSeconds()));
    }

    private static final class SplitObservation {

        private final Storm parent;
        private final Storm child;
        private final SimulationEvent event;
        private final int second;

        private SplitObservation(Storm parent, Storm child, SimulationEvent event, int second) {
            this.parent = parent;
            this.child = child;
            this.event = event;
            this.second = second;
        }

        private MoverHand parentHand() {
            return parent.moverHand();
        }

        private MoverHand childHand() {
            return child == null ? MoverHand.NONE : child.moverHand();
        }
    }
}
