package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProperties;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;

public class M63dPersistenceTest {

    private static final GridSurfaceProvider COAST = new GridSurfaceProvider() {

        @Override
        public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
            com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample sample) {
            if (x < 0.0D) return new GridSurfaceProperties(64.0D, SurfaceType.WATER, 0.0D);
            return new GridSurfaceProperties(64.0D + z * 0.01D, SurfaceType.VEGETATION, 0.7D);
        }
    };

    private static AtmosphericRuntime runtime() {
        return AtmosphericRuntime
            .builder(
                808L,
                new ConstantClimateSource(0.75D, 0.88D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 4.0D, 3.0D, 14.0D),
                SimulationConfig.builder()
                    .autoSpawn(true)
                    .maxStorms(4)
                    .spawnIntervalSeconds(30.0D)
                    .initialSpawnDelaySeconds(0.0D)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .gridConfig(
                AtmosphereGridConfig.builder()
                    .enabled(true)
                    .widthCells(8)
                    .heightCells(8)
                    .cellSizeMeters(128.0D)
                    .updateIntervalSeconds(5.0D)
                    .build())
            .surfaceConfig(
                SurfaceConfig.builder()
                    .enabled(true)
                    .latitudeDegrees(35.0D)
                    .fieldCapacity01(0.45D)
                    .build())
            .microphysicsConfig(
                MicrophysicsConfig.builder()
                    .enabled(true)
                    .build())
            .surfaceProvider(COAST)
            .climateRegimeConfig(
                ClimateRegimeConfig.builder()
                    .enabled(true)
                    .regimeRelaxationSeconds(300.0D)
                    .wetDryMemoryTauSeconds(1800.0D)
                    .build())
            .oceanMemoryConfig(
                OceanMemoryConfig.builder()
                    .enabled(true)
                    .sstRelaxPerHour(0.5D)
                    .recyclingGain(0.7D)
                    .recyclingDistanceMeters(512.0D)
                    .recyclingMoisturePerSecond(0.005D)
                    .build())
            .hydrologyConfig(
                HydrologyConfig.builder()
                    .enabled(true)
                    .runoffFraction(0.9D)
                    .lateralTransportPerHour(1.5D)
                    .riverRoutingGain(1.2D)
                    .floodThreshold01(0.08D)
                    .build())
            .gridOrigin(-512.0D, -512.0D)
            .maxStepSeconds(1.0D)
            .build();
    }

    @Test
    public void atmosphericNbtRoundTripsRegimeMemoryAndGridOceanHydrologyState() {
        AtmosphericRuntime original = runtime();
        original.advance(
            45.0D,
            Collections.singletonList(new com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver(0.0D, 0.0D)));
        original.flushGrid();
        AtmosphericSnapshot snapshot = original.snapshot();
        assertNotNull(snapshot.climateRegime);
        assertNotNull(snapshot.grid);
        assertNotNull(snapshot.grid.m63d);
        assertTrue(snapshot.grid.m63d.oceanSstAnomalyC.length == snapshot.grid.widthCells * snapshot.grid.heightCells);
        assertFalse(
            original.grid()
                .diagnostics().oceanMemoryEnabled == false);

        NBTTagCompound tag = WeatherNbtCodec.writeAtmosphericSnapshot(snapshot);
        AtmosphericSnapshot decoded = WeatherNbtCodec.readAtmosphericSnapshot(tag);
        assertNotNull(decoded.climateRegime);
        assertNotNull(decoded.grid);
        assertNotNull(decoded.grid.m63d);
        assertEquals(snapshot.climateRegime.advanceCount, decoded.climateRegime.advanceCount);
        assertEquals(snapshot.climateRegime.envelope.ensoIndex, decoded.climateRegime.envelope.ensoIndex, 1.0E-12D);
        assertEquals(snapshot.climateRegime.envelope.wetDryIndex, decoded.climateRegime.envelope.wetDryIndex, 1.0E-12D);
        assertEquals(
            snapshot.climateRegime.envelope.stormFrequencyMultiplier,
            decoded.climateRegime.envelope.stormFrequencyMultiplier,
            1.0E-12D);
        assertEquals(snapshot.grid.m63d.oceanSstAnomalyC[0], decoded.grid.m63d.oceanSstAnomalyC[0], 1.0E-12D);
        assertEquals(snapshot.grid.m63d.runoff01[0], decoded.grid.m63d.runoff01[0], 1.0E-12D);

        AtmosphericRuntime restored = runtime();
        restored.restore(decoded);
        assertEquals(original.climateRegimeEnvelope().ensoIndex, restored.climateRegimeEnvelope().ensoIndex, 1.0E-12D);
        assertEquals(
            original.climateRegimeEnvelope().wetDryIndex,
            restored.climateRegimeEnvelope().wetDryIndex,
            1.0E-12D);
        assertEquals(
            original.grid()
                .maxAbsSstAnomalyC(),
            restored.grid()
                .maxAbsSstAnomalyC(),
            1.0E-12D);
        assertEquals(
            original.grid()
                .maxRunoff01(),
            restored.grid()
                .maxRunoff01(),
            1.0E-12D);
        assertEquals(
            original.grid()
                .maxRiverFlow01(),
            restored.grid()
                .maxRiverFlow01(),
            1.0E-12D);
        assertEquals(
            original.grid()
                .maxWetSpellSeconds(),
            restored.grid()
                .maxWetSpellSeconds(),
            1.0E-12D);
        assertEquals(
            original.grid()
                .maxDrySpellSeconds(),
            restored.grid()
                .maxDrySpellSeconds(),
            1.0E-12D);
        assertEquals(
            original.grid()
                .hydrologyRoutedTotal01(),
            restored.grid()
                .hydrologyRoutedTotal01(),
            1.0E-12D);
    }

    @Test
    public void legacyAtmosphericNbtWithoutM63dKeysDecodesNeutralDefaults() {
        AtmosphericRuntime original = runtime();
        original.advance(
            10.0D,
            Collections.singletonList(new com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver(0.0D, 0.0D)));
        original.flushGrid();
        NBTTagCompound tag = WeatherNbtCodec.writeAtmosphericSnapshot(original.snapshot());
        if (tag.hasKey("climateRegime")) tag.removeTag("climateRegime");
        if (tag.hasKey("grid", 10)) {
            NBTTagCompound gridTag = tag.getCompoundTag("grid");
            if (gridTag.hasKey("m63d")) gridTag.removeTag("m63d");
        }
        AtmosphericSnapshot decoded = WeatherNbtCodec.readAtmosphericSnapshot(tag);
        assertTrue(decoded.climateRegime == null);
        assertNotNull(decoded.grid);
        assertNotNull(decoded.grid.m63d);
        assertEquals(0.0D, decoded.grid.m63d.oceanSstAnomalyC[0], 0.0D);
        assertEquals(0.0D, decoded.grid.m63d.runoff01[0], 0.0D);
        assertEquals(1.0D, decoded.grid.m63d.lastRegimeStormFrequencyMultiplier, 0.0D);

        AtmosphericRuntime restored = runtime();
        restored.restore(decoded);
        assertFalse(
            restored.climateRegimeModel()
                .initialized());
        assertEquals(1.0D, restored.climateRegimeEnvelope().stormFrequencyMultiplier, 0.0D);
        assertEquals(
            0.0D,
            restored.grid()
                .maxAbsSstAnomalyC(),
            0.0D);
        assertEquals(
            0.0D,
            restored.grid()
                .maxRunoff01(),
            0.0D);
    }
}
