package com.mrfuzzihead.fuzziweatherplus.weather.app;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Registry of every {@code key=value} knob accepted by the headless weather app.
 *
 * <p>
 * The registry is intentionally self-contained and Minecraft-free. It owns the type, default, unit, allowed range and
 * canonical string form of each knob so the option parser, the preset provenance table and the effective config
 * builder all validate exactly the same way. Order is deterministic (insertion order).
 * </p>
 */
public final class WeatherAppKnobOverrides {

    public enum Kind {
        DOUBLE,
        INT,
        BOOLEAN,
        ENUM
    }

    /** Immutable descriptor for one supported override key. */
    public static final class Knob {

        private final String key;
        private final Kind kind;
        private final String defaultValue;
        private final double minDouble;
        private final double maxDouble;
        private final List<String> enumValues;
        private final String unit;
        private final String range;
        private final String description;

        private Knob(String key, Kind kind, String defaultValue, double minDouble, double maxDouble,
            List<String> enumValues, String unit, String range, String description) {
            this.key = key;
            this.kind = kind;
            this.defaultValue = defaultValue;
            this.minDouble = minDouble;
            this.maxDouble = maxDouble;
            this.enumValues = enumValues == null ? Collections.<String>emptyList()
                : Collections.unmodifiableList(new ArrayList<String>(enumValues));
            this.unit = unit == null ? "" : unit;
            this.range = range == null ? "" : range;
            this.description = description == null ? "" : description;
        }

        public String key() {
            return key;
        }

        public Kind kind() {
            return kind;
        }

        public String defaultValue() {
            return defaultValue;
        }

        public String unit() {
            return unit;
        }

        public String range() {
            return range;
        }

        public String description() {
            return description;
        }

        public List<String> enumValues() {
            return enumValues;
        }

        public double minDouble() {
            return minDouble;
        }

        public double maxDouble() {
            return maxDouble;
        }

        /** Parses, validates and returns the canonical string form of a raw value. */
        public String canonicalize(String raw) {
            if (raw == null) {
                throw new IllegalArgumentException("Missing value for override '" + key + "'");
            }
            String text = raw.trim();
            if (text.isEmpty()) {
                throw new IllegalArgumentException("Missing value for override '" + key + "'");
            }
            switch (kind) {
                case DOUBLE: {
                    double value;
                    try {
                        value = Double.parseDouble(text);
                    } catch (NumberFormatException error) {
                        throw new IllegalArgumentException(
                            "Invalid numeric value for override '" + key + "': '" + raw + "'");
                    }
                    if (Double.isNaN(value) || Double.isInfinite(value)) {
                        throw new IllegalArgumentException(
                            "Override '" + key + "' must be a finite number, got '" + raw + "'");
                    }
                    if (value < minDouble || value > maxDouble) {
                        throw new IllegalArgumentException(
                            "Override '" + key
                                + "' must be between "
                                + formatDouble(minDouble)
                                + " and "
                                + formatDouble(maxDouble)
                                + ", got "
                                + formatDouble(value));
                    }
                    // Match JetStreamConfig normalization so effective-config provenance never reports 360 while
                    // the runtime stores 0.
                    if ("jet.directionDegrees".equals(key) && value == 360.0D) return "0";
                    return formatDouble(value);
                }
                case INT: {
                    int value;
                    try {
                        value = Integer.parseInt(text);
                    } catch (NumberFormatException error) {
                        throw new IllegalArgumentException(
                            "Invalid whole-number value for override '" + key + "': '" + raw + "'");
                    }
                    if (value < minDouble || value > maxDouble) {
                        throw new IllegalArgumentException(
                            "Override '" + key
                                + "' must be a whole number between "
                                + (int) minDouble
                                + " and "
                                + (int) maxDouble
                                + ", got "
                                + value);
                    }
                    return Integer.toString(value);
                }
                case BOOLEAN: {
                    if ("true".equalsIgnoreCase(text)) return "true";
                    if ("false".equalsIgnoreCase(text)) return "false";
                    throw new IllegalArgumentException(
                        "Override '" + key + "' must be true or false, got '" + raw + "'");
                }
                case ENUM: {
                    for (String allowed : enumValues) {
                        if (allowed.equalsIgnoreCase(text)) return allowed;
                    }
                    throw new IllegalArgumentException(
                        "Override '" + key + "' must be one of " + join(enumValues, "|") + ", got '" + raw + "'");
                }
                default:
                    throw new IllegalStateException("unsupported knob kind " + kind);
            }
        }
    }

    private static final Map<String, Knob> REGISTRY;

