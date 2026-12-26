package com.mrfuzzihead.fuzziweatherplus.weather.lightning;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Immutable bounded branch of a deterministic lightning leader. */
public final class LightningBranch {

    public final List<LightningPoint> points;

    public LightningBranch(List<LightningPoint> points) {
        if (points == null || points.isEmpty()) {
            this.points = Collections.emptyList();
            return;
        }
        List<LightningPoint> copy = new ArrayList<LightningPoint>(Math.min(points.size(), 32));
        for (LightningPoint point : points) {
            if (point != null) copy.add(point);
            if (copy.size() >= 32) break;
        }
        this.points = Collections.unmodifiableList(copy);
    }

    public int pointCount() {
        return points.size();
    }
}
