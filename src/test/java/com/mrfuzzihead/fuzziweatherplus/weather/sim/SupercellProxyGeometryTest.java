package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

public class SupercellProxyGeometryTest {

    private static final double GROUND_Y = 64.0D;

    @Test
    public void zeroScalarsKeepALegacyLikeSupercellSilhouette() {
        SyncedStorm storm = supercellStorm(60.0D, 0.8F, 0.0F);
        List<CloudProxyGeometry.Box> boxes = SupercellProxyGeometry.boxesFor(storm, GROUND_Y);

        assertTrue("zero-scalar supercell still builds boxes", !boxes.isEmpty());
        assertEquals(1, countPart(boxes, CloudProxyGeometry.Part.BASE));
        assertEquals("lower and upper tower", 2, countPart(boxes, CloudProxyGeometry.Part.TOWER));
        assertEquals(1, countPart(boxes, CloudProxyGeometry.Part.TOP));
        assertEquals("mature storm keeps its anvil", 1, countPart(boxes, CloudProxyGeometry.Part.ANVIL));
        assertEquals(0, countPart(boxes, CloudProxyGeometry.Part.MESOCYCLONE));
        assertEquals(0, countPart(boxes, CloudProxyGeometry.Part.WALL_CLOUD));
        assertEquals(0, countPart(boxes, CloudProxyGeometry.Part.HOOK));
        assertEquals(0, countPart(boxes, CloudProxyGeometry.Part.RFD_NOTCH));
        assertEquals(0, countPart(boxes, CloudProxyGeometry.Part.OVERSHOOT));
        assertValid(storm, boxes);

        CloudProxyGeometry.Box base = findBox(boxes, CloudProxyGeometry.Part.BASE);
        assertEquals(GROUND_Y + 72.0D, base.y, 1.0E-9D);

        List<CloudProxyGeometry.Box> calm = SupercellProxyGeometry
            .boxesFor(supercellStorm(60.0D, 0.5F, 0.0F), GROUND_Y);
        assertEquals("calm supercell has no anvil", 0, countPart(calm, CloudProxyGeometry.Part.ANVIL));
        assertEquals(4, calm.size());
    }

    @Test
    public void rotationAddsAndSizesTheMesocycloneCore() {
        SyncedStorm calm = supercellStorm(200.0D, 0.7F, 0.0F);
        assertNull(
            "no rotation means no mesocyclone core",
            findBox(SupercellProxyGeometry.boxesFor(calm, GROUND_Y), CloudProxyGeometry.Part.MESOCYCLONE));

        SyncedStorm narrowCore = with(
            supercellStorm(200.0D, 0.7F, 0.0F),
            "updraftRotation01",
            0.8F,
            "mesocycloneRadiusMeters",
            120.0F);
        List<CloudProxyGeometry.Box> narrowBoxes = SupercellProxyGeometry.boxesFor(narrowCore, GROUND_Y);
        CloudProxyGeometry.Box narrow = findBox(narrowBoxes, CloudProxyGeometry.Part.MESOCYCLONE);
        assertNotNull("rotating supercell grows a mesocyclone core", narrow);
        assertValid(narrowCore, narrowBoxes);

        SyncedStorm wideCore = with(
            supercellStorm(200.0D, 0.7F, 0.0F),
            "updraftRotation01",
            0.8F,
            "mesocycloneRadiusMeters",
            420.0F);
        CloudProxyGeometry.Box wide = findBox(
            SupercellProxyGeometry.boxesFor(wideCore, GROUND_Y),
            CloudProxyGeometry.Part.MESOCYCLONE);
        assertNotNull(wide);
        assertTrue("a larger synced mesocyclone radius widens the core: " + wide, wide.sizeX > narrow.sizeX);

        CloudProxyGeometry.Box base = findBox(narrowBoxes, CloudProxyGeometry.Part.BASE);
        assertTrue("core column sits inside the base footprint", narrow.sizeX < base.sizeX);
        assertTrue("core column starts inside the cloud", narrow.y >= base.y);
        assertTrue("core column is a column", narrow.sizeY > narrow.sizeX * 0.1D);
    }

