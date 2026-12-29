# Weather simulation prototype 1

Status: headless field/lifecycle lab, not integrated with Minecraft.

This prototype answers the next architectural question after the compatibility probe:

> Can a small set of smooth, moving storm objects produce believable growth, lifecycle, motion, overlapping
> precipitation and mergers without a per-block simulation?

It deliberately has **no Minecraft imports**. The world adapter, persistence, networking and renderer come later.

Meteorology tracking: `docs/meteorology/STATUS.md`; source notes: `docs/meteorology/lifecycle.md`,
`merging.md`, `moisture.md`. Every knob, default and tuning recipe is in `docs/CONFIGURATION.md`.

## Package

`com.mrfuzzihead.fuzziweatherplus.weather.sim`

| Class | Responsibility |
|---|---|
| `WeatherSimulation` | deterministic spawn, tick, merge, despawn and event log |
| `Storm` | position, motion, radius, intensity, moisture and three-stage lifecycle |
| `WeatherField` | smooth point sampling over active storms |
| `FieldSample` | immutable sample: precipitation intensity, cloud cover, steering vector, dominant storm |
| `StormProfile` | real-world lifetime and DESIGN radius/intensity envelopes |
| `StormEnvironment` | wind and moisture inputs (no world/biome knowledge) |
| `SimulationConfig` | time scale, motion scale, merge threshold, caps and spawn cadence |
| `SeededRandom` | SplitMix64 deterministic random stream |

## What it proves

- Multiple storms coexist and sample without summing precipitation past 1.0.
- Storms have a forming → mature → dissipating lifecycle with real-world duration envelopes.
- Mature storms visibly grow and shrink.
- Storms move with an environmental wind, with a playable speed cap.
- Overlapping storms merge into one mass-weighted object and log the event.
- Same seed and same call sequence produce identical state.
- Field sampling and lifecycle updates stay inside a loose headless budget.

## What it does not prove

- CAPE, CIN, shear, helicity, cold pools, downdrafts or microphysics.
- Environment-selected storm modes, multicells and supercells. Prototype 1 uses ordinary single cells only.
- Upwind formation relative to players.
- Offscreen interest management, chunk unload, persistence or multiplayer sync.
- Client rendering, interpolation or visual smoothness.
- Merger outcomes that weaken a storm. The prototype only combines.
- Radar/reflectivity or calibrated microphysics; later M6.1/M6.2a slices add bounded hook/rotation, hail,
  lightning and tornado proxies as documented below, not full solvers.

These are the explicit hand-offs to prototypes 2 and 3.

## Time and space scaling

`StormProfile` stores the real-world envelope: ordinary single cells 20–30 minutes. Supercells were deliberately
excluded from prototype 1; M6.1 later adds bounded supercell dynamics, rotation proxies, splitting and placeholder
geometry (see below).

`SimulationConfig.secondsPerTick` converts game ticks to simulated seconds. Default is **0.05 simulated seconds per
game tick (1:1 real time)**:

- 25-minute single cell → 1,500 simulated seconds → 25 real minutes → 30,000 game ticks.

A pack can raise `secondsPerTick` to compress storms. This is a DESIGN choice; the owner should confirm the default.

Motion uses `motionScale = 0.15` and a `3.0` blocks/second cap. A 10 m/s wind becomes 1.5 blocks/s. This is
deliberately slower than physical advection so a storm does not outrun a player, and it gives a 25-minute cell
roughly 2.25–4.5 km of travel.

## How to run

Unit tests:

```text
./gradlew test --tests 'com.mrfuzzihead.fuzziweatherplus.weather.sim.*'
```

Trace lab:

```text
./gradlew weatherLab --args="--minutes=120 --seed=42"
```

Options: `--minutes`, `--step`, `--extent`, `--seed`. The lab prints storm counts, an ASCII field and merge/despawn
events. It uses a spatially varying wind (`GradientStormEnvironment`) so storms in different places can converge;
this is a lab aid, not a climate model. It is diagnostic only; it is not a renderer.

