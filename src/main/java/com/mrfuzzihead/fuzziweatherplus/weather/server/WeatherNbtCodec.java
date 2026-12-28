package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.mrfuzzihead.fuzziweatherplus.climate.AirMass;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassFrontField;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassType;
import com.mrfuzzihead.fuzziweatherplus.climate.BaroclinicModel;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeModel;
import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.FrontKind;
import com.mrfuzzihead.fuzziweatherplus.climate.MoistureGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridBudgetLedger;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridPersistenceTelemetry;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceType;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.HazardLevel;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationCycle;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecastModel;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ForecastAssimilationRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardSeverity;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardType;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarning;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ProbabilisticForecastVerifier;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodClimatology;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningState;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericSnapshot;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.MoverHand;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormRotation;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSnapshot;

/**
 * Strict NBT codec helpers for the M6.3 runtime state sections. Legacy version 1-3 simulation fields stay in
 * {@link WeatherSavedData}; this class handles the version 4 nested atmosphere, grid, moisture and M6.2f monitor
 * sections. All arrays are encoded as compact {@link net.minecraft.nbt.NBTTagIntArray} payloads so Minecraft 1.7.10
 * (which has no double-array tag) does not allocate one compound per cell.
 */
final class WeatherNbtCodec {

    static final int TAG_BYTE = 1;
    static final int TAG_SHORT = 2;
    static final int TAG_INT = 3;
    static final int TAG_LONG = 4;
    static final int TAG_FLOAT = 5;
    static final int TAG_DOUBLE = 6;
    static final int TAG_BYTE_ARRAY = 7;
    static final int TAG_STRING = 8;
    static final int TAG_LIST = 9;
    static final int TAG_COMPOUND = 10;
    static final int TAG_INT_ARRAY = 11;

    static final int MAX_GRID_SIDE = AtmosphereGridConfig.MAX_CELLS_PER_AXIS;
    static final int MAX_GRID_COLUMNS = MAX_GRID_SIDE * MAX_GRID_SIDE;
    static final int MAX_GRID_POINTS = MAX_GRID_COLUMNS * AtmosphereGridConfig.LEVEL_COUNT;
    static final int MAX_MOISTURE_CELLS = MAX_GRID_POINTS;
    static final int MAX_AIR_MASSES = 1024;
    static final int MAX_FRONTS = 1024;
    static final int MAX_DERIVED_FRONTS = 4096;
    static final int MAX_PRESSURE_SYSTEMS = 1024;
    static final int MAX_STORMS = 4096;
    static final int MAX_COLD_POOLS = 8192;
    static final int MAX_TORNADOES = 4096;
    static final int MAX_HAZARDS = 1024;
    static final int MAX_WARNINGS = 1024;
    static final int MAX_FORECAST_RECORDS = 8192;
    static final int MAX_WARNING_RECORDS = 4096;
    static final int MAX_COOLDOWN_ENTRIES = 8192;
    static final int MAX_ID_SET_SIZE = 65536;
    static final int MAX_POLYGON_POINTS = 4096;
    static final int MAX_LIGHTNING_STRIKES = 256;
    static final int MAX_LIGHTNING_POINTS = 32;
    static final int MAX_LIGHTNING_BRANCHES = 12;

    private WeatherNbtCodec() {}

    static final class CorruptDataException extends RuntimeException {

        private static final long serialVersionUID = 1L;

        CorruptDataException(String message) {
            super(message);
        }
    }

    private static CorruptDataException corrupt(String context, String reason) {
        return new CorruptDataException(context + ": " + reason);
    }

    // ---------------------------------------------------------------------
    // Strict primitive and array helpers
    // ---------------------------------------------------------------------

    static void requireKeys(NBTTagCompound tag, String context, int type, String... keys) {
        for (int i = 0; i < keys.length; i++) {
            if (!tag.hasKey(keys[i], type)) {
                throw corrupt(context, "missing or invalid tag '" + keys[i] + "' (expected type " + type + ")");
            }
        }
    }

    static double requireDouble(NBTTagCompound tag, String key, String context) {
        if (!tag.hasKey(key, TAG_DOUBLE)) throw corrupt(context, "missing or invalid double '" + key + "'");
        return tag.getDouble(key);
    }

    static double requireFiniteDouble(NBTTagCompound tag, String key, String context) {
        double value = requireDouble(tag, key, context);
        if (!Double.isFinite(value)) throw corrupt(context, "non-finite value for '" + key + "'");
        return value;
    }

    static double requireDoubleAllowNaN(NBTTagCompound tag, String key, String context) {
        double value = requireDouble(tag, key, context);
        if (Double.isInfinite(value)) throw corrupt(context, "infinite value for '" + key + "'");
        return value;
    }

    static void requireFiniteDoubles(NBTTagCompound tag, String context, String... keys) {
        for (int i = 0; i < keys.length; i++) {
            requireFiniteDouble(tag, keys[i], context);
        }
    }

    static long requireLong(NBTTagCompound tag, String key, String context) {
        if (!tag.hasKey(key, TAG_LONG)) throw corrupt(context, "missing or invalid long '" + key + "'");
        return tag.getLong(key);
    }

    static int requireInt(NBTTagCompound tag, String key, String context) {
        if (!tag.hasKey(key, TAG_INT)) throw corrupt(context, "missing or invalid int '" + key + "'");
        return tag.getInteger(key);
    }

    static boolean requireBoolean(NBTTagCompound tag, String key, String context) {
        if (!tag.hasKey(key, TAG_BYTE)) throw corrupt(context, "missing or invalid boolean '" + key + "'");
        return tag.getBoolean(key);
    }

    static String requireString(NBTTagCompound tag, String key, String context) {
        if (!tag.hasKey(key, TAG_STRING)) throw corrupt(context, "missing or invalid string '" + key + "'");
        return tag.getString(key);
    }

    static <E extends Enum<E>> E requireEnum(NBTTagCompound tag, String key, Class<E> enumType, String context) {
        String name = requireString(tag, key, context);
        try {
            return Enum.valueOf(enumType, name);
        } catch (IllegalArgumentException e) {
            throw corrupt(context, "invalid enum name '" + name + "' for '" + key + "'");
        }
    }

    static NBTTagCompound requireCompound(NBTTagCompound tag, String key, String context) {
        if (!tag.hasKey(key, TAG_COMPOUND)) {
            throw corrupt(context, "missing or invalid compound '" + key + "'");
        }
        return tag.getCompoundTag(key);
    }

    static NBTTagList requireCompoundList(NBTTagCompound tag, String key, int maxCount, String context) {
        if (!tag.hasKey(key, TAG_LIST)) throw corrupt(context, "missing or invalid list '" + key + "'");
        NBTTagList list = (NBTTagList) tag.getTag(key);
        int count = list.tagCount();
        if (count > maxCount) throw corrupt(context, "list '" + key + "' exceeds cap " + maxCount);
        if (count > 0 && list.func_150303_d() != TAG_COMPOUND) {
            throw corrupt(context, "list '" + key + "' elements are not compounds");
        }
        return list;
    }

    static void putDoubleArray(NBTTagCompound tag, String key, double[] values) {
        if (values == null) {
            tag.setIntArray(key, new int[0]);
            return;
        }
        int[] raw = new int[values.length * 2];
        for (int i = 0; i < values.length; i++) {
            long bits = Double.doubleToRawLongBits(values[i]);
            raw[i * 2] = (int) (bits >>> 32);
            raw[i * 2 + 1] = (int) bits;
        }
        tag.setIntArray(key, raw);
    }

    static double[] requireDoubleArray(NBTTagCompound tag, String key, int expectedLength, int maxLength,
        boolean requireFinite, String context) {
        if (!tag.hasKey(key, TAG_INT_ARRAY)) {
            throw corrupt(context, "missing or invalid encoded array '" + key + "'");
        }
        int[] raw = tag.getIntArray(key);
        if ((raw.length & 1) != 0) throw corrupt(context, "array '" + key + "' has an odd encoded length");
        int count = raw.length / 2;
        if (expectedLength >= 0 && count != expectedLength) {
            throw corrupt(
                context,
                "array '" + key + "' length " + count + " does not match expected " + expectedLength);
        }
        if (count > maxLength)
            throw corrupt(context, "array '" + key + "' length " + count + " exceeds cap " + maxLength);
        double[] values = new double[count];
        for (int i = 0; i < count; i++) {
            long bits = (((long) raw[i * 2]) << 32) | (raw[i * 2 + 1] & 0xFFFFFFFFL);
            double value = Double.longBitsToDouble(bits);
            if (requireFinite && !Double.isFinite(value)) {
                throw corrupt(context, "array '" + key + "' contains a non-finite value");
            }
            values[i] = value;
        }
        return values;
    }

    static void putIntArray(NBTTagCompound tag, String key, int[] values) {
        tag.setIntArray(key, values == null ? new int[0] : values);
    }

    static int[] requireIntArray(NBTTagCompound tag, String key, int expectedLength, int maxLength, String context) {
        if (!tag.hasKey(key, TAG_INT_ARRAY)) {
            throw corrupt(context, "missing or invalid int-array '" + key + "'");
        }
        int[] raw = tag.getIntArray(key);
        if (expectedLength >= 0 && raw.length != expectedLength) {
            throw corrupt(
                context,
                "int-array '" + key + "' length " + raw.length + " does not match expected " + expectedLength);
        }
        if (raw.length > maxLength) {
            throw corrupt(context, "int-array '" + key + "' length " + raw.length + " exceeds cap " + maxLength);
        }
        return raw;
    }

    static void putLongList(NBTTagCompound tag, String key, List<Long> values) {
        int count = values == null ? 0 : values.size();
        int[] raw = new int[count * 2];
        if (values != null) {
            for (int i = 0; i < count; i++) {
                Long value = values.get(i);
                if (value == null) throw new IllegalArgumentException("null value in " + key);
                long bits = value.longValue();
                raw[i * 2] = (int) (bits >>> 32);
                raw[i * 2 + 1] = (int) bits;
            }
        }
        tag.setIntArray(key, raw);
    }

    static List<Long> requireLongList(NBTTagCompound tag, String key, int maxCount, String context) {
        if (!tag.hasKey(key, TAG_INT_ARRAY)) {
            throw corrupt(context, "missing or invalid long-list '" + key + "'");
        }
        int[] raw = tag.getIntArray(key);
        if ((raw.length & 1) != 0) throw corrupt(context, "long-list '" + key + "' has an odd encoded length");
        int count = raw.length / 2;
        if (count > maxCount) throw corrupt(context, "long-list '" + key + "' exceeds cap " + maxCount);
        List<Long> values = new ArrayList<Long>(count);
        for (int i = 0; i < count; i++) {
            long bits = (((long) raw[i * 2]) << 32) | (raw[i * 2 + 1] & 0xFFFFFFFFL);
            values.add(Long.valueOf(bits));
        }
        return values;
    }

    // ---------------------------------------------------------------------
    // Simulation validation (existing storm codec reads permissively afterward)
    // ---------------------------------------------------------------------

    static void validateSimulationTopLevel(NBTTagCompound tag, boolean requireBoundary) {
        String context = "simulation";
        requireKeys(tag, context, TAG_LONG, "seed", "nextStormId", "spawnRandomState", "nextTornadoId");
        requireFiniteDoubles(tag, context, "timeSeconds", "secondsUntilSpawn");
        if (requireBoundary) {
            requireFiniteDouble(tag, "boundaryCollisionCooldownSeconds", context);
        } else if (tag.hasKey("boundaryCollisionCooldownSeconds")) {
            requireFiniteDouble(tag, "boundaryCollisionCooldownSeconds", context);
        }
        NBTTagList storms = requireCompoundList(tag, "storms", MAX_STORMS, context);
        for (int i = 0; i < storms.tagCount(); i++) {
            validateStorm(storms.getCompoundTagAt(i));
        }
        NBTTagList coldPools = requireCompoundList(tag, "coldPools", MAX_COLD_POOLS, context);
        for (int i = 0; i < coldPools.tagCount(); i++) {
            validateColdPool(coldPools.getCompoundTagAt(i));
        }
        NBTTagList tornadoes = requireCompoundList(tag, "tornadoes", MAX_TORNADOES, context);
        for (int i = 0; i < tornadoes.tagCount(); i++) {
            validateTornado(tornadoes.getCompoundTagAt(i));
        }
        String[] lightningLongs = new String[] { "nextLightningId", "lightningCount", "intraCloudCount",
            "cloudToCloudCount", "cloudToGroundCount" };
        for (String key : lightningLongs) {
            if (tag.hasKey(key)) requireKeys(tag, context, TAG_LONG, key);
        }
        if (tag.hasKey("lightningStrikes")) {
            NBTTagList strikes = requireCompoundList(tag, "lightningStrikes", MAX_LIGHTNING_STRIKES, context);
            for (int i = 0; i < strikes.tagCount(); i++) validateLightningStrike(strikes.getCompoundTagAt(i));
        }
    }

    private static void validateLightningStrike(NBTTagCompound tag) {
        String context = "lightningStrike";
        requireKeys(tag, context, TAG_LONG, "id", "stormId");
        requireFiniteDoubles(
            tag,
            context,
            "x",
            "z",
            "timeSeconds",
            "power",
            "startX",
            "startZ",
            "startAltitude01",
            "endX",
            "endZ",
            "endAltitude01");
        requireEnum(tag, "type", LightningType.class, context);
        NBTTagList channel = requireCompoundList(tag, "channel", MAX_LIGHTNING_POINTS, context);
        for (int i = 0; i < channel.tagCount(); i++) validateLightningPoint(channel.getCompoundTagAt(i));
        NBTTagList branches = requireCompoundList(tag, "branches", MAX_LIGHTNING_BRANCHES, context);
        for (int i = 0; i < branches.tagCount(); i++) {
            NBTTagList points = requireCompoundList(
                branches.getCompoundTagAt(i),
                "points",
                MAX_LIGHTNING_POINTS,
                context);
            for (int p = 0; p < points.tagCount(); p++) validateLightningPoint(points.getCompoundTagAt(p));
        }
    }

    private static void validateLightningPoint(NBTTagCompound tag) {
        requireFiniteDoubles(tag, "lightningPoint", "x", "z", "altitude01");
    }

    private static void validateElectrification(NBTTagCompound tag) {
        String context = "stormLightning";
        requireFiniteDoubles(
            tag,
            context,
            "charge01",
            "positiveCharge01",
            "negativeCharge01",
            "separation01",
            "lastProduction01",
            "flashTimerSeconds",
            "flashRatePerSecond");
        requireKeys(tag, context, TAG_BYTE, "electrified");
        requireKeys(tag, context, TAG_LONG, "flashSequence", "pendingFlashSequence");
    }

    private static void validateStorm(NBTTagCompound tag) {
        String context = "storm";
        requireKeys(tag, context, TAG_LONG, "id", "mergedIntoId");
        requireFiniteDoubles(
            tag,
            context,
            "x",
            "z",
            "vx",
            "vz",
            "windX",
            "windZ",
            "age",
            "lifetime",
            "targetRadius",
            "peakIntensity",
            "radius",
            "intensity",
            "moisture",
            "phaseOffset",
            "lowMoistureSeconds",
            "offscreenSeconds",
            "instability",
            "splitCooldownSeconds",
            "kinematicsAgeSeconds");
        requireKeys(tag, context, TAG_INT, "mergeCount", "splitGeneration", "splitsUsed");
        requireKeys(tag, context, TAG_BYTE, "active", "dryDissipationStarted");
        requireEnum(tag, "mode", StormMode.class, context);
        requireEnum(tag, "precipitationType", PrecipitationType.class, context);
        requireEnum(tag, "stage", LifecycleStage.class, context);
        requireEnum(tag, "moverHand", MoverHand.class, context);

        // StormSnapshot guarantees non-null evolution and condensate state.
        requireEnum(tag, "evoMode", StormMode.class, context);
        requireFiniteDoubles(
            tag,
            context,
            "evoDwell",
            "evoOrg",
            "evoBow",
            "evoRear",
            "evoSwathLength",
            "evoSwathPeak",
            "evoDensityCurrent");
        requireKeys(tag, context, TAG_INT, "evoTransitions");
        requireKeys(tag, context, TAG_STRING, "evoReason");
        requireFiniteDoubles(
            tag,
            context,
            "condensate",
            "precipFlux",
            "evapRate",
            "loading01",
            "downdraft01",
            "cumulativeIn",
            "cumulativeOut");

        if (tag.hasKey("rotation")) {
            validateRotation(requireCompound(tag, "rotation", context));
        }
        if (tag.hasKey("kinematics")) {
            validateKinematics(requireCompound(tag, "kinematics", context));
        }
        validateTornadogenesis(requireCompound(tag, "tornadoGenesis", context));
        if (tag.hasKey("lightning")) validateElectrification(requireCompound(tag, "lightning", context));
    }

