# Backend seasons, multi-day climate regimes, ocean memory and land hydrology (M6.3d)

M6.3d extends the bounded deterministic backend with a pure time-based season foundation, opt-in multi-day climate
regimes, opt-in ocean SST/current/heat-transport/moisture-recycling memory and opt-in land-memory/surface-hydrology
proxies. New behavior is disabled by default (`weather.regimes`, `weather.ocean`, `weather.hydrology`) and preserves
legacy/M6.3c outputs. None of these models is a full ocean/CFD/PDE solver, observational data assimilation, NWP or
Minecraft gameplay/crop/block/Serene Seasons implementation.

## 1. Backend season tracker (core foundation only)

`SeasonTracker` (with `Season`, `SeasonTracker.SeasonState` and `SeasonTracker.Snapshot`) is a deterministic pure
time-based tracker exposed through `ClimateProvider.seasonTracker()/seasonState()` and
`AtmosphericRuntime.seasonTracker()/seasonState()`:

- Input: world time ticks (1 day = `ClimateConfig.WORLD_TICKS_PER_DAY`, year = `daysPerSeason * 4`), days-per-season
  and hemisphere from `ClimateConfig`/`SeasonClock`.
- Output: `seasonIndex` (0..3), `seasonName` (Spring/Summer/Fall/Winter), `seasonProgress01`, `yearIndex`,
  `yearFraction`, `dayOfYear`, `southernHemisphere`/hemisphere name, smooth `seasonalPhase01`/`seasonalPhaseRadians`,
  and smooth temperature/humidity factors. The southern hemisphere shifts the seasonal phase by half a year while
  keeping the calendar year.
- Persistence/diagnostics: `snapshot(worldTimeTicks)` and `describe(worldTimeTicks)` are stable; world-time snapshots
  reproduce the state exactly. It does **not** affect gameplay, crop growth, blocks, HUD, commands or Serene Seasons;
  it exists as a core API foundation for later season work.

## 2. Opt-in multi-day climate regimes

`ClimateRegimeConfig` and `ClimateRegimeModel` provide design-level deterministic multi-day/seasonal regimes driven by
seed, config, simulated time and the season state:

- **Indices/envelopes**: ENSO-like multi-year index (`ensoIndex` [-1,1]), NAO-like index (`naoIndex` [-1,1]),
  monsoon-like wet/dry seasonal regime (`monsoonIndex` [0,1]), blocking (`blocking01` [0,1]), jet-regime persistence
  (`jetRegimeIndex`, `jetSpeedFactor`), storm-track shifts (`stormTrackShiftX/Z` normalized), seasonal storm-frequency
  multiplier (0.25..2.0), wet/dry spell memory (`wetDryIndex`, `wetSpellSeconds`, `drySpellSeconds`), and bounded
  temperature/moisture anomaly scalers. Periods, amplitudes and modulation are configurable with hard clamps.
- **Reproducibility/persistence**: target envelopes are pure deterministic functions of config/seed/time/season;
  the stateful model relaxes bounded state with configurable timescales, accumulates wet/dry spell durations under
  thresholds, and exposes optional snapshots (`ClimateRegimeModel.Snapshot`) persisted in `AtmosphericSnapshot`/NBT.
- **Coupling when enabled**: `AtmosphericRuntime` advances the regime model, applies bounded temperature/moisture/wind
  regime tendencies to the grid, feeds `stormTrackShiftX/Z` as bounded storm-motion offsets and feeds the seasonal
  storm-frequency multiplier into `WeatherSimulation` spawn intervals. Climate-regime forcing is reported in
  `GridDiagnostics` and `/fw weather status`.
- **Honesty**: these are deterministic proxy envelopes (sine/hash/persistence curves), not observational ENSO/NAO/
  monsoon datasets, not data assimilation, not calibrated operational forecasts and not future tornado prediction.

## 3. Opt-in ocean memory and land-ocean coupling

`OceanMemoryConfig` and `AtmosphereGrid` add bounded per-column ocean proxies enabled only when the atmosphere grid
and `weather.ocean.Enable Ocean Memory=true`:

- **SST anomalies**: water cells evolve bounded `oceanSstAnomalyC` toward a seed/spatial/time plus regime-forced
  target (ENSO/NAO/wet-dry coupling) with configurable mixed-layer depth and per-hour relaxation, hard-capped by
  `Max Sst Anomaly C` (default 4 C, max 12 C).
