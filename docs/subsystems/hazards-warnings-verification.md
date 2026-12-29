# Observed hazards, warnings, forecast uncertainty and verification (M6.2f)

M6.2f is a pure-core, Minecraft-agnostic preparation layer for M6.3. It adds deterministic observed/current hazard
footprints, an honest observed-hazard warning/alert lifecycle, storm-only forecast uncertainty windows and a
forecast/warning verification and hindcast recorder. M6.2f itself did not add Minecraft sirens, damage, block/entity
gameplay or future tornado prediction; M6.3 subsequently wires these monitors into the Minecraft server runtime,
versioned world saves, observed-warning sirens, `/fw` commands and client warning/hazard sync/HUD (see the M6.3 section
below), still without damage/block/entity gameplay or future tornado prediction.

After manual validation the Forge categories are enabled by default (opt-out; explicit `false` preserves legacy/M2–M6.2e
runtime behavior, report counts and tests; weatherApp presets/CLI overrides remain explicit). Pure-core builder defaults
remain disabled unless the explicit enabled value is supplied.

## Package layout (`weather.hazard`)

| Type | Role |
|---|---|
| `HazardType`, `HazardSeverity` | Observed hazard taxonomy and deterministic severity buckets with `isAtLeast`. |
| `HazardConfig` | Immutable bounded tuning for observed hazard footprints/swaths; explicit opt-out disables. |
| `ObservedHazard` | Immutable finite hazard footprint/segment/capsule or circular area with intensity, severity, observed/expiry times and source storm/tornado IDs. |
| `HazardMonitor` | Deterministic observer that derives hazards from current storm/tornado/lightning state and optional grid microphysics proxies; handles refresh, expiry and bounded retention. |
| `WarningState`, `WarningAlert` | Warning lifecycle state (`ISSUED`/`UPDATED`/`EXPIRED`) and immutable alert with polygon/radius geometry, confidence, validity window and source IDs. |
| `WarningConfig`, `WarningMonitor` | Bounded observed-hazard-only warning issue/update/expire monitor with per-source/type cooldowns. |
| `VerificationConfig` | Immutable tuning for verification intervals/caps/tolerances and uncertainty perturbations; explicit opt-out disables. |
| `ForecastUncertainty`, `ForecastUncertaintyEngine` | Storm-only arrival/range/ETA/bearing uncertainty windows/cones derived from the existing `ForecastEngine`/`StormTrack`; never predicts tornadoes. |
| `VerificationSummary`, `VerificationMonitor` | Forecast/warning verification metrics, replay/hindcast recorder and snapshot/restore validation. |

## Observed hazard footprints (`HazardMonitor`)

`HazardMonitor.update(now, storms, tornados, strikes, gridReflectivityDbz, gridRainRate01, gridHailProxy01)`
derives hazards from existing runtime state without duplicating physics:

- **Tornado track** — active simulated tornadoes with an available parent/simulated `TornadoTrack` and peak wind at or
  above `tornadoMinPeakWindMps`; footprint radius is the observed tornado radius scaled by `tornadoRadiusScale`
  (clamped to `[10, maxRadiusMeters]`), track point preserved as the swath start.
- **Downburst / straight-line wind swath** — active simulated storms whose downdraft proxy meets
  `downburstMinDowndraft01` and whose wind/downdraft proxy meets `downburstMinWindMps`; a bounded capsule/swath along
  the storm heading uses `downburstLengthFactor`/`downburstWidthFactor` and `maxLengthMeters`/`maxRadiusMeters` caps.
- **Hail swath** — active simulated storms whose hail proxy (or bounded grid graupel/hail proxy limited by storm
  precipitation) meets `hailMinIntensity01`; bounded capsule along storm heading using `hailLengthFactor` and
  `hailWidthFactor`.
- **Heavy-rain / flash-flood index** — active simulated storms whose current precipitation proxy or grid surface rain
  rate meets `floodMinRainRate01`; bounded circular footprint using `floodRadiusFactor`.
- **Lightning risk** — recent observed `LightningStrike` records within `lightningDurationSeconds`, dated no later
  than `now` and not belonging to a known paused/offscreen/non-simulated storm, produce bounded circular risk areas
  around strike positions with `lightningRadiusMeters`.

