package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

/**
 * Golden scenario for M6.1 supercell dynamics: one mature single cell in a fixed-seed, synthetic veering hodograph
 * environment must organize into a rotating, splitting supercell. The scenario also exercises snapshot restore and
 * observer-driven pausing.
 */
public class SupercellGoldenScenarioTest {

    private static final long SEED = 42L;

    @Test
    public void favorableVeeringScenarioPromotesRotatesSplitsAndRespectsCap() {
        WeatherSimulation simulation = new WeatherSimulation(
            SEED,
            longSingleCellConfig(2, 1.0D),
            HodographEnvironment.clockwise());
        Storm parent = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        assertNotNull(parent);
        assertEquals(StormMode.SINGLE_CELL, parent.mode());
        assertEquals(LifecycleStage.MATURE, parent.stage());
        double spawnStrength = parent.rotation()
            .updraftRotation01();

        int promotionSecond = -1;
        double promotionStrength = 0.0D;
        double promotionMesoRadius = 0.0D;
        int splitCount = 0;
        int firstSplitSecond = -1;
        long splitChildId = -1L;
        for (int second = 1; second <= 900; second++) {
            int eventStart = simulation.events()
                .size();
            simulation.tickSeconds(1.0D);
            assertTrue(
                "storm count must respect the configured cap",
                simulation.field()
                    .size() <= 2);

            if (promotionSecond < 0 && parent.mode() == StormMode.SUPERCELL) {
                promotionSecond = second;
                promotionStrength = parent.rotation()
                    .updraftRotation01();
                promotionMesoRadius = parent.rotation()
                    .mesocycloneRadiusMeters();
            }

            for (int i = eventStart; i < simulation.events()
                .size(); i++) {
                SimulationEvent event = simulation.events()
                    .get(i);
                if (event.type != SimulationEvent.Type.SPLIT) continue;
                splitCount++;
                if (firstSplitSecond >= 0) continue;
                firstSplitSecond = second;
                Storm child = stormById(simulation, event.otherStormId);
                assertNotNull("split child should exist immediately after the event", child);
                assertEquals(parent.id(), event.stormId);
                assertEquals(child.id(), event.otherStormId);
                assertEquals(StormMode.SUPERCELL, child.mode());
                assertEquals(MoverHand.RIGHT, parent.moverHand());
                assertEquals(MoverHand.LEFT, child.moverHand());
                assertEquals(
                    parent.moverHand()
                        .opposite(),
                    child.moverHand());
                assertEquals(1, parent.splitsUsed());
                assertEquals(0, child.splitsUsed());
                assertEquals(0, parent.splitGeneration());
                assertEquals(1, child.splitGeneration());
                assertTrue(event.detail.contains("RIGHT->LEFT"));
                assertTrue(event.detail.contains("gen=1"));

                double contact = simulation.config()
                    .mergeContactFraction() * (parent.radiusMeters() + child.radiusMeters());
                double dx = child.x() - parent.x();
                double dz = child.z() - parent.z();
                assertTrue("split child must be outside merge contact", dx * dx + dz * dz > contact * contact);
                splitChildId = child.id();
            }
        }

        assertTrue("mature single cell should promote to supercell", promotionSecond > 0);
        assertTrue("supercell should split in the favorable scenario", splitCount >= 1);
        assertTrue("split must happen after promotion", firstSplitSecond > promotionSecond);
        assertEquals(StormMode.SUPERCELL, parent.mode());
        assertEquals(LifecycleStage.MATURE, parent.stage());
        assertTrue(
            "rotation should grow after promotion",
            parent.rotation()
                .updraftRotation01() > promotionStrength + 0.25D);
        assertTrue(
            "rotation should grow after promotion",
            parent.rotation()
                .updraftRotation01() > spawnStrength);
        assertTrue(
            "mesocyclone radius should grow after promotion",
            parent.rotation()
                .mesocycloneRadiusMeters() > promotionMesoRadius);
        assertTrue(
            "hook echo should become visible",
            parent.rotation()
                .hookEcho01() > 0.0D);
        assertTrue(
            "RFD notch should become visible",
            parent.rotation()
                .rfdNotch01() > 0.0D);
        assertTrue(
            "wall cloud should become visible",
            parent.rotation()
                .wallCloud01() > 0.0D);
        assertTrue(
            "overshooting top should become visible",
            parent.rotation()
                .overshootingTop01() > 0.0D);
        assertEquals(
            2,
            simulation.field()
                .size());
        Storm child = stormById(simulation, splitChildId);
        assertNotNull(child);
        assertTrue(child.active());
        assertEquals(1, child.splitGeneration());
    }

