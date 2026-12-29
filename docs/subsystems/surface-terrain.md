# Surface, terrain and radiation coupling (M6.2d)

`climate.grid` includes the M6.2d surface/terrain layer on top of the M6.2c multi-level atmosphere grid. It is bounded
and deterministic, with Forge `Enable Surface Physics=true` and `Enable Terrain Physics=true` defaults after validation
(opt-out: explicit `false` preserves M2–M6.2c behavior). It is not a full land-surface model, radiative-transfer
solver, CFD terrain solver or crop/soil gameplay feature.

## Surface and terrain state

Per grid column (`AtmosphereGrid`):

- terrain elevation (clamped, from `GridSurfaceProvider`/background), slope normalized 0..1 from centered elevation
  gradients, `SurfaceType` (`LAND`, `WATER`, `ICE`, `VEGETATION`) and vegetation01;
- surface moisture01, root-zone moisture01, snow depth meters (0..2), snow albedo proxy and effective surface
  albedo;
- radiation/flux diagnostics: absorbed solar W/m2, longwave loss W/m2, net radiation W/m2, sensible/latent heat
  flux W/m2;
- terrain diagnostics: orographic lift01, rain shadow01, terrain blocking01 and precipitation proxy01.

`GridSurfaceProvider` is the pure adapter seam. The headless app supplies deterministic ridge/coast/snow profiles;
`WorldSurfaceProvider` in the server package reads world height, water/ice blocks and biome rainfall/temperature to
supply a read-only land-cover proxy for `ServerWeatherRuntime` without editing blocks or adding gameplay.
`GridSurfaceProperties` carries elevation, `SurfaceType` and vegetation01.

## Radiation and energy balance

When `surface.enabled=true` (grid must be enabled):

- solar declination = axial tilt * sin(2π * yearFraction) (yearFraction supplied by `GridBackground` from the
  season clock in the runtime; apps/tests can override);
- hour angle = 2π * (dayFraction - 0.25); sine altitude uses latitude, declination and hour angle; positive altitude
  is the shortwave factor;
- `absorbedSolar = solarConstant * clearSkyTransmissivity * solarFactor * (1 - cloudShadingFraction * cloud) *
  (1 - surfaceAlbedo)`;
- `longwaveLoss = longwaveCoolingWm2 * (1 - cloudLongwaveReduction * cloud)`;
- `netRadiation = absorbedSolar - longwaveLoss`;
- `sensibleFlux = netRadiation * sensibleFraction`; `latentFlux = max(0, netRadiation) * latentFraction *
  moistureAvailability` (latent is clamped so sensible+latent <= 1);
- surface temperature tendency `deltaT = netRadiation * thermalResponseCPerHourPerWm2 * dtHours /
  heatCapacityFactor(surfaceType)` where land/water/ice factors default 1/4/2; water therefore responds slower;
- evapotranspiration removes bounded surface/root moisture and adds a small humidity increment; horizontal surface
  temperature gradients add a bounded low-level breeze wind tendency (`windBreezeGainMpsPerK`);
- legacy `BoundaryLayerConfig` heating/cooling/moisture-flux tendencies are skipped while surface physics is enabled;
  PBL depth/mixing/friction still operate.

`surface.enabled=false` executes the M6.2c boundary-layer path exactly.

## Moisture, snow and albedo

When surface physics is enabled:

- warm storm precipitation adds liquid moisture to `surfaceMoisture`; cold precipitation (`surface temp <= 0 C`) adds
  snow depth via `snowGainMetersPerSecond`;
- warm snow melts at `snowMeltMetersPerSecond * max(0.1, temp/snowMeltTempScaleC)` and adds moisture;
- sub-freezing surface moisture freezes toward snow via `freezeMoisturePerHour`;
- excess surface moisture above `fieldCapacity01` runs off with `runoffRatePerHour` and partly recharges root zone;
  surface/root zones exchange at `rootZoneExchangePerHour` and gradually relax toward type base moisture;
- snow cover fraction = clamp01(snowDepth/snowFullDepthMeters); `snowAlbedo` = 0.55 + 0.3*cover;
  effective albedo = lerp(type.baseAlbedo, snowAlbedoMax, cover), feeding back into absorbed solar and temperature;
- values are clamped every update/restore (snow 0..2 m, moisture 0..1, radiation bounds).

## Terrain effects

When `terrain.enabled=true`:

- elevation from provider is clamped to max elevation; when terrain is enabled, initialization samples the
  background profile at `backgroundElevation + HEIGHTS[k]` and applies the lapse adjustment
  `-elevationLapseKPerMeter * (terrainElevation - backgroundElevation)`; terrain elevation sets the column base
  pressure and diagnostic `profileAt` layer heights (`terrainElevation + HEIGHTS[k]`), so high terrain is colder and
  lower pressure; when terrain is disabled, background sample elevation/base pressure/profile heights are used
  unchanged (preserving M6.2c behavior);
