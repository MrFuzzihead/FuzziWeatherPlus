package com.mrfuzzihead.fuzziweatherplus.weather.app;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationSummary;

/**
 * Deterministic rendering for {@link WeatherAppReport}.
 *
 * <p>
 * Text, JSON and CSV output use fixed section and column order, {@code \n} line endings and {@link Locale#ROOT}
 * number formatting. Non-finite numbers render as {@code n/a} in text/CSV and {@code null} in JSON; unavailable
 * strings render as {@code n/a} or {@code null}. JSON is hand-rolled with no external dependency.
 * </p>
 */
public final class WeatherAppFormatter {

    public static final String SCHEMA_VERSION = "m6.3g-weather-app-1";

    private static final String NA = "n/a";

    public static final String EFFECTIVE_CONFIG_HEADER = "key,effective_value,default_value,preset_value,source,unit,range,description";
    public static final String TIMELINE_HEADER = "slot_index,start_seconds,end_seconds,observer_present,sample_count,min_temperature_c,max_temperature_c,"
        + "max_wind_speed_mps,max_jet_speed_mps,active_storm_count,max_storm_intensity,storm_ids,tornado_ids,"
        + "grid_active,max_frontogenesis,max_jet_lift,min_initiation_factor,max_cin_j_per_kg,max_cold_pool_depth_m,max_cloud,"
        + "min_net_radiation_wm2,max_net_radiation_wm2,max_snow_depth_m,max_orographic_lift,max_rain_shadow,max_terrain_blocking,max_precipitation_proxy,"
        + "max_rain,max_snow,max_graupel,max_reflectivity_dbz,max_subcloud_evaporation,mean_precipitation_efficiency,"
        + "min_freezing_level_m,max_freezing_level_m";
    public static final String WIND_PROFILE_HEADER = "height_m,temperature_c,dew_point_c,pressure_hpa,wind_x_mps,wind_z_mps,wind_speed_mps";
    public static final String TRACKS_HEADER = "record_type,id,parent_storm_id,mode,stage,x,z,velocity,radius,intensity,active,simulated,mover_hand,"
        + "rotation,srh_0to1,wind,peak_wind,ef_proxy,age_seconds";
    public static final String ATMOSPHERE_HEADER = "slot_index,start_seconds,end_seconds,grid_active,update_count,mean_temperature_c,min_temperature_c,"
        + "max_temperature_c,mean_humidity,mean_pressure_perturb_hpa,max_wind_mps,mean_cloud,max_cold_pool_depth_m,"
        + "mean_pbl_depth_m,max_cin_j_per_kg,min_initiation_factor,max_frontogenesis,max_jet_lift,feedback_storm_count,"
        + "feedback_cooling_c,feedback_moisture_sink";
    public static final String GRID_PROFILE_HEADER = "level,height_m,temperature_c,dew_point_c,pressure_hpa,humidity,wind_x_mps,wind_z_mps,"
        + "cloud,column_frontogenesis,column_jet_lift,column_front_lift,cold_pool_depth_m,elevation_m,surface_type,slope,"
        + "vegetation,surface_moisture,root_moisture,snow_depth_m,snow_albedo,surface_albedo,absorbed_solar_wm2,"
        + "longwave_loss_wm2,net_radiation_wm2,sensible_heat_flux_wm2,latent_heat_flux_wm2,orographic_lift,"
        + "rain_shadow,terrain_blocking,precipitation_proxy,cloud_liquid,cloud_ice,rain,snow,graupel";
    public static final String STORM_FEEDBACK_HEADER = "time,storm_id,x,z,radius_m,precipitation01,downdraft01,cold_pool_strength01,"
        + "grid_feedback_storm_count,grid_feedback_cooling_c,grid_feedback_moisture_sink,grid_feedback_evap_return,"
        + "grid_feedback_cold_pool_added_m,grid_feedback_wind_peak_mps";
    public static final String SURFACE_HEADER = "surface_enabled,terrain_enabled,land_cells,water_cells,ice_cells,"
        + "vegetation_cells,mean_slope,max_slope,mean_surface_moisture,mean_root_moisture,mean_snow_depth,max_snow_depth,"
        + "mean_snow_albedo,mean_surface_albedo,mean_absorbed_solar_wm2,mean_longwave_loss_wm2,min_net_radiation_wm2,"
        + "mean_net_radiation_wm2,max_net_radiation_wm2,mean_sensible_heat_flux_wm2,mean_latent_heat_flux_wm2,"
        + "max_orographic_lift,max_rain_shadow,max_terrain_blocking,max_precipitation_proxy";
    public static final String MICROPHYSICS_HEADER = "microphysics_enabled,enable_setting,autoconversion_per_second,"
        + "accretion_per_second,riming_per_second,graupel_fraction,evaporation_per_second,mean_cloud_liquid,"
        + "mean_cloud_ice,max_rain,max_snow,max_graupel,mean_precipitation_flux,max_precipitation_flux,"
        + "max_surface_rain_rate,max_surface_snow_rate,mean_reflectivity_dbz,max_reflectivity_dbz,"
        + "mean_freezing_level_m,min_freezing_level_m,max_freezing_level_m,mean_snow_level_m,"
        + "mean_subcloud_evaporation,max_subcloud_evaporation,mean_precipitation_efficiency,max_precipitation_efficiency";

    public static final String HAZARDS_HEADER = "id,type,severity,active,intensity01,center_x,center_z,start_x,start_z,end_x,end_z,"
        + "radius_m,length_m,width_m,bearing_deg,first_observed_seconds,last_observed_seconds,expires_at_seconds,"
        + "source_storm_id,source_tornado_id";
    public static final String WARNINGS_HEADER = "id,type,severity,state,active,confidence01,center_x,center_z,radius_m,"
        + "issued_at_seconds,updated_at_seconds,expires_at_seconds,source_hazard_id,source_storm_id,source_tornado_id,"
        + "transitions,polygon_vertices,summary";
    public static final String VERIFICATION_HEADER = "record_type,id,source_id,basis_or_type,outcome,issued_at_seconds,"
        + "resolved_at_seconds,lead_seconds,eta_error_seconds,range_error_meters,brier_component,confidence01,metric,value";
    public static final String WORLD_SCALE_HEADER = "grid_sync_enabled,grid_sync_interval_ticks,grid_sync_range_blocks,grid_sync_max_columns,grid_sync_max_payload_bytes,grid_sync_sparse_enabled,grid_sync_delta_enabled,domains_enabled,domain_max_domains,domain_max_active_regions,domain_blend_distance_meters,domain_max_chunk_samples_per_step,grid_persist_last_write_nanos,grid_persist_last_read_nanos,grid_persist_last_encoded_bytes,grid_persist_max_encoded_bytes,grid_persist_last_arrays,grid_persist_last_sparse_arrays,grid_persist_columns,grid_persist_points,grid_persist_writes,grid_persist_reads";
    public static final String ENSEMBLE_HEADER = "enabled,member_count,forecast_count,position_spread_meters,spread_01,cov_xx_m2,cov_xz_m2,cov_zz_m2,arrival_probability_01,hazard_probability_01,impact_probability_01,severe_probability_01,mean_severity_01";
    public static final String ASSIMILATION_HEADER = "enabled,updates,accepted,rejected,covariance_01,spread_01,gain_01,innovation_meters,innovation_mps,environment_innovation,analyzed_temperature_anomaly_c,analyzed_moisture_anomaly_01,analyzed_pressure_anomaly_hpa,observation_source,observation_synthetic";
    public static final String CALIBRATION_HEADER = "enabled,climatology_sample_count,climatology_total_samples,climatology_mean_01,climatology_std_01,return_level_2y_01,return_level_10y_01,return_level_100y_01,verification_records,verification_resolved,brier_score,crps_score,calibration_error,probabilistic_hit_rate,probabilistic_false_alarm_rate";
    public static final String PREDICTIVE_HEADER = "enabled,issued,updated,expired,active,min_probability_01,min_confidence_01,observation_source,observation_synthetic";
    public static final String REGIMES_HEADER = "enabled,season_name,season_index,season_progress_01,year_index,hemisphere,enso_index,nao_index,monsoon_index,blocking_01,jet_regime_index,jet_speed_factor,storm_track_shift_x,storm_track_shift_z,storm_frequency_multiplier,wet_dry_index,temperature_anomaly_c,moisture_anomaly_01,wet_spell_seconds,dry_spell_seconds";
    public static final String OCEAN_HEADER = "enabled,mean_sst_anomaly_c,max_abs_sst_anomaly_c,mean_ocean_heat_transport_01,max_ocean_current_mps,mean_land_ocean_recycling_01,max_land_ocean_recycling_01,ocean_recycled_moisture_total_01";
    public static final String HYDROLOGY_HEADER = "enabled,mean_runoff_01,max_runoff_01,mean_river_flow_01,max_river_flow_01,mean_flood_storage_01,max_flood_storage_01,max_wet_spell_seconds,max_dry_spell_seconds,mean_wet_dry_memory_01,hydrology_routed_total_01,hydrology_lateral_total_01,hydrology_flood_spill_total_01";
    public static final String FIDELITY_HEADER = "fidelity_enabled,microphysics_fidelity_enabled,climatology_enabled,lp_storm_count,hp_storm_count,classic_storm_count,mean_anvil01,max_anvil01,mean_outflow01,max_outflow01,mean_precipitation_efficiency01,mean_cold_pool_coupling01,max_storm_hail_size_mm,grid_mean_hail_mass,grid_max_hail_mass,grid_mean_hail_diameter_mm,grid_max_hail_diameter_mm,grid_mean_anvil_ice01,grid_max_anvil_ice01,grid_mean_outflow01,grid_max_outflow01,max_tornado_cycle_index,active_tornado_count";
    public static final String CLIMATOLOGY_HEADER = "enabled,season01,regime01,spawn_interval_seconds,intensity_mean01,hail_propensity01,tornado_propensity01,preferred_bearing_deg,preferred_speed_mps,spawn_count,tornado_count,mean_intensity,mean_hail,track_distance_m,spawn_single,spawn_multicell,spawn_squall,spawn_bow,spawn_mcs,spawn_supercell,spawn_lp,spawn_classic,spawn_hp";
    public static final String BAROCLINIC_HEADER = "pressure_system_id,kind,stage,strength01,occlusion01,age_seconds,"
        + "front_strength01,thermal_advection01,frontogenesis01,thermal_wind_mps,jet_coupling01,baroclinic_potential01,"
        + "pressure_tendency_hpa_per_s,last_pressure_delta_hpa,dissipated";
    public static final String CONSERVATION_HEADER = "enabled,synoptic_enabled,resolved_enabled,dry_air_mass,moisture,"
        + "thermal_energy,mass_closure_error,moisture_closure_error,thermal_closure_error,boundary_mass_flux,"
        + "boundary_moisture_flux,boundary_thermal_flux,surface_moisture_flux,surface_thermal_flux,"
        + "microphysics_moisture_source,storm_handoff_moisture,synoptic_exchange_moisture,resolved_convection_moisture,"
        + "numerical_dissipation_moisture,candidate_count,trigger_count,resolved_consumed_moisture,"
        + "resolved_consumed_energy_c,observer_cape_j_per_kg,observer_cin_j_per_kg,observer_convergence01,"
        + "observer_moisture_flux_convergence01,observer_moisture01,observer_lift01,observer_score01,"
        + "observer_triggerable";
    public static final String SPATIAL_TIMELINE_HEADER = "slot_index,start_seconds,end_seconds,sample_x,sample_z,x,z,"
        + "temperature_c,pressure_hpa,humidity,cloud,wind_x_mps,wind_z_mps,cape_j_per_kg,surface_moisture,"
        + "root_zone_moisture,snow_depth_m,microphysics_rain_rate,reflectivity_dbz,surface_enabled,"
        + "terrain_enabled,microphysics_enabled";