    @Test
    public void snapshotMidLifeRestoreReproducesFutureAndSplitSequence() {
        WeatherSimulation original = new WeatherSimulation(
            SEED,
            longSingleCellConfig(2, 1.0D),
            HodographEnvironment.clockwise());
        Storm originalParent = original.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        for (int i = 0; i < 420; i++) {
            original.tickSeconds(1.0D);
        }
        assertEquals(StormMode.SUPERCELL, originalParent.mode());
        assertEquals(
            StormRotation.Stage.MATURE,
            originalParent.rotation()
                .stage());
        assertTrue(
            originalParent.rotation()
                .strength() > 0.5D);

        WeatherSnapshot snapshot = original.snapshot();
        int originalEventStart = original.events()
            .size();

        WeatherSimulation restored = new WeatherSimulation(
            SEED,
            longSingleCellConfig(2, 1.0D),
            HodographEnvironment.clockwise());
        restored.restore(snapshot);
        assertEquals(
            original.field()
                .size(),
            restored.field()
                .size());

        for (int i = 0; i < 500; i++) {
            original.tickSeconds(1.0D);
            restored.tickSeconds(1.0D);
        }

        assertEquals(
            original.field()
                .size(),
            restored.field()
                .size());
        assertEquals(original.nextStormId(), restored.nextStormId());
        for (Storm expected : original.field()
            .storms()) {
            Storm actual = stormById(restored, expected.id());
            assertNotNull("restored storm " + expected.id(), actual);
            assertStormEquivalent(expected, actual);
        }

        List<SimulationEvent> originalFuture = original.events()
            .subList(
                originalEventStart,
                original.events()
                    .size());
        List<SimulationEvent> restoredFuture = restored.events();
        assertEquals(originalFuture.size(), restoredFuture.size());
        assertTrue("future must contain a split", !originalFuture.isEmpty());
        boolean sawSplit = false;
        for (int i = 0; i < originalFuture.size(); i++) {
            SimulationEvent expected = originalFuture.get(i);
            SimulationEvent actual = restoredFuture.get(i);
            assertEquals(expected.type, actual.type);
            assertEquals(expected.timeSeconds, actual.timeSeconds, 1.0E-9D);
            assertEquals(expected.stormId, actual.stormId);
            assertEquals(expected.otherStormId, actual.otherStormId);
            assertEquals(expected.x, actual.x, 1.0E-9D);
            assertEquals(expected.z, actual.z, 1.0E-9D);
            assertEquals(expected.detail, actual.detail);
            if (expected.type == SimulationEvent.Type.SPLIT) sawSplit = true;
        }
        assertTrue("restored future should reproduce the split event", sawSplit);
    }

