package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateTuning;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormClimatologyConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormFidelityConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSubtype;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;

public class M63cPersistenceTest {

    private static StormFidelityConfig fidelity() {
        return StormFidelityConfig.builder()
            .enabled(true)
            .cyclicTornadogenesisEnabled(true)
            .maxCyclesPerSupercell(4)
            .build();
    }

    private static StormClimatologyConfig climatology() {
        return StormClimatologyConfig.builder()
            .enabled(true)
            .baseSpawnIntervalSeconds(10.0D)
            .build();
    }

    private static WeatherSimulation simulation(long seed) {
        SimulationConfig config = SimulationConfig.builder()
            .autoSpawn(true)
            .maxStorms(4)
            .spawnIntervalSeconds(10.0D)
            .initialSpawnDelaySeconds(0.0D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .tornadoesEnabled(true)
            .tornadoMaxPerStorm(3)
            .tornadoGenesisCooldownSeconds(10.0D)
            .build();
        return new WeatherSimulation(
            seed,
            config,
            new com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment(10.0D, 2.0D, 0.9D, 0.7D, 0.9D),
            ClimateTuning.Storm.defaults(),
            new com.mrfuzzihead.fuzziweatherplus.climate.ColdPoolField(),
            LightningConfig.defaults(),
            null,
            fidelity(),
            climatology());
    }

    @Test
    public void simulationNbtRoundTripsStormsSubtypesTornadoCyclesAndClimatologyStats() {
        WeatherSimulation sim = simulation(33L);
        sim.tickSeconds(30.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        assertTrue(
            sim.field()
                .size() > 0);
        com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm parent = sim
            .spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        sim.tickSeconds(2.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        Tornado tornado = sim.spawnTestTornado(parent);
        assertNotNull("test tornado should spawn on mature supercell", tornado);
        WeatherSnapshot snapshot = sim.snapshot();
        NBTTagCompound tag = new NBTTagCompound();
        WeatherSavedData.writeSimulation(tag, snapshot, true, true);

        WeatherSnapshot decoded = WeatherSavedData.readSimulation(tag, true);
        assertEquals(snapshot.storms.size(), decoded.storms.size());
        assertEquals(snapshot.tornados.size(), decoded.tornados.size());
        assertEquals(snapshot.climatology.spawnCount, decoded.climatology.spawnCount);
        assertEquals(snapshot.climatology.trackDistanceMeters, decoded.climatology.trackDistanceMeters, 1.0E-9D);
        com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSnapshot storm = null;
        com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSnapshot originalStorm = null;
        for (com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSnapshot candidate : decoded.storms) {
            if (candidate.id == parent.id()) storm = candidate;
        }
        for (com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSnapshot candidate : snapshot.storms) {
            if (candidate.id == parent.id()) originalStorm = candidate;
        }
        assertNotNull(storm);
        assertNotNull(originalStorm);
        assertTrue(originalStorm.supercellSubtype.isSupercellSubtype());
        assertEquals(originalStorm.supercellSubtype, storm.supercellSubtype);
        assertEquals(originalStorm.anvil01, storm.anvil01, 1.0E-12D);
        assertTrue(storm.anvil01 >= 0.0D && storm.anvil01 <= 1.0D);
        assertTrue(storm.outflow01 >= 0.0D && storm.outflow01 <= 1.0D);
        assertEquals(1, decoded.tornados.get(0).cycleIndex);

        WeatherSimulation restored = simulation(33L);
        restored.restore(decoded);
        assertEquals(
            snapshot.storms.size(),
            restored.field()
                .size());
        assertEquals(
            snapshot.climatology.spawnCount,
            restored.climatologyStats()
                .spawnCount());
        assertEquals(1, restored.snapshot().tornados.get(0).cycleIndex);
    }

    @Test
    public void gridFidelityArraysAndColdPoolFeedbackRoundTripThroughAtmosphericNbt() {
        AtmosphereGridConfig gridConfig = AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(8)
            .heightCells(8)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .diffusionM2PerSec(0.0D)
            .build();
        MicrophysicsConfig micro = MicrophysicsConfig.builder()
            .enabled(true)
            .fidelityEnabled(true)
            .maxHailDiameterMm(80.0D)
            .build();
        SimulationConfig simConfig = SimulationConfig.builder()
            .autoSpawn(true)
            .maxStorms(4)
            .spawnIntervalSeconds(10.0D)
            .initialSpawnDelaySeconds(0.0D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .build();
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(21L, new ConstantClimateSource(0.75D, 0.85D, 64.0D), ClimateConfig.defaults(), simConfig)
            .mode(ClimateMode.SIMULATION)
            .gridConfig(gridConfig)
            .microphysicsConfig(micro)
            .stormFidelityConfig(fidelity())
            .stormClimatologyConfig(climatology())
            .build();
        runtime.advance(25.0D);
        AtmosphericSnapshot snapshot = runtime.snapshot();
        assertNotNull(snapshot.grid);
        NBTTagCompound tag = WeatherNbtCodec.writeAtmosphericSnapshot(snapshot);
        AtmosphericSnapshot decoded = WeatherNbtCodec.readAtmosphericSnapshot(tag);
        assertNotNull(decoded.grid);
        assertNotNull(decoded.simulation);
        AtmosphericRuntime restored = AtmosphericRuntime
            .builder(21L, new ConstantClimateSource(0.75D, 0.85D, 64.0D), ClimateConfig.defaults(), simConfig)
            .mode(ClimateMode.SIMULATION)
            .gridConfig(gridConfig)
            .microphysicsConfig(micro)
            .stormFidelityConfig(fidelity())
            .stormClimatologyConfig(climatology())
            .build();
        restored.restore(decoded);
        assertEquals(max(snapshot.grid.hailMaxDiameterMm), max(decoded.grid.hailMaxDiameterMm), 1.0E-12D);
        assertEquals(max(snapshot.grid.hailMass01), max(decoded.grid.hailMass01), 1.0E-12D);
        assertEquals(max(snapshot.grid.anvilIce01), max(decoded.grid.anvilIce01), 1.0E-12D);
        assertEquals(max(snapshot.grid.outflow01), max(decoded.grid.outflow01), 1.0E-12D);
        assertEquals(
            runtime.grid()
                .maxHailMaxDiameterMm(),
            restored.grid()
                .maxHailMaxDiameterMm(),
            1.0E-12D);
        assertEquals(
            runtime.grid()
                .maxAnvilIce01(),
            restored.grid()
                .maxAnvilIce01(),
            1.0E-12D);
        assertEquals(
            runtime.grid()
                .maxOutflow01(),
            restored.grid()
                .maxOutflow01(),
            1.0E-12D);
        assertEquals(
            runtime.grid()
                .meanHailMass01(),
            restored.grid()
                .meanHailMass01(),
            1.0E-12D);
        assertTrue(Double.isFinite(max(decoded.grid.hailMaxDiameterMm)));
        assertTrue(decoded.simulation.climatology != null);
        assertEquals(snapshot.simulation.climatology.spawnCount, decoded.simulation.climatology.spawnCount);
    }

    @Test
    public void legacySimulationSnapshotWithoutM63cFieldsDecodesToDisabledDefaults() {
        WeatherSimulation sim = simulation(44L);
        sim.tickSeconds(2.0D, Collections.singletonList(new WeatherObserver(0.0D, 0.0D)));
        WeatherSnapshot snapshot = sim.snapshot();
        NBTTagCompound tag = new NBTTagCompound();
        WeatherSavedData.writeSimulation(tag, snapshot, true, true);
        if (tag.hasKey("climatology", 10)) tag.removeTag("climatology");
        if (tag.hasKey("storms", 9)) {
            net.minecraft.nbt.NBTTagList storms = tag.getTagList("storms", 10);
            for (int i = 0; i < storms.tagCount(); i++) {
                NBTTagCompound storm = storms.getCompoundTagAt(i);
                for (String key : new String[] { "supercellSubtype", "anvil01", "outflow01Fidelity",
                    "overshootingTop01", "updraft01", "coldPoolCoupling01", "precipitationEfficiency01", "hailSizeMm",
                    "organizationCoupling01" }) {
                    storm.removeTag(key);
                }
            }
        }
        WeatherSnapshot decoded = WeatherSavedData.readSimulation(tag, true);
        assertTrue(decoded.climatology == null);
        if (!decoded.storms.isEmpty()) {
            assertEquals(StormSubtype.NONE, decoded.storms.get(0).supercellSubtype);
            assertEquals(0.0D, decoded.storms.get(0).anvil01, 0.0D);
            assertEquals(0.0D, decoded.storms.get(0).hailSizeMm, 0.0D);
        }
    }

    private static double max(double[] values) {
        double max = 0.0D;
        for (double value : values) max = Math.max(max, value);
        return max;
    }
}
