# Weather runtime prototype 2

Status: M3/M3.5/M5 player-visible slice with M6.1 supercell core and M6.2a bounded tornado core. The gated
`WorldServer` adapter drives the M2 `AtmosphericRuntime`, persists storm/tornado state, and synchronizes a bounded
atmosphere/lightning/supercell/tornado payload. The client presents fronts, gust fronts, wind-slanted
precipitation, fog, hail, lightning, placeholder box-cloud storm bodies, placeholder supercell boxes, placeholder
tornado funnel boxes and distant precipitation shafts. These cloud/shaft/supercell/tornado cues are readability
placeholders, not final art. M6.2b adds the bounded jet-stream/synoptic backend and a Minecraft-free headless
weather app/console. M6.3 integrates M6.2f observed hazards/warnings/verification into the server runtime, v4 world persistence, observed-warning sirens, `/fw` commands, client warning/hazard sync and HUD/debug presentation; destructive gameplay/damage remains deferred.

Prototype 1 proved the field and lifecycle. Prototype 2 adds the server-side contracts that production weather needs:

- player/observer interest management;
- global rain projection with multiple observers;
- deterministic snapshot/restore.

## New classes

| Class | Responsibility |
|---|---|
| `WeatherObserver` | x/z stand-in for a player or other interest point |
| `WeatherSimulation.tickSeconds(..., observers)` | simulate storms near observers; pause/despawn offscreen systems |
| `TruthMode` | `ANY_ACTIVE_NEAR_OBSERVER` or `ANY_ACTIVE_SYSTEM` |
| `WeatherTruthProjection` | pure projection to `TruthSnapshot` |
| `TruthSnapshot` | global rain/thunder result and dominant storm |
| `WeatherSnapshot` | per-dimension save state: time, next id, spawn timer, spawn RNG, storms |
| `StormSnapshot` | complete storm state for resume |
| `ServerWeatherRuntime` | one `WorldServer`/dimension adapter; drives `AtmosphericRuntime`, projects truth, applies vanilla flags |
| `AtmosphericRuntime` | one clock for air masses, fronts, pressure, moisture, layered wind, cold pools and storms |
| `WorldClimateSource` / `ClimateStormEnvironment` | MC biome/elevation source; pure climate provider adapter |
| `WeatherRuntimeManager` | owns one runtime per dimension, gated by `Enable Simulation Runtime`, exposes the field to `WeatherTruth` |
| `WeatherSavedData` | versioned NBT persistence (v1-v3 legacy storm snapshots, v4 full `AtmosphericSnapshot`/grid + M6.2f monitor snapshots via `WeatherNbtCodec`) |
| `SyncedAtmosphere` / `SyncedStorm` / `SyncedLightning` | bounded client-visible atmosphere, storm and strike state |
| `MessageWeatherSync` | compact S2C storm + atmosphere + lightning snapshot |
| `ClientWeatherState` / `SyncedWeatherField` | client-thread mirror, interpolation and smooth field sampling |
| `CloudProxyGeometry` / `SupercellProxyGeometry` / `PrecipitationShaftGeometry` / `StormFootprintGeometry` | pure client-side silhouette, placeholder supercell boxes, shaft and footprint outline geometry |
| `WeatherRenderer` | rain/snow, wind slant, fronts, gust fronts, box-cloud bodies, shafts, fog, hail and lightning presentation |
| `ClientWindAudio` | placeholder wind/weather ambience |

## Interest management

All runtime knobs and their effects are catalogued in `docs/CONFIGURATION.md`.

`SimulationConfig` now has:

- `simulationRadiusBlocks` (default 2048);
- `despawnRadiusBlocks` (default 4096);
- `offscreenDespawnSeconds` (default 3600).

Rules:

- A storm within `simulationRadiusBlocks` of any observer ticks normally.
- A storm outside that radius pauses: no ageing, moisture change or movement.
- If it is also beyond `despawnRadiusBlocks` and has been offscreen for `offscreenDespawnSeconds`,
  it is removed.
