package com.mrfuzzihead.fuzziweatherplus.weather.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ConservationConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridBudgetLedger;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherMonitorRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherSavedData;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;

/**
 * M6.3g multi-day all-systems coupled run with repeated full NBT save/load cycles (runtime grid/surface/terrain/
 * microphysics/synoptic/conservation/resolved/fidelity/climatology/regimes/ocean/hydrology plus hazard/warning/
 * verification/M63e monitors). This validates deterministic persistence and bounded bookkeeping over simulated days,
 * not real-world calibration or a global conserving model.
 */
public class WeatherAppM63gLongHorizonPersistenceTest {

    private static final long SEED = 0xC0FFEE11L;
    private static final int CYCLES = 4;
    private static final double CYCLE_SECONDS = 900.0D; // 3 Minecraft days total (900s = 0.75 MC day).

    private static Map<String, String> allSystemsOverrides() {
        Map<String, String> overrides = new HashMap<String, String>();
        overrides.put("grid.enabled", "true");
        overrides.put("grid.widthCells", "8");
        overrides.put("grid.heightCells", "8");
        overrides.put("grid.cellSizeMeters", "128");
        overrides.put("grid.updateIntervalSeconds", "10");
        overrides.put("storm.maxStepSeconds", "1.0");
        overrides.put("storm.maxStorms", "4");
        overrides.put("storm.spawnIntervalSeconds", "300");
        overrides.put("surface.enabled", "true");
        overrides.put("surface.latitudeDegrees", "35");
        overrides.put("terrain.enabled", "true");
        overrides.put("microphysics.enabled", "true");
        overrides.put("microphysics.fidelityEnabled", "true");
        overrides.put("synoptic.enabled", "true");
        overrides.put("conservation.enabled", "true");
        overrides.put("conservation.closureTolerance", "0.000001");
        overrides.put("resolved.enabled", "true");
        overrides.put("fidelity.enabled", "true");
        overrides.put("climatology.enabled", "true");
        overrides.put("regimes.enabled", "true");
        overrides.put("regimes.regimeRelaxationSeconds", "300");
        overrides.put("ocean.enabled", "true");
        overrides.put("hydrology.enabled", "true");
        overrides.put("hazard.enabled", "true");
        overrides.put("warning.enabled", "true");
        overrides.put("verification.enabled", "true");
        overrides.put("ensemble.enabled", "true");
        overrides.put("assimilation.enabled", "true");
        overrides.put("calibration.enabled", "true");
        overrides.put("predictive.enabled", "true");
        overrides.put("lightning.enabled", "true");
        overrides.put("domains.enabled", "true");
        overrides.put("gridsync.enabled", "true");
        overrides.put("weather.daysPerSeason", "1");
        return overrides;
    }

    private static WeatherAppPreset preset() {
        return WeatherAppPreset.REGIMES;
    }

    private static WeatherAppEffectiveConfig effective() {
        return new WeatherAppEffectiveConfig(preset(), allSystemsOverrides());
    }

    private static AtmosphericRuntime newRuntime(WeatherAppEffectiveConfig effective) {
        AtmosphericRuntime runtime = WeatherApp.createRuntime(effective, SEED, 0.0D, 0.0D, preset());
        preset().seedSynopticFields(runtime, 0.0D, 0.0D);
        runtime.spawnMatureStorm(StormMode.SUPERCELL, 160.0D, 80.0D);
        runtime.spawnMatureStorm(StormMode.SQUALL_LINE, -180.0D, -80.0D);
        return runtime;
    }

    private static WeatherMonitorRuntime newMonitor(WeatherAppEffectiveConfig effective) {
        return new WeatherMonitorRuntime(
            effective.hazardConfig(),
            effective.warningConfig(),
            effective.verificationConfig(),
            effective.ensembleForecastConfig(),
            effective.assimilationConfig(),
            effective.returnPeriodConfig(),
            effective.predictiveWarningConfig(),
            SEED);
    }

    private static WeatherMonitorRuntime restoreMonitor(WeatherAppEffectiveConfig effective, WeatherSavedData data) {
        WeatherMonitorRuntime monitor = newMonitor(effective);
        if (data.hazardSnapshot() != null) monitor.restoreHazards(data.hazardSnapshot());
        if (data.warningSnapshot() != null) monitor.restoreWarnings(data.warningSnapshot());
        if (data.verificationSnapshot() != null) monitor.restoreVerification(data.verificationSnapshot());
        if (data.m63eSnapshot() != null) monitor.restoreM63e(data.m63eSnapshot());
        return monitor;
    }