    @Test
    public void emptyObserversPauseSupercellWithoutRotationGrowthOrSplit() {
        WeatherSimulation simulation = new WeatherSimulation(
            SEED,
            longSingleCellConfig(2, 1.0D),
            HodographEnvironment.clockwise());
        Storm storm = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        for (int i = 0; i < 420; i++) {
            simulation.tickSeconds(1.0D);
        }
        assertEquals(StormMode.SUPERCELL, storm.mode());
        double strengthBefore = storm.rotation()
            .strength();
        assertTrue(strengthBefore > 0.5D);
        double mesoRadiusBefore = storm.rotation()
            .mesocycloneRadiusMeters();
        double hookBefore = storm.rotation()
            .hookEcho01();
        double xBefore = storm.x();
        double zBefore = storm.z();
        int eventsBefore = simulation.events()
            .size();

        List<WeatherObserver> noObservers = Collections.emptyList();
        for (int i = 0; i < 600; i++) {
            simulation.tickSeconds(1.0D, noObservers);
        }

        assertEquals(
            eventsBefore,
            simulation.events()
                .size());
        assertEquals(
            1,
            simulation.field()
                .size());
        assertFalse(storm.simulated());
        assertTrue(storm.offscreenSeconds() >= 600.0D - 1.0E-9D);
        assertEquals(StormMode.SUPERCELL, storm.mode());
        assertEquals(0, storm.splitsUsed());
        assertEquals(0, storm.splitGeneration());
        assertEquals(
            strengthBefore,
            storm.rotation()
                .strength(),
            0.0D);
        assertEquals(
            mesoRadiusBefore,
            storm.rotation()
                .mesocycloneRadiusMeters(),
            0.0D);
        assertEquals(
            hookBefore,
            storm.rotation()
                .hookEcho01(),
            0.0D);
        assertEquals(xBefore, storm.x(), 0.0D);
        assertEquals(zBefore, storm.z(), 0.0D);
    }

    @Test
    public void emptyObserversFromSpawnKeepStormDormant() {
        WeatherSimulation simulation = new WeatherSimulation(
            SEED,
            longSingleCellConfig(2, 1.0D),
            HodographEnvironment.clockwise());
        Storm storm = simulation.spawnMatureStorm(StormMode.SINGLE_CELL, 0.0D, 0.0D);
        double xBefore = storm.x();
        double zBefore = storm.z();
        int eventsBefore = simulation.events()
            .size();

        List<WeatherObserver> noObservers = Collections.emptyList();
        for (int i = 0; i < 700; i++) {
            simulation.tickSeconds(1.0D, noObservers);
        }

        assertEquals(
            eventsBefore,
            simulation.events()
                .size());
        assertEquals(
            1,
            simulation.field()
                .size());
        assertFalse(storm.simulated());
        assertEquals(StormMode.SINGLE_CELL, storm.mode());
        assertEquals(MoverHand.NONE, storm.moverHand());
        assertEquals(
            0.0D,
            storm.rotation()
                .strength(),
            0.0D);
        assertEquals(xBefore, storm.x(), 0.0D);
        assertEquals(zBefore, storm.z(), 0.0D);
        assertEquals(0, storm.splitsUsed());
    }

    private static void assertStormEquivalent(Storm expected, Storm actual) {
        assertEquals(expected.id(), actual.id());
        assertEquals(expected.mode(), actual.mode());
        assertEquals(expected.stage(), actual.stage());
        assertEquals(expected.moverHand(), actual.moverHand());
        assertEquals(expected.splitGeneration(), actual.splitGeneration());
        assertEquals(expected.splitsUsed(), actual.splitsUsed());
        assertEquals(expected.splitCooldownSeconds(), actual.splitCooldownSeconds(), 1.0E-9D);
        assertEquals(expected.ageSeconds(), actual.ageSeconds(), 1.0E-9D);
        assertEquals(expected.lifetimeSeconds(), actual.lifetimeSeconds(), 1.0E-9D);
        assertEquals(expected.x(), actual.x(), 1.0E-9D);
        assertEquals(expected.z(), actual.z(), 1.0E-9D);
        assertEquals(
            expected.rotation()
                .stage(),
            actual.rotation()
                .stage());
        assertEquals(
            expected.rotation()
                .strength(),
            actual.rotation()
                .strength(),
            1.0E-9D);
        assertEquals(
            expected.rotation()
                .mesocycloneRadiusMeters(),
            actual.rotation()
                .mesocycloneRadiusMeters(),
            1.0E-9D);
        assertEquals(
            expected.rotation()
                .occlusion01(),
            actual.rotation()
                .occlusion01(),
            1.0E-9D);
        assertEquals(
            expected.rotation()
                .hookEcho01(),
            actual.rotation()
                .hookEcho01(),
            1.0E-9D);
        assertEquals(
            expected.rotation()
                .rfdNotch01(),
            actual.rotation()
                .rfdNotch01(),
            1.0E-9D);
        assertEquals(
            expected.rotation()
                .wallCloud01(),
            actual.rotation()
                .wallCloud01(),
            1.0E-9D);
        assertEquals(
            expected.rotation()
                .overshootingTop01(),
            actual.rotation()
                .overshootingTop01(),
            1.0E-9D);
        assertEquals(
            expected.kinematics()
                .available(),
            actual.kinematics()
                .available());
        assertEquals(
            expected.evolution()
                .mode(),
            actual.evolution()
                .mode());
        assertEquals(
            expected.evolution()
                .transitionCount(),
            actual.evolution()
                .transitionCount());
    }

