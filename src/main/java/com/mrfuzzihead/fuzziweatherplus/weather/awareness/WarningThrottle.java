package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import java.util.HashMap;
import java.util.Map;

/** Deterministic per-key cooldown used by siren blocks and warning messages. */
public final class WarningThrottle {

    private final Map<String, Long> lastTrigger = new HashMap<String, Long>();

    public boolean shouldTrigger(String key, long nowTicks, long cooldownTicks) {
        if (key == null || cooldownTicks < 0L) return false;
        Long last = lastTrigger.get(key);
        if (last != null && nowTicks - last < cooldownTicks) return false;
        lastTrigger.put(key, nowTicks);
        return true;
    }

    public void clear() {
        lastTrigger.clear();
    }

    public int size() {
        return lastTrigger.size();
    }
}
