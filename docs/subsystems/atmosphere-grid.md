# Multi-level atmosphere grid (M6.2c)

`com.mrfuzzihead.fuzziweatherplus.climate.grid` is the Minecraft-free multi-level atmosphere layer added by M6.2c.
It is opt-in through `weather.grid.enabled` (default `false`) so the existing M2–M6.2b analytic path remains the
default and all previous tests/gameplay behavior stay legacy-compatible. It is a bounded coarse research model, not
a primitive-equation CFD solver or full cloud microphysics.

## State and bounds

- Horizontal lattice: default 32x32 cells at 128 m (4 km x 4 km); configurable up to a hard cap of 64x64 cells.
- Vertical levels: 8 fixed AGL levels at 0, 200, 500, 1000, 2000, 3500, 6000 and 9000 m.
- Point fields (`[level][z][x]`): `temperatureC` (-90..60 C), `humidity01` (0..1), `pressurePerturbHpa`
  (+/- maxPressurePerturbHpa), `windXMps`/`windZMps` (vector cap maxWindMps), `verticalMps`
  (+/- maxVerticalMps), `cloud01` (0..1).
- Column fields: background base pressure/elevation/normalized temperature, `pblDepthMeters` (pblMin..pblMax),
  `coldPoolDepthMeters` (0..1200 m), `coldPoolStrength01` (0..1), and derived `frontogenesis01`/`jetLift01`/
  `frontLift01` diagnostics.
- Every update/restore clamps finite values and rejects non-finite or topology-mismatched snapshots. The grid never
  allocates beyond the configured dimensions and has preallocated advection scratch arrays.

## Integration order

Grid disabled (`enabled=false`) or `ClimateMode.SIMPLE`: runtime executes exactly the legacy M2–M6.2b step order and
no grid is allocated.

Grid enabled:
1. advance clock and initialize the grid lazily from the composed background climate profile on the first step;
2. advance synoptic air masses/fronts/moisture as before; pressure systems blend their velocity with the grid/legacy
   wind (`pressureSteering`, capped by `pressureSteerMaxMps`);
3. tick `WeatherSimulation` using `ClimateConvectiveEnvironment` with grid routing inside the grid domain;
4. accumulate grid pending time; every `updateIntervalSeconds` run one bounded `AtmosphereGrid.advance` update:
   advection/diffusion, boundary layer, frontogenesis/jet lift/vertical motion, thermal wind, clouds, pressure
   relaxation, storm feedback, recovery, clamps and diagnostics;
5. `AtmosphericRuntime.flushGrid()` applies any remaining pending interval before final sampling/reporting (the
   weather app calls it after its run loop).

Inside the grid horizontal domain, grid state is authoritative for surface temperature/humidity/pressure/wind/lift
and for the vertical profile/CAPE/CIN/shear consumed by storm physics; outside it, the legacy analytic climate
answers. Background samples initialize the grid and provide slow boundary-layer/pressure targets, and are never added
on top of grid values.

## Physics summary

### Advection and diffusion

Horizontal transport is operator-split semi-Lagrangian bilinear interpolation at CFL-limited substeps
(`maxAdvectionSubsteps`, with per-substep displacement clamped to 0.9 cells). A simple linear-in-height vertical
semi-Lagrangian pass transports temperature/humidity/cloud; horizontal Laplacian diffusion is bounded to at most
0.2 blend per update. This is deterministic and bounded but non-conservative and has domain-edge behavior.

### Boundary layer and initiation

For each column:
- solar/night weights from the world day fraction; target PBL depth blends `pblMin`/`pblMax` with solar, wind shear
  and night cooling; depth relaxes on a 300 s timescale;
- heating/cooling tendency is applied to the surface, moisture relaxes toward the background surface humidity, and
  heat/moisture mix through levels inside the PBL;
- horizontal wind decays exponentially with height-dependent friction;
- `ConvectiveDiagnostics` supplies CAPE/CIN; a capping-inversion proxy uses the 200 m temperature increase, and
  `cap01 = clamp01(max(0, -CIN)/cinScaleJPerKg + max(0, T[200m]-T[surface])/4)`; shallow PBL adds
  `pblSuppressionWeight * (1 - pblDepth/pblMax)`; `initiationFactor01 = 1 - suppression`;
- automatic spawning and outflow-boundary-collision spawning require
  `initiationFactor01 >= boundary.minInitiationFactor` through `StormEnvironment.allowsInitiationAt`; explicit
  `spawnStorm`/`spawnMatureStorm` calls bypass the gate.

### Frontogenesis, jet lift and thermal wind

- Low-level horizontal temperature gradient and wind deformation produce a Petterssen-style positive frontogenesis
  scalar; bounded mean-preserving neighbor exchange sharpens the thermal gradient up to
  `frontogenesisMaxCPerUpdate`, and convergence + frontogenesis set base grid lift;
- a normalized jet-streak proxy (from `SynopticJetWindSource.streak01`) plus upper-level wind divergence sets
  `jetLift01`; jet lift contributes bounded vertical motion and adds to grid front lift;
- thermal-wind coupling estimates shear from horizontal temperature gradients and mean temperature
  (`du/dz = -(g/(fT)) dT/dy`, `dv/dz = +(g/(fT)) dT/dx`, fixed `f=1e-4`, clamped ±0.015 m/s/m) and blends it into
  upper-level wind with `thermalWindCoupling`;
- pressure systems are steered by the wind field with `pressureSteering` and `pressureSteerMaxMps`; steering 0
  reproduces the legacy own-velocity advance.

