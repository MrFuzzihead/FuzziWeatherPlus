package com.mrfuzzihead.fuzziweatherplus.network;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardSeverity;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardType;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningState;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class MessageWarningSyncTest {

    private static final int HEADER_BYTES = 14; // version(1) + action(1) + dimension(4) + serverTime(8)
    private static final int WARNING_COUNT_OFFSET = HEADER_BYTES;
    private static final int HAZARD_COUNT_OFFSET = HEADER_BYTES + 1; // only when warning count is 0
    private static final int WARNING_START_OFFSET = HEADER_BYTES + 1;
    private static final int WARNING_POLYGON_COUNT_OFFSET = 8 + 1 + 1 + 1 + 1 + 7 * 8 + 3 * 8 + 4;
    private static final int WARNING_SUMMARY_LENGTH_OFFSET = WARNING_POLYGON_COUNT_OFFSET + 1 + 4 * 16;
    private static final int HAZARD_START_OFFSET = HEADER_BYTES + 2; // warning count byte + hazard count byte

    @Test
    public void codecRoundTripsSnapshotWarningsAndHazards() {
        WarningAlert tornado = new WarningAlert(
            11L,
            HazardType.TORNADO,
            HazardSeverity.SEVERE,
            WarningState.UPDATED,
            0.82D,
            120.5D,
            -44.25D,
            350.0D,
            new double[] { 10.0D, 200.0D, 180.0D, -40.0D },
            new double[] { -30.0D, -20.0D, 90.0D, 80.0D },
            5.0D,
            15.0D,
            45.0D,
            true,
            3L,
            7L,
            9L,
            2,
            "Observed tornado hazard severe; confidence 0.82; hazard id 3.");
        WarningAlert hail = new WarningAlert(
            12L,
            HazardType.HAIL,
            HazardSeverity.MINOR,
            WarningState.ISSUED,
            0.5D,
            -250.0D,
            310.0D,
            120.0D,
            new double[] { -300.0D, -200.0D, -200.0D },
            new double[] { 260.0D, 260.0D, 360.0D },
            4.0D,
            4.0D,
            30.0D,
            true,
            4L,
            8L,
            -1L,
            0,
            "Observed hail hazard minor.");
        ObservedHazard swath = new ObservedHazard(
            21L,
            HazardType.DOWNBURST_WIND,
            HazardSeverity.SEVERE,
            0.75D,
            50.0D,
            60.0D,
            20.0D,
            60.0D,
            80.0D,
            60.0D,
            40.0D,
            60.0D,
            90.0D,
            4.0D,
            12.5D,
            32.5D,
            true,
            7L,
            -1L);
        ObservedHazard circle = new ObservedHazard(
            22L,
            HazardType.HEAVY_RAIN_FLASH_FLOOD,
            HazardSeverity.MODERATE,
            0.4D,
            -10.0D,
            20.0D,
            -10.0D,
            20.0D,
            -10.0D,
            20.0D,
            300.0D,
            0.0D,
            0.0D,
            2.0D,
            3.0D,
            50.0D,
            false,
            8L,
            15L);

        MessageWarningSync original = MessageWarningSync
            .snapshot(-1, 12.5D, Arrays.asList(tornado, hail), Arrays.asList(swath, circle));
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        assertTrue("payload bytes=" + buffer.readableBytes(), buffer.readableBytes() < 32 * 1024);

        MessageWarningSync decoded = new MessageWarningSync();
        decoded.fromBytes(buffer);

        assertEquals(MessageWarningSync.SNAPSHOT, decoded.action);
        assertEquals(-1, decoded.dimension);
        assertEquals(12.5D, decoded.serverTimeSeconds, 0.0D);
        assertEquals(2, decoded.warnings.size());
        assertEquals(2, decoded.hazards.size());

        WarningAlert a = decoded.warnings.get(0);
        assertEquals(11L, a.id);
        assertEquals(HazardType.TORNADO, a.type);
        assertEquals(HazardSeverity.SEVERE, a.severity);
        assertEquals(WarningState.UPDATED, a.state);
        assertTrue(a.active);
        assertEquals(0.82D, a.confidence01, 0.0D);
        assertEquals(120.5D, a.centerX, 0.0D);
        assertEquals(-44.25D, a.centerZ, 0.0D);
        assertEquals(350.0D, a.radiusMeters, 0.0D);
        assertEquals(5.0D, a.issuedAtSeconds, 0.0D);
        assertEquals(15.0D, a.updatedAtSeconds, 0.0D);
        assertEquals(45.0D, a.expiresAtSeconds, 0.0D);
        assertEquals(3L, a.sourceHazardId);
        assertEquals(7L, a.sourceStormId);
        assertEquals(9L, a.sourceTornadoId);
        assertEquals(2, a.transitions);
        assertEquals("Observed tornado hazard severe; confidence 0.82; hazard id 3.", a.summary);
        assertArrayEquals(new double[] { 10.0D, 200.0D, 180.0D, -40.0D }, a.polygonX, 0.0D);
        assertArrayEquals(new double[] { -30.0D, -20.0D, 90.0D, 80.0D }, a.polygonZ, 0.0D);

        WarningAlert b = decoded.warnings.get(1);
        assertEquals(12L, b.id);
        assertEquals(HazardType.HAIL, b.type);
        assertEquals(HazardSeverity.MINOR, b.severity);
        assertEquals(WarningState.ISSUED, b.state);
        assertTrue(b.active);
        assertEquals(0.5D, b.confidence01, 0.0D);
        assertEquals(-250.0D, b.centerX, 0.0D);
        assertEquals(310.0D, b.centerZ, 0.0D);
        assertEquals(120.0D, b.radiusMeters, 0.0D);
        assertEquals(4.0D, b.issuedAtSeconds, 0.0D);
        assertEquals(4.0D, b.updatedAtSeconds, 0.0D);
        assertEquals(30.0D, b.expiresAtSeconds, 0.0D);
        assertEquals(4L, b.sourceHazardId);
        assertEquals(8L, b.sourceStormId);
        assertEquals(-1L, b.sourceTornadoId);
        assertEquals(0, b.transitions);
        assertEquals("Observed hail hazard minor.", b.summary);
        assertArrayEquals(new double[] { -300.0D, -200.0D, -200.0D }, b.polygonX, 0.0D);
        assertArrayEquals(new double[] { 260.0D, 260.0D, 360.0D }, b.polygonZ, 0.0D);

        ObservedHazard c = decoded.hazards.get(0);
        assertEquals(21L, c.id);
        assertEquals(HazardType.DOWNBURST_WIND, c.type);
        assertEquals(HazardSeverity.SEVERE, c.severity);
        assertTrue(c.active);
        assertEquals(0.75D, c.intensity01, 0.0D);
        assertEquals(50.0D, c.centerX, 0.0D);
        assertEquals(60.0D, c.centerZ, 0.0D);
        assertEquals(20.0D, c.startX, 0.0D);
        assertEquals(60.0D, c.startZ, 0.0D);
        assertEquals(80.0D, c.endX, 0.0D);
        assertEquals(60.0D, c.endZ, 0.0D);
        assertEquals(40.0D, c.radiusMeters, 0.0D);
        assertEquals(60.0D, c.lengthMeters, 0.0D);
        assertEquals(90.0D, c.headingDegrees, 0.0D);
        assertEquals(4.0D, c.observedAtSeconds, 0.0D);
        assertEquals(12.5D, c.lastObservedAtSeconds, 0.0D);
        assertEquals(32.5D, c.expiresAtSeconds, 0.0D);
        assertEquals(7L, c.sourceStormId);
        assertEquals(-1L, c.sourceTornadoId);

        ObservedHazard d = decoded.hazards.get(1);
        assertEquals(22L, d.id);
        assertEquals(HazardType.HEAVY_RAIN_FLASH_FLOOD, d.type);
        assertEquals(HazardSeverity.MODERATE, d.severity);
        assertFalse(d.active);
        assertEquals(0.4D, d.intensity01, 0.0D);
        assertEquals(-10.0D, d.centerX, 0.0D);
        assertEquals(20.0D, d.centerZ, 0.0D);
        assertEquals(-10.0D, d.startX, 0.0D);
        assertEquals(20.0D, d.startZ, 0.0D);
        assertEquals(-10.0D, d.endX, 0.0D);
        assertEquals(20.0D, d.endZ, 0.0D);
        assertEquals(300.0D, d.radiusMeters, 0.0D);
        assertEquals(0.0D, d.lengthMeters, 0.0D);
        assertEquals(0.0D, d.headingDegrees, 0.0D);
        assertEquals(2.0D, d.observedAtSeconds, 0.0D);
        assertEquals(3.0D, d.lastObservedAtSeconds, 0.0D);
        assertEquals(50.0D, d.expiresAtSeconds, 0.0D);
        assertEquals(8L, d.sourceStormId);
        assertEquals(15L, d.sourceTornadoId);
    }

    @Test
    public void clearPacketCarriesDimensionAndEmptyLists() {
        MessageWarningSync original = MessageWarningSync.clear(-1);
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageWarningSync decoded = new MessageWarningSync();
        decoded.fromBytes(buffer);

        assertEquals(MessageWarningSync.CLEAR, decoded.action);
        assertEquals(-1, decoded.dimension);
        assertEquals(0.0D, decoded.serverTimeSeconds, 0.0D);
        assertTrue(decoded.warnings.isEmpty());
        assertTrue(decoded.hazards.isEmpty());

        // A CLEAR message populated in memory still encodes as an empty payload.
        MessageWarningSync populatedClear = new MessageWarningSync(
            MessageWarningSync.CLEAR,
            3,
            9.5D,
            Collections.singletonList(simpleWarning(1L, 10.0D, 4)),
            Collections.singletonList(simpleHazard(2L, 10.0D)));
        MessageWarningSync decodedPopulatedClear = roundTrip(populatedClear);
        assertEquals(MessageWarningSync.CLEAR, decodedPopulatedClear.action);
        assertEquals(3, decodedPopulatedClear.dimension);
        assertEquals(0.0D, decodedPopulatedClear.serverTimeSeconds, 0.0D);
        assertTrue(decodedPopulatedClear.warnings.isEmpty());
        assertTrue(decodedPopulatedClear.hazards.isEmpty());
    }

    @Test
    public void outgoingCapsTruncateAndIncomingOversizedCountsAreRejected() {
        List<WarningAlert> manyWarnings = new ArrayList<WarningAlert>();
        for (int i = 1; i <= 40; i++) {
            manyWarnings.add(simpleWarning(i, 100.0D, 20));
        }
        List<ObservedHazard> manyHazards = new ArrayList<ObservedHazard>();
        for (int i = 1; i <= 40; i++) {
            manyHazards.add(simpleHazard(100L + i, 100.0D));
        }

        ByteBuf buffer = Unpooled.buffer();
        MessageWarningSync.snapshot(0, 5.0D, manyWarnings, manyHazards)
            .toBytes(buffer);
        assertTrue("payload bytes=" + buffer.readableBytes(), buffer.readableBytes() < 32 * 1024);
        MessageWarningSync decoded = new MessageWarningSync();
        decoded.fromBytes(buffer);
        assertEquals(MessageWarningSync.MAX_WARNINGS, decoded.warnings.size());
        assertEquals(1L, decoded.warnings.get(0).id);
        assertEquals(32L, decoded.warnings.get(31).id);
        assertEquals(MessageWarningSync.MAX_POLYGON_POINTS, decoded.warnings.get(0).polygonX.length);
        assertEquals(MessageWarningSync.MAX_POLYGON_POINTS, decoded.warnings.get(0).polygonZ.length);
        assertEquals(MessageWarningSync.MAX_HAZARDS, decoded.hazards.size());
        assertEquals(101L, decoded.hazards.get(0).id);
        assertEquals(132L, decoded.hazards.get(31).id);

        ByteBuf oversizedWarnings = snapshotWithOneWarning();
        assertEquals(1, oversizedWarnings.getUnsignedByte(WARNING_COUNT_OFFSET));
        oversizedWarnings.setByte(WARNING_COUNT_OFFSET, MessageWarningSync.MAX_WARNINGS + 1);
        assertDecodeThrows(oversizedWarnings, "too many synced warnings");

        ByteBuf oversizedHazards = snapshotWithOneHazard();
        assertEquals(1, oversizedHazards.getUnsignedByte(HAZARD_COUNT_OFFSET));
        oversizedHazards.setByte(HAZARD_COUNT_OFFSET, MessageWarningSync.MAX_HAZARDS + 1);
        assertDecodeThrows(oversizedHazards, "too many synced hazards");

        ByteBuf oversizedPolygon = snapshotWithOneWarning();
        int polygonCountOffset = WARNING_START_OFFSET + WARNING_POLYGON_COUNT_OFFSET;
        assertEquals(4, oversizedPolygon.getUnsignedByte(polygonCountOffset));
        oversizedPolygon.setByte(polygonCountOffset, MessageWarningSync.MAX_POLYGON_POINTS + 1);
        assertDecodeThrows(oversizedPolygon, "too many warning polygon points");
    }

    @Test
    public void versionActionAndEnumOrdinalsAreValidated() {
        ByteBuf badVersion = Unpooled.buffer();
        badVersion.writeByte(2);
        assertDecodeThrows(badVersion, "unsupported warning sync version");

        ByteBuf badAction = Unpooled.buffer();
        badAction.writeByte(MessageWarningSync.VERSION);
        badAction.writeByte(9);
        assertDecodeThrows(badAction, "invalid warning sync action");

        MessageWarningSync invalidOutgoing = new MessageWarningSync();
        invalidOutgoing.action = 9;
        try {
            invalidOutgoing.toBytes(Unpooled.buffer());
            fail("expected invalid outgoing action to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(
                "message was: " + expected.getMessage(),
                expected.getMessage()
                    .contains("invalid warning sync action"));
        }

        int typeOffset = WARNING_START_OFFSET + 8;
        int severityOffset = WARNING_START_OFFSET + 9;
        int stateOffset = WARNING_START_OFFSET + 10;

        ByteBuf badWarningType = snapshotWithOneWarning();
        assertEquals(HazardType.TORNADO.ordinal(), badWarningType.getUnsignedByte(typeOffset));
        badWarningType.setByte(typeOffset, HazardType.values().length);
        assertDecodeThrows(badWarningType, "invalid enum ordinal");

        ByteBuf badWarningSeverity = snapshotWithOneWarning();
        badWarningSeverity.setByte(severityOffset, HazardSeverity.values().length);
        assertDecodeThrows(badWarningSeverity, "invalid enum ordinal");

        ByteBuf badWarningState = snapshotWithOneWarning();
        badWarningState.setByte(stateOffset, WarningState.values().length);
        assertDecodeThrows(badWarningState, "invalid enum ordinal");

        int hazardTypeOffset = HAZARD_START_OFFSET + 8;
        int hazardSeverityOffset = HAZARD_START_OFFSET + 9;

        ByteBuf badHazardType = snapshotWithOneHazard();
        assertEquals(HazardType.HAIL.ordinal(), badHazardType.getUnsignedByte(hazardTypeOffset));
        badHazardType.setByte(hazardTypeOffset, HazardType.values().length);
        assertDecodeThrows(badHazardType, "invalid enum ordinal");

        ByteBuf badHazardSeverity = snapshotWithOneHazard();
        badHazardSeverity.setByte(hazardSeverityOffset, HazardSeverity.values().length);
        assertDecodeThrows(badHazardSeverity, "invalid enum ordinal");
    }

    @Test
    public void longSummaryIsTruncatedOnEncodeAndOversizedWireSummaryIsRejected() {
        StringBuilder ascii = new StringBuilder();
        for (int i = 0; i < 400; i++) ascii.append('a');
        WarningAlert longAscii = new WarningAlert(
            1L,
            HazardType.TORNADO,
            HazardSeverity.SEVERE,
            WarningState.ISSUED,
            0.9D,
            0.0D,
            0.0D,
            200.0D,
            null,
            null,
            0.0D,
            0.0D,
            30.0D,
            true,
            1L,
            2L,
            -1L,
            0,
            ascii.toString());
        MessageWarningSync decodedAscii = roundTrip(
            MessageWarningSync
                .snapshot(0, 1.0D, Collections.singletonList(longAscii), Collections.<ObservedHazard>emptyList()));
        String summary = decodedAscii.warnings.get(0).summary;
        assertEquals(MessageWarningSync.MAX_SUMMARY_LENGTH, summary.length());
        assertTrue(
            ascii.toString()
                .startsWith(summary));

        // Multi-byte characters are truncated on a code point boundary, never mid-character.
        StringBuilder multibyte = new StringBuilder();
        for (int i = 0; i < 200; i++) multibyte.append('\u00e9');
        WarningAlert longMultibyte = new WarningAlert(
            2L,
            HazardType.HAIL,
            HazardSeverity.MINOR,
            WarningState.ISSUED,
            0.5D,
            0.0D,
            0.0D,
            100.0D,
            null,
            null,
            0.0D,
            0.0D,
            30.0D,
            true,
            1L,
            2L,
            -1L,
            0,
            multibyte.toString());
        MessageWarningSync decodedMultibyte = roundTrip(
            MessageWarningSync
                .snapshot(0, 1.0D, Collections.singletonList(longMultibyte), Collections.<ObservedHazard>emptyList()));
        String truncated = decodedMultibyte.warnings.get(0).summary;
        assertEquals(MessageWarningSync.MAX_SUMMARY_LENGTH / 2, truncated.length());
        assertEquals(multibyte.substring(0, MessageWarningSync.MAX_SUMMARY_LENGTH / 2), truncated);

        int summaryLengthOffset = WARNING_START_OFFSET + WARNING_SUMMARY_LENGTH_OFFSET;

        ByteBuf oversizedSummary = snapshotWithOneWarning();
        assertEquals("warning 1".length(), oversizedSummary.getUnsignedShort(summaryLengthOffset));
        oversizedSummary.setShort(summaryLengthOffset, MessageWarningSync.MAX_SUMMARY_LENGTH + 1);
        assertDecodeThrows(oversizedSummary, "warning summary too long");

        ByteBuf truncatedSummary = snapshotWithOneWarning();
        truncatedSummary.setShort(summaryLengthOffset, MessageWarningSync.MAX_SUMMARY_LENGTH);
        assertDecodeThrows(truncatedSummary, "truncated warning summary");
    }

    @Test
    public void decodeSanitizesNonFiniteAndOutOfRangeWireValues() {
        ByteBuf warningBuffer = snapshotWithOneWarning();
        warningBuffer.setDouble(6, Double.NaN); // serverTimeSeconds
        int w = WARNING_START_OFFSET;
        warningBuffer.setLong(w, -5L); // id
        warningBuffer.setDouble(w + 12, 5.0D); // confidence
        warningBuffer.setDouble(w + 20, Double.NaN); // centerX
        warningBuffer.setDouble(w + 28, Double.POSITIVE_INFINITY); // centerZ
        warningBuffer.setDouble(w + 36, -50.0D); // radius
        warningBuffer.setDouble(w + 44, -3.0D); // issuedAt
        warningBuffer.setDouble(w + 52, Double.NaN); // updatedAt
        warningBuffer.setDouble(w + 60, Double.NEGATIVE_INFINITY); // expiresAt
        warningBuffer.setInt(w + 92, -4); // transitions
        int polygonStart = w + WARNING_POLYGON_COUNT_OFFSET + 1;
        warningBuffer.setDouble(polygonStart, Double.NaN); // first polygon x
        warningBuffer.setDouble(polygonStart + 8, Double.POSITIVE_INFINITY); // first polygon z

        MessageWarningSync decodedWarningMessage = new MessageWarningSync();
        decodedWarningMessage.fromBytes(warningBuffer);
        assertEquals(0.0D, decodedWarningMessage.serverTimeSeconds, 0.0D);
        WarningAlert warning = decodedWarningMessage.warnings.get(0);
        assertEquals(0L, warning.id);
        assertEquals(1.0D, warning.confidence01, 0.0D);
        assertEquals(0.0D, warning.centerX, 0.0D);
        assertEquals(0.0D, warning.centerZ, 0.0D);
        assertEquals(0.0D, warning.radiusMeters, 0.0D);
        assertEquals(0.0D, warning.issuedAtSeconds, 0.0D);
        assertEquals(0.0D, warning.updatedAtSeconds, 0.0D);
        assertEquals(0.0D, warning.expiresAtSeconds, 0.0D);
        assertEquals(0, warning.transitions);
        assertEquals(0.0D, warning.polygonX[0], 0.0D);
        assertEquals(0.0D, warning.polygonZ[0], 0.0D);
        assertAllFinite(warning);

        ByteBuf hazardBuffer = snapshotWithOneHazard();
        int h = HAZARD_START_OFFSET;
        hazardBuffer.setLong(h, -7L); // id
        hazardBuffer.setDouble(h + 11, -2.0D); // intensity
        hazardBuffer.setDouble(h + 19, Double.NaN); // centerX
        hazardBuffer.setDouble(h + 27, Double.POSITIVE_INFINITY); // centerZ
        hazardBuffer.setDouble(h + 35, Double.NaN); // startX
        hazardBuffer.setDouble(h + 43, Double.NEGATIVE_INFINITY); // startZ
        hazardBuffer.setDouble(h + 51, Double.NaN); // endX
        hazardBuffer.setDouble(h + 59, Double.POSITIVE_INFINITY); // endZ
        hazardBuffer.setDouble(h + 67, -15.0D); // radius
        hazardBuffer.setDouble(h + 75, Double.NaN); // length
        hazardBuffer.setDouble(h + 83, 725.0D); // heading normalizes to 5
        hazardBuffer.setDouble(h + 91, -4.0D); // observedAt
        hazardBuffer.setDouble(h + 99, Double.NaN); // lastObservedAt
        hazardBuffer.setDouble(h + 107, Double.NEGATIVE_INFINITY); // expiresAt

        MessageWarningSync decodedHazardMessage = new MessageWarningSync();
        decodedHazardMessage.fromBytes(hazardBuffer);
        ObservedHazard hazard = decodedHazardMessage.hazards.get(0);
        assertEquals(0L, hazard.id);
        assertEquals(0.0D, hazard.intensity01, 0.0D);
        assertEquals(0.0D, hazard.centerX, 0.0D);
        assertEquals(0.0D, hazard.centerZ, 0.0D);
        assertEquals(0.0D, hazard.startX, 0.0D);
        assertEquals(0.0D, hazard.startZ, 0.0D);
        assertEquals(0.0D, hazard.endX, 0.0D);
        assertEquals(0.0D, hazard.endZ, 0.0D);
        assertEquals(0.0D, hazard.radiusMeters, 0.0D);
        assertEquals(0.0D, hazard.lengthMeters, 0.0D);
        assertEquals(5.0D, hazard.headingDegrees, 0.0D);
        assertEquals(0.0D, hazard.observedAtSeconds, 0.0D);
        assertEquals(0.0D, hazard.lastObservedAtSeconds, 0.0D);
        assertEquals(0.0D, hazard.expiresAtSeconds, 0.0D);
        assertAllFinite(hazard);

        MessageWarningSync nonFiniteServerTime = roundTrip(
            MessageWarningSync.snapshot(
                0,
                Double.NaN,
                Collections.<WarningAlert>emptyList(),
                Collections.<ObservedHazard>emptyList()));
        assertTrue(Double.isFinite(nonFiniteServerTime.serverTimeSeconds));
        assertEquals(0.0D, nonFiniteServerTime.serverTimeSeconds, 0.0D);
    }

    private static WarningAlert simpleWarning(long id, double expiresAtSeconds, int polygonPoints) {
        double[] xs = new double[polygonPoints];
        double[] zs = new double[polygonPoints];
        for (int i = 0; i < polygonPoints; i++) {
            xs[i] = i;
            zs[i] = -i;
        }
        return new WarningAlert(
            id,
            HazardType.TORNADO,
            HazardSeverity.SEVERE,
            WarningState.ISSUED,
            0.7D,
            0.0D,
            0.0D,
            250.0D,
            xs,
            zs,
            0.0D,
            0.0D,
            expiresAtSeconds,
            true,
            id,
            1L,
            -1L,
            0,
            "warning " + id);
    }

    private static ObservedHazard simpleHazard(long id, double expiresAtSeconds) {
        return new ObservedHazard(
            id,
            HazardType.HAIL,
            HazardSeverity.MODERATE,
            0.6D,
            10.0D,
            20.0D,
            10.0D,
            20.0D,
            10.0D,
            20.0D,
            100.0D,
            0.0D,
            0.0D,
            0.0D,
            0.0D,
            expiresAtSeconds,
            true,
            2L,
            -1L);
    }

    private static ByteBuf snapshotWithOneWarning() {
        ByteBuf buffer = Unpooled.buffer();
        MessageWarningSync
            .snapshot(
                0,
                1.0D,
                Collections.singletonList(simpleWarning(1L, 100.0D, 4)),
                Collections.<ObservedHazard>emptyList())
            .toBytes(buffer);
        return buffer;
    }

    private static ByteBuf snapshotWithOneHazard() {
        ByteBuf buffer = Unpooled.buffer();
        MessageWarningSync
            .snapshot(
                0,
                1.0D,
                Collections.<WarningAlert>emptyList(),
                Collections.singletonList(simpleHazard(1L, 100.0D)))
            .toBytes(buffer);
        return buffer;
    }

    private static MessageWarningSync roundTrip(MessageWarningSync original) {
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageWarningSync decoded = new MessageWarningSync();
        decoded.fromBytes(buffer);
        return decoded;
    }

    private static void assertDecodeThrows(ByteBuf buffer, String expectedMessage) {
        try {
            new MessageWarningSync().fromBytes(buffer);
            fail("expected IllegalArgumentException containing: " + expectedMessage);
        } catch (IllegalArgumentException expected) {
            assertTrue(
                "message was: " + expected.getMessage(),
                expected.getMessage()
                    .contains(expectedMessage));
        }
    }

    private static void assertAllFinite(WarningAlert warning) {
        assertFinite(warning.confidence01);
        assertFinite(warning.centerX);
        assertFinite(warning.centerZ);
        assertFinite(warning.radiusMeters);
        assertFinite(warning.issuedAtSeconds);
        assertFinite(warning.updatedAtSeconds);
        assertFinite(warning.expiresAtSeconds);
        for (int i = 0; i < warning.polygonX.length; i++) {
            assertFinite(warning.polygonX[i]);
            assertFinite(warning.polygonZ[i]);
        }
    }

    private static void assertAllFinite(ObservedHazard hazard) {
        assertFinite(hazard.intensity01);
        assertFinite(hazard.centerX);
        assertFinite(hazard.centerZ);
        assertFinite(hazard.startX);
        assertFinite(hazard.startZ);
        assertFinite(hazard.endX);
        assertFinite(hazard.endZ);
        assertFinite(hazard.radiusMeters);
        assertFinite(hazard.lengthMeters);
        assertFinite(hazard.headingDegrees);
        assertFinite(hazard.observedAtSeconds);
        assertFinite(hazard.lastObservedAtSeconds);
        assertFinite(hazard.expiresAtSeconds);
    }

    private static void assertFinite(double value) {
        assertFalse("non-finite value: " + value, Double.isNaN(value) || Double.isInfinite(value));
    }
}
