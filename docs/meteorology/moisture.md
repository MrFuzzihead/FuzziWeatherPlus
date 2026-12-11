# Moisture budget (checklist IDs: A1, G2)

## Rule
Convection needs low-level moisture, with sources (water, moist biomes, rain evaporation) and sinks (condensation,
precipitation, mixing with dry air). The prototype uses a single normalised moisture supply to make storms grow or
shrink; it is not a mixing-ratio or Kessler microphysics model.

## Sources
- https://www.noaa.gov/jetstream — fundamentals of moisture, instability and lift (S5 in the checklist; direct page
  may be unavailable via automated fetch).
- https://www.eoas.ubc.ca/books/Practical_Meteorology/mse3/Ch14-Tstorms.pdf — Stull, Ch. 14, moisture and storm
  thermodynamics (S7 in the checklist).
- `docs/WEATHER_METEOROLOGY_CHECKLIST.md` — A1, G2, F21.

## Equations and constants
| Quantity | Equation / value | Units | Source | Verified? |
|----------|------------------|-------|--------|-----------|
| Moisture state | normalized 0..1 | fraction | DESIGN | no (ASSUMPTION) |
| Source | `StormEnvironment.moistureSupplyAt` | normalized/s | DESIGN | no (ASSUMPTION) |
| Sink | `moistureConsumptionFactor × intensity` | normalized/s | DESIGN | no (ASSUMPTION) |
| Relaxation time | `moistureRelaxationSeconds` = 600 s | seconds | DESIGN | no (ASSUMPTION) |
| Radius moisture factor | 0.55 + 0.45 × moisture | multiplier | DESIGN | no (ASSUMPTION) |

## Common misconceptions this item must avoid
- A normalized 0..1 moisture budget is not a physical mixing ratio and must not be presented as one.
- Rain does not instantly refill moisture; the prototype's source represents environmental supply, not precipitation
  recycling.
- A dry storm can shrink and fade, but the prototype does not yet model evaporative cooling or cold pools.

## DESIGN (Minecraft mapping)
- `StormEnvironment` supplies a normalized moisture source at the storm position. A Minecraft adapter will derive
  it from water, biome humidity and possibly evapotranspiration; the core does not know biomes.
- Each storm integrates `(supply - 0.8 × intensity) × dt / 600` and clamps to 0..1. Moisture scales both radius and
  intensity, so dry environments produce visibly smaller/weaker storms.
- Simplifications/lost: no vapor/cloud/rain species, no saturation adjustment, no latent heat, no precipitation
  loading. Kessler-style warm-rain microphysics is a later step only if the field needs it.
- Config knobs: `moistureRelaxationSeconds`, `moistureConsumptionFactor`.

## Tests
- `StormLifecycleTest.dryEnvironmentProducesLessMoistureAndSmallerStorm`.
- `WeatherSimulationTest.noStormValuesAreNaNOrInfinite`.
