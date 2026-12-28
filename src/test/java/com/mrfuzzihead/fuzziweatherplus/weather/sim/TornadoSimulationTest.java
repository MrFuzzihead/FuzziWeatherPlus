package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherSavedData;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SupercellGoldenScenarioTest.HodographEnvironment;

/** M6.2a Phase W3 integration tests for deterministic tornado simulation and persistence state. */
public class TornadoSimulationTest {

    private static final double EPS = 1.0E-9D;

    private static HodographEnvironment golden() {
        return HodographEnvironment.clockwise();
    }

    private static SimulationConfig.Builder favorableBuilder(int maxStorms, double maxStepSeconds) {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxSplitsPerStorm(0)
            .maxStorms(maxStorms)
            .maxStepSeconds(maxStepSeconds)
            .singleCellProfile(StormProfile.singleCell(3000.0D, 3600.0D, 0.20D, 0.75D, 120.0D, 300.0D, 0.60D, 0.80D))
            .tornadoesEnabled(true)
            .tornadoGenesisForcingThreshold(0.12D)
            .tornadoMaintainForcingThreshold(0.08D)
            .tornadoDecayForcingThreshold(0.04D)
            .tornadoGenesisDwellSeconds(20.0D)
            .tornadoGenesisCooldownSeconds(120.0D)
            .tornadoMinSrh0to1(60.0D)
            .tornadoMinBulkShearMps(15.0D)
            .tornadoMinRotation(0.55D)
            .tornadoMinRfd(0.05D)
            .tornadoMinMoisture(0.35D);
    }

