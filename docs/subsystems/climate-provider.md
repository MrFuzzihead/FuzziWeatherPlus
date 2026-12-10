# Phase 1: Minecraft-independent climate provider

This is the first climate seam for the weather backend. It is deliberately pure Java and does not know about
Minecraft worlds, biomes, chunks or rendering.

## Goal

Provide one physical point sample that every later weather layer can consume:

```text
biome baseline
+ elevation lapse
+ time-of-day
+ season (stubbed)
= ClimateSample
```

The eventual provider will also add fronts, air masses, pressure systems/jet streams and storm cold pools. This phase
does not claim those exist; it creates the interface and the testable baseline.

## Core package

`com.mrfuzzihead.fuzziweatherplus.climate`

| Class | Responsibility |
|---|---|
| `BiomeClimate` | normalised biome temperature/rainfall plus elevation |
| `ClimateSource` | supplies a `BiomeClimate` at x/z |
| `ClimateSample` | immutable point sample in Celsius + humidity + elevation |
| `ClimateConfig` | physical mapping, lapse rate, diurnal/season amplitudes |
| `SeasonClock` | pure game-time → day/year/season phase |
| `ClimateProvider` | combines source + config + season clock into a sample |
| `WindSource` | future wind/jet-stream seam |
| `SinusoidalWindSource` | temporary wind implementation retained from the prototype |
| `Humidity` | saturation vapour pressure, vapour pressure and mixing ratio |
| `Front` / `FrontField` | pure moving frontal boundary and additive anomaly field |
| `FrontSample` | temperature/humidity/pressure offsets from fronts |

`ClimateProvider` has no `net.minecraft` imports. The Minecraft adapter is separate.

`Front` is the first pure air-mass boundary prototype: a straight moving line with a transition width and cold/warm
temperature, humidity and pressure offsets. It is deliberately not a curved front or a full air-mass solver yet.

The simulation always stores Celsius. `TemperatureUnit` converts at presentation/query boundaries. The default is
Fahrenheit for the player-facing experience; `/fw climate` uses that unit.

## Units and mapping

- temperature: **degrees Celsius internally**; Fahrenheit is a display/config unit
- humidity: normalized `0..1` (currently a rainfall proxy)
- dew point: degrees Celsius, computed with the Magnus approximation
- vapour pressure: hPa; mixing ratio: g/kg (Bolton saturation curve)
- pressure: hPa, standard-atmosphere approximation from elevation plus front anomalies
- wind: m/s from the `WindSource` seam
- elevation: metres/blocks
- time: world game ticks
- lapse rate: `°C/m`

The biome temperature is normalized `0..1` in 1.7.10. Phase 1 maps it through configurable
`Minimum Temperature Celsius` / `Maximum Temperature Celsius`:

```text
baseC = minC + biomeNormalizedTemperature × (maxC - minC)
```

Defaults are `-20` and `40 °C`.

Elevation:

```text
elevationOffsetC = (referenceElevation - elevation) × lapseRate
```

Diurnal:

```text
dayFraction = (worldTimeTicks % 24000) / 24000
diurnalOffsetC = diurnalAmplitude × sin(2π × dayFraction)
```

Season hook:

```text
spring = 0, summer = +amplitude, autumn = 0, winter = -amplitude
```

`Season Amplitude Celsius` defaults to `0` until a real calendar/season service is connected.

## Config

All values are live in the Forge `weather.climate` category:

| Config | Default |
|---|---:|
| `Minimum Temperature Celsius` | `-20` |
| `Maximum Temperature Celsius` | `40` |
| `Reference Elevation Meters` | `64` |
| `Lapse Rate Celsius Per Meter` | `0.0065` |
| `Diurnal Amplitude Celsius` | `4` |
| `Season Amplitude Celsius` | `0` |
| `Days Per Season` | `7` |
| `Temperature Unit` | `FAHRENHEIT` |
| `Sea Level Pressure HPA` | `1013.25` |

Invalid ranges fall back to `ClimateConfig.defaults()` with a warning.

## Minecraft adapter

`WorldClimateSource` reads:

- `BiomeGenBase.temperature` as normalized temperature;
- `BiomeGenBase.rainfall` as the humidity proxy;
- `World.getHeightValue(x, z)` as elevation.

`ClimateSample` also carries dew point, pressure and wind. The first wind source is still the sinusoidal placeholder.

It is used by the server runtime and by the client's local Phase 1 climate approximation. The client caches
per-column type results for 20 ticks to keep the render pass cheap.

`ClimateStormEnvironment` adapts `ClimateProvider` to the existing `StormEnvironment` contract:

- wind comes from `WindSource` (still sinusoidal);
- moisture is `0.15 + humidity × 0.8`;
- temperature is the provider’s normalized temperature for legacy `PrecipitationType` selection;
- climate time comes from a world-time supplier, not the weather simulation’s compressed time.

## Query command

```text
/fw climate
```

Prints the climate sample at the player: temperature/dew point in the configured unit plus Celsius when the display
unit is Fahrenheit, humidity, pressure, elevation and wind. The default display unit is Fahrenheit; set
`Temperature Unit=CELSIUS` for Celsius-only display.

## What this phase changes

- Rain/snow type and server truth use climate temperature rather than raw biome temperature.
- Elevation now cools columns through the lapse rate.
- Time of day can change the effective temperature.
- Season amplitude is available but defaults to zero.
- The old `WorldStormEnvironment` adapter is removed.

## What this phase does not change

- Client-side type now builds the same Phase 1 climate approximation locally (biome/elevation/diurnal/season), with a small per-column cache. Server-only fronts/cold pools are not synced yet.
- Season adaptation to SereneSeasons is not implemented.
- No full air-mass solver, curved fronts, pressure systems, jet streams or storm cold pools.
- No CAPE/CIN/shear.
- The front field is pure core only; it is not yet wired into the Minecraft adapter or client sync.
- Storm strength/lifecycle still use the existing moisture/lifecycle model, not a climate instability model.
- Wind is still the sinusoidal placeholder.

These are the next phases; the point of Phase 1 is that they can now plug into one seam.

## Tests

- `ClimateProviderTest` — baseline, elevation lapse, diurnal cycle, season phases/offset and clamping.
- `HumidityTest` — saturation/vapour pressure, mixing ratio and sample fields.
- `FrontTest` / `ClimateFrontTest` — frontal transition, movement, additive anomalies and climate integration.
- `ClimateStormEnvironmentTest` — adapter temperature/humidity and cold-climate snow.
- `ConfigSimulationMappingTest` — Forge climate values map into `ClimateConfig`.
- Existing weather tests continue to use `ConstantStormEnvironment` for deterministic scenarios.

Run:

```text
./gradlew test --tests 'com.mrfuzzihead.fuzziweatherplus.climate.*'
```

## Performance notes

- `ClimateProvider` is pure arithmetic once the source returns.
- The current `WorldClimateSource` does one biome and one height lookup per sample; no chunk-wide scan.
- Future work: cache the coarse biome/elevation grid, sample between cells, and split climate sampling from the
  weather tick budget.
