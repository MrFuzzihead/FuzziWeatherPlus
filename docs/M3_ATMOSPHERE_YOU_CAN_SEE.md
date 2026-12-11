# M3 — Atmosphere You Can See checklist

M3 turns the merged M2 pure-core atmosphere into a player-visible severe-weather slice. It is deliberately not a
tornado or supercell milestone: rotation, mesocyclones, hook echoes, and full 3D microphysics stay deferred.

## Gate

Run:

```text
./gradlew check
./gradlew gameTestServer
```

Optional in a client-capable environment:

```text
./gradlew gameTestClientWorld
```

Required:

- M1/M2 unit and game tests remain green;
- no full moisture grid is sent to clients;
- existing vanilla rain/snow/cauldron truth remains position-aware;
- no tornado, supercell rotation, or full 3D microphysics is included.

## Workstreams

### 1. Atmosphere sync

- [x] `SyncedAtmosphere` carries bounded fronts, cold pools, pressure systems, and wind samples.
- [x] `MessageWeatherSync` round-trips the compact atmosphere payload and lightning events.
- [x] `ClientWeatherState` interpolates synced atmosphere fields over the 10-tick window.
- [x] The atmospheric runtime drives the `WorldServer` adapter; it is not a second, disconnected climate path.
- [x] The moisture grid is not streamed.

### 2. Client presentation

- [x] Fronts render as cold/warm boundary lines.
- [x] Cold pools render as gust-front rings.
- [x] Rain uses the synced wind sample for slant.
- [x] Local fog density and a cloud deck respond to the synced storm field.
- [x] Hail renders in strong updraft cores.
- [x] Lightning produces a screen flash and thunder uses the client presentation path.

### 3. Storm organization

- [x] `SQUALL_LINE` is a first-class storm mode.
- [x] Mode selection uses CAPE, bulk shear, and resolved front/outflow lift.
- [x] `MULTICELL` and `SQUALL_LINE` have distinct lifecycle envelopes.
- [x] Squall lines use an anisotropic field footprint and orient across the wind.
- [x] Existing `SINGLE_CELL` behavior remains unchanged.
- [x] `MULTICELL` has a distinct elongated envelope from `SINGLE_CELL`.
- [ ] A full mesocyclone/rotation model and tornado are explicitly deferred to M4.

### 4. Severe weather v1

- [x] Lightning cadence is deterministic and server-owned.
- [x] Recent strikes are synchronized to clients for flash and thunder.
- [x] Hail intensity is tied to storm updraft strength and is cosmetic/configurable.
- [x] Default behavior does not start fires, damage blocks, or create unavoidable damage.
- [x] `Enable Lightning` and `Enable Hail` are live Forge config knobs.

### 5. Vanilla parity

- [x] Local rain/snow truth remains position-aware.
- [x] `canLightningStrikeAt` remains suppressed outside local precipitation.
- [x] `isThundering` and thunder strength read the server/client lightning state while the runtime is active.
- [x] Snow/ice and cauldron paths keep using the existing truth bridge.
- [x] No stuck global rain or double precipitation path was introduced.

### 6. Validation and performance

- [x] Codec tests cover storms, modes, hail, atmosphere fields, and lightning.
- [x] Client tests cover atmosphere sync, wind lookup, lightning flash decay, and dimension filtering.
- [x] Storm tests cover squall-line anisotropy, hail, and deterministic lightning strikes.
- [x] Server game tests cover synoptic seeding, fronts, pressure systems, truth projection, persistence, and a
      bounded 100-tick runtime loop.
- [x] Eight-storm pure-core performance coverage remains in `AtmosphericRuntimePerformanceTest`.
- [x] Client-world game test syncs the production atmosphere, spawns a production storm at the player, and checks
      fronts, cold pools and local intensity.
- [ ] Manual visual pass for front approach, wind shift, line organization, lightning, hail, and fog.

## Manual test recipe

```text
/fw status
/fw weather status
/fw weather spawn SQUALL_LINE
```

Watch for the boundary line and gust-front rings, wind-slanted precipitation, the cloud deck and fog, hail in the
strong core, and a lightning flash/thunder. Use `/fw weather clear` when done. The automatic spawner also produces
environment-selected modes without commands.

## Current status

The code and automated gates are implemented on `feature-M3-atmosphere-you-can-see`. The manual visual gate still
needs a client run; that is the only unchecked item.

## Deferred

- supercell mesocyclone, rotation, hook echo and tornado;
- full 3D pressure/velocity/microphysics;
- radar, forecast, sirens and debris;
- synoptic NBT persistence for fronts/pressure/moisture.