    private static Tornado tickUntilTornado(WeatherSimulation simulation, int maxSeconds) {
        for (int second = 0; second < maxSeconds; second++) {
            simulation.tickSeconds(1.0D);
            if (!simulation.tornados()
                .isEmpty()) {
                return simulation.tornados()
                    .get(0);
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

    private static SimulationEvent eventOfType(WeatherSimulation simulation, SimulationEvent.Type type) {
        for (SimulationEvent event : simulation.events()) {
            if (event.type == type) return event;
        }
        return null;
    }

    private static void assertTornadoStateEquals(Tornado expected, Tornado actual) {
        assertNotNull(actual);
        assertEquals(expected.id(), actual.id());
        assertEquals(expected.parentStormId(), actual.parentStormId());
        assertEquals(expected.x(), actual.x(), EPS);
        assertEquals(expected.z(), actual.z(), EPS);
        assertEquals(expected.vxBlocksPerSecond(), actual.vxBlocksPerSecond(), EPS);
        assertEquals(expected.vzBlocksPerSecond(), actual.vzBlocksPerSecond(), EPS);
        assertEquals(expected.ageSeconds(), actual.ageSeconds(), EPS);
        assertEquals(expected.stage(), actual.stage());
        assertEquals(expected.stageSeconds(), actual.stageSeconds(), EPS);
        assertEquals(expected.conditionSeconds(), actual.conditionSeconds(), EPS);
        assertEquals(expected.parentLostSeconds(), actual.parentLostSeconds(), EPS);
        assertEquals(expected.strength(), actual.strength(), EPS);
        assertEquals(expected.radiusMeters(), actual.radiusMeters(), EPS);
        assertEquals(expected.heightMeters(), actual.heightMeters(), EPS);
        assertEquals(expected.tiltX(), actual.tiltX(), EPS);
        assertEquals(expected.tiltZ(), actual.tiltZ(), EPS);
        assertEquals(expected.condensation01(), actual.condensation01(), EPS);
        assertEquals(expected.windMps(), actual.windMps(), EPS);
        assertEquals(expected.peakWindMps(), actual.peakWindMps(), EPS);
        assertEquals(expected.forcing01(), actual.forcing01(), EPS);
        assertEquals(expected.pathDistanceMeters(), actual.pathDistanceMeters(), EPS);
        assertEquals(expected.pathPhase(), actual.pathPhase(), EPS);
        assertEquals(expected.transitionCount(), actual.transitionCount());
        assertEquals(expected.offscreenSeconds(), actual.offscreenSeconds(), EPS);
        assertEquals(expected.maxLifetimeSeconds(), actual.maxLifetimeSeconds(), EPS);
        assertEquals(expected.lastReason(), actual.lastReason());
        assertEquals(expected.finished(), actual.finished());
        assertEquals(expected.finishReason(), actual.finishReason());
    }

    private static void assertGenesisEquals(Tornadogenesis expected, Tornadogenesis actual) {
        assertEquals(expected.dwellSeconds(), actual.dwellSeconds(), EPS);
        assertEquals(expected.cooldownSeconds(), actual.cooldownSeconds(), EPS);
        assertEquals(expected.spawnedCount(), actual.spawnedCount());
        assertEquals(expected.pendingRequest(), actual.pendingRequest());
        assertEquals(expected.configuredCooldownSeconds(), actual.configuredCooldownSeconds(), EPS);
    }

    private static Tornadogenesis.Input favorableGenesisInput(SimulationConfig config) {
        TornadoForcing.Result favorable = new TornadoForcing.Result(
            1.0D,
            1.0D,
            1.0D,
            1.0D,
            1.0D,
            1.0D,
            1.0D,
            1.0D,
            0.9D,
            0.9D,
            0.9D,
            true,
            "eligible");
        return new Tornadogenesis.Input(favorable, config);
    }

    @Test
    public void noGenesisWithoutEligibleSupercellProfileOrConfig() {
        SimulationConfig disabled = favorableBuilder(4, 1.0D).tornadoesEnabled(false)
            .build();
        WeatherSimulation simDisabled = new WeatherSimulation(42L, disabled, golden());
        Storm disabledParent = simDisabled.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        simDisabled.tickSeconds(300.0D);
        assertTrue(
            simDisabled.tornados()
                .isEmpty());
        assertEquals(0, countEvents(simDisabled, SimulationEvent.Type.TORNADO_GENESIS));
        assertEquals(
            0,
            disabledParent.tornadogenesis()
                .spawnedCount());

        WeatherSimulation simNoProfile = new WeatherSimulation(
            42L,
            favorableBuilder(4, 1.0D).build(),
            new ConstantStormEnvironment(8.0D, 2.0D, 0.8D));
        Storm noProfileParent = simNoProfile.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        simNoProfile.tickSeconds(300.0D);
        assertTrue(
            simNoProfile.tornados()
                .isEmpty());
        assertEquals(0, countEvents(simNoProfile, SimulationEvent.Type.TORNADO_GENESIS));
        assertEquals(
            0,
            noProfileParent.tornadogenesis()
                .spawnedCount());

        WeatherSimulation simSingle = new WeatherSimulation(
            42L,
            favorableBuilder(4, 1.0D).build(),
            new ConstantStormEnvironment(8.0D, 2.0D, 0.8D));
        simSingle.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        simSingle.tickSeconds(300.0D);
        assertTrue(
            simSingle.tornados()
                .isEmpty());
        assertEquals(0, countEvents(simSingle, SimulationEvent.Type.TORNADO_GENESIS));
    }

    @Test
    public void favorableMatureSupercellSpawnsExactlyOneLinkedTornadoWithoutDrawingRng() {
        WeatherSimulation simulation = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertEquals(
            1,
            simulation.config()
                .tornadoMaxActivePerSupercell());
        WeatherSnapshot before = simulation.snapshot();
        long spawnRandomBefore = before.spawnRandomState;
        long nextStormIdBefore = simulation.nextStormId();

        Tornado tornado = tickUntilTornado(simulation, 300);
        assertNotNull(tornado);
        assertEquals(1, countEvents(simulation, SimulationEvent.Type.TORNADO_GENESIS));
        assertEquals(
            1,
            simulation.tornados()
                .size());
        assertEquals(2L, simulation.nextTornadoId());
        assertEquals(
            tornado.id(),
            simulation.tornados()
                .get(0)
                .id());
        assertEquals(tornado, simulation.tornadoById(tornado.id()));
        assertEquals(parent.id(), tornado.parentStormId());
        assertEquals(TornadoStage.NASCENT, tornado.stage());
        assertEquals(
            1,
            parent.tornadogenesis()
                .spawnedCount());

        SimulationEvent genesis = eventOfType(simulation, SimulationEvent.Type.TORNADO_GENESIS);
        assertNotNull(genesis);
        assertEquals(parent.id(), genesis.stormId);
        assertEquals(tornado.id(), genesis.otherStormId);
        assertEquals(tornado.x(), genesis.x, EPS);
        assertEquals(tornado.z(), genesis.z, EPS);
        assertTrue(genesis.detail.contains("RIGHT"));
        assertTrue(genesis.detail.contains("NASCENT"));
        assertTrue(genesis.detail.contains("ef="));

        for (int second = 0; second < 200; second++) {
            simulation.tickSeconds(1.0D);
        }
        assertEquals(1, countEvents(simulation, SimulationEvent.Type.TORNADO_GENESIS));
        assertEquals(
            1,
            simulation.tornados()
                .size());
        assertEquals(2L, simulation.nextTornadoId());
        assertEquals(
            1,
            parent.tornadogenesis()
                .spawnedCount());
        WeatherSnapshot after = simulation.snapshot();
        assertEquals(spawnRandomBefore, after.spawnRandomState);
        assertEquals(nextStormIdBefore, simulation.nextStormId());
    }

    @Test
    public void tornadoStageAdvancesAndTracksParentWithinBoundedOffset() {
        WeatherSimulation simulation = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Tornado tornado = tickUntilTornado(simulation, 300);
        assertNotNull(tornado);

        for (int second = 0; second < 300 && tornado.stage()
            .ordinal() < TornadoStage.ORGANIZING.ordinal(); second++) {
            simulation.tickSeconds(1.0D);
            assertTrue(Double.isFinite(tornado.x()));
            assertTrue(Double.isFinite(tornado.z()));
            assertTrue(Double.isFinite(tornado.strength()));
            assertTrue(tornado.strength() >= 0.0D && tornado.strength() <= 1.0D);
            assertTrue(tornado.peakWindMps() >= 0.0D && tornado.peakWindMps() <= 200.0D);
            assertEquals(TornadoIntensity.fromPeakWindMps(tornado.peakWindMps()), tornado.intensity());
            assertNotNull(tornado.currentIntensity());
            double meso = parent.rotation()
                .mesocycloneRadiusMeters();
            double maxTrack = Math.max(0.0D, Math.min(0.85D * parent.radiusMeters(), 1.25D * meso + 40.0D));
            double hardTrack = Tornado.MAX_TRACK_HARD_FACTOR * maxTrack;
            double offset = Math.hypot(tornado.x() - parent.x(), tornado.z() - parent.z());
            assertTrue("tornado offset " + offset + " exceeded " + hardTrack, offset <= hardTrack + 1.0E-6D);
        }

        assertTrue(
            tornado.stage()
                .ordinal() >= TornadoStage.ORGANIZING.ordinal());
        assertEquals(TornadoStage.ORGANIZING, tornado.stage());
        assertTrue(tornado.transitionCount() >= 1);
        assertEquals(0.0D, tornado.offscreenSeconds(), EPS);
        SimulationEvent stageEvent = eventOfType(simulation, SimulationEvent.Type.TORNADO_STAGE);
        assertNotNull(stageEvent);
        assertEquals(parent.id(), stageEvent.stormId);
        assertEquals(tornado.id(), stageEvent.otherStormId);
        assertTrue(stageEvent.detail.contains("ORGANIZING"));
    }

    @Test
    public void tornadoDecaysWhenParentWeakensAndNotifiesGenesisCooldown() {
        HodographEnvironment environment = golden();
        WeatherSimulation simulation = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), environment);
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Tornado tornado = tickUntilTornado(simulation, 300);
        assertNotNull(tornado);
        simulation.tickSeconds(20.0D);

        environment.setCapeJPerKg(200.0D);
        environment.setBulkShearMps(2.0D);
        environment.setMoistureSupply(0.05D);
        for (int second = 0; second < 300 && !simulation.tornados()
            .isEmpty(); second++) {
            simulation.tickSeconds(1.0D);
        }

        assertTrue(
            simulation.tornados()
                .isEmpty());
        assertEquals(1, countEvents(simulation, SimulationEvent.Type.TORNADO_DISSIPATED));
        SimulationEvent dissipated = eventOfType(simulation, SimulationEvent.Type.TORNADO_DISSIPATED);
        assertNotNull(dissipated);
        assertEquals(parent.id(), dissipated.stormId);
        assertEquals(tornado.id(), dissipated.otherStormId);
        assertTrue(dissipated.detail.contains("ef="));
        assertTrue(parent.active());
        assertTrue(
            parent.tornadogenesis()
                .cooldownSeconds() > 0.0D);
        assertTrue(
            parent.tornadogenesis()
                .cooldownSeconds()
                <= simulation.config()
                    .tornadoGenesisCooldownSeconds() + EPS);
    }

    @Test
    public void orphanedTornadoPausesOffscreenAfterParentDeactivates() {
        WeatherSimulation simulation = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Tornado tornado = tickUntilTornado(simulation, 300);
        assertNotNull(tornado);
        simulation.tickSeconds(10.0D);
        double ageBefore = tornado.ageSeconds();
        double xBefore = tornado.x();
        double zBefore = tornado.z();

        parent.deactivate(-1L);
        simulation.tickSeconds(1.0D);

        assertTrue(
            simulation.field()
                .isEmpty());
        // A missing parent pauses the tornado offscreen instead of resetting its offscreen marker or growing.
        assertEquals(
            1,
            simulation.tornados()
                .size());
        assertFalse(tornado.simulated());
        assertTrue(tornado.offscreenSeconds() >= 1.0D);
        assertEquals(ageBefore, tornado.ageSeconds(), EPS);
        assertEquals(xBefore, tornado.x(), EPS);
        assertEquals(zBefore, tornado.z(), EPS);
        assertEquals(0, countEvents(simulation, SimulationEvent.Type.TORNADO_DISSIPATED));
    }

    @Test
    public void forcedSpawnRespectsCapsCooldownAndCounters() {
        // Active cap + cooldown + per-storm counter: one forced spawn blocks a second.
        WeatherSimulation capped = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        Storm cappedParent = capped.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Tornado first = capped.forceTornadoGenesis(cappedParent);
        assertNotNull(first);
        assertEquals(
            1,
            cappedParent.tornadogenesis()
                .spawnedCount());
        assertEquals(
            capped.config()
                .tornadoGenesisCooldownSeconds(),
            cappedParent.tornadogenesis()
                .cooldownSeconds(),
            EPS);
        assertFalse(
            cappedParent.tornadogenesis()
                .pendingRequest());
        assertNull(capped.forceTornadoGenesis(cappedParent));
        assertNull(capped.spawnTestTornado(cappedParent));

        // Per-storm counter alone blocks a second spawn when the active cap and cooldown would allow it.
        SimulationConfig counterConfig = favorableBuilder(4, 1.0D).tornadoMaxActivePerSupercell(2)
            .tornadoMaxPerStorm(1)
            .tornadoGenesisCooldownSeconds(0.0D)
            .build();
        WeatherSimulation counterSim = new WeatherSimulation(42L, counterConfig, golden());
        Storm counterParent = counterSim.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(counterSim.forceTornadoGenesis(counterParent));
        assertNull(counterSim.forceTornadoGenesis(counterParent));
        assertEquals(
            1,
            counterParent.tornadogenesis()
                .spawnedCount());

        // A genesis cooldown alone blocks the hook; a non-mature parent is also rejected.
        WeatherSimulation cooldownSim = new WeatherSimulation(
            42L,
            favorableBuilder(4, 1.0D).build(),
            new ConstantStormEnvironment(8.0D, 2.0D, 0.8D));
        Storm cooldownParent = cooldownSim.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        cooldownParent.tornadogenesis()
            .onTornadoEnded(60.0D);
        assertNull(cooldownSim.forceTornadoGenesis(cooldownParent));
        Storm youngParent = cooldownSim.spawnStorm(StormMode.SUPERCELL, 1000.0D, 0.0D);
        assertNotNull(youngParent);
        assertNull(cooldownSim.forceTornadoGenesis(youngParent));
    }

    @Test
    public void latchedPendingRequestDoesNotSpawnWhenForcingFails() {
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            favorableBuilder(4, 1.0D).build(),
            new ConstantStormEnvironment(8.0D, 2.0D, 0.8D));
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        // Latch a request with favorable forcing, then tick against an environment whose live forcing fails gates.
        parent.tornadogenesis()
            .update(20.0D, favorableGenesisInput(simulation.config()));
        assertTrue(
            parent.tornadogenesis()
                .pendingRequest());
        simulation.tickSeconds(1.0D);
        assertTrue(
            simulation.tornados()
                .isEmpty());
        assertEquals(0, countEvents(simulation, SimulationEvent.Type.TORNADO_GENESIS));
        assertFalse(
            parent.tornadogenesis()
                .pendingRequest());
        assertEquals(
            0,
            parent.tornadogenesis()
                .spawnedCount());
    }

