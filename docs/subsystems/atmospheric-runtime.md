# Pure-core atmospheric runtime

M2 adds one deterministic assembly for the backend atmosphere: `AtmosphericRuntime`. It owns the moving air masses,
fronts, pressure systems, moisture grid, cold pools, layered wind and convective environment, and advances them from
one clock and one time step. The storm simulation reads the composed sample from that assembly instead of assembling
its own climate view.

This file documents the pure-core assembly and the M3 adapter boundary. Client rendering details live in
`docs/subsystems/weather-runtime-prototype.md`.

## Ownership

| Field | Class | Role |
|---|---|---|
| Air masses | `AirMassField` | Moving circular air-mass regions and their type offsets. |
| Derived fronts | `AirMassFrontField` | Rebuilt from nearby cold/warm air-mass pairs. |
| Explicit fronts | `FrontField` | Authored or scenario fronts with movement, decay, occlusion and finite geometry. |
| Gust fronts | `ColdPoolFrontSource` | Narrow radial outflow boundary around each storm cold pool. |
| Pressure | `PressureField` | Additive moving high/low anomalies. |
| Wind | `PressureWindSource` + `LayeredWindSource` + `SynopticJetWindSource` | Geostrophic surface anomaly blended with the bounded M6.2b jet; optional pressure/season/intensity modulation, meander and vertical core weighting. |
| Jet/profile coupling | `JetStreamConfig`, `JetAwareAtmosphericProfileFactory`, `JetCoupledFrontSource` | Bounded jet tuning, optional coupled vertical sounding and jet-streak frontal lift; legacy defaults preserve M2 behavior. |
| Multi-level grid (M6.2c) | `AtmosphereGrid`, `AtmosphereGridConfig`, `BoundaryLayerConfig`, `GridStormInput` | Opt-in bounded 32x32x8 grid (max 64x64x8) with temperature/humidity/pressure/wind/cloud/cold-pool state, boundary layer/CIN, frontogenesis/jet lift/thermal wind, pressure steering and storm feedback; disabled by default. |
| Surface/terrain (M6.2d) | `SurfaceConfig`, `TerrainConfig`, `GridSurfaceProvider`, `GridSurfaceProperties`, `SurfaceType` | Opt-in radiation/energy balance, land/water/ice heat capacity, evapotranspiration, snow/albedo and terrain elevation/slope/orographic lift/rain shadow/blocking; disabled by default. `WorldSurfaceProvider` supplies read-only Minecraft terrain/land-cover data. |
| Hazards/warnings/verification (M6.2f) | `weather.hazard.*`, `Config.hazardConfig()`/`warningConfig()`/`verificationConfig()` | Opt-in pure-core observed hazard footprints/swaths, observed-hazard-only warning lifecycle, storm-only uncertainty windows and forecast/warning verification/hindcast; monitors consume existing runtime state without duplicate physics; disabled by default and no Minecraft sirens/damage/gameplay. |
| Lightning (M6.3a) | `LightningConfig`, `LightningModel`, `Storm`, `WeatherSimulation`, `StormEnvironment.graupelProxyAt` | Deterministic storm electrification/charge separation tied to updraft/ice/graupel/instability/moisture, IC/CC/CG strikes, inside-storm targeting, bounded geometry, snapshot persistence and storm-radius thunder truth; disabled master produces zero lightning. |
| Microphysics (M6.2e) | `MicrophysicsConfig`, `AtmosphereGrid.applyMicrophysics` | Opt-in bounded cloud liquid/ice, rain/snow/graupel proxies, autoconversion/accretion/riming/melting/freezing, sub-cloud evaporation, fallout/surface routing, reflectivity and freezing/snow-level proxies; disabled by default. |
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
9. wind: pressure-gradient surface wind blended with the upper jet (legacy band or `SynopticJetWindSource`), plus
gust-front radial wind. Enhanced jet mode also applies jet-boosted pressure coupling and jet-streak front-lift scaling.

The order is intentional. Storm outflow is applied after synoptic terms so a cold pool cools and stabilizes its own
environment without changing the synoptic background. `SIMPLE` mode uses the baseline wind and skips fronts, air
masses, pressure anomalies, advanced humidity and cold pools.