    @Test
    public void tiltShiftsUpperTowerCapAnvilAndOvershoot() {
        SyncedStorm upright = matureSupercell(100.0D);
        SyncedStorm tilted = with(matureSupercell(100.0D), "tiltX", 60.0F, "tiltZ", -45.0F);

        CloudProxyGeometry.Box uprightUpper = upperTower(SupercellProxyGeometry.boxesFor(upright, GROUND_Y));
        List<CloudProxyGeometry.Box> tiltedBoxes = SupercellProxyGeometry.boxesFor(tilted, GROUND_Y);
        CloudProxyGeometry.Box tiltedUpper = upperTower(tiltedBoxes);
        assertNotNull(uprightUpper);
        assertNotNull(tiltedUpper);
        assertTrue("tilt pushes the upper tower along +x", tiltedUpper.x > uprightUpper.x + 1.0D);
        assertTrue("tilt pushes the upper tower along -z", tiltedUpper.z < uprightUpper.z - 1.0D);

        CloudProxyGeometry.Box uprightAnvil = findBox(
            SupercellProxyGeometry.boxesFor(upright, GROUND_Y),
            CloudProxyGeometry.Part.ANVIL);
        CloudProxyGeometry.Box tiltedAnvil = findBox(tiltedBoxes, CloudProxyGeometry.Part.ANVIL);
        assertNotNull(tiltedAnvil);
        assertTrue("anvil follows the tilted updraft", tiltedAnvil.x > uprightAnvil.x);
        assertTrue(tiltedAnvil.z < uprightAnvil.z);

        CloudProxyGeometry.Box tiltedOvershoot = findBox(
            SupercellProxyGeometry.boxesFor(
                with(matureSupercell(100.0D), "tiltX", 60.0F, "tiltZ", -45.0F, "overshootingTop01", 0.8F),
                GROUND_Y),
            CloudProxyGeometry.Part.OVERSHOOT);
        assertNotNull(tiltedOvershoot);
        assertTrue("cap and overshoot ride on the shifted upper tower", tiltedOvershoot.x > upright.x + 1.0D);
        assertValid(tilted, tiltedBoxes);

        // Absurd tilt values still stay bounded near the storm center.
        SyncedStorm deranged = with(matureSupercell(100.0D), "tiltX", 9000.0F, "tiltZ", -9000.0F);
        List<CloudProxyGeometry.Box> derangedBoxes = SupercellProxyGeometry.boxesFor(deranged, GROUND_Y);
        assertValid(deranged, derangedBoxes);
        assertTrue("tilt stays bounded", Math.abs(upperTower(derangedBoxes).x - 0.0D) <= 1.6D * 100.0D);
    }

    @Test
    public void hookEchoAddsFlankBoxesAlongTheStormOrientation() {
        SyncedStorm faint = with(supercellStorm(80.0D, 0.6F, 0.0F), "hookEcho01", 0.20F);
        List<CloudProxyGeometry.Box> faintBoxes = SupercellProxyGeometry.boxesFor(faint, GROUND_Y);
        assertEquals("a weak hook adds one flank box", 1, countPart(faintBoxes, CloudProxyGeometry.Part.HOOK));

        SyncedStorm strong = with(supercellStorm(80.0D, 0.6F, 0.0F), "hookEcho01", 0.85F);
        List<CloudProxyGeometry.Box> strongBoxes = SupercellProxyGeometry.boxesFor(strong, GROUND_Y);
        List<CloudProxyGeometry.Box> hookBoxes = boxesOf(strongBoxes, CloudProxyGeometry.Part.HOOK);
        assertEquals("a strong hook curls into two flank boxes", 2, hookBoxes.size());
        CloudProxyGeometry.Box base = findBox(strongBoxes, CloudProxyGeometry.Part.BASE);
        for (CloudProxyGeometry.Box hook : hookBoxes) {
            assertTrue("hook box is small: " + hook, hook.sizeX < base.sizeX && hook.sizeZ < base.sizeZ);
            assertTrue("hook box hangs at the cloud base", hook.y >= base.y - 1.0E-9D);
            assertValid(strong, strongBoxes);
        }

        CloudProxyGeometry.Box eastHook = findBox(faintBoxes, CloudProxyGeometry.Part.HOOK);
        assertTrue("orientation 0 puts the inflow flank on +z", eastHook.z > 1.0D);
        SyncedStorm turned = with(supercellStorm(80.0D, 0.6F, (float) (Math.PI * 0.5D)), "hookEcho01", 0.20F);
        CloudProxyGeometry.Box northHook = findBox(
            SupercellProxyGeometry.boxesFor(turned, GROUND_Y),
            CloudProxyGeometry.Part.HOOK);
        assertTrue("rotating the storm turns the hook flank onto -x", northHook.x < -1.0D);
        assertTrue("turned hook stays near the storm axis", Math.abs(northHook.z) < 1.0E-3D);

        SyncedStorm leftMover = with(
            supercellStorm(80.0D, 0.6F, 0.0F),
            "hookEcho01",
            0.20F,
            "moverHand",
            MoverHand.LEFT);
        CloudProxyGeometry.Box leftHook = findBox(
            SupercellProxyGeometry.boxesFor(leftMover, GROUND_Y),
            CloudProxyGeometry.Part.HOOK);
        assertTrue("a left mover mirrors the hook to the opposite flank", leftHook.z < -1.0D);
    }

