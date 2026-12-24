package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

/**
 * How much the forecast actually knows.
 *
 * <ul>
 * <li>{@link #NOWCAST}: the track is simulated and is expected to reach the observer inside the requested horizon, so
 * bearing, range and ETA are measured claims.</li>
 * <li>{@link #OUTLOOK}: a storm is known but the forecast cannot claim a specific arrival time. This covers tracks
 * beyond the horizon and storms that are paused or offscreen.</li>
 * <li>{@link #UNKNOWN}: no trustworthy track was supplied.</li>
 * </ul>
 */
public enum ForecastBasis {

    NOWCAST,
    OUTLOOK,
    UNKNOWN
}
