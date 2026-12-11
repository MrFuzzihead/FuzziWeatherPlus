package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class JetStreamWindSourceTest {

    @Test
    public void jetCoreIsFasterThanTheFarField() {
        JetStreamWindSource wind = new JetStreamWindSource(2.0D, 1.0D, 20.0D, 0.0D, 100.0D, 1000.0D, 4.0D);

        double core = wind.windXMps(0.0D, 0.0D, 0.0D);
        double far = wind.windXMps(0.0D, 1000.0D, 0.0D);

        assertTrue(core > far);
        assertTrue(far >= 1.0D);
        assertTrue(wind.windZMps(0.0D, 0.0D, 0.0D) > wind.windZMps(0.0D, 1000.0D, 0.0D));
    }
}
