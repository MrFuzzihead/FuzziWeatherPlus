package com.mrfuzzihead.fuzziweatherplus.weather.app;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import com.mrfuzzihead.fuzziweatherplus.climate.AirMass;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassType;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.FrontKind;
import com.mrfuzzihead.fuzziweatherplus.climate.JetStreamConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticDynamicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.TemperatureUnit;
import com.mrfuzzihead.fuzziweatherplus.climate.domain.ClimateDomainConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGridConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.BoundaryLayerConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ConservationConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProperties;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSurfaceProvider;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.GridSyncConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.HydrologyConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.MicrophysicsConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.OceanMemoryConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.ResolvedConvectionConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.SurfaceType;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.TerrainConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.AssimilationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.EnsembleForecastConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.PredictiveWarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ReturnPeriodConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormClimatologyConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormFidelityConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;

/**
 * Deterministic headless weather-app scenarios.
 *
 * <p>
 * Every preset supplies a complete set of defaults: duration, jet tuning, climate envelope, constant source
 * parameters, simulation configuration, relative synoptic seed fields and a mature storm spawn plan. Presets never
 * read a clock, environment or random source. All synoptic field coordinates are offsets relative to the requested
 * observer position.
 * </p>
 */
public enum WeatherAppPreset {