    @Test
    public void splitResetsGenesisFreshAndAbsorbMergesGenesisState() {
        SimulationConfig config = favorableBuilder(4, 1.0D).build();
        Storm parent = new Storm(
            1L,
            StormProfile.forMode(StormMode.SUPERCELL),
            0.0D,
            0.0D,
            3000.0D,
            0.8D,
            250.0D,
            0.8D,
            0.0D,
            config.coreFraction(),
            PrecipitationType.RAIN);
        Tornadogenesis parentGenesis = parent.tornadogenesis();
        Tornadogenesis.Input input = favorableGenesisInput(config);

        parentGenesis.update(60.0D, input);
        assertTrue(parentGenesis.pendingRequest());
        assertTrue(parentGenesis.commit());
        parentGenesis.update(130.0D, input);
        assertTrue(parentGenesis.pendingRequest());
        assertTrue(parentGenesis.commit());
        assertEquals(2, parentGenesis.spawnedCount());
        assertEquals(config.tornadoGenesisCooldownSeconds(), parentGenesis.cooldownSeconds(), EPS);

        Storm child = Storm.createSplitChild(2L, parent, MoverHand.LEFT, 300.0D, 0.0D, config);
        Tornadogenesis childGenesis = child.tornadogenesis();
        assertFalse(childGenesis == parentGenesis);
        assertEquals(0, childGenesis.spawnedCount());
        assertEquals(0.0D, childGenesis.dwellSeconds(), EPS);
        assertFalse(childGenesis.pendingRequest());
        assertEquals(parentGenesis.cooldownSeconds(), childGenesis.cooldownSeconds(), EPS);
        assertEquals(parentGenesis.configuredCooldownSeconds(), childGenesis.configuredCooldownSeconds(), EPS);

        childGenesis.update(130.0D, input);
        assertTrue(childGenesis.pendingRequest());
        assertTrue(childGenesis.commit());
        assertEquals(1, childGenesis.spawnedCount());

        parent.absorb(child, config);
        assertFalse(child.active());
        assertEquals(2, parentGenesis.spawnedCount());
        assertEquals(config.tornadoGenesisCooldownSeconds(), parentGenesis.cooldownSeconds(), EPS);
        assertFalse(parentGenesis.pendingRequest());
    }