### Storm feedback and recovery

For active storms (stable id order, capped by `stormFeedbackMax`) a smooth radial influence within
`stormFeedbackRadiusFactor * storm.radiusMeters` applies:
- precipitation/evaporation cooling to low levels;
- cloud/condensate loading;
- downdraft downward motion and radial outflow/downburst wind proxy;
- cold-pool depth growth (precipitation + downdraft influence, cap 1200 m) and strength (`depth/600`);
- evaporation moisture return and grid moisture sink (`consumeMoistureAt`);
- a bounded pressure tendency from cooling.

Between updates, cold-pool depth decays exponentially with `stormColdPoolRelaxSeconds`, cloud relaxes on
`cloudDecaySeconds`, surface moisture relaxes toward the background source on `moistureRelaxSeconds`, and temperature
recovers slowly toward the background surface. These are simplified bounded relaxations, not microphysics.

## Diagnostics and snapshots

`GridDiagnostics` exposes enabled/initialized, dimensions/origin/cell size/time/update count, mean/min/max
temperature and humidity, mean pressure perturbation, max wind, cloud mean/max, cold-pool mean/max, PBL
mean/min/max, CIN mean/max, initiation min/mean, suppressed cell count, frontogenesis/jet-lift/vertical maxima and
feedback storm/moisture-sink/cooling/evaporation/cold-pool/wind-peak counters. `GridColumnSample` exposes one
column's surface and derived diagnostics; `profileAt` returns the 8-level `AtmosphericProfile`.

`AtmosphereGrid.Snapshot` stores all arrays plus time, pending cadence, update count and feedback counters.
`AtmosphericSnapshot` appends a nullable grid snapshot while preserving the old constructor. Restore validates
dimensions/cell size/origin and rejects null/non-finite arrays. NBT persistence of the grid is not wired into the
Minecraft adapter yet (M6.3 or later integration work); legacy `restoreSimulation` resets/reinitializes the grid.

## Config

`AtmosphereGridConfig` and `BoundaryLayerConfig` are pure immutable builder classes with finite clamped defaults.
Forge categories `weather.grid` and `weather.boundary` map through `Config.gridConfig()` /
`Config.boundaryConfig()`; `ServerWeatherRuntime` centers the grid on the world spawn. Exact keys/defaults/ranges
are in `docs/CONFIGURATION.md` §5.3/§5.4 and `docs/M6.2c_ATMOSPHERE_GRID_CHECKLIST.md`.

## Tests

- `AtmosphereGridTest` — config clamps, initialization/sampling, 8-level profile, advection, snapshot
  round-trip/malformed rejection, disabled/domain behavior.
- `AtmosphereGridPhysicsTest` — diurnal boundary layer/PBL/friction/moisture, cap/CIN suppression vs warm
  initiation, frontogenesis/lift, jet streak/lift/vertical motion, thermal-wind sign, pressure steering/cap, storm
  feedback/recovery, extreme input clamps.
- `AtmosphereGridRuntimeTest` — disabled legacy path, grid authority inside/outside domain, profile/diagnostics,
  snapshot round-trip and future determinism, storm feedback, initiation suppression/bypass/allow, pressure steering.
- `ConfigGridMappingTest` — defaults, Forge mapping and invalid boundary fallback.
- Weather app tests cover presets/overrides/determinism/format schemas and paused honesty.

## Known gaps

- Not a primitive-equation solver: semi-Lagrangian advection is non-conservative; no momentum/continuity mass
  balance, full radiation, turbulence closure, ice/cloud microphysics or terrain.
- Thermal wind uses a fixed Coriolis parameter and clamped shear, not latitude-varying primitive equations.
- Frontogenesis only sharpens temperature/creates a lift diagnostic; explicit `Front` objects still use the legacy
  geometric lifecycle and are not rewritten by the grid.
- Grid NBT persistence/client sync are not implemented; the grid is a headless backend/app feature for now.
- No Minecraft warnings/sirens/hazards/damage/gameplay — that is deferred to M6.3. Manual in-game validation is not
  done.

## M6.3 persistence note

M6.3 persists the full bounded `AtmosphereGrid.Snapshot` (topology, scalars and every M6.2c/d/e per-point/column
array) inside `WeatherSavedData` version-4 NBT through compact bounded `WeatherNbtCodec`. The grid itself is not sent
to clients; the client continues to receive bounded storm/atmosphere summaries plus M6.3 observed warning/hazard
snapshots. Manual in-game validation remains unrecorded; see `docs/subsystems/minecraft-integration.md`.

## M6.3b conservative transport, budget ledger and resolved convection

Opt-in `ConservationConfig` switches scalar advection to mass-conserving flux-form finite-volume transport using a
normalized dry-air density array and fixed layer thickness weights, and maintains `GridBudgetLedger` with normalized
mean-column mass/moisture/thermal-energy inventories, explicit boundary flux, surface/microphysics/storm/synoptic/
resolved handoff terms, signed numerical dissipation and closure errors. `AtmosphereGrid.Snapshot` optionally carries
air-mass density, ledger and resolved-convection state; NBT keys are optional for legacy saves. Opt-in
`ResolvedConvectionConfig` exposes deterministic `resolvedConvectionAt`/`resolvedConvectionCandidates` diagnostics and
`consumeResolvedConvectionInitiation` handoff from grid CAPE/CIN, convergence, moisture-flux convergence, moisture and
lift, with throttling/cooldown/caps. See `docs/subsystems/baroclinic-conservation.md`; ledger inventories are normalized
grid-model units, not calibrated SI mass/joules.
