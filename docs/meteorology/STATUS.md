# Weather mod: meteorology status log

Prototype 1 scope: a headless multi-storm field/lifecycle lab. This table tracks the checklist IDs touched by
that prototype. Rows marked `todo` are intentionally not part of this prototype; they are not claims that the
science is complete.

Status values: `todo`, `simplified`, `done`, `skipped`.

| ID | Status | Real-world rule (source) | Minecraft implementation (class/file) | Deviation and reason |
|----|--------|--------------------------|----------------------------------------|----------------------|
| A1 | simplified | Moisture has sources and sinks (S5, S7) | `ClimateProvider`/`Humidity`, `MoistureGrid`, `Storm.moisture` | Vapour/mixing ratio and advected humidity grid exist; storm budget remains normalized and no microphysics. |
| A2 | simplified | Temperature/stability layers (S7) | `ClimateProvider`, `SeasonService` | Surface temperature uses biome/elevation/diurnal/season; no vertical stability profile yet. |
| A3 | simplified | CAPE-like instability (S7, R1) | `Instability`, `ConvectiveDiagnostics`, `ClimateMode`, `WeatherSimulation` | Virtual-temperature parcel CAPE/CIN with entrainment exists; surface/frontal lift feeds the proxy and CAPE/shear drives mode selection. |
| A4 | simplified | Cap/CIN suppresses initiation (S6, S7) | `AtmosphereGrid`, `BoundaryLayerConfig`, `ClimateConvectiveEnvironment`, `WeatherSimulation.trySpawn` | M6.2c opt-in grid computes CIN + low-level inversion + shallow-PBL suppression; automatic/boundary-collision spawning gates on `initiationFactor >= minInitiationFactor`, explicit spawns bypass; not a full parcel/entrainment cap model and disabled unless `weather.grid.enabled=true`. |
| A5 | simplified | Lift mechanisms/fronts/drylines (S5, S7) | `StormEnvironment.frontLiftAt`, `WeatherSimulation.trySpawn`, `AtmosphericRuntime` | Frontal/gust-front lift is localized to the front transition width, flows through the shared runtime and is scored when selecting a spawn candidate; drylines and full convergence geometry are absent. |
| A6 | simplified | Vertical wind profile (S7, S8) | `StormEnvironment`, `AtmosphericRuntime`, `LayeredWindSource`, `PressureWindSource`, `StandardAtmosphericProfileFactory`, `SynopticJetWindSource`, `JetAwareAtmosphericProfileFactory` | The runtime blends pressure-gradient surface wind with an upper jet; M6.2b adds a bounded configurable meandering jet with pressure/season/intensity modulation and optional coupled vertical core that feeds bulk/directional shear, SRH, Bunkers motion, storm evolution and tornado forcing; no full hodograph or vertical velocity field. |
| A10 | simplified | Upper-level jet stream/synoptic flow (S7, S8) | `JetStreamConfig`, `SynopticJetWindSource`, `JetCoupledFrontSource`, `Config` (`weather.jet`) | Gaussian jet band with axis offset/direction/width, along-flow speed wave, phase speed, sine meander, pressure/low coupling, seasonal/southern/intensity modulation, hard speed cap and optional jet-streak front-lift coupling; no primitive-equation jet/frontogenesis solver, and legacy defaults preserve prior behavior. |
| A11 | simplified | Radiation, land/water/ice surface energy, evapotranspiration and snow/albedo | `SurfaceConfig`, `TerrainConfig`, `AtmosphereGrid` surface/terrain physics, `GridSurfaceProvider`, `Config` (`weather.surface`/`weather.terrain`) | Sine-altitude solar/cloud shading, longwave cooling, land/water/ice heat-capacity factors, sensible/latent flux/evapotranspiration, bounded moisture/runoff/root exchange, snow gain/melt/freeze/albedo feedback and low-level breeze; opt-in single-column proxy with no full radiative transfer, hydrology or crop/soil gameplay. |
| A12 | simplified | Orographic lift, rain shadow and terrain blocking | `TerrainConfig`, `AtmosphereGrid.applyTerrainEffects`, `GridSurfaceProvider`, `WorldSurfaceProvider` | Elevation lapse/pressure, slope, upslope orographic lift/cloud, downslope rain shadow/drying and low-level blocking/steering from centered terrain gradients and 1 km steering flow; no terrain-following CFD/gravity-wave solver. |
| A13 | simplified | Cloud/condensate microphysics and precipitation | `MicrophysicsConfig`, `AtmosphereGrid.applyMicrophysics`, `Config` (`weather.microphysics`) | M6.2e opt-in bulk cloud liquid/ice, rain/snow/graupel proxies with phase partition, autoconversion/accretion/riming/melting/freezing, sub-cloud evaporation cooling/moistening, one-level fallout/surface routing, freezing/snow levels, reflectivity and precipitation-efficiency proxies; not bin microphysics/operational radar and disabled by default. |
| A7 | simplified | Diurnal cycle (S6) | `ClimateProvider`, `BoundaryLayer`, `AtmosphereGrid` PBL/surface model, `BoundaryLayerConfig`, `SurfaceConfig` | Legacy scalar boundary layer and M6.2c PBL remain; M6.2d opt-in surface energy balance adds latitude/season/day solar altitude, cloud shading, longwave cooling, land/water/ice heat capacity, sensible/latent flux, evapotranspiration and snow/albedo/breeze coupling. |
| A8 | simplified | Air masses/boundaries (S5) | `AtmosphericRuntime`, `Front`/`AirMassField`/`AirMassFrontField`, `ColdPool`, `PolylineFrontSource`, `AtmosphereGrid` | Legacy analytic front/air-mass composition remains default; M6.2c grid adds deformation/thermal-gradient frontogenesis, bounded sharpening and lift, and jet-streak/upper-divergence vertical-lift coupling inside its domain; explicit fronts are not rewritten by the grid. |
| A9 | simplified | DESIGN: grid/vertical layers/wind storage | `MoistureGrid`, `AtmosphericProfile`, `AtmosphereGrid` (M6.2c/M6.2d), `AtmosphericRuntime` | Default legacy path has a 2D moisture grid + diagnostic sounding; opt-in bounded grid adds 32x32x8 columns/levels storing temperature/humidity/pressure perturb/wind/cloud/cold-pool/PBL state plus M6.2d terrain elevation/slope/land cover, surface/root moisture, snow/albedo and radiation/flux state; still coarse regional model, not full 3D CFD. |
| B1 | simplified | Initiation needs moisture + instability + lift (S5) | `WeatherSimulation.maybeSpawn`, `trySpawn` | Seeded timer + moisture + environment instability; candidates are biased toward frontal/outflow lift. |
| B2 | simplified | Towering cumulus forming stage (S5, S6) | `Storm`, `LifecycleStage.FORMING` | Visual state only; no cloud microphysics. |
| B3 | simplified | Mature updraft/downdraft/precipitation (S5, S6) | `Storm`, `LifecycleStage.MATURE` | Instability-scaled curves and derived cold pools; no downdraft physics. |
| B4 | simplified | Downdraft cuts inflow and dissipates (S5, S6) | `Storm`, `LifecycleStage.DISSIPATING` | Age/moisture curve, not cold-pool physics. |
| B5 | simplified | Precipitation loading/evaporative cooling/cold pool (S6, S7) | `CondensateBudget`, `ColdPool.updateDynamics` | A single bulk condensate category tracks loading/evaporation/downdraft; cold pools deepen, spread and decay; no warm-rain/ice microphysics. |
| B6 | simplified | Ordinary cells ~20-30 min; supercells 1-4 h (S1, S2) | `StormProfile.SINGLE_CELL`, `StormProfile.SUPERCELL`, `StormRotation` | Ordinary cells use the 20-30 min envelope; the supercell envelope and bounded rotating-updraft proxy exist, but durations are design envelopes and not calibrated. |
| B7 | done | Time-compression factor (DESIGN) | `SimulationConfig.secondsPerTick` | Default 0.05 simulated seconds per game tick (1:1 real time); configurable for pack compression. |
| C1 | simplified | Mode chosen by environment, not random (S8) | `StormModeSelector`, `StormEvolution`, `ConvectiveStormEnvironment` | Spawn selection uses CAPE/shear/lift; mature storms evolve through dwell/hysteresis using CAPE, shear, moisture, lift and cold-pool state. |
| C2 | simplified | Single-cell/pulse storms (S1) | `StormProfile.SINGLE_CELL` | One profile; no pulse splitting. |
| C3 | simplified | Multicell clusters/gust front (S1, S10) | `StormMode.MULTICELL`, `StormProfile.MULTICELL`, `StormEvolution` | Multicell mode can evolve from a mature pulse under CAPE/shear/lift and has a longer, wider envelope; gust-front interaction remains simplified. |
| C4 | simplified | Squall line/bow echo (S1, S10) | `StormMode.SQUALL_LINE`, `StormMode.BOW_ECHO`, `StormEvolution`, anisotropic `Storm.distanceTo` | Squall lines can bow under cold-pool/shear organization with bow-apex and rear-inflow-notch scalars; continuous bow dynamics and visual structure are deferred. |
| C5 | simplified | Supercell subtypes (S4) | `StormProfile.SUPERCELL`, `StormRotation` | One supercell envelope and morphology proxy; no LP/HP/classic subtype split. |
| C6 | simplified | MCS (S1) | `StormMode.MCS`, `StormProfile.MCS`, `StormEvolution` | Sustained organized lines can evolve into an MCS with an elongated footprint and wind-swath track; no full MCS lifecycle climatology. |
| C7 | todo | SCP/STP sanity scores (S9, R1) | — | Deferred. |
| D1 | simplified | Sustained rotating updraft (S2) | `StormRotation` | Bounded deterministic mesocyclone state machine (NASCENT/ORGANIZING/MATURE/OCCLUDING/DECAYING) with relaxation time constants; no rotating fluid solver. |
| D2 | simplified | FFD/RFD/inflow (S2, S3) | `StormRotation` inflow/outflow/RFD scalars | Bounded morphology proxies drive placeholder geometry only; no full downdraft/FFD physics. |
| D3 | todo | WER/BWER (S2) | — | No radar/reflectivity field; reduced to placeholder cloud geometry. |
| D4 | simplified | Hook emerges from precipitation (S2, S3) | `StormRotation.hookEcho01`, `SupercellProxyGeometry` | Bounded hook scalar and placeholder hook boxes; not radar-derived precipitation and not final art. |
| D5 | simplified | Hook is not a tornado guarantee (S2, S15) | `StormRotation`, `SupercellProxyGeometry`, `TornadoForcing`, `Tornadogenesis` | Hook proxy alone never spawns a tornado; M6.2a adds a bounded deterministic genesis surrogate with forcing gates, dwell/cooldown and caps. |
| D6 | todo | Kidney-bean supercells (S3) | — | Deferred. |
| D7 | todo | HP/LP storm types (S4) | — | Deferred. |
| D8 | simplified | Storm motion deviates from mean wind (S7, R1) | `StormMotion`, `StormKinematics`, `Storm` | Bunkers right/left mover motion is used for rotating supercells, scaled/capped; non-supercells still follow scaled wind. |
| D9 | simplified | Storm splitting/cyclic mesocyclone (S1) | `SupercellSplitPolicy`, `WeatherSimulation.processSplitRequests`, `Storm.createSplitChild` | Deterministic opposite-hand split with generation/cooldown/room caps; heuristic eligibility, not calibrated cyclic-mesocyclone climatology. |
| E1 | simplified | Tornadogenesis tied to low-level mesocyclone/RFD (S1, S2) | `TornadoForcing`, `Tornadogenesis`, `WeatherSimulation.processTornadoGenesis` | M6.2a deterministic surrogate blends mesocyclone rotation, low-level SRH, bulk shear, RFD notch, occlusion, moisture, cold-pool and downdraft/inflow proxies with dwell/cooldown/caps; no fluid solver, future prediction or random stream. |
| E2 | simplified | Tornado lifecycle/vortex (F18) | `Tornado`, `TornadoMotion`, `TornadoStage`, `TornadoProxyGeometry`, `TornadoTrack` | M6.2a bounded lifecycle/kinematic proxy with first-order relaxation, bounded track offset and placeholder funnel boxes; no 3D vortex/CFD solver or final art. |
| E3 | simplified | EF scale (S12) | `TornadoIntensity` | Wind-speed-derived EF presentation proxy using operational lower bounds (EF0 29, EF1 38, EF2 49, EF3 60, EF4 74, EF5 89 m/s); not a damage survey and applies no block/entity damage. |
| E4 | simplified | Hail size/updraft (S15, F20) | `Storm.hailIntensity`, `SyncedStorm.hail`, `WeatherRenderer` | Cosmetic hail is gated by updraft intensity and configurable; no hail size spectrum or damage. |
| E5 | simplified | Downbursts/straight-line wind (S1) | `AtmosphereGrid` storm feedback, `GridStormInput`, `GridDiagnostics` | M6.2c grid storm feedback adds a bounded radial downdraft/outburst wind proxy, vertical motion, cooling, cloud/condensate loading and cold-pool depth/strength; no microphysical downburst model and only when grid is enabled. |
| E6 | simplified | Lightning (S5) | `Storm`, `WeatherSimulation.lightningStrikes`, `SyncedLightning`, `WeatherRenderer` | Deterministic server-owned strikes drive local thunder truth and client flash/sound; no stepped leader or channel geometry. |
| E7 | todo | Flash flooding (S1) | — | Deferred. |
| F1 | simplified | Mergers can strengthen or weaken (S11) | `WeatherSimulation.mergeOverlappingStorms`, `Storm.absorb` | Object absorption only, always combines; outcome geometry deferred. |
| F2 | simplified | Outflow cuts inflow and dissipates older cell (S11) | `ColdPoolFrontSource`, `AtmosphericRuntime`, `StormClimateRuntime`, `WeatherSimulation` | Gust-front ring, outward radial wind, lift bias, wind-relative non-owning moisture cutoff, strong-outflow lifetime collapse and boundary-collision initiation exist. |
| F3 | todo | New updrafts in merger bridge (S11) | — | Deferred. |
| F4 | todo | Merger duration/timing matters (S11) | — | Deferred. |
| F5 | simplified | Outflow boundary collisions trigger cells (S10, S11) | `WeatherSimulation.trySpawnAtBoundaryCollision`, `ColdPoolField` | Two active outflow boundaries that touch can initiate a cell on their intersection bridge; deep overlaps and crowded contacts are rejected, and the event is rate-limited. |
| F6 | todo | Boundary crossing can intensify/dissipate (S11) | — | Deferred. |
| F7 | todo | Inflow competition weakens neighbours (S11) | — | Deferred. |
| F8 | simplified | RKW cold-pool/shear balance (S10, F16) | `StormEvolution.rkwRatio`, `rkwRegime`, `StormEvolutionTest` | Coarse upright/bow/undercut regimes use a normalized cold-pool-to-shear ratio; no continuous hydrodynamic solver. |
| F9 | todo | Merger outcome spread is probabilistic (S11) | — | Prototype has one deterministic outcome. |
| G1 | simplified | Cold pool/stable air decay (S6, S10) | `AtmosphereGrid` recovery, `grid.stormColdPoolRelaxSeconds` | M6.2c grid cold-pool depth/cloud/moisture/temperature recover gradually with configured timescales inside grid columns; legacy analytic cold pools keep prior behavior. |
| G2 | simplified | Storm consumes moisture; environment recovers slowly (S7) | `Storm.moisture` | Local budget only; no environment recovery field. |
| G3 | simplified | Rain-cooled stabilization (S7) | `AtmosphereGrid` storm feedback, `ClimateConvectiveEnvironment` grid CAPE/CIN | Storm precipitation cooling feeds low-level grid temperature/CIN and cold pools, feeding back into grid profiles/initiation; bounded proxy only. |
| H1 | todo | Reflectivity-derived hook/BWER/bow (S2, S3) | — | No radar yet. |
| H2 | todo | Velocity/rotation view (S2) | — | Deferred. |
| H3 | simplified | State-driven clouds (S14) | `WeatherRenderer.renderCloudProxies`, `CloudProxyGeometry` | Capped translucent box clouds provide a readable storm silhouette and mode shape; no volumetric or textured cloud model. |
| H4 | simplified | Particle budget (DESIGN) | `WeatherRenderer`, `ClientWindAudio` | Cloud boxes are capped at six per storm, shafts at one per storm, wind particles at 32; no detailed particle budget test yet. |
| I1 | done | Tick budget and storm cap (DESIGN) | `SimulationConfig.maxStorms` | Cap exists; budget measured in unit perf test only. |
| I2 | simplified | Spatial resolution: per chunk vs per storm | `Storm`, `WeatherField` | Storm objects with analytic falloff; no chunk grid. |
| I3 | done | Deterministic seeding (DESIGN) | `SeededRandom`, `WeatherSimulation` | SplitMix64 seed + storm id. |
| I4 | simplified | Multiplayer sync/bandwidth | `WeatherObserver`, `WeatherTruthProjection`, `MessageWeatherSync`, `SyncedAtmosphere` | Bounded storm/atmosphere/lightning snapshots are sent at 2 Hz; no delta compression or real-player load test yet. |
| I5 | simplified | Chunk unload behavior | `WeatherSimulation` interest pause/despawn | Headless offscreen policy; no chunk/world adapter. |
| I6 | done | Config knobs (DESIGN) | `Config` simulation categories, `SimulationConfig`, `StormProfile` | Frequency/lifecycle/size/moisture/movement/merging/interest/profile are live Forge config; runtime gated. |
| I7 | todo | 1.7.10 / Forge limits | — | No adapter yet. |
| J1 | done | Every rule cites a source | `docs/meteorology/*.md` | Prototype scope only. |
| J2 | simplified | Golden numeric tests | `docs/meteorology/merging.md` | No MetPy/CAPE tests yet. |
| J3 | simplified | Scenario tests | `WeatherFieldTest`, `StormLifecycleTest`, `StormMergeTest`, `WeatherSimulationTest`, `WeatherInterestTest`, `WeatherTruthProjectionTest`, `WeatherSnapshotTest`, `WeatherSavedDataTest`, `SimulationPerformanceTest`, `AtmosphericRuntimeTest`, `BoundaryCollisionTest`, `StormMoistureFeedbackTest`, `StormSevereWeatherTest`, `StormEvolutionTest`, `CondensateBudgetTest`, `ColdPoolDynamicsTest`, `OrganizedConvectionIntegrationTest`, `MessageWeatherSyncTest`, `ClientWeatherStateTest`, `CloudProxyGeometryTest`, `SupercellProxyGeometryTest`, `StormRotationTest`, `SupercellSplitPolicyTest`, `WindKinematicsGoldenTest`, `ForecastEngineTest`, `WeatherReportTest`, `PrecipitationShaftGeometryTest`, `ServerRuntimeGameTests`, `TornadoTest`, `TornadogenesisTest`, `TornadoForcingTest`, `TornadoMotionTest`, `TornadoIntensityTest`, `TornadoSimulationTest`, `TornadoProxyGeometryTest`, `TornadoGoldenScenarioTest`, `TornadoPerformanceTest`, `TornadoTrackTest`, `JetStreamConfigTest`, `SynopticJetWindSourceTest`, `JetStreamRuntimeCouplingTest`, `ConfigJetMappingTest`, `WeatherAppTest`, `WeatherAppOptionsTest`, `WeatherAppGridTest`, `AtmosphereGridTest`, `AtmosphereGridPhysicsTest`, `AtmosphereGridRuntimeTest`, `AtmosphereGridPerformanceTest`, `ConfigGridMappingTest`, `SurfaceRadiationTest`, `TerrainEffectsTest`, `SurfaceTerrainRuntimeTest`, `ConfigSurfaceTerrainMappingTest`, `WeatherAppSurfaceTerrainTest`, `MicrophysicsTest`, `MicrophysicsRuntimeTest`, `ConfigMicrophysicsMappingTest`, `WeatherAppMicrophysicsTest` | Headless multi-field, multi-hour/seasonal, boundary, severe-weather sync, cloud/shaft geometry, organized-convection, supercell kinematics/rotation/split/report, deterministic tornado genesis/lifecycle/motion/report, synoptic snapshot, jet-stream modulation/coupling, config mapping, multi-level grid advection/boundary-layer/CIN/frontogenesis/jet-lift/thermal-wind/pressure-steering/storm-feedback/snapshot/performance scenarios and weather-app grid/surface/terrain/microphysics/legacy determinism/honesty scenarios exist. |
| J4 | todo | Final review of simplified/skipped items | — | Prototype 1 review still open. |