    private static void advanceAndTick(AtmosphericRuntime runtime, WeatherMonitorRuntime monitor, double seconds,
        WeatherObserver observer) {
        List<WeatherObserver> observers = Collections.singletonList(observer);
        double remaining = seconds;
        while (remaining > 1.0E-9D) {
            double step = Math.min(30.0D, remaining);
            runtime.advance(step, observers);
            runtime.flushGrid();
            monitor.tick(runtime, observers, 1800.0D);
            remaining -= step;
        }
    }

    @Test
    public void repeatedSaveLoadCyclesAcrossThreeSimulatedDaysPreserveDeterministicFuture() {
        WeatherAppEffectiveConfig effective = effective();
        ConservationConfig conservation = effective.conservationConfig();
        assertTrue(conservation.enabled);
        WeatherObserver observer = new WeatherObserver(0.0D, 0.0D);

        AtmosphericRuntime reference = newRuntime(effective);
        WeatherMonitorRuntime referenceMonitor = newMonitor(effective);
        AtmosphericRuntime persisted = newRuntime(effective);
        WeatherMonitorRuntime persistedMonitor = newMonitor(effective);
        assertEquals(
            2,
            reference.simulation()
                .field()
                .storms()
                .size());

        double elapsed = 0.0D;
        for (int cycle = 0; cycle < CYCLES; cycle++) {
            advanceAndTick(reference, referenceMonitor, CYCLE_SECONDS, observer);
            advanceAndTick(persisted, persistedMonitor, CYCLE_SECONDS, observer);
            elapsed += CYCLE_SECONDS;

            persisted.flushGrid();
            AtmosphericSnapshot snapshot = persisted.snapshot();
            assertNotNull(snapshot.grid);
            assertNotNull(snapshot.grid.budgetLedger);
            assertTrue(snapshot.grid.budgetLedger.enabled);
            WeatherSavedData written = new WeatherSavedData("m63g");
            written.setRuntimeState(
                snapshot,
                persistedMonitor.hazardSnapshot(),
                persistedMonitor.warningSnapshot(),
                persistedMonitor.verificationSnapshot(),
                persistedMonitor.m63eSnapshot());
            NBTTagCompound tag = new NBTTagCompound();
            written.writeToNBT(tag);
            assertEquals(4, tag.getInteger("version"));

            WeatherSavedData read = new WeatherSavedData("m63g");
            read.readFromNBT(tag);
            assertNotNull(read.atmosphericSnapshot());
            assertNotNull(read.hazardSnapshot());
            assertNotNull(read.warningSnapshot());
            assertNotNull(read.verificationSnapshot());
            assertNotNull(read.m63eSnapshot());
            assertEquals(snapshot.fronts.size(), read.atmosphericSnapshot().fronts.size());
            for (int i = 0; i < snapshot.fronts.size(); i++) {
                assertEquals(
                    snapshot.fronts.get(i).lifetimeSeconds,
                    read.atmosphericSnapshot().fronts.get(i).lifetimeSeconds,
                    0.0D);
            }

            AtmosphericRuntime restored = WeatherApp.createRuntime(effective, SEED, 0.0D, 0.0D, preset());
            restored.restore(read.atmosphericSnapshot());
            WeatherMonitorRuntime restoredMonitor = restoreMonitor(effective, read);
            assertRuntimeEquivalent(persisted, restored);
            assertMonitorEquivalent(persistedMonitor, restoredMonitor);

            GridBudgetLedger ledger = restored.grid()
                .budgetLedger();
            assertTrue(
                "cycle " + cycle
                    + " ledger closure failed mass="
                    + ledger.massClosureError
                    + " moisture="
                    + ledger.moistureClosureError
                    + " thermal="
                    + ledger.thermalEnergyClosureError,
                ledger.isClosed(conservation));
            assertFiniteLedger(ledger);

            persisted = restored;
            persistedMonitor = restoredMonitor;
        }

        assertEquals(elapsed, persisted.timeSeconds(), 1.0E-6D);
        assertEquals(elapsed, reference.timeSeconds(), 1.0E-6D);
        assertTrue(persisted.seasonState().worldTimeTicks > 0L);
        assertEquals(reference.seasonState().seasonName, persisted.seasonState().seasonName);
        assertRuntimeEquivalent(reference, persisted);
        assertMonitorEquivalent(referenceMonitor, persistedMonitor);
        GridBudgetLedger referenceLedger = reference.grid()
            .budgetLedger();
        GridBudgetLedger persistedLedger = persisted.grid()
            .budgetLedger();
        assertTrue(referenceLedger.isClosed(conservation));
        assertTrue(persistedLedger.isClosed(conservation));
        assertEquals(referenceLedger.maxAbsoluteClosureError(), persistedLedger.maxAbsoluteClosureError(), 1.0E-12D);
        assertTrue(
            persisted.grid()
                .diagnostics().updateCount > 0L);
        assertTrue(
            persisted.grid()
                .diagnostics().oceanMemoryEnabled);
        assertTrue(
            persisted.grid()
                .diagnostics().hydrologyEnabled);
        assertTrue(
            persisted.grid()
                .diagnostics().microphysicsEnabled);
        assertTrue(
            persisted.grid()
                .diagnostics().surfaceEnabled);
        assertTrue(persisted.climateRegimeEnvelope().timeSeconds > 0.0D);
        assertTrue(
            persisted.grid()
                .diagnostics().meanSurfaceMoisture01 >= 0.0D);
        assertTrue(
            persisted.grid()
                .diagnostics().meanSnowDepthMeters >= 0.0D);
    }

