package com.mrfuzzihead.fuzziweatherplus.weather.server;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AirMass;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassFrontField;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassType;
import com.mrfuzzihead.fuzziweatherplus.climate.ColdPool;
import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.FrontKind;
import com.mrfuzzihead.fuzziweatherplus.climate.MoistureGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.HazardLevel;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardSeverity;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardType;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningState;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.CondensateBudget;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormEvolution;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormKinematics;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornadogenesis;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WindVector;

public class WeatherRuntimePersistenceTest {

    @Test
    public void fullV4RoundTripPreservesEveryRuntimeSection() {
        AtmosphericSnapshot atmosphere = atmosphere(true);
        HazardMonitor.Snapshot hazards = hazardSnapshot();
        WarningMonitor.Snapshot warnings = warningSnapshot();
        VerificationMonitor.Snapshot verification = verificationSnapshot();

        WeatherSavedData written = new WeatherSavedData("test");
        written.setRuntimeState(atmosphere, hazards, warnings, verification);
        assertSame(atmosphere.simulation, written.snapshot());
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);
        assertEquals(4, tag.getInteger("version"));

        WeatherSavedData read = new WeatherSavedData("test");
        read.readFromNBT(tag);
        assertFullRuntimeEquals(atmosphere, hazards, warnings, verification, read);
        assertSame(read.atmosphericSnapshot().simulation, read.snapshot());