    @Test
    public void capDenialAndCooldownBlockThenAllowAnotherTornado() {
        WeatherSimulation simulation = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Tornado first = tickUntilTornado(simulation, 300);
        assertNotNull(first);
        assertNull(simulation.forceTornadoGenesis(parent));

        for (int second = 0; second < 200; second++) {
            simulation.tickSeconds(1.0D);
        }
        assertEquals(
            1,
            simulation.tornados()
                .size());
        assertEquals(1, countEvents(simulation, SimulationEvent.Type.TORNADO_GENESIS));
        assertEquals(
            1,
            parent.tornadogenesis()
                .spawnedCount());
        assertTrue(
            parent.tornadogenesis()
                .cooldownSeconds() > 0.0D);

        first.endNow();
        simulation.tickSeconds(1.0D);
        assertTrue(
            simulation.tornados()
                .isEmpty());
        assertEquals(1, countEvents(simulation, SimulationEvent.Type.TORNADO_DISSIPATED));
        assertTrue(
            parent.tornadogenesis()
                .cooldownSeconds() > 100.0D);

        for (int second = 0; second < 100; second++) {
            simulation.tickSeconds(1.0D);
        }
        assertTrue(
            simulation.tornados()
                .isEmpty());
        assertEquals(1, countEvents(simulation, SimulationEvent.Type.TORNADO_GENESIS));

        for (int second = 0; second < 80; second++) {
            simulation.tickSeconds(1.0D);
        }
        assertEquals(
            1,
            simulation.tornados()
                .size());
        assertEquals(2, countEvents(simulation, SimulationEvent.Type.TORNADO_GENESIS));
        assertTrue(simulation.nextTornadoId() >= 3L);
    }

