# Exposure, shelter and snow interaction subsystem

Status: M5 Living Weather Interaction, implemented/experimental. Manual in-game validation remains the only
remaining gate (see [`docs/M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md`](../M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md)).

This subsystem turns localized precipitation, climate wind/temperature and real-world shelter into a per-player
wetness/chill state, mild reversible gameplay effects and optional budgeted snow accumulation/melt. It does not
change barometer/siren warnings, add hunger/damage/fire/block grief, or implement supercells/rotation/tornadoes
(deferred to M6).

## Classes

| Class | Responsibility |
|---|---|
| `weather.exposure.ExposureConfig` | Immutable validated exposure/snow config with builder and defaults. |
| `weather.exposure.ExposureInput` | Immutable environmental input: air temperature, wind, precipitation, type, shelter, daylight. |
| `weather.exposure.ExposureState` | Immutable `wetness01` and `chill01`. |
| `weather.exposure.ExposureReading` | Immutable result: state, effective/air temperature, exposed wind, shelter/heat/sun factors, penalties, roof class. |
| `weather.exposure.ExposureModel` | Deterministic pure step and zero-history preview. |
| `weather.exposure.ExposureEffects` | Pure movement/mining/wind-audio scale mapping. |
| `weather.exposure.ShelterClass` | `OPEN`, `LEAVES`, `GLASS`, `SOLID` with rain/wind/sun coefficients. |
| `weather.exposure.ShelterSample` | Sampled roof class, coefficients, heat, roof distance and block name. |
| `weather.exposure.SnowRules` | Pure placement/increment/melt decisions. |
| `weather.exposure.SnowPlacementPlanner` | Deterministic candidate column generator. |
| `weather.exposure.server.PlayerExposureManager` | Server per-player state, sampling/budget, effects, sync, clear. |
| `weather.exposure.server.WorldShelterSampler` | Live world roof/heat/daylight sampling. |
| `weather.exposure.server.ShelterBlockRegistry` | Roof/heat block classification and configured allowlists. |
| `weather.exposure.server.ExposureEffectApplier` | Single reversible movement attribute modifier. |
| `weather.exposure.server.ExposureBreakSpeedHandler` | Mild mining slowdown via `PlayerEvent.BreakSpeed`. |
| `weather.exposure.server.SnowAccumulationService` | Config-gated budgeted snow placement/melt and in-memory tracking. |
| `client.weather.ClientExposureState` | Client mirror of latest server exposure reading, HUD/audio gates. |
| `client.weather.ExposureHudRenderer` | Compact/detailed exposure HUD. |
| `client.weather.ClientExposureEffectHandler` | Local-player movement modifier prediction/mirror. |
| `client.weather.ClientWindAudio` | Scales wind loop by synced wind-block factor. |
| `network.MessageExposureSync` | Fixed-size server-to-client snapshot/clear packet. |

## Shelter model

`WorldShelterSampler` scans loaded columns from `floor(playerY + 1)` upward for at most `Shelter Scan Height`
blocks. Blocks classified as roof contribute their class coefficients; the strongest class sets the reported class
and max rain/wind block, min sun transmission. A `SOLID` roof stops the scan. Heat is the best linear falloff
`1 - distance / Heat Radius Blocks` from any heat block within the radius (same-block check when radius is 0).
Daylight is `clamp01(cos(celestialAngle * 2π))`, or 0 in no-sky dimensions.

| Class | Rain block | Wind block | Sun transmission |
|---|---:|---:|---:|
| `OPEN` | 0.00 | 0.00 | 1.00 |
| `LEAVES` | 0.55 | 0.45 | 0.45 |
| `GLASS` | 1.00 | 0.75 | 0.80 |
| `SOLID` | 1.00 | 0.95 | 0.00 |

Vanilla glass/stained glass/panes and `Material.glass` are `GLASS`; vanilla leaves/`Material.leaves` are `LEAVES`;
opaque movement-blocking non-glass/non-leaf cubes are `SOLID`. Vanilla fire/lava/flowing lava/lit furnace and
`Material.fire`/`Material.lava` are heat sources. `Glass Block Names` and `Heat Block Names` add registry names.

## Exposure formulas

`ExposureModel.step(state, input, config, dtSeconds)` runs per game tick with `dt = 0.05` seconds from
`PlayerExposureManager`:

- `exposedPrecip = precip * (1 - rainBlock)`
- `effectiveWind = wind * (1 - windBlock)`
- `cloudCover = clamp01(1 - 1.25 * precip)`
- `sun = clamp01(daylight * sunTransmission * cloudCover)`
- `coldFactor = clamp01((20 - airTemp) / 20)`
- `windChillC = 0.35 * effectiveWind * coldFactor`
- `wetEvapC = min(8, wetness * (1.5 + 0.12 * effectiveWind))`
- `heatGainC = heat * 6`
- `effectiveTemp = airTemp - windChillC - wetEvapC + heatGainC`
- `coldDrive = clamp01((20 - effectiveTemp) / 20)`
- `chillTarget = clamp01(coldDrive * (0.55 + 0.45 * wetness))`
- wet gain rate: `0.045` for `SNOW`, `0.090` for other types; `wetGain = exposedPrecip * rate`
- dry rate: `0.008 + heat * 0.160 + sun * 0.020 + effectiveWind * 0.0008`
- `wetness = clamp01(wetness + dt * (wetGain - dryRate))`
- chill gain rate `0.015 * (1 + 0.5 * wetness)`; recovery rate `0.025 + heat * 0.080 + sun * 0.015`
- chill moves toward target, bounded by recovery/gain per step
- `effect01 = clamp01((chill - threshold) / max(1e-6, 1 - threshold))`
- movement penalty `= effect01 * Movement Penalty Max`; mining penalty `= effect01 * Mining Penalty Max`
  (both zero when effects are disabled)