    BASELINE("baseline", 300L, "Legacy jet band with modest synoptic fields and one mature single cell.",
        JetStreamConfig.defaults(),
        new ClimateConfig(
            -20.0D,
            40.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.55D, 0.55D, 64.0D, 0.5D, 0.25D, baselineSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -400.0D, 120.0D, 2600.0D, -6.0D, 0.0D),
            new AirMassSpec(AirMassType.POLAR_MARITIME, -1200.0D, -700.0D, 2000.0D, -4.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 1200.0D, 0.0D, 1500.0D, -8.0D, 0.05D, 0.0D),
            new PressureSpec(PressureKind.HIGH, -2200.0D, -1800.0D, 2000.0D, 6.0D, -0.05D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -100.0D,
            80.0D,
            1.0D,
            0.0D,
            1600.0D,
            2.0D,
            -4.0D,
            0.10D,
            3.0D,
            -5.0D,
            -0.2D,
            0.65D,
            0.0D,
            FrontKind.COLD,
            20000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SINGLE_CELL, 60.0D, 30.0D, true) }),

    SYNOPTIC("synoptic", 600L,
        "Strong meandering coupled jet with interacting low pressure, fronts and a mature multicell.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(55.0D)
            .widthMeters(2600.0D)
            .wavelengthMeters(10000.0D)
            .waveAmplitude(0.35D)
            .phaseSpeedMps(30.0D)
            .meanderAmplitudeMeters(1800.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.9D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.15D)
            .intensityScale(1.15D)
            .verticalCoupling(0.75D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.6D)
            .crossFlowFraction(0.12D)
            .build(),
        new ClimateConfig(
            -15.0D,
            42.0D,
            64.0D,
            0.0065D,
            4.0D,
            8.0D,
            3.0D,
            TemperatureUnit.FAHRENHEIT,
            1010.0D,
            0.12D,
            false),
        0.65D, 0.70D, 64.0D, 0.58D, 0.35D, synopticSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -3500.0D, 200.0D, 7000.0D, -18.0D, 0.0D),
            new AirMassSpec(AirMassType.POLAR_CONTINENTAL, -4500.0D, -1800.0D, 5000.0D, -15.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 3500.0D, 0.0D, 5000.0D, -12.0D, 0.08D, 0.0D),
            new PressureSpec(PressureKind.HIGH, -4200.0D, -3200.0D, 2800.0D, 10.0D, 0.02D, 0.0D) },
        new FrontSpec[] {
            new FrontSpec(
                -100.0D,
                90.0D,
                1.0D,
                0.0D,
                3600.0D,
                3.0D,
                -6.0D,
                0.15D,
                4.0D,
                -10.0D,
                -0.5D,
                0.85D,
                0.0D,
                FrontKind.COLD,
                40000.0D),
            new FrontSpec(
                1200.0D,
                -1400.0D,
                0.7D,
                0.7D,
                1800.0D,
                4.0D,
                -2.0D,
                0.20D,
                2.0D,
                -6.0D,
                2.0D,
                0.55D,
                0.0D,
                FrontKind.WARM,
                20000.0D) },
        new StormPlan[] { new StormPlan(StormMode.MULTICELL, 80.0D, 40.0D, true) }),

    SEASONAL("seasonal", 7200L,
        "Strong seasonal jet amplitude with one-day seasons and a long run showing seasonal progression.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(46.0D)
            .widthMeters(2200.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.25D)
            .phaseSpeedMps(25.0D)
            .meanderAmplitudeMeters(1500.0D)
            .meanderWavelengthMeters(14000.0D)
            .lowPressureCoupling(0.6D)
            .lowPressureScaleHpa(18.0D)
            .seasonalAmplitude(0.45D)
            .intensityScale(1.0D)
            .verticalCoupling(0.6D)
            .coreHeightMeters(6500.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.5D)
            .crossFlowFraction(0.10D)
            .build(),
        new ClimateConfig(
            -25.0D,
            45.0D,
            64.0D,
            0.0065D,
            5.0D,
            18.0D,
            1.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.25D,
            false),
        0.58D, 0.65D, 64.0D, 0.56D, 0.30D, seasonalSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -3000.0D, 180.0D, 6500.0D, -16.0D, 0.0D),
            new AirMassSpec(AirMassType.POLAR_CONTINENTAL, -4200.0D, -2000.0D, 4800.0D, -13.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 3500.0D, 0.0D, 5000.0D, -10.0D, 0.06D, 0.0D),
            new PressureSpec(PressureKind.HIGH, -4000.0D, -3000.0D, 2600.0D, 9.0D, 0.02D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -100.0D,
            85.0D,
            1.0D,
            0.0D,
            3200.0D,
            3.0D,
            -5.0D,
            0.13D,
            4.0D,
            -8.0D,
            -0.4D,
            0.80D,
            0.0D,
            FrontKind.COLD,
            36000.0D) },
        new StormPlan[] { new StormPlan(StormMode.MULTICELL, 75.0D, 35.0D, true) }),

    SUPERCELL("supercell", 600L, "Warm humid severe environment with a strongly coupled jet and one mature supercell.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(60.0D)
            .widthMeters(3000.0D)
            .wavelengthMeters(11000.0D)
            .waveAmplitude(0.30D)
            .phaseSpeedMps(28.0D)
            .meanderAmplitudeMeters(1600.0D)
            .meanderWavelengthMeters(15000.0D)
            .lowPressureCoupling(1.0D)
            .lowPressureScaleHpa(15.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.25D)
            .verticalCoupling(0.85D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(5000.0D)
            .frontLiftCoupling(0.7D)
            .crossFlowFraction(0.14D)
            .build(),
        new ClimateConfig(
            0.0D,
            45.0D,
            64.0D,
            0.0065D,
            4.0D,
            4.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1006.0D,
            0.08D,
            false),
        0.82D, 0.85D, 64.0D, 0.65D, 0.40D, supercellSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -2500.0D, 150.0D, 8000.0D, -18.0D, 0.0D),
            new AirMassSpec(AirMassType.TROPICAL_CONTINENTAL, -1800.0D, -1600.0D, 6000.0D, -12.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 3500.0D, 0.0D, 5000.0D, -11.0D, 0.05D, 0.0D),
            new PressureSpec(PressureKind.HIGH, -4500.0D, -3500.0D, 2600.0D, 9.0D, 0.01D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -80.0D,
            100.0D,
            1.0D,
            0.0D,
            3000.0D,
            3.0D,
            -5.0D,
            0.12D,
            4.0D,
            -8.0D,
            -0.6D,
            0.90D,
            0.0D,
            FrontKind.COLD,
            36000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SUPERCELL, 75.0D, 40.0D, true) }),

    TORNADO("tornado", 420L,
        "Severe supercell environment with lowered tornado thresholds to exercise natural tornadogenesis.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(62.0D)
            .widthMeters(2800.0D)
            .wavelengthMeters(9500.0D)
            .waveAmplitude(0.30D)
            .phaseSpeedMps(30.0D)
            .meanderAmplitudeMeters(1500.0D)
            .meanderWavelengthMeters(14000.0D)
            .lowPressureCoupling(1.1D)
            .lowPressureScaleHpa(15.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.30D)
            .verticalCoupling(0.90D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.75D)
            .crossFlowFraction(0.16D)
            .build(),
        new ClimateConfig(
            0.0D,
            45.0D,
            64.0D,
            0.0065D,
            4.0D,
            4.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1004.0D,
            0.08D,
            false),
        0.84D, 0.88D, 64.0D, 0.68D, 0.45D, tornadoSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -2200.0D, 120.0D, 8500.0D, -18.0D, 0.0D),
            new AirMassSpec(AirMassType.TROPICAL_CONTINENTAL, -1800.0D, -1700.0D, 6000.0D, -12.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 3500.0D, 0.0D, 5000.0D, -14.0D, 0.04D, 0.0D),
            new PressureSpec(PressureKind.HIGH, -4500.0D, -3500.0D, 2600.0D, 9.0D, 0.01D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -60.0D,
            95.0D,
            1.0D,
            0.0D,
            2800.0D,
            3.0D,
            -5.0D,
            0.12D,
            4.0D,
            -8.0D,
            -0.5D,
            0.92D,
            0.0D,
            FrontKind.COLD,
            36000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SUPERCELL, 45.0D, 25.0D, true) }),

    SMOKE("smoke", 120L, "Short legacy jet smoke scenario with a mature single cell.", JetStreamConfig.defaults(),
        new ClimateConfig(
            -5.0D,
            35.0D,
            64.0D,
            0.0065D,
            3.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.55D, 0.55D, 64.0D, 0.5D, 0.2D, smokeSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -200.0D, 80.0D, 1500.0D, -4.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 1000.0D, 0.0D, 1500.0D, -4.0D, 0.02D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -50.0D,
            60.0D,
            1.0D,
            0.0D,
            900.0D,
            2.0D,
            -3.0D,
            0.08D,
            2.0D,
            -3.0D,
            -0.1D,
            0.55D,
            0.0D,
            FrontKind.COLD,
            12000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SINGLE_CELL, 55.0D, 25.0D, true) }),

    GRID("grid", 300L,
        "Warm humid coupled jet with an enabled multi-level atmosphere grid and automatic storm initiation.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(40.0D)
            .widthMeters(2200.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.30D)
            .phaseSpeedMps(25.0D)
            .meanderAmplitudeMeters(800.0D)
            .meanderWavelengthMeters(15000.0D)
            .lowPressureCoupling(0.7D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.05D)
            .verticalCoupling(0.7D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.5D)
            .crossFlowFraction(0.10D)
            .build(),
        new ClimateConfig(
            -15.0D,
            42.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.78D, 0.82D, 64.0D, 0.60D, 0.30D, gridSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -400.0D, 120.0D, 2600.0D, -6.0D, 0.0D),
            new AirMassSpec(AirMassType.POLAR_MARITIME, -1200.0D, -700.0D, 2000.0D, -4.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 1200.0D, 0.0D, 1500.0D, -8.0D, 0.05D, 0.0D),
            new PressureSpec(PressureKind.HIGH, -2200.0D, -1800.0D, 2000.0D, 6.0D, -0.05D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -100.0D,
            80.0D,
            1.0D,
            0.0D,
            1600.0D,
            2.0D,
            -4.0D,
            0.10D,
            3.0D,
            -5.0D,
            -0.2D,
            0.65D,
            0.0D,
            FrontKind.COLD,
            20000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SINGLE_CELL, 90.0D, 40.0D, true) }, AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .build(),
        BoundaryLayerConfig.defaults()),

    CAPPED("capped", 240L,
        "Cold stable capped boundary layer with an enabled grid where suppression blocks automatic initiation.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(40.0D)
            .widthMeters(2200.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.30D)
            .phaseSpeedMps(25.0D)
            .meanderAmplitudeMeters(800.0D)
            .meanderWavelengthMeters(15000.0D)
            .lowPressureCoupling(0.7D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.05D)
            .verticalCoupling(0.7D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.5D)
            .crossFlowFraction(0.10D)
            .build(),
        new ClimateConfig(
            -20.0D,
            40.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1022.0D,
            0.0D,
            false),
        0.25D, 0.60D, 64.0D, 0.45D, 0.20D, cappedSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.POLAR_CONTINENTAL, -200.0D, 120.0D, 2800.0D, -2.0D, 0.0D),
            new AirMassSpec(AirMassType.POLAR_CONTINENTAL, -1500.0D, -900.0D, 2200.0D, -2.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.HIGH, 0.0D, 0.0D, 2600.0D, 9.0D, 0.0D, 0.0D),
            new PressureSpec(PressureKind.LOW, 1800.0D, 200.0D, 1500.0D, -5.0D, 0.02D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -1200.0D,
            -300.0D,
            1.0D,
            0.0D,
            900.0D,
            1.0D,
            -2.0D,
            0.05D,
            2.0D,
            -2.0D,
            -0.1D,
            0.25D,
            0.0D,
            FrontKind.COLD,
            12000.0D) },
        new StormPlan[0], AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .build(),
        BoundaryLayerConfig.builder()
            .pblMinMeters(100.0D)
            .pblMaxMeters(600.0D)
            .heatingCPerHour(0.5D)
            .coolingCPerHour(8.0D)
            .moistureFluxPerHour(0.05D)
            .frictionPerHour(0.30D)
            .mixingPerHour(0.20D)
            .cinScaleJPerKg(80.0D)
            .pblSuppressionWeight(0.5D)
            .minInitiationFactor(0.8D)
            .build()),

    FRONT("front", 300L,
        "Strong coupled jet and front near the observer with grid frontogenesis and layered jet-lift wind structure.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(55.0D)
            .widthMeters(2200.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.30D)
            .phaseSpeedMps(25.0D)
            .meanderAmplitudeMeters(800.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.7D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.10D)
            .verticalCoupling(0.8D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.8D)
            .crossFlowFraction(0.12D)
            .build(),
        new ClimateConfig(
            -15.0D,
            42.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1010.0D,
            0.10D,
            false),
        0.60D, 0.65D, 64.0D, 0.55D, 0.40D, frontSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, 300.0D, 0.0D, 2600.0D, -2.0D, 0.0D),
            new AirMassSpec(AirMassType.POLAR_CONTINENTAL, -400.0D, 0.0D, 2600.0D, -2.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, -300.0D, 0.0D, 2600.0D, -10.0D, 0.02D, 0.0D),
            new PressureSpec(PressureKind.HIGH, 400.0D, 0.0D, 2600.0D, 8.0D, -0.02D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            0.0D,
            0.0D,
            0.0D,
            1.0D,
            1800.0D,
            5.0D,
            -7.0D,
            0.15D,
            4.0D,
            -2.0D,
            0.0D,
            0.90D,
            0.0D,
            FrontKind.COLD,
            36000.0D) },
        new StormPlan[] { new StormPlan(StormMode.MULTICELL, 40.0D, 20.0D, true) }, AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .frontogenesisGain(2.5D)
            .frontLiftGain(1.5D)
            .jetLiftGain(1.5D)
            .jetVerticalMps(5.0D)
            .thermalWindCoupling(0.30D)
            .pressureSteering(0.50D)
            .build(),
        BoundaryLayerConfig.defaults()),

    FEEDBACK("feedback", 240L,
        "Warm humid coupled jet with a mature storm whose grid cooling, downdraft, cold pool and moisture feedback is visible.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(45.0D)
            .widthMeters(2400.0D)
            .wavelengthMeters(9500.0D)
            .waveAmplitude(0.30D)
            .phaseSpeedMps(25.0D)
            .meanderAmplitudeMeters(800.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.8D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.05D)
            .verticalCoupling(0.75D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.6D)
            .crossFlowFraction(0.12D)
            .build(),
        new ClimateConfig(
            0.0D,
            45.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1008.0D,
            0.08D,
            false),
        0.82D, 0.85D, 64.0D, 0.65D, 0.35D, feedbackSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -400.0D, 120.0D, 2800.0D, -6.0D, 0.0D),
            new AirMassSpec(AirMassType.TROPICAL_CONTINENTAL, -1800.0D, -1600.0D, 6000.0D, -12.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 1200.0D, 0.0D, 2000.0D, -8.0D, 0.05D, 0.0D),
            new PressureSpec(PressureKind.HIGH, -2400.0D, -1800.0D, 2200.0D, 6.0D, -0.05D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -150.0D,
            80.0D,
            1.0D,
            0.0D,
            1600.0D,
            2.0D,
            -4.0D,
            0.10D,
            3.0D,
            -5.0D,
            -0.2D,
            0.65D,
            0.0D,
            FrontKind.COLD,
            20000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SINGLE_CELL, 60.0D, 30.0D, true) }, AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .stormCoolingCPerSec(0.20D)
            .stormDowndraftMps(10.0D)
            .stormEvapFraction(0.30D)
            .stormColdPoolRelaxSeconds(600.0D)
            .stormFeedbackRadiusFactor(1.5D)
            .build(),
        BoundaryLayerConfig.defaults()),

    TERRAIN("terrain", 300L,
        "Strong westerly flow over a deterministic ridge exercising terrain orographic lift, rain shadow, blocking and cloud/precipitation response.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(36.0D)
            .widthMeters(4000.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.0D)
            .phaseSpeedMps(0.0D)
            .meanderAmplitudeMeters(0.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.0D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.0D)
            .intensityScale(1.0D)
            .verticalCoupling(0.5D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.0D)
            .crossFlowFraction(0.0D)
            .build(),
        new ClimateConfig(
            -15.0D,
            42.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.55D, 0.75D, 64.0D, 0.60D, 0.30D, terrainSimulation(), new AirMassSpec[0], new PressureSpec[0],
        new FrontSpec[0], new StormPlan[0], grid16Config(), BoundaryLayerConfig.defaults(), SurfaceConfig.defaults(),
        TerrainConfig.builder()
            .enabled(true)
            .orographicLiftGain(1.5D)
            .orographicCloudGain(1.5D)
            .rainShadowDryingGain(1.2D)
            .blockingStrength(0.7D)
            .terrainSteeringWeight(0.5D)
            .elevationLapseKPerMeter(0.0065D)
            .maxElevationMeters(4096.0D)
            .orographicWindScaleMps(8.0D)
            .build(),
        new TerrainRidgeProvider()),

    LANDSEA("landsea", 300L,
        "Deterministic coast with water west of x=0 and vegetation east of x=0, showing land/water heat-capacity and breeze response.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(6.0D)
            .widthMeters(3000.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.0D)
            .phaseSpeedMps(0.0D)
            .meanderAmplitudeMeters(0.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.0D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.0D)
            .intensityScale(1.0D)
            .verticalCoupling(0.0D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.0D)
            .crossFlowFraction(0.0D)
            .build(),
        new ClimateConfig(
            -20.0D,
            40.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.55D, 0.65D, 64.0D, 0.60D, 0.30D, surfaceSimulation(), new AirMassSpec[0], new PressureSpec[0],
        new FrontSpec[0], new StormPlan[0], grid16Config(), BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .thermalResponseCPerHourPerWm2(0.05D)
            .landHeatCapacityFactor(1.0D)
            .waterHeatCapacityFactor(4.0D)
            .iceHeatCapacityFactor(2.0D)
            .windBreezeGainMpsPerK(1.5D)
            .build(),
        TerrainConfig.defaults(), new CoastSurfaceProvider()),

    SNOW("snow", 300L,
        "Cold land/ice coast with an active snow-producing storm showing snow accumulation, albedo and radiation feedback.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(20.0D)
            .widthMeters(2600.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.15D)
            .phaseSpeedMps(10.0D)
            .meanderAmplitudeMeters(0.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.0D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.0D)
            .intensityScale(1.0D)
            .verticalCoupling(0.4D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.0D)
            .crossFlowFraction(0.0D)
            .build(),
        new ClimateConfig(
            -25.0D,
            10.0D,
            64.0D,
            0.0065D,
            3.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.15D, 0.75D, 64.0D, 0.65D, 0.30D, snowSimulation(), new AirMassSpec[0], new PressureSpec[0], new FrontSpec[0],
        new StormPlan[] { new StormPlan(StormMode.SINGLE_CELL, 60.0D, 30.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .snowAlbedoMax(0.80D)
            .snowFullDepthMeters(0.20D)
            .snowGainMetersPerSecond(0.01D)
            .snowMeltMetersPerSecond(0.001D)
            .snowMeltTempScaleC(8.0D)
            .freezeMoisturePerHour(0.05D)
            .build(),
        TerrainConfig.defaults(), new SnowCoastSurfaceProvider()),

    RADIATION("radiation", 300L,
        "Warm humid surface beneath a mature cloud-producing storm demonstrating solar/longwave radiation, cloud shading and turbulent heat fluxes.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(40.0D)
            .widthMeters(2400.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.25D)
            .phaseSpeedMps(20.0D)
            .meanderAmplitudeMeters(0.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.0D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.0D)
            .intensityScale(1.0D)
            .verticalCoupling(0.6D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.0D)
            .crossFlowFraction(0.08D)
            .build(),
        new ClimateConfig(
            -20.0D,
            40.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.55D, 0.82D, 64.0D, 0.65D, 0.30D, radiationSimulation(), new AirMassSpec[0], new PressureSpec[0],
        new FrontSpec[0], new StormPlan[] { new StormPlan(StormMode.SINGLE_CELL, 60.0D, 30.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .cloudShadingFraction(0.50D)
            .cloudLongwaveReduction(0.40D)
            .thermalResponseCPerHourPerWm2(0.02D)
            .build(),
        TerrainConfig.defaults(), new FlatLandSurfaceProvider()),

    WARMRAIN("warmrain", 300L,
        "Warm humid surface with a mature single cell exercising warm-rain autoconversion, accretion and surface rainfall.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(30.0D)
            .widthMeters(2400.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.20D)
            .phaseSpeedMps(15.0D)
            .meanderAmplitudeMeters(0.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.0D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.0D)
            .intensityScale(1.0D)
            .verticalCoupling(0.5D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.0D)
            .crossFlowFraction(0.05D)
            .build(),
        new ClimateConfig(
            -20.0D,
            40.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.80D, 0.85D, 64.0D, 0.60D, 0.30D, surfaceSimulation(), new AirMassSpec[0], new PressureSpec[0],
        new FrontSpec[0], new StormPlan[] { new StormPlan(StormMode.SINGLE_CELL, 60.0D, 30.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .thermalResponseCPerHourPerWm2(0.03D)
            .build(),
        TerrainConfig.defaults(), new FlatLandSurfaceProvider(), MicrophysicsConfig.builder()
            .enabled(true)
            .build()),

    SNOWICE("snowice", 300L,
        "Cold snowy surface with a mature single cell exercising cloud ice, snow production, fallout and accumulation.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(24.0D)
            .widthMeters(2400.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.15D)
            .phaseSpeedMps(12.0D)
            .meanderAmplitudeMeters(0.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.0D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.0D)
            .intensityScale(1.0D)
            .verticalCoupling(0.4D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.0D)
            .crossFlowFraction(0.05D)
            .build(),
        new ClimateConfig(
            -25.0D,
            5.0D,
            64.0D,
            0.0065D,
            3.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.15D, 0.80D, 64.0D, 0.65D, 0.30D, surfaceSimulation(), new AirMassSpec[0], new PressureSpec[0],
        new FrontSpec[0], new StormPlan[] { new StormPlan(StormMode.SINGLE_CELL, 60.0D, 30.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .snowAlbedoMax(0.80D)
            .snowFullDepthMeters(0.20D)
            .snowGainMetersPerSecond(0.01D)
            .snowMeltMetersPerSecond(0.001D)
            .snowMeltTempScaleC(8.0D)
            .freezeMoisturePerHour(0.05D)
            .build(),
        TerrainConfig.defaults(), new FlatLandSurfaceProvider(), MicrophysicsConfig.builder()
            .enabled(true)
            .freezingLevelC(0.0D)
            .build()),

    GRAUPEL("graupel", 300L,
        "Cool mixed-phase environment with a mature single cell exercising supercooled riming, graupel and snow.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(28.0D)
            .widthMeters(2400.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.20D)
            .phaseSpeedMps(14.0D)
            .meanderAmplitudeMeters(0.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.0D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.0D)
            .intensityScale(1.0D)
            .verticalCoupling(0.5D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.0D)
            .crossFlowFraction(0.05D)
            .build(),
        new ClimateConfig(
            -30.0D,
            10.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.58D, 0.85D, 64.0D, 0.60D, 0.30D, surfaceSimulation(), new AirMassSpec[0], new PressureSpec[0],
        new FrontSpec[0], new StormPlan[] { new StormPlan(StormMode.SINGLE_CELL, 60.0D, 30.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .snowAlbedoMax(0.80D)
            .snowFullDepthMeters(0.20D)
            .snowGainMetersPerSecond(0.01D)
            .snowMeltMetersPerSecond(0.001D)
            .snowMeltTempScaleC(8.0D)
            .freezeMoisturePerHour(0.05D)
            .build(),
        TerrainConfig.defaults(), new FlatLandSurfaceProvider(), MicrophysicsConfig.builder()
            .enabled(true)
            .rimingPerSecond(0.20D)
            .graupelFraction(0.60D)
            .freezingLevelC(0.0D)
            .coldPhaseRangeC(12.0D)
            .build()),

    EVAPORATION("evaporation", 300L,
        "Warm dry environment with a mature single cell exercising sub-cloud evaporation, evaporative cooling and moistening.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(28.0D)
            .widthMeters(2400.0D)
            .wavelengthMeters(9000.0D)
            .waveAmplitude(0.20D)
            .phaseSpeedMps(14.0D)
            .meanderAmplitudeMeters(0.0D)
            .meanderWavelengthMeters(16000.0D)
            .lowPressureCoupling(0.0D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.0D)
            .intensityScale(1.0D)
            .verticalCoupling(0.5D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.0D)
            .crossFlowFraction(0.05D)
            .build(),
        new ClimateConfig(
            -20.0D,
            40.0D,
            64.0D,
            0.0065D,
            4.0D,
            0.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1013.25D,
            0.0D,
            false),
        0.78D, 0.20D, 64.0D, 0.40D, 0.30D, surfaceSimulation(), new AirMassSpec[0], new PressureSpec[0],
        new FrontSpec[0], new StormPlan[] { new StormPlan(StormMode.SINGLE_CELL, 60.0D, 30.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .thermalResponseCPerHourPerWm2(0.03D)
            .build(),
        TerrainConfig.defaults(), new FlatLandSurfaceProvider(), MicrophysicsConfig.builder()
            .enabled(true)
            .evaporationPerSecond(0.20D)
            .evaporationRhThreshold(0.85D)
            .evaporationCoolingCPerFraction(8.0D)
            .evaporationMoisteningGain(1.0D)
            .build()),

    HAZARDS("hazards", 300L,
        "Severe supercell with observed tornado/wind/hail/flood/lightning footprints, warning issue/update/expire lifecycle and verification metrics.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(62.0D)
            .widthMeters(2800.0D)
            .wavelengthMeters(9500.0D)
            .waveAmplitude(0.30D)
            .phaseSpeedMps(30.0D)
            .meanderAmplitudeMeters(1500.0D)
            .meanderWavelengthMeters(14000.0D)
            .lowPressureCoupling(1.1D)
            .lowPressureScaleHpa(15.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.30D)
            .verticalCoupling(0.90D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.75D)
            .crossFlowFraction(0.16D)
            .build(),
        new ClimateConfig(
            0.0D,
            45.0D,
            64.0D,
            0.0065D,
            4.0D,
            4.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1004.0D,
            0.08D,
            false),
        0.84D, 0.88D, 64.0D, 0.68D, 0.45D, tornadoSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -2200.0D, 120.0D, 8500.0D, -18.0D, 0.0D),
            new AirMassSpec(AirMassType.TROPICAL_CONTINENTAL, -1800.0D, -1700.0D, 6000.0D, -12.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 3500.0D, 0.0D, 5000.0D, -14.0D, 0.04D, 0.0D),
            new PressureSpec(PressureKind.HIGH, -4500.0D, -3500.0D, 2600.0D, 9.0D, 0.01D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -60.0D,
            95.0D,
            1.0D,
            0.0D,
            2800.0D,
            3.0D,
            -5.0D,
            0.12D,
            4.0D,
            -8.0D,
            -0.5D,
            0.92D,
            0.0D,
            FrontKind.COLD,
            36000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SUPERCELL, 45.0D, 25.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .build(),
        TerrainConfig.builder()
            .enabled(true)
            .build(),
        new FlatLandSurfaceProvider(), MicrophysicsConfig.builder()
            .enabled(true)
            .build(),
        HazardConfig.builder()
            .enabled(true)
            .tornadoDurationSeconds(90.0D)
            .downburstDurationSeconds(45.0D)
            .hailDurationSeconds(45.0D)
            .floodDurationSeconds(60.0D)
            .lightningDurationSeconds(20.0D)
            .downburstMinDowndraft01(0.20D)
            .downburstMinWindMps(8.0D)
            .hailMinIntensity01(0.10D)
            .floodMinRainRate01(0.25D)
            .lightningRadiusMeters(350.0D)
            .build(),
        WarningConfig.builder()
            .enabled(true)
            .issueCooldownSeconds(25.0D)
            .updateCooldownSeconds(5.0D)
            .warningDurationSeconds(30.0D)
            .minIntensity01(0.25D)
            .minConfidence01(0.35D)
            .build(),
        VerificationConfig.builder()
            .enabled(true)
            .forecastRecordIntervalSeconds(10.0D)
            .arrivalToleranceSeconds(60.0D)
            .build()),

    VERIFY("verify", 360L,
        "Approaching mature supercell hindcast with storm-only uncertainty windows, forecast/warning verification and honest no-ETA handling.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(56.0D)
            .widthMeters(3000.0D)
            .wavelengthMeters(10000.0D)
            .waveAmplitude(0.25D)
            .phaseSpeedMps(26.0D)
            .meanderAmplitudeMeters(1400.0D)
            .meanderWavelengthMeters(15000.0D)
            .lowPressureCoupling(0.8D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.15D)
            .verticalCoupling(0.75D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(5000.0D)
            .frontLiftCoupling(0.65D)
            .crossFlowFraction(0.12D)
            .build(),
        new ClimateConfig(
            0.0D,
            45.0D,
            64.0D,
            0.0065D,
            4.0D,
            4.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1008.0D,
            0.06D,
            false),
        0.80D, 0.84D, 64.0D, 0.62D, 0.35D, supercellSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -1800.0D, 100.0D, 8000.0D, -16.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 3000.0D, 0.0D, 4500.0D, -10.0D, 0.03D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -100.0D,
            90.0D,
            1.0D,
            0.0D,
            3000.0D,
            3.0D,
            -5.0D,
            0.12D,
            4.0D,
            -8.0D,
            -0.4D,
            0.85D,
            0.0D,
            FrontKind.COLD,
            32000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SUPERCELL, 450.0D, 20.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .build(),
        TerrainConfig.builder()
            .enabled(true)
            .build(),
        new FlatLandSurfaceProvider(), MicrophysicsConfig.builder()
            .enabled(true)
            .build(),
        HazardConfig.builder()
            .enabled(true)
            .build(),
        WarningConfig.builder()
            .enabled(true)
            .build(),
        VerificationConfig.builder()
            .enabled(true)
            .forecastRecordIntervalSeconds(15.0D)
            .build()),

    LIGHTNING("lightning", 300L,
        "Severe supercell thunderstorm demonstrating electrification, IC/CC/CG lightning, thunder broadcast and observed lightning risk warnings.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(48.0D)
            .widthMeters(2600.0D)
            .wavelengthMeters(10000.0D)
            .waveAmplitude(0.20D)
            .phaseSpeedMps(20.0D)
            .meanderAmplitudeMeters(1200.0D)
            .meanderWavelengthMeters(14000.0D)
            .lowPressureCoupling(0.8D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.10D)
            .verticalCoupling(0.70D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.60D)
            .crossFlowFraction(0.10D)
            .build(),
        new ClimateConfig(
            0.0D,
            45.0D,
            64.0D,
            0.0065D,
            4.0D,
            4.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1006.0D,
            0.08D,
            false),
        0.80D, 0.84D, 64.0D, 0.62D, 0.35D, supercellSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -1800.0D, 100.0D, 8000.0D, -16.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 3000.0D, 0.0D, 4500.0D, -10.0D, 0.03D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -100.0D,
            90.0D,
            1.0D,
            0.0D,
            3000.0D,
            3.0D,
            -5.0D,
            0.12D,
            4.0D,
            -8.0D,
            -0.4D,
            0.85D,
            0.0D,
            FrontKind.COLD,
            32000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SUPERCELL, 60.0D, 25.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .build(),
        TerrainConfig.builder()
            .enabled(true)
            .build(),
        new FlatLandSurfaceProvider(), MicrophysicsConfig.builder()
            .enabled(true)
            .build(),
        HazardConfig.builder()
            .enabled(true)
            .build(),
        WarningConfig.builder()
            .enabled(true)
            .build(),
        VerificationConfig.builder()
            .enabled(true)
            .forecastRecordIntervalSeconds(15.0D)
            .build(),
        LightningConfig.builder()
            .enabled(true)
            .minFlashIntervalSeconds(1.0D)
            .maxFlashIntervalSeconds(5.0D)
            .icChance(0.55D)
            .ccChance(0.25D)
            .cgChance(0.20D)
            .build()),

    BAROCLINIC("baroclinic", 300L,
        "Coupled baroclinic cyclone lifecycle, conservative grid transport with mass/moisture/thermal ledger and resolved-convection initiation.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(52.0D)
            .widthMeters(2600.0D)
            .wavelengthMeters(10000.0D)
            .waveAmplitude(0.25D)
            .phaseSpeedMps(24.0D)
            .meanderAmplitudeMeters(1400.0D)
            .meanderWavelengthMeters(14000.0D)
            .lowPressureCoupling(0.9D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.10D)
            .verticalCoupling(0.75D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.65D)
            .crossFlowFraction(0.10D)
            .build(),
        new ClimateConfig(
            -10.0D,
            44.0D,
            64.0D,
            0.0065D,
            4.0D,
            4.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1008.0D,
            0.08D,
            false),
        0.80D, 0.84D, 64.0D, 0.62D, 0.35D, baroclinicSimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -700.0D, 100.0D, 2600.0D, -4.0D, 0.0D),
            new AirMassSpec(AirMassType.POLAR_CONTINENTAL, -900.0D, -500.0D, 2200.0D, -3.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 650.0D, 0.0D, 2200.0D, -14.0D, 0.03D, 0.0D),
            new PressureSpec(PressureKind.HIGH, -800.0D, -500.0D, 2000.0D, 8.0D, -0.02D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -100.0D,
            80.0D,
            1.0D,
            0.0D,
            1800.0D,
            4.0D,
            -7.0D,
            0.15D,
            4.0D,
            -8.0D,
            -0.4D,
            0.80D,
            0.0D,
            FrontKind.COLD,
            12000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SUPERCELL, 350.0D, 20.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .build(),
        TerrainConfig.defaults(), new FlatLandSurfaceProvider(), MicrophysicsConfig.builder()
            .enabled(true)
            .build(),
        HazardConfig.defaults(), WarningConfig.defaults(), VerificationConfig.defaults(), LightningConfig.defaults(),
        SynopticDynamicsConfig.builder()
            .enabled(true)
            .pressureTendencyHpaPerSecond(0.02D)
            .maxPressureChangeHpaPerStep(1.5D)
            .maxPeakDeltaMagnitudeHpa(140.0D)
            .thermalWindCoupling(0.25D)
            .maxThermalWindMps(20.0D)
            .frontogenesisGainPerSecond(0.002D)
            .cycloneGrowthGainPerSecond(0.004D)
            .cycloneDecayGainPerSecond(0.0005D)
            .occlusionGainPerSecond(0.002D)
            .occlusionThreshold01(0.55D)
            .occludedDecayGainPerSecond(0.003D)
            .dissipationRatePerSecond(0.002D)
            .airMassExchangeGainPerSecond(0.001D)
            .jetCouplingGain(0.8D)
            .build(),
        ConservationConfig.builder()
            .enabled(true)
            .closureTolerance(1.0E-5D)
            .build(),
        ResolvedConvectionConfig.builder()
            .enabled(true)
            .minCapeJPerKg(300.0D)
            .maxCinJPerKg(400.0D)
            .minConvergence01(0.05D)
            .minMoistureFluxConvergence01(0.05D)
            .minMoisture01(0.50D)
            .minLift01(0.02D)
            .minScore01(0.20D)
            .evaluationIntervalSeconds(5.0D)
            .maxCandidatesPerEvaluation(8)
            .maxTriggersPerStep(2)
            .cooldownSeconds(60.0D)
            .consumeMoisture01(0.08D)
            .consumeEnergyC(0.4D)
            .build()),

    CLIMATOLOGY("climatology", 180L,
        "LP/HP/classic supercell morphology, hail-size/precip-efficiency microphysics fidelity, cyclic tornadoes and deterministic seasonal/regime storm climatology envelopes.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(50.0D)
            .widthMeters(2600.0D)
            .wavelengthMeters(10000.0D)
            .waveAmplitude(0.25D)
            .phaseSpeedMps(22.0D)
            .meanderAmplitudeMeters(1400.0D)
            .meanderWavelengthMeters(14000.0D)
            .lowPressureCoupling(0.8D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.05D)
            .verticalCoupling(0.70D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.60D)
            .crossFlowFraction(0.10D)
            .build(),
        new ClimateConfig(
            0.0D,
            45.0D,
            64.0D,
            0.0065D,
            4.0D,
            4.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1008.0D,
            0.08D,
            false),
        0.80D, 0.84D, 64.0D, 0.62D, 0.35D, climatologySimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -1800.0D, 100.0D, 8000.0D, -16.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 1000.0D, 0.0D, 3000.0D, -12.0D, 0.03D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -100.0D,
            90.0D,
            1.0D,
            0.0D,
            2400.0D,
            4.0D,
            -6.0D,
            0.15D,
            4.0D,
            -8.0D,
            -0.4D,
            0.80D,
            0.0D,
            FrontKind.COLD,
            24000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SUPERCELL, 450.0D, 20.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .build(),
        TerrainConfig.defaults(), new FlatLandSurfaceProvider(), MicrophysicsConfig.builder()
            .enabled(true)
            .fidelityEnabled(true)
            .maxHailDiameterMm(90.0D)
            .hailSizeGain(1.2D)
            .massNumberCoupling(0.6D)
            .precipitationEfficiencyUpdraftGain(0.4D)
            .precipitationEfficiencyDowndraftPenalty(0.3D)
            .precipitationEfficiencyHumidityWeight(0.25D)
            .anvilDetrainmentGain(0.4D)
            .outflowDetrainmentGain(0.4D)
            .graupelHailSeedingGain(0.3D)
            .coldPoolDowndraftFeedbackGain(0.35D)
            .build(),
        HazardConfig.defaults(), WarningConfig.defaults(), VerificationConfig.defaults(), LightningConfig.builder()
            .enabled(true)
            .build(),
        SynopticDynamicsConfig.defaults(), ConservationConfig.defaults(), ResolvedConvectionConfig.defaults(),
        StormFidelityConfig.builder()
            .enabled(true)
            .lpMoistureMax01(0.55D)
            .hpMoistureMin01(0.78D)
            .anvilGain(0.5D)
            .outflowGain(0.5D)
            .coldPoolUpdraftCouplingGain(0.3D)
            .mcsBowOrganizationGain(0.3D)
            .hailSizeGain(1.1D)
            .maxHailDiameterMm(90.0D)
            .cyclicTornadogenesisEnabled(true)
            .maxCyclesPerSupercell(4)
            .cyclicCooldownScale(0.5D)
            .lpTornadoForcingScale(0.85D)
            .hpTornadoForcingScale(1.15D)
            .tornadoFunnelSegments(5)
            .vortexTiltGain(1.0D)
            .debrisCloudGain(0.6D)
            .build(),
        StormClimatologyConfig.builder()
            .enabled(true)
            .seasonPeriodDays(90.0D)
            .regimePeriodDays(14.0D)
            .baseSpawnIntervalSeconds(180.0D)
            .seasonalSpawnModulation(0.35D)
            .regimeSpawnModulation(0.25D)
            .supercellShare(0.35D)
            .lpShare(0.30D)
            .hpShare(0.35D)
            .baseIntensity01(0.68D)
            .baseHailPropensity01(0.55D)
            .baseTornadoPropensity01(0.45D)
            .preferredMotionBearingDegrees(70.0D)
            .preferredMotionSpeedMps(10.0D)
            .motionSpreadDegrees(40.0D)
            .build()),

    REGIMES("regimes", 180L,
        "Multi-day climate regimes (ENSO/NAO-like, monsoon, blocking, jet/storm-track, wet/dry spells), ocean SST/current/heat-transport/recycling memory and bounded runoff/river/flood/spell hydrology proxies.",
        JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(50.0D)
            .widthMeters(2600.0D)
            .wavelengthMeters(10000.0D)
            .waveAmplitude(0.25D)
            .phaseSpeedMps(22.0D)
            .meanderAmplitudeMeters(1400.0D)
            .meanderWavelengthMeters(14000.0D)
            .lowPressureCoupling(0.8D)
            .lowPressureScaleHpa(16.0D)
            .seasonalAmplitude(0.10D)
            .intensityScale(1.05D)
            .verticalCoupling(0.70D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(4500.0D)
            .frontLiftCoupling(0.60D)
            .crossFlowFraction(0.10D)
            .build(),
        new ClimateConfig(
            0.0D,
            45.0D,
            64.0D,
            0.0065D,
            4.0D,
            4.0D,
            14.0D,
            TemperatureUnit.FAHRENHEIT,
            1008.0D,
            0.08D,
            false),
        0.78D, 0.86D, 64.0D, 0.62D, 0.35D, climatologySimulation(),
        new AirMassSpec[] { new AirMassSpec(AirMassType.TROPICAL_MARITIME, -1800.0D, 100.0D, 8000.0D, -16.0D, 0.0D) },
        new PressureSpec[] { new PressureSpec(PressureKind.LOW, 1000.0D, 0.0D, 3000.0D, -12.0D, 0.03D, 0.0D) },
        new FrontSpec[] { new FrontSpec(
            -100.0D,
            90.0D,
            1.0D,
            0.0D,
            2400.0D,
            4.0D,
            -6.0D,
            0.15D,
            4.0D,
            -8.0D,
            -0.4D,
            0.80D,
            0.0D,
            FrontKind.COLD,
            24000.0D) },
        new StormPlan[] { new StormPlan(StormMode.SUPERCELL, 450.0D, 20.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.builder()
            .enabled(true)
            .latitudeDegrees(35.0D)
            .build(),
        TerrainConfig.defaults(), new CoastSurfaceProvider(), MicrophysicsConfig.builder()
            .enabled(true)
            .build(),
        HazardConfig.defaults(), WarningConfig.defaults(), VerificationConfig.defaults(), LightningConfig.builder()
            .enabled(false)
            .build(),
        SynopticDynamicsConfig.defaults(), ConservationConfig.defaults(), ResolvedConvectionConfig.defaults(),
        StormFidelityConfig.defaults(), StormClimatologyConfig.defaults(), ClimateRegimeConfig.builder()
            .enabled(true)
            .regimeRelaxationSeconds(1800.0D)
            .build(),
        OceanMemoryConfig.builder()
            .enabled(true)
            .currentSpeedMps(0.35D)
            .recyclingGain(0.45D)
            .recyclingDistanceMeters(1024.0D)
            .build(),
        HydrologyConfig.builder()
            .enabled(true)
            .runoffFraction(0.40D)
            .lateralTransportPerHour(0.20D)
            .riverRoutingGain(0.50D)
            .build()),

    ENSEMBLE("ensemble", 300L,
        "Bounded evolving ensemble forecasts, synthetic observation assimilation cycle, model-output self-climatology/calibration verification and predictive probabilistic warnings.",
        JetStreamConfig.defaults(),
        new ClimateConfig(
            0.0D,
            45.0D,
            64.0D,
            0.0065D,
            4.0D,
            4.0D,
            7.0D,
            TemperatureUnit.FAHRENHEIT,
            1008.0D,
            0.06D,
            false),
        0.80D, 0.84D, 64.0D, 0.62D, 0.35D, supercellSimulation(), new AirMassSpec[0], new PressureSpec[0],
        new FrontSpec[0], new StormPlan[] { new StormPlan(StormMode.SUPERCELL, -450.0D, 20.0D, true) }, grid16Config(),
        BoundaryLayerConfig.defaults(), SurfaceConfig.defaults(), TerrainConfig.defaults(),
        new FlatLandSurfaceProvider(), MicrophysicsConfig.defaults(), HazardConfig.defaults(), WarningConfig.defaults(),
        VerificationConfig.builder()
            .enabled(true)
            .forecastRecordIntervalSeconds(15.0D)
            .build(),
        LightningConfig.defaults(), SynopticDynamicsConfig.defaults(), ConservationConfig.defaults(),
        ResolvedConvectionConfig.defaults(), StormFidelityConfig.defaults(), StormClimatologyConfig.defaults(),
        ClimateRegimeConfig.defaults(), OceanMemoryConfig.defaults(), HydrologyConfig.defaults(),
        EnsembleForecastConfig.builder()
            .enabled(true)
            .memberCount(12)
            .horizonSeconds(900.0D)
            .spreadInflation(0.08D)
            .build(),
        AssimilationConfig.builder()
            .enabled(true)
            .observationWeight(0.40D)
            .assimilationIntervalSeconds(5.0D)
            .build(),
        ReturnPeriodConfig.builder()
            .enabled(true)
            .minSamples(6)
            .calibrationRecordIntervalSeconds(5.0D)
            .reliabilityBins(5)
            .build(),
        PredictiveWarningConfig.builder()
            .enabled(true)
            .minProbability01(0.30D)
            .minConfidence01(0.30D)
            .warningDurationSeconds(120.0D)
            .issueCooldownSeconds(15.0D)
            .updateCooldownSeconds(5.0D)
            .build());

    private final String flagName;
    private final long defaultDurationSeconds;
    private final String description;
    private final JetStreamConfig jetConfig;
    private final ClimateConfig climateConfig;
    private final double sourceNormalizedTemperature;
    private final double sourceRelativeHumidity;
    private final double sourceElevationMeters;
    private final double initialMoisture;
    private final double moistureFrontGain;
    private final SimulationConfig simulationConfig;
    private final AirMassSpec[] airMasses;
    private final PressureSpec[] pressures;
    private final FrontSpec[] fronts;
    private final StormPlan[] stormPlans;
    private final AtmosphereGridConfig gridConfig;
    private final BoundaryLayerConfig boundaryConfig;
    private final SurfaceConfig surfaceConfig;
    private final TerrainConfig terrainConfig;
    private final GridSurfaceProvider surfaceProvider;
    private final MicrophysicsConfig microphysicsConfig;
    private final HazardConfig hazardConfig;
    private final WarningConfig warningConfig;
    private final VerificationConfig verificationConfig;
    private final LightningConfig lightningConfig;
    private final SynopticDynamicsConfig synopticDynamicsConfig;
    private final ConservationConfig conservationConfig;
    private final ResolvedConvectionConfig resolvedConvectionConfig;
    private final StormFidelityConfig stormFidelityConfig;
    private final StormClimatologyConfig stormClimatologyConfig;
    private final ClimateRegimeConfig climateRegimeConfig;
    private final OceanMemoryConfig oceanMemoryConfig;
    private final HydrologyConfig hydrologyConfig;
    private final EnsembleForecastConfig ensembleForecastConfig;
    private final AssimilationConfig assimilationConfig;
    private final ReturnPeriodConfig returnPeriodConfig;
    private final PredictiveWarningConfig predictiveWarningConfig;
    private final GridSyncConfig gridSyncConfig;
    private final ClimateDomainConfig climateDomainConfig;

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans) {
        this(
            flagName,
            defaultDurationSeconds,
            description,
            jetConfig,
            climateConfig,
            sourceNormalizedTemperature,
            sourceRelativeHumidity,
            sourceElevationMeters,
            initialMoisture,
            moistureFrontGain,
            simulationConfig,
            airMasses,
            pressures,
            fronts,
            stormPlans,
            AtmosphereGridConfig.defaults(),
            BoundaryLayerConfig.defaults(),
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            null);
    }

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans, AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig) {
        this(
            flagName,
            defaultDurationSeconds,
            description,
            jetConfig,
            climateConfig,
            sourceNormalizedTemperature,
            sourceRelativeHumidity,
            sourceElevationMeters,
            initialMoisture,
            moistureFrontGain,
            simulationConfig,
            airMasses,
            pressures,
            fronts,
            stormPlans,
            gridConfig,
            boundaryConfig,
            SurfaceConfig.defaults(),
            TerrainConfig.defaults(),
            null);
    }

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans, AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig,
        SurfaceConfig surfaceConfig, TerrainConfig terrainConfig, GridSurfaceProvider surfaceProvider) {
        this(
            flagName,
            defaultDurationSeconds,
            description,
            jetConfig,
            climateConfig,
            sourceNormalizedTemperature,
            sourceRelativeHumidity,
            sourceElevationMeters,
            initialMoisture,
            moistureFrontGain,
            simulationConfig,
            airMasses,
            pressures,
            fronts,
            stormPlans,
            gridConfig,
            boundaryConfig,
            surfaceConfig,
            terrainConfig,
            surfaceProvider,
            MicrophysicsConfig.defaults());
    }

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans, AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig,
        SurfaceConfig surfaceConfig, TerrainConfig terrainConfig, GridSurfaceProvider surfaceProvider,
        MicrophysicsConfig microphysicsConfig) {
        this(
            flagName,
            defaultDurationSeconds,
            description,
            jetConfig,
            climateConfig,
            sourceNormalizedTemperature,
            sourceRelativeHumidity,
            sourceElevationMeters,
            initialMoisture,
            moistureFrontGain,
            simulationConfig,
            airMasses,
            pressures,
            fronts,
            stormPlans,
            gridConfig,
            boundaryConfig,
            surfaceConfig,
            terrainConfig,
            surfaceProvider,
            microphysicsConfig,
            HazardConfig.defaults(),
            WarningConfig.defaults(),
            VerificationConfig.defaults());
    }

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans, AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig,
        SurfaceConfig surfaceConfig, TerrainConfig terrainConfig, GridSurfaceProvider surfaceProvider,
        MicrophysicsConfig microphysicsConfig, HazardConfig hazardConfig, WarningConfig warningConfig,
        VerificationConfig verificationConfig) {
        this(
            flagName,
            defaultDurationSeconds,
            description,
            jetConfig,
            climateConfig,
            sourceNormalizedTemperature,
            sourceRelativeHumidity,
            sourceElevationMeters,
            initialMoisture,
            moistureFrontGain,
            simulationConfig,
            airMasses,
            pressures,
            fronts,
            stormPlans,
            gridConfig,
            boundaryConfig,
            surfaceConfig,
            terrainConfig,
            surfaceProvider,
            microphysicsConfig,
            hazardConfig,
            warningConfig,
            verificationConfig,
            LightningConfig.defaults());
    }

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans, AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig,
        SurfaceConfig surfaceConfig, TerrainConfig terrainConfig, GridSurfaceProvider surfaceProvider,
        MicrophysicsConfig microphysicsConfig, HazardConfig hazardConfig, WarningConfig warningConfig,
        VerificationConfig verificationConfig, LightningConfig lightningConfig) {
        this(
            flagName,
            defaultDurationSeconds,
            description,
            jetConfig,
            climateConfig,
            sourceNormalizedTemperature,
            sourceRelativeHumidity,
            sourceElevationMeters,
            initialMoisture,
            moistureFrontGain,
            simulationConfig,
            airMasses,
            pressures,
            fronts,
            stormPlans,
            gridConfig,
            boundaryConfig,
            surfaceConfig,
            terrainConfig,
            surfaceProvider,
            microphysicsConfig,
            hazardConfig,
            warningConfig,
            verificationConfig,
            lightningConfig,
            SynopticDynamicsConfig.defaults(),
            ConservationConfig.defaults(),
            ResolvedConvectionConfig.defaults());
    }

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans, AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig,
        SurfaceConfig surfaceConfig, TerrainConfig terrainConfig, GridSurfaceProvider surfaceProvider,
        MicrophysicsConfig microphysicsConfig, HazardConfig hazardConfig, WarningConfig warningConfig,
        VerificationConfig verificationConfig, LightningConfig lightningConfig,
        SynopticDynamicsConfig synopticDynamicsConfig, ConservationConfig conservationConfig,
        ResolvedConvectionConfig resolvedConvectionConfig) {
        this(
            flagName,
            defaultDurationSeconds,
            description,
            jetConfig,
            climateConfig,
            sourceNormalizedTemperature,
            sourceRelativeHumidity,
            sourceElevationMeters,
            initialMoisture,
            moistureFrontGain,
            simulationConfig,
            airMasses,
            pressures,
            fronts,
            stormPlans,
            gridConfig,
            boundaryConfig,
            surfaceConfig,
            terrainConfig,
            surfaceProvider,
            microphysicsConfig,
            hazardConfig,
            warningConfig,
            verificationConfig,
            lightningConfig,
            synopticDynamicsConfig,
            conservationConfig,
            resolvedConvectionConfig,
            StormFidelityConfig.defaults(),
            StormClimatologyConfig.defaults());
    }

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans, AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig,
        SurfaceConfig surfaceConfig, TerrainConfig terrainConfig, GridSurfaceProvider surfaceProvider,
        MicrophysicsConfig microphysicsConfig, HazardConfig hazardConfig, WarningConfig warningConfig,
        VerificationConfig verificationConfig, LightningConfig lightningConfig,
        SynopticDynamicsConfig synopticDynamicsConfig, ConservationConfig conservationConfig,
        ResolvedConvectionConfig resolvedConvectionConfig, StormFidelityConfig stormFidelityConfig,
        StormClimatologyConfig stormClimatologyConfig) {
        this(
            flagName,
            defaultDurationSeconds,
            description,
            jetConfig,
            climateConfig,
            sourceNormalizedTemperature,
            sourceRelativeHumidity,
            sourceElevationMeters,
            initialMoisture,
            moistureFrontGain,
            simulationConfig,
            airMasses,
            pressures,
            fronts,
            stormPlans,
            gridConfig,
            boundaryConfig,
            surfaceConfig,
            terrainConfig,
            surfaceProvider,
            microphysicsConfig,
            hazardConfig,
            warningConfig,
            verificationConfig,
            lightningConfig,
            synopticDynamicsConfig,
            conservationConfig,
            resolvedConvectionConfig,
            stormFidelityConfig,
            stormClimatologyConfig,
            ClimateRegimeConfig.defaults(),
            OceanMemoryConfig.defaults(),
            HydrologyConfig.defaults());
    }

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans, AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig,
        SurfaceConfig surfaceConfig, TerrainConfig terrainConfig, GridSurfaceProvider surfaceProvider,
        MicrophysicsConfig microphysicsConfig, HazardConfig hazardConfig, WarningConfig warningConfig,
        VerificationConfig verificationConfig, LightningConfig lightningConfig,
        SynopticDynamicsConfig synopticDynamicsConfig, ConservationConfig conservationConfig,
        ResolvedConvectionConfig resolvedConvectionConfig, StormFidelityConfig stormFidelityConfig,
        StormClimatologyConfig stormClimatologyConfig, ClimateRegimeConfig climateRegimeConfig,
        OceanMemoryConfig oceanMemoryConfig, HydrologyConfig hydrologyConfig) {
        this(
            flagName,
            defaultDurationSeconds,
            description,
            jetConfig,
            climateConfig,
            sourceNormalizedTemperature,
            sourceRelativeHumidity,
            sourceElevationMeters,
            initialMoisture,
            moistureFrontGain,
            simulationConfig,
            airMasses,
            pressures,
            fronts,
            stormPlans,
            gridConfig,
            boundaryConfig,
            surfaceConfig,
            terrainConfig,
            surfaceProvider,
            microphysicsConfig,
            hazardConfig,
            warningConfig,
            verificationConfig,
            lightningConfig,
            synopticDynamicsConfig,
            conservationConfig,
            resolvedConvectionConfig,
            stormFidelityConfig,
            stormClimatologyConfig,
            climateRegimeConfig,
            oceanMemoryConfig,
            hydrologyConfig,
            EnsembleForecastConfig.defaults(),
            AssimilationConfig.defaults(),
            ReturnPeriodConfig.defaults(),
            PredictiveWarningConfig.defaults());
    }

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans, AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig,
        SurfaceConfig surfaceConfig, TerrainConfig terrainConfig, GridSurfaceProvider surfaceProvider,
        MicrophysicsConfig microphysicsConfig, HazardConfig hazardConfig, WarningConfig warningConfig,
        VerificationConfig verificationConfig, LightningConfig lightningConfig,
        SynopticDynamicsConfig synopticDynamicsConfig, ConservationConfig conservationConfig,
        ResolvedConvectionConfig resolvedConvectionConfig, StormFidelityConfig stormFidelityConfig,
        StormClimatologyConfig stormClimatologyConfig, ClimateRegimeConfig climateRegimeConfig,
        OceanMemoryConfig oceanMemoryConfig, HydrologyConfig hydrologyConfig,
        EnsembleForecastConfig ensembleForecastConfig, AssimilationConfig assimilationConfig,
        ReturnPeriodConfig returnPeriodConfig, PredictiveWarningConfig predictiveWarningConfig) {
        this(
            flagName,
            defaultDurationSeconds,
            description,
            jetConfig,
            climateConfig,
            sourceNormalizedTemperature,
            sourceRelativeHumidity,
            sourceElevationMeters,
            initialMoisture,
            moistureFrontGain,
            simulationConfig,
            airMasses,
            pressures,
            fronts,
            stormPlans,
            gridConfig,
            boundaryConfig,
            surfaceConfig,
            terrainConfig,
            surfaceProvider,
            microphysicsConfig,
            hazardConfig,
            warningConfig,
            verificationConfig,
            lightningConfig,
            synopticDynamicsConfig,
            conservationConfig,
            resolvedConvectionConfig,
            stormFidelityConfig,
            stormClimatologyConfig,
            climateRegimeConfig,
            oceanMemoryConfig,
            hydrologyConfig,
            ensembleForecastConfig,
            assimilationConfig,
            returnPeriodConfig,
            predictiveWarningConfig,
            GridSyncConfig.defaults(),
            ClimateDomainConfig.defaults());
    }

    WeatherAppPreset(String flagName, long defaultDurationSeconds, String description, JetStreamConfig jetConfig,
        ClimateConfig climateConfig, double sourceNormalizedTemperature, double sourceRelativeHumidity,
        double sourceElevationMeters, double initialMoisture, double moistureFrontGain,
        SimulationConfig simulationConfig, AirMassSpec[] airMasses, PressureSpec[] pressures, FrontSpec[] fronts,
        StormPlan[] stormPlans, AtmosphereGridConfig gridConfig, BoundaryLayerConfig boundaryConfig,
        SurfaceConfig surfaceConfig, TerrainConfig terrainConfig, GridSurfaceProvider surfaceProvider,
        MicrophysicsConfig microphysicsConfig, HazardConfig hazardConfig, WarningConfig warningConfig,
        VerificationConfig verificationConfig, LightningConfig lightningConfig,
        SynopticDynamicsConfig synopticDynamicsConfig, ConservationConfig conservationConfig,
        ResolvedConvectionConfig resolvedConvectionConfig, StormFidelityConfig stormFidelityConfig,
        StormClimatologyConfig stormClimatologyConfig, ClimateRegimeConfig climateRegimeConfig,
        OceanMemoryConfig oceanMemoryConfig, HydrologyConfig hydrologyConfig,
        EnsembleForecastConfig ensembleForecastConfig, AssimilationConfig assimilationConfig,
        ReturnPeriodConfig returnPeriodConfig, PredictiveWarningConfig predictiveWarningConfig,
        GridSyncConfig gridSyncConfig, ClimateDomainConfig climateDomainConfig) {
        this.flagName = flagName;
        this.defaultDurationSeconds = defaultDurationSeconds;
        this.description = description;
        this.jetConfig = jetConfig;
        this.climateConfig = climateConfig;
        this.sourceNormalizedTemperature = sourceNormalizedTemperature;
        this.sourceRelativeHumidity = sourceRelativeHumidity;
        this.sourceElevationMeters = sourceElevationMeters;
        this.initialMoisture = initialMoisture;
        this.moistureFrontGain = moistureFrontGain;
        this.simulationConfig = simulationConfig;
        this.airMasses = airMasses;
        this.pressures = pressures;
        this.fronts = fronts;
        this.stormPlans = stormPlans;
        this.gridConfig = gridConfig == null ? AtmosphereGridConfig.defaults() : gridConfig;
        this.boundaryConfig = boundaryConfig == null ? BoundaryLayerConfig.defaults() : boundaryConfig;
        this.surfaceConfig = surfaceConfig == null ? SurfaceConfig.defaults() : surfaceConfig;
        this.terrainConfig = terrainConfig == null ? TerrainConfig.defaults() : terrainConfig;
        this.surfaceProvider = surfaceProvider;
        this.microphysicsConfig = microphysicsConfig == null ? MicrophysicsConfig.defaults() : microphysicsConfig;
        this.hazardConfig = hazardConfig == null ? HazardConfig.defaults() : hazardConfig;
        this.warningConfig = warningConfig == null ? WarningConfig.defaults() : warningConfig;
        this.verificationConfig = verificationConfig == null ? VerificationConfig.defaults() : verificationConfig;
        this.lightningConfig = lightningConfig == null ? LightningConfig.defaults() : lightningConfig;
        this.synopticDynamicsConfig = synopticDynamicsConfig == null ? SynopticDynamicsConfig.defaults()
            : synopticDynamicsConfig;
        this.conservationConfig = conservationConfig == null ? ConservationConfig.defaults() : conservationConfig;
        this.resolvedConvectionConfig = resolvedConvectionConfig == null ? ResolvedConvectionConfig.defaults()
            : resolvedConvectionConfig;
        this.stormFidelityConfig = stormFidelityConfig == null ? StormFidelityConfig.defaults() : stormFidelityConfig;
        this.stormClimatologyConfig = stormClimatologyConfig == null ? StormClimatologyConfig.defaults()
            : stormClimatologyConfig;
        this.climateRegimeConfig = climateRegimeConfig == null ? ClimateRegimeConfig.defaults() : climateRegimeConfig;
        this.oceanMemoryConfig = oceanMemoryConfig == null ? OceanMemoryConfig.defaults() : oceanMemoryConfig;
        this.hydrologyConfig = hydrologyConfig == null ? HydrologyConfig.defaults() : hydrologyConfig;
        this.ensembleForecastConfig = ensembleForecastConfig == null ? EnsembleForecastConfig.defaults()
            : ensembleForecastConfig;
        this.assimilationConfig = assimilationConfig == null ? AssimilationConfig.defaults() : assimilationConfig;
        this.returnPeriodConfig = returnPeriodConfig == null ? ReturnPeriodConfig.defaults() : returnPeriodConfig;
        this.predictiveWarningConfig = predictiveWarningConfig == null ? PredictiveWarningConfig.defaults()
            : predictiveWarningConfig;
        this.gridSyncConfig = gridSyncConfig == null ? GridSyncConfig.defaults() : gridSyncConfig;
        this.climateDomainConfig = climateDomainConfig == null ? ClimateDomainConfig.defaults() : climateDomainConfig;
    }

    public String flagName() {
        return flagName;
    }

    public long defaultDurationSeconds() {
        return defaultDurationSeconds;
    }

    public String description() {
        return description;
    }

    public JetStreamConfig jetConfig() {
        return jetConfig;
    }

    public ClimateConfig climateConfig() {
        return climateConfig;
    }

    public ClimateMode climateMode() {
        return ClimateMode.SIMULATION;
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
        return true;
    }

    public SimulationConfig simulationConfig() {
        return simulationConfig;
    }

    public List<StormPlan> stormPlans() {
        List<StormPlan> list = new ArrayList<StormPlan>();
        Collections.addAll(list, stormPlans);
        return Collections.unmodifiableList(list);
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

    public GridSurfaceProvider surfaceProvider() {
        return surfaceProvider;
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

    /** Parses a case-insensitive preset flag name. */
    public static WeatherAppPreset parse(String value) {
        if (value == null) throw new IllegalArgumentException("Preset name must not be null");
        String normalized = value.trim()
            .toLowerCase(Locale.ROOT);
        for (WeatherAppPreset preset : values()) {
            if (preset.flagName.equals(normalized)) return preset;
        }
        throw new IllegalArgumentException("Unknown preset '" + value + "'; expected one of " + validFlagNames());
    }

    public static String validFlagNames() {
        StringBuilder out = new StringBuilder();
        for (WeatherAppPreset preset : values()) {
            if (out.length() > 0) out.append(", ");
            out.append(preset.flagName);
        }
        return out.toString();
    }

    /**
     * Adds the preset's deterministic synoptic seed fields to a freshly built runtime, relative to the observer.
     * IDs start at 1 for each field family.
     */
    public void seedSynopticFields(AtmosphericRuntime runtime, double observerX, double observerZ) {
        if (runtime == null) throw new IllegalArgumentException("runtime");
        long airMassId = 1L;
        for (AirMassSpec spec : airMasses) {
            runtime.addAirMass(
                new AirMass(
                    airMassId++,
                    spec.type,
                    observerX + spec.offsetX,
                    observerZ + spec.offsetZ,
                    spec.radiusMeters,
                    spec.velocityXMps,
                    spec.velocityZMps));
        }
        long pressureId = 1L;
        for (PressureSpec spec : pressures) {
            runtime.addPressureSystem(
                new PressureSystem(
                    pressureId++,
                    spec.kind,
                    observerX + spec.offsetX,
                    observerZ + spec.offsetZ,
                    spec.radiusMeters,
                    spec.deltaHpa,
                    spec.velocityXMps,
                    spec.velocityZMps));
        }
        for (FrontSpec spec : fronts) {
            runtime.addFront(
                new Front(
                    observerX + spec.offsetX,
                    observerZ + spec.offsetZ,
                    spec.directionX,
                    spec.directionZ,
                    spec.widthMeters,
                    spec.warmTemperatureOffsetCelsius,
                    spec.coldTemperatureOffsetCelsius,
                    spec.coldHumidityOffset,
                    spec.coldPressureOffsetHpa,
                    spec.velocityXMps,
                    spec.velocityZMps,
                    spec.strength,
                    spec.decayPerSecond,
                    Double.POSITIVE_INFINITY,
                    spec.kind,
                    spec.halfLengthMeters));
        }
    }

    private static SimulationConfig climatologySimulation() {
        return SimulationConfig.builder()
            .autoSpawn(true)
            .maxStorms(6)
            .spawnIntervalSeconds(120.0D)
            .initialSpawnDelaySeconds(5.0D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .tornadoesEnabled(true)
            .tornadoGenesisForcingThreshold(0.30D)
            .tornadoMaintainForcingThreshold(0.22D)
            .tornadoDecayForcingThreshold(0.12D)
            .tornadoGenesisDwellSeconds(15.0D)
            .tornadoGenesisCooldownSeconds(45.0D)
            .build();
    }

    private static SimulationConfig baroclinicSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(true)
            .maxStorms(4)
            .spawnIntervalSeconds(120.0D)
            .initialSpawnDelaySeconds(5.0D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .build();
    }

    private static SimulationConfig baselineSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .maxStepSeconds(1.0D)
            .build();
    }

    private static SimulationConfig synopticSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(6)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .build();
    }

    private static SimulationConfig seasonalSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(6)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .build();
    }

    private static SimulationConfig supercellSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(8)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .build();
    }

    private static SimulationConfig tornadoSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(8)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .tornadoesEnabled(true)
            .tornadoGenesisForcingThreshold(0.30D)
            .tornadoMaintainForcingThreshold(0.22D)
            .tornadoDecayForcingThreshold(0.12D)
            .tornadoGenesisDwellSeconds(20.0D)
            .tornadoGenesisCooldownSeconds(60.0D)
            .tornadoMinSrh0to1(40.0D)
            .tornadoMinBulkShearMps(10.0D)
            .tornadoMinRotation(0.35D)
            .tornadoMinRfd(0.05D)
            .tornadoMinMoisture(0.25D)
            .tornadoMaxActivePerSupercell(2)
            .tornadoMaxPerStorm(3)
            .tornadoMaxLifetimeSeconds(600.0D)
            .tornadoMaxRadiusMeters(150.0D)
            .tornadoMaxSpeedBlocksPerSecond(8.0D)
            .build();
    }

    private static SimulationConfig smokeSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(2)
            .maxStepSeconds(1.0D)
            .build();
    }

    private static SimulationConfig gridSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(true)
            .maxStorms(3)
            .spawnIntervalSeconds(90.0D)
            .spawnRadiusBlocks(250.0D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .build();
    }

    private static SimulationConfig cappedSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(true)
            .maxStorms(2)
            .spawnIntervalSeconds(30.0D)
            .spawnRadiusBlocks(150.0D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .build();
    }

    private static SimulationConfig frontSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(6)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .build();
    }

    private static SimulationConfig feedbackSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .motionScale(0.01D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .build();
    }

    private static AtmosphereGridConfig grid16Config() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .build();
    }

    private static SimulationConfig terrainSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .maxStepSeconds(1.0D)
            .build();
    }

    private static SimulationConfig surfaceSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .maxStepSeconds(1.0D)
            .build();
    }

    private static SimulationConfig snowSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .motionScale(0.01D)
            .maxStepSeconds(1.0D)
            .build();
    }

    private static SimulationConfig radiationSimulation() {
        return SimulationConfig.builder()
            .autoSpawn(false)
            .maxStorms(4)
            .motionScale(0.01D)
            .maxStepSeconds(1.0D)
            .supercellDynamicsEnabled(true)
            .kinematicsRefreshSeconds(5.0D)
            .build();
    }

    /** Deterministic ridge centered at absolute x=0 with peak elevation 1200 m. */
    private static final class TerrainRidgeProvider implements GridSurfaceProvider {

        @Override
        public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
            ClimateSample backgroundSample) {
            double elevation = 1200.0D * Math.max(0.0D, 1.0D - Math.abs(x) / 1024.0D);
            SurfaceType type = elevation >= 900.0D ? SurfaceType.LAND : SurfaceType.VEGETATION;
            return new GridSurfaceProperties(elevation, type, type == SurfaceType.VEGETATION ? 0.6D : 0.3D);
        }
    }

    /** Deterministic coast at absolute x=0: water to the west, vegetation to the east, flat at 64 m. */
    private static final class CoastSurfaceProvider implements GridSurfaceProvider {

        @Override
        public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
            ClimateSample backgroundSample) {
            if (x < 0.0D) return new GridSurfaceProperties(64.0D, SurfaceType.WATER, 0.0D);
            return new GridSurfaceProperties(64.0D, SurfaceType.VEGETATION, 0.7D);
        }
    }

    /** Deterministic cold land/ice coast at absolute x=0, flat at 64 m. */
    private static final class SnowCoastSurfaceProvider implements GridSurfaceProvider {

        @Override
        public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
            ClimateSample backgroundSample) {
            if (x < 0.0D) return new GridSurfaceProperties(64.0D, SurfaceType.LAND, 0.0D);
            return new GridSurfaceProperties(64.0D, SurfaceType.ICE, 0.0D);
        }
    }

    /** Deterministic flat vegetated land surface at 64 m. */
    private static final class FlatLandSurfaceProvider implements GridSurfaceProvider {

        @Override
        public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
            ClimateSample backgroundSample) {
            return new GridSurfaceProperties(64.0D, SurfaceType.VEGETATION, 0.5D);
        }
    }

    /** Deterministic synoptic air-mass descriptor relative to the observer. */
    public static final class AirMassSpec {

        public final AirMassType type;
        public final double offsetX;
        public final double offsetZ;
        public final double radiusMeters;
        public final double velocityXMps;
        public final double velocityZMps;

        AirMassSpec(AirMassType type, double offsetX, double offsetZ, double radiusMeters, double velocityXMps,
            double velocityZMps) {
            this.type = type;
            this.offsetX = offsetX;
            this.offsetZ = offsetZ;
            this.radiusMeters = radiusMeters;
            this.velocityXMps = velocityXMps;
            this.velocityZMps = velocityZMps;
        }
    }

    /** Deterministic pressure-system descriptor relative to the observer. */
    public static final class PressureSpec {

        public final PressureKind kind;
        public final double offsetX;
        public final double offsetZ;
        public final double radiusMeters;
        public final double deltaHpa;
        public final double velocityXMps;
        public final double velocityZMps;

        PressureSpec(PressureKind kind, double offsetX, double offsetZ, double radiusMeters, double deltaHpa,
            double velocityXMps, double velocityZMps) {
            this.kind = kind;
            this.offsetX = offsetX;
            this.offsetZ = offsetZ;
            this.radiusMeters = radiusMeters;
            this.deltaHpa = deltaHpa;
            this.velocityXMps = velocityXMps;
            this.velocityZMps = velocityZMps;
        }
    }

    /** Deterministic frontal boundary descriptor relative to the observer. */
    public static final class FrontSpec {

        public final double offsetX;
        public final double offsetZ;
        public final double directionX;
        public final double directionZ;
        public final double widthMeters;
        public final double warmTemperatureOffsetCelsius;
        public final double coldTemperatureOffsetCelsius;
        public final double coldHumidityOffset;
        public final double coldPressureOffsetHpa;
        public final double velocityXMps;
        public final double velocityZMps;
        public final double strength;
        public final double decayPerSecond;
        public final FrontKind kind;
        public final double halfLengthMeters;

        FrontSpec(double offsetX, double offsetZ, double directionX, double directionZ, double widthMeters,
            double warmTemperatureOffsetCelsius, double coldTemperatureOffsetCelsius, double coldHumidityOffset,
            double coldPressureOffsetHpa, double velocityXMps, double velocityZMps, double strength,
            double decayPerSecond, FrontKind kind, double halfLengthMeters) {
            this.offsetX = offsetX;
            this.offsetZ = offsetZ;
            this.directionX = directionX;
            this.directionZ = directionZ;
            this.widthMeters = widthMeters;
            this.warmTemperatureOffsetCelsius = warmTemperatureOffsetCelsius;
            this.coldTemperatureOffsetCelsius = coldTemperatureOffsetCelsius;
            this.coldHumidityOffset = coldHumidityOffset;
            this.coldPressureOffsetHpa = coldPressureOffsetHpa;
            this.velocityXMps = velocityXMps;
            this.velocityZMps = velocityZMps;
            this.strength = strength;
            this.decayPerSecond = decayPerSecond;
            this.kind = kind;
            this.halfLengthMeters = halfLengthMeters;
        }
    }

    /** Spawn plan for one preset storm, positioned relative to the observer. */
    public static final class StormPlan {

        public final StormMode mode;
        public final double offsetX;
        public final double offsetZ;
        public final boolean mature;

        StormPlan(StormMode mode, double offsetX, double offsetZ, boolean mature) {
            this.mode = mode;
            this.offsetX = offsetX;
            this.offsetZ = offsetZ;
            this.mature = mature;
        }
    }
}
