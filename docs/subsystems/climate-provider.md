# Minecraft-independent climate core (Phase 1+)

This is the first climate seam for the weather backend. It is deliberately pure Java and does not know about
Minecraft worlds, biomes, chunks or rendering.

## Goal

Provide one physical point sample that every later weather layer can consume:

```text
biome baseline
+ elevation lapse
+ time-of-day
+ season (stubbed)
= ClimateSample
```

The provider now composes fronts, air masses, pressure systems, moving humidity and optional storm cold pools. The
remaining work is the full physical solver and the Minecraft/client adapters, not the basic seams.

## Core package

`com.mrfuzzihead.fuzziweatherplus.climate`

| Class | Responsibility |
|---|---|
| `BiomeClimate` | normalised biome temperature/rainfall plus elevation |
| `ClimateSource` | supplies a `BiomeClimate` at x/z |
| `ClimateSample` | immutable point sample in Celsius + humidity + elevation |
| `ClimateConfig` | physical mapping, lapse rate, diurnal/season amplitudes |
| `SeasonClock` / `SeasonService` | pure game-time → day/year/season phase and seasonal temperature/humidity offsets |
| `BoundaryLayer` / `BoundaryLayerSample` | optional surface heating, friction, humidity mixing and elevation exposure |
| `ClimateProvider` | combines source + config + season clock into a sample |
| `WindSource` | future wind/jet-stream seam |
| `SinusoidalWindSource` | temporary wind implementation retained from the prototype |
| `Humidity` | saturation vapour pressure, vapour pressure and mixing ratio |
| `Front` / `FrontField` | pure moving frontal boundary and additive anomaly field |
| `FrontSample` | temperature/humidity/pressure offsets, normalized lift and wind offsets from fronts |
| `AirMass` / `AirMassField` | moving circular air-mass regions with type-based offsets |
| `PressureSystem` / `PressureField` | moving high/low pressure anomalies |
| `JetStreamWindSource` | legacy pure fast-band wind prototype retained for compatibility |
| `JetStreamConfig` / `JetStreamSample` | bounded M6.2b jet tuning and immutable diagnostic sample |
| `SynopticJetWindSource` | bounded meandering/wave/pressure/season/intensity-modulated jet with vertical core weights |
| `JetCoupledFrontSource` | bounded jet-streak scaling of existing front lift |
| `JetAwareAtmosphericProfileFactory` | optional coupled vertical jet profile with 9 km/12 km levels |
| `PressureWindSource` | geostrophic pressure-gradient wind over a `PressureSource` |
| `PressureJetWindSource` | blends a surface wind and a jet, strengthening the jet near low pressure |
| `MoistureGrid` / `HumiditySource` | pure 2D semi-Lagrangian humidity transport and optional provider source |
| `LayeredWindSource` | blends a surface wind with a jet/upper wind |
| `AirMassFrontField` | derives finite straight fronts from nearby cold/warm air masses, with distance-based strength |
| `ColdPool` / `ColdPoolField` | storm-scale cold-pool anomaly; strongest pool wins and can be shared with `ClimateProvider` as storm outflow |
| `ColdPoolFrontSource` | narrow gust-front anomaly and outward radial wind at each cold-pool edge |
| `PolylineFrontSource` | finite-segment front chain and circular-arc factory for curved boundaries |
| `CompositeFrontSource` | additive composition of independent front sources |
| `Front` lifecycle | strength, age, decay, expiry, kind and occlusion merge; `FrontField` removes dead fronts |
| `Instability` | normalized warmth/moisture/low-pressure/lift proxy and a CAPE-like display value |
| `ClimateMode` | `SIMPLE` baseline vs `SIMULATION` advanced climate composition |
| `AtmosphericLevel` / `AtmosphericProfile` | pure sounding levels with interpolation and bulk shear |
| `ConvectiveDiagnostics` | simplified LCL/CAPE/CIN/bulk-Richardson parcel diagnostics with virtual-temperature buoyancy and entrainment |
| `StormModeSelector` / `ConvectiveStormEnvironment` | CAPE/shear storm-mode seam; SIMPLE forces single-cell |
| `StormEnvironment.frontLiftAt` | optional boundary-lift input used by lift-aware initiation |
| `StormClimateRuntime` | pure assembly of provider, shared cold pools, gust fronts and simulation |
| `AtmosphericRuntime` | M2/M6.2b assembly of air masses, fronts, pressure, moisture, layered/coupled jet wind, cold pools, convection and storms |
| `AtmosphericProfileFactory` / `StandardAtmosphericProfileFactory` | builds a sounding from one composed surface sample |
| `ClimateConvectiveEnvironment` | live LCL/CAPE/CIN/shear and storm-mode selection from that sounding |
| `ClimateStormEnvironment` wind | samples the provider wind, so gust fronts steer nearby storms |
| `ColdPoolField.influenceAt` / `inflowCutoffAt` | non-owning outflow overlap and wind-relative inflow cutoff |
| `AtmosphereGridConfig` / `BoundaryLayerConfig` / `AtmosphereGrid` | opt-in bounded multi-level grid, boundary layer/CIN, frontogenesis/jet lift/thermal wind, pressure steering and storm feedback (M6.2c) |
| `SurfaceConfig` / `TerrainConfig` / `GridSurfaceProvider` / `GridSurfaceProperties` / `SurfaceType` | opt-in surface radiation/energy/moisture/snow/albedo and terrain elevation/orography/blocking coupling (M6.2d) |
| `HazardConfig`/`WarningConfig`/`VerificationConfig` / `weather.hazard` | opt-in pure-core observed hazard footprints, observed-hazard warning lifecycle, storm-only uncertainty windows and verification/hindcast metrics (M6.2f) |
| `MicrophysicsConfig` / `AtmosphereGrid` microphysics | opt-in bounded hydrometeor/precipitation/reflectivity/evaporation/freezing-level proxies (M6.2e) |

