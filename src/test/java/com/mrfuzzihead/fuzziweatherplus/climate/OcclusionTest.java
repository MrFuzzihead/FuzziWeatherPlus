package com.mrfuzzihead.fuzziweatherplus.climate;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class OcclusionTest {

    @Test
    public void coldAndWarmFrontsMergeIntoAnOccludedFront() {
        FrontField field = new FrontField();
        field.add(new Front(0.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -10.0D, 0.0D, 0.0D, 0.0D, 0.0D, 1.0D));
        field.add(
            new Front(10.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -10.0D, 0.0D, 0.0D, 0.0D, 0.0D, 1.0D, FrontKind.WARM));

        field.mergeCollidingFronts(100.0D);

        assertEquals(
            1,
            field.fronts()
                .size());
        assertEquals(
            FrontKind.OCCLUDED,
            field.fronts()
                .get(0)
                .kind());
    }

    @Test
    public void sameKindFrontsDoNotOcclude() {
        FrontField field = new FrontField();
        field.add(new Front(0.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -10.0D, 0.0D, 0.0D, 0.0D, 0.0D, 1.0D));
        field.add(new Front(0.0D, 0.0D, 1.0D, 0.0D, 100.0D, 0.0D, -10.0D, 0.0D, 0.0D, 0.0D, 0.0D, 1.0D));

        field.mergeCollidingFronts(100.0D);

        assertEquals(
            2,
            field.fronts()
                .size());
    }
}