- slope01 = atan(|∇elevation|) / (π/4), clamped 0..1;
- using the 1 km steering flow (`level 3`) for orographic forcing (so low-level blocking does not erase lift) and the
  unit terrain gradient `(gx, gz) = ∇elevation / |∇elevation|`:
  `upslope = u*gx + v*gz`; `orographicLift = clamp01(upslope/orographicWindScaleMps * orographicLiftGain)`;
  `rainShadow = clamp01(-upslope/orographicWindScaleMps * rainShadowDryingGain)`;
- orographic lift is added once to grid front lift; clouds use that same lift, and `orographicCloudGain` only applies
  an additional cloud-target delta `(orographicCloudGain - 1) * orographicLift * 0.5` (no double counting at gain 1);
  rain shadow dries surface humidity, reduces cloud and lift; precipitation proxy reflects cloud/lift/humidity and lee
  shadow;
- low-level levels 0-2 remove a fraction of cross-ridge uphill wind (`blockingStrength`) and transfer that removed
  momentum fraction into the along-contour component (`terrainSteeringWeight`) instead of additively growing it;
  purely along-contour flow is preserved; upper steering flow is unchanged;
- flat terrain produces zero slope/orographic/rain-shadow/blocking metrics.

Background forcing terms are not added on top of grid values inside the domain; outside grid domain the legacy climate
path still answers. Terrain elevation affects grid initialization/profile/pressure/radiation coupling, while
`GridBackground` supplies the elevation-adjusted background profile.

## Config

Pure tuning classes: `SurfaceConfig`, `TerrainConfig` (immutable builders, finite clamped defaults, disabled by
default). Forge categories `weather.surface` and `weather.terrain` map via `Config.surfaceConfig()` /
`Config.terrainConfig()`; invalid config falls back to disabled defaults with a warning. Full key/default/range tables
are in `docs/CONFIGURATION.md` §5.5/§5.6 and the M6.2d checklist.

## Diagnostics and snapshots

`GridDiagnostics` includes surface/terrain enable flags, cell counts by surface type, slope/moisture/snow/albedo,
radiation/flux means/min/max, orographic/rain-shadow/blocking/precipitation-proxy maxima plus existing M6.2c fields.
`GridColumnSample` exposes per-column surface/terrain/radiation state. `AtmosphereGrid.Snapshot` stores all new arrays;
the legacy M6.2c snapshot constructor sets safe surface defaults and restore validates lengths/finiteness/scalars and
clamps state. `AtmosphericSnapshot` continues to store a nullable grid snapshot; old constructors are preserved.
Grid NBT persistence/client sync remain pending integration.

## Tests

- `SurfaceRadiationTest`: diurnal solar/longwave/net/sensible/latent balance, land/water/ice heat-capacity differences,
  cloud shading/longwave effect, snow accumulation/albedo feedback and melt/freeze, precipitation moisture/ET/runoff,
  seasonal declination, surface+terrain snapshot round-trip and malformed-state rejection.
- `TerrainEffectsTest`: elevation lapse/pressure, orographic lift/rain shadow/cloud/precipitation proxy, terrain
  blocking/steering versus flat terrain, zero flat-terrain effects.
- `SurfaceTerrainRuntimeTest`: runtime config/provider wiring, authoritative samples, legacy disabled outputs,
  runtime snapshot round-trip preserving surface/terrain/snow state.
- `AtmosphereGridPerformanceTest`: bounded 32x32x8 grid with surface+terrain and 12 storms.
- `ConfigSurfaceTerrainMappingTest`: defaults, Forge mapping, clamping.
- Weather app tests cover new presets/overrides/CSV/JSON/text determinism, terrain/land-sea/radiation/snow behavior and
  paused honesty.

## Known gaps

- Single-column thermal response, not full surface energy balance/turbulence/radiation transfer; no terrain shadowing,
  canopy, soil layers or crop/soil gameplay.
- Snow/moisture are bounded normalized/depth proxies, not full hydrology or microphysics.
- Orographic lift/rain shadow/blocking use centered gradients and a 1 km steering flow; not a terrain-following
  CFD/gravity-wave solver. Explicit `Front` objects are still geometric.
- M6.3 later adds v4 grid NBT persistence and bounded warning/hazard client sync; full grid cells are not synced and
  destructive damage/gameplay is not added. Manual in-game
  validation is not done.

## M6.3d ocean and land-memory extensions

M6.3d adds opt-in bounded grid proxies beyond single-column surface balance: `OceanMemoryConfig` supplies per-column
SST anomalies, currents/heat transport and land-ocean moisture recycling; `HydrologyConfig` adds bounded runoff,
lateral soil-water transport, deterministic downhill river routing, flood storage/spill and local wet/dry spell memory.
Both are enabled by default/opt-out after validation, finite/bounded/persisted in optional grid snapshot/NBT (`m63d`),
and perform no Minecraft block/fluid/damage/crop/soil gameplay. See `docs/subsystems/climate-regimes-ocean-hydrology.md`.