- An empty observer list means no players: all storms pause and no new systems spawn.
- Auto-spawn upwind of a random observer when observers exist. The storm lead is at least the profile max radius
  + 128, so a new cell does not appear on top of the player. The headless lab still passes `null` to simulate the
  entire field.

This is a prototype policy; production may keep severe systems alive offscreen, fade them, or use a different
budget.

## Truth projection and world wiring

`WeatherTruthProjection.project(field, observers, mode)` is deliberately separate from the field.

- `ANY_ACTIVE_NEAR_OBSERVER`: samples each observer, uses the maximum intensity and the dominant storm; no
  observers means dry.
- `ANY_ACTIVE_SYSTEM`: reports any active storm in the field, even with no observers.
- `thundering` is projected from recent server-owned lightning strikes near an observer.
- No smoothing or ramp is applied yet; that belongs to the adapter/projection cache.
- `ServerWeatherRuntime` applies the projection to `WorldInfo` rain/thunder state under
  `WeatherWriteBridge.beginInternal()`.
- `WeatherTruth` prefers the runtime field when the runtime is enabled and no debug probe is active; otherwise it keeps
  the debug mirror path.
- Climate comes from `WorldClimateSource` + `ClimateProvider`; wind is still a deterministic oscillation. The
  runtime creates one `ColdPoolField`, gives it to both the provider and the simulation, and storm outflow
  therefore feeds back into later climate samples.
- `Climate Mode` selects `SIMPLE` or `SIMULATION` from the Forge config. `SIMPLE` ignores storm outflow and other
  advanced anomalies; `SIMULATION` applies the shared cold-pool field.

## Client sync and rendering

`ServerWeatherRuntime` sends a `MessageWeatherSync` every 10 ticks (2 Hz) to players in its dimension. The packet
contains the client-relevant storm shape (id, position, radius, intensity, type, mode, hail, elongation and
orientation), supercell rotation/morphology scalars (mover hand, mesocyclone stage/rotation/radius, tilt, occlusion,
RFD/hook/wall-cloud/inflow/outflow/overshoot), plus bounded lists of fronts, cold pools, pressure systems, wind
samples and recent lightning. It does not contain the moisture grid or the full simulation state.

The server selects rain or snow from the climate sample; the client uses the synced storm type. The old local
per-column biome-temperature classification is no longer the production client path. The server runtime and client renderer therefore use the temperature at the sampled column, not the
storm’s dead centre. A storm can snow on a cold edge and rain on a warm edge. The synced storm type remains useful for
diagnostics, but is no longer the sole truth source. The client renderer uses separate rain and snow textures (snow
uses a camera-facing billboard); there is still no separate snow microphysics or snowflake particle model.

`ClientWeatherState` applies packets on the client thread. It keeps current/target shapes and interpolates storm
position/radius/intensity and the atmosphere lists over the 10-tick sync window. New storms fade in from zero
intensity; removed storms fade out. `SyncedWeatherField` mirrors the server core/fade math, including the anisotropic
squall-line, bow-echo and MCS footprints and the hail field. `WeatherRenderer` draws rain/snow with wind slant,
fronts, gust-front bands and rings, capped translucent cloud bodies, distributed precipitation shafts, localized fog,
hail, wind particles and a lightning bolt/flash. Debug storm outlines use the same oriented, elongated and bowed
footprint as the synced field. Thunder uses the client presentation path, and `ClientWindAudio` provides placeholder wind
ambience.

`MessageTornadoSync` and `ClientTornadoState` mirror synced tornado shapes in their own bounded payload with
`simulated=false` retained for paused/offscreen tornados; `WeatherRenderer` draws placeholder funnel boxes through
`TornadoProxyGeometry`. No tornado hazard/damage/gameplay is rendered or applied.

Limits: the cloud bodies, supercell parts and tornado funnels are deliberately crude placeholder boxes; no
textures, volumetric clouds, final art, delta compression, snow particle model, splash particles, tornado
hazards/damage/gameplay, or full 3D solver. Hail is cosmetic. Interpolation is a fixed 10-tick window matching the
current 2 Hz sync; packet loss still causes visible catch-up.