- **Ocean heat transport and currents**: bounded `oceanCurrentXMps/ZMps` gyre/meander proxies (capped by config max
  current) drive neighbor-SST gradient heat flux `oceanHeatTransport01` [-1,1], relaxing SST anomalies with a bounded
  heat-transport gain; water surface temperature/humidity receive bounded coupled adjustments when surface physics is
  enabled.
- **Large-scale land-ocean moisture recycling**: land/vegetation cells within a bounded configurable radius of water
  cells receive a bounded `landOceanRecycling01` proxy (water fraction, monsoon/SST coupling) and small bounded
  moisture additions to surface/root-zone/low-level humidity, tracked by `oceanRecycledMoistureTotal01`.
- **Persistence/diagnostics**: arrays and totals are included in optional grid snapshot/NBT (`m63d` compound), restored
  with zero defaults from older saves, clamped/finite, and exposed through `GridDiagnostics`, `/fw weather status` and
  WeatherApp (`ocean.csv`/`m63d`). This is a coarse ocean/land-moisture proxy, not an ocean PDE/GCM or real
  bathymetry/current dataset.

## 4. Opt-in land memory and surface hydrology

`HydrologyConfig` extends the single-column `SurfaceConfig` hydrology in `AtmosphereGrid` when
`weather.hydrology.Enable Hydrology=true` (with surface physics enabled):

- **Runoff and lateral soil-water/river routing**: bounded `runoff01` generated from excess soil moisture, surface
  precipitation proxy and recycling; bounded lateral soil-water transfers between neighboring cells (weighted by
  moisture gradient/elevation) tracked by `hydrologyLateralTotal01`; deterministic downhill accumulation/routing into
  `riverFlow01` with `hydrologyRoutedTotal01`.
- **Flood storage/spill**: `riverFlow01` above `Flood Threshold 01` spills into bounded `floodStorage01`, drains
  gradually and feeds small bounded surface moisture; tracked by `hydrologyFloodSpillTotal01`.
- **Wet/dry spell memory**: per-column `wetSpellSeconds`/`drySpellSeconds` accumulate against wet/dry moisture
  thresholds with opposite-spell decay and a hard max-spell cap; `wetDryMemory01` relaxes [-1,1].
- **Persistence/diagnostics**: optional grid snapshot/NBT arrays/scalars with zero defaults for old saves; exposed via
  `GridDiagnostics`, `/fw weather status` and WeatherApp (`hydrology.csv`/`m63d`). No Minecraft block/fluid placement,
  damage, crop/soil growth or gameplay effects occur; this is a bounded surface proxy, not a hydraulic solver.

## 5. Config, persistence, WeatherApp and tests

- Forge categories: `weather.regimes`, `weather.ocean`, `weather.hydrology`. Every new feature switch defaults to
  `false`; legacy/M6.3c behavior and app file counts remain unchanged when off.
- Backward-compatible optional NBT: grid `m63d` compound and atmosphere `climateRegime` compound; missing keys decode
  to zero/disabled/neutral defaults. `WeatherSavedData` stays version 4 with optional nested fields.
- WeatherApp: new `regimes` preset enables grid/surface/microphysics/regimes/ocean/hydrology (15 files with
  `--format=all`, adding conditional `regimes.csv`, `ocean.csv`, `hydrology.csv`), `regimes.*`/`ocean.*`/
  `hydrology.*` overrides/provenance, `m63d` text/JSON summary/notes and schema `m6.3d-weather-app-1`; existing
  presets (smoke 7, climatology 14, baroclinic 14, lightning 15) keep their file counts and disabled diagnostics.
- Tests: `SeasonTrackerTest`, `ClimateRegimeModelTest`, `OceanMemoryTest`, `HydrologyMemoryTest`,
  `ConfigM63dMappingTest`, `M63dRuntimeIntegrationTest`, `M63dPersistenceTest`, `WeatherAppM63dTest`,
  `M63dPerformanceTest` and server game-test checks cover determinism, bounds, legacy-off defaults, snapshot/NBT and
  no-gameplay/no-future-prediction honesty.

## 6. Out of scope and deferred work

Full Serene Seasons cleanroom/features, season gameplay/crop/block/GUI/command integration, full ocean/CFD/PDE or
primitive-equation/NWP solver, observational data assimilation, calibrated operational forecasts, real
bathymetry/current/reanalysis datasets, Minecraft block/fluid/damage/crop/soil gameplay, UI redesign and future
tornado prediction. Manual in-game validation remains not done and is tracked in
`docs/M6.3d_CLIMATE_REGIMES_OCEAN_LAND_MEMORY_CHECKLIST.md`.