`ClimateProvider` has no `net.minecraft` imports. The Minecraft adapter is separate.

`Front` is a straight moving boundary with a transition width and cold/warm temperature, humidity and pressure
offsets. Frontal lift is localized to the transition width; it is not applied across the whole cold-side half-plane.
`AirMassField` is a separate circular-region model: the strongest nearby air mass supplies its type-based
offset. `PressureField` combines moving high/low pressure anomalies additively. `ColdPoolField` is the storm-owned
outflow field: pass the filter to both `ClimateProvider` and `WeatherSimulation` and the provider adds the strongest
pool's temperature, humidity and pressure anomaly after the synoptic terms. These are composable pure-core
prototypes; none is yet a full meteorological solver.

The simulation always stores Celsius. `TemperatureUnit` converts at presentation/query boundaries. The default is
Fahrenheit for the player-facing experience; `/fw climate` uses that unit.

## Units and mapping

- temperature: **degrees Celsius internally**; Fahrenheit is a display/config unit
- humidity: normalized `0..1` (currently a rainfall proxy)
- dew point: degrees Celsius, computed with the Magnus approximation
- vapour pressure: hPa; mixing ratio: g/kg (Bolton saturation curve)
- pressure: hPa, standard-atmosphere approximation from elevation plus front anomalies
- wind: m/s from the `WindSource` seam
- elevation: metres/blocks
- time: world game ticks
- lapse rate: `°C/m`

The biome temperature is normalized `0..1` in 1.7.10. Phase 1 maps it through configurable
`Minimum Temperature Celsius` / `Maximum Temperature Celsius`:

```text
baseC = minC + biomeNormalizedTemperature × (maxC - minC)
```

Defaults are `-20` and `40 °C`.

Elevation:

```text
elevationOffsetC = (referenceElevation - elevation) × lapseRate
```

Diurnal:

```text
dayFraction = (worldTimeTicks % 24000) / 24000
diurnalOffsetC = diurnalAmplitude × sin(2π × dayFraction)
```