    private static void validateRotation(NBTTagCompound tag) {
        String context = "rotation";
        requireEnum(tag, "stage", StormRotation.Stage.class, context);
        requireFiniteDoubles(
            tag,
            context,
            "updraftRotation01",
            "mesocycloneRadiusMeters",
            "tiltX",
            "tiltZ",
            "occlusion01",
            "rfdNotch01",
            "hookEcho01",
            "wallCloud01",
            "inflow01",
            "outflow01",
            "overshootingTop01",
            "forcing01",
            "stageSeconds",
            "favorableSeconds");
        requireKeys(tag, context, TAG_INT, "transitionCount");
    }

    private static void validateKinematics(NBTTagCompound tag) {
        String context = "kinematics";
        requireKeys(tag, context, TAG_BYTE, "available");
        requireFiniteDoubles(
            tag,
            context,
            "profileDepthMeters",
            "bulkShear0to6Mps",
            "directionalShearDegrees",
            "srhRight01",
            "srhRight03",
            "srhLeft01",
            "srhLeft03",
            "bunkersDeviationD");
        validateWind(requireCompound(tag, "surfaceWind", context));
        validateWind(requireCompound(tag, "meanWind0to6", context));
        validateWind(requireCompound(tag, "shearVector0to6", context));
        validateWind(requireCompound(tag, "meanLow", context));
        validateWind(requireCompound(tag, "meanUpper", context));
        validateWind(requireCompound(tag, "bunkersRightMover", context));
        validateWind(requireCompound(tag, "bunkersLeftMover", context));
        requireEnum(tag, "preferredHand", MoverHand.class, context);
    }

    private static void validateWind(NBTTagCompound tag) {
        requireFiniteDoubles(tag, "wind", "x", "z");
    }

    private static void validateTornadogenesis(NBTTagCompound tag) {
        String context = "tornadoGenesis";
        requireFiniteDoubles(tag, context, "dwellSeconds", "cooldownSeconds", "configuredCooldownSeconds");
        requireKeys(tag, context, TAG_INT, "spawnedCount");
        requireKeys(tag, context, TAG_BYTE, "pendingRequest");
    }

    private static void validateTornado(NBTTagCompound tag) {
        String context = "tornado";
        requireKeys(tag, context, TAG_LONG, "id", "parentStormId");
        requireFiniteDoubles(
            tag,
            context,
            "x",
            "z",
            "vx",
            "vz",
            "age",
            "stageSeconds",
            "conditionSeconds",
            "parentLostSeconds",
            "strength",
            "radius",
            "height",
            "tiltX",
            "tiltZ",
            "condensation01",
            "windMps",
            "peakWindMps",
            "forcing01",
            "pathDistanceMeters",
            "pathPhase",
            "offscreenSeconds",
            "maxLifetimeSeconds");
        requireKeys(tag, context, TAG_INT, "transitionCount");
        requireKeys(tag, context, TAG_STRING, "lastReason", "finishReason");
        requireKeys(tag, context, TAG_BYTE, "finished");
        requireEnum(tag, "stage", TornadoStage.class, context);
        if (tag.hasKey("debugForcingOverride")) {
            requireFiniteDouble(tag, "debugForcingOverride", context);
        }
    }

    private static void validateColdPool(NBTTagCompound tag) {
        String context = "coldPool";
        requireKeys(tag, context, TAG_LONG, "stormId");
        requireFiniteDoubles(
            tag,
            context,
            "x",
            "z",
            "radius",
            "temperature",
            "humidity",
            "pressure",
            "velocityX",
            "velocityZ",
            "depth",
            "buoyancy",
            "leadingEdge",
            "precipitation");
    }

    // ---------------------------------------------------------------------
    // AtmosphericSnapshot
    // ---------------------------------------------------------------------

    static NBTTagCompound writeAtmosphericSnapshot(AtmosphericSnapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        NBTTagCompound tag = new NBTTagCompound();
        tag.setDouble("timeSeconds", snapshot.timeSeconds);
        tag.setLong("worldTimeTicks", snapshot.worldTimeTicks);

        NBTTagList airMasses = new NBTTagList();
        for (AirMass.Snapshot mass : snapshot.airMasses) airMasses.appendTag(writeAirMass(mass));
        tag.setTag("airMasses", airMasses);

        NBTTagList fronts = new NBTTagList();
        for (Front.Snapshot front : snapshot.fronts) fronts.appendTag(writeFront(front));
        tag.setTag("fronts", fronts);

        NBTTagList derivedFronts = new NBTTagList();
        for (AirMassFrontField.Snapshot front : snapshot.derivedFronts)
            derivedFronts.appendTag(writeDerivedFront(front));
        tag.setTag("derivedFronts", derivedFronts);

        NBTTagList pressureSystems = new NBTTagList();
        for (PressureSystem.Snapshot system : snapshot.pressureSystems) {
            pressureSystems.appendTag(writePressureSystem(system));
        }
        tag.setTag("pressureSystems", pressureSystems);

        tag.setTag("moisture", writeMoisture(snapshot.moisture));

        NBTTagCompound simulationTag = new NBTTagCompound();
        WeatherSavedData.writeSimulation(simulationTag, snapshot.simulation, true, true);
        tag.setTag("simulation", simulationTag);

        if (snapshot.grid != null) tag.setTag("grid", writeGrid(snapshot.grid));
        if (snapshot.baroclinic != null) tag.setTag("baroclinic", writeBaroclinic(snapshot.baroclinic));
        if (snapshot.climateRegime != null) {
            tag.setTag("climateRegime", writeClimateRegime(snapshot.climateRegime));
        }
        return tag;
    }

    static AtmosphericSnapshot readAtmosphericSnapshot(NBTTagCompound tag) {
        String context = "atmosphere";
        double timeSeconds = requireFiniteDouble(tag, "timeSeconds", context);
        long worldTimeTicks = requireLong(tag, "worldTimeTicks", context);

        NBTTagList airMassList = requireCompoundList(tag, "airMasses", MAX_AIR_MASSES, context);
        List<AirMass.Snapshot> airMasses = new ArrayList<AirMass.Snapshot>(airMassList.tagCount());
        for (int i = 0; i < airMassList.tagCount(); i++) {
            airMasses.add(readAirMass(airMassList.getCompoundTagAt(i)));
        }

        NBTTagList frontList = requireCompoundList(tag, "fronts", MAX_FRONTS, context);
        List<Front.Snapshot> fronts = new ArrayList<Front.Snapshot>(frontList.tagCount());
        for (int i = 0; i < frontList.tagCount(); i++) fronts.add(readFront(frontList.getCompoundTagAt(i)));

        NBTTagList derivedList = requireCompoundList(tag, "derivedFronts", MAX_DERIVED_FRONTS, context);
        List<AirMassFrontField.Snapshot> derivedFronts = new ArrayList<AirMassFrontField.Snapshot>(
            derivedList.tagCount());
        for (int i = 0; i < derivedList.tagCount(); i++) {
            derivedFronts.add(readDerivedFront(derivedList.getCompoundTagAt(i)));
        }

        NBTTagList pressureList = requireCompoundList(tag, "pressureSystems", MAX_PRESSURE_SYSTEMS, context);
        List<PressureSystem.Snapshot> pressureSystems = new ArrayList<PressureSystem.Snapshot>(pressureList.tagCount());
        for (int i = 0; i < pressureList.tagCount(); i++) {
            pressureSystems.add(readPressureSystem(pressureList.getCompoundTagAt(i)));
        }

        MoistureGrid.Snapshot moisture = readMoisture(requireCompound(tag, "moisture", context));

        NBTTagCompound simulationTag = requireCompound(tag, "simulation", context);
        validateSimulationTopLevel(simulationTag, true);
        WeatherSnapshot simulation = WeatherSavedData.readSimulation(simulationTag, true);

        AtmosphereGrid.Snapshot grid = null;
        if (tag.hasKey("grid")) grid = readGrid(requireCompound(tag, "grid", context));
        BaroclinicModel.Snapshot baroclinic = null;
        if (tag.hasKey("baroclinic")) baroclinic = readBaroclinic(requireCompound(tag, "baroclinic", context));
        ClimateRegimeModel.Snapshot climateRegime = null;
        if (tag.hasKey("climateRegime")) {
            climateRegime = readClimateRegime(requireCompound(tag, "climateRegime", context));
        }

        return new AtmosphericSnapshot(
            timeSeconds,
            worldTimeTicks,
            airMasses,
            fronts,
            derivedFronts,
            pressureSystems,
            moisture,
            simulation,
            grid,
            baroclinic,
            climateRegime);
    }

    private static NBTTagCompound writeClimateRegime(ClimateRegimeModel.Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("climateRegime");
        NBTTagCompound tag = new NBTTagCompound();
        tag.setBoolean("enabled", snapshot.enabled);
        tag.setLong("seed", snapshot.seed);
        tag.setLong("advanceCount", snapshot.advanceCount);
        tag.setBoolean("initialized", snapshot.initialized);
        ClimateRegimeModel.Envelope e = snapshot.envelope == null ? ClimateRegimeModel.DISABLED : snapshot.envelope;
        tag.setDouble("timeSeconds", e.timeSeconds);
        tag.setDouble("season01", e.season01);
        tag.setInteger("seasonIndex", e.seasonIndex);
        tag.setString("seasonName", e.seasonName == null ? "Fall" : e.seasonName);
        tag.setDouble("ensoIndex", e.ensoIndex);
        tag.setDouble("naoIndex", e.naoIndex);
        tag.setDouble("monsoonIndex", e.monsoonIndex);
        tag.setDouble("blocking01", e.blocking01);
        tag.setDouble("jetRegimeIndex", e.jetRegimeIndex);
        tag.setDouble("jetSpeedFactor", e.jetSpeedFactor);
        tag.setDouble("stormTrackShiftX", e.stormTrackShiftX);
        tag.setDouble("stormTrackShiftZ", e.stormTrackShiftZ);
        tag.setDouble("stormFrequencyMultiplier", e.stormFrequencyMultiplier);
        tag.setDouble("wetDryIndex", e.wetDryIndex);
        tag.setDouble("temperatureAnomalyC", e.temperatureAnomalyC);
        tag.setDouble("moistureAnomaly01", e.moistureAnomaly01);
        tag.setDouble("wetSpellSeconds", e.wetSpellSeconds);
        tag.setDouble("drySpellSeconds", e.drySpellSeconds);
        tag.setDouble("memoryTauSeconds", e.memoryTauSeconds);
        return tag;
    }

    private static ClimateRegimeModel.Snapshot readClimateRegime(NBTTagCompound tag) {
        String context = "climateRegime";
        boolean enabled = requireBoolean(tag, "enabled", context);
        long seed = requireLong(tag, "seed", context);
        long advanceCount = requireLong(tag, "advanceCount", context);
        if (advanceCount < 0L) throw corrupt(context, "advanceCount must be non-negative");
        boolean initialized = requireBoolean(tag, "initialized", context);
        int seasonIndex = requireInt(tag, "seasonIndex", context);
        if (seasonIndex < 0 || seasonIndex > 3) throw corrupt(context, "seasonIndex out of range");
        String seasonName = tag.hasKey("seasonName", TAG_STRING) ? tag.getString("seasonName") : "Fall";
        ClimateRegimeModel.Envelope envelope = new ClimateRegimeModel.Envelope(
            nonNegative(requireFiniteDouble(tag, "timeSeconds", context)),
            clamp01(requireFiniteDouble(tag, "season01", context)),
            seasonIndex,
            seasonName,
            clampSigned(requireFiniteDouble(tag, "ensoIndex", context)),
            clampSigned(requireFiniteDouble(tag, "naoIndex", context)),
            clamp01(requireFiniteDouble(tag, "monsoonIndex", context)),
            clamp01(requireFiniteDouble(tag, "blocking01", context)),
            clampSigned(requireFiniteDouble(tag, "jetRegimeIndex", context)),
            clamp(requireFiniteDouble(tag, "jetSpeedFactor", context), 0.45D, 1.60D),
            clampSigned(requireFiniteDouble(tag, "stormTrackShiftX", context)),
            clampSigned(requireFiniteDouble(tag, "stormTrackShiftZ", context)),
            clamp(requireFiniteDouble(tag, "stormFrequencyMultiplier", context), 0.25D, 2.0D),
            clampSigned(requireFiniteDouble(tag, "wetDryIndex", context)),
            clamp(requireFiniteDouble(tag, "temperatureAnomalyC", context), -8.0D, 8.0D),
            clamp(requireFiniteDouble(tag, "moistureAnomaly01", context), -1.0D, 1.0D),
            nonNegative(requireFiniteDouble(tag, "wetSpellSeconds", context)),
            nonNegative(requireFiniteDouble(tag, "drySpellSeconds", context)),
            Math.max(1.0D, requireFiniteDouble(tag, "memoryTauSeconds", context)));
        return new ClimateRegimeModel.Snapshot(enabled, seed, envelope, advanceCount, initialized);
    }