    @Test
    public void unboundedFrontLifetimeSentinelRoundTripsThroughFullNbtPersistence() {
        WeatherAppEffectiveConfig effective = effective();
        AtmosphericRuntime runtime = newRuntime(effective);
        AtmosphericSnapshot base = runtime.snapshot();
        Front.Snapshot unbounded = new Front.Snapshot(
            10.0D,
            20.0D,
            1.0D,
            0.0D,
            120.0D,
            2.0D,
            -2.0D,
            0.1D,
            1.0D,
            0.0D,
            0.0D,
            0.8D,
            0.001D,
            Double.POSITIVE_INFINITY,
            com.mrfuzzihead.fuzziweatherplus.climate.FrontKind.COLD,
            500.0D,
            25.0D);
        AtmosphericSnapshot withUnbounded = new AtmosphericSnapshot(
            base.timeSeconds,
            base.worldTimeTicks,
            base.airMasses,
            Collections.singletonList(unbounded),
            base.derivedFronts,
            base.pressureSystems,
            base.moisture,
            base.simulation,
            base.grid,
            base.baroclinic,
            base.climateRegime);
        WeatherSavedData written = new WeatherSavedData("m63g-front");
        written.setRuntimeState(withUnbounded, null, null, null);
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);
        assertEquals(4, tag.getInteger("version"));
        NBTTagCompound atmosphereTag = tag.getCompoundTag("atmosphere");
        assertTrue(atmosphereTag.hasKey("fronts"));
        NBTTagCompound frontTag = atmosphereTag.getTagList("fronts", 10)
            .getCompoundTagAt(0);
        double rawLifetime = frontTag.getDouble("lifetimeSeconds");
        assertTrue("writer must emit a finite sentinel", Double.isFinite(rawLifetime));
        assertEquals(0.0D, rawLifetime, 0.0D);
        WeatherSavedData read = new WeatherSavedData("m63g-front");
        read.readFromNBT(tag);
        assertNotNull(read.atmosphericSnapshot());
        assertEquals(1, read.atmosphericSnapshot().fronts.size());
        Front.Snapshot decoded = read.atmosphericSnapshot().fronts.get(0);
        assertTrue(Double.isInfinite(decoded.lifetimeSeconds));
        assertTrue(decoded.lifetimeSeconds > 0.0D);
        assertEquals(10.0D, decoded.x, 0.0D);
        assertEquals(500.0D, decoded.halfLengthMeters, 0.0D);

        // Legacy +Infinity tags remain readable.
        frontTag.setDouble("lifetimeSeconds", Double.POSITIVE_INFINITY);
        WeatherSavedData legacy = new WeatherSavedData("m63g-front-legacy");
        legacy.readFromNBT(tag);
        assertNotNull(legacy.atmosphericSnapshot());
        assertTrue(Double.isInfinite(legacy.atmosphericSnapshot().fronts.get(0).lifetimeSeconds));

        // Negative and NaN sentinels are rejected (atmosphere section restored as null, not silently accepted).
        frontTag.setDouble("lifetimeSeconds", -1.0D);
        WeatherSavedData negative = new WeatherSavedData("m63g-front-negative");
        negative.readFromNBT(tag);
        assertTrue(negative.atmosphericSnapshot() == null);

