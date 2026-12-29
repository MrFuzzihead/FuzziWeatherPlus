# Minecraft integration for hazards, warnings and persistence (M6.3)

M6.3 wires the pure-core M6.2f observed-hazard, warning, forecast-uncertainty and verification backend into the
Forge server runtime, world saves, sirens, `/fw` commands, network sync and client HUD. It is deliberately
non-destructive: no block/entity damage, block grief, crop/soil/hunger/fire gameplay, barometer/siren redesign,
final art or future tornado prediction is added.

The existing `weather.hazards`, `weather.warnings` and `weather.verification` Forge categories are enabled by default
(opt-out) after manual validation. Legacy runtime, report, siren and game behavior is preserved when the M6.2f
switches are explicitly set `false`.

## Server runtime integration (`weather.server`)

`WeatherMonitorRuntime` is a Minecraft-free owner of the M6.2f monitors:

- Constructed from `Config.hazardConfig()`, `Config.warningConfig()` and `Config.verificationConfig()` by
  `ServerWeatherRuntime`; `reset()` rebuilds fresh monitors when weather is cleared, snapshots are loaded or a runtime
  shuts down.
- On each server tick after `AtmosphericRuntime.advance`, `ServerWeatherRuntime` calls
  `monitors.tick(atmosphere, observers, Config.forecastHorizonSeconds)`:
  - when observers are present, hazards are derived from current simulated storms/tornadoes/lightning strikes and the
    first observer's grid column reflectivity/rain/graupel proxies;
  - with no observers, no storms/tornadoes/strikes are passed and grid proxies are zero, so paused/offscreen or
    playerless state never invents hazards or warnings; existing hazards/warnings expire honestly;
  - active observed hazards feed `WarningMonitor`; when warnings are enabled, active warnings and periodic storm
    forecasts feed `VerificationMonitor` (forecast intervals from config, observer coordinates from the first
    observer); active hazards are still supplied as verification evidence when hazards are enabled, while
    unconfigured warning-miss counting is suppressed whenever warnings are disabled.
- `ServerWeatherRuntime` exposes synchronized APIs: `activeHazards()`, `hazards()`, `activeWarnings()`, `warnings()`,
  `verificationSummary()`, `verificationForecasts()`, `verificationWarnings()`, `hazardSnapshot()`,
  `warningSnapshot()` and `verificationSnapshot()`. `status()` includes counts (`hazards=active/retained`,
  `warnings=active/retained`, `verification=on|off`, `forecasts=N`) alongside the existing runtime line.
- Forecast/warning verification keeps M6.2f honesty rules: paused/offscreen `OUTLOOK`/`UNKNOWN` records never hit;
  warnings verify only on later observation ticks; metrics render unavailable values as unavailable.

## World persistence (`WeatherSavedData` version 4)

`WeatherSavedData` keeps the legacy v1/v2/v3 storm/tornado/cold-pool format and writes v3 unchanged when only
`setSnapshot(WeatherSnapshot)` legacy state is present (existing tests and old saves stay compatible). M6.3 adds
version 4 through `WeatherNbtCodec`:

- `setRuntimeState(AtmosphericSnapshot atmosphere, HazardMonitor.Snapshot hazards,
  WarningMonitor.Snapshot warnings, VerificationMonitor.Snapshot verification)` stores the full runtime state and is
  called by `ServerWeatherRuntime.save()` every 200 ticks, on shutdown and on explicit save.
- v4 writes top-level legacy simulation fields for compatibility plus independent optional compounds:
  - `atmosphere` — full `AtmosphericSnapshot`: synoptic air masses, explicit fronts, derived fronts, pressure systems,
    moisture humidity grid/time, `WeatherSnapshot` simulation (all storms/tornados/cold pools/sub-state, including
    boundary-collision cooldown) and optional M6.2c/M6.2d/M6.2e `AtmosphereGrid.Snapshot` (topology, time, feedback
    scalars, every per-point and per-column temperature/humidity/pressure/wind/cloud/hydrometeor/terrain/surface/
    radiation/microphysics array);
  - `hazards` — `HazardMonitor.Snapshot` with retained `ObservedHazard` rows;
  - `warnings` — `WarningMonitor.Snapshot` with retained `WarningAlert` rows, polygons and cooldown map;
  - `verification` — `VerificationMonitor.Snapshot` with forecast/warning records, counters and arrived/missed ID sets.
