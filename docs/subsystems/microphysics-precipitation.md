# Cloud moisture microphysics and precipitation coupling (M6.2e)

`climate.grid` includes a bounded bulk microphysics layer on top of the M6.2c multi-level grid and M6.2d
surface/terrain coupling. Forge `Enable Microphysics=true` and `Enable Microphysics Fidelity=true` are the defaults after
validation (opt-out: explicit `false` preserves M2–M6.2d behavior and outputs). It is a design-level bulk proxy, not a
bin microphysics scheme or operational radar model.

## State

Per grid point (`[level][z][x]`):

- `cloudLiquid01`, `cloudIce01`: bounded liquid/ice partition of the existing `cloud01` cloud proxy; `cloud01` and
  its liquid/ice partitions stay 0..1 and are not truncated by `maxHydrometeor01`;
- `rain01`, `snow01`, `graupel01`: bounded falling hydrometeor proxies (0..`maxHydrometeor01`, default 1).

Per grid column:

- `precipitationFlux01`: surface precipitation proxy (rain + snow reaching surface this update);
- `surfaceRainRate01`, `surfaceSnowRate01`: routed surface precipitation proxies;
- `reflectivityDbz`: logarithmic hydrometeor loading proxy clamped 0..`maxReflectivityDbz`;
- `freezingLevelMeters`, `snowLevelMeters`: column temperature-crossing height and freezing level minus
  `snowLevelOffsetMeters` when microphysics is enabled; exposed as unavailable (`NaN`/`n/a`/`null`) when disabled;
- `subCloudEvaporation01`: cumulative bounded evaporation/sublimation accumulator;
- `precipitationEfficiency01`: `precip / (cloudTotal * precipitationEfficiencyCloudScale + precip)` proxy.

`cloud01` remains the total cloud proxy used by cloud shading/feedback. When microphysics is enabled it is consumed
into precipitation and reduced; when disabled it is untouched (legacy M6.2d behavior).

## Processes

`AtmosphereGrid.applyMicrophysics(dt)` runs after storm feedback and before surface hydrology when enabled:

1. **Phase partition**: `warmFrac = clamp01((T - (freezingLevelC - coldPhaseRangeC)) / coldPhaseRangeC)`;
   cloud is split into liquid (`cloud*warmFrac`) and ice (`cloud*(1-warmFrac)`).
2. **Autoconversion**: cloud above `autoconversionThreshold` converts at `autoconversionPerSecond * dt` into rain
   (liquid fraction) or snow (ice fraction).
3. **Accretion/collection**: remaining cloud collected by existing rain/snow/graupel at
   `accretionPerSecond * dt * collector`.
4. **Riming/graupel-hail proxy**: supercooled liquid cloud (`cloud*warmFrac`, `coldFactor>0`) rimed by snow/rain at
   `rimingPerSecond * dt * coldFactor` becomes `graupelFraction` graupel/hail and the rest snow.
5. **Melting/freezing**: above `freezingLevelC`, snow/graupel melt to rain at `meltingPerSecond * dt *
   max(0.1, (T-freezingLevelC)/meltingTempScaleC)` (graupel slower); below freezing, rain freezes to
   snow/graupel fraction at `freezingPerSecond * dt * coldFactor`.
6. **Sub-cloud evaporation/sublimation**: where `RH < evaporationRhThreshold` and hydrometeors exist, rain/snow/
   graupel evaporate at `evaporationPerSecond * dt * deficit / threshold` (snow 0.5x, graupel 0.3x); the level
   cools by `evap * evaporationCoolingCPerFraction` and moistens by `evap * evaporationMoisteningGain * 0.5`; total
   adds to `subCloudEvaporation01`.