    private static Storm stormById(WeatherSimulation simulation, long id) {
        for (Storm storm : simulation.field()
            .storms()) {
            if (storm.id() == id) return storm;
        }
        return null;
    }

    /** Config with a long-lived single cell so a mature storm can organize and split before dissipation. */
    static SimulationConfig longSingleCellConfig(int maxStorms, double maxStepSeconds) {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(maxStorms)
            .maxStepSeconds(maxStepSeconds)
            .singleCellProfile(StormProfile.singleCell(3000.0D, 3600.0D, 0.20D, 0.75D, 120.0D, 300.0D, 0.60D, 0.80D))
            .build();
    }

    /**
     * Synthetic hodograph environment for M6.1 tests. Wind components are in metres per second toward +X and +Z at
     * 0, 1, 3 and 6 km AGL. The default environment is the clockwise/veering profile; factories provide backing,
     * unidirectional, weak-veering and low-SRH variants sharing the same warm, moist, unstable surface conditions.
     */
    static final class HodographEnvironment implements StormEnvironment {

        static final double[] HEIGHTS = { 0.0D, 1000.0D, 3000.0D, 6000.0D };

        static final double[] CLOCKWISE_X = { 0.0D, 6.0D, 16.0D, 28.0D };
        static final double[] CLOCKWISE_Z = { 12.0D, 12.0D, 7.0D, 0.0D };

        static final double[] BACKING_X = { 15.0D, 6.0D, 4.0D, 33.0D };
        static final double[] BACKING_Z = { 1.0D, 1.0D, 2.0D, 26.0D };

        static final double[] UNIDIRECTIONAL_X = { 2.0D, 10.0D, 20.0D, 30.0D };
        static final double[] UNIDIRECTIONAL_Z = { 0.0D, 0.0D, 0.0D, 0.0D };

        static final double[] WEAK_DIRECTIONAL_X = { 0.0D, 12.0D, 12.0D, 22.0D };
        static final double[] WEAK_DIRECTIONAL_Z = { 30.0D, 30.0D, 28.0D, 50.0D };

        static final double[] WEAK_VEERING_X = { 0.0D, 12.0D, 16.0D, 26.0D };
        static final double[] WEAK_VEERING_Z = { 30.0D, 30.0D, 28.0D, 50.0D };

        static final double[] LOW_SRH_X = { 0.0D, 8.0D, 10.0D, 32.0D };
        static final double[] LOW_SRH_Z = { 30.0D, 30.0D, 18.0D, 30.0D };

        static final double[] UNIFORM_X = { 5.0D, 5.0D, 5.0D, 5.0D };
        static final double[] UNIFORM_Z = { 10.0D, 10.0D, 10.0D, 10.0D };

        private VerticalWindProfile profile;
        private double capeJPerKg;
        private double bulkShearMps;
        private double moistureSupply;
        private double temperature;
        private double instability;
        private double frontLift;
        private final StormMode preferredMode;
        private long profileCalls;

        private HodographEnvironment(VerticalWindProfile profile, double capeJPerKg, double bulkShearMps,
            double moistureSupply, double temperature, double instability, double frontLift, StormMode preferredMode) {
            this.profile = profile;
            this.capeJPerKg = capeJPerKg;
            this.bulkShearMps = bulkShearMps;
            this.moistureSupply = moistureSupply;
            this.temperature = temperature;
            this.instability = instability;
            this.frontLift = frontLift;
            this.preferredMode = preferredMode;
        }

