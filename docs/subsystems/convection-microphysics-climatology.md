# Convective fidelity, microphysics fidelity and storm climatology (M6.3c)

M6.3c advances the bounded deterministic storm, microphysics and tornado layers. After manual/headless validation the
new features are enabled by default/opt-out through `weather.fidelity`, `weather.climatology` and
`weather.microphysics` (`Enable Microphysics Fidelity`); explicit `false` preserves legacy/M6.3b behavior. None of
these models is a cloud-resolving/PDE solver, a multi-moment/bin microphysics scheme, an operational NWP system or an
observational storm-track dataset.

## 1. Storm morphology and convective fidelity

`StormFidelityConfig`, `Storm`, `StormEvolution`, `WeatherSimulation` and `WeatherApp` expose bounded deterministic
morphology proxies when `weather.fidelity.Enable Storm Fidelity=true`:

- **LP / classic / HP supercell subtypes**: determined from storm moisture relative to `Lp Moisture Max 01` (default
  0.55, 0.25..0.75) and `Hp Moisture Min 01` (default 0.78, 0.5..0.95; always at least LP + 0.05). LP favors a
  larger anvil/overshooting top and large-hail proxy, classic is intermediate, HP favors heavier precipitation
  efficiency, outflow/cold-pool coupling and lower-cloud-base rain mass with smaller hail stones. Subtype is
  `NONE` for non-supercells.
- **Anvil/outflow/cold-pool/updraft/rotation/precipitation diagnostics**: `anvil01`, `outflow01`,
  `overshootingTop01`, `updraft01`, `coldPoolCoupling01`, `precipitationEfficiency01`, `hailSizeMm`,
  `organizationCoupling01`. All are clamped to `[0,1]` except hail diameter `[0,200]` mm; all are finite.
- **MCS/bow/squall coupling**: `McS Bow Organization Gain` (default 0.3, 0..2) couples cold-pool strength, outflow
  and anvil proxies into bounded organization/evolution coupling; single cells receive 35% of the gain. Existing
  bow-apex/rear-inflow-notch/organization proxies continue to work and are boosted in a bounded way.
- **Persistence/sync/reporting**: optional storm snapshot/NBT fields (`supercellSubtype`, `anvil01`,
  `outflow01Fidelity`, `overshootingTop01`, `updraft01`, `coldPoolCoupling01`, `precipitationEfficiency01`,
  `hailSizeMm`, `organizationCoupling01`), `SyncedStorm`/`MessageWeatherSync` extended fields, and
  `/fw weather status` subtype/anvil/outflow/cold-pool/precip-efficiency/hail diagnostics.

## 2. Bounded grid microphysics fidelity

When the atmosphere grid and `weather.microphysics.Enable Microphysics=true` are active and
`Enable Microphysics Fidelity=true` is set, `AtmosphereGrid` adds deterministic bounded proxies:

- **Two-moment-like hail proxy** (not bin microphysics): per-cell `hailMass01`, `hailNumber01`,
  `hailMeanDiameterMm`, `hailMaxDiameterMm` with `Hail Size Gain` (1.0, 0..4), `Max Hail Diameter Mm` (80, 5..200)
  and `Mass Number Coupling` (0.5, 0..1). Diameters are bounded by the configured maximum and hard 200 mm cap; mass and
  number are clamped to normalized hydrometeor bounds.
- **Environment-coupled precipitation efficiency**: bounded `precipitationEfficiency01` couples cloud loading, updraft
  proxy, humidity, downdraft proxy and CAPE through `Precipitation Efficiency Updraft Gain` (0.35, 0..2),
  `Precipitation Efficiency Downdraft Penalty` (0.35, 0..2) and `Precipitation Efficiency Humidity Weight` (0.25,
  0..1), then blends with the legacy bulk efficiency without changing disabled behavior.
- **Anvil/outflow detrainment and storm↔grid↔cold-pool feedback**: `anvilIce01` and `outflow01` are fed by grid cloud
  ice/graupel/storm inputs through `Anvil Detrainment Gain` (0.35, 0..2) and `Outflow Detrainment Gain` (0.35, 0..2);
  anomalies are advected/diffused/decayed with the grid. `Graupel Hail Seeding Gain` (0.25, 0..2) couples storm hail
  and storm downdraft/outflow into graupel/hail seeding and cold-pool depth via
  `Cold Pool Downdraft Feedback Gain` (0.35, 0..2), with bounded deterministic feedback reported as
  `feedbackColdPoolAddedMeters`. Grid diagnostics expose mean/max hail mass, number, mean/max diameter, anvil ice and
  outflow.
- **Persistence**: optional grid snapshot/NBT arrays and scalar feedback fields; legacy snapshots without these keys
  restore to zero/disabled defaults.