## Observed in the first lab runs

With default settings, seed 42, eight-storm cap, 5-minute spawn cadence:

- the first storms arrive within the first few simulated minutes;
- single cells grow and dissipate inside their ~20–30 minute windows;
- mature radius pulses are visible in the trace;
- mergers are uncommon but do occur when systems drift into contact; over a 180-minute seed-42 run the lab
  produced two mergers;
- dry storms can trigger a shorter dissipation tail than wet storms;
- storms can drift beyond a fixed ASCII extent because the prototype has no world bounds or player interest model.

That last observation is intentional: interest management belongs to the server adapter, not this lab.

## M6.1 supercell core

M6.1 extends the pure simulation with a bounded supercell core rather than a full severe-weather solver:

- `VerticalWindProfile`, `WindVector`, `StormKinematics` and `StormMotion` provide vertical wind-profile
  diagnostics, 0-6 km bulk shear/directional turning and Bunkers right/left mover motion with legacy fallback when a
  usable vertical profile is absent.
- `MoverHand` and `StormRotation` model the rotating updraft lifecycle and bounded morphology proxies: occlusion,
  hook echo, RFD notch, wall cloud, inflow/outflow and overshooting top.
- `SupercellSplitPolicy`, `Storm.processSplitRequests` and `Storm.createSplitChild` create deterministic opposite-hand
  split children subject to generation, per-storm, cooldown and field-room caps.
- `SupercellProxyGeometry` turns synced supercell scalars into bounded placeholder boxes over the existing cloud
  proxy schematic. It is placeholder geometry, not final art.
- `StormTrackFactory`, `WeatherReportFactory`, `WeatherScenarioRunner` and the formatter expose supercell metrics in
  awareness reports while preserving legacy output for rows without supercell metrics.

Assumptions and simplifications:

- `StormRotation` is a first-order state machine with fixed relaxation/forcing heuristics, not a 3D fluid solver.
- Morphology scalars affect placeholder geometry and diagnostics only; they do not change precipitation sampling.
- Bunkers motion is multiplied by `motionScale` and capped by `maxMotionBlocksPerSecond` like existing drift.
- Split outcomes are deterministic; no random stream consumption is added.
- No LP/HP/classic subtype split, kidney-bean echo, radar reflectivity field or full cyclic-mesocyclone climatology.

Out of scope for M6.1: barometer/siren warning redesign, full 3D solver, calibrated microphysics and final art.
`ForecastEngine` preserves straight-line ETA/hazard math and never forecasts splitting or occlusion. Configuration
lives under `weather.supercell`; see `docs/CONFIGURATION.md` and `docs/M6.1_SUPERCELL_CORE_CHECKLIST.md`. M6.2a
later adds a bounded deterministic tornado core as described next; warnings/hazards/damage/gameplay remain deferred
to M6.3.

## M6.2a tornado core

M6.2a extends the pure simulation with a bounded, deterministic tornado core, not a vortex solver or damage model:

- `Tornado`, `TornadoStage`, `TornadoIntensity`, `TornadoMotion` and `TornadoProxyGeometry` provide a first-order
  lifecycle/motion proxy, wind-speed-derived EF presentation classes and placeholder funnel boxes.
- `TornadoForcing` and `Tornadogenesis` compute bounded forcing/eligibility and deterministic dwell/cooldown/
  hysteresis with per-storm, per-supercell and global caps. No random numbers are consumed.
- `WeatherSimulation.processTornadoes` / `processTornadoGenesis` update linked tornados, log
  `TORNADO_GENESIS`/`TORNADO_STAGE`/`TORNADO_DISSIPATED`, pause offscreen tornados with paused parents and expose
  `tornados()`, `snapshot()`/`restore()` and debug `spawnTestTornado`/`forceTornadoGenesis` hooks.
- `TornadoTrack`/`TornadoTrackFactory` and `WeatherReport.TornadoRow` expose tornado diagnostics to awareness
  reports and commands without future prediction or gameplay fields.

