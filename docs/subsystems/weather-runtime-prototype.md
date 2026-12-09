# Weather runtime prototype 2

Status: headless interest/projection/snapshot slice plus a gated `WorldServer` adapter. Persistence and client sync
are still absent.

Prototype 1 proved the field and lifecycle. Prototype 2 adds the server-side contracts that production weather needs:

- player/observer interest management;
- global rain projection with multiple observers;
- deterministic snapshot/restore.

## New classes

| Class | Responsibility |
|---|---|
| `WeatherObserver` | x/z stand-in for a player or other interest point |
| `WeatherSimulation.tickSeconds(..., observers)` | simulate storms near observers; pause/despawn offscreen systems |
| `TruthMode` | `ANY_ACTIVE_NEAR_OBSERVER` or `ANY_ACTIVE_SYSTEM` |
| `WeatherTruthProjection` | pure projection to `TruthSnapshot` |
| `TruthSnapshot` | global rain/thunder result and dominant storm |
| `WeatherSnapshot` | per-dimension save state: time, next id, spawn timer, spawn RNG, storms |
| `StormSnapshot` | complete storm state for resume |
| `ServerWeatherRuntime` | one `WorldServer`/dimension adapter; ticks the simulation, projects truth, applies vanilla flags |
| `WorldStormEnvironment` | temporary MC environment adapter (oscillating wind + biome rainfall) |
| `WeatherRuntimeManager` | owns one runtime per dimension, gated by `Enable Simulation Runtime`, exposes the field to `WeatherTruth` |

## Interest management

All runtime knobs and their effects are catalogued in `docs/CONFIGURATION.md`.

`SimulationConfig` now has:

- `simulationRadiusBlocks` (default 2048);
- `despawnRadiusBlocks` (default 4096);
- `offscreenDespawnSeconds` (default 3600).

Rules:

- A storm within `simulationRadiusBlocks` of any observer ticks normally.
- A storm outside that radius pauses: no ageing, moisture change or movement.
- If it is also beyond `despawnRadiusBlocks` and has been offscreen for `offscreenDespawnSeconds`,
  it is removed.
- An empty observer list means no players: all storms pause and no new systems spawn.
- Auto-spawn around the first/random observer when observers exist; the headless lab still passes `null` to
  simulate the entire field.

This is a prototype policy; production may keep severe systems alive offscreen, fade them, or use a different
budget.

## Truth projection and world wiring

`WeatherTruthProjection.project(field, observers, mode)` is deliberately separate from the field.

- `ANY_ACTIVE_NEAR_OBSERVER`: samples each observer, uses the maximum intensity and the dominant storm; no
  observers means dry.
- `ANY_ACTIVE_SYSTEM`: reports any active storm in the field, even with no observers.
- `thundering` is represented but remains false until the storm model has explicit lightning/thunder state.
- No smoothing or ramp is applied yet; that belongs to the adapter/projection cache.
- `ServerWeatherRuntime` applies the projection to `WorldInfo` rain/thunder state under
  `WeatherWriteBridge.beginInternal()`.
- `WeatherTruth` prefers the runtime field when the runtime is enabled and no debug probe is active; otherwise it keeps
  the debug mirror path.
- `WorldStormEnvironment` is deliberately temporary: wind is a deterministic oscillation and moisture is biome
  rainfall. It is not the final climate/wind adapter.

## Snapshots

`WeatherSimulation.snapshot()` captures:

- simulation seed, time, next storm id, spawn timer;
- spawn RNG state;
- every active storm's position, motion, wind, age, lifetime, radius, intensity, moisture, phase, lifecycle stage,
  merge count, dry/offscreen state and phase offset.

`restore(snapshot)` recreates the field exactly and resets the event log. The same config/environment and seed are
required. Tests continue both original and restored simulations and compare state.

This is not yet NBT; the Minecraft adapter will write `WeatherSnapshot` into `WorldSavedData`.

## Runtime switch

The adapter is live but **off by default**:

```text
Enable Simulation Runtime = false
```

Turn it on (restart required) to make the simulation categories in `config/fuzziweatherplus.cfg` active. While it is
false, the debug probe remains the gameplay path. See `docs/CONFIGURATION.md` for every knob.

## Tests

- `WeatherInterestTest`: pause/resume, offscreen despawn, empty-observer pause/no-spawn.
- `WeatherTruthProjectionTest`: near-observer vs any-system, empty observers.
- `WeatherSnapshotTest`: exact future after restore; offscreen state round-trip.
- `ServerRuntimeGameTests`: the real `WorldServer` adapter writes the global flag/strength, exposes a local sample,
  and clears the flag on shutdown.

Run:

```text
./gradlew test --tests 'com.mrfuzzihead.fuzziweatherplus.weather.sim.*'
```

## Still not proven

- Real `WorldServer`/player integration and the existing `WeatherTruth` bridge sharing one field.
- NBT serialization, corrupt-data recovery and migration.
- Smoothing/ramping of `rainingStrength`, thunder state, and client sync.
- Interest radius/count tuning against a real GTNH player load.
- Severe offscreen policy and no-pop despawn/fade.

## Next

Add `WeatherSavedData` using the existing `WeatherSnapshot`/NBT fields, restore each dimension on load, and extend the
game test to two players/two storms plus save/reload. Then move on to client snapshots and production rendering.
