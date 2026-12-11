package com.mrfuzzihead.fuzziweatherplus.climate;

/** Supplies the static biome/elevation baseline for a position. */
public interface ClimateSource {

    BiomeClimate sample(double x, double z);
}
