package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class TornadoProxyGeometryTest {

    private static final double GROUND_Y = 64.0D;
    private static final double CLOUD_BASE_Y = 136.0D;

    @Test
    public void emptyForNullInvalidNonFiniteAndLowCondensationInputs() {
        SyncedTornado visible = tornado(TornadoStage.MATURE, 0.8F, 60.0F, 70.0F, 1.0F);

        assertTrue(
            TornadoProxyGeometry.boxesFor(null, GROUND_Y, CLOUD_BASE_Y)
                .isEmpty());
        assertTrue(
            TornadoProxyGeometry.boxesFor(visible, Double.NaN, CLOUD_BASE_Y)
                .isEmpty());
        assertTrue(
            TornadoProxyGeometry.boxesFor(visible, Double.POSITIVE_INFINITY, CLOUD_BASE_Y)
                .isEmpty());
        assertTrue(
            TornadoProxyGeometry.boxesFor(visible, GROUND_Y, Double.NaN)
                .isEmpty());
        assertTrue(
            TornadoProxyGeometry.boxesFor(visible, GROUND_Y, Double.NEGATIVE_INFINITY)
                .isEmpty());
        assertTrue(
            "cloud base at ground has no funnel",
            TornadoProxyGeometry.boxesFor(visible, GROUND_Y, GROUND_Y)
                .isEmpty());
        assertTrue(
            "cloud base below ground has no funnel",
            TornadoProxyGeometry.boxesFor(visible, GROUND_Y, 40.0D)
                .isEmpty());
        assertTrue(
            "zero radius is invalid",
            TornadoProxyGeometry.boxesFor(tornado(TornadoStage.MATURE, 0.8F, 0.0F, 70.0F, 1.0F), GROUND_Y, CLOUD_BASE_Y)
                .isEmpty());
        // Radius NaN sanitizes to zero, which reads as invalid.
        assertTrue(
            TornadoProxyGeometry
                .boxesFor(tornado(TornadoStage.MATURE, 0.8F, Float.NaN, 70.0F, 1.0F), GROUND_Y, CLOUD_BASE_Y)
                .isEmpty());
        assertTrue(
            "condensation just below threshold is invisible",
            TornadoProxyGeometry
                .boxesFor(tornado(TornadoStage.MATURE, 0.8F, 60.0F, 70.0F, 0.049F), GROUND_Y, CLOUD_BASE_Y)
                .isEmpty());
        assertFalse(
            "threshold condensation is visible",
            TornadoProxyGeometry
                .boxesFor(tornado(TornadoStage.MATURE, 0.8F, 60.0F, 70.0F, 0.05F), GROUND_Y, CLOUD_BASE_Y)
                .isEmpty());
    }

    @Test
    public void syncedTornadoSanitizesFieldsAndDefaultsEnums() {
        SyncedTornado sanitized = new SyncedTornado(
            11L,
            22L,
            Double.NaN,
            Double.POSITIVE_INFINITY,
            Double.NEGATIVE_INFINITY,
            Double.NaN,
            -5.0D,
            null,
            2.5F,
            5000.0F,
            9999.0F,
            -9000.0F,
            9000.0F,
            Float.NaN,
            900.0F,
            -3.0F,
            null,
            false);

        assertEquals(11L, sanitized.id);
        assertEquals(22L, sanitized.parentStormId);
        assertEquals(0.0D, sanitized.x, 0.0D);
        assertEquals(0.0D, sanitized.z, 0.0D);
        assertEquals(0.0D, sanitized.velocityXMps, 0.0D);
        assertEquals(0.0D, sanitized.velocityZMps, 0.0D);
        assertEquals(0.0D, sanitized.ageSeconds, 0.0D);
        assertEquals(TornadoStage.NASCENT, sanitized.stage);
        assertEquals(1.0F, sanitized.strength01, 0.0F);
        assertEquals(SyncedTornado.MAX_RADIUS_METERS, sanitized.radiusMeters, 0.0F);
        assertEquals(SyncedTornado.MAX_HEIGHT_METERS, sanitized.heightMeters, 0.0F);
        assertEquals(-SyncedTornado.MAX_TILT, sanitized.tiltX, 0.0F);
        assertEquals(SyncedTornado.MAX_TILT, sanitized.tiltZ, 0.0F);
        assertEquals(0.0F, sanitized.condensation01, 0.0F);
        assertEquals(SyncedTornado.MAX_WIND_MPS, sanitized.windMps, 0.0F);
        assertEquals(0.0F, sanitized.peakWindMps, 0.0F);
        assertEquals(TornadoIntensity.EFU, sanitized.efProxy);
        assertFalse(sanitized.simulated);

        SyncedTornado convenience = new SyncedTornado(1L, 2L, 3.0D, 4.0D, TornadoStage.MATURE, 0.7F, 120.0F, 80.0F);
        assertEquals(3.0D, convenience.x, 0.0D);
        assertEquals(0.0D, convenience.ageSeconds, 0.0D);
        assertEquals(1.0F, convenience.condensation01, 0.0F);
        assertTrue(convenience.simulated);
        assertEquals(TornadoIntensity.EFU, convenience.efProxy);
    }

    @Test
    public void condensationScalesVisibleFunnelDepth() {
        SyncedTornado low = tornado(TornadoStage.MATURE, 0.8F, 60.0F, 200.0F, 0.05F);
        SyncedTornado medium = tornado(TornadoStage.MATURE, 0.8F, 60.0F, 200.0F, 0.35F);
        SyncedTornado full = tornado(TornadoStage.MATURE, 0.8F, 60.0F, 200.0F, 1.0F);

        List<CloudProxyGeometry.Box> lowBoxes = TornadoProxyGeometry.boxesFor(low, GROUND_Y, 300.0D);
        List<CloudProxyGeometry.Box> mediumBoxes = TornadoProxyGeometry.boxesFor(medium, GROUND_Y, 300.0D);
        List<CloudProxyGeometry.Box> fullBoxes = TornadoProxyGeometry.boxesFor(full, GROUND_Y, 300.0D);

        assertValid(low, lowBoxes);
        assertValid(medium, mediumBoxes);
        assertValid(full, fullBoxes);
        assertEquals(3, lowBoxes.size());
        assertEquals(3, mediumBoxes.size());
        assertEquals(3, fullBoxes.size());

        double lowExtent = verticalExtent(lowBoxes);
        double mediumExtent = verticalExtent(mediumBoxes);
        double fullExtent = verticalExtent(fullBoxes);
        assertTrue("low condensation only shows a stub: " + lowExtent, lowExtent >= 3.0D && lowExtent <= 12.0D);
        assertTrue("more condensation deepens the funnel", mediumExtent > lowExtent + 1.0D);
        assertTrue("full condensation shows the whole funnel", fullExtent > mediumExtent + 1.0D);
    }

    @Test
    public void buildsThreeOrderedStackedFunnelSegmentsWithExpectedPartsAndAlphas() {
        SyncedTornado tornado = tornado(TornadoStage.MATURE, 0.8F, 80.0F, 70.0F, 1.0F);
        List<CloudProxyGeometry.Box> boxes = TornadoProxyGeometry.boxesFor(tornado, GROUND_Y, CLOUD_BASE_Y);

        assertValid(tornado, boxes);
        CloudProxyGeometry.Box base = findBox(boxes, CloudProxyGeometry.Part.FUNNEL_BASE);
        CloudProxyGeometry.Box mid = findBox(boxes, CloudProxyGeometry.Part.FUNNEL_MID);
        CloudProxyGeometry.Box top = findBox(boxes, CloudProxyGeometry.Part.FUNNEL_TOP);
        assertNotNull(base);
        assertNotNull(mid);
        assertNotNull(top);

        assertEquals(0.22F, base.alpha, 0.0F);
        assertEquals(0.16F, mid.alpha, 0.0F);
        assertEquals(0.12F, top.alpha, 0.0F);
        assertTrue("base is widest", base.sizeX > mid.sizeX);
        assertTrue("mid is wider than top", mid.sizeX > top.sizeX);
        assertTrue("segments stack upward without gaps", mid.y >= base.y + base.sizeY - 0.01D);
        assertTrue("top sits over the middle", top.y >= mid.y + mid.sizeY - 0.01D);
        assertTrue("funnel hangs from near the cloud base", top.y + top.sizeY <= CLOUD_BASE_Y);

        CloudProxyGeometry.Box swirl = findBox(boxes, CloudProxyGeometry.Part.GROUND_SWIRL);
        assertNotNull("fully condensed ground-reaching funnel has a swirl", swirl);
        assertEquals(0.28F, swirl.alpha, 0.0F);
        assertTrue("swirl is wide and low", swirl.sizeX > base.sizeX && swirl.sizeY <= 12.0D);
        assertTrue("swirl sits near the ground", swirl.y >= GROUND_Y + 1.0D && swirl.y <= GROUND_Y + 8.0D);
    }

    @Test
    public void groundSwirlOnlyAppearsForStrongGroundReachingFunnel() {
        // Cloud base only 16 blocks above ground so moderate condensation reaches the surface.
        SyncedTornado strongAndReaching = tornado(TornadoStage.MATURE, 0.9F, 60.0F, 14.0F, 0.95F);
        List<CloudProxyGeometry.Box> strongBoxes = TornadoProxyGeometry.boxesFor(strongAndReaching, GROUND_Y, 80.0D);
        assertValid(strongAndReaching, strongBoxes);
        assertNotNull(
            "well-condensed ground-reaching funnel has a swirl",
            findBox(strongBoxes, CloudProxyGeometry.Part.GROUND_SWIRL));

        SyncedTornado weakCondensation = tornado(TornadoStage.MATURE, 0.9F, 60.0F, 14.0F, 0.30F);
        List<CloudProxyGeometry.Box> weakBoxes = TornadoProxyGeometry.boxesFor(weakCondensation, GROUND_Y, 80.0D);
        assertValid(weakCondensation, weakBoxes);
        assertEquals(
            "funnel that evaporates before the ground has no swirl",
            null,
            findBox(weakBoxes, CloudProxyGeometry.Part.GROUND_SWIRL));

        SyncedTornado shortFunnel = tornado(TornadoStage.MATURE, 0.9F, 60.0F, 10.0F, 1.0F);
        List<CloudProxyGeometry.Box> shortBoxes = TornadoProxyGeometry.boxesFor(shortFunnel, GROUND_Y, CLOUD_BASE_Y);
        assertValid(shortFunnel, shortBoxes);
        assertEquals(
            "funnel that ends high above the ground has no swirl",
            null,
            findBox(shortBoxes, CloudProxyGeometry.Part.GROUND_SWIRL));

        SyncedTornado longFunnel = tornado(TornadoStage.MATURE, 0.9F, 60.0F, 70.0F, 1.0F);
        List<CloudProxyGeometry.Box> longBoxes = TornadoProxyGeometry.boxesFor(longFunnel, GROUND_Y, CLOUD_BASE_Y);
        assertValid(longFunnel, longBoxes);
        assertNotNull(
            "tall funnel reaches the ground and grows a swirl",
            findBox(longBoxes, CloudProxyGeometry.Part.GROUND_SWIRL));
    }

    @Test
    public void tiltShiftsUpperSegmentsMostAndStaysBounded() {
        SyncedTornado upright = tornado(TornadoStage.MATURE, 0.8F, 80.0F, 200.0F, 1.0F, 0.0F, 0.0F);
        SyncedTornado tilted = tornado(TornadoStage.MATURE, 0.8F, 80.0F, 200.0F, 1.0F, 60.0F, -45.0F);

        List<CloudProxyGeometry.Box> uprightBoxes = TornadoProxyGeometry.boxesFor(upright, GROUND_Y, 300.0D);
        List<CloudProxyGeometry.Box> tiltedBoxes = TornadoProxyGeometry.boxesFor(tilted, GROUND_Y, 300.0D);
        assertValid(tilted, tiltedBoxes);

        CloudProxyGeometry.Box uprightTop = findBox(uprightBoxes, CloudProxyGeometry.Part.FUNNEL_TOP);
        CloudProxyGeometry.Box tiltedTop = findBox(tiltedBoxes, CloudProxyGeometry.Part.FUNNEL_TOP);
        CloudProxyGeometry.Box uprightBase = findBox(uprightBoxes, CloudProxyGeometry.Part.FUNNEL_BASE);
        CloudProxyGeometry.Box tiltedBase = findBox(tiltedBoxes, CloudProxyGeometry.Part.FUNNEL_BASE);
        assertNotNull(tiltedTop);
        assertNotNull(tiltedBase);
        assertTrue("tilt shifts the top along +x", tiltedTop.x > uprightTop.x + 1.0D);
        assertTrue("tilt shifts the top along -z", tiltedTop.z < uprightTop.z - 1.0D);
        assertTrue(
            "base shifts much less than the top",
            Math.abs(tiltedBase.x - uprightBase.x) < Math.abs(tiltedTop.x - uprightTop.x) * 0.5D);
        assertTrue("tilt offset is bounded in x", Math.abs(tiltedTop.x - uprightTop.x) <= 100.0D);
        assertTrue("tilt offset is bounded in z", Math.abs(tiltedTop.z - uprightTop.z) <= 100.0D);

        SyncedTornado extreme = tornado(TornadoStage.MATURE, 0.8F, 80.0F, 200.0F, 1.0F, 9000.0F, -9000.0F);
        List<CloudProxyGeometry.Box> extremeBoxes = TornadoProxyGeometry.boxesFor(extreme, GROUND_Y, 300.0D);
        assertValid(extreme, extremeBoxes);
        CloudProxyGeometry.Box extremeTop = findBox(extremeBoxes, CloudProxyGeometry.Part.FUNNEL_TOP);
        assertNotNull(extremeTop);
        assertTrue("extreme tilt clamps in x", Math.abs(extremeTop.x - uprightTop.x) <= 100.0D + 1.0E-9D);
        assertTrue("extreme tilt clamps in z", Math.abs(extremeTop.z - uprightTop.z) <= 100.0D + 1.0E-9D);
    }

    @Test
    public void radiusStrengthHeightAndStageScaleTheFunnel() {
        SyncedTornado narrow = tornado(TornadoStage.MATURE, 0.8F, 40.0F, 100.0F, 1.0F);
        SyncedTornado wide = tornado(TornadoStage.MATURE, 0.8F, 120.0F, 100.0F, 1.0F);
        CloudProxyGeometry.Box narrowBase = findBox(
            TornadoProxyGeometry.boxesFor(narrow, GROUND_Y, CLOUD_BASE_Y),
            CloudProxyGeometry.Part.FUNNEL_BASE);
        CloudProxyGeometry.Box wideBase = findBox(
            TornadoProxyGeometry.boxesFor(wide, GROUND_Y, CLOUD_BASE_Y),
            CloudProxyGeometry.Part.FUNNEL_BASE);
        assertNotNull(narrowBase);
        assertNotNull(wideBase);
        assertTrue("larger radius widens the funnel", wideBase.sizeX > narrowBase.sizeX);

        SyncedTornado weak = tornado(TornadoStage.MATURE, 0.15F, 80.0F, 100.0F, 1.0F);
        SyncedTornado strong = tornado(TornadoStage.MATURE, 0.95F, 80.0F, 100.0F, 1.0F);
        CloudProxyGeometry.Box weakBase = findBox(
            TornadoProxyGeometry.boxesFor(weak, GROUND_Y, CLOUD_BASE_Y),
            CloudProxyGeometry.Part.FUNNEL_BASE);
        CloudProxyGeometry.Box strongBase = findBox(
            TornadoProxyGeometry.boxesFor(strong, GROUND_Y, CLOUD_BASE_Y),
            CloudProxyGeometry.Part.FUNNEL_BASE);
        assertNotNull(weakBase);
        assertNotNull(strongBase);
        assertTrue("stronger tornado widens the funnel", strongBase.sizeX > weakBase.sizeX);

        SyncedTornado shortFunnel = tornado(TornadoStage.MATURE, 0.8F, 80.0F, 40.0F, 1.0F);
        SyncedTornado tallFunnel = tornado(TornadoStage.MATURE, 0.8F, 80.0F, 180.0F, 1.0F);
        double shortExtent = verticalExtent(TornadoProxyGeometry.boxesFor(shortFunnel, GROUND_Y, 300.0D));
        double tallExtent = verticalExtent(TornadoProxyGeometry.boxesFor(tallFunnel, GROUND_Y, 300.0D));
        assertTrue("taller tornado produces a taller funnel", tallExtent > shortExtent + 1.0D);

        SyncedTornado rope = tornado(TornadoStage.ROPE_OUT, 0.8F, 80.0F, 100.0F, 1.0F);
        SyncedTornado mature = tornado(TornadoStage.MATURE, 0.8F, 80.0F, 100.0F, 1.0F);
        CloudProxyGeometry.Box ropeBase = findBox(
            TornadoProxyGeometry.boxesFor(rope, GROUND_Y, CLOUD_BASE_Y),
            CloudProxyGeometry.Part.FUNNEL_BASE);
        CloudProxyGeometry.Box matureBase = findBox(
            TornadoProxyGeometry.boxesFor(mature, GROUND_Y, CLOUD_BASE_Y),
            CloudProxyGeometry.Part.FUNNEL_BASE);
        assertNotNull(ropeBase);
        assertNotNull(matureBase);
        assertTrue("rope-out stage narrows the funnel", ropeBase.sizeX < matureBase.sizeX);
    }

    @Test
    public void extremeInputsNeverProduceMoreThanFourPositiveFiniteBoundedBoxes() {
        TornadoStage[] stages = TornadoStage.values();
        float[] strengths = { 0.0F, 0.5F, 1.0F, Float.NaN };
        float[] radii = { 0.1F, 60.0F, 5000.0F, Float.POSITIVE_INFINITY };
        float[] heights = { 0.0F, 4.0F, 500.0F, Float.NaN };
        float[] condensations = { 0.05F, 0.45F, 1.0F, Float.NaN };
        float[] tilts = { 0.0F, 500.0F, -9000.0F, Float.NaN };
        int index = 0;
        for (TornadoStage stage : stages) {
            for (float strength : strengths) {
                for (float radius : radii) {
                    for (float height : heights) {
                        for (float condensation : condensations) {
                            float tilt = tilts[index++ % tilts.length];
                            SyncedTornado tornado = new SyncedTornado(
                                index,
                                42L,
                                index * 1000.0D,
                                -index * 750.0D,
                                Double.NaN,
                                Double.POSITIVE_INFINITY,
                                -1.0D,
                                stage,
                                strength,
                                radius,
                                height,
                                tilt,
                                -tilt,
                                condensation,
                                Float.NaN,
                                Float.NaN,
                                TornadoIntensity.EFU,
                                true);
                            List<CloudProxyGeometry.Box> boxes = TornadoProxyGeometry
                                .boxesFor(tornado, GROUND_Y, CLOUD_BASE_Y);
                            assertTrue(boxes.size() <= TornadoProxyGeometry.MAX_BOXES);
                            assertTrue(boxes.size() <= 4);
                            assertValid(tornado, boxes);
                            if (boxes.isEmpty()) continue;
                            assertEquals("visible funnel always has three segments", 3, countFunnelSegments(boxes));
                        }
                    }
                }
            }
        }
    }

    @Test
    public void existingCloudProxyGeometryNonSupercellOutputIsUnchanged() {
        SyncedStorm single = new SyncedStorm(
            5L,
            0.0D,
            0.0D,
            60.0D,
            0.5F,
            PrecipitationType.RAIN,
            StormMode.SINGLE_CELL,
            0.0F,
            1.0F,
            0.0F);
        List<CloudProxyGeometry.Box> boxes = CloudProxyGeometry.boxesFor(single, GROUND_Y);
        assertEquals(3, boxes.size());
        assertEquals(CloudProxyGeometry.Part.BASE, boxes.get(0).part);
        assertEquals(CloudProxyGeometry.Part.TOWER, boxes.get(1).part);
        assertEquals(CloudProxyGeometry.Part.TOP, boxes.get(2).part);
        assertEquals(0.18F, boxes.get(0).alpha, 0.0F);
        assertEquals(0.15F, boxes.get(1).alpha, 0.0F);
        assertEquals(0.20F, boxes.get(2).alpha, 0.0F);
        for (CloudProxyGeometry.Box box : boxes) {
            assertTrue(box.sizeX > 0.0D && box.sizeY > 0.0D && box.sizeZ > 0.0D);
        }
        assertNotNull(CloudProxyGeometry.Part.valueOf("FUNNEL_TOP"));
        assertNotNull(CloudProxyGeometry.Part.valueOf("FUNNEL_MID"));
        assertNotNull(CloudProxyGeometry.Part.valueOf("FUNNEL_BASE"));
        assertNotNull(CloudProxyGeometry.Part.valueOf("GROUND_SWIRL"));
    }

    private static SyncedTornado tornado(TornadoStage stage, float strength, float radius, float height,
        float condensation) {
        return tornado(stage, strength, radius, height, condensation, 0.0F, 0.0F);
    }

    private static SyncedTornado tornado(TornadoStage stage, float strength, float radius, float height,
        float condensation, float tiltX, float tiltZ) {
        return new SyncedTornado(
            7L,
            3L,
            0.0D,
            0.0D,
            10.0D,
            -4.0D,
            12.0D,
            stage,
            strength,
            radius,
            height,
            tiltX,
            tiltZ,
            condensation,
            45.0F,
            70.0F,
            TornadoIntensity.EFU,
            true);
    }

    private static CloudProxyGeometry.Box findBox(List<CloudProxyGeometry.Box> boxes, CloudProxyGeometry.Part part) {
        for (CloudProxyGeometry.Box box : boxes) {
            if (box.part == part) return box;
        }
        return null;
    }

    private static int countFunnelSegments(List<CloudProxyGeometry.Box> boxes) {
        int count = 0;
        for (CloudProxyGeometry.Box box : boxes) {
            if (box.part == CloudProxyGeometry.Part.FUNNEL_TOP || box.part == CloudProxyGeometry.Part.FUNNEL_MID
                || box.part == CloudProxyGeometry.Part.FUNNEL_BASE) {
                count++;
            }
        }
        return count;
    }

    private static double verticalExtent(List<CloudProxyGeometry.Box> boxes) {
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (CloudProxyGeometry.Box box : boxes) {
            if (box.part == CloudProxyGeometry.Part.GROUND_SWIRL) continue;
            min = Math.min(min, box.y);
            max = Math.max(max, box.y + box.sizeY);
        }
        return max - min;
    }

    private static void assertValid(SyncedTornado tornado, List<CloudProxyGeometry.Box> boxes) {
        assertTrue("too many boxes: " + boxes.size(), boxes.size() <= TornadoProxyGeometry.MAX_BOXES);
        for (CloudProxyGeometry.Box box : boxes) {
            assertNotNull(box.part);
            assertTrue("non-finite coordinate: " + box, finite(box.x) && finite(box.y) && finite(box.z));
            assertTrue(
                "non-positive or non-finite size: " + box,
                finite(box.sizeX) && finite(box.sizeY)
                    && finite(box.sizeZ)
                    && box.sizeX >= 2.0D
                    && box.sizeY >= 2.0D
                    && box.sizeZ >= 2.0D);
            assertTrue(
                "size exceeds bound: " + box,
                box.sizeX <= 2000.0D && box.sizeY <= 2000.0D && box.sizeZ <= 2000.0D);
            assertTrue("alpha out of range: " + box, box.alpha > 0.0F && box.alpha <= 0.5F);
        }
        if (!boxes.isEmpty()) {
            assertTrue("valid tornado produced no center", finite(tornado.x) && finite(tornado.z));
        }
    }

    private static boolean finite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }
}