## Persistence

`WeatherRuntimeManager` loads `WeatherSavedData` from the dimension's `MapStorage` and restores its
`WeatherSnapshot`. The runtime saves a snapshot every 200 ticks (10 seconds at 20 TPS) and on shutdown; NBT is written
by the normal world/MapStorage save, not every tick.

`WeatherSavedData` preserves legacy versions 1-3 (storm/tornado/cold-pool snapshots; legacy-only writes stay v3) and
adds version 4 through `WeatherNbtCodec`: full `AtmosphericSnapshot` (air masses, explicit/derived fronts, pressure
systems, moisture grid, simulation and optional M6.2c/d/e grid snapshot arrays) plus M6.2f hazard/warning/verification
snapshots. Optional v4 sections decode independently and log warnings on corruption without crashing; full restore
falls back to legacy simulation or a newly seeded dry start with a warning.

## Snapshots

`WeatherSimulation.snapshot()` captures:

- simulation seed, time, next storm id, spawn timer;
- spawn RNG state;
- every active storm's position, motion, wind, age, lifetime, radius, intensity, moisture, phase, lifecycle stage,
  merge count, dry/offscreen state and phase offset;
- the next tornado id and every active tornado's id, parent storm id, position, velocity, age, stage, strength,
  radius, height, tilt, condensation, wind, peak wind, forcing, path state, offscreen time and lifecycle flags.

`restore(snapshot)` recreates the field exactly and resets the event log. The same config/environment and seed are
required. Tests continue both original and restored simulations and compare state.

M6.3 writes the full atmospheric/grid/monitor snapshot into `WeatherSavedData` version 4; the legacy storm-only
`WeatherSnapshot` path remains compatible for older saves and tests.

## Runtime switch

The adapter is live and **enabled by default**:

```text
Enable Simulation Runtime = true
```

Set it false (restart required) to fall back to the legacy debug/vanilla path. See `docs/CONFIGURATION.md` for every
knob. Existing config files retain their previous value; reset the config to adopt the new default.

## Tests

- `WeatherInterestTest`: pause/resume, offscreen despawn, empty-observer pause/no-spawn.
- `WeatherTruthProjectionTest`: near-observer vs any-system, empty observers.
- `MultiplayerTruthTest`: two observers with independent wet/dry fields and an offscreen pause/resume case.
- `WeatherSnapshotTest`: exact future after restore; offscreen state round-trip.
- `/fw status` prints human-readable mode, runtime, storm, local-field and debug-probe lines.
- `/fw weather status` prints the runtime details plus `supercells: active=... maxRotation=... stage=... splitEvents=...`;
  `/fw weather spawn [MODE]` creates a mature test storm at the player (`SUPERCELL` included);
  `/fw weather track [id]` and `/fw track [id]` append supercell hand/rotation/SRH/radius/stage/occlusion/hook/RFD/
  wall/overshoot and `simulated=false` when paused; `/fw forecast` stays honest; `/fw events` shows `SPLIT`;
  `/fw dump [text|csv|json]` includes deterministic supercell report data;
  `/fw weather clear` removes runtime storms and sets the projection dry.
- `ServerRuntimeGameTests`: the real `WorldServer` adapter writes the global flag/strength, exposes a local sample,
  clears the flag on shutdown, round-trips a snapshot through NBT, restores the runtime, and measures 100 runtime ticks.
  The dev test reported `100 ticks = 2 ms` in the current tiny scenario; this is a smoke budget, not a production
  benchmark. M6.2a W6 game-test additions are pending until integrated; main updates counts later.
- M6.2a awareness tests: `TornadoTrackTest` covers live/synced mapping and paused/offscreen honesty;
  `WeatherReportTest` covers deterministic tornado text/CSV/JSON (legacy bytes unchanged when empty) and runtime/
  scenario population; `CommandFuzziWeatherTest` covers tornado status/track diagnostics and `TORNADO` completion;
  `ForecastEngineTest` covers no tornado prediction and paused-supercell honesty.
