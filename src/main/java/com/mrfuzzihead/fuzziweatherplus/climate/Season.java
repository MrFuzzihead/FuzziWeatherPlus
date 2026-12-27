package com.mrfuzzihead.fuzziweatherplus.climate;

/** Pure calendar season name used by the M6.3d backend tracker; no gameplay or crop behavior is attached. */
public enum Season {

    SPRING("Spring"),
    SUMMER("Summer"),
    FALL("Fall"),
    WINTER("Winter");

    private final String displayName;

    Season(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }

    public int index() {
        return ordinal();
    }

    public static Season fromIndex(int index) {
        int wrapped = index % values().length;
        if (wrapped < 0) wrapped += values().length;
        return values()[wrapped];
    }
}
