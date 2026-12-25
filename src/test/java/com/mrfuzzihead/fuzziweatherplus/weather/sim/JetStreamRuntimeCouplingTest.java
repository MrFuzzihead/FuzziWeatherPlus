package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericLevel;
import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateMode;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.ConstantClimateSource;
import com.mrfuzzihead.fuzziweatherplus.climate.ConvectiveDiagnostics;
import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.JetAwareAtmosphericProfileFactory;
import com.mrfuzzihead.fuzziweatherplus.climate.JetStreamConfig;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureKind;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.SynopticJetWindSource;
import com.mrfuzzihead.fuzziweatherplus.climate.WindSource;

public class JetStreamRuntimeCouplingTest {

    private static final ClimateConfig CLIMATE = new ClimateConfig(-20.0D, 40.0D, 64.0D, 0.0D, 0.0D, 0.0D, 7.0D);
    private static final SimulationConfig SIMULATION = SimulationConfig.builder()
        .autoSpawn(false)
        .maxStorms(4)
        .supercellDynamicsEnabled(true)
        .build();

    private static WindSource zeroWind() {
        return new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
    }

    private static JetStreamConfig enhanced() {
        return JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(40.0D)
            .widthMeters(3000.0D)
            .waveAmplitude(0.2D)
            .phaseSpeedMps(25.0D)
            .meanderAmplitudeMeters(500.0D)
            .meanderWavelengthMeters(12000.0D)
            .lowPressureCoupling(0.8D)
            .lowPressureScaleHpa(20.0D)
            .verticalCoupling(1.0D)
            .coreHeightMeters(6000.0D)
            .halfWidthMeters(2500.0D)
            .frontLiftCoupling(0.8D)
            .build();
    }

    private static AtmosphericRuntime runtime(JetStreamConfig jet) {
        return AtmosphericRuntime.builder(42L, new ConstantClimateSource(0.9D, 0.88D, 64.0D), CLIMATE, SIMULATION)
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .jetStream(jet)
            .maxStepSeconds(1.0D)
            .build();
    }

    @Test
    public void defaultRuntimeKeepsLegacyUpperWindPath() {
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(42L, new ConstantClimateSource(0.5D, 0.5D, 64.0D), CLIMATE, SIMULATION)
            .build();
        assertTrue(
            runtime.jetConfig()
                .isLegacyEquivalent());
        assertTrue(!runtime.jetCoupled());
        assertTrue(runtime.upperWind() instanceof com.mrfuzzihead.fuzziweatherplus.climate.JetStreamWindSource);
        assertEquals(
            24.0D,
            runtime.synopticJet()
                .sample(0.0D, 0.0D, 0.0D).effectivePeakSpeedMps,
            1.0E-9D);
    }

    @Test
    public void enhancedJetStrengthensWindProfileShearAndKinematics() {
        AtmosphericRuntime baseline = runtime(JetStreamConfig.defaults());
        AtmosphericRuntime enhanced = runtime(enhanced());

        ClimateSample baseSample = baseline.sample(0.0D, 0.0D);
        ClimateSample enhancedSample = enhanced.sample(0.0D, 0.0D);
        assertTrue(
            "enhanced jet should increase upper-level sample wind",
            Math.hypot(enhancedSample.windXMps, enhancedSample.windZMps)
                >= Math.hypot(baseSample.windXMps, baseSample.windZMps) - 0.01D);

        ConvectiveDiagnostics baseDiagnostics = baseline.diagnosticsAt(0.0D, 0.0D);
        ConvectiveDiagnostics enhancedDiagnostics = enhanced.diagnosticsAt(0.0D, 0.0D);
        assertTrue(enhancedDiagnostics.capeJPerKg > 0.0D);
        assertTrue(
            "vertical jet coupling should increase 0-6 km bulk shear",
            enhancedDiagnostics.bulkShearMps > baseDiagnostics.bulkShearMps + 1.0D);

        VerticalWindProfile baseProfile = baseline.environment()
            .windProfileAt(0.0D, 0.0D, 0.0D);
        VerticalWindProfile enhancedProfile = enhanced.environment()
            .windProfileAt(0.0D, 0.0D, 0.0D);
        assertEquals(6000.0D, baseProfile.profileDepthMeters(), 1.0E-6D);
        assertEquals(12000.0D, enhancedProfile.profileDepthMeters(), 1.0E-6D);
        StormKinematics baseKinematics = StormKinematics
            .compute(baseProfile, new WindVector(baseSample.windXMps, baseSample.windZMps), 7.5D);
        StormKinematics enhancedKinematics = StormKinematics
            .compute(enhancedProfile, new WindVector(enhancedSample.windXMps, enhancedSample.windZMps), 7.5D);
        assertTrue(baseKinematics.available());
        assertTrue(enhancedKinematics.available());
        assertTrue(enhancedKinematics.bulkShear0to6Mps > baseKinematics.bulkShear0to6Mps + 1.0D);
        assertTrue(Double.isFinite(enhancedKinematics.srhRight01()));
        assertTrue(Double.isFinite(enhancedKinematics.srhLeft01()));
        assertNotSame(baseKinematics.bunkersRightMover(), enhancedKinematics.bunkersRightMover());
        assertTrue(
            Math.hypot(
                enhancedKinematics.bunkersRightMover().x - baseKinematics.bunkersRightMover().x,
                enhancedKinematics.bunkersRightMover().z - baseKinematics.bunkersRightMover().z) > 0.1D);
        assertTrue(
            Math.abs(enhancedKinematics.directionalShearDegrees() - baseKinematics.directionalShearDegrees()) > 0.01D
                || enhancedKinematics.bulkShear0to6Mps > baseKinematics.bulkShear0to6Mps + 1.0D);
    }

