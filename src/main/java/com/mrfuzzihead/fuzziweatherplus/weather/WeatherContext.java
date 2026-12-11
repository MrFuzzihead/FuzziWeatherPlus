package com.mrfuzzihead.fuzziweatherplus.weather;

import java.util.Arrays;

import net.minecraft.world.World;

/**
 * Thread-local “currently ticking object” position.
 *
 * <p>
 * The vanilla weather API is global ({@code world.isRaining()} has no position). Most gameplay mods check rain
 * from inside a tile/entity/block tick, where a position is implicit. While such a tick runs we push the object's
 * position here; {@code World.isRaining()}/{@code getRainStrength()} can then answer from the local weather field.
 * Outside a positioned tick they fall back to the global policy.
 * </p>
 *
 * <p>
 * The stack is per-thread and preallocated; push/pop does not allocate in normal use. Contexts are only pushed
 * while local weather is active, so clear weather adds no overhead.
 * </p>
 */
public final class WeatherContext {

    private static final ThreadLocal<State> STATE = new ThreadLocal<State>() {

        @Override
        protected State initialValue() {
            return new State();
        }
    };

    private WeatherContext() {}

    public static void push(World world, double x, double y, double z) {
        if (world == null) return;
        State state = STATE.get();
        if (state.depth == state.stack.length) state.grow();
        Context context = state.stack[state.depth];
        if (context == null) {
            context = new Context();
            state.stack[state.depth] = context;
        }
        context.world = world;
        context.x = x;
        context.y = y;
        context.z = z;
        state.depth++;
    }

    public static void pop() {
        State state = STATE.get();
        if (state.depth > 0) state.depth--;
    }

    /** Drops every context on the current thread. Test/debug cleanup only. */
    public static void clear() {
        STATE.get().depth = 0;
    }

    public static boolean isPositioned(World world) {
        return current(world) != null;
    }

    public static World currentWorld() {
        State state = STATE.get();
        if (state.depth == 0) return null;
        Context context = state.stack[state.depth - 1];
        return context == null ? null : context.world;
    }

    public static double currentX() {
        State state = STATE.get();
        if (state.depth == 0) return 0.0D;
        Context context = state.stack[state.depth - 1];
        return context == null ? 0.0D : context.x;
    }

    public static double currentZ() {
        State state = STATE.get();
        if (state.depth == 0) return 0.0D;
        Context context = state.stack[state.depth - 1];
        return context == null ? 0.0D : context.z;
    }

    /**
     * @return the local field intensity at the current ticking object's position, or 0 when there is no context
     */
    public static float intensityAtCurrent(World world) {
        Context context = current(world);
        return context == null ? 0.0F : WeatherTruth.getIntensityAt(world, context.x, context.z);
    }

    public static boolean isThunderingAtCurrent(World world) {
        Context context = current(world);
        return context != null && WeatherTruth.isThunderingAt(world, context.x, context.z);
    }

    public static float thunderStrengthAtCurrent(World world) {
        Context context = current(world);
        return context == null ? 0.0F : WeatherTruth.getThunderStrengthAt(world, context.x, context.z);
    }

    private static Context current(World world) {
        if (world == null) return null;
        State state = STATE.get();
        if (state.depth == 0) return null;
        Context context = state.stack[state.depth - 1];
        return context != null && context.world == world ? context : null;
    }

    private static final class State {

        private Context[] stack = new Context[8];
        private int depth;

        private void grow() {
            stack = Arrays.copyOf(stack, stack.length * 2);
        }
    }

    private static final class Context {

        private World world;
        private double x;
        private double y;
        private double z;
    }
}
