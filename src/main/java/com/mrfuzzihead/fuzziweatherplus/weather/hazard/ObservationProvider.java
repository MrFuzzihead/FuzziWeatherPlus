package com.mrfuzzihead.fuzziweatherplus.weather.hazard;

import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;

/**
 * Pure assimilation observation/analysis-source seam. External implementations can supply real/reanalysis inputs;
 * no such datasets are bundled in this repository. Implementations must return deterministic bounded samples.
 */
public interface ObservationProvider {

    List<ObservationSample> observe(double nowSeconds, List<StormTrack> tracks);

    String sourceName();

    /** True when observations are deterministic synthetic/model-generated proxies rather than external real data. */
    boolean synthetic();
}