Season hook:

```text
spring = 0, summer = +amplitude, autumn = 0, winter = -amplitude
```

`Season Amplitude Celsius` defaults to `0` until a real calendar/season service is connected.

## Config

All values are live in the Forge `weather.climate` category:

| Config | Default |
|---|---:|
| `Climate Mode` | `SIMULATION` |
| `Minimum Temperature Celsius` | `-20` |
| `Maximum Temperature Celsius` | `40` |
| `Reference Elevation Meters` | `64` |
| `Lapse Rate Celsius Per Meter` | `0.0065` |
| `Diurnal Amplitude Celsius` | `4` |
| `Season Amplitude Celsius` | `0` |
| `Days Per Season` | `7` |
| `Season Humidity Amplitude` | `0` |
| `Southern Hemisphere` | `false` |
| `Temperature Unit` | `FAHRENHEIT` |
| `Sea Level Pressure HPA` | `1013.25` |

Invalid ranges fall back to `ClimateConfig.defaults()` with a warning.

M6.2d adds `weather.surface` and `weather.terrain` categories (disabled by default).

M6.2c adds `weather.grid` and `weather.boundary` categories (grid disabled by default; `ClimateMode.SIMPLE` bypasses). See
`docs/subsystems/atmosphere-grid.md` and `docs/CONFIGURATION.md` §5.3/§5.4.

M6.2b adds the live Forge `weather.jet` category (axis offset/direction/peak/width/wavelength/wave amplitude/phase
speed/meander, pressure-scale/coupling, seasonal/intensity modulation, southern hemisphere, vertical coupling/core,
front-lift coupling, max speed and cross-flow fraction). All values map through `Config.jetStreamConfig()` into
`JetStreamConfig`; defaults are legacy-equivalent to the original M2 jet band. See `docs/CONFIGURATION.md` §5.2.

## Minecraft adapter

`WorldClimateSource` reads:

- `BiomeGenBase.temperature` as normalized temperature;
- `BiomeGenBase.rainfall` as the humidity proxy;
- `World.getHeightValue(x, z)` as elevation.

`ClimateSample` also carries dew point, pressure and wind. The first wind source is still the sinusoidal placeholder.

It is used by the server runtime. The client uses the synced storm precipitation type rather than a local
per-column climate sample; syncing climate fields as well is future work.

## M2 pure-core runtime

`AtmosphericRuntime` is the pure-core M2 assembly. It owns moving air masses, derived and explicit fronts, pressure
systems, a moisture grid, layered pressure/jet wind, shared cold pools, a live convective environment and the storm
simulation. All fields advance from one clock and one fixed step, and `sample(x, z)` is the composed result used by the
storm model.

`SIMPLE` mode keeps the baseline wind and skips fronts, air masses, pressure anomalies, advanced humidity and cold
pools. `SIMULATION` mode uses the full composition.

The convective environment builds a four-level sounding from the composed sample with
`StandardAtmosphericProfileFactory`, then computes LCL, CAPE, CIN, bulk shear and storm mode. See
[`atmospheric-runtime.md`](atmospheric-runtime.md) for ownership, step order, tests and remaining gaps.

`AtmosphericRuntime` can instead build a `SynopticJetWindSource` from a non-default `JetStreamConfig`. Enhanced mode
uses time-aware air-mass/front advection, optionally wraps the front source in `JetCoupledFrontSource`, and builds
the convective profile with `JetAwareAtmosphericProfileFactory`; storm kinematics/SRH/Bunkers/evolution/tornado
forcing then consume the same coupled sounding without a second physics path.

`ClimateStormEnvironment` adapts `ClimateProvider` to the existing `StormEnvironment` contract:

- wind comes from `WindSource` (still sinusoidal);
- moisture is `0.15 + humidity × 0.8`;
- temperature is the provider’s normalized temperature for legacy `PrecipitationType` selection;
- climate time comes from a world-time supplier, not the weather simulation’s compressed time.

## Query command

