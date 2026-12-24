package com.mrfuzzihead.fuzziweatherplus.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureReading;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureState;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterClass;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;

public class MessageExposureSyncTest {

    private static final float EPSILON = 1.0E-5F;

    private static ExposureReading sampleReading(double wetness, double chill, double windBlock, ShelterClass shelter) {
        return new ExposureReading(
            new ExposureState(wetness, chill),
            12.5D,
            15.0D,
            7.5D,
            windBlock,
            0.4D,
            0.2D,
            0.9D,
            0.75D,
            shelter,
            0.06D,
            0.04D,
            0.5D);
    }

    @Test
    public void codecRoundTripsSnapshotFieldsAndFlags() {
        ExposureReading reading = sampleReading(0.6D, 0.3D, 0.8D, ShelterClass.GLASS);
        MessageExposureSync original = MessageExposureSync.snapshot(-1, 42, reading, true, true, true);
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        assertTrue("payload bytes=" + buffer.readableBytes(), buffer.readableBytes() < 512);

        MessageExposureSync decoded = new MessageExposureSync();
        decoded.fromBytes(buffer);

        assertEquals(MessageExposureSync.SYNC, decoded.action);
        assertEquals(-1, decoded.dimension);
        assertEquals(42, decoded.sequence);
        assertEquals(0.6F, decoded.wetness01, EPSILON);
        assertEquals(0.3F, decoded.chill01, EPSILON);
        assertEquals(12.5F, decoded.effectiveTemperatureC, EPSILON);
        assertEquals(15.0F, decoded.airTemperatureC, EPSILON);
        assertEquals(7.5F, decoded.exposedWindMps, EPSILON);
        assertEquals(0.8F, decoded.windBlock01, EPSILON);
        assertEquals(0.4F, decoded.sunDry01, EPSILON);
        assertEquals(0.2F, decoded.heatSource01, EPSILON);
        assertEquals(0.9F, decoded.precipitationIntensity01, EPSILON);
        assertEquals(ShelterClass.GLASS, decoded.shelterClass);
        assertEquals(0.06F, decoded.movementPenalty01, EPSILON);
        assertEquals(0.04F, decoded.miningPenalty01, EPSILON);
        assertTrue(decoded.effectsEnabled);
        assertTrue(decoded.localized);
        assertTrue(decoded.precipitating);
    }

    @Test
    public void codecRoundTripsClearPacket() {
        MessageExposureSync original = MessageExposureSync.clear(7, 99);
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        MessageExposureSync decoded = new MessageExposureSync();
        decoded.fromBytes(buffer);

        assertEquals(MessageExposureSync.CLEAR, decoded.action);
        assertEquals(7, decoded.dimension);
        assertEquals(99, decoded.sequence);
        assertEquals(ShelterClass.OPEN, decoded.shelterClass);
    }

    @Test
    public void nullReadingSnapshotProducesNeutralFields() {
        MessageExposureSync message = MessageExposureSync.snapshot(0, 1, null, false, false, false);
        ByteBuf buffer = Unpooled.buffer();
        message.toBytes(buffer);
        MessageExposureSync decoded = new MessageExposureSync();
        decoded.fromBytes(buffer);

        assertEquals(MessageExposureSync.SYNC, decoded.action);
        assertEquals(0.0F, decoded.wetness01, EPSILON);
        assertEquals(0.0F, decoded.exposedWindMps, EPSILON);
        assertEquals(ShelterClass.OPEN, decoded.shelterClass);
    }

    @Test
    public void invalidVersionAndActionAreRejected() {
        ByteBuf badVersion = Unpooled.buffer();
        badVersion.writeByte(2);
        assertDecodeThrows(badVersion);

        ByteBuf badAction = Unpooled.buffer();
        badAction.writeByte(MessageExposureSync.VERSION);
        badAction.writeByte(9);
        assertDecodeThrows(badAction);

        MessageExposureSync invalidOutgoing = new MessageExposureSync();
        invalidOutgoing.action = 9;
        assertEncodeThrows(invalidOutgoing);
    }

    @Test
    public void invalidShelterOrdinalIsRejected() {
        MessageExposureSync original = MessageExposureSync
            .snapshot(0, 1, sampleReading(0.5D, 0.2D, 0.4D, ShelterClass.OPEN), true, false, false);
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        // version(1) + action(1) + dimension(4) + sequence(4) + nine floats(36) = 46
        buffer.setByte(46, 99);
        assertDecodeThrows(buffer);
    }

    @Test
    public void invalidFloatFieldsAreClampedAndSanitized() {
        MessageExposureSync original = MessageExposureSync
            .snapshot(0, 1, sampleReading(0.5D, 0.2D, 0.4D, ShelterClass.SOLID), true, false, false);
        ByteBuf buffer = Unpooled.buffer();
        original.toBytes(buffer);
        buffer.setFloat(10, 2.5F); // wetness
        buffer.setFloat(14, -1.0F); // chill
        buffer.setFloat(18, Float.NaN); // effective temperature
        buffer.setFloat(22, Float.POSITIVE_INFINITY); // air temperature
        buffer.setFloat(26, -5.0F); // exposed wind
        buffer.setFloat(30, Float.NaN); // wind block
        buffer.setFloat(34, Float.POSITIVE_INFINITY); // sun dry
        buffer.setFloat(38, 1.5F); // heat source
        buffer.setFloat(42, -0.3F); // precipitation
        buffer.setFloat(47, Float.NaN); // movement penalty
        buffer.setFloat(51, 5.0F); // mining penalty

        MessageExposureSync decoded = new MessageExposureSync();
        decoded.fromBytes(buffer);

        assertEquals(1.0F, decoded.wetness01, EPSILON);
        assertEquals(0.0F, decoded.chill01, EPSILON);
        assertEquals(0.0F, decoded.effectiveTemperatureC, EPSILON);
        assertEquals(0.0F, decoded.airTemperatureC, EPSILON);
        assertEquals(0.0F, decoded.exposedWindMps, EPSILON);
        assertEquals(0.0F, decoded.windBlock01, EPSILON);
        assertEquals(0.0F, decoded.sunDry01, EPSILON);
        assertEquals(1.0F, decoded.heatSource01, EPSILON);
        assertEquals(0.0F, decoded.precipitationIntensity01, EPSILON);
        assertEquals(0.0F, decoded.movementPenalty01, EPSILON);
        assertEquals(1.0F, decoded.miningPenalty01, EPSILON);
    }

    private static void assertDecodeThrows(ByteBuf buffer) {
        try {
            new MessageExposureSync().fromBytes(buffer);
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }

    private static void assertEncodeThrows(MessageExposureSync message) {
        try {
            message.toBytes(Unpooled.buffer());
            throw new AssertionError("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // expected
        }
    }
}