Assumptions and simplifications:

- `ASSUMPTION` — tornadogenesis is a bounded deterministic surrogate blending mesocyclone rotation, low-level SRH,
  bulk shear, RFD notch, occlusion window, moisture, cold-pool and downdraft/inflow proxies; threshold gates,
  dwell/cooldown hysteresis and caps are design values, not calibrated climatology.
- `ASSUMPTION` — tornado lifecycle stages and motion are bounded first-order/kinematic relaxations with a bounded
  track offset; not a 3D fluid/vortex solver.
- `ASSUMPTION` — `TornadoIntensity` maps lifetime peak wind speed to EF presentation lower bounds; it is a
  wind-speed proxy, not a damage survey, and no block or entity damage is modeled.
- `Simplified` — paused/offscreen tornados and paused parents report `simulated=false`; there is no future
  tornadogenesis/path/ETA/EF prediction and no hazard/gameplay effect.

## M6.2b jet stream and headless weather app

M6.2b deepens the pure backend and adds a Minecraft-free inspection console without adding Minecraft gameplay:

- `JetStreamConfig`, `JetStreamSample` and `SynopticJetWindSource` model a bounded meandering upper-level jet with
  direction, axis offset, Gaussian width, peak speed, along-flow wavelength/wave amplitude/phase speed, sine meander,
  pressure/low coupling, seasonal/southern/intensity modulation, a hard max-speed cap and vertical core weights.
- `AtmosphericRuntime` uses the jet for layered wind, time-aware air-mass/front advection, optional
  `JetAwareAtmosphericProfileFactory` sounding coupling and optional `JetCoupledFrontSource` lift scaling. Existing
  `StormKinematics`/Bunkers/SRH/rotation/split/tornado forcing consume that same profile and climate sample. Default
  `weather.jet` values are legacy-equivalent, so previous behavior and regression tests remain intact.
- `weather.app` (`WeatherApp`, `WeatherAppOptions`, `WeatherAppPreset`, `WeatherAppEffectiveConfig`,
  `WeatherAppKnobOverrides`, `WeatherAppReport`, `WeatherAppFormatter`, `WeatherAppRunner`) drives the same
  `AtmosphericRuntime`, `WeatherSimulation`, `ForecastEngine` and `WeatherReport` code headlessly. It provides six
  deterministic presets, seed/position/duration/horizon/timeline/pause options, validated key=value knob overrides,
  effective-config provenance, current conditions/wind-jet profile/pressure/fronts/storm/tornado tracks, hourly or
  daily-style timeline, final-state outlooks and deterministic text/JSON/CSV plus shared `WeatherReport` output.
- `./gradlew weatherApp` runs a smoke scenario without booting Minecraft; multi-hour/seasonal and paused/offscreen
  scenarios are available through `--args=`. Paused/offscreen rows carry `simulated=false` and no ETA; outlooks
  never forecast tornado genesis/path/ETA.

Assumptions/simplifications: the jet is a design-level Gaussian band/wave coupled linearly to pressure/low anomalies
and season, not a primitive-equation jet; vertical coupling changes wind/shear/SRH/storm response while CAPE stays
thermodynamic from the simple M2 sounding; jet-front coupling only scales existing lift; the app uses a constant
`ClimateSource`, fixed 1 s headless advances and a coarse bounded moisture lattice so multi-hour scenarios run
quickly. Out of scope: **M6.3** warnings/sirens/hazards/damage/gameplay, barometer/siren redesign, crop/soil, hunger/
damage/fire/block grief, final GUI/web frontend, full 3D CFD and final art. See
`docs/M6.2b_JETSTREAM_WEATHER_APP_CHECKLIST.md`.
Configuration lives under `weather.tornado`; see `docs/CONFIGURATION.md` and `docs/M6.2a_TORNADO_CORE_CHECKLIST.md`.
W6 game tests are pending until integrated; main updates counts later. Manual in-game validation is not done.