    @Test
    public void rfdNotchAddsADarkRearFlankBox() {
        SyncedStorm noNotch = with(supercellStorm(80.0D, 0.6F, 0.0F), "outflow01", 1.0F);
        assertNull(
            "outflow alone does not paint an RFD notch",
            findBox(SupercellProxyGeometry.boxesFor(noNotch, GROUND_Y), CloudProxyGeometry.Part.RFD_NOTCH));

        SyncedStorm rearFlank = with(supercellStorm(80.0D, 0.6F, 0.0F), "rfdNotch01", 0.8F, "outflow01", 0.7F);
        List<CloudProxyGeometry.Box> boxes = SupercellProxyGeometry.boxesFor(rearFlank, GROUND_Y);
        CloudProxyGeometry.Box notch = findBox(boxes, CloudProxyGeometry.Part.RFD_NOTCH);
        assertNotNull("strong RFD notch appears", notch);
        assertTrue("rear-flank box sits behind the storm at orientation 0", notch.x < -1.0D);
        assertEquals("only one notch box", 1, countPart(boxes, CloudProxyGeometry.Part.RFD_NOTCH));
        assertValid(rearFlank, boxes);
    }

    @Test
    public void wallCloudAddsALowNarrowBoxAboveTheGround() {
        SyncedStorm none = supercellStorm(80.0D, 0.6F, 0.0F);
        assertNull(findBox(SupercellProxyGeometry.boxesFor(none, GROUND_Y), CloudProxyGeometry.Part.WALL_CLOUD));

        SyncedStorm weak = with(supercellStorm(80.0D, 0.6F, 0.0F), "wallCloud01", 0.3F, "inflow01", 0.4F);
        List<CloudProxyGeometry.Box> weakBoxes = SupercellProxyGeometry.boxesFor(weak, GROUND_Y);
        CloudProxyGeometry.Box weakWall = findBox(weakBoxes, CloudProxyGeometry.Part.WALL_CLOUD);
        CloudProxyGeometry.Box base = findBox(weakBoxes, CloudProxyGeometry.Part.BASE);
        assertNotNull(weakWall);
        assertTrue("wall cloud hangs low but off the ground", weakWall.y >= GROUND_Y + 8.0D);
        assertTrue("wall cloud hangs under the base", weakWall.y < base.y);
        assertTrue("wall cloud is narrower than the base", weakWall.sizeX < base.sizeX);
        assertValid(weak, weakBoxes);

        SyncedStorm strong = with(supercellStorm(80.0D, 0.6F, 0.0F), "wallCloud01", 1.0F, "inflow01", 1.0F);
        CloudProxyGeometry.Box strongWall = findBox(
            SupercellProxyGeometry.boxesFor(strong, GROUND_Y),
            CloudProxyGeometry.Part.WALL_CLOUD);
        assertNotNull(strongWall);
        assertTrue("stronger wall cloud lowers toward the ground", strongWall.y < weakWall.y);
        assertTrue("stronger wall cloud widens", strongWall.sizeX > weakWall.sizeX);
        assertTrue(strongWall.y >= GROUND_Y + 8.0D);

        // High terrain pushes the base up, but the wall cloud still clears the ground.
        CloudProxyGeometry.Box highWall = findBox(
            SupercellProxyGeometry.boxesFor(strong, 300.0D),
            CloudProxyGeometry.Part.WALL_CLOUD);
        assertNotNull(highWall);
        assertTrue("wall cloud stays above high ground", highWall.y >= 300.0D + 8.0D);
    }