`Front.sample` now returns lift only near the front transition width. It no longer applies frontal lift across the
entire cold-side half-plane. This keeps moisture convergence, instability and storm initiation local to the boundary.

## Clock and step order

`advance(seconds)` splits work into fixed steps, one simulated second by default. Each step:

1. advances the simulated clock and world-tick equivalent; initializes the optional grid lazily on the first step;
2. advects air masses and explicit fronts with the current wind (time-aware sampling when the enhanced jet is active,
   legacy `t=0` sampling on the untouched default path);
3. merges colliding cold/warm fronts and rebuilds derived fronts;
4. advances pressure systems;
5. advances the moisture grid with the wind field;
6. advances the storm simulation and its shared cold pools;
7. removes storm-consumed moisture from the shared grid;
8. checks colliding outflow boundaries and can initiate a new cell on the boundary bridge;
9. when M6.2c grid is enabled, accumulates pending time and runs a bounded grid update every
   `grid.updateIntervalSeconds` with active-storm feedback inputs; `flushGrid()` applies any remaining pending interval.
   Inside the grid domain the grid is authoritative for climate samples/profiles/CAPE/CIN/lift; outside and when
   disabled the legacy analytic path answers. Automatic/collision initiation requires
   `StormEnvironment.allowsInitiationAt` from the grid cap/CIN proxy; explicit spawns bypass it.

The same clock feeds the storm environment through `ClimateStormEnvironment.WorldTimeSupplier`, so diurnal and
seasonal terms do not drift between the climate sample and the storm model.

## Convective diagnostics

`ClimateConvectiveEnvironment` builds an `AtmosphericProfile` at each point from the composed surface sample using
`StandardAtmosphericProfileFactory` (or `JetAwareAtmosphericProfileFactory` for enhanced jet configs), unless the
M6.2c grid is active inside its domain, in which case it uses the grid's 8-level profile (`grid.profileAt`) and derived
surface/diagnostic values:

- surface temperature, dew point, pressure and wind;
- constant environmental temperature lapse (default 8.0 K/km);
- dew-point lapse (default 2.0 K/km);
- exponential pressure scale height (default 8000 m);
- wind blended from the surface sample to the upper source; with M6.2b `verticalCoupling > 0` this uses the
  jet-core Gaussian weight and adds 9 km/12 km levels to expose upper-level shear/SRH to existing kinematics.

`ConvectiveDiagnostics` then returns LCL, CAPE, CIN, bulk shear and bulk Richardson number. The storm environment uses
the maximum of the climate instability proxy and the profile CAPE proxy, and selects the storm mode from the
profile CAPE/shear pair plus resolved front/outflow lift. `MULTICELL` and `SQUALL_LINE` are distinct envelopes;
the squall-line field is anisotropic and oriented across the wind. A one-entry cache prevents rebuilding the profile
several times for one storm query.

This is still a diagnostic sounding, not a forecast model. It has no ice phase, condensate loading or momentum
entrainment.

## Moisture

The default moisture grid covers 4 km by 4 km at 32 m resolution. The source target is the biome humidity plus a
contribution from local front lift. The grid advects with the same pressure/jet wind used by the rest of the runtime.
Storm moisture consumption remains inside `WeatherSimulation`; the grid supplies the environmental humidity sample.

The grid is finite. Samples outside it use edge cells. A future world adapter must size or tile the grid for its
simulation radius. Active storms call `consumeMoistureAt` through the storm environment, so their moisture demand is
removed from the shared grid rather than existing only inside the storm object.

## M3 adapter boundary

`ServerWeatherRuntime` drives one `AtmosphericRuntime` per dimension. The adapter seeds a small synoptic stage (two
air masses and a pressure couplet) so a fresh world already has a boundary to observe, then lets all fields move on
the shared clock.

The 2 Hz `MessageWeatherSync` payload carries:

- storm id, position, radius, intensity, precipitation type, mode, hail, elongation and orientation;
- up to 24 synced fronts;
- up to 24 cold pools;
- up to 12 pressure systems;
- up to 9 layered wind samples around observers;
- up to 16 recent lightning strikes.

