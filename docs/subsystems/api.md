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
```

## Semantics

- `isRainingAt` / `getRainStrengthAt` answer from the local weather field.
- `isThunderingAt` / `getThunderStrengthAt` answer from the local thunder field.
- When localized weather is disabled or ownership is `DEFER`/`VANILLA`, the API falls back to the vanilla global
  rain/thunder strength.
- `WeatherSample.localized` tells a caller whether the answer came from the localized system.
- `forecastAt` returns a `WeatherForecast` with basis (`NOWCAST`, `OUTLOOK`, `UNKNOWN`), hazard, bearing, range,
  ETA, type, mode, stage, confidence and a short summary. Paused/offscreen storms report `OUTLOOK`/`UNKNOWN` instead
  of inventing an arrival time.

## For mod authors

Prefer this API over `world.isRaining()` if your code can ask a position. That gives correct behavior under
localized weather without compatibility patches. Report issues with the API rather than relying on the internal
debug classes.