## M6.2c multi-level atmosphere and storm feedback

M6.2c adds the opt-in bounded multi-level atmosphere grid (`climate.grid`) and closes the storm-environment feedback
loop without adding Minecraft gameplay:

- `AtmosphereGrid` stores temperature, relative humidity, pressure perturbation, horizontal/vertical wind and a
  cloud/condensate proxy on a bounded horizontal lattice with 8 fixed AGL levels (0..9000 m), plus per-column
  cold-pool, PBL and background base state; deterministic advection/substeps, diffusion, clamps, diagnostics and full
  snapshot/restore are bounded by hard 64x64x8 limits.
- `BoundaryLayerConfig`/grid boundary physics add diurnal surface heat/cooling, background moisture exchange,
  PBL-depth mixing, friction and a capping-inversion + CIN + shallow-PBL suppression proxy. Automatic and
  boundary-collision storm initiation requires `initiationFactor >= minInitiationFactor`; explicit spawns bypass.
- Grid frontogenesis (thermal gradient + low-level deformation), jet-streak/upper-divergence vertical motion and
  lift, clamped thermal-wind shear coupling and pressure-system wind steering refine synoptic/frontal evolution.
- Active storms feed precipitation cooling, cloud loading, downdraft/vertical motion, radial outflow/downburst wind
  proxy, cold-pool depth/strength, evaporation return, moisture sink and pressure tendency back into grid columns;
  cold pools/cloud/moisture/temperature recover gradually. `ClimateConvectiveEnvironment` reads grid surface and
  8-level profile CAPE/CIN/shear/wind/lift inside domain while legacy climate remains active outside; default
  `weather.grid.enabled=false` and `ClimateMode.SIMPLE` preserve prior behavior.
- Config lives under `weather.grid`/`weather.boundary`; snapshots append a nullable grid snapshot; weatherApp adds
  `grid`, `capped`, `front`, `feedback` presets, grid/boundary overrides/provenance, report/JSON/timeline sections
  and `atmosphere.csv`/`grid-profile.csv`/`storm-feedback.csv` while keeping legacy presets grid-disabled and all
  paused/offscreen/no-tornado-forecast honesty notes.

Assumptions/simplifications: coarse non-conservative semi-Lagrangian transport; single-column boundary-layer flux/
mixing proxy; Petterssen-style frontogenesis, fixed-Coriolis thermal-wind proxy, bounded jet vertical motion and
smooth radial storm feedback are design-level models, not full CFD/microphysics. Out of scope/deferred: **M6.3**
warnings/sirens/hazards/damage/gameplay, barometer/siren redesign, crop/soil, hunger/damage/fire/block grief, final
GUI/web frontend, full 3D CFD and final art. See `docs/subsystems/atmosphere-grid.md` and
`docs/M6.2c_ATMOSPHERE_GRID_CHECKLIST.md`. Manual in-game validation is not done.

## M6.2d land surface, terrain and radiation

M6.2d extends the M6.2c grid with a bounded surface/terrain layer (`weather.surface`, `weather.terrain`, enabled by
default/opt-out after validation). `SurfaceConfig` covers solar/cloud radiation, longwave cooling, land/water/ice heat-capacity
factors, sensible/latent flux, evapotranspiration, snow/albedo and low-level breeze response; `TerrainConfig` covers
elevation lapse/pressure, slope, orographic lift/cloud, rain shadow/drying and near-surface blocking/steering from
terrain gradients. `GridSurfaceProvider` is the pure terrain/land-cover seam (`WorldSurfaceProvider` supplies
read-only Minecraft height/water/ice/biome proxy data). Grid columns store surface type, slope, vegetation, bounded
surface/root moisture, snow depth/albedo and radiation/flux/orographic diagnostics; snapshots round-trip and validate
the new state; old M6.2c snapshots restore with safe surface defaults. Storm precipitation feeds snow/moisture when
surface physics is enabled. WeatherApp adds `terrain`, `landsea`, `snow`, `radiation` presets, `surface.*`/`terrain.*`
overrides, extended report/JSON/profile/timeline fields and conditional `surface.csv` (11 files for new presets;
M6.2c grid presets remain 10; legacy 7) with schema `m6.2d-weather-app-1` and unchanged honesty rules. Out of scope:
M6.3 non-destructive Minecraft integration (server/persistence/siren/commands/client warning sync) is described below; block/entity damage/gameplay, crop/soil gameplay, full radiation/hydrology/terrain CFD, full grid client sync and
future tornado prediction. See `docs/subsystems/surface-terrain.md` and
`docs/M6.2d_SURFACE_TERRAIN_RADIATION_CHECKLIST.md`. Manual in-game validation is not done.

