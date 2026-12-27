package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;

public class GridPersistenceScaleTest {

    private static AtmosphericRuntime runtime() {
        return AtmosphericRuntime
            .builder(
                909L,
                new ConstantClimateSource(0.7D, 0.8D, 64.0D),
                new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0065D, 4.0D, 2.0D, 7.0D),
                SimulationConfig.builder()
                    .autoSpawn(false)
                    .maxStepSeconds(1.0D)
                    .build())
            .mode(ClimateMode.SIMULATION)
            .gridConfig(
                AtmosphereGridConfig.builder()
                    .enabled(true)
                    .widthCells(64)
                    .heightCells(64)
                    .cellSizeMeters(128.0D)
                    .updateIntervalSeconds(5.0D)
                    .build())
            .gridOrigin(-4096.0D, -4096.0D)
            .maxStepSeconds(1.0D)
            .build();
    }

    @Test(timeout = 30000L)
    public void denseAndSparseV4GridSnapshotsRoundTripAtScaleWithBoundedTimingAndByteTelemetry() {
        AtmosphericRuntime original = runtime();
        original.advance(10.0D, Collections.<com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver>emptyList());
        original.flushGrid();
        AtmosphericSnapshot snapshot = original.snapshot();
        assertTrue(snapshot.grid != null);
        WeatherNbtCodec.setGridSparseEncodingEnabledForTests(false);
        GridPersistenceTelemetry.reset();
        long denseStart = System.nanoTime();
        NBTTagCompound denseTag = WeatherNbtCodec.writeAtmosphericSnapshot(snapshot);
        long denseWriteNanos = System.nanoTime() - denseStart;
        long denseBytes = GridPersistenceTelemetry.lastEncodedBytes();
        int denseSparse = GridPersistenceTelemetry.lastSparseArrays();
        long denseReadStart = System.nanoTime();
        AtmosphericSnapshot denseDecoded = WeatherNbtCodec.readAtmosphericSnapshot(denseTag);
        long denseReadNanos = System.nanoTime() - denseReadStart;
        assertTrue(denseDecoded.grid != null);
        assertEquals(0, denseSparse);

        WeatherNbtCodec.setGridSparseEncodingEnabledForTests(true);
        GridPersistenceTelemetry.reset();
        long sparseStart = System.nanoTime();
        NBTTagCompound sparseTag = WeatherNbtCodec.writeAtmosphericSnapshot(snapshot);
        long sparseWriteNanos = System.nanoTime() - sparseStart;
        long sparseBytes = GridPersistenceTelemetry.lastEncodedBytes();
        int sparseArrays = GridPersistenceTelemetry.lastSparseArrays();
        assertTrue(sparseArrays > 0);
        assertTrue(sparseBytes > denseBytes);
        assertTrue(sparseBytes < denseBytes + 3L * 1024L * 1024L);
        assertTrue(
            sparseTag.getCompoundTag("grid")
                .hasKey("m63fSparse"));
        assertEquals(
            WeatherNbtCodec.TAG_INT_ARRAY,
            sparseTag.getCompoundTag("grid")
                .getTag("temperatureC")
                .getId());
        assertEquals(snapshot.grid.temperatureC.length, GridPersistenceTelemetry.lastPoints());
        assertEquals(64 * 64, GridPersistenceTelemetry.lastColumns());
        assertTrue(GridPersistenceTelemetry.totalWrites() >= 1L);
        AtmosphericSnapshot sparseDecoded = WeatherNbtCodec.readAtmosphericSnapshot(sparseTag);
        assertTrue(GridPersistenceTelemetry.totalReads() >= 1L);
        assertEquals(snapshot.grid.temperatureC.length, sparseDecoded.grid.temperatureC.length);
        for (int i = 0; i < snapshot.grid.temperatureC.length; i += 97) {
            assertEquals(snapshot.grid.temperatureC[i], sparseDecoded.grid.temperatureC[i], 1.0E-9D);
            assertEquals(snapshot.grid.humidity01[i], sparseDecoded.grid.humidity01[i], 1.0E-9D);
        }
        for (int i = 0; i < snapshot.grid.cloud01.length; i += 113) {
            assertEquals(snapshot.grid.cloud01[i], sparseDecoded.grid.cloud01[i], 1.0E-9D);
        }
        assertTrue(
            "64x64 write timing must stay bounded",
            denseWriteNanos < 10_000_000_000L && sparseWriteNanos < 10_000_000_000L);
        assertTrue("64x64 read timing must stay bounded", denseReadNanos < 10_000_000_000L);
        assertTrue(denseBytes < 16L * 1024L * 1024L);
        assertTrue(sparseBytes > 0L);
        // Explicit legacy dense read compatibility check after toggling writer back to dense.
        WeatherNbtCodec.setGridSparseEncodingEnabledForTests(false);
        AtmosphericSnapshot denseReadOfDense = WeatherNbtCodec.readAtmosphericSnapshot(denseTag);
        assertTrue(denseReadOfDense.grid != null);

        // Non-finite arrays (-Infinity cooldown sentinel) must skip sparse sidecars and round-trip safely.
        WeatherNbtCodec.setGridSparseEncodingEnabledForTests(true);
        AtmosphericSnapshot nonFiniteSnapshot = original.snapshot();
        double[] cooldown = nonFiniteSnapshot.grid.resolvedConvectionCooldownUntil;
        for (int i = 0; i < cooldown.length; i += 2) cooldown[i] = 0.0D;
        NBTTagCompound nonFiniteTag = WeatherNbtCodec.writeAtmosphericSnapshot(nonFiniteSnapshot);
        assertTrue(
            !nonFiniteTag.getCompoundTag("grid")
                .getCompoundTag("m63fSparse")
                .hasKey("resolvedConvectionCooldownUntil"));
        AtmosphericSnapshot nonFiniteDecoded = WeatherNbtCodec.readAtmosphericSnapshot(nonFiniteTag);
        assertTrue(nonFiniteDecoded.grid != null);
        assertTrue(Double.isInfinite(nonFiniteDecoded.grid.resolvedConvectionCooldownUntil[1]));
    }
}