The full moisture grid and the full storm simulation state are not sent. Client interpolation and presentation use
`ClientWeatherState`, `SyncedWeatherField` and `WeatherRenderer`.

The server uses a coarser 64 x 64 moisture lattice (64 m cells) than the pure-core test lab's 128 x 128 default. It
covers the local simulation area while keeping the adapter tick cost bounded.

## Tests

- `AtmosphericRuntimeTest` covers ownership and composition, pressure/wind coupling, `SIMPLE` baseline behavior, front
  moisture/lift, storm gust fronts, live convective diagnostics, bounded humidity, cold-front passage, air-mass
  convergence, and a two-run multi-hour determinism check.
- `BoundaryCollisionTest` covers deterministic initiation at colliding outflow boundaries, separation rejection,
  the minimum cooldown, and cooldown snapshot round-trip.
- `StormMoistureFeedbackTest` verifies that an active storm calls the environmental moisture sink.
- `AtmosphericRuntimeTest` also verifies synoptic snapshot/restore determinism, including derived fronts and moisture.
- `AtmosphereGridTest`, `AtmosphereGridPhysicsTest`, `AtmosphereGridRuntimeTest`, `AtmosphereGridPerformanceTest`
  and `ConfigGridMappingTest` cover the M6.2c multi-level grid, boundary/CIN, frontogenesis/jet/thermal-wind/pressure
  steering, storm feedback/recovery, snapshots, runtime integration, budgets and config mapping.
- `SurfaceRadiationTest`, `TerrainEffectsTest`, `SurfaceTerrainRuntimeTest` and `ConfigSurfaceTerrainMappingTest`
  cover M6.2d radiation/heat capacity/snow/moisture, terrain/orography/blocking, runtime config/provider/snapshots
  and config mapping.
- `HazardMonitorTest`, `WarningMonitorTest`, `ForecastUncertaintyEngineTest`, `VerificationMonitorTest`,
  `WeatherMonitorRuntimeTest`, `WeatherRuntimePersistenceTest`, `SirenWarningServiceTest`, `MessageWarningSyncTest`, `LightningModelTest`, `LightningStrikeFactoryTest`, `LightningSimulationTest`, `LightningPersistenceTest`, `LightningSyncCodecTest`, `ClientLightningStateTest`, `WeatherAppLightningTest`,
  `HazardVerificationPerformanceTest`, `ConfigHazardVerificationMappingTest` and `WeatherAppHazardVerificationTest`
  cover M6.2f observed hazards/swaths/expiry, warning lifecycle/honesty/cooldowns, uncertainty ordering,
  verification metrics/replay/snapshots, config mapping, app presets/formats and bounded performance.
- `MicrophysicsTest`, `MicrophysicsRuntimeTest` and `ConfigMicrophysicsMappingTest` cover M6.2e hydrometeor phases,
  processes, evaporation, surface routing, reflectivity/freezing levels, snapshots, runtime and config mapping.
- `JetStreamRuntimeCouplingTest` covers enhanced profile shear/kinematics, pressure coupling, front lift/advection,
  storm-response changes and seasonal runtime progression; `JetStreamConfigTest`/`SynopticJetWindSourceTest` cover
  geometry, modulation, clamps and legacy equivalence.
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
- The convective profile is a four-level diagnostic by default (six levels when vertical jet coupling is enabled),
  not a full sounding or microphysics model.
- `AtmosphericSnapshot` is an in-memory pure-core snapshot; M6.3 wires NBT persistence for full synoptic/grid state
  through `WeatherSavedData` version 4 (`WeatherNbtCodec`) with v1-v3 compatibility.