## M6.2e bounded cloud/moisture microphysics and precipitation coupling

M6.2e extends the grid with a bounded bulk microphysics layer (`weather.microphysics`, enabled by default/opt-out after
validation).
`MicrophysicsConfig` controls cloud liquid/ice partition, autoconversion/accretion/riming/graupel-hail, melting/
freezing, sub-cloud evaporation cooling/moistening, fallout/surface routing, freezing/snow levels, reflectivity and
precipitation-efficiency proxies. Storm feedback seeds rain/snow hydrometeors when enabled; surface rain/snow
accumulation respects surface/terrain state; `cloud01` remains the total cloud proxy consumed by microphysics. All
rates are dt-bounded/clamped and snapshots validate new arrays with old constructors preserved. WeatherApp adds
`warmrain`, `snowice`, `graupel`, `evaporation` presets, `microphysics.*` overrides, extended reports/profile/timeline
and conditional `microphysics.csv` (12 files for new presets; legacy 7/M6.2c 10/M6.2d 11 preserved), schema
`m6.2e-weather-app-1`, deterministic outputs and unchanged honesty rules. No M6.3 gameplay/hazards/damage, full bin
microphysics/CFD, operational radar or future tornado prediction. See
`docs/subsystems/microphysics-precipitation.md` and `docs/M6.2e_MICROPHYSICS_PRECIPITATION_CHECKLIST.md`. Manual
in-game validation is not done.

## Open questions

1. Is 1:1 real time (0.05 simulated seconds per game tick) the right lifecycle default, or should we ship a
   compressed `secondsPerTick`?
2. Should the next slice include multicell/squall-line modes, or only ordinary single cells?
3. Should merges always strengthen initially, or should the first playable version include the weakening/outflow
   outcome?
4. What storm cap/radius feels right around a GTNH player?
5. Is the upwind lead distance (minimum 512 blocks, or profile max radius + 128) the right formation distance?

## Next prototype

Prototype 2 now adds the headless runtime contracts in `docs/subsystems/weather-runtime-prototype.md`: observer
interest, truth projection and deterministic snapshots. The remaining server work is to wire that runtime to a real
`WorldServer`, `WorldSavedData` and the existing `WeatherTruth` facade, then prove it with a game test.

Prototype 3 then proves the client snapshot/interpolation/column-render contract.

## M6.2f observed hazards, warnings, uncertainty and verification