    /** Renders a human-readable dashboard report. */
    public String toText(WeatherAppReport report) {
        require(report);
        WeatherAppReport.Scenario s = report.scenario();
        StringBuilder out = new StringBuilder(4096);
        out.append("FUZZIWEATHERPLUS WEATHER APP REPORT\n");
        out.append("schemaVersion: ")
            .append(SCHEMA_VERSION)
            .append('\n');
        out.append("scenario:\n");
        out.append("  preset=")
            .append(s.preset)
            .append(" seed=")
            .append(s.seed)
            .append(" x=")
            .append(number(s.x))
            .append(" z=")
            .append(number(s.z))
            .append('\n');
        out.append("  duration=")
            .append(s.durationSeconds)
            .append("s step=")
            .append(s.stepSeconds)
            .append("s horizon=")
            .append(number(s.horizonSeconds))
            .append("s\n");
        out.append("  timeline=")
            .append(s.timeline)
            .append(" slot=")
            .append(s.slotSeconds)
            .append("s pauseAt=")
            .append(s.pauseAtSeconds == null ? NA : s.pauseAtSeconds.toString())
            .append(" resumeAt=")
            .append(s.resumeAtSeconds == null ? NA : s.resumeAtSeconds.toString())
            .append('\n');

        out.append("effectiveConfig (")
            .append(
                report.effectiveConfig()
                    .size())
            .append("):\n");
        for (WeatherAppEffectiveConfig.Row row : report.effectiveConfig()) {
            out.append("  ")
                .append(row.key())
                .append('=')
                .append(row.effectiveValue())
                .append(" source=")
                .append(row.source())
                .append(" default=")
                .append(row.defaultValue())
                .append(" preset=")
                .append(row.presetValue())
                .append(" unit=")
                .append(oneLine(row.unit()))
                .append(" range=")
                .append(oneLine(row.range()))
                .append(" desc=")
                .append(oneLine(row.description()))
                .append('\n');
        }

        WeatherAppReport.CurrentConditions c = report.current();
        out.append("current:\n");
        out.append("  time=")
            .append(number(c.timeSeconds))
            .append("s temperature=")
            .append(number(c.temperatureCelsius))
            .append("C (")
            .append(number(c.temperatureFahrenheit))
            .append("F) dewPoint=")
            .append(number(c.dewPointCelsius))
            .append("C humidity=")
            .append(number(c.relativeHumidity))
            .append(" pressure=")
            .append(number(c.pressureHpa))
            .append("hPa\n");
        out.append("  wind=(")
            .append(number(c.windXMps))
            .append(", ")
            .append(number(c.windZMps))
            .append(")m/s speed=")
            .append(number(c.windSpeedMps))
            .append("m/s lift=")
            .append(number(c.lift01))
            .append(" CAPE=")
            .append(number(c.capeJPerKg))
            .append("J/kg CIN=")
            .append(number(c.cinJPerKg))
            .append("J/kg bulkShear=")
            .append(number(c.bulkShearMps))
            .append("m/s BRN=")
            .append(number(c.bulkRichardsonNumber))
            .append(" dominantStorm=")
            .append(oneLine(c.dominantStormName));
        if (c.dominantStormId >= 0L) out.append(" (id=")
            .append(c.dominantStormId)
            .append(')');
        out.append('\n');

        WeatherAppReport.JetSummary j = report.jet();
        out.append("jet:\n");
        out.append("  direction=")
            .append(number(j.directionDegrees))
            .append("deg axis=")
            .append(number(j.axisCrossStreamMeters))
            .append("m meander=")
            .append(number(j.meanderOffsetMeters))
            .append("m envelope=")
            .append(number(j.envelope01))
            .append(" wave=")
            .append(number(j.waveValue))
            .append(" waveFactor=")
            .append(number(j.waveFactor01))
            .append(" effectivePeak=")
            .append(number(j.effectivePeakSpeedMps))
            .append("m/s lowPressureFactor=")
            .append(number(j.lowPressureFactor01))
            .append(" seasonalFactor=")
            .append(number(j.seasonalFactor))
            .append(" streak=")
            .append(number(j.streak01))
            .append(" wind=(")
            .append(number(j.windXMps))
            .append(", ")
            .append(number(j.windZMps))
            .append(")m/s speed=")
            .append(number(j.windSpeedMps))
            .append("m/s\n");

        WeatherAppReport.ShearSummary sh = report.shear();
        out.append("shear:\n");
        out.append("  available=")
            .append(sh.available)
            .append(" bulkShear=")
            .append(number(sh.bulkShearMps))
            .append("m/s directionalShear=")
            .append(number(sh.directionalShearDegrees))
            .append("deg srhRight0to1=")
            .append(number(sh.srhRight0to1))
            .append(" srhLeft0to1=")
            .append(number(sh.srhLeft0to1))
            .append(" bunkersRight=(")
            .append(number(sh.bunkersRightXMps))
            .append(", ")
            .append(number(sh.bunkersRightZMps))
            .append(") bunkersLeft=(")
            .append(number(sh.bunkersLeftXMps))
            .append(", ")
            .append(number(sh.bunkersLeftZMps))
            .append(") preferredHand=")
            .append(sh.available && sh.preferredHand != null ? sh.preferredHand : NA)
            .append('\n');

        out.append("windProfile (")
            .append(
                report.windProfile()
                    .size())
            .append("):\n");
        for (WeatherAppReport.WindLevel level : report.windProfile()) {
            out.append("  height=")
                .append(number(level.heightMeters))
                .append("m temp=")
                .append(number(level.temperatureCelsius))
                .append("C dew=")
                .append(number(level.dewPointCelsius))
                .append("C pressure=")
                .append(number(level.pressureHpa))
                .append("hPa wind=(")
                .append(number(level.windXMps))
                .append(", ")
                .append(number(level.windZMps))
                .append(")m/s speed=")
                .append(number(level.windSpeedMps))
                .append("m/s\n");
        }

        WeatherAppReport.GridSummary gs = report.grid();
        out.append("grid (")
            .append(gs.enabled ? "enabled" : "disabled")
            .append("):\n");
        out.append("  active=")
            .append(gs.active)
            .append(" initialized=")
            .append(gs.initialized)
            .append(" width=")
            .append(gs.widthCells)
            .append(" height=")
            .append(gs.heightCells)
            .append(" levels=")
            .append(gs.levelCount)
            .append(" cellSize=")
            .append(number(gs.cellSizeMeters))
            .append("m origin=(")
            .append(number(gs.originX))
            .append(", ")
            .append(number(gs.originZ))
            .append(")m time=")
            .append(number(gs.timeSeconds))
            .append("s updates=")
            .append(gs.updateCount)
            .append('\n');
        out.append("  temperature mean=")
            .append(number(gs.meanTemperatureC))
            .append("C min=")
            .append(number(gs.minTemperatureC))
            .append("C max=")
            .append(number(gs.maxTemperatureC))
            .append("C humidity mean=")
            .append(number(gs.meanHumidity))
            .append(" min=")
            .append(number(gs.minHumidity))
            .append(" max=")
            .append(number(gs.maxHumidity))
            .append(" pressurePerturb mean=")
            .append(number(gs.meanPressurePerturbHpa))
            .append("hPa maxWind=")
            .append(number(gs.maxWindMps))
            .append("m/s maxVertical=")
            .append(number(gs.maxVerticalMps))
            .append("m/s\n");
        out.append("  cloud mean=")
            .append(number(gs.meanCloud01))
            .append(" max=")
            .append(number(gs.maxCloud01))
            .append(" coldPool mean=")
            .append(number(gs.meanColdPoolDepthMeters))
            .append("m max=")
            .append(number(gs.maxColdPoolDepthMeters))
            .append("m pbl mean=")
            .append(number(gs.meanPblDepthMeters))
            .append("m min=")
            .append(number(gs.minPblDepthMeters))
            .append("m max=")
            .append(number(gs.maxPblDepthMeters))
            .append("m cin mean=")
            .append(number(gs.meanCinJPerKg))
            .append("J/kg max=")
            .append(number(gs.maxCinJPerKg))
            .append("J/kg initiation min=")
            .append(number(gs.minInitiationFactor01))
            .append(" mean=")
            .append(number(gs.meanInitiationFactor01))
            .append('\n');
        out.append("  frontogenesisMax=")
            .append(number(gs.maxFrontogenesis01))
            .append(" jetLiftMax=")
            .append(number(gs.maxJetLift01))
            .append(" suppressedCells=")
            .append(gs.suppressedCellCount)
            .append(" feedbackStorms=")
            .append(gs.feedbackStormCount)
            .append(" feedbackCooling=")
            .append(number(gs.feedbackCoolingC))
            .append("C feedbackMoistureSink=")
            .append(number(gs.feedbackMoistureSink))
            .append(" feedbackEvapReturn=")
            .append(number(gs.feedbackEvapReturn))
            .append(" feedbackColdPoolAdded=")
            .append(number(gs.feedbackColdPoolAddedMeters))
            .append("m feedbackWindPeak=")
            .append(number(gs.feedbackWindPeakMps))
            .append("m/s\n");
        out.append("  config minInitiationFactor=")
            .append(number(gs.minInitiationFactor))
            .append(" pblMin=")
            .append(number(gs.pblMinMeters))
            .append("m pblMax=")
            .append(number(gs.pblMaxMeters))
            .append("m cinScale=")
            .append(number(gs.cinScaleJPerKg))
            .append("J/kg frontogenesisGain=")
            .append(number(gs.frontogenesisGain))
            .append(" jetLiftGain=")
            .append(number(gs.jetLiftGain))
            .append(" pressureSteering=")
            .append(number(gs.pressureSteering))
            .append(" stormCooling=")
            .append(number(gs.stormCoolingCPerSec))
            .append("C/s stormDowndraft=")
            .append(number(gs.stormDowndraftMps))
            .append("m/s\n");
        out.append("  surface enabled=")
            .append(gs.surfaceEnabled)
            .append(" cells land=")
            .append(gs.landCellCount)
            .append(" water=")
            .append(gs.waterCellCount)
            .append(" ice=")
            .append(gs.iceCellCount)
            .append(" vegetation=")
            .append(gs.vegetationCellCount)
            .append(" slope mean=")
            .append(number(gs.meanSlope01))
            .append(" max=")
            .append(number(gs.maxSlope01))
            .append(" moisture mean=")
            .append(number(gs.meanSurfaceMoisture01))
            .append(" rootMean=")
            .append(number(gs.meanRootZoneMoisture01))
            .append(" snowDepth mean=")
            .append(number(gs.meanSnowDepthMeters))
            .append("m max=")
            .append(number(gs.maxSnowDepthMeters))
            .append("m snowAlbedo mean=")
            .append(number(gs.meanSnowAlbedo01))
            .append(" surfaceAlbedo mean=")
            .append(number(gs.meanSurfaceAlbedo01))
            .append('\n');
        out.append("  radiation absorbedSolar mean=")
            .append(number(gs.meanAbsorbedSolarWm2))
            .append("W/m2 longwaveLoss mean=")
            .append(number(gs.meanLongwaveLossWm2))
            .append("W/m2 net min=")
            .append(number(gs.minNetRadiationWm2))
            .append(" mean=")
            .append(number(gs.meanNetRadiationWm2))
            .append(" max=")
            .append(number(gs.maxNetRadiationWm2))
            .append("W/m2 sensible mean=")
            .append(number(gs.meanSensibleHeatFluxWm2))
            .append("W/m2 latent mean=")
            .append(number(gs.meanLatentHeatFluxWm2))
            .append("W/m2\n");
        out.append("  terrain enabled=")
            .append(gs.terrainEnabled)
            .append(" maxOrographicLift=")
            .append(number(gs.maxOrographicLift01))
            .append(" maxRainShadow=")
            .append(number(gs.maxRainShadow01))
            .append(" maxTerrainBlocking=")
            .append(number(gs.maxTerrainBlocking01))
            .append(" maxPrecipitationProxy=")
            .append(number(gs.maxPrecipitationProxy01))
            .append('\n');
        out.append("  microphysics enabled=")
            .append(gs.microphysicsEnabled)
            .append(" cloudLiquid mean=")
            .append(number(gs.meanCloudLiquid01))
            .append(" cloudIce mean=")
            .append(number(gs.meanCloudIce01))
            .append(" rainMax=")
            .append(number(gs.maxRain01))
            .append(" snowMax=")
            .append(number(gs.maxSnow01))
            .append(" graupelMax=")
            .append(number(gs.maxGraupel01))
            .append(" precipFlux mean=")
            .append(number(gs.meanPrecipitationFlux01))
            .append(" max=")
            .append(number(gs.maxPrecipitationFlux01))
            .append(" surfaceRainMax=")
            .append(number(gs.maxSurfaceRainRate01))
            .append(" surfaceSnowMax=")
            .append(number(gs.maxSurfaceSnowRate01))
            .append('\n');
        out.append("  microphysics reflectivity mean=")
            .append(number(gs.meanReflectivityDbz))
            .append("dBZ max=")
            .append(number(gs.maxReflectivityDbz))
            .append("dBZ freezingLevel mean=")
            .append(number(gs.meanFreezingLevelMeters))
            .append("m min=")
            .append(number(gs.minFreezingLevelMeters))
            .append("m max=")
            .append(number(gs.maxFreezingLevelMeters))
            .append("m snowLevel mean=")
            .append(number(gs.meanSnowLevelMeters))
            .append("m evaporation mean=")
            .append(number(gs.meanSubCloudEvaporation01))
            .append(" max=")
            .append(number(gs.maxSubCloudEvaporation01))
            .append(" efficiency mean=")
            .append(number(gs.meanPrecipitationEfficiency01))
            .append(" max=")
            .append(number(gs.maxPrecipitationEfficiency01))
            .append('\n');

        WeatherAppReport.BoundarySummary bs = report.boundary();
        out.append("boundary (")
            .append(gs.enabled ? "enabled" : "disabled")
            .append("):\n");
        out.append("  pblMin=")
            .append(number(bs.pblMinMeters))
            .append("m mean=")
            .append(number(bs.pblMeanMeters))
            .append("m max=")
            .append(number(bs.pblMaxMeters))
            .append("m meanCin=")
            .append(number(bs.meanCinJPerKg))
            .append("J/kg maxCin=")
            .append(number(bs.maxCinJPerKg))
            .append("J/kg initiationMin=")
            .append(number(bs.minInitiationFactor01))
            .append(" initiationMean=")
            .append(number(bs.meanInitiationFactor01))
            .append(" suppressedCells=")
            .append(bs.suppressedCellCount)
            .append('\n');
        out.append("  config minInitiationFactor=")
            .append(number(bs.boundaryMinInitiationFactor))
            .append(" pblMin=")
            .append(number(bs.configPblMinMeters))
            .append("m pblMax=")
            .append(number(bs.configPblMaxMeters))
            .append("m cinScale=")
            .append(number(bs.cinScaleJPerKg))
            .append("J/kg moistureFlux=")
            .append(number(bs.moistureFluxPerHour))
            .append("/h friction=")
            .append(number(bs.frictionPerHour))
            .append("/h heating=")
            .append(number(bs.heatingCPerHour))
            .append("C/h cooling=")
            .append(number(bs.coolingCPerHour))
            .append("C/h suppressionWeight=")
            .append(number(bs.pblSuppressionWeight))
            .append('\n');

        out.append("surface (")
            .append(gs.surfaceEnabled ? "enabled" : "disabled")
            .append("):\n");
        if (!gs.surfaceEnabled) {
            out.append("  status=disabled (legacy path) enabled=false\n");
        } else {
            out.append("  status=enabled latitude=")
                .append(cfg(report, "surface.latitudeDegrees"))
                .append(" axialTilt=")
                .append(cfg(report, "surface.axialTiltDegrees"))
                .append(" solarConstant=")
                .append(cfg(report, "surface.solarConstantWm2"))
                .append("W/m2 transmissivity=")
                .append(cfg(report, "surface.clearSkyTransmissivity"))
                .append(" cloudShading=")
                .append(cfg(report, "surface.cloudShadingFraction"))
                .append(" cloudLongwaveReduction=")
                .append(cfg(report, "surface.cloudLongwaveReduction"))
                .append(" longwaveCooling=")
                .append(cfg(report, "surface.longwaveCoolingWm2"))
                .append("W/m2 thermalResponse=")
                .append(cfg(report, "surface.thermalResponseCPerHourPerWm2"))
                .append("C/h per W/m2\n");
            out.append("  heatCapacity land=")
                .append(cfg(report, "surface.landHeatCapacityFactor"))
                .append(" water=")
                .append(cfg(report, "surface.waterHeatCapacityFactor"))
                .append(" ice=")
                .append(cfg(report, "surface.iceHeatCapacityFactor"))
                .append(" sensibleFraction=")
                .append(cfg(report, "surface.sensibleFraction"))
                .append(" latentFraction=")
                .append(cfg(report, "surface.latentFraction"))
                .append(" snowAlbedoMax=")
                .append(cfg(report, "surface.snowAlbedoMax"))
                .append(" snowFullDepth=")
                .append(cfg(report, "surface.snowFullDepthMeters"))
                .append("m snowGain=")
                .append(cfg(report, "surface.snowGainMetersPerSecond"))
                .append("m/s snowMelt=")
                .append(cfg(report, "surface.snowMeltMetersPerSecond"))
                .append("m/s windBreezeGain=")
                .append(cfg(report, "surface.windBreezeGainMpsPerK"))
                .append("m/s per K\n");
            out.append("  metrics landCells=")
                .append(gs.landCellCount)
                .append(" waterCells=")
                .append(gs.waterCellCount)
                .append(" iceCells=")
                .append(gs.iceCellCount)
                .append(" vegetationCells=")
                .append(gs.vegetationCellCount)
                .append(" meanSlope=")
                .append(number(gs.meanSlope01))
                .append(" maxSlope=")
                .append(number(gs.maxSlope01))
                .append(" meanSurfaceMoisture=")
                .append(number(gs.meanSurfaceMoisture01))
                .append(" meanRootMoisture=")
                .append(number(gs.meanRootZoneMoisture01))
                .append(" meanSnowDepth=")
                .append(number(gs.meanSnowDepthMeters))
                .append("m maxSnowDepth=")
                .append(number(gs.maxSnowDepthMeters))
                .append("m meanSnowAlbedo=")
                .append(number(gs.meanSnowAlbedo01))
                .append(" meanSurfaceAlbedo=")
                .append(number(gs.meanSurfaceAlbedo01))
                .append('\n');
            out.append("  radiation meanAbsorbedSolar=")
                .append(number(gs.meanAbsorbedSolarWm2))
                .append("W/m2 meanLongwaveLoss=")
                .append(number(gs.meanLongwaveLossWm2))
                .append("W/m2 netMin=")
                .append(number(gs.minNetRadiationWm2))
                .append(" netMean=")
                .append(number(gs.meanNetRadiationWm2))
                .append(" netMax=")
                .append(number(gs.maxNetRadiationWm2))
                .append("W/m2 meanSensible=")
                .append(number(gs.meanSensibleHeatFluxWm2))
                .append("W/m2 meanLatent=")
                .append(number(gs.meanLatentHeatFluxWm2))
                .append("W/m2\n");
        }

        out.append("terrain (")
            .append(gs.terrainEnabled ? "enabled" : "disabled")
            .append("):\n");
        if (!gs.terrainEnabled) {
            out.append("  status=disabled (legacy path) enabled=false\n");
        } else {
            out.append("  status=enabled orographicLiftGain=")
                .append(cfg(report, "terrain.orographicLiftGain"))
                .append(" orographicCloudGain=")
                .append(cfg(report, "terrain.orographicCloudGain"))
                .append(" rainShadowDryingGain=")
                .append(cfg(report, "terrain.rainShadowDryingGain"))
                .append(" blockingStrength=")
                .append(cfg(report, "terrain.blockingStrength"))
                .append(" terrainSteeringWeight=")
                .append(cfg(report, "terrain.terrainSteeringWeight"))
                .append(" elevationLapseKPerMeter=")
                .append(cfg(report, "terrain.elevationLapseKPerMeter"))
                .append(" maxElevationMeters=")
                .append(cfg(report, "terrain.maxElevationMeters"))
                .append("m orographicWindScaleMps=")
                .append(cfg(report, "terrain.orographicWindScaleMps"))
                .append("m/s\n");
            out.append("  metrics maxOrographicLift=")
                .append(number(gs.maxOrographicLift01))
                .append(" maxRainShadow=")
                .append(number(gs.maxRainShadow01))
                .append(" maxTerrainBlocking=")
                .append(number(gs.maxTerrainBlocking01))
                .append(" maxPrecipitationProxy=")
                .append(number(gs.maxPrecipitationProxy01))
                .append(" meanSlope=")
                .append(number(gs.meanSlope01))
                .append(" maxSlope=")
                .append(number(gs.maxSlope01))
                .append('\n');
        }

        out.append("microphysics (")
            .append(gs.microphysicsEnabled ? "enabled" : "disabled")
            .append("):\n");
        if (!gs.microphysicsEnabled) {
            out.append("  status=disabled (legacy path) enabled=false\n");
        } else {
            out.append("  status=enabled autoconversion=")
                .append(cfg(report, "microphysics.autoconversionPerSecond"))
                .append("/s threshold=")
                .append(cfg(report, "microphysics.autoconversionThreshold"))
                .append(" accretion=")
                .append(cfg(report, "microphysics.accretionPerSecond"))
                .append("/s riming=")
                .append(cfg(report, "microphysics.rimingPerSecond"))
                .append("/s graupelFraction=")
                .append(cfg(report, "microphysics.graupelFraction"))
                .append(" evaporation=")
                .append(cfg(report, "microphysics.evaporationPerSecond"))
                .append("/s evaporationRhThreshold=")
                .append(cfg(report, "microphysics.evaporationRhThreshold"))
                .append(" freezingLevel=")
                .append(cfg(report, "microphysics.freezingLevelC"))
                .append("C coldPhaseRange=")
                .append(cfg(report, "microphysics.coldPhaseRangeC"))
                .append("C\n");
            out.append("  metrics meanCloudLiquid=")
                .append(number(gs.meanCloudLiquid01))
                .append(" meanCloudIce=")
                .append(number(gs.meanCloudIce01))
                .append(" maxRain=")
                .append(number(gs.maxRain01))
                .append(" maxSnow=")
                .append(number(gs.maxSnow01))
                .append(" maxGraupel=")
                .append(number(gs.maxGraupel01))
                .append(" meanPrecipFlux=")
                .append(number(gs.meanPrecipitationFlux01))
                .append(" maxPrecipFlux=")
                .append(number(gs.maxPrecipitationFlux01))
                .append(" maxSurfaceRain=")
                .append(number(gs.maxSurfaceRainRate01))
                .append(" maxSurfaceSnow=")
                .append(number(gs.maxSurfaceSnowRate01))
                .append('\n');
            out.append("  metrics meanReflectivity=")
                .append(number(gs.meanReflectivityDbz))
                .append("dBZ maxReflectivity=")
                .append(number(gs.maxReflectivityDbz))
                .append("dBZ meanFreezingLevel=")
                .append(number(gs.meanFreezingLevelMeters))
                .append("m minFreezingLevel=")
                .append(number(gs.minFreezingLevelMeters))
                .append("m maxFreezingLevel=")
                .append(number(gs.maxFreezingLevelMeters))
                .append("m meanSnowLevel=")
                .append(number(gs.meanSnowLevelMeters))
                .append("m meanEvaporation=")
                .append(number(gs.meanSubCloudEvaporation01))
                .append(" maxEvaporation=")
                .append(number(gs.maxSubCloudEvaporation01))
                .append(" meanEfficiency=")
                .append(number(gs.meanPrecipitationEfficiency01))
                .append(" maxEfficiency=")
                .append(number(gs.maxPrecipitationEfficiency01))
                .append('\n');
        }

        out.append("gridProfile (")
            .append(
                report.gridProfile()
                    .size())
            .append("):\n");
        for (WeatherAppReport.GridLevelRow row : report.gridProfile()) {
            out.append("  level=")
                .append(row.levelIndex)
                .append(" height=")
                .append(number(row.heightMeters))
                .append("m temp=")
                .append(number(row.temperatureC))
                .append("C dew=")
                .append(number(row.dewPointC))
                .append("C pressure=")
                .append(number(row.pressureHpa))
                .append("hPa humidity=")
                .append(number(row.humidity))
                .append(" wind=(")
                .append(number(row.windXMps))
                .append(", ")
                .append(number(row.windZMps))
                .append(")m/s cloud=")
                .append(number(row.cloud01))
                .append(" columnFrontogenesis=")
                .append(number(row.columnFrontogenesis01))
                .append(" columnJetLift=")
                .append(number(row.columnJetLift01))
                .append(" columnFrontLift=")
                .append(number(row.columnFrontLift01))
                .append(" coldPoolDepth=")
                .append(number(row.coldPoolDepthMeters))
                .append("m elevation=")
                .append(number(row.elevationMeters))
                .append("m surfaceType=")
                .append(csvOrNa(row.surfaceType))
                .append(" slope=")
                .append(number(row.slope01))
                .append(" vegetation=")
                .append(number(row.vegetation01))
                .append(" surfaceMoisture=")
                .append(number(row.surfaceMoisture01))
                .append(" rootMoisture=")
                .append(number(row.rootZoneMoisture01))
                .append(" snowDepth=")
                .append(number(row.snowDepthMeters))
                .append("m snowAlbedo=")
                .append(number(row.snowAlbedo01))
                .append(" surfaceAlbedo=")
                .append(number(row.surfaceAlbedo01))
                .append(" absorbedSolar=")
                .append(number(row.absorbedSolarWm2))
                .append("W/m2 longwaveLoss=")
                .append(number(row.longwaveLossWm2))
                .append("W/m2 netRadiation=")
                .append(number(row.netRadiationWm2))
                .append("W/m2 sensible=")
                .append(number(row.sensibleHeatFluxWm2))
                .append("W/m2 latent=")
                .append(number(row.latentHeatFluxWm2))
                .append("W/m2 orographicLift=")
                .append(number(row.orographicLift01))
                .append(" rainShadow=")
                .append(number(row.rainShadow01))
                .append(" terrainBlocking=")
                .append(number(row.terrainBlocking01))
                .append(" precipProxy=")
                .append(number(row.precipitationProxy01))
                .append(" cloudLiquid=")
                .append(number(row.cloudLiquid01))
                .append(" cloudIce=")
                .append(number(row.cloudIce01))
                .append(" rain=")
                .append(number(row.rain01))
                .append(" snow=")
                .append(number(row.snow01))
                .append(" graupel=")
                .append(number(row.graupel01))
                .append(" columnPrecipFlux=")
                .append(number(row.columnPrecipitationFlux01))
                .append(" columnSurfaceRain=")
                .append(number(row.columnSurfaceRainRate01))
                .append(" columnSurfaceSnow=")
                .append(number(row.columnSurfaceSnowRate01))
                .append(" columnReflectivity=")
                .append(number(row.columnReflectivityDbz))
                .append("dBZ columnFreezingLevel=")
                .append(number(row.columnFreezingLevelMeters))
                .append("m columnSnowLevel=")
                .append(number(row.columnSnowLevelMeters))
                .append("m columnEvaporation=")
                .append(number(row.columnSubCloudEvaporation01))
                .append(" columnEfficiency=")
                .append(number(row.columnPrecipitationEfficiency01))
                .append('\n');
        }

        out.append("stormFeedback (")
            .append(
                report.stormFeedback()
                    .size())
            .append("):\n");
        for (WeatherAppReport.StormFeedbackRow row : report.stormFeedback()) {
            out.append("  stormId=")
                .append(row.stormId)
                .append(" x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" radius=")
                .append(number(row.radiusMeters))
                .append("m precipitation=")
                .append(number(row.precipitation01))
                .append(" downdraft=")
                .append(number(row.downdraft01))
                .append(" coldPoolStrength=")
                .append(number(row.coldPoolStrength01))
                .append('\n');
        }

        out.append("pressureSystems (")
            .append(
                report.pressureSystems()
                    .size())
            .append("):\n");
        for (WeatherAppReport.PressureRow row : report.pressureSystems()) {
            out.append("  id=")
                .append(row.id)
                .append(" kind=")
                .append(oneLine(row.kind))
                .append(" x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" radius=")
                .append(number(row.radiusMeters))
                .append("m delta=")
                .append(number(row.deltaHpa))
                .append("hPa\n");
        }

        out.append("fronts (")
            .append(
                report.fronts()
                    .size())
            .append("):\n");
        for (WeatherAppReport.FrontRow row : report.fronts()) {
            out.append("  x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" strength=")
                .append(number(row.strength))
                .append(" kind=")
                .append(oneLine(row.kind))
                .append(" liftAtObserver=")
                .append(number(row.liftAtObserver))
                .append('\n');
        }

        out.append("storms (")
            .append(
                report.storms()
                    .size())
            .append("):\n");
        for (WeatherAppReport.StormRow row : report.storms()) {
            out.append("  id=")
                .append(row.id)
                .append(" mode=")
                .append(oneLine(row.mode))
                .append(" stage=")
                .append(oneLine(row.stage))
                .append(" x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" velocity=")
                .append(number(row.velocityMps))
                .append(" radius=")
                .append(number(row.radiusMeters))
                .append(" intensity=")
                .append(number(row.intensity))
                .append(" active=")
                .append(row.active)
                .append(" simulated=")
                .append(row.simulated)
                .append(" moverHand=")
                .append(oneLine(row.moverHand))
                .append(" rotation=")
                .append(number(row.rotation))
                .append(" srh0to1=")
                .append(number(row.srh0to1))
                .append('\n');
        }

        out.append("tornadoes (")
            .append(
                report.tornadoes()
                    .size())
            .append("):\n");
        for (WeatherAppReport.TornadoRow row : report.tornadoes()) {
            out.append("  id=")
                .append(row.id)
                .append(" parent=")
                .append(row.parentStormId)
                .append(" x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" stage=")
                .append(oneLine(row.stage))
                .append(" strength=")
                .append(number(row.strength))
                .append(" wind=")
                .append(number(row.windMps))
                .append("m/s peakWind=")
                .append(number(row.peakWindMps))
                .append("m/s efProxy=")
                .append(oneLine(row.efProxy))
                .append(" simulated=")
                .append(row.simulated)
                .append(" age=")
                .append(number(row.ageSeconds))
                .append("s\n");
        }

        out.append("timeline (")
            .append(
                report.timeline()
                    .size())
            .append("):\n");
        for (WeatherAppReport.TimelineSlot slot : report.timeline()) {
            out.append("  slot=")
                .append(slot.slotIndex)
                .append(" start=")
                .append(number(slot.startSeconds))
                .append(" end=")
                .append(number(slot.endSeconds))
                .append(" observerPresent=")
                .append(slot.observerPresent)
                .append(" samples=")
                .append(slot.sampleCount)
                .append(" minTemp=")
                .append(number(slot.minTemperatureCelsius))
                .append(" maxTemp=")
                .append(number(slot.maxTemperatureCelsius))
                .append(" maxWind=")
                .append(number(slot.maxWindSpeedMps))
                .append(" maxJet=")
                .append(number(slot.maxJetSpeedMps))
                .append(" activeStorms=")
                .append(slot.activeStormCount < 0 ? NA : Integer.toString(slot.activeStormCount))
                .append(" maxIntensity=")
                .append(number(slot.maxStormIntensity))
                .append(" stormIds=")
                .append(idsText(slot.stormIds, slot.sampleCount))
                .append(" tornadoIds=")
                .append(idsText(slot.tornadoIds, slot.sampleCount))
                .append(" gridActive=")
                .append(slot.gridActive)
                .append(" maxFrontogenesis=")
                .append(number(slot.maxFrontogenesis01))
                .append(" maxJetLift=")
                .append(number(slot.maxJetLift01))
                .append(" minInitiationFactor=")
                .append(number(slot.minInitiationFactor01))
                .append(" maxCin=")
                .append(number(slot.maxCinJPerKg))
                .append(" maxColdPool=")
                .append(number(slot.maxColdPoolDepthMeters))
                .append(" maxCloud=")
                .append(number(slot.maxCloud01))
                .append(" minNetRadiation=")
                .append(number(slot.minNetRadiationWm2))
                .append(" maxNetRadiation=")
                .append(number(slot.maxNetRadiationWm2))
                .append(" maxSnowDepth=")
                .append(number(slot.maxSnowDepthMeters))
                .append(" maxOrographicLift=")
                .append(number(slot.maxOrographicLift01))
                .append(" maxRainShadow=")
                .append(number(slot.maxRainShadow01))
                .append(" maxTerrainBlocking=")
                .append(number(slot.maxTerrainBlocking01))
                .append(" maxPrecipitationProxy=")
                .append(number(slot.maxPrecipitationProxy01))
                .append(" maxRain=")
                .append(number(slot.maxRain01))
                .append(" maxSnow=")
                .append(number(slot.maxSnow01))
                .append(" maxGraupel=")
                .append(number(slot.maxGraupel01))
                .append(" maxReflectivity=")
                .append(number(slot.maxReflectivityDbz))
                .append("dBZ maxSubCloudEvaporation=")
                .append(number(slot.maxSubCloudEvaporation01))
                .append(" meanPrecipitationEfficiency=")
                .append(number(slot.meanPrecipitationEfficiency01))
                .append(" minFreezingLevel=")
                .append(number(slot.minFreezingLevelMeters))
                .append("m maxFreezingLevel=")
                .append(number(slot.maxFreezingLevelMeters))
                .append("m")
                .append('\n');
        }

        out.append("outlook (")
            .append(
                report.outlook()
                    .size())
            .append("):\n");
        for (WeatherAppReport.OutlookRow row : report.outlook()) {
            out.append("  stormId=")
                .append(row.stormId)
                .append(" basis=")
                .append(oneLine(row.basis))
                .append(" hazard=")
                .append(oneLine(row.hazard))
                .append(" bearing=")
                .append(number(row.bearingDegrees))
                .append("deg range=")
                .append(number(row.rangeBlocks))
                .append(" eta=")
                .append(etaText(row.etaSeconds))
                .append(" simulated=")
                .append(row.simulated)
                .append(" summary=")
                .append(oneLine(row.summary))
                .append('\n');
        }

        appendHazardsText(out, report);
        appendWarningsText(out, report);
        appendUncertaintyText(out, report);
        appendVerificationText(out, report);
        appendLightningText(out, report);
        appendM63bText(out, report);
        appendM63cText(out, report);
        appendM63dText(out, report);
        appendM63eText(out, report);
        appendM63fText(out, report);
        appendM63gText(out, report);

        out.append("events (")
            .append(
                report.events()
                    .size())
            .append("):\n");
        for (WeatherAppReport.EventRow row : report.events()) {
            out.append("  time=")
                .append(number(row.timeSeconds))
                .append("s type=")
                .append(oneLine(row.type))
                .append(" storm=")
                .append(row.stormId)
                .append(" other=")
                .append(row.otherStormId)
                .append(" x=")
                .append(number(row.x))
                .append(" z=")
                .append(number(row.z))
                .append(" detail=")
                .append(oneLine(row.detail))
                .append('\n');
        }

        out.append("notes (")
            .append(
                report.notes()
                    .size())
            .append("):\n");
        for (String note : report.notes()) {
            out.append("  - ")
                .append(oneLine(note))
                .append('\n');
        }
        return out.toString();
    }

    /** Renders a stable, pretty-printed JSON document. */
    public String toJson(WeatherAppReport report) {
        require(report);
        Json json = new Json();
        json.beginObject();
        json.name("schemaVersion")
            .value(SCHEMA_VERSION);

        WeatherAppReport.Scenario s = report.scenario();
        json.name("scenario")
            .beginObject();
        json.name("preset")
            .value(s.preset);
        json.name("seed")
            .value(s.seed);
        json.name("x")
            .value(s.x);
        json.name("z")
            .value(s.z);
        json.name("durationSeconds")
            .value(s.durationSeconds);
        json.name("stepSeconds")
            .value(s.stepSeconds);
        json.name("horizonSeconds")
            .value(s.horizonSeconds);
        json.name("timeline")
            .value(s.timeline);
        json.name("slotSeconds")
            .value(s.slotSeconds);
        if (s.pauseAtSeconds == null) json.name("pauseAtSeconds")
            .nullValue();
        else json.name("pauseAtSeconds")
            .value(s.pauseAtSeconds.longValue());
        if (s.resumeAtSeconds == null) json.name("resumeAtSeconds")
            .nullValue();
        else json.name("resumeAtSeconds")
            .value(s.resumeAtSeconds.longValue());
        json.endObject();

        json.name("effectiveConfig")
            .beginArray();
        for (WeatherAppEffectiveConfig.Row row : report.effectiveConfig()) {
            json.beginObject();
            json.name("key")
                .value(row.key());
            json.name("effectiveValue")
                .value(row.effectiveValue());
            json.name("defaultValue")
                .value(row.defaultValue());
            json.name("presetValue")
                .value(row.presetValue());
            json.name("source")
                .value(row.source());
            json.name("unit")
                .value(row.unit());
            json.name("range")
                .value(row.range());
            json.name("description")
                .value(row.description());
            json.endObject();
        }
        json.endArray();

        WeatherAppReport.CurrentConditions c = report.current();
        json.name("current")
            .beginObject();
        json.name("timeSeconds")
            .value(c.timeSeconds);
        json.name("temperatureCelsius")
            .value(c.temperatureCelsius);
        json.name("temperatureFahrenheit")
            .value(c.temperatureFahrenheit);
        json.name("dewPointCelsius")
            .value(c.dewPointCelsius);
        json.name("relativeHumidity")
            .value(c.relativeHumidity);
        json.name("pressureHpa")
            .value(c.pressureHpa);
        json.name("windXMps")
            .value(c.windXMps);
        json.name("windZMps")
            .value(c.windZMps);
        json.name("windSpeedMps")
            .value(c.windSpeedMps);
        json.name("lift01")
            .value(c.lift01);
        json.name("capeJPerKg")
            .value(c.capeJPerKg);
        json.name("cinJPerKg")
            .value(c.cinJPerKg);
        json.name("bulkShearMps")
            .value(c.bulkShearMps);
        json.name("bulkRichardsonNumber")
            .value(c.bulkRichardsonNumber);
        if (c.dominantStormId >= 0L) json.name("dominantStormId")
            .value(c.dominantStormId);
        else json.name("dominantStormId")
            .nullValue();
        json.name("dominantStormName")
            .value(c.dominantStormName);
        json.endObject();

        WeatherAppReport.JetSummary j = report.jet();
        json.name("jet")
            .beginObject();
        json.name("directionDegrees")
            .value(j.directionDegrees);
        json.name("horizontalCoordinateMeters")
            .value(j.horizontalCoordinateMeters);
        json.name("crossStreamCoordinateMeters")
            .value(j.crossStreamCoordinateMeters);
        json.name("axisCrossStreamMeters")
            .value(j.axisCrossStreamMeters);
        json.name("meanderOffsetMeters")
            .value(j.meanderOffsetMeters);
        json.name("crossStreamOffsetMeters")
            .value(j.crossStreamOffsetMeters);
        json.name("envelope01")
            .value(j.envelope01);
        json.name("wavePhaseRadians")
            .value(j.wavePhaseRadians);
        json.name("waveValue")
            .value(j.waveValue);
        json.name("waveFactor01")
            .value(j.waveFactor01);
        json.name("lowPressureFactor01")
            .value(j.lowPressureFactor01);
        json.name("seasonalFactor")
            .value(j.seasonalFactor);
        json.name("intensityScale")
            .value(j.intensityScale);
        json.name("effectivePeakSpeedMps")
            .value(j.effectivePeakSpeedMps);
        json.name("streak01")
            .value(j.streak01);
        json.name("windXMps")
            .value(j.windXMps);
        json.name("windZMps")
            .value(j.windZMps);
        json.name("windSpeedMps")
            .value(j.windSpeedMps);
        json.endObject();

        json.name("windProfile")
            .beginArray();
        for (WeatherAppReport.WindLevel level : report.windProfile()) {
            json.beginObject();
            json.name("heightMeters")
                .value(level.heightMeters);
            json.name("temperatureCelsius")
                .value(level.temperatureCelsius);
            json.name("dewPointCelsius")
                .value(level.dewPointCelsius);
            json.name("pressureHpa")
                .value(level.pressureHpa);
            json.name("windXMps")
                .value(level.windXMps);
            json.name("windZMps")
                .value(level.windZMps);
            json.name("windSpeedMps")
                .value(level.windSpeedMps);
            json.endObject();
        }
        json.endArray();

        WeatherAppReport.ShearSummary sh = report.shear();
        json.name("shear")
            .beginObject();
        json.name("available")
            .value(sh.available);
        json.name("bulkShearMps")
            .value(sh.bulkShearMps);
        json.name("directionalShearDegrees")
            .value(sh.directionalShearDegrees);
        json.name("srhRight0to1")
            .value(sh.srhRight0to1);
        json.name("srhLeft0to1")
            .value(sh.srhLeft0to1);
        json.name("bunkersRightXMps")
            .value(sh.bunkersRightXMps);
        json.name("bunkersRightZMps")
            .value(sh.bunkersRightZMps);
        json.name("bunkersLeftXMps")
            .value(sh.bunkersLeftXMps);
        json.name("bunkersLeftZMps")
            .value(sh.bunkersLeftZMps);
        if (sh.available && sh.preferredHand != null) json.name("preferredHand")
            .value(sh.preferredHand);
        else json.name("preferredHand")
            .nullValue();
        json.endObject();

        WeatherAppReport.GridSummary gs = report.grid();
        json.name("grid")
            .beginObject();
        json.name("enabled")
            .value(gs.enabled);
        json.name("initialized")
            .value(gs.initialized);
        json.name("active")
            .value(gs.active);
        json.name("widthCells")
            .value(gs.widthCells);
        json.name("heightCells")
            .value(gs.heightCells);
        json.name("levelCount")
            .value(gs.levelCount);
        json.name("cellSizeMeters")
            .value(gs.cellSizeMeters);
        json.name("originX")
            .value(gs.originX);
        json.name("originZ")
            .value(gs.originZ);
        json.name("timeSeconds")
            .value(gs.timeSeconds);
        json.name("updateCount")
            .value(gs.updateCount);
        json.name("meanTemperatureC")
            .value(gs.meanTemperatureC);
        json.name("minTemperatureC")
            .value(gs.minTemperatureC);
        json.name("maxTemperatureC")
            .value(gs.maxTemperatureC);
        json.name("meanHumidity")
            .value(gs.meanHumidity);
        json.name("minHumidity")
            .value(gs.minHumidity);
        json.name("maxHumidity")
            .value(gs.maxHumidity);
        json.name("meanPressurePerturbHpa")
            .value(gs.meanPressurePerturbHpa);
        json.name("maxWindMps")
            .value(gs.maxWindMps);
        json.name("meanCloud01")
            .value(gs.meanCloud01);
        json.name("maxCloud01")
            .value(gs.maxCloud01);
        json.name("meanColdPoolDepthMeters")
            .value(gs.meanColdPoolDepthMeters);
        json.name("maxColdPoolDepthMeters")
            .value(gs.maxColdPoolDepthMeters);
        json.name("meanPblDepthMeters")
            .value(gs.meanPblDepthMeters);
        json.name("minPblDepthMeters")
            .value(gs.minPblDepthMeters);
        json.name("maxPblDepthMeters")
            .value(gs.maxPblDepthMeters);
        json.name("meanCinJPerKg")
            .value(gs.meanCinJPerKg);
        json.name("maxCinJPerKg")
            .value(gs.maxCinJPerKg);
        json.name("minInitiationFactor01")
            .value(gs.minInitiationFactor01);
        json.name("meanInitiationFactor01")
            .value(gs.meanInitiationFactor01);
        json.name("maxFrontogenesis01")
            .value(gs.maxFrontogenesis01);
        json.name("maxJetLift01")
            .value(gs.maxJetLift01);
        json.name("maxVerticalMps")
            .value(gs.maxVerticalMps);
        json.name("suppressedCellCount")
            .value(gs.suppressedCellCount);
        json.name("feedbackStormCount")
            .value(gs.feedbackStormCount);
        json.name("feedbackMoistureSink")
            .value(gs.feedbackMoistureSink);
        json.name("feedbackCoolingC")
            .value(gs.feedbackCoolingC);
        json.name("feedbackEvapReturn")
            .value(gs.feedbackEvapReturn);
        json.name("feedbackColdPoolAddedMeters")
            .value(gs.feedbackColdPoolAddedMeters);
        json.name("feedbackWindPeakMps")
            .value(gs.feedbackWindPeakMps);
        json.name("minInitiationFactor")
            .value(gs.minInitiationFactor);
        json.name("pblMinMeters")
            .value(gs.pblMinMeters);
        json.name("pblMaxMeters")
            .value(gs.pblMaxMeters);
        json.name("cinScaleJPerKg")
            .value(gs.cinScaleJPerKg);
        json.name("frontogenesisGain")
            .value(gs.frontogenesisGain);
        json.name("jetLiftGain")
            .value(gs.jetLiftGain);
        json.name("pressureSteering")
            .value(gs.pressureSteering);
        json.name("stormCoolingCPerSec")
            .value(gs.stormCoolingCPerSec);
        json.name("stormDowndraftMps")
            .value(gs.stormDowndraftMps);
        json.name("surfaceEnabled")
            .value(gs.surfaceEnabled);
        json.name("terrainEnabled")
            .value(gs.terrainEnabled);
        json.name("landCellCount")
            .value(gs.landCellCount);
        json.name("waterCellCount")
            .value(gs.waterCellCount);
        json.name("iceCellCount")
            .value(gs.iceCellCount);
        json.name("vegetationCellCount")
            .value(gs.vegetationCellCount);
        json.name("meanSlope01")
            .value(gs.meanSlope01);
        json.name("maxSlope01")
            .value(gs.maxSlope01);
        json.name("meanSurfaceMoisture01")
            .value(gs.meanSurfaceMoisture01);
        json.name("meanRootZoneMoisture01")
            .value(gs.meanRootZoneMoisture01);
        json.name("meanSnowDepthMeters")
            .value(gs.meanSnowDepthMeters);
        json.name("maxSnowDepthMeters")
            .value(gs.maxSnowDepthMeters);
        json.name("meanSnowAlbedo01")
            .value(gs.meanSnowAlbedo01);
        json.name("meanSurfaceAlbedo01")
            .value(gs.meanSurfaceAlbedo01);
        json.name("meanAbsorbedSolarWm2")
            .value(gs.meanAbsorbedSolarWm2);
        json.name("meanLongwaveLossWm2")
            .value(gs.meanLongwaveLossWm2);
        json.name("minNetRadiationWm2")
            .value(gs.minNetRadiationWm2);
        json.name("meanNetRadiationWm2")
            .value(gs.meanNetRadiationWm2);
        json.name("maxNetRadiationWm2")
            .value(gs.maxNetRadiationWm2);
        json.name("meanSensibleHeatFluxWm2")
            .value(gs.meanSensibleHeatFluxWm2);
        json.name("meanLatentHeatFluxWm2")
            .value(gs.meanLatentHeatFluxWm2);
        json.name("maxOrographicLift01")
            .value(gs.maxOrographicLift01);
        json.name("maxRainShadow01")
            .value(gs.maxRainShadow01);
        json.name("maxTerrainBlocking01")
            .value(gs.maxTerrainBlocking01);
        json.name("maxPrecipitationProxy01")
            .value(gs.maxPrecipitationProxy01);
        json.name("microphysicsEnabled")
            .value(gs.microphysicsEnabled);
        json.name("meanCloudLiquid01")
            .value(gs.meanCloudLiquid01);
        json.name("meanCloudIce01")
            .value(gs.meanCloudIce01);
        json.name("maxRain01")
            .value(gs.maxRain01);
        json.name("maxSnow01")
            .value(gs.maxSnow01);
        json.name("maxGraupel01")
            .value(gs.maxGraupel01);
        json.name("meanPrecipitationFlux01")
            .value(gs.meanPrecipitationFlux01);
        json.name("maxPrecipitationFlux01")
            .value(gs.maxPrecipitationFlux01);
        json.name("maxSurfaceRainRate01")
            .value(gs.maxSurfaceRainRate01);
        json.name("maxSurfaceSnowRate01")
            .value(gs.maxSurfaceSnowRate01);
        json.name("meanReflectivityDbz")
            .value(gs.meanReflectivityDbz);
        json.name("maxReflectivityDbz")
            .value(gs.maxReflectivityDbz);
        json.name("meanFreezingLevelMeters")
            .value(gs.meanFreezingLevelMeters);
        json.name("minFreezingLevelMeters")
            .value(gs.minFreezingLevelMeters);
        json.name("maxFreezingLevelMeters")
            .value(gs.maxFreezingLevelMeters);
        json.name("meanSnowLevelMeters")
            .value(gs.meanSnowLevelMeters);
        json.name("meanSubCloudEvaporation01")
            .value(gs.meanSubCloudEvaporation01);
        json.name("maxSubCloudEvaporation01")
            .value(gs.maxSubCloudEvaporation01);
        json.name("meanPrecipitationEfficiency01")
            .value(gs.meanPrecipitationEfficiency01);
        json.name("maxPrecipitationEfficiency01")
            .value(gs.maxPrecipitationEfficiency01);
        json.endObject();

        WeatherAppReport.BoundarySummary bs = report.boundary();
        json.name("boundary")
            .beginObject();
        json.name("pblMinMeters")
            .value(bs.pblMinMeters);
        json.name("pblMeanMeters")
            .value(bs.pblMeanMeters);
        json.name("pblMaxMeters")
            .value(bs.pblMaxMeters);
        json.name("meanCinJPerKg")
            .value(bs.meanCinJPerKg);
        json.name("maxCinJPerKg")
            .value(bs.maxCinJPerKg);
        json.name("minInitiationFactor01")
            .value(bs.minInitiationFactor01);
        json.name("meanInitiationFactor01")
            .value(bs.meanInitiationFactor01);
        json.name("suppressedCellCount")
            .value(bs.suppressedCellCount);
        json.name("boundaryMinInitiationFactor")
            .value(bs.boundaryMinInitiationFactor);
        json.name("configPblMinMeters")
            .value(bs.configPblMinMeters);
        json.name("configPblMaxMeters")
            .value(bs.configPblMaxMeters);
        json.name("cinScaleJPerKg")
            .value(bs.cinScaleJPerKg);
        json.name("moistureFluxPerHour")
            .value(bs.moistureFluxPerHour);
        json.name("frictionPerHour")
            .value(bs.frictionPerHour);
        json.name("heatingCPerHour")
            .value(bs.heatingCPerHour);
        json.name("coolingCPerHour")
            .value(bs.coolingCPerHour);
        json.name("pblSuppressionWeight")
            .value(bs.pblSuppressionWeight);
        json.endObject();

        json.name("surface")
            .beginObject();
        json.name("enabled")
            .value(gs.surfaceEnabled);
        json.name("latitudeDegrees")
            .value(cfgDouble(report, "surface.latitudeDegrees"));
        json.name("axialTiltDegrees")
            .value(cfgDouble(report, "surface.axialTiltDegrees"));
        json.name("solarConstantWm2")
            .value(cfgDouble(report, "surface.solarConstantWm2"));
        json.name("clearSkyTransmissivity")
            .value(cfgDouble(report, "surface.clearSkyTransmissivity"));
        json.name("cloudShadingFraction")
            .value(cfgDouble(report, "surface.cloudShadingFraction"));
        json.name("cloudLongwaveReduction")
            .value(cfgDouble(report, "surface.cloudLongwaveReduction"));
        json.name("longwaveCoolingWm2")
            .value(cfgDouble(report, "surface.longwaveCoolingWm2"));
        json.name("thermalResponseCPerHourPerWm2")
            .value(cfgDouble(report, "surface.thermalResponseCPerHourPerWm2"));
        json.name("landHeatCapacityFactor")
            .value(cfgDouble(report, "surface.landHeatCapacityFactor"));
        json.name("waterHeatCapacityFactor")
            .value(cfgDouble(report, "surface.waterHeatCapacityFactor"));
        json.name("iceHeatCapacityFactor")
            .value(cfgDouble(report, "surface.iceHeatCapacityFactor"));
        json.name("sensibleFraction")
            .value(cfgDouble(report, "surface.sensibleFraction"));
        json.name("latentFraction")
            .value(cfgDouble(report, "surface.latentFraction"));
        json.name("snowAlbedoMax")
            .value(cfgDouble(report, "surface.snowAlbedoMax"));
        json.name("snowFullDepthMeters")
            .value(cfgDouble(report, "surface.snowFullDepthMeters"));
        json.name("snowGainMetersPerSecond")
            .value(cfgDouble(report, "surface.snowGainMetersPerSecond"));
        json.name("snowMeltMetersPerSecond")
            .value(cfgDouble(report, "surface.snowMeltMetersPerSecond"));
        json.name("snowMeltTempScaleC")
            .value(cfgDouble(report, "surface.snowMeltTempScaleC"));
        json.name("moistureGainPerSecond")
            .value(cfgDouble(report, "surface.moistureGainPerSecond"));
        json.name("evapotranspirationRatePerHour")
            .value(cfgDouble(report, "surface.evapotranspirationRatePerHour"));
        json.name("runoffRatePerHour")
            .value(cfgDouble(report, "surface.runoffRatePerHour"));
        json.name("rootZoneExchangePerHour")
            .value(cfgDouble(report, "surface.rootZoneExchangePerHour"));
        json.name("windBreezeGainMpsPerK")
            .value(cfgDouble(report, "surface.windBreezeGainMpsPerK"));
        json.name("fieldCapacity01")
            .value(cfgDouble(report, "surface.fieldCapacity01"));
        json.name("freezeMoisturePerHour")
            .value(cfgDouble(report, "surface.freezeMoisturePerHour"));
        json.name("landCellCount")
            .value(gs.landCellCount);
        json.name("waterCellCount")
            .value(gs.waterCellCount);
        json.name("iceCellCount")
            .value(gs.iceCellCount);
        json.name("vegetationCellCount")
            .value(gs.vegetationCellCount);
        json.name("meanSlope01")
            .value(gs.meanSlope01);
        json.name("maxSlope01")
            .value(gs.maxSlope01);
        json.name("meanSurfaceMoisture01")
            .value(gs.meanSurfaceMoisture01);
        json.name("meanRootZoneMoisture01")
            .value(gs.meanRootZoneMoisture01);
        json.name("meanSnowDepthMeters")
            .value(gs.meanSnowDepthMeters);
        json.name("maxSnowDepthMeters")
            .value(gs.maxSnowDepthMeters);
        json.name("meanSnowAlbedo01")
            .value(gs.meanSnowAlbedo01);
        json.name("meanSurfaceAlbedo01")
            .value(gs.meanSurfaceAlbedo01);
        json.name("meanAbsorbedSolarWm2")
            .value(gs.meanAbsorbedSolarWm2);
        json.name("meanLongwaveLossWm2")
            .value(gs.meanLongwaveLossWm2);
        json.name("minNetRadiationWm2")
            .value(gs.minNetRadiationWm2);
        json.name("meanNetRadiationWm2")
            .value(gs.meanNetRadiationWm2);
        json.name("maxNetRadiationWm2")
            .value(gs.maxNetRadiationWm2);
        json.name("meanSensibleHeatFluxWm2")
            .value(gs.meanSensibleHeatFluxWm2);
        json.name("meanLatentHeatFluxWm2")
            .value(gs.meanLatentHeatFluxWm2);
        json.endObject();

        json.name("terrain")
            .beginObject();
        json.name("enabled")
            .value(gs.terrainEnabled);
        json.name("orographicLiftGain")
            .value(cfgDouble(report, "terrain.orographicLiftGain"));
        json.name("orographicCloudGain")
            .value(cfgDouble(report, "terrain.orographicCloudGain"));
        json.name("rainShadowDryingGain")
            .value(cfgDouble(report, "terrain.rainShadowDryingGain"));
        json.name("blockingStrength")
            .value(cfgDouble(report, "terrain.blockingStrength"));
        json.name("terrainSteeringWeight")
            .value(cfgDouble(report, "terrain.terrainSteeringWeight"));
        json.name("elevationLapseKPerMeter")
            .value(cfgDouble(report, "terrain.elevationLapseKPerMeter"));
        json.name("maxElevationMeters")
            .value(cfgDouble(report, "terrain.maxElevationMeters"));
        json.name("orographicWindScaleMps")
            .value(cfgDouble(report, "terrain.orographicWindScaleMps"));
        json.name("maxOrographicLift01")
            .value(gs.maxOrographicLift01);
        json.name("maxRainShadow01")
            .value(gs.maxRainShadow01);
        json.name("maxTerrainBlocking01")
            .value(gs.maxTerrainBlocking01);
        json.name("maxPrecipitationProxy01")
            .value(gs.maxPrecipitationProxy01);
        json.endObject();

        json.name("microphysics")
            .beginObject();
        json.name("enabled")
            .value(gs.microphysicsEnabled);
        json.name("autoconversionPerSecond")
            .value(cfgDouble(report, "microphysics.autoconversionPerSecond"));
        json.name("autoconversionThreshold")
            .value(cfgDouble(report, "microphysics.autoconversionThreshold"));
        json.name("accretionPerSecond")
            .value(cfgDouble(report, "microphysics.accretionPerSecond"));
        json.name("meltingPerSecond")
            .value(cfgDouble(report, "microphysics.meltingPerSecond"));
        json.name("freezingPerSecond")
            .value(cfgDouble(report, "microphysics.freezingPerSecond"));
        json.name("rimingPerSecond")
            .value(cfgDouble(report, "microphysics.rimingPerSecond"));
        json.name("graupelFraction")
            .value(cfgDouble(report, "microphysics.graupelFraction"));
        json.name("coldPhaseRangeC")
            .value(cfgDouble(report, "microphysics.coldPhaseRangeC"));
        json.name("fallSpeedRainMps")
            .value(cfgDouble(report, "microphysics.fallSpeedRainMps"));
        json.name("fallSpeedSnowMps")
            .value(cfgDouble(report, "microphysics.fallSpeedSnowMps"));
        json.name("fallSpeedGraupelMps")
            .value(cfgDouble(report, "microphysics.fallSpeedGraupelMps"));
        json.name("evaporationPerSecond")
            .value(cfgDouble(report, "microphysics.evaporationPerSecond"));
        json.name("evaporationRhThreshold")
            .value(cfgDouble(report, "microphysics.evaporationRhThreshold"));
        json.name("evaporationCoolingCPerFraction")
            .value(cfgDouble(report, "microphysics.evaporationCoolingCPerFraction"));
        json.name("evaporationMoisteningGain")
            .value(cfgDouble(report, "microphysics.evaporationMoisteningGain"));
        json.name("meltingTempScaleC")
            .value(cfgDouble(report, "microphysics.meltingTempScaleC"));
        json.name("freezingLevelC")
            .value(cfgDouble(report, "microphysics.freezingLevelC"));
        json.name("snowLevelOffsetMeters")
            .value(cfgDouble(report, "microphysics.snowLevelOffsetMeters"));
        json.name("reflectivityRainCoeff")
            .value(cfgDouble(report, "microphysics.reflectivityRainCoeff"));
        json.name("reflectivitySnowCoeff")
            .value(cfgDouble(report, "microphysics.reflectivitySnowCoeff"));
        json.name("reflectivityGraupelCoeff")
            .value(cfgDouble(report, "microphysics.reflectivityGraupelCoeff"));
        json.name("maxReflectivityDbz")
            .value(cfgDouble(report, "microphysics.maxReflectivityDbz"));
        json.name("maxHydrometeor01")
            .value(cfgDouble(report, "microphysics.maxHydrometeor01"));
        json.name("stormSeedFractionPerSecond")
            .value(cfgDouble(report, "microphysics.stormSeedFractionPerSecond"));
        json.name("precipitationEfficiencyCloudScale")
            .value(cfgDouble(report, "microphysics.precipitationEfficiencyCloudScale"));
        json.name("meanCloudLiquid01")
            .value(gs.meanCloudLiquid01);
        json.name("meanCloudIce01")
            .value(gs.meanCloudIce01);
        json.name("maxRain01")
            .value(gs.maxRain01);
        json.name("maxSnow01")
            .value(gs.maxSnow01);
        json.name("maxGraupel01")
            .value(gs.maxGraupel01);
        json.name("meanPrecipitationFlux01")
            .value(gs.meanPrecipitationFlux01);
        json.name("maxPrecipitationFlux01")
            .value(gs.maxPrecipitationFlux01);
        json.name("maxSurfaceRainRate01")
            .value(gs.maxSurfaceRainRate01);
        json.name("maxSurfaceSnowRate01")
            .value(gs.maxSurfaceSnowRate01);
        json.name("meanReflectivityDbz")
            .value(gs.meanReflectivityDbz);
        json.name("maxReflectivityDbz")
            .value(gs.maxReflectivityDbz);
        json.name("meanFreezingLevelMeters")
            .value(gs.meanFreezingLevelMeters);
        json.name("minFreezingLevelMeters")
            .value(gs.minFreezingLevelMeters);
        json.name("maxFreezingLevelMeters")
            .value(gs.maxFreezingLevelMeters);
        json.name("meanSnowLevelMeters")
            .value(gs.meanSnowLevelMeters);
        json.name("meanSubCloudEvaporation01")
            .value(gs.meanSubCloudEvaporation01);
        json.name("maxSubCloudEvaporation01")
            .value(gs.maxSubCloudEvaporation01);
        json.name("meanPrecipitationEfficiency01")
            .value(gs.meanPrecipitationEfficiency01);
        json.name("maxPrecipitationEfficiency01")
            .value(gs.maxPrecipitationEfficiency01);
        json.endObject();

        json.name("gridProfile")
            .beginArray();
        for (WeatherAppReport.GridLevelRow row : report.gridProfile()) {
            json.beginObject();
            json.name("index")
                .value(row.index);
            json.name("heightMeters")
                .value(row.heightMeters);
            json.name("temperatureC")
                .value(row.temperatureC);
            json.name("dewPointC")
                .value(row.dewPointC);
            json.name("pressureHpa")
                .value(row.pressureHpa);
            json.name("humidity")
                .value(row.humidity);
            json.name("windXMps")
                .value(row.windXMps);
            json.name("windZMps")
                .value(row.windZMps);
            json.name("cloud01")
                .value(row.cloud01);
            json.name("columnFrontogenesis01")
                .value(row.columnFrontogenesis01);
            json.name("columnJetLift01")
                .value(row.columnJetLift01);
            json.name("columnFrontLift01")
                .value(row.columnFrontLift01);
            json.name("coldPoolDepthMeters")
                .value(row.coldPoolDepthMeters);
            json.name("elevationMeters")
                .value(row.elevationMeters);
            if (row.surfaceType == null) json.name("surfaceType")
                .nullValue();
            else json.name("surfaceType")
                .value(row.surfaceType);
            json.name("slope01")
                .value(row.slope01);
            json.name("vegetation01")
                .value(row.vegetation01);
            json.name("surfaceMoisture01")
                .value(row.surfaceMoisture01);
            json.name("rootZoneMoisture01")
                .value(row.rootZoneMoisture01);
            json.name("snowDepthMeters")
                .value(row.snowDepthMeters);
            json.name("snowAlbedo01")
                .value(row.snowAlbedo01);
            json.name("surfaceAlbedo01")
                .value(row.surfaceAlbedo01);
            json.name("absorbedSolarWm2")
                .value(row.absorbedSolarWm2);
            json.name("longwaveLossWm2")
                .value(row.longwaveLossWm2);
            json.name("netRadiationWm2")
                .value(row.netRadiationWm2);
            json.name("sensibleHeatFluxWm2")
                .value(row.sensibleHeatFluxWm2);
            json.name("latentHeatFluxWm2")
                .value(row.latentHeatFluxWm2);
            json.name("orographicLift01")
                .value(row.orographicLift01);
            json.name("rainShadow01")
                .value(row.rainShadow01);
            json.name("terrainBlocking01")
                .value(row.terrainBlocking01);
            json.name("precipitationProxy01")
                .value(row.precipitationProxy01);
            json.name("cloudLiquid01")
                .value(row.cloudLiquid01);
            json.name("cloudIce01")
                .value(row.cloudIce01);
            json.name("rain01")
                .value(row.rain01);
            json.name("snow01")
                .value(row.snow01);
            json.name("graupel01")
                .value(row.graupel01);
            json.name("microphysicsEnabled")
                .value(row.microphysicsEnabled);
            json.name("columnPrecipitationFlux01")
                .value(row.columnPrecipitationFlux01);
            json.name("columnSurfaceRainRate01")
                .value(row.columnSurfaceRainRate01);
            json.name("columnSurfaceSnowRate01")
                .value(row.columnSurfaceSnowRate01);
            json.name("columnReflectivityDbz")
                .value(row.columnReflectivityDbz);
            json.name("columnFreezingLevelMeters")
                .value(row.columnFreezingLevelMeters);
            json.name("columnSnowLevelMeters")
                .value(row.columnSnowLevelMeters);
            json.name("columnSubCloudEvaporation01")
                .value(row.columnSubCloudEvaporation01);
            json.name("columnPrecipitationEfficiency01")
                .value(row.columnPrecipitationEfficiency01);
            json.endObject();
        }
        json.endArray();

        json.name("stormFeedback")
            .beginArray();
        for (WeatherAppReport.StormFeedbackRow row : report.stormFeedback()) {
            json.beginObject();
            json.name("stormId")
                .value(row.stormId);
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("radiusMeters")
                .value(row.radiusMeters);
            json.name("precipitation01")
                .value(row.precipitation01);
            json.name("downdraft01")
                .value(row.downdraft01);
            json.name("coldPoolStrength01")
                .value(row.coldPoolStrength01);
            json.endObject();
        }
        json.endArray();

        json.name("pressureSystems")
            .beginArray();
        for (WeatherAppReport.PressureRow row : report.pressureSystems()) {
            json.beginObject();
            json.name("id")
                .value(row.id);
            json.name("kind")
                .value(row.kind);
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("radiusMeters")
                .value(row.radiusMeters);
            json.name("deltaHpa")
                .value(row.deltaHpa);
            json.endObject();
        }
        json.endArray();

        json.name("fronts")
            .beginArray();
        for (WeatherAppReport.FrontRow row : report.fronts()) {
            json.beginObject();
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("strength")
                .value(row.strength);
            json.name("kind")
                .value(row.kind);
            json.name("liftAtObserver")
                .value(row.liftAtObserver);
            json.endObject();
        }
        json.endArray();

        json.name("storms")
            .beginArray();
        for (WeatherAppReport.StormRow row : report.storms()) {
            json.beginObject();
            json.name("id")
                .value(row.id);
            json.name("mode")
                .value(row.mode);
            json.name("stage")
                .value(row.stage);
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("velocityMps")
                .value(row.velocityMps);
            json.name("radiusMeters")
                .value(row.radiusMeters);
            json.name("intensity")
                .value(row.intensity);
            json.name("active")
                .value(row.active);
            json.name("simulated")
                .value(row.simulated);
            json.name("moverHand")
                .value(row.moverHand);
            json.name("rotation")
                .value(row.rotation);
            json.name("srh0to1")
                .value(row.srh0to1);
            json.endObject();
        }
        json.endArray();

        json.name("tornadoes")
            .beginArray();
        for (WeatherAppReport.TornadoRow row : report.tornadoes()) {
            json.beginObject();
            json.name("id")
                .value(row.id);
            json.name("parentStormId")
                .value(row.parentStormId);
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("stage")
                .value(row.stage);
            json.name("strength")
                .value(row.strength);
            json.name("windMps")
                .value(row.windMps);
            json.name("peakWindMps")
                .value(row.peakWindMps);
            json.name("efProxy")
                .value(row.efProxy);
            json.name("simulated")
                .value(row.simulated);
            json.name("ageSeconds")
                .value(row.ageSeconds);
            json.endObject();
        }
        json.endArray();

        json.name("events")
            .beginArray();
        for (WeatherAppReport.EventRow row : report.events()) {
            json.beginObject();
            json.name("type")
                .value(row.type);
            json.name("timeSeconds")
                .value(row.timeSeconds);
            json.name("stormId")
                .value(row.stormId);
            json.name("otherStormId")
                .value(row.otherStormId);
            json.name("x")
                .value(row.x);
            json.name("z")
                .value(row.z);
            json.name("detail")
                .value(row.detail);
            json.endObject();
        }
        json.endArray();

        json.name("timeline")
            .beginArray();
        for (WeatherAppReport.TimelineSlot slot : report.timeline()) {
            json.beginObject();
            json.name("slotIndex")
                .value(slot.slotIndex);
            json.name("startSeconds")
                .value(slot.startSeconds);
            json.name("endSeconds")
                .value(slot.endSeconds);
            json.name("observerPresent")
                .value(slot.observerPresent);
            json.name("sampleCount")
                .value(slot.sampleCount);
            json.name("minTemperatureCelsius")
                .value(slot.minTemperatureCelsius);
            json.name("maxTemperatureCelsius")
                .value(slot.maxTemperatureCelsius);
            json.name("maxWindSpeedMps")
                .value(slot.maxWindSpeedMps);
            json.name("maxJetSpeedMps")
                .value(slot.maxJetSpeedMps);
            if (slot.activeStormCount < 0) json.name("activeStormCount")
                .nullValue();
            else json.name("activeStormCount")
                .value(slot.activeStormCount);
            json.name("maxStormIntensity")
                .value(slot.maxStormIntensity);
            json.name("stormIds")
                .beginArray();
            for (Long id : slot.stormIds) json.value(id.longValue());
            json.endArray();
            json.name("tornadoIds")
                .beginArray();
            for (Long id : slot.tornadoIds) json.value(id.longValue());
            json.endArray();
            json.name("gridActive")
                .value(slot.gridActive);
            json.name("maxFrontogenesis01")
                .value(slot.maxFrontogenesis01);
            json.name("maxJetLift01")
                .value(slot.maxJetLift01);
            json.name("minInitiationFactor01")
                .value(slot.minInitiationFactor01);
            json.name("maxCinJPerKg")
                .value(slot.maxCinJPerKg);
            json.name("maxColdPoolDepthMeters")
                .value(slot.maxColdPoolDepthMeters);
            json.name("maxCloud01")
                .value(slot.maxCloud01);
            json.name("minNetRadiationWm2")
                .value(slot.minNetRadiationWm2);
            json.name("maxNetRadiationWm2")
                .value(slot.maxNetRadiationWm2);
            json.name("maxSnowDepthMeters")
                .value(slot.maxSnowDepthMeters);
            json.name("maxOrographicLift01")
                .value(slot.maxOrographicLift01);
            json.name("maxRainShadow01")
                .value(slot.maxRainShadow01);
            json.name("maxTerrainBlocking01")
                .value(slot.maxTerrainBlocking01);
            json.name("maxPrecipitationProxy01")
                .value(slot.maxPrecipitationProxy01);
            json.name("maxRain01")
                .value(slot.maxRain01);
            json.name("maxSnow01")
                .value(slot.maxSnow01);
            json.name("maxGraupel01")
                .value(slot.maxGraupel01);
            json.name("maxReflectivityDbz")
                .value(slot.maxReflectivityDbz);
            json.name("maxSubCloudEvaporation01")
                .value(slot.maxSubCloudEvaporation01);
            json.name("meanPrecipitationEfficiency01")
                .value(slot.meanPrecipitationEfficiency01);
            json.name("minFreezingLevelMeters")
                .value(slot.minFreezingLevelMeters);
            json.name("maxFreezingLevelMeters")
                .value(slot.maxFreezingLevelMeters);
            json.endObject();
        }
        json.endArray();

        json.name("outlook")
            .beginArray();
        for (WeatherAppReport.OutlookRow row : report.outlook()) {
            json.beginObject();
            json.name("stormId")
                .value(row.stormId);
            json.name("basis")
                .value(row.basis);
            json.name("hazard")
                .value(row.hazard);
            json.name("bearingDegrees")
                .value(row.bearingDegrees);
            json.name("rangeBlocks")
                .value(row.rangeBlocks);
            json.name("etaSeconds")
                .value(row.etaSeconds);
            json.name("summary")
                .value(row.summary);
            json.name("simulated")
                .value(row.simulated);
            json.endObject();
        }
        json.endArray();

        json.name("hazards")
            .beginObject();
        json.name("enabled")
            .value(cfgBool(report, "hazard.enabled"));
        json.name("count")
            .value(
                report.hazards()
                    .size());
        json.name("rows")
            .beginArray();
        for (WeatherAppReport.HazardRow row : report.hazards()) {
            json.beginObject();
            json.name("id")
                .value(row.id);
            json.name("type")
                .value(row.type);
            json.name("severity")
                .value(row.severity);
            json.name("active")
                .value(row.active);
            json.name("intensity01")
                .value(row.intensity01);
            json.name("centerX")
                .value(row.centerX);
            json.name("centerZ")
                .value(row.centerZ);
            json.name("startX")
                .value(row.startX);
            json.name("startZ")
                .value(row.startZ);
            json.name("endX")
                .value(row.endX);
            json.name("endZ")
                .value(row.endZ);
            json.name("radiusMeters")
                .value(row.radiusMeters);
            json.name("lengthMeters")
                .value(row.lengthMeters);
            json.name("widthMeters")
                .value(row.widthMeters);
            json.name("bearingDegrees")
                .value(row.bearingDegrees);
            json.name("firstObservedAtSeconds")
                .value(row.firstObservedAtSeconds);
            json.name("lastObservedAtSeconds")
                .value(row.lastObservedAtSeconds);
            json.name("expiresAtSeconds")
                .value(row.expiresAtSeconds);
            json.name("sourceStormId")
                .value(row.sourceStormId);
            json.name("sourceTornadoId")
                .value(row.sourceTornadoId);
            json.endObject();
        }
        json.endArray();
        json.endObject();

        json.name("warnings")
            .beginObject();
        json.name("enabled")
            .value(cfgBool(report, "warning.enabled"));
        json.name("count")
            .value(
                report.warnings()
                    .size());
        json.name("rows")
            .beginArray();
        for (WeatherAppReport.WarningRow row : report.warnings()) {
            json.beginObject();
            json.name("id")
                .value(row.id);
            json.name("type")
                .value(row.type);
            json.name("severity")
                .value(row.severity);
            json.name("state")
                .value(row.state);
            json.name("active")
                .value(row.active);
            json.name("confidence01")
                .value(row.confidence01);
            json.name("centerX")
                .value(row.centerX);
            json.name("centerZ")
                .value(row.centerZ);
            json.name("radiusMeters")
                .value(row.radiusMeters);
            json.name("issuedAtSeconds")
                .value(row.issuedAtSeconds);
            json.name("updatedAtSeconds")
                .value(row.updatedAtSeconds);
            json.name("expiresAtSeconds")
                .value(row.expiresAtSeconds);
            json.name("sourceHazardId")
                .value(row.sourceHazardId);
            json.name("sourceStormId")
                .value(row.sourceStormId);
            json.name("sourceTornadoId")
                .value(row.sourceTornadoId);
            json.name("transitions")
                .value(row.transitions);
            json.name("polygonX")
                .beginArray();
            for (Double x : row.polygonX) json.value(x.doubleValue());
            json.endArray();
            json.name("polygonZ")
                .beginArray();
            for (Double z : row.polygonZ) json.value(z.doubleValue());
            json.endArray();
            json.name("summary")
                .value(row.summary);
            json.endObject();
        }
        json.endArray();
        json.endObject();

        json.name("uncertainty")
            .beginObject();
        json.name("enabled")
            .value(cfgBool(report, "verification.enabled"));
        json.name("count")
            .value(
                report.uncertainty()
                    .size());
        json.name("rows")
            .beginArray();
        for (WeatherAppReport.UncertaintyRow row : report.uncertainty()) {
            json.beginObject();
            json.name("stormId")
                .value(row.stormId);
            json.name("nominalBasis")
                .value(row.nominalBasis);
            json.name("nominalHazard")
                .value(row.nominalHazard);
            json.name("simulated")
                .value(row.simulated);
            json.name("minRangeBlocks")
                .value(row.minRangeBlocks);
            json.name("nominalRangeBlocks")
                .value(row.nominalRangeBlocks);
            json.name("maxRangeBlocks")
                .value(row.maxRangeBlocks);
            json.name("minEtaSeconds")
                .value(row.minEtaSeconds);
            json.name("nominalEtaSeconds")
                .value(row.nominalEtaSeconds);
            json.name("maxEtaSeconds")
                .value(row.maxEtaSeconds);
            json.name("minBearingDegrees")
                .value(row.minBearingDegrees);
            json.name("maxBearingDegrees")
                .value(row.maxBearingDegrees);
            json.name("confidence01")
                .value(row.confidence01);
            json.name("memberCount")
                .value(row.memberCount);
            json.name("hasEtaWindow")
                .value(row.hasEtaWindow);
            json.name("summary")
                .value(row.summary);
            json.endObject();
        }
        json.endArray();
        json.endObject();

        VerificationSummary vs = report.verification();
        json.name("verification")
            .beginObject();
        json.name("enabled")
            .value(cfgBool(report, "verification.enabled"));
        json.name("forecastRecords")
            .value(vs.forecastRecords);
        json.name("forecastResolved")
            .value(vs.forecastResolved);
        json.name("forecastPending")
            .value(vs.forecastPending);
        json.name("forecastHits")
            .value(vs.forecastHits);
        json.name("forecastFalseAlarms")
            .value(vs.forecastFalseAlarms);
        json.name("forecastMisses")
            .value(vs.forecastMisses);
        json.name("forecastUnknown")
            .value(vs.forecastUnknown);
        json.name("forecastHitRate")
            .value(vs.forecastHitRate);
        json.name("forecastFalseAlarmRate")
            .value(vs.forecastFalseAlarmRate);
        json.name("forecastMissRate")
            .value(vs.forecastMissRate);
        json.name("forecastBrierScore")
            .value(vs.forecastBrierScore);
        json.name("meanAbsoluteEtaErrorSeconds")
            .value(vs.meanAbsoluteEtaErrorSeconds);
        json.name("meanAbsoluteRangeErrorMeters")
            .value(vs.meanAbsoluteRangeErrorMeters);
        json.name("meanLeadTimeSeconds")
            .value(vs.meanLeadTimeSeconds);
        json.name("warningRecords")
            .value(vs.warningRecords);
        json.name("warningResolved")
            .value(vs.warningResolved);
        json.name("warningHits")
            .value(vs.warningHits);
        json.name("warningFalseAlarms")
            .value(vs.warningFalseAlarms);
        json.name("warningMisses")
            .value(vs.warningMisses);
        json.name("warningHitRate")
            .value(vs.warningHitRate);
        json.name("warningFalseAlarmRate")
            .value(vs.warningFalseAlarmRate);
        json.name("warningBrierScore")
            .value(vs.warningBrierScore);
        json.name("meanWarningLeadTimeSeconds")
            .value(vs.meanWarningLeadTimeSeconds);
        json.name("forecasts")
            .beginArray();
        for (VerificationMonitor.ForecastRecord record : report.verificationForecasts()) {
            json.beginObject();
            json.name("id")
                .value(record.id);
            json.name("stormId")
                .value(record.stormId);
            json.name("issuedAtSeconds")
                .value(record.issuedAtSeconds);
            json.name("observerX")
                .value(record.observerX);
            json.name("observerZ")
                .value(record.observerZ);
            json.name("horizonSeconds")
                .value(record.horizonSeconds);
            json.name("basis")
                .value(record.basis == null ? null : record.basis.name());
            json.name("hazard")
                .value(record.hazard == null ? null : record.hazard.name());
            json.name("bearingDegrees")
                .value(record.bearingDegrees);
            json.name("rangeBlocks")
                .value(record.rangeBlocks);
            json.name("etaSeconds")
                .value(record.etaSeconds);
            json.name("confidence01")
                .value(record.confidence01);
            json.name("simulated")
                .value(record.simulated);
            json.name("resolved")
                .value(record.resolved);
            json.name("outcome")
                .value(record.outcome);
            json.name("observedArrivalSeconds")
                .value(record.observedArrivalSeconds);
            json.name("resolvedAtSeconds")
                .value(record.resolvedAtSeconds);
            json.name("leadTimeSeconds")
                .value(record.leadTimeSeconds);
            json.name("etaErrorSeconds")
                .value(record.etaErrorSeconds);
            json.name("rangeErrorMeters")
                .value(record.rangeErrorMeters);
            json.name("brierComponent")
                .value(record.brierComponent);
            json.endObject();
        }
        json.endArray();
        json.name("warnings")
            .beginArray();
        for (VerificationMonitor.WarningRecord record : report.verificationWarnings()) {
            json.beginObject();
            json.name("id")
                .value(record.id);
            json.name("warningId")
                .value(record.warningId);
            json.name("type")
                .value(record.type == null ? null : record.type.name());
            json.name("severity")
                .value(record.severity == null ? null : record.severity.name());
            json.name("centerX")
                .value(record.centerX);
            json.name("centerZ")
                .value(record.centerZ);
            json.name("radiusMeters")
                .value(record.radiusMeters);
            json.name("confidence01")
                .value(record.confidence01);
            json.name("issuedAtSeconds")
                .value(record.issuedAtSeconds);
            json.name("expiresAtSeconds")
                .value(record.expiresAtSeconds);
            json.name("resolved")
                .value(record.resolved);
            json.name("outcome")
                .value(record.outcome);
            json.name("observedAtSeconds")
                .value(record.observedAtSeconds);
            json.name("resolvedAtSeconds")
                .value(record.resolvedAtSeconds);
            json.name("leadTimeSeconds")
                .value(record.leadTimeSeconds);
            json.name("brierComponent")
                .value(record.brierComponent);
            json.endObject();
        }
        json.endArray();
        json.endObject();

        WeatherAppReport.LightningSummary ls = report.lightning();
        json.name("lightning")
            .beginObject();
        json.name("totalStrikes")
            .value(ls.totalStrikes);
        json.name("intraCloudStrikes")
            .value(ls.intraCloudStrikes);
        json.name("cloudToCloudStrikes")
            .value(ls.cloudToCloudStrikes);
        json.name("cloudToGroundStrikes")
            .value(ls.cloudToGroundStrikes);
        json.name("electrifiedStorms")
            .value(ls.electrifiedStorms);
        json.name("maxCharge01")
            .value(ls.maxCharge01);
        json.name("maxChargeSeparation01")
            .value(ls.maxChargeSeparation01);
        json.name("maxFlashRatePerSecond")
            .value(ls.maxFlashRatePerSecond);
        json.endObject();

        WeatherAppReport.M63bSummary m = report.m63b();
        json.name("m63b")
            .beginObject();
        json.name("synopticEnabled")
            .value(m.synopticEnabled);
        json.name("conservationEnabled")
            .value(m.conservationEnabled);
        json.name("resolvedConvectionEnabled")
            .value(m.resolvedConvectionEnabled);
        json.name("baroclinicWaveCount")
            .value(m.baroclinicWaveCount);
        json.name("coupledSystemCount")
            .value(m.coupledSystemCount);
        json.name("occludedSystemCount")
            .value(m.occludedSystemCount);
        json.name("dissipatedSystemCount")
            .value(m.dissipatedSystemCount);
        json.name("totalAbsolutePressureChangeHpa")
            .value(m.totalAbsolutePressureChangeHpa);
        json.name("maxWaveStrength01")
            .value(m.maxWaveStrength01);
        json.name("maxThermalAdvection01")
            .value(m.maxThermalAdvection01);
        json.name("maxFrontogenesis01")
            .value(m.maxFrontogenesis01);
        json.name("maxThermalWindMps")
            .value(m.maxThermalWindMps);
        json.name("dryAirMass")
            .value(m.dryAirMass);
        json.name("moisture")
            .value(m.moisture);
        json.name("thermalEnergy")
            .value(m.thermalEnergy);
        json.name("massClosureError")
            .value(m.massClosureError);
        json.name("moistureClosureError")
            .value(m.moistureClosureError);
        json.name("thermalEnergyClosureError")
            .value(m.thermalEnergyClosureError);
        json.name("boundaryMassFlux")
            .value(m.boundaryMassFlux);
        json.name("boundaryMoistureFlux")
            .value(m.boundaryMoistureFlux);
        json.name("boundaryThermalEnergyFlux")
            .value(m.boundaryThermalEnergyFlux);
        json.name("surfaceMoistureFlux")
            .value(m.surfaceMoistureFlux);
        json.name("surfaceThermalEnergyFlux")
            .value(m.surfaceThermalEnergyFlux);
        json.name("microphysicsMoistureSource")
            .value(m.microphysicsMoistureSource);
        json.name("stormHandoffMoisture")
            .value(m.stormHandoffMoisture);
        json.name("synopticExchangeMoisture")
            .value(m.synopticExchangeMoisture);
        json.name("resolvedConvectionMoisture")
            .value(m.resolvedConvectionMoisture);
        json.name("numericalDissipationMoisture")
            .value(m.numericalDissipationMoisture);
        json.name("resolvedCandidateCount")
            .value(m.resolvedCandidateCount);
        json.name("resolvedTriggerCount")
            .value(m.resolvedTriggerCount);
        json.name("resolvedConsumedMoisture")
            .value(m.resolvedConsumedMoisture);
        json.name("resolvedConsumedEnergyC")
            .value(m.resolvedConsumedEnergyC);
        json.name("observerCapeJPerKg")
            .value(m.observerCapeJPerKg);
        json.name("observerCinJPerKg")
            .value(m.observerCinJPerKg);
        json.name("observerConvergence01")
            .value(m.observerConvergence01);
        json.name("observerMoistureFluxConvergence01")
            .value(m.observerMoistureFluxConvergence01);
        json.name("observerMoisture01")
            .value(m.observerMoisture01);
        json.name("observerLift01")
            .value(m.observerLift01);
        json.name("observerScore01")
            .value(m.observerScore01);
        json.name("observerTriggerable")
            .value(m.observerTriggerable);
        json.name("baroclinicWaves")
            .beginArray();
        for (WeatherAppReport.BaroclinicWaveRow row : m.baroclinicWaves) {
            json.beginObject();
            json.name("pressureSystemId")
                .value(row.pressureSystemId);
            json.name("kind")
                .value(row.kind);
            json.name("stage")
                .value(row.stage);
            json.name("strength01")
                .value(row.strength01);
            json.name("occlusion01")
                .value(row.occlusion01);
            json.name("ageSeconds")
                .value(row.ageSeconds);
            json.name("frontStrength01")
                .value(row.frontStrength01);
            json.name("thermalAdvection01")
                .value(row.thermalAdvection01);
            json.name("frontogenesis01")
                .value(row.frontogenesis01);
            json.name("thermalWindMps")
                .value(row.thermalWindMps);
            json.name("jetCoupling01")
                .value(row.jetCoupling01);
            json.name("baroclinicPotential01")
                .value(row.baroclinicPotential01);
            json.name("pressureTendencyHpaPerSecond")
                .value(row.pressureTendencyHpaPerSecond);
            json.name("lastPressureDeltaHpa")
                .value(row.lastPressureDeltaHpa);
            json.name("dissipated")
                .value(row.dissipated);
            json.endObject();
        }
        json.endArray();
        json.endObject();

        json.name("notes")
            .beginArray();
        for (String note : report.notes()) json.value(note);
        json.endArray();

        WeatherAppReport.M63cSummary c63 = report.m63c();
        json.name("m63c")
            .beginObject();
        json.name("fidelityEnabled")
            .value(c63.fidelityEnabled);
        json.name("climatologyEnabled")
            .value(c63.climatologyEnabled);
        json.name("microphysicsFidelityEnabled")
            .value(c63.microphysicsFidelityEnabled);
        json.name("lpStormCount")
            .value(c63.lpStormCount);
        json.name("hpStormCount")
            .value(c63.hpStormCount);
        json.name("classicStormCount")
            .value(c63.classicStormCount);
        json.name("meanAnvil01")
            .value(c63.meanAnvil01);
        json.name("maxAnvil01")
            .value(c63.maxAnvil01);
        json.name("meanOutflow01")
            .value(c63.meanOutflow01);
        json.name("maxOutflow01")
            .value(c63.maxOutflow01);
        json.name("meanPrecipitationEfficiency01")
            .value(c63.meanPrecipitationEfficiency01);
        json.name("meanColdPoolCoupling01")
            .value(c63.meanColdPoolCoupling01);
        json.name("maxStormHailSizeMm")
            .value(c63.maxStormHailSizeMm);
        json.name("gridMeanHailMass01")
            .value(c63.gridMeanHailMass01);
        json.name("gridMaxHailMass01")
            .value(c63.gridMaxHailMass01);
        json.name("gridMeanHailDiameterMm")
            .value(c63.gridMeanHailDiameterMm);
        json.name("gridMaxHailDiameterMm")
            .value(c63.gridMaxHailDiameterMm);
        json.name("gridMeanAnvilIce01")
            .value(c63.gridMeanAnvilIce01);
        json.name("gridMaxAnvilIce01")
            .value(c63.gridMaxAnvilIce01);
        json.name("gridMeanOutflow01")
            .value(c63.gridMeanOutflow01);
        json.name("gridMaxOutflow01")
            .value(c63.gridMaxOutflow01);
        json.name("season01")
            .value(c63.season01);
        json.name("regime01")
            .value(c63.regime01);
        json.name("spawnIntervalSeconds")
            .value(c63.spawnIntervalSeconds);
        json.name("intensityMean01")
            .value(c63.intensityMean01);
        json.name("hailPropensity01")
            .value(c63.hailPropensity01);
        json.name("tornadoPropensity01")
            .value(c63.tornadoPropensity01);
        json.name("preferredMotionBearingDegrees")
            .value(c63.preferredMotionBearingDegrees);
        json.name("preferredMotionSpeedMps")
            .value(c63.preferredMotionSpeedMps);
        json.name("longRunSpawnCount")
            .value(c63.longRunSpawnCount);
        json.name("longRunTornadoCount")
            .value(c63.longRunTornadoCount);
        json.name("longRunMeanIntensity")
            .value(c63.longRunMeanIntensity);
        json.name("longRunMeanHail")
            .value(c63.longRunMeanHail);
        json.name("longRunTrackDistanceMeters")
            .value(c63.longRunTrackDistanceMeters);
        json.name("singleCellSpawns")
            .value(c63.singleCellSpawns);
        json.name("multicellSpawns")
            .value(c63.multicellSpawns);
        json.name("squallSpawns")
            .value(c63.squallSpawns);
        json.name("bowSpawns")
            .value(c63.bowSpawns);
        json.name("mcsSpawns")
            .value(c63.mcsSpawns);
        json.name("supercellSpawns")
            .value(c63.supercellSpawns);
        json.name("lpSubtypeSpawns")
            .value(c63.lpSubtypeSpawns);
        json.name("classicSubtypeSpawns")
            .value(c63.classicSubtypeSpawns);
        json.name("hpSubtypeSpawns")
            .value(c63.hpSubtypeSpawns);
        json.name("maxTornadoCycleIndex")
            .value(c63.maxTornadoCycleIndex);
        json.name("activeTornadoCount")
            .value(c63.activeTornadoCount);
        json.endObject();

        WeatherAppReport.M63dSummary d63 = report.m63d();
        json.name("m63d")
            .beginObject();
        json.name("seasonName")
            .value(d63.seasonName == null ? null : d63.seasonName);
        json.name("seasonIndex")
            .value(d63.seasonIndex);
        json.name("seasonProgress01")
            .value(d63.seasonProgress01);
        json.name("seasonalPhase01")
            .value(d63.seasonalPhase01);
        json.name("yearIndex")
            .value(d63.yearIndex);
        json.name("hemisphere")
            .value(d63.hemisphere == null ? null : d63.hemisphere);
        json.name("regimesEnabled")
            .value(d63.regimesEnabled);
        json.name("ensoIndex")
            .value(d63.ensoIndex);
        json.name("naoIndex")
            .value(d63.naoIndex);
        json.name("monsoonIndex")
            .value(d63.monsoonIndex);
        json.name("blocking01")
            .value(d63.blocking01);
        json.name("jetRegimeIndex")
            .value(d63.jetRegimeIndex);
        json.name("jetSpeedFactor")
            .value(d63.jetSpeedFactor);
        json.name("stormTrackShiftX")
            .value(d63.stormTrackShiftX);
        json.name("stormTrackShiftZ")
            .value(d63.stormTrackShiftZ);
        json.name("stormFrequencyMultiplier")
            .value(d63.stormFrequencyMultiplier);
        json.name("wetDryIndex")
            .value(d63.wetDryIndex);
        json.name("temperatureAnomalyC")
            .value(d63.temperatureAnomalyC);
        json.name("moistureAnomaly01")
            .value(d63.moistureAnomaly01);
        json.name("wetSpellSeconds")
            .value(d63.wetSpellSeconds);
        json.name("drySpellSeconds")
            .value(d63.drySpellSeconds);
        json.name("oceanEnabled")
            .value(d63.oceanEnabled);
        json.name("meanSstAnomalyC")
            .value(d63.meanSstAnomalyC);
        json.name("maxAbsSstAnomalyC")
            .value(d63.maxAbsSstAnomalyC);
        json.name("meanOceanHeatTransport01")
            .value(d63.meanOceanHeatTransport01);
        json.name("maxOceanCurrentMps")
            .value(d63.maxOceanCurrentMps);
        json.name("meanLandOceanRecycling01")
            .value(d63.meanLandOceanRecycling01);
        json.name("maxLandOceanRecycling01")
            .value(d63.maxLandOceanRecycling01);
        json.name("oceanRecycledMoistureTotal01")
            .value(d63.oceanRecycledMoistureTotal01);
        json.name("hydrologyEnabled")
            .value(d63.hydrologyEnabled);
        json.name("meanRunoff01")
            .value(d63.meanRunoff01);
        json.name("maxRunoff01")
            .value(d63.maxRunoff01);
        json.name("meanRiverFlow01")
            .value(d63.meanRiverFlow01);
        json.name("maxRiverFlow01")
            .value(d63.maxRiverFlow01);
        json.name("meanFloodStorage01")
            .value(d63.meanFloodStorage01);
        json.name("maxFloodStorage01")
            .value(d63.maxFloodStorage01);
        json.name("maxWetSpellSeconds")
            .value(d63.maxWetSpellSeconds);
        json.name("maxDrySpellSeconds")
            .value(d63.maxDrySpellSeconds);
        json.name("meanWetDryMemory01")
            .value(d63.meanWetDryMemory01);
        json.name("hydrologyRoutedTotal01")
            .value(d63.hydrologyRoutedTotal01);
        json.name("hydrologyLateralTotal01")
            .value(d63.hydrologyLateralTotal01);
        json.name("hydrologyFloodSpillTotal01")
            .value(d63.hydrologyFloodSpillTotal01);
        json.endObject();

        WeatherAppReport.M63eSummary e63 = report.m63e();
        json.name("m63e")
            .beginObject();
        json.name("ensembleEnabled")
            .value(e63.ensembleEnabled);
        json.name("memberCount")
            .value(e63.memberCount);
        json.name("forecastCount")
            .value(e63.forecastCount);
        json.name("positionSpreadMeters")
            .value(e63.positionSpreadMeters);
        json.name("spread01")
            .value(e63.spread01);
        json.name("covarianceXXMeters2")
            .value(e63.covarianceXXMeters2);
        json.name("covarianceXZMeters2")
            .value(e63.covarianceXZMeters2);
        json.name("covarianceZZMeters2")
            .value(e63.covarianceZZMeters2);
        json.name("arrivalProbability01")
            .value(e63.arrivalProbability01);
        json.name("hazardProbability01")
            .value(e63.hazardProbability01);
        json.name("impactProbability01")
            .value(e63.impactProbability01);
        json.name("severeProbability01")
            .value(e63.severeProbability01);
        json.name("meanSeverity01")
            .value(e63.meanSeverity01);
        json.name("assimilationEnabled")
            .value(e63.assimilationEnabled);
        json.name("assimilationUpdates")
            .value(e63.assimilationUpdates);
        json.name("assimilationAccepted")
            .value(e63.assimilationAccepted);
        json.name("assimilationRejected")
            .value(e63.assimilationRejected);
        json.name("assimilationCovariance01")
            .value(e63.assimilationCovariance01);
        json.name("assimilationSpread01")
            .value(e63.assimilationSpread01);
        json.name("assimilationGain01")
            .value(e63.assimilationGain01);
        json.name("assimilationInnovationMeters")
            .value(e63.assimilationInnovationMeters);
        json.name("assimilationInnovationMps")
            .value(e63.assimilationInnovationMps);
        json.name("environmentInnovation")
            .value(e63.environmentInnovation);
        json.name("analyzedTemperatureAnomalyC")
            .value(e63.analyzedTemperatureAnomalyC);
        json.name("analyzedMoistureAnomaly01")
            .value(e63.analyzedMoistureAnomaly01);
        json.name("analyzedPressureAnomalyHpa")
            .value(e63.analyzedPressureAnomalyHpa);
        json.name("calibrationEnabled")
            .value(e63.calibrationEnabled);
        json.name("climatologySampleCount")
            .value(e63.climatologySampleCount);
        json.name("climatologyTotalSamples")
            .value(e63.climatologyTotalSamples);
        json.name("climatologyMean01")
            .value(e63.climatologyMean01);
        json.name("climatologyStd01")
            .value(e63.climatologyStd01);
        json.name("returnLevel2y01")
            .value(e63.returnLevel2y01);
        json.name("returnLevel10y01")
            .value(e63.returnLevel10y01);
        json.name("returnLevel100y01")
            .value(e63.returnLevel100y01);
        json.name("verificationRecordCount")
            .value(e63.verificationRecordCount);
        json.name("verificationResolvedCount")
            .value(e63.verificationResolvedCount);
        json.name("brierScore")
            .value(e63.brierScore);
        json.name("crpsScore")
            .value(e63.crpsScore);
        json.name("calibrationError")
            .value(e63.calibrationError);
        json.name("probabilisticHitRate")
            .value(e63.probabilisticHitRate);
        json.name("probabilisticFalseAlarmRate")
            .value(e63.probabilisticFalseAlarmRate);
        json.name("predictiveWarningsEnabled")
            .value(e63.predictiveWarningsEnabled);
        json.name("predictiveIssueCount")
            .value(e63.predictiveIssueCount);
        json.name("predictiveUpdateCount")
            .value(e63.predictiveUpdateCount);
        json.name("predictiveExpireCount")
            .value(e63.predictiveExpireCount);
        json.name("predictiveActiveCount")
            .value(e63.predictiveActiveCount);
        json.name("predictiveMinProbability01")
            .value(e63.predictiveMinProbability01);
        json.name("predictiveMinConfidence01")
            .value(e63.predictiveMinConfidence01);
        json.name("observationSource")
            .value(e63.observationSource == null ? null : e63.observationSource);
        json.name("observationSynthetic")
            .value(e63.observationSynthetic);
        json.endObject();

        WeatherAppReport.M63fSummary w63 = report.m63f();
        json.name("m63f")
            .beginObject();
        json.name("gridSyncEnabled")
            .value(w63.gridSyncEnabled);
        json.name("gridSyncIntervalTicks")
            .value(w63.gridSyncIntervalTicks);
        json.name("gridSyncRangeBlocks")
            .value(w63.gridSyncRangeBlocks);
        json.name("gridSyncMaxColumns")
            .value(w63.gridSyncMaxColumns);
        json.name("gridSyncMaxPayloadBytes")
            .value(w63.gridSyncMaxPayloadBytes);
        json.name("gridSyncSparseEnabled")
            .value(w63.gridSyncSparseEnabled);
        json.name("gridSyncDeltaEnabled")
            .value(w63.gridSyncDeltaEnabled);
        json.name("domainsEnabled")
            .value(w63.domainsEnabled);
        json.name("domainMaxDomains")
            .value(w63.domainMaxDomains);
        json.name("domainMaxActiveRegions")
            .value(w63.domainMaxActiveRegions);
        json.name("domainBlendDistanceMeters")
            .value(w63.domainBlendDistanceMeters);
        json.name("domainMaxChunkSamplesPerStep")
            .value(w63.domainMaxChunkSamplesPerStep);
        json.name("gridPersistLastWriteNanos")
            .value(w63.gridPersistLastWriteNanos);
        json.name("gridPersistLastReadNanos")
            .value(w63.gridPersistLastReadNanos);
        json.name("gridPersistLastEncodedBytes")
            .value(w63.gridPersistLastEncodedBytes);
        json.name("gridPersistMaxEncodedBytes")
            .value(w63.gridPersistMaxEncodedBytes);
        json.name("gridPersistLastArrays")
            .value(w63.gridPersistLastArrays);
        json.name("gridPersistLastSparseArrays")
            .value(w63.gridPersistLastSparseArrays);
        json.name("gridPersistColumns")
            .value(w63.gridPersistColumns);
        json.name("gridPersistPoints")
            .value(w63.gridPersistPoints);
        json.name("gridPersistWrites")
            .value(w63.gridPersistWrites);
        json.name("gridPersistReads")
            .value(w63.gridPersistReads);
        json.endObject();

        if (!report.spatialTimeline()
            .isEmpty()) {
            json.name("spatialTimeline")
                .beginArray();
            for (WeatherAppReport.SpatialTimelineRow row : report.spatialTimeline()) {
                json.beginObject();
                json.name("slotIndex")
                    .value(row.slotIndex);
                json.name("startSeconds")
                    .value(row.startSeconds);
                json.name("endSeconds")
                    .value(row.endSeconds);
                json.name("sampleX")
                    .value(row.sampleX);
                json.name("sampleZ")
                    .value(row.sampleZ);
                json.name("x")
                    .value(row.x);
                json.name("z")
                    .value(row.z);
                json.name("temperatureC")
                    .value(row.temperatureC);
                json.name("pressureHpa")
                    .value(row.pressureHpa);
                json.name("humidity")
                    .value(row.humidity);
                json.name("cloud")
                    .value(row.cloud01);
                json.name("windXMps")
                    .value(row.windXMps);
                json.name("windZMps")
                    .value(row.windZMps);
                json.name("capeJPerKg")
                    .value(row.capeJPerKg);
                json.name("surfaceMoisture")
                    .value(row.surfaceMoisture01);
                json.name("rootZoneMoisture")
                    .value(row.rootZoneMoisture01);
                json.name("snowDepthMeters")
                    .value(row.snowDepthMeters);
                json.name("microphysicsRainRate")
                    .value(row.surfaceRainRate01);
                json.name("reflectivityDbz")
                    .value(row.reflectivityDbz);
                json.name("surfaceEnabled")
                    .value(row.surfaceEnabled);
                json.name("terrainEnabled")
                    .value(row.terrainEnabled);
                json.name("microphysicsEnabled")
                    .value(row.microphysicsEnabled);
                json.endObject();
            }
            json.endArray();
        }

        json.endObject();
        return json.finish();
    }

    private void appendLightningText(StringBuilder out, WeatherAppReport report) {
        WeatherAppReport.LightningSummary ls = report.lightning();
        out.append("lightning (total=")
            .append(ls.totalStrikes)
            .append(", ic=")
            .append(ls.intraCloudStrikes)
            .append(", cc=")
            .append(ls.cloudToCloudStrikes)
            .append(", cg=")
            .append(ls.cloudToGroundStrikes)
            .append(", electrifiedStorms=")
            .append(ls.electrifiedStorms)
            .append(", maxCharge=")
            .append(number(ls.maxCharge01))
            .append(", maxChargeSeparation=")
            .append(number(ls.maxChargeSeparation01))
            .append(", maxFlashRatePerSecond=")
            .append(number(ls.maxFlashRatePerSecond))
            .append("):\n");
    }

    private void appendM63bText(StringBuilder out, WeatherAppReport report) {
        WeatherAppReport.M63bSummary m = report.m63b();
        out.append("M6.3b coupled dynamics (synoptic=")
            .append(m.synopticEnabled ? "on" : "off")
            .append(", conservation=")
            .append(m.conservationEnabled ? "on" : "off")
            .append(", resolvedConvection=")
            .append(m.resolvedConvectionEnabled ? "on" : "off")
            .append(", waves=")
            .append(m.baroclinicWaveCount)
            .append(", coupled=")
            .append(m.coupledSystemCount)
            .append(", occluded=")
            .append(m.occludedSystemCount)
            .append(", dissipated=")
            .append(m.dissipatedSystemCount)
            .append(", pressureChangeHpa=")
            .append(number(m.totalAbsolutePressureChangeHpa))
            .append(", maxWaveStrength=")
            .append(number(m.maxWaveStrength01))
            .append(", maxThermalAdvection=")
            .append(number(m.maxThermalAdvection01))
            .append(", maxFrontogenesis=")
            .append(number(m.maxFrontogenesis01))
            .append(", maxThermalWindMps=")
            .append(number(m.maxThermalWindMps))
            .append("):\n");
        for (WeatherAppReport.BaroclinicWaveRow row : m.baroclinicWaves) {
            out.append("  wave=")
                .append(row.pressureSystemId)
                .append(" kind=")
                .append(oneLine(row.kind))
                .append(" stage=")
                .append(oneLine(row.stage))
                .append(" strength=")
                .append(number(row.strength01))
                .append(" occlusion=")
                .append(number(row.occlusion01))
                .append(" thermalAdvection=")
                .append(number(row.thermalAdvection01))
                .append(" frontogenesis=")
                .append(number(row.frontogenesis01))
                .append(" thermalWind=")
                .append(number(row.thermalWindMps))
                .append(" jetCoupling=")
                .append(number(row.jetCoupling01))
                .append(" pressureTendency=")
                .append(number(row.pressureTendencyHpaPerSecond))
                .append(" dissipated=")
                .append(row.dissipated)
                .append('\n');
        }
        out.append("  conservation: mass=")
            .append(number(m.dryAirMass))
            .append(" moisture=")
            .append(number(m.moisture))
            .append(" thermal=")
            .append(number(m.thermalEnergy))
            .append(" closureError(mass/moisture/thermal)=")
            .append(number(m.massClosureError))
            .append('/')
            .append(number(m.moistureClosureError))
            .append('/')
            .append(number(m.thermalEnergyClosureError))
            .append(" boundaryFlux(mass/moisture/thermal)=")
            .append(number(m.boundaryMassFlux))
            .append('/')
            .append(number(m.boundaryMoistureFlux))
            .append('/')
            .append(number(m.boundaryThermalEnergyFlux))
            .append(" surfaceFlux(moisture/thermal)=")
            .append(number(m.surfaceMoistureFlux))
            .append('/')
            .append(number(m.surfaceThermalEnergyFlux))
            .append(" microphysicsMoisture=")
            .append(number(m.microphysicsMoistureSource))
            .append(" stormHandoffMoisture=")
            .append(number(m.stormHandoffMoisture))
            .append(" synopticExchangeMoisture=")
            .append(number(m.synopticExchangeMoisture))
            .append(" resolvedHandoffMoisture=")
            .append(number(m.resolvedConvectionMoisture))
            .append(" numericalDissipationMoisture=")
            .append(number(m.numericalDissipationMoisture))
            .append('\n');
        out.append("  resolvedConvection: candidates=")
            .append(m.resolvedCandidateCount)
            .append(" triggers=")
            .append(m.resolvedTriggerCount)
            .append(" consumedMoisture=")
            .append(number(m.resolvedConsumedMoisture))
            .append(" consumedEnergyC=")
            .append(number(m.resolvedConsumedEnergyC))
            .append(" observer(cape=")
            .append(number(m.observerCapeJPerKg))
            .append(", cin=")
            .append(number(m.observerCinJPerKg))
            .append(", convergence=")
            .append(number(m.observerConvergence01))
            .append(", moistureFluxConvergence=")
            .append(number(m.observerMoistureFluxConvergence01))
            .append(", moisture=")
            .append(number(m.observerMoisture01))
            .append(", lift=")
            .append(number(m.observerLift01))
            .append(", score=")
            .append(number(m.observerScore01))
            .append(", triggerable=")
            .append(m.observerTriggerable)
            .append(")\n");
    }

    private void appendM63cText(StringBuilder out, WeatherAppReport report) {
        WeatherAppReport.M63cSummary c = report.m63c();
        out.append("M6.3c fidelity/climatology (fidelity=")
            .append(c.fidelityEnabled ? "on" : "off")
            .append(", microphysicsFidelity=")
            .append(c.microphysicsFidelityEnabled ? "on" : "off")
            .append(", climatology=")
            .append(c.climatologyEnabled ? "on" : "off")
            .append(", subtypes LP/HP/CLASSIC=")
            .append(c.lpStormCount)
            .append('/')
            .append(c.hpStormCount)
            .append('/')
            .append(c.classicStormCount)
            .append(", meanAnvil=")
            .append(number(c.meanAnvil01))
            .append(", maxAnvil=")
            .append(number(c.maxAnvil01))
            .append(", meanOutflow=")
            .append(number(c.meanOutflow01))
            .append(", maxOutflow=")
            .append(number(c.maxOutflow01))
            .append(", meanPrecipEff=")
            .append(number(c.meanPrecipitationEfficiency01))
            .append(", maxStormHailMm=")
            .append(number(c.maxStormHailSizeMm))
            .append(", gridMaxHailDiameterMm=")
            .append(number(c.gridMaxHailDiameterMm))
            .append(", gridMaxAnvil=")
            .append(number(c.gridMaxAnvilIce01))
            .append(", gridMaxOutflow=")
            .append(number(c.gridMaxOutflow01))
            .append("):\n");
        out.append("  climatology: season01=")
            .append(number(c.season01))
            .append(" regime01=")
            .append(number(c.regime01))
            .append(" spawnInterval=")
            .append(number(c.spawnIntervalSeconds))
            .append("s intensityMean=")
            .append(number(c.intensityMean01))
            .append(" hailPropensity=")
            .append(number(c.hailPropensity01))
            .append(" tornadoPropensity=")
            .append(number(c.tornadoPropensity01))
            .append(" bearing=")
            .append(number(c.preferredMotionBearingDegrees))
            .append(" speed=")
            .append(number(c.preferredMotionSpeedMps))
            .append("m/s spawns=")
            .append(c.longRunSpawnCount)
            .append(" tornadoes=")
            .append(c.longRunTornadoCount)
            .append(" meanIntensity=")
            .append(number(c.longRunMeanIntensity))
            .append(" meanHail=")
            .append(number(c.longRunMeanHail))
            .append(" trackDistanceM=")
            .append(number(c.longRunTrackDistanceMeters))
            .append(" maxTornadoCycle=")
            .append(c.maxTornadoCycleIndex)
            .append(" activeTornadoes=")
            .append(c.activeTornadoCount)
            .append("; deterministic proxy envelopes only, no historical data or operational skill.\n");
    }

    private void appendM63dText(StringBuilder out, WeatherAppReport report) {
        WeatherAppReport.M63dSummary d = report.m63d();
        out.append("M6.3d backend seasons/regimes (seasonName=")
            .append(d.seasonName)
            .append(", seasonIndex=")
            .append(d.seasonIndex)
            .append(", seasonProgress=")
            .append(number(d.seasonProgress01))
            .append(", seasonalPhase=")
            .append(number(d.seasonalPhase01))
            .append(", year=")
            .append(d.yearIndex)
            .append(", hemisphere=")
            .append(d.hemisphere)
            .append(", regimes=")
            .append(d.regimesEnabled ? "on" : "off")
            .append(", enso=")
            .append(number(d.ensoIndex))
            .append(", nao=")
            .append(number(d.naoIndex))
            .append(", monsoon=")
            .append(number(d.monsoonIndex))
            .append(", blocking=")
            .append(number(d.blocking01))
            .append(", jetRegime=")
            .append(number(d.jetRegimeIndex))
            .append(", jetSpeedFactor=")
            .append(number(d.jetSpeedFactor))
            .append(", stormTrackShiftX=")
            .append(number(d.stormTrackShiftX))
            .append(", stormTrackShiftZ=")
            .append(number(d.stormTrackShiftZ))
            .append(", stormFrequencyMultiplier=")
            .append(number(d.stormFrequencyMultiplier))
            .append(", wetDry=")
            .append(number(d.wetDryIndex))
            .append(", temperatureAnomalyC=")
            .append(number(d.temperatureAnomalyC))
            .append(", moistureAnomaly=")
            .append(number(d.moistureAnomaly01))
            .append(", wetSpellSeconds=")
            .append(number(d.wetSpellSeconds))
            .append(", drySpellSeconds=")
            .append(number(d.drySpellSeconds))
            .append(
                "; time-based season foundation and deterministic design proxy only, no gameplay/crop/HUD/Serene Seasons effect and no observational data or operational NWP skill.\n");
        out.append("  ocean: enabled=")
            .append(d.oceanEnabled ? "on" : "off")
            .append(" meanSstAnomalyC=")
            .append(number(d.meanSstAnomalyC))
            .append(" maxAbsSstAnomalyC=")
            .append(number(d.maxAbsSstAnomalyC))
            .append(" meanHeatTransport=")
            .append(number(d.meanOceanHeatTransport01))
            .append(" maxCurrentMps=")
            .append(number(d.maxOceanCurrentMps))
            .append(" meanRecycling=")
            .append(number(d.meanLandOceanRecycling01))
            .append(" maxRecycling=")
            .append(number(d.maxLandOceanRecycling01))
            .append(" recycledMoistureTotal=")
            .append(number(d.oceanRecycledMoistureTotal01))
            .append("; coarse bounded proxy, not a full ocean PDE.\n");
        out.append("  hydrology: enabled=")
            .append(d.hydrologyEnabled ? "on" : "off")
            .append(" meanRunoff=")
            .append(number(d.meanRunoff01))
            .append(" maxRunoff=")
            .append(number(d.maxRunoff01))
            .append(" meanRiverFlow=")
            .append(number(d.meanRiverFlow01))
            .append(" maxRiverFlow=")
            .append(number(d.maxRiverFlow01))
            .append(" maxFloodStorage=")
            .append(number(d.maxFloodStorage01))
            .append(" maxWetSpellSeconds=")
            .append(number(d.maxWetSpellSeconds))
            .append(" maxDrySpellSeconds=")
            .append(number(d.maxDrySpellSeconds))
            .append(" meanWetDryMemory=")
            .append(number(d.meanWetDryMemory01))
            .append(" routedTotal=")
            .append(number(d.hydrologyRoutedTotal01))
            .append(" lateralTotal=")
            .append(number(d.hydrologyLateralTotal01))
            .append(" floodSpillTotal=")
            .append(number(d.hydrologyFloodSpillTotal01))
            .append("; bounded proxy only, no Minecraft block/fluid/damage/crop/soil gameplay.\n");
    }

    private void appendM63eText(StringBuilder out, WeatherAppReport report) {
        WeatherAppReport.M63eSummary e = report.m63e();
        out.append("M6.3e ensemble/assimilation/verification (ensemble=")
            .append(e.ensembleEnabled ? "on" : "off")
            .append(", members=")
            .append(e.memberCount)
            .append(", forecastCount=")
            .append(e.forecastCount)
            .append(", spreadMeters=")
            .append(number(e.positionSpreadMeters))
            .append(", spread01=")
            .append(number(e.spread01))
            .append(", cov(Pxx/Pxz/Pzz)=")
            .append(number(e.covarianceXXMeters2))
            .append('/')
            .append(number(e.covarianceXZMeters2))
            .append('/')
            .append(number(e.covarianceZZMeters2))
            .append(", arrivalProb=")
            .append(number(e.arrivalProbability01))
            .append(", hazardProb=")
            .append(number(e.hazardProbability01))
            .append(", impactProb=")
            .append(number(e.impactProbability01))
            .append(", severeProb=")
            .append(number(e.severeProbability01))
            .append(", meanSeverity=")
            .append(number(e.meanSeverity01))
            .append("; bounded storm-only ensemble proxy, not NWP/PDE, no future tornado prediction.\n");
        out.append("  assimilation: enabled=")
            .append(e.assimilationEnabled ? "on" : "off")
            .append(" updates=")
            .append(e.assimilationUpdates)
            .append(" accepted=")
            .append(e.assimilationAccepted)
            .append(" rejected=")
            .append(e.assimilationRejected)
            .append(" covariance=")
            .append(number(e.assimilationCovariance01))
            .append(" spread=")
            .append(number(e.assimilationSpread01))
            .append(" gain=")
            .append(number(e.assimilationGain01))
            .append(" innovationMeters=")
            .append(number(e.assimilationInnovationMeters))
            .append(" innovationMps=")
            .append(number(e.assimilationInnovationMps))
            .append(" envInnovation=")
            .append(number(e.environmentInnovation))
            .append(" analyzedTemp/Moist/Pressure=")
            .append(number(e.analyzedTemperatureAnomalyC))
            .append('/')
            .append(number(e.analyzedMoistureAnomaly01))
            .append('/')
            .append(number(e.analyzedPressureAnomalyHpa))
            .append(" provider=")
            .append(oneLine(e.observationSource))
            .append(" synthetic=")
            .append(e.observationSynthetic)
            .append("; bounded EK-like proxy with observation-provider seam, no real data/NWP bundled.\n");
        out.append("  selfClimatology/verification: enabled=")
            .append(e.calibrationEnabled ? "on" : "off")
            .append(" samples=")
            .append(e.climatologySampleCount)
            .append(" totalSamples=")
            .append(e.climatologyTotalSamples)
            .append(" mean=")
            .append(number(e.climatologyMean01))
            .append(" std=")
            .append(number(e.climatologyStd01))
            .append(" return2y/10y/100y=")
            .append(number(e.returnLevel2y01))
            .append('/')
            .append(number(e.returnLevel10y01))
            .append('/')
            .append(number(e.returnLevel100y01))
            .append(" verificationRecords=")
            .append(e.verificationRecordCount)
            .append(" resolved=")
            .append(e.verificationResolvedCount)
            .append(" brier=")
            .append(number(e.brierScore))
            .append(" crps=")
            .append(number(e.crpsScore))
            .append(" calibrationError=")
            .append(number(e.calibrationError))
            .append(" hitRate=")
            .append(number(e.probabilisticHitRate))
            .append(" falseAlarmRate=")
            .append(number(e.probabilisticFalseAlarmRate))
            .append(
                "; model-output self-climatology only, not real-world calibrated; self-consistency unless an observation provider is supplied.\n");
        out.append("  predictiveWarnings: enabled=")
            .append(e.predictiveWarningsEnabled ? "on" : "off")
            .append(" issued=")
            .append(e.predictiveIssueCount)
            .append(" updated=")
            .append(e.predictiveUpdateCount)
            .append(" expired=")
            .append(e.predictiveExpireCount)
            .append(" active=")
            .append(e.predictiveActiveCount)
            .append(" minProbability=")
            .append(number(e.predictiveMinProbability01))
            .append(" minConfidence=")
            .append(number(e.predictiveMinConfidence01))
            .append(
                "; forecast-derived probabilistic lifecycle separate from observed-hazard warnings, pure backend only, no future tornado prediction.\n");
    }

    private void appendM63fText(StringBuilder out, WeatherAppReport report) {
        WeatherAppReport.M63fSummary w = report.m63f();
        out.append("M6.3f world-scale/grid sync (gridSync=")
            .append(w.gridSyncEnabled ? "on" : "off")
            .append(", intervalTicks=")
            .append(w.gridSyncIntervalTicks)
            .append(", rangeBlocks=")
            .append(number(w.gridSyncRangeBlocks))
            .append(", maxColumns=")
            .append(w.gridSyncMaxColumns)
            .append(", maxPayloadBytes=")
            .append(w.gridSyncMaxPayloadBytes)
            .append(", sparse=")
            .append(w.gridSyncSparseEnabled)
            .append(", delta=")
            .append(w.gridSyncDeltaEnabled)
            .append(", domains=")
            .append(w.domainsEnabled ? "on" : "off")
            .append(", maxDomains=")
            .append(w.domainMaxDomains)
            .append(", maxActiveRegions=")
            .append(w.domainMaxActiveRegions)
            .append(", blendMeters=")
            .append(number(w.domainBlendDistanceMeters))
            .append(", chunkBudget=")
            .append(w.domainMaxChunkSamplesPerStep)
            .append("):\n");
        out.append("  gridPersistence: lastWriteMs=")
            .append(number(w.gridPersistLastWriteNanos / 1_000_000.0D))
            .append(" lastReadMs=")
            .append(number(w.gridPersistLastReadNanos / 1_000_000.0D))
            .append(" lastEncodedBytes=")
            .append(w.gridPersistLastEncodedBytes)
            .append(" maxEncodedBytes=")
            .append(w.gridPersistMaxEncodedBytes)
            .append(" arrays=")
            .append(w.gridPersistLastArrays)
            .append(" sparseArrays=")
            .append(w.gridPersistLastSparseArrays)
            .append(" columns=")
            .append(w.gridPersistColumns)
            .append(" points=")
            .append(w.gridPersistPoints)
            .append(" writes=")
            .append(w.gridPersistWrites)
            .append(" reads=")
            .append(w.gridPersistReads)
            .append("; bounded v4-compatible sparse encoding/telemetry only.\n");
    }

    private void appendM63gText(StringBuilder out, WeatherAppReport report) {
        List<WeatherAppReport.SpatialTimelineRow> rows = report.spatialTimeline();
        if (rows.isEmpty()) return;
        int slots = 0;
        for (WeatherAppReport.SpatialTimelineRow row : rows) {
            if (row.sampleX == 0 && row.sampleZ == 0) slots++;
        }
        out.append("M6.3g per-slot spatial field snapshots (slots=")
            .append(slots)
            .append(", rows=")
            .append(rows.size())
            .append(", grid=5x5, end-of-slot sample):\n");
        double minTemp = Double.POSITIVE_INFINITY;
        double maxTemp = Double.NEGATIVE_INFINITY;
        double minPressure = Double.POSITIVE_INFINITY;
        double maxPressure = Double.NEGATIVE_INFINITY;
        double maxCloud = Double.NEGATIVE_INFINITY;
        double maxRain = Double.NEGATIVE_INFINITY;
        for (WeatherAppReport.SpatialTimelineRow row : rows) {
            if (Double.isFinite(row.temperatureC)) {
                minTemp = Math.min(minTemp, row.temperatureC);
                maxTemp = Math.max(maxTemp, row.temperatureC);
            }
            if (Double.isFinite(row.pressureHpa)) {
                minPressure = Math.min(minPressure, row.pressureHpa);
                maxPressure = Math.max(maxPressure, row.pressureHpa);
            }
            if (Double.isFinite(row.cloud01)) maxCloud = Math.max(maxCloud, row.cloud01);
            if (Double.isFinite(row.surfaceRainRate01)) maxRain = Math.max(maxRain, row.surfaceRainRate01);
        }
        if (!Double.isFinite(minTemp)) {
            minTemp = Double.NaN;
            maxTemp = Double.NaN;
        }
        if (!Double.isFinite(minPressure)) {
            minPressure = Double.NaN;
            maxPressure = Double.NaN;
        }
        if (!Double.isFinite(maxCloud)) maxCloud = Double.NaN;
        if (!Double.isFinite(maxRain)) maxRain = Double.NaN;
        out.append("  spatial minTemp=")
            .append(number(minTemp))
            .append("C maxTemp=")
            .append(number(maxTemp))
            .append("C minPressure=")
            .append(number(minPressure))
            .append("hPa maxPressure=")
            .append(number(maxPressure))
            .append("hPa maxCloud=")
            .append(number(maxCloud))
            .append(" maxSurfaceRain=")
            .append(number(maxRain))
            .append("\n");
    }

    private void appendHazardsText(StringBuilder out, WeatherAppReport report) {
        boolean enabled = cfgBool(report, "hazard.enabled");
        out.append("hazards (")
            .append(enabled ? "enabled" : "disabled")
            .append(", rows=")
            .append(
                report.hazards()
                    .size())
            .append("):\n");
        for (WeatherAppReport.HazardRow row : report.hazards()) {
            out.append("  id=")
                .append(row.id)
                .append(" type=")
                .append(oneLine(row.type))
                .append(" severity=")
                .append(oneLine(row.severity))
                .append(" active=")
                .append(row.active)
                .append(" intensity=")
                .append(number(row.intensity01))
                .append(" center=(")
                .append(number(row.centerX))
                .append(',')
                .append(number(row.centerZ))
                .append(')')
                .append(" start=(")
                .append(number(row.startX))
                .append(',')
                .append(number(row.startZ))
                .append(')')
                .append(" end=(")
                .append(number(row.endX))
                .append(',')
                .append(number(row.endZ))
                .append(')')
                .append(" radius=")
                .append(number(row.radiusMeters))
                .append("m")
                .append(" length=")
                .append(number(row.lengthMeters))
                .append("m")
                .append(" width=")
                .append(number(row.widthMeters))
                .append("m")
                .append(" bearing=")
                .append(number(row.bearingDegrees))
                .append("deg")
                .append(" observed=")
                .append(number(row.firstObservedAtSeconds))
                .append("s..")
                .append(number(row.lastObservedAtSeconds))
                .append("s")
                .append(" expires=")
                .append(number(row.expiresAtSeconds))
                .append("s")
                .append(" sourceStorm=")
                .append(row.sourceStormId)
                .append(" sourceTornado=")
                .append(row.sourceTornadoId)
                .append('\n');
        }
    }

    private void appendWarningsText(StringBuilder out, WeatherAppReport report) {
        boolean enabled = cfgBool(report, "warning.enabled");
        out.append("warnings (")
            .append(enabled ? "enabled" : "disabled")
            .append(", rows=")
            .append(
                report.warnings()
                    .size())
            .append("):\n");
        for (WeatherAppReport.WarningRow row : report.warnings()) {
            out.append("  id=")
                .append(row.id)
                .append(" type=")
                .append(oneLine(row.type))
                .append(" severity=")
                .append(oneLine(row.severity))
                .append(" state=")
                .append(oneLine(row.state))
                .append(" active=")
                .append(row.active)
                .append(" confidence=")
                .append(number(row.confidence01))
                .append(" center=(")
                .append(number(row.centerX))
                .append(',')
                .append(number(row.centerZ))
                .append(')')
                .append(" radius=")
                .append(number(row.radiusMeters))
                .append("m")
                .append(" issued=")
                .append(number(row.issuedAtSeconds))
                .append("s")
                .append(" updated=")
                .append(number(row.updatedAtSeconds))
                .append("s")
                .append(" expires=")
                .append(number(row.expiresAtSeconds))
                .append("s")
                .append(" sourceHazard=")
                .append(row.sourceHazardId)
                .append(" sourceStorm=")
                .append(row.sourceStormId)
                .append(" sourceTornado=")
                .append(row.sourceTornadoId)
                .append(" transitions=")
                .append(row.transitions)
                .append(" polygonVertices=")
                .append(row.polygonX.size())
                .append(" summary=")
                .append(oneLine(row.summary))
                .append('\n');
        }
    }

    private void appendUncertaintyText(StringBuilder out, WeatherAppReport report) {
        boolean enabled = cfgBool(report, "verification.enabled");
        out.append("uncertainty (")
            .append(enabled ? "enabled" : "disabled")
            .append(", rows=")
            .append(
                report.uncertainty()
                    .size())
            .append("):\n");
        for (WeatherAppReport.UncertaintyRow row : report.uncertainty()) {
            out.append("  stormId=")
                .append(row.stormId)
                .append(" basis=")
                .append(oneLine(row.nominalBasis))
                .append(" hazard=")
                .append(oneLine(row.nominalHazard))
                .append(" simulated=")
                .append(row.simulated)
                .append(" range=")
                .append(number(row.minRangeBlocks))
                .append("..")
                .append(number(row.nominalRangeBlocks))
                .append("..")
                .append(number(row.maxRangeBlocks))
                .append("blocks")
                .append(" eta=")
                .append(etaText(row.minEtaSeconds))
                .append("..")
                .append(etaText(row.nominalEtaSeconds))
                .append("..")
                .append(etaText(row.maxEtaSeconds))
                .append("s")
                .append(" bearing=")
                .append(number(row.minBearingDegrees))
                .append("..")
                .append(number(row.maxBearingDegrees))
                .append("deg")
                .append(" confidence=")
                .append(number(row.confidence01))
                .append(" members=")
                .append(row.memberCount)
                .append(" hasEtaWindow=")
                .append(row.hasEtaWindow)
                .append(" summary=")
                .append(oneLine(row.summary))
                .append('\n');
        }
    }

    private void appendVerificationText(StringBuilder out, WeatherAppReport report) {
        boolean enabled = cfgBool(report, "verification.enabled");
        VerificationSummary vs = report.verification();
        out.append("verification (")
            .append(enabled ? "enabled" : "disabled")
            .append(", forecastRecords=")
            .append(vs.forecastRecords)
            .append(", warningRecords=")
            .append(vs.warningRecords)
            .append("):\n");
        out.append("  forecastResolved=")
            .append(vs.forecastResolved)
            .append(" pending=")
            .append(vs.forecastPending)
            .append(" hits=")
            .append(vs.forecastHits)
            .append(" falseAlarms=")
            .append(vs.forecastFalseAlarms)
            .append(" misses=")
            .append(vs.forecastMisses)
            .append(" unknown=")
            .append(vs.forecastUnknown)
            .append(" hitRate=")
            .append(number(vs.forecastHitRate))
            .append(" falseAlarmRate=")
            .append(number(vs.forecastFalseAlarmRate))
            .append(" missRate=")
            .append(number(vs.forecastMissRate))
            .append(" brier=")
            .append(number(vs.forecastBrierScore))
            .append(" etaMae=")
            .append(etaText(vs.meanAbsoluteEtaErrorSeconds))
            .append("s")
            .append(" rangeMae=")
            .append(number(vs.meanAbsoluteRangeErrorMeters))
            .append("m")
            .append(" meanLead=")
            .append(number(vs.meanLeadTimeSeconds))
            .append("s")
            .append('\n');
        out.append("  warningResolved=")
            .append(vs.warningResolved)
            .append(" hits=")
            .append(vs.warningHits)
            .append(" falseAlarms=")
            .append(vs.warningFalseAlarms)
            .append(" misses=")
            .append(vs.warningMisses)
            .append(" hitRate=")
            .append(number(vs.warningHitRate))
            .append(" falseAlarmRate=")
            .append(number(vs.warningFalseAlarmRate))
            .append(" brier=")
            .append(number(vs.warningBrierScore))
            .append(" meanLead=")
            .append(number(vs.meanWarningLeadTimeSeconds))
            .append("s")
            .append('\n');
    }

    public String toHazardsCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(HAZARDS_HEADER)
            .append('\n');
        for (WeatherAppReport.HazardRow row : report.hazards()) {
            out.append(row.id)
                .append(',')
                .append(csvOrNa(row.type))
                .append(',')
                .append(csvOrNa(row.severity))
                .append(',')
                .append(row.active)
                .append(',')
                .append(number(row.intensity01))
                .append(',')
                .append(number(row.centerX))
                .append(',')
                .append(number(row.centerZ))
                .append(',')
                .append(number(row.startX))
                .append(',')
                .append(number(row.startZ))
                .append(',')
                .append(number(row.endX))
                .append(',')
                .append(number(row.endZ))
                .append(',')
                .append(number(row.radiusMeters))
                .append(',')
                .append(number(row.lengthMeters))
                .append(',')
                .append(number(row.widthMeters))
                .append(',')
                .append(number(row.bearingDegrees))
                .append(',')
                .append(number(row.firstObservedAtSeconds))
                .append(',')
                .append(number(row.lastObservedAtSeconds))
                .append(',')
                .append(number(row.expiresAtSeconds))
                .append(',')
                .append(row.sourceStormId)
                .append(',')
                .append(row.sourceTornadoId)
                .append('\n');
        }
        return out.toString();
    }

    public String toWarningsCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(WARNINGS_HEADER)
            .append('\n');
        for (WeatherAppReport.WarningRow row : report.warnings()) {
            out.append(row.id)
                .append(',')
                .append(csvOrNa(row.type))
                .append(',')
                .append(csvOrNa(row.severity))
                .append(',')
                .append(csvOrNa(row.state))
                .append(',')
                .append(row.active)
                .append(',')
                .append(number(row.confidence01))
                .append(',')
                .append(number(row.centerX))
                .append(',')
                .append(number(row.centerZ))
                .append(',')
                .append(number(row.radiusMeters))
                .append(',')
                .append(number(row.issuedAtSeconds))
                .append(',')
                .append(number(row.updatedAtSeconds))
                .append(',')
                .append(number(row.expiresAtSeconds))
                .append(',')
                .append(row.sourceHazardId)
                .append(',')
                .append(row.sourceStormId)
                .append(',')
                .append(row.sourceTornadoId)
                .append(',')
                .append(row.transitions)
                .append(',')
                .append(row.polygonX.size())
                .append(',')
                .append(csv(row.summary))
                .append('\n');
        }
        return out.toString();
    }

    public String toVerificationCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(VERIFICATION_HEADER)
            .append('\n');
        for (VerificationMonitor.ForecastRecord record : report.verificationForecasts()) {
            out.append("forecast,")
                .append(record.id)
                .append(',')
                .append(record.stormId)
                .append(',')
                .append(csvOrNa(record.basis == null ? null : record.basis.name()))
                .append(',')
                .append(csvOrNa(record.outcome))
                .append(',')
                .append(number(record.issuedAtSeconds))
                .append(',')
                .append(number(record.resolvedAtSeconds))
                .append(',')
                .append(number(record.leadTimeSeconds))
                .append(',')
                .append(number(record.etaErrorSeconds))
                .append(',')
                .append(number(record.rangeErrorMeters))
                .append(',')
                .append(number(record.brierComponent))
                .append(',')
                .append(number(record.confidence01))
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append('\n');
        }
        for (VerificationMonitor.WarningRecord record : report.verificationWarnings()) {
            out.append("warning,")
                .append(record.id)
                .append(',')
                .append(record.warningId)
                .append(',')
                .append(csvOrNa(record.type == null ? null : record.type.name()))
                .append(',')
                .append(csvOrNa(record.outcome))
                .append(',')
                .append(number(record.issuedAtSeconds))
                .append(',')
                .append(number(record.resolvedAtSeconds))
                .append(',')
                .append(number(record.leadTimeSeconds))
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(number(record.brierComponent))
                .append(',')
                .append(number(record.confidence01))
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append('\n');
        }
        VerificationSummary vs = report.verification();
        String[][] metrics = new String[][] { { "forecast_hit_rate", number(vs.forecastHitRate) },
            { "forecast_false_alarm_rate", number(vs.forecastFalseAlarmRate) },
            { "forecast_miss_rate", number(vs.forecastMissRate) },
            { "forecast_brier_score", number(vs.forecastBrierScore) },
            { "mean_absolute_eta_error_seconds", etaText(vs.meanAbsoluteEtaErrorSeconds) },
            { "mean_absolute_range_error_meters", number(vs.meanAbsoluteRangeErrorMeters) },
            { "mean_lead_time_seconds", number(vs.meanLeadTimeSeconds) },
            { "forecast_hits", Integer.toString(vs.forecastHits) },
            { "forecast_false_alarms", Integer.toString(vs.forecastFalseAlarms) },
            { "forecast_misses", Integer.toString(vs.forecastMisses) },
            { "forecast_pending", Integer.toString(vs.forecastPending) },
            { "forecast_unknown", Integer.toString(vs.forecastUnknown) },
            { "warning_hit_rate", number(vs.warningHitRate) },
            { "warning_false_alarm_rate", number(vs.warningFalseAlarmRate) },
            { "warning_misses", Integer.toString(vs.warningMisses) },
            { "warning_brier_score", number(vs.warningBrierScore) },
            { "mean_warning_lead_time_seconds", number(vs.meanWarningLeadTimeSeconds) } };
        for (String[] metric : metrics) {
            out.append("summary,,,forecast,,")
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(metric[0])
                .append(',')
                .append(metric[1])
                .append('\n');
        }
        return out.toString();
    }

    public String toEffectiveConfigCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(EFFECTIVE_CONFIG_HEADER)
            .append('\n');
        for (WeatherAppEffectiveConfig.Row row : report.effectiveConfig()) {
            out.append(csv(row.key()))
                .append(',')
                .append(csv(row.effectiveValue()))
                .append(',')
                .append(csv(row.defaultValue()))
                .append(',')
                .append(csv(row.presetValue()))
                .append(',')
                .append(csv(row.source()))
                .append(',')
                .append(csv(row.unit()))
                .append(',')
                .append(csv(row.range()))
                .append(',')
                .append(csv(row.description()))
                .append('\n');
        }
        return out.toString();
    }

    public String toTimelineCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(TIMELINE_HEADER)
            .append('\n');
        for (WeatherAppReport.TimelineSlot slot : report.timeline()) {
            boolean unavailable = slot.sampleCount <= 0;
            out.append(slot.slotIndex)
                .append(',')
                .append(number(slot.startSeconds))
                .append(',')
                .append(number(slot.endSeconds))
                .append(',')
                .append(slot.observerPresent)
                .append(',')
                .append(slot.sampleCount)
                .append(',')
                .append(number(slot.minTemperatureCelsius))
                .append(',')
                .append(number(slot.maxTemperatureCelsius))
                .append(',')
                .append(number(slot.maxWindSpeedMps))
                .append(',')
                .append(number(slot.maxJetSpeedMps))
                .append(',')
                .append(slot.activeStormCount < 0 ? NA : Integer.toString(slot.activeStormCount))
                .append(',')
                .append(number(slot.maxStormIntensity))
                .append(',')
                .append(csv(unavailable ? NA : joinIds(slot.stormIds)))
                .append(',')
                .append(csv(unavailable ? NA : joinIds(slot.tornadoIds)))
                .append(',')
                .append(slot.gridActive)
                .append(',')
                .append(number(slot.maxFrontogenesis01))
                .append(',')
                .append(number(slot.maxJetLift01))
                .append(',')
                .append(number(slot.minInitiationFactor01))
                .append(',')
                .append(number(slot.maxCinJPerKg))
                .append(',')
                .append(number(slot.maxColdPoolDepthMeters))
                .append(',')
                .append(number(slot.maxCloud01))
                .append(',')
                .append(number(slot.minNetRadiationWm2))
                .append(',')
                .append(number(slot.maxNetRadiationWm2))
                .append(',')
                .append(number(slot.maxSnowDepthMeters))
                .append(',')
                .append(number(slot.maxOrographicLift01))
                .append(',')
                .append(number(slot.maxRainShadow01))
                .append(',')
                .append(number(slot.maxTerrainBlocking01))
                .append(',')
                .append(number(slot.maxPrecipitationProxy01))
                .append(',')
                .append(number(slot.maxRain01))
                .append(',')
                .append(number(slot.maxSnow01))
                .append(',')
                .append(number(slot.maxGraupel01))
                .append(',')
                .append(number(slot.maxReflectivityDbz))
                .append(',')
                .append(number(slot.maxSubCloudEvaporation01))
                .append(',')
                .append(number(slot.meanPrecipitationEfficiency01))
                .append(',')
                .append(number(slot.minFreezingLevelMeters))
                .append(',')
                .append(number(slot.maxFreezingLevelMeters))
                .append('\n');
        }
        return out.toString();
    }