`ExposureModel.preview(...)` uses a neutral state with `dt = 0` for `/fw exposure sample` and
`WeatherAPI.sampleExposure`. It is an environmental preview, not a substitute for per-player state.

## Server state, effects and sync

`PlayerExposureManager` ticks once per server world tick, sorts players by UUID/name, and samples each player when
the sample interval expires or the player moved more than 1 block, decrementing the per-world
`Max Sampling Scans Per Tick` budget (extra players defer deterministically). It builds input from
`WeatherTruth` intensity/type, runtime climate temperature/wind (falling back to biome temperature and zero wind),
`WorldShelterSampler` and daylight, then steps `ExposureModel`.

Movement penalties apply through `ExposureEffectApplier` using a fixed un-saved UUID modifier; mining penalties
multiply `BreakSpeed` through `ExposureBreakSpeedHandler`. `Enable Exposure Effects=false`, creative mode, dead
players and `disableDamage` players receive no effect. State is session-local: it clears on logout, respawn,
dimension change, `/fw exposure clear` and shutdown, and is not NBT persisted.

Snapshot/clear packets go to the owning client every `Sync Interval Ticks`. `ClientExposureState` ignores stale
sequences, resets on dimension change, drives the auto-hiding HUD and supplies the wind-audio factor
(`max(0.05, 1 - windBlock)`). `ClientExposureEffectHandler` mirrors the movement modifier locally for responsive
prediction.

## Snow accumulation and melt

Default off (`Enable Snow Accumulation=false`). When enabled and the server weather runtime exists, every
`Tick Interval Ticks` the service:

- selects deterministic candidate columns within `Radius Blocks` of sorted players using
  `Attempts Per Operation` and `Accumulation Max Ops Per Tick` as the per-dimension budget;
- requires local runtime intensity at or above `Min Intensity`, precipitation type `SNOW`, and climate temperature
  at or below `Max Temperature Celsius`;
- scans near `getPrecipitationHeight` for an exposed column (`canBlockSeeTheSky`, no roof via sampler, block light
  below 10) and places a snow layer only into air or increments an existing `snow_layer` up to metadata 7; non-air
  non-snow blocks are never replaced;
- tracks placed/incremented positions in an in-memory per-dimension set;
- with `Enable Snow Melt=true`, melts tracked layers every service run within `Melt Max Ops Per Tick` when
  temperature is at or above `Melt Min Temperature Celsius` or precipitation is no longer `SNOW`; each step
  decrements metadata, and metadata 0 is removed to air.

`WorldServerMixin` suppresses vanilla random snow placement while localized weather is enabled so unbudgeted vanilla
snow cannot bypass the service. Tracking is memory-only; a restart leaves existing snow in the world but no longer
tracks it for service melt.

## Public API

In `com.mrfuzzihead.fuzziweatherplus.api.WeatherAPI`:

```java
WindSample wind = WeatherAPI.sampleWind(world, x, y, z);
ShelterSample shelter = WeatherAPI.sampleShelter(world, x, y, z);
ExposureReading current = WeatherAPI.getExposure(world, player);
ExposureReading preview = WeatherAPI.sampleExposure(world, x, y, z);
```

- `sampleWind`: server runtime climate wind, or nearest synced sample on the client; zero `localized=false` when
  unavailable.
- `sampleShelter`: live roof/heat shelter query, `ShelterSample.open()` on failure or unloaded data.
- `getExposure`: authoritative latest per-player reading, or neutral when untracked.
- `sampleExposure`: instantaneous zero-history preview at a position.

## Config, commands and validation

All live keys and ranges are documented in
[`docs/CONFIGURATION.md`](../CONFIGURATION.md) under `weather.exposure` and `weather.snow`. Commands:

```text
/fw exposure status [player]
/fw exposure sample [x y z]
/fw exposure clear [player|all]     (operator-gated)
```

Gates: `./gradlew check`, `./gradlew gameTestServer`, and sequentially
`./gradlew gameTestClientWorld` on a client-capable machine. Manual in-game steps are in
[`docs/M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md`](../M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md#manual-validation).

## Simplifications and deferments

- Per-player exposure state is session-local, not NBT persisted.
- Rates and coefficients are deterministic simple values, not a calibrated thermal model.
- Shelter uses strongest overhead class within a vertical scan, without partial-roof or 3D wind modeling.
- `WeatherAPI.sampleWind` on the client uses the nearest synced sample, not per-position reconstruction.
- No hunger, direct damage, fire, lightning ignition or block grief is caused by exposure/snow.
- Snow tracking is service memory only; no persistence across restart.
- No crop/soil double-dipping effects.
- Supercells/rotation/tornadoes remain deferred to M6; barometer/siren redesign is out of scope.