## 3. Deterministic storm-track climatology envelopes

`StormClimatologyConfig`, `StormClimatologyModel`, `WeatherSimulation` and `WeatherApp` provide a design-level
climatology proxy (`weather.climatology.Enable Storm Climatology=true`, default/opt-out):

- **Envelope inputs**: seed, simulated time, seasonal period (90 days, 7..365), regime period (14 days, 1..120),
  base spawn interval (300 s, 30..3600), seasonal/regime spawn modulation, storm-type shares (single, multicell,
  squall, bow, MCS, supercell), LP/HP shares, intensity/hail/tornado propensity envelopes, preferred motion
  bearing/speed and spread. All values are finite and clamped; weights are normalized.
- **Envelope outputs**: `season01`, `regime01`, spawn interval, intensity/hail/tornado propensities, preferred motion
  bearing/speed, LP/HP/classic shares and normalized mode weights. `selectMode`/`selectSubtype` use deterministic
  weighted cumulative selection with seeded random draws.
- **Simulation integration**: when enabled, auto-spawn and boundary-bridge spawning select modes/subtypes from the
  envelope (subtypes when storm fidelity is also enabled), storms receive bounded preferred climatology motion, and
  `StormClimatologyModel.Stats` track long-run spawn/tornado counts, mean intensity/hail, track distance and
  mode/subtype mixes. Stats are optional in `WeatherSnapshot` and NBT.
- **Honesty**: reproducible deterministic design envelopes only — not historical storm-track data, not observational
  climatology, not NWP and not future tornado prediction / operational forecast skill.

## 4. Cyclic tornadogenesis and tornado kinematics/funnel proxies

With storm fidelity enabled, `Tornadogenesis`, `Tornado`, `TornadoProxyGeometry`, `WeatherSimulation`,
`SyncedTornado`, `MessageTornadoSync` and `WeatherSavedData` add:

- **Cyclic tornadogenesis**: after a tornado occludes/finishes, a bounded cooldown scaled by `Cyclic Cooldown Scale`
  (0.5, 0..1) allows a new cycle up to `Max Cycles Per Supercell` (4, 1..8) and existing active/global caps;
  `cycleIndex`, `occlusion01` and cyclic state persist/sync/report. Disabling cyclic tornadogenesis restores the
  legacy single-cycle path.
- **Subtype-dependent forcing**: LP scale 0.85 (0.25..1.5), HP scale 1.15 (0.25..2.0) applied to bounded tornado
  forcing; classic scale 1.0.
- **Richer bounded geometry**: `Tornado` exposes `occlusion01`, `vortexCoreRadiusMeters`, `debrisCloudRadiusMeters`;
  `TornadoProxyGeometry.boxesForFidelity` produces up to `MAX_FIDELITY_BOXES` slanted multi-segment funnel boxes
  using `Tornado Funnel Segments` (5, 3..9), `Vortex Tilt Gain` (1.0, 0..3) and `Debris Cloud Gain` (0.5, 0..2),
  including a `DEBRIS_CLOUD` placeholder box. All geometry is finite/bounded and deterministic; there is no vortex/CFD
  solver, damage physics or block/entity damage.

## 5. Config, defaults, persistence and WeatherApp

- Forge categories: `weather.fidelity`, `weather.climatology` and existing `weather.microphysics` fidelity keys.
  New feature switches default to `true` with explicit opt-out `false` preserving legacy/M6.3b outputs and file counts.
- Backward-compatible optional NBT fields for storms, tornados, grid arrays/feedback, and climatology stats;
  missing keys restore disabled/zero defaults. `MessageWeatherSync`/`MessageTornadoSync` carry new diagnostics
  (tornado sync version 2; version 1 payloads still decode).
- WeatherApp: new `climatology` preset (fidelity + microphysics fidelity + climatology, 14 files with
  `--format=all` adding conditional `fidelity.csv` and `climatology.csv`), `fidelity.*`/`climatology.*` overrides
  plus `microphysics.fidelityEnabled`/hail knobs, provenance/summary sections `m63c`, schema
  `m6.3c-weather-app-1`; legacy/smoke presets keep prior file counts and disabled diagnostics.

## 6. Out of scope and deferred work

Full multi-moment/bin microphysics, cloud-resolving/PDE/CFD vortex or weather solvers, operational NWP/radar/data
assimilation, real historical storm-track datasets, calibrated operational climatology/forecast skill, damage
physics, Minecraft block/entity damage or block grief, screen/UI redesign and future tornado prediction. Manual
in-game validation remains not done and is tracked in
`docs/M6.3c_CONVECTIVE_MICROPHYSICS_CLIMATOLOGY_CHECKLIST.md`.