```text
/fw climate
```

Prints the climate sample at the player: temperature/dew point in the configured unit plus Celsius when the display
unit is Fahrenheit, humidity, pressure, elevation and wind. The default display unit is Fahrenheit; set
`Temperature Unit=CELSIUS` for Celsius-only display.

## What this phase changes

- Rain/snow type and server truth use climate temperature rather than raw biome temperature.
- A storm's cold pool can cool, moisten and raise pressure in the shared climate sample, closing the first
  storm-to-environment feedback loop in pure core.
- Elevation now cools columns through the lapse rate.
- Time of day can change the effective temperature.
- Season amplitude is available but defaults to zero.
- The old `WorldStormEnvironment` adapter is removed.

## What this phase does not change

- Client-side type follows the synced server storm type. Server-only fronts/cold pools are not synced yet.
- `Climate Mode` is a live Forge config switch. Both sides read it locally; keep the client and server values equal. The
  server runtime passes the field to `ClimateProvider` and `WeatherSimulation`, so `SIMPLE` ignores cold-pool feedback.
- Season adaptation to SereneSeasons is not implemented.
- No full air-mass solver, curved fronts or pressure/wind coupling.
- `JetStreamWindSource` is a deterministic fast-band prototype.
- `PressureWindSource` provides a geostrophic pressure-gradient wind prototype; it is not yet connected to the
  Minecraft adapter, and it does not model latitude-dependent Coriolis beyond the configured parameter.
- Air masses/fronts/pressure systems are not yet wired into the Minecraft adapter or client sync.
- `MoistureGrid` is a transport prototype (semi-Lagrangian, normalized humidity), not a Kessler/cloud microphysics
  model, and is not yet wired into the runtime.
- The front field, `ColdPoolFrontSource` and `PolylineFrontSource` are pure core only; they are not yet wired into the
  Minecraft adapter or client sync. The pure `StormClimateRuntime` assembles the cold-pool parts for headless tests.
- CAPE/CIN/shear and CAPE/shear storm-mode selection exist in pure core; buoyancy uses virtual temperature and a
  configurable entrainment rate, but the Minecraft adapter still uses the climate-instability path and has not been
  switched to `ConvectiveStormEnvironment`.
- Storm strength/lifecycle use the moisture/lifecycle model plus climate instability, wind-relative cold-pool
  inflow cutoff and a strong-outflow lifetime collapse; not a full CAPE-driven lifecycle.
- Wind is still the sinusoidal placeholder.

These are the next phases; the point of Phase 1 is that they can now plug into one seam.

## Tests

- `ClimateProviderTest` / `ClimateProviderBoundaryLayerTest` — baseline, elevation lapse, diurnal cycle, season phases/offset, clamping and optional boundary-layer adjustment.
- `BoundaryLayerTest` — day heating, night cooling, friction, elevation exposure and drying.
- `HumidityTest` — saturation/vapour pressure, mixing ratio and sample fields.
- `FrontTest` / `ClimateFrontTest` / `PolylineFrontSourceTest` — frontal transition, finite endpoints, movement, additive anomalies, climate integration and arc segments.
- `AirMassTest` / `PressureFieldTest` — air-mass offsets, strongest-region selection, pressure signs, motion and combination.
- `JetStreamWindSourceTest` — legacy jet-core speed and cross-stream falloff.
- `AtmosphereGridTest` / `AtmosphereGridPhysicsTest` / `AtmosphereGridRuntimeTest` — multi-level grid storage,
  advection/snapshots/bounds, boundary layer/CIN, frontogenesis/jet lift/thermal wind, pressure steering, storm
  feedback/recovery and runtime domain/fallback behavior.
- `SynopticJetWindSourceTest` / `JetStreamConfigTest` — defaults/legacy equivalence, direction/axis/envelope,
  wave motion, meander, pressure/season/intensity modulation, caps, clamps and vertical weights.
- `JetStreamRuntimeCouplingTest` / `ConfigJetMappingTest` — runtime profile/shear/kinematics/front/storm response,
  seasonal progression and Forge jet config mapping.