    @Test
    public void fixedStepBatchingMatchesRepeatedSmallSteps() {
        SimulationConfig config = favorableBuilder(4, 0.1D).build();
        WeatherSimulation batched = new WeatherSimulation(42L, config, golden());
        WeatherSimulation stepped = new WeatherSimulation(42L, config, golden());
        Storm batchedParent = batched.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Storm steppedParent = stepped.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Tornado batchedTornado = batched.forceTornadoGenesis(batchedParent);
        Tornado steppedTornado = stepped.forceTornadoGenesis(steppedParent);
        assertNotNull(batchedTornado);
        assertNotNull(steppedTornado);

        batched.tickSeconds(120.0D);
        for (int step = 0; step < 1200; step++) {
            stepped.tickSeconds(0.1D);
        }

        assertEquals(batched.timeSeconds(), stepped.timeSeconds(), EPS);
        assertEquals(
            1,
            batched.tornados()
                .size());
        assertEquals(
            1,
            stepped.tornados()
                .size());
        assertEquals(batched.nextTornadoId(), stepped.nextTornadoId());
        assertEquals(
            batched.events()
                .size(),
            stepped.events()
                .size());
        assertEquals(batchedParent.x(), steppedParent.x(), EPS);
        assertEquals(batchedParent.z(), steppedParent.z(), EPS);
        assertTornadoStateEquals(batchedTornado, steppedTornado);
    }

