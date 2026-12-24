# M5 — Living Weather Interaction checklist

M5 makes localized weather affect the player and a small, config-gated slice of the world. It adds deterministic
wetness/chill and wind-chill/effective-temperature modeling, real-world shelter (solid, glass/greenhouse and leaves),
per-player server-authoritative exposure state with mild reversible movement/mining effects, client sync/HUD/wind
audio, optional budgeted snow accumulation/melt (disabled by default), public `WeatherAPI` wind/shelter/exposure
queries, `/fw exposure` commands, unit and server game tests, and documentation.

Explicitly **out of scope** for M5:

- barometer/siren warning redesign (M4.1 behavior remains in charge);
- supercells, mesocyclone/rotation and tornadoes (moved/deferred to M6);
- hunger drain, direct damage, fire, lightning ignition or block grief from exposure/snow;
- crop/soil double-dipping effects (crops/soil keep their own vanilla/modded behavior);
- full NBT persistence of per-player exposure state;
- full 3D geometry or calibrated microphysics for shelter/snow.

See [`docs/subsystems/exposure.md`](subsystems/exposure.md) for the architecture, formulas, API, config summary and
simplifications.

## Gate

Run these commands from the repository root:

```text
./gradlew check
./gradlew gameTestServer
```

On a client-capable machine, run the client-world test sequentially (do not run it in parallel with the other
game-test tasks):

```text
./gradlew gameTestClientWorld
```