Every hazard row has finite geometry/severity/intensity and `firstObservedAtSeconds <= lastObservedAtSeconds <=
expiresAtSeconds`. While a hazard is observed again it refreshes its expiry; paused/offscreen/non-simulated storms,
tornados and strikes are ignored so no hazards are invented or refreshed from paused data. Expired hazards are marked
inactive and retained only within `maxHazards` (evicting oldest/inactive rows deterministically).

`ObservedHazard.contains(x,z)` and `intersectsCircle(x,z,r)` provide deterministic point/circle footprint checks for
tests and diagnostics.

## Warning/alert lifecycle (`WarningMonitor`)

Warnings are triggered **only** by active `ObservedHazard` rows whose intensity and computed confidence meet
`minIntensity01`/`minConfidence01`:

- Warning types match the observed hazard type; severity comes from the observed hazard severity.
- Each warning has a polygon (four-corner padded hazard segment/area) and bounding radius, confidence in `[0,1]`,
  issued/updated/expires times, source hazard/storm/tornado IDs and a summary string.
- Per-source/type cooldowns: `issueCooldownSeconds` blocks new warnings after issuance; `updateCooldownSeconds`
  controls updates of an active warning while its triggering hazard persists. Updates keep the warning ID and issued
  time, advance `updatedAtSeconds`/`expiresAtSeconds` and increment transitions.
- Warnings expire deterministically when their validity window elapses without a refreshed observed hazard. Expired
  rows remain in bounded retention (`maxWarnings`) for diagnostics/hindcast.
- Paused/offscreen state produces no active observed hazards and therefore no new warnings. Warnings never forecast
  future tornado genesis/path/EF/ETA or any future hazard.

## Forecast uncertainty (`ForecastUncertaintyEngine`)

`ForecastUncertaintyEngine.window(track, observerX, observerZ, now, horizon, config)` calls the unchanged
`ForecastEngine` for the nominal storm-only forecast, then evaluates a small deterministic fixed member set at the
same time (nominal, lateral offsets, speed perturbation, radius perturbation and heading perturbation) clamped to
`maxUncertaintyMeters` and hard finite caps. It produces:

- `minRangeBlocks <= nominalRangeBlocks <= maxRangeBlocks`;
- `minBearingDegrees <= nominalBearingDegrees <= maxBearingDegrees` (ordered finite heading envelope in `[0,360]`;
  an envelope that crosses north expands to the bounded full compass span `0..360` so wrapped bearings remain covered);
- when a simulated approaching nominal `NOWCAST` has a finite ETA: `minEtaSeconds <= nominalEtaSeconds <=
  maxEtaSeconds` and `hasEtaWindow=true`;
- otherwise ETAs stay `-1` (`WeatherForecast.UNKNOWN_ETA_SECONDS`) and `hasEtaWindow=false` with explicit
  "no ETA" summary — no ETA is invented for paused/offscreen/receding/unavailable tracks.

Uncertainty is storm-only and contains no tornado forecast/genesis/path/EF/ETA fields. Existing `ForecastEngine`
outputs are unchanged.

## Verification and hindcast (`VerificationMonitor`)

`VerificationMonitor` records prior storm forecasts (`recordForecast`, interval-controlled in weatherApp) and
warnings (`recordWarning`) and compares them with observed storm arrivals and active hazards (`observe`):

- A recorded `NOWCAST` forecast with `simulated=true` resolves `HIT` when a simulated active storm with matching ID is
  observed within its radius plus `rangeToleranceMeters` of the forecast observer position; it records observed
  arrival, lead time, ETA error (when finite ETA existed), range error and Brier component `(confidence - 1)^2`.
  Paused/offscreen `OUTLOOK`/`UNKNOWN` records never resolve as hits even if that storm later becomes simulated.
- A `NOWCAST` forecast that passes its resolution deadline without arrival resolves `FALSE_ALARM` with Brier
  component `confidence^2`; the deadline is the maximum of `issued + horizon + arrivalToleranceSeconds` and, when a
  finite ETA existed, `issued + eta + etaToleranceSeconds`. Non-nowcast `OUTLOOK`/`UNKNOWN` records resolve honestly as
  `OUTLOOK`/`UNKNOWN` after the horizon without being counted as false alarms and without ETA/range error claims.
- Simulated active storms arriving at the observer without any prior/current nowcast record count once per storm as a
  forecast miss.