    @Test
    public void overshootingTopPunchesAboveTheAnvil() {
        SyncedStorm belowThreshold = with(supercellStorm(80.0D, 0.9F, 0.0F), "overshootingTop01", 0.10F);
        assertNull(
            "weak overshoot scalar stays inside the anvil",
            findBox(SupercellProxyGeometry.boxesFor(belowThreshold, GROUND_Y), CloudProxyGeometry.Part.OVERSHOOT));

        SyncedStorm vigorous = with(supercellStorm(80.0D, 0.9F, 0.0F), "overshootingTop01", 0.8F);
        List<CloudProxyGeometry.Box> boxes = SupercellProxyGeometry.boxesFor(vigorous, GROUND_Y);
        CloudProxyGeometry.Box anvil = findBox(boxes, CloudProxyGeometry.Part.ANVIL);
        CloudProxyGeometry.Box overshoot = findBox(boxes, CloudProxyGeometry.Part.OVERSHOOT);
        assertNotNull(anvil);
        assertNotNull(overshoot);
        assertTrue("overshoot starts above the anvil", overshoot.y >= anvil.y + anvil.sizeY);
        assertTrue("overshoot raises the cloud top", overshoot.y + overshoot.sizeY > anvil.y + anvil.sizeY + 100.0D);
        assertTrue("overshoot height stays sensible: " + overshoot.sizeY, overshoot.sizeY >= 250.0D);
        assertTrue("overshoot height is clamped: " + overshoot.sizeY, overshoot.sizeY <= 1200.0D);
        assertTrue("overshoot is narrower than the anvil", overshoot.sizeX < anvil.sizeX);
        assertValid(vigorous, boxes);
    }

    @Test
    public void everyMorphologyCombinationStaysWithinBudgetAndBounds() {
        float[] scalars = { 0.0F, 0.5F, 1.0F };
        double[] radii = { 5.0D, 60.0D, 200.0D, 1000.0D };
        float[] intensities = { 0.0F, 0.5F, 1.0F };
        for (double radius : radii) {
            for (float intensity : intensities) {
                for (float scalar : scalars) {
                    SyncedStorm storm = with(
                        supercellStorm(radius, intensity, scalar * 1.3F),
                        "updraftRotation01",
                        scalar,
                        "mesocycloneRadiusMeters",
                        80.0F + 520.0F * scalar,
                        "tiltX",
                        300.0F * scalar,
                        "tiltZ",
                        -240.0F * scalar,
                        "occlusion01",
                        scalar,
                        "rfdNotch01",
                        scalar,
                        "hookEcho01",
                        scalar,
                        "wallCloud01",
                        scalar,
                        "inflow01",
                        scalar,
                        "outflow01",
                        scalar,
                        "overshootingTop01",
                        scalar);
                    List<CloudProxyGeometry.Box> boxes = SupercellProxyGeometry.boxesFor(storm, GROUND_Y);
                    assertTrue("no boxes for radius " + radius, !boxes.isEmpty());
                    assertTrue("over box cap: " + boxes.size(), boxes.size() <= CloudProxyGeometry.MAX_BOXES);
                    assertTrue("box cap should allow supercell morphology", CloudProxyGeometry.MAX_BOXES >= 12);
                    assertValid(storm, boxes);
                }
            }
        }
    }

