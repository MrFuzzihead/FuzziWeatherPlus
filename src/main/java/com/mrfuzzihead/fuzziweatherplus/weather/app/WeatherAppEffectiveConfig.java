package com.mrfuzzihead.fuzziweatherplus.weather.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.JetStreamConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticDynamicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.TemperatureUnit;
import com.mrfuzzihead.fuzziweatherplus.climate.domain.ClimateDomainConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ConservationConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSyncConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.TerrainConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecastConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormClimatologyConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormFidelityConfig;

/**
 * Effective app configuration with deterministic provenance rows.
 *
 * <p>
 * Precedence is {@code default -> preset -> CLI override}. Every row records the key, canonical effective value,
 * registry default, preset value, winning source ({@code default}, {@code preset} or {@code override}), unit, range
 * and description. Rows keep registry insertion order so output is byte-stable.
 * </p>
 */
public final class WeatherAppEffectiveConfig {

    /** One effective-config row. */
    public static final class Row {

        private final String key;
        private final String effectiveValue;
        private final String defaultValue;
        private final String presetValue;
        private final String source;
        private final String unit;
        private final String range;
        private final String description;

        Row(String key, String effectiveValue, String defaultValue, String presetValue, String source, String unit,
            String range, String description) {
            this.key = key;
            this.effectiveValue = effectiveValue;
            this.defaultValue = defaultValue;
            this.presetValue = presetValue;
            this.source = source;
            this.unit = unit;
            this.range = range;
            this.description = description;
        }

        public String key() {
            return key;
        }

        public String effectiveValue() {
            return effectiveValue;
        }

        public String defaultValue() {
            return defaultValue;
        }

        public String presetValue() {
            return presetValue;
        }

        public String source() {
            return source;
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
    }

    private final WeatherAppPreset preset;
    private final List<Row> rows;
    private final Map<String, String> effectiveValues;
    private final JetStreamConfig jetConfig;
    private final SimulationConfig simulationConfig;
    private final ClimateConfig climateConfig;
    private final ClimateMode climateMode;
    private final AtmosphereGridConfig gridConfig;
    private final BoundaryLayerConfig boundaryConfig;
    private final SurfaceConfig surfaceConfig;
    private final TerrainConfig terrainConfig;
    private final MicrophysicsConfig microphysicsConfig;
    private final HazardConfig hazardConfig;
    private final WarningConfig warningConfig;
    private final VerificationConfig verificationConfig;
    private final EnsembleForecastConfig ensembleForecastConfig;
    private final AssimilationConfig assimilationConfig;
    private final ReturnPeriodConfig returnPeriodConfig;
    private final PredictiveWarningConfig predictiveWarningConfig;
    private final LightningConfig lightningConfig;
    private final SynopticDynamicsConfig synopticDynamicsConfig;
    private final ConservationConfig conservationConfig;
    private final ResolvedConvectionConfig resolvedConvectionConfig;
    private final StormFidelityConfig stormFidelityConfig;
    private final StormClimatologyConfig stormClimatologyConfig;
    private final ClimateRegimeConfig climateRegimeConfig;
    private final OceanMemoryConfig oceanMemoryConfig;
    private final HydrologyConfig hydrologyConfig;
    private final GridSyncConfig gridSyncConfig;
    private final ClimateDomainConfig climateDomainConfig;
    private final double sourceNormalizedTemperature;
    private final double sourceRelativeHumidity;
    private final double sourceElevationMeters;
    private final double initialMoisture;
    private final double moistureFrontGain;
    private final boolean seedSynoptic;