    @Test
    public void emptyObserversPauseTornadoGrowthUntilBackInInterest() {
        WeatherSimulation simulation = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Tornado tornado = simulation.forceTornadoGenesis(parent);
        assertNotNull(tornado);
        simulation.tickSeconds(10.0D);
        double ageBefore = tornado.ageSeconds();
        double xBefore = tornado.x();
        double zBefore = tornado.z();
        double strengthBefore = tornado.strength();
        TornadoStage stageBefore = tornado.stage();

        simulation.tickSeconds(30.0D, Collections.<WeatherObserver>emptyList());
        assertFalse(parent.simulated());
        assertFalse(tornado.simulated());
        assertTrue(tornado.offscreenSeconds() >= 29.0D);
        assertEquals(ageBefore, tornado.ageSeconds(), EPS);
        assertEquals(xBefore, tornado.x(), EPS);
        assertEquals(zBefore, tornado.z(), EPS);
        assertEquals(strengthBefore, tornado.strength(), EPS);
        assertEquals(stageBefore, tornado.stage());

        simulation.tickSeconds(10.0D, Collections.singletonList(new WeatherObserver(parent.x(), parent.z())));
        assertTrue(parent.simulated());
        assertTrue(tornado.simulated());
        assertEquals(0.0D, tornado.offscreenSeconds(), EPS);
        assertTrue(tornado.ageSeconds() > ageBefore + 9.5D);
    }