    @Test
    public void invalidInputsProduceAnEmptyList() {
        SyncedStorm ok = supercellStorm(80.0D, 0.7F, 0.0F);

        assertEmpty(null, GROUND_Y);
        assertEmpty(syncedStorm(0.0D, 0.5F), GROUND_Y);
        assertEmpty(syncedStorm(-12.0D, 0.5F), GROUND_Y);
        assertEmpty(syncedStorm(Double.NaN, 0.5F), GROUND_Y);
        assertEmpty(syncedStorm(Double.POSITIVE_INFINITY, 0.5F), GROUND_Y);
        assertEmpty(ok, Double.NaN);
        assertEmpty(ok, Double.POSITIVE_INFINITY);
        assertEmpty(new SyncedStorm(1L, 0.0D, 0.0D, 60.0D, Float.NaN), GROUND_Y);
        assertEmpty(new SyncedStorm(1L, Double.NaN, 0.0D, 60.0D, 0.5F), GROUND_Y);
        assertEmpty(new SyncedStorm(1L, 0.0D, Double.NaN, 60.0D, 0.5F), GROUND_Y);
    }

    @Test
    public void supercellSilhouetteIsDistinctFromASingleCell() {
        SyncedStorm single = new SyncedStorm(
            1L,
            0.0D,
            0.0D,
            80.0D,
            0.7F,
            PrecipitationType.RAIN,
            StormMode.SINGLE_CELL,
            0.0F,
            1.0F,
            0.0F);
        SyncedStorm plainSupercell = supercellStorm(80.0D, 0.7F, 0.0F);
        SyncedStorm spunSupercell = with(
            supercellStorm(80.0D, 0.7F, 0.0F),
            "updraftRotation01",
            0.8F,
            "mesocycloneRadiusMeters",
            220.0F,
            "tiltX",
            40.0F,
            "hookEcho01",
            0.8F,
            "rfdNotch01",
            0.7F,
            "outflow01",
            0.6F,
            "wallCloud01",
            0.7F,
            "inflow01",
            0.8F,
            "overshootingTop01",
            0.7F);

        List<CloudProxyGeometry.Box> singleBoxes = CloudProxyGeometry.boxesFor(single, GROUND_Y);
        List<CloudProxyGeometry.Box> plainBoxes = SupercellProxyGeometry.boxesFor(plainSupercell, GROUND_Y);
        List<CloudProxyGeometry.Box> spunBoxes = SupercellProxyGeometry.boxesFor(spunSupercell, GROUND_Y);

        assertEquals("single cell keeps its legacy base, tower, top and anvil", 4, singleBoxes.size());
        assertTrue("plain supercell towers over a single cell", maxTop(plainBoxes) > maxTop(singleBoxes) + 10.0D);
        assertEquals("plain supercell has two towers", 2, countPart(plainBoxes, CloudProxyGeometry.Part.TOWER));

        assertTrue("spun supercell uses more boxes than a single cell", spunBoxes.size() > singleBoxes.size());
        assertNotNull(findBox(spunBoxes, CloudProxyGeometry.Part.MESOCYCLONE));
        assertNotNull(findBox(spunBoxes, CloudProxyGeometry.Part.WALL_CLOUD));
        assertNotNull(findBox(spunBoxes, CloudProxyGeometry.Part.HOOK));
        assertNotNull(findBox(spunBoxes, CloudProxyGeometry.Part.RFD_NOTCH));
        assertNotNull(findBox(spunBoxes, CloudProxyGeometry.Part.OVERSHOOT));
        assertNull(
            "single cell never builds supercell parts",
            findBox(singleBoxes, CloudProxyGeometry.Part.MESOCYCLONE));
        assertTrue("spun supercell has an off-center silhouette", maxOffset(spunSupercell, spunBoxes) > 1.0D);
        assertTrue("spun supercell tops the plain supercell", maxTop(spunBoxes) > maxTop(plainBoxes));
        assertValid(spunSupercell, spunBoxes);
    }

    private static void assertEmpty(SyncedStorm storm, double groundY) {
        assertTrue(
            "expected no boxes for " + storm,
            SupercellProxyGeometry.boxesFor(storm, groundY)
                .isEmpty());
        assertTrue(
            "CloudProxyGeometry should also return nothing for " + storm,
            CloudProxyGeometry.boxesFor(storm, groundY)
                .isEmpty());
    }