        // The restored monitor snapshots must also pass each monitor's own validation on restore.
        HazardMonitor hazardMonitor = new HazardMonitor(
            HazardConfig.builder()
                .enabled(true)
                .build());
        hazardMonitor.restore(read.hazardSnapshot());
        assertEquals(
            1,
            hazardMonitor.hazards()
                .size());
        WarningMonitor warningMonitor = new WarningMonitor(
            WarningConfig.builder()
                .enabled(true)
                .build());
        warningMonitor.restore(read.warningSnapshot());
        assertEquals(
            1,
            warningMonitor.warnings()
                .size());
        VerificationMonitor verificationMonitor = new VerificationMonitor(
            VerificationConfig.builder()
                .enabled(true)
                .build());
        verificationMonitor.restore(read.verificationSnapshot());
        assertEquals(
            2,
            verificationMonitor.forecastRecords()
                .size());
        assertEquals(
            2,
            verificationMonitor.warningRecords()
                .size());
    }

    @Test
    public void v4RoundTripHandlesNullGridAndNullableMonitors() {
        AtmosphericSnapshot atmosphere = atmosphere(false);
        WeatherSavedData written = new WeatherSavedData("test");
        written.setRuntimeState(atmosphere, null, null, null);
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);
        assertEquals(4, tag.getInteger("version"));
        assertTrue(tag.hasKey("atmosphere"));
        assertFalse(tag.hasKey("hazards"));
        assertFalse(tag.hasKey("warnings"));
        assertFalse(tag.hasKey("verification"));

        WeatherSavedData read = new WeatherSavedData("test");
        read.readFromNBT(tag);
        assertNotNull(read.atmosphericSnapshot());
        assertNull(read.atmosphericSnapshot().grid);
        assertSimulationEquals(atmosphere.simulation, read.snapshot());
        assertSimulationEquals(atmosphere.simulation, read.atmosphericSnapshot().simulation);
        assertNull(read.hazardSnapshot());
        assertNull(read.warningSnapshot());
        assertNull(read.verificationSnapshot());
    }

    @Test
    public void v4WithMonitorsOnlyAndPreservedLegacySnapshotRoundTrips() {
        WeatherSnapshot simulation = minimalSimulation(12.5D);
        HazardMonitor.Snapshot hazards = hazardSnapshot();
        VerificationMonitor.Snapshot verification = verificationSnapshot();

        WeatherSavedData written = new WeatherSavedData("test");
        written.setSnapshot(simulation);
        written.setRuntimeState(null, hazards, null, verification);
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);
        assertEquals(4, tag.getInteger("version"));
        assertTrue(tag.hasKey("seed"));
        assertFalse(tag.hasKey("atmosphere"));

        WeatherSavedData read = new WeatherSavedData("test");
        read.readFromNBT(tag);
        assertNull(read.atmosphericSnapshot());
        assertSimulationEquals(simulation, read.snapshot());
        assertNull(read.warningSnapshot());
        assertHazardEquals(hazards, read.hazardSnapshot());
        assertVerificationEquals(verification, read.verificationSnapshot());

        // Monitor-only v4 without any top-level simulation state.
        WeatherSavedData monitorsOnly = new WeatherSavedData("test");
        monitorsOnly.setRuntimeState(null, hazards, null, verification);
        NBTTagCompound monitorTag = new NBTTagCompound();
        monitorsOnly.writeToNBT(monitorTag);
        WeatherSavedData monitorRead = new WeatherSavedData("test");
        monitorRead.readFromNBT(monitorTag);
        assertNull(monitorRead.snapshot());
        assertNull(monitorRead.atmosphericSnapshot());
        assertHazardEquals(hazards, monitorRead.hazardSnapshot());
        assertVerificationEquals(verification, monitorRead.verificationSnapshot());
    }

    @Test
    public void legacyV3WriteStillUsesVersion3AndClearsRuntimeFieldsOnRead() {
        WeatherSnapshot simulation = minimalSimulation(0.0D);
        WeatherSavedData written = new WeatherSavedData("test");
        written.setSnapshot(simulation);
        NBTTagCompound tag = new NBTTagCompound();
        written.writeToNBT(tag);
        assertEquals(3, tag.getInteger("version"));
        assertFalse(tag.hasKey("atmosphere"));
        assertFalse(tag.hasKey("hazards"));
        assertFalse(tag.hasKey("warnings"));
        assertFalse(tag.hasKey("verification"));

        WeatherSavedData read = new WeatherSavedData("test");
        read.setRuntimeState(atmosphere(true), hazardSnapshot(), warningSnapshot(), verificationSnapshot());
        read.readFromNBT(tag);
        assertSimulationEquals(simulation, read.snapshot());
        assertNull(read.atmosphericSnapshot());
        assertNull(read.hazardSnapshot());
        assertNull(read.warningSnapshot());
        assertNull(read.verificationSnapshot());
    }

    @Test
    public void malformedOptionalSectionsDropOnlyThatSection() {
        AtmosphericSnapshot atmosphere = atmosphere(true);
        HazardMonitor.Snapshot hazards = hazardSnapshot();
        WarningMonitor.Snapshot warnings = warningSnapshot();
        VerificationMonitor.Snapshot verification = verificationSnapshot();
        NBTTagCompound base = fullTag(atmosphere, hazards, warnings, verification);

        // Corrupt hazards with the wrong NBT type; everything else must survive.
        NBTTagCompound corruptHazards = (NBTTagCompound) base.copy();
        corruptHazards.setString("hazards", "corrupt");
        WeatherSavedData readHazards = new WeatherSavedData("test");
        readHazards.readFromNBT(corruptHazards);
        assertNull(readHazards.hazardSnapshot());
        assertAtmosphereEquals(atmosphere, readHazards.atmosphericSnapshot());
        assertSimulationEquals(atmosphere.simulation, readHazards.snapshot());
        assertWarningEquals(warnings, readHazards.warningSnapshot());
        assertVerificationEquals(verification, readHazards.verificationSnapshot());

        // Corrupt warnings by dropping required fields inside the compound.
        NBTTagCompound corruptWarnings = (NBTTagCompound) base.copy();
        corruptWarnings.getCompoundTag("warnings")
            .removeTag("timeSeconds");
        WeatherSavedData readWarnings = new WeatherSavedData("test");
        readWarnings.readFromNBT(corruptWarnings);
        assertNull(readWarnings.warningSnapshot());
        assertAtmosphereEquals(atmosphere, readWarnings.atmosphericSnapshot());
        assertHazardEquals(hazards, readWarnings.hazardSnapshot());
        assertVerificationEquals(verification, readWarnings.verificationSnapshot());

        // Corrupt verification by making its record list a non-list value.
        NBTTagCompound corruptVerification = (NBTTagCompound) base.copy();
        corruptVerification.getCompoundTag("verification")
            .setString("forecasts", "not-a-list");
        WeatherSavedData readVerification = new WeatherSavedData("test");
        readVerification.readFromNBT(corruptVerification);
        assertNull(readVerification.verificationSnapshot());
        assertAtmosphereEquals(atmosphere, readVerification.atmosphericSnapshot());
        assertHazardEquals(hazards, readVerification.hazardSnapshot());
        assertWarningEquals(warnings, readVerification.warningSnapshot());

        // Corrupt the atmosphere section; top-level legacy snapshot and monitors still survive.
        NBTTagCompound corruptAtmosphere = (NBTTagCompound) base.copy();
        corruptAtmosphere.setString("atmosphere", "corrupt");
        WeatherSavedData readAtmosphere = new WeatherSavedData("test");
        readAtmosphere.readFromNBT(corruptAtmosphere);
        assertNull(readAtmosphere.atmosphericSnapshot());
        assertSimulationEquals(atmosphere.simulation, readAtmosphere.snapshot());
        assertHazardEquals(hazards, readAtmosphere.hazardSnapshot());
        assertWarningEquals(warnings, readAtmosphere.warningSnapshot());
        assertVerificationEquals(verification, readAtmosphere.verificationSnapshot());
    }

    @Test
    public void malformedGridArrayDropsAtmosphereButPreservesTopLevelAndMonitors() {
        AtmosphericSnapshot atmosphere = atmosphere(true);
        HazardMonitor.Snapshot hazards = hazardSnapshot();
        WarningMonitor.Snapshot warnings = warningSnapshot();
        VerificationMonitor.Snapshot verification = verificationSnapshot();
        NBTTagCompound tag = fullTag(atmosphere, hazards, warnings, verification);
        NBTTagCompound gridTag = tag.getCompoundTag("atmosphere")
            .getCompoundTag("grid");
        gridTag.setIntArray("temperatureC", new int[] { 1, 2, 3 });

        WeatherSavedData read = new WeatherSavedData("test");
        read.readFromNBT(tag);
        assertNull(read.atmosphericSnapshot());
        assertSimulationEquals(atmosphere.simulation, read.snapshot());
        assertHazardEquals(hazards, read.hazardSnapshot());
        assertWarningEquals(warnings, read.warningSnapshot());
        assertVerificationEquals(verification, read.verificationSnapshot());
    }

    @Test
    public void oversizedMonitorListIsRejectedIndependently() {
        AtmosphericSnapshot atmosphere = atmosphere(true);
        NBTTagCompound tag = fullTag(atmosphere, hazardSnapshot(), warningSnapshot(), verificationSnapshot());
        NBTTagList oversized = new NBTTagList();
        for (int i = 0; i <= WeatherNbtCodec.MAX_HAZARDS; i++) oversized.appendTag(new NBTTagCompound());
        tag.setTag("hazards", oversized);

        WeatherSavedData read = new WeatherSavedData("test");
        read.readFromNBT(tag);
        assertNull(read.hazardSnapshot());
        assertAtmosphereEquals(atmosphere, read.atmosphericSnapshot());
        assertNotNull(read.warningSnapshot());
        assertNotNull(read.verificationSnapshot());
    }

    @Test
    public void corruptTopLevelLegacyStormInV4PreservesAtmosphereAndMonitors() {
        AtmosphericSnapshot atmosphere = atmosphere(true);
        HazardMonitor.Snapshot hazards = hazardSnapshot();
        WarningMonitor.Snapshot warnings = warningSnapshot();
        VerificationMonitor.Snapshot verification = verificationSnapshot();
        NBTTagCompound tag = fullTag(atmosphere, hazards, warnings, verification);
        NBTTagList storms = tag.getTagList("storms", 10);
        storms.getCompoundTagAt(0)
            .setString("mode", "NOT_A_STORM_MODE");

        WeatherSavedData read = new WeatherSavedData("test");
        read.readFromNBT(tag);
        assertAtmosphereEquals(atmosphere, read.atmosphericSnapshot());
        assertSimulationEquals(atmosphere.simulation, read.snapshot());
        assertHazardEquals(hazards, read.hazardSnapshot());
        assertWarningEquals(warnings, read.warningSnapshot());
        assertVerificationEquals(verification, read.verificationSnapshot());
    }

    @Test
    public void unknownAndEmptyNbtStartDryForAllRuntimeFields() {
        WeatherSavedData data = new WeatherSavedData("test");
        data.setRuntimeState(atmosphere(true), hazardSnapshot(), warningSnapshot(), verificationSnapshot());

        data.readFromNBT(new NBTTagCompound());
        assertNull(data.snapshot());
        assertNull(data.atmosphericSnapshot());
        assertNull(data.hazardSnapshot());
        assertNull(data.warningSnapshot());
        assertNull(data.verificationSnapshot());

        data.setRuntimeState(atmosphere(true), hazardSnapshot(), warningSnapshot(), verificationSnapshot());
        NBTTagCompound unknown = new NBTTagCompound();
        unknown.setInteger("version", 999);
        data.readFromNBT(unknown);
        assertNull(data.snapshot());
        assertNull(data.atmosphericSnapshot());
        assertNull(data.hazardSnapshot());
        assertNull(data.warningSnapshot());
        assertNull(data.verificationSnapshot());
    }

    private static NBTTagCompound fullTag(AtmosphericSnapshot atmosphere, HazardMonitor.Snapshot hazards,
        WarningMonitor.Snapshot warnings, VerificationMonitor.Snapshot verification) {
        WeatherSavedData data = new WeatherSavedData("test");
        data.setRuntimeState(atmosphere, hazards, warnings, verification);
        NBTTagCompound tag = new NBTTagCompound();
        data.writeToNBT(tag);
        return tag;
    }

    private static WeatherSnapshot minimalSimulation(double boundaryCollisionCooldownSeconds) {
        return new WeatherSnapshot(
            123L,
            456.5D,
            7L,
            30.25D,
            999L,
            boundaryCollisionCooldownSeconds,
            Collections.<StormSnapshot>emptyList(),
            Collections.<ColdPool.Snapshot>emptyList(),
            1L,
            Collections.<Tornado.Snapshot>emptyList());
    }

    private static AtmosphericSnapshot atmosphere(boolean includeGrid) {
        List<AirMass.Snapshot> airMasses = Collections.singletonList(
            new AirMass.Snapshot(
                3L,
                AirMassType.TROPICAL_MARITIME,
                12.5D,
                -33.25D,
                400.0D,
                2.5D,
                0.15D,
                -4.5D,
                3.25D,
                -1.75D));
        List<Front.Snapshot> fronts = Collections.singletonList(
            new Front.Snapshot(
                10.5D,
                -20.25D,
                0.6D,
                -0.8D,
                12000.0D,
                2.5D,
                -3.5D,
                0.12D,
                -2.25D,
                1.5D,
                -2.5D,
                0.85D,
                0.001D,
                3600.0D,
                FrontKind.COLD,
                25000.0D,
                120.5D));
        List<AirMassFrontField.Snapshot> derivedFronts = Collections.singletonList(
            new AirMassFrontField.Snapshot(
                1L,
                2L,
                5.5D,
                -6.5D,
                0.8D,
                0.6D,
                0.44D,
                33.5D,
                4.25D,
                2.5D,
                1.25D,
                FrontKind.WARM,
                18000.0D,
                1.75D,
                -2.25D,
                0.22D,
                -3.5D));
        List<PressureSystem.Snapshot> pressureSystems = Collections.singletonList(
            new PressureSystem.Snapshot(9L, PressureKind.HIGH, -100.5D, 200.25D, 50000.0D, 12.5D, 5.5D, -6.5D));
        double[] humidity = new double[16];
        for (int i = 0; i < humidity.length; i++) humidity[i] = 0.05D + i * 0.03D;
        MoistureGrid.Snapshot moisture = new MoistureGrid.Snapshot(humidity, 12.5D);
        WeatherSnapshot simulation = simulationSnapshot();
        AtmosphereGrid.Snapshot grid = includeGrid ? gridSnapshot() : null;
        return new AtmosphericSnapshot(
            900.25D,
            18005L,
            airMasses,
            fronts,
            derivedFronts,
            pressureSystems,
            moisture,
            simulation,
            grid);
    }

    private static WeatherSnapshot simulationSnapshot() {
        StormSnapshot storm = new StormSnapshot(
            11L,
            StormMode.SUPERCELL,
            123.5D,
            -456.25D,
            2.5D,
            -1.75D,
            8.5D,
            -3.25D,
            123.5D,
            900.0D,
            450.5D,
            0.85D,
            321.25D,
            0.73D,
            0.62D,
            1.25D,
            PrecipitationType.SNOW,
            LifecycleStage.MATURE,
            1,
            true,
            -1L,
            4.5D,
            false,
            0.0D,
            0.68D,
            new StormEvolution.Snapshot(
                StormMode.BOW_ECHO,
                5.5D,
                0.6D,
                0.5D,
                0.4D,
                12000.0D,
                30.5D,
                18.25D,
                4,
                "evolution-reason"),
            new CondensateBudget.Snapshot(1.5D, 0.4D, 0.2D, 0.3D, 0.25D, 10.5D, 4.25D),
            MoverHand.RIGHT,
            2,
            1,
            45.5D,
            12.25D,
            new StormRotation.Snapshot(
                StormRotation.Stage.MATURE,
                0.73D,
                234.5D,
                45.25D,
                -30.5D,
                0.62D,
                0.41D,
                0.33D,
                0.58D,
                0.71D,
                0.29D,
                0.44D,
                0.81D,
                12.5D,
                45.75D,
                3),
            new StormKinematics.Snapshot(
                true,
                4500.5D,
                new WindVector(6.5D, -2.25D),
                new WindVector(12.75D, 3.5D),
                new WindVector(18.25D, -9.75D),
                20.125D,
                new WindVector(8.0D, 1.25D),
                new WindVector(15.5D, 5.75D),
                42.5D,
                new WindVector(9.25D, -4.5D),
                new WindVector(14.5D, 7.25D),
                55.5D,
                130.25D,
                -4.5D,
                -28.75D,
                MoverHand.RIGHT,
                7.5D),
            new Tornadogenesis.Snapshot(3.5D, 12.5D, 2, true, 30.0D));
        ColdPool.Snapshot coldPool = new ColdPool.Snapshot(
            11L,
            120.0D,
            -450.0D,
            800.0D,
            -3.5D,
            0.2D,
            -4.5D,
            2.5D,
            -1.5D,
            600.0D,
            0.4D,
            12.5D,
            0.55D);
        Tornado.Snapshot tornado = new Tornado.Snapshot(
            21L,
            11L,
            130.5D,
            -440.25D,
            3.5D,
            -2.25D,
            20.5D,
            TornadoStage.MATURE,
            8.5D,
            15.5D,
            0.5D,
            0.8D,
            120.0D,
            900.0D,
            15.5D,
            -12.25D,
            0.85D,
            55.5D,
            70.25D,
            0.75D,
            500.5D,
            1.5D,
            3,
            1.25D,
            600.0D,
            "occluding",
            false,
            "");
        return new WeatherSnapshot(
            987654321L,
            900.25D,
            42L,
            12.5D,
            555L,
            7.5D,
            Collections.singletonList(storm),
            Collections.singletonList(coldPool),
            22L,
            Collections.singletonList(tornado));
    }

    private static AtmosphereGrid.Snapshot gridSnapshot() {
        int width = 8;
        int height = 8;
        int columns = width * height;
        int points = columns * AtmosphereGridConfig.LEVEL_COUNT;
        int[] surfaceTypeOrdinal = new int[columns];
        for (int i = 0; i < columns; i++) surfaceTypeOrdinal[i] = i % 4;
        return new AtmosphereGrid.Snapshot(
            width,
            height,
            128.0D,
            -512.0D,
            256.0D,
            true,
            345.5D,
            1.25D,
            77L,
            3,
            0.11D,
            0.22D,
            0.33D,
            4.5D,
            6.5D,
            pointArray(points, 1.0D),
            pointArray(points, 2.0D),
            pointArray(points, 3.0D),
            pointArray(points, 4.0D),
            pointArray(points, 5.0D),
            pointArray(points, 6.0D),
            pointArray(points, 7.0D),
            columnArray(columns, 101.0D),
            columnArray(columns, 102.0D),
            columnArray(columns, 103.0D),
            columnArray(columns, 104.0D),
            columnArray(columns, 105.0D),
            columnArray(columns, 106.0D),
            columnArray(columns, 107.0D),
            columnArray(columns, 108.0D),
            columnArray(columns, 109.0D),
            surfaceTypeOrdinal,
            columnArray(columns, 110.0D),
            columnArray(columns, 111.0D),
            columnArray(columns, 112.0D),
            columnArray(columns, 113.0D),
            columnArray(columns, 114.0D),
            columnArray(columns, 115.0D),
            columnArray(columns, 116.0D),
            columnArray(columns, 117.0D),
            columnArray(columns, 118.0D),
            columnArray(columns, 119.0D),
            columnArray(columns, 120.0D),
            columnArray(columns, 121.0D),
            columnArray(columns, 122.0D),
            columnArray(columns, 123.0D),
            columnArray(columns, 124.0D),
            columnArray(columns, 125.0D),
            pointArray(points, 20.0D),
            pointArray(points, 21.0D),
            pointArray(points, 22.0D),
            pointArray(points, 23.0D),
            pointArray(points, 24.0D),
            columnArray(columns, 126.0D),
            columnArray(columns, 127.0D),
            columnArray(columns, 128.0D),
            columnArray(columns, 129.0D),
            columnArray(columns, 130.0D),
            columnArray(columns, 131.0D),
            columnArray(columns, 132.0D),
            columnArray(columns, 133.0D));
    }

    private static double[] pointArray(int points, double base) {
        double[] values = new double[points];
        for (int i = 0; i < points; i++) values[i] = base + i * 0.001D;
        return values;
    }

    private static double[] columnArray(int columns, double base) {
        double[] values = new double[columns];
        for (int i = 0; i < columns; i++) values[i] = base + i * 0.01D;
        return values;
    }

    private static HazardMonitor.Snapshot hazardSnapshot() {
        ObservedHazard hazard = new ObservedHazard(
            31L,
            HazardType.TORNADO,
            HazardSeverity.SEVERE,
            0.82D,
            130.5D,
            -440.25D,
            120.5D,
            -430.0D,
            140.5D,
            -450.5D,
            150.0D,
            350.0D,
            225.5D,
            900.0D,
            905.5D,
            935.5D,
            true,
            11L,
            21L);
        return new HazardMonitor.Snapshot(900.25D, 32L, Collections.singletonList(hazard));
    }

    private static WarningMonitor.Snapshot warningSnapshot() {
        WarningAlert alert = new WarningAlert(
            41L,
            HazardType.TORNADO,
            HazardSeverity.SEVERE,
            WarningState.UPDATED,
            0.78D,
            130.5D,
            -440.25D,
            180.0D,
            new double[] { 100.0D, 120.5D, 150.0D, 130.0D, 105.5D },
            new double[] { -470.0D, -420.5D, -430.0D, -460.0D, -480.25D },
            900.0D,
            906.0D,
            930.0D,
            true,
            31L,
            11L,
            21L,
            2,
            "Tornado warning test");
        Map<String, Double> cooldowns = new LinkedHashMap<String, Double>();
        cooldowns.put("TORNADO:11:21", Double.valueOf(905.5D));
        cooldowns.put("HAIL:0:-1", Double.valueOf(12.25D));
        return new WarningMonitor.Snapshot(906.5D, 42L, 3, 2, 1, Collections.singletonList(alert), cooldowns);
    }

    private static VerificationMonitor.Snapshot verificationSnapshot() {
        List<VerificationMonitor.ForecastRecord> forecasts = new ArrayList<VerificationMonitor.ForecastRecord>();
        forecasts.add(
            new VerificationMonitor.ForecastRecord(
                51L,
                11L,
                900.0D,
                10.5D,
                20.5D,
                300.0D,
                ForecastBasis.NOWCAST,
                HazardLevel.HIGH,
                225.5D,
                400.5D,
                120.5D,
                0.8D,
                true,
                false,
                VerificationMonitor.OUTCOME_PENDING,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN));
        forecasts.add(
            new VerificationMonitor.ForecastRecord(
                52L,
                12L,
                901.0D,
                11.5D,
                21.5D,
                250.0D,
                ForecastBasis.NOWCAST,
                HazardLevel.MEDIUM,
                180.25D,
                350.5D,
                100.5D,
                0.65D,
                true,
                true,
                VerificationMonitor.OUTCOME_HIT,
                100.5D,
                100.6D,
                100.5D,
                -20.0D,
                5.5D,
                0.04D));

        List<VerificationMonitor.WarningRecord> warningRecords = new ArrayList<VerificationMonitor.WarningRecord>();
        warningRecords.add(
            new VerificationMonitor.WarningRecord(
                53L,
                41L,
                HazardType.TORNADO,
                HazardSeverity.SEVERE,
                130.5D,
                -440.25D,
                180.0D,
                0.78D,
                900.0D,
                930.0D,
                false,
                VerificationMonitor.OUTCOME_PENDING,
                Double.NaN,
                Double.NaN,
                Double.NaN,
                Double.NaN));
        warningRecords.add(
            new VerificationMonitor.WarningRecord(
                54L,
                42L,
                HazardType.HAIL,
                HazardSeverity.MODERATE,
                0.5D,
                -5.5D,
                100.0D,
                0.6D,
                901.0D,
                931.0D,
                true,
                VerificationMonitor.OUTCOME_VERIFIED,
                905.5D,
                906.5D,
                5.5D,
                0.16D));

        Set<Long> arrived = new LinkedHashSet<Long>();
        arrived.add(Long.valueOf(11L));
        arrived.add(Long.valueOf(4294967297L));
        Set<Long> missed = new LinkedHashSet<Long>();
        missed.add(Long.valueOf(31L));
        missed.add(Long.valueOf(999999999999L));
        return new VerificationMonitor.Snapshot(906.5D, 60L, 2, 3, forecasts, warningRecords, arrived, missed);
    }

    private static void assertFullRuntimeEquals(AtmosphericSnapshot atmosphere, HazardMonitor.Snapshot hazards,
        WarningMonitor.Snapshot warnings, VerificationMonitor.Snapshot verification, WeatherSavedData read) {
        assertAtmosphereEquals(atmosphere, read.atmosphericSnapshot());
        assertSimulationEquals(atmosphere.simulation, read.snapshot());
        assertHazardEquals(hazards, read.hazardSnapshot());
        assertWarningEquals(warnings, read.warningSnapshot());
        assertVerificationEquals(verification, read.verificationSnapshot());
    }

    private static void assertAtmosphereEquals(AtmosphericSnapshot expected, AtmosphericSnapshot actual) {
        assertNotNull(actual);
        assertEquals(expected.timeSeconds, actual.timeSeconds, 0.0D);
        assertEquals(expected.worldTimeTicks, actual.worldTimeTicks);

        assertEquals(expected.airMasses.size(), actual.airMasses.size());
        for (int i = 0; i < expected.airMasses.size(); i++) {
            AirMass.Snapshot a = expected.airMasses.get(i);
            AirMass.Snapshot b = actual.airMasses.get(i);
            assertEquals(a.id, b.id);
            assertEquals(a.type, b.type);
            assertEquals(a.x, b.x, 0.0D);
            assertEquals(a.z, b.z, 0.0D);
            assertEquals(a.radiusMeters, b.radiusMeters, 0.0D);
            assertEquals(a.temperatureOffsetCelsius, b.temperatureOffsetCelsius, 0.0D);
            assertEquals(a.humidityOffset, b.humidityOffset, 0.0D);
            assertEquals(a.pressureOffsetHpa, b.pressureOffsetHpa, 0.0D);
            assertEquals(a.velocityXMps, b.velocityXMps, 0.0D);
            assertEquals(a.velocityZMps, b.velocityZMps, 0.0D);
        }

        assertEquals(expected.fronts.size(), actual.fronts.size());
        for (int i = 0; i < expected.fronts.size(); i++) {
            Front.Snapshot a = expected.fronts.get(i);
            Front.Snapshot b = actual.fronts.get(i);
            assertEquals(a.x, b.x, 0.0D);
            assertEquals(a.z, b.z, 0.0D);
            assertEquals(a.directionX, b.directionX, 0.0D);
            assertEquals(a.directionZ, b.directionZ, 0.0D);
            assertEquals(a.widthMeters, b.widthMeters, 0.0D);
            assertEquals(a.warmTemperatureOffsetCelsius, b.warmTemperatureOffsetCelsius, 0.0D);
            assertEquals(a.coldTemperatureOffsetCelsius, b.coldTemperatureOffsetCelsius, 0.0D);
            assertEquals(a.coldHumidityOffset, b.coldHumidityOffset, 0.0D);
            assertEquals(a.coldPressureOffsetHpa, b.coldPressureOffsetHpa, 0.0D);
            assertEquals(a.velocityXMps, b.velocityXMps, 0.0D);
            assertEquals(a.velocityZMps, b.velocityZMps, 0.0D);
            assertEquals(a.strength, b.strength, 0.0D);
            assertEquals(a.decayPerSecond, b.decayPerSecond, 0.0D);
            assertEquals(a.lifetimeSeconds, b.lifetimeSeconds, 0.0D);
            assertEquals(a.kind, b.kind);
            assertEquals(a.halfLengthMeters, b.halfLengthMeters, 0.0D);
            assertEquals(a.ageSeconds, b.ageSeconds, 0.0D);
        }

        assertEquals(expected.derivedFronts.size(), actual.derivedFronts.size());
        for (int i = 0; i < expected.derivedFronts.size(); i++) {
            AirMassFrontField.Snapshot a = expected.derivedFronts.get(i);
            AirMassFrontField.Snapshot b = actual.derivedFronts.get(i);
            assertEquals(a.coldId, b.coldId);
            assertEquals(a.warmId, b.warmId);
            assertEquals(a.x, b.x, 0.0D);
            assertEquals(a.z, b.z, 0.0D);
            assertEquals(a.directionX, b.directionX, 0.0D);
            assertEquals(a.directionZ, b.directionZ, 0.0D);
            assertEquals(a.strength, b.strength, 0.0D);
            assertEquals(a.ageSeconds, b.ageSeconds, 0.0D);
            assertEquals(a.missingSeconds, b.missingSeconds, 0.0D);
            assertEquals(a.velocityXMps, b.velocityXMps, 0.0D);
            assertEquals(a.velocityZMps, b.velocityZMps, 0.0D);
            assertEquals(a.kind, b.kind);
            assertEquals(a.halfLengthMeters, b.halfLengthMeters, 0.0D);
            assertEquals(a.warmTemperatureOffsetCelsius, b.warmTemperatureOffsetCelsius, 0.0D);
            assertEquals(a.coldTemperatureOffsetCelsius, b.coldTemperatureOffsetCelsius, 0.0D);
            assertEquals(a.coldHumidityOffset, b.coldHumidityOffset, 0.0D);
            assertEquals(a.coldPressureOffsetHpa, b.coldPressureOffsetHpa, 0.0D);
        }

        assertEquals(expected.pressureSystems.size(), actual.pressureSystems.size());
        for (int i = 0; i < expected.pressureSystems.size(); i++) {
            PressureSystem.Snapshot a = expected.pressureSystems.get(i);
            PressureSystem.Snapshot b = actual.pressureSystems.get(i);
            assertEquals(a.id, b.id);
            assertEquals(a.kind, b.kind);
            assertEquals(a.x, b.x, 0.0D);
            assertEquals(a.z, b.z, 0.0D);
            assertEquals(a.radiusMeters, b.radiusMeters, 0.0D);
            assertEquals(a.peakDeltaHpa, b.peakDeltaHpa, 0.0D);
            assertEquals(a.velocityXMps, b.velocityXMps, 0.0D);
            assertEquals(a.velocityZMps, b.velocityZMps, 0.0D);
        }

        assertEquals(expected.moisture.timeSeconds, actual.moisture.timeSeconds, 0.0D);
        assertArrayEquals(expected.moisture.humidity, actual.moisture.humidity, 0.0D);
        assertSimulationEquals(expected.simulation, actual.simulation);

        if (expected.grid == null) {
            assertNull(actual.grid);
        } else {
            assertGridEquals(expected.grid, actual.grid);
        }
    }

    private static void assertGridEquals(AtmosphereGrid.Snapshot a, AtmosphereGrid.Snapshot b) {
        assertNotNull(b);
        assertEquals(a.widthCells, b.widthCells);
        assertEquals(a.heightCells, b.heightCells);
        assertEquals(a.cellSizeMeters, b.cellSizeMeters, 0.0D);
        assertEquals(a.originX, b.originX, 0.0D);
        assertEquals(a.originZ, b.originZ, 0.0D);
        assertEquals(a.initialized, b.initialized);
        assertEquals(a.timeSeconds, b.timeSeconds, 0.0D);
        assertEquals(a.pendingSeconds, b.pendingSeconds, 0.0D);
        assertEquals(a.updateCount, b.updateCount);
        assertEquals(a.feedbackStormCount, b.feedbackStormCount);
        assertEquals(a.feedbackMoistureSink, b.feedbackMoistureSink, 0.0D);
        assertEquals(a.feedbackCoolingC, b.feedbackCoolingC, 0.0D);
        assertEquals(a.feedbackEvapReturn, b.feedbackEvapReturn, 0.0D);
        assertEquals(a.feedbackColdPoolAddedMeters, b.feedbackColdPoolAddedMeters, 0.0D);
        assertEquals(a.feedbackWindPeakMps, b.feedbackWindPeakMps, 0.0D);
        assertArrayEquals(a.temperatureC, b.temperatureC, 0.0D);
        assertArrayEquals(a.humidity01, b.humidity01, 0.0D);
        assertArrayEquals(a.pressurePerturbHpa, b.pressurePerturbHpa, 0.0D);
        assertArrayEquals(a.windXMps, b.windXMps, 0.0D);
        assertArrayEquals(a.windZMps, b.windZMps, 0.0D);
        assertArrayEquals(a.verticalMps, b.verticalMps, 0.0D);
        assertArrayEquals(a.cloud01, b.cloud01, 0.0D);
        assertArrayEquals(a.basePressureHpa, b.basePressureHpa, 0.0D);
        assertArrayEquals(a.elevationMeters, b.elevationMeters, 0.0D);
        assertArrayEquals(a.normalizedTemperature, b.normalizedTemperature, 0.0D);
        assertArrayEquals(a.pblDepthMeters, b.pblDepthMeters, 0.0D);
        assertArrayEquals(a.coldPoolDepthMeters, b.coldPoolDepthMeters, 0.0D);
        assertArrayEquals(a.coldPoolStrength01, b.coldPoolStrength01, 0.0D);
        assertArrayEquals(a.frontogenesis01, b.frontogenesis01, 0.0D);
        assertArrayEquals(a.jetLift01, b.jetLift01, 0.0D);
        assertArrayEquals(a.frontLift01, b.frontLift01, 0.0D);
        assertArrayEquals(a.surfaceTypeOrdinal, b.surfaceTypeOrdinal);
        assertArrayEquals(a.vegetation01, b.vegetation01, 0.0D);
        assertArrayEquals(a.terrainSlope01, b.terrainSlope01, 0.0D);
        assertArrayEquals(a.surfaceMoisture01, b.surfaceMoisture01, 0.0D);
        assertArrayEquals(a.rootZoneMoisture01, b.rootZoneMoisture01, 0.0D);
        assertArrayEquals(a.snowDepthMeters, b.snowDepthMeters, 0.0D);
        assertArrayEquals(a.snowAlbedo01, b.snowAlbedo01, 0.0D);
        assertArrayEquals(a.surfaceAlbedo01, b.surfaceAlbedo01, 0.0D);
        assertArrayEquals(a.absorbedSolarWm2, b.absorbedSolarWm2, 0.0D);
        assertArrayEquals(a.longwaveLossWm2, b.longwaveLossWm2, 0.0D);
        assertArrayEquals(a.netRadiationWm2, b.netRadiationWm2, 0.0D);
        assertArrayEquals(a.sensibleHeatFluxWm2, b.sensibleHeatFluxWm2, 0.0D);
        assertArrayEquals(a.latentHeatFluxWm2, b.latentHeatFluxWm2, 0.0D);
        assertArrayEquals(a.orographicLift01, b.orographicLift01, 0.0D);
        assertArrayEquals(a.rainShadow01, b.rainShadow01, 0.0D);
        assertArrayEquals(a.terrainBlocking01, b.terrainBlocking01, 0.0D);
        assertArrayEquals(a.precipitationProxy01, b.precipitationProxy01, 0.0D);
        assertArrayEquals(a.cloudLiquid01, b.cloudLiquid01, 0.0D);
        assertArrayEquals(a.cloudIce01, b.cloudIce01, 0.0D);
        assertArrayEquals(a.rain01, b.rain01, 0.0D);
        assertArrayEquals(a.snow01, b.snow01, 0.0D);
        assertArrayEquals(a.graupel01, b.graupel01, 0.0D);
        assertArrayEquals(a.precipitationFlux01, b.precipitationFlux01, 0.0D);
        assertArrayEquals(a.surfaceRainRate01, b.surfaceRainRate01, 0.0D);
        assertArrayEquals(a.surfaceSnowRate01, b.surfaceSnowRate01, 0.0D);
        assertArrayEquals(a.reflectivityDbz, b.reflectivityDbz, 0.0D);
        assertArrayEquals(a.freezingLevelMeters, b.freezingLevelMeters, 0.0D);
        assertArrayEquals(a.snowLevelMeters, b.snowLevelMeters, 0.0D);
        assertArrayEquals(a.subCloudEvaporation01, b.subCloudEvaporation01, 0.0D);
        assertArrayEquals(a.precipitationEfficiency01, b.precipitationEfficiency01, 0.0D);
    }

    private static void assertSimulationEquals(WeatherSnapshot expected, WeatherSnapshot actual) {
        assertNotNull(actual);
        assertEquals(expected.seed, actual.seed);
        assertEquals(expected.timeSeconds, actual.timeSeconds, 0.0D);
        assertEquals(expected.nextStormId, actual.nextStormId);
        assertEquals(expected.secondsUntilSpawn, actual.secondsUntilSpawn, 0.0D);
        assertEquals(expected.spawnRandomState, actual.spawnRandomState);
        assertEquals(expected.boundaryCollisionCooldownSeconds, actual.boundaryCollisionCooldownSeconds, 0.0D);
        assertEquals(expected.storms.size(), actual.storms.size());
        for (int i = 0; i < expected.storms.size(); i++) {
            assertStormEquals(expected.storms.get(i), actual.storms.get(i));
        }
        assertEquals(expected.coldPools.size(), actual.coldPools.size());
        for (int i = 0; i < expected.coldPools.size(); i++) {
            ColdPool.Snapshot a = expected.coldPools.get(i);
            ColdPool.Snapshot b = actual.coldPools.get(i);
            assertEquals(a.stormId, b.stormId);
            assertEquals(a.x, b.x, 0.0D);
            assertEquals(a.z, b.z, 0.0D);
            assertEquals(a.radiusMeters, b.radiusMeters, 0.0D);
            assertEquals(a.temperatureOffsetCelsius, b.temperatureOffsetCelsius, 0.0D);
            assertEquals(a.humidityOffset, b.humidityOffset, 0.0D);
            assertEquals(a.pressureOffsetHpa, b.pressureOffsetHpa, 0.0D);
            assertEquals(a.velocityXMps, b.velocityXMps, 0.0D);
            assertEquals(a.velocityZMps, b.velocityZMps, 0.0D);
            assertEquals(a.depthMeters, b.depthMeters, 0.0D);
            assertEquals(a.buoyancyDeficit, b.buoyancyDeficit, 0.0D);
            assertEquals(a.leadingEdgeMps, b.leadingEdgeMps, 0.0D);
            assertEquals(a.precipitationRate01, b.precipitationRate01, 0.0D);
        }
        assertEquals(expected.nextTornadoId, actual.nextTornadoId);
        assertEquals(expected.tornados.size(), actual.tornados.size());
        for (int i = 0; i < expected.tornados.size(); i++) {
            assertTornadoEquals(expected.tornados.get(i), actual.tornados.get(i));
        }
    }

    private static void assertStormEquals(StormSnapshot a, StormSnapshot b) {
        assertEquals(a.id, b.id);
        assertEquals(a.mode, b.mode);
        assertEquals(a.x, b.x, 0.0D);
        assertEquals(a.z, b.z, 0.0D);
        assertEquals(a.vxBlocksPerSecond, b.vxBlocksPerSecond, 0.0D);
        assertEquals(a.vzBlocksPerSecond, b.vzBlocksPerSecond, 0.0D);
        assertEquals(a.windXMps, b.windXMps, 0.0D);
        assertEquals(a.windZMps, b.windZMps, 0.0D);
        assertEquals(a.ageSeconds, b.ageSeconds, 0.0D);
        assertEquals(a.lifetimeSeconds, b.lifetimeSeconds, 0.0D);
        assertEquals(a.targetRadiusMeters, b.targetRadiusMeters, 0.0D);
        assertEquals(a.peakIntensity, b.peakIntensity, 0.0D);
        assertEquals(a.radiusMeters, b.radiusMeters, 0.0D);
        assertEquals(a.intensity, b.intensity, 0.0D);
        assertEquals(a.moisture, b.moisture, 0.0D);
        assertEquals(a.phaseOffset, b.phaseOffset, 0.0D);
        assertEquals(a.precipitationType, b.precipitationType);
        assertEquals(a.stage, b.stage);
        assertEquals(a.mergeCount, b.mergeCount);
        assertEquals(a.active, b.active);
        assertEquals(a.mergedIntoId, b.mergedIntoId);
        assertEquals(a.lowMoistureSeconds, b.lowMoistureSeconds, 0.0D);
        assertEquals(a.dryDissipationStarted, b.dryDissipationStarted);
        assertEquals(a.offscreenSeconds, b.offscreenSeconds, 0.0D);
        assertEquals(a.instability, b.instability, 0.0D);
        assertNotNull(a.evolution);
        assertNotNull(b.evolution);
        assertEquals(a.evolution.mode, b.evolution.mode);
        assertEquals(a.evolution.dwellSeconds, b.evolution.dwellSeconds, 0.0D);
        assertEquals(a.evolution.organization01, b.evolution.organization01, 0.0D);
        assertEquals(a.evolution.bowApex01, b.evolution.bowApex01, 0.0D);
        assertEquals(a.evolution.rearInflowNotch01, b.evolution.rearInflowNotch01, 0.0D);
        assertEquals(a.evolution.windSwathLengthMeters, b.evolution.windSwathLengthMeters, 0.0D);
        assertEquals(a.evolution.windSwathPeakMps, b.evolution.windSwathPeakMps, 0.0D);
        assertEquals(a.evolution.densityCurrentSpeedMps, b.evolution.densityCurrentSpeedMps, 0.0D);
        assertEquals(a.evolution.transitionCount, b.evolution.transitionCount);
        assertEquals(a.evolution.lastReason, b.evolution.lastReason);
        assertEquals(a.condensate.condensate, b.condensate.condensate, 0.0D);
        assertEquals(a.condensate.precipitationFlux, b.condensate.precipitationFlux, 0.0D);
        assertEquals(a.condensate.evaporationRate, b.condensate.evaporationRate, 0.0D);
        assertEquals(a.condensate.loading01, b.condensate.loading01, 0.0D);
        assertEquals(a.condensate.downdraft01, b.condensate.downdraft01, 0.0D);
        assertEquals(a.condensate.cumulativeIn, b.condensate.cumulativeIn, 0.0D);
        assertEquals(a.condensate.cumulativeOut, b.condensate.cumulativeOut, 0.0D);
        assertEquals(a.moverHand, b.moverHand);
        assertEquals(a.splitGeneration, b.splitGeneration);
        assertEquals(a.splitsUsed, b.splitsUsed);
        assertEquals(a.splitCooldownSeconds, b.splitCooldownSeconds, 0.0D);
        assertEquals(a.kinematicsAgeSeconds, b.kinematicsAgeSeconds, 0.0D);
        assertRotationEquals(a.rotation, b.rotation);
        assertKinematicsEquals(a.kinematics, b.kinematics);
        assertGenesisEquals(a.genesis, b.genesis);
    }

    private static void assertRotationEquals(StormRotation.Snapshot a, StormRotation.Snapshot b) {
        if (a == null) {
            assertNull(b);
            return;
        }
        assertNotNull(b);
        assertEquals(a.stage, b.stage);
        assertEquals(a.updraftRotation01, b.updraftRotation01, 0.0D);
        assertEquals(a.mesocycloneRadiusMeters, b.mesocycloneRadiusMeters, 0.0D);
        assertEquals(a.tiltX, b.tiltX, 0.0D);
        assertEquals(a.tiltZ, b.tiltZ, 0.0D);
        assertEquals(a.occlusion01, b.occlusion01, 0.0D);
        assertEquals(a.rfdNotch01, b.rfdNotch01, 0.0D);
        assertEquals(a.hookEcho01, b.hookEcho01, 0.0D);
        assertEquals(a.wallCloud01, b.wallCloud01, 0.0D);
        assertEquals(a.inflow01, b.inflow01, 0.0D);
        assertEquals(a.outflow01, b.outflow01, 0.0D);
        assertEquals(a.overshootingTop01, b.overshootingTop01, 0.0D);
        assertEquals(a.forcing01, b.forcing01, 0.0D);
        assertEquals(a.stageSeconds, b.stageSeconds, 0.0D);
        assertEquals(a.favorableSeconds, b.favorableSeconds, 0.0D);
        assertEquals(a.transitionCount, b.transitionCount);
    }

    private static void assertKinematicsEquals(StormKinematics.Snapshot a, StormKinematics.Snapshot b) {
        if (a == null) {
            assertNull(b);
            return;
        }
        assertNotNull(b);
        assertEquals(a.available, b.available);
        assertEquals(a.profileDepthMeters, b.profileDepthMeters, 0.0D);
        assertWindEquals(a.surfaceWind, b.surfaceWind);
        assertWindEquals(a.meanWind0to6, b.meanWind0to6);
        assertWindEquals(a.shearVector0to6, b.shearVector0to6);
        assertEquals(a.bulkShear0to6Mps, b.bulkShear0to6Mps, 0.0D);
        assertWindEquals(a.meanLow, b.meanLow);
        assertWindEquals(a.meanUpper, b.meanUpper);
        assertEquals(a.directionalShearDegrees, b.directionalShearDegrees, 0.0D);
        assertWindEquals(a.bunkersRightMover, b.bunkersRightMover);
        assertWindEquals(a.bunkersLeftMover, b.bunkersLeftMover);
        assertEquals(a.srhRight01, b.srhRight01, 0.0D);
        assertEquals(a.srhRight03, b.srhRight03, 0.0D);
        assertEquals(a.srhLeft01, b.srhLeft01, 0.0D);
        assertEquals(a.srhLeft03, b.srhLeft03, 0.0D);
        assertEquals(a.preferredHand, b.preferredHand);
        assertEquals(a.bunkersDeviationD, b.bunkersDeviationD, 0.0D);
    }

    private static void assertWindEquals(WindVector a, WindVector b) {
        assertNotNull(a);
        assertNotNull(b);
        assertEquals(a.x, b.x, 0.0D);
        assertEquals(a.z, b.z, 0.0D);
    }

    private static void assertGenesisEquals(Tornadogenesis.Snapshot a, Tornadogenesis.Snapshot b) {
        assertNotNull(b);
        assertEquals(a.dwellSeconds, b.dwellSeconds, 0.0D);
        assertEquals(a.cooldownSeconds, b.cooldownSeconds, 0.0D);
        assertEquals(a.spawnedCount, b.spawnedCount);
        assertEquals(a.pendingRequest, b.pendingRequest);
        assertEquals(a.configuredCooldownSeconds, b.configuredCooldownSeconds, 0.0D);
    }

    private static void assertTornadoEquals(Tornado.Snapshot a, Tornado.Snapshot b) {
        assertEquals(a.id, b.id);
        assertEquals(a.parentStormId, b.parentStormId);
        assertEquals(a.x, b.x, 0.0D);
        assertEquals(a.z, b.z, 0.0D);
        assertEquals(a.vxBlocksPerSecond, b.vxBlocksPerSecond, 0.0D);
        assertEquals(a.vzBlocksPerSecond, b.vzBlocksPerSecond, 0.0D);
        assertEquals(a.ageSeconds, b.ageSeconds, 0.0D);
        assertEquals(a.stage, b.stage);
        assertEquals(a.stageSeconds, b.stageSeconds, 0.0D);
        assertEquals(a.conditionSeconds, b.conditionSeconds, 0.0D);
        assertEquals(a.parentLostSeconds, b.parentLostSeconds, 0.0D);
        assertEquals(a.strength, b.strength, 0.0D);
        assertEquals(a.radiusMeters, b.radiusMeters, 0.0D);
        assertEquals(a.heightMeters, b.heightMeters, 0.0D);
        assertEquals(a.tiltX, b.tiltX, 0.0D);
        assertEquals(a.tiltZ, b.tiltZ, 0.0D);
        assertEquals(a.condensation01, b.condensation01, 0.0D);
        assertEquals(a.windMps, b.windMps, 0.0D);
        assertEquals(a.peakWindMps, b.peakWindMps, 0.0D);
        assertEquals(a.forcing01, b.forcing01, 0.0D);
        assertEquals(a.pathDistanceMeters, b.pathDistanceMeters, 0.0D);
        assertEquals(a.pathPhase, b.pathPhase, 0.0D);
        assertEquals(a.transitionCount, b.transitionCount);
        assertEquals(a.offscreenSeconds, b.offscreenSeconds, 0.0D);
        assertEquals(a.maxLifetimeSeconds, b.maxLifetimeSeconds, 0.0D);
        assertEquals(a.lastReason, b.lastReason);
        assertEquals(a.finished, b.finished);
        assertEquals(a.finishReason, b.finishReason);
    }

    private static void assertHazardEquals(HazardMonitor.Snapshot expected, HazardMonitor.Snapshot actual) {
        assertNotNull(actual);
        assertEquals(expected.timeSeconds, actual.timeSeconds, 0.0D);
        assertEquals(expected.nextId, actual.nextId);
        assertEquals(expected.hazards.size(), actual.hazards.size());
        for (int i = 0; i < expected.hazards.size(); i++) {
            ObservedHazard a = expected.hazards.get(i);
            ObservedHazard b = actual.hazards.get(i);
            assertEquals(a.id, b.id);
            assertEquals(a.type, b.type);
            assertEquals(a.severity, b.severity);
            assertEquals(a.intensity01, b.intensity01, 0.0D);
            assertEquals(a.centerX, b.centerX, 0.0D);
            assertEquals(a.centerZ, b.centerZ, 0.0D);
            assertEquals(a.startX, b.startX, 0.0D);
            assertEquals(a.startZ, b.startZ, 0.0D);
            assertEquals(a.endX, b.endX, 0.0D);
            assertEquals(a.endZ, b.endZ, 0.0D);
            assertEquals(a.radiusMeters, b.radiusMeters, 0.0D);
            assertEquals(a.lengthMeters, b.lengthMeters, 0.0D);
            assertEquals(a.headingDegrees, b.headingDegrees, 0.0D);
            assertEquals(a.observedAtSeconds, b.observedAtSeconds, 0.0D);
            assertEquals(a.lastObservedAtSeconds, b.lastObservedAtSeconds, 0.0D);
            assertEquals(a.expiresAtSeconds, b.expiresAtSeconds, 0.0D);
            assertEquals(a.active, b.active);
            assertEquals(a.sourceStormId, b.sourceStormId);
            assertEquals(a.sourceTornadoId, b.sourceTornadoId);
        }
    }

    private static void assertWarningEquals(WarningMonitor.Snapshot expected, WarningMonitor.Snapshot actual) {
        assertNotNull(actual);
        assertEquals(expected.timeSeconds, actual.timeSeconds, 0.0D);
        assertEquals(expected.nextId, actual.nextId);
        assertEquals(expected.issueCount, actual.issueCount);
        assertEquals(expected.updateCount, actual.updateCount);
        assertEquals(expected.expireCount, actual.expireCount);
        assertEquals(expected.warnings.size(), actual.warnings.size());
        for (int i = 0; i < expected.warnings.size(); i++) {
            WarningAlert a = expected.warnings.get(i);
            WarningAlert b = actual.warnings.get(i);
            assertEquals(a.id, b.id);
            assertEquals(a.type, b.type);
            assertEquals(a.severity, b.severity);
            assertEquals(a.state, b.state);
            assertEquals(a.confidence01, b.confidence01, 0.0D);
            assertEquals(a.centerX, b.centerX, 0.0D);
            assertEquals(a.centerZ, b.centerZ, 0.0D);
            assertEquals(a.radiusMeters, b.radiusMeters, 0.0D);
            assertArrayEquals(a.polygonX, b.polygonX, 0.0D);
            assertArrayEquals(a.polygonZ, b.polygonZ, 0.0D);
            assertEquals(a.issuedAtSeconds, b.issuedAtSeconds, 0.0D);
            assertEquals(a.updatedAtSeconds, b.updatedAtSeconds, 0.0D);
            assertEquals(a.expiresAtSeconds, b.expiresAtSeconds, 0.0D);
            assertEquals(a.active, b.active);
            assertEquals(a.sourceHazardId, b.sourceHazardId);
            assertEquals(a.sourceStormId, b.sourceStormId);
            assertEquals(a.sourceTornadoId, b.sourceTornadoId);
            assertEquals(a.transitions, b.transitions);
            assertEquals(a.summary, b.summary);
        }
        assertEquals(expected.lastIssueTimes.size(), actual.lastIssueTimes.size());
        for (Map.Entry<String, Double> entry : expected.lastIssueTimes.entrySet()) {
            assertTrue(actual.lastIssueTimes.containsKey(entry.getKey()));
            assertEquals(
                entry.getValue()
                    .doubleValue(),
                actual.lastIssueTimes.get(entry.getKey())
                    .doubleValue(),
                0.0D);
        }
    }

    private static void assertVerificationEquals(VerificationMonitor.Snapshot expected,
        VerificationMonitor.Snapshot actual) {
        assertNotNull(actual);
        assertEquals(expected.timeSeconds, actual.timeSeconds, 0.0D);
        assertEquals(expected.nextId, actual.nextId);
        assertEquals(expected.forecastMisses, actual.forecastMisses);
        assertEquals(expected.warningMisses, actual.warningMisses);
        assertEquals(expected.forecasts.size(), actual.forecasts.size());
        for (int i = 0; i < expected.forecasts.size(); i++) {
            VerificationMonitor.ForecastRecord a = expected.forecasts.get(i);
            VerificationMonitor.ForecastRecord b = actual.forecasts.get(i);
            assertEquals(a.id, b.id);
            assertEquals(a.stormId, b.stormId);
            assertEquals(a.issuedAtSeconds, b.issuedAtSeconds, 0.0D);
            assertEquals(a.observerX, b.observerX, 0.0D);
            assertEquals(a.observerZ, b.observerZ, 0.0D);
            assertEquals(a.horizonSeconds, b.horizonSeconds, 0.0D);
            assertEquals(a.basis, b.basis);
            assertEquals(a.hazard, b.hazard);
            assertEquals(a.bearingDegrees, b.bearingDegrees, 0.0D);
            assertEquals(a.rangeBlocks, b.rangeBlocks, 0.0D);
            assertEquals(a.etaSeconds, b.etaSeconds, 0.0D);
            assertEquals(a.confidence01, b.confidence01, 0.0D);
            assertEquals(a.simulated, b.simulated);
            assertEquals(a.resolved, b.resolved);
            assertEquals(a.outcome, b.outcome);
            assertEquals(a.observedArrivalSeconds, b.observedArrivalSeconds, 0.0D);
            assertEquals(a.resolvedAtSeconds, b.resolvedAtSeconds, 0.0D);
            assertEquals(a.leadTimeSeconds, b.leadTimeSeconds, 0.0D);
            assertEquals(a.etaErrorSeconds, b.etaErrorSeconds, 0.0D);
            assertEquals(a.rangeErrorMeters, b.rangeErrorMeters, 0.0D);
            assertEquals(a.brierComponent, b.brierComponent, 0.0D);
        }
        assertEquals(expected.warningRecords.size(), actual.warningRecords.size());
        for (int i = 0; i < expected.warningRecords.size(); i++) {
            VerificationMonitor.WarningRecord a = expected.warningRecords.get(i);
            VerificationMonitor.WarningRecord b = actual.warningRecords.get(i);
            assertEquals(a.id, b.id);
            assertEquals(a.warningId, b.warningId);
            assertEquals(a.type, b.type);
            assertEquals(a.severity, b.severity);
            assertEquals(a.centerX, b.centerX, 0.0D);
            assertEquals(a.centerZ, b.centerZ, 0.0D);
            assertEquals(a.radiusMeters, b.radiusMeters, 0.0D);
            assertEquals(a.confidence01, b.confidence01, 0.0D);
            assertEquals(a.issuedAtSeconds, b.issuedAtSeconds, 0.0D);
            assertEquals(a.expiresAtSeconds, b.expiresAtSeconds, 0.0D);
            assertEquals(a.resolved, b.resolved);
            assertEquals(a.outcome, b.outcome);
            assertEquals(a.observedAtSeconds, b.observedAtSeconds, 0.0D);
            assertEquals(a.resolvedAtSeconds, b.resolvedAtSeconds, 0.0D);
            assertEquals(a.leadTimeSeconds, b.leadTimeSeconds, 0.0D);
            assertEquals(a.brierComponent, b.brierComponent, 0.0D);
        }
        assertEquals(expected.arrivedStormIds, actual.arrivedStormIds);
        assertEquals(expected.missedHazardIds, actual.missedHazardIds);
    }
}
