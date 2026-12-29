# Ensemble forecasting, assimilation, self-climatology and predictive warnings (M6.3e)

M6.3e extends the pure-core forecasting/verification stack with bounded deterministic ensemble forecasts, an
observation/assimilation seam and EK-like cycle, model-output return-period/self-climatology and probabilistic
verification scores, and a forecast-derived predictive warning lifecycle separate from observed-hazard warnings. The
Forge switches are enabled by default after post-fix validation (opt-out; explicit `false` preserves legacy/M6.3d
outputs and WeatherApp preset file counts). No Minecraft protocol, renderer, siren/HUD/command/gameplay changes are
part of this milestone.

## 1. Bounded evolving ensemble forecasting

- `EnsembleForecastConfig` (category `weather.ensemble`, default enabled/opt-out): member count (12, 2..32), horizon
  (1800 s, 60..7200), perturbation scale (0.15, 0..1), speed/radius perturbation fractions (0.20/0.15, 0..1), heading
  spread (20 degrees, 0..90), spread inflation (0.05, 0..0.5), max spread scale (1500 m, 10..10000), covariance
  relaxation, hazard-probability threshold and record interval.
- `EnsembleForecastModel` perturbs the supplied `StormTrack` deterministically from seed/storm id/member index, evolves
  members to the forecast horizon, evaluates bounded forecasts and computes position spread, Pxx/Pxz/Pzz covariance
  (bounded/PSD-clamped to max spread scale), ETA spread, arrival/hazard/impact/severe probabilities, mean/max severity and
  per-member diagnostics. `EnsembleForecast` exposes these fields and a summary; no future tornado genesis/path/EF/ETA
  is ever produced. Disabled configs return a neutral nominal-member proxy with zero spread/probability and do not
  increment generation count.

## 2. Observation/analysis source seam and bounded assimilation cycle

- `ObservationProvider` is the pure seam for external or synthetic observations (`observe(now, tracks)`, `sourceName()`,
  `synthetic()`). `SyntheticModelObservationProvider` deterministically generates bounded noisy storm observations plus a
  bounded environment anomaly sample for tests/WeatherApp. No real observational, reanalysis or NWP data is bundled.
- `AssimilationConfig` (category `weather.assimilation`, default enabled/opt-out): observation weight (0.35, 0..1),
  max innovation meters (250, 1..5000), max velocity innovation (8 m/s, 0..100), max environment innovation (0.5, 0..5),
  initial covariance (0.6, 0.01..1), covariance floor/ceiling (0.05/1.0), covariance growth per second and assimilation
  interval.
- `AssimilationCycle` performs a bounded diagonal Ensemble-Kalman-like analysis update: covariance grows/relaxes within
  bounds, innovations are gated/capped, scalar Kalman gain updates storm position/velocity/radius/intensity and bounded
  environment anomalies, covariance shrinks toward floor, rejected innovations leave analysis unchanged, and bounded
  update/snapshot diagnostics are exposed. This is a bounded EK-like proxy, not a full matrix EnKF or real-data
  assimilation/NWP system.

## 3. Self-climatology, return periods and probabilistic verification

- `ReturnPeriodConfig` (category `weather.calibration`, default enabled/opt-out): sample bounds (min 8, max 256),
  return-period range (2..100 years by default), verification record interval and reliability bins (5, 2..10).
- `ReturnPeriodClimatology` records the model's own bounded hazard/severity outputs in a capped sample reservoir and
  derives mean/std plus return-period levels (2/5/10/25/50/100 years) using empirical quantile/interpolation when enough
  samples exist and bounded mean+std extrapolation otherwise; levels are clamped [0,1] and labelled proxy/empirical.
  These are self-climatology statistics from the model's own long-run outputs, never real-world-calibrated values.
- `ProbabilisticForecastVerifier` records bounded probabilistic forecasts with ensemble samples, resolves them against
  supplied outcomes/observations, and computes Brier score, CRPS-like ensemble score, hit/false-alarm/miss rates,
  reliability bins and calibration error. Without an observation provider outcomes are model self-consistency only.
- `ForecastAssimilationRuntime` orchestrates ensemble forecasts, synthetic/external assimilation, self-climatology,
  periodic probabilistic verification (resolving due records against later track outcomes) and predictive warnings with
  deterministic snapshots/restore.

## 4. Predictive probabilistic warnings (pure backend)

- `PredictiveWarningConfig` (category `weather.predictive`, default enabled/opt-out): min probability/confidence (0.35),
  issue/update cooldowns (30/10 s), warning duration (180 s), max lead (1800 s) and max warnings (32).
- `PredictiveWarning`/`PredictiveWarningMonitor` issue/update/expire forecast-derived warnings from bounded
  `EnsembleForecast` impact probability and confidence, with lead time, expiry, cooldowns, cap and snapshot/restore.
  They are separate from `WarningMonitor` (observed-hazard-driven) and use non-tornado hazard types only; they never
  predict future tornado genesis/path/EF/ETA and are not wired to Minecraft sirens/HUD/commands.

## 5. Config, persistence, WeatherApp, diagnostics and tests

- Forge categories `weather.ensemble`, `weather.assimilation`, `weather.calibration`, `weather.predictive`; enabled by
  default with explicit opt-out `false` preserving M6.3d/legacy behavior.
- Optional backward-compatible NBT: `WeatherSavedData` version 4 stores an optional nested `m63e` compound via
  `WeatherNbtCodec` (ensemble/assimilation/climatology/verifier/predictive snapshots); missing legacy keys restore
  neutral/empty defaults. `WeatherMonitorRuntime`/`ServerWeatherRuntime` own and tick the runtime when enabled and expose
  `ensemble=`, `assimilation=`, `calibration=` and `predictive=` status diagnostics.
- WeatherApp: new `ensemble` preset (15 files with `--format=all`: base + grid + verification + new `ensemble.csv`,
  `assimilation.csv`, `calibration.csv`, `predictive_warnings.csv`), new `ensemble.*`/`assimilation.*`/`calibration.*`/
  `predictive.*` overrides/provenance, `m63e` text/JSON summary/notes and schema `m6.3e-weather-app-1`; legacy smoke
  (7 files), climatology (14), baroclinic (14), lightning (15) counts and disabled diagnostics are preserved.
- Tests: `EnsembleForecastModelTest`, `AssimilationCycleTest`, `ReturnPeriodVerificationTest`,
  `PredictiveWarningMonitorTest`, `ForecastAssimilationRuntimeTest`, `ConfigM63eMappingTest`, `M63ePersistenceTest`,
  `WeatherAppM63eTest`, `M63ePerformanceTest` plus server game-test status checks cover evolution, bounds, determinism,
  assimilation gating, calibration/Brier/CRPS, predictive lifecycle, legacy-off neutrality, optional NBT and honesty.

## 6. Out of scope and deferred work

Real observational/reanalysis datasets, real-world calibrated operational NWP/EnKF, full primitive-equation/CFD/PDE
solvers, Minecraft protocol/client grid sync/renderer/HUD/siren/command/gameplay integration, damage/block/crop/soil
gameplay, UI redesign and future tornado prediction. Post-fix manual in-game validation passed and is tracked in
`docs/M6.3e_FORECAST_VERIFICATION_ASSIMILATION_CHECKLIST.md`.