M6.2f adds a pure-core M6.3-preparation layer in `weather.hazard`, enabled by default/opt-out after validation: deterministic observed/current
hazard footprints/swaths (tornado track, downburst/straight-line wind, hail, heavy-rain/flash-flood index and lightning
risk) derived from existing storm/tornado/lightning/grid state without duplicate physics; observed-hazard-only
warning/alert lifecycle with severity/confidence, polygon/radius geometry, issue/update/expire and per-source cooldowns;
storm-only arrival/range/ETA/bearing uncertainty windows around the unchanged `ForecastEngine`; and deterministic
forecast/warning verification/hindcast metrics (lead time, ETA/range error, false-alarm/miss, Brier/MAE summaries).
Forge categories `weather.hazards`, `weather.warnings` and `weather.verification` map to pure configs with safe
defaults/clamps and additive snapshots. WeatherApp adds `hazards`/`verify` presets, matching overrides, text/JSON
sections and conditional `hazards.csv`/`warnings.csv`/`verification.csv` (15 files for new presets; legacy 7/M6.2c
10/M6.2d 11/M6.2e 12 preserved), schema `m6.2f-weather-app-1`. Paused/offscreen data keeps `simulated=false`, no
invented ETA or warnings and no future tornado genesis/path/EF/ETA prediction. No Minecraft sirens/damage/hazards/
gameplay, full 3D CFD, bin microphysics or operational NWP/radar is added. See
`docs/subsystems/hazards-warnings-verification.md` and `docs/M6.2f_HAZARD_WARNING_VERIFICATION_CHECKLIST.md`. Manual
in-game validation remains unrecorded and is not claimed.

## M6.3 Minecraft integration of hazards/warnings/verification

M6.3 connects the M6.2f backend to Minecraft without changing pure-core simulation physics: `WeatherMonitorRuntime`
and `ServerWeatherRuntime` tick observed hazards/warnings/verification from current state, `WeatherSavedData` v4 /
`WeatherNbtCodec` persist the full bounded atmosphere/grid/simulation plus monitor snapshots (v1-v3 compatible),
observed warnings drive sirens when `weather.warnings` is enabled (legacy storm behavior otherwise), `/fw
hazards|warnings|verification` expose diagnostics, and `MessageWarningSync` feeds `ClientWeatherState`/HUD/debug
presentation with expiry and cleanup. No block/entity damage, block grief, crop/soil/hunger/fire gameplay, barometer/
siren redesign or future tornado prediction is added. See `docs/subsystems/minecraft-integration.md` and
`docs/M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md`; manual in-game validation remains unrecorded.

## M6.3a storm electrification and lightning

M6.3a adds deterministic storm electrification (`LightningModel`) with charge build/decay, onset/shutdown hysteresis,
updraft/ice-graupel/instability/moisture tuning, IC/CC/CG strike selection, inside-storm spatial targets, bounded
leader/branch geometry, storm-radius thunder truth for the electrified period, distance-delayed custom thunder, and
vanilla `EntityLightningBolt` CG gameplay effects under world rules. `StormSnapshot`/`WeatherSnapshot` and NBT
persistence include electrification state, lightning counters and active strike geometry; WeatherApp adds the
`lightning` preset/knobs/summary and schema `m6.3a-weather-app-1`. See `docs/subsystems/lightning.md` and
`docs/M6.3a_LIGHTNING_BACKEND_CHECKLIST.md`. Manual in-game validation remains unrecorded.

## M6.3b resolved-convection initiation

`WeatherSimulation` supports opt-in resolved-convection spawning through `StormEnvironment` default hooks. When
`ResolvedConvectionConfig.enabled` is active on an initialized grid, `maybeSpawn` bypasses the legacy timer/random
candidate/boundary-collision selector, requests deterministic scored candidates from the grid, selects bounded mode and
score-scaled peak intensity from each triggered cell, and consumes grid moisture/thermal energy with a ledger handoff.
Disabled configs keep legacy timer spawning and existing tests unchanged. See
`docs/subsystems/baroclinic-conservation.md` and `docs/M6.3b_SYNOPTIC_BAROCLINIC_CONSERVATION_CHECKLIST.md`.

## M6.3d storm frequency/motion regime coupling

`WeatherSimulation` accepts optional bounded climate-regime forcing from `AtmosphericRuntime`
(`setClimateRegimeForcing(...)`): a bounded storm-frequency multiplier scales spawn intervals and bounded storm-track
shift offsets preferred storm motion when regimes are enabled; disabled/neutral defaults leave legacy spawning and
motion unchanged. Backend seasons and regime/ocean/hydrology proxies are documented in
`docs/subsystems/climate-regimes-ocean-hydrology.md`; no gameplay/crop/block/Serene Seasons integration is added.
