package com.mrfuzzihead.fuzziweatherplus.client.weather;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.weather.sim.CloudProxyGeometry;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoIntensity;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoProxyGeometry;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;

/** Verifies the production renderer selector uses M6.3c fidelity boxes only when enabled. */
public class WeatherRendererTornadoProxyTest {

    private static SyncedTornado tornado() {
        return new SyncedTornado(
            1L,
            2L,
            10.0D,
            -20.0D,
            3.0D,
            -1.0D,
            60.0D,
            TornadoStage.MATURE,
            0.8F,
            70.0F,
            110.0F,
            16.0F,
            -8.0F,
            0.9F,
            45.0F,
            70.0F,
            TornadoIntensity.EF3,
            true,
            2,
            0.35F,
            22.0F,
            45.0F);
    }

    @Test
    public void rendererUsesLegacyBoxesWhenFidelityDisabledAndTiltedMultiSegmentBoxesWhenEnabled() {
        SyncedTornado tornado = tornado();
        List<CloudProxyGeometry.Box> legacy = WeatherRenderer
            .tornadoBoxesFor(tornado, 64.0D, 184.0D, false, 5, 1.0D, 0.5D);
        List<CloudProxyGeometry.Box> expectedLegacy = TornadoProxyGeometry.boxesFor(tornado, 64.0D, 184.0D);
        assertEquals(expectedLegacy.size(), legacy.size());
        assertTrue(legacy.size() <= TornadoProxyGeometry.MAX_BOXES);

        List<CloudProxyGeometry.Box> fidelity = WeatherRenderer
            .tornadoBoxesFor(tornado, 64.0D, 184.0D, true, 7, 1.2D, 0.6D);
        assertTrue(fidelity.size() > legacy.size());
        assertTrue(fidelity.size() <= TornadoProxyGeometry.MAX_FIDELITY_BOXES);
        boolean debris = false;
        for (CloudProxyGeometry.Box box : fidelity) {
            assertTrue(Double.isFinite(box.x) && Double.isFinite(box.y) && Double.isFinite(box.z));
            assertTrue(box.sizeX > 0.0D && box.sizeY > 0.0D && box.sizeZ > 0.0D);
            if (box.part == CloudProxyGeometry.Part.DEBRIS_CLOUD) debris = true;
        }
        assertTrue("fidelity renderer path includes debris-cloud proxy", debris);
        assertEquals(
            fidelity.size(),
            WeatherRenderer.tornadoBoxesFor(tornado, 64.0D, 184.0D, true, 7, 1.2D, 0.6D)
                .size());
    }
}
