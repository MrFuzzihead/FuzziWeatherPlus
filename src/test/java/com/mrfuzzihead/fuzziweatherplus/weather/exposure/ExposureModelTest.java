package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;

public class ExposureModelTest {

    private static final double TOLERANCE = 1.0E-9D;

    private static ShelterSample shelter(ShelterClass shelterClass, double heat) {
        return new ShelterSample(
            shelterClass,
            shelterClass.getRainBlock(),
            shelterClass.getWindBlock(),
            shelterClass.getSunTransmission(),
            heat,
            4);
    }

    @Test
    public void neutralInputLeavesStateNeutral() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureInput input = ExposureInput.of(20.0D, 0.0D, 0.0D, PrecipitationType.RAIN, ShelterSample.open(), 0.0D);
        ExposureReading reading = ExposureModel.step(ExposureState.neutral(), input, config, 1.0D);

        assertEquals(20.0D, reading.getEffectiveTemperatureCelsius(), TOLERANCE);
        assertEquals(20.0D, reading.getAirTemperatureCelsius(), TOLERANCE);
        assertEquals(0.0D, reading.getExposedWindMps(), TOLERANCE);
        assertEquals(
            0.0D,
            reading.getState()
                .getWetness01(),
            TOLERANCE);
        assertEquals(
            0.0D,
            reading.getState()
                .getChill01(),
            TOLERANCE);
        assertEquals(0.0D, reading.getMovementPenalty01(), TOLERANCE);
        assertEquals(0.0D, reading.getMiningPenalty01(), TOLERANCE);
        assertEquals(ShelterClass.OPEN, reading.getShelterClass());
    }

    @Test
    public void rainWetsFasterThanSnow() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureInput rain = ExposureInput.of(10.0D, 0.0D, 0.8D, PrecipitationType.RAIN, ShelterSample.open(), 0.0D);
        ExposureInput snow = ExposureInput.of(10.0D, 0.0D, 0.8D, PrecipitationType.SNOW, ShelterSample.open(), 0.0D);

        ExposureReading rainReading = ExposureModel.step(ExposureState.neutral(), rain, config, 1.0D);
        ExposureReading snowReading = ExposureModel.step(ExposureState.neutral(), snow, config, 1.0D);

        assertTrue(
            rainReading.getState()
                .getWetness01()
                > snowReading.getState()
                    .getWetness01());
        assertTrue(
            rainReading.getState()
                .getWetness01() > 0.0D);
        assertTrue(
            snowReading.getState()
                .getWetness01() > 0.0D);
        assertEquals(
            0.8D * 0.090D - 0.008D,
            rainReading.getState()
                .getWetness01(),
            1.0E-6D);
        assertEquals(
            0.8D * 0.075D - 0.008D,
            snowReading.getState()
                .getWetness01(),
            1.0E-6D);
    }

    @Test
    public void moderateRainInWindAndDaylightStillWetsExposedPlayer() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureInput input = ExposureInput.of(12.0D, 8.0D, 0.4D, PrecipitationType.RAIN, ShelterSample.open(), 1.0D);
        ExposureState state = ExposureState.neutral();
        for (int i = 0; i < 200; i++) {
            state = ExposureModel.step(state, input, config, 0.05D)
                .getState();
        }
        assertTrue(
            "moderate open rain must overcome daylight and wind drying; wetness=" + state.getWetness01(),
            state.getWetness01() > 0.05D);
        assertTrue(state.getWetness01() <= 1.0D);
    }

    @Test
    public void snowyModerateExposureStillAccumulatesSomeWetness() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureInput input = ExposureInput.of(-2.0D, 6.0D, 0.5D, PrecipitationType.SNOW, ShelterSample.open(), 0.6D);
        ExposureState state = ExposureState.neutral();
        for (int i = 0; i < 200; i++) {
            state = ExposureModel.step(state, input, config, 0.05D)
                .getState();
        }
        assertTrue(
            "moderate snow exposure must not be fully cancelled by wind/daylight; wetness=" + state.getWetness01(),
            state.getWetness01() > 0.005D);
    }

    @Test
    public void coldWindySnowAtStormCenterStillAccumulatesWetness() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureInput input = ExposureInput
            .of(-5.6D, 21.5D, 0.556D, PrecipitationType.SNOW, ShelterSample.open(), 1.0D);
        ExposureState state = ExposureState.neutral();
        for (int i = 0; i < 200; i++) {
            state = ExposureModel.step(state, input, config, 0.05D)
                .getState();
        }
        assertTrue(
            "cold windy snow at a storm center must not dry faster than it wets; wetness=" + state.getWetness01(),
            state.getWetness01() > 0.05D);
    }

    @Test
    public void shelterClassesBlockRainAndWind() {
        ExposureConfig config = ExposureConfig.defaults();
        double precip = 0.8D;
        double wind = 5.0D;

        ExposureReading leaves = ExposureModel.step(
            ExposureState.neutral(),
            ExposureInput.of(10.0D, wind, precip, PrecipitationType.RAIN, shelter(ShelterClass.LEAVES, 0.0D), 0.0D),
            config,
            1.0D);
        ExposureReading glass = ExposureModel.step(
            ExposureState.neutral(),
            ExposureInput.of(10.0D, wind, precip, PrecipitationType.RAIN, shelter(ShelterClass.GLASS, 0.0D), 0.0D),
            config,
            1.0D);
        ExposureReading solid = ExposureModel.step(
            ExposureState.neutral(),
            ExposureInput.of(10.0D, wind, precip, PrecipitationType.RAIN, shelter(ShelterClass.SOLID, 0.0D), 0.0D),
            config,
            1.0D);

        assertEquals(5.0D * (1.0D - 0.45D), leaves.getExposedWindMps(), TOLERANCE);
        assertEquals(5.0D * (1.0D - 0.75D), glass.getExposedWindMps(), TOLERANCE);
        assertEquals(5.0D * (1.0D - 0.95D), solid.getExposedWindMps(), TOLERANCE);

        assertEquals(0.55D, leaves.getShelterRainBlock01(), TOLERANCE);
        assertEquals(1.0D, glass.getShelterRainBlock01(), TOLERANCE);
        assertEquals(1.0D, solid.getShelterRainBlock01(), TOLERANCE);
        assertEquals(ShelterClass.LEAVES, leaves.getShelterClass());
        assertEquals(ShelterClass.GLASS, glass.getShelterClass());
        assertEquals(ShelterClass.SOLID, solid.getShelterClass());

        assertEquals(
            0.0D,
            solid.getState()
                .getWetness01(),
            TOLERANCE);
        assertEquals(
            glass.getState()
                .getWetness01(),
            solid.getState()
                .getWetness01(),
            TOLERANCE);
        assertTrue(
            glass.getState()
                .getWetness01()
                < leaves.getState()
                    .getWetness01());
    }

    @Test
    public void glassLetsSunDryFasterThanSolidRoof() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureState wet = new ExposureState(0.8D, 0.0D);

        ExposureReading glass = ExposureModel.step(
            wet,
            ExposureInput.of(20.0D, 0.0D, 0.0D, PrecipitationType.RAIN, shelter(ShelterClass.GLASS, 0.0D), 1.0D),
            config,
            1.0D);
        ExposureReading solid = ExposureModel.step(
            wet,
            ExposureInput.of(20.0D, 0.0D, 0.0D, PrecipitationType.RAIN, shelter(ShelterClass.SOLID, 0.0D), 1.0D),
            config,
            1.0D);

        assertEquals(0.80D, glass.getSunDry01(), TOLERANCE);
        assertEquals(0.0D, solid.getSunDry01(), TOLERANCE);
        assertTrue(
            glass.getState()
                .getWetness01()
                < solid.getState()
                    .getWetness01());
        assertTrue(
            glass.getState()
                .getWetness01() < wet.getWetness01());
        assertTrue(
            solid.getState()
                .getWetness01() < wet.getWetness01());
    }

    @Test
    public void windChillCoolsExposedPosition() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureReading reading = ExposureModel.step(
            ExposureState.neutral(),
            ExposureInput.of(0.0D, 10.0D, 0.0D, PrecipitationType.RAIN, ShelterSample.open(), 0.0D),
            config,
            1.0D);

        assertEquals(10.0D, reading.getExposedWindMps(), TOLERANCE);
        assertEquals(-3.5D, reading.getEffectiveTemperatureCelsius(), TOLERANCE);
    }

    @Test
    public void heatSourceWarmsAndAcceleratesRecovery() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureState state = new ExposureState(0.5D, 0.8D);
        ExposureReading reading = ExposureModel.step(
            state,
            ExposureInput.of(0.0D, 0.0D, 0.0D, PrecipitationType.RAIN, shelter(ShelterClass.SOLID, 1.0D), 0.0D),
            config,
            1.0D);

        assertEquals(1.0D, reading.getHeatSource01(), TOLERANCE);
        assertEquals(0.0D - 0.5D * 1.5D + 6.0D, reading.getEffectiveTemperatureCelsius(), TOLERANCE);
        assertEquals(
            0.8D - (0.025D + 0.080D),
            reading.getState()
                .getChill01(),
            TOLERANCE);
        assertTrue(
            reading.getState()
                .getWetness01() < state.getWetness01());
    }

    @Test
    public void hugeDtAndInputsStayBounded() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureInput input = ExposureInput
            .of(-100.0D, 500.0D, 1.0D, PrecipitationType.RAIN, ShelterSample.open(), 1.0D);
        ExposureReading reading = ExposureModel.step(new ExposureState(0.5D, 0.5D), input, config, 1.0E9D);

        assertTrue(
            reading.getState()
                .getWetness01() >= 0.0D);
        assertTrue(
            reading.getState()
                .getWetness01() <= 1.0D);
        assertTrue(
            reading.getState()
                .getChill01() >= 0.0D);
        assertTrue(
            reading.getState()
                .getChill01() <= 1.0D);
        assertEquals(
            0.0D,
            reading.getState()
                .getWetness01(),
            TOLERANCE);
        assertEquals(
            0.775D,
            reading.getState()
                .getChill01(),
            TOLERANCE);
        assertTrue(reading.getMovementPenalty01() >= 0.0D);
        assertTrue(reading.getMovementPenalty01() <= config.getMovementPenaltyMax());
        assertTrue(reading.getMiningPenalty01() >= 0.0D);
        assertTrue(reading.getMiningPenalty01() <= config.getMiningPenaltyMax());
    }

    @Test
    public void zeroDtIsIdentityForState() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureState state = new ExposureState(0.4D, 0.7D);
        ExposureInput input = ExposureInput.of(-5.0D, 8.0D, 0.9D, PrecipitationType.RAIN, ShelterSample.open(), 0.5D);
        ExposureReading reading = ExposureModel.step(state, input, config, 0.0D);

        assertEquals(
            state.getWetness01(),
            reading.getState()
                .getWetness01(),
            TOLERANCE);
        assertEquals(
            state.getChill01(),
            reading.getState()
                .getChill01(),
            TOLERANCE);
    }

    @Test
    public void nanInfiniteAndNegativeInputsAreSanitized() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureInput input = new ExposureInput(
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NaN,
            null,
            null,
            Double.NEGATIVE_INFINITY);
        ExposureState state = new ExposureState(Double.NaN, Double.POSITIVE_INFINITY);
        ExposureReading reading = ExposureModel.step(state, input, config, Double.NaN);

        assertEquals(
            0.0D,
            reading.getState()
                .getWetness01(),
            TOLERANCE);
        assertEquals(
            0.0D,
            reading.getState()
                .getChill01(),
            TOLERANCE);
        assertEquals(0.0D, reading.getAirTemperatureCelsius(), TOLERANCE);
        assertEquals(0.0D, reading.getExposedWindMps(), TOLERANCE);
        assertEquals(0.0D, reading.getPrecipitationIntensity01(), TOLERANCE);
        assertEquals(ShelterClass.OPEN, reading.getShelterClass());

        ExposureReading negativeDt = ExposureModel.step(
            new ExposureState(0.3D, 0.6D),
            ExposureInput.of(10.0D, -5.0D, -2.0D, PrecipitationType.RAIN, ShelterSample.open(), 2.0D),
            config,
            -3.0D);
        assertEquals(
            0.3D,
            negativeDt.getState()
                .getWetness01(),
            TOLERANCE);
        assertEquals(
            0.6D,
            negativeDt.getState()
                .getChill01(),
            TOLERANCE);
        assertEquals(0.0D, negativeDt.getExposedWindMps(), TOLERANCE);
        assertEquals(0.0D, negativeDt.getPrecipitationIntensity01(), TOLERANCE);
        assertEquals(1.0D, negativeDt.getDaylight01(), TOLERANCE);
    }

    @Test
    public void disabledEffectsZeroPenalties() {
        ExposureInput input = ExposureInput.of(-10.0D, 15.0D, 0.5D, PrecipitationType.RAIN, ShelterSample.open(), 0.0D);
        ExposureConfig enabled = ExposureConfig.defaults();
        ExposureConfig disabled = ExposureConfig.builder()
            .withEffectsEnabled(false)
            .build();
        ExposureState cold = new ExposureState(0.9D, 0.9D);

        ExposureReading on = ExposureModel.step(cold, input, enabled, 0.0D);
        ExposureReading off = ExposureModel.step(cold, input, disabled, 0.0D);

        assertTrue(on.getMovementPenalty01() > 0.0D);
        assertTrue(on.getMiningPenalty01() > 0.0D);
        assertEquals(0.0D, off.getMovementPenalty01(), TOLERANCE);
        assertEquals(0.0D, off.getMiningPenalty01(), TOLERANCE);
    }

    @Test
    public void fixedSequenceIsRepeatable() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureInput input = ExposureInput.of(1.0D, 6.0D, 0.7D, PrecipitationType.SNOW, ShelterSample.open(), 0.2D);

        ExposureState first = ExposureState.neutral();
        ExposureState second = ExposureState.neutral();
        for (int i = 0; i < 50; i++) {
            first = ExposureModel.step(first, input, config, 0.5D)
                .getState();
            second = ExposureModel.step(second, input, config, 0.5D)
                .getState();
        }

        assertEquals(first.getWetness01(), second.getWetness01(), 0.0D);
        assertEquals(first.getChill01(), second.getChill01(), 0.0D);
    }

    @Test
    public void effectThresholdStartsPenaltiesAboveThreshold() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureInput input = ExposureInput.of(20.0D, 0.0D, 0.0D, PrecipitationType.RAIN, ShelterSample.open(), 0.0D);

        ExposureReading atThreshold = ExposureModel
            .step(new ExposureState(0.0D, config.getChillEffectThreshold()), input, config, 0.0D);
        assertEquals(0.0D, atThreshold.getMovementPenalty01(), TOLERANCE);
        assertEquals(0.0D, atThreshold.getMiningPenalty01(), TOLERANCE);

        ExposureReading belowThreshold = ExposureModel
            .step(new ExposureState(0.0D, config.getChillEffectThreshold() - 0.1D), input, config, 0.0D);
        assertEquals(0.0D, belowThreshold.getMovementPenalty01(), TOLERANCE);

        ExposureReading aboveThreshold = ExposureModel.step(new ExposureState(0.0D, 0.9D), input, config, 0.0D);
        double expectedEffect = (0.9D - 0.35D) / (1.0D - 0.35D);
        assertEquals(expectedEffect * 0.10D, aboveThreshold.getMovementPenalty01(), 1.0E-6D);
        assertEquals(expectedEffect * 0.08D, aboveThreshold.getMiningPenalty01(), 1.0E-6D);
    }

    @Test
    public void previewUsesNeutralStateWithoutAdvancing() {
        ExposureConfig config = ExposureConfig.defaults();
        ExposureInput input = ExposureInput.of(-5.0D, 8.0D, 0.6D, PrecipitationType.RAIN, ShelterSample.open(), 0.5D);
        ExposureReading reading = ExposureModel.preview(input, config);

        assertEquals(
            0.0D,
            reading.getState()
                .getWetness01(),
            TOLERANCE);
        assertEquals(
            0.0D,
            reading.getState()
                .getChill01(),
            TOLERANCE);
        assertEquals(8.0D, reading.getExposedWindMps(), TOLERANCE);
        assertEquals(0.6D, reading.getPrecipitationIntensity01(), TOLERANCE);
    }
}