    @Test
    public void snapshotMidLifeRestoreReproducesFutureTornadoStateAndEvents() {
        WeatherSimulation original = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        Storm parent = original.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Tornado tornado = tickUntilTornado(original, 300);
        assertNotNull(tornado);
        original.tickSeconds(20.0D);
        WeatherSnapshot snapshot = original.snapshot();
        int eventStart = original.events()
            .size();

        WeatherSimulation restored = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        restored.restore(snapshot);
        assertEquals(snapshot.nextTornadoId, restored.nextTornadoId());
        assertEquals(
            1,
            restored.tornados()
                .size());
        assertTornadoStateEquals(
            tornado,
            restored.tornados()
                .get(0));
        Storm restoredParent = restored.field()
            .storms()
            .get(0);
        StormSnapshot expectedStorm = snapshot.storms.get(0);
        assertEquals(
            expectedStorm.genesis.spawnedCount,
            restoredParent.tornadogenesis()
                .spawnedCount());
        assertEquals(
            expectedStorm.genesis.dwellSeconds,
            restoredParent.tornadogenesis()
                .dwellSeconds(),
            EPS);
        assertEquals(
            expectedStorm.genesis.cooldownSeconds,
            restoredParent.tornadogenesis()
                .cooldownSeconds(),
            EPS);

        for (int second = 0; second < 200; second++) {
            original.tickSeconds(1.0D);
            restored.tickSeconds(1.0D);
        }

        assertEquals(
            original.tornados()
                .size(),
            restored.tornados()
                .size());
        assertEquals(
            1,
            original.tornados()
                .size());
        assertTornadoStateEquals(
            original.tornados()
                .get(0),
            restored.tornados()
                .get(0));
        assertEquals(original.nextTornadoId(), restored.nextTornadoId());
        assertGenesisEquals(parent.tornadogenesis(), restoredParent.tornadogenesis());

        List<SimulationEvent> originalFuture = original.events()
            .subList(
                eventStart,
                original.events()
                    .size());
        List<SimulationEvent> restoredFuture = restored.events();
        assertEquals(originalFuture.size(), restoredFuture.size());
        boolean sawTornadoEvent = false;
        for (int i = 0; i < originalFuture.size(); i++) {
            SimulationEvent expected = originalFuture.get(i);
            SimulationEvent actual = restoredFuture.get(i);
            assertEquals(expected.type, actual.type);
            assertEquals(expected.timeSeconds, actual.timeSeconds, EPS);
            assertEquals(expected.stormId, actual.stormId);
            assertEquals(expected.otherStormId, actual.otherStormId);
            assertEquals(expected.x, actual.x, EPS);
            assertEquals(expected.z, actual.z, EPS);
            assertEquals(expected.detail, actual.detail);
            if (expected.isTornado()) sawTornadoEvent = true;
        }
        assertTrue("restored future should contain a tornado stage event", sawTornadoEvent);
    }

