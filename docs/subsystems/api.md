# Public weather API

Package: `com.mrfuzzihead.fuzziweatherplus.api`

The API is positional. It does not expose the debug implementation and works on both sides.

```java
WeatherSample sample = WeatherAPI.sample(world, x, y, z);

if (sample.raining) {
    // local precipitation at this position
}
if (sample.thundering) {
    // local thunder at this position
}
float rain = sample.rainStrength;        // 0..1
float thunder = sample.thunderStrength;  // 0..1
boolean localized = sample.localized;    // false when the system is disabled/deferred
```

Convenience queries:

```java
WeatherAPI.isRainingAt(world, x, z);
WeatherAPI.getRainStrengthAt(world, x, z);
WeatherAPI.isThunderingAt(world, x, z);
WeatherAPI.getThunderStrengthAt(world, x, z);
WeatherAPI.isLocalizedWeatherEnabled();
WeatherAPI.forecastAt(world, x, z);     // pure WeatherForecast, never a fabricated ETA
WindSample wind = WeatherAPI.sampleWind(world, x, y, z);
ShelterSample shelter = WeatherAPI.sampleShelter(world, x, y, z);
ExposureReading current = WeatherAPI.getExposure(world, player);
ExposureReading preview = WeatherAPI.sampleExposure(world, x, y, z);
```

## Semantics

- `isRainingAt` / `getRainStrengthAt` answer from the local weather field.
- `isThunderingAt` / `getThunderStrengthAt` answer from the local thunder field.
- When localized weather is disabled or ownership is `DEFER`/`VANILLA`, the API falls back to the vanilla global
  rain/thunder strength.
- `WeatherSample.localized` tells a caller whether the answer came from the localized system.
- `forecastAt` returns a `WeatherForecast` with basis (`NOWCAST`, `OUTLOOK`, `UNKNOWN`), hazard, bearing, range,
  ETA, type, mode, stage, confidence and a short summary. Paused/offscreen storms report `OUTLOOK`/`UNKNOWN` instead
  of inventing an arrival time. Supercell rotation/morphology fields are report-only metadata in `StormTrack`; they
  never change ETA/hazard/confidence, and split or occlusion outcomes are not forecast. M6.2a adds no `WeatherAPI`
  method and no future tornadogenesis, path, ETA or EF prediction; paused/offscreen tornados and paused parents
  report `simulated=false` in internal reports/commands. The EF class is a wind-speed proxy, not a damage survey.
  M6.3 adds non-destructive Minecraft server persistence/siren/command/client warning sync/HUD integration; M6.3a adds deterministic storm electrification, IC/CC/CG lightning, storm-radius thunder truth and vanilla `EntityLightningBolt` CG gameplay effects. Other custom damage/gameplay remains deferred. M6.2b adds a bounded jet-stream/synoptic backend and
  the Minecraft-free headless `weatherApp` console; M6.2c adds an opt-in bounded multi-level atmosphere grid with
  boundary/CIN initiation and storm-environment feedback; M6.2d adds opt-in terrain/surface/radiation coupling on
  that grid. None adds a new `WeatherAPI` method or gameplay hazard;
  app outlooks remain storm-only and never forecast future tornado genesis/path/ETA.
- `sampleWind` returns wind components, speed and bearing from the server runtime climate or the nearest synced
  sample on the client; unavailable data returns a zero sample with `localized=false`.
- `sampleShelter` queries live roof/heat shelter at a position, returning `ShelterSample.open()` on failure.
- `getExposure` returns the authoritative latest per-player reading (server) or mirrored client reading, or a
  neutral reading when untracked.
- `sampleExposure` returns an instantaneous zero-history environmental preview; it does not replace per-player
  exposure state. See `docs/subsystems/exposure.md` for shelter/exposure details.
- M6.1 adds no new `WeatherAPI` method. Supercell diagnostics are available through the existing forecast/debug
  command surface and internal report/command APIs. M6.2a and M6.2b likewise add no `WeatherAPI` method; tornado
  diagnostics are available through `/fw weather status`, `/fw track`, `/fw weather track`, `/fw events`,
  `/fw dump` and internal `TornadoTrack`/`WeatherReport.TornadoRow` APIs. No block/entity damage or gameplay
  hazard is exposed, and no future tornado prediction or offscreen ETA is provided.

## For mod authors

Prefer this API over `world.isRaining()` if your code can ask a position. That gives correct behavior under
localized weather without compatibility patches. Report issues with the API rather than relying on the internal
debug classes.

## M6.3a lightning and thunder truth

M6.3a makes `WeatherAPI.isThunderingAt/getThunderStrengthAt` and `WeatherSample.thundering` report active thunder
(`thunderStrength=1F`) throughout an active simulated electrified storm's radius for the whole electrified period (and
via the client mirror on the client), including between individual strikes; disabled or paused/offscreen storms report
no invented thunder. See `docs/subsystems/lightning.md`.