    public String toWindProfileCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(WIND_PROFILE_HEADER)
            .append('\n');
        for (WeatherAppReport.WindLevel level : report.windProfile()) {
            out.append(number(level.heightMeters))
                .append(',')
                .append(number(level.temperatureCelsius))
                .append(',')
                .append(number(level.dewPointCelsius))
                .append(',')
                .append(number(level.pressureHpa))
                .append(',')
                .append(number(level.windXMps))
                .append(',')
                .append(number(level.windZMps))
                .append(',')
                .append(number(level.windSpeedMps))
                .append('\n');
        }
        return out.toString();
    }

    public String toTracksCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(TRACKS_HEADER)
            .append('\n');
        for (WeatherAppReport.StormRow row : report.storms()) {
            out.append("storm,")
                .append(row.id)
                .append(',')
                .append(NA)
                .append(',')
                .append(csvOrNa(row.mode))
                .append(',')
                .append(csvOrNa(row.stage))
                .append(',')
                .append(number(row.x))
                .append(',')
                .append(number(row.z))
                .append(',')
                .append(number(row.velocityMps))
                .append(',')
                .append(number(row.radiusMeters))
                .append(',')
                .append(number(row.intensity))
                .append(',')
                .append(row.active)
                .append(',')
                .append(row.simulated)
                .append(',')
                .append(csvOrNa(row.moverHand))
                .append(',')
                .append(number(row.rotation))
                .append(',')
                .append(number(row.srh0to1))
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append('\n');
        }
        for (WeatherAppReport.TornadoRow row : report.tornadoes()) {
            out.append("tornado,")
                .append(row.id)
                .append(',')
                .append(row.parentStormId)
                .append(',')
                .append(NA)
                .append(',')
                .append(csvOrNa(row.stage))
                .append(',')
                .append(number(row.x))
                .append(',')
                .append(number(row.z))
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(number(row.strength))
                .append(',')
                .append(NA)
                .append(',')
                .append(row.simulated)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(NA)
                .append(',')
                .append(number(row.windMps))
                .append(',')
                .append(number(row.peakWindMps))
                .append(',')
                .append(csvOrNa(row.efProxy))
                .append(',')
                .append(number(row.ageSeconds))
                .append('\n');
        }
        return out.toString();
    }

    /**
     * Renders one clearly final-state atmosphere-grid summary row (time 0..final simulated seconds). Per-slot grid
     * history lives in timeline.csv/timeline JSON so final state is never mislabeled as a historical slot.
     */
    public String toAtmosphereCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.GridSummary gs = report.grid();
        StringBuilder out = new StringBuilder();
        out.append(ATMOSPHERE_HEADER)
            .append('\n');
        appendAtmosphereRow(
            out,
            0,
            0.0D,
            report.current().timeSeconds,
            gs.active,
            gs,
            gs.maxFrontogenesis01,
            gs.maxJetLift01,
            gs.minInitiationFactor01,
            gs.maxCinJPerKg);
        return out.toString();
    }

    private static void appendAtmosphereRow(StringBuilder out, int slotIndex, double startSeconds, double endSeconds,
        boolean gridActive, WeatherAppReport.GridSummary gs, double maxFrontogenesis, double maxJetLift,
        double minInitiation, double maxCin) {
        out.append(slotIndex)
            .append(',')
            .append(number(startSeconds))
            .append(',')
            .append(number(endSeconds))
            .append(',')
            .append(gridActive)
            .append(',')
            .append(gridActive ? Long.toString(gs.updateCount) : NA)
            .append(',')
            .append(number(gridActive ? gs.meanTemperatureC : Double.NaN))
            .append(',')
            .append(number(gridActive ? gs.minTemperatureC : Double.NaN))
            .append(',')
            .append(number(gridActive ? gs.maxTemperatureC : Double.NaN))
            .append(',')
            .append(number(gridActive ? gs.meanHumidity : Double.NaN))
            .append(',')
            .append(number(gridActive ? gs.meanPressurePerturbHpa : Double.NaN))
            .append(',')
            .append(number(gridActive ? gs.maxWindMps : Double.NaN))
            .append(',')
            .append(number(gridActive ? gs.meanCloud01 : Double.NaN))
            .append(',')
            .append(number(gridActive ? gs.maxColdPoolDepthMeters : Double.NaN))
            .append(',')
            .append(number(gridActive ? gs.meanPblDepthMeters : Double.NaN))
            .append(',')
            .append(number(maxCin))
            .append(',')
            .append(number(minInitiation))
            .append(',')
            .append(number(maxFrontogenesis))
            .append(',')
            .append(number(maxJetLift))
            .append(',')
            .append(gridActive ? Integer.toString(gs.feedbackStormCount) : NA)
            .append(',')
            .append(number(gridActive ? gs.feedbackCoolingC : Double.NaN))
            .append(',')
            .append(number(gridActive ? gs.feedbackMoistureSink : Double.NaN))
            .append('\n');
    }

    /** Renders the observer-column multi-level grid profile as CSV. */
    public String toGridProfileCsv(WeatherAppReport report) {
        require(report);
        StringBuilder out = new StringBuilder();
        out.append(GRID_PROFILE_HEADER)
            .append('\n');
        for (WeatherAppReport.GridLevelRow row : report.gridProfile()) {
            out.append(row.levelIndex)
                .append(',')
                .append(number(row.heightMeters))
                .append(',')
                .append(number(row.temperatureC))
                .append(',')
                .append(number(row.dewPointC))
                .append(',')
                .append(number(row.pressureHpa))
                .append(',')
                .append(number(row.humidity))
                .append(',')
                .append(number(row.windXMps))
                .append(',')
                .append(number(row.windZMps))
                .append(',')
                .append(number(row.cloud01))
                .append(',')
                .append(number(row.columnFrontogenesis01))
                .append(',')
                .append(number(row.columnJetLift01))
                .append(',')
                .append(number(row.columnFrontLift01))
                .append(',')
                .append(number(row.coldPoolDepthMeters))
                .append(',')
                .append(number(row.elevationMeters))
                .append(',')
                .append(csvOrNa(row.surfaceType))
                .append(',')
                .append(number(row.slope01))
                .append(',')
                .append(number(row.vegetation01))
                .append(',')
                .append(number(row.surfaceMoisture01))
                .append(',')
                .append(number(row.rootZoneMoisture01))
                .append(',')
                .append(number(row.snowDepthMeters))
                .append(',')
                .append(number(row.snowAlbedo01))
                .append(',')
                .append(number(row.surfaceAlbedo01))
                .append(',')
                .append(number(row.absorbedSolarWm2))
                .append(',')
                .append(number(row.longwaveLossWm2))
                .append(',')
                .append(number(row.netRadiationWm2))
                .append(',')
                .append(number(row.sensibleHeatFluxWm2))
                .append(',')
                .append(number(row.latentHeatFluxWm2))
                .append(',')
                .append(number(row.orographicLift01))
                .append(',')
                .append(number(row.rainShadow01))
                .append(',')
                .append(number(row.terrainBlocking01))
                .append(',')
                .append(number(row.precipitationProxy01))
                .append(',')
                .append(number(row.cloudLiquid01))
                .append(',')
                .append(number(row.cloudIce01))
                .append(',')
                .append(number(row.rain01))
                .append(',')
                .append(number(row.snow01))
                .append(',')
                .append(number(row.graupel01))
                .append('\n');
        }
        return out.toString();
    }

    /**
     * Renders one final-state surface/terrain summary row (surface/terrain enabled flags, land-cover counts, soil/snow
     * state, radiation/turbulent fluxes and orography maxima) as CSV.
     */
    public String toSurfaceCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.GridSummary gs = report.grid();
        StringBuilder out = new StringBuilder();
        out.append(SURFACE_HEADER)
            .append('\n');
        out.append(gs.surfaceEnabled)
            .append(',')
            .append(gs.terrainEnabled)
            .append(',')
            .append(gs.landCellCount)
            .append(',')
            .append(gs.waterCellCount)
            .append(',')
            .append(gs.iceCellCount)
            .append(',')
            .append(gs.vegetationCellCount)
            .append(',')
            .append(number(gs.meanSlope01))
            .append(',')
            .append(number(gs.maxSlope01))
            .append(',')
            .append(number(gs.meanSurfaceMoisture01))
            .append(',')
            .append(number(gs.meanRootZoneMoisture01))
            .append(',')
            .append(number(gs.meanSnowDepthMeters))
            .append(',')
            .append(number(gs.maxSnowDepthMeters))
            .append(',')
            .append(number(gs.meanSnowAlbedo01))
            .append(',')
            .append(number(gs.meanSurfaceAlbedo01))
            .append(',')
            .append(number(gs.meanAbsorbedSolarWm2))
            .append(',')
            .append(number(gs.meanLongwaveLossWm2))
            .append(',')
            .append(number(gs.minNetRadiationWm2))
            .append(',')
            .append(number(gs.meanNetRadiationWm2))
            .append(',')
            .append(number(gs.maxNetRadiationWm2))
            .append(',')
            .append(number(gs.meanSensibleHeatFluxWm2))
            .append(',')
            .append(number(gs.meanLatentHeatFluxWm2))
            .append(',')
            .append(number(gs.maxOrographicLift01))
            .append(',')
            .append(number(gs.maxRainShadow01))
            .append(',')
            .append(number(gs.maxTerrainBlocking01))
            .append(',')
            .append(number(gs.maxPrecipitationProxy01))
            .append('\n');
        return out.toString();
    }

    /**
     * Renders one final-state cloud/moisture microphysics summary row (effective settings, hydrometeor maxima,
     * precipitation flux/surface rates, reflectivity, freezing/snow levels, evaporation and efficiency proxies) as
     * CSV.
     */
    public String toMicrophysicsCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.GridSummary gs = report.grid();
        StringBuilder out = new StringBuilder();
        out.append(MICROPHYSICS_HEADER)
            .append('\n');
        out.append(gs.microphysicsEnabled)
            .append(',')
            .append(csvOrNa(cfg(report, "microphysics.enabled")))
            .append(',')
            .append(number(cfgDouble(report, "microphysics.autoconversionPerSecond")))
            .append(',')
            .append(number(cfgDouble(report, "microphysics.accretionPerSecond")))
            .append(',')
            .append(number(cfgDouble(report, "microphysics.rimingPerSecond")))
            .append(',')
            .append(number(cfgDouble(report, "microphysics.graupelFraction")))
            .append(',')
            .append(number(cfgDouble(report, "microphysics.evaporationPerSecond")))
            .append(',')
            .append(number(gs.meanCloudLiquid01))
            .append(',')
            .append(number(gs.meanCloudIce01))
            .append(',')
            .append(number(gs.maxRain01))
            .append(',')
            .append(number(gs.maxSnow01))
            .append(',')
            .append(number(gs.maxGraupel01))
            .append(',')
            .append(number(gs.meanPrecipitationFlux01))
            .append(',')
            .append(number(gs.maxPrecipitationFlux01))
            .append(',')
            .append(number(gs.maxSurfaceRainRate01))
            .append(',')
            .append(number(gs.maxSurfaceSnowRate01))
            .append(',')
            .append(number(gs.meanReflectivityDbz))
            .append(',')
            .append(number(gs.maxReflectivityDbz))
            .append(',')
            .append(number(gs.meanFreezingLevelMeters))
            .append(',')
            .append(number(gs.minFreezingLevelMeters))
            .append(',')
            .append(number(gs.maxFreezingLevelMeters))
            .append(',')
            .append(number(gs.meanSnowLevelMeters))
            .append(',')
            .append(number(gs.meanSubCloudEvaporation01))
            .append(',')
            .append(number(gs.maxSubCloudEvaporation01))
            .append(',')
            .append(number(gs.meanPrecipitationEfficiency01))
            .append(',')
            .append(number(gs.maxPrecipitationEfficiency01))
            .append('\n');
        return out.toString();
    }

    /** Renders final active-storm grid feedback inputs and aggregate grid feedback metrics as CSV. */
    public String toStormFeedbackCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.GridSummary gs = report.grid();
        StringBuilder out = new StringBuilder();
        out.append(STORM_FEEDBACK_HEADER)
            .append('\n');
        for (WeatherAppReport.StormFeedbackRow row : report.stormFeedback()) {
            out.append(number(report.current().timeSeconds))
                .append(',')
                .append(row.stormId)
                .append(',')
                .append(number(row.x))
                .append(',')
                .append(number(row.z))
                .append(',')
                .append(number(row.radiusMeters))
                .append(',')
                .append(number(row.precipitation01))
                .append(',')
                .append(number(row.downdraft01))
                .append(',')
                .append(number(row.coldPoolStrength01))
                .append(',')
                .append(gs.feedbackStormCount)
                .append(',')
                .append(number(gs.feedbackCoolingC))
                .append(',')
                .append(number(gs.feedbackMoistureSink))
                .append(',')
                .append(number(gs.feedbackEvapReturn))
                .append(',')
                .append(number(gs.feedbackColdPoolAddedMeters))
                .append(',')
                .append(number(gs.feedbackWindPeakMps))
                .append('\n');
        }
        return out.toString();
    }

    /**
     * Renders the shared M4/M6 deterministic weather-report text from the app's final runtime state.
     */
    public String toSharedWeatherReportText(WeatherAppReport report) {
        require(report);
        if (report.weatherReport() == null) {
            throw new IllegalArgumentException("report does not carry a shared WeatherReport view");
        }
        return new com.mrfuzzihead.fuzziweatherplus.weather.awareness.WeatherReportFormatter()
            .toText(report.weatherReport());
    }

    /** Renders baroclinic wave/cyclone lifecycle diagnostics as CSV. */
    public String toBaroclinicCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63bSummary m = report.m63b();
        StringBuilder out = new StringBuilder();
        out.append(BAROCLINIC_HEADER)
            .append('\n');
        for (WeatherAppReport.BaroclinicWaveRow row : m.baroclinicWaves) {
            out.append(row.pressureSystemId)
                .append(',')
                .append(oneLine(row.kind))
                .append(',')
                .append(oneLine(row.stage))
                .append(',')
                .append(number(row.strength01))
                .append(',')
                .append(number(row.occlusion01))
                .append(',')
                .append(number(row.ageSeconds))
                .append(',')
                .append(number(row.frontStrength01))
                .append(',')
                .append(number(row.thermalAdvection01))
                .append(',')
                .append(number(row.frontogenesis01))
                .append(',')
                .append(number(row.thermalWindMps))
                .append(',')
                .append(number(row.jetCoupling01))
                .append(',')
                .append(number(row.baroclinicPotential01))
                .append(',')
                .append(number(row.pressureTendencyHpaPerSecond))
                .append(',')
                .append(number(row.lastPressureDeltaHpa))
                .append(',')
                .append(row.dissipated)
                .append('\n');
        }
        return out.toString();
    }

    /** Renders mass/moisture/thermal budget and resolved-convection diagnostics as one summary CSV row. */
    public String toConservationCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63bSummary m = report.m63b();
        StringBuilder out = new StringBuilder();
        out.append(CONSERVATION_HEADER)
            .append('\n');
        out.append(m.conservationEnabled)
            .append(',')
            .append(m.synopticEnabled)
            .append(',')
            .append(m.resolvedConvectionEnabled)
            .append(',')
            .append(number(m.dryAirMass))
            .append(',')
            .append(number(m.moisture))
            .append(',')
            .append(number(m.thermalEnergy))
            .append(',')
            .append(number(m.massClosureError))
            .append(',')
            .append(number(m.moistureClosureError))
            .append(',')
            .append(number(m.thermalEnergyClosureError))
            .append(',')
            .append(number(m.boundaryMassFlux))
            .append(',')
            .append(number(m.boundaryMoistureFlux))
            .append(',')
            .append(number(m.boundaryThermalEnergyFlux))
            .append(',')
            .append(number(m.surfaceMoistureFlux))
            .append(',')
            .append(number(m.surfaceThermalEnergyFlux))
            .append(',')
            .append(number(m.microphysicsMoistureSource))
            .append(',')
            .append(number(m.stormHandoffMoisture))
            .append(',')
            .append(number(m.synopticExchangeMoisture))
            .append(',')
            .append(number(m.resolvedConvectionMoisture))
            .append(',')
            .append(number(m.numericalDissipationMoisture))
            .append(',')
            .append(m.resolvedCandidateCount)
            .append(',')
            .append(m.resolvedTriggerCount)
            .append(',')
            .append(number(m.resolvedConsumedMoisture))
            .append(',')
            .append(number(m.resolvedConsumedEnergyC))
            .append(',')
            .append(number(m.observerCapeJPerKg))
            .append(',')
            .append(number(m.observerCinJPerKg))
            .append(',')
            .append(number(m.observerConvergence01))
            .append(',')
            .append(number(m.observerMoistureFluxConvergence01))
            .append(',')
            .append(number(m.observerMoisture01))
            .append(',')
            .append(number(m.observerLift01))
            .append(',')
            .append(number(m.observerScore01))
            .append(',')
            .append(m.observerTriggerable)
            .append('\n');
        return out.toString();
    }

    /** Renders M6.3c storm subtype/anvil/outflow/precip-efficiency and grid fidelity diagnostics as CSV. */
    public String toFidelityCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63cSummary c = report.m63c();
        StringBuilder out = new StringBuilder();
        out.append(FIDELITY_HEADER)
            .append('\n');
        out.append(c.fidelityEnabled)
            .append(',')
            .append(c.microphysicsFidelityEnabled)
            .append(',')
            .append(c.climatologyEnabled)
            .append(',')
            .append(c.lpStormCount)
            .append(',')
            .append(c.hpStormCount)
            .append(',')
            .append(c.classicStormCount)
            .append(',')
            .append(number(c.meanAnvil01))
            .append(',')
            .append(number(c.maxAnvil01))
            .append(',')
            .append(number(c.meanOutflow01))
            .append(',')
            .append(number(c.maxOutflow01))
            .append(',')
            .append(number(c.meanPrecipitationEfficiency01))
            .append(',')
            .append(number(c.meanColdPoolCoupling01))
            .append(',')
            .append(number(c.maxStormHailSizeMm))
            .append(',')
            .append(number(c.gridMeanHailMass01))
            .append(',')
            .append(number(c.gridMaxHailMass01))
            .append(',')
            .append(number(c.gridMeanHailDiameterMm))
            .append(',')
            .append(number(c.gridMaxHailDiameterMm))
            .append(',')
            .append(number(c.gridMeanAnvilIce01))
            .append(',')
            .append(number(c.gridMaxAnvilIce01))
            .append(',')
            .append(number(c.gridMeanOutflow01))
            .append(',')
            .append(number(c.gridMaxOutflow01))
            .append(',')
            .append(c.maxTornadoCycleIndex)
            .append(',')
            .append(c.activeTornadoCount)
            .append('\n');
        return out.toString();
    }

    /** Renders deterministic storm-climatology envelope and long-run diagnostics as CSV. */
    public String toClimatologyCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63cSummary c = report.m63c();
        StringBuilder out = new StringBuilder();
        out.append(CLIMATOLOGY_HEADER)
            .append('\n');
        out.append(c.climatologyEnabled)
            .append(',')
            .append(number(c.season01))
            .append(',')
            .append(number(c.regime01))
            .append(',')
            .append(number(c.spawnIntervalSeconds))
            .append(',')
            .append(number(c.intensityMean01))
            .append(',')
            .append(number(c.hailPropensity01))
            .append(',')
            .append(number(c.tornadoPropensity01))
            .append(',')
            .append(number(c.preferredMotionBearingDegrees))
            .append(',')
            .append(number(c.preferredMotionSpeedMps))
            .append(',')
            .append(c.longRunSpawnCount)
            .append(',')
            .append(c.longRunTornadoCount)
            .append(',')
            .append(number(c.longRunMeanIntensity))
            .append(',')
            .append(number(c.longRunMeanHail))
            .append(',')
            .append(number(c.longRunTrackDistanceMeters))
            .append(',')
            .append(c.singleCellSpawns)
            .append(',')
            .append(c.multicellSpawns)
            .append(',')
            .append(c.squallSpawns)
            .append(',')
            .append(c.bowSpawns)
            .append(',')
            .append(c.mcsSpawns)
            .append(',')
            .append(c.supercellSpawns)
            .append(',')
            .append(c.lpSubtypeSpawns)
            .append(',')
            .append(c.classicSubtypeSpawns)
            .append(',')
            .append(c.hpSubtypeSpawns)
            .append('\n');
        return out.toString();
    }

    /** Renders M6.3d multi-day climate-regime and season diagnostics as CSV. */
    public String toRegimesCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63dSummary d = report.m63d();
        StringBuilder out = new StringBuilder();
        out.append(REGIMES_HEADER)
            .append('\n');
        out.append(d.regimesEnabled)
            .append(',')
            .append(oneLine(d.seasonName))
            .append(',')
            .append(d.seasonIndex)
            .append(',')
            .append(number(d.seasonProgress01))
            .append(',')
            .append(d.yearIndex)
            .append(',')
            .append(oneLine(d.hemisphere))
            .append(',')
            .append(number(d.ensoIndex))
            .append(',')
            .append(number(d.naoIndex))
            .append(',')
            .append(number(d.monsoonIndex))
            .append(',')
            .append(number(d.blocking01))
            .append(',')
            .append(number(d.jetRegimeIndex))
            .append(',')
            .append(number(d.jetSpeedFactor))
            .append(',')
            .append(number(d.stormTrackShiftX))
            .append(',')
            .append(number(d.stormTrackShiftZ))
            .append(',')
            .append(number(d.stormFrequencyMultiplier))
            .append(',')
            .append(number(d.wetDryIndex))
            .append(',')
            .append(number(d.temperatureAnomalyC))
            .append(',')
            .append(number(d.moistureAnomaly01))
            .append(',')
            .append(number(d.wetSpellSeconds))
            .append(',')
            .append(number(d.drySpellSeconds))
            .append('\n');
        return out.toString();
    }

    /** Renders M6.3d ocean SST/current/heat-transport/recycling diagnostics as CSV. */
    public String toOceanCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63dSummary d = report.m63d();
        StringBuilder out = new StringBuilder();
        out.append(OCEAN_HEADER)
            .append('\n');
        out.append(d.oceanEnabled)
            .append(',')
            .append(number(d.meanSstAnomalyC))
            .append(',')
            .append(number(d.maxAbsSstAnomalyC))
            .append(',')
            .append(number(d.meanOceanHeatTransport01))
            .append(',')
            .append(number(d.maxOceanCurrentMps))
            .append(',')
            .append(number(d.meanLandOceanRecycling01))
            .append(',')
            .append(number(d.maxLandOceanRecycling01))
            .append(',')
            .append(number(d.oceanRecycledMoistureTotal01))
            .append('\n');
        return out.toString();
    }

    /** Renders M6.3d land-memory/hydrology runoff/river/flood/spell diagnostics as CSV. */
    public String toHydrologyCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63dSummary d = report.m63d();
        StringBuilder out = new StringBuilder();
        out.append(HYDROLOGY_HEADER)
            .append('\n');
        out.append(d.hydrologyEnabled)
            .append(',')
            .append(number(d.meanRunoff01))
            .append(',')
            .append(number(d.maxRunoff01))
            .append(',')
            .append(number(d.meanRiverFlow01))
            .append(',')
            .append(number(d.maxRiverFlow01))
            .append(',')
            .append(number(d.meanFloodStorage01))
            .append(',')
            .append(number(d.maxFloodStorage01))
            .append(',')
            .append(number(d.maxWetSpellSeconds))
            .append(',')
            .append(number(d.maxDrySpellSeconds))
            .append(',')
            .append(number(d.meanWetDryMemory01))
            .append(',')
            .append(number(d.hydrologyRoutedTotal01))
            .append(',')
            .append(number(d.hydrologyLateralTotal01))
            .append(',')
            .append(number(d.hydrologyFloodSpillTotal01))
            .append('\n');
        return out.toString();
    }

    /** Renders M6.3e ensemble forecast diagnostics as CSV. */
    public String toEnsembleCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63eSummary e = report.m63e();
        StringBuilder out = new StringBuilder();
        out.append(ENSEMBLE_HEADER)
            .append('\n');
        out.append(e.ensembleEnabled)
            .append(',')
            .append(e.memberCount)
            .append(',')
            .append(e.forecastCount)
            .append(',')
            .append(number(e.positionSpreadMeters))
            .append(',')
            .append(number(e.spread01))
            .append(',')
            .append(number(e.covarianceXXMeters2))
            .append(',')
            .append(number(e.covarianceXZMeters2))
            .append(',')
            .append(number(e.covarianceZZMeters2))
            .append(',')
            .append(number(e.arrivalProbability01))
            .append(',')
            .append(number(e.hazardProbability01))
            .append(',')
            .append(number(e.impactProbability01))
            .append(',')
            .append(number(e.severeProbability01))
            .append(',')
            .append(number(e.meanSeverity01))
            .append('\n');
        return out.toString();
    }

    /** Renders M6.3e assimilation diagnostics as CSV. */
    public String toAssimilationCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63eSummary e = report.m63e();
        StringBuilder out = new StringBuilder();
        out.append(ASSIMILATION_HEADER)
            .append('\n');
        out.append(e.assimilationEnabled)
            .append(',')
            .append(e.assimilationUpdates)
            .append(',')
            .append(e.assimilationAccepted)
            .append(',')
            .append(e.assimilationRejected)
            .append(',')
            .append(number(e.assimilationCovariance01))
            .append(',')
            .append(number(e.assimilationSpread01))
            .append(',')
            .append(number(e.assimilationGain01))
            .append(',')
            .append(number(e.assimilationInnovationMeters))
            .append(',')
            .append(number(e.assimilationInnovationMps))
            .append(',')
            .append(number(e.environmentInnovation))
            .append(',')
            .append(number(e.analyzedTemperatureAnomalyC))
            .append(',')
            .append(number(e.analyzedMoistureAnomaly01))
            .append(',')
            .append(number(e.analyzedPressureAnomalyHpa))
            .append(',')
            .append(oneLine(e.observationSource))
            .append(',')
            .append(e.observationSynthetic)
            .append('\n');
        return out.toString();
    }

    /** Renders M6.3e self-climatology/probabilistic verification diagnostics as CSV. */
    public String toCalibrationCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63eSummary e = report.m63e();
        StringBuilder out = new StringBuilder();
        out.append(CALIBRATION_HEADER)
            .append('\n');
        out.append(e.calibrationEnabled)
            .append(',')
            .append(e.climatologySampleCount)
            .append(',')
            .append(e.climatologyTotalSamples)
            .append(',')
            .append(number(e.climatologyMean01))
            .append(',')
            .append(number(e.climatologyStd01))
            .append(',')
            .append(number(e.returnLevel2y01))
            .append(',')
            .append(number(e.returnLevel10y01))
            .append(',')
            .append(number(e.returnLevel100y01))
            .append(',')
            .append(e.verificationRecordCount)
            .append(',')
            .append(e.verificationResolvedCount)
            .append(',')
            .append(number(e.brierScore))
            .append(',')
            .append(number(e.crpsScore))
            .append(',')
            .append(number(e.calibrationError))
            .append(',')
            .append(number(e.probabilisticHitRate))
            .append(',')
            .append(number(e.probabilisticFalseAlarmRate))
            .append('\n');
        return out.toString();
    }

    /** Renders M6.3e predictive warning lifecycle diagnostics as CSV. */
    public String toPredictiveWarningsCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63eSummary e = report.m63e();
        StringBuilder out = new StringBuilder();
        out.append(PREDICTIVE_HEADER)
            .append('\n');
        out.append(e.predictiveWarningsEnabled)
            .append(',')
            .append(e.predictiveIssueCount)
            .append(',')
            .append(e.predictiveUpdateCount)
            .append(',')
            .append(e.predictiveExpireCount)
            .append(',')
            .append(e.predictiveActiveCount)
            .append(',')
            .append(number(e.predictiveMinProbability01))
            .append(',')
            .append(number(e.predictiveMinConfidence01))
            .append(',')
            .append(oneLine(e.observationSource))
            .append(',')
            .append(e.observationSynthetic)
            .append('\n');
        return out.toString();
    }

    /** Renders opt-in per-slot 5x5 spatial field rows as CSV (empty string when disabled). */
    public String toSpatialTimelineCsv(WeatherAppReport report) {
        require(report);
        if (report.spatialTimeline()
            .isEmpty()) return "";
        StringBuilder out = new StringBuilder(2048);
        out.append(SPATIAL_TIMELINE_HEADER)
            .append('\n');
        for (WeatherAppReport.SpatialTimelineRow row : report.spatialTimeline()) {
            out.append(row.slotIndex)
                .append(',')
                .append(number(row.startSeconds))
                .append(',')
                .append(number(row.endSeconds))
                .append(',')
                .append(row.sampleX)
                .append(',')
                .append(row.sampleZ)
                .append(',')
                .append(number(row.x))
                .append(',')
                .append(number(row.z))
                .append(',')
                .append(number(row.temperatureC))
                .append(',')
                .append(number(row.pressureHpa))
                .append(',')
                .append(number(row.humidity))
                .append(',')
                .append(number(row.cloud01))
                .append(',')
                .append(number(row.windXMps))
                .append(',')
                .append(number(row.windZMps))
                .append(',')
                .append(number(row.capeJPerKg))
                .append(',')
                .append(number(row.surfaceMoisture01))
                .append(',')
                .append(number(row.rootZoneMoisture01))
                .append(',')
                .append(number(row.snowDepthMeters))
                .append(',')
                .append(number(row.surfaceRainRate01))
                .append(',')
                .append(number(row.reflectivityDbz))
                .append(',')
                .append(row.surfaceEnabled)
                .append(',')
                .append(row.terrainEnabled)
                .append(',')
                .append(row.microphysicsEnabled)
                .append('\n');
        }
        return out.toString();
    }

    /** Renders M6.3f grid-sync/domain/grid persistence scale diagnostics as CSV. */
    public String toWorldScaleCsv(WeatherAppReport report) {
        require(report);
        WeatherAppReport.M63fSummary w = report.m63f();
        StringBuilder out = new StringBuilder();
        out.append(WORLD_SCALE_HEADER)
            .append('\n');
        out.append(w.gridSyncEnabled)
            .append(',')
            .append(w.gridSyncIntervalTicks)
            .append(',')
            .append(number(w.gridSyncRangeBlocks))
            .append(',')
            .append(w.gridSyncMaxColumns)
            .append(',')
            .append(w.gridSyncMaxPayloadBytes)
            .append(',')
            .append(w.gridSyncSparseEnabled)
            .append(',')
            .append(w.gridSyncDeltaEnabled)
            .append(',')
            .append(w.domainsEnabled)
            .append(',')
            .append(w.domainMaxDomains)
            .append(',')
            .append(w.domainMaxActiveRegions)
            .append(',')
            .append(number(w.domainBlendDistanceMeters))
            .append(',')
            .append(w.domainMaxChunkSamplesPerStep)
            .append(',')
            .append(w.gridPersistLastWriteNanos)
            .append(',')
            .append(w.gridPersistLastReadNanos)
            .append(',')
            .append(w.gridPersistLastEncodedBytes)
            .append(',')
            .append(w.gridPersistMaxEncodedBytes)
            .append(',')
            .append(w.gridPersistLastArrays)
            .append(',')
            .append(w.gridPersistLastSparseArrays)
            .append(',')
            .append(w.gridPersistColumns)
            .append(',')
            .append(w.gridPersistPoints)
            .append(',')
            .append(w.gridPersistWrites)
            .append(',')
            .append(w.gridPersistReads)
            .append('\n');
        return out.toString();
    }

    /**
     * Writes the selected output files into {@code outputDir}, creating directories as needed. File order is fixed:
     * report.txt, weather-report.txt (shared WeatherReport text), report.json, effective-config.csv, timeline.csv,
     * wind-profile.csv, tracks.csv, and when the grid is enabled additionally atmosphere.csv, grid-profile.csv and
     * storm-feedback.csv, plus surface.csv when the surface or terrain physics proxy is enabled, plus
     * microphysics.csv when cloud/moisture microphysics is enabled.
     */
    public List<Path> writeFiles(WeatherAppReport report, WeatherAppOptions.OutputFormat format, String outputDir)
        throws IOException {
        require(report);
        if (format == null) throw new IllegalArgumentException("format must not be null");
        if (outputDir == null) throw new IllegalArgumentException("output directory must not be null");
        Path directory = Paths.get(outputDir);
        Files.createDirectories(directory);
        List<Path> written = new ArrayList<Path>();
        if (format.includesText()) {
            Path path = directory.resolve("report.txt");
            writeUtf8(path, toText(report));
            written.add(path);
            if (report.weatherReport() != null) {
                path = directory.resolve("weather-report.txt");
                writeUtf8(path, toSharedWeatherReportText(report));
                written.add(path);
            }
        }
        if (format.includesJson()) {
            Path path = directory.resolve("report.json");
            writeUtf8(path, toJson(report));
            written.add(path);
        }
        if (format.includesCsv()) {
            Path path = directory.resolve("effective-config.csv");
            writeUtf8(path, toEffectiveConfigCsv(report));
            written.add(path);
            path = directory.resolve("timeline.csv");
            writeUtf8(path, toTimelineCsv(report));
            written.add(path);
            path = directory.resolve("wind-profile.csv");
            writeUtf8(path, toWindProfileCsv(report));
            written.add(path);
            path = directory.resolve("tracks.csv");
            writeUtf8(path, toTracksCsv(report));
            written.add(path);
            if (report.grid().enabled) {
                path = directory.resolve("atmosphere.csv");
                writeUtf8(path, toAtmosphereCsv(report));
                written.add(path);
                path = directory.resolve("grid-profile.csv");
                writeUtf8(path, toGridProfileCsv(report));
                written.add(path);
                path = directory.resolve("storm-feedback.csv");
                writeUtf8(path, toStormFeedbackCsv(report));
                written.add(path);
                if (report.grid().surfaceEnabled || report.grid().terrainEnabled) {
                    path = directory.resolve("surface.csv");
                    writeUtf8(path, toSurfaceCsv(report));
                    written.add(path);
                }
                if (report.grid().microphysicsEnabled) {
                    path = directory.resolve("microphysics.csv");
                    writeUtf8(path, toMicrophysicsCsv(report));
                    written.add(path);
                }
            }
            if (cfgBool(report, "hazard.enabled")) {
                path = directory.resolve("hazards.csv");
                writeUtf8(path, toHazardsCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "warning.enabled")) {
                path = directory.resolve("warnings.csv");
                writeUtf8(path, toWarningsCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "verification.enabled")) {
                path = directory.resolve("verification.csv");
                writeUtf8(path, toVerificationCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "fidelity.enabled") || cfgBool(report, "microphysics.fidelityEnabled")) {
                path = directory.resolve("fidelity.csv");
                writeUtf8(path, toFidelityCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "climatology.enabled")) {
                path = directory.resolve("climatology.csv");
                writeUtf8(path, toClimatologyCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "regimes.enabled")) {
                path = directory.resolve("regimes.csv");
                writeUtf8(path, toRegimesCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "ocean.enabled")) {
                path = directory.resolve("ocean.csv");
                writeUtf8(path, toOceanCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "hydrology.enabled")) {
                path = directory.resolve("hydrology.csv");
                writeUtf8(path, toHydrologyCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "ensemble.enabled")) {
                path = directory.resolve("ensemble.csv");
                writeUtf8(path, toEnsembleCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "assimilation.enabled")) {
                path = directory.resolve("assimilation.csv");
                writeUtf8(path, toAssimilationCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "calibration.enabled")) {
                path = directory.resolve("calibration.csv");
                writeUtf8(path, toCalibrationCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "predictive.enabled")) {
                path = directory.resolve("predictive_warnings.csv");
                writeUtf8(path, toPredictiveWarningsCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "gridsync.enabled") || cfgBool(report, "domains.enabled")) {
                path = directory.resolve("world_scale.csv");
                writeUtf8(path, toWorldScaleCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "synoptic.enabled")) {
                path = directory.resolve("baroclinic.csv");
                writeUtf8(path, toBaroclinicCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "conservation.enabled")) {
                path = directory.resolve("conservation.csv");
                writeUtf8(path, toConservationCsv(report));
                written.add(path);
            }
            if (cfgBool(report, "resolved.enabled")) {
                path = directory.resolve("conservation.csv");
                if (!Files.exists(path)) {
                    writeUtf8(path, toConservationCsv(report));
                    written.add(path);
                }
            }
            if (!report.spatialTimeline()
                .isEmpty()) {
                path = directory.resolve("spatial_timeline.csv");
                writeUtf8(path, toSpatialTimelineCsv(report));
                written.add(path);
            }
        }
        return written;
    }

    private static void writeUtf8(Path path, String content) throws IOException {
        Files.write(path, content.getBytes(StandardCharsets.UTF_8));
    }

    private static String number(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return NA;
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String cfg(WeatherAppReport report, String key) {
        if (report == null) return NA;
        for (WeatherAppEffectiveConfig.Row row : report.effectiveConfig()) {
            if (key.equals(row.key())) return row.effectiveValue();
        }
        return NA;
    }

    private static boolean cfgBool(WeatherAppReport report, String key) {
        String value = cfg(report, key);
        return "true".equalsIgnoreCase(value);
    }

    private static double cfgDouble(WeatherAppReport report, String key) {
        String value = cfg(report, key);
        try {
            double parsed = Double.parseDouble(value);
            return Double.isFinite(parsed) ? parsed : Double.NaN;
        } catch (RuntimeException error) {
            return Double.NaN;
        }
    }

    private static String jsonNumber(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return "null";
        return String.format(Locale.ROOT, "%.3f", value);
    }

    private static String etaText(double etaSeconds) {
        if (Double.isNaN(etaSeconds) || Double.isInfinite(etaSeconds) || etaSeconds < 0.0D) return NA;
        return number(etaSeconds);
    }

    private static String idsText(List<Long> ids, int sampleCount) {
        if (sampleCount <= 0) return NA;
        return joinIds(ids);
    }

    private static String joinIds(List<Long> ids) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) out.append(';');
            out.append(
                ids.get(i)
                    .longValue());
        }
        return out.toString();
    }

    private static String oneLine(String value) {
        if (value == null) return NA;
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\n') out.append("\\n");
            else if (c == '\r') out.append("\\r");
            else if (c == '\t') out.append("\\t");
            else out.append(c);
        }
        return out.toString();
    }

    private static String csvOrNa(String value) {
        return value == null ? NA : csv(value);
    }

    private static String csv(String value) {
        if (value == null) return NA;
        boolean quote = false;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == ',' || c == '"' || c == '\n' || c == '\r') {
                quote = true;
                break;
            }
        }
        if (!quote) return value;
        StringBuilder out = new StringBuilder(value.length() + 8);
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '"') out.append("\"\"");
            else out.append(c);
        }
        out.append('"');
        return out.toString();
    }

    private static String jsonString(String value) {
        if (value == null) return "null";
        StringBuilder out = new StringBuilder(value.length() + 8);
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':
                    out.append("\\\"");
                    break;
                case '\\':
                    out.append("\\\\");
                    break;
                case '\b':
                    out.append("\\b");
                    break;
                case '\f':
                    out.append("\\f");
                    break;
                case '\n':
                    out.append("\\n");
                    break;
                case '\r':
                    out.append("\\r");
                    break;
                case '\t':
                    out.append("\\t");
                    break;
                default:
                    if (c < 0x20 || c > 0x7E) {
                        out.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                    break;
            }
        }
        out.append('"');
        return out.toString();
    }

    private static void require(WeatherAppReport report) {
        if (report == null) throw new IllegalArgumentException("report must not be null");
    }

    private static final class Json {

        private final StringBuilder out = new StringBuilder(4096);
        private final List<Container> stack = new ArrayList<Container>();
        private int depth;
        private boolean afterName;

        private static final class Container {

            final boolean array;
            boolean first = true;

            Container(boolean array) {
                this.array = array;
            }
        }

        void beginObject() {
            beforeValue();
            out.append('{');
            stack.add(new Container(false));
            depth++;
        }

        void endObject() {
            Container container = pop();
            if (!container.array) {
                // expected
            }
            depth--;
            if (!container.first) indent();
            out.append('}');
        }

        void beginArray() {
            beforeValue();
            out.append('[');
            stack.add(new Container(true));
            depth++;
        }

        void endArray() {
            Container container = pop();
            depth--;
            if (!container.first) indent();
            out.append(']');
        }

        Json name(String name) {
            if (stack.isEmpty()) throw new IllegalStateException("no object context");
            Container container = stack.get(stack.size() - 1);
            if (container.array) throw new IllegalStateException("name inside array");
            if (!container.first) out.append(',');
            container.first = false;
            indent();
            out.append(jsonString(name))
                .append(": ");
            afterName = true;
            return this;
        }

        Json value(String value) {
            beforeValue();
            out.append(jsonString(value));
            return this;
        }

        Json value(long value) {
            beforeValue();
            out.append(value);
            return this;
        }

        Json value(double value) {
            beforeValue();
            out.append(jsonNumber(value));
            return this;
        }

        Json value(boolean value) {
            beforeValue();
            out.append(value ? "true" : "false");
            return this;
        }

        Json nullValue() {
            beforeValue();
            out.append("null");
            return this;
        }

        String finish() {
            if (!stack.isEmpty()) throw new IllegalStateException("unclosed json container");
            out.append('\n');
            return out.toString();
        }

        private void beforeValue() {
            if (afterName) {
                afterName = false;
                return;
            }
            if (stack.isEmpty()) return;
            Container container = stack.get(stack.size() - 1);
            if (!container.first) out.append(',');
            container.first = false;
            if (container.array) indent();
        }

        private Container pop() {
            if (stack.isEmpty()) throw new IllegalStateException("unbalanced json container");
            return stack.remove(stack.size() - 1);
        }

        private void indent() {
            out.append('\n');
            for (int i = 0; i < depth; i++) out.append("  ");
        }
    }
}