        static HodographEnvironment clockwise() {
            return new HodographEnvironment(
                profile(CLOCKWISE_X, CLOCKWISE_Z),
                2200.0D,
                30.0D,
                0.9D,
                0.75D,
                0.9D,
                0.7D,
                StormMode.SUPERCELL);
        }

        static HodographEnvironment backing() {
            return new HodographEnvironment(
                profile(BACKING_X, BACKING_Z),
                2200.0D,
                30.0D,
                0.9D,
                0.75D,
                0.9D,
                0.7D,
                StormMode.SUPERCELL);
        }

        static HodographEnvironment unidirectional() {
            return new HodographEnvironment(
                profile(UNIDIRECTIONAL_X, UNIDIRECTIONAL_Z),
                2200.0D,
                30.0D,
                0.9D,
                0.75D,
                0.9D,
                0.7D,
                StormMode.SUPERCELL);
        }

        static HodographEnvironment weakDirectionalShear() {
            return new HodographEnvironment(
                profile(WEAK_DIRECTIONAL_X, WEAK_DIRECTIONAL_Z),
                2200.0D,
                30.0D,
                0.9D,
                0.75D,
                0.9D,
                0.7D,
                StormMode.SUPERCELL);
        }

        static HodographEnvironment weakVeering() {
            return new HodographEnvironment(
                profile(WEAK_VEERING_X, WEAK_VEERING_Z),
                3000.0D,
                30.0D,
                0.9D,
                0.75D,
                0.9D,
                0.7D,
                StormMode.SUPERCELL);
        }

        static HodographEnvironment uniform() {
            return new HodographEnvironment(
                profile(UNIFORM_X, UNIFORM_Z),
                2200.0D,
                30.0D,
                0.9D,
                0.75D,
                0.9D,
                0.7D,
                StormMode.SUPERCELL);
        }

        static HodographEnvironment lowSrh() {
            return new HodographEnvironment(
                profile(LOW_SRH_X, LOW_SRH_Z),
                3000.0D,
                30.0D,
                0.9D,
                0.75D,
                0.9D,
                0.7D,
                StormMode.SUPERCELL);
        }

        static VerticalWindProfile profile(double[] windX, double[] windZ) {
            return new VerticalWindProfile(HEIGHTS, windX, windZ);
        }

        VerticalWindProfile profile() {
            return profile;
        }

        void setProfile(VerticalWindProfile profile) {
            this.profile = profile;
        }

        void setCapeJPerKg(double value) {
            this.capeJPerKg = value;
        }

        void setBulkShearMps(double value) {
            this.bulkShearMps = value;
        }

        void setMoistureSupply(double value) {
            this.moistureSupply = value;
        }

        long profileCalls() {
            return profileCalls;
        }

        void resetProfileCalls() {
            profileCalls = 0L;
        }

        @Override
        public double windXMps(double x, double z, double timeSeconds) {
            return profile.surface().x;
        }

        @Override
        public double windZMps(double x, double z, double timeSeconds) {
            return profile.surface().z;
        }

        @Override
        public double moistureSupplyAt(double x, double z, double timeSeconds) {
            return moistureSupply;
        }

        @Override
        public double temperatureAt(double x, double z, double timeSeconds) {
            return temperature;
        }

        @Override
        public double instabilityAt(double x, double z, double timeSeconds) {
            return instability;
        }

        @Override
        public double frontLiftAt(double x, double z, double timeSeconds) {
            return frontLift;
        }

        @Override
        public double capeJPerKg(double x, double z, double timeSeconds) {
            return capeJPerKg;
        }

        @Override
        public double bulkShearMps(double x, double z, double timeSeconds) {
            return bulkShearMps;
        }

        @Override
        public boolean hasVerticalWindProfile() {
            return true;
        }

        @Override
        public VerticalWindProfile windProfileAt(double x, double z, double timeSeconds) {
            profileCalls++;
            return profile;
        }

        @Override
        public StormMode preferredStormMode(double x, double z, double timeSeconds) {
            return preferredMode;
        }
    }
}