        frontTag.setDouble("lifetimeSeconds", Double.NaN);
        WeatherSavedData nan = new WeatherSavedData("m63g-front-nan");
        nan.readFromNBT(tag);
        assertTrue(nan.atmosphericSnapshot() == null);
    }

    private static void assertRuntimeEquivalent(AtmosphericRuntime expected, AtmosphericRuntime actual) {
        assertEquals(expected.timeSeconds(), actual.timeSeconds(), 1.0E-6D);
        assertEquals(
            expected.simulation()
                .field()
                .storms()
                .size(),
            actual.simulation()
                .field()
                .storms()
                .size());
        assertEquals(expected.seasonState().seasonName, actual.seasonState().seasonName);
        assertEquals(expected.seasonState().yearIndex, actual.seasonState().yearIndex);
        assertEquals(expected.climateRegimeEnvelope().ensoIndex, actual.climateRegimeEnvelope().ensoIndex, 1.0E-9D);
        assertEquals(expected.climateRegimeEnvelope().naoIndex, actual.climateRegimeEnvelope().naoIndex, 1.0E-9D);
        assertEquals(
            expected.climateRegimeEnvelope().wetSpellSeconds,
            actual.climateRegimeEnvelope().wetSpellSeconds,
            1.0E-6D);
        assertEquals(
            expected.climateRegimeEnvelope().drySpellSeconds,
            actual.climateRegimeEnvelope().drySpellSeconds,
            1.0E-6D);
        assertEquals(
            expected.grid()
                .diagnostics().meanTemperatureC,
            actual.grid()
                .diagnostics().meanTemperatureC,
            1.0E-7D);
        assertEquals(
            expected.grid()
                .diagnostics().meanCloud01,
            actual.grid()
                .diagnostics().meanCloud01,
            1.0E-7D);
        assertEquals(
            expected.grid()
                .diagnostics().meanSurfaceMoisture01,
            actual.grid()
                .diagnostics().meanSurfaceMoisture01,
            1.0E-7D);
        assertEquals(
            expected.grid()
                .diagnostics().meanSnowDepthMeters,
            actual.grid()
                .diagnostics().meanSnowDepthMeters,
            1.0E-7D);
        assertEquals(
            expected.grid()
                .diagnostics().maxAbsSstAnomalyC,
            actual.grid()
                .diagnostics().maxAbsSstAnomalyC,
            1.0E-7D);
        assertEquals(
            expected.grid()
                .diagnostics().maxRunoff01,
            actual.grid()
                .diagnostics().maxRunoff01,
            1.0E-7D);
        assertEquals(
            expected.grid()
                .diagnostics().massClosureError,
            actual.grid()
                .diagnostics().massClosureError,
            1.0E-9D);
        assertEquals(
            expected.grid()
                .diagnostics().moistureClosureError,
            actual.grid()
                .diagnostics().moistureClosureError,
            1.0E-9D);
        assertEquals(
            expected.grid()
                .diagnostics().thermalEnergyClosureError,
            actual.grid()
                .diagnostics().thermalEnergyClosureError,
            1.0E-9D);
    }

    private static void assertMonitorEquivalent(WeatherMonitorRuntime expected, WeatherMonitorRuntime actual) {
        assertEquals(
            expected.hazardSnapshot().hazards == null ? 0 : expected.hazardSnapshot().hazards.size(),
            actual.hazardSnapshot().hazards == null ? 0 : actual.hazardSnapshot().hazards.size());
        assertEquals(expected.warningSnapshot().issueCount, actual.warningSnapshot().issueCount);
        assertEquals(expected.warningSnapshot().updateCount, actual.warningSnapshot().updateCount);
        assertEquals(expected.warningSnapshot().expireCount, actual.warningSnapshot().expireCount);
        assertEquals(
            expected.verificationSnapshot().forecasts == null ? 0 : expected.verificationSnapshot().forecasts.size(),
            actual.verificationSnapshot().forecasts == null ? 0 : actual.verificationSnapshot().forecasts.size());
        assertEquals(
            expected.m63eRuntime()
                .ensembleModel()
                .generationCount(),
            actual.m63eRuntime()
                .ensembleModel()
                .generationCount());
        assertEquals(
            expected.m63eRuntime()
                .assimilationCycle()
                .updateCount(),
            actual.m63eRuntime()
                .assimilationCycle()
                .updateCount());
        assertEquals(
            expected.m63eRuntime()
                .assimilationCycle()
                .acceptedCount(),
            actual.m63eRuntime()
                .assimilationCycle()
                .acceptedCount());
        assertEquals(
            expected.m63eRuntime()
                .climatology()
                .summary().totalSamples,
            actual.m63eRuntime()
                .climatology()
                .summary().totalSamples);
    }

    private static void assertFiniteLedger(GridBudgetLedger ledger) {
        for (double value : new double[] { ledger.dryAirMass, ledger.moisture, ledger.thermalEnergy,
            ledger.massClosureError, ledger.moistureClosureError, ledger.thermalEnergyClosureError,
            ledger.boundaryMassFlux, ledger.boundaryMoistureFlux, ledger.boundaryThermalEnergyFlux,
            ledger.surfaceMoistureFlux, ledger.surfaceThermalEnergyFlux }) {
            assertTrue("non-finite ledger value " + value, Double.isFinite(value));
        }
    }
}