- Double arrays and long lists use compact `NBTTagIntArray` double-bit encoding (Minecraft 1.7.10 has no double-array
  NBT tag); grid array lengths are validated exactly and capped at 64x64x8 points / 64x64 columns, and all lists,
  polygons and cooldowns are bounded.
- `ServerWeatherRuntime` prefers a full v4 atmosphere snapshot; if it is malformed, missing or incompatible with the
  current grid configuration it logs a warning and falls back to the legacy top-level simulation snapshot or a freshly
  seeded dry start. Each monitor section is restored independently; a failed monitor restore leaves that monitor empty
  with a warning and never crashes world load. `readFromNBT` also catches top-level legacy simulation corruption and
  per-section corruption independently, so a malformed redundant top-level legacy storm compound does not discard a
  valid nested `atmosphere` or monitor sections in a v4 save.
- Old `WeatherSnapshot`/`AtmosphericSnapshot`/grid/monitor snapshot constructors are unchanged.

## Sirens and server alerts (`SirenWarningService`, `BlockSiren`)

`BlockSiren` still delegates right-click/redstone activation to `SirenWarningService.trigger`, preserving the existing
per-siren-block cooldown (`weather.awareness` siren cooldown) and sound effect. Behavior splits on existing M6.2f
config:

- **`weather.warnings` disabled (explicit opt-out):** legacy path is unchanged — nearest active storm within
  `sirenRadiusBlocks`, same sound/chat message/range/cooldown.
- **`weather.warnings` enabled:** the siren consumes active M6.2f observed warning alerts instead of predicting from
  storms. It selects the nearest active observed warning whose footprint reaches `sirenRadiusBlocks`
  (`distance(center, siren) <= sirenRadiusBlocks + warning.radiusMeters`), plays the same siren sound, and sends a
  bounded chat alert to players within `sirenRadiusBlocks`:
  `Siren: <TYPE> <SEVERITY> observed warning, confidence NN%, bearing N°, range Nm, expires in Ns`.
  With no matching active warning it sends `Siren: no active observed warning within N blocks.`. Messages contain no
  future tornado/hazard prediction and no block/entity damage is applied.

## `/fw` commands and status

`CommandFuzziWeather` retains permission level 0 for read-only diagnostics and operator permission level 2
(`requireOp`) for state-changing actions; all commands reject client-side worlds and require the server runtime:

- `/fw hazards [active|history]` — active/retained observed hazard footprints with type, severity, active flag,
  intensity, bearing/range from sender, radius/length, expiry and source IDs.
- `/fw warnings [active|history]` — active/retained observed warnings with type, severity, state, confidence,
  bearing/range, radius, issue/expiry times, transitions, polygon vertex count and source/summary.
- `/fw verification` — enabled state, forecast/warning verification summary (hits, false alarms, misses, pending,
  rates, Brier score, MAE/lead metrics, warning metrics) and recent forecast/warning verification records.
- `/fw status` and `/fw weather status` include session monitor configuration/counts plus runtime status counts.
- Tab completion lists `hazards`, `warnings`, `verification` and `active`/`history` sub-options; usage string updated.

## Client sync and presentation

`MessageWarningSync` is a side-neutral, versioned (VERSION=1) server-to-client packet registered as message id 4 on
`Side.CLIENT` in `CommonProxy`, scheduled onto the client thread by `ClientProxy` into `ClientWeatherState.handle`:

- Actions: `CLEAR=0`, `SNAPSHOT=1`; payload carries dimension, server simulation time, bounded warning list
  (`MAX_WARNINGS=32`) and observed hazard list (`MAX_HAZARDS=32`).
- Warning wire fields: id, type/severity/state enum ordinals, active, confidence, center/radius, issued/updated/expires
  times, source hazard/storm/tornado IDs, transitions, polygon points (capped at `MAX_POLYGON_POINTS=16`), and UTF-8
  summary (capped at `MAX_SUMMARY_LENGTH=256` bytes). Hazard wire fields: id, type/severity, active, intensity,
  center/start/end coordinates, radius, length, heading, observed/last-observed/expires times and source IDs.
- Decode rejects unknown versions, invalid actions/enums, oversized counts/polygons/summaries, clear packets with
  entries and truncated strings; core `WarningAlert`/`ObservedHazard` constructors sanitize non-finite/out-of-range
  numeric wire values so no NaN/Infinity reaches client state. Encode truncates outgoing lists to caps and cleanly
  encodes empty/clear snapshots.