    public WeatherAppEffectiveConfig(WeatherAppPreset preset, Map<String, String> overrides) {
        if (preset == null) throw new IllegalArgumentException("preset must not be null");
        this.preset = preset;

        Map<String, String> canonicalOverrides = new LinkedHashMap<String, String>();
        if (overrides != null) {
            for (Map.Entry<String, String> entry : overrides.entrySet()) {
                if (entry.getKey() == null) throw new IllegalArgumentException("Override key must not be null");
                canonicalOverrides.put(
                    entry.getKey(),
                    WeatherAppKnobOverrides.validateAndCanonicalize(entry.getKey(), entry.getValue()));
            }
        }

        JetStreamConfig baseJet = preset.jetConfig();
        SimulationConfig baseSimulation = preset.simulationConfig();
        ClimateConfig baseClimate = preset.climateConfig();

        List<Row> rowList = new ArrayList<Row>();
        Map<String, String> values = new LinkedHashMap<String, String>();
        for (Map.Entry<String, WeatherAppKnobOverrides.Knob> entry : WeatherAppKnobOverrides.knobs()
            .entrySet()) {
            WeatherAppKnobOverrides.Knob knob = entry.getValue();
            String key = knob.key();
            String defaultValue = knob.defaultValue();
            String presetValue = extractPresetValue(key, preset, baseJet, baseSimulation, baseClimate);
            boolean overridden = canonicalOverrides.containsKey(key);
            String effective = overridden ? canonicalOverrides.get(key) : presetValue;
            String source = overridden ? "override" : (presetValue.equals(defaultValue) ? "default" : "preset");
            values.put(key, effective);
            rowList.add(
                new Row(
                    key,
                    effective,
                    defaultValue,
                    presetValue,
                    source,
                    knob.unit(),
                    knob.range(),
                    knob.description()));
        }
        this.rows = Collections.unmodifiableList(rowList);
        this.effectiveValues = Collections.unmodifiableMap(values);
        if (d(values, "surface.sensibleFraction") + d(values, "surface.latentFraction") > 1.0D + 1.0E-9D) {
            throw new IllegalArgumentException("surface.latentFraction + surface.sensibleFraction must be <= 1");
        }

        try {
            this.jetConfig = JetStreamConfig.builder()
                .axisOffsetMeters(d(values, "jet.axisOffsetMeters"))
                .directionDegrees(d(values, "jet.directionDegrees"))
                .peakSpeedMps(d(values, "jet.peakSpeedMps"))
                .widthMeters(d(values, "jet.widthMeters"))
                .wavelengthMeters(d(values, "jet.wavelengthMeters"))
                .waveAmplitude(d(values, "jet.waveAmplitude"))
                .phaseSpeedMps(d(values, "jet.phaseSpeedMps"))
                .meanderAmplitudeMeters(d(values, "jet.meanderAmplitudeMeters"))
                .meanderWavelengthMeters(d(values, "jet.meanderWavelengthMeters"))
                .phaseOffsetRadians(d(values, "jet.phaseOffsetRadians"))
                .lowPressureCoupling(d(values, "jet.lowPressureCoupling"))
                .lowPressureScaleHpa(d(values, "jet.lowPressureScaleHpa"))
                .seasonalAmplitude(d(values, "jet.seasonalAmplitude"))
                .intensityScale(d(values, "jet.intensityScale"))
                .southernHemisphere(b(values, "jet.southernHemisphere"))
                .verticalCoupling(d(values, "jet.verticalCoupling"))
                .coreHeightMeters(d(values, "jet.coreHeightMeters"))
                .halfWidthMeters(d(values, "jet.halfWidthMeters"))
                .frontLiftCoupling(d(values, "jet.frontLiftCoupling"))
                .maxSpeedMps(d(values, "jet.maxSpeedMps"))
                .crossFlowFraction(d(values, "jet.crossFlowFraction"))
                .build();

            this.simulationConfig = SimulationConfig.builder()
                .maxStorms(i(values, "storm.maxStorms"))
                .autoSpawn(b(values, "storm.autoSpawn"))
                .spawnIntervalSeconds(d(values, "storm.spawnIntervalSeconds"))
                .initialSpawnDelaySeconds(d(values, "storm.initialSpawnDelaySeconds"))
                .spawnRadiusBlocks(d(values, "storm.spawnRadiusBlocks"))
                .spawnSeparationFactor(d(values, "storm.spawnSeparationFactor"))
                .maxStepSeconds(d(values, "storm.maxStepSeconds"))
                .motionScale(d(values, "storm.motionScale"))
                .maxMotionBlocksPerSecond(d(values, "storm.maxMotionBlocksPerSecond"))
                .moistureRelaxationSeconds(d(values, "storm.moistureRelaxationSeconds"))
                .moistureConsumptionFactor(d(values, "storm.moistureConsumptionFactor"))
                .coreFraction(d(values, "storm.coreFraction"))
                .mergeContactFraction(d(values, "storm.mergeContactFraction"))
                .simulationRadiusBlocks(d(values, "storm.simulationRadiusBlocks"))
                .despawnRadiusBlocks(d(values, "storm.despawnRadiusBlocks"))
                .offscreenDespawnSeconds(d(values, "storm.offscreenDespawnSeconds"))
                .supercellDynamicsEnabled(b(values, "storm.supercellDynamicsEnabled"))
                .kinematicsRefreshSeconds(d(values, "storm.kinematicsRefreshSeconds"))
                .bunkersDeviationMps(d(values, "storm.bunkersDeviationMps"))
                .maxMesocycloneRadiusMeters(d(values, "storm.maxMesocycloneRadiusMeters"))
                .maxSplitGeneration(i(values, "storm.maxSplitGeneration"))
                .splitCooldownSeconds(d(values, "storm.splitCooldownSeconds"))
                .maxSplitsPerStorm(i(values, "storm.maxSplitsPerStorm"))
                .splitSeparationMarginBlocks(d(values, "storm.splitSeparationMarginBlocks"))
                .tornadoesEnabled(b(values, "tornado.tornadoesEnabled"))
                .tornadoGenesisForcingThreshold(d(values, "tornado.tornadoGenesisForcingThreshold"))
                .tornadoMaintainForcingThreshold(d(values, "tornado.tornadoMaintainForcingThreshold"))
                .tornadoDecayForcingThreshold(d(values, "tornado.tornadoDecayForcingThreshold"))
                .tornadoGenesisDwellSeconds(d(values, "tornado.tornadoGenesisDwellSeconds"))
                .tornadoGenesisCooldownSeconds(d(values, "tornado.tornadoGenesisCooldownSeconds"))
                .tornadoMinSrh0to1(d(values, "tornado.tornadoMinSrh0to1"))
                .tornadoMinBulkShearMps(d(values, "tornado.tornadoMinBulkShearMps"))
                .tornadoMinRotation(d(values, "tornado.tornadoMinRotation"))
                .tornadoMinRfd(d(values, "tornado.tornadoMinRfd"))
                .tornadoMinMoisture(d(values, "tornado.tornadoMinMoisture"))
                .tornadoMaxActivePerSupercell(i(values, "tornado.tornadoMaxActivePerSupercell"))
                .tornadoMaxPerStorm(i(values, "tornado.tornadoMaxPerStorm"))
                .tornadoMaxLifetimeSeconds(d(values, "tornado.tornadoMaxLifetimeSeconds"))
                .tornadoMaxRadiusMeters(d(values, "tornado.tornadoMaxRadiusMeters"))
                .tornadoMaxSpeedBlocksPerSecond(d(values, "tornado.tornadoMaxSpeedBlocksPerSecond"))
                .build();

            this.climateConfig = new ClimateConfig(
                d(values, "weather.minTemperatureCelsius"),
                d(values, "weather.maxTemperatureCelsius"),
                d(values, "weather.referenceElevationMeters"),
                d(values, "weather.lapseRate"),
                d(values, "weather.diurnalAmplitudeCelsius"),
                d(values, "weather.seasonAmplitudeCelsius"),
                d(values, "weather.daysPerSeason"),
                TemperatureUnit.valueOf(s(values, "weather.temperatureUnit")),
                d(values, "weather.seaLevelPressureHpa"),
                d(values, "weather.seasonHumidityAmplitude"),
                b(values, "weather.southernHemisphere"));
            this.climateMode = ClimateMode.valueOf(s(values, "weather.mode"));
            this.sourceNormalizedTemperature = d(values, "weather.sourceNormalizedTemperature");
            this.sourceRelativeHumidity = d(values, "weather.sourceRelativeHumidity");
            this.sourceElevationMeters = d(values, "weather.sourceElevationMeters");
            this.initialMoisture = d(values, "weather.initialMoisture");
            this.moistureFrontGain = d(values, "weather.moistureFrontGain");
            this.seedSynoptic = b(values, "weather.seedSynoptic");

            double pblMin = d(values, "boundary.pblMinMeters");
            double pblMax = d(values, "boundary.pblMaxMeters");
            if (pblMax < pblMin) {
                throw new IllegalArgumentException(
                    "boundary.pblMaxMeters (" + WeatherAppKnobOverrides.formatDouble(pblMax)
                        + ") must be at least boundary.pblMinMeters ("
                        + WeatherAppKnobOverrides.formatDouble(pblMin)
                        + ")");
            }
            this.boundaryConfig = BoundaryLayerConfig.builder()
                .pblMinMeters(pblMin)
                .pblMaxMeters(pblMax)
                .heatingCPerHour(d(values, "boundary.heatingCPerHour"))
                .coolingCPerHour(d(values, "boundary.coolingCPerHour"))
                .moistureFluxPerHour(d(values, "boundary.moistureFluxPerHour"))
                .frictionPerHour(d(values, "boundary.frictionPerHour"))
                .mixingPerHour(d(values, "boundary.mixingPerHour"))
                .cinScaleJPerKg(d(values, "boundary.cinScaleJPerKg"))
                .pblSuppressionWeight(d(values, "boundary.pblSuppressionWeight"))
                .minInitiationFactor(d(values, "boundary.minInitiationFactor"))
                .build();
            this.surfaceConfig = SurfaceConfig.builder()
                .enabled(b(values, "surface.enabled"))
                .latitudeDegrees(d(values, "surface.latitudeDegrees"))
                .axialTiltDegrees(d(values, "surface.axialTiltDegrees"))
                .solarConstantWm2(d(values, "surface.solarConstantWm2"))
                .clearSkyTransmissivity(d(values, "surface.clearSkyTransmissivity"))
                .cloudShadingFraction(d(values, "surface.cloudShadingFraction"))
                .cloudLongwaveReduction(d(values, "surface.cloudLongwaveReduction"))
                .longwaveCoolingWm2(d(values, "surface.longwaveCoolingWm2"))
                .thermalResponseCPerHourPerWm2(d(values, "surface.thermalResponseCPerHourPerWm2"))
                .landHeatCapacityFactor(d(values, "surface.landHeatCapacityFactor"))
                .waterHeatCapacityFactor(d(values, "surface.waterHeatCapacityFactor"))
                .iceHeatCapacityFactor(d(values, "surface.iceHeatCapacityFactor"))
                .sensibleFraction(d(values, "surface.sensibleFraction"))
                .latentFraction(d(values, "surface.latentFraction"))
                .snowAlbedoMax(d(values, "surface.snowAlbedoMax"))
                .snowFullDepthMeters(d(values, "surface.snowFullDepthMeters"))
                .snowGainMetersPerSecond(d(values, "surface.snowGainMetersPerSecond"))
                .snowMeltMetersPerSecond(d(values, "surface.snowMeltMetersPerSecond"))
                .snowMeltTempScaleC(d(values, "surface.snowMeltTempScaleC"))
                .moistureGainPerSecond(d(values, "surface.moistureGainPerSecond"))
                .evapotranspirationRatePerHour(d(values, "surface.evapotranspirationRatePerHour"))
                .runoffRatePerHour(d(values, "surface.runoffRatePerHour"))
                .rootZoneExchangePerHour(d(values, "surface.rootZoneExchangePerHour"))
                .windBreezeGainMpsPerK(d(values, "surface.windBreezeGainMpsPerK"))
                .fieldCapacity01(d(values, "surface.fieldCapacity01"))
                .freezeMoisturePerHour(d(values, "surface.freezeMoisturePerHour"))
                .build();
            this.terrainConfig = TerrainConfig.builder()
                .enabled(b(values, "terrain.enabled"))
                .orographicLiftGain(d(values, "terrain.orographicLiftGain"))
                .orographicCloudGain(d(values, "terrain.orographicCloudGain"))
                .rainShadowDryingGain(d(values, "terrain.rainShadowDryingGain"))
                .blockingStrength(d(values, "terrain.blockingStrength"))
                .terrainSteeringWeight(d(values, "terrain.terrainSteeringWeight"))
                .elevationLapseKPerMeter(d(values, "terrain.elevationLapseKPerMeter"))
                .maxElevationMeters(d(values, "terrain.maxElevationMeters"))
                .orographicWindScaleMps(d(values, "terrain.orographicWindScaleMps"))
                .build();
            this.gridConfig = AtmosphereGridConfig.builder()
                .enabled(b(values, "grid.enabled"))
                .widthCells(i(values, "grid.widthCells"))
                .heightCells(i(values, "grid.heightCells"))
                .cellSizeMeters(d(values, "grid.cellSizeMeters"))
                .updateIntervalSeconds(d(values, "grid.updateIntervalSeconds"))
                .maxAdvectionSubsteps(i(values, "grid.maxAdvectionSubsteps"))
                .maxWindMps(d(values, "grid.maxWindMps"))
                .maxVerticalMps(d(values, "grid.maxVerticalMps"))
                .maxPressurePerturbHpa(d(values, "grid.maxPressurePerturbHpa"))
                .recoverySeconds(d(values, "grid.recoverySeconds"))
                .cloudDecaySeconds(d(values, "grid.cloudDecaySeconds"))
                .moistureRelaxSeconds(d(values, "grid.moistureRelaxSeconds"))
                .diffusionM2PerSec(d(values, "grid.diffusionM2PerSec"))
                .frontogenesisGain(d(values, "grid.frontogenesisGain"))
                .frontogenesisMaxCPerUpdate(d(values, "grid.frontogenesisMaxCPerUpdate"))
                .frontLiftGain(d(values, "grid.frontLiftGain"))
                .jetLiftGain(d(values, "grid.jetLiftGain"))
                .jetVerticalMps(d(values, "grid.jetVerticalMps"))
                .thermalWindCoupling(d(values, "grid.thermalWindCoupling"))
                .pressureSteering(d(values, "grid.pressureSteering"))
                .pressureSteerMaxMps(d(values, "grid.pressureSteerMaxMps"))
                .stormCoolingCPerSec(d(values, "grid.stormCoolingCPerSec"))
                .stormDowndraftMps(d(values, "grid.stormDowndraftMps"))
                .stormEvapFraction(d(values, "grid.stormEvapFraction"))
                .stormColdPoolRelaxSeconds(d(values, "grid.stormColdPoolRelaxSeconds"))
                .stormFeedbackRadiusFactor(d(values, "grid.stormFeedbackRadiusFactor"))
                .stormFeedbackMax(i(values, "grid.stormFeedbackMax"))
                .build();
            this.microphysicsConfig = MicrophysicsConfig.builder()
                .enabled(b(values, "microphysics.enabled"))
                .autoconversionPerSecond(d(values, "microphysics.autoconversionPerSecond"))
                .autoconversionThreshold(d(values, "microphysics.autoconversionThreshold"))
                .accretionPerSecond(d(values, "microphysics.accretionPerSecond"))
                .meltingPerSecond(d(values, "microphysics.meltingPerSecond"))
                .freezingPerSecond(d(values, "microphysics.freezingPerSecond"))
                .rimingPerSecond(d(values, "microphysics.rimingPerSecond"))
                .graupelFraction(d(values, "microphysics.graupelFraction"))
                .coldPhaseRangeC(d(values, "microphysics.coldPhaseRangeC"))
                .fallSpeedRainMps(d(values, "microphysics.fallSpeedRainMps"))
                .fallSpeedSnowMps(d(values, "microphysics.fallSpeedSnowMps"))
                .fallSpeedGraupelMps(d(values, "microphysics.fallSpeedGraupelMps"))
                .evaporationPerSecond(d(values, "microphysics.evaporationPerSecond"))
                .evaporationRhThreshold(d(values, "microphysics.evaporationRhThreshold"))
                .evaporationCoolingCPerFraction(d(values, "microphysics.evaporationCoolingCPerFraction"))
                .evaporationMoisteningGain(d(values, "microphysics.evaporationMoisteningGain"))
                .meltingTempScaleC(d(values, "microphysics.meltingTempScaleC"))
                .freezingLevelC(d(values, "microphysics.freezingLevelC"))
                .snowLevelOffsetMeters(d(values, "microphysics.snowLevelOffsetMeters"))
                .reflectivityRainCoeff(d(values, "microphysics.reflectivityRainCoeff"))
                .reflectivitySnowCoeff(d(values, "microphysics.reflectivitySnowCoeff"))
                .reflectivityGraupelCoeff(d(values, "microphysics.reflectivityGraupelCoeff"))
                .maxReflectivityDbz(d(values, "microphysics.maxReflectivityDbz"))
                .maxHydrometeor01(d(values, "microphysics.maxHydrometeor01"))
                .stormSeedFractionPerSecond(d(values, "microphysics.stormSeedFractionPerSecond"))
                .precipitationEfficiencyCloudScale(d(values, "microphysics.precipitationEfficiencyCloudScale"))
                .fidelityEnabled(b(values, "microphysics.fidelityEnabled"))
                .maxHailDiameterMm(d(values, "microphysics.maxHailDiameterMm"))
                .hailSizeGain(d(values, "microphysics.hailSizeGain"))
                .massNumberCoupling(d(values, "microphysics.massNumberCoupling"))
                .precipitationEfficiencyUpdraftGain(d(values, "microphysics.precipitationEfficiencyUpdraftGain"))
                .precipitationEfficiencyDowndraftPenalty(
                    d(values, "microphysics.precipitationEfficiencyDowndraftPenalty"))
                .precipitationEfficiencyHumidityWeight(d(values, "microphysics.precipitationEfficiencyHumidityWeight"))
                .anvilDetrainmentGain(d(values, "microphysics.anvilDetrainmentGain"))
                .outflowDetrainmentGain(d(values, "microphysics.outflowDetrainmentGain"))
                .graupelHailSeedingGain(d(values, "microphysics.graupelHailSeedingGain"))
                .coldPoolDowndraftFeedbackGain(d(values, "microphysics.coldPoolDowndraftFeedbackGain"))
                .build();
            this.hazardConfig = HazardConfig.builder()
                .enabled(b(values, "hazard.enabled"))
                .maxHazards(i(values, "hazard.maxHazards"))
                .tornadoDurationSeconds(d(values, "hazard.tornadoDurationSeconds"))
                .downburstDurationSeconds(d(values, "hazard.downburstDurationSeconds"))
                .hailDurationSeconds(d(values, "hazard.hailDurationSeconds"))
                .floodDurationSeconds(d(values, "hazard.floodDurationSeconds"))
                .lightningDurationSeconds(d(values, "hazard.lightningDurationSeconds"))
                .downburstMinDowndraft01(d(values, "hazard.downburstMinDowndraft01"))
                .downburstMinWindMps(d(values, "hazard.downburstMinWindMps"))
                .downburstLengthFactor(d(values, "hazard.downburstLengthFactor"))
                .downburstWidthFactor(d(values, "hazard.downburstWidthFactor"))
                .hailMinIntensity01(d(values, "hazard.hailMinIntensity01"))
                .hailLengthFactor(d(values, "hazard.hailLengthFactor"))
                .hailWidthFactor(d(values, "hazard.hailWidthFactor"))
                .floodMinRainRate01(d(values, "hazard.floodMinRainRate01"))
                .floodRadiusFactor(d(values, "hazard.floodRadiusFactor"))
                .lightningRadiusMeters(d(values, "hazard.lightningRadiusMeters"))
                .tornadoRadiusScale(d(values, "hazard.tornadoRadiusScale"))
                .tornadoMinPeakWindMps(d(values, "hazard.tornadoMinPeakWindMps"))
                .maxRadiusMeters(d(values, "hazard.maxRadiusMeters"))
                .maxLengthMeters(d(values, "hazard.maxLengthMeters"))
                .build();
            this.warningConfig = WarningConfig.builder()
                .enabled(b(values, "warning.enabled"))
                .maxWarnings(i(values, "warning.maxWarnings"))
                .issueCooldownSeconds(d(values, "warning.issueCooldownSeconds"))
                .updateCooldownSeconds(d(values, "warning.updateCooldownSeconds"))
                .warningDurationSeconds(d(values, "warning.warningDurationSeconds"))
                .minIntensity01(d(values, "warning.minIntensity01"))
                .minConfidence01(d(values, "warning.minConfidence01"))
                .polygonPaddingMeters(d(values, "warning.polygonPaddingMeters"))
                .baseConfidence(d(values, "warning.baseConfidence"))
                .intensityConfidenceWeight(d(values, "warning.intensityConfidenceWeight"))
                .severityConfidenceWeight(d(values, "warning.severityConfidenceWeight"))
                .build();
            this.verificationConfig = VerificationConfig.builder()
                .enabled(b(values, "verification.enabled"))
                .forecastRecordIntervalSeconds(d(values, "verification.forecastRecordIntervalSeconds"))
                .maxForecastRecords(i(values, "verification.maxForecastRecords"))
                .maxWarningRecords(i(values, "verification.maxWarningRecords"))
                .arrivalToleranceSeconds(d(values, "verification.arrivalToleranceSeconds"))
                .etaToleranceSeconds(d(values, "verification.etaToleranceSeconds"))
                .rangeToleranceMeters(d(values, "verification.rangeToleranceMeters"))
                .uncertaintyHeadingSpreadDegrees(d(values, "verification.uncertaintyHeadingSpreadDegrees"))
                .uncertaintySpeedFraction(d(values, "verification.uncertaintySpeedFraction"))
                .uncertaintyLateralMeters(d(values, "verification.uncertaintyLateralMeters"))
                .uncertaintyRadiusFraction(d(values, "verification.uncertaintyRadiusFraction"))
                .maxUncertaintyMeters(d(values, "verification.maxUncertaintyMeters"))
                .build();
            this.lightningConfig = LightningConfig.builder()
                .enabled(b(values, "lightning.enabled"))
                .chargeBuildRate(d(values, "lightning.chargeBuildRate"))
                .chargeDecayRate(d(values, "lightning.chargeDecayRate"))
                .onsetCharge01(d(values, "lightning.onsetCharge01"))
                .shutdownCharge01(d(values, "lightning.shutdownCharge01"))
                .minIntensity01(d(values, "lightning.minIntensity01"))
                .minMoisture01(d(values, "lightning.minMoisture01"))
                .updraftWeight(d(values, "lightning.updraftWeight"))
                .iceWeight(d(values, "lightning.iceWeight"))
                .instabilityWeight(d(values, "lightning.instabilityWeight"))
                .icChance(d(values, "lightning.icChance"))
                .ccChance(d(values, "lightning.ccChance"))
                .cgChance(d(values, "lightning.cgChance"))
                .minFlashIntervalSeconds(d(values, "lightning.minFlashIntervalSeconds"))
                .maxFlashIntervalSeconds(d(values, "lightning.maxFlashIntervalSeconds"))
                .groundStrikeRadiusFraction(d(values, "lightning.groundStrikeRadiusFraction"))
                .cloudStrikeSpreadFactor(d(values, "lightning.cloudStrikeSpreadFactor"))
                .leaderSegments(i(values, "lightning.leaderSegments"))
                .maxBranches(i(values, "lightning.maxBranches"))
                .branchLengthFraction(d(values, "lightning.branchLengthFraction"))
                .maxResidentStrikes(i(values, "lightning.maxResidentStrikes"))
                .build();
            this.synopticDynamicsConfig = SynopticDynamicsConfig.builder()
                .enabled(b(values, "synoptic.enabled"))
                .pressureTendencyHpaPerSecond(d(values, "synoptic.pressureTendencyHpaPerSecond"))
                .maxPressureChangeHpaPerStep(d(values, "synoptic.maxPressureChangeHpaPerStep"))
                .maxPeakDeltaMagnitudeHpa(d(values, "synoptic.maxPeakDeltaMagnitudeHpa"))
                .thermalWindCoupling(d(values, "synoptic.thermalWindCoupling"))
                .maxThermalWindMps(d(values, "synoptic.maxThermalWindMps"))
                .frontogenesisGainPerSecond(d(values, "synoptic.frontogenesisGainPerSecond"))
                .cycloneGrowthGainPerSecond(d(values, "synoptic.cycloneGrowthGainPerSecond"))
                .cycloneDecayGainPerSecond(d(values, "synoptic.cycloneDecayGainPerSecond"))
                .occlusionGainPerSecond(d(values, "synoptic.occlusionGainPerSecond"))
                .occlusionThreshold01(d(values, "synoptic.occlusionThreshold01"))
                .occludedDecayGainPerSecond(d(values, "synoptic.occludedDecayGainPerSecond"))
                .dissipationRatePerSecond(d(values, "synoptic.dissipationRatePerSecond"))
                .airMassExchangeGainPerSecond(d(values, "synoptic.airMassExchangeGainPerSecond"))
                .maxAirMassTemperatureOffsetC(d(values, "synoptic.maxAirMassTemperatureOffsetC"))
                .maxAirMassHumidityOffset01(d(values, "synoptic.maxAirMassHumidityOffset01"))
                .maxAirMassPressureOffsetHpa(d(values, "synoptic.maxAirMassPressureOffsetHpa"))
                .jetCouplingGain(d(values, "synoptic.jetCouplingGain"))
                .initialLowStrength01(d(values, "synoptic.initialLowStrength01"))
                .initialHighStrength01(d(values, "synoptic.initialHighStrength01"))
                .build();
            this.conservationConfig = ConservationConfig.builder()
                .enabled(b(values, "conservation.enabled"))
                .minNormalizedDensity(d(values, "conservation.minNormalizedDensity"))
                .maxNormalizedDensity(d(values, "conservation.maxNormalizedDensity"))
                .closureTolerance(d(values, "conservation.closureTolerance"))
                .dissipationTolerance(d(values, "conservation.dissipationTolerance"))
                .build();
            this.resolvedConvectionConfig = ResolvedConvectionConfig.builder()
                .enabled(b(values, "resolved.enabled"))
                .minCapeJPerKg(d(values, "resolved.minCapeJPerKg"))
                .maxCinJPerKg(d(values, "resolved.maxCinJPerKg"))
                .minConvergence01(d(values, "resolved.minConvergence01"))
                .minMoistureFluxConvergence01(d(values, "resolved.minMoistureFluxConvergence01"))
                .minMoisture01(d(values, "resolved.minMoisture01"))
                .minLift01(d(values, "resolved.minLift01"))
                .minScore01(d(values, "resolved.minScore01"))
                .evaluationIntervalSeconds(d(values, "resolved.evaluationIntervalSeconds"))
                .maxCandidatesPerEvaluation(i(values, "resolved.maxCandidatesPerEvaluation"))
                .maxTriggersPerStep(i(values, "resolved.maxTriggersPerStep"))
                .cooldownSeconds(d(values, "resolved.cooldownSeconds"))
                .consumeMoisture01(d(values, "resolved.consumeMoisture01"))
                .consumeEnergyC(d(values, "resolved.consumeEnergyC"))
                .build();
            this.stormFidelityConfig = StormFidelityConfig.builder()
                .enabled(b(values, "fidelity.enabled"))
                .lpMoistureMax01(d(values, "fidelity.lpMoistureMax01"))
                .hpMoistureMin01(d(values, "fidelity.hpMoistureMin01"))
                .anvilGain(d(values, "fidelity.anvilGain"))
                .outflowGain(d(values, "fidelity.outflowGain"))
                .coldPoolUpdraftCouplingGain(d(values, "fidelity.coldPoolUpdraftCouplingGain"))
                .mcsBowOrganizationGain(d(values, "fidelity.mcsBowOrganizationGain"))
                .hailSizeGain(d(values, "fidelity.hailSizeGain"))
                .maxHailDiameterMm(d(values, "fidelity.maxHailDiameterMm"))
                .lpPrecipitationEfficiencyFactor(d(values, "fidelity.lpPrecipitationEfficiencyFactor"))
                .hpPrecipitationEfficiencyFactor(d(values, "fidelity.hpPrecipitationEfficiencyFactor"))
                .classicPrecipitationEfficiencyFactor(d(values, "fidelity.classicPrecipitationEfficiencyFactor"))
                .cyclicTornadogenesisEnabled(b(values, "fidelity.cyclicTornadogenesisEnabled"))
                .maxCyclesPerSupercell(i(values, "fidelity.maxCyclesPerSupercell"))
                .cyclicCooldownScale(d(values, "fidelity.cyclicCooldownScale"))
                .lpTornadoForcingScale(d(values, "fidelity.lpTornadoForcingScale"))
                .hpTornadoForcingScale(d(values, "fidelity.hpTornadoForcingScale"))
                .tornadoFunnelSegments(i(values, "fidelity.tornadoFunnelSegments"))
                .vortexTiltGain(d(values, "fidelity.vortexTiltGain"))
                .debrisCloudGain(d(values, "fidelity.debrisCloudGain"))
                .build();
            this.stormClimatologyConfig = StormClimatologyConfig.builder()
                .enabled(b(values, "climatology.enabled"))
                .seasonPeriodDays(d(values, "climatology.seasonPeriodDays"))
                .regimePeriodDays(d(values, "climatology.regimePeriodDays"))
                .baseSpawnIntervalSeconds(d(values, "climatology.baseSpawnIntervalSeconds"))
                .seasonalSpawnModulation(d(values, "climatology.seasonalSpawnModulation"))
                .regimeSpawnModulation(d(values, "climatology.regimeSpawnModulation"))
                .singleShare(d(values, "climatology.singleShare"))
                .multicellShare(d(values, "climatology.multicellShare"))
                .squallShare(d(values, "climatology.squallShare"))
                .bowShare(d(values, "climatology.bowShare"))
                .mcsShare(d(values, "climatology.mcsShare"))
                .supercellShare(d(values, "climatology.supercellShare"))
                .lpShare(d(values, "climatology.lpShare"))
                .hpShare(d(values, "climatology.hpShare"))
                .baseIntensity01(d(values, "climatology.baseIntensity01"))
                .seasonalIntensityModulation(d(values, "climatology.seasonalIntensityModulation"))
                .baseHailPropensity01(d(values, "climatology.baseHailPropensity01"))
                .baseTornadoPropensity01(d(values, "climatology.baseTornadoPropensity01"))
                .seasonalPropensityModulation(d(values, "climatology.seasonalPropensityModulation"))
                .regimePropensityModulation(d(values, "climatology.regimePropensityModulation"))
                .preferredMotionBearingDegrees(d(values, "climatology.preferredMotionBearingDegrees"))
                .preferredMotionSpeedMps(d(values, "climatology.preferredMotionSpeedMps"))
                .motionSpreadDegrees(d(values, "climatology.motionSpreadDegrees"))
                .build();
            this.climateRegimeConfig = ClimateRegimeConfig.builder()
                .enabled(b(values, "regimes.enabled"))
                .ensoPeriodDays(d(values, "regimes.ensoPeriodDays"))
                .naoPeriodDays(d(values, "regimes.naoPeriodDays"))
                .monsoonPeriodDays(d(values, "regimes.monsoonPeriodDays"))
                .blockingPeriodDays(d(values, "regimes.blockingPeriodDays"))
                .jetRegimePeriodDays(d(values, "regimes.jetRegimePeriodDays"))
                .stormTrackShiftPeriodDays(d(values, "regimes.stormTrackShiftPeriodDays"))
                .wetDrySpellPeriodDays(d(values, "regimes.wetDrySpellPeriodDays"))
                .ensoAmplitude(d(values, "regimes.ensoAmplitude"))
                .naoAmplitude(d(values, "regimes.naoAmplitude"))
                .monsoonAmplitude(d(values, "regimes.monsoonAmplitude"))
                .blockingAmplitude(d(values, "regimes.blockingAmplitude"))
                .jetRegimeAmplitude(d(values, "regimes.jetRegimeAmplitude"))
                .stormTrackShiftAmplitude(d(values, "regimes.stormTrackShiftAmplitude"))
                .wetDryMemoryAmplitude(d(values, "regimes.wetDryMemoryAmplitude"))
                .stormFrequencyModulation(d(values, "regimes.stormFrequencyModulation"))
                .temperatureAnomalyScaleC(d(values, "regimes.temperatureAnomalyScaleC"))
                .moistureAnomalyScale01(d(values, "regimes.moistureAnomalyScale01"))
                .regimeRelaxationSeconds(d(values, "regimes.regimeRelaxationSeconds"))
                .wetDryMemoryTauSeconds(d(values, "regimes.wetDryMemoryTauSeconds"))
                .maxSpellSeconds(d(values, "regimes.maxSpellSeconds"))
                .build();
            this.oceanMemoryConfig = OceanMemoryConfig.builder()
                .enabled(b(values, "ocean.enabled"))
                .mixedLayerDepthMeters(d(values, "ocean.mixedLayerDepthMeters"))
                .sstRelaxPerHour(d(values, "ocean.sstRelaxPerHour"))
                .maxSstAnomalyC(d(values, "ocean.maxSstAnomalyC"))
                .sstSeedAmplitudeC(d(values, "ocean.sstSeedAmplitudeC"))
                .heatTransportGain(d(values, "ocean.heatTransportGain"))
                .currentSpeedMps(d(values, "ocean.currentSpeedMps"))
                .maxCurrentMps(d(values, "ocean.maxCurrentMps"))
                .currentMeanderGain(d(values, "ocean.currentMeanderGain"))
                .currentPeriodDays(d(values, "ocean.currentPeriodDays"))
                .recyclingGain(d(values, "ocean.recyclingGain"))
                .recyclingDistanceMeters(d(values, "ocean.recyclingDistanceMeters"))
                .recyclingMoisturePerSecond(d(values, "ocean.recyclingMoisturePerSecond"))
                .maxRecycling01(d(values, "ocean.maxRecycling01"))
                .build();
            this.hydrologyConfig = HydrologyConfig.builder()
                .enabled(b(values, "hydrology.enabled"))
                .runoffFraction(d(values, "hydrology.runoffFraction"))
                .lateralTransportPerHour(d(values, "hydrology.lateralTransportPerHour"))
                .riverRoutingGain(d(values, "hydrology.riverRoutingGain"))
                .floodThreshold01(d(values, "hydrology.floodThreshold01"))
                .floodSpillPerHour(d(values, "hydrology.floodSpillPerHour"))
                .floodDrainPerHour(d(values, "hydrology.floodDrainPerHour"))
                .wetDryMemoryPerHour(d(values, "hydrology.wetDryMemoryPerHour"))
                .spellMemoryPerHour(d(values, "hydrology.spellMemoryPerHour"))
                .wetThreshold01(d(values, "hydrology.wetThreshold01"))
                .dryThreshold01(d(values, "hydrology.dryThreshold01"))
                .maxSpellSeconds(d(values, "hydrology.maxSpellSeconds"))
                .build();
            this.ensembleForecastConfig = EnsembleForecastConfig.builder()
                .enabled(b(values, "ensemble.enabled"))
                .memberCount(i(values, "ensemble.memberCount"))
                .horizonSeconds(d(values, "ensemble.horizonSeconds"))
                .perturbationScale01(d(values, "ensemble.perturbationScale01"))
                .speedPerturbationFraction(d(values, "ensemble.speedPerturbationFraction"))
                .radiusPerturbationFraction(d(values, "ensemble.radiusPerturbationFraction"))
                .headingSpreadDegrees(d(values, "ensemble.headingSpreadDegrees"))
                .spreadInflation(d(values, "ensemble.spreadInflation"))
                .maxSpreadMeters(d(values, "ensemble.maxSpreadMeters"))
                .covarianceRelaxPerSecond(d(values, "ensemble.covarianceRelaxPerSecond"))
                .hazardProbabilityThreshold01(d(values, "ensemble.hazardProbabilityThreshold01"))
                .forecastRecordIntervalSeconds(d(values, "ensemble.forecastRecordIntervalSeconds"))
                .build();
            this.assimilationConfig = AssimilationConfig.builder()
                .enabled(b(values, "assimilation.enabled"))
                .observationWeight(d(values, "assimilation.observationWeight"))
                .maxInnovationMeters(d(values, "assimilation.maxInnovationMeters"))
                .maxVelocityInnovationMps(d(values, "assimilation.maxVelocityInnovationMps"))
                .maxEnvironmentInnovation(d(values, "assimilation.maxEnvironmentInnovation"))
                .initialCovariance01(d(values, "assimilation.initialCovariance01"))
                .covarianceFloor01(d(values, "assimilation.covarianceFloor01"))
                .covarianceCeiling01(d(values, "assimilation.covarianceCeiling01"))
                .covarianceGrowthPerSecond(d(values, "assimilation.covarianceGrowthPerSecond"))
                .assimilationIntervalSeconds(d(values, "assimilation.assimilationIntervalSeconds"))
                .build();
            this.returnPeriodConfig = ReturnPeriodConfig.builder()
                .enabled(b(values, "calibration.enabled"))
                .minSamples(i(values, "calibration.minSamples"))
                .maxSamples(i(values, "calibration.maxSamples"))
                .minReturnPeriodYears(d(values, "calibration.minReturnPeriodYears"))
                .maxReturnPeriodYears(d(values, "calibration.maxReturnPeriodYears"))
                .calibrationRecordIntervalSeconds(d(values, "calibration.recordIntervalSeconds"))
                .reliabilityBins(i(values, "calibration.reliabilityBins"))
                .build();
            this.predictiveWarningConfig = PredictiveWarningConfig.builder()
                .enabled(b(values, "predictive.enabled"))
                .minProbability01(d(values, "predictive.minProbability01"))
                .minConfidence01(d(values, "predictive.minConfidence01"))
                .issueCooldownSeconds(d(values, "predictive.issueCooldownSeconds"))
                .updateCooldownSeconds(d(values, "predictive.updateCooldownSeconds"))
                .warningDurationSeconds(d(values, "predictive.warningDurationSeconds"))
                .maxLeadSeconds(d(values, "predictive.maxLeadSeconds"))
                .maxWarnings(i(values, "predictive.maxWarnings"))
                .build();
            this.gridSyncConfig = GridSyncConfig.builder()
                .enabled(b(values, "gridsync.enabled"))
                .intervalTicks(i(values, "gridsync.intervalTicks"))
                .rangeBlocks(d(values, "gridsync.rangeBlocks"))
                .maxColumns(i(values, "gridsync.maxColumns"))
                .maxPayloadBytes(i(values, "gridsync.maxPayloadBytes"))
                .sparseEnabled(b(values, "gridsync.sparseEnabled"))
                .deltaEnabled(b(values, "gridsync.deltaEnabled"))
                .build();
            this.climateDomainConfig = ClimateDomainConfig.builder()
                .enabled(b(values, "domains.enabled"))
                .maxDomains(i(values, "domains.maxDomains"))
                .maxActiveRegions(i(values, "domains.maxActiveRegions"))
                .blendDistanceMeters(d(values, "domains.blendDistanceMeters"))
                .maxChunkSamplesPerStep(i(values, "domains.maxChunkSamplesPerStep"))
                .build();
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException(
                "Invalid effective configuration for preset '" + preset.flagName() + "': " + error.getMessage(),
                error);
        }
    }

