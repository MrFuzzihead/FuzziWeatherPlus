package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class BaroclinicModelTest {

    private static SynopticDynamicsConfig fastConfig() {
        return SynopticDynamicsConfig.builder()
            .enabled(true)
            .pressureTendencyHpaPerSecond(0.05D)
            .maxPressureChangeHpaPerStep(5.0D)
            .maxPeakDeltaMagnitudeHpa(150.0D)
            .thermalWindCoupling(0.5D)
            .maxThermalWindMps(20.0D)
            .frontogenesisGainPerSecond(0.02D)
            .cycloneGrowthGainPerSecond(0.05D)
            .cycloneDecayGainPerSecond(0.001D)
            .occlusionGainPerSecond(0.05D)
            .occlusionThreshold01(0.40D)
            .occludedDecayGainPerSecond(0.05D)
            .dissipationRatePerSecond(0.05D)
            .airMassExchangeGainPerSecond(0.02D)
            .jetCouplingGain(1.0D)
            .initialLowStrength01(0.35D)
            .initialHighStrength01(0.20D)
            .build();
    }

    private static SynopticJetWindSource jet() {
        return new SynopticJetWindSource(
            JetStreamConfig.builder()
                .peakSpeedMps(50.0D)
                .frontLiftCoupling(0.5D)
                .build(),
            new PressureField(),
            null);
    }

    private static WindSource crossFrontWind() {
        return new WindSource() {

            @Override
            public double windXMps(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double windZMps(double x, double z, double timeSeconds) {
                return 12.0D;
            }
        };
    }

    private static Front front() {
        return new Front(
            0.0D,
            0.0D,
            1.0D,
            0.0D,
            500.0D,
            4.0D,
            -8.0D,
            0.2D,
            3.0D,
            0.0D,
            0.0D,
            0.8D,
            0.0D,
            Double.POSITIVE_INFINITY,
            FrontKind.COLD,
            30000.0D);
    }

    @Test
    public void disabledModelPreservesLegacySynopticFieldsExactly() {
        BaroclinicModel model = new BaroclinicModel(SynopticDynamicsConfig.defaults());
        PressureSystem low = new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 2000.0D, -12.0D, 0.0D, 0.0D);
        Front front = front();
        AirMass mass = new AirMass(1L, AirMassType.TROPICAL_MARITIME, 0.0D, 0.0D, 3000.0D, 0.0D, 0.0D);
        PressureField pressures = new PressureField();
        pressures.add(low);
        FrontField fronts = new FrontField();
        fronts.add(front);
        AirMassField masses = new AirMassField();
        masses.add(mass);
        model.advance(10.0D, 0.0D, masses, fronts, pressures, jet(), crossFrontWind());
        assertFalse(model.enabled());
        assertEquals(-12.0D, low.peakDeltaHpa(), 0.0D);
        assertEquals(0.8D, front.strength(), 0.0D);
        assertEquals(6.0D, mass.temperatureOffsetCelsius(), 0.0D);
        assertEquals(0, model.waveCount());
    }

    @Test
    public void enabledModelRunsBaroclinicGrowthOcclusionAndDissipationWithBoundedDiagnostics() {
        BaroclinicModel model = new BaroclinicModel(fastConfig());
        PressureSystem low = new PressureSystem(1L, PressureKind.LOW, 0.0D, 0.0D, 4000.0D, -12.0D, 0.0D, 0.0D);
        Front front = front();
        AirMass mass = new AirMass(1L, AirMassType.TROPICAL_MARITIME, 0.0D, 0.0D, 5000.0D, 0.0D, 0.0D);
        PressureField pressures = new PressureField();
        pressures.add(low);
        FrontField fronts = new FrontField();
        fronts.add(front);
        AirMassField masses = new AirMassField();
        masses.add(mass);
        SynopticJetWindSource jet = jet();
        WindSource wind = crossFrontWind();

        model.advance(1.0D, 1.0D, masses, fronts, pressures, jet, wind);
        List<BaroclinicModel.WaveDiagnostics> first = model.diagnostics();
        assertEquals(1, first.size());
        BaroclinicModel.WaveDiagnostics d0 = first.get(0);
        assertTrue(d0.baroclinicPotential01 > 0.0D);
        assertTrue(d0.thermalWindMps > 0.0D);
        assertTrue(d0.strength01 > 0.35D);
        assertTrue(low.peakDeltaHpa() < -12.0D);
        double afterGrowthFront = front.strength();
        double afterGrowthMass = mass.temperatureOffsetCelsius();

        boolean sawOccluded = false;
        boolean sawDissipated = false;
        for (int i = 2; i <= 160; i++) {
            model.advance(1.0D, i, masses, fronts, pressures, jet, wind);
            BaroclinicModel.WaveDiagnostics d = model.diagnostics()
                .get(0);
            assertTrue(Double.isFinite(d.strength01) && d.strength01 >= 0.0D && d.strength01 <= 1.0D);
            assertTrue(Double.isFinite(d.occlusion01) && d.occlusion01 >= 0.0D && d.occlusion01 <= 1.0D);
            assertTrue(Double.isFinite(d.pressureTendencyHpaPerSecond));
            assertTrue(Double.isFinite(d.thermalAdvection01));
            assertTrue(Math.abs(d.thermalAdvection01) <= 1.0D);
            assertTrue(Math.abs(low.peakDeltaHpa()) <= 150.0D + 1.0E-9D);
            if (d.stage == BaroclinicModel.CycloneStage.OCCLUDED) sawOccluded = true;
            if (d.stage == BaroclinicModel.CycloneStage.DISSIPATED) sawDissipated = true;
        }
        assertTrue("expected cyclone occlusion", sawOccluded);
        assertTrue("expected cyclone dissipation", sawDissipated);
        assertTrue(model.occludedSystemCount() >= 1);
        assertTrue(model.dissipatedSystemCount() >= 1);
        assertTrue(model.totalAbsolutePressureChangeHpa() > 0.0D);
        assertTrue(front.strength() >= 0.0D && front.strength() <= 1.0D);
        assertTrue(Math.abs(mass.temperatureOffsetCelsius()) <= 18.0D);
        assertTrue(
            "front should evolve through baroclinic feedback",
            Math.abs(front.strength() - afterGrowthFront) > 0.01D);
        assertTrue("air mass should exchange heat", Math.abs(mass.temperatureOffsetCelsius() - afterGrowthMass) > 0.0D);
        assertTrue(model.lastStepMaxThermalAdvection01() >= 0.0D);
        assertTrue(model.lastStepMaxThermalWindMps() >= 0.0D);
        assertTrue(front.sample(100.0D, 0.0D).lift01 >= 0.0D);
        assertNotNull(new SynopticCoupledWindSource(wind, fronts, model).windXMps(0.0D, 0.0D, 1.0D));
    }

    @Test
    public void snapshotRestoreIsDeterministicAndPreservesWaveState() {
        SynopticDynamicsConfig config = fastConfig();
        BaroclinicModel first = new BaroclinicModel(config);
        PressureSystem lowA = new PressureSystem(7L, PressureKind.LOW, 0.0D, 0.0D, 4000.0D, -10.0D, 0.0D, 0.0D);
        Front frontA = front();
        AirMass massA = new AirMass(1L, AirMassType.POLAR_MARITIME, 0.0D, 0.0D, 5000.0D, 0.0D, 0.0D);
        PressureField pressuresA = new PressureField();
        pressuresA.add(lowA);
        FrontField frontsA = new FrontField();
        frontsA.add(frontA);
        AirMassField massesA = new AirMassField();
        massesA.add(massA);
        SynopticJetWindSource jet = jet();
        WindSource wind = crossFrontWind();
        for (int i = 0; i < 30; i++) first.advance(1.0D, i, massesA, frontsA, pressuresA, jet, wind);
        BaroclinicModel.Snapshot snapshot = first.snapshot();

        BaroclinicModel second = new BaroclinicModel(config);
        second.restore(snapshot);
        PressureSystem lowB = new PressureSystem(
            7L,
            PressureKind.LOW,
            0.0D,
            0.0D,
            4000.0D,
            lowA.peakDeltaHpa(),
            0.0D,
            0.0D);
        Front frontB = new Front(
            frontA.x(),
            frontA.z(),
            frontA.directionX(),
            frontA.directionZ(),
            frontA.widthMeters(),
            frontA.warmTemperatureOffsetCelsius(),
            frontA.coldTemperatureOffsetCelsius(),
            frontA.coldHumidityOffset(),
            frontA.coldPressureOffsetHpa(),
            frontA.velocityXMps(),
            frontA.velocityZMps(),
            frontA.strength(),
            frontA.decayPerSecond(),
            frontA.lifetimeSeconds(),
            frontA.kind(),
            frontA.halfLengthMeters());
        AirMass massB = new AirMass(
            1L,
            AirMassType.POLAR_MARITIME,
            0.0D,
            0.0D,
            5000.0D,
            massA.temperatureOffsetCelsius(),
            massA.humidityOffset(),
            massA.pressureOffsetHpa(),
            0.0D,
            0.0D);
        PressureField pressuresB = new PressureField();
        pressuresB.add(lowB);
        FrontField frontsB = new FrontField();
        frontsB.add(frontB);
        AirMassField massesB = new AirMassField();
        massesB.add(massB);
        for (int i = 30; i < 80; i++) {
            first.advance(1.0D, i, massesA, frontsA, pressuresA, jet, wind);
            second.advance(1.0D, i, massesB, frontsB, pressuresB, jet, wind);
        }
        assertEquals(first.waveCount(), second.waveCount());
        assertEquals(first.totalAbsolutePressureChangeHpa(), second.totalAbsolutePressureChangeHpa(), 1.0E-9D);
        assertEquals(lowA.peakDeltaHpa(), lowB.peakDeltaHpa(), 1.0E-9D);
        assertEquals(frontA.strength(), frontB.strength(), 1.0E-9D);
        assertEquals(massA.temperatureOffsetCelsius(), massB.temperatureOffsetCelsius(), 1.0E-9D);
        BaroclinicModel.WaveDiagnostics dA = first.diagnostics()
            .get(0);
        BaroclinicModel.WaveDiagnostics dB = second.diagnostics()
            .get(0);
        assertEquals(dA.stage, dB.stage);
        assertEquals(dA.occlusion01, dB.occlusion01, 1.0E-9D);
        assertEquals(dA.thermalWindMps, dB.thermalWindMps, 1.0E-9D);
    }
}
