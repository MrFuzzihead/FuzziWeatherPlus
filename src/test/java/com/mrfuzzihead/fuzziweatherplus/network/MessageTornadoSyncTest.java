package com.mrfuzzihead.fuzziweatherplus.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoIntensity;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class MessageTornadoSyncTest {

    private static final float EPSILON = 1.0E-5F;

    @Test
    public void codecRoundTripsAllFieldsAndFlagsForMultipleTornados() {
        SyncedTornado first = new SyncedTornado(
            11L,
            7L,
            10.5D,
            -20.25D,
            3.5D,
            -1.25D,
            42.0D,
            TornadoStage.ORGANIZING,
            0.65F,
            120.0F,
            80.0F,
            -12.5F,
            4.25F,
            0.45F,
            32.5F,
            48.75F,
            TornadoIntensity.EF2,
            false);
        SyncedTornado second = new SyncedTornado(
            12L,
            8L,
            -300.75D,
            450.5D,
            -2.0D,
            6.5D,
            300.0D,
            TornadoStage.ROPE_OUT,
            0.15F,
            45.0F,
            25.0F,
            8.0F,
            -3.5F,
            0.25F,
            12.5F,
            18.0F,
            TornadoIntensity.EF1,
            true);

        MessageTornadoSync original = MessageTornadoSync.snapshot(3, Arrays.asList(first, second));
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        assertTrue("payload bytes=" + buffer.readableBytes(), buffer.readableBytes() < 4096);

        MessageTornadoSync decoded = new MessageTornadoSync();
        decoded.fromBytes(buffer);

        assertEquals(MessageTornadoSync.SNAPSHOT, decoded.action);
        assertEquals(3, decoded.dimension);
        assertEquals(2, decoded.tornados.size());

        SyncedTornado a = decoded.tornados.get(0);
        assertEquals(11L, a.id);
        assertEquals(7L, a.parentStormId);
        assertEquals(10.5D, a.x, 0.0D);
        assertEquals(-20.25D, a.z, 0.0D);
        assertEquals(3.5D, a.velocityXMps, 0.0D);
        assertEquals(-1.25D, a.velocityZMps, 0.0D);
        assertEquals(42.0D, a.ageSeconds, 0.0D);
        assertEquals(TornadoStage.ORGANIZING, a.stage);
        assertEquals(0.65F, a.strength01, EPSILON);
        assertEquals(120.0F, a.radiusMeters, EPSILON);
        assertEquals(80.0F, a.heightMeters, EPSILON);
        assertEquals(-12.5F, a.tiltX, EPSILON);
        assertEquals(4.25F, a.tiltZ, EPSILON);
        assertEquals(0.45F, a.condensation01, EPSILON);
        assertEquals(32.5F, a.windMps, EPSILON);
        assertEquals(48.75F, a.peakWindMps, EPSILON);
        assertEquals(TornadoIntensity.EF2, a.efProxy);
        assertFalse(a.simulated);

        SyncedTornado b = decoded.tornados.get(1);
        assertEquals(12L, b.id);
        assertEquals(8L, b.parentStormId);
        assertEquals(TornadoStage.ROPE_OUT, b.stage);
        assertEquals(TornadoIntensity.EF1, b.efProxy);
        assertTrue(b.simulated);
    }

    @Test
    public void clearPacketCarriesTheDimensionAndNoTornados() {
        MessageTornadoSync original = MessageTornadoSync.clear(-1);
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageTornadoSync decoded = new MessageTornadoSync();
        decoded.fromBytes(buffer);

        assertEquals(MessageTornadoSync.CLEAR, decoded.action);
        assertEquals(-1, decoded.dimension);
        assertTrue(decoded.tornados.isEmpty());
    }

    @Test
    public void emptySnapshotIsValid() {
        MessageTornadoSync decoded = roundTrip(MessageTornadoSync.snapshot(0, Collections.<SyncedTornado>emptyList()));
        assertEquals(MessageTornadoSync.SNAPSHOT, decoded.action);
        assertTrue(decoded.tornados.isEmpty());
    }

    @Test
    public void outgoingCapTruncatesAndIncomingCapIsRejected() {
        List<SyncedTornado> many = new ArrayList<SyncedTornado>();
        for (int i = 1; i <= 70; i++) {
            many.add(new SyncedTornado(i, i, i, i, TornadoStage.NASCENT, 0.5F, 40.0F, 20.0F));
        }
        ByteBuf buffer = Unpooled.buffer();
        MessageTornadoSync.snapshot(0, many)
            .toBytes(buffer);
        MessageTornadoSync decoded = new MessageTornadoSync();
        decoded.fromBytes(buffer);
        assertEquals(MessageTornadoSync.MAX_TORNADOS, decoded.tornados.size());
        assertEquals(1L, decoded.tornados.get(0).id);
        assertEquals(64L, decoded.tornados.get(63).id);

        ByteBuf oversized = Unpooled.buffer();
        MessageTornadoSync.snapshot(0, Collections.singletonList(many.get(0)))
            .toBytes(oversized);
        oversized.setByte(6, MessageTornadoSync.MAX_TORNADOS + 1);
        try {
            new MessageTornadoSync().fromBytes(oversized);
            fail("expected too many tornadoes to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(
                expected.getMessage()
                    .contains("too many synced tornados"));
        }
    }

    @Test
    public void versionAndActionAreValidated() {
        ByteBuf badVersion = Unpooled.buffer();
        badVersion.writeByte(99);
        assertDecodeThrows(badVersion, "unsupported tornado sync version");

        ByteBuf badAction = Unpooled.buffer();
        badAction.writeByte(MessageTornadoSync.VERSION);
        badAction.writeByte(9);
        assertDecodeThrows(badAction, "invalid tornado sync action");

        MessageTornadoSync invalidOutgoing = new MessageTornadoSync();
        invalidOutgoing.action = 9;
        try {
            invalidOutgoing.toBytes(Unpooled.buffer());
            fail("expected invalid outgoing action to be rejected");
        } catch (IllegalArgumentException expected) {
            assertTrue(
                expected.getMessage()
                    .contains("invalid tornado sync action"));
        }
    }

    @Test
    public void invalidStageAndIntensityOrdinalsAreRejected() {
        SyncedTornado sample = new SyncedTornado(
            1L,
            2L,
            3.0D,
            4.0D,
            0.5D,
            0.25D,
            10.0D,
            TornadoStage.MATURE,
            0.7F,
            90.0F,
            70.0F,
            3.0F,
            -4.0F,
            0.6F,
            25.0F,
            40.0F,
            TornadoIntensity.EF3,
            true);
        ByteBuf stageBuffer = Unpooled.buffer();
        MessageTornadoSync.snapshot(0, Collections.singletonList(sample))
            .toBytes(stageBuffer);
        // Header: version(1) + action(1) + dimension(4) + count(1) = 7; then id(8)+parent(8)+five doubles(40).
        int stageIndex = 7 + 8 + 8 + 40;
        assertEquals(TornadoStage.MATURE.ordinal(), stageBuffer.getUnsignedByte(stageIndex));
        stageBuffer.setByte(stageIndex, TornadoStage.values().length);
        assertDecodeThrows(stageBuffer, "invalid enum ordinal");

        ByteBuf intensityBuffer = Unpooled.buffer();
        MessageTornadoSync.snapshot(0, Collections.singletonList(sample))
            .toBytes(intensityBuffer);
        // stage(1) + eight floats(32) after the stage byte.
        int intensityIndex = stageIndex + 1 + 32;
        assertEquals(TornadoIntensity.EF3.ordinal(), intensityBuffer.getUnsignedByte(intensityIndex));
        intensityBuffer.setByte(intensityIndex, TornadoIntensity.values().length);
        assertDecodeThrows(intensityBuffer, "invalid enum ordinal");
    }

    @Test
    public void decodeSanitizesNonFiniteAndOutOfRangeWireValues() {
        SyncedTornado sample = new SyncedTornado(
            1L,
            2L,
            3.0D,
            4.0D,
            0.5D,
            0.25D,
            10.0D,
            TornadoStage.MATURE,
            0.7F,
            90.0F,
            70.0F,
            3.0F,
            -4.0F,
            0.6F,
            25.0F,
            40.0F,
            TornadoIntensity.EF3,
            true);
        ByteBuf buffer = Unpooled.buffer();
        MessageTornadoSync.snapshot(0, Collections.singletonList(sample))
            .toBytes(buffer);
        int base = 7;
        buffer.setDouble(base + 16, Double.NaN); // x
        buffer.setDouble(base + 24, Double.POSITIVE_INFINITY); // z
        buffer.setDouble(base + 32, Double.NaN); // velocityX
        buffer.setDouble(base + 40, Double.NEGATIVE_INFINITY); // velocityZ
        buffer.setDouble(base + 48, -5.0D); // age
        buffer.setFloat(base + 57, 2.5F); // strength
        buffer.setFloat(base + 61, Float.NaN); // radius
        buffer.setFloat(base + 65, 9999.0F); // height
        buffer.setFloat(base + 69, -9000.0F); // tiltX
        buffer.setFloat(base + 73, 9000.0F); // tiltZ
        buffer.setFloat(base + 77, -2.0F); // condensation
        buffer.setFloat(base + 81, Float.POSITIVE_INFINITY); // wind
        buffer.setFloat(base + 85, 5000.0F); // peak wind

        MessageTornadoSync decoded = new MessageTornadoSync();
        decoded.fromBytes(buffer);
        SyncedTornado tornado = decoded.tornados.get(0);
        assertEquals(0.0D, tornado.x, 0.0D);
        assertEquals(0.0D, tornado.z, 0.0D);
        assertEquals(0.0D, tornado.velocityXMps, 0.0D);
        assertEquals(0.0D, tornado.velocityZMps, 0.0D);
        assertEquals(0.0D, tornado.ageSeconds, 0.0D);
        assertEquals(1.0F, tornado.strength01, 0.0F);
        assertEquals(0.0F, tornado.radiusMeters, 0.0F);
        assertEquals(SyncedTornado.MAX_HEIGHT_METERS, tornado.heightMeters, 0.0F);
        assertEquals(-SyncedTornado.MAX_TILT, tornado.tiltX, 0.0F);
        assertEquals(SyncedTornado.MAX_TILT, tornado.tiltZ, 0.0F);
        assertEquals(0.0F, tornado.condensation01, 0.0F);
        assertEquals(0.0F, tornado.windMps, 0.0F);
        assertEquals(SyncedTornado.MAX_WIND_MPS, tornado.peakWindMps, 0.0F);
    }

    private static MessageTornadoSync roundTrip(MessageTornadoSync original) {
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageTornadoSync decoded = new MessageTornadoSync();
        decoded.fromBytes(buffer);
        return decoded;
    }

    private static void assertDecodeThrows(ByteBuf buffer, String expectedMessage) {
        try {
            new MessageTornadoSync().fromBytes(buffer);
            fail("expected IllegalArgumentException containing: " + expectedMessage);
        } catch (IllegalArgumentException expected) {
            assertTrue(
                "message was: " + expected.getMessage(),
                expected.getMessage()
                    .contains(expectedMessage));
        }
    }
}