    @Test
    public void clearAndLegacyRestoreResetTornadoState() {
        WeatherSimulation simulation = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Tornado tornado = simulation.forceTornadoGenesis(parent);
        assertNotNull(tornado);
        simulation.tickSeconds(5.0D);
        WeatherSnapshot saved = simulation.snapshot();
        assertEquals(2L, saved.nextTornadoId);
        assertEquals(1, saved.tornados.size());

        simulation.clear();
        assertEquals(1L, simulation.nextTornadoId());
        assertTrue(
            simulation.tornados()
                .isEmpty());
        assertTrue(
            simulation.field()
                .isEmpty());
        assertEquals(0.0D, simulation.timeSeconds(), EPS);
        assertTrue(
            simulation.events()
                .isEmpty());

        simulation.restore(saved);
        assertEquals(2L, simulation.nextTornadoId());
        assertEquals(
            1,
            simulation.tornados()
                .size());
        assertEquals(
            tornado.id(),
            simulation.tornadoById(tornado.id())
                .id());
        assertTornadoStateEquals(tornado, simulation.tornadoById(tornado.id()));

        WeatherSnapshot legacy = new WeatherSnapshot(
            42L,
            0.0D,
            1L,
            0.0D,
            saved.spawnRandomState,
            0.0D,
            Collections.<StormSnapshot>emptyList(),
            Collections.<com.mrfuzzihead.fuzziweatherplus.climate.ColdPool.Snapshot>emptyList());
        simulation.restore(legacy);
        assertEquals(1L, simulation.nextTornadoId());
        assertTrue(
            simulation.tornados()
                .isEmpty());
        assertTrue(
            simulation.field()
                .isEmpty());
    }

    @Test
    public void matureDebugTornadoIsStrongVisibleAndStable() {
        WeatherSimulation simulation = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        Tornado tornado = simulation.spawnMatureTestTornado(parent);
        assertNotNull(tornado);
        assertEquals(TornadoStage.MATURE, tornado.stage());
        assertTrue(tornado.strength() >= 0.80D);
        assertTrue(tornado.condensation01() >= 0.70D);
        assertTrue(tornado.heightMeters() >= 50.0D);
        assertTrue(tornado.radiusMeters() >= 20.0D);
        assertTrue(tornado.peakWindMps() >= 50.0D);
        assertTrue(tornado.forcing01() >= 0.75D);
        SyncedTornado synced = new SyncedTornado(
            tornado.id(),
            tornado.parentStormId(),
            tornado.x(),
            tornado.z(),
            tornado.stage(),
            (float) tornado.strength(),
            (float) tornado.radiusMeters(),
            (float) tornado.heightMeters());
        assertTrue(
            TornadoProxyGeometry.boxesFor(synced, 64.0D, 192.0D)
                .size() >= 3);
        simulation.tickSeconds(30.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        assertEquals(TornadoStage.MATURE, tornado.stage());
        assertFalse(tornado.finished());
        assertTrue(tornado.strength() >= 0.75D);
        assertTrue(tornado.condensation01() >= 0.60D);
        assertEquals(
            1,
            simulation.tornados()
                .size());

        WeatherSimulation restored = new WeatherSimulation(42L, favorableBuilder(4, 1.0D).build(), golden());
        restored.restore(simulation.snapshot());
        assertEquals(
            1,
            restored.tornados()
                .size());
        Tornado restoredTornado = restored.tornados()
            .get(0);
        restored.tickSeconds(20.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        assertEquals(TornadoStage.MATURE, restoredTornado.stage());
        assertFalse(restoredTornado.finished());
        assertTrue(restoredTornado.strength() >= 0.75D);
        assertTrue(restoredTornado.condensation01() >= 0.60D);

        WeatherSavedData data = new WeatherSavedData("m63h-debug-tornado");
        data.setSnapshot(simulation.snapshot());
        NBTTagCompound tag = new NBTTagCompound();
        data.writeToNBT(tag);
        WeatherSavedData decoded = new WeatherSavedData("m63h-debug-tornado");
        decoded.readFromNBT(tag);
        assertNotNull(decoded.snapshot());
        assertFalse(decoded.snapshot().tornados.isEmpty());
        assertEquals(0.80D, decoded.snapshot().tornados.get(0).debugForcingOverride, 1.0E-9D);
    }
}