- `WeatherSavedDataTest`: NBT round-trip, unknown version, empty compound fallback and precipitation type.
- `PrecipitationTypeTest`: cold biome temperature spawns snow, warm spawns rain.
- `MessageWeatherSyncTest`: codec round-trip for storms, modes, hail, atmosphere fields and lightning.
- `ClientWeatherStateTest`: client mirror activation, atmosphere/wind sync, lightning flash decay, dimension
  filtering, clear, interpolation and fade-out.
- `CloudProxyGeometryTest`: single/multicell/squall/bow/MCS silhouettes, anvil growth, eight-storm cap and invalid input.
- `SupercellProxyGeometryTest`, `StormRotationTest`, `SupercellSplitPolicyTest`, `WindKinematicsGoldenTest`:
  placeholder supercell boxes, mesocyclone lifecycle, split eligibility/caps and Bunkers/kinematics goldens.
- `ForecastEngineTest` / `WeatherReportTest`: honest paused supercells, Bunkers-moved tracks, legacy report fixtures
  unchanged, supercell text/CSV/JSON and `simulated=false`.
- `PrecipitationShaftGeometryTest`: visibility, width, distance fade, cloud base and organized shaft footprints.
- `StormFootprintGeometryTest`: outline parity with storm distance, elongation and bow-apex forward shift.
- `SyncedWeatherFieldTest`: client shape math, squall-line anisotropy, hail, overlap maximum and clear.
- `StormSevereWeatherTest`: squall-line orientation, hail and deterministic lightning.
- `ServerRuntimeGameTests`: synoptic seeding, fronts/pressure, truth projection, persistence and bounded runtime ticks.

Run:

```text
./gradlew test --tests 'com.mrfuzzihead.fuzziweatherplus.weather.sim.*'
```

## Still not proven

- Real `WorldServer`/player integration and the existing `WeatherTruth` bridge sharing one field.
- NBT serialization, corrupt-data recovery and migration.
- Smoothing/ramping of `rainingStrength` and thunder state.
- Interest radius/count tuning against a real GTNH player load.
- Severe offscreen policy and no-pop despawn/fade.

## M6.1 supercell runtime additions

M6.1 adds `weather.supercell` config knobs (dynamics enable, kinematics refresh, Bunkers deviation, mesocyclone
radius cap, split generation/cooldown/per-storm cap/separation margin) and wires supercell kinematics/rotation/split
state through `Storm`, `SyncedStorm`, `MessageWeatherSync` and `ClientWeatherState`. Client presentation uses
`SupercellProxyGeometry` placeholder boxes over the existing cloud proxies. The awareness layer adds supercell
fields to `StormTrack`/reports/commands without changing legacy report bytes or forecast ETA/hazard math.

Assumptions/simplifications: bounded mesocyclone state machine, proxy morphology scalars, deterministic cap-limited
splits, placeholder geometry, no full 3D solver or final art. Barometer/siren warning redesign is out of scope.
Manual validation is **not done**.

## M6.2a tornado runtime additions

M6.2a adds `weather.tornado` config knobs (enable, forcing thresholds, dwell/cooldown, SRH/shear/rotation/RFD/
moisture gates, caps, lifetime/radius/speed bounds) and wires tornado state through `WeatherSimulation`,
`WeatherSavedData` snapshots, `SyncedTornado`, `MessageTornadoSync`, `ClientTornadoState` and `WeatherRenderer`
placeholder funnel boxes. Because tornadogenesis is a bounded deterministic surrogate and the EF class is a
wind-speed proxy (not a damage survey), commands/reports expose diagnostics only: no block/entity damage, no
future tornadogenesis/path/ETA/EF prediction and no gameplay hazard. Paused/offscreen tornados and paused parents
report `simulated=false`. M6.3 later integrates non-destructive observed hazards/warnings/sirens/commands/client sync;
damage/block/entity gameplay, barometer/siren redesign, crop/soil, hunger/fire/block grief, full 3D CFD and final art
remain out of scope. Manual validation is **not done**.

