# Coupled synoptic/baroclinic dynamics, conservation and resolved convection (M6.3b)

M6.3b upgrades the bounded deterministic synoptic layer beyond drifting analytic shapes, adds an auditable
mass/moisture/thermal-energy budget to the bounded atmosphere grid, and adds opt-in resolved-convection storm
initiation. It is still a design-level proxy for gameplay and deterministic testing; it is not a primitive-equation
solver, CFD model, operational NWP system or bin-microphysics model. Every new subsystem is opt-in and disabled by
default so legacy/M6.3a behavior and outputs are preserved.

## 1. Coupled synoptic/baroclinic dynamics

- **Config:** `SynopticDynamicsConfig` (`weather.synoptic`, `Config.synopticDynamicsConfig()`), disabled by default.
  Bounded knobs cover pressure tendency cap, thermal-wind coupling/cap, frontogenesis gain, wave growth/decay,
  occlusion gain/threshold, occluded/dissipated decay, air-mass exchange gain and offset caps, jet coupling gain and
  initial low/high wave strengths. `SynopticDynamicsConfig.builder()` clamps invalid values to finite ranges.
- **Model:** `BaroclinicModel` owns deterministic per-pressure-system wave state (`WAVE` -> `OPEN_WAVE` ->
  `OCCLUDED` -> `DISSIPATING` -> `DISSIPATED`) and advances it before synoptic advection:
  - samples the synoptic jet/streak and near-front thermal contrast/cross-front wind to derive signed
    `thermalAdvection01`, jet coupling, thermal-wind shear and a bounded baroclinic potential;
  - deepens low pressure systems (`PressureSystem.adjustPeakDeltaHpa`) and builds/decays high anomalies with
    per-step and magnitude caps; occlusion transitions stop deepening and relax pressure back toward ambient;
  - feeds frontogenesis/occlusion back to nearby `Front.adjustStrength` (bounded 0..1) and exchanges bounded
    temperature/humidity/pressure offsets with nearby `AirMass.adjustOffsets` (clamped by config caps);
  - exposes per-wave `WaveDiagnostics` (stage, strength, occlusion, thermal advection, frontogenesis, thermal wind,
    jet coupling, pressure tendency), aggregate counters and `Snapshot`/`restore`.
- **Wind coupling:** when enabled, `SynopticCoupledWindSource` adds the bounded along-front thermal-wind component
  (`BaroclinicModel.thermalWindXMps/ZMps`) to the runtime wind field; disabled configs never wrap the legacy wind.
- **Runtime/persistence:** `AtmosphericRuntime.Builder.synopticDynamicsConfig(...)` wires the model, adds the optional
  `BaroclinicModel.Snapshot` to `AtmosphericSnapshot`, and `WeatherNbtCodec` persists it under the optional
  `baroclinic` compound (old saves lacking the key restore legacy behavior). `/fw weather status` reports synoptic
  on/off, wave/occluded counts and accumulated absolute pressure change.

## 2. Conservative grid transport and budget ledger

- **Config:** `ConservationConfig` (`weather.conservation`, `Config.conservationConfig()`), disabled by default.
  Knobs bound normalized cell density, closure tolerance and numerical-dissipation tolerance.
- **Transport:** when enabled, `AtmosphereGrid` replaces semi-Lagrangian scalar advection with a mass-conserving
  finite-volume flux-form transport for `temperatureC`, `humidity01`, `cloud01`, `rain01`, `snow01` and `graupel01`
  using a normalized dry-air density array (`airMass`, 1.0 at initialization) and fixed layer thickness weights.
  Face mass fluxes are donor-cell mass fluxes; horizontal and vertical interior fluxes telescope, boundary faces are
  explicitly accumulated, and density/scalar flux clamping losses are recorded as signed numerical dissipation.
  Legacy semi-Lagrangian advection remains untouched when disabled.
- **Ledger:** `GridBudgetLedger` stores normalized mean-column inventories (per unit cell area) for dry-air mass,
  moisture (vapor + cloud + hydrometeor proxies), and thermal energy (`temperatureC` mass-weighted), plus cumulative:
  - signed boundary fluxes (positive imports) for mass/moisture/thermal energy;
  - surface exchange, microphysics/condensate sources, storm handoff (existing storm moisture sink and storm
    feedback), synoptic/baroclinic parameterization exchange, and resolved-convection handoff;
  - signed numerical dissipation from flux/density/scalar clamps and diffusive/damping losses.
  Closure error is `inventory - (initial + boundaryFlux + identifiedSources - numericalDissipation)` separately for
  mass, moisture and thermal energy. Closed no-flux transport with no sources closes to floating-point precision;
  open-boundary cases account explicit boundary flux and close within the configured tolerance.
