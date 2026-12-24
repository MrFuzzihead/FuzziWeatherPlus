package com.mrfuzzihead.fuzziweatherplus.weather.exposure;

/** Pure snow placement, layering and melt rules. */
public final class SnowRules {

    public static final int MIN_META = 0;
    public static final int MAX_META = 7;
    public static final int PLACED_META = 0;
    public static final int DEPLETED_META = -1;
    public static final int MIN_PLACE_LIGHT = 10;

    public enum Action {
        NONE,
        PLACE,
        INCREMENT,
        DECREMENT,
        MELT
    }

    private SnowRules() {}

    public static boolean canPlace(boolean targetAir, boolean supportValid, boolean skyExposed, int blockLight) {
        return targetAir && supportValid && skyExposed && blockLight < MIN_PLACE_LIGHT;
    }

    public static boolean canIncrement(boolean snowLayer, int meta) {
        return snowLayer && meta >= MIN_META && meta < MAX_META;
    }

    public static int nextPlacedMeta() {
        return PLACED_META;
    }

    public static int nextIncrementedMeta(int meta) {
        int clamped = Math.max(MIN_META, Math.min(MAX_META, meta));
        return clamped >= MAX_META ? MAX_META : clamped + 1;
    }

    public static int nextDecrementedMeta(int meta) {
        int clamped = Math.max(MIN_META, Math.min(MAX_META, meta));
        return clamped <= MIN_META ? DEPLETED_META : clamped - 1;
    }

    public static int nextMeltedMeta(int meta) {
        return nextDecrementedMeta(meta);
    }

    public static boolean isPlacementAction(Action action) {
        return action == Action.PLACE || action == Action.INCREMENT;
    }

    public static boolean isMeltAction(Action action) {
        return action == Action.DECREMENT || action == Action.MELT;
    }

    /**
     * Chooses the snow accumulation action for one target column.
     *
     * @param targetAir    target block is air
     * @param targetSnow   target block is a snow layer
     * @param supportValid block below can support snow
     * @param skyExposed   column has open sky
     * @param blockLight   block light level at the target
     * @param currentMeta  metadata of the existing snow layer
     * @return PLACE, INCREMENT or NONE
     */
    public static Action placementAction(boolean targetAir, boolean targetSnow, boolean supportValid,
        boolean skyExposed, int blockLight, int currentMeta) {
        if (!skyExposed || blockLight >= MIN_PLACE_LIGHT || !supportValid) {
            return Action.NONE;
        }
        if (targetAir) {
            return Action.PLACE;
        }
        if (canIncrement(targetSnow, currentMeta)) {
            return Action.INCREMENT;
        }
        return Action.NONE;
    }

    /**
     * Chooses the snow removal action for one target column.
     *
     * @param snowLayer                 target block is a snow layer
     * @param meta                      metadata of the existing snow layer
     * @param temperatureCelsius        ambient temperature
     * @param minMeltTemperatureCelsius temperature at or above which melt is allowed
     * @return MELT when the base layer should be removed, DECREMENT when it loses one layer, else NONE
     */
    public static Action meltAction(boolean snowLayer, int meta, double temperatureCelsius,
        double minMeltTemperatureCelsius) {
        if (!snowLayer) {
            return Action.NONE;
        }
        if (Double.isNaN(temperatureCelsius) || Double.isInfinite(temperatureCelsius)) {
            return Action.NONE;
        }
        if (temperatureCelsius < minMeltTemperatureCelsius) {
            return Action.NONE;
        }
        if (meta <= MIN_META) {
            return Action.MELT;
        }
        return Action.DECREMENT;
    }

    public static boolean canMelt(boolean snowLayer, double temperatureCelsius, double minMeltTemperatureCelsius) {
        return meltAction(snowLayer, MIN_META, temperatureCelsius, minMeltTemperatureCelsius) == Action.MELT;
    }
}