- `PressureWindSourceTest` — perpendicular geostrophic wind, high/low sign flip and speed cap.
- `PressureJetWindSourceTest` — low-pressure jet strengthening and wind cap.
- `FrontLifecycleTest` — front decay, strength and expiry.
- `OcclusionTest` — cold/warm collision merges into an occluded front; same-kind fronts do not merge.
- `InstabilityTest` — warmth/moisture/pressure proxy ordering and CAPE-display conversion.
- `ClimateModeTest` — SIMPLE ignores advanced anomalies; default is SIMULATION.
- `SeasonServiceTest` — northern/southern phases, temperature amplitude and seasonal humidity offset.
- `ConvectiveDiagnosticsTest` — LCL, virtual-temperature moisture buoyancy, entrainment damping, stable-profile CAPE, interpolation and shear.
- `StormModeSelectorTest` / `ConvectiveStormEnvironmentTest` — CAPE/shear mode selection and SIMPLE-mode forcing.
- `StormClimateInfluenceTest` — unstable climate biases storm lifetime/intensity/radius upward within profile bounds
  and during the mature stage.
- `StormColdPoolIntegrationTest` — storm-owned cold pools follow/clear with storms and rebuild on snapshot restore.
- `ClimateStormEnvironmentTest` — climate instability reaches the storm environment.
- `MoistureGridTest` / `ClimateMoistureTest` — source relaxation, advection and climate humidity-source integration.
- `LayeredWindSourceTest` / `AirMassWindTest` — wind blending and wind-advected masses/fronts.
- `AirMassFrontFieldTest` / `FrontogenesisTest` — cross-front creation, finite boundaries, distance rejection and proximity-based strength.
- `ColdPoolTest` / `ClimateColdPoolTest` — cold-pool falloff, strongest-pool selection and temperate-column cooling.
- `ClimateProviderColdPoolTest` — storm outflow changes simulation samples but is ignored in SIMPLE mode.
- `ColdPoolFrontSourceTest` — gust-front ring falloff, strongest-edge selection, lift, radial wind, tuning and composite composition.
- `ClimateGustFrontTest` — a gust front sharpens the cold-pool edge, raises instability, adds wind and does not double-cool the center.
- `StormColdPoolIntegrationTest` — a storm's pool reaches a shared climate provider and the runtime can share its field.
- `StormClimateRuntimeTest` — gust fronts raise environmental instability and bias storm spawn at the pool edge; SIMPLE ignores them.
- `StormInitiationTest` — auto-spawn prefers a candidate with higher frontal/outflow lift.
- `StormOutflowCutoffTest` — another storm's outflow removes moisture, shortens lifetime and is weighted toward the upwind side.
- `TemperatureUnitTest` — Fahrenheit/Celsius, dew point and pressure formulas.
- `ClimateStormEnvironmentTest` — adapter temperature/humidity and cold-climate snow.
- `ConfigSimulationMappingTest` — Forge climate values map into `ClimateConfig`.
- Existing weather tests continue to use `ConstantStormEnvironment` for deterministic scenarios.

Run:

```text
./gradlew test --tests 'com.mrfuzzihead.fuzziweatherplus.climate.*'
```

## Performance notes

- `ClimateProvider` is pure arithmetic once the source returns.
- The current `WorldClimateSource` does one biome and one height lookup per sample; no chunk-wide scan.
- Future work: cache the coarse biome/elevation grid, sample between cells, and split climate sampling from the
  weather tick budget.

## M6.3 integration note

M6.3's server integration consumes existing `HazardConfig`/`WarningConfig`/`VerificationConfig` and synoptic/grid
state without changing the climate provider; `WeatherSavedData` v4 persists the complete `AtmosphericSnapshot`
(synoptic air masses/fronts/pressure/moisture/jet-coupled state) through `WeatherNbtCodec`. See
`docs/subsystems/minecraft-integration.md`.