    public WeatherAppPreset preset() {
        return preset;
    }

    public List<Row> rows() {
        return rows;
    }

    public String effectiveValue(String key) {
        return effectiveValues.get(key);
    }

    public JetStreamConfig jetConfig() {
        return jetConfig;
    }

    public SimulationConfig simulationConfig() {
        return simulationConfig;
    }

    public ClimateConfig climateConfig() {
        return climateConfig;
    }

    public ClimateMode climateMode() {
        return climateMode;
    }

    public AtmosphereGridConfig gridConfig() {
        return gridConfig;
    }

    public BoundaryLayerConfig boundaryConfig() {
        return boundaryConfig;
    }

    public SurfaceConfig surfaceConfig() {
        return surfaceConfig;
    }

    public TerrainConfig terrainConfig() {
        return terrainConfig;
    }

    public MicrophysicsConfig microphysicsConfig() {
        return microphysicsConfig;
    }

    public HazardConfig hazardConfig() {
        return hazardConfig;
    }

    public WarningConfig warningConfig() {
        return warningConfig;
    }

    public VerificationConfig verificationConfig() {
        return verificationConfig;
    }

    public EnsembleForecastConfig ensembleForecastConfig() {
        return ensembleForecastConfig;
    }

    public AssimilationConfig assimilationConfig() {
        return assimilationConfig;
    }