7. **Fallout**: bottom-up loop moves each class down one level per update by `clamp01(fallSpeed * dt / gap)`; from
   level 0 a surface fraction `clamp01(fallSpeed * dt / 200)` leaves to the surface. Warm surface routes all to rain;
   cold surface routes all to snow using the same freeze threshold as surface hydrology (`microphysics.freezingLevelC`
   when microphysics is enabled, otherwise `0 C`). When surface physics is enabled, snow adds to `snowDepthMeters` and
   rain adds to `surfaceMoisture01` using bounded `SurfaceConfig` gain rates.
8. **Diagnostics**: freezing level from first column level crossing `freezingLevelC` (surface if already below),
   snow level = freezing level - offset (clamped), reflectivity `10*log10(1 + sum(coeff*hydrometeor))` clamped, and
   precipitation efficiency from precip/cloud loading.

All rates scale with dt and all arrays are clamped every update and restore. Disabled microphysics leaves all
hydrometeor arrays at zero and does not alter `cloud01`.

## Storm/surface coupling

When microphysics is enabled, `applyStormFeedback` seeds hydrometeors in each storm-influenced column/level
(snow below freezing, rain above, decaying with height) using `stormSeedFractionPerSecond * precipitation01 *
influence * dt` instead of directly adding surface moisture/snow; microphysics then handles fallout, evaporation,
surface routing and cooling. Surface accumulation occurs only when surface physics is enabled, preserving M6.2d
neutral-surface semantics when disabled. Existing cloud feedback still adds to `cloud01`, which microphysics consumes.

## Config

Pure class `MicrophysicsConfig` (immutable builder, finite clamped defaults disabled); Forge category
`weather.microphysics` maps via `Config.microphysicsConfig()` into `AtmosphericRuntime`/`ServerWeatherRuntime`; app
overrides use `microphysics.*`. Full key/default/range table in `docs/CONFIGURATION.md` §5.7 and
`docs/M6.2e_MICROPHYSICS_PRECIPITATION_CHECKLIST.md`.

## Diagnostics and snapshots

`GridDiagnostics` includes `microphysicsEnabled`, mean cloud liquid/ice, max rain/snow/graupel, mean/max
precipitation flux, max surface rain/snow rate, mean/max reflectivity, freezing/snow-level means/min/max,
sub-cloud evaporation mean/max and precipitation efficiency mean/max. `GridColumnSample` exposes column hydrometeor
maxima plus flux/reflectivity/freezing/snow-level/evaporation/efficiency. `AtmosphereGrid` exposes per-level
hydrometeor getters and column getters for app grid profiles. `AtmosphereGrid.Snapshot` stores all new arrays; the
old M6.2c and M6.2d constructors initialize zero/default micro state, and restore validates lengths/finiteness and
clamps; malformed arrays are rejected. NBT persistence/client sync remain future integration work.

## Tests

- `MicrophysicsTest`: warm rain/reflectivity, cold snow/ice/graupel/riming and freezing/snow levels, warm-layer
  melting, sub-cloud evaporation cooling/moistening/reflectivity reduction, surface rain/snow accumulation, disabled
  legacy behavior, snapshot round-trip and malformed hydrometeor rejection, extreme clamps, dt scaling.
- `MicrophysicsRuntimeTest`: runtime config/snapshot integration with storm feedback and legacy disabled behavior.
- `ConfigMicrophysicsMappingTest`: defaults, Forge mapping, clamping.
- `AtmosphereGridPerformanceTest`: bounded 32x32x8 microphysics + 12 storms.
- Weather app tests cover new presets/overrides/format/CSV determinism and paused honesty.

## Known gaps

- Bulk normalized proxies, linear phase partition and first-order rates; no bin/multi-moment distributions, aerosols,
  number concentrations, full ice nucleation, hail size spectrum or operational radar physics.
- No horizontal hydrometeor advection; fallout is one grid level per update and surface routing is simplified.
- No lightning/hail damage/gameplay, crop/soil effects or destructive M6.3 gameplay; M6.3 later adds v4 grid NBT
  persistence and bounded warning/hazard client sync (full grid cells are not synced);
  wired. Manual in-game validation is not done.
