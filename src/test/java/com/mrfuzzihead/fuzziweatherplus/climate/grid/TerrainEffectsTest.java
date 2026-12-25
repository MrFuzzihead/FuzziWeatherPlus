package com.mrfuzzihead.fuzziweatherplus.climate.grid;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.climate.AtmosphericProfile;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateSample;
import com.mrfuzzihead.fuzziweatherplus.climate.StandardAtmosphericProfileFactory;

public class TerrainEffectsTest {

    private static AtmosphereGridConfig gridConfig() {
        return AtmosphereGridConfig.builder()
            .enabled(true)
            .widthCells(16)
            .heightCells(16)
            .cellSizeMeters(128.0D)
            .updateIntervalSeconds(5.0D)
            .diffusionM2PerSec(0.0D)
            .thermalWindCoupling(0.0D)
            .frontogenesisGain(0.0D)
            .jetVerticalMps(4.0D)
            .stormCoolingCPerSec(0.0D)
            .stormDowndraftMps(0.0D)
            .build();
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

    private static GridBackground background(final double windX) {
        return background(windX, 0.0D);
    }

    private static GridBackground background(final double windX, final double windZ) {
        final ClimateSample sample = new ClimateSample(15.0D, 0.5D, 0.7D, 64.0D, 0.0D, 1013.25D, windX, windZ);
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
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        };
    }

