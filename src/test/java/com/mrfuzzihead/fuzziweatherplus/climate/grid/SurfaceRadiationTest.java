package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;

public class SurfaceRadiationTest {

    private static AtmosphereGridConfig.Builder gridConfig() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .diffusionM2PerSec(0.0D)
            .thermalWindCoupling(0.0D)
            .frontogenesisGain(0.0D)
            .jetVerticalMps(0.0D)
            .stormCoolingCPerSec(0.0D)
            .stormDowndraftMps(0.0D);
    }

    private static BoundaryLayerConfig calmBoundary() {
        return BoundaryLayerConfig.builder()
            .heatingCPerHour(0.0D)
            .coolingCPerHour(0.0D)
            .moistureFluxPerHour(0.0D)
            .frictionPerHour(0.0D)
            .mixingPerHour(0.0D)
            .build();
    }

    private static SurfaceConfig.Builder surface() {
        return SurfaceConfig.builder()
            .enabled(true);
    }

    private static GridBackground constant(final double temp, final double humidity, final double windX,
        final SurfaceType type) {
        final ClimateSample sample = new ClimateSample(temp, 0.5D, humidity, 64.0D, 0.0D, 1013.25D, windX, 0.0D);
        final StandardAtmosphericProfileFactory factory = new StandardAtmosphericProfileFactory();
        return new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return sample;
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return factory.profileAt(sample, x, z, timeSeconds);
            }

            @Override
            public GridSurfaceProperties surfacePropertiesAt(double x, double z, double timeSeconds) {
                return new GridSurfaceProperties(64.0D, type, type == SurfaceType.VEGETATION ? 0.6D : 0.0D);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
    }

    private static AtmosphereGrid grid(SurfaceConfig surface, SurfaceType type, double temp, double humidity) {
        return new AtmosphereGrid(
            gridConfig().build(),
            calmBoundary(),
            surface,
            TerrainConfig.defaults(),
            -1024.0D,
            -1024.0D);
    }

    @Test
    public void solarRadiationDiurnalCycleHeatsDayAndCoolsAtNight() {
        SurfaceConfig surface = surface().build();
        GridBackground background = constant(20.0D, 0.5D, 0.0D, SurfaceType.LAND);
        AtmosphereGrid day = grid(surface, SurfaceType.LAND, 20.0D, 0.5D);
        AtmosphereGrid night = grid(surface, SurfaceType.LAND, 20.0D, 0.5D);
        day.initialize(background, 0.0D);
        night.initialize(background, 0.0D);
        day.advance(60.0D, 60.0D, 0.25D, background, Collections.<GridStormInput>emptyList());
        night.advance(60.0D, 60.0D, 0.75D, background, Collections.<GridStormInput>emptyList());
        GridColumnSample dayColumn = day.sampleColumn(0.0D, 0.0D);
        GridColumnSample nightColumn = night.sampleColumn(0.0D, 0.0D);
        assertTrue(dayColumn.surfaceEnabled);
        assertTrue(dayColumn.absorbedSolarWm2 > 0.0D);
        assertEquals(0.0D, nightColumn.absorbedSolarWm2, 1.0E-9D);
        assertTrue(dayColumn.netRadiationWm2 > 0.0D);
        assertTrue(nightColumn.netRadiationWm2 < 0.0D);
        assertTrue(dayColumn.longwaveLossWm2 > 0.0D);
        assertTrue(dayColumn.sensibleHeatFluxWm2 > 0.0D);
        assertTrue(dayColumn.latentHeatFluxWm2 > 0.0D);
        assertEquals(0.0D, nightColumn.latentHeatFluxWm2, 1.0E-9D);
        assertTrue(dayColumn.temperatureCelsius > nightColumn.temperatureCelsius);
        assertTrue(Double.isFinite(dayColumn.netRadiationWm2));
    }

    @Test
    public void landWaterIceHeatCapacityDifferencesAffectTemperatureResponse() {
        SurfaceConfig surface = surface().build();
        GridBackground landBg = constant(20.0D, 0.5D, 0.0D, SurfaceType.LAND);
        GridBackground waterBg = constant(20.0D, 0.5D, 0.0D, SurfaceType.WATER);
        GridBackground iceBg = constant(20.0D, 0.5D, 0.0D, SurfaceType.ICE);
        AtmosphereGrid land = grid(surface, SurfaceType.LAND, 20.0D, 0.5D);
        AtmosphereGrid water = grid(surface, SurfaceType.WATER, 20.0D, 0.5D);
        AtmosphereGrid ice = grid(surface, SurfaceType.ICE, 20.0D, 0.5D);
        land.initialize(landBg, 0.0D);
        water.initialize(waterBg, 0.0D);
        ice.initialize(iceBg, 0.0D);
        land.advance(60.0D, 60.0D, 0.25D, landBg, Collections.<GridStormInput>emptyList());
        water.advance(60.0D, 60.0D, 0.25D, waterBg, Collections.<GridStormInput>emptyList());
        ice.advance(60.0D, 60.0D, 0.25D, iceBg, Collections.<GridStormInput>emptyList());
        double landDelta = land.sampleColumn(0.0D, 0.0D).temperatureCelsius - 20.0D;
        double waterDelta = water.sampleColumn(0.0D, 0.0D).temperatureCelsius - 20.0D;
        double iceDelta = ice.sampleColumn(0.0D, 0.0D).temperatureCelsius - 20.0D;
        assertTrue(
            "land should warm faster than water: land=" + landDelta + " water=" + waterDelta,
            landDelta > waterDelta);
        assertTrue("land should warm more than ice: land=" + landDelta + " ice=" + iceDelta, landDelta > iceDelta);
        assertTrue("water should warm more slowly than land but still respond", waterDelta > 0.0D);
        // Water has lower albedo but much higher heat capacity, so its response is slower than land.
        assertTrue(water.sampleColumn(0.0D, 0.0D).absorbedSolarWm2 > land.sampleColumn(0.0D, 0.0D).absorbedSolarWm2);
        assertEquals(SurfaceType.WATER, water.sampleColumn(0.0D, 0.0D).surfaceType);
        assertEquals(SurfaceType.ICE, ice.sampleColumn(0.0D, 0.0D).surfaceType);
    }

    @Test
    public void cloudShadingReducesAbsorbedSolarAndLongwaveCooling() {
        SurfaceConfig surface = surface().build();
        GridBackground background = constant(20.0D, 0.6D, 0.0D, SurfaceType.LAND);
        AtmosphereGrid clear = grid(surface, SurfaceType.LAND, 20.0D, 0.6D);
        AtmosphereGrid cloudy = grid(surface, SurfaceType.LAND, 20.0D, 0.6D);
        clear.initialize(background, 0.0D);
        cloudy.initialize(background, 0.0D);
        List<GridStormInput> storm = Collections
            .singletonList(new GridStormInput(1L, 0.0D, 0.0D, 900.0D, 1.0D, 0.5D, 0.5D));
        // First update builds cloud in the cloudy grid; the second radiation update sees the cloud field.
        cloudy.advance(5.0D, 5.0D, 0.0D, background, storm);
        clear.advance(5.0D, 5.0D, 0.0D, background, Collections.<GridStormInput>emptyList());
        cloudy.advance(5.0D, 10.0D, 0.25D, background, Collections.<GridStormInput>emptyList());
        clear.advance(5.0D, 10.0D, 0.25D, background, Collections.<GridStormInput>emptyList());
        GridDiagnostics cloudyDiag = cloudy.diagnostics();
        GridDiagnostics clearDiag = clear.diagnostics();
        assertTrue(cloudyDiag.maxCloud01 > clearDiag.maxCloud01 + 0.1D);
        assertTrue(
            "clouds should reduce absorbed solar: cloudy=" + cloudyDiag.meanAbsorbedSolarWm2
                + " clear="
                + clearDiag.meanAbsorbedSolarWm2,
            cloudyDiag.meanAbsorbedSolarWm2 < clearDiag.meanAbsorbedSolarWm2);
        assertTrue(
            "clouds should reduce longwave cooling: cloudy=" + cloudyDiag.meanLongwaveLossWm2
                + " clear="
                + clearDiag.meanLongwaveLossWm2,
            cloudyDiag.meanLongwaveLossWm2 < clearDiag.meanLongwaveLossWm2);
    }

    @Test
    public void snowAccumulatesOnColdColumnsRaisesAlbedoAndReducesAbsorbedSolar() {
        SurfaceConfig surface = surface().snowGainMetersPerSecond(0.01D)
            .snowFullDepthMeters(0.2D)
            .build();
        GridBackground coldBg = constant(-5.0D, 0.7D, 0.0D, SurfaceType.LAND);
        AtmosphereGrid snow = grid(surface, SurfaceType.LAND, -5.0D, 0.7D);
        AtmosphereGrid bare = grid(surface, SurfaceType.LAND, -5.0D, 0.7D);
        snow.initialize(coldBg, 0.0D);
        bare.initialize(coldBg, 0.0D);
        List<GridStormInput> storm = Collections
            .singletonList(new GridStormInput(1L, 0.0D, 0.0D, 900.0D, 1.0D, 0.5D, 0.2D));
        snow.advance(60.0D, 60.0D, 0.25D, coldBg, storm);
        bare.advance(60.0D, 60.0D, 0.25D, coldBg, Collections.<GridStormInput>emptyList());
        // A second noon update uses the now-snow-covered albedo field.
        snow.advance(60.0D, 120.0D, 0.25D, coldBg, Collections.<GridStormInput>emptyList());
        bare.advance(60.0D, 120.0D, 0.25D, coldBg, Collections.<GridStormInput>emptyList());
        GridColumnSample snowColumn = snow.sampleColumn(0.0D, 0.0D);
        assertTrue("cold precipitation should accumulate snow", snowColumn.snowDepthMeters > 0.05D);
        assertTrue("snow should raise surface albedo", snowColumn.surfaceAlbedo01 > SurfaceType.LAND.baseAlbedo + 0.1D);
        assertTrue(
            "snow albedo feedback should reduce absorption",
            snow.diagnostics().meanAbsorbedSolarWm2 < bare.diagnostics().meanAbsorbedSolarWm2);
        assertTrue(snowColumn.netRadiationWm2 != bare.sampleColumn(0.0D, 0.0D).netRadiationWm2);
    }

    @Test
    public void warmSnowMeltsAndColdMoistureFreezesWithBoundedRecovery() {
        SurfaceConfig surface = surface().snowMeltMetersPerSecond(0.01D)
            .snowMeltTempScaleC(2.0D)
            .freezeMoisturePerHour(1.0D)
            .snowFullDepthMeters(0.2D)
            .build();
        GridBackground coldBg = constant(-5.0D, 0.6D, 0.0D, SurfaceType.LAND);
        AtmosphereGrid cold = grid(surface, SurfaceType.LAND, -5.0D, 0.6D);
        cold.initialize(coldBg, 0.0D);
        double moistureBefore = cold.surfaceMoistureAt(0.0D, 0.0D);
        cold.advance(60.0D, 60.0D, 0.75D, coldBg, Collections.<GridStormInput>emptyList());
        assertTrue("sub-freezing moisture should freeze into snow", cold.snowDepthAt(0.0D, 0.0D) > 0.0D);
        assertTrue("freezing should reduce surface moisture", cold.surfaceMoistureAt(0.0D, 0.0D) < moistureBefore);

        GridBackground warmBg = constant(12.0D, 0.6D, 0.0D, SurfaceType.ICE);
        SurfaceConfig snowySurface = surface().snowMeltMetersPerSecond(0.01D)
            .snowMeltTempScaleC(2.0D)
            .build();
        AtmosphereGrid warm = grid(snowySurface, SurfaceType.ICE, 12.0D, 0.6D);
        warm.initialize(warmBg, 0.0D);
        double snowBefore = warm.snowDepthAt(0.0D, 0.0D);
        double albedoBefore = warm.surfaceAlbedoAt(0.0D, 0.0D);
        warm.advance(60.0D, 60.0D, 0.25D, warmBg, Collections.<GridStormInput>emptyList());
        assertTrue("warm snow should melt", warm.snowDepthAt(0.0D, 0.0D) < snowBefore);
        assertTrue("melt should reduce snow albedo", warm.surfaceAlbedoAt(0.0D, 0.0D) < albedoBefore);
        assertTrue("snow depth stays bounded", warm.snowDepthAt(0.0D, 0.0D) >= 0.0D);
    }

    @Test
    public void precipitationAddsMoistureEvapotranspirationRemovesItAndRunoffIsBounded() {
        SurfaceConfig surface = surface().moistureGainPerSecond(0.01D)
            .evapotranspirationRatePerHour(1.0D)
            .runoffRatePerHour(1.0D)
            .fieldCapacity01(0.6D)
            .build();
        GridBackground background = constant(25.0D, 0.5D, 0.0D, SurfaceType.VEGETATION);
        AtmosphereGrid wet = grid(surface, SurfaceType.VEGETATION, 25.0D, 0.5D);
        AtmosphereGrid dry = grid(surface, SurfaceType.VEGETATION, 25.0D, 0.5D);
        wet.initialize(background, 0.0D);
        dry.initialize(background, 0.0D);
        List<GridStormInput> storm = Collections
            .singletonList(new GridStormInput(1L, 0.0D, 0.0D, 900.0D, 1.0D, 0.5D, 0.3D));
        wet.advance(60.0D, 60.0D, 0.25D, background, storm);
        dry.advance(60.0D, 60.0D, 0.25D, background, Collections.<GridStormInput>emptyList());
        assertTrue(
            "warm precipitation should add surface moisture",
            wet.surfaceMoistureAt(0.0D, 0.0D) > dry.surfaceMoistureAt(0.0D, 0.0D));
        assertTrue("surface moisture remains bounded", wet.surfaceMoistureAt(0.0D, 0.0D) <= 1.0D);
        assertTrue("root-zone moisture remains bounded", wet.rootZoneMoistureAt(0.0D, 0.0D) <= 1.0D);
        // With high evaporation and no precipitation, moisture is removed from the surface/root zone.
        SurfaceConfig drySurface = surface().evapotranspirationRatePerHour(1.0D)
            .build();
        GridBackground dryBg = constant(25.0D, 0.5D, 0.0D, SurfaceType.LAND);
        AtmosphereGrid evaporating = grid(drySurface, SurfaceType.LAND, 25.0D, 0.5D);
        evaporating.initialize(dryBg, 0.0D);
        double moistureBefore = evaporating.surfaceMoistureAt(0.0D, 0.0D);
        double rootBefore = evaporating.rootZoneMoistureAt(0.0D, 0.0D);
        evaporating.advance(60.0D, 60.0D, 0.25D, dryBg, Collections.<GridStormInput>emptyList());
        assertTrue(
            "evapotranspiration should dry surface/root zone",
            evaporating.surfaceMoistureAt(0.0D, 0.0D) < moistureBefore
                || evaporating.rootZoneMoistureAt(0.0D, 0.0D) < rootBefore);
        assertTrue(evaporating.surfaceMoistureAt(0.0D, 0.0D) >= 0.0D);
        assertFalse(Double.isNaN(evaporating.surfaceMoistureAt(0.0D, 0.0D)));
    }

    @Test
    public void surfaceAndTerrainSnapshotRoundTripsAndRejectsMalformedState() {
        SurfaceConfig surface = surface().snowGainMetersPerSecond(0.01D)
            .snowMeltMetersPerSecond(0.005D)
            .build();
        TerrainConfig terrain = TerrainConfig.builder()
            .enabled(true)
            .build();
        AtmosphereGridConfig cfg = gridConfig().build();
        GridBackground bg = constant(-2.0D, 0.7D, 5.0D, SurfaceType.VEGETATION);
        AtmosphereGrid original = new AtmosphereGrid(cfg, calmBoundary(), surface, terrain, -1024.0D, -1024.0D);
        original.initialize(bg, 0.0D);
        List<GridStormInput> storm = Collections
            .singletonList(new GridStormInput(1L, 0.0D, 0.0D, 900.0D, 1.0D, 0.5D, 0.3D));
        original.advance(60.0D, 60.0D, 0.25D, bg, storm);
        AtmosphereGrid.Snapshot snapshot = original.snapshot();
        assertTrue(snapshot.snowDepthMeters.length == cfg.columnCount());
        assertTrue(snapshot.surfaceTypeOrdinal.length == cfg.columnCount());

        AtmosphereGrid restored = new AtmosphereGrid(cfg, calmBoundary(), surface, terrain, -1024.0D, -1024.0D);
        restored.restore(snapshot);
        GridColumnSample expected = original.sampleColumn(0.0D, 0.0D);
        GridColumnSample actual = restored.sampleColumn(0.0D, 0.0D);
        assertEquals(expected.temperatureCelsius, actual.temperatureCelsius, 1.0E-12D);
        assertEquals(expected.snowDepthMeters, actual.snowDepthMeters, 1.0E-12D);
        assertEquals(expected.surfaceMoisture01, actual.surfaceMoisture01, 1.0E-12D);
        assertEquals(expected.surfaceAlbedo01, actual.surfaceAlbedo01, 1.0E-12D);
        assertEquals(expected.netRadiationWm2, actual.netRadiationWm2, 1.0E-12D);
        assertEquals(expected.surfaceType, actual.surfaceType);

        original.advance(60.0D, 120.0D, 0.25D, bg, Collections.<GridStormInput>emptyList());
        restored.advance(60.0D, 120.0D, 0.25D, bg, Collections.<GridStormInput>emptyList());
        assertEquals(
            original.sampleColumn(0.0D, 0.0D).snowDepthMeters,
            restored.sampleColumn(0.0D, 0.0D).snowDepthMeters,
            1.0E-12D);
        assertEquals(
            original.sampleColumn(0.0D, 0.0D).temperatureCelsius,
            restored.sampleColumn(0.0D, 0.0D).temperatureCelsius,
            1.0E-12D);

        AtmosphereGrid.Snapshot malformed = original.snapshot();
        malformed.snowDepthMeters[0] = Double.NaN;
        try {
            restored.restore(malformed);
            org.junit.Assert.fail("expected non-finite surface snapshot rejection");
        } catch (IllegalArgumentException expectedException) {
            // expected
        }
    }

    @Test
    public void seasonalDeclinationChangesNoonInsolation() {
        SurfaceConfig surface = surface().latitudeDegrees(45.0D)
            .build();
        final ClimateSample sample = new ClimateSample(20.0D, 0.5D, 0.5D, 64.0D);
        final StandardAtmosphericProfileFactory factory = new StandardAtmosphericProfileFactory();
        GridBackground summer = new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return sample;
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return factory.profileAt(sample, x, z, timeSeconds);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double yearFraction(double timeSeconds) {
                return 0.25D;
            }
        };
        GridBackground winter = new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return sample;
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return factory.profileAt(sample, x, z, timeSeconds);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double yearFraction(double timeSeconds) {
                return 0.75D;
            }
        };
        AtmosphereGrid summerGrid = grid(surface, SurfaceType.LAND, 20.0D, 0.5D);
        AtmosphereGrid winterGrid = grid(surface, SurfaceType.LAND, 20.0D, 0.5D);
        summerGrid.initialize(summer, 0.0D);
        winterGrid.initialize(winter, 0.0D);
        summerGrid.advance(60.0D, 60.0D, 0.25D, summer, Collections.<GridStormInput>emptyList());
        winterGrid.advance(60.0D, 60.0D, 0.25D, winter, Collections.<GridStormInput>emptyList());
        assertTrue(
            "summer noon should have more insolation than winter noon",
            summerGrid.absorbedSolarAt(0.0D, 0.0D) > winterGrid.absorbedSolarAt(0.0D, 0.0D));
    }
}