Manual in-game validation is the only remaining gate; see [Manual validation](#manual-validation) below. It must
not be reported as complete until a tester records the observations.

## Workstreams

### 1. Deterministic exposure model and shelter

- [x] Pure `ExposureConfig`, `ExposureInput`, `ExposureState`, `ExposureReading`, `ExposureModel`,
      `ExposureEffects`.
- [x] Deterministic wetness/chill step with wind chill, evaporative cooling, heat gain, sunlight drying and
      wind-assisted drying.
- [x] Effective temperature and chill-target math drive mild movement/mining penalties above the configured chill
      threshold.
- [x] `ShelterClass` distinguishes `OPEN`, `LEAVES`, `GLASS` and `SOLID` with rain/wind/sun coefficients.
- [x] `WorldShelterSampler` scans overhead blocks, nearby heat sources and daylight against a live world.
- [x] `ShelterBlockRegistry` recognizes vanilla glass/stained glass/panes, vanilla leaves, solid roofs, fire/lava/lit
      furnace and configured extra registry names.
- [x] Pure unit tests cover model monotonicity/bounds, shelter coefficients, effects mapping, snow rules, placement
      planner and client exposure state.
- [ ] Simplified: roof scanning takes the strongest roof class and maximum coefficients within `Shelter Scan Height`;
      there is no partial roof coverage, diagonal roof, or 3D wind-tunnel solver.
- [ ] Simplified: heat is a linear distance falloff inside `Heat Radius Blocks`; open flame/lava do not ignite or
      damage the player.
- [ ] Deferred: full calibrated thermal comfort model or wetness affecting armor/items.

### 2. Server per-player state and reversible effects

- [x] `PlayerExposureManager` owns per-player wetness/chill state, sampling schedule, scan budget and client sync.
- [x] Sampling refreshes every `Sample Interval Ticks` or after >1 block movement, subject to
      `Max Sampling Scans Per Tick`.
- [x] `ExposureEffectApplier` applies a single reversible movement modifier keyed by a stable UUID; it is un-saved
      and removed when penalties end or state is cleared.
- [x] `ExposureBreakSpeedHandler` applies the mild mining slowdown through `PlayerEvent.BreakSpeed`.
- [x] Creative mode, dead players and `disableDamage` players receive no movement/mining effect.
- [x] `Enable Exposure Effects=false` keeps state/HUD updates but zeroes penalties.
- [x] State clears on logout, respawn, dimension change, `/fw exposure clear` and shutdown.
- [x] Simplified: per-player state is session-local and deliberately not NBT persisted.
- [x] Simplified: deterministic simple per-tick rates (`0.05` seconds per tick) rather than a full thermodynamic
      model.
- [x] Accepted: no hunger, direct damage, fire, or block grief from exposure.
- [ ] Deferred: persistence of exposure state across logout/restart.
- [ ] Deferred: per-player status-effect/particle presentation beyond the HUD and mild attribute modifiers.

### 3. Client packet, HUD and wind audio

- [x] Side-neutral fixed-size `MessageExposureSync` carries snapshot and clear actions with dimension, sequence and
      bounded fields.
- [x] `ClientExposureState` mirrors sequence-checked server readings and clears on dimension change/clear packet.
- [x] `ExposureHudRenderer` shows a compact `WET`, `CHILL`, effective temperature, shelter and `SLOW` line while
      affected or slowed; it auto-hides when dry/warm/unimpeded.
- [x] `Detailed Exposure HUD=true` adds wind, sun, heat, shelter, move and mine detail.
- [x] `ClientExposureEffectHandler` mirrors the server movement modifier on the local player for prediction.
- [x] `ClientWindAudio` scales the wind loop by the synced exposure wind-block factor (shelter lowers volume).
- [x] Unit tests cover packet codec and client mirror/HUD gating/audio factor.
- [x] Simplified: client wind queries use the nearest synced wind sample through the existing client weather mirror.
- [ ] Deferred: per-position exact client wind reconstruction.

### 4. Optional budgeted snow accumulation and melt

- [x] `SnowRules`, `SnowPlacementPlanner`, `SnowAccumulationService` implement deterministic placement, layer
      increment and melt.
- [x] Default `Enable Snow Accumulation=false`; opt-in only.
- [x] Placement is budgeted per service run per dimension by `Accumulation Max Ops Per Tick` and runs every
      `Tick Interval Ticks`.
- [x] Snow is placed only in exposed cold snow-precipitation columns near players, only into air or an existing
      snow layer, and never replaces non-air blocks.
- [x] `WorldServerMixin` gates vanilla random snow placement while localized weather is enabled so unbudgeted vanilla
      snow cannot bypass the service.
- [x] Tracked snow melts with `Enable Snow Melt=true` when temperature reaches `Melt Min Temperature Celsius` or
      precipitation changes away from snow, budgeted by `Melt Max Ops Per Tick`.
- [x] Unit/game tests cover placement rules, planner determinism, registry classification, shelter sampler, snow
      service placement/melt and no-non-air-block replacement.
- [x] Simplified: tracked snow positions live in memory in the service only and are not persisted; after restart,
      existing snow is still valid world state but is no longer tracked for service melt.
- [ ] Deferred: biome/block-temperature snow physics independent of the weather runtime, snow depth colliders or
      snowfall visual accumulation.
- [ ] Deferred: crop/soil interaction from snow or meltwater.

### 5. Public API, commands and docs

- [x] `WeatherAPI.sampleWind(...)` returns wind components/speed/bearing with server runtime sampling and client
      nearest-synced fallback.
- [x] `WeatherAPI.sampleShelter(...)` queries roof/heat shelter at a position.
- [x] `WeatherAPI.getExposure(...)` returns authoritative current exposure (or neutral when untracked).
- [x] `WeatherAPI.sampleExposure(...)` returns a zero-history environmental preview.
- [x] `/fw exposure status [player]` reports wetness, chill, effective/air temperature, shelter coefficients, effects
      and roof distance.
- [x] `/fw exposure sample [x y z]` reports shelter, roof block, weather and neutral-state preview at a position.
- [x] `/fw exposure clear [player|all]` (operator-gated) clears state and removes modifiers, including on the client.
- [x] `docs/CONFIGURATION.md` documents all `weather.exposure` and `weather.snow` keys, defaults, ranges, recipes,
      code-only values and verification.
- [x] `docs/PLAN.md` §11 marks M5 as implemented/experimental and moves supercells/rotation/tornadoes to M6.
- [x] `docs/subsystems/exposure.md` documents architecture, formulas, API, config, simplifications and validation.

### 6. Tests and validation

- [x] Unit suites for exposure model/config/effects (including moderate rain with wind/daylight and snow), snow
      rules/planner, command temperature-unit formatting, packet codec and client exposure state.
- [x] Server game tests (`ExposureGameTests` wired into the server suite) cover config defaults/live mapping, block
      classification, shelter sampling (solid/glass/leaves/open/heat), movement modifier application/removal, live
      debug-field wetness rise/roof reversal, an actual runtime `SINGLE_CELL` storm at its open-sky center raising
      wetness through `WeatherTruth`, runtime truth surviving another dimension's tick, and snow placement/melt
      behavior.
- [x] Client-world integrated-server tests verify exposure state sync and wetness rise in debug rain and in a
      production runtime storm (`18/18` client-world checks).
- [x] Existing M4.1/M4.2 barometer/siren tests remain untouched and passing as part of the gates.
- [ ] Manual in-game validation on a client-capable machine (see below) — **not done**; this is the only remaining
      gate.

## Manual validation

Use a disposable test world. All chat commands assume cheats/operator permission level 2 where noted. Start from the
default config unless a step says otherwise.

Config paths refer to Forge categories and labels in `config/fuzziweatherplus.cfg`:

- `weather → Enable Localized Weather` (default `true`)
- `weather → Enable Simulation Runtime` (default `true`)
- `weather.climate → Temperature Unit` (default `FAHRENHEIT`; controls `/fw climate`, `/fw environment`,
  `/fw exposure` and HUD temperature display; core/API values remain Celsius)
- `weather.exposure → Enable Exposure` (default `true`)
- `weather.exposure → Enable Exposure Effects` (default `true`)
- `weather.exposure → Enable Exposure HUD` (default `true`)
- `weather.exposure → Detailed Exposure HUD` (default `false`)
- `weather.exposure → Sample Interval Ticks` (default `10`)
- `weather.exposure → Sync Interval Ticks` (default `10`)
- `weather.exposure → Shelter Scan Height` (default `24`)
- `weather.exposure → Heat Radius Blocks` (default `4`)
- `weather.exposure → Max Sampling Scans Per Tick` (default `8`)
- `weather.exposure → Chill Effect Threshold` (default `0.35`)
- `weather.exposure → Movement Penalty Max` (default `0.10`)
- `weather.exposure → Mining Penalty Max` (default `0.08`)
- `weather.exposure → Glass Block Names` (default `minecraft:glass, minecraft:stained_glass, minecraft:glass_pane, minecraft:stained_glass_pane`)
- `weather.exposure → Heat Block Names` (default `minecraft:fire, minecraft:lava, minecraft:flowing_lava, minecraft:lit_furnace`)
- `weather.snow → Enable Snow Accumulation` (default `false`)
- `weather.snow → Enable Snow Melt` (default `true`)
- `weather.snow → Tick Interval Ticks` (default `5`)
- `weather.snow → Accumulation Max Ops Per Tick` (default `2`)
- `weather.snow → Melt Max Ops Per Tick` (default `2`)
- `weather.snow → Radius Blocks` (default `32`)
- `weather.snow → Min Intensity` (default `0.35`)
- `weather.snow → Max Temperature Celsius` (default `0.5`)
- `weather.snow → Melt Min Temperature Celsius` (default `1.0`)
- `weather.snow → Attempts Per Operation` (default `4`)

Edit config files while the instance is stopped or restart after editing; if a live config reload does not appear to
pick up a change, restart the client/server.

### 1. Start server/client and verify basic state

1. Start the dedicated server (or integrated server) and connect with a client. Ensure the world uses the default
   `Enable Localized Weather=true` and `Enable Simulation Runtime=true`; otherwise localized weather, runtime command
   spawns and exposure sampling stay inert.
2. Enable cheats/operator permission if needed for `/fw weather ...` and `/fw exposure clear`.
3. Run `/fw exposure status`.
   - Expected: if no state exists for you yet, `No exposure state for <name>.` After a few seconds of moving around,
     run it again and expect three lines starting with `Exposure <name>: wetness=... chill=...
     effective=<unit> air=<unit>`, `Shelter=...`, and `Effects: movement=x... mining=x... enabled=true roof=...`.
     `<unit>` follows `weather.climate → Temperature Unit` (`°F` by default, `°C` when set to `CELSIUS`).
   - From console/without a player target, expect `Exposure: enabled=true effects=true trackedPlayers=<n>
     snowAccumulation=false`.
4. Run `/fw exposure sample` while standing in the open.
   - Expected: `shelter=Open roof=none block=none rainBlock=0% windBlock=0% sun=100% heat=0%`, plus a `weather:`
     line and `preview: ... (neutral-state preview)`.
5. Run `/fw exposure sample <x> <y> <z>` at a specific block coordinate; confirm it reports that column's roof/heat
   values without changing your player state.

### 2. Exposed rain/snow: wetness, chill, HUD, SLOW and absorption

1. Place yourself in an open area with no roof and minimal overhead obstruction. Run `/fw weather spawn SINGLE_CELL`
   (requires op; or `/fw weather spawn SQUALL_LINE` for a wider line).
   - Expected: `Spawned mature <MODE> storm #<id> at <x>, <z> radius=... intensity=...%` followed by weather status.
     If the spawn cap is full, the command replaces the field with the test storm.
2. Stay in the storm's precipitation. Run `/fw exposure sample` and `/fw weather status` to confirm intensity is
   above the precipitation threshold and `type` is `RAIN` or `SNOW`.
   - Expected: `intensity` is not `0%`; stand near the reported storm center/inside its radius if needed.
3. Watch the HUD and run `/fw exposure status` every few seconds.
   - Expected: `wetness` and `chill` climb from `0%` (precipitation absorption into the exposure state), effective
     temperature drops below air temperature, the compact HUD appears (`WET ..%  CHILL ..%  <temp>  Open` plus
     `SLOW` once penalties start), with `<temp>` shown in the configured temperature unit, and `/fw exposure status`
     shows `movement=x0.9xx` or lower and `mining=x0.9xx` or
     lower once chill exceeds `Chill Effect Threshold`. Movement is mildly slower; mining is mildly slower. No health
     loss, hunger drain, fire or block changes occur.
4. Optional: set `weather.exposure → Detailed Exposure HUD=true`, restart/reload, and confirm the second HUD line
   shows wind/sun/heat/shelter/move/mine detail.

### 3. Shelter: solid roof, glass/greenhouse roof, leaves

For each roof type, build a small covered area at a test position (or use a spot with the roof already overhead),
stand under it, and run `/fw exposure sample` while still in the same storm:

1. **Solid roof** (e.g. stone/dirt/planks slab or full block above you):
   - Expected: `shelter=Solid roof=+<n> block=minecraft:<block>` with `rainBlock=100% windBlock=95% sun=0%`.
     Wetness stops rising and dries; chill recovers; `SLOW` disappears as penalties end; wind audio becomes quieter
     or stops.
2. **Glass/greenhouse roof** (e.g. `minecraft:glass`, `minecraft:stained_glass`, panes, or a configured extra
   glass block name):
   - Expected: `shelter=Glass ... rainBlock=100% windBlock=75% sun=80%`. Wetness stops rising and dries (sunlight
     can still dry you faster than in solid shade), chill recovers more slowly than under solid cover, and wind
     audio is quieter than fully exposed.
3. **Leaves roof** (e.g. `minecraft:leaves` or `minecraft:leaves2`):
   - Expected: `shelter=Leaves ... rainBlock=55% windBlock=45% sun=45%`. Wetness still rises more slowly than open
     sky (partially exposed), wind audio is somewhat quieter, and chill gains more slowly than fully exposed.
4. Run `/fw exposure status` after stepping out from each roof back into the rain and confirm the state responds
   again.

### 4. Heat sources

1. Place a vanilla fire, lava source, lit furnace, or a block listed in `weather.exposure → Heat Block Names` within
   `Heat Radius Blocks` (default 4) of a covered test spot. Run `/fw exposure sample`.
   - Expected: `heat>`0%` in the sample output and `heat=<n>%` in `/fw exposure status` while nearby. Under a roof,
     wetness dries faster and chill recovers faster; effective temperature is warmer than without heat. With
     `Detailed Exposure HUD=true`, the `HEAT` and `SUN` values reflect this.
2. Remove or move away from the heat source and confirm `heat` returns to `0%` and drying/recovery slows.

### 5. Effects toggles, creative mode and `/fw exposure clear`

1. Enter creative mode (`/gamemode 1`), get chilled/wet, and confirm the `SLOW` marker and movement/mining modifier
   do not apply (the HUD/state may still update, but no attribute modifier remains). Return to survival
   (`/gamemode 0`).
2. Set `weather.exposure → Enable Exposure Effects=false` and restart/reload. Get chilled and run `/fw exposure
   status`.
   - Expected: `Effects: ... enabled=false`; state and HUD still update, but `movement=x1.000` and `mining=x1.000`
     and no `SLOW` penalty is applied. Set it back to `true`.
3. With an active movement penalty, run `/fw exposure clear` (or `/fw exposure clear <player>`, or `/fw exposure
   clear all` with op).
   - Expected: `Exposure state cleared for <name>.` or `No exposure state for <name>; effects cleared.` Subsequent
     `/fw exposure status` reports `No exposure state...` until resampled, the HUD/SLOW clears, movement speed
     returns to normal, and the client modifier is removed. Confirm `/fw exposure clear` requires operator
     permission.

### 6. Snow accumulation and melt (optional, default off)

1. Set `weather.snow → Enable Snow Accumulation=true` and restart/reload. Confirm `/fw exposure status` prints
   `snowAccumulation=true`.
2. Travel to a cold snow biome (a biome where `/fw climate` reports temperature at or below `Max Temperature
   Celsius`, default `0.5 C`) and find an exposed column with open sky, no roof, and block light below 10 (avoid
   torches/glowstone nearby).
3. Spawn a localized storm with `/fw weather spawn SINGLE_CELL` (or `SQUALL_LINE`) and wait for snow precipitation
   (`/fw exposure sample` should show `type=SNOW` and intensity at or above `Min Intensity`, default `0.35`).
   - Expected: within a few seconds, a thin `minecraft:snow_layer` appears on valid air columns near you (budgeted
     by `Accumulation Max Ops Per Tick=2` per service run every `Tick Interval Ticks=5`). It may deepen one layer at
     a time up to metadata 7. It does not replace non-air blocks: place stone, logs, fences, torches or flowers in
     the area and confirm they are not overwritten. Roofed columns receive no service snow.
4. Verify melt: move to a warm area or let the storm change away from snow (e.g. `/fw weather clear` or a rain/warm
   storm). Wait for service runs.
   - Expected: tracked snow layers decrement and eventually disappear when temperature reaches
     `Melt Min Temperature Celsius` (default `1.0 C`) or precipitation is no longer snow. Changing blocks by hand
     is not undone. Restarting the server clears the in-memory tracked set; existing snow remains but is no longer
     service-tracked for melt until new snow is placed.
5. Set `weather.snow → Enable Snow Accumulation=false` again and confirm new snow is not placed by the service.
   Note that while localized weather is enabled, vanilla random snow placement is suppressed in favor of this
   service; with accumulation off, the service simply does nothing.

### 7. Regression and out-of-scope checks

1. Confirm no hunger drain, direct health damage, fire ignition or block grief occurs from rain/snow, wind chill,
   shelter, heat or snow accumulation/melt. Only valid thin snow layers at exposed cold columns may be placed/removed
   by the opted-in snow service.
2. Check the barometer HUD and siren block still behave as in M4.1 (coarse barometer HUD, siren warning/all-clear
   messages). M5 does not redesign warnings; `/fw forecast` and `/fw track` remain available.
3. Confirm supercells/rotation/tornadoes are not present (out of scope, deferred to M6) and that no M6 work is
   implied by this checklist.

## Current status

M5 implementation is present on `feature-M5-living-weather-interaction` with the scope and simplifications above.
Automated unit and server game tests are in the tree and are exercised by `./gradlew check` and
`./gradlew gameTestServer`. Manual in-game validation is the only remaining gate and is **not yet recorded as
complete**; do not claim it until the steps above have been performed on a client-capable machine.