## Assumptions

- `ASSUMPTION` — time mapping: 1 game tick advances 0.05 simulated seconds (1:1 real time) by default. A pack can
  raise `SimulationConfig.secondsPerTick` to compress storms; owner should confirm the default.
- `ASSUMPTION` — motion mapping: environmental wind is multiplied by `0.15` and capped at `3.0` blocks per
  simulated second so storms cross a region at a playable speed instead of the physical 10 m/s.
- `ASSUMPTION` — lifecycle stage ends (forming 20%, mature 75% of lifetime) and radius/intensity curves are design
  values, not observations.
- `ASSUMPTION` — prototype 1 has one storm mode because CAPE/shear are not simulated yet.
- `ASSUMPTION` — moisture is a normalised 0..1 budget, not a mixing ratio; source/sink rates are design values.
- `ASSUMPTION` — overlapping storms merge into one object with mass-weighted position/velocity and a strengthening
  intensity; real merger outcomes vary and can weaken a storm.
- `ASSUMPTION` — M6.1 supercell rotation, hook/RFD/wall-cloud/overshoot scalars and splitting are bounded design
  proxies. `StormRotation` is not a 3D fluid solver, `SupercellProxyGeometry` is placeholder art, Bunkers motion is
  scaled/capped, and splits are deterministic cap/cooldown/room checks. M6.2a adds a bounded deterministic tornado
  core (`Tornado`, `Tornadogenesis`, `TornadoIntensity`, `TornadoTrack`): tornadogenesis is a surrogate, the EF
  proxy is wind-speed-derived rather than a damage survey, no future tornadogenesis/path/ETA/EF is predicted, and
  no block/entity damage is modeled. M6.2b adds a bounded deterministic jet-stream/synoptic backend and a Minecraft-agnostic headless weather app; M6.2c adds an opt-in bounded multi-level atmosphere grid with boundary-layer/CIN initiation, frontogenesis/jet lift/thermal-wind/pressure steering, storm-environment feedback, config/snapshots and app presets; M6.2d adds opt-in terrain/land-cover/surface moisture/snow/albedo coupling, solar/cloud radiation, land/water/ice heat capacity, evapotranspiration and orographic lift/rain-shadow/blocking; M6.2e adds opt-in bounded bulk cloud/moisture microphysics, precipitation coupling, reflectivity/freezing/snow-level diagnostics and app presets; M6.3 warnings/sirens/hazards/damage/gameplay remain deferred. Barometer/siren redesign, crop/soil, hunger/damage/fire/
  block grief, full 3D CFD and final art are out of scope.

## Open questions for the owner

- Should single-cell lifetimes keep the real-world 20–30 min envelope, or should gameplay use a different
  compressed scale?
- How many simultaneous storms and what maximum radius feel right in a typical GTNH world?
- Should merges always strengthen in the first playable version, or should we implement the weakening/outflow
  outcome immediately?
- Do we need multicell/squall-line modes in the first weather slice, or only single cells?