    public ReturnPeriodConfig returnPeriodConfig() {
        return returnPeriodConfig;
    }

    public PredictiveWarningConfig predictiveWarningConfig() {
        return predictiveWarningConfig;
    }

    public GridSyncConfig gridSyncConfig() {
        return gridSyncConfig;
    }

    public ClimateDomainConfig climateDomainConfig() {
        return climateDomainConfig;
    }

    public LightningConfig lightningConfig() {
        return lightningConfig;
    }

    public SynopticDynamicsConfig synopticDynamicsConfig() {
        return synopticDynamicsConfig;
    }

    public ConservationConfig conservationConfig() {
        return conservationConfig;
    }

    public ResolvedConvectionConfig resolvedConvectionConfig() {
        return resolvedConvectionConfig;
    }

    public StormFidelityConfig stormFidelityConfig() {
        return stormFidelityConfig;
    }

    public StormClimatologyConfig stormClimatologyConfig() {
        return stormClimatologyConfig;
    }

    public ClimateRegimeConfig climateRegimeConfig() {
        return climateRegimeConfig;
    }

    public OceanMemoryConfig oceanMemoryConfig() {
        return oceanMemoryConfig;
    }

    public HydrologyConfig hydrologyConfig() {
        return hydrologyConfig;
    }

    public ConstantClimateSource climateSource() {
        return new ConstantClimateSource(sourceNormalizedTemperature, sourceRelativeHumidity, sourceElevationMeters);
    }

    public double sourceNormalizedTemperature() {
        return sourceNormalizedTemperature;
    }

    public double sourceRelativeHumidity() {
        return sourceRelativeHumidity;
    }

    public double sourceElevationMeters() {
        return sourceElevationMeters;
    }

    public double initialMoisture() {
        return initialMoisture;
    }

    public double moistureFrontGain() {
        return moistureFrontGain;
    }

    public boolean seedSynoptic() {
        return seedSynoptic;
    }

