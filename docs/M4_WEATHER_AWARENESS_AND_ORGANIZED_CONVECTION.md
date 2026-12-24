# M4 — Weather Awareness & Organized Convection

M4 is the next planned execution milestone after M3/M3.5. It has two deliberately separate sub-milestones so the
tracking/testability layer lands before the storm-behavior rewrite that will need it.

This is a planning document, not an implementation claim. Tornadoes, supercell rotation and full 3D microphysics
remain outside M4.

## M4.1 — Weather Awareness & Observability

### Problem

M3/M3.5 made weather visible, but not legible or testable:

- `SyncedStorm` does not carry stage, velocity, remaining lifetime or hazard level, so a client cannot honestly show
  bearing, ETA or severity;
- `/fw` is operator-only and returns human-readable strings with no machine-readable report;
- there is no forecast, barometer, radar, warning or no-op access path;
- `SimulationEvent` is an in-memory capped list, and there is no scenario/golden runner across all storm modes and
  lifecycle stages.

### Scope

Player-facing:

- craftable barometer item with an optional pinned compass-strip HUD;
- bearing, range, ETA, type, mode/stage and hazard level;
- throttled storm-approaching and all-clear messages;
- craftable siren block with local warning/all-clear and throttling;
- permission-0 `/fw forecast` and coarse `/fw track`;
- HUD auto-hides when no storm is in range;
- no exact-position cheating by default; range-limited and configurable;
- a documented 12-system concurrent weather target with longer interest retention.

Debugger-facing:

- structured `/fw status`, `weather`, `weather track`, `diagnostics`, `environment`, `forecast`, `events`, `dump`;
- snapshot `save|load|diff`;
- `WeatherScenario` + `WeatherScenarioRunner` + text/CSV/JSON `WeatherReport`;
- fixed-seed golden reports across all storm modes and stages;
- text/CSV/JSON reports through `/fw dump` and pure scenario tests;
- client/server overlay parity checks.

### Data and protocol

- `SyncedStorm` additions: stage, quantized velocity, remaining lifetime, hazard.
- Pure `ForecastEngine`, `StormTrack`, `WeatherForecast`, `HazardLevel`.
- `MessageWeatherOutlook` (S2C) and rate-limited `MessageWeatherQuery` (C2S).
- Awareness-range filtering; no full moisture grid.
- Paused/offscreen storms must produce `UNKNOWN`/`OUTLOOK`, never a fabricated ETA.
- Packet payload remains under 4 KB and within the documented sync budget.

### Acceptance

- ETA decreases monotonically over scripted approaches; type/stage/hazard match the server.
- No HUD appears without the item; no empty field renders.
- One warning per storm/stage, plus all-clear.
- Paused storms never produce fabricated ETAs.
- `/fw forecast` and coarse `/fw track` work at permission level 0.
- `./gradlew weatherReport` is deterministic for a fixed seed and writes JSON/CSV/text.
- Scenario coverage includes all four current modes and all three lifecycle stages across cold/high,
  temperate and warm/humid regimes.
- Existing M1/M2/M3 tests remain green.

## M4.2 — Organized Convection

Implementation is tracked in
[`docs/M4.2_ORGANIZED_CONVECTION_CHECKLIST.md`](M4.2_ORGANIZED_CONVECTION_CHECKLIST.md).

### Problem

Storm behavior is currently age-driven rather than environment-driven:

- radius and intensity come primarily from `age/lifetime`;
- mode is selected once at spawn and never evolves;
- cold pools are rebuilt from peak intensity/radius;
- there is no condensate loading, precipitation mass or evaporative downdraft;
- storms never become bow echoes, MCSs or derecho-like systems;
- motion is scaled mean wind only.

### Scope

- bulk condensate/precipitation budget;
- precipitation loading and evaporative downdraft;
- dynamic cold-pool depth, buoyancy deficit, spreading and leading-edge velocity;
- environment-driven mode evolution with minimum dwell and hysteresis:
  - pulse → multicell;
  - multicell → squall line;
  - line → bow echo;
  - sustained pool/moisture → MCS;
- line footprint, bow apex and rear-inflow notch scalar;
- bounded density-current motion and wind-swath tracking;
- snapshot/NBT persistence and sync for new state;
- deterministic golden scenarios for every mode transition.

### Non-goals

- tornadoes, mesocyclones or rotation;
- full 3D pressure/velocity solver;
- new snow/ice/fog/dust microphysics;
- radar/reflectivity rendering;
- damage, fire or block grief;
- final visual art.

### Acceptance

- All storm modes have deterministic golden traces.
- Mode transitions have minimum dwell and bounded oscillation.
- Condensate mass closes within tolerance.
- Loading reduces updraft; evaporation strengthens downdraft and cold pool.
- Bow/MCS scenarios produce expected shape and motion within documented bounds.
- 600 × 1 s produces the same result as 1,200 × 0.5 s.
- Snapshot/restore reproduces the trajectory.
- Twelve storms stay within the documented tick and packet budget.
- Existing M1/M2/M3 and M4.1 tests remain green.

## Dependency order

M4.1 should merge first. Its track/report/scenario harness makes M4.2 reviewable and gives non-opped players value while
the deeper behavior work proceeds. M4.2 then builds on the same mainline.

## Explicitly deferred

- M5: supercells, mesocyclone/rotation, hook echo, tornado lifecycle/hazards;
- M5+: full 3D pressure/velocity/microphysics, radar reflectivity, forecast GUI/radar map, compatibility polish;
- true derecho/MCS climatology beyond the first organized-line model.