    private static void assertValid(SyncedStorm storm, List<CloudProxyGeometry.Box> boxes) {
        assertTrue("no boxes", !boxes.isEmpty());
        assertTrue("box cap exceeded: " + boxes.size(), boxes.size() <= CloudProxyGeometry.MAX_BOXES);
        double offsetBound = 1.6D * storm.radius + 1.0E-6D;
        for (CloudProxyGeometry.Box box : boxes) {
            assertTrue("non-finite box: " + box, isFinite(box.x) && isFinite(box.y) && isFinite(box.z));
            assertTrue("non-finite size: " + box, isFinite(box.sizeX) && isFinite(box.sizeY) && isFinite(box.sizeZ));
            assertTrue("size below minimum: " + box, box.sizeX >= 2.0D && box.sizeY >= 2.0D && box.sizeZ >= 2.0D);
            assertTrue("alpha out of range: " + box, box.alpha >= 0.10F && box.alpha <= 0.24F);
            assertTrue("box has no part", box.part != null);
            double offset = Math.hypot(box.x - storm.x, box.z - storm.z);
            assertTrue("offset " + offset + " exceeds 1.6 * radius for " + box, offset <= offsetBound);
        }
    }

    private static boolean isFinite(double value) {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    private static SyncedStorm supercellStorm(double radius, float intensity, float orientation) {
        return new SyncedStorm(
            1L,
            0.0D,
            0.0D,
            radius,
            intensity,
            PrecipitationType.RAIN,
            StormMode.SUPERCELL,
            0.0F,
            1.0F,
            orientation);
    }

    private static SyncedStorm matureSupercell(double radius) {
        return supercellStorm(radius, 0.8F, 0.0F);
    }

    private static SyncedStorm syncedStorm(double radius, float intensity) {
        return new SyncedStorm(2L, 0.0D, 0.0D, radius, intensity);
    }

    /**
     * Sets the mesocyclone fields synced onto {@link SyncedStorm} by name, keeping this test independent of the exact
     * constructor overloads the sync worker adds for the M6.1 fields.
     */
    private static SyncedStorm with(SyncedStorm storm, Object... pairs) {
        if (pairs.length % 2 != 0) throw new IllegalArgumentException("with() needs field/value pairs");
        for (int i = 0; i < pairs.length; i += 2) {
            String name = (String) pairs[i];
            Object value = pairs[i + 1];
            try {
                Field field = SyncedStorm.class.getDeclaredField(name);
                field.setAccessible(true);
                field.set(storm, value);
            } catch (ReflectiveOperationException error) {
                throw new AssertionError("SyncedStorm field '" + name + "' is missing or not writable", error);
            }
        }
        return storm;
    }

    private static CloudProxyGeometry.Box findBox(List<CloudProxyGeometry.Box> boxes, CloudProxyGeometry.Part part) {
        for (CloudProxyGeometry.Box box : boxes) {
            if (box.part == part) return box;
        }
        return null;
    }

    private static List<CloudProxyGeometry.Box> boxesOf(List<CloudProxyGeometry.Box> boxes,
        CloudProxyGeometry.Part part) {
        List<CloudProxyGeometry.Box> matches = new ArrayList<CloudProxyGeometry.Box>();
        for (CloudProxyGeometry.Box box : boxes) {
            if (box.part == part) matches.add(box);
        }
        return matches;
    }

    private static int countPart(List<CloudProxyGeometry.Box> boxes, CloudProxyGeometry.Part part) {
        int count = 0;
        for (CloudProxyGeometry.Box box : boxes) {
            if (box.part == part) count++;
        }
        return count;
    }

    private static CloudProxyGeometry.Box upperTower(List<CloudProxyGeometry.Box> boxes) {
        CloudProxyGeometry.Box upper = null;
        for (CloudProxyGeometry.Box box : boxes) {
            if (box.part != CloudProxyGeometry.Part.TOWER) continue;
            if (upper == null || box.y > upper.y) upper = box;
        }
        return upper;
    }

    private static double maxTop(List<CloudProxyGeometry.Box> boxes) {
        double max = -Double.MAX_VALUE;
        for (CloudProxyGeometry.Box box : boxes) {
            max = Math.max(max, box.y + box.sizeY);
        }
        return max;
    }

    private static double maxOffset(SyncedStorm storm, List<CloudProxyGeometry.Box> boxes) {
        double max = 0.0D;
        for (CloudProxyGeometry.Box box : boxes) {
            max = Math.max(max, Math.hypot(box.x - storm.x, box.z - storm.z));
        }
        return max;
    }
}