M6.2b adds the bounded `weather.jet` synoptic layer described above; it is still a design-level Gaussian band/wave
model, not primitive-equation fluid dynamics. M6.2c adds the opt-in bounded `weather.grid`/`weather.boundary` layer
(see `atmosphere-grid.md`); M6.2d adds opt-in `weather.surface`/`weather.terrain` coupling on that grid (see
`surface-terrain.md`). Default `enabled=false` and `ClimateMode.SIMPLE` preserve the legacy path. Remaining
grid gaps include non-conservative advection, single-column turbulence/boundary-layer closure, simplified
frontogenesis/thermal-wind formulas and no full grid client sync (M6.3 persists the grid snapshot in
`WeatherSavedData` v4 and syncs storm/atmosphere summaries plus bounded warnings/hazards). These are the remaining
M2/M6.2c gaps,
not hidden assumptions.

## M6.3 Minecraft integration

M6.3 adds `WeatherMonitorRuntime` and `ServerWeatherRuntime` wiring for the M6.2f monitors, version-4 full
`AtmosphericSnapshot`/grid/monitor NBT persistence (`WeatherSavedData`/`WeatherNbtCodec`), observed-warning siren
branch and `/fw` diagnostics, plus bounded client warning/hazard sync/HUD. See
[`docs/subsystems/minecraft-integration.md`](minecraft-integration.md) and
[`docs/M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md`](../M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md).

## M6.3a lightning runtime

M6.3a adds `AtmosphericRuntime.Builder.lightningConfig(...)` and `lightningTargetProvider(...)` passing the pure
`weather.lightning` model into `WeatherSimulation`; storms build electrification from updraft/hail/grid graupel,
produce deterministic IC/CC/CG strikes and expose electrified/charge/rate state for server truth, hazards, client sync
and WeatherApp. See [`docs/subsystems/lightning.md`](lightning.md).

## M6.3b coupled baroclinic dynamics and resolved-convection handoff

`AtmosphericRuntime` accepts opt-in `SynopticDynamicsConfig`, `ConservationConfig` and
`ResolvedConvectionConfig`. When synoptic dynamics are enabled, `BaroclinicModel.advance(...)` runs before synoptic
advection and mutates bounded pressure/front/air-mass anomalies through a deterministic wave/cyclone lifecycle;
`SynopticCoupledWindSource` adds bounded thermal-wind feedback to the runtime wind. `AtmosphericSnapshot` carries an
optional `BaroclinicModel.Snapshot` persisted by `WeatherNbtCodec` (`baroclinic` compound). The atmosphere grid receives
the conservation and resolved-convection configs; resolved candidates flow through `ClimateConvectiveEnvironment` to
`WeatherSimulation` and consumption debits the grid ledger. Disabled configs preserve legacy behavior. See
`docs/subsystems/baroclinic-conservation.md` for budget/closure and lifecycle details and
`docs/M6.3b_SYNOPTIC_BAROCLINIC_CONSERVATION_CHECKLIST.md` for tracked manual validation (not done).

## M6.3d backend seasons, regimes, ocean memory and hydrology

`AtmosphericRuntime` now holds the pure-time `SeasonTracker` (`seasonTracker()`/`seasonState()`), opt-in
`ClimateRegimeModel` (`climateRegimeConfig()`/`climateRegimeModel()`/`climateRegimeEnvelope()`), and passes
`OceanMemoryConfig`/`HydrologyConfig` into the atmosphere grid. `AtmosphericSnapshot` carries an optional
`ClimateRegimeModel.Snapshot` (NBT `climateRegime` compound), while grid ocean/hydrology state lives in the optional
grid `m63d` compound. When enabled, regime forcing updates grid tendencies and `WeatherSimulation` storm-frequency/
motion coupling; disabled defaults preserve legacy behavior. See
[`docs/subsystems/climate-regimes-ocean-hydrology.md`](climate-regimes-ocean-hydrology.md).

## M6.3e ensemble/assimilation/predictive monitoring

`ServerWeatherRuntime`/`WeatherMonitorRuntime` own an opt-in `ForecastAssimilationRuntime` constructed from
`weather.ensemble`, `weather.assimilation`, `weather.calibration` and `weather.predictive` configs, tick it with
simulated storm tracks when an observer is present, persist optional `m63e` NBT snapshots via `WeatherSavedData`, and
report bounded ensemble/assimilation/calibration/predictive diagnostics in `/fw weather status`. Pure backend only. See
`docs/subsystems/forecast-verification-assimilation.md`.