    private static NBTTagCompound writeAirMass(AirMass.Snapshot mass) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("id", mass.id);
        tag.setString("type", mass.type == null ? AirMassType.POLAR_CONTINENTAL.name() : mass.type.name());
        tag.setDouble("x", mass.x);
        tag.setDouble("z", mass.z);
        tag.setDouble("radiusMeters", mass.radiusMeters);
        tag.setDouble("temperatureOffsetCelsius", mass.temperatureOffsetCelsius);
        tag.setDouble("humidityOffset", mass.humidityOffset);
        tag.setDouble("pressureOffsetHpa", mass.pressureOffsetHpa);
        tag.setDouble("velocityXMps", mass.velocityXMps);
        tag.setDouble("velocityZMps", mass.velocityZMps);
        return tag;
    }

    private static AirMass.Snapshot readAirMass(NBTTagCompound tag) {
        String context = "airMass";
        long id = requireLong(tag, "id", context);
        AirMassType type = requireEnum(tag, "type", AirMassType.class, context);
        return new AirMass.Snapshot(
            id,
            type,
            requireFiniteDouble(tag, "x", context),
            requireFiniteDouble(tag, "z", context),
            requireFiniteDouble(tag, "radiusMeters", context),
            requireFiniteDouble(tag, "temperatureOffsetCelsius", context),
            requireFiniteDouble(tag, "humidityOffset", context),
            requireFiniteDouble(tag, "pressureOffsetHpa", context),
            requireFiniteDouble(tag, "velocityXMps", context),
            requireFiniteDouble(tag, "velocityZMps", context));
    }

    private static NBTTagCompound writeFront(Front.Snapshot front) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setDouble("x", front.x);
        tag.setDouble("z", front.z);
        tag.setDouble("directionX", front.directionX);
        tag.setDouble("directionZ", front.directionZ);
        tag.setDouble("widthMeters", front.widthMeters);
        tag.setDouble("warmTemperatureOffsetCelsius", front.warmTemperatureOffsetCelsius);
        tag.setDouble("coldTemperatureOffsetCelsius", front.coldTemperatureOffsetCelsius);
        tag.setDouble("coldHumidityOffset", front.coldHumidityOffset);
        tag.setDouble("coldPressureOffsetHpa", front.coldPressureOffsetHpa);
        tag.setDouble("velocityXMps", front.velocityXMps);
        tag.setDouble("velocityZMps", front.velocityZMps);
        tag.setDouble("strength", front.strength);
        tag.setDouble("decayPerSecond", front.decayPerSecond);
        tag.setDouble(
            "lifetimeSeconds",
            Double.isInfinite(front.lifetimeSeconds) && front.lifetimeSeconds > 0.0D ? 0.0D : front.lifetimeSeconds);
        tag.setString("kind", front.kind == null ? FrontKind.COLD.name() : front.kind.name());
        tag.setDouble("halfLengthMeters", front.halfLengthMeters);
        tag.setDouble("ageSeconds", front.ageSeconds);
        return tag;
    }

    private static Front.Snapshot readFront(NBTTagCompound tag) {
        String context = "front";
        // 0 encodes an unbounded lifetime (Front maps <= 0 to +Infinity); accept legacy +Infinity tags too.
        double lifetimeSeconds = requireDouble(tag, "lifetimeSeconds", context);
        if (Double.isNaN(lifetimeSeconds) || lifetimeSeconds < 0.0D) {
            throw corrupt(context, "non-finite value for 'lifetimeSeconds'");
        }
        if (lifetimeSeconds == 0.0D || Double.isInfinite(lifetimeSeconds)) {
            lifetimeSeconds = Double.POSITIVE_INFINITY;
        }
        return new Front.Snapshot(
            requireFiniteDouble(tag, "x", context),
            requireFiniteDouble(tag, "z", context),
            requireFiniteDouble(tag, "directionX", context),
            requireFiniteDouble(tag, "directionZ", context),
            requireFiniteDouble(tag, "widthMeters", context),
            requireFiniteDouble(tag, "warmTemperatureOffsetCelsius", context),
            requireFiniteDouble(tag, "coldTemperatureOffsetCelsius", context),
            requireFiniteDouble(tag, "coldHumidityOffset", context),
            requireFiniteDouble(tag, "coldPressureOffsetHpa", context),
            requireFiniteDouble(tag, "velocityXMps", context),
            requireFiniteDouble(tag, "velocityZMps", context),
            requireFiniteDouble(tag, "strength", context),
            requireFiniteDouble(tag, "decayPerSecond", context),
            lifetimeSeconds,
            requireEnum(tag, "kind", FrontKind.class, context),
            requireFiniteDouble(tag, "halfLengthMeters", context),
            requireFiniteDouble(tag, "ageSeconds", context));
    }

    private static NBTTagCompound writeDerivedFront(AirMassFrontField.Snapshot front) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("coldId", front.coldId);
        tag.setLong("warmId", front.warmId);
        tag.setDouble("x", front.x);
        tag.setDouble("z", front.z);
        tag.setDouble("directionX", front.directionX);
        tag.setDouble("directionZ", front.directionZ);
        tag.setDouble("strength", front.strength);
        tag.setDouble("ageSeconds", front.ageSeconds);
        tag.setDouble("missingSeconds", front.missingSeconds);
        tag.setDouble("velocityXMps", front.velocityXMps);
        tag.setDouble("velocityZMps", front.velocityZMps);
        tag.setString("kind", front.kind == null ? FrontKind.COLD.name() : front.kind.name());
        tag.setDouble("halfLengthMeters", front.halfLengthMeters);
        tag.setDouble("warmTemperatureOffsetCelsius", front.warmTemperatureOffsetCelsius);
        tag.setDouble("coldTemperatureOffsetCelsius", front.coldTemperatureOffsetCelsius);
        tag.setDouble("coldHumidityOffset", front.coldHumidityOffset);
        tag.setDouble("coldPressureOffsetHpa", front.coldPressureOffsetHpa);
        return tag;
    }

    private static AirMassFrontField.Snapshot readDerivedFront(NBTTagCompound tag) {
        String context = "derivedFront";
        return new AirMassFrontField.Snapshot(
            requireLong(tag, "coldId", context),
            requireLong(tag, "warmId", context),
            requireFiniteDouble(tag, "x", context),
            requireFiniteDouble(tag, "z", context),
            requireFiniteDouble(tag, "directionX", context),
            requireFiniteDouble(tag, "directionZ", context),
            requireFiniteDouble(tag, "strength", context),
            requireFiniteDouble(tag, "ageSeconds", context),
            requireFiniteDouble(tag, "missingSeconds", context),
            requireFiniteDouble(tag, "velocityXMps", context),
            requireFiniteDouble(tag, "velocityZMps", context),
            requireEnum(tag, "kind", FrontKind.class, context),
            requireFiniteDouble(tag, "halfLengthMeters", context),
            requireFiniteDouble(tag, "warmTemperatureOffsetCelsius", context),
            requireFiniteDouble(tag, "coldTemperatureOffsetCelsius", context),
            requireFiniteDouble(tag, "coldHumidityOffset", context),
            requireFiniteDouble(tag, "coldPressureOffsetHpa", context));
    }

    private static NBTTagCompound writePressureSystem(PressureSystem.Snapshot system) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("id", system.id);
        tag.setString("kind", system.kind == null ? PressureKind.HIGH.name() : system.kind.name());
        tag.setDouble("x", system.x);
        tag.setDouble("z", system.z);
        tag.setDouble("radiusMeters", system.radiusMeters);
        tag.setDouble("peakDeltaHpa", system.peakDeltaHpa);
        tag.setDouble("velocityXMps", system.velocityXMps);
        tag.setDouble("velocityZMps", system.velocityZMps);
        return tag;
    }

    private static PressureSystem.Snapshot readPressureSystem(NBTTagCompound tag) {
        String context = "pressureSystem";
        return new PressureSystem.Snapshot(
            requireLong(tag, "id", context),
            requireEnum(tag, "kind", PressureKind.class, context),
            requireFiniteDouble(tag, "x", context),
            requireFiniteDouble(tag, "z", context),
            requireFiniteDouble(tag, "radiusMeters", context),
            requireFiniteDouble(tag, "peakDeltaHpa", context),
            requireFiniteDouble(tag, "velocityXMps", context),
            requireFiniteDouble(tag, "velocityZMps", context));
    }

    private static NBTTagCompound writeMoisture(MoistureGrid.Snapshot moisture) {
        if (moisture == null) throw new IllegalArgumentException("moisture");
        NBTTagCompound tag = new NBTTagCompound();
        putDoubleArray(tag, "humidity", moisture.humidity);
        tag.setDouble("timeSeconds", moisture.timeSeconds);
        return tag;
    }

    private static MoistureGrid.Snapshot readMoisture(NBTTagCompound tag) {
        String context = "moisture";
        double timeSeconds = requireFiniteDouble(tag, "timeSeconds", context);
        double[] humidity = requireDoubleArray(tag, "humidity", -1, MAX_MOISTURE_CELLS, true, context);
        if (humidity.length == 0) throw corrupt(context, "humidity grid must not be empty");
        return new MoistureGrid.Snapshot(humidity, timeSeconds);
    }

    // ---------------------------------------------------------------------
    // AtmosphereGrid.Snapshot
    // ---------------------------------------------------------------------

    private static boolean gridSparseEncodingEnabled = true;

    static void setGridSparseEncodingEnabledForTests(boolean enabled) {
        gridSparseEncodingEnabled = enabled;
    }

    private static void putGridDoubleArray(NBTTagCompound tag, String key, double[] values, long[] stats) {
        if (values == null) return;
        stats[0]++;
        long denseBytes = (long) values.length * 8L;
        putDoubleArray(tag, key, values);
        stats[2] += denseBytes;
        if (!gridSparseEncodingEnabled || values.length < 16) return;
        int nonzero = 0;
        for (double v : values) {
            if (!Double.isFinite(v)) return;
            if (v != 0.0D) nonzero++;
        }
        if (nonzero * 2 >= values.length) return;
        int[] indices = new int[nonzero];
        double[] sparseValues = new double[nonzero];
        int pos = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i] != 0.0D) {
                indices[pos] = i;
                sparseValues[pos] = values[i];
                pos++;
            }
        }
        NBTTagCompound sidecar = tag.hasKey("m63fSparse", TAG_COMPOUND) ? tag.getCompoundTag("m63fSparse")
            : new NBTTagCompound();
        NBTTagCompound sparse = new NBTTagCompound();
        sparse.setIntArray("indices", indices);
        putDoubleArray(sparse, "values", sparseValues);
        sidecar.setTag(key, sparse);
        tag.setTag("m63fSparse", sidecar);
        stats[1]++;
        stats[2] += (long) nonzero * 12L + 16L;
    }

    private static double[] readGridDoubleArray(NBTTagCompound tag, String key, int expected, int max, boolean required,
        String context) {
        if (tag.hasKey(key, TAG_INT_ARRAY) && tag.hasKey("m63fSparse", TAG_COMPOUND)) {
            NBTTagCompound sidecar = tag.getCompoundTag("m63fSparse");
            if (sidecar.hasKey(key, TAG_COMPOUND)) {
                double[] dense = requireDoubleArray(tag, key, expected, max, required, context);
                validateSparseSidecar(sidecar.getCompoundTag(key), key, dense, expected, max, context);
                return dense;
            }
        }
        if (tag.hasKey(key, TAG_COMPOUND)) {
            NBTTagCompound sparse = tag.getCompoundTag(key);
            int[] indices = sparse.getIntArray("indices");
            if (indices == null || indices.length > expected) {
                throw corrupt(context, "sparse array '" + key + "' has invalid indices length");
            }
            double[] values = requireDoubleArray(sparse, "values", indices.length, max, true, context);
            double[] dense = new double[expected];
            for (int i = 0; i < indices.length; i++) {
                int index = indices[i];
                if (index < 0 || index >= expected)
                    throw corrupt(context, "sparse array '" + key + "' index out of range");
                if (i > 0 && index <= indices[i - 1])
                    throw corrupt(context, "sparse array '" + key + "' indices not ascending");
                dense[index] = values[i];
            }
            return dense;
        }
        return requireDoubleArray(tag, key, expected, max, required, context);
    }

    private static void validateSparseSidecar(NBTTagCompound sparse, String key, double[] dense, int expected, int max,
        String context) {
        int[] indices = sparse.getIntArray("indices");
        if (indices == null || indices.length > expected) {
            throw corrupt(context, "sparse sidecar '" + key + "' has invalid indices length");
        }
        double[] values = requireDoubleArray(sparse, "values", indices.length, max, true, context);
        boolean[] seen = new boolean[expected];
        for (int i = 0; i < indices.length; i++) {
            int index = indices[i];
            if (index < 0 || index >= expected || seen[index]) {
                throw corrupt(context, "sparse sidecar '" + key + "' has invalid index");
            }
            seen[index] = true;
            if (dense[index] != values[i]) {
                throw corrupt(context, "sparse sidecar '" + key + "' disagrees with dense v4 values");
            }
        }
        for (int i = 0; i < expected; i++) {
            if (!seen[i] && dense[i] != 0.0D) {
                throw corrupt(context, "sparse sidecar '" + key + "' omitted a non-zero dense value");
            }
        }
    }

    private static NBTTagCompound writeGrid(AtmosphereGrid.Snapshot grid) {
        long startNanos = System.nanoTime();
        long[] stats = new long[3];
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("widthCells", grid.widthCells);
        tag.setInteger("heightCells", grid.heightCells);
        tag.setDouble("cellSizeMeters", grid.cellSizeMeters);
        tag.setDouble("originX", grid.originX);
        tag.setDouble("originZ", grid.originZ);
        tag.setBoolean("initialized", grid.initialized);
        tag.setDouble("timeSeconds", grid.timeSeconds);
        tag.setDouble("pendingSeconds", grid.pendingSeconds);
        tag.setLong("updateCount", grid.updateCount);
        tag.setInteger("feedbackStormCount", grid.feedbackStormCount);
        tag.setDouble("feedbackMoistureSink", grid.feedbackMoistureSink);
        tag.setDouble("feedbackCoolingC", grid.feedbackCoolingC);
        tag.setDouble("feedbackEvapReturn", grid.feedbackEvapReturn);
        tag.setDouble("feedbackColdPoolAddedMeters", grid.feedbackColdPoolAddedMeters);
        tag.setDouble("feedbackWindPeakMps", grid.feedbackWindPeakMps);

        putGridDoubleArray(tag, "temperatureC", grid.temperatureC, stats);
        putGridDoubleArray(tag, "humidity01", grid.humidity01, stats);
        putGridDoubleArray(tag, "pressurePerturbHpa", grid.pressurePerturbHpa, stats);
        putGridDoubleArray(tag, "windXMps", grid.windXMps, stats);
        putGridDoubleArray(tag, "windZMps", grid.windZMps, stats);
        putGridDoubleArray(tag, "verticalMps", grid.verticalMps, stats);
        putGridDoubleArray(tag, "cloud01", grid.cloud01, stats);
        putGridDoubleArray(tag, "basePressureHpa", grid.basePressureHpa, stats);
        putGridDoubleArray(tag, "elevationMeters", grid.elevationMeters, stats);
        putGridDoubleArray(tag, "normalizedTemperature", grid.normalizedTemperature, stats);
        putGridDoubleArray(tag, "pblDepthMeters", grid.pblDepthMeters, stats);
        putGridDoubleArray(tag, "coldPoolDepthMeters", grid.coldPoolDepthMeters, stats);
        putGridDoubleArray(tag, "coldPoolStrength01", grid.coldPoolStrength01, stats);
        putGridDoubleArray(tag, "frontogenesis01", grid.frontogenesis01, stats);
        putGridDoubleArray(tag, "jetLift01", grid.jetLift01, stats);
        putGridDoubleArray(tag, "frontLift01", grid.frontLift01, stats);
        putIntArray(tag, "surfaceTypeOrdinal", grid.surfaceTypeOrdinal);
        putGridDoubleArray(tag, "vegetation01", grid.vegetation01, stats);
        putGridDoubleArray(tag, "terrainSlope01", grid.terrainSlope01, stats);
        putGridDoubleArray(tag, "surfaceMoisture01", grid.surfaceMoisture01, stats);
        putGridDoubleArray(tag, "rootZoneMoisture01", grid.rootZoneMoisture01, stats);
        putGridDoubleArray(tag, "snowDepthMeters", grid.snowDepthMeters, stats);
        putGridDoubleArray(tag, "snowAlbedo01", grid.snowAlbedo01, stats);
        putGridDoubleArray(tag, "surfaceAlbedo01", grid.surfaceAlbedo01, stats);
        putGridDoubleArray(tag, "absorbedSolarWm2", grid.absorbedSolarWm2, stats);
        putGridDoubleArray(tag, "longwaveLossWm2", grid.longwaveLossWm2, stats);
        putGridDoubleArray(tag, "netRadiationWm2", grid.netRadiationWm2, stats);
        putGridDoubleArray(tag, "sensibleHeatFluxWm2", grid.sensibleHeatFluxWm2, stats);
        putGridDoubleArray(tag, "latentHeatFluxWm2", grid.latentHeatFluxWm2, stats);
        putGridDoubleArray(tag, "orographicLift01", grid.orographicLift01, stats);
        putGridDoubleArray(tag, "rainShadow01", grid.rainShadow01, stats);
        putGridDoubleArray(tag, "terrainBlocking01", grid.terrainBlocking01, stats);
        putGridDoubleArray(tag, "precipitationProxy01", grid.precipitationProxy01, stats);
        putGridDoubleArray(tag, "cloudLiquid01", grid.cloudLiquid01, stats);
        putGridDoubleArray(tag, "cloudIce01", grid.cloudIce01, stats);
        putGridDoubleArray(tag, "rain01", grid.rain01, stats);
        putGridDoubleArray(tag, "snow01", grid.snow01, stats);
        putGridDoubleArray(tag, "graupel01", grid.graupel01, stats);
        putGridDoubleArray(tag, "precipitationFlux01", grid.precipitationFlux01, stats);
        putGridDoubleArray(tag, "surfaceRainRate01", grid.surfaceRainRate01, stats);
        putGridDoubleArray(tag, "surfaceSnowRate01", grid.surfaceSnowRate01, stats);
        putGridDoubleArray(tag, "reflectivityDbz", grid.reflectivityDbz, stats);
        putGridDoubleArray(tag, "freezingLevelMeters", grid.freezingLevelMeters, stats);
        putGridDoubleArray(tag, "snowLevelMeters", grid.snowLevelMeters, stats);
        putGridDoubleArray(tag, "subCloudEvaporation01", grid.subCloudEvaporation01, stats);
        putGridDoubleArray(tag, "precipitationEfficiency01", grid.precipitationEfficiency01, stats);
        putGridDoubleArray(tag, "airMass", grid.airMass, stats);
        putGridDoubleArray(tag, "hailMass01", grid.hailMass01, stats);
        putGridDoubleArray(tag, "hailNumber01", grid.hailNumber01, stats);
        putGridDoubleArray(tag, "hailMeanDiameterMm", grid.hailMeanDiameterMm, stats);
        putGridDoubleArray(tag, "hailMaxDiameterMm", grid.hailMaxDiameterMm, stats);
        putGridDoubleArray(tag, "anvilIce01", grid.anvilIce01, stats);
        putGridDoubleArray(tag, "outflow01", grid.outflow01, stats);
        putGridDoubleArray(tag, "resolvedConvectionCooldownUntil", grid.resolvedConvectionCooldownUntil, stats);
        tag.setInteger("resolvedConvectionCandidateCount", grid.resolvedConvectionCandidateCount);
        tag.setInteger("resolvedConvectionTriggerCount", grid.resolvedConvectionTriggerCount);
        tag.setDouble("resolvedConvectionConsumedMoisture", grid.resolvedConvectionConsumedMoisture);
        tag.setDouble("resolvedConvectionConsumedEnergyC", grid.resolvedConvectionConsumedEnergyC);
        if (grid.budgetLedger != null) tag.setTag("budgetLedger", writeBudgetLedger(grid.budgetLedger));
        if (grid.m63d != null) tag.setTag("m63d", writeGridM63d(grid.m63d, stats));
        GridPersistenceTelemetry.recordGridWrite(
            System.nanoTime() - startNanos,
            grid.widthCells * grid.heightCells,
            grid.temperatureC == null ? 0 : grid.temperatureC.length,
            (int) stats[0],
            (int) stats[1],
            stats[2]);
        return tag;
    }

    private static NBTTagCompound writeGridM63d(AtmosphereGrid.Snapshot.M63dState m, long[] stats) {
        NBTTagCompound tag = new NBTTagCompound();
        putGridDoubleArray(tag, "oceanSstAnomalyC", m.oceanSstAnomalyC, stats);
        putGridDoubleArray(tag, "oceanCurrentXMps", m.oceanCurrentXMps, stats);
        putGridDoubleArray(tag, "oceanCurrentZMps", m.oceanCurrentZMps, stats);
        putGridDoubleArray(tag, "oceanHeatTransport01", m.oceanHeatTransport01, stats);
        putGridDoubleArray(tag, "landOceanRecycling01", m.landOceanRecycling01, stats);
        putGridDoubleArray(tag, "runoff01", m.runoff01, stats);
        putGridDoubleArray(tag, "riverFlow01", m.riverFlow01, stats);
        putGridDoubleArray(tag, "floodStorage01", m.floodStorage01, stats);
        putGridDoubleArray(tag, "wetSpellSeconds", m.wetSpellSeconds, stats);
        putGridDoubleArray(tag, "drySpellSeconds", m.drySpellSeconds, stats);
        putGridDoubleArray(tag, "wetDryMemory01", m.wetDryMemory01, stats);
        tag.setDouble("oceanRecycledMoistureTotal01", m.oceanRecycledMoistureTotal01);
        tag.setDouble("hydrologyRoutedTotal01", m.hydrologyRoutedTotal01);
        tag.setDouble("hydrologyLateralTotal01", m.hydrologyLateralTotal01);
        tag.setDouble("hydrologyFloodSpillTotal01", m.hydrologyFloodSpillTotal01);
        tag.setDouble("lastRegimeEnsoIndex", m.lastRegimeEnsoIndex);
        tag.setDouble("lastRegimeNaoIndex", m.lastRegimeNaoIndex);
        tag.setDouble("lastRegimeMonsoonIndex", m.lastRegimeMonsoonIndex);
        tag.setDouble("lastRegimeBlocking01", m.lastRegimeBlocking01);
        tag.setDouble("lastRegimeJetRegimeIndex", m.lastRegimeJetRegimeIndex);
        tag.setDouble("lastRegimeJetSpeedFactor", m.lastRegimeJetSpeedFactor);
        tag.setDouble("lastRegimeStormTrackShiftX", m.lastRegimeStormTrackShiftX);
        tag.setDouble("lastRegimeStormTrackShiftZ", m.lastRegimeStormTrackShiftZ);
        tag.setDouble("lastRegimeWetDryIndex", m.lastRegimeWetDryIndex);
        tag.setDouble("lastRegimeTemperatureAnomalyC", m.lastRegimeTemperatureAnomalyC);
        tag.setDouble("lastRegimeMoistureAnomaly01", m.lastRegimeMoistureAnomaly01);
        tag.setDouble("lastRegimeStormFrequencyMultiplier", m.lastRegimeStormFrequencyMultiplier);
        return tag;
    }

    private static AtmosphereGrid.Snapshot.M63dState readGridM63d(NBTTagCompound tag, int columnCount) {
        String context = "grid.m63d";
        return new AtmosphereGrid.Snapshot.M63dState(
            readOptionalColumnArray(tag, "oceanSstAnomalyC", columnCount, context),
            readOptionalColumnArray(tag, "oceanCurrentXMps", columnCount, context),
            readOptionalColumnArray(tag, "oceanCurrentZMps", columnCount, context),
            readOptionalColumnArray(tag, "oceanHeatTransport01", columnCount, context),
            readOptionalColumnArray(tag, "landOceanRecycling01", columnCount, context),
            readOptionalColumnArray(tag, "runoff01", columnCount, context),
            readOptionalColumnArray(tag, "riverFlow01", columnCount, context),
            readOptionalColumnArray(tag, "floodStorage01", columnCount, context),
            readOptionalColumnArray(tag, "wetSpellSeconds", columnCount, context),
            readOptionalColumnArray(tag, "drySpellSeconds", columnCount, context),
            readOptionalColumnArray(tag, "wetDryMemory01", columnCount, context),
            nonNegative(optionalFiniteDouble(tag, "oceanRecycledMoistureTotal01", 0.0D, context)),
            nonNegative(optionalFiniteDouble(tag, "hydrologyRoutedTotal01", 0.0D, context)),
            nonNegative(optionalFiniteDouble(tag, "hydrologyLateralTotal01", 0.0D, context)),
            nonNegative(optionalFiniteDouble(tag, "hydrologyFloodSpillTotal01", 0.0D, context)),
            clampSigned(optionalFiniteDouble(tag, "lastRegimeEnsoIndex", 0.0D, context)),
            clampSigned(optionalFiniteDouble(tag, "lastRegimeNaoIndex", 0.0D, context)),
            clamp01(optionalFiniteDouble(tag, "lastRegimeMonsoonIndex", 0.0D, context)),
            clamp01(optionalFiniteDouble(tag, "lastRegimeBlocking01", 0.0D, context)),
            clampSigned(optionalFiniteDouble(tag, "lastRegimeJetRegimeIndex", 0.0D, context)),
            clamp(optionalFiniteDouble(tag, "lastRegimeJetSpeedFactor", 1.0D, context), 0.45D, 1.60D),
            clampSigned(optionalFiniteDouble(tag, "lastRegimeStormTrackShiftX", 0.0D, context)),
            clampSigned(optionalFiniteDouble(tag, "lastRegimeStormTrackShiftZ", 0.0D, context)),
            clampSigned(optionalFiniteDouble(tag, "lastRegimeWetDryIndex", 0.0D, context)),
            clamp(optionalFiniteDouble(tag, "lastRegimeTemperatureAnomalyC", 0.0D, context), -8.0D, 8.0D),
            clamp(optionalFiniteDouble(tag, "lastRegimeMoistureAnomaly01", 0.0D, context), -1.0D, 1.0D),
            clamp(optionalFiniteDouble(tag, "lastRegimeStormFrequencyMultiplier", 1.0D, context), 0.25D, 2.0D));
    }

    private static double[] readOptionalColumnArray(NBTTagCompound tag, String key, int columnCount, String context) {
        if (!tag.hasKey(key)) return new double[columnCount];
        return readGridDoubleArray(tag, key, columnCount, MAX_GRID_COLUMNS, true, context);
    }

    private static double nonNegative(double value) {
        return value > 0.0D ? value : 0.0D;
    }

    private static double clampSigned(double value) {
        return Math.max(-1.0D, Math.min(1.0D, value));
    }

    private static NBTTagCompound writeBudgetLedger(GridBudgetLedger ledger) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setBoolean("enabled", ledger.enabled);
        tag.setBoolean("initialized", ledger.initialized);
        tag.setDouble("dryAirMass", ledger.dryAirMass);
        tag.setDouble("moisture", ledger.moisture);
        tag.setDouble("thermalEnergy", ledger.thermalEnergy);
        tag.setDouble("initialDryAirMass", ledger.initialDryAirMass);
        tag.setDouble("initialMoisture", ledger.initialMoisture);
        tag.setDouble("initialThermalEnergy", ledger.initialThermalEnergy);
        tag.setDouble("boundaryMassFlux", ledger.boundaryMassFlux);
        tag.setDouble("boundaryMoistureFlux", ledger.boundaryMoistureFlux);
        tag.setDouble("boundaryThermalEnergyFlux", ledger.boundaryThermalEnergyFlux);
        tag.setDouble("surfaceMoistureFlux", ledger.surfaceMoistureFlux);
        tag.setDouble("surfaceThermalEnergyFlux", ledger.surfaceThermalEnergyFlux);
        tag.setDouble("microphysicsMoistureSource", ledger.microphysicsMoistureSource);
        tag.setDouble("microphysicsThermalEnergySource", ledger.microphysicsThermalEnergySource);
        tag.setDouble("stormHandoffMoisture", ledger.stormHandoffMoisture);
        tag.setDouble("stormHandoffThermalEnergy", ledger.stormHandoffThermalEnergy);
        tag.setDouble("synopticExchangeMoisture", ledger.synopticExchangeMoisture);
        tag.setDouble("synopticExchangeThermalEnergy", ledger.synopticExchangeThermalEnergy);
        tag.setDouble("resolvedConvectionMoisture", ledger.resolvedConvectionMoisture);
        tag.setDouble("resolvedConvectionThermalEnergy", ledger.resolvedConvectionThermalEnergy);
        tag.setDouble("numericalDissipationMass", ledger.numericalDissipationMass);
        tag.setDouble("numericalDissipationMoisture", ledger.numericalDissipationMoisture);
        tag.setDouble("numericalDissipationThermalEnergy", ledger.numericalDissipationThermalEnergy);
        return tag;
    }

    private static GridBudgetLedger readBudgetLedger(NBTTagCompound tag) {
        String context = "budgetLedger";
        GridBudgetLedger ledger = GridBudgetLedger.disabled();
        // Build a ledger through the public snapshot fields by reusing the accumulator through reflection-free
        // constructor surface: the grid restores optional ledger fields through a lightweight snapshot rebuild below.
        double dryAirMass = optionalFiniteDouble(tag, "dryAirMass", 0.0D, context);
        double moisture = optionalFiniteDouble(tag, "moisture", 0.0D, context);
        double thermalEnergy = optionalFiniteDouble(tag, "thermalEnergy", 0.0D, context);
        double initialDryAirMass = optionalFiniteDouble(tag, "initialDryAirMass", dryAirMass, context);
        double initialMoisture = optionalFiniteDouble(tag, "initialMoisture", moisture, context);
        double initialThermalEnergy = optionalFiniteDouble(tag, "initialThermalEnergy", thermalEnergy, context);
        double boundaryMassFlux = optionalFiniteDouble(tag, "boundaryMassFlux", 0.0D, context);
        double boundaryMoistureFlux = optionalFiniteDouble(tag, "boundaryMoistureFlux", 0.0D, context);
        double boundaryThermalEnergyFlux = optionalFiniteDouble(tag, "boundaryThermalEnergyFlux", 0.0D, context);
        double surfaceMoistureFlux = optionalFiniteDouble(tag, "surfaceMoistureFlux", 0.0D, context);
        double surfaceThermalEnergyFlux = optionalFiniteDouble(tag, "surfaceThermalEnergyFlux", 0.0D, context);
        double microphysicsMoistureSource = optionalFiniteDouble(tag, "microphysicsMoistureSource", 0.0D, context);
        double microphysicsThermalEnergySource = optionalFiniteDouble(
            tag,
            "microphysicsThermalEnergySource",
            0.0D,
            context);
        double stormHandoffMoisture = optionalFiniteDouble(tag, "stormHandoffMoisture", 0.0D, context);
        double stormHandoffThermalEnergy = optionalFiniteDouble(tag, "stormHandoffThermalEnergy", 0.0D, context);
        double synopticExchangeMoisture = optionalFiniteDouble(tag, "synopticExchangeMoisture", 0.0D, context);
        double synopticExchangeThermalEnergy = optionalFiniteDouble(
            tag,
            "synopticExchangeThermalEnergy",
            0.0D,
            context);
        double resolvedConvectionMoisture = optionalFiniteDouble(tag, "resolvedConvectionMoisture", 0.0D, context);
        double resolvedConvectionThermalEnergy = optionalFiniteDouble(
            tag,
            "resolvedConvectionThermalEnergy",
            0.0D,
            context);
        double dissipationMass = optionalFiniteDouble(tag, "numericalDissipationMass", 0.0D, context);
        double dissipationMoisture = optionalFiniteDouble(tag, "numericalDissipationMoisture", 0.0D, context);
        double dissipationThermal = optionalFiniteDouble(tag, "numericalDissipationThermalEnergy", 0.0D, context);
        return GridBudgetLedger.restoreFromSnapshot(
            tag.getBoolean("enabled"),
            tag.getBoolean("initialized"),
            dryAirMass,
            moisture,
            thermalEnergy,
            initialDryAirMass,
            initialMoisture,
            initialThermalEnergy,
            boundaryMassFlux,
            boundaryMoistureFlux,
            boundaryThermalEnergyFlux,
            surfaceMoistureFlux,
            surfaceThermalEnergyFlux,
            microphysicsMoistureSource,
            microphysicsThermalEnergySource,
            stormHandoffMoisture,
            stormHandoffThermalEnergy,
            synopticExchangeMoisture,
            synopticExchangeThermalEnergy,
            resolvedConvectionMoisture,
            resolvedConvectionThermalEnergy,
            dissipationMass,
            dissipationMoisture,
            dissipationThermal);
    }

    private static NBTTagCompound writeBaroclinic(BaroclinicModel.Snapshot snapshot) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("stepCount", snapshot.stepCount);
        tag.setInteger("coupledSystemCount", snapshot.coupledSystemCount);
        tag.setInteger("occludedSystemCount", snapshot.occludedSystemCount);
        tag.setInteger("dissipatedSystemCount", snapshot.dissipatedSystemCount);
        tag.setDouble("totalAbsolutePressureChangeHpa", snapshot.totalAbsolutePressureChangeHpa);
        tag.setDouble("maxWaveStrength01", snapshot.maxWaveStrength01);
        tag.setDouble("lastStepMaxThermalAdvection01", snapshot.lastStepMaxThermalAdvection01);
        tag.setDouble("lastStepMaxFrontogenesis01", snapshot.lastStepMaxFrontogenesis01);
        tag.setDouble("lastStepMaxThermalWindMps", snapshot.lastStepMaxThermalWindMps);
        NBTTagList waves = new NBTTagList();
        for (BaroclinicModel.WaveSnapshot wave : snapshot.waves) {
            NBTTagCompound w = new NBTTagCompound();
            w.setLong("id", wave.id);
            w.setString("kind", wave.kind == null ? PressureKind.LOW.name() : wave.kind.name());
            w.setDouble("strength01", wave.strength01);
            w.setDouble("occlusion01", wave.occlusion01);
            w.setString("stage", wave.stage == null ? BaroclinicModel.CycloneStage.WAVE.name() : wave.stage.name());
            w.setDouble("ageSeconds", wave.ageSeconds);
            w.setDouble("frontStrength01", wave.frontStrength01);
            w.setDouble("thermalAdvection01", wave.thermalAdvection01);
            w.setDouble("frontogenesis01", wave.frontogenesis01);
            w.setDouble("thermalWindMps", wave.thermalWindMps);
            w.setDouble("jetCoupling01", wave.jetCoupling01);
            w.setDouble("baroclinicPotential01", wave.baroclinicPotential01);
            w.setDouble("lastPressureTendencyHpa", wave.lastPressureTendencyHpa);
            w.setDouble("lastPressureDeltaHpa", wave.lastPressureDeltaHpa);
            w.setBoolean("dissipated", wave.dissipated);
            waves.appendTag(w);
        }
        tag.setTag("waves", waves);
        return tag;
    }

    private static BaroclinicModel.Snapshot readBaroclinic(NBTTagCompound tag) {
        String context = "baroclinic";
        long stepCount = Math.max(0L, tag.getLong("stepCount"));
        int coupled = Math.max(0, tag.getInteger("coupledSystemCount"));
        int occluded = Math.max(0, tag.getInteger("occludedSystemCount"));
        int dissipated = Math.max(0, tag.getInteger("dissipatedSystemCount"));
        double totalPressure = optionalFiniteNonNegative(tag, "totalAbsolutePressureChangeHpa", context);
        double maxStrength = clamp01(optionalFiniteDouble(tag, "maxWaveStrength01", 0.0D, context));
        double maxAdvection = clamp01(optionalFiniteDouble(tag, "lastStepMaxThermalAdvection01", 0.0D, context));
        double maxFrontogenesis = clamp01(optionalFiniteDouble(tag, "lastStepMaxFrontogenesis01", 0.0D, context));
        double maxThermalWind = optionalFiniteNonNegative(tag, "lastStepMaxThermalWindMps", context);
        List<BaroclinicModel.WaveSnapshot> waves = new ArrayList<BaroclinicModel.WaveSnapshot>();
        if (tag.hasKey("waves", TAG_LIST)) {
            NBTTagList list = tag.getTagList("waves", TAG_COMPOUND);
            int count = Math.min(list.tagCount(), 128);
            for (int i = 0; i < count; i++) {
                NBTTagCompound w = list.getCompoundTagAt(i);
                if (w == null) continue;
                PressureKind kind = parseEnum(PressureKind.class, w.getString("kind"), PressureKind.LOW);
                BaroclinicModel.CycloneStage stage = parseEnum(
                    BaroclinicModel.CycloneStage.class,
                    w.getString("stage"),
                    BaroclinicModel.CycloneStage.WAVE);
                waves.add(
                    new BaroclinicModel.WaveSnapshot(
                        w.getLong("id"),
                        kind,
                        clamp01(optionalFiniteDouble(w, "strength01", 0.0D, context)),
                        clamp01(optionalFiniteDouble(w, "occlusion01", 0.0D, context)),
                        stage,
                        optionalFiniteNonNegative(w, "ageSeconds", context),
                        clamp01(optionalFiniteDouble(w, "frontStrength01", 0.0D, context)),
                        clamp(optionalFiniteDouble(w, "thermalAdvection01", 0.0D, context), -1.0D, 1.0D),
                        clamp01(optionalFiniteDouble(w, "frontogenesis01", 0.0D, context)),
                        optionalFiniteNonNegative(w, "thermalWindMps", context),
                        clamp01(optionalFiniteDouble(w, "jetCoupling01", 0.0D, context)),
                        clamp01(optionalFiniteDouble(w, "baroclinicPotential01", 0.0D, context)),
                        optionalFiniteDouble(w, "lastPressureTendencyHpa", 0.0D, context),
                        optionalFiniteDouble(w, "lastPressureDeltaHpa", 0.0D, context),
                        w.getBoolean("dissipated") || stage == BaroclinicModel.CycloneStage.DISSIPATED));
            }
        }
        return new BaroclinicModel.Snapshot(
            waves,
            stepCount,
            coupled,
            occluded,
            dissipated,
            totalPressure,
            maxStrength,
            maxAdvection,
            maxFrontogenesis,
            maxThermalWind);
    }

    private static double optionalFiniteDouble(NBTTagCompound tag, String key, double fallback, String context) {
        if (!tag.hasKey(key, TAG_DOUBLE)) return fallback;
        double value = tag.getDouble(key);
        if (!Double.isFinite(value)) throw corrupt(context, "field '" + key + "' must be finite");
        return value;
    }

    private static double optionalFiniteNonNegative(NBTTagCompound tag, String key, String context) {
        double value = optionalFiniteDouble(tag, key, 0.0D, context);
        if (value < 0.0D) throw corrupt(context, "field '" + key + "' must be non-negative");
        return value;
    }

    private static double clamp01(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String name, E fallback) {
        if (name == null) return fallback;
        try {
            return Enum.valueOf(type, name);
        } catch (IllegalArgumentException ignored) {
            return fallback;
        }
    }

    private static AtmosphereGrid.Snapshot readGrid(NBTTagCompound tag) {
        long startNanos = System.nanoTime();
        String context = "grid";
        int widthCells = requireInt(tag, "widthCells", context);
        int heightCells = requireInt(tag, "heightCells", context);
        if (widthCells <= 0 || widthCells > MAX_GRID_SIDE) {
            throw corrupt(context, "invalid widthCells " + widthCells);
        }
        if (heightCells <= 0 || heightCells > MAX_GRID_SIDE) {
            throw corrupt(context, "invalid heightCells " + heightCells);
        }
        int columnCount = widthCells * heightCells;
        if (columnCount > MAX_GRID_COLUMNS) throw corrupt(context, "grid topology exceeds cell cap");
        int pointCount = columnCount * AtmosphereGridConfig.LEVEL_COUNT;
        if (pointCount > MAX_GRID_POINTS) throw corrupt(context, "grid topology exceeds point cap");

        double cellSizeMeters = requireFiniteDouble(tag, "cellSizeMeters", context);
        if (cellSizeMeters <= 0.0D) throw corrupt(context, "cellSizeMeters must be positive");
        double originX = requireFiniteDouble(tag, "originX", context);
        double originZ = requireFiniteDouble(tag, "originZ", context);
        boolean initialized = requireBoolean(tag, "initialized", context);
        double timeSeconds = requireFiniteDouble(tag, "timeSeconds", context);
        double pendingSeconds = requireFiniteDouble(tag, "pendingSeconds", context);
        if (pendingSeconds < 0.0D) throw corrupt(context, "pendingSeconds must be non-negative");
        long updateCount = requireLong(tag, "updateCount", context);
        if (updateCount < 0L) throw corrupt(context, "updateCount must be non-negative");
        int feedbackStormCount = requireInt(tag, "feedbackStormCount", context);
        if (feedbackStormCount < 0) throw corrupt(context, "feedbackStormCount must be non-negative");
        double feedbackMoistureSink = requireFiniteDouble(tag, "feedbackMoistureSink", context);
        double feedbackCoolingC = requireFiniteDouble(tag, "feedbackCoolingC", context);
        double feedbackEvapReturn = requireFiniteDouble(tag, "feedbackEvapReturn", context);
        double feedbackColdPoolAddedMeters = requireFiniteDouble(tag, "feedbackColdPoolAddedMeters", context);
        double feedbackWindPeakMps = requireFiniteDouble(tag, "feedbackWindPeakMps", context);
        if (feedbackMoistureSink < 0.0D || feedbackCoolingC < 0.0D
            || feedbackEvapReturn < 0.0D
            || feedbackColdPoolAddedMeters < 0.0D
            || feedbackWindPeakMps < 0.0D) {
            throw corrupt(context, "feedback counters must be non-negative");
        }

        double[] temperatureC = readGridDoubleArray(tag, "temperatureC", pointCount, MAX_GRID_POINTS, true, context);
        double[] humidity01 = readGridDoubleArray(tag, "humidity01", pointCount, MAX_GRID_POINTS, true, context);
        double[] pressurePerturbHpa = readGridDoubleArray(
            tag,
            "pressurePerturbHpa",
            pointCount,
            MAX_GRID_POINTS,
            true,
            context);
        double[] windXMps = readGridDoubleArray(tag, "windXMps", pointCount, MAX_GRID_POINTS, true, context);
        double[] windZMps = readGridDoubleArray(tag, "windZMps", pointCount, MAX_GRID_POINTS, true, context);
        double[] verticalMps = readGridDoubleArray(tag, "verticalMps", pointCount, MAX_GRID_POINTS, true, context);
        double[] cloud01 = readGridDoubleArray(tag, "cloud01", pointCount, MAX_GRID_POINTS, true, context);
        double[] basePressureHpa = readGridDoubleArray(
            tag,
            "basePressureHpa",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] elevationMeters = readGridDoubleArray(
            tag,
            "elevationMeters",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] normalizedTemperature = readGridDoubleArray(
            tag,
            "normalizedTemperature",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] pblDepthMeters = readGridDoubleArray(
            tag,
            "pblDepthMeters",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] coldPoolDepthMeters = readGridDoubleArray(
            tag,
            "coldPoolDepthMeters",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] coldPoolStrength01 = readGridDoubleArray(
            tag,
            "coldPoolStrength01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] frontogenesis01 = readGridDoubleArray(
            tag,
            "frontogenesis01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] jetLift01 = readGridDoubleArray(tag, "jetLift01", columnCount, MAX_GRID_COLUMNS, true, context);
        double[] frontLift01 = readGridDoubleArray(tag, "frontLift01", columnCount, MAX_GRID_COLUMNS, true, context);
        int[] surfaceTypeOrdinal = requireIntArray(tag, "surfaceTypeOrdinal", columnCount, MAX_GRID_COLUMNS, context);
        SurfaceType[] surfaceTypes = SurfaceType.values();
        for (int i = 0; i < surfaceTypeOrdinal.length; i++) {
            int ordinal = surfaceTypeOrdinal[i];
            if (ordinal < 0 || ordinal >= surfaceTypes.length) {
                throw corrupt(context, "invalid surfaceTypeOrdinal " + ordinal);
            }
        }
        double[] vegetation01 = readGridDoubleArray(tag, "vegetation01", columnCount, MAX_GRID_COLUMNS, true, context);
        double[] terrainSlope01 = readGridDoubleArray(
            tag,
            "terrainSlope01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] surfaceMoisture01 = readGridDoubleArray(
            tag,
            "surfaceMoisture01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] rootZoneMoisture01 = readGridDoubleArray(
            tag,
            "rootZoneMoisture01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] snowDepthMeters = readGridDoubleArray(
            tag,
            "snowDepthMeters",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] snowAlbedo01 = readGridDoubleArray(tag, "snowAlbedo01", columnCount, MAX_GRID_COLUMNS, true, context);
        double[] surfaceAlbedo01 = readGridDoubleArray(
            tag,
            "surfaceAlbedo01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] absorbedSolarWm2 = readGridDoubleArray(
            tag,
            "absorbedSolarWm2",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] longwaveLossWm2 = readGridDoubleArray(
            tag,
            "longwaveLossWm2",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] netRadiationWm2 = readGridDoubleArray(
            tag,
            "netRadiationWm2",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] sensibleHeatFluxWm2 = readGridDoubleArray(
            tag,
            "sensibleHeatFluxWm2",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] latentHeatFluxWm2 = readGridDoubleArray(
            tag,
            "latentHeatFluxWm2",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] orographicLift01 = readGridDoubleArray(
            tag,
            "orographicLift01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] rainShadow01 = readGridDoubleArray(tag, "rainShadow01", columnCount, MAX_GRID_COLUMNS, true, context);
        double[] terrainBlocking01 = readGridDoubleArray(
            tag,
            "terrainBlocking01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] precipitationProxy01 = readGridDoubleArray(
            tag,
            "precipitationProxy01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] cloudLiquid01 = readGridDoubleArray(tag, "cloudLiquid01", pointCount, MAX_GRID_POINTS, true, context);
        double[] cloudIce01 = readGridDoubleArray(tag, "cloudIce01", pointCount, MAX_GRID_POINTS, true, context);
        double[] rain01 = readGridDoubleArray(tag, "rain01", pointCount, MAX_GRID_POINTS, true, context);
        double[] snow01 = readGridDoubleArray(tag, "snow01", pointCount, MAX_GRID_POINTS, true, context);
        double[] graupel01 = readGridDoubleArray(tag, "graupel01", pointCount, MAX_GRID_POINTS, true, context);
        double[] precipitationFlux01 = readGridDoubleArray(
            tag,
            "precipitationFlux01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] surfaceRainRate01 = readGridDoubleArray(
            tag,
            "surfaceRainRate01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] surfaceSnowRate01 = readGridDoubleArray(
            tag,
            "surfaceSnowRate01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] reflectivityDbz = readGridDoubleArray(
            tag,
            "reflectivityDbz",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] freezingLevelMeters = readGridDoubleArray(
            tag,
            "freezingLevelMeters",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] snowLevelMeters = readGridDoubleArray(
            tag,
            "snowLevelMeters",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] subCloudEvaporation01 = readGridDoubleArray(
            tag,
            "subCloudEvaporation01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);
        double[] precipitationEfficiency01 = readGridDoubleArray(
            tag,
            "precipitationEfficiency01",
            columnCount,
            MAX_GRID_COLUMNS,
            true,
            context);

        double[] airMass = null;
        if (tag.hasKey("airMass")) {
            airMass = readGridDoubleArray(tag, "airMass", pointCount, MAX_GRID_POINTS, true, context);
        }
        double[] hailMass01 = null;
        if (tag.hasKey("hailMass01")) {
            hailMass01 = readGridDoubleArray(tag, "hailMass01", pointCount, MAX_GRID_POINTS, true, context);
        }
        double[] hailNumber01 = null;
        if (tag.hasKey("hailNumber01")) {
            hailNumber01 = readGridDoubleArray(tag, "hailNumber01", pointCount, MAX_GRID_POINTS, true, context);
        }
        double[] hailMeanDiameterMm = null;
        if (tag.hasKey("hailMeanDiameterMm")) {
            hailMeanDiameterMm = readGridDoubleArray(
                tag,
                "hailMeanDiameterMm",
                columnCount,
                MAX_GRID_COLUMNS,
                true,
                context);
        }
        double[] hailMaxDiameterMm = null;
        if (tag.hasKey("hailMaxDiameterMm")) {
            hailMaxDiameterMm = readGridDoubleArray(
                tag,
                "hailMaxDiameterMm",
                columnCount,
                MAX_GRID_COLUMNS,
                true,
                context);
        }
        double[] anvilIce01 = null;
        if (tag.hasKey("anvilIce01")) {
            anvilIce01 = readGridDoubleArray(tag, "anvilIce01", columnCount, MAX_GRID_COLUMNS, true, context);
        }
        double[] outflow01 = null;
        if (tag.hasKey("outflow01")) {
            outflow01 = readGridDoubleArray(tag, "outflow01", columnCount, MAX_GRID_COLUMNS, true, context);
        }
        double[] resolvedConvectionCooldownUntil = null;
        if (tag.hasKey("resolvedConvectionCooldownUntil")) {
            resolvedConvectionCooldownUntil = readGridDoubleArray(
                tag,
                "resolvedConvectionCooldownUntil",
                columnCount,
                MAX_GRID_COLUMNS,
                false,
                context);
        }
        int resolvedConvectionCandidateCount = tag.hasKey("resolvedConvectionCandidateCount")
            ? requireInt(tag, "resolvedConvectionCandidateCount", context)
            : 0;
        int resolvedConvectionTriggerCount = tag.hasKey("resolvedConvectionTriggerCount")
            ? requireInt(tag, "resolvedConvectionTriggerCount", context)
            : 0;
        if (resolvedConvectionCandidateCount < 0 || resolvedConvectionTriggerCount < 0) {
            throw corrupt(context, "resolved convection counters must be non-negative");
        }
        double resolvedConvectionConsumedMoisture = tag.hasKey("resolvedConvectionConsumedMoisture")
            ? requireFiniteDouble(tag, "resolvedConvectionConsumedMoisture", context)
            : 0.0D;
        double resolvedConvectionConsumedEnergyC = tag.hasKey("resolvedConvectionConsumedEnergyC")
            ? requireFiniteDouble(tag, "resolvedConvectionConsumedEnergyC", context)
            : 0.0D;
        if (resolvedConvectionConsumedMoisture < 0.0D || resolvedConvectionConsumedEnergyC < 0.0D) {
            throw corrupt(context, "resolved convection consumed totals must be non-negative");
        }
        GridBudgetLedger budgetLedger = null;
        if (tag.hasKey("budgetLedger")) {
            budgetLedger = readBudgetLedger(requireCompound(tag, "budgetLedger", context));
        }
        AtmosphereGrid.Snapshot.M63dState m63dState = null;
        if (tag.hasKey("m63d")) {
            m63dState = readGridM63d(requireCompound(tag, "m63d", context), columnCount);
        }
        GridPersistenceTelemetry.recordGridRead(System.nanoTime() - startNanos, columnCount, pointCount);
        return new AtmosphereGrid.Snapshot(
            widthCells,
            heightCells,
            cellSizeMeters,
            originX,
            originZ,
            initialized,
            timeSeconds,
            pendingSeconds,
            updateCount,
            feedbackStormCount,
            feedbackMoistureSink,
            feedbackCoolingC,
            feedbackEvapReturn,
            feedbackColdPoolAddedMeters,
            feedbackWindPeakMps,
            temperatureC,
            humidity01,
            pressurePerturbHpa,
            windXMps,
            windZMps,
            verticalMps,
            cloud01,
            basePressureHpa,
            elevationMeters,
            normalizedTemperature,
            pblDepthMeters,
            coldPoolDepthMeters,
            coldPoolStrength01,
            frontogenesis01,
            jetLift01,
            frontLift01,
            surfaceTypeOrdinal,
            vegetation01,
            terrainSlope01,
            surfaceMoisture01,
            rootZoneMoisture01,
            snowDepthMeters,
            snowAlbedo01,
            surfaceAlbedo01,
            absorbedSolarWm2,
            longwaveLossWm2,
            netRadiationWm2,
            sensibleHeatFluxWm2,
            latentHeatFluxWm2,
            orographicLift01,
            rainShadow01,
            terrainBlocking01,
            precipitationProxy01,
            cloudLiquid01,
            cloudIce01,
            rain01,
            snow01,
            graupel01,
            precipitationFlux01,
            surfaceRainRate01,
            surfaceSnowRate01,
            reflectivityDbz,
            freezingLevelMeters,
            snowLevelMeters,
            subCloudEvaporation01,
            precipitationEfficiency01,
            airMass,
            budgetLedger,
            resolvedConvectionCooldownUntil,
            resolvedConvectionCandidateCount,
            resolvedConvectionTriggerCount,
            resolvedConvectionConsumedMoisture,
            resolvedConvectionConsumedEnergyC,
            hailMass01,
            hailNumber01,
            hailMeanDiameterMm,
            hailMaxDiameterMm,
            anvilIce01,
            outflow01,
            m63dState);
    }

    // ---------------------------------------------------------------------
    // M6.3e ForecastAssimilationRuntime.Snapshot
    // ---------------------------------------------------------------------

    static NBTTagCompound writeM63eSnapshot(ForecastAssimilationRuntime.Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("m63e snapshot");
        NBTTagCompound tag = new NBTTagCompound();
        tag.setDouble("timeSeconds", snapshot.timeSeconds);
        tag.setDouble("nextEnsembleForecastTime", snapshot.nextEnsembleForecastTime);
        tag.setDouble("nextAssimilationTime", snapshot.nextAssimilationTime);
        tag.setDouble("nextVerificationRecordTime", snapshot.nextVerificationRecordTime);
        tag.setLong("tickCount", snapshot.tickCount);
        tag.setTag("ensemble", writeEnsembleSnapshot(snapshot.ensemble));
        tag.setTag("assimilation", writeAssimilationSnapshot(snapshot.assimilation));
        tag.setTag("climatology", writeClimatologySnapshot(snapshot.climatology));
        tag.setTag("verifier", writeVerifierSnapshot(snapshot.verifier));
        tag.setTag("predictive", writePredictiveSnapshot(snapshot.predictive));
        return tag;
    }

    private static NBTTagCompound writeEnsembleSnapshot(EnsembleForecastModel.Snapshot s) {
        NBTTagCompound tag = new NBTTagCompound();
        if (s == null) return tag;
        tag.setBoolean("enabled", s.enabled);
        tag.setLong("seed", s.seed);
        tag.setLong("generationCount", s.generationCount);
        tag.setLong("lastStormId", s.lastStormId);
        tag.setDouble("lastIssuedAtSeconds", s.lastIssuedAtSeconds);
        tag.setInteger("memberCount", s.memberCount);
        tag.setDouble("positionSpreadMeters", s.positionSpreadMeters);
        tag.setDouble("covarianceXXMeters2", s.covarianceXXMeters2);
        tag.setDouble("covarianceXZMeters2", s.covarianceXZMeters2);
        tag.setDouble("covarianceZZMeters2", s.covarianceZZMeters2);
        tag.setDouble("arrivalProbability01", s.arrivalProbability01);
        tag.setDouble("hazardProbability01", s.hazardProbability01);
        tag.setDouble("impactProbability01", s.impactProbability01);
        tag.setDouble("severeProbability01", s.severeProbability01);
        tag.setDouble("meanSeverity01", s.meanSeverity01);
        tag.setDouble("maxSeverity01", s.maxSeverity01);
        tag.setDouble("meanConfidence01", s.meanConfidence01);
        tag.setDouble("meanXAtHorizon", s.meanXAtHorizon);
        tag.setDouble("meanZAtHorizon", s.meanZAtHorizon);
        tag.setDouble("meanEtaSeconds", s.meanEtaSeconds);
        tag.setDouble("minEtaSeconds", s.minEtaSeconds);
        tag.setDouble("maxEtaSeconds", s.maxEtaSeconds);
        tag.setDouble("etaStdSeconds", s.etaStdSeconds);
        tag.setDouble("etaSpread01", s.etaSpread01);
        return tag;
    }

    private static EnsembleForecastModel.Snapshot readEnsembleSnapshot(NBTTagCompound tag) {
        if (tag == null || !tag.hasKey("generationCount")) return null;
        String ctx = "m63e.ensemble";
        return new EnsembleForecastModel.Snapshot(
            tag.getBoolean("enabled"),
            tag.getLong("seed"),
            tag.getLong("generationCount"),
            tag.getLong("lastStormId"),
            optionalFiniteDouble(tag, "lastIssuedAtSeconds", 0.0D, ctx),
            tag.getInteger("memberCount"),
            optionalFiniteDouble(tag, "positionSpreadMeters", 0.0D, ctx),
            optionalFiniteDouble(tag, "covarianceXXMeters2", 0.0D, ctx),
            optionalFiniteDouble(tag, "covarianceXZMeters2", 0.0D, ctx),
            optionalFiniteDouble(tag, "covarianceZZMeters2", 0.0D, ctx),
            optionalFiniteDouble(tag, "arrivalProbability01", 0.0D, ctx),
            optionalFiniteDouble(tag, "hazardProbability01", 0.0D, ctx),
            optionalFiniteDouble(tag, "impactProbability01", 0.0D, ctx),
            optionalFiniteDouble(tag, "severeProbability01", 0.0D, ctx),
            optionalFiniteDouble(tag, "meanSeverity01", 0.0D, ctx),
            optionalFiniteDouble(tag, "maxSeverity01", 0.0D, ctx),
            optionalFiniteDouble(tag, "meanConfidence01", 0.0D, ctx),
            optionalFiniteDouble(tag, "meanXAtHorizon", 0.0D, ctx),
            optionalFiniteDouble(tag, "meanZAtHorizon", 0.0D, ctx),
            optionalFiniteDouble(tag, "meanEtaSeconds", -1.0D, ctx),
            optionalFiniteDouble(tag, "minEtaSeconds", -1.0D, ctx),
            optionalFiniteDouble(tag, "maxEtaSeconds", -1.0D, ctx),
            optionalFiniteDouble(tag, "etaStdSeconds", 0.0D, ctx),
            optionalFiniteDouble(tag, "etaSpread01", 0.0D, ctx));
    }

    private static NBTTagCompound writeAssimilationSnapshot(AssimilationCycle.Snapshot s) {
        NBTTagCompound tag = new NBTTagCompound();
        if (s == null) return tag;
        tag.setBoolean("enabled", s.enabled);
        tag.setDouble("timeSeconds", s.timeSeconds);
        tag.setDouble("covariance01", s.covariance01);
        tag.setDouble("analyzedX", s.analyzedX);
        tag.setDouble("analyzedZ", s.analyzedZ);
        tag.setDouble("analyzedVelocityXMps", s.analyzedVelocityXMps);
        tag.setDouble("analyzedVelocityZMps", s.analyzedVelocityZMps);
        tag.setDouble("analyzedRadiusMeters", s.analyzedRadiusMeters);
        tag.setFloat("analyzedIntensity01", s.analyzedIntensity01);
        tag.setDouble("analyzedTemperatureAnomalyC", s.analyzedTemperatureAnomalyC);
        tag.setDouble("analyzedMoistureAnomaly01", s.analyzedMoistureAnomaly01);
        tag.setDouble("analyzedPressureAnomalyHpa", s.analyzedPressureAnomalyHpa);
        tag.setDouble("lastInnovationMeters", s.lastInnovationMeters);
        tag.setDouble("lastInnovationMps", s.lastInnovationMps);
        tag.setDouble("lastEnvironmentInnovation", s.lastEnvironmentInnovation);
        tag.setDouble("lastGain01", s.lastGain01);
        tag.setBoolean("lastAccepted", s.lastAccepted);
        tag.setBoolean("lastRejected", s.lastRejected);
        tag.setLong("updateCount", s.updateCount);
        tag.setLong("acceptedCount", s.acceptedCount);
        tag.setLong("rejectedCount", s.rejectedCount);
        tag.setDouble("innovationAbsSumMeters", s.innovationAbsSumMeters);
        tag.setLong("innovationSamples", s.innovationSamples);
        tag.setBoolean("hasAnalysis", s.hasAnalysis);
        tag.setDouble("lastObservationTime", Double.isFinite(s.lastObservationTime) ? s.lastObservationTime : -1.0D);
        return tag;
    }

    private static AssimilationCycle.Snapshot readAssimilationSnapshot(NBTTagCompound tag) {
        if (tag == null || !tag.hasKey("updateCount")) return null;
        String ctx = "m63e.assimilation";
        double obsTime = optionalFiniteDouble(tag, "lastObservationTime", -1.0D, ctx);
        return new AssimilationCycle.Snapshot(
            tag.getBoolean("enabled"),
            optionalFiniteDouble(tag, "timeSeconds", 0.0D, ctx),
            optionalFiniteDouble(tag, "covariance01", 0.6D, ctx),
            optionalFiniteDouble(tag, "analyzedX", 0.0D, ctx),
            optionalFiniteDouble(tag, "analyzedZ", 0.0D, ctx),
            optionalFiniteDouble(tag, "analyzedVelocityXMps", 0.0D, ctx),
            optionalFiniteDouble(tag, "analyzedVelocityZMps", 0.0D, ctx),
            optionalFiniteDouble(tag, "analyzedRadiusMeters", 0.0D, ctx),
            tag.getFloat("analyzedIntensity01"),
            optionalFiniteDouble(tag, "analyzedTemperatureAnomalyC", 0.0D, ctx),
            optionalFiniteDouble(tag, "analyzedMoistureAnomaly01", 0.0D, ctx),
            optionalFiniteDouble(tag, "analyzedPressureAnomalyHpa", 0.0D, ctx),
            optionalFiniteDouble(tag, "lastInnovationMeters", 0.0D, ctx),
            optionalFiniteDouble(tag, "lastInnovationMps", 0.0D, ctx),
            optionalFiniteDouble(tag, "lastEnvironmentInnovation", 0.0D, ctx),
            optionalFiniteDouble(tag, "lastGain01", 0.0D, ctx),
            tag.getBoolean("lastAccepted"),
            tag.getBoolean("lastRejected"),
            tag.getLong("updateCount"),
            tag.getLong("acceptedCount"),
            tag.getLong("rejectedCount"),
            optionalFiniteDouble(tag, "innovationAbsSumMeters", 0.0D, ctx),
            tag.getLong("innovationSamples"),
            tag.getBoolean("hasAnalysis"),
            obsTime >= 0.0D ? obsTime : Double.NaN);
    }

    private static NBTTagCompound writeClimatologySnapshot(ReturnPeriodClimatology.Snapshot s) {
        NBTTagCompound tag = new NBTTagCompound();
        if (s == null) return tag;
        tag.setBoolean("enabled", s.enabled);
        tag.setDouble("timeSeconds", s.timeSeconds);
        tag.setLong("totalSamples", s.totalSamples);
        double[] samples = new double[s.samples.size()];
        for (int i = 0; i < samples.length; i++) samples[i] = s.samples.get(i)
            .doubleValue();
        putDoubleArray(tag, "samples", samples);
        return tag;
    }

    private static ReturnPeriodClimatology.Snapshot readClimatologySnapshot(NBTTagCompound tag) {
        if (tag == null || !tag.hasKey("samples")) return null;
        String ctx = "m63e.climatology";
        double[] samples = requireDoubleArray(tag, "samples", -1, 5000, true, ctx);
        List<Double> list = new ArrayList<Double>(samples.length);
        for (double v : samples) list.add(Double.valueOf(v));
        return new ReturnPeriodClimatology.Snapshot(
            tag.getBoolean("enabled"),
            optionalFiniteDouble(tag, "timeSeconds", 0.0D, ctx),
            tag.getLong("totalSamples"),
            list);
    }

    private static NBTTagCompound writeVerifierSnapshot(ProbabilisticForecastVerifier.Snapshot s) {
        NBTTagCompound tag = new NBTTagCompound();
        if (s == null) return tag;
        tag.setBoolean("enabled", s.enabled);
        tag.setDouble("timeSeconds", s.timeSeconds);
        tag.setLong("nextId", s.nextId);
        NBTTagList records = new NBTTagList();
        for (ProbabilisticForecastVerifier.Record r : s.records) {
            if (r == null) continue;
            NBTTagCompound rt = new NBTTagCompound();
            rt.setLong("id", r.id);
            rt.setLong("sourceId", r.sourceId);
            rt.setDouble("issuedAtSeconds", r.issuedAtSeconds);
            rt.setDouble("probability01", r.probability01);
            putDoubleArray(rt, "ensembleSamples", r.ensembleSamples);
            rt.setDouble("resolutionSeconds", r.resolutionSeconds);
            rt.setBoolean("resolved", r.resolved);
            rt.setBoolean("observedOutcome", r.observedOutcome);
            rt.setDouble("brierComponent", Double.isFinite(r.brierComponent) ? r.brierComponent : -1.0D);
            rt.setDouble("crpsComponent", Double.isFinite(r.crpsComponent) ? r.crpsComponent : -1.0D);
            rt.setDouble(
                "calibrationErrorComponent",
                Double.isFinite(r.calibrationErrorComponent) ? r.calibrationErrorComponent : -1.0D);
            records.appendTag(rt);
        }
        tag.setTag("records", records);
        return tag;
    }

    private static ProbabilisticForecastVerifier.Snapshot readVerifierSnapshot(NBTTagCompound tag) {
        if (tag == null || !tag.hasKey("records")) return null;
        String ctx = "m63e.verifier";
        NBTTagList list = requireCompoundList(tag, "records", 5000, ctx);
        List<ProbabilisticForecastVerifier.Record> records = new ArrayList<ProbabilisticForecastVerifier.Record>();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound rt = list.getCompoundTagAt(i);
            double[] samples = rt.hasKey("ensembleSamples")
                ? requireDoubleArray(rt, "ensembleSamples", -1, 64, true, ctx)
                : new double[0];
            double brier = optionalFiniteDouble(rt, "brierComponent", -1.0D, ctx);
            double crps = optionalFiniteDouble(rt, "crpsComponent", -1.0D, ctx);
            double cal = optionalFiniteDouble(rt, "calibrationErrorComponent", -1.0D, ctx);
            records.add(
                new ProbabilisticForecastVerifier.Record(
                    rt.getLong("id"),
                    rt.getLong("sourceId"),
                    optionalFiniteDouble(rt, "issuedAtSeconds", 0.0D, ctx),
                    optionalFiniteDouble(rt, "probability01", 0.0D, ctx),
                    samples,
                    optionalFiniteDouble(rt, "resolutionSeconds", 0.0D, ctx),
                    rt.getBoolean("resolved"),
                    rt.getBoolean("observedOutcome"),
                    brier >= 0.0D ? brier : Double.NaN,
                    crps >= 0.0D ? crps : Double.NaN,
                    cal >= 0.0D ? cal : Double.NaN));
        }
        return new ProbabilisticForecastVerifier.Snapshot(
            tag.getBoolean("enabled"),
            optionalFiniteDouble(tag, "timeSeconds", 0.0D, ctx),
            tag.getLong("nextId"),
            records);
    }

    private static NBTTagCompound writePredictiveSnapshot(PredictiveWarningMonitor.Snapshot s) {
        NBTTagCompound tag = new NBTTagCompound();
        if (s == null) return tag;
        tag.setBoolean("enabled", s.enabled);
        tag.setDouble("timeSeconds", s.timeSeconds);
        tag.setLong("nextId", s.nextId);
        tag.setInteger("issueCount", s.issueCount);
        tag.setInteger("updateCount", s.updateCount);
        tag.setInteger("expireCount", s.expireCount);
        NBTTagList warnings = new NBTTagList();
        for (PredictiveWarning w : s.warnings) {
            if (w == null) continue;
            NBTTagCompound wt = new NBTTagCompound();
            wt.setLong("id", w.id);
            wt.setLong("sourceStormId", w.sourceStormId);
            wt.setString("type", w.type == null ? HazardType.DOWNBURST_WIND.name() : w.type.name());
            wt.setString("state", w.state == null ? WarningState.ISSUED.name() : w.state.name());
            wt.setDouble("probability01", w.probability01);
            wt.setDouble("confidence01", w.confidence01);
            wt.setDouble("centerX", w.centerX);
            wt.setDouble("centerZ", w.centerZ);
            wt.setDouble("radiusMeters", w.radiusMeters);
            wt.setDouble("issuedAtSeconds", w.issuedAtSeconds);
            wt.setDouble("updatedAtSeconds", w.updatedAtSeconds);
            wt.setDouble("expiresAtSeconds", w.expiresAtSeconds);
            wt.setDouble("leadTimeSeconds", w.leadTimeSeconds);
            wt.setBoolean("active", w.active);
            wt.setInteger("transitions", w.transitions);
            wt.setString("summary", w.summary == null ? "" : w.summary);
            warnings.appendTag(wt);
        }
        tag.setTag("warnings", warnings);
        NBTTagList cooldowns = new NBTTagList();
        for (Map.Entry<String, Double> entry : s.lastIssueTimes.entrySet()) {
            NBTTagCompound ct = new NBTTagCompound();
            ct.setString("key", entry.getKey());
            ct.setDouble(
                "time",
                entry.getValue() == null ? 0.0D
                    : entry.getValue()
                        .doubleValue());
            cooldowns.appendTag(ct);
        }
        tag.setTag("cooldowns", cooldowns);
        return tag;
    }

    private static PredictiveWarningMonitor.Snapshot readPredictiveSnapshot(NBTTagCompound tag) {
        if (tag == null || !tag.hasKey("warnings")) return null;
        String ctx = "m63e.predictive";
        NBTTagList list = requireCompoundList(tag, "warnings", 128, ctx);
        List<PredictiveWarning> warnings = new ArrayList<PredictiveWarning>();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound wt = list.getCompoundTagAt(i);
            HazardType type = parseEnum(HazardType.class, wt.getString("type"), HazardType.DOWNBURST_WIND);
            WarningState state = parseEnum(WarningState.class, wt.getString("state"), WarningState.ISSUED);
            warnings.add(
                new PredictiveWarning(
                    wt.getLong("id"),
                    wt.getLong("sourceStormId"),
                    type,
                    state,
                    optionalFiniteDouble(wt, "probability01", 0.0D, ctx),
                    optionalFiniteDouble(wt, "confidence01", 0.0D, ctx),
                    optionalFiniteDouble(wt, "centerX", 0.0D, ctx),
                    optionalFiniteDouble(wt, "centerZ", 0.0D, ctx),
                    optionalFiniteDouble(wt, "radiusMeters", 0.0D, ctx),
                    optionalFiniteDouble(wt, "issuedAtSeconds", 0.0D, ctx),
                    optionalFiniteDouble(wt, "updatedAtSeconds", 0.0D, ctx),
                    optionalFiniteDouble(wt, "expiresAtSeconds", 0.0D, ctx),
                    optionalFiniteDouble(wt, "leadTimeSeconds", 0.0D, ctx),
                    wt.getBoolean("active"),
                    wt.getInteger("transitions"),
                    wt.getString("summary")));
        }
        Map<String, Double> cooldowns = new LinkedHashMap<String, Double>();
        if (tag.hasKey("cooldowns", TAG_LIST)) {
            NBTTagList cooldownList = tag.getTagList("cooldowns", TAG_COMPOUND);
            for (int i = 0; i < cooldownList.tagCount(); i++) {
                NBTTagCompound ct = cooldownList.getCompoundTagAt(i);
                cooldowns.put(ct.getString("key"), Double.valueOf(optionalFiniteDouble(ct, "time", 0.0D, ctx)));
            }
        }
        return new PredictiveWarningMonitor.Snapshot(
            tag.getBoolean("enabled"),
            optionalFiniteDouble(tag, "timeSeconds", 0.0D, ctx),
            tag.getLong("nextId"),
            tag.getInteger("issueCount"),
            tag.getInteger("updateCount"),
            tag.getInteger("expireCount"),
            warnings,
            cooldowns);
    }

    static ForecastAssimilationRuntime.Snapshot readM63eSnapshot(NBTTagCompound tag) {
        if (tag == null || tag.hasNoTags()) return null;
        String ctx = "m63e";
        return new ForecastAssimilationRuntime.Snapshot(
            optionalFiniteDouble(tag, "timeSeconds", 0.0D, ctx),
            optionalFiniteDouble(tag, "nextEnsembleForecastTime", 0.0D, ctx),
            optionalFiniteDouble(tag, "nextAssimilationTime", 0.0D, ctx),
            optionalFiniteDouble(tag, "nextVerificationRecordTime", 0.0D, ctx),
            tag.getLong("tickCount"),
            readEnsembleSnapshot(requireCompound(tag, "ensemble", ctx)),
            readAssimilationSnapshot(requireCompound(tag, "assimilation", ctx)),
            readClimatologySnapshot(requireCompound(tag, "climatology", ctx)),
            readVerifierSnapshot(requireCompound(tag, "verifier", ctx)),
            readPredictiveSnapshot(requireCompound(tag, "predictive", ctx)));
    }

    // ---------------------------------------------------------------------
    // HazardMonitor.Snapshot
    // ---------------------------------------------------------------------

    static NBTTagCompound writeHazardSnapshot(HazardMonitor.Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        NBTTagCompound tag = new NBTTagCompound();
        tag.setDouble("timeSeconds", snapshot.timeSeconds);
        tag.setLong("nextId", snapshot.nextId);
        NBTTagList hazards = new NBTTagList();
        if (snapshot.hazards != null) {
            for (ObservedHazard hazard : snapshot.hazards) {
                if (hazard != null) hazards.appendTag(writeObservedHazard(hazard));
            }
        }
        tag.setTag("hazards", hazards);
        return tag;
    }

    static HazardMonitor.Snapshot readHazardSnapshot(NBTTagCompound tag) {
        String context = "hazards";
        double timeSeconds = requireFiniteDouble(tag, "timeSeconds", context);
        if (timeSeconds < 0.0D) throw corrupt(context, "timeSeconds must be non-negative");
        long nextId = requireLong(tag, "nextId", context);
        if (nextId < 1L) throw corrupt(context, "nextId must be positive");
        NBTTagList list = requireCompoundList(tag, "hazards", MAX_HAZARDS, context);
        List<ObservedHazard> hazards = new ArrayList<ObservedHazard>(list.tagCount());
        for (int i = 0; i < list.tagCount(); i++) hazards.add(readObservedHazard(list.getCompoundTagAt(i)));
        return new HazardMonitor.Snapshot(timeSeconds, nextId, hazards);
    }

    private static NBTTagCompound writeObservedHazard(ObservedHazard hazard) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("id", hazard.id);
        tag.setString("type", hazard.type == null ? HazardType.DOWNBURST_WIND.name() : hazard.type.name());
        tag.setString("severity", hazard.severity == null ? HazardSeverity.NONE.name() : hazard.severity.name());
        tag.setDouble("intensity01", hazard.intensity01);
        tag.setDouble("centerX", hazard.centerX);
        tag.setDouble("centerZ", hazard.centerZ);
        tag.setDouble("startX", hazard.startX);
        tag.setDouble("startZ", hazard.startZ);
        tag.setDouble("endX", hazard.endX);
        tag.setDouble("endZ", hazard.endZ);
        tag.setDouble("radiusMeters", hazard.radiusMeters);
        tag.setDouble("lengthMeters", hazard.lengthMeters);
        tag.setDouble("headingDegrees", hazard.headingDegrees);
        tag.setDouble("observedAtSeconds", hazard.observedAtSeconds);
        tag.setDouble("lastObservedAtSeconds", hazard.lastObservedAtSeconds);
        tag.setDouble("expiresAtSeconds", hazard.expiresAtSeconds);
        tag.setBoolean("active", hazard.active);
        tag.setLong("sourceStormId", hazard.sourceStormId);
        tag.setLong("sourceTornadoId", hazard.sourceTornadoId);
        return tag;
    }

    private static ObservedHazard readObservedHazard(NBTTagCompound tag) {
        String context = "observedHazard";
        long id = requireLong(tag, "id", context);
        if (id < 0L) throw corrupt(context, "id must be non-negative");
        HazardType type = requireEnum(tag, "type", HazardType.class, context);
        HazardSeverity severity = requireEnum(tag, "severity", HazardSeverity.class, context);
        return new ObservedHazard(
            id,
            type,
            severity,
            requireFiniteDouble(tag, "intensity01", context),
            requireFiniteDouble(tag, "centerX", context),
            requireFiniteDouble(tag, "centerZ", context),
            requireFiniteDouble(tag, "startX", context),
            requireFiniteDouble(tag, "startZ", context),
            requireFiniteDouble(tag, "endX", context),
            requireFiniteDouble(tag, "endZ", context),
            requireFiniteDouble(tag, "radiusMeters", context),
            requireFiniteDouble(tag, "lengthMeters", context),
            requireFiniteDouble(tag, "headingDegrees", context),
            requireFiniteDouble(tag, "observedAtSeconds", context),
            requireFiniteDouble(tag, "lastObservedAtSeconds", context),
            requireFiniteDouble(tag, "expiresAtSeconds", context),
            requireBoolean(tag, "active", context),
            requireLong(tag, "sourceStormId", context),
            requireLong(tag, "sourceTornadoId", context));
    }

    // ---------------------------------------------------------------------
    // WarningMonitor.Snapshot
    // ---------------------------------------------------------------------

    static NBTTagCompound writeWarningSnapshot(WarningMonitor.Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        NBTTagCompound tag = new NBTTagCompound();
        tag.setDouble("timeSeconds", snapshot.timeSeconds);
        tag.setLong("nextId", snapshot.nextId);
        tag.setInteger("issueCount", snapshot.issueCount);
        tag.setInteger("updateCount", snapshot.updateCount);
        tag.setInteger("expireCount", snapshot.expireCount);
        NBTTagList warnings = new NBTTagList();
        if (snapshot.warnings != null) {
            for (WarningAlert warning : snapshot.warnings) {
                if (warning != null) warnings.appendTag(writeWarningAlert(warning));
            }
        }
        tag.setTag("warnings", warnings);
        NBTTagList lastIssueTimes = new NBTTagList();
        if (snapshot.lastIssueTimes != null) {
            for (Map.Entry<String, Double> entry : snapshot.lastIssueTimes.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) continue;
                NBTTagCompound entryTag = new NBTTagCompound();
                entryTag.setString("key", entry.getKey());
                entryTag.setDouble(
                    "value",
                    entry.getValue()
                        .doubleValue());
                lastIssueTimes.appendTag(entryTag);
            }
        }
        tag.setTag("lastIssueTimes", lastIssueTimes);
        return tag;
    }

    static WarningMonitor.Snapshot readWarningSnapshot(NBTTagCompound tag) {
        String context = "warnings";
        double timeSeconds = requireFiniteDouble(tag, "timeSeconds", context);
        if (timeSeconds < 0.0D) throw corrupt(context, "timeSeconds must be non-negative");
        long nextId = requireLong(tag, "nextId", context);
        if (nextId < 1L) throw corrupt(context, "nextId must be positive");
        int issueCount = requireInt(tag, "issueCount", context);
        int updateCount = requireInt(tag, "updateCount", context);
        int expireCount = requireInt(tag, "expireCount", context);
        if (issueCount < 0 || updateCount < 0 || expireCount < 0) {
            throw corrupt(context, "warning counters must be non-negative");
        }
        NBTTagList list = requireCompoundList(tag, "warnings", MAX_WARNINGS, context);
        List<WarningAlert> warnings = new ArrayList<WarningAlert>(list.tagCount());
        for (int i = 0; i < list.tagCount(); i++) warnings.add(readWarningAlert(list.getCompoundTagAt(i)));

        NBTTagList cooldownList = requireCompoundList(tag, "lastIssueTimes", MAX_COOLDOWN_ENTRIES, context);
        Map<String, Double> lastIssueTimes = new LinkedHashMap<String, Double>();
        for (int i = 0; i < cooldownList.tagCount(); i++) {
            NBTTagCompound entryTag = cooldownList.getCompoundTagAt(i);
            String key = requireString(entryTag, "key", context + ".lastIssueTimes");
            double value = requireFiniteDouble(entryTag, "value", context + ".lastIssueTimes");
            if (value < 0.0D) throw corrupt(context, "cooldown time must be non-negative");
            lastIssueTimes.put(key, Double.valueOf(value));
        }
        return new WarningMonitor.Snapshot(
            timeSeconds,
            nextId,
            issueCount,
            updateCount,
            expireCount,
            warnings,
            lastIssueTimes);
    }

    private static NBTTagCompound writeWarningAlert(WarningAlert warning) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("id", warning.id);
        tag.setString("type", warning.type == null ? HazardType.DOWNBURST_WIND.name() : warning.type.name());
        tag.setString("severity", warning.severity == null ? HazardSeverity.NONE.name() : warning.severity.name());
        tag.setString("state", warning.state == null ? WarningState.ISSUED.name() : warning.state.name());
        tag.setDouble("confidence01", warning.confidence01);
        tag.setDouble("centerX", warning.centerX);
        tag.setDouble("centerZ", warning.centerZ);
        tag.setDouble("radiusMeters", warning.radiusMeters);
        putDoubleArray(tag, "polygonX", warning.polygonX);
        putDoubleArray(tag, "polygonZ", warning.polygonZ);
        tag.setDouble("issuedAtSeconds", warning.issuedAtSeconds);
        tag.setDouble("updatedAtSeconds", warning.updatedAtSeconds);
        tag.setDouble("expiresAtSeconds", warning.expiresAtSeconds);
        tag.setBoolean("active", warning.active);
        tag.setLong("sourceHazardId", warning.sourceHazardId);
        tag.setLong("sourceStormId", warning.sourceStormId);
        tag.setLong("sourceTornadoId", warning.sourceTornadoId);
        tag.setInteger("transitions", warning.transitions);
        tag.setString("summary", warning.summary == null ? "" : warning.summary);
        return tag;
    }

    private static WarningAlert readWarningAlert(NBTTagCompound tag) {
        String context = "warningAlert";
        long id = requireLong(tag, "id", context);
        if (id < 0L) throw corrupt(context, "id must be non-negative");
        HazardType type = requireEnum(tag, "type", HazardType.class, context);
        HazardSeverity severity = requireEnum(tag, "severity", HazardSeverity.class, context);
        WarningState state = requireEnum(tag, "state", WarningState.class, context);
        double confidence01 = requireFiniteDouble(tag, "confidence01", context);
        double centerX = requireFiniteDouble(tag, "centerX", context);
        double centerZ = requireFiniteDouble(tag, "centerZ", context);
        double radiusMeters = requireFiniteDouble(tag, "radiusMeters", context);
        double[] polygonX = requireDoubleArray(tag, "polygonX", -1, MAX_POLYGON_POINTS, true, context);
        double[] polygonZ = requireDoubleArray(tag, "polygonZ", -1, MAX_POLYGON_POINTS, true, context);
        if (polygonX.length != polygonZ.length) {
            throw corrupt(context, "polygonX and polygonZ lengths do not match");
        }
        if (polygonX.length < 3) throw corrupt(context, "warning polygon must have at least 3 points");
        double issuedAtSeconds = requireFiniteDouble(tag, "issuedAtSeconds", context);
        double updatedAtSeconds = requireFiniteDouble(tag, "updatedAtSeconds", context);
        double expiresAtSeconds = requireFiniteDouble(tag, "expiresAtSeconds", context);
        boolean active = requireBoolean(tag, "active", context);
        long sourceHazardId = requireLong(tag, "sourceHazardId", context);
        long sourceStormId = requireLong(tag, "sourceStormId", context);
        long sourceTornadoId = requireLong(tag, "sourceTornadoId", context);
        int transitions = requireInt(tag, "transitions", context);
        if (transitions < 0) throw corrupt(context, "transitions must be non-negative");
        String summary = requireString(tag, "summary", context);
        return new WarningAlert(
            id,
            type,
            severity,
            state,
            confidence01,
            centerX,
            centerZ,
            radiusMeters,
            polygonX,
            polygonZ,
            issuedAtSeconds,
            updatedAtSeconds,
            expiresAtSeconds,
            active,
            sourceHazardId,
            sourceStormId,
            sourceTornadoId,
            transitions,
            summary);
    }

    // ---------------------------------------------------------------------
    // VerificationMonitor.Snapshot
    // ---------------------------------------------------------------------

    static NBTTagCompound writeVerificationSnapshot(VerificationMonitor.Snapshot snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("snapshot");
        NBTTagCompound tag = new NBTTagCompound();
        tag.setDouble("timeSeconds", snapshot.timeSeconds);
        tag.setLong("nextId", snapshot.nextId);
        tag.setInteger("forecastMisses", snapshot.forecastMisses);
        tag.setInteger("warningMisses", snapshot.warningMisses);

        NBTTagList forecasts = new NBTTagList();
        if (snapshot.forecasts != null) {
            for (VerificationMonitor.ForecastRecord record : snapshot.forecasts) {
                if (record != null) forecasts.appendTag(writeForecastRecord(record));
            }
        }
        tag.setTag("forecasts", forecasts);

        NBTTagList warningRecords = new NBTTagList();
        if (snapshot.warningRecords != null) {
            for (VerificationMonitor.WarningRecord record : snapshot.warningRecords) {
                if (record != null) warningRecords.appendTag(writeWarningRecord(record));
            }
        }
        tag.setTag("warningRecords", warningRecords);

        putLongList(tag, "arrivedStormIds", snapshot.arrivedStormIds);
        putLongList(tag, "missedHazardIds", snapshot.missedHazardIds);
        return tag;
    }

    static VerificationMonitor.Snapshot readVerificationSnapshot(NBTTagCompound tag) {
        String context = "verification";
        double timeSeconds = requireFiniteDouble(tag, "timeSeconds", context);
        if (timeSeconds < 0.0D) throw corrupt(context, "timeSeconds must be non-negative");
        long nextId = requireLong(tag, "nextId", context);
        if (nextId < 1L) throw corrupt(context, "nextId must be positive");
        int forecastMisses = requireInt(tag, "forecastMisses", context);
        int warningMisses = requireInt(tag, "warningMisses", context);
        if (forecastMisses < 0 || warningMisses < 0) {
            throw corrupt(context, "verification misses must be non-negative");
        }

        NBTTagList forecastList = requireCompoundList(tag, "forecasts", MAX_FORECAST_RECORDS, context);
        List<VerificationMonitor.ForecastRecord> forecasts = new ArrayList<VerificationMonitor.ForecastRecord>(
            forecastList.tagCount());
        for (int i = 0; i < forecastList.tagCount(); i++) {
            forecasts.add(readForecastRecord(forecastList.getCompoundTagAt(i)));
        }

        NBTTagList warningList = requireCompoundList(tag, "warningRecords", MAX_WARNING_RECORDS, context);
        List<VerificationMonitor.WarningRecord> warningRecords = new ArrayList<VerificationMonitor.WarningRecord>(
            warningList.tagCount());
        for (int i = 0; i < warningList.tagCount(); i++) {
            warningRecords.add(readWarningRecord(warningList.getCompoundTagAt(i)));
        }

        List<Long> arrived = requireLongList(tag, "arrivedStormIds", MAX_ID_SET_SIZE, context);
        List<Long> missed = requireLongList(tag, "missedHazardIds", MAX_ID_SET_SIZE, context);
        Set<Long> arrivedSet = new LinkedHashSet<Long>(arrived);
        Set<Long> missedSet = new LinkedHashSet<Long>(missed);
        return new VerificationMonitor.Snapshot(
            timeSeconds,
            nextId,
            forecastMisses,
            warningMisses,
            forecasts,
            warningRecords,
            arrivedSet,
            missedSet);
    }

    private static NBTTagCompound writeForecastRecord(VerificationMonitor.ForecastRecord record) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("id", record.id);
        tag.setLong("stormId", record.stormId);
        tag.setDouble("issuedAtSeconds", record.issuedAtSeconds);
        tag.setDouble("observerX", record.observerX);
        tag.setDouble("observerZ", record.observerZ);
        tag.setDouble("horizonSeconds", record.horizonSeconds);
        tag.setString("basis", record.basis == null ? ForecastBasis.UNKNOWN.name() : record.basis.name());
        tag.setString("hazard", record.hazard == null ? HazardLevel.NONE.name() : record.hazard.name());
        tag.setDouble("bearingDegrees", record.bearingDegrees);
        tag.setDouble("rangeBlocks", record.rangeBlocks);
        tag.setDouble("etaSeconds", record.etaSeconds);
        tag.setDouble("confidence01", record.confidence01);
        tag.setBoolean("simulated", record.simulated);
        tag.setBoolean("resolved", record.resolved);
        tag.setString("outcome", record.outcome == null ? VerificationMonitor.OUTCOME_PENDING : record.outcome);
        tag.setDouble("observedArrivalSeconds", record.observedArrivalSeconds);
        tag.setDouble("resolvedAtSeconds", record.resolvedAtSeconds);
        tag.setDouble("leadTimeSeconds", record.leadTimeSeconds);
        tag.setDouble("etaErrorSeconds", record.etaErrorSeconds);
        tag.setDouble("rangeErrorMeters", record.rangeErrorMeters);
        tag.setDouble("brierComponent", record.brierComponent);
        return tag;
    }

    private static VerificationMonitor.ForecastRecord readForecastRecord(NBTTagCompound tag) {
        String context = "forecastRecord";
        long id = requireLong(tag, "id", context);
        if (id < 0L) throw corrupt(context, "id must be non-negative");
        long stormId = requireLong(tag, "stormId", context);
        double issuedAtSeconds = requireFiniteDouble(tag, "issuedAtSeconds", context);
        double observerX = requireFiniteDouble(tag, "observerX", context);
        double observerZ = requireFiniteDouble(tag, "observerZ", context);
        double horizonSeconds = requireFiniteDouble(tag, "horizonSeconds", context);
        ForecastBasis basis = requireEnum(tag, "basis", ForecastBasis.class, context);
        HazardLevel hazard = requireEnum(tag, "hazard", HazardLevel.class, context);
        double bearingDegrees = requireFiniteDouble(tag, "bearingDegrees", context);
        double rangeBlocks = requireFiniteDouble(tag, "rangeBlocks", context);
        double etaSeconds = requireDouble(tag, "etaSeconds", context);
        if (!Double.isFinite(etaSeconds) && etaSeconds != -1.0D) {
            throw corrupt(context, "etaSeconds must be finite or -1");
        }
        double confidence01 = requireFiniteDouble(tag, "confidence01", context);
        boolean simulated = requireBoolean(tag, "simulated", context);
        boolean resolved = requireBoolean(tag, "resolved", context);
        String outcome = requireString(tag, "outcome", context);
        requireForecastOutcome(outcome, context);
        double observedArrivalSeconds = requireDoubleAllowNaN(tag, "observedArrivalSeconds", context);
        double resolvedAtSeconds = requireDoubleAllowNaN(tag, "resolvedAtSeconds", context);
        double leadTimeSeconds = requireDoubleAllowNaN(tag, "leadTimeSeconds", context);
        double etaErrorSeconds = requireDoubleAllowNaN(tag, "etaErrorSeconds", context);
        double rangeErrorMeters = requireDoubleAllowNaN(tag, "rangeErrorMeters", context);
        double brierComponent = requireDoubleAllowNaN(tag, "brierComponent", context);
        return new VerificationMonitor.ForecastRecord(
            id,
            stormId,
            issuedAtSeconds,
            observerX,
            observerZ,
            horizonSeconds,
            basis,
            hazard,
            bearingDegrees,
            rangeBlocks,
            etaSeconds,
            confidence01,
            simulated,
            resolved,
            outcome,
            observedArrivalSeconds,
            resolvedAtSeconds,
            leadTimeSeconds,
            etaErrorSeconds,
            rangeErrorMeters,
            brierComponent);
    }

    private static void requireForecastOutcome(String outcome, String context) {
        if (VerificationMonitor.OUTCOME_PENDING.equals(outcome) || VerificationMonitor.OUTCOME_HIT.equals(outcome)
            || VerificationMonitor.OUTCOME_FALSE_ALARM.equals(outcome)
            || VerificationMonitor.OUTCOME_OUTLOOK.equals(outcome)
            || VerificationMonitor.OUTCOME_UNKNOWN.equals(outcome)) {
            return;
        }
        throw corrupt(context, "invalid forecast outcome '" + outcome + "'");
    }

    private static NBTTagCompound writeWarningRecord(VerificationMonitor.WarningRecord record) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("id", record.id);
        tag.setLong("warningId", record.warningId);
        tag.setString("type", record.type == null ? HazardType.DOWNBURST_WIND.name() : record.type.name());
        tag.setString("severity", record.severity == null ? HazardSeverity.NONE.name() : record.severity.name());
        tag.setDouble("centerX", record.centerX);
        tag.setDouble("centerZ", record.centerZ);
        tag.setDouble("radiusMeters", record.radiusMeters);
        tag.setDouble("confidence01", record.confidence01);
        tag.setDouble("issuedAtSeconds", record.issuedAtSeconds);
        tag.setDouble("expiresAtSeconds", record.expiresAtSeconds);
        tag.setBoolean("resolved", record.resolved);
        tag.setString("outcome", record.outcome == null ? VerificationMonitor.OUTCOME_PENDING : record.outcome);
        tag.setDouble("observedAtSeconds", record.observedAtSeconds);
        tag.setDouble("resolvedAtSeconds", record.resolvedAtSeconds);
        tag.setDouble("leadTimeSeconds", record.leadTimeSeconds);
        tag.setDouble("brierComponent", record.brierComponent);
        return tag;
    }

    private static VerificationMonitor.WarningRecord readWarningRecord(NBTTagCompound tag) {
        String context = "warningRecord";
        long id = requireLong(tag, "id", context);
        long warningId = requireLong(tag, "warningId", context);
        if (id < 0L || warningId < 0L) throw corrupt(context, "record ids must be non-negative");
        HazardType type = requireEnum(tag, "type", HazardType.class, context);
        HazardSeverity severity = requireEnum(tag, "severity", HazardSeverity.class, context);
        double centerX = requireFiniteDouble(tag, "centerX", context);
        double centerZ = requireFiniteDouble(tag, "centerZ", context);
        double radiusMeters = requireFiniteDouble(tag, "radiusMeters", context);
        double confidence01 = requireFiniteDouble(tag, "confidence01", context);
        double issuedAtSeconds = requireFiniteDouble(tag, "issuedAtSeconds", context);
        double expiresAtSeconds = requireFiniteDouble(tag, "expiresAtSeconds", context);
        boolean resolved = requireBoolean(tag, "resolved", context);
        String outcome = requireString(tag, "outcome", context);
        requireWarningOutcome(outcome, context);
        double observedAtSeconds = requireDoubleAllowNaN(tag, "observedAtSeconds", context);
        double resolvedAtSeconds = requireDoubleAllowNaN(tag, "resolvedAtSeconds", context);
        double leadTimeSeconds = requireDoubleAllowNaN(tag, "leadTimeSeconds", context);
        double brierComponent = requireDoubleAllowNaN(tag, "brierComponent", context);
        return new VerificationMonitor.WarningRecord(
            id,
            warningId,
            type,
            severity,
            centerX,
            centerZ,
            radiusMeters,
            confidence01,
            issuedAtSeconds,
            expiresAtSeconds,
            resolved,
            outcome,
            observedAtSeconds,
            resolvedAtSeconds,
            leadTimeSeconds,
            brierComponent);
    }

    private static void requireWarningOutcome(String outcome, String context) {
        if (VerificationMonitor.OUTCOME_PENDING.equals(outcome) || VerificationMonitor.OUTCOME_VERIFIED.equals(outcome)
            || VerificationMonitor.OUTCOME_FALSE_ALARM.equals(outcome)) {
            return;
        }
        throw corrupt(context, "invalid warning outcome '" + outcome + "'");
    }
}