`/fw weather status` appends `tornadoes: active=... maxStrength=... peakEF=... peakWind=... events=...`;
`/fw track [id]` and `/fw weather track [id]` append linked `tornado[id]=state=... strength=... ef=...` diagnostics
(adding `simulated=false` when paused/offscreen/parent paused); `/fw weather spawn TORNADO` spawns a mature
supercell plus forced linked tornado for debugging; `/fw events` shows `TORNADO_GENESIS`/`TORNADO_STAGE`/
`TORNADO_DISSIPATED`; `/fw dump [text|csv|json]` includes deterministic tornado rows/sections/array; `/fw forecast`
stays honest and unchanged. See `docs/M6.2a_TORNADO_CORE_CHECKLIST.md`.

## M6.2b jet stream and headless weather app

M6.2b adds `weather.jet` live config (axis offset/direction/peak/width/wavelength/wave/phase/meander, pressure and
seasonal/intensity coupling, vertical core and front-lift coupling, max speed/cross-flow). `AtmosphericRuntime`
composes the jet into layered wind, time-aware synoptic advection, optional coupled sounding and jet-streak front
lift; existing storm kinematics/SRH/Bunkers/supercell/tornado pipelines consume it unchanged. Defaults are
legacy-equivalent so existing runtime/game-test behavior is preserved until a knob changes.

The Minecraft-free `weather.app` package runs the same `AtmosphericRuntime`, `WeatherSimulation`, `ForecastEngine`
and `WeatherReport` code with deterministic presets, observer position, seed, duration/horizon, timelines, pause
windows and validated key=value overrides. `./gradlew weatherApp` is the smoke task; see
`docs/M6.2b_JETSTREAM_WEATHER_APP_CHECKLIST.md` and `docs/CONFIGURATION.md` §5.2/§9. Manual in-game validation
remains **not done**.

## M6.2c multi-level atmosphere grid

M6.2c adds an opt-in bounded multi-level grid (`weather.grid`, `weather.boundary`, disabled by default) to the shared
runtime. `AtmosphericRuntime` wires grid configuration/origin, lazy initialization, update cadence, pressure-system
steering, grid-routed storm environment sampling/profiles/CAPE/CIN/lift, initiation gating and storm feedback inputs;
`AtmosphericSnapshot` appends a nullable grid snapshot while old constructors keep working. `ServerWeatherRuntime`
maps live Forge grid/boundary config and centers the grid on world spawn. Legacy/M2–M6.2b behavior, SIMPLE mode and
all existing game-test expectations stay unchanged while the grid is disabled. The Minecraft-free weather app adds
`grid`, `capped`, `front`, `feedback` presets and grid/boundary diagnostics/CSVs. Grid NBT persistence and bounded
warning/hazard client sync are added later in M6.3 (see below); no damage/gameplay is added. See
`docs/subsystems/atmosphere-grid.md` and `docs/M6.2c_ATMOSPHERE_GRID_CHECKLIST.md`. Manual in-game validation is
**not done**.

## M6.2d surface, terrain and radiation runtime

M6.2d extends the M6.2c grid runtime with opt-in `weather.surface`/`weather.terrain` configs and a read-only
`WorldSurfaceProvider` seam. `AtmosphericRuntime` accepts surface/terrain configs and a `GridSurfaceProvider`,
initializes terrain elevation/land cover into grid columns, and routes radiation/energy balance, moisture/snow/albedo,
orographic lift/rain shadow/blocking and precipitation-proxy feedback through the same bounded grid update. Defaults
keep both disabled, preserving all M2–M6.2c runtime/game-test behavior. Grid snapshots include new surface/terrain
state; old snapshot constructors remain compatible. WeatherApp adds terrain/landsea/snow/radiation presets and
surface/terrain diagnostics/outputs. No damage/gameplay or Minecraft crop/soil behavior is added; M6.3 later adds v4
full-atmosphere/grid persistence and bounded warning/hazard client sync (see below). Manual in-game validation is **not done**.