- **Honesty/bounds:** this is not a calibrated SI energy/mass budget: `temperatureC` and humidity/hydrometeor fractions
  are grid-model proxies, layer thickness weights are fixed and synoptic object exchange is recorded through the grid
  stage deltas rather than a physical object mass inventory. The ledger makes every modeled gain/loss explicit and
  auditable rather than claiming physical conservation of a non-conservative proxy.
- **Persistence:** `AtmosphereGrid.Snapshot` carries optional `airMass`, `budgetLedger` and resolved-convection state;
  `WeatherNbtCodec` writes/reads them optionally so older snapshots decode with default density 1.0 and an empty
  disabled ledger. `GridDiagnostics` exposes closure errors, boundary/source/dissipation terms and counters.

## 3. Resolved convection initiation

- **Config:** `ResolvedConvectionConfig` (`weather.convection`, `Config.resolvedConvectionConfig()`), disabled by
  default. Knobs bound CAPE/CIN gates, low-level convergence, moisture-flux convergence, moisture, lift, combined
  score, evaluation interval, candidate cap, per-step trigger cap, per-cell cooldown, moisture consumption and
  thermal-energy consumption.
- **Diagnostics/candidates:** `AtmosphereGrid.resolvedConvectionAt(x,z)` computes deterministic CAPE/CIN from the grid
  sounding, low-level wind convergence, moisture-flux convergence, surface moisture, front/jet/orographic/vertical
  lift and a bounded score. `resolvedConvectionCandidates(time,max)` scans grid columns in fixed order, pre-filters
  cheap thresholds, sorts by score then grid order, caps candidates, throttles scans by
  `evaluationIntervalSeconds` and enforces per-cell cooldowns after consumption. Cached candidates are removed as soon
  as a storm consumes one.
- **Simulation handoff:** `ClimateConvectiveEnvironment` exposes the grid candidates through `StormEnvironment`.
  When enabled, `WeatherSimulation.maybeSpawn` bypasses timer/random candidate/observer selection and spawns only
  from resolved candidates with room, selecting bounded mode via the resolved profile and bounded peak intensity from
  the candidate score. Each spawn calls `consumeResolvedConvectionInitiation`, reducing grid moisture/thermal energy
  and recording a resolved-convection ledger handoff. Disabled configs keep the exact legacy timer/candidate path.
- **Diagnostics/persistence:** counters for candidates, triggers, consumed moisture/energy and observer-point
  diagnostics are exposed through `GridDiagnostics`, `WeatherAppReport.M63bSummary` and CSV; cooldown/counter state is
  persisted in the optional grid snapshot fields.

## 4. Config, WeatherApp and tests

- Forge categories: `weather.synoptic`, `weather.conservation`, `weather.convection` map to the three configs via
  `Config.synopticDynamicsConfig()`, `Config.conservationConfig()` and `Config.resolvedConvectionConfig()`.
- WeatherApp: `baroclinic` preset enables all three (coupled lifecycle, conservative ledger, resolved initiation);
  `synoptic.*`, `conservation.*`, `resolved.*` knobs carry default/preset/override provenance; text/JSON add an
  `m63b` summary and waves/ledger/observer diagnostics; `--format=all` adds conditional `baroclinic.csv` (waves) and
  `conservation.csv` (budget/resolved row). Schema is `m6.3b-weather-app-1`; legacy/M6.3a presets preserve their
  behavior/file counts when new switches stay off.
- Tests cover config clamping/mapping, pure baroclinic lifecycle/determinism/snapshot, closed/open-boundary ledger
  closure, resolved stable/capped/moist-convergent candidates and handoff, simulation integration/legacy fallback,
  NBT compatibility, WeatherApp knobs/preset/determinism/CSV, and bounded performance.

## Assumptions, simplifications and out of scope

- Baroclinic lifecycle is a bounded deterministic parameterization of thermal advection/pressure tendency/front
  feedback/occlusion, not a primitive-equation or quasi-geostrophic PDE solver; there is no moisture/cloud-resolving
  cyclone physics, boundary-layer primitive equations or data assimilation.
- Conservative transport uses normalized dry-air density continuity with fixed layer thickness weights and donor-cell
  fluxes; it is first-order bounded and intentionally explicit about dissipation. It does not model compressible
  pressure-work thermodynamics or calibrated SI energy conversion.
- Resolved initiation uses bounded grid-column diagnostics and scoring/cooldowns, not a cloud-resolving convective
  parameterization; legacy spawning remains the default and resolved mode is opt-in.
- Deferred: full primitive-equation/CFD/NWP solver, full radiative transfer, bin/multi-moment microphysics, data
  assimilation, Minecraft gameplay/damage/block changes beyond existing runtime hooks, UI redesign, calibrated
  operational forecasts and future tornado prediction. Manual in-game validation is tracked in the M6.3b checklist and
  remains unrecorded/not done.
