package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticDynamicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ConservationConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;

public class M63bPersistenceTest {

    private static final ClimateConfig CLIMATE = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);

    private static WindSource wind() {
        return new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 12.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return -0.04D * z;
            }
        };
    }

    private static AtmosphericRuntime runtime() {
        return AtmosphericRuntime
            .builder(
                123L,
                new ConstantClimateSource(0.78D, 0.82D, 64.0D),
                CLIMATE,
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStorms(4)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .baseWind(wind())
            .upperWind(wind())
            .gridConfig(
                AtmosphereGridConfig.builder()
                    .enabled(true)
                    .widthCells(8)
                    .heightCells(8)
                    .cellSizeMeters(128.0D)
                    .updateIntervalSeconds(5.0D)
                    .diffusionM2PerSec(0.0D)
                    .build())
            .boundaryConfig(
                BoundaryLayerConfig.builder()
                    .heatingCPerHour(0.0D)
                    .coolingCPerHour(0.0D)
                    .moistureFluxPerHour(0.0D)
                    .mixingPerHour(0.0D)
                    .build())
            .synopticDynamicsConfig(
                SynopticDynamicsConfig.builder()
                    .enabled(true)
                    .pressureTendencyHpaPerSecond(0.02D)
                    .cycloneGrowthGainPerSecond(0.004D)
                    .build())
            .conservationConfig(
                ConservationConfig.builder()
                    .enabled(true)
                    .closureTolerance(1.0E-4D)
                    .build())
            .resolvedConvectionConfig(
                ResolvedConvectionConfig.builder()
                    .enabled(true)
                    .minCapeJPerKg(300.0D)
                    .build())
            .gridOrigin(-512.0D, -512.0D)
            .maxStepSeconds(1.0D)
            .build();
    }

    @Test
    public void baroclinicLedgerAndResolvedStateRoundTripThroughNbtAndRestore() {
        AtmosphericRuntime original = runtime();
        original.addPressureSystem(
            new com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem(
                1L,
                com.mrfuzzihead.fuzziweatherplus.climate.PressureKind.LOW,
                0.0D,
                0.0D,
                1200.0D,
                -12.0D,
                0.0D,
                0.0D));
        original.addFront(
            new com.mrfuzzihead.fuzziweatherplus.climate.Front(
                0.0D,
                0.0D,
                1.0D,
                0.0D,
                600.0D,
                4.0D,
                -8.0D,
                0.2D,
                3.0D,
                0.0D,
                0.0D,
                0.8D,
                0.0D,
                60000.0D,
                com.mrfuzzihead.fuzziweatherplus.climate.FrontKind.COLD,
                15000.0D));
        original.advance(10.0D);
        AtmosphericSnapshot snapshot = original.snapshot();
        assertNotNull(snapshot.baroclinic);
        assertNotNull(snapshot.grid);
        assertTrue(snapshot.grid.budgetLedger != null && snapshot.grid.budgetLedger.enabled);
        assertEquals(snapshot.grid.airMass.length, 8 * 8 * AtmosphereGridConfig.LEVEL_COUNT);

        NBTTagCompound tag = WeatherNbtCodec.writeAtmosphericSnapshot(snapshot);
        AtmosphericSnapshot decoded = WeatherNbtCodec.readAtmosphericSnapshot(tag);
        assertNotNull(decoded.baroclinic);
        assertNotNull(decoded.grid);
        assertEquals(snapshot.baroclinic.waves.size(), decoded.baroclinic.waves.size());
        assertEquals(snapshot.baroclinic.stepCount, decoded.baroclinic.stepCount);
        assertEquals(
            snapshot.baroclinic.totalAbsolutePressureChangeHpa,
            decoded.baroclinic.totalAbsolutePressureChangeHpa,
            1.0E-9D);
        assertEquals(
            snapshot.baroclinic.waves.get(0).occlusion01,
            decoded.baroclinic.waves.get(0).occlusion01,
            1.0E-9D);
        assertEquals(
            snapshot.grid.budgetLedger.moistureClosureError,
            decoded.grid.budgetLedger.moistureClosureError,
            1.0E-9D);
        assertEquals(snapshot.grid.resolvedConvectionCandidateCount, decoded.grid.resolvedConvectionCandidateCount);
        assertNotNull(decoded.grid.airMass);
        assertEquals(snapshot.grid.airMass[0], decoded.grid.airMass[0], 0.0D);

        AtmosphericRuntime restored = runtime();
        restored.restore(decoded);
        assertEquals(
            original.baroclinicModel()
                .waveCount(),
            restored.baroclinicModel()
                .waveCount());
        assertEquals(
            original.baroclinicModel()
                .totalAbsolutePressureChangeHpa(),
            restored.baroclinicModel()
                .totalAbsolutePressureChangeHpa(),
            1.0E-9D);
        assertEquals(
            original.grid()
                .budgetLedger().moistureClosureError,
            restored.grid()
                .budgetLedger().moistureClosureError,
            1.0E-9D);
        assertTrue(
            restored.grid()
                .budgetLedger()
                .isClosed(
                    restored.grid()
                        .conservationConfig()));

        original.advance(5.0D);
        restored.advance(5.0D);
        assertEquals(
            original.grid()
                .sampleColumn(0.0D, 0.0D).temperatureCelsius,
            restored.grid()
                .sampleColumn(0.0D, 0.0D).temperatureCelsius,
            1.0E-9D);
        assertEquals(
            original.baroclinicModel()
                .totalAbsolutePressureChangeHpa(),
            restored.baroclinicModel()
                .totalAbsolutePressureChangeHpa(),
            1.0E-9D);
    }

    @Test
    public void oldSnapshotsWithoutM63bOptionalKeysStillDecode() {
        AtmosphericRuntime original = runtime();
        original.advance(5.0D);
        NBTTagCompound tag = WeatherNbtCodec.writeAtmosphericSnapshot(original.snapshot());
        tag.removeTag("baroclinic");
        NBTTagCompound grid = (NBTTagCompound) tag.getTag("grid");
        grid.removeTag("airMass");
        grid.removeTag("budgetLedger");
        grid.removeTag("resolvedConvectionCooldownUntil");
        grid.removeTag("resolvedConvectionCandidateCount");
        grid.removeTag("resolvedConvectionTriggerCount");
        grid.removeTag("resolvedConvectionConsumedMoisture");
        grid.removeTag("resolvedConvectionConsumedEnergyC");
        AtmosphericSnapshot decoded = WeatherNbtCodec.readAtmosphericSnapshot(tag);
        assertNull(decoded.baroclinic);
        assertNotNull(decoded.grid);
        assertNotNull(decoded.grid.airMass);
        assertEquals(1.0D, decoded.grid.airMass[0], 0.0D);
        assertNull(decoded.grid.budgetLedger);
        assertFalse(decoded.grid.budgetLedger != null && decoded.grid.budgetLedger.enabled);
        AtmosphericRuntime restored = runtime();
        restored.restore(decoded);
        assertTrue(
            restored.grid()
                .budgetLedger()
                .isClosed(
                    restored.grid()
                        .conservationConfig()));
    }
}