    private static String extractPresetValue(String key, WeatherAppPreset preset, JetStreamConfig jet,
        SimulationConfig sim, ClimateConfig climate) {
        if ("jet.axisOffsetMeters".equals(key)) return num(jet.axisOffsetMeters);
        if ("jet.directionDegrees".equals(key)) return num(jet.directionDegrees);
        if ("jet.peakSpeedMps".equals(key)) return num(jet.peakSpeedMps);
        if ("jet.widthMeters".equals(key)) return num(jet.widthMeters);
        if ("jet.wavelengthMeters".equals(key)) return num(jet.wavelengthMeters);
        if ("jet.waveAmplitude".equals(key)) return num(jet.waveAmplitude);
        if ("jet.phaseSpeedMps".equals(key)) return num(jet.phaseSpeedMps);
        if ("jet.meanderAmplitudeMeters".equals(key)) return num(jet.meanderAmplitudeMeters);
        if ("jet.meanderWavelengthMeters".equals(key)) return num(jet.meanderWavelengthMeters);
        if ("jet.phaseOffsetRadians".equals(key)) return num(jet.phaseOffsetRadians);
        if ("jet.lowPressureCoupling".equals(key)) return num(jet.lowPressureCoupling);
        if ("jet.lowPressureScaleHpa".equals(key)) return num(jet.lowPressureScaleHpa);
        if ("jet.seasonalAmplitude".equals(key)) return num(jet.seasonalAmplitude);
        if ("jet.intensityScale".equals(key)) return num(jet.intensityScale);
        if ("jet.southernHemisphere".equals(key)) return Boolean.toString(jet.southernHemisphere);
        if ("jet.verticalCoupling".equals(key)) return num(jet.verticalCoupling);
        if ("jet.coreHeightMeters".equals(key)) return num(jet.coreHeightMeters);
        if ("jet.halfWidthMeters".equals(key)) return num(jet.halfWidthMeters);
        if ("jet.frontLiftCoupling".equals(key)) return num(jet.frontLiftCoupling);
        if ("jet.maxSpeedMps".equals(key)) return num(jet.maxSpeedMps);
        if ("jet.crossFlowFraction".equals(key)) return num(jet.crossFlowFraction);

        if ("storm.maxStorms".equals(key)) return Integer.toString(sim.maxStorms());
        if ("storm.autoSpawn".equals(key)) return Boolean.toString(sim.autoSpawn());
        if ("storm.spawnIntervalSeconds".equals(key)) return num(sim.spawnIntervalSeconds());
        if ("storm.initialSpawnDelaySeconds".equals(key)) return num(sim.initialSpawnDelaySeconds());
        if ("storm.spawnRadiusBlocks".equals(key)) return num(sim.spawnRadiusBlocks());
        if ("storm.spawnSeparationFactor".equals(key)) return num(sim.spawnSeparationFactor());
        if ("storm.maxStepSeconds".equals(key)) return num(sim.maxStepSeconds());
        if ("storm.motionScale".equals(key)) return num(sim.motionScale());
        if ("storm.maxMotionBlocksPerSecond".equals(key)) return num(sim.maxMotionBlocksPerSecond());
        if ("storm.moistureRelaxationSeconds".equals(key)) return num(sim.moistureRelaxationSeconds());
        if ("storm.moistureConsumptionFactor".equals(key)) return num(sim.moistureConsumptionFactor());
        if ("storm.coreFraction".equals(key)) return num(sim.coreFraction());
        if ("storm.mergeContactFraction".equals(key)) return num(sim.mergeContactFraction());
        if ("storm.simulationRadiusBlocks".equals(key)) return num(sim.simulationRadiusBlocks());
        if ("storm.despawnRadiusBlocks".equals(key)) return num(sim.despawnRadiusBlocks());
        if ("storm.offscreenDespawnSeconds".equals(key)) return num(sim.offscreenDespawnSeconds());
        if ("storm.supercellDynamicsEnabled".equals(key)) return Boolean.toString(sim.supercellDynamicsEnabled());
        if ("storm.kinematicsRefreshSeconds".equals(key)) return num(sim.kinematicsRefreshSeconds());
        if ("storm.bunkersDeviationMps".equals(key)) return num(sim.bunkersDeviationMps());
        if ("storm.maxMesocycloneRadiusMeters".equals(key)) return num(sim.maxMesocycloneRadiusMeters());
        if ("storm.maxSplitGeneration".equals(key)) return Integer.toString(sim.maxSplitGeneration());
        if ("storm.splitCooldownSeconds".equals(key)) return num(sim.splitCooldownSeconds());
        if ("storm.maxSplitsPerStorm".equals(key)) return Integer.toString(sim.maxSplitsPerStorm());
        if ("storm.splitSeparationMarginBlocks".equals(key)) return num(sim.splitSeparationMarginBlocks());

        if ("tornado.tornadoesEnabled".equals(key)) return Boolean.toString(sim.tornadoesEnabled());
        if ("tornado.tornadoGenesisForcingThreshold".equals(key)) {
            return num(sim.tornadoGenesisForcingThreshold());
        }
        if ("tornado.tornadoMaintainForcingThreshold".equals(key)) {
            return num(sim.tornadoMaintainForcingThreshold());
        }
        if ("tornado.tornadoDecayForcingThreshold".equals(key)) return num(sim.tornadoDecayForcingThreshold());
        if ("tornado.tornadoGenesisDwellSeconds".equals(key)) return num(sim.tornadoGenesisDwellSeconds());
        if ("tornado.tornadoGenesisCooldownSeconds".equals(key)) return num(sim.tornadoGenesisCooldownSeconds());
        if ("tornado.tornadoMinSrh0to1".equals(key)) return num(sim.tornadoMinSrh0to1());
        if ("tornado.tornadoMinBulkShearMps".equals(key)) return num(sim.tornadoMinBulkShearMps());
        if ("tornado.tornadoMinRotation".equals(key)) return num(sim.tornadoMinRotation());
        if ("tornado.tornadoMinRfd".equals(key)) return num(sim.tornadoMinRfd());
        if ("tornado.tornadoMinMoisture".equals(key)) return num(sim.tornadoMinMoisture());
        if ("tornado.tornadoMaxActivePerSupercell".equals(key)) {
            return Integer.toString(sim.tornadoMaxActivePerSupercell());
        }
        if ("tornado.tornadoMaxPerStorm".equals(key)) return Integer.toString(sim.tornadoMaxPerStorm());
        if ("tornado.tornadoMaxLifetimeSeconds".equals(key)) return num(sim.tornadoMaxLifetimeSeconds());
        if ("tornado.tornadoMaxRadiusMeters".equals(key)) return num(sim.tornadoMaxRadiusMeters());
        if ("tornado.tornadoMaxSpeedBlocksPerSecond".equals(key)) {
            return num(sim.tornadoMaxSpeedBlocksPerSecond());
        }

        if ("weather.mode".equals(key)) return preset.climateMode() == null ? "SIMULATION"
            : preset.climateMode()
                .name();
        if ("weather.minTemperatureCelsius".equals(key)) return num(climate.minTemperatureCelsius());
        if ("weather.maxTemperatureCelsius".equals(key)) return num(climate.maxTemperatureCelsius());
        if ("weather.referenceElevationMeters".equals(key)) return num(climate.referenceElevationMeters());
        if ("weather.lapseRate".equals(key)) return num(climate.lapseRateCelsiusPerMeter());
        if ("weather.diurnalAmplitudeCelsius".equals(key)) return num(climate.diurnalAmplitudeCelsius());
        if ("weather.seasonAmplitudeCelsius".equals(key)) return num(climate.seasonAmplitudeCelsius());
        if ("weather.daysPerSeason".equals(key)) return num(climate.daysPerSeason());
        if ("weather.seasonHumidityAmplitude".equals(key)) return num(climate.seasonHumidityAmplitude());
        if ("weather.southernHemisphere".equals(key)) return Boolean.toString(climate.southernHemisphere());
        if ("weather.seaLevelPressureHpa".equals(key)) return num(climate.seaLevelPressureHpa());
        if ("weather.temperatureUnit".equals(key)) {
            return climate.temperatureUnit() == null ? "FAHRENHEIT"
                : climate.temperatureUnit()
                    .name();
        }
        if ("weather.initialMoisture".equals(key)) return num(preset.initialMoisture());
        if ("weather.moistureFrontGain".equals(key)) return num(preset.moistureFrontGain());
        if ("weather.sourceNormalizedTemperature".equals(key)) return num(preset.sourceNormalizedTemperature());
        if ("weather.sourceRelativeHumidity".equals(key)) return num(preset.sourceRelativeHumidity());
        if ("weather.sourceElevationMeters".equals(key)) return num(preset.sourceElevationMeters());
        if ("weather.seedSynoptic".equals(key)) return Boolean.toString(preset.seedSynoptic());

        AtmosphereGridConfig grid = preset.gridConfig();
        if (grid == null) grid = AtmosphereGridConfig.defaults();
        if ("grid.enabled".equals(key)) return Boolean.toString(grid.enabled);
        if ("grid.widthCells".equals(key)) return Integer.toString(grid.widthCells);
        if ("grid.heightCells".equals(key)) return Integer.toString(grid.heightCells);
        if ("grid.cellSizeMeters".equals(key)) return num(grid.cellSizeMeters);
        if ("grid.updateIntervalSeconds".equals(key)) return num(grid.updateIntervalSeconds);
        if ("grid.maxAdvectionSubsteps".equals(key)) return Integer.toString(grid.maxAdvectionSubsteps);
        if ("grid.maxWindMps".equals(key)) return num(grid.maxWindMps);
        if ("grid.maxVerticalMps".equals(key)) return num(grid.maxVerticalMps);
        if ("grid.maxPressurePerturbHpa".equals(key)) return num(grid.maxPressurePerturbHpa);
        if ("grid.recoverySeconds".equals(key)) return num(grid.recoverySeconds);
        if ("grid.cloudDecaySeconds".equals(key)) return num(grid.cloudDecaySeconds);
        if ("grid.moistureRelaxSeconds".equals(key)) return num(grid.moistureRelaxSeconds);
        if ("grid.diffusionM2PerSec".equals(key)) return num(grid.diffusionM2PerSec);
        if ("grid.frontogenesisGain".equals(key)) return num(grid.frontogenesisGain);
        if ("grid.frontogenesisMaxCPerUpdate".equals(key)) {
            return num(grid.frontogenesisMaxCPerUpdate);
        }
        if ("grid.frontLiftGain".equals(key)) return num(grid.frontLiftGain);
        if ("grid.jetLiftGain".equals(key)) return num(grid.jetLiftGain);
        if ("grid.jetVerticalMps".equals(key)) return num(grid.jetVerticalMps);
        if ("grid.thermalWindCoupling".equals(key)) return num(grid.thermalWindCoupling);
        if ("grid.pressureSteering".equals(key)) return num(grid.pressureSteering);
        if ("grid.pressureSteerMaxMps".equals(key)) return num(grid.pressureSteerMaxMps);
        if ("grid.stormCoolingCPerSec".equals(key)) return num(grid.stormCoolingCPerSec);
        if ("grid.stormDowndraftMps".equals(key)) return num(grid.stormDowndraftMps);
        if ("grid.stormEvapFraction".equals(key)) return num(grid.stormEvapFraction);
        if ("grid.stormColdPoolRelaxSeconds".equals(key)) return num(grid.stormColdPoolRelaxSeconds);
        if ("grid.stormFeedbackRadiusFactor".equals(key)) return num(grid.stormFeedbackRadiusFactor);
        if ("grid.stormFeedbackMax".equals(key)) return Integer.toString(grid.stormFeedbackMax);

        BoundaryLayerConfig boundary = preset.boundaryConfig();
        if (boundary == null) boundary = BoundaryLayerConfig.defaults();
        if ("boundary.pblMinMeters".equals(key)) return num(boundary.pblMinMeters);
        if ("boundary.pblMaxMeters".equals(key)) return num(boundary.pblMaxMeters);
        if ("boundary.heatingCPerHour".equals(key)) return num(boundary.heatingCPerHour);
        if ("boundary.coolingCPerHour".equals(key)) return num(boundary.coolingCPerHour);
        if ("boundary.moistureFluxPerHour".equals(key)) return num(boundary.moistureFluxPerHour);
        if ("boundary.frictionPerHour".equals(key)) return num(boundary.frictionPerHour);
        if ("boundary.mixingPerHour".equals(key)) return num(boundary.mixingPerHour);
        if ("boundary.cinScaleJPerKg".equals(key)) return num(boundary.cinScaleJPerKg);
        if ("boundary.pblSuppressionWeight".equals(key)) return num(boundary.pblSuppressionWeight);
        if ("boundary.minInitiationFactor".equals(key)) return num(boundary.minInitiationFactor);

        SurfaceConfig surface = preset.surfaceConfig();
        if (surface == null) surface = SurfaceConfig.defaults();
        if ("surface.enabled".equals(key)) return Boolean.toString(surface.enabled);
        if ("surface.latitudeDegrees".equals(key)) return num(surface.latitudeDegrees);
        if ("surface.axialTiltDegrees".equals(key)) return num(surface.axialTiltDegrees);
        if ("surface.solarConstantWm2".equals(key)) return num(surface.solarConstantWm2);
        if ("surface.clearSkyTransmissivity".equals(key)) return num(surface.clearSkyTransmissivity);
        if ("surface.cloudShadingFraction".equals(key)) return num(surface.cloudShadingFraction);
        if ("surface.cloudLongwaveReduction".equals(key)) return num(surface.cloudLongwaveReduction);
        if ("surface.longwaveCoolingWm2".equals(key)) return num(surface.longwaveCoolingWm2);
        if ("surface.thermalResponseCPerHourPerWm2".equals(key)) {
            return num(surface.thermalResponseCPerHourPerWm2);
        }
        if ("surface.landHeatCapacityFactor".equals(key)) return num(surface.landHeatCapacityFactor);
        if ("surface.waterHeatCapacityFactor".equals(key)) return num(surface.waterHeatCapacityFactor);
        if ("surface.iceHeatCapacityFactor".equals(key)) return num(surface.iceHeatCapacityFactor);
        if ("surface.sensibleFraction".equals(key)) return num(surface.sensibleFraction);
        if ("surface.latentFraction".equals(key)) return num(surface.latentFraction);
        if ("surface.snowAlbedoMax".equals(key)) return num(surface.snowAlbedoMax);
        if ("surface.snowFullDepthMeters".equals(key)) return num(surface.snowFullDepthMeters);
        if ("surface.snowGainMetersPerSecond".equals(key)) return num(surface.snowGainMetersPerSecond);
        if ("surface.snowMeltMetersPerSecond".equals(key)) return num(surface.snowMeltMetersPerSecond);
        if ("surface.snowMeltTempScaleC".equals(key)) return num(surface.snowMeltTempScaleC);
        if ("surface.moistureGainPerSecond".equals(key)) return num(surface.moistureGainPerSecond);
        if ("surface.evapotranspirationRatePerHour".equals(key)) {
            return num(surface.evapotranspirationRatePerHour);
        }
        if ("surface.runoffRatePerHour".equals(key)) return num(surface.runoffRatePerHour);
        if ("surface.rootZoneExchangePerHour".equals(key)) return num(surface.rootZoneExchangePerHour);
        if ("surface.windBreezeGainMpsPerK".equals(key)) return num(surface.windBreezeGainMpsPerK);
        if ("surface.fieldCapacity01".equals(key)) return num(surface.fieldCapacity01);
        if ("surface.freezeMoisturePerHour".equals(key)) return num(surface.freezeMoisturePerHour);

        TerrainConfig terrain = preset.terrainConfig();
        if (terrain == null) terrain = TerrainConfig.defaults();
        if ("terrain.enabled".equals(key)) return Boolean.toString(terrain.enabled);
        if ("terrain.orographicLiftGain".equals(key)) return num(terrain.orographicLiftGain);
        if ("terrain.orographicCloudGain".equals(key)) return num(terrain.orographicCloudGain);
        if ("terrain.rainShadowDryingGain".equals(key)) return num(terrain.rainShadowDryingGain);
        if ("terrain.blockingStrength".equals(key)) return num(terrain.blockingStrength);
        if ("terrain.terrainSteeringWeight".equals(key)) return num(terrain.terrainSteeringWeight);
        if ("terrain.elevationLapseKPerMeter".equals(key)) return num(terrain.elevationLapseKPerMeter);
        if ("terrain.maxElevationMeters".equals(key)) return num(terrain.maxElevationMeters);
        if ("terrain.orographicWindScaleMps".equals(key)) return num(terrain.orographicWindScaleMps);

        MicrophysicsConfig micro = preset.microphysicsConfig();
        if (micro == null) micro = MicrophysicsConfig.defaults();
        if ("microphysics.enabled".equals(key)) return Boolean.toString(micro.enabled);
        if ("microphysics.autoconversionPerSecond".equals(key)) return num(micro.autoconversionPerSecond);
        if ("microphysics.autoconversionThreshold".equals(key)) return num(micro.autoconversionThreshold);
        if ("microphysics.accretionPerSecond".equals(key)) return num(micro.accretionPerSecond);
        if ("microphysics.meltingPerSecond".equals(key)) return num(micro.meltingPerSecond);
        if ("microphysics.freezingPerSecond".equals(key)) return num(micro.freezingPerSecond);
        if ("microphysics.rimingPerSecond".equals(key)) return num(micro.rimingPerSecond);
        if ("microphysics.graupelFraction".equals(key)) return num(micro.graupelFraction);
        if ("microphysics.coldPhaseRangeC".equals(key)) return num(micro.coldPhaseRangeC);
        if ("microphysics.fallSpeedRainMps".equals(key)) return num(micro.fallSpeedRainMps);
        if ("microphysics.fallSpeedSnowMps".equals(key)) return num(micro.fallSpeedSnowMps);
        if ("microphysics.fallSpeedGraupelMps".equals(key)) return num(micro.fallSpeedGraupelMps);
        if ("microphysics.evaporationPerSecond".equals(key)) return num(micro.evaporationPerSecond);
        if ("microphysics.evaporationRhThreshold".equals(key)) return num(micro.evaporationRhThreshold);
        if ("microphysics.evaporationCoolingCPerFraction".equals(key)) {
            return num(micro.evaporationCoolingCPerFraction);
        }
        if ("microphysics.evaporationMoisteningGain".equals(key)) {
            return num(micro.evaporationMoisteningGain);
        }
        if ("microphysics.meltingTempScaleC".equals(key)) return num(micro.meltingTempScaleC);
        if ("microphysics.freezingLevelC".equals(key)) return num(micro.freezingLevelC);
        if ("microphysics.snowLevelOffsetMeters".equals(key)) return num(micro.snowLevelOffsetMeters);
        if ("microphysics.reflectivityRainCoeff".equals(key)) return num(micro.reflectivityRainCoeff);
        if ("microphysics.reflectivitySnowCoeff".equals(key)) return num(micro.reflectivitySnowCoeff);
        if ("microphysics.reflectivityGraupelCoeff".equals(key)) return num(micro.reflectivityGraupelCoeff);
        if ("microphysics.maxReflectivityDbz".equals(key)) return num(micro.maxReflectivityDbz);
        if ("microphysics.maxHydrometeor01".equals(key)) return num(micro.maxHydrometeor01);
        if ("microphysics.stormSeedFractionPerSecond".equals(key)) {
            return num(micro.stormSeedFractionPerSecond);
        }
        if ("microphysics.precipitationEfficiencyCloudScale".equals(key)) {
            return num(micro.precipitationEfficiencyCloudScale);
        }

        HazardConfig hz = preset.hazardConfig();
        if (hz == null) hz = HazardConfig.defaults();
        if ("hazard.enabled".equals(key)) return Boolean.toString(hz.enabled);
        if ("hazard.maxHazards".equals(key)) return Integer.toString(hz.maxHazards);
        if ("hazard.tornadoDurationSeconds".equals(key)) return num(hz.tornadoDurationSeconds);
        if ("hazard.downburstDurationSeconds".equals(key)) return num(hz.downburstDurationSeconds);
        if ("hazard.hailDurationSeconds".equals(key)) return num(hz.hailDurationSeconds);
        if ("hazard.floodDurationSeconds".equals(key)) return num(hz.floodDurationSeconds);
        if ("hazard.lightningDurationSeconds".equals(key)) return num(hz.lightningDurationSeconds);
        if ("hazard.downburstMinDowndraft01".equals(key)) return num(hz.downburstMinDowndraft01);
        if ("hazard.downburstMinWindMps".equals(key)) return num(hz.downburstMinWindMps);
        if ("hazard.downburstLengthFactor".equals(key)) return num(hz.downburstLengthFactor);
        if ("hazard.downburstWidthFactor".equals(key)) return num(hz.downburstWidthFactor);
        if ("hazard.hailMinIntensity01".equals(key)) return num(hz.hailMinIntensity01);
        if ("hazard.hailLengthFactor".equals(key)) return num(hz.hailLengthFactor);
        if ("hazard.hailWidthFactor".equals(key)) return num(hz.hailWidthFactor);
        if ("hazard.floodMinRainRate01".equals(key)) return num(hz.floodMinRainRate01);
        if ("hazard.floodRadiusFactor".equals(key)) return num(hz.floodRadiusFactor);
        if ("hazard.lightningRadiusMeters".equals(key)) return num(hz.lightningRadiusMeters);
        if ("hazard.tornadoRadiusScale".equals(key)) return num(hz.tornadoRadiusScale);
        if ("hazard.tornadoMinPeakWindMps".equals(key)) return num(hz.tornadoMinPeakWindMps);
        if ("hazard.maxRadiusMeters".equals(key)) return num(hz.maxRadiusMeters);
        if ("hazard.maxLengthMeters".equals(key)) return num(hz.maxLengthMeters);
        WarningConfig wc = preset.warningConfig();
        if (wc == null) wc = WarningConfig.defaults();
        if ("warning.enabled".equals(key)) return Boolean.toString(wc.enabled);
        if ("warning.maxWarnings".equals(key)) return Integer.toString(wc.maxWarnings);
        if ("warning.issueCooldownSeconds".equals(key)) return num(wc.issueCooldownSeconds);
        if ("warning.updateCooldownSeconds".equals(key)) return num(wc.updateCooldownSeconds);
        if ("warning.warningDurationSeconds".equals(key)) return num(wc.warningDurationSeconds);
        if ("warning.minIntensity01".equals(key)) return num(wc.minIntensity01);
        if ("warning.minConfidence01".equals(key)) return num(wc.minConfidence01);
        if ("warning.polygonPaddingMeters".equals(key)) return num(wc.polygonPaddingMeters);
        if ("warning.baseConfidence".equals(key)) return num(wc.baseConfidence);
        if ("warning.intensityConfidenceWeight".equals(key)) return num(wc.intensityConfidenceWeight);
        if ("warning.severityConfidenceWeight".equals(key)) return num(wc.severityConfidenceWeight);
        VerificationConfig vc = preset.verificationConfig();
        if (vc == null) vc = VerificationConfig.defaults();
        if ("verification.enabled".equals(key)) return Boolean.toString(vc.enabled);
        if ("verification.forecastRecordIntervalSeconds".equals(key)) return num(vc.forecastRecordIntervalSeconds);
        if ("verification.maxForecastRecords".equals(key)) return Integer.toString(vc.maxForecastRecords);
        if ("verification.maxWarningRecords".equals(key)) return Integer.toString(vc.maxWarningRecords);
        if ("verification.arrivalToleranceSeconds".equals(key)) return num(vc.arrivalToleranceSeconds);
        if ("verification.etaToleranceSeconds".equals(key)) return num(vc.etaToleranceSeconds);
        if ("verification.rangeToleranceMeters".equals(key)) return num(vc.rangeToleranceMeters);
        if ("verification.uncertaintyHeadingSpreadDegrees".equals(key)) return num(vc.uncertaintyHeadingSpreadDegrees);
        if ("verification.uncertaintySpeedFraction".equals(key)) return num(vc.uncertaintySpeedFraction);
        if ("verification.uncertaintyLateralMeters".equals(key)) return num(vc.uncertaintyLateralMeters);
        if ("verification.uncertaintyRadiusFraction".equals(key)) return num(vc.uncertaintyRadiusFraction);
        if ("verification.maxUncertaintyMeters".equals(key)) return num(vc.maxUncertaintyMeters);

        LightningConfig lc = preset.lightningConfig();
        if (lc == null) lc = LightningConfig.defaults();
        if ("lightning.enabled".equals(key)) return Boolean.toString(lc.enabled);
        if ("lightning.chargeBuildRate".equals(key)) return num(lc.chargeBuildRate);
        if ("lightning.chargeDecayRate".equals(key)) return num(lc.chargeDecayRate);
        if ("lightning.onsetCharge01".equals(key)) return num(lc.onsetCharge01);
        if ("lightning.shutdownCharge01".equals(key)) return num(lc.shutdownCharge01);
        if ("lightning.minIntensity01".equals(key)) return num(lc.minIntensity01);
        if ("lightning.minMoisture01".equals(key)) return num(lc.minMoisture01);
        if ("lightning.updraftWeight".equals(key)) return num(lc.updraftWeight);
        if ("lightning.iceWeight".equals(key)) return num(lc.iceWeight);
        if ("lightning.instabilityWeight".equals(key)) return num(lc.instabilityWeight);
        if ("lightning.icChance".equals(key)) return num(lc.icChance);
        if ("lightning.ccChance".equals(key)) return num(lc.ccChance);
        if ("lightning.cgChance".equals(key)) return num(lc.cgChance);
        if ("lightning.minFlashIntervalSeconds".equals(key)) return num(lc.minFlashIntervalSeconds);
        if ("lightning.maxFlashIntervalSeconds".equals(key)) return num(lc.maxFlashIntervalSeconds);
        if ("lightning.groundStrikeRadiusFraction".equals(key)) return num(lc.groundStrikeRadiusFraction);
        if ("lightning.cloudStrikeSpreadFactor".equals(key)) return num(lc.cloudStrikeSpreadFactor);
        if ("lightning.leaderSegments".equals(key)) return Integer.toString(lc.leaderSegments);
        if ("lightning.maxBranches".equals(key)) return Integer.toString(lc.maxBranches);
        if ("lightning.branchLengthFraction".equals(key)) return num(lc.branchLengthFraction);
        if ("lightning.maxResidentStrikes".equals(key)) return Integer.toString(lc.maxResidentStrikes);

        SynopticDynamicsConfig sc = preset.synopticDynamicsConfig();
        if (sc == null) sc = SynopticDynamicsConfig.defaults();
        if ("synoptic.enabled".equals(key)) return Boolean.toString(sc.enabled);
        if ("synoptic.pressureTendencyHpaPerSecond".equals(key)) return num(sc.pressureTendencyHpaPerSecond);
        if ("synoptic.maxPressureChangeHpaPerStep".equals(key)) return num(sc.maxPressureChangeHpaPerStep);
        if ("synoptic.maxPeakDeltaMagnitudeHpa".equals(key)) return num(sc.maxPeakDeltaMagnitudeHpa);
        if ("synoptic.thermalWindCoupling".equals(key)) return num(sc.thermalWindCoupling);
        if ("synoptic.maxThermalWindMps".equals(key)) return num(sc.maxThermalWindMps);
        if ("synoptic.frontogenesisGainPerSecond".equals(key)) return num(sc.frontogenesisGainPerSecond);
        if ("synoptic.cycloneGrowthGainPerSecond".equals(key)) return num(sc.cycloneGrowthGainPerSecond);
        if ("synoptic.cycloneDecayGainPerSecond".equals(key)) return num(sc.cycloneDecayGainPerSecond);
        if ("synoptic.occlusionGainPerSecond".equals(key)) return num(sc.occlusionGainPerSecond);
        if ("synoptic.occlusionThreshold01".equals(key)) return num(sc.occlusionThreshold01);
        if ("synoptic.occludedDecayGainPerSecond".equals(key)) return num(sc.occludedDecayGainPerSecond);
        if ("synoptic.dissipationRatePerSecond".equals(key)) return num(sc.dissipationRatePerSecond);
        if ("synoptic.airMassExchangeGainPerSecond".equals(key)) return num(sc.airMassExchangeGainPerSecond);
        if ("synoptic.maxAirMassTemperatureOffsetC".equals(key)) return num(sc.maxAirMassTemperatureOffsetC);
        if ("synoptic.maxAirMassHumidityOffset01".equals(key)) return num(sc.maxAirMassHumidityOffset01);
        if ("synoptic.maxAirMassPressureOffsetHpa".equals(key)) return num(sc.maxAirMassPressureOffsetHpa);
        if ("synoptic.jetCouplingGain".equals(key)) return num(sc.jetCouplingGain);
        if ("synoptic.initialLowStrength01".equals(key)) return num(sc.initialLowStrength01);
        if ("synoptic.initialHighStrength01".equals(key)) return num(sc.initialHighStrength01);
        ConservationConfig cc = preset.conservationConfig();
        if (cc == null) cc = ConservationConfig.defaults();
        if ("conservation.enabled".equals(key)) return Boolean.toString(cc.enabled);
        if ("conservation.minNormalizedDensity".equals(key)) return num(cc.minNormalizedDensity);
        if ("conservation.maxNormalizedDensity".equals(key)) return num(cc.maxNormalizedDensity);
        if ("conservation.closureTolerance".equals(key)) return num(cc.closureTolerance);
        if ("conservation.dissipationTolerance".equals(key)) return num(cc.dissipationTolerance);
        ResolvedConvectionConfig rc = preset.resolvedConvectionConfig();
        if (rc == null) rc = ResolvedConvectionConfig.defaults();
        if ("resolved.enabled".equals(key)) return Boolean.toString(rc.enabled);
        if ("resolved.minCapeJPerKg".equals(key)) return num(rc.minCapeJPerKg);
        if ("resolved.maxCinJPerKg".equals(key)) return num(rc.maxCinJPerKg);
        if ("resolved.minConvergence01".equals(key)) return num(rc.minConvergence01);
        if ("resolved.minMoistureFluxConvergence01".equals(key)) return num(rc.minMoistureFluxConvergence01);
        if ("resolved.minMoisture01".equals(key)) return num(rc.minMoisture01);
        if ("resolved.minLift01".equals(key)) return num(rc.minLift01);
        if ("resolved.minScore01".equals(key)) return num(rc.minScore01);
        if ("resolved.evaluationIntervalSeconds".equals(key)) return num(rc.evaluationIntervalSeconds);
        if ("resolved.maxCandidatesPerEvaluation".equals(key)) return Integer.toString(rc.maxCandidatesPerEvaluation);
        if ("resolved.maxTriggersPerStep".equals(key)) return Integer.toString(rc.maxTriggersPerStep);
        if ("resolved.cooldownSeconds".equals(key)) return num(rc.cooldownSeconds);
        if ("resolved.consumeMoisture01".equals(key)) return num(rc.consumeMoisture01);
        if ("resolved.consumeEnergyC".equals(key)) return num(rc.consumeEnergyC);
        MicrophysicsConfig mc = preset.microphysicsConfig();
        if (mc == null) mc = MicrophysicsConfig.defaults();
        if ("microphysics.fidelityEnabled".equals(key)) return Boolean.toString(mc.fidelityEnabled);
        if ("microphysics.maxHailDiameterMm".equals(key)) return num(mc.maxHailDiameterMm);
        if ("microphysics.hailSizeGain".equals(key)) return num(mc.hailSizeGain);
        if ("microphysics.massNumberCoupling".equals(key)) return num(mc.massNumberCoupling);
        if ("microphysics.precipitationEfficiencyUpdraftGain".equals(key))
            return num(mc.precipitationEfficiencyUpdraftGain);
        if ("microphysics.precipitationEfficiencyDowndraftPenalty".equals(key))
            return num(mc.precipitationEfficiencyDowndraftPenalty);
        if ("microphysics.precipitationEfficiencyHumidityWeight".equals(key))
            return num(mc.precipitationEfficiencyHumidityWeight);
        if ("microphysics.anvilDetrainmentGain".equals(key)) return num(mc.anvilDetrainmentGain);
        if ("microphysics.outflowDetrainmentGain".equals(key)) return num(mc.outflowDetrainmentGain);
        if ("microphysics.graupelHailSeedingGain".equals(key)) return num(mc.graupelHailSeedingGain);
        if ("microphysics.coldPoolDowndraftFeedbackGain".equals(key)) return num(mc.coldPoolDowndraftFeedbackGain);
        StormFidelityConfig fc = preset.stormFidelityConfig();
        if (fc == null) fc = StormFidelityConfig.defaults();
        if ("fidelity.enabled".equals(key)) return Boolean.toString(fc.enabled);
        if ("fidelity.lpMoistureMax01".equals(key)) return num(fc.lpMoistureMax01);
        if ("fidelity.hpMoistureMin01".equals(key)) return num(fc.hpMoistureMin01);
        if ("fidelity.anvilGain".equals(key)) return num(fc.anvilGain);
        if ("fidelity.outflowGain".equals(key)) return num(fc.outflowGain);
        if ("fidelity.coldPoolUpdraftCouplingGain".equals(key)) return num(fc.coldPoolUpdraftCouplingGain);
        if ("fidelity.mcsBowOrganizationGain".equals(key)) return num(fc.mcsBowOrganizationGain);
        if ("fidelity.hailSizeGain".equals(key)) return num(fc.hailSizeGain);
        if ("fidelity.maxHailDiameterMm".equals(key)) return num(fc.maxHailDiameterMm);
        if ("fidelity.lpPrecipitationEfficiencyFactor".equals(key)) return num(fc.lpPrecipitationEfficiencyFactor);
        if ("fidelity.hpPrecipitationEfficiencyFactor".equals(key)) return num(fc.hpPrecipitationEfficiencyFactor);
        if ("fidelity.classicPrecipitationEfficiencyFactor".equals(key))
            return num(fc.classicPrecipitationEfficiencyFactor);
        if ("fidelity.cyclicTornadogenesisEnabled".equals(key)) return Boolean.toString(fc.cyclicTornadogenesisEnabled);
        if ("fidelity.maxCyclesPerSupercell".equals(key)) return Integer.toString(fc.maxCyclesPerSupercell);
        if ("fidelity.cyclicCooldownScale".equals(key)) return num(fc.cyclicCooldownScale);
        if ("fidelity.lpTornadoForcingScale".equals(key)) return num(fc.lpTornadoForcingScale);
        if ("fidelity.hpTornadoForcingScale".equals(key)) return num(fc.hpTornadoForcingScale);
        if ("fidelity.tornadoFunnelSegments".equals(key)) return Integer.toString(fc.tornadoFunnelSegments);
        if ("fidelity.vortexTiltGain".equals(key)) return num(fc.vortexTiltGain);
        if ("fidelity.debrisCloudGain".equals(key)) return num(fc.debrisCloudGain);
        StormClimatologyConfig cc2 = preset.stormClimatologyConfig();
        if (cc2 == null) cc2 = StormClimatologyConfig.defaults();
        if ("climatology.enabled".equals(key)) return Boolean.toString(cc2.enabled);
        if ("climatology.seasonPeriodDays".equals(key)) return num(cc2.seasonPeriodDays);
        if ("climatology.regimePeriodDays".equals(key)) return num(cc2.regimePeriodDays);
        if ("climatology.baseSpawnIntervalSeconds".equals(key)) return num(cc2.baseSpawnIntervalSeconds);
        if ("climatology.seasonalSpawnModulation".equals(key)) return num(cc2.seasonalSpawnModulation);
        if ("climatology.regimeSpawnModulation".equals(key)) return num(cc2.regimeSpawnModulation);
        if ("climatology.singleShare".equals(key)) return num(cc2.singleShare);
        if ("climatology.multicellShare".equals(key)) return num(cc2.multicellShare);
        if ("climatology.squallShare".equals(key)) return num(cc2.squallShare);
        if ("climatology.bowShare".equals(key)) return num(cc2.bowShare);
        if ("climatology.mcsShare".equals(key)) return num(cc2.mcsShare);
        if ("climatology.supercellShare".equals(key)) return num(cc2.supercellShare);
        if ("climatology.lpShare".equals(key)) return num(cc2.lpShare);
        if ("climatology.hpShare".equals(key)) return num(cc2.hpShare);
        if ("climatology.baseIntensity01".equals(key)) return num(cc2.baseIntensity01);
        if ("climatology.seasonalIntensityModulation".equals(key)) return num(cc2.seasonalIntensityModulation);
        if ("climatology.baseHailPropensity01".equals(key)) return num(cc2.baseHailPropensity01);
        if ("climatology.baseTornadoPropensity01".equals(key)) return num(cc2.baseTornadoPropensity01);
        if ("climatology.seasonalPropensityModulation".equals(key)) return num(cc2.seasonalPropensityModulation);
        if ("climatology.regimePropensityModulation".equals(key)) return num(cc2.regimePropensityModulation);
        if ("climatology.preferredMotionBearingDegrees".equals(key)) return num(cc2.preferredMotionBearingDegrees);
        if ("climatology.preferredMotionSpeedMps".equals(key)) return num(cc2.preferredMotionSpeedMps);
        if ("climatology.motionSpreadDegrees".equals(key)) return num(cc2.motionSpreadDegrees);

        ClimateRegimeConfig cr = preset.climateRegimeConfig();
        if (cr == null) cr = ClimateRegimeConfig.defaults();
        if ("regimes.enabled".equals(key)) return Boolean.toString(cr.enabled);
        if ("regimes.ensoPeriodDays".equals(key)) return num(cr.ensoPeriodDays);
        if ("regimes.naoPeriodDays".equals(key)) return num(cr.naoPeriodDays);
        if ("regimes.monsoonPeriodDays".equals(key)) return num(cr.monsoonPeriodDays);
        if ("regimes.blockingPeriodDays".equals(key)) return num(cr.blockingPeriodDays);
        if ("regimes.jetRegimePeriodDays".equals(key)) return num(cr.jetRegimePeriodDays);
        if ("regimes.stormTrackShiftPeriodDays".equals(key)) return num(cr.stormTrackShiftPeriodDays);
        if ("regimes.wetDrySpellPeriodDays".equals(key)) return num(cr.wetDrySpellPeriodDays);
        if ("regimes.ensoAmplitude".equals(key)) return num(cr.ensoAmplitude);
        if ("regimes.naoAmplitude".equals(key)) return num(cr.naoAmplitude);
        if ("regimes.monsoonAmplitude".equals(key)) return num(cr.monsoonAmplitude);
        if ("regimes.blockingAmplitude".equals(key)) return num(cr.blockingAmplitude);
        if ("regimes.jetRegimeAmplitude".equals(key)) return num(cr.jetRegimeAmplitude);
        if ("regimes.stormTrackShiftAmplitude".equals(key)) return num(cr.stormTrackShiftAmplitude);
        if ("regimes.wetDryMemoryAmplitude".equals(key)) return num(cr.wetDryMemoryAmplitude);
        if ("regimes.stormFrequencyModulation".equals(key)) return num(cr.stormFrequencyModulation);
        if ("regimes.temperatureAnomalyScaleC".equals(key)) return num(cr.temperatureAnomalyScaleC);
        if ("regimes.moistureAnomalyScale01".equals(key)) return num(cr.moistureAnomalyScale01);
        if ("regimes.regimeRelaxationSeconds".equals(key)) return num(cr.regimeRelaxationSeconds);
        if ("regimes.wetDryMemoryTauSeconds".equals(key)) return num(cr.wetDryMemoryTauSeconds);
        if ("regimes.maxSpellSeconds".equals(key)) return num(cr.maxSpellSeconds);
        OceanMemoryConfig om = preset.oceanMemoryConfig();
        if (om == null) om = OceanMemoryConfig.defaults();
        if ("ocean.enabled".equals(key)) return Boolean.toString(om.enabled);
        if ("ocean.mixedLayerDepthMeters".equals(key)) return num(om.mixedLayerDepthMeters);
        if ("ocean.sstRelaxPerHour".equals(key)) return num(om.sstRelaxPerHour);
        if ("ocean.maxSstAnomalyC".equals(key)) return num(om.maxSstAnomalyC);
        if ("ocean.sstSeedAmplitudeC".equals(key)) return num(om.sstSeedAmplitudeC);
        if ("ocean.heatTransportGain".equals(key)) return num(om.heatTransportGain);
        if ("ocean.currentSpeedMps".equals(key)) return num(om.currentSpeedMps);
        if ("ocean.maxCurrentMps".equals(key)) return num(om.maxCurrentMps);
        if ("ocean.currentMeanderGain".equals(key)) return num(om.currentMeanderGain);
        if ("ocean.currentPeriodDays".equals(key)) return num(om.currentPeriodDays);
        if ("ocean.recyclingGain".equals(key)) return num(om.recyclingGain);
        if ("ocean.recyclingDistanceMeters".equals(key)) return num(om.recyclingDistanceMeters);
        if ("ocean.recyclingMoisturePerSecond".equals(key)) return num(om.recyclingMoisturePerSecond);
        if ("ocean.maxRecycling01".equals(key)) return num(om.maxRecycling01);
        HydrologyConfig hl = preset.hydrologyConfig();
        if (hl == null) hl = HydrologyConfig.defaults();
        if ("hydrology.enabled".equals(key)) return Boolean.toString(hl.enabled);
        if ("hydrology.runoffFraction".equals(key)) return num(hl.runoffFraction);
        if ("hydrology.lateralTransportPerHour".equals(key)) return num(hl.lateralTransportPerHour);
        if ("hydrology.riverRoutingGain".equals(key)) return num(hl.riverRoutingGain);
        if ("hydrology.floodThreshold01".equals(key)) return num(hl.floodThreshold01);
        if ("hydrology.floodSpillPerHour".equals(key)) return num(hl.floodSpillPerHour);
        if ("hydrology.floodDrainPerHour".equals(key)) return num(hl.floodDrainPerHour);
        if ("hydrology.wetDryMemoryPerHour".equals(key)) return num(hl.wetDryMemoryPerHour);
        if ("hydrology.spellMemoryPerHour".equals(key)) return num(hl.spellMemoryPerHour);
        if ("hydrology.wetThreshold01".equals(key)) return num(hl.wetThreshold01);
        if ("hydrology.dryThreshold01".equals(key)) return num(hl.dryThreshold01);
        if ("hydrology.maxSpellSeconds".equals(key)) return num(hl.maxSpellSeconds);

        EnsembleForecastConfig ef = preset.ensembleForecastConfig();
        if (ef == null) ef = EnsembleForecastConfig.defaults();
        if ("ensemble.enabled".equals(key)) return Boolean.toString(ef.enabled);
        if ("ensemble.memberCount".equals(key)) return Integer.toString(ef.memberCount);
        if ("ensemble.horizonSeconds".equals(key)) return num(ef.horizonSeconds);
        if ("ensemble.perturbationScale01".equals(key)) return num(ef.perturbationScale01);
        if ("ensemble.speedPerturbationFraction".equals(key)) return num(ef.speedPerturbationFraction);
        if ("ensemble.radiusPerturbationFraction".equals(key)) return num(ef.radiusPerturbationFraction);
        if ("ensemble.headingSpreadDegrees".equals(key)) return num(ef.headingSpreadDegrees);
        if ("ensemble.spreadInflation".equals(key)) return num(ef.spreadInflation);
        if ("ensemble.maxSpreadMeters".equals(key)) return num(ef.maxSpreadMeters);
        if ("ensemble.covarianceRelaxPerSecond".equals(key)) return num(ef.covarianceRelaxPerSecond);
        if ("ensemble.hazardProbabilityThreshold01".equals(key)) return num(ef.hazardProbabilityThreshold01);
        if ("ensemble.forecastRecordIntervalSeconds".equals(key)) return num(ef.forecastRecordIntervalSeconds);
        AssimilationConfig as = preset.assimilationConfig();
        if (as == null) as = AssimilationConfig.defaults();
        if ("assimilation.enabled".equals(key)) return Boolean.toString(as.enabled);
        if ("assimilation.observationWeight".equals(key)) return num(as.observationWeight);
        if ("assimilation.maxInnovationMeters".equals(key)) return num(as.maxInnovationMeters);
        if ("assimilation.maxVelocityInnovationMps".equals(key)) return num(as.maxVelocityInnovationMps);
        if ("assimilation.maxEnvironmentInnovation".equals(key)) return num(as.maxEnvironmentInnovation);
        if ("assimilation.initialCovariance01".equals(key)) return num(as.initialCovariance01);
        if ("assimilation.covarianceFloor01".equals(key)) return num(as.covarianceFloor01);
        if ("assimilation.covarianceCeiling01".equals(key)) return num(as.covarianceCeiling01);
        if ("assimilation.covarianceGrowthPerSecond".equals(key)) return num(as.covarianceGrowthPerSecond);
        if ("assimilation.assimilationIntervalSeconds".equals(key)) return num(as.assimilationIntervalSeconds);
        ReturnPeriodConfig rp = preset.returnPeriodConfig();
        if (rp == null) rp = ReturnPeriodConfig.defaults();
        if ("calibration.enabled".equals(key)) return Boolean.toString(rp.enabled);
        if ("calibration.minSamples".equals(key)) return Integer.toString(rp.minSamples);
        if ("calibration.maxSamples".equals(key)) return Integer.toString(rp.maxSamples);
        if ("calibration.minReturnPeriodYears".equals(key)) return num(rp.minReturnPeriodYears);
        if ("calibration.maxReturnPeriodYears".equals(key)) return num(rp.maxReturnPeriodYears);
        if ("calibration.recordIntervalSeconds".equals(key)) return num(rp.calibrationRecordIntervalSeconds);
        if ("calibration.reliabilityBins".equals(key)) return Integer.toString(rp.reliabilityBins);
        PredictiveWarningConfig pw = preset.predictiveWarningConfig();
        if (pw == null) pw = PredictiveWarningConfig.defaults();
        if ("predictive.enabled".equals(key)) return Boolean.toString(pw.enabled);
        if ("predictive.minProbability01".equals(key)) return num(pw.minProbability01);
        if ("predictive.minConfidence01".equals(key)) return num(pw.minConfidence01);
        if ("predictive.issueCooldownSeconds".equals(key)) return num(pw.issueCooldownSeconds);
        if ("predictive.updateCooldownSeconds".equals(key)) return num(pw.updateCooldownSeconds);
        if ("predictive.warningDurationSeconds".equals(key)) return num(pw.warningDurationSeconds);
        if ("predictive.maxLeadSeconds".equals(key)) return num(pw.maxLeadSeconds);
        if ("predictive.maxWarnings".equals(key)) return Integer.toString(pw.maxWarnings);

        GridSyncConfig gs = preset.gridSyncConfig();
        if (gs == null) gs = GridSyncConfig.defaults();
        if ("gridsync.enabled".equals(key)) return Boolean.toString(gs.enabled);
        if ("gridsync.intervalTicks".equals(key)) return Integer.toString(gs.intervalTicks);
        if ("gridsync.rangeBlocks".equals(key)) return num(gs.rangeBlocks);
        if ("gridsync.maxColumns".equals(key)) return Integer.toString(gs.maxColumns);
        if ("gridsync.maxPayloadBytes".equals(key)) return Integer.toString(gs.maxPayloadBytes);
        if ("gridsync.sparseEnabled".equals(key)) return Boolean.toString(gs.sparseEnabled);
        if ("gridsync.deltaEnabled".equals(key)) return Boolean.toString(gs.deltaEnabled);
        ClimateDomainConfig dm = preset.climateDomainConfig();
        if (dm == null) dm = ClimateDomainConfig.defaults();
        if ("domains.enabled".equals(key)) return Boolean.toString(dm.enabled);
        if ("domains.maxDomains".equals(key)) return Integer.toString(dm.maxDomains);
        if ("domains.maxActiveRegions".equals(key)) return Integer.toString(dm.maxActiveRegions);
        if ("domains.blendDistanceMeters".equals(key)) return num(dm.blendDistanceMeters);
        if ("domains.maxChunkSamplesPerStep".equals(key)) return Integer.toString(dm.maxChunkSamplesPerStep);

        throw new IllegalArgumentException("Unhandled override key '" + key + "'");
    }

    private static String num(double value) {
        return WeatherAppKnobOverrides.formatDouble(value);
    }

    private static double d(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null) throw new IllegalArgumentException("Missing effective value for '" + key + "'");
        return Double.parseDouble(value);
    }

    private static int i(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null) throw new IllegalArgumentException("Missing effective value for '" + key + "'");
        return Integer.parseInt(value);
    }

    private static boolean b(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null) throw new IllegalArgumentException("Missing effective value for '" + key + "'");
        return Boolean.parseBoolean(value);
    }

    private static String s(Map<String, String> values, String key) {
        String value = values.get(key);
        if (value == null) throw new IllegalArgumentException("Missing effective value for '" + key + "'");
        return value;
    }
}