## M6.2e microphysics and precipitation runtime

M6.2e adds opt-in `weather.microphysics` tuning and bounded hydrometeor/precipitation state to the shared grid.
`AtmosphericRuntime` accepts `MicrophysicsConfig`, passes it to the grid, and runs microphysics after storm feedback
and before surface hydrology; storm feedback seeds rain/snow when enabled and surface accumulation is routed through
microphysics. Defaults keep microphysics disabled and preserve all M2–M6.2d behavior/game tests. Grid snapshots
include hydrometeor arrays with old constructors kept compatible; diagnostics/profile/timeline expose hydrometeor,
flux, reflectivity, freezing/snow-level, evaporation and efficiency fields. WeatherApp adds warmrain/snowice/graupel/
evaporation presets and `microphysics.csv`. No damage/gameplay; M6.3 later adds v4 full-atmosphere/grid persistence and
bounded warning/hazard client sync. Manual in-game validation is **not done**.

## Next

M3/M3.5 is accepted as an experimental readability milestone with manual visual/audio validation deferred. M4 is the
weather-awareness/observability plus organized-convection milestone. M5 is living weather interaction (exposure,
shelter, HUD/audio, optional snow, API/commands); see
[`docs/subsystems/exposure.md`](exposure.md) and
[`docs/M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md`](../M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md). M6.1 adds the
bounded supercell core; see [`docs/M6.1_SUPERCELL_CORE_CHECKLIST.md`](../M6.1_SUPERCELL_CORE_CHECKLIST.md). M6.2a
adds the bounded deterministic tornado core; see
[`docs/M6.2a_TORNADO_CORE_CHECKLIST.md`](../M6.2a_TORNADO_CORE_CHECKLIST.md). M6.2b adds the bounded `weather.jet` synoptic backend and the Minecraft-free
headless `weatherApp` console; see [`docs/M6.2b_JETSTREAM_WEATHER_APP_CHECKLIST.md`](../M6.2b_JETSTREAM_WEATHER_APP_CHECKLIST.md).
M6.2c adds the opt-in multi-level atmosphere grid and storm-environment feedback; see
[`docs/M6.2c_ATMOSPHERE_GRID_CHECKLIST.md`](../M6.2c_ATMOSPHERE_GRID_CHECKLIST.md) and
[`docs/subsystems/atmosphere-grid.md`](atmosphere-grid.md). M6.2d adds opt-in surface/terrain/radiation coupling; see
[`docs/M6.2d_SURFACE_TERRAIN_RADIATION_CHECKLIST.md`](../M6.2d_SURFACE_TERRAIN_RADIATION_CHECKLIST.md) and
[`docs/subsystems/surface-terrain.md`](surface-terrain.md). M6.2e adds bounded cloud/moisture microphysics and
precipitation coupling; see [`docs/M6.2e_MICROPHYSICS_PRECIPITATION_CHECKLIST.md`](../M6.2e_MICROPHYSICS_PRECIPITATION_CHECKLIST.md)
and [`docs/subsystems/microphysics-precipitation.md`](microphysics-precipitation.md). M6.3 integrates non-destructive
observed hazards/warnings/sirens/commands/client sync; destructive damage/gameplay and final art remain deferred.

## M6.3 Minecraft integration

M6.3 wires the M6.2f monitors into `ServerWeatherRuntime` through the Minecraft-free `WeatherMonitorRuntime`, which
ticks hazards, warnings and verification from current simulated storms/tornadoes/lightning/first-observer grid proxies
(no-observer ticks pass no storms/strikes so paused state never invents hazards/warnings) and exposes active/retained
hazards/warnings, verification summaries/records/snapshots and status counts. Runtime saves persist full version-4
`AtmosphericSnapshot` plus monitor snapshots through `WeatherSavedData`/`WeatherNbtCodec`. `SirenWarningService` uses
active observed warnings when `weather.warnings` is enabled (legacy storm siren path unchanged when disabled), `/fw
hazards|warnings|verification` and enhanced status output expose monitor state, and `MessageWarningSync` (network id 4)
syncs bounded active warnings/hazards to `ClientWeatherState` with local expiry/dimension/clear cleanup and
`WeatherHudRenderer` warning banners/debug lines. No block/entity damage, block grief, crop/soil/hunger/fire gameplay,
barometer/siren redesign or future tornado prediction is added. See
[`docs/subsystems/minecraft-integration.md`](minecraft-integration.md) and
[`docs/M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md`](../M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md). Manual in-game validation
remains unrecorded.