- A warning record overlapping an active observed hazard of the same type on a later observation tick while still
  inside its validity window resolves `VERIFIED` with lead time and Brier component `(confidence - 1)^2`; same-tick
  issuance does not self-verify, so warnings are verified against subsequent observed outcomes. Expiry without a
  matching observed hazard resolves `FALSE_ALARM` with Brier component `confidence^2`.
- Active observed hazards not covered by any same-type active warning count once per hazard as a warning miss.
- `VerificationSummary` exposes hit/false-alarm/miss rates, Brier score, mean absolute ETA/range error, mean lead time
  and warning summaries. Rates/means are `NaN` when no resolved samples exist; formatters render them `n/a`/JSON
  `null`. Deterministic replay/hindcast from a snapshot reproduces identical outcomes/metrics.

Offscreen/paused tracks have `simulated=false`, resolve as `OUTLOOK`/`UNKNOWN` without ETA, and never appear as hits or
false alarms. Unavailable data is reported honestly as unavailable rather than filled with invented values.

## Snapshot/restore validation

`HazardMonitor.Snapshot`, `WarningMonitor.Snapshot` and `VerificationMonitor.Snapshot` capture bounded immutable
state; `restore` validates the entire snapshot into temporary collections before replacing live state, rejecting null
snapshot/collections, non-finite times or required numbers, negative counters, null entries, invalid IDs and oversized
record lists without partially mutating an existing monitor on failure. Existing old `AtmosphericSnapshot` constructors
and M6.2c–M6.2e snapshot constructors are unchanged; pure hazard/warning/verification snapshots are additive and
validated on restore.

## Configuration

Forge categories (all enabled by default/opt-out after validation; invalid values are clamped by pure builders and `Config` falls back to
defaults with a warning if mapping fails):

- `weather.hazards` → `Config.hazardConfig()` / `HazardConfig` (21 knobs: enable, max hazards 8..256, durations
  10..3600 s, thresholds 0..1 or m/s, length/width/radius factors, radius/length caps).
- `weather.warnings` → `Config.warningConfig()` / `WarningConfig` (11 knobs: enable, max warnings 8..256,
  issue/update cooldown 0..3600 s, duration 10..3600 s, intensity/confidence 0..1, padding 0..500 m, confidence
  weights 0..1).
- `weather.verification` → `Config.verificationConfig()` / `VerificationConfig` (12 knobs: enable, record interval
  1..3600 s, forecast/warning record caps 16..2048/16..1024, arrival/ETA/range tolerances, heading spread 0..60°,
  speed/lateral/radius uncertainty perturbations, max uncertainty spread 100..20000 m).

The headless app exposes matching `hazard.*`, `warning.*` and `verification.*` knobs with validated ranges and
default/preset/override provenance. Full default/range tables live in `docs/CONFIGURATION.md` §5.8.

## WeatherApp integration

New presets `hazards` and `verify` enable the M6.2c grid, M6.2d surface/terrain, M6.2e microphysics and M6.2f
hazard/warning/verification backends. Both write 15 files with `--format=all`: the existing 12 plus `hazards.csv`,
`warnings.csv` and `verification.csv`. Legacy 7, M6.2c 10, M6.2d 11 and M6.2e 12 file counts are preserved because
each new CSV is written only when its matching M6.2f backend is enabled (`hazards.csv` with `hazard.enabled`,
`warnings.csv` with `warning.enabled`, `verification.csv` with `verification.enabled`).

When warnings are disabled while verification is enabled, weatherApp still verifies forecasts but does not count
unconfigured warning coverage as warning misses. Text/JSON include `hazards`, `warnings`, `uncertainty` and
`verification` sections with observed footprints, warning
lifecycle geometry/states, bounded uncertainty windows and verification summaries/records. JSON schema is
`m6.2f-weather-app-1`. Paused/offscreen runs preserve `simulated=false`, no ETA invention, no future tornado
forecast/genesis/path/EF/ETA and no NaN/Infinity. `hazards.csv`/`warnings.csv` contain bounded finite rows;
`verification.csv` contains forecast rows, warning rows and `summary` metric rows (rates, Brier score, MAE,
lead time, hit/false-alarm/miss counts).

## Assumptions, simplifications and deferred scope

- `ASSUMPTION` — hazard footprints/swaths are bounded engineering proxies derived from existing storm/tornado/lightning
  and grid microphysics state, not physical damage/impact polygons or visibility observations.
