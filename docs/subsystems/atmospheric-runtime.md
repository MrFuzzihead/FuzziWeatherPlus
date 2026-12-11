# Pure-core atmospheric runtime

M2 adds one deterministic assembly for the backend atmosphere: `AtmosphericRuntime`. It owns the moving air masses,
fronts, pressure systems, moisture grid, cold pools, layered wind and convective environment, and advances them from
one clock and one time step. The storm simulation reads the composed sample from that assembly instead of assembling
its own climate view.

This file documents the pure-core milestone. It does not describe a Minecraft adapter, packets or rendering.

## Ownership

| Field | Class | Role |
|---|---|---|
| Air masses | `AirMassField` | Moving circular air-mass regions and their type offsets. |
| Derived fronts | `AirMassFrontField` | Rebuilt from nearby cold/warm air-mass pairs. |
| Explicit fronts | `FrontField` | Authored or scenario fronts with movement, decay, occlusion and finite geometry. |
| Gust fronts | `ColdPoolFrontSource` | Narrow radial outflow boundary around each storm cold pool. |
| Pressure | `PressureField` | Additive moving high/low anomalies. |
| Wind | `PressureWindSource` + `LayeredWindSource` | Geostrophic surface anomaly blended with an upper jet. |
| Moisture | `MoistureGrid` | Semi-Lagrangian humidity transport with a front-aware source target and storm sink. |
| Cold pools | `ColdPoolField` | Shared by climate and storm simulation; outflow edges extend beyond the precipitation radius by default (1.25x). |
| Convection | `ClimateConvectiveEnvironment` | Live sounding, LCL, CAPE/CIN, shear and mode selection. |
| Storms | `WeatherSimulation` | Spawn, lifecycle, merging, outflow cutoff and cold-pool updates. |

`AtmosphericRuntime` is pure Java. The package has no `net.minecraft` imports.

## Composition order

`ClimateProvider` composes a point sample in this order:

1. biome baseline temperature and humidity;
2. elevation lapse and diurnal/season offsets;
3. air-mass anomaly;
4. explicit and derived front anomalies;
5. pressure anomaly;
6. shared storm cold-pool anomaly;
7. moisture-grid humidity plus frontal/air-mass/outflow humidity terms;
8. boundary-layer adjustment;
9. wind: pressure-gradient surface wind blended with the upper jet, plus gust-front radial wind.

The order is intentional. Storm outflow is applied after synoptic terms so a cold pool cools and stabilizes its own
environment without changing the synoptic background. `SIMPLE` mode uses the baseline wind and skips fronts, air
masses, pressure anomalies, advanced humidity and cold pools.

`Front.sample` now returns lift only near the front transition width. It no longer applies frontal lift across the
entire cold-side half-plane. This keeps moisture convergence, instability and storm initiation local to the boundary.

## Clock and step order

`advance(seconds)` splits work into fixed steps, one simulated second by default. Each step:

1. advances the simulated clock and world-tick equivalent;
2. advects air masses and explicit fronts with the current wind;
3. merges colliding cold/warm fronts and rebuilds derived fronts;
4. advances pressure systems;
5. advances the moisture grid with the wind field;
6. advances the storm simulation and its shared cold pools;
7. removes storm-consumed moisture from the shared grid;
8. checks colliding outflow boundaries and can initiate a new cell on the boundary bridge.

The same clock feeds the storm environment through `ClimateStormEnvironment.WorldTimeSupplier`, so diurnal and
seasonal terms do not drift between the climate sample and the storm model.

## Convective diagnostics

`ClimateConvectiveEnvironment` builds an `AtmosphericProfile` at each point from the composed surface sample using
`StandardAtmosphericProfileFactory`:

- surface temperature, dew point, pressure and wind;
- constant environmental temperature lapse (default 8.0 K/km);
- dew-point lapse (default 2.0 K/km);
- exponential pressure scale height (default 8000 m);
- wind blended from the surface sample to the upper source.

`ConvectiveDiagnostics` then returns LCL, CAPE, CIN, bulk shear and bulk Richardson number. The storm environment uses
the maximum of the climate instability proxy and the profile CAPE proxy, and selects the storm mode from the profile
CAPE/shear pair. A one-entry cache prevents rebuilding the profile several times for one storm query.

This is still a diagnostic sounding, not a forecast model. It has no ice phase, condensate loading or momentum
entrainment.

## Moisture

The default moisture grid covers 4 km by 4 km at 32 m resolution. The source target is the biome humidity plus a
contribution from local front lift. The grid advects with the same pressure/jet wind used by the rest of the runtime.
Storm moisture consumption remains inside `WeatherSimulation`; the grid supplies the environmental humidity sample.

The grid is finite. Samples outside it use edge cells. A future world adapter must size or tile the grid for its
simulation radius. Active storms call `consumeMoistureAt` through the storm environment, so their moisture demand is
removed from the shared grid rather than existing only inside the storm object.

## Tests

- `AtmosphericRuntimeTest` covers ownership and composition, pressure/wind coupling, `SIMPLE` baseline behavior, front
  moisture/lift, storm gust fronts, live convective diagnostics, bounded humidity, cold-front passage, air-mass
  convergence, and a two-run multi-hour determinism check.
- `BoundaryCollisionTest` covers deterministic initiation at colliding outflow boundaries, separation rejection,
  the minimum cooldown, and cooldown snapshot round-trip.
- `StormMoistureFeedbackTest` verifies that an active storm calls the environmental moisture sink.
- `AtmosphericRuntimeTest` also verifies synoptic snapshot/restore determinism, including derived fronts and moisture.
- Existing climate tests cover the individual front, air-mass, pressure, moisture, wind, profile and diagnostics
  classes.
- Existing storm tests cover cold-pool sharing, outflow cutoff, initiation lift bias and merge behavior.

Run:

```text
./gradlew test --tests 'com.mrfuzzihead.fuzziweatherplus.weather.sim.AtmosphericRuntimeTest'
./gradlew test --tests 'com.mrfuzzihead.fuzziweatherplus.climate.*'
./gradlew check
```

## Known gaps

- Derived fronts have tracked pair identity, age, formation and decay, but occlusion is still a geometric cold/warm
  merge, not a full frontogenesis solver.
- Pressure systems move on their own velocity; they are not yet advected or mass-balanced with the wind.
- The moisture source uses local front lift and a storm sink, but no convergence-divergence mass balance.
- The convective profile is a four-level diagnostic, not a full sounding or microphysics model.
- `AtmosphericSnapshot` is an in-memory pure-core snapshot. NBT persistence for synoptic fields is not wired yet.

These are the remaining M2 gaps, not hidden assumptions.