    @Test
    public void pressureCouplingStrengthensUpperWindNearALow() {
        AtmosphericRuntime baseline = runtime(
            JetStreamConfig.builder()
                .peakSpeedMps(30.0D)
                .widthMeters(4000.0D)
                .waveAmplitude(0.0D)
                .crossFlowFraction(0.0D)
                .build());
        AtmosphericRuntime pressured = runtime(
            JetStreamConfig.builder()
                .peakSpeedMps(30.0D)
                .widthMeters(4000.0D)
                .waveAmplitude(0.0D)
                .crossFlowFraction(0.0D)
                .lowPressureCoupling(1.0D)
                .lowPressureScaleHpa(20.0D)
                .build());
        pressured.addPressureSystem(new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 3000.0D, -30.0D, 0.0D, 0.0D));

        double baseSpeed = baseline.synopticJet()
            .sample(0.0D, 0.0D, 0.0D).windSpeedMps;
        double lowSpeed = pressured.synopticJet()
            .sample(0.0D, 0.0D, 0.0D).windSpeedMps;
        assertTrue(lowSpeed > baseSpeed + 5.0D);
        assertTrue(pressured.sample(0.0D, 0.0D).pressureHpa < baseline.sample(0.0D, 0.0D).pressureHpa);
    }

    @Test
    public void jetFrontCouplingScalesFrontLiftAndMovingJetSteersFronts() {
        Front front = new Front(0.0D, 0.0D, 1.0D, 0.0D, 200.0D, 0.0D, -5.0D, 0.1D, 1.0D, 0.0D, 0.0D, 1.0D);
        Front frontEnhanced = new Front(0.0D, 0.0D, 1.0D, 0.0D, 200.0D, 0.0D, -5.0D, 0.1D, 1.0D, 0.0D, 0.0D, 1.0D);
        AtmosphericRuntime baseline = runtime(JetStreamConfig.defaults());
        AtmosphericRuntime enhanced = runtime(enhanced());
        baseline.addFront(front);
        enhanced.addFront(frontEnhanced);

        // 60 m off the front center gives base lift ~0.78 so the jet-front multiplier is visible without clamping at 1.
        assertTrue(enhanced.sample(0.0D, 60.0D).lift01 > baseline.sample(0.0D, 60.0D).lift01 + 0.05D);
        assertTrue(
            enhanced.environment()
                .frontLiftAt(0.0D, 60.0D, 0.0D)
                > baseline.environment()
                    .frontLiftAt(0.0D, 60.0D, 0.0D));

        baseline.advance(120.0D);
        enhanced.advance(120.0D);
        assertTrue(
            "enhanced jet should advect the front differently",
            Math.abs(
                enhanced.explicitFronts()
                    .fronts()
                    .get(0)
                    .x()
                    - baseline.explicitFronts()
                        .fronts()
                        .get(0)
                        .x())
                > 10.0D);
    }

    @Test
    public void enhancedJetChangesStormKinematicsWithoutBreakingEvolution() {
        AtmosphericRuntime baseline = runtime(JetStreamConfig.defaults());
        AtmosphericRuntime enhanced = runtime(enhanced());
        Storm baseStorm = baseline.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        Storm enhancedStorm = enhanced.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        for (int i = 0; i < 30; i++) {
            baseline.advance(1.0D);
            enhanced.advance(1.0D);
        }
        assertTrue(baseStorm.active());
        assertTrue(enhancedStorm.active());
        assertTrue(
            baseStorm.kinematics()
                .available());
        assertTrue(
            enhancedStorm.kinematics()
                .available());
        assertTrue(enhancedStorm.kinematics().bulkShear0to6Mps > baseStorm.kinematics().bulkShear0to6Mps + 0.5D);
        assertTrue(
            Double.isFinite(
                enhancedStorm.rotation()
                    .updraftRotation01()));
        assertTrue(Double.isFinite(enhancedStorm.x()));
        assertTrue(Double.isFinite(enhancedStorm.z()));
    }

    @Test
    public void profileFactoryAddsUpperLevelsOnlyWithVerticalCoupling() {
        JetStreamConfig legacy = JetStreamConfig.defaults();
        SynopticJetWindSource legacyJet = new SynopticJetWindSource(legacy, null, null);
        JetAwareAtmosphericProfileFactory legacyFactory = new JetAwareAtmosphericProfileFactory(legacyJet, legacy);
        assertEquals(4, legacyFactory.levelHeights().length);

        JetStreamConfig coupled = enhanced();
        SynopticJetWindSource coupledJet = new SynopticJetWindSource(coupled, null, null);
        JetAwareAtmosphericProfileFactory coupledFactory = new JetAwareAtmosphericProfileFactory(coupledJet, coupled);
        assertEquals(6, coupledFactory.levelHeights().length);
        ClimateSample surface = new ClimateSample(25.0D, 0.75D, 0.8D, 64.0D);
        AtmosphericProfile profile = coupledFactory.profileAt(surface, 0.0D, 0.0D, 0.0D);
        assertEquals(12064.0D, profile.topHeightMeters(), 1.0E-6D);
        assertEquals(
            6,
            profile.levels()
                .size());
        assertTrue(profile.bulkShearMps(0.0D, 6000.0D) > 1.0D);
        List<AtmosphericLevel> levels = profile.levels();
        // Exact golden weights: the raw jet must be blended once, not pre-scaled by verticalWeight and blended again.
        double rawX = coupledJet.sample(0.0D, 0.0D, 0.0D).windXMps;
        double rawZ = coupledJet.sample(0.0D, 0.0D, 0.0D).windZMps;
        double[] relativeHeights = { 0.0D, 1000.0D, 3000.0D, 6000.0D, 9000.0D, 12000.0D };
        for (int i = 0; i < relativeHeights.length; i++) {
            double weight = coupledJet.verticalWeight(relativeHeights[i]);
            assertEquals(rawX * weight, levels.get(i).windXMps, 1.0E-9D);
            assertEquals(rawZ * weight, levels.get(i).windZMps, 1.0E-9D);
        }
        assertEquals(rawX, levels.get(3).windXMps, 1.0E-9D);
        assertTrue(Double.isFinite(levels.get(levels.size() - 1).windXMps));
    }

    @Test
    public void simpleModeDoesNotUseCoupledJetProfile() {
        AtmosphericRuntime simple = AtmosphericRuntime
            .builder(42L, new ConstantClimateSource(0.9D, 0.88D, 64.0D), CLIMATE, SIMULATION)
            .mode(ClimateMode.SIMPLE)
            .baseWind(zeroWind())
            .jetStream(enhanced())
            .build();
        assertTrue(!simple.jetCoupled());
        assertEquals(
            4,
            simple.environment()
                .profileAt(0.0D, 0.0D, 0.0D)
                .levels()
                .size());
    }

    @Test
    public void jetSeasonalModulationChangesOverLongScenario() {
        JetStreamConfig seasonal = JetStreamConfig.builder()
            .directionDegrees(90.0D)
            .peakSpeedMps(30.0D)
            .waveAmplitude(0.0D)
            .crossFlowFraction(0.0D)
            .seasonalAmplitude(0.4D)
            .build();
        AtmosphericRuntime runtime = AtmosphericRuntime
            .builder(42L, new ConstantClimateSource(0.9D, 0.88D, 64.0D), CLIMATE, SIMULATION)
            .mode(ClimateMode.SIMULATION)
            .baseWind(zeroWind())
            .jetStream(seasonal)
            .seasonClock(new com.mrfuzzihead.fuzziweatherplus.climate.SeasonClock(1.0D))
            .maxStepSeconds(1.0D)
            .build();
        runtime.advance(1200.0D);
        double summerFactor = runtime.synopticJet()
            .sample(0.0D, 0.0D, runtime.timeSeconds()).seasonalFactor;
        runtime.advance(2400.0D);
        double winterFactor = runtime.synopticJet()
            .sample(0.0D, 0.0D, runtime.timeSeconds()).seasonalFactor;
        assertTrue(summerFactor < 0.7D);
        assertTrue(winterFactor > 1.3D);
        assertTrue(runtime.timeSeconds() >= 3600.0D - 1.0E-6D);
    }
}