    static {
        LinkedHashMap<String, Knob> map = new LinkedHashMap<String, Knob>();

        // Jet stream tuning (matches JetStreamConfig clamps).
        addDouble(map, "jet.axisOffsetMeters", 0.0D, -8192.0D, 8192.0D, "m", "Cross-stream offset of the jet axis");
        addDouble(map, "jet.directionDegrees", 90.0D, 0.0D, 360.0D, "degrees", "Flow direction of the jet");
        addDouble(map, "jet.peakSpeedMps", 24.0D, 0.0D, 120.0D, "m/s", "Peak jet speed before modulation");
        addDouble(map, "jet.widthMeters", 1800.0D, 100.0D, 20000.0D, "m", "Gaussian jet band width");
        addDouble(map, "jet.wavelengthMeters", 8000.0D, 500.0D, 100000.0D, "m", "Along-flow speed wave length");
        addDouble(map, "jet.waveAmplitude", 0.15D, 0.0D, 0.8D, "fraction", "Along-flow speed wave amplitude");
        addDouble(map, "jet.phaseSpeedMps", 12.0D, -100.0D, 100.0D, "m/s", "Propagation speed of jet waves");
        addDouble(
            map,
            "jet.meanderAmplitudeMeters",
            0.0D,
            0.0D,
            8192.0D,
            "m",
            "Cross-stream meander amplitude of the jet axis");
        addDouble(
            map,
            "jet.meanderWavelengthMeters",
            12000.0D,
            500.0D,
            100000.0D,
            "m",
            "Along-flow meander wavelength");
        addDouble(
            map,
            "jet.phaseOffsetRadians",
            0.0D,
            -6.283185D,
            6.283185D,
            "rad",
            "Initial wave and meander phase offset");
        addDouble(
            map,
            "jet.lowPressureCoupling",
            0.0D,
            0.0D,
            2.0D,
            "factor",
            "Jet peak boost from nearby low pressure");
        addDouble(
            map,
            "jet.lowPressureScaleHpa",
            20.0D,
            1.0D,
            100.0D,
            "hPa",
            "Pressure drop that saturates low-pressure coupling");
        addDouble(
            map,
            "jet.seasonalAmplitude",
            0.0D,
            0.0D,
            0.5D,
            "fraction",
            "Winter/summer jet peak modulation amplitude");
        addDouble(map, "jet.intensityScale", 1.0D, 0.0D, 2.0D, "factor", "Overall jet intensity multiplier");
        addBoolean(map, "jet.southernHemisphere", false, "Flip the seasonal cycle for the southern hemisphere");
        addDouble(
            map,
            "jet.verticalCoupling",
            0.0D,
            0.0D,
            1.0D,
            "fraction",
            "Blend of vertical jet-core profile versus legacy linear blend");
        addDouble(map, "jet.coreHeightMeters", 6000.0D, 3000.0D, 12000.0D, "m", "Gaussian jet-core height AGL");
        addDouble(map, "jet.halfWidthMeters", 3000.0D, 500.0D, 6000.0D, "m", "Gaussian jet-core half width");
        addDouble(map, "jet.frontLiftCoupling", 0.0D, 0.0D, 1.0D, "fraction", "Jet-streak scaling of frontal lift");
        addDouble(map, "jet.maxSpeedMps", 120.0D, 0.0D, 200.0D, "m/s", "Hard upper bound on jet wind speed");
        addDouble(map, "jet.crossFlowFraction", 0.08D, 0.0D, 0.25D, "fraction", "Cross-flow component fraction");

        // Storm simulation tuning.
        addInt(map, "storm.maxStorms", 12, 1, 64, "storms", "Maximum simultaneous storms");
        addBoolean(map, "storm.autoSpawn", true, "Automatic storm spawning (disabled by presets)");
        addDouble(map, "storm.spawnIntervalSeconds", 300.0D, 1.0D, 86400.0D, "s", "Seconds between automatic spawns");
        addDouble(
            map,
            "storm.initialSpawnDelaySeconds",
            0.0D,
            0.0D,
            86400.0D,
            "s",
            "Initial delay before automatic spawning");
        addDouble(map, "storm.spawnRadiusBlocks", 512.0D, 1.0D, 100000.0D, "blocks", "Automatic spawn search radius");
        addDouble(
            map,
            "storm.spawnSeparationFactor",
            0.8D,
            0.0D,
            4.0D,
            "factor",
            "Minimum separation factor between automatic spawns");
        addDouble(map, "storm.maxStepSeconds", 0.05D, 0.05D, 5.0D, "s", "Maximum simulation step size");
        addDouble(
            map,
            "storm.motionScale",
            0.15D,
            0.01D,
            10.0D,
            "factor",
            "Scaling of environmental wind to storm motion");
        addDouble(
            map,
            "storm.maxMotionBlocksPerSecond",
            3.0D,
            0.1D,
            100.0D,
            "blocks/s",
            "Maximum storm translation speed");
        addDouble(
            map,
            "storm.moistureRelaxationSeconds",
            600.0D,
            1.0D,
            86400.0D,
            "s",
            "Moisture relaxation time scale");
        addDouble(
            map,
            "storm.moistureConsumptionFactor",
            0.8D,
            0.0D,
            10.0D,
            "factor",
            "Storm moisture consumption factor");
        addDouble(map, "storm.coreFraction", 0.55D, 0.05D, 0.95D, "fraction", "Full-intensity storm core fraction");
        addDouble(
            map,
            "storm.mergeContactFraction",
            0.5D,
            0.05D,
            1.0D,
            "fraction",
            "Radius contact fraction at which storms merge");
        addDouble(map, "storm.simulationRadiusBlocks", 4096.0D, 1.0D, 1000000.0D, "blocks", "Active simulation radius");
        addDouble(map, "storm.despawnRadiusBlocks", 8192.0D, 1.0D, 1000000.0D, "blocks", "Offscreen despawn radius");
        addDouble(
            map,
            "storm.offscreenDespawnSeconds",
            7200.0D,
            0.0D,
            86400.0D,
            "s",
            "Offscreen time before a storm despawns");
        addBoolean(
            map,
            "storm.supercellDynamicsEnabled",
            true,
            "Enable supercell mesocyclone and kinematics diagnostics");
        addDouble(
            map,
            "storm.kinematicsRefreshSeconds",
            5.0D,
            0.05D,
            60.0D,
            "s",
            "Interval between storm kinematics refreshes");
        addDouble(
            map,
            "storm.bunkersDeviationMps",
            7.5D,
            0.0D,
            15.0D,
            "m/s",
            "Bunkers storm-motion deviation magnitude");
        addDouble(map, "storm.maxMesocycloneRadiusMeters", 600.0D, 80.0D, 1500.0D, "m", "Maximum mesocyclone radius");
        addInt(map, "storm.maxSplitGeneration", 1, 0, 4, "generations", "Maximum storm split generation");
        addDouble(map, "storm.splitCooldownSeconds", 120.0D, 0.0D, 3600.0D, "s", "Cooldown between storm splits");
        addInt(map, "storm.maxSplitsPerStorm", 1, 0, 4, "splits", "Maximum splits per storm");
        addDouble(
            map,
            "storm.splitSeparationMarginBlocks",
            32.0D,
            8.0D,
            256.0D,
            "blocks",
            "Separation margin added to split children");

        // Tornado tuning.
        addBoolean(map, "tornado.tornadoesEnabled", true, "Enable tornado genesis and maintenance");
        addDouble(
            map,
            "tornado.tornadoGenesisForcingThreshold",
            0.58D,
            0.0D,
            1.0D,
            "fraction",
            "Forcing needed to begin tornado genesis dwell");
        addDouble(
            map,
            "tornado.tornadoMaintainForcingThreshold",
            0.42D,
            0.0D,
            1.0D,
            "fraction",
            "Forcing needed to commit tornado genesis");
        addDouble(
            map,
            "tornado.tornadoDecayForcingThreshold",
            0.24D,
            0.0D,
            1.0D,
            "fraction",
            "Forcing below which an existing tornado decays");
        addDouble(
            map,
            "tornado.tornadoGenesisDwellSeconds",
            60.0D,
            0.0D,
            600.0D,
            "s",
            "How long forcing must persist before genesis");
        addDouble(
            map,
            "tornado.tornadoGenesisCooldownSeconds",
            180.0D,
            0.0D,
            3600.0D,
            "s",
            "Cooldown after a tornado ends");
        addDouble(
            map,
            "tornado.tornadoMinSrh0to1",
            75.0D,
            0.0D,
            500.0D,
            "m2/s2",
            "Minimum 0-1 km storm-relative helicity");
        addDouble(map, "tornado.tornadoMinBulkShearMps", 15.0D, 0.0D, 60.0D, "m/s", "Minimum 0-6 km bulk shear");
        addDouble(map, "tornado.tornadoMinRotation", 0.55D, 0.0D, 1.0D, "fraction", "Minimum mesocyclone rotation");
        addDouble(map, "tornado.tornadoMinRfd", 0.2D, 0.0D, 1.0D, "fraction", "Minimum rear-flank downdraft notch");
        addDouble(map, "tornado.tornadoMinMoisture", 0.35D, 0.0D, 1.0D, "fraction", "Minimum storm moisture");
        addInt(
            map,
            "tornado.tornadoMaxActivePerSupercell",
            1,
            0,
            4,
            "tornadoes",
            "Maximum active tornadoes per supercell");
        addInt(map, "tornado.tornadoMaxPerStorm", 3, 0, 8, "tornadoes", "Maximum tornadoes spawned per storm");
        addDouble(map, "tornado.tornadoMaxLifetimeSeconds", 1200.0D, 60.0D, 3600.0D, "s", "Maximum tornado lifetime");
        addDouble(map, "tornado.tornadoMaxRadiusMeters", 120.0D, 20.0D, 600.0D, "m", "Maximum tornado radius");
        addDouble(
            map,
            "tornado.tornadoMaxSpeedBlocksPerSecond",
            6.0D,
            0.5D,
            32.0D,
            "blocks/s",
            "Maximum tornado translation speed");

        // Weather / climate / source tuning.
        addEnum(
            map,
            "weather.mode",
            "SIMULATION",
            "SIMULATION",
            new String[] { "SIMPLE", "SIMULATION" },
            "mode",
            "Climate sampling mode (SIMPLE or SIMULATION)");
        addDouble(map, "weather.minTemperatureCelsius", -20.0D, -100.0D, 100.0D, "C", "Minimum climate temperature");
        addDouble(map, "weather.maxTemperatureCelsius", 40.0D, -100.0D, 100.0D, "C", "Maximum climate temperature");
        addDouble(
            map,
            "weather.referenceElevationMeters",
            64.0D,
            -1000.0D,
            10000.0D,
            "m",
            "Reference elevation for lapse adjustment");
        addDouble(map, "weather.lapseRate", 0.0065D, 0.0D, 1.0D, "C/m", "Elevation lapse rate");
        addDouble(map, "weather.diurnalAmplitudeCelsius", 4.0D, 0.0D, 50.0D, "C", "Diurnal temperature amplitude");
        addDouble(map, "weather.seasonAmplitudeCelsius", 0.0D, 0.0D, 100.0D, "C", "Seasonal temperature amplitude");
        addDouble(map, "weather.daysPerSeason", 7.0D, 1.0D, 3650.0D, "days", "Minecraft days per season");
        addDouble(
            map,
            "weather.seasonHumidityAmplitude",
            0.0D,
            0.0D,
            1.0D,
            "fraction",
            "Seasonal relative humidity amplitude");
        addBoolean(map, "weather.southernHemisphere", false, "Southern-hemisphere season orientation");
        addDouble(map, "weather.seaLevelPressureHpa", 1013.25D, 500.0D, 1200.0D, "hPa", "Sea-level pressure baseline");
        addEnum(
            map,
            "weather.temperatureUnit",
            "FAHRENHEIT",
            "FAHRENHEIT",
            new String[] { "CELSIUS", "FAHRENHEIT" },
            "unit",
            "Display temperature unit");
        addDouble(map, "weather.initialMoisture", 0.5D, 0.0D, 1.0D, "fraction", "Initial moisture grid humidity");
        addDouble(
            map,
            "weather.moistureFrontGain",
            0.25D,
            0.0D,
            5.0D,
            "fraction",
            "Moisture target gain from frontal lift");
        addDouble(
            map,
            "weather.sourceNormalizedTemperature",
            0.5D,
            0.0D,
            1.0D,
            "fraction",
            "Constant climate source normalized temperature");
        addDouble(
            map,
            "weather.sourceRelativeHumidity",
            0.5D,
            0.0D,
            1.0D,
            "fraction",
            "Constant climate source relative humidity");
        addDouble(
            map,
            "weather.sourceElevationMeters",
            64.0D,
            -1000.0D,
            10000.0D,
            "m",
            "Constant climate source elevation");
        addBoolean(map, "weather.seedSynoptic", true, "Seed preset air masses, pressure systems and fronts");

        // Multi-level atmosphere grid tuning (matches AtmosphereGridConfig clamps).
        addBoolean(map, "grid.enabled", false, "Enable the bounded multi-level atmosphere grid");
        addInt(map, "grid.widthCells", 32, 8, 64, "cells", "Grid width in horizontal cells");
        addInt(map, "grid.heightCells", 32, 8, 64, "cells", "Grid height in horizontal cells");
        addDouble(map, "grid.cellSizeMeters", 128.0D, 32.0D, 512.0D, "m", "Grid cell size");
        addDouble(map, "grid.updateIntervalSeconds", 5.0D, 1.0D, 60.0D, "s", "Grid update interval");
        addInt(map, "grid.maxAdvectionSubsteps", 4, 1, 8, "substeps", "Maximum advection substeps per update");
        addDouble(map, "grid.maxWindMps", 120.0D, 10.0D, 200.0D, "m/s", "Maximum grid horizontal wind speed");
        addDouble(map, "grid.maxVerticalMps", 12.0D, 0.5D, 40.0D, "m/s", "Maximum grid vertical wind speed");
        addDouble(map, "grid.maxPressurePerturbHpa", 60.0D, 5.0D, 200.0D, "hPa", "Maximum grid pressure perturbation");
        addDouble(map, "grid.recoverySeconds", 1800.0D, 30.0D, 86400.0D, "s", "Grid background recovery time scale");
        addDouble(map, "grid.cloudDecaySeconds", 180.0D, 10.0D, 3600.0D, "s", "Grid cloud proxy decay time scale");
        addDouble(
            map,
            "grid.moistureRelaxSeconds",
            900.0D,
            30.0D,
            86400.0D,
            "s",
            "Grid moisture relaxation time scale");
        addDouble(
            map,
            "grid.diffusionM2PerSec",
            500.0D,
            0.0D,
            20000.0D,
            "m2/s",
            "Grid horizontal diffusion coefficient");
        addDouble(map, "grid.frontogenesisGain", 1.0D, 0.0D, 5.0D, "factor", "Grid frontogenesis sharpening gain");
        addDouble(
            map,
            "grid.frontogenesisMaxCPerUpdate",
            0.5D,
            0.0D,
            5.0D,
            "C",
            "Maximum grid frontogenesis temperature sharpening per update");
        addDouble(map, "grid.frontLiftGain", 1.0D, 0.0D, 3.0D, "factor", "Grid frontal lift gain");
        addDouble(map, "grid.jetLiftGain", 1.0D, 0.0D, 3.0D, "factor", "Grid jet-streak lift gain");
        addDouble(map, "grid.jetVerticalMps", 4.0D, 0.0D, 20.0D, "m/s", "Grid jet-streak vertical motion scale");
        addDouble(map, "grid.thermalWindCoupling", 0.15D, 0.0D, 0.5D, "fraction", "Grid thermal-wind coupling");
        addDouble(map, "grid.pressureSteering", 0.35D, 0.0D, 1.0D, "factor", "Pressure-system grid wind steering");
        addDouble(map, "grid.pressureSteerMaxMps", 25.0D, 0.0D, 80.0D, "m/s", "Maximum grid pressure steering wind");
        addDouble(
            map,
            "grid.stormCoolingCPerSec",
            0.02D,
            0.0D,
            0.2D,
            "C/s",
            "Storm precipitation cooling feedback rate");
        addDouble(map, "grid.stormDowndraftMps", 20.0D, 0.0D, 50.0D, "m/s", "Storm downdraft wind feedback scale");
        addDouble(
            map,
            "grid.stormEvapFraction",
            0.15D,
            0.0D,
            1.0D,
            "fraction",
            "Storm evaporation moisture return fraction");
        addDouble(
            map,
            "grid.stormColdPoolRelaxSeconds",
            600.0D,
            30.0D,
            86400.0D,
            "s",
            "Grid cold-pool relaxation time scale");
        addDouble(
            map,
            "grid.stormFeedbackRadiusFactor",
            1.25D,
            1.0D,
            2.0D,
            "factor",
            "Storm feedback radius multiplier");
        addInt(map, "grid.stormFeedbackMax", 16, 1, 32, "storms", "Maximum storms processed for grid feedback");

        // Grid boundary-layer / CIN cap tuning (matches BoundaryLayerConfig clamps).
        addDouble(map, "boundary.pblMinMeters", 150.0D, 50.0D, 1000.0D, "m", "Minimum boundary-layer depth");
        addDouble(map, "boundary.pblMaxMeters", 1800.0D, 300.0D, 5000.0D, "m", "Maximum boundary-layer depth");
        addDouble(map, "boundary.heatingCPerHour", 2.0D, 0.0D, 20.0D, "C/h", "Grid daytime surface heating rate");
        addDouble(map, "boundary.coolingCPerHour", 1.0D, 0.0D, 20.0D, "C/h", "Grid nighttime surface cooling rate");
        addDouble(
            map,
            "boundary.moistureFluxPerHour",
            0.06D,
            0.0D,
            1.0D,
            "fraction/h",
            "Grid boundary-layer moisture exchange rate");
        addDouble(
            map,
            "boundary.frictionPerHour",
            0.15D,
            0.0D,
            2.0D,
            "fraction/h",
            "Grid boundary-layer friction decay rate");
        addDouble(
            map,
            "boundary.mixingPerHour",
            1.0D,
            0.0D,
            10.0D,
            "fraction/h",
            "Grid boundary-layer heat and moisture mixing rate");
        addDouble(map, "boundary.cinScaleJPerKg", 200.0D, 20.0D, 2000.0D, "J/kg", "CIN scale for boundary-layer cap");
        addDouble(
            map,
            "boundary.pblSuppressionWeight",
            0.2D,
            0.0D,
            1.0D,
            "fraction",
            "Boundary-layer depth deficit suppression weight");
        addDouble(
            map,
            "boundary.minInitiationFactor",
            0.25D,
            0.0D,
            1.0D,
            "fraction",
            "Minimum initiation factor for automatic storm initiation");

        // Surface radiation, heat-capacity, hydrology and snow/albedo tuning (matches SurfaceConfig clamps).
        addBoolean(map, "surface.enabled", false, "Enable the bounded surface energy-balance and snow proxy");
        addDouble(map, "surface.latitudeDegrees", 35.0D, -90.0D, 90.0D, "degrees", "Surface latitude");
        addDouble(map, "surface.axialTiltDegrees", 23.44D, 0.0D, 45.0D, "degrees", "Axial tilt for solar declination");
        addDouble(map, "surface.solarConstantWm2", 1361.0D, 0.0D, 2000.0D, "W/m2", "Solar constant");
        addDouble(
            map,
            "surface.clearSkyTransmissivity",
            0.75D,
            0.0D,
            1.0D,
            "fraction",
            "Clear-sky atmospheric transmissivity");
        addDouble(
            map,
            "surface.cloudShadingFraction",
            0.45D,
            0.0D,
            1.0D,
            "fraction",
            "Cloud shading fraction of solar radiation");
        addDouble(
            map,
            "surface.cloudLongwaveReduction",
            0.35D,
            0.0D,
            1.0D,
            "fraction",
            "Cloud reduction of longwave cooling");
        addDouble(map, "surface.longwaveCoolingWm2", 60.0D, 0.0D, 300.0D, "W/m2", "Clear-sky longwave cooling");
        addDouble(
            map,
            "surface.thermalResponseCPerHourPerWm2",
            0.01D,
            0.0D,
            0.1D,
            "C/h per W/m2",
            "Surface temperature response per unit net radiation");
        addDouble(map, "surface.landHeatCapacityFactor", 1.0D, 0.2D, 10.0D, "factor", "Land heat capacity factor");
        addDouble(map, "surface.waterHeatCapacityFactor", 4.0D, 0.2D, 10.0D, "factor", "Water heat capacity factor");
        addDouble(map, "surface.iceHeatCapacityFactor", 2.0D, 0.2D, 10.0D, "factor", "Ice heat capacity factor");
        addDouble(map, "surface.sensibleFraction", 0.35D, 0.0D, 1.0D, "fraction", "Sensible heat flux fraction");
        addDouble(map, "surface.latentFraction", 0.45D, 0.0D, 1.0D, "fraction", "Latent heat flux fraction");
        addDouble(map, "surface.snowAlbedoMax", 0.80D, 0.0D, 1.0D, "fraction", "Maximum snow albedo");
        addDouble(map, "surface.snowFullDepthMeters", 0.20D, 0.01D, 2.0D, "m", "Snow depth for full albedo coverage");
        addDouble(
            map,
            "surface.snowGainMetersPerSecond",
            0.0002D,
            0.0D,
            0.01D,
            "m/s",
            "Snow accumulation per second of cold precipitation");
        addDouble(
            map,
            "surface.snowMeltMetersPerSecond",
            0.0001D,
            0.0D,
            0.01D,
            "m/s",
            "Snow melt rate per second above freezing");
        addDouble(map, "surface.snowMeltTempScaleC", 8.0D, 1.0D, 30.0D, "C", "Snow melt temperature scale");
        addDouble(
            map,
            "surface.moistureGainPerSecond",
            0.0005D,
            0.0D,
            0.01D,
            "1/s",
            "Surface moisture gain per second");
        addDouble(
            map,
            "surface.evapotranspirationRatePerHour",
            0.05D,
            0.0D,
            1.0D,
            "fraction/h",
            "Evapotranspiration moisture loss rate");
        addDouble(map, "surface.runoffRatePerHour", 0.1D, 0.0D, 2.0D, "fraction/h", "Surface runoff rate");
        addDouble(
            map,
            "surface.rootZoneExchangePerHour",
            0.05D,
            0.0D,
            1.0D,
            "fraction/h",
            "Surface/root-zone moisture exchange rate");
        addDouble(
            map,
            "surface.windBreezeGainMpsPerK",
            0.5D,
            0.0D,
            3.0D,
            "m/s per K",
            "Thermal-breeze wind gain from horizontal temperature gradient");
        addDouble(map, "surface.fieldCapacity01", 0.85D, 0.1D, 1.0D, "fraction", "Surface field capacity");
        addDouble(
            map,
            "surface.freezeMoisturePerHour",
            0.05D,
            0.0D,
            1.0D,
            "fraction/h",
            "Sub-freezing surface moisture freeze rate");

        // Terrain/orography tuning (matches TerrainConfig clamps).
        addBoolean(map, "terrain.enabled", false, "Enable bounded terrain/orography effects");
        addDouble(map, "terrain.orographicLiftGain", 1.0D, 0.0D, 3.0D, "factor", "Orographic lift gain");
        addDouble(map, "terrain.orographicCloudGain", 1.0D, 0.0D, 3.0D, "factor", "Orographic cloud gain");
        addDouble(map, "terrain.rainShadowDryingGain", 0.5D, 0.0D, 2.0D, "factor", "Rain-shadow drying gain");
        addDouble(
            map,
            "terrain.blockingStrength",
            0.35D,
            0.0D,
            1.0D,
            "fraction",
            "Low-level terrain blocking strength");
        addDouble(
            map,
            "terrain.terrainSteeringWeight",
            0.25D,
            0.0D,
            1.0D,
            "fraction",
            "Terrain contour steering weight");
        addDouble(
            map,
            "terrain.elevationLapseKPerMeter",
            0.0065D,
            0.0D,
            0.02D,
            "K/m",
            "Terrain elevation temperature lapse rate");
        addDouble(map, "terrain.maxElevationMeters", 4096.0D, 100.0D, 8192.0D, "m", "Maximum terrain elevation");
        addDouble(
            map,
            "terrain.orographicWindScaleMps",
            8.0D,
            1.0D,
            30.0D,
            "m/s",
            "Upslope wind scale for orographic lift");

        // Cloud/moisture microphysics and precipitation coupling tuning (matches MicrophysicsConfig clamps).
        addBoolean(map, "microphysics.enabled", false, "Enable bounded cloud microphysics and precipitation coupling");
        addDouble(
            map,
            "microphysics.autoconversionPerSecond",
            0.02D,
            0.0D,
            0.2D,
            "1/s",
            "Cloud condensate autoconversion rate");
        addDouble(
            map,
            "microphysics.autoconversionThreshold",
            0.05D,
            0.0D,
            0.8D,
            "fraction",
            "Cloud condensate threshold for autoconversion");
        addDouble(
            map,
            "microphysics.accretionPerSecond",
            0.03D,
            0.0D,
            0.5D,
            "1/s",
            "Precipitation accretion/collection rate");
        addDouble(map, "microphysics.meltingPerSecond", 0.03D, 0.0D, 0.5D, "1/s", "Warm snow/graupel melting rate");
        addDouble(map, "microphysics.freezingPerSecond", 0.02D, 0.0D, 0.5D, "1/s", "Cold rain freezing rate");
        addDouble(
            map,
            "microphysics.rimingPerSecond",
            0.02D,
            0.0D,
            0.3D,
            "1/s",
            "Supercooled liquid riming rate onto snow/rain");
        addDouble(
            map,
            "microphysics.graupelFraction",
            0.3D,
            0.0D,
            1.0D,
            "fraction",
            "Fraction of riming/freezing converted to graupel");
        addDouble(
            map,
            "microphysics.coldPhaseRangeC",
            12.0D,
            1.0D,
            40.0D,
            "C",
            "Temperature range over which cloud phases between liquid and ice");
        addDouble(map, "microphysics.fallSpeedRainMps", 8.0D, 0.5D, 30.0D, "m/s", "Rain fallout speed proxy");
        addDouble(map, "microphysics.fallSpeedSnowMps", 1.5D, 0.1D, 15.0D, "m/s", "Snow fallout speed proxy");
        addDouble(map, "microphysics.fallSpeedGraupelMps", 6.0D, 0.5D, 30.0D, "m/s", "Graupel fallout speed proxy");
        addDouble(
            map,
            "microphysics.evaporationPerSecond",
            0.02D,
            0.0D,
            0.3D,
            "1/s",
            "Sub-cloud evaporation/sublimation rate");
        addDouble(
            map,
            "microphysics.evaporationRhThreshold",
            0.85D,
            0.0D,
            1.0D,
            "fraction",
            "Relative humidity threshold for sub-cloud evaporation");
        addDouble(
            map,
            "microphysics.evaporationCoolingCPerFraction",
            8.0D,
            0.0D,
            40.0D,
            "C",
            "Evaporative cooling per unit evaporated fraction");
        addDouble(
            map,
            "microphysics.evaporationMoisteningGain",
            1.0D,
            0.0D,
            3.0D,
            "factor",
            "Moistening gain from evaporated precipitation");
        addDouble(
            map,
            "microphysics.meltingTempScaleC",
            8.0D,
            1.0D,
            40.0D,
            "C",
            "Temperature scale for warm melting rate");
        addDouble(
            map,
            "microphysics.freezingLevelC",
            0.0D,
            -10.0D,
            10.0D,
            "C",
            "Temperature threshold for the freezing level proxy");
        addDouble(
            map,
            "microphysics.snowLevelOffsetMeters",
            300.0D,
            0.0D,
            3000.0D,
            "m",
            "Snow level offset below the freezing level");
        addDouble(
            map,
            "microphysics.reflectivityRainCoeff",
            250.0D,
            0.0D,
            2000.0D,
            "factor",
            "Reflectivity proxy coefficient for rain");
        addDouble(
            map,
            "microphysics.reflectivitySnowCoeff",
            80.0D,
            0.0D,
            2000.0D,
            "factor",
            "Reflectivity proxy coefficient for snow");
        addDouble(
            map,
            "microphysics.reflectivityGraupelCoeff",
            400.0D,
            0.0D,
            3000.0D,
            "factor",
            "Reflectivity proxy coefficient for graupel");
        addDouble(
            map,
            "microphysics.maxReflectivityDbz",
            75.0D,
            10.0D,
            100.0D,
            "dBZ",
            "Upper bound on reflectivity proxy");
        addDouble(
            map,
            "microphysics.maxHydrometeor01",
            1.0D,
            0.1D,
            2.0D,
            "fraction",
            "Upper bound on each hydrometeor proxy");
        addDouble(
            map,
            "microphysics.stormSeedFractionPerSecond",
            0.05D,
            0.0D,
            0.5D,
            "1/s",
            "Hydrometeor seeding rate from storm precipitation");
        addDouble(
            map,
            "microphysics.precipitationEfficiencyCloudScale",
            0.1D,
            0.001D,
            10.0D,
            "factor",
            "Cloud scale for precipitation efficiency denominator");

        // M6.2f observed hazards, warnings and verification/uncertainty tuning.
        addBoolean(map, "hazard.enabled", false, "Enable observed/current hazard footprints and swaths");
        addInt(map, "hazard.maxHazards", 64, 8, 256, "count", "Maximum retained observed hazard rows");
        addDouble(
            map,
            "hazard.tornadoDurationSeconds",
            180D,
            10D,
            3600D,
            "s",
            "Observed tornado swath retention seconds");
        addDouble(
            map,
            "hazard.downburstDurationSeconds",
            120D,
            10D,
            3600D,
            "s",
            "Observed downburst wind swath retention seconds");
        addDouble(map, "hazard.hailDurationSeconds", 150D, 10D, 3600D, "s", "Observed hail swath retention seconds");
        addDouble(
            map,
            "hazard.floodDurationSeconds",
            300D,
            10D,
            3600D,
            "s",
            "Observed heavy-rain/flood area retention seconds");
        addDouble(
            map,
            "hazard.lightningDurationSeconds",
            90D,
            10D,
            3600D,
            "s",
            "Observed lightning-risk area retention seconds");
        addDouble(
            map,
            "hazard.downburstMinDowndraft01",
            0.35D,
            0D,
            1D,
            "fraction",
            "Minimum storm downdraft proxy for downburst observation");
        addDouble(map, "hazard.downburstMinWindMps", 15D, 0D, 100D, "m/s", "Minimum downburst wind proxy");
        addDouble(
            map,
            "hazard.downburstLengthFactor",
            2.5D,
            0.5D,
            8D,
            "factor",
            "Downburst swath length multiplier of storm radius");
        addDouble(
            map,
            "hazard.downburstWidthFactor",
            0.8D,
            0.2D,
            4D,
            "factor",
            "Downburst swath half-width multiplier of storm radius");
        addDouble(
            map,
            "hazard.hailMinIntensity01",
            0.15D,
            0D,
            1D,
            "fraction",
            "Minimum storm hail proxy for hail observation");
        addDouble(
            map,
            "hazard.hailLengthFactor",
            2D,
            0.5D,
            8D,
            "factor",
            "Hail swath length multiplier of storm radius");
        addDouble(
            map,
            "hazard.hailWidthFactor",
            0.6D,
            0.2D,
            4D,
            "factor",
            "Hail swath half-width multiplier of storm radius");
        addDouble(
            map,
            "hazard.floodMinRainRate01",
            0.45D,
            0D,
            1D,
            "fraction",
            "Minimum rain-rate proxy for heavy-rain/flood observation");
        addDouble(
            map,
            "hazard.floodRadiusFactor",
            1D,
            0.2D,
            4D,
            "factor",
            "Flood area radius multiplier of storm radius");
        addDouble(
            map,
            "hazard.lightningRadiusMeters",
            300D,
            50D,
            2000D,
            "m",
            "Lightning-risk radius around observed strikes");
        addDouble(map, "hazard.tornadoRadiusScale", 1D, 0.1D, 4D, "factor", "Tornado hazard footprint radius scale");
        addDouble(
            map,
            "hazard.tornadoMinPeakWindMps",
            18D,
            0D,
            100D,
            "m/s",
            "Minimum observed tornado peak wind proxy for recording");
        addDouble(map, "hazard.maxRadiusMeters", 4096D, 100D, 20000D, "m", "Hard cap on hazard radius");
        addDouble(map, "hazard.maxLengthMeters", 16384D, 100D, 50000D, "m", "Hard cap on hazard swath length");
        addBoolean(map, "warning.enabled", false, "Enable observed-hazard warning/alert lifecycle");
        addInt(map, "warning.maxWarnings", 64, 8, 256, "count", "Maximum retained warning rows");
        addDouble(
            map,
            "warning.issueCooldownSeconds",
            30D,
            0D,
            3600D,
            "s",
            "Minimum seconds between new warnings for one source/type");
        addDouble(
            map,
            "warning.updateCooldownSeconds",
            10D,
            0D,
            3600D,
            "s",
            "Minimum seconds between warning updates for one source/type");
        addDouble(map, "warning.warningDurationSeconds", 180D, 10D, 3600D, "s", "Warning/alert validity duration");
        addDouble(
            map,
            "warning.minIntensity01",
            0.3D,
            0D,
            1D,
            "fraction",
            "Minimum observed hazard intensity for warning issuance");
        addDouble(
            map,
            "warning.minConfidence01",
            0.45D,
            0D,
            1D,
            "fraction",
            "Minimum warning confidence for issuance/update");
        addDouble(
            map,
            "warning.polygonPaddingMeters",
            25D,
            0D,
            500D,
            "m",
            "Padding added around observed hazard geometry");
        addDouble(map, "warning.baseConfidence", 0.4D, 0D, 1D, "fraction", "Base warning confidence offset");
        addDouble(
            map,
            "warning.intensityConfidenceWeight",
            0.4D,
            0D,
            1D,
            "fraction",
            "Hazard intensity weight in warning confidence");
        addDouble(
            map,
            "warning.severityConfidenceWeight",
            0.2D,
            0D,
            1D,
            "fraction",
            "Hazard severity weight in warning confidence");
        addBoolean(map, "verification.enabled", false, "Enable forecast uncertainty windows and verification");
        addDouble(
            map,
            "verification.forecastRecordIntervalSeconds",
            15D,
            1D,
            3600D,
            "s",
            "Seconds between recorded verification forecasts");
        addInt(
            map,
            "verification.maxForecastRecords",
            256,
            16,
            2048,
            "count",
            "Maximum retained forecast verification records");
        addInt(
            map,
            "verification.maxWarningRecords",
            128,
            16,
            1024,
            "count",
            "Maximum retained warning verification records");
        addDouble(
            map,
            "verification.arrivalToleranceSeconds",
            60D,
            0D,
            3600D,
            "s",
            "Arrival/expiry resolution tolerance");
        addDouble(map, "verification.etaToleranceSeconds", 120D, 0D, 7200D, "s", "ETA verification tolerance");
        addDouble(map, "verification.rangeToleranceMeters", 150D, 0D, 8192D, "m", "Range verification tolerance");
        addDouble(
            map,
            "verification.uncertaintyHeadingSpreadDegrees",
            15D,
            0D,
            60D,
            "degrees",
            "Heading spread for storm-only uncertainty cone");
        addDouble(
            map,
            "verification.uncertaintySpeedFraction",
            0.2D,
            0D,
            0.8D,
            "fraction",
            "Velocity perturbation fraction for uncertainty windows");
        addDouble(
            map,
            "verification.uncertaintyLateralMeters",
            150D,
            0D,
            4096D,
            "m",
            "Lateral position perturbation for uncertainty windows");
        addDouble(
            map,
            "verification.uncertaintyRadiusFraction",
            0.15D,
            0D,
            0.8D,
            "fraction",
            "Radius perturbation fraction for uncertainty windows");
        addDouble(
            map,
            "verification.maxUncertaintyMeters",
            4096D,
            100D,
            20000D,
            "m",
            "Hard cap on uncertainty lateral spread");

        // M6.3c opt-in microphysics/morphology/climatology fidelity tuning.
        addBoolean(map, "microphysics.fidelityEnabled", false, "Enable M6.3c microphysics fidelity proxies");
        addDouble(map, "microphysics.maxHailDiameterMm", 80D, 5D, 200D, "value", "Maximum hail diameter proxy mm");
        addDouble(map, "microphysics.hailSizeGain", 1D, 0D, 3D, "value", "Hail size gain");
        addDouble(map, "microphysics.massNumberCoupling", 0.5, 0D, 1D, "value", "Two-moment-like mass/number coupling");
        addDouble(
            map,
            "microphysics.precipitationEfficiencyUpdraftGain",
            0.35,
            0D,
            1D,
            "value",
            "Precip efficiency updraft gain");
        addDouble(
            map,
            "microphysics.precipitationEfficiencyDowndraftPenalty",
            0.35,
            0D,
            1D,
            "value",
            "Precip efficiency downdraft penalty");
        addDouble(
            map,
            "microphysics.precipitationEfficiencyHumidityWeight",
            0.25,
            0D,
            1D,
            "value",
            "Precip efficiency humidity weight");
        addDouble(map, "microphysics.anvilDetrainmentGain", 0.35, 0D, 2D, "value", "Anvil detrainment gain");
        addDouble(map, "microphysics.outflowDetrainmentGain", 0.35, 0D, 2D, "value", "Outflow detrainment gain");
        addDouble(map, "microphysics.graupelHailSeedingGain", 0.25, 0D, 1D, "value", "Graupel/hail seeding gain");
        addDouble(
            map,
            "microphysics.coldPoolDowndraftFeedbackGain",
            0.35,
            0D,
            1D,
            "value",
            "Cold-pool/downdraft feedback gain");
        addBoolean(map, "fidelity.enabled", false, "Enable M6.3c storm morphology/subtype/cyclic-tornado fidelity");
        addDouble(map, "fidelity.lpMoistureMax01", 0.55, 0.25, 0.75, "value", "LP supercell moisture max");
        addDouble(map, "fidelity.hpMoistureMin01", 0.78, 0.5, 0.95, "value", "HP supercell moisture min");
        addDouble(map, "fidelity.anvilGain", 0.5, 0D, 2D, "value", "Anvil proxy gain");
        addDouble(map, "fidelity.outflowGain", 0.5, 0D, 2D, "value", "Outflow proxy gain");
        addDouble(
            map,
            "fidelity.coldPoolUpdraftCouplingGain",
            0.3,
            0D,
            1.5,
            "value",
            "Cold-pool/updraft coupling gain");
        addDouble(map, "fidelity.mcsBowOrganizationGain", 0.3, 0D, 1.5, "value", "MCS/bow organization gain");
        addDouble(map, "fidelity.hailSizeGain", 1D, 0D, 3D, "value", "Storm hail size gain");
        addDouble(map, "fidelity.maxHailDiameterMm", 80D, 5D, 200D, "value", "Storm max hail diameter mm");
        addDouble(
            map,
            "fidelity.lpPrecipitationEfficiencyFactor",
            0.65,
            0.1,
            2D,
            "value",
            "LP precip efficiency factor");
        addDouble(
            map,
            "fidelity.hpPrecipitationEfficiencyFactor",
            1.3,
            0.1,
            2D,
            "value",
            "HP precip efficiency factor");
        addDouble(
            map,
            "fidelity.classicPrecipitationEfficiencyFactor",
            1D,
            0.1,
            2D,
            "value",
            "Classic precip efficiency factor");
        addBoolean(map, "fidelity.cyclicTornadogenesisEnabled", true, "Enable cyclic tornadogenesis");
        addInt(map, "fidelity.maxCyclesPerSupercell", 4, 1, 8, "count", "Max tornado cycles per supercell");
        addDouble(map, "fidelity.cyclicCooldownScale", 0.5, 0D, 1D, "value", "Cyclic cooldown scale");
        addDouble(map, "fidelity.lpTornadoForcingScale", 0.85, 0D, 2D, "value", "LP tornado forcing scale");
        addDouble(map, "fidelity.hpTornadoForcingScale", 1.15, 0D, 2D, "value", "HP tornado forcing scale");
        addInt(map, "fidelity.tornadoFunnelSegments", 5, 3, 9, "count", "Fidelity funnel segments");
        addDouble(map, "fidelity.vortexTiltGain", 1D, 0D, 2D, "value", "Vortex/funnel tilt gain");
        addDouble(map, "fidelity.debrisCloudGain", 0.5, 0D, 2D, "value", "Debris cloud gain");
        addBoolean(map, "climatology.enabled", false, "Enable deterministic storm-track climatology");
        addDouble(map, "climatology.seasonPeriodDays", 90D, 7D, 365D, "value", "Season cycle period days");
        addDouble(map, "climatology.regimePeriodDays", 14D, 1D, 120D, "value", "Regime cycle period days");
        addDouble(
            map,
            "climatology.baseSpawnIntervalSeconds",
            300D,
            30D,
            3600D,
            "value",
            "Base climatology spawn interval s");
        addDouble(map, "climatology.seasonalSpawnModulation", 0.35, 0D, 0.9, "value", "Seasonal spawn modulation");
        addDouble(map, "climatology.regimeSpawnModulation", 0.25, 0D, 0.9, "value", "Regime spawn modulation");
        addDouble(map, "climatology.singleShare", 0.1, 0D, 1D, "value", "Single-cell share");
        addDouble(map, "climatology.multicellShare", 0.25, 0D, 1D, "value", "Multicell share");
        addDouble(map, "climatology.squallShare", 0.15, 0D, 1D, "value", "Squall share");
        addDouble(map, "climatology.bowShare", 0.15, 0D, 1D, "value", "Bow share");
        addDouble(map, "climatology.mcsShare", 0.1, 0D, 1D, "value", "MCS share");
        addDouble(map, "climatology.supercellShare", 0.25, 0D, 1D, "value", "Supercell share");
        addDouble(map, "climatology.lpShare", 0.3, 0D, 0.95, "value", "LP share");
        addDouble(map, "climatology.hpShare", 0.35, 0D, 0.95, "value", "HP share");
        addDouble(map, "climatology.baseIntensity01", 0.65, 0D, 1D, "value", "Base intensity envelope");
        addDouble(
            map,
            "climatology.seasonalIntensityModulation",
            0.15,
            0D,
            0.5,
            "value",
            "Seasonal intensity modulation");
        addDouble(map, "climatology.baseHailPropensity01", 0.5, 0D, 1D, "value", "Base hail propensity");
        addDouble(map, "climatology.baseTornadoPropensity01", 0.4, 0D, 1D, "value", "Base tornado propensity");
        addDouble(
            map,
            "climatology.seasonalPropensityModulation",
            0.2,
            0D,
            0.5,
            "value",
            "Seasonal propensity modulation");
        addDouble(
            map,
            "climatology.regimePropensityModulation",
            0.15,
            0D,
            0.5,
            "value",
            "Regime propensity modulation");
        addDouble(
            map,
            "climatology.preferredMotionBearingDegrees",
            70D,
            0D,
            360D,
            "value",
            "Preferred motion bearing degrees");
        addDouble(map, "climatology.preferredMotionSpeedMps", 10D, 0D, 40D, "value", "Preferred motion speed m/s");
        addDouble(map, "climatology.motionSpreadDegrees", 40D, 0D, 180D, "value", "Motion bearing spread degrees");
        // M6.3a storm electrification and lightning strike tuning.
        addBoolean(map, "lightning.enabled", true, "Enable storm electrification, lightning strikes and thunder truth");
        addDouble(
            map,
            "lightning.chargeBuildRate",
            0.12D,
            0D,
            2D,
            "1/s",
            "Electrification charge build rate multiplier");
        addDouble(map, "lightning.chargeDecayRate", 0.08D, 0D, 2D, "1/s", "Electrification charge decay rate");
        addDouble(
            map,
            "lightning.onsetCharge01",
            0.30D,
            0.05D,
            0.95D,
            "fraction",
            "Charge threshold to begin lighting strikes");
        addDouble(
            map,
            "lightning.shutdownCharge01",
            0.15D,
            0D,
            0.94D,
            "fraction",
            "Charge threshold to stop electrified storm discharges");
        addDouble(
            map,
            "lightning.minIntensity01",
            0.35D,
            0D,
            1D,
            "fraction",
            "Minimum storm intensity for charge production");
        addDouble(
            map,
            "lightning.minMoisture01",
            0.20D,
            0D,
            1D,
            "fraction",
            "Minimum storm moisture for charge production");
        addDouble(map, "lightning.updraftWeight", 0.45D, 0D, 1D, "factor", "Updraft weight in charge production");
        addDouble(map, "lightning.iceWeight", 0.35D, 0D, 1D, "factor", "Hail/graupel ice weight in charge production");
        addDouble(
            map,
            "lightning.instabilityWeight",
            0.20D,
            0D,
            1D,
            "factor",
            "Instability weight in charge production");
        addDouble(map, "lightning.icChance", 0.65D, 0D, 1D, "weight", "Relative intra-cloud flash weight");
        addDouble(map, "lightning.ccChance", 0.20D, 0D, 1D, "weight", "Relative cloud-to-cloud flash weight");
        addDouble(map, "lightning.cgChance", 0.15D, 0D, 1D, "weight", "Relative cloud-to-ground flash weight");
        addDouble(map, "lightning.minFlashIntervalSeconds", 1.5D, 0.25D, 60D, "s", "Fastest storm flash interval");
        addDouble(map, "lightning.maxFlashIntervalSeconds", 8D, 0.25D, 120D, "s", "Slowest storm flash interval");
        addDouble(
            map,
            "lightning.groundStrikeRadiusFraction",
            0.85D,
            0.05D,
            1D,
            "fraction",
            "Inside-storm cloud-to-ground target radius fraction");
        addDouble(
            map,
            "lightning.cloudStrikeSpreadFactor",
            0.65D,
            0.05D,
            1.5D,
            "factor",
            "Cloud-to-cloud reach factor for nearby storms");
        addInt(map, "lightning.leaderSegments", 8, 3, 32, "count", "Deterministic leader segments per strike");
        addInt(map, "lightning.maxBranches", 4, 0, 12, "count", "Maximum deterministic branches per strike");
        addDouble(
            map,
            "lightning.branchLengthFraction",
            0.35D,
            0.05D,
            1D,
            "fraction",
            "Branch reach as fraction of storm radius");
        addInt(map, "lightning.maxResidentStrikes", 64, 8, 256, "count", "Maximum retained active lightning events");

        // M6.3b coupled synoptic/baroclinic dynamics tuning.
        addBoolean(map, "synoptic.enabled", false, "synoptic enabled");
        addDouble(
            map,
            "synoptic.pressureTendencyHpaPerSecond",
            0.0025,
            0D,
            0.05,
            "value",
            "synoptic pressureTendencyHpaPerSecond");
        addDouble(
            map,
            "synoptic.maxPressureChangeHpaPerStep",
            1.5,
            0D,
            20D,
            "value",
            "synoptic maxPressureChangeHpaPerStep");
        addDouble(
            map,
            "synoptic.maxPeakDeltaMagnitudeHpa",
            140D,
            10D,
            300D,
            "value",
            "synoptic maxPeakDeltaMagnitudeHpa");
        addDouble(map, "synoptic.thermalWindCoupling", 0.25, 0D, 1D, "value", "synoptic thermalWindCoupling");
        addDouble(map, "synoptic.maxThermalWindMps", 20D, 0D, 80D, "value", "synoptic maxThermalWindMps");
        addDouble(
            map,
            "synoptic.frontogenesisGainPerSecond",
            0.0015,
            0D,
            0.05,
            "value",
            "synoptic frontogenesisGainPerSecond");
        addDouble(
            map,
            "synoptic.cycloneGrowthGainPerSecond",
            0.0025,
            0D,
            0.05,
            "value",
            "synoptic cycloneGrowthGainPerSecond");
        addDouble(
            map,
            "synoptic.cycloneDecayGainPerSecond",
            0.0005,
            0D,
            0.05,
            "value",
            "synoptic cycloneDecayGainPerSecond");
        addDouble(map, "synoptic.occlusionGainPerSecond", 0.0012, 0D, 0.05, "value", "synoptic occlusionGainPerSecond");
        addDouble(map, "synoptic.occlusionThreshold01", 0.65, 0.2, 0.95, "value", "synoptic occlusionThreshold01");
        addDouble(
            map,
            "synoptic.occludedDecayGainPerSecond",
            0.003,
            0D,
            0.05,
            "value",
            "synoptic occludedDecayGainPerSecond");
        addDouble(
            map,
            "synoptic.dissipationRatePerSecond",
            0.002,
            0D,
            0.05,
            "value",
            "synoptic dissipationRatePerSecond");
        addDouble(
            map,
            "synoptic.airMassExchangeGainPerSecond",
            0.0008,
            0D,
            0.05,
            "value",
            "synoptic airMassExchangeGainPerSecond");
        addDouble(
            map,
            "synoptic.maxAirMassTemperatureOffsetC",
            18D,
            5D,
            40D,
            "value",
            "synoptic maxAirMassTemperatureOffsetC");
        addDouble(
            map,
            "synoptic.maxAirMassHumidityOffset01",
            0.4,
            0.05,
            1D,
            "value",
            "synoptic maxAirMassHumidityOffset01");
        addDouble(
            map,
            "synoptic.maxAirMassPressureOffsetHpa",
            25D,
            5D,
            100D,
            "value",
            "synoptic maxAirMassPressureOffsetHpa");
        addDouble(map, "synoptic.jetCouplingGain", 0.5, 0D, 2D, "value", "synoptic jetCouplingGain");
        addDouble(map, "synoptic.initialLowStrength01", 0.35, 0.05, 1D, "value", "synoptic initialLowStrength01");
        addDouble(map, "synoptic.initialHighStrength01", 0.2, 0.05, 1D, "value", "synoptic initialHighStrength01");
        // M6.3b conservative grid transport and budget ledger tuning.
        addBoolean(map, "conservation.enabled", false, "conservation enabled");
        addDouble(
            map,
            "conservation.minNormalizedDensity",
            0.25,
            0.05,
            0.9,
            "value",
            "conservation minNormalizedDensity");
        addDouble(
            map,
            "conservation.maxNormalizedDensity",
            1.75,
            0.26,
            5D,
            "value",
            "conservation maxNormalizedDensity");
        addDouble(map, "conservation.closureTolerance", 1e-06, 1e-12, 0.01, "value", "conservation closureTolerance");
        addDouble(
            map,
            "conservation.dissipationTolerance",
            1e-06,
            0D,
            0.01,
            "value",
            "conservation dissipationTolerance");
        // M6.3b resolved-convection initiation tuning.
        addBoolean(map, "resolved.enabled", false, "resolved enabled");
        addDouble(map, "resolved.minCapeJPerKg", 600D, 0D, 6000D, "value", "resolved minCapeJPerKg");
        addDouble(map, "resolved.maxCinJPerKg", 100D, 0D, 2000D, "value", "resolved maxCinJPerKg");
        addDouble(map, "resolved.minConvergence01", 0.15, 0D, 1D, "value", "resolved minConvergence01");
        addDouble(
            map,
            "resolved.minMoistureFluxConvergence01",
            0.1,
            0D,
            1D,
            "value",
            "resolved minMoistureFluxConvergence01");
        addDouble(map, "resolved.minMoisture01", 0.5, 0D, 1D, "value", "resolved minMoisture01");
        addDouble(map, "resolved.minLift01", 0.05, 0D, 1D, "value", "resolved minLift01");
        addDouble(map, "resolved.minScore01", 0.3, 0D, 1D, "value", "resolved minScore01");
        addDouble(
            map,
            "resolved.evaluationIntervalSeconds",
            5D,
            0D,
            120D,
            "value",
            "resolved evaluationIntervalSeconds");
        addInt(map, "resolved.maxCandidatesPerEvaluation", 8, 1, 32, "count", "resolved maxCandidatesPerEvaluation");
        addInt(map, "resolved.maxTriggersPerStep", 2, 1, 8, "count", "resolved maxTriggersPerStep");
        addDouble(map, "resolved.cooldownSeconds", 60D, 0D, 3600D, "value", "resolved cooldownSeconds");
        addDouble(map, "resolved.consumeMoisture01", 0.08, 0D, 1D, "value", "resolved consumeMoisture01");
        addDouble(map, "resolved.consumeEnergyC", 0.4, 0D, 20D, "value", "resolved consumeEnergyC");

        // M6.3d opt-in multi-day climate regimes, ocean memory and land hydrology.
        addBoolean(map, "regimes.enabled", false, "Enable M6.3d multi-day climate regimes");
        addDouble(map, "regimes.ensoPeriodDays", 1400, 180, 3650, "days", "ENSO-like mode period");
        addDouble(map, "regimes.naoPeriodDays", 28, 3, 180, "days", "NAO-like mode period");
        addDouble(map, "regimes.monsoonPeriodDays", 180, 30, 365, "days", "Monsoon seasonal cycle period");
        addDouble(map, "regimes.blockingPeriodDays", 20, 3, 90, "days", "Blocking persistence period");
        addDouble(map, "regimes.jetRegimePeriodDays", 12, 2, 60, "days", "Jet-regime persistence period");
        addDouble(map, "regimes.stormTrackShiftPeriodDays", 45, 7, 180, "days", "Storm-track shift period");
        addDouble(map, "regimes.wetDrySpellPeriodDays", 18, 3, 90, "days", "Wet/dry spell memory period");
        addDouble(map, "regimes.ensoAmplitude", 0.8, 0, 1, "fraction", "ENSO-like amplitude");
        addDouble(map, "regimes.naoAmplitude", 0.7, 0, 1, "fraction", "NAO-like amplitude");
        addDouble(map, "regimes.monsoonAmplitude", 0.75, 0, 1, "fraction", "Monsoon amplitude");
        addDouble(map, "regimes.blockingAmplitude", 0.6, 0, 1, "fraction", "Blocking amplitude");
        addDouble(map, "regimes.jetRegimeAmplitude", 0.6, 0, 1, "fraction", "Jet-regime amplitude");
        addDouble(map, "regimes.stormTrackShiftAmplitude", 0.5, 0, 1, "fraction", "Storm-track shift amplitude");
        addDouble(map, "regimes.wetDryMemoryAmplitude", 0.6, 0, 1, "fraction", "Wet/dry memory amplitude");
        addDouble(
            map,
            "regimes.stormFrequencyModulation",
            0.35,
            0,
            0.9,
            "fraction",
            "Seasonal storm-frequency modulation");
        addDouble(map, "regimes.temperatureAnomalyScaleC", 2.5, 0, 8, "C", "Regime temperature anomaly scale");
        addDouble(map, "regimes.moistureAnomalyScale01", 0.25, 0, 1, "fraction", "Regime moisture anomaly scale");
        addDouble(map, "regimes.regimeRelaxationSeconds", 1800, 60, 86400, "s", "Regime relaxation timescale");
        addDouble(map, "regimes.wetDryMemoryTauSeconds", 86400, 3600, 604800, "s", "Wet/dry memory timescale");
        addDouble(map, "regimes.maxSpellSeconds", 5184000, 3600, 31536000, "s", "Max wet/dry spell memory");
        addBoolean(map, "ocean.enabled", false, "Enable M6.3d ocean memory/coupling");
        addDouble(map, "ocean.mixedLayerDepthMeters", 50, 5, 500, "m", "Ocean mixed-layer depth proxy");
        addDouble(map, "ocean.sstRelaxPerHour", 0.02, 0, 0.5, "1/h", "SST anomaly relaxation per hour");
        addDouble(map, "ocean.maxSstAnomalyC", 4, 0.05, 12, "C", "Max SST anomaly");
        addDouble(map, "ocean.sstSeedAmplitudeC", 1.5, 0, 8, "C", "Seeded SST anomaly amplitude");
        addDouble(map, "ocean.heatTransportGain", 0.15, 0, 1, "value", "Ocean heat-transport coupling gain");
        addDouble(map, "ocean.currentSpeedMps", 0.25, 0, 3, "m/s", "Ocean surface current speed");
        addDouble(map, "ocean.maxCurrentMps", 1, 0, 10, "m/s", "Max ocean current speed");
        addDouble(map, "ocean.currentMeanderGain", 0.3, 0, 1, "value", "Regime-coupled current meander gain");
        addDouble(map, "ocean.currentPeriodDays", 40, 2, 365, "days", "Ocean current/gyre period");
        addDouble(map, "ocean.recyclingGain", 0.4, 0, 1, "value", "Land-ocean moisture recycling gain");
        addDouble(map, "ocean.recyclingDistanceMeters", 1024, 128, 8192, "m", "Land-ocean recycling radius");
        addDouble(map, "ocean.recyclingMoisturePerSecond", 0.0004, 0, 0.01, "1/s", "Recycled land moisture gain");
        addDouble(map, "ocean.maxRecycling01", 0.5, 0, 1, "fraction", "Max land-ocean recycling proxy");
        addBoolean(map, "hydrology.enabled", false, "Enable M6.3d land-memory/surface hydrology");
        addDouble(map, "hydrology.runoffFraction", 0.35, 0, 1, "fraction", "Runoff generation fraction");
        addDouble(map, "hydrology.lateralTransportPerHour", 0.15, 0, 2, "1/h", "Lateral soil-water transport rate");
        addDouble(map, "hydrology.riverRoutingGain", 0.4, 0, 2, "value", "River routing gain");
        addDouble(map, "hydrology.floodThreshold01", 0.75, 0.05, 1, "fraction", "Flood threshold proxy");
        addDouble(map, "hydrology.floodSpillPerHour", 0.2, 0, 2, "1/h", "Flood spill rate");
        addDouble(map, "hydrology.floodDrainPerHour", 0.05, 0, 1, "1/h", "Flood drain/infiltration rate");
        addDouble(map, "hydrology.wetDryMemoryPerHour", 0.03, 0, 0.5, "1/h", "Wet/dry memory relaxation");
        addDouble(map, "hydrology.spellMemoryPerHour", 0.05, 0, 0.5, "1/h", "Opposite-spell decay");
        addDouble(map, "hydrology.wetThreshold01", 0.55, 0.2, 0.95, "fraction", "Wet-spell moisture threshold");
        addDouble(map, "hydrology.dryThreshold01", 0.35, 0.05, 0.8, "fraction", "Dry-spell moisture threshold");
        addDouble(map, "hydrology.maxSpellSeconds", 2592000, 3600, 31536000, "s", "Max local wet/dry spell memory");
        // M6.3e opt-in ensemble forecasting, assimilation, self-calibration and predictive warnings.
        addBoolean(map, "ensemble.enabled", false, "Enable M6.3e bounded ensemble forecasting");
        addInt(map, "ensemble.memberCount", 12, 2, 32, "count", "Ensemble member count");
        addDouble(map, "ensemble.horizonSeconds", 1800, 60, 7200, "s", "Ensemble forecast horizon");
        addDouble(map, "ensemble.perturbationScale01", 0.15, 0, 1, "fraction", "Ensemble perturbation scale");
        addDouble(map, "ensemble.speedPerturbationFraction", 0.2, 0, 1, "fraction", "Member speed perturbation");
        addDouble(map, "ensemble.radiusPerturbationFraction", 0.15, 0, 1, "fraction", "Member radius perturbation");
        addDouble(map, "ensemble.headingSpreadDegrees", 20, 0, 90, "deg", "Member heading spread");
        addDouble(map, "ensemble.spreadInflation", 0.05, 0, 0.5, "value", "Bounded spread inflation");
        addDouble(map, "ensemble.maxSpreadMeters", 1500, 10, 10000, "m", "Max ensemble spread scale");
        addDouble(map, "ensemble.covarianceRelaxPerSecond", 0.002, 0, 0.1, "1/s", "Covariance relaxation");
        addDouble(map, "ensemble.hazardProbabilityThreshold01", 0.35, 0, 1, "fraction", "Hazard probability threshold");
        addDouble(map, "ensemble.forecastRecordIntervalSeconds", 10, 1, 3600, "s", "Forecast record interval");
        addBoolean(map, "assimilation.enabled", false, "Enable M6.3e bounded assimilation cycle");
        addDouble(map, "assimilation.observationWeight", 0.35, 0, 1, "fraction", "Observation weight");
        addDouble(map, "assimilation.maxInnovationMeters", 250, 1, 5000, "m", "Max innovation gate/cap");
        addDouble(map, "assimilation.maxVelocityInnovationMps", 8, 0, 100, "m/s", "Max velocity innovation");
        addDouble(map, "assimilation.maxEnvironmentInnovation", 0.5, 0, 5, "value", "Max environment innovation");
        addDouble(map, "assimilation.initialCovariance01", 0.6, 0.01, 1, "fraction", "Initial covariance");
        addDouble(map, "assimilation.covarianceFloor01", 0.05, 0, 0.5, "fraction", "Covariance floor");
        addDouble(map, "assimilation.covarianceCeiling01", 1.0, 0.05, 1, "fraction", "Covariance ceiling");
        addDouble(map, "assimilation.covarianceGrowthPerSecond", 0.0005, 0, 0.05, "1/s", "Covariance growth");
        addDouble(map, "assimilation.assimilationIntervalSeconds", 10, 1, 3600, "s", "Assimilation interval");
        addBoolean(map, "calibration.enabled", false, "Enable M6.3e self-climatology/calibration");
        addInt(map, "calibration.minSamples", 8, 2, 1000, "count", "Minimum climatology samples");
        addInt(map, "calibration.maxSamples", 256, 8, 5000, "count", "Maximum climatology samples");
        addDouble(map, "calibration.minReturnPeriodYears", 2, 1, 100, "years", "Min return period");
        addDouble(map, "calibration.maxReturnPeriodYears", 100, 1, 10000, "years", "Max return period");
        addDouble(map, "calibration.recordIntervalSeconds", 10, 1, 3600, "s", "Verification record interval");
        addInt(map, "calibration.reliabilityBins", 5, 2, 10, "count", "Reliability bin count");
        addBoolean(map, "predictive.enabled", false, "Enable M6.3e predictive warnings");
        addDouble(map, "predictive.minProbability01", 0.35, 0, 1, "fraction", "Min predictive probability");
        addDouble(map, "predictive.minConfidence01", 0.35, 0, 1, "fraction", "Min predictive confidence");
        addDouble(map, "predictive.issueCooldownSeconds", 30, 0, 3600, "s", "Predictive issue cooldown");
        addDouble(map, "predictive.updateCooldownSeconds", 10, 0, 3600, "s", "Predictive update cooldown");
        addDouble(map, "predictive.warningDurationSeconds", 180, 10, 3600, "s", "Predictive warning duration");
        addDouble(map, "predictive.maxLeadSeconds", 1800, 30, 7200, "s", "Predictive max lead");
        addInt(map, "predictive.maxWarnings", 32, 1, 128, "count", "Max predictive warnings");
        // M6.3f opt-in grid-cell sync and chunk-aware climate domains.
        addBoolean(map, "gridsync.enabled", false, "Enable M6.3f bounded full grid-cell client sync");
        addInt(map, "gridsync.intervalTicks", 20, 10, 1200, "ticks", "Grid sync interval ticks");
        addDouble(map, "gridsync.rangeBlocks", 512, 64, 8192, "blocks", "Grid sync ROI range");
        addInt(map, "gridsync.maxColumns", 256, 1, 1024, "count", "Grid sync max columns");
        addInt(map, "gridsync.maxPayloadBytes", 32768, 1024, 65536, "bytes", "Grid sync payload cap");
        addBoolean(map, "gridsync.sparseEnabled", true, "Allow sparse grid payload encoding");
        addBoolean(map, "gridsync.deltaEnabled", true, "Allow delta grid sync updates");
        addBoolean(map, "domains.enabled", false, "Enable M6.3f chunk-aware multi-dimension climate domains");
        addInt(map, "domains.maxDomains", 8, 1, 64, "count", "Max loaded climate domains");
        addInt(map, "domains.maxActiveRegions", 16, 1, 128, "count", "Max active regions per domain");
        addDouble(map, "domains.blendDistanceMeters", 256, 0, 4096, "m", "Bounded climate-domain blending distance");
        addInt(map, "domains.maxChunkSamplesPerStep", 64, 1, 1024, "count", "Bounded chunk-aware sampling budget");
        REGISTRY = Collections.unmodifiableMap(map);
    }