    private static GridSurfaceProvider rampProvider() {
        return new GridSurfaceProvider() {

            @Override
            public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
                ClimateSample backgroundSample) {
                double elevation = Math.max(0.0D, Math.min(1000.0D, (x + 1024.0D) * 1000.0D / 2048.0D));
                return new GridSurfaceProperties(elevation, SurfaceType.LAND, 0.1D);
            }
        };
    }

    private static GridSurfaceProvider ridgeProvider() {
        return new GridSurfaceProvider() {

            @Override
            public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
                ClimateSample backgroundSample) {
                double elevation = 1000.0D * Math.max(0.0D, 1.0D - Math.abs(x) / 1024.0D);
                return new GridSurfaceProperties(elevation, SurfaceType.LAND, 0.1D);
            }
        };
    }

    private static GridSurfaceProvider flatProvider() {
        return new GridSurfaceProvider() {

            @Override
            public GridSurfaceProperties propertiesAt(double x, double z, double timeSeconds,
                ClimateSample backgroundSample) {
                return new GridSurfaceProperties(64.0D, SurfaceType.LAND, 0.1D);
            }
        };
    }

    @Test
    public void terrainElevationAppliesLapseTemperatureAndPressureBehavior() {
        TerrainConfig terrain = TerrainConfig.defaults();
        TerrainConfig enabledTerrain = TerrainConfig.builder()
            .enabled(true)
            .elevationLapseKPerMeter(0.0065D)
            .build();
        AtmosphereGridConfig gridConfig = gridConfig();
        AtmosphereGrid low = new AtmosphereGrid(
            gridConfig,
            calmBoundary(),
            SurfaceConfig.defaults(),
            enabledTerrain,
            -1024.0D,
            -1024.0D);
        low.initialize(new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return new ClimateSample(20.0D, 0.5D, 0.5D, 64.0D);
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return new StandardAtmosphericProfileFactory().profileAt(surfaceSample(x, z, timeSeconds), x, z, 0.0D);
            }

            @Override
            public GridSurfaceProperties surfacePropertiesAt(double x, double z, double timeSeconds) {
                return new GridSurfaceProperties(x > 0.0D ? 1000.0D : 0.0D, SurfaceType.LAND, 0.0D);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        }, 0.0D);
        GridColumnSample lowSample = low.sampleColumn(-512.0D, 0.0D);
        GridColumnSample highSample = low.sampleColumn(512.0D, 0.0D);
        assertTrue(
            "high terrain should be higher elevation",
            highSample.elevationMeters > lowSample.elevationMeters + 500.0D);
        assertTrue(
            "high terrain should be colder",
            highSample.temperatureCelsius < lowSample.temperatureCelsius - 1.0D);
        assertTrue("high terrain should have lower pressure", highSample.pressureHpa < lowSample.pressureHpa);
        assertTrue("terrain diagnostics report enabled", low.diagnostics().terrainEnabled);
        assertTrue("terrain slope should be positive", low.slopeAt(0.0D, 0.0D) > 0.0D);
        assertEquals(0.0D, terrain.orographicLiftGain - 1.0D, 0.0D);
    }

    @Test
    public void ridgeProducesOrographicLiftRainShadowBlockingAndCloudPrecipitationResponse() {
        TerrainConfig terrain = TerrainConfig.builder()
            .enabled(true)
            .orographicLiftGain(1.0D)
            .orographicCloudGain(1.5D)
            .rainShadowDryingGain(1.0D)
            .blockingStrength(0.8D)
            .terrainSteeringWeight(0.5D)
            .build();
        AtmosphereGridConfig gridConfig = gridConfig();
        GridBackground ridgeBg = background(10.0D);
        GridBackground flatBg = background(10.0D);
        AtmosphereGrid ridge = new AtmosphereGrid(
            gridConfig,
            calmBoundary(),
            SurfaceConfig.defaults(),
            terrain,
            -1024.0D,
            -1024.0D);
        AtmosphereGrid flat = new AtmosphereGrid(
            gridConfig,
            calmBoundary(),
            SurfaceConfig.defaults(),
            terrain,
            -1024.0D,
            -1024.0D);
        ridge.initialize(new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return ridgeBg.surfaceSample(x, z, timeSeconds);
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return ridgeBg.profileAt(x, z, timeSeconds);
            }

            @Override
            public GridSurfaceProperties surfacePropertiesAt(double x, double z, double timeSeconds) {
                return ridgeProvider().propertiesAt(x, z, timeSeconds, null);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        }, 0.0D);
        flat.initialize(new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return flatBg.surfaceSample(x, z, timeSeconds);
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return flatBg.profileAt(x, z, timeSeconds);
            }

            @Override
            public GridSurfaceProperties surfacePropertiesAt(double x, double z, double timeSeconds) {
                return flatProvider().propertiesAt(x, z, timeSeconds, null);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        }, 0.0D);

        double upslopeX = -512.0D;
        double leeX = 512.0D;
        double upwindTemp = ridge.surfaceTemperatureCelsius(upslopeX, 0.0D);
        assertTrue(Double.isFinite(upwindTemp));
        for (int step = 0; step < 8; step++) {
            ridge.advance(5.0D, 5.0D * (step + 1), 0.25D, ridgeBg, Collections.<GridStormInput>emptyList());
            flat.advance(5.0D, 5.0D * (step + 1), 0.25D, flatBg, Collections.<GridStormInput>emptyList());
        }
        GridColumnSample upslope = ridge.sampleColumn(upslopeX, 0.0D);
        GridColumnSample lee = ridge.sampleColumn(leeX, 0.0D);
        GridDiagnostics ridgeDiag = ridge.diagnostics();
        assertTrue("upslope should have orographic lift", upslope.orographicLift01 > 0.0D);
        assertTrue("lee side should have rain shadow", lee.rainShadow01 > 0.0D);
        assertTrue(
            "ridge terrain should produce front/lift: maxOrographic=" + ridgeDiag.maxOrographicLift01
                + " maxRain="
                + ridgeDiag.maxRainShadow01
                + " maxBlock="
                + ridgeDiag.maxTerrainBlocking01
                + " upslope="
                + upslope.orographicLift01
                + " lee="
                + lee.rainShadow01,
            ridgeDiag.maxOrographicLift01 > 0.1D);
        assertTrue("ridge terrain should produce rain shadow", ridgeDiag.maxRainShadow01 > 0.1D);
        assertTrue("steep ridge should produce terrain blocking", ridgeDiag.maxTerrainBlocking01 > 0.1D);
        assertTrue("upslope lift should exceed lee lift", upslope.frontLift01 > lee.frontLift01);
        assertTrue("terrain should dry the lee side", ridgeDiag.meanHumidity < flat.diagnostics().meanHumidity);
        assertTrue(
            "ridge should increase cloud relative to flat terrain",
            ridgeDiag.maxCloud01 > flat.diagnostics().maxCloud01);
        assertTrue(
            "ridge should increase precipitation proxy relative to flat terrain",
            ridgeDiag.maxPrecipitationProxy01 > flat.diagnostics().maxPrecipitationProxy01);
        assertTrue(
            "blocking should reduce upslope low-level wind relative to flat terrain",
            Math.abs(ridge.surfaceWindXMps(upslopeX, 0.0D)) < Math.abs(flat.surfaceWindXMps(upslopeX, 0.0D)) - 0.1D);
    }

    @Test
    public void alongContourWindIsPreservedWithoutRepeatedSteeringGrowth() {
        TerrainConfig terrain = TerrainConfig.builder()
            .enabled(true)
            .blockingStrength(0.8D)
            .terrainSteeringWeight(0.8D)
            .build();
        GridBackground contourBg = background(0.0D, 10.0D);
        AtmosphereGrid grid = new AtmosphereGrid(
            gridConfig(),
            calmBoundary(),
            SurfaceConfig.defaults(),
            terrain,
            -1024.0D,
            -1024.0D);
        grid.initialize(new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return contourBg.surfaceSample(x, z, timeSeconds);
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return contourBg.profileAt(x, z, timeSeconds);
            }

            @Override
            public GridSurfaceProperties surfacePropertiesAt(double x, double z, double timeSeconds) {
                return ridgeProvider().propertiesAt(x, z, timeSeconds, null);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        }, 0.0D);
        for (int step = 0; step < 20; step++) {
            grid.advance(5.0D, 5.0D * (step + 1), 0.25D, contourBg, Collections.<GridStormInput>emptyList());
        }
        double contourWindZ = grid.surfaceWindZMps(-512.0D, 0.0D);
        assertEquals("along-contour wind must not grow under steering", 10.0D, contourWindZ, 0.5D);
        assertEquals("no cross-contour wind should be invented", 0.0D, grid.surfaceWindXMps(-512.0D, 0.0D), 0.5D);
        assertTrue(grid.terrainBlockingAt(-512.0D, 0.0D) > 0.0D);
    }

    @Test
    public void diagonalTerrainSteeringNeverIncreasesTotalWindSpeed() {
        TerrainConfig terrain = TerrainConfig.builder()
            .enabled(true)
            .blockingStrength(0.8D)
            .terrainSteeringWeight(1.0D)
            .build();
        GridBackground diagonalBg = background(10.0D, 10.0D);
        AtmosphereGrid grid = new AtmosphereGrid(
            gridConfig(),
            calmBoundary(),
            SurfaceConfig.defaults(),
            terrain,
            -1024.0D,
            -1024.0D);
        grid.initialize(new GridBackground() {

            @Override
            public ClimateSample surfaceSample(double x, double z, double timeSeconds) {
                return diagonalBg.surfaceSample(x, z, timeSeconds);
            }

            @Override
            public AtmosphericProfile profileAt(double x, double z, double timeSeconds) {
                return diagonalBg.profileAt(x, z, timeSeconds);
            }

            @Override
            public GridSurfaceProperties surfacePropertiesAt(double x, double z, double timeSeconds) {
                return ridgeProvider().propertiesAt(x, z, timeSeconds, null);
            }

            @Override
            public double pressurePerturbTargetHpa(double x, double z, double timeSeconds) {
                return 0.0D;
            }

            @Override
            public double jetStreak01(double x, double z, double timeSeconds) {
                return 0.0D;
            }
        }, 0.0D);
        double initialSpeed = 10.0D * Math.sqrt(2.0D);
        for (int step = 0; step < 20; step++) {
            grid.advance(5.0D, 5.0D * (step + 1), 0.25D, diagonalBg, Collections.<GridStormInput>emptyList());
            double speed = Math.hypot(grid.surfaceWindXMps(-512.0D, 0.0D), grid.surfaceWindZMps(-512.0D, 0.0D));
            assertTrue(
                "terrain steering must never grow wind speed: " + speed + " > " + initialSpeed,
                speed <= initialSpeed + 0.2D);
        }
        double finalSpeed = Math.hypot(grid.surfaceWindXMps(-512.0D, 0.0D), grid.surfaceWindZMps(-512.0D, 0.0D));
        assertTrue("final speed stays bounded", finalSpeed <= initialSpeed + 0.2D);
        assertTrue(
            "steering should rotate diagonal flow toward the terrain contour",
            grid.surfaceWindXMps(-512.0D, 0.0D) < 5.0D && grid.surfaceWindZMps(-512.0D, 0.0D) > 12.0D);
    }

    @Test
    public void flatTerrainHasNoTerrainLiftShadowOrBlocking() {
        TerrainConfig terrain = TerrainConfig.builder()
            .enabled(true)
            .build();
        AtmosphereGrid grid = new AtmosphereGrid(
            gridConfig(),
            calmBoundary(),
            SurfaceConfig.defaults(),
            terrain,
            -1024.0D,
            -1024.0D);
        GridBackground bg = background(10.0D);
        grid.initialize(bg, 0.0D);
        grid.advance(5.0D, 5.0D, 0.25D, bg, Collections.<GridStormInput>emptyList());
        assertEquals(0.0D, grid.orographicLiftAt(0.0D, 0.0D), 1.0E-9D);
        assertEquals(0.0D, grid.rainShadowAt(0.0D, 0.0D), 1.0E-9D);
        assertEquals(0.0D, grid.terrainBlockingAt(0.0D, 0.0D), 1.0E-9D);
        assertEquals(0.0D, grid.slopeAt(0.0D, 0.0D), 1.0E-9D);
        assertTrue(grid.diagnostics().maxOrographicLift01 == 0.0D);
    }
}