- `ASSUMPTION` — warning confidence is a deterministic weighted combination of intensity, severity and base
  confidence; polygons are padded bounding capsules/boxes around observed hazards and do not forecast future motion.
- `ASSUMPTION` — forecast uncertainty uses a fixed small perturbation member set around the existing straight-line
  storm-only `ForecastEngine`, not an ensemble Kalman filter or operational probabilistic forecast.
- `Simplified` — verification metrics are simple deterministic event/MAE/Brier summaries over retained records; no
  calibrated statistical significance or ROC skill scores.
- **Deferred / out of scope:** block/entity damage, block grief, crop/soil, hunger/fire/block grief, barometer/siren
  redesign, final GUI/web frontend/art, full 3D CFD/full bin microphysics/cloud-resolving solver, calibrated
  NWP/operational radar, future tornado genesis/path/ETA/EF prediction, more tornado/supercell depth unless required
  for compatibility. M6.3 adds only non-destructive Minecraft integration (see below).
- **Manual in-game validation** was recorded in the M6.3h passes (hazards/warnings/verification lifecycle, siren, HUD,
  reload persistence).

## M6.3 Minecraft integration

M6.3 wires these monitors into Minecraft via `WeatherMonitorRuntime`/`ServerWeatherRuntime`, persists their snapshots
(plus full atmosphere/grid state) in `WeatherSavedData` version 4, drives observed-warning siren alerts when
`weather.warnings` is enabled while preserving legacy sirens when disabled, exposes `/fw hazards|warnings|verification`
and status output, and syncs bounded active warnings/hazards through `MessageWarningSync` to `ClientWeatherState` with
expiry/dimension/clear cleanup and `WeatherHudRenderer` warning banners/debug lines. No block/entity damage, block
grief, crop/soil/hunger/fire gameplay, barometer/siren redesign or future tornado prediction is added; manual in-game
validation is recorded in M6.3h. See [`docs/subsystems/minecraft-integration.md`](minecraft-integration.md) and
[`docs/M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md`](../M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md).

## M6.3a lightning electrification extension

M6.3a replaces the M6.2f-era storm-center lightning timer with deterministic electrification (`LightningModel`/
`ElectrificationState`) driven by updraft, hail/grid-graupel, instability and moisture with onset/shutdown hysteresis,
IC/CC/CG strike weighting, inside-storm CG target sampling and bounded leader/branch geometry. `HazardMonitor`
derives the `LIGHTNING_RISK` footprint from the current electrified storm footprint for the whole active period (legacy
strike-centered circles remain for standalone strikes), so warning geometry and thunder truth reflect current
electrification across the storm radius rather than only the 3-second post-strike window. Warnings remain
observed/current-hazard-only and never pre-strike predict or forecast tornadoes. Minecraft integration adds vanilla
`EntityLightningBolt` CG effects under world rules, delayed custom thunder and client geometry rendering; see
[`docs/subsystems/lightning.md`](lightning.md) and
[`docs/M6.3a_LIGHTNING_BACKEND_CHECKLIST.md`](../M6.3a_LIGHTNING_BACKEND_CHECKLIST.md).

## Tests

`HazardMonitorTest`, `WarningMonitorTest`, `ForecastUncertaintyEngineTest`, `VerificationMonitorTest`,
`HazardVerificationPerformanceTest`, `ConfigHazardVerificationMappingTest` and
`WeatherAppHazardVerificationTest` cover bounded footprints/swaths/expiry, warning lifecycle/honesty/cooldowns,
uncertainty ordering and no-tornado/no-ETA honesty, verification hits/false alarms/misses/metrics/replay/snapshots,
config mapping/clamps, app presets/overrides/formats/determinism/file counts and bounded performance budgets.

## M6.3e self-climatology/assimilation/predictive extensions

M6.3e adds bounded ensemble forecasting, observation-provider assimilation, model-output return-period/self-climatology
and probabilistic Brier/CRPS/reliability verification, plus a separate forecast-derived predictive warning lifecycle in
`weather.hazard`. Existing observed-hazard warnings/verification remain the default legacy path; predictive warnings
never emit tornado predictions and are not wired to Minecraft sirens/HUD/commands. See
`docs/subsystems/forecast-verification-assimilation.md`.
