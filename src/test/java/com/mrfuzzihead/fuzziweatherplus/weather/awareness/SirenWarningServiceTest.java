package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardSeverity;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardType;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningState;

public class SirenWarningServiceTest {

    private static WarningAlert warning(long id, double x, double z, double radius, boolean active, double expires,
        long issued) {
        return new WarningAlert(
            id,
            HazardType.DOWNBURST_WIND,
            HazardSeverity.SEVERE,
            WarningState.ISSUED,
            0.8D,
            x,
            z,
            radius,
            null,
            null,
            issued,
            issued,
            expires,
            active,
            id,
            id,
            -1L,
            0,
            "Observed downburst_wind hazard; confidence 0.80; hazard id " + id + ".");
    }

    @Test
    public void selectsNearestActiveObservedWarningWhoseFootprintReachesSirenRange() {
        double oldRadius = Config.sirenRadiusBlocks;
        try {
            Config.sirenRadiusBlocks = 200.0D;
            WarningAlert expired = warning(1L, 10.0D, 0.0D, 50.0D, true, 5.0D, 0L);
            WarningAlert far = warning(2L, 500.0D, 0.0D, 50.0D, true, 100.0D, 0L);
            WarningAlert touching = warning(3L, 240.0D, 0.0D, 50.0D, true, 100.0D, 0L);
            WarningAlert nearest = warning(4L, 80.0D, 0.0D, 30.0D, true, 100.0D, 0L);
            WarningAlert selected = SirenWarningService
                .selectObservedWarning(Arrays.asList(expired, far, touching, nearest), 10.0D, 0.0D, 0.0D);
            assertEquals(4L, selected.id);
            assertEquals(
                3L,
                SirenWarningService.selectObservedWarning(Collections.singletonList(touching), 10.0D, 0.0D, 0.0D).id);
            assertNull(SirenWarningService.selectObservedWarning(Arrays.asList(expired, far), 10.0D, 0.0D, 0.0D));
            assertNull(SirenWarningService.selectObservedWarning(null, 10.0D, 0.0D, 0.0D));
        } finally {
            Config.sirenRadiusBlocks = oldRadius;
        }
    }

    @Test
    public void formatsObservedWarningMessageWithBoundedMetricsAndNoTornadoPrediction() {
        WarningAlert warning = warning(7L, 100.0D, 0.0D, 60.0D, true, 160.0D, 10L);
        String message = SirenWarningService.formatObservedWarningMessage(warning, 100.0D, 0.0D, 0.0D, 40.0D);
        assertTrue(message.startsWith("Siren: DOWNBURST_WIND SEVERE observed warning"));
        assertTrue(message.contains("confidence 80%"));
        assertTrue(message.contains("bearing 90°"));
        assertTrue(message.contains("range 100m"));
        assertTrue(message.contains("expires in 120s"));
        assertFalse(
            message.toLowerCase()
                .contains("tornado"));
        assertTrue(
            SirenWarningService.formatObservedWarningMessage(null, 0.0D, 0.0D, 0.0D, 0.0D)
                .contains("no active observed warning"));
    }
}