## M6.2f hazard, warning, uncertainty and verification configuration

M6.2f adds pure-core `weather.hazard` monitors that consume existing runtime storm/tornado/lightning state and optional
grid microphysics proxies without modifying simulation physics or adding duplicate hazard physics. Forge categories
`weather.hazards`, `weather.warnings` and `weather.verification` map through `Config` to `HazardConfig`,
`WarningConfig` and `VerificationConfig`; all default disabled and preserve M2–M6.2e runtime behavior. Additive
pure-core snapshots validate finite/bounded state with existing snapshot constructors unchanged. WeatherApp hooks the
monitors into its 1 s loop for `hazards`/`verify` presets and matching overrides; paused runs pass no strikes/grid
proxies and offscreen storms remain `simulated=false`, so no hazards/warnings/ETA are invented. No Minecraft
sirens/damage/block/entity hazards/gameplay were added by M6.2f itself; M6.3 subsequently integrates the monitors into
the server runtime, v4 persistence, observed-warning sirens, commands and client sync/HUD (see the M6.3 section above).
See [`docs/subsystems/hazards-warnings-verification.md`](hazards-warnings-verification.md) and
[`docs/M6.2f_HAZARD_WARNING_VERIFICATION_CHECKLIST.md`](../M6.2f_HAZARD_WARNING_VERIFICATION_CHECKLIST.md).

## M6.3a lightning backend and gameplay bridge

M6.3a wires deterministic storm electrification and IC/CC/CG lightning into `AtmosphericRuntime`/`Storm`/
`WeatherSimulation` via `LightningConfig`, `LightningModel`, `ElectrificationState` and `LightningStrikeFactory`.
`ServerWeatherRuntime` broadcasts `thundering` across active simulated electrified storm radii for the whole
electrified period (not only around strikes), sends extended `MessageWeatherSync` lightning/electrification state,
spawns vanilla `EntityLightningBolt` for CG strikes when `weather.lightning.Enable Lightning Gameplay Effects=true`
(vanilla fire/damage/entity behavior governed by world rules/difficulty), and uses `WorldLightningTargetProvider` for
entity/high-ground/configurable-conductor target refinement inside the storm. `ClientWeatherState` mirrors storm
electrification thunder and queues distance-delayed custom thunder for non-vanilla strikes; `WeatherRenderer` draws
IC/CC/CG channels/branches; `/fw lightning` exposes electrification/counters/recent strikes. Snapshot/NBT persistence
includes electrification and lightning counters/strike geometry. See
[`docs/subsystems/lightning.md`](lightning.md) and
[`docs/M6.3a_LIGHTNING_BACKEND_CHECKLIST.md`](../M6.3a_LIGHTNING_BACKEND_CHECKLIST.md); manual in-game validation
remains unrecorded.

## M6.3b runtime persistence and status wiring

`ServerWeatherRuntime` passes `Config.synopticDynamicsConfig()`, `Config.conservationConfig()` and
`Config.resolvedConvectionConfig()` into `AtmosphericRuntime`, persists the optional baroclinic/grid-ledger/resolved
state through the existing version-4 NBT codec, and appends synoptic wave/occlusion/pressure-change, conservation
closure and resolved-convection trigger diagnostics to `/fw weather status`. New settings default off so existing
server/runtime behavior and saves remain compatible. See
`docs/subsystems/baroclinic-conservation.md`, `docs/subsystems/atmospheric-runtime.md` and
`docs/M6.3b_SYNOPTIC_BAROCLINIC_CONSERVATION_CHECKLIST.md`.
