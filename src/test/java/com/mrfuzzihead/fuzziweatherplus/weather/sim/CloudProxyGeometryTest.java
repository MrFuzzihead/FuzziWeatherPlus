package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class CloudProxyGeometryTest {

    private static final double GROUND_Y = 64.0D;

    @Test
    public void singleCellBuildsBaseTowerAndTop() {
        List<CloudProxyGeometry.Box> boxes = CloudProxyGeometry.boxesFor(storm(StormMode.SINGLE_CELL, 0.5F), GROUND_Y);

        assertEquals(3, boxes.size());

        CloudProxyGeometry.Box base = box(boxes, CloudProxyGeometry.Part.BASE);
        CloudProxyGeometry.Box tower = box(boxes, CloudProxyGeometry.Part.TOWER);
        CloudProxyGeometry.Box top = box(boxes, CloudProxyGeometry.Part.TOP);
        assertNotNull(base);
        assertNotNull(tower);
        assertNotNull(top);

        assertEquals(GROUND_Y + 72.0D, base.y, 1.0E-9D);
        assertTrue("tower starts above the base", tower.y > base.y);
        assertTrue("top sits above the tower", top.y >= tower.y);

        for (CloudProxyGeometry.Box box : boxes) {
            assertPositiveSize(box);
            assertTrue("alpha too strong: " + box, box.alpha >= 0.10F && box.alpha <= 0.24F);
        }
        assertNull("calm storm has no anvil", findBox(boxes, CloudProxyGeometry.Part.ANVIL));
    }

    @Test
    public void matureStormGrowsAWideThinAnvil() {
        List<CloudProxyGeometry.Box> boxes = CloudProxyGeometry.boxesFor(storm(StormMode.SINGLE_CELL, 0.9F), GROUND_Y);

        CloudProxyGeometry.Box base = box(boxes, CloudProxyGeometry.Part.BASE);
        CloudProxyGeometry.Box anvil = box(boxes, CloudProxyGeometry.Part.ANVIL);
        assertNotNull(anvil);
        assertPositiveSize(anvil);
        assertTrue("anvil is wide", anvil.sizeX > base.sizeX);
        assertTrue("anvil is thin", anvil.sizeY < base.sizeY);
        assertTrue("anvil sits high", anvil.y > base.y);
        assertTrue(boxes.size() <= CloudProxyGeometry.MAX_BOXES);
    }

    @Test
    public void squallLineIsMuchLongerThanASingleCell() {
        SyncedStorm single = storm(StormMode.SINGLE_CELL, 0.5F);
        SyncedStorm line = storm(StormMode.SQUALL_LINE, 0.5F);

        double singleExtent = extentX(CloudProxyGeometry.boxesFor(single, GROUND_Y));
        List<CloudProxyGeometry.Box> lineBoxes = CloudProxyGeometry.boxesFor(line, GROUND_Y);
        double lineExtent = extentX(lineBoxes);

        assertEquals(4, countPart(lineBoxes, CloudProxyGeometry.Part.LINE));
        assertTrue("squall line spans a row, not a blob", lineExtent >= 1.5D * singleExtent);
        for (CloudProxyGeometry.Box box : lineBoxes) {
            assertPositiveSize(box);
            assertTrue("line cells stay low", box.sizeY <= 25.0D);
        }
    }

    @Test
    public void bowAndMcsUseDistinctLineAndTowerGeometry() {
        SyncedStorm bow = organizedStorm(StormMode.BOW_ECHO, 0.7F, 1.0F);
        SyncedStorm mcs = organizedStorm(StormMode.MCS, 0.7F, 1.0F);
        List<CloudProxyGeometry.Box> bowBoxes = CloudProxyGeometry.boxesFor(bow, GROUND_Y);
        List<CloudProxyGeometry.Box> mcsBoxes = CloudProxyGeometry.boxesFor(mcs, GROUND_Y);

        assertEquals(4, countPart(bowBoxes, CloudProxyGeometry.Part.LINE));
        assertEquals(1, countPart(bowBoxes, CloudProxyGeometry.Part.TOWER));
        assertEquals(5, countPart(mcsBoxes, CloudProxyGeometry.Part.LINE));
        assertEquals(1, countPart(mcsBoxes, CloudProxyGeometry.Part.TOWER));
        assertEquals(1, countPart(mcsBoxes, CloudProxyGeometry.Part.TOP));
        assertTrue("bow has a tower at the apex", findBox(bowBoxes, CloudProxyGeometry.Part.TOWER).z < -1.0D);
        assertTrue("MCS apex is also forwarded", findBox(mcsBoxes, CloudProxyGeometry.Part.TOWER).z < -1.0D);
        assertTrue(bowBoxes.size() <= CloudProxyGeometry.MAX_BOXES);
        assertTrue(mcsBoxes.size() <= CloudProxyGeometry.MAX_BOXES);
    }

    @Test
    public void bowApexPushesTheCloudArcForward() {
        SyncedStorm flat = organizedStorm(StormMode.BOW_ECHO, 0.5F, 0.0F);
        SyncedStorm bowed = organizedStorm(StormMode.BOW_ECHO, 0.5F, 1.0F);
        CloudProxyGeometry.Box flatTower = findBox(
            CloudProxyGeometry.boxesFor(flat, GROUND_Y),
            CloudProxyGeometry.Part.TOWER);
        CloudProxyGeometry.Box bowedTower = findBox(
            CloudProxyGeometry.boxesFor(bowed, GROUND_Y),
            CloudProxyGeometry.Part.TOWER);
        assertNotNull(flatTower);
        assertNotNull(bowedTower);
        assertEquals(0.0D, flatTower.z, 1.0E-9D);
        assertTrue("bow apex moves along the forward axis", bowedTower.z < flatTower.z);
    }

    @Test
    public void multicellBuildsSeveralOffsetBases() {
        List<CloudProxyGeometry.Box> boxes = CloudProxyGeometry.boxesFor(storm(StormMode.MULTICELL, 0.7F), GROUND_Y);

        assertEquals(3, countPart(boxes, CloudProxyGeometry.Part.BASE));
        assertEquals(1, countPart(boxes, CloudProxyGeometry.Part.TOWER));
        assertTrue(boxes.size() > 3);

        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (CloudProxyGeometry.Box box : boxes) {
            if (box.part != CloudProxyGeometry.Part.BASE) continue;
            minX = Math.min(minX, box.x);
            maxX = Math.max(maxX, box.x);
            minZ = Math.min(minZ, box.z);
            maxZ = Math.max(maxZ, box.z);
        }
        assertTrue("bases are offset across the storm", Math.max(maxX - minX, maxZ - minZ) > 0.0D);
    }

    @Test
    public void noModeExceedsTheBoxCap() {
        for (StormMode mode : StormMode.values()) {
            for (float intensity : new float[] { 0.0F, 0.5F, 1.0F }) {
                List<CloudProxyGeometry.Box> boxes = CloudProxyGeometry.boxesFor(storm(mode, intensity), GROUND_Y);
                assertTrue(mode + " produced no boxes", !boxes.isEmpty());
                assertTrue(
                    mode + " at " + intensity + " produced " + boxes.size() + " boxes",
                    boxes.size() <= CloudProxyGeometry.MAX_BOXES);
                for (CloudProxyGeometry.Box box : boxes) {
                    assertPositiveSize(box);
                }
            }
        }
    }

    @Test
    public void eightStormsStayUnderTheProxyCap() {
        int total = 0;
        StormMode[] modes = StormMode.values();
        for (int i = 0; i < 8; i++) {
            SyncedStorm storm = new SyncedStorm(
                i,
                i * 100.0D,
                0.0D,
                60.0D,
                0.8F,
                PrecipitationType.RAIN,
                modes[i % modes.length],
                0.0F,
                3.0F,
                i * 0.3F);
            List<CloudProxyGeometry.Box> boxes = CloudProxyGeometry.boxesFor(storm, GROUND_Y);
            total += boxes.size();
            assertTrue(boxes.size() <= CloudProxyGeometry.MAX_BOXES);
        }
        assertTrue("eight storms should stay cheap", total <= 8 * CloudProxyGeometry.MAX_BOXES);
    }

    @Test
    public void supercellDelegatesToSupercellProxyGeometry() {
        assertEquals(12, CloudProxyGeometry.MAX_BOXES);
        SyncedStorm storm = storm(StormMode.SUPERCELL, 0.8F);
        List<CloudProxyGeometry.Box> viaCloud = CloudProxyGeometry.boxesFor(storm, GROUND_Y);
        List<CloudProxyGeometry.Box> direct = SupercellProxyGeometry.boxesFor(storm, GROUND_Y);
        assertEquals(direct.size(), viaCloud.size());
        assertTrue(!direct.isEmpty());
        for (int i = 0; i < direct.size(); i++) {
            CloudProxyGeometry.Box expected = direct.get(i);
            CloudProxyGeometry.Box actual = viaCloud.get(i);
            assertEquals(expected.part, actual.part);
            assertEquals(expected.x, actual.x, 0.0D);
            assertEquals(expected.y, actual.y, 0.0D);
            assertEquals(expected.z, actual.z, 0.0D);
            assertEquals(expected.sizeX, actual.sizeX, 0.0D);
            assertEquals(expected.sizeY, actual.sizeY, 0.0D);
            assertEquals(expected.sizeZ, actual.sizeZ, 0.0D);
            assertEquals(expected.alpha, actual.alpha, 0.0F);
        }
        assertTrue(viaCloud.size() <= CloudProxyGeometry.MAX_BOXES);
        assertNotNull(CloudProxyGeometry.Part.valueOf("MESOCYCLONE"));
        assertNotNull(CloudProxyGeometry.Part.valueOf("WALL_CLOUD"));
        assertNotNull(CloudProxyGeometry.Part.valueOf("HOOK"));
        assertNotNull(CloudProxyGeometry.Part.valueOf("RFD_NOTCH"));
        assertNotNull(CloudProxyGeometry.Part.valueOf("OVERSHOOT"));
    }

    @Test
    public void invalidInputsProduceAnEmptyList() {
        SyncedStorm ok = storm(StormMode.SINGLE_CELL, 0.5F);

        assertEmpty(null, GROUND_Y);
        assertEmpty(syncedStorm(0.0D, 0.5F), GROUND_Y);
        assertEmpty(syncedStorm(-12.0D, 0.5F), GROUND_Y);
        assertEmpty(syncedStorm(Double.NaN, 0.5F), GROUND_Y);
        assertEmpty(syncedStorm(Double.POSITIVE_INFINITY, 0.5F), GROUND_Y);
        assertEmpty(ok, Double.NaN);
        assertEmpty(ok, Double.POSITIVE_INFINITY);
        assertEmpty(new SyncedStorm(1L, 0.0D, 0.0D, 60.0D, Float.NaN), GROUND_Y);
        assertEmpty(new SyncedStorm(1L, Double.NaN, 0.0D, 60.0D, 0.5F), GROUND_Y);
    }

    private static void assertEmpty(SyncedStorm storm, double groundY) {
        assertTrue(
            "expected no boxes for " + storm,
            CloudProxyGeometry.boxesFor(storm, groundY)
                .isEmpty());
    }

    private static SyncedStorm storm(StormMode mode, float intensity) {
        float elongation = mode == StormMode.SQUALL_LINE ? 2.6F : 1.0F;
        return new SyncedStorm(1L, 0.0D, 0.0D, 60.0D, intensity, PrecipitationType.RAIN, mode, 0.0F, elongation, 0.0F);
    }

    private static SyncedStorm organizedStorm(StormMode mode, float intensity, float bowApex) {
        return new SyncedStorm(
            1L,
            0.0D,
            0.0D,
            100.0D,
            intensity,
            PrecipitationType.RAIN,
            mode,
            0.0F,
            2.6F,
            0.0F,
            LifecycleStage.MATURE,
            0.0D,
            0.0D,
            0.0D,
            0.0F,
            true,
            0.8F,
            bowApex,
            0.3F,
            0.0D,
            0.0D);
    }

    private static SyncedStorm syncedStorm(double radius, float intensity) {
        return new SyncedStorm(2L, 0.0D, 0.0D, radius, intensity);
    }

    private static CloudProxyGeometry.Box box(List<CloudProxyGeometry.Box> boxes, CloudProxyGeometry.Part part) {
        return findBox(boxes, part);
    }

    private static CloudProxyGeometry.Box findBox(List<CloudProxyGeometry.Box> boxes, CloudProxyGeometry.Part part) {
        for (CloudProxyGeometry.Box box : boxes) {
            if (box.part == part) return box;
        }
        return null;
    }

    private static int countPart(List<CloudProxyGeometry.Box> boxes, CloudProxyGeometry.Part part) {
        int count = 0;
        for (CloudProxyGeometry.Box box : boxes) {
            if (box.part == part) count++;
        }
        return count;
    }

    private static double extentX(List<CloudProxyGeometry.Box> boxes) {
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (CloudProxyGeometry.Box box : boxes) {
            min = Math.min(min, box.x - box.sizeX * 0.5D);
            max = Math.max(max, box.x + box.sizeX * 0.5D);
        }
        return max - min;
    }

    private static void assertPositiveSize(CloudProxyGeometry.Box box) {
        assertTrue("non-positive size: " + box, box.sizeX > 0.0D && box.sizeY > 0.0D && box.sizeZ > 0.0D);
    }
}