- `ServerWeatherRuntime.syncClients()` sends a snapshot each sync interval (10 ticks) when hazard or warning sync is
  enabled, filtered per player by awareness range plus warning/hazard footprint radius and capped; `clearClients()`
  and `clearWeather()`/`shutdown()` send `CLEAR` messages.
- `ClientWeatherState` stores warnings/hazards separately from the storm dimension snapshot:
  - SNAPSHOT replaces warning/hazard lists, records server time and clears only that warning storage on dimension
    mismatch; CLEAR clears warnings/hazards and records the cleared dimension; full `clear()` (world unload/disconnect
    and weather CLEAR) clears storm and warning state; same-dimension weather snapshots keep warnings.
  - A 0.05 s/client-tick warning clock advances even without storm snapshots and prunes expired/expired-state warnings
    and inactive/expired hazards, using strict `expiresAt < now` (the expiry instant itself remains active, matching
    `WarningAlert.isActiveAt`/`ObservedHazard.isActiveAt`). `activeWarnings()`, `activeWarnings(World/int)`, `activeHazards()`,
    `hasWarnings(...)` and `debugWarningLines(World/int)` return copies and empty lists for unavailable/other
    dimensions (never invented warnings).
- `WeatherHudRenderer` draws a right-aligned `WARNINGS N` banner/list (up to 4 lines, severity-colored, type/severity/
  state/confidence/remaining seconds/summary) whenever active observed warnings exist for the current world dimension,
  independently of barometer pinning and storm activity. Existing barometer HUD behavior remains when pinned and a
  storm is active. `ClientWeatherState.debugWarningLines` provides readable debug visibility of the same warnings.

## Configuration and defaults

No new Forge categories or keys are required by M6.3; it consumes the existing M6.2f `weather.hazards`,
`weather.warnings`, `weather.verification` settings (enabled by default/opt-out) plus existing `weather.awareness`
siren/range/cooldown knobs (`enableSirenBlock=true`, `sirenRadiusBlocks=256`, `sirenCooldownTicks=1200`) and
`awarenessRangeBlocks` for sync/command ranges. Pure monitor defaults, finite clamps, caps and Forge tables remain
documented in `docs/CONFIGURATION.md` §5.8. Network caps are fixed protocol constants (32 warnings, 32 hazards, 16
polygon points, 256-byte summary) and persistence is bounded by existing monitor/grid caps.

## Assumptions, simplifications and deferred scope

- `ASSUMPTION` — server monitors consume the first observer position for grid proxies and verification forecast
  observer coordinates; vector algebra is shared with the pure-core monitors. Playerless/offscreen ticks pass no
  strikes/storms and never invent warnings.
- `ASSUMPTION` — client warning expiry uses a local 0.05 s/tick clock starting at the server snapshot timestamp;
  clock drift until the next 10-tick snapshot is bounded and warnings are replaced by subsequent snapshots. This is
  presentation expiry, not authoritative simulation.
- `ASSUMPTION` — persistence stores the full bounded grid snapshot compactly in NBT; v4 top-level simulation
  validation remains strict for legacy corruption safety, while optional v4 sections fall back independently with
  warnings.
- **Deferred / out of scope:** block/entity damage, block grief, crop/soil/hunger/fire gameplay, barometer/siren
  redesign, final art/GUI/web frontend, full 3D CFD/bin microphysics/cloud-resolving solver, calibrated
  NWP/operational radar, future tornado genesis/path/intensity/EF/ETA prediction and M6.2g climate regimes.
- **Manual in-game validation** is recorded in the M6.3h passes; automated unit, headless app, server and client game
  tests cover the implementation.

## Tests

Unit/integration suites: `WeatherMonitorRuntimeTest`, `WeatherRuntimePersistenceTest`, `WeatherSavedDataTest`,
`SirenWarningServiceTest`, `CommandFuzziWeatherTest`, `MessageWarningSyncTest`, `ClientWeatherStateTest` plus existing
M6.2f hazard/warning/verification/config/app suites. Game tests: `ServerRuntimeGameTests` (explicit opt-out legacy
check, active hazards/warnings/verification, status/commands, siren trigger, full runtime NBT round-trip, paused
no-observer behavior) and `ClientWorldGameTests` (client warning/hazard sync, debug lines, clear packet).