    private WeatherAppKnobOverrides() {}

    private static void addDouble(Map<String, Knob> map, String key, double defaultValue, double min, double max,
        String unit, String description) {
        map.put(
            key,
            new Knob(
                key,
                Kind.DOUBLE,
                formatDouble(defaultValue),
                min,
                max,
                null,
                unit,
                "[" + formatDouble(min) + ", " + formatDouble(max) + "]",
                description));
    }

    private static void addInt(Map<String, Knob> map, String key, int defaultValue, int min, int max, String unit,
        String description) {
        map.put(
            key,
            new Knob(
                key,
                Kind.INT,
                Integer.toString(defaultValue),
                min,
                max,
                null,
                unit,
                "[" + min + ", " + max + "]",
                description));
    }

    private static void addBoolean(Map<String, Knob> map, String key, boolean defaultValue, String description) {
        map.put(
            key,
            new Knob(
                key,
                Kind.BOOLEAN,
                Boolean.toString(defaultValue),
                0.0D,
                0.0D,
                null,
                "bool",
                "true|false",
                description));
    }

    private static void addEnum(Map<String, Knob> map, String key, String defaultValue, String canonicalDefault,
        String[] values, String unit, String description) {
        List<String> list = new ArrayList<String>();
        for (String value : values) list.add(value);
        map.put(
            key,
            new Knob(
                key,
                Kind.ENUM,
                canonicalDefault == null ? defaultValue : canonicalDefault,
                0.0D,
                0.0D,
                list,
                unit,
                join(list, "|"),
                description));
    }

    /** All supported knobs in deterministic insertion order. */
    public static Map<String, Knob> knobs() {
        return REGISTRY;
    }

    public static boolean isKnownKey(String key) {
        return key != null && REGISTRY.containsKey(key);
    }

    public static Knob knob(String key) {
        if (key == null) throw new IllegalArgumentException("Override key must not be null");
        Knob knob = REGISTRY.get(key);
        if (knob == null) {
            throw new IllegalArgumentException("Unknown override key '" + key + "'");
        }
        return knob;
    }

    /** Validates and canonicalizes one raw key/value pair. */
    public static String validateAndCanonicalize(String key, String rawValue) {
        return knob(key).canonicalize(rawValue);
    }

    /** Stable plain decimal formatting used for effective config rows and override canonicalization. */
    public static String formatDouble(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return "n/a";
        double normalized = value == 0.0D ? 0.0D : value;
        BigDecimal decimal = BigDecimal.valueOf(normalized)
            .stripTrailingZeros();
        if (decimal.signum() == 0) return "0";
        return decimal.toPlainString();
    }

    static String join(List<String> values, String separator) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) out.append(separator);
            out.append(values.get(i));
        }
        return out.toString();
    }

    static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT);
    }
}
