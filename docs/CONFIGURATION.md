# FuzziWeatherPlus configuration and tuning guide

This is the human-readable catalogue of every weather knob. It exists so a future pack author or developer can answer
"which number do I turn?" without reading the simulation classes.

There are currently **two layers of configuration**:

1. **Forge config** in `Config.java` — real user-facing settings written to `config/fuzziweatherplus.cfg`. This now
   includes the simulation categories (`weather.frequency`, `weather.lifecycle`, `weather.size`,
   `weather.moisture`, `weather.movement`, `weather.merging`, `weather.interest`, `weather.severe`,
   `weather.visuals`, `weather.awareness`, `weather.exposure`, `weather.snow`, `weather.supercell`,
   `weather.tornado`, and `weather.profile.single_cell`).
2. **SimulationConfig builder** — the typed object those values map into, also used directly by the headless tests
   and trace lab. The defaults are the same as the Forge defaults.
3. **ClimateTuning** — the pure-core advanced schema for model coefficients that are not ready for a player-facing
   Forge category. It is described in section 8.

The simulation settings only take effect when `Enable Simulation Runtime` is true (the default). Setting it false
falls back to the legacy debug/vanilla path and makes the simulation categories inert.

Existing config files keep their old values. If you are testing the localized radius change, either reset
`config/fuzziweatherplus.cfg` to defaults or set the single-cell radius to 120/300 and spawn lead to 512.

Source files:

- `src/main/java/com/mrfuzzihead/fuzziweatherplus/Config.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/sim/SimulationConfig.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/sim/StormProfile.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/sim/Storm.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/climate/ClimateTuning.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/sim/WeatherField.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/exposure/ExposureConfig.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/exposure/ExposureModel.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/exposure/SnowRules.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/exposure/server/PlayerExposureManager.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/exposure/server/SnowAccumulationService.java`

---

## 1. Live Forge config knobs

These are in the `weather` / `debug` categories today, including the nested `weather.frequency`, `weather.lifecycle`, `weather.size`, `weather.moisture`, `weather.movement`, `weather.merging`, `weather.interest`, `weather.severe`, `weather.visuals`, `weather.awareness`, `weather.exposure`, `weather.snow`, `weather.supercell`, `weather.tornado` and `weather.profile.single_cell` sections.

| Config name | Default | What it actually does | Safe range / notes |
|---|---:|---|---|
| `Enable Localized Weather` | `true` | Master switch. `false` leaves vanilla weather in charge. | Boolean; restart required. |
| `Enable Simulation Runtime` | `true` | Starts the multi-storm server runtime and makes the simulation categories active. Set false to fall back to the legacy debug/vanilla path. | Boolean; restart required. |
| `Weather Ownership` | `OUR_SYSTEM` | `OUR_SYSTEM` runs our weather; `DEFER` and `VANILLA` disable the localized simulation and leave other systems alone. | `OUR_SYSTEM`, `DEFER`, `VANILLA`; restart required. |
| `Global Rain Projection` | `ANY_ACTIVE_NEAR_PLAYER` | Compatibility fallback for mods that read the global rain flag without a position. `ANY_ACTIVE_SYSTEM` keeps the global flag on while any system exists. | `ANY_ACTIVE_NEAR_PLAYER`, `ANY_ACTIVE_SYSTEM`. |
| `Weather Writer Mode` | `BRIDGE` | How `WorldInfo` rain/thunder writes are handled. `BRIDGE` turns them into local/global weather; `IGNORE` cancels them. | `BRIDGE`, `IGNORE`. |
| `Clear Storms on Sleep` | `false` | If true, active storms fade when all players sleep. If false, sleep only advances time. | Boolean. |
| `Writer Radius` | `64` | Radius of local weather created by a positioned writer such as a weather totem. | 8–1024 blocks. |
| `Writer Duration` | `6000` | Default duration in ticks for a writer that does not provide its own rain/thunder time. Also the default `/weather clear` suppression window when no duration is given. | 20–24,000 ticks. |
| `Global Writer Radius` | `8192` | Radius used for an unpositioned writer such as `/weather`; intentionally large so the projection covers the loaded area. | 512–30,000 blocks. |
| `Debug Logging` | `false` | Logs bridge/projection/compatibility decisions. | Boolean; diagnostic only. |
| `Show Storm Outlines` | `false` | Draws a teal ring around every synced production storm. | Boolean; diagnostic only. |
| `Enable Lightning` | `true` | Server-authoritative lightning flashes and thunder. Lightning is presentation/truth only; it does not start fires or create vanilla lightning damage by default. | Boolean. |
| `Enable Hail` | `true` | Renders cosmetic hail inside strong updraft cores. Hail does not damage blocks or entities by default. | Boolean. |
| `Enable Cloud Proxies` | `true` | Draws temporary translucent box-cloud bodies over storms. | Boolean; readability placeholder. |
| `Cloud Base Y` | `192` | Fixed cloud-base altitude for placeholder clouds, shafts, lightning and debug rings. | 80–240; prevents vertical storm jumping over terrain. |
| `Enable Distant Precipitation Shafts` | `true` | Draws visible rain/snow/hail shafts beneath cloud bases. | Boolean. |
| `Enable Wind Particles` | `true` | Draws small wind-driven debris particles near the player. | Boolean. |
| `Enable Wind Audio` | `true` | Plays a continuous low-volume generated wind loop only while an active storm is near the player. | Boolean; local generated asset. |

### What is still code-only

These are not Forge config yet:

- mature pulse amplitudes and frequencies;
- moisture floor/dry-dissipation timings;
- merge strength boost and phase policy;
- precipitation/truth thresholds;
- event-log cap;
- lightning cadence and hail sizing;
- synoptic NBT persistence for fronts, pressure and moisture; storm NBT persistence is wired.

They are listed in section 6 so they do not hide.

---

## 2. Quick tuning recipes

These work against the live simulation categories once `Enable Simulation Runtime` is true. They show which numbers create which behaviour.

| Goal | Knobs to change | Effect |
|---|---|---|
| More concurrent storms | `maxStorms` ↑, `spawnIntervalSeconds` ↓ | More systems, more server/field work. |
| Fewer storms | `maxStorms` ↓, `spawnIntervalSeconds` ↑ | Less work, quieter weather. |
| Storms last longer | `StormProfile.minLifetimeSeconds` / `maxLifetimeSeconds` ↑ | Longer lifecycle envelopes; also longer time near a player. |
| Faster real-time weather | `secondsPerTick` ↑ | Compresses simulated seconds per game tick (e.g. 0.1 makes storms twice as fast in wall-clock terms). |
| Bigger storms | `StormProfile.minRadiusMeters` / `maxRadiusMeters` ↑ | Larger field footprint and more overlap. |
| Faster storm movement | `motionScale` ↑, `maxMotionBlocksPerSecond` ↑ | Storms cross the world faster; cap still applies. |
| More merging | `mergeContactFraction` ↑, `spawnSeparationFactor` ↓, more storms | More contact opportunities; also more visual churn. |
| Weaker/drier storms | `moistureConsumptionFactor` ↑, lower environment moisture supply | Smaller/weaker systems, earlier dry dissipation. |
| Wetter/larger storms | `moistureConsumptionFactor` ↓, higher moisture supply | Larger/stronger systems. |
| Softer field edges | `coreFraction` ↓ | Larger smooth fade region; less hard-edged influence. |
| Sharper field edges | `coreFraction` ↑ | More flat core, faster falloff at the edge. |
| Less server work | `maxStorms` ↓, `simulationRadiusBlocks` ↓, `offscreenDespawnSeconds` ↓ | Fewer simulated storms and fewer retained offscreen systems. |
| Keep storms around players | `simulationRadiusBlocks` ↑, `despawnRadiusBlocks` ↑ | Storms keep ticking/retained over a wider area. |
| Start weather immediately | `initialSpawnDelaySeconds` = 0 | First spawn opportunity at server start. |
| Delay first storm | `initialSpawnDelaySeconds` ↑ | Longer quiet period. |
| Spawn farther from players | `spawnRadiusBlocks` ↑ | Storms begin farther away and must move in. |
| Reduce first-step mergers | `spawnSeparationFactor` ↑ or `mergeContactFraction` ↓ | Spawn clearance is derived from merge contact. |

---

## 3. Simulation knobs: spawn and cap

Live under `weather.frequency` / `weather.interest`, mapped to `SimulationConfig.Builder`. The code field is shown in parentheses:

| Knob | Default | Units | What it does | Practical range |
|---|---:|---|---|---|
| `Auto Spawn` (`autoSpawn`) | `true` | boolean | Enables automatic formation. Turn off for scripted/test scenarios. | — |
| `Max Storms` (`maxStorms`) | `12` | count | Hard cap on active storms per simulation/dimension. | 1–64 config; start at 12. |
| `Spawn Interval Seconds` (`spawnIntervalSeconds`) | `300` | simulated seconds | Time between automatic spawn attempts. At 1:1 this is 5 real minutes (6 in-game hours); lower means more storms. | 60–1200. |
| `Initial Spawn Delay Seconds` (`initialSpawnDelaySeconds`) | `0` | simulated seconds | Quiet period before the first spawn attempt. | 0–3600. |
| `Spawn Radius Blocks` (`spawnRadiusBlocks`) | `512` | blocks | Minimum upwind lead distance from the selected observer. The actual lead is at least the profile max radius + 128 so a new storm does not spawn on top of the player. | 64–32768. |
| `Spawn Separation Factor` (`spawnSeparationFactor`) | `0.8` | multiplier | Additional clearance beyond merge contact when choosing a spawn point. Higher = fewer close spawns. | 0–4. |
| `Simulation Radius Blocks` (`simulationRadiusBlocks`) | `4096` | blocks | Storms within this distance of any observer tick; outside they pause. | 256–16384. |
| `Despawn Radius Blocks` (`despawnRadiusBlocks`) | `8192` | blocks | Offscreen storms beyond this distance become eligible for removal. | ≥ simulation radius. |
| `Offscreen Despawn Seconds` (`offscreenDespawnSeconds`) | `7200` | simulated seconds | Time an eligible offscreen storm is retained before removal. | 0–24,000. |

### Formation caveat

The spawner still uses a seeded cadence around an observer; it is not yet a full environmental opportunity model.
It does now ask the environment for a preferred storm mode, and a `ConvectiveStormEnvironment` can choose
`SINGLE_CELL`, `MULTICELL`, `SQUALL_LINE`, or `SUPERCELL` from CAPE/bulk shear and resolved front/outflow lift.
`SQUALL_LINE` uses an anisotropic field footprint and orients across the wind. In `SIMPLE` climate mode it always
falls back to `SINGLE_CELL`. M6.1 adds supercell rotation, Bunkers motion, morphology proxies and splitting under
`weather.supercell`; supercell visuals are still placeholder boxes. M6.2a adds a bounded deterministic tornado
core under `weather.tornado`; M6.3 later adds non-destructive observed hazard/warning/siren/command/client sync
integration while tornado damage/gameplay remains deferred. M6.2b adds the
bounded jet-stream/synoptic backend and headless weather app (see §5.2 and §9).

---

## 4. Simulation knobs: lifecycle and movement

| Knob | Default | Units | What it does | Practical range |
|---|---:|---|---|---|
| `Seconds Per Tick` (`secondsPerTick`) | `0.05` | simulated seconds per game tick | Converts game ticks to simulated weather time. `0.05` = 1:1 real time. `0.1` = 2× compression. | 0.05–1.0; above 1 is very fast. |
| `Max Integration Step Seconds` (`maxStepSeconds`) | `0.05` | seconds | Internal integration step. Keep at one game tick for fixed-step invariance. | 0.01–1.0. |
| `Motion Scale` (`motionScale`) | `0.15` | blocks per simulated second per m/s | Converts environment wind (m/s) into storm drift. 10 m/s → 1.5 blocks/s. | 0.01–1.0. |
| `Max Motion Blocks Per Second` (`maxMotionBlocksPerSecond`) | `3.0` | blocks/s | Hard cap on storm drift; prevents storms outrunning players. | 0.5–10. |
| `Core Fraction` (`coreFraction`) | `0.55` | fraction of radius | Inner fraction with full intensity; outside it a smoothstep fades to zero at the radius. | 0.05–0.95. |
| `Moisture Relaxation Seconds` (`moistureRelaxationSeconds`) | `600` | simulated seconds | Time scale for moisture source/sink changes. Larger = slower wetting/drying. | 60–3600. |
| `Moisture Consumption Factor` (`moistureConsumptionFactor`) | `0.8` | multiplier | How strongly storm intensity consumes moisture. Higher = faster drying/weakening. | 0–10. |
| `Merge Contact Fraction` (`mergeContactFraction`) | `0.5` | multiplier | Merge when centre distance < fraction × (r₁ + r₂). Higher = more merging. | 0.05–1.0. |

### M3.5 visual readability

The `weather.visuals` category controls the temporary readability layer:

| Knob | Default | What it does |
|---|---:|---|
| `Enable Cloud Proxies` | `true` | Six-box maximum translucent cloud silhouette per storm. |
| `Enable Distant Precipitation Shafts` | `true` | One visible precipitation shaft per storm. |
| `Enable Wind Particles` | `true` | Small near-player wind debris quads. |
| `Enable Wind Audio` | `true` | Continuous low-volume wind loop while a storm is within 600 blocks. |

These are presentation toggles only. They do not change server weather truth or the moisture field.

### M4.1 weather awareness

Live under `weather.awareness`:

| Knob | Default | What it does |
|---|---:|---|
| `Enable Siren Block` | `true` | Allows siren warnings and all-clear messages. |
| `Siren Radius Blocks` | `256` | Storm and player range for a siren warning. |
| `Siren Cooldown Ticks` | `1200` | Minimum ticks between warnings from the same siren block. |
| `Awareness Range Blocks` | `2048` | Maximum distance for the barometer HUD, coarse track and forecast. |
| `Forecast Horizon Seconds` | `1800` | Maximum look-ahead used by the forecast engine (30 simulated minutes). |
| `Detailed Barometer` | `false` | Show exact bearing, range, ETA, mode and stage. Off by default; the normal HUD is deliberately coarse. |

The barometer is craftable from iron and redstone; right-click toggles the HUD. `/fw forecast` and `/fw track` are
available at permission level 0. Debug commands (`dump`, `events`, `snapshot`, mutation) remain operator-gated.

### M4.2 organized convection tuning

M4.2 physics constants are currently code-level prototype tuning, documented in `StormEvolution` and
`CondensateBudget` rather than exposed as per-world Forge knobs:

- mode dwell: 180 s minimum; MCS dwell 300 s;
- transition inputs: CAPE, bulk shear, moisture, frontal lift and cold-pool strength;
- RKW-like balance: `coldPool01 / max(0.15, shear/20)`, with upright/bow/undercut classifications;
- condensate: one normalized bulk category, loading/evaporation/downdraft indices, explicit closure ledger;
- cold pool: depth, buoyancy deficit, leading-edge speed and precipitation input with decay after rain stops.

These are intentionally bounded prototype values and are not claimed as calibrated microphysics.

### M5 living weather interaction

M5 adds two live Forge categories: `weather.exposure` for player wetness/chill, shelter, heat, effects and HUD/sync,
and `weather.snow` for opt-in budgeted snow accumulation and melt. Exposure state and HUD update only while
`Enable Localized Weather=true` and `Enable Exposure=true`; snow service placement requires
`Enable Snow Accumulation=true` and an active simulation runtime. See `docs/subsystems/exposure.md` for formulas and
architecture and `docs/M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md` for validation.

#### `weather.exposure`

Exact defaults and Forge ranges from `Config.java`:

| Knob | Default | Range | What it does |
|---|---:|---|---|
| `Enable Exposure` | `true` | boolean | Master switch for per-player exposure sampling, client sync and HUD state. When false (or localized weather off), exposure state clears and no effects are applied. |
| `Enable Exposure Effects` | `true` | boolean | Apply mild movement/mining slowdown when chilled. When false, state and HUD still update but penalties are zero. |
| `Enable Exposure HUD` | `true` | boolean | Show the compact wetness/chill/shelter HUD while affected or slowed; it auto-hides when dry, warm and unimpeded. |
| `Detailed Exposure HUD` | `false` | boolean | Add exposed wind, sun dry, heat, shelter and move/mine detail to the HUD. |
| `Sample Interval Ticks` | `10` | 1–200 | Ticks between shelter/weather refresh scans per player. Exposure still steps every game tick; moving more than 1 block also refreshes. |
| `Sync Interval Ticks` | `10` | 1–200 | Ticks between exposure snapshot packets sent to the owning client. |
| `Shelter Scan Height` | `24` | 4–128 | Maximum blocks above the player scanned for a solid, glass or leaf roof. |
| `Heat Radius Blocks` | `4` | 0–12 | Radius around the player scanned for heat sources such as fire, lava and lit furnaces; `0` checks only the player's cell. |
| `Max Sampling Scans Per Tick` | `8` | 1–64 | Per-world budget for player shelter/weather scans; extra players defer deterministically to the next tick. |
| `Chill Effect Threshold` | `0.35` | 0.0–0.95 | Chill level above which mild movement/mining penalties begin. |
| `Movement Penalty Max` | `0.10` | 0.0–0.5 | Maximum movement speed reduction at full effect (0.10 is a mild 10% slowdown). |
| `Mining Penalty Max` | `0.08` | 0.0–0.5 | Maximum mining speed reduction at full effect (0.08 is a mild 8% slowdown). |
| `Glass Block Names` | `minecraft:glass, minecraft:stained_glass, minecraft:glass_pane, minecraft:stained_glass_pane` | comma-separated registry names | Additional blocks treated as glass/greenhouse roofs beyond vanilla glass, stained glass, panes and `Material.glass`. |
| `Heat Block Names` | `minecraft:fire, minecraft:lava, minecraft:flowing_lava, minecraft:lit_furnace` | comma-separated registry names | Additional blocks treated as heat sources beyond vanilla fire/lava/lit furnace and fire/lava materials. |

#### `weather.snow`

Exact defaults and Forge ranges from `Config.java`:

| Knob | Default | Range | What it does |
|---|---:|---|---|
| `Enable Snow Accumulation` | `false` | boolean | Opt-in terrain-changing M5 interaction. Places thin snow layers only in exposed cold snow columns near players; disabled by default and never replaces non-air blocks. While localized weather is enabled, vanilla random snow placement is suppressed in favor of this service regardless of this flag. |
| `Enable Snow Melt` | `true` | boolean | Allow snow layers tracked by this service to melt in warm or non-snow conditions. |
| `Tick Interval Ticks` | `5` | 1–100 | Ticks between snow accumulation/melt service runs. |
| `Accumulation Max Ops Per Tick` | `2` | 0–16 | Maximum successful snow placement/increment operations per service run per dimension. `0` disables placement while leaving melt active. |
| `Melt Max Ops Per Tick` | `2` | 0–16 | Maximum successful snow melt operations per service run per dimension. `0` disables melt work. |
| `Radius Blocks` | `32` | 8–128 | Radius around players searched for snow candidate columns. |
| `Min Intensity` | `0.35` | 0.0–1.0 | Minimum local snow precipitation intensity required for accumulation. |
| `Max Temperature Celsius` | `0.5` | -50.0–10.0 | Maximum local climate temperature at which snow accumulates. |
| `Melt Min Temperature Celsius` | `1.0` | -20.0–30.0 | Local climate temperature at or above which tracked snow layers melt. |
| `Attempts Per Operation` | `4` | 1–16 | Candidate-column attempts allowed per successful snow operation (multiplies the per-run candidate count with the remaining op budget). |

The pure `ExposureConfig.Builder` used by tests/mod callers clamps wider internal bounds than the Forge ranges
(for example `Shelter Scan Height` up to 256, `Heat Radius Blocks` to 32, snow ops to 64, `Radius Blocks` to 128,
`Attempts Per Operation` to 64). Forge config should use the ranges above.

#### M5 tuning recipes

| Goal | Knobs to change | Effect |
|---|---|---|
| Disable all exposure gameplay | `weather.exposure → Enable Exposure=false` | State, sync, HUD and effects stop; clears tracked state/effects. |
| Keep HUD/state but remove slowdown | `weather.exposure → Enable Exposure Effects=false` | Wetness/chill still sync and display; movement/mining penalties stay `1.000`. |
| More/less slowdown | `Movement Penalty Max` / `Mining Penalty Max` ↑ or ↓ | Scales maximum slowdown at full chill; both are capped at 0.5. |
| Penalties start earlier/later | `Chill Effect Threshold` ↓ or ↑ | Lower threshold starts mild slowdown at less chill; 0.95 makes effects barely trigger. |
| Faster exposure response or smoother sync | `Sample Interval Ticks` ↓ / `Sync Interval Ticks` ↓ | More frequent server scans or packets; watch `Max Sampling Scans Per Tick` with many players. |
| More/less server scan work | `Max Sampling Scans Per Tick` ↓ / ↑ | Caps per-world player scans per tick; extra players defer deterministically. |
| Longer roof reach or heat detection | `Shelter Scan Height` ↑, `Heat Radius Blocks` ↑ | Recognizes higher roofs and more distant heat; increases scan cost. |
| Stronger shelter/glass support mods | Add registry names to `Glass Block Names`, `Heat Block Names` | Classifies those blocks as glass roofs or heat sources without code changes. |
| Enable optional snow | `weather.snow → Enable Snow Accumulation=true` | Thin snow layers appear on exposed cold snow columns near players, budgeted per run. |
| Faster or slower snow buildup | `Accumulation Max Ops Per Tick` ↑ / ↓, `Tick Interval Ticks` ↓ / ↑ | More/less snow volume per second; keep ops bounded for server cost. |
| Only heavy snow accumulates | `Min Intensity` ↑ | Requires stronger local snow before placing layers. |
| Limit accumulation to colder climates | `Max Temperature Celsius` ↓ | Narrower cold-only accumulation window. |
| Faster or slower melt | `Melt Max Ops Per Tick` ↑ / ↓, `Melt Min Temperature Celsius` ↓ / ↑ | More/less melt work per run or earlier/later warm melt; non-snow precipitation always melts tracked layers. |
| Snow radius around players | `Radius Blocks` ↑ / ↓ | Wider/narrower candidate search around each player. |

#### M5 what remains code-only

These are deliberate internal constants, not Forge knobs:

- wet gain rates (`0.075` snow, `0.090` other), base dry rate (`0.008`), heat/sun/wind dry coefficients and chill
  gain/recovery rates in `ExposureModel`;
- wind-chill (`0.35`), evaporative cooling (`1.5 + 0.12 * wind`, capped at 8 C) and heat gain (`6 C`) coefficients;
- shelter coefficients for `OPEN`, `LEAVES`, `GLASS`, `SOLID` in `ShelterClass`;
- snow minimum block light (`10`), maximum snow metadata (`7`), candidate cap (`64`), per-column attempt cap (`64`)
  and precipitation-height scan window (`+0..+2`);
- roof scan start offset (`floor(y + 1)`), heat distance falloff `1 - distance / radius`, and daylight celestial
  formula;
- per-player state/snow tracking storage policy (session-local and service memory only; not NBT persisted);
- effect/movement attribute modifier UUID and operation.

#### M5 verification

```text
./gradlew check
./gradlew gameTestServer
./gradlew gameTestClientWorld   (sequentially on a client-capable machine)
```

In game, `/fw exposure status [player]`, `/fw exposure sample [x y z]` and `/fw exposure clear [player|all]`
inspect or clear state. Full manual steps, expected chat/HUD output and snow/heat/shelter checks are in
`docs/M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md#manual-validation`. Manual validation is the only remaining gate
and is not recorded as complete yet.

### M6.1 supercell core tuning (`weather.supercell`)

M6.1 adds a bounded, deterministic supercell core: vertical wind-profile kinematics, Bunkers right/left mover
motion, a mesocyclone rotation lifecycle and morphology proxies (occlusion, hook echo, RFD notch, wall cloud,
overshooting top), deterministic opposite-hand splitting, placeholder supercell cloud geometry, and supercell
awareness/report/command output. It is a prototype, not a full 3D fluid/cloud solver or final art. Tornadoes, funnels
and tornado hazards are deferred; barometer/siren warning redesign is out of scope. `ForecastEngine` does not
predict splits or occlusion and never invents an ETA for paused/offscreen storms.

Exact defaults and Forge ranges from `Config.java`:

| Knob | Default | Range | What it does |
|---|---:|---|---|
| `Enable Supercell Dynamics` | `true` | boolean | Enables vertical wind-profile kinematics, mesocyclone rotation and supercell splitting. `false` falls back to legacy wind-only storm motion for every storm. |
| `Kinematics Refresh Seconds` | `5.0` | 0.05–60.0 | Simulated seconds between vertical-profile kinematics refreshes for a storm. Lower values track changing soundings more closely at a small sampling cost. |
| `Bunkers Deviation Mps` | `7.5` | 0.0–15.0 | Cross-storm deviation used by the Bunkers right/left mover motion estimate, in meters per second. |
| `Max Mesocyclone Radius Meters` | `600.0` | 80.0–1500.0 | Upper bound for the supercell mesocyclone radius proxy in blocks/meters. |
| `Max Split Generation` | `1` | 0–4 | Maximum split generation allowed. `0` disables splits, `1` allows parent supercells to split once, and higher values permit children to split again. |
| `Split Cooldown Seconds` | `120.0` | 0.0–3600.0 | Simulated seconds a storm waits before another split may be attempted, whether the split succeeded or was blocked. |
| `Max Splits Per Storm` | `1` | 0–4 | Maximum successful splits one storm may produce over its lifetime. |
| `Split Separation Margin Blocks` | `32.0` | 8.0–256.0 | Extra separation beyond the merge-contact distance for a split child, so it does not merge on birth. |

#### M6.1 assumptions and simplifications

- `StormRotation` is a bounded first-order state machine, not a rotating fluid solver; forcing blends CAPE, deep
  shear, storm-relative helicity and directional turning.
- Hook echo, RFD notch, wall cloud, inflow/outflow and overshooting top are bounded morphology proxies. They drive
  placeholder geometry and diagnostics only and never change precipitation sampling.
- `SupercellProxyGeometry` draws temporary box-cloud parts, not final art.
- Splitting is deterministic and cap/cooldown/room limited; no random numbers are consumed.
- No LP/HP/classic subtype split, no kidney-bean echo, no full cyclic-mesocyclone climatology.
- No tornadoes, funnels, tornado hazards/damage, barometer/siren redesign, full 3D solver or final art.

M6.2a later adds a bounded tornado core under `weather.tornado`; see below. Tornado warnings/hazards/damage and
gameplay are deferred to M6.3.

#### M6.1 verification and commands

```text
./gradlew check
./gradlew weatherReport
./gradlew gameTestServer
./gradlew gameTestClientWorld   (sequentially on a client-capable machine)
```

In game, use `/fw weather spawn SUPERCELL`, `/fw weather status` (active supercells, max rotation, strongest
mesocyclone stage, split event count), `/fw track [id]` or `/fw weather track [id]`, `/fw forecast [minutes]`,
`/fw events [n]` (shows `SPLIT`), `/fw dump [text|csv|json]`, and `/fw snapshot save|load|diff <name>` (snapshot
inspection; `/fw snapshots` in shorthand debug notes). See `docs/M6.1_SUPERCELL_CORE_CHECKLIST.md` for assumptions,
manual checks and current status. Manual validation is **not done** and must not be claimed complete until recorded.

### M6.2a tornado core tuning (`weather.tornado`)

M6.2a adds a bounded, deterministic tornado core: a pure tornado lifecycle/kinematic proxy (`Tornado`,
`TornadoStage`, `TornadoMotion`, `TornadoIntensity`), deterministic tornadogenesis forcing/hysteresis/caps
(`TornadoForcing`, `Tornadogenesis`) and awareness/report/command diagnostics (`TornadoTrack`,
`WeatherReport.TornadoRow`, `/fw weather spawn TORNADO`, `/fw track`, `/fw dump`). Tornadogenesis is a bounded
deterministic surrogate, not a 3D vortex solver or calibrated climatology. The EF value is a wind-speed proxy,
not a damage survey; no block or entity damage is modeled. There is no future tornadogenesis, path, ETA or EF
prediction, and paused/offscreen tornados or paused parents report `simulated=false`. M6.2b adds the bounded
jet-stream/synoptic backend and headless weather app; M6.3 integrates non-destructive observed hazards/warnings,
sirens/commands/client sync (later section). Barometer/siren redesign, block/entity damage, block grief, crop/soil,
hunger/fire gameplay, full 3D CFD/cloud solver and final art are out of scope.

Exact defaults and Forge ranges from `Config.java`:

| Knob | Default | Range | What it does |
|---|---:|---|---|
| `Enable Tornadoes` | `true` | boolean | Allows tornado genesis and lifecycle. `false` keeps forcing diagnostics available but blocks every new tornado. |
| `Genesis Forcing Threshold` | `0.58` | 0.0–1.0 | Tornado forcing at or above which an eligible supercell accumulates genesis dwell. |
| `Maintain Forcing Threshold` | `0.42` | 0.0–1.0 | Forcing floor below which genesis dwell resets. Values between maintain and genesis hold dwell. |
| `Decay Forcing Threshold` | `0.24` | 0.0–1.0 | Forcing floor below which an existing tornado begins decay in later lifecycle phases. |
| `Genesis Dwell Seconds` | `60.0` | 0.0–600.0 | Simulated seconds of at-or-above-genesis forcing required before requesting a tornado spawn. |
| `Genesis Cooldown Seconds` | `180.0` | 0.0–3600.0 | Simulated seconds after a committed or denied tornado request before another request may be made. |
| `Min 0-1 km SRH` | `75.0` | 0.0–500.0 | Minimum 0-1 km storm-relative helicity for the storm's mover hand, in m²/s². |
| `Min Bulk Shear Mps` | `15.0` | 0.0–60.0 | Minimum 0-6 km bulk wind shear required for tornado eligibility, in m/s. |
| `Min Parent Rotation` | `0.55` | 0.0–1.0 | Minimum normalized parent mesocyclone rotation required for eligibility. |
| `Min RFD` | `0.20` | 0.0–1.0 | Minimum normalized rear-flank downdraft notch proxy required for eligibility. |
| `Min Moisture` | `0.35` | 0.0–1.0 | Minimum normalized storm moisture required for eligibility. |
| `Max Active Per Supercell` | `1` | 0–4 | Maximum simultaneous tornados one supercell may maintain. `0` disables tornado spawning. |
| `Max Per Storm` | `3` | 0–8 | Maximum successful tornados one storm may produce over its lifetime. |
| `Max Lifetime Seconds` | `1200.0` | 60.0–3600.0 | Upper bound on a tornado's simulated lifetime in seconds. |
| `Max Radius Meters` | `120.0` | 20.0–600.0 | Upper bound on the tornado vortex radius proxy in blocks/meters. |
| `Max Speed Blocks Per Second` | `6.0` | 0.5–32.0 | Upper bound on tornado translation speed in blocks per second. |

#### M6.2a assumptions and simplifications

- `Tornadogenesis` is deterministic dwell/cooldown/hysteresis with forcing gates and caps; no random numbers are
  consumed and no future tornadogenesis is predicted.
- `Tornado` lifecycle and motion are bounded first-order state machines/kinematic proxies, not a 3D vortex/CFD
  solver or fluid dynamics.
- `TornadoIntensity` maps lifetime peak wind to EF presentation classes using wind-speed thresholds only; it is
  not a damage survey and never applies block or entity damage.
- Paused/offscreen tornados and tornados whose parent is paused report `simulated=false`; forecasts never invent
  an ETA or hazard for them and `ForecastEngine` storm math is unchanged.
- Out of scope/deferred: destructive M6.3+ gameplay/damage, barometer/siren redesign, crop/soil, hunger/fire/block
  grief, full 3D CFD and final art; M6.3 adds non-destructive hazard/warning integration. M6.2b jet-stream/synoptic backend and weather app
  are documented in §5.2 and §9.

#### M6.2a verification and commands

```text
./gradlew check
./gradlew weatherReport
./gradlew gameTestServer
./gradlew gameTestClientWorld   (sequentially on a client-capable machine)
```

In game, use `/fw weather spawn TORNADO` (operator debug helper: mature supercell plus forced linked tornado),
`/fw weather status` (`tornadoes: active=... maxStrength=... peakEF=... peakWind=... events=...`),
`/fw track [id]` or `/fw weather track [id]` (linked tornado diagnostics with `simulated=false` when paused),
`/fw forecast [minutes]` (unchanged honest storm forecast), `/fw events [n]` (`TORNADO_GENESIS`,
`TORNADO_STAGE`, `TORNADO_DISSIPATED`), `/fw dump [text|csv|json]` (tornado rows/section/array), and
`/fw snapshot save|load|diff <name>`. See `docs/M6.2a_TORNADO_CORE_CHECKLIST.md` for assumptions, gates and current
status. Manual in-game validation is **not done** and must not be claimed complete until recorded.

### Time-scale warning

`secondsPerTick` is **not** the real-time length of a storm. A 20–30 minute storm is stored in real-world seconds in
`StormProfile`; `secondsPerTick` decides how many simulated seconds one game tick advances. At `0.05` a 25-minute
storm lasts 25 real minutes. At `0.1` it lasts 12.5 real minutes.

---

## 5. Storm profile knobs

`StormProfile.SINGLE_CELL` is built from the live `weather.profile.single_cell` Forge category. The table uses the
Forge label with the internal profile field in parentheses.

| Knob | Default | Units | What it does |
|---|---:|---|---|
| `Min Lifetime Seconds` (`minLifetimeSeconds`) | `1200` | seconds | Lower bound of the random storm lifetime (20 min). |
| `Max Lifetime Seconds` (`maxLifetimeSeconds`) | `1800` | seconds | Upper bound (30 min). |
| `Forming End Fraction` (`formingEndFraction`) | `0.20` | fraction of lifetime | Forming stage ends here; intensity ramps up before this. |
| `Mature End Fraction` (`matureEndFraction`) | `0.75` | fraction of lifetime | Mature stage ends here; dissipating stage follows. |
| `Min Radius Meters` (`minRadiusMeters`) | `120` | blocks/meters | Lower bound of the random target radius. |
| `Max Radius Meters` (`maxRadiusMeters`) | `300` | blocks/meters | Upper bound. |
| `Min Peak Intensity` (`minPeakIntensity`) | `0.45` | normalized 0–1 | Lower bound of the random peak intensity. |
| `Max Peak Intensity` (`maxPeakIntensity`) | `0.80` | normalized 0–1 | Upper bound. |

Per-storm random values are drawn deterministically from the world seed + storm id:

- lifetime uniform in `[minLifetime, maxLifetime]`;
- target radius uniform in `[minRadius, maxRadius]`;
- peak intensity uniform in `[minPeak, maxPeak]`;
- initial moisture uniform in `[0.55, 0.95]`;
- a phase offset for the mature radius/intensity pulses.

### 5.1 Climate knobs

These are live under `weather.climate`:

| Forge name | Default | What it does |
|---|---:|---|
| `Climate Mode` | `SIMULATION` | `SIMULATION` composes fronts/air masses/pressure/storm outflow where available; `SIMPLE` keeps the baseline climate and ignores advanced anomalies. Keep client and server values the same. Restart required. |
| `Minimum Temperature Celsius` | `-20` | Temperature mapped from normalized biome temperature `0`. |
| `Maximum Temperature Celsius` | `40` | Temperature mapped from normalized biome temperature `1`. |
| `Reference Elevation Meters` | `64` | Elevation where the baseline is unmodified. |
| `Lapse Rate Celsius Per Meter` | `0.0065` | Cooling per meter above the reference elevation. |
| `Diurnal Amplitude Celsius` | `4` | Day/night temperature swing. Set 0 to disable. |
| `Season Amplitude Celsius` | `0` | Seasonal swing; the season clock is a stub until adapted. |
| `Days Per Season` | `7` | Days per season for the pure season-clock hook. |
| `Season Humidity Amplitude` | `0` | Peak seasonal humidity offset (0..0.5). |
| `Southern Hemisphere` | `false` | Shifts the pure season clock by six months. |
| `Temperature Unit` | `FAHRENHEIT` | Display/query unit. The core always stores Celsius; default is Fahrenheit. |
| `Sea Level Pressure HPA` | `1013.25` | Reference pressure for the elevation barometric approximation. |

The server uses the climate sample for rain/snow type and truth. The client uses the synced storm type rather than
recomputing a per-column climate type; syncing the full climate sample/fronts/cold pools is a later phase. `Climate Mode` is read by both sides from the local Forge config, so client and server must use the same
value. In pure core, a `ColdPoolField` can be shared by `ClimateProvider` and `WeatherSimulation`; the server runtime
now does this, so a storm's outflow cools, moistens and raises pressure in later climate samples. See
`docs/subsystems/climate-provider.md`.

### 5.2 Jet-stream knobs (`weather.jet`)

The M6.2b synoptic jet is a bounded Gaussian upper-level band. Every default below reproduces the original M2
`JetStreamWindSource` band (eastward, 24 m/s peak, 1,800 m width, 8,000 m wavelength, 0.15 wave amplitude, 12 m/s
phase speed, 0.08 cross-flow) so existing worlds and tests keep their previous behavior until a value is changed.
All fields are clamped and sanitized by `JetStreamConfig`; non-finite values fall back to the defaults.

| Forge name | Default | Range | What it does |
|---|---:|---|---|
| `Axis Offset Meters` | `0` | -8192..8192 | Cross-stream offset of the jet axis from the origin. For eastward flow (90°), positive values place the axis south (`-Z`). |
| `Direction Degrees` | `90` | 0..360 | Compass flow direction: 0 north (`+Z`), 90 east (`+X`), 180 south (`-Z`), 270 west (`-X`). |
| `Peak Speed Mps` | `24` | 0..120 | Base peak speed at the jet axis before modulation. |
| `Width Meters` | `1800` | 100..20000 | Gaussian cross-stream half-width of the envelope (`exp(-(offset/width)^2)`). |
| `Wavelength Meters` | `8000` | 500..100000 | Along-flow wavelength of the speed wave. |
| `Wave Amplitude` | `0.15` | 0..0.8 | Along-flow speed modulation fraction; 0 gives a steady peak. |
| `Phase Speed Mps` | `12` | -100..100 | Along-flow translation speed of the speed wave and meander. |
| `Meander Amplitude Meters` | `0` | 0..8192 | Cross-stream meander amplitude of the axis; 0 keeps the axis straight. |
| `Meander Wavelength Meters` | `12000` | 500..100000 | Along-flow wavelength of the axis meander. |
| `Phase Offset Radians` | `0` | -2π..2π | Phase offset shared by the speed wave and meander. |
| `Low Pressure Coupling` | `0` | 0..2 | Fractional peak boost per unit low-pressure anomaly; 0 disables coupling. |
| `Low Pressure Scale Hpa` | `20` | 1..100 | Low-pressure anomaly depth mapped to a full `lowPressureFactor` of 1. |
| `Seasonal Amplitude` | `0` | 0..0.5 | Fractional seasonal peak swing; positive strengthens the jet in local winter. |
| `Intensity Scale` | `1` | 0..2 | Explicit multiplicative scale on the jet peak speed. |
| `Southern Hemisphere` | `false` | boolean | Shifts the seasonal jet curve by six months. |
| `Vertical Coupling` | `0` | 0..1 | 0 keeps the legacy linear blend toward 6 km; 1 couples the sounding toward a Gaussian jet core. |
| `Core Height Meters` | `6000` | 3000..12000 | Height of the coupled jet core above the surface. |
| `Half Width Meters` | `3000` | 500..6000 | Vertical Gaussian half-width of the coupled jet core. |
| `Front Lift Coupling` | `0` | 0..1 | Extra frontal lift fraction near an active jet streak; 0 disables jet-front coupling. |
| `Max Speed Mps` | `120` | 0..200 | Hard cap on the effective jet wind vector magnitude. |
| `Cross Flow Fraction` | `0.08` | 0..0.25 | Cross-stream wind component as a fraction of the local peak speed. |

Pressure coupling uses the existing pressure anomaly at the sampled point and time:
`low01 = clamp01(-pressureOffsetHpa / lowPressureScaleHpa)`, `pressureFactor = 1 + lowPressureCoupling * low01`.
Effective peak is `clamp(peakSpeedMps * intensityScale * pressureFactor * (1 + seasonalAmplitude * winterSignal), 0, maxSpeedMps)`.
In local winter the seasonal signal is +1 and in local summer -1; `Southern Hemisphere` flips it.

When `Vertical Coupling` is above 0, `JetAwareAtmosphericProfileFactory` adds 9 km and 12 km levels and blends each
level's wind toward the jet using the coupled Gaussian core weight. This changes bulk shear, directional shear/SRH,
Bunkers motion, mesocyclone rotation, supercell evolution and tornado forcing through the existing M6.1/M6.2a
kinematics; it never runs a second physics path. Temperature/dew point/pressure still use the simple M2 sounding, so
CAPE remains a thermodynamic diagnostic. A nonzero `Front Lift Coupling` scales only existing frontal lift near a
jet streak, which then reaches `StormModeSelector`/`StormEvolution` and the composed climate sample.

Jet stream settings remain optional tuning. Changing any value from the defaults switches `AtmosphericRuntime` to
the enhanced synoptic path: the jet then advects air masses/fronts using current simulated time, feeds the layered
wind and coupled sounding, and applies pressure/low coupling. The live `weather.jet` values are mapped by
`Config.jetStreamConfig()` into `ServerWeatherRuntime`; invalid live values fall back to defaults.

### 5.3 Atmosphere-grid knobs (`weather.grid`)

M6.2c adds a bounded multi-level atmosphere grid; since M6.3b it is **enabled by default / opt-out**
(`Enable Atmosphere Grid=true`; set `false` for the legacy analytic M2–M6.2b path). Pure defaults and clamps live in
`AtmosphereGridConfig`; `ClimateMode.SIMPLE` bypasses the grid even when enabled. Grid initialization guards height/block
queries to loaded chunks so default-on startup does not generate distant terrain. The grid is limited to at most 64x64x8 points (hard caps) and clamps every field to finite
bounds. See `docs/subsystems/atmosphere-grid.md` for formulas, base state, sampling bounds and known gaps.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Atmosphere Grid` | `true` | boolean | Enable the multi-level grid (opt-out since M6.3b); false keeps the legacy analytic M2–M6.2b path. |
| `Width Cells` | `32` | 8..64 | Grid columns along X; capped at 64 for bounded memory/step cost. |
| `Height Cells` | `32` | 8..64 | Grid columns along Z; capped at 64. |
| `Cell Size Meters` | `128` | 32..512 | Horizontal cell spacing in blocks/meters. |
| `Update Interval Seconds` | `5` | 1..60 | Simulated seconds between bounded grid updates. |
| `Max Advection Substeps` | `4` | 1..8 | Maximum CFL-limited semi-Lagrangian substeps per update. |
| `Max Wind Mps` | `120` | 10..200 | Hard cap on horizontal wind vector magnitude. |
| `Max Vertical Mps` | `12` | 0.5..40 | Hard cap on |vertical motion|. |
| `Max Pressure Perturb Hpa` | `60` | 5..200 | Hard cap on pressure perturbation. |
| `Recovery Seconds` | `1800` | 30..86400 | Timescale for pressure/background anomaly recovery. |
| `Cloud Decay Seconds` | `180` | 10..3600 | Cloud/condensate proxy formation/decay timescale. |
| `Moisture Relax Seconds` | `900` | 30..86400 | Moisture recovery timescale toward the background source. |
| `Diffusion M2 Per Sec` | `500` | 0..20000 | Horizontal scalar diffusion coefficient (bounded blend). |
| `Frontogenesis Gain` | `1` | 0..5 | Strength of bounded thermal-gradient frontogenesis sharpening. |
| `Frontogenesis Max C Per Update` | `0.5` | 0..5 | Maximum temperature sharpening per grid update in Celsius. |
| `Front Lift Gain` | `1` | 0..3 | Multiplier on convergence/frontogenesis lift. |
| `Jet Lift Gain` | `1` | 0..3 | Multiplier on jet-streak ascent/frontal lift coupling. |
| `Jet Vertical Mps` | `4` | 0..20 | Vertical-motion proxy from an active jet streak. |
| `Thermal Wind Coupling` | `0.15` | 0..0.5 | Blend of clamped thermal-wind shear into upper-level wind. |
| `Pressure Steering` | `0.35` | 0..1 | Fraction of pressure-system velocity replaced by steering wind. |
| `Pressure Steer Max Mps` | `25` | 0..80 | Cap on steered pressure-system speed. |
| `Storm Cooling C Per Sec` | `0.02` | 0..0.2 | Precipitation/evaporation cooling rate from storm feedback. |
| `Storm Downdraft Mps` | `20` | 0..50 | Downdraft/downburst radial wind proxy strength. |
| `Storm Evap Fraction` | `0.15` | 0..1 | Fraction of precipitation returned as surface moisture evaporation. |
| `Storm Cold Pool Relax Seconds` | `600` | 30..86400 | Cold-pool depth recovery timescale. |
| `Storm Feedback Radius Factor` | `1.25` | 1..2 | Feedback influence radius as a factor of storm radius. |
| `Storm Feedback Max` | `16` | 1..32 | Maximum storms contributing to one grid update. |

### 5.4 Boundary-layer and cap/CIN knobs (`weather.boundary`)

Pure defaults/clamps live in `BoundaryLayerConfig`; `BoundaryLayerConfig` rejects `Pbl Max Meters < Pbl Min Meters`
and `Config.boundaryConfig()` falls back to defaults with a warning. Boundary physics only runs when the grid is
enabled; legacy default behavior is unchanged.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Pbl Min Meters` | `150` | 50..1000 | Minimum planetary boundary-layer depth. |
| `Pbl Max Meters` | `1800` | 300..5000 | Maximum planetary boundary-layer depth. |
| `Heating C Per Hour` | `2` | 0..20 | Daytime surface heating rate. |
| `Cooling C Per Hour` | `1` | 0..20 | Nighttime surface cooling rate. |
| `Moisture Flux Per Hour` | `0.06` | 0..1 | Surface moisture exchange rate toward the background source. |
| `Friction Per Hour` | `0.15` | 0..2 | Boundary-layer exponential surface friction rate. |
| `Mixing Per Hour` | `1` | 0..10 | Heat/moisture mixing rate inside the PBL depth. |
| `Cin Scale J Per Kg` | `200` | 20..2000 | CIN magnitude mapping to full cap suppression. |
| `Pbl Suppression Weight` | `0.2` | 0..1 | Weight of shallow-PBL deficit in the suppression proxy. |
| `Min Initiation Factor` | `0.25` | 0..1 | Minimum initiation factor for automatic/boundary-collision storms. |

Suppression uses `cap01 = clamp01(max(0, -CIN)/Cin Scale + max(0, T[200m]-T[surface])/4)` and
`initiationFactor01 = 1 - clamp01(cap01 + Pbl Suppression Weight * (1 - pblDepth/pblMax))`. Automatic spawning is
rejected below `Min Initiation Factor`; explicit `/fw weather spawn`/preset spawns bypass the gate. Winter/cold
stable columns with a low-level inversion and shallow PBL suppress initiation, while daytime heating/mixing and a
warm humid column raise the factor.

### 5.5 Surface radiation, heat-capacity and snow knobs (`weather.surface`)

M6.2d adds surface radiation/energy-balance physics on top of the M6.2c grid. Pure defaults/clamps live in
`SurfaceConfig`; since M6.3d validation the Forge default is `Enable Surface Physics=true` (opt-out; set `false` to
preserve M6.2c boundary-layer behavior). Requires `weather.grid.Enable Atmosphere Grid=true` (the grid must be active).
`ClimateMode.SIMPLE` bypasses both.
See `docs/subsystems/surface-terrain.md` for formulas and simplifications.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Surface Physics` | `true` | boolean | Enables radiation/energy balance, land/water/ice heat capacity, evapotranspiration, snow/albedo and breeze coupling (opt-out since M6.3d validation). |
| `Latitude Degrees` | `35` | -90..90 | Latitude used for solar declination/altitude. |
| `Axial Tilt Degrees` | `23.44` | 0..45 | Axial tilt for seasonal declination. |
| `Solar Constant Wm2` | `1361` | 0..2000 | Top-of-atmosphere solar constant. |
| `Clear Sky Transmissivity` | `0.75` | 0..1 | Clear-sky shortwave transmission. |
| `Cloud Shading Fraction` | `0.45` | 0..1 | Shortwave shading at full cloud cover. |
| `Cloud Longwave Reduction` | `0.35` | 0..1 | Longwave cooling reduction at full cloud cover. |
| `Longwave Cooling Wm2` | `60` | 0..300 | Clear-sky longwave cooling flux. |
| `Thermal Response C Per Hour Per Wm2` | `0.01` | 0..0.1 | Surface temperature response per W/m2 per hour before heat-capacity division. |
| `Land Heat Capacity Factor` | `1` | 0.2..10 | Relative thermal inertia factor for land. |
| `Water Heat Capacity Factor` | `4` | 0.2..10 | Relative thermal inertia factor for water (higher slows response). |
| `Ice Heat Capacity Factor` | `2` | 0.2..10 | Relative thermal inertia factor for ice. |
| `Sensible Fraction` | `0.35` | 0..1 | Net radiation fraction reported as sensible heat flux. |
| `Latent Fraction` | `0.45` | 0..1 | Positive net radiation fraction for latent/evapotranspiration (clamped with sensible). |
| `Snow Albedo Max` | `0.80` | 0..1 | Surface albedo at full snow cover. |
| `Snow Full Depth Meters` | `0.20` | 0.01..2 | Snow depth mapped to full cover/albedo. |
| `Snow Gain Meters Per Second` | `0.0002` | 0..0.01 | Snow accumulation per second of cold precipitation influence. |
| `Snow Melt Meters Per Second` | `0.0001` | 0..0.01 | Snow melt rate at the melt temperature scale. |
| `Snow Melt Temp Scale C` | `8` | 1..30 | Temperature scaling snow melt above freezing. |
| `Moisture Gain Per Second` | `0.0005` | 0..0.01 | Liquid precipitation surface moisture gain. |
| `Evapotranspiration Rate Per Hour` | `0.05` | 0..1 | Surface/root moisture removal rate scaled by latent flux. |
| `Runoff Rate Per Hour` | `0.1` | 0..2 | Runoff rate above field capacity. |
| `Root Zone Exchange Per Hour` | `0.05` | 0..1 | Surface/root-zone moisture exchange rate. |
| `Wind Breeze Gain Mps Per K` | `0.5` | 0..3 | Low-level wind response to horizontal surface temperature contrasts. |
| `Field Capacity` | `0.85` | 0.1..1 | Surface moisture threshold where runoff starts. |
| `Freeze Moisture Per Hour` | `0.05` | 0..1 | Fraction of surface moisture frozen toward snow per hour below freezing. |

### 5.6 Terrain and orography knobs (`weather.terrain`)

Pure defaults/clamps live in `TerrainConfig`; `Enable Terrain Physics=true` by default since validation (opt-out:
explicit `false` preserves M6.2c behavior). Terrain properties come from the pure `GridSurfaceProvider` seam;
`WorldSurfaceProvider` supplies read-only world height and coarse land-cover classification without block/gameplay changes.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Terrain Physics` | `true` | boolean | Enables elevation lapse/pressure, orographic lift/cloud/rain shadow and low-level blocking/steering (opt-out since validation). |
| `Orographic Lift Gain` | `1` | 0..3 | Gain on upslope orographic lift proxy. |
| `Orographic Cloud Gain` | `1` | 0..3 | Gain on orographic cloud contribution. |
| `Rain Shadow Drying Gain` | `0.5` | 0..2 | Gain on downslope lee-side drying/rain shadow. |
| `Blocking Strength` | `0.35` | 0..1 | Cross-ridge low-level wind fraction removed. |
| `Terrain Steering Weight` | `0.25` | 0..1 | Along-contour low-level wind steering weight. |
| `Elevation Lapse K Per Meter` | `0.0065` | 0..0.02 | Temperature adjustment per meter of terrain elevation difference from background. |
| `Max Elevation Meters` | `4096` | 100..8192 | Hard terrain elevation clamp. |
| `Orographic Wind Scale Mps` | `8` | 1..30 | Upslope wind speed mapped to full orographic lift. |

### 5.7 Cloud/moisture microphysics knobs (`weather.microphysics`)

M6.2e adds bulk microphysics for the M6.2c/M6.2d grid. Pure defaults/clamps live in `MicrophysicsConfig`; after
validation `Enable Microphysics=true` is the default (opt-out: explicit `false` preserves M6.2d behavior exactly).
Requires `weather.grid.Enable Atmosphere Grid=true`; `ClimateMode.SIMPLE` bypasses both. See
`docs/subsystems/microphysics-precipitation.md`.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Microphysics` | `true` | boolean | Enables M6.2e bounded cloud/condensate microphysics and precipitation coupling (opt-out since validation; false preserves M6.2d behavior). |
| `Autoconversion Per Second` | `0.02` | 0..0.2 | Cloud-to-rain/snow autoconversion rate. |
| `Autoconversion Threshold` | `0.05` | 0..0.8 | Cloud condensate threshold before autoconversion starts. |
| `Accretion Per Second` | `0.03` | 0..0.5 | Collection/accretion of cloud by existing precipitation. |
| `Melting Per Second` | `0.03` | 0..0.5 | Warm snow/graupel melting rate. |
| `Freezing Per Second` | `0.02` | 0..0.5 | Cold rain freezing rate. |
| `Riming Per Second` | `0.02` | 0..0.3 | Supercooled cloud riming into graupel/hail proxy. |
| `Graupel Fraction` | `0.3` | 0..1 | Share of riming/freezing converted to graupel/hail versus snow. |
| `Cold Phase Range C` | `12` | 1..40 | Temperature range below freezing over which cloud shifts from liquid to ice. |
| `Fall Speed Rain Mps` | `8` | 0.5..30 | Rain fallout speed proxy. |
| `Fall Speed Snow Mps` | `1.5` | 0.1..15 | Snow fallout speed proxy. |
| `Fall Speed Graupel Mps` | `6` | 0.5..30 | Graupel/hail fallout speed proxy. |
| `Evaporation Per Second` | `0.02` | 0..0.3 | Sub-cloud evaporation/sublimation rate. |
| `Evaporation Rh Threshold` | `0.85` | 0..1 | Relative humidity below which hydrometeors evaporate/sublimate. |
| `Evaporation Cooling C Per Fraction` | `8` | 0..40 | Cooling Celsius per evaporated hydrometeor fraction. |
| `Evaporation Moistening Gain` | `1` | 0..3 | Humidity gain per evaporated hydrometeor fraction. |
| `Melting Temp Scale C` | `8` | 1..40 | Warm temperature scaling for melting rate. |
| `Freezing Level C` | `0` | -10..10 | Temperature threshold for freezing level and phase partition. |
| `Snow Level Offset Meters` | `300` | 0..3000 | Snow-level proxy offset below the freezing level. |
| `Reflectivity Rain Coeff` | `250` | 0..2000 | Rain contribution coefficient to reflectivity proxy. |
| `Reflectivity Snow Coeff` | `80` | 0..2000 | Snow contribution coefficient to reflectivity proxy. |
| `Reflectivity Graupel Coeff` | `400` | 0..3000 | Graupel/hail contribution coefficient to reflectivity proxy. |
| `Max Reflectivity Dbz` | `75` | 10..100 | Hard cap on reflectivity proxy. |
| `Max Hydrometeor` | `1` | 0.1..2 | Hard cap on each normalized hydrometeor proxy. |
| `Storm Seed Fraction Per Second` | `0.05` | 0..0.5 | Hydrometeor seeding fraction per second from storm precipitation feedback. |
| `Precipitation Efficiency Cloud Scale` | `0.1` | 0.001..10 | Cloud loading scale in precipitation-efficiency denominator. |

**M6.3c microphysics fidelity keys (`weather.microphysics`, requires `Enable Microphysics=true`)**

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Microphysics Fidelity` | `true` | boolean | Enables bounded hail-size/two-moment-like, environment-coupled precipitation efficiency, anvil/outflow detrainment and storm↔grid↔cold-pool feedback (opt-out since validation; false preserves M6.2e/M6.3b outputs). |
| `Max Hail Diameter Mm` | `80` | 5..200 | Hard cap on hail diameter proxy (mm). |
| `Hail Size Gain` | `1` | 0..4 | Multiplier on hail diameter proxy. |
| `Mass Number Coupling` | `0.5` | 0..1 | Strength of mass↔number/diameter coupling in the two-moment-like proxy. |
| `Precipitation Efficiency Updraft Gain` | `0.35` | 0..2 | Updraft/cloud gain in precipitation efficiency. |
| `Precipitation Efficiency Downdraft Penalty` | `0.35` | 0..2 | Downdraft/loading penalty in precipitation efficiency. |
| `Precipitation Efficiency Humidity Weight` | `0.25` | 0..1 | Humidity weight in precipitation efficiency. |
| `Anvil Detrainment Gain` | `0.35` | 0..2 | Cloud/graupel detrainment into anvil-ice proxy. |
| `Outflow Detrainment Gain` | `0.35` | 0..2 | Storm/grid detrainment into outflow proxy. |
| `Graupel Hail Seeding Gain` | `0.25` | 0..2 | Storm hail/downdraft seeding of grid graupel/hail. |
| `Cold Pool Downdraft Feedback Gain` | `0.35` | 0..2 | Grid downdraft/hail feedback into cold-pool depth. |

### 5.8 Observed hazards, warnings and verification/uncertainty knobs (`weather.hazards`, `weather.warnings`, `weather.verification`)

M6.2f adds observed hazard footprints/swaths, an observed-hazard-only warning lifecycle, storm-only forecast
uncertainty windows and forecast/warning verification. Pure defaults/clamps live in `HazardConfig`, `WarningConfig`
and `VerificationConfig`. After manual validation all three Forge switches default to `true` (opt-out; explicit `false`
preserves legacy/M2–M6.2e behavior). Config mapping catches invalid values and falls back to defaults with a warning;
private builders clamp to finite ranges/hard caps. See `docs/subsystems/hazards-warnings-verification.md`.

M6.3 wires these categories into the Minecraft server runtime, world saves, sirens, `/fw` commands and client
warning/hazard sync without adding new Forge keys: hazards and warnings are observed on server ticks (enabled flags),
`WeatherSavedData` version-4 NBT stores the full atmosphere/grid/monitor state, `SirenWarningService` uses active
observed warnings when `weather.warnings` is enabled (legacy storm sirens otherwise), and clients receive bounded
versioned warning/hazard snapshots for the HUD/debug view. Network caps are fixed (32 warnings, 32 hazards, 16 polygon
points, 256-byte summary); see `docs/subsystems/minecraft-integration.md` and
`docs/M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md`.

**`weather.hazards` (`Enable Hazard Observations` default `true` / opt-out)**

| Forge key | Default | Unit | Range | What it does |
|---|---:|---|---|---|
| `Enable Hazard Observations` | `true` | bool | boolean | Enables M6.2f observed/current hazard footprints (opt-out since manual validation; false preserves legacy behavior). |
| `Max Hazards` | `64` | count | 8..256 | Hard cap on retained hazard rows (inactive evicted first). |
| `Tornado Duration Seconds` | `180` | s | 10..3600 | Observed tornado track/swath retention time. |
| `Downburst Duration Seconds` | `120` | s | 10..3600 | Observed downburst/straight-line wind swath retention. |
| `Hail Duration Seconds` | `150` | s | 10..3600 | Observed hail swath retention. |
| `Flood Duration Seconds` | `300` | s | 10..3600 | Heavy-rain/flash-flood area retention. |
| `Lightning Duration Seconds` | `90` | s | 10..3600 | Observed lightning-risk area retention. |
| `Downburst Min Downdraft` | `0.35` | fraction | 0..1 | Minimum storm downdraft proxy to observe downburst wind. |
| `Downburst Min Wind Mps` | `15` | m/s | 0..100 | Minimum downburst wind proxy. |
| `Downburst Length Factor` | `2.5` | factor | 0.5..8 | Swath length as a multiple of storm radius. |
| `Downburst Width Factor` | `0.8` | factor | 0.2..4 | Swath half-width as a multiple of storm radius. |
| `Hail Min Intensity` | `0.15` | fraction | 0..1 | Minimum hail proxy to observe hail. |
| `Hail Length Factor` | `2` | factor | 0.5..8 | Hail swath length multiple of storm radius. |
| `Hail Width Factor` | `0.6` | factor | 0.2..4 | Hail swath half-width multiple of storm radius. |
| `Flood Min Rain Rate` | `0.45` | fraction | 0..1 | Minimum rain proxy to observe heavy-rain/flood area. |
| `Flood Radius Factor` | `1` | factor | 0.2..4 | Flood radius multiple of storm radius. |
| `Lightning Radius Meters` | `300` | m | 50..2000 | Lightning-risk radius around observed strikes. |
| `Tornado Radius Scale` | `1` | factor | 0.1..4 | Scale applied to observed tornado footprint radius. |
| `Tornado Min Peak Wind Mps` | `18` | m/s | 0..100 | Minimum tornado peak-wind proxy for hazard recording. |
| `Max Hazard Radius Meters` | `4096` | m | 100..20000 | Hard cap on hazard radius. |
| `Max Hazard Length Meters` | `16384` | m | 100..50000 | Hard cap on hazard swath length. |

**`weather.warnings` (`Enable Warning Alerts` default `true` / opt-out)**

| Forge key | Default | Unit | Range | What it does |
|---|---:|---|---|---|
| `Enable Warning Alerts` | `true` | bool | boolean | Enables observed-hazard warning lifecycle (opt-out since manual validation; false preserves legacy behavior). |
| `Max Warnings` | `64` | count | 8..256 | Hard cap on retained warning rows. |
| `Issue Cooldown Seconds` | `30` | s | 0..3600 | Minimum time between new warnings for one source/type. |
| `Update Cooldown Seconds` | `10` | s | 0..3600 | Minimum time between updates for one active warning. |
| `Warning Duration Seconds` | `180` | s | 10..3600 | Warning validity/expiry window. |
| `Warning Min Intensity` | `0.30` | fraction | 0..1 | Minimum observed hazard intensity for warning issuance. |
| `Warning Min Confidence` | `0.45` | fraction | 0..1 | Minimum warning confidence for issuance/update. |
| `Polygon Padding Meters` | `25` | m | 0..500 | Padding around observed hazard geometry for polygons/radius. |
| `Base Confidence` | `0.40` | fraction | 0..1 | Base warning confidence term. |
| `Intensity Confidence Weight` | `0.40` | fraction | 0..1 | Hazard intensity weight in confidence. |
| `Severity Confidence Weight` | `0.20` | fraction | 0..1 | Hazard severity weight in confidence. |

**`weather.verification` (`Enable Verification` default `true` / opt-out)**

| Forge key | Default | Unit | Range | What it does |
|---|---:|---|---|---|
| `Enable Verification` | `true` | bool | boolean | Enables storm-only uncertainty windows and forecast/warning verification (opt-out since manual validation; false preserves legacy behavior). |
| `Forecast Record Interval Seconds` | `15` | s | 1..3600 | Interval between recorded verification forecasts in weatherApp. |
| `Max Forecast Records` | `256` | count | 16..2048 | Hard cap on retained forecast verification records. |
| `Max Warning Records` | `128` | count | 16..1024 | Hard cap on retained warning verification records. |
| `Arrival Tolerance Seconds` | `60` | s | 0..3600 | Tolerance for arrival/expiry resolution. |
| `Eta Tolerance Seconds` | `120` | s | 0..7200 | ETA verification tolerance. |
| `Range Tolerance Meters` | `150` | m | 0..8192 | Range verification tolerance. |
| `Uncertainty Heading Spread Degrees` | `15` | degrees | 0..60 | Heading spread for storm-only uncertainty cone. |
| `Uncertainty Speed Fraction` | `0.20` | fraction | 0..0.8 | Speed perturbation fraction for uncertainty members. |
| `Uncertainty Lateral Meters` | `150` | m | 0..4096 | Lateral position perturbation for uncertainty members. |
| `Uncertainty Radius Fraction` | `0.15` | fraction | 0..0.8 | Radius perturbation fraction for uncertainty members. |
| `Max Uncertainty Meters` | `4096` | m | 100..20000 | Hard cap on uncertainty lateral spread. |

### 5.9 Storm electrification and lightning/lightning-gameplay knobs (`weather.lightning`)

M6.3a adds deterministic storm electrification/lightning tuning. The existing `weather.severe.Enable Lightning`
(default `true`) remains the master switch; `Config.lightningConfig()` follows it. Pure defaults/clamps live in
`LightningConfig`. Gameplay effects reuse vanilla `EntityLightningBolt` when enabled; fires/damage follow world
`doFireTick`, difficulty and vanilla/Forge rules. See `docs/subsystems/lightning.md`.

| Forge key | Default | Unit | Range | What it does |
|---|---:|---|---|---|
| `Enable Lightning Gameplay Effects` | `true` | bool | boolean | Spawn vanilla lightning bolts for cloud-to-ground strikes (vanilla visual/sound/fire/entity effects under world rules); false keeps presentation only. |
| `Charge Build Rate` | `0.12` | 1/s | 0..2 | Electrification charge build multiplier. |
| `Charge Decay Rate` | `0.08` | 1/s | 0..2 | Charge decay rate per second when not producing. |
| `Onset Charge` | `0.30` | fraction | 0.05..0.95 | Charge threshold at which lightning begins striking. |
| `Shutdown Charge` | `0.15` | fraction | 0..0.94 | Charge threshold below which an electrified storm stops discharging (clamped below onset). |
| `Min Intensity` | `0.35` | fraction | 0..1 | Minimum storm intensity for charge production. |
| `Min Moisture` | `0.20` | fraction | 0..1 | Minimum storm moisture for charge production. |
| `Updraft Weight` | `0.45` | factor | 0..1 | Updraft weight in charge production. |
| `Ice Weight` | `0.35` | factor | 0..1 | Hail/grid-graupel ice weight in charge production. |
| `Instability Weight` | `0.20` | factor | 0..1 | Instability weight in charge production. |
| `IC Chance` | `0.65` | weight | 0..1 | Relative intra-cloud strike weight (normalized with CC/CG). |
| `CC Chance` | `0.20` | weight | 0..1 | Relative cloud-to-cloud strike weight. |
| `CG Chance` | `0.15` | weight | 0..1 | Relative cloud-to-ground strike weight. |
| `Min Flash Interval Seconds` | `1.5` | s | 0.25..60 | Fastest storm flash interval. |
| `Max Flash Interval Seconds` | `8.0` | s | 0.25..120 | Slowest storm flash interval (clamped >= min). |
| `Ground Strike Radius Fraction` | `0.85` | fraction | 0.05..1 | CG target sampling radius inside storm footprint. |
| `Cloud Strike Spread Factor` | `0.65` | factor | 0.05..1.5 | CC reach factor between nearby storm centers. |
| `Leader Segments` | `8` | count | 3..32 | Deterministic leader segments per strike. |
| `Max Branches` | `4` | count | 0..12 | Maximum deterministic branches per strike. |
| `Branch Length Fraction` | `0.35` | fraction | 0.05..1 | Branch reach as fraction of storm radius. |
| `Max Resident Strikes` | `64` | count | 8..256 | Maximum retained active lightning events. |
| `Entity Target Chance` | `0.12` | fraction | 0..1 | Chance a CG target redirects to a grounded living entity inside the storm footprint. |
| `Prefer High Ground` | `true` | bool | boolean | Bias CG targeting toward highest loaded terrain candidate inside the storm. |
| `Conductor Block Tokens` | `lightning_rod,lightningrod` | tokens | comma list | Lowercase block-name/class tokens treated as conductor/lightning-rod targets (vanilla 1.7.10 has no rod block). |

### 5.10 Coupled synoptic/baroclinic dynamics knobs (`weather.synoptic`)

M6.3b adds a bounded coupled baroclinic lifecycle, **enabled by default / opt-out** since the M6.3b defaults pass;
set `Enable Synoptic Dynamics=false` to restore legacy analytic synoptic behavior. Pure defaults/clamps live in
`SynopticDynamicsConfig`. See `docs/subsystems/baroclinic-conservation.md`.

| Forge key | Default | Unit | Range | What it does |
|---|---:|---|---|---|
| `Enable Synoptic Dynamics` | `true` | bool | boolean | Enables coupled baroclinic wave/cyclone lifecycle (default true/opt-out; restart required). |
| `Pressure Tendency Hpa Per Second` | `0.0025` | hPa/s | 0..0.05 | Baroclinic pressure tendency magnitude. |
| `Max Pressure Change Hpa Per Step` | `1.5` | hPa | 0..20 | Per-step pressure anomaly change cap. |
| `Max Peak Delta Magnitude Hpa` | `140` | hPa | 10..300 | Cap on pressure-system peak anomaly magnitude. |
| `Thermal Wind Coupling` | `0.25` | factor | 0..1 | Thermal-wind feedback into the coupled wind field. |
| `Max Thermal Wind Mps` | `20` | m/s | 0..80 | Cap on thermal-wind contribution. |
| `Frontogenesis Gain Per Second` | `0.0015` | 1/s | 0..0.05 | Front strength gain. |
| `Cyclone Growth Gain Per Second` | `0.0025` | 1/s | 0..0.05 | Wave/cyclone strength growth rate. |
| `Cyclone Decay Gain Per Second` | `0.0005` | 1/s | 0..0.05 | Weak/decoupled cyclone decay rate. |
| `Occlusion Gain Per Second` | `0.0012` | 1/s | 0..0.05 | Occlusion progress rate. |
| `Occlusion Threshold 01` | `0.65` | fraction | 0.2..0.95 | Occlusion fraction for `OCCLUDED` transition. |
| `Occluded Decay Gain Per Second` | `0.003` | 1/s | 0..0.05 | Occluded/dissipating strength decay rate. |
| `Dissipation Rate Per Second` | `0.002` | 1/s | 0..0.05 | Residual pressure-anomaly relaxation rate. |
| `Air Mass Exchange Gain Per Second` | `0.0008` | 1/s | 0..0.05 | Bounded air-mass temperature/humidity/pressure mixing rate. |
| `Max Air Mass Temperature Offset C` | `18` | C | 5..40 | Cap on absolute air-mass temperature offset. |
| `Max Air Mass Humidity Offset 01` | `0.4` | fraction | 0.05..1 | Cap on absolute air-mass humidity offset. |
| `Max Air Mass Pressure Offset Hpa` | `25` | hPa | 5..100 | Cap on absolute air-mass pressure offset. |
| `Jet Coupling Gain` | `0.5` | factor | 0..2 | Jet/streak coupling gain into baroclinic potential. |
| `Initial Low Strength 01` | `0.35` | fraction | 0.05..1 | Initial low-pressure wave strength. |
| `Initial High Strength 01` | `0.20` | fraction | 0.05..1 | Initial high-pressure wave strength. |

### 5.11 Conservative grid transport and budget ledger knobs (`weather.conservation`)

M6.3b adds mass-conserving flux-form grid transport and an auditable normalized mass/moisture/thermal-energy ledger,
**enabled by default / opt-out** (`Enable Conservative Transport=true`; set false for legacy semi-Lagrangian behavior).
Requires the atmosphere grid. Inventories are normalized mean-column grid-model units, not calibrated SI
mass/joules. See `docs/subsystems/baroclinic-conservation.md`.

| Forge key | Default | Unit | Range | What it does |
|---|---:|---|---|---|
| `Enable Conservative Transport` | `true` | bool | boolean | Enables flux-form transport and budget ledger (default true/opt-out; restart required). |
| `Min Normalized Density` | `0.25` | factor | 0.05..0.9 | Lower density bound before explicit dissipation is recorded. |
| `Max Normalized Density` | `1.75` | factor | 0.26..5 | Upper density bound before explicit dissipation is recorded. |
| `Closure Tolerance` | `1e-6` | normalized | 1e-12..1e-2 | Absolute normalized closure tolerance. |
| `Dissipation Tolerance` | `1e-6` | normalized | 0..1e-2 | Absolute normalized dissipation tolerance. |

### 5.12 Resolved-convection initiation knobs (`weather.convection`)

M6.3b adds resolved-convection spawning from grid CAPE/CIN, low-level convergence/lift and moisture-flux convergence,
**enabled by default / opt-out** (`Enable Resolved Convection=true`; set false for legacy timer/random spawning).
Requires the atmosphere grid. See `docs/subsystems/baroclinic-conservation.md`.

| Forge key | Default | Unit | Range | What it does |
|---|---:|---|---|---|
| `Enable Resolved Convection` | `true` | bool | boolean | Resolved grid-candidate spawning instead of legacy timer/random spawns (default true/opt-out; restart required). |
| `Min Cape J Per Kg` | `600` | J/kg | 0..6000 | Minimum grid CAPE for trigger. |
| `Max Cin J Per Kg` | `100` | J/kg | 0..2000 | Maximum inhibition magnitude. |
| `Min Convergence 01` | `0.15` | fraction | 0..1 | Minimum low-level convergence. |
| `Min Moisture Flux Convergence 01` | `0.10` | fraction | 0..1 | Minimum moisture-flux convergence. |
| `Min Moisture 01` | `0.50` | fraction | 0..1 | Minimum surface relative humidity. |
| `Min Lift 01` | `0.05` | fraction | 0..1 | Minimum resolved lift. |
| `Min Score 01` | `0.30` | fraction | 0..1 | Minimum combined score. |
| `Evaluation Interval Seconds` | `5` | s | 0..120 | Seconds between bounded candidate scans. |
| `Max Candidates Per Evaluation` | `8` | count | 1..32 | Maximum retained candidates per scan. |
| `Max Triggers Per Step` | `2` | count | 1..8 | Maximum storms initiated per simulation step. |
| `Cooldown Seconds` | `60` | s | 0..3600 | Per-cell cooldown after consumption. |
| `Consume Moisture 01` | `0.08` | fraction | 0..1 | Grid moisture debit per trigger. |
| `Consume Energy C` | `0.4` | C | 0..20 | Grid thermal-energy debit proxy per trigger. |

### 5.13 Storm morphology/subtype and cyclic-tornado fidelity knobs (`weather.fidelity`)

M6.3c adds bounded LP/HP/classic supercell morphology, anvil/outflow/cold-pool/organization coupling and cyclic
tornado fidelity/kinematics proxies. Enabled by default since validation (opt-out: explicit `false` preserves
legacy/M6.3b behavior). Pure defaults/clamps live in `StormFidelityConfig`. See
`docs/subsystems/convection-microphysics-climatology.md`.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Storm Fidelity` | `true` | boolean | Enables M6.3c convective morphology and cyclic tornado proxies (opt-out since validation; restart required). |
| `Enable Cyclic Tornadogenesis` | `true` | boolean | Enables bounded occlusion→new-cycle handoff when storm fidelity is enabled. |
| `Max Cycles Per Supercell` | `4` | 1..8 | Maximum tornado cycles per supercell. |
| `Tornado Funnel Segments` | `5` | 3..9 | Multi-segment fidelity funnel geometry segments. |
| `Lp Moisture Max 01` | `0.55` | 0.25..0.75 | LP supercell moisture upper threshold. |
| `Hp Moisture Min 01` | `0.78` | 0.5..0.95 | HP supercell moisture lower threshold (≥ LP + 0.05). |
| `Anvil Gain` | `0.5` | 0..2 | Anvil proxy gain. |
| `Outflow Gain` | `0.5` | 0..2 | Outflow proxy gain. |
| `Cold Pool Updraft Coupling Gain` | `0.3` | 0..2 | Cold-pool↔updraft coupling gain. |
| `Mcs Bow Organization Gain` | `0.3` | 0..2 | MCS/bow/squall organization coupling gain (single cells use 35%). |
| `Hail Size Gain` | `1` | 0..4 | Storm hail-size proxy gain. |
| `Max Hail Diameter Mm` | `80` | 5..200 | Storm hail-size proxy cap (mm). |
| `Lp Precipitation Efficiency Factor` | `0.65` | 0.1..2 | LP precipitation-efficiency factor. |
| `Hp Precipitation Efficiency Factor` | `1.30` | 0.1..2 | HP precipitation-efficiency factor. |
| `Classic Precipitation Efficiency Factor` | `1.0` | 0.1..2 | Classic precipitation-efficiency factor. |
| `Cyclic Cooldown Scale` | `0.5` | 0..1 | Scale applied to tornado cooldown between cycles. |
| `Lp Tornado Forcing Scale` | `0.85` | 0.25..1.5 | LP tornado forcing scale. |
| `Hp Tornado Forcing Scale` | `1.15` | 0.25..2.0 | HP tornado forcing scale. |
| `Vortex Tilt Gain` | `1.0` | 0..3 | Slanted multi-segment funnel tilt proxy gain. |
| `Debris Cloud Gain` | `0.5` | 0..2 | Debris-cloud proxy radius gain. |

### 5.14 Deterministic storm-track climatology knobs (`weather.climatology`)

M6.3c adds bounded deterministic seasonal/regime climatology envelopes (storm-type mix, initiation interval,
intensity/hail/tornado propensities, preferred motion/track statistics and long-run diagnostics). Enabled by default
since validation (opt-out: explicit `false` preserves legacy spawning/tracks); this is a reproducible design-level
proxy without observational storm-track data or operational skill. Pure defaults/clamps live in
`StormClimatologyConfig`. See `docs/subsystems/convection-microphysics-climatology.md`.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Storm Climatology` | `true` | boolean | Enables climatology envelope spawning/motion and long-run stats (opt-out since validation; restart required). |
| `Season Period Days` | `90` | 7..365 | Seasonal envelope cycle period. |
| `Regime Period Days` | `14` | 1..120 | Regime envelope cycle period. |
| `Base Spawn Interval Seconds` | `300` | 30..3600 | Nominal initiation interval before envelope modulation. |
| `Seasonal Spawn Modulation` | `0.35` | 0..0.9 | Seasonal spawn-interval modulation. |
| `Regime Spawn Modulation` | `0.25` | 0..0.9 | Regime spawn-interval modulation. |
| `Single Share` / `Multicell Share` / `Squall Share` / `Bow Share` / `Mcs Share` / `Supercell Share` | `0.10 / 0.25 / 0.15 / 0.15 / 0.10 / 0.25` | 0..1 each | Storm-type mix shares (normalized). |
| `Lp Share` / `Hp Share` | `0.30 / 0.35` | 0..0.95 each | Supercell subtype mix shares (remainder classic). |
| `Base Intensity 01` | `0.65` | 0..1 | Base intensity envelope mean. |
| `Seasonal Intensity Modulation` | `0.15` | 0..0.5 | Seasonal intensity modulation. |
| `Base Hail Propensity 01` / `Base Tornado Propensity 01` | `0.50 / 0.40` | 0..1 each | Base hail/tornado propensity envelopes. |
| `Seasonal Propensity Modulation` / `Regime Propensity Modulation` | `0.20 / 0.15` | 0..0.5 each | Seasonal/regime propensity modulation. |
| `Preferred Motion Bearing Degrees` | `70` | 0..360 | Preferred track bearing (degrees). |
| `Preferred Motion Speed Mps` | `10` | 0..40 | Preferred track speed (m/s). |
| `Motion Spread Degrees` | `40` | 0..180 | Deterministic bearing spread. |

### 5.15 Multi-day climate-regime knobs (`weather.regimes`)

M6.3d adds bounded deterministic multi-day/seasonal regime envelopes and wet/dry spell memory. Enabled by default
since M6.3d validation (opt-out; set `Enable Climate Regimes=false` to preserve legacy/M6.3c behavior); pure
defaults/clamps live in `ClimateRegimeConfig`. These are design-level deterministic proxies — no observational
ENSO/NAO/monsoon datasets, assimilation or NWP/operational skill. See `docs/subsystems/climate-regimes-ocean-hydrology.md`.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Climate Regimes` | `true` | boolean | Enables M6.3d multi-day regime envelopes, wet/dry spell memory and storm frequency/motion coupling (opt-out since M6.3d validation; restart required). |
| `Enso Period Days` / `Nao Period Days` | `1400 / 28` | 180..3650 / 3..180 | ENSO-like / NAO-like mode periods. |
| `Monsoon Period Days` / `Blocking Period Days` | `180 / 20` | 30..365 / 3..90 | Monsoon seasonal cycle and blocking persistence periods. |
| `Jet Regime Period Days` / `Storm Track Shift Period Days` | `12 / 45` | 2..60 / 7..180 | Jet-regime persistence and storm-track shift periods. |
| `Wet Dry Spell Period Days` | `18` | 3..90 | Wet/dry spell envelope period. |
| `Enso Amplitude` / `Nao Amplitude` | `0.80 / 0.70` | 0..1 each | Mode amplitudes. |
| `Monsoon Amplitude` / `Blocking Amplitude` / `Jet Regime Amplitude` | `0.75 / 0.60 / 0.60` | 0..1 each | Seasonal/blocking/jet amplitudes. |
| `Storm Track Shift Amplitude` / `Wet Dry Memory Amplitude` | `0.50 / 0.60` | 0..1 each | Track shift and wet/dry memory amplitudes. |
| `Storm Frequency Modulation` | `0.35` | 0..0.9 | Seasonal storm-frequency envelope modulation. |
| `Temperature Anomaly Scale C` / `Moisture Anomaly Scale 01` | `2.5 / 0.25` | 0..8 / 0..1 | Bounded regime anomaly scales. |
| `Regime Relaxation Seconds` / `Wet Dry Memory Tau Seconds` | `1800 / 86400` | 60..86400 / 3600..604800 | State relaxation and wet/dry memory timescales. |
| `Max Spell Seconds` | `5184000` | 3600..31536000 | Hard cap on wet/dry spell memory. |

### 5.16 Ocean-memory and land-ocean coupling knobs (`weather.ocean`)

M6.3d adds bounded per-column SST anomalies, current/heat-transport and land-ocean moisture recycling proxies with
the atmosphere grid enabled. Enabled by default since M6.3d validation (opt-out; set `Enable Ocean Memory=false` to
preserve legacy/M6.3c behavior); coarse proxy only, not a full ocean PDE/GCM. See
`docs/subsystems/climate-regimes-ocean-hydrology.md`.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Ocean Memory` | `true` | boolean | Enables ocean memory/coupling proxies (opt-out since M6.3d validation; restart required). |
| `Mixed Layer Depth Meters` | `50` | 5..500 | Mixed-layer depth proxy. |
| `Sst Relax Per Hour` | `0.02` | 0..0.5 | SST anomaly relaxation rate per hour. |
| `Max Sst Anomaly C` / `Sst Seed Amplitude C` | `4 / 1.5` | 0.05..12 / 0..8 | SST anomaly hard cap and seeded spatial amplitude. |
| `Heat Transport Gain` | `0.15` | 0..1 | Neighbor-gradient ocean heat-transport coupling. |
| `Current Speed Mps` / `Max Current Mps` | `0.25 / 1.0` | 0..3 / 0..10 | Ocean surface current speed and hard cap. |
| `Current Meander Gain` / `Current Period Days` | `0.30 / 40` | 0..1 / 2..365 | Regime-coupled current meander and period. |
| `Recycling Gain` / `Recycling Distance Meters` | `0.40 / 1024` | 0..1 / 128..8192 | Land-ocean recycling coupling and radius. |
| `Recycling Moisture Per Second` / `Max Recycling 01` | `0.0004 / 0.50` | 0..0.01 / 0..1 | Recycled land moisture rate and hard cap. |

### 5.17 Land-memory/surface-hydrology knobs (`weather.hydrology`)

M6.3d adds bounded runoff generation, lateral soil-water transport, deterministic river routing, flood storage/spill
and local wet/dry spell memory to the surface hydrology proxy. Enabled by default since M6.3d validation (opt-out;
set `Enable Hydrology=false` to preserve legacy/M6.3c behavior); requires surface physics (also default on); no
Minecraft block/fluid/damage/crop/soil gameplay. See `docs/subsystems/climate-regimes-ocean-hydrology.md`.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Hydrology` | `true` | boolean | Enables M6.3d bounded hydrology/land-memory proxies (opt-out since M6.3d validation; restart required). |
| `Runoff Fraction` | `0.35` | 0..1 | Runoff generation fraction. |
| `Lateral Transport Per Hour` | `0.15` | 0..2 | Lateral soil-water transport rate. |
| `River Routing Gain` | `0.40` | 0..2 | River routing gain. |
| `Flood Threshold 01` / `Flood Spill Per Hour` | `0.75 / 0.20` | 0.05..1 / 0..2 | Flood threshold and spill rate. |
| `Flood Drain Per Hour` | `0.05` | 0..1 | Flood storage drain/infiltration rate. |
| `Wet Dry Memory Per Hour` / `Spell Memory Per Hour` | `0.03 / 0.05` | 0..0.5 each | Wet/dry memory relaxation and opposite-spell decay. |
| `Wet Threshold 01` / `Dry Threshold 01` | `0.55 / 0.35` | 0.2..0.95 / 0.05..0.8 | Local wet/dry spell moisture thresholds (dry kept below wet). |
| `Max Spell Seconds` | `2592000` | 3600..31536000 | Hard cap on local spell memory. |

### 5.18 Bounded ensemble forecasting knobs (`weather.ensemble`)

M6.3e adds deterministic bounded ensemble forecasts; enabled by default since validation (opt-out false preserves
legacy/M6.3d ForecastEngine outputs). Pure defaults/clamps live in `EnsembleForecastConfig`; not NWP/PDE and no future
tornado prediction. See `docs/subsystems/forecast-verification-assimilation.md`.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Ensemble Forecast` | `true` | boolean | Enables bounded deterministic ensemble forecasting (opt-out since M6.3e validation). |
| `Member Count` / `Horizon Seconds` | `12 / 1800` | 2..32 / 60..7200 | Member count and forecast horizon. |
| `Perturbation Scale 01` | `0.15` | 0..1 | Bounded perturbation scale. |
| `Speed Perturbation Fraction` / `Radius Perturbation Fraction` | `0.20 / 0.15` | 0..1 each | Member speed/radius perturbations. |
| `Heading Spread Degrees` | `20` | 0..90 | Member heading spread. |
| `Spread Inflation` / `Max Spread Meters` | `0.05 / 1500` | 0..0.5 / 10..10000 | Spread inflation and hard spread/covariance scale cap. |
| `Covariance Relax Per Second` | `0.002` | 0..0.1 | Covariance relaxation rate. |
| `Hazard Probability Threshold 01` | `0.35` | 0..1 | Ensemble hazard probability threshold. |
| `Forecast Record Interval Seconds` | `10` | 1..3600 | Ensemble forecast record cadence. |

### 5.19 Assimilation cycle knobs (`weather.assimilation`)

M6.3e adds a bounded EK-like assimilation cycle with an observation-provider seam; no real observational, reanalysis
or NWP data is bundled. Enabled by default since validation (opt-out).

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Assimilation` | `true` | boolean | Enables bounded assimilation cycle (opt-out since M6.3e validation). |
| `Observation Weight` | `0.35` | 0..1 | Observation update weight. |
| `Max Innovation Meters` / `Max Velocity Innovation Mps` | `250 / 8` | 1..5000 / 0..100 | Innovation gate and correction caps. |
| `Max Environment Innovation` | `0.5` | 0..5 | Bounded environment innovation cap. |
| `Initial Covariance 01` / `Covariance Floor 01` / `Covariance Ceiling 01` | `0.6 / 0.05 / 1.0` | 0.01..1 / 0..0.5 / 0.05..1 | Analysis covariance bounds. |
| `Covariance Growth Per Second` | `0.0005` | 0..0.05 | Covariance prediction growth. |
| `Assimilation Interval Seconds` | `10` | 1..3600 | Assimilation cycle interval. |

### 5.20 Self-climatology and verification knobs (`weather.calibration`)

M6.3e adds model-output-only return-period/self-climatology and probabilistic verification scores; never real-world
calibrated and self-consistency unless an observation provider is supplied.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Self Calibration` | `true` | boolean | Enables self-climatology and probabilistic verification (opt-out since M6.3e validation). |
| `Min Samples` / `Max Samples` | `8 / 256` | 2..1000 / 8..5000 | Climatology sample bounds. |
| `Min Return Period Years` / `Max Return Period Years` | `2 / 100` | 1..100 / 1..10000 | Shown return-period range. |
| `Record Interval Seconds` | `10` | 1..3600 | Probabilistic verification record cadence. |
| `Reliability Bins` | `5` | 2..10 | Reliability scorecard bins. |

### 5.21 Predictive probabilistic warning knobs (`weather.predictive`)

M6.3e adds forecast-derived predictive warnings separate from observed-hazard warnings; pure backend only, no
Minecraft siren/HUD/command wiring and no future tornado prediction.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Predictive Warnings` | `true` | boolean | Enables predictive warning lifecycle (opt-out since M6.3e validation). |
| `Min Probability 01` / `Min Confidence 01` | `0.35 / 0.35` | 0..1 each | Issue/update thresholds. |
| `Issue Cooldown Seconds` / `Update Cooldown Seconds` | `30 / 10` | 0..3600 each | Per-source cooldowns. |
| `Warning Duration Seconds` / `Max Lead Seconds` | `180 / 1800` | 10..3600 / 30..7200 | Warning validity and lead/expiry caps. |
| `Max Warnings` | `32` | 1..128 | Hard cap on retained predictive warnings. |

### Profile caveats

- The radius and intensity ranges are DESIGN values, not observations.
- `SINGLE_CELL`, `MULTICELL`, and `SUPERCELL` profiles now exist. Only the single-cell profile is exposed in Forge;
  the multicell and supercell envelopes are code defaults until the environment/mode UI is added.
- The mature pulse amplitudes are hardcoded at ±10% radius and ±10% intensity; they are not profile knobs yet.

---

## 6. Internal design constants that are not config yet

These are in code and will need promotion to config or profiles before a pack can tune them.

| Constant | Current value | Where | Why it matters |
|---|---:|---|---|
| Precipitation threshold | `0.05` | `WeatherField.PRECIPITATION_THRESHOLD` | Intensity below this is visually/positionally dry. |
| Truth rain threshold | `0.05` | `WeatherTruthProjection.DEFAULT_RAIN_THRESHOLD` | When global projection calls it raining. |
| Moisture floor | `0.15` | `Storm.tick` | Below this the storm begins a dry-dissipation countdown. |
| Dry trigger duration | `60 s` | `Storm.tick` | How long below the moisture floor before the tail starts. |
| Dry dissipation tail | `120 s` | `Storm.tick` | Lifespan forced after the dry trigger. |
| Moisture size factor | `0.55 + 0.45 × moisture` | `Storm.updateAppearance` | How much moisture shrinks/weakens a storm. |
| Forming start radius | `0.25 × target` | `Storm.updateAppearance` | Small visible start before growth. |
| Mature radius pulse | `±10%` | `Storm.updateAppearance` | Grow/shrink rhythm. |
| Mature intensity pulse | `±10%` | `Storm.updateAppearance` | Strength variation. |
| Merge intensity boost | `0.05 × smaller` | `Storm.absorb` | How much a merge strengthens the survivor. |
| Merge radius | `√(r₁² + r₂²)` | `Storm.absorb` | Area-like combination, capped by profile. |
| Merge phase rule | `max(phase₁, phase₂)` | `Storm.absorb` | Prevents stage regression. |
| Offscreen event cap | `4096` | `WeatherSimulation` | Event log memory bound. |
| Persistence snapshot interval | `200 ticks` | `ServerWeatherRuntime` | How often the live runtime marks a snapshot dirty; NBT is written by normal MapStorage save. |
| Snow temperature threshold | `0.25` | `PrecipitationType.fromTemperature` | Normalised biome temperature at or below this spawns a snow storm. |
| Storm type selection | Every tick / per storm | `Storm.tick`, `WeatherTruth`/`WeatherRenderer` | Server type is authoritative and replicated per storm; client rendering follows the synced type. |

---

## 7. Current modular config schema

These are the live Forge categories. Keep new knobs in the category that matches their physical concept, not in one flat list:

```text
weather
  general                  enable, runtime switch, ownership, projection, writer mode, sleep
  frequency                maxStorms, spawnInterval, initialDelay, spawnRadius, separation
  lifecycle                secondsPerTick, maxStep
  size                      core fraction
  moisture                  relaxation, consumption factor
  movement                  motionScale, max speed
  merging                   contact fraction
  interest                  simulation radius, despawn radius, offscreen timeout
  profile.single_cell       lifetime min/max, forming/mature end, radius min/max, peak min/max
  compatibility             writer radius/duration/global radius
  exposure                  enable, effects, HUD, scan/sync intervals, shelter/heat scans, thresholds, block names
  snow                      enable accumulation/melt, intervals, op budgets, radius, intensity/temperature gates
  supercell                 supercell dynamics, kinematics refresh, Bunkers deviation, mesocyclone radius, split generation/cooldown/caps/margin
  tornado                   enable, forcing thresholds, dwell/cooldown, SRH/shear/rotation/RFD/moisture gates, caps, lifetime/radius/speed bounds
  jet                       axis offset/direction/peak/width/wavelength/wave/phase/meander, pressure/seasonal/intensity coupling, vertical profile and front-lift coupling, cap
  grid                      opt-in bounded multi-level grid dimensions/cadence/advection/diffusion, frontogenesis/jet/thermal-wind/pressure steering and storm-feedback tuning
  boundary                  PBL depth, diurnal heating/cooling, moisture flux, friction, mixing, CIN/cap suppression and initiation threshold
  surface                   opt-in radiation/solar/cloud shading/longwave, heat-capacity factors, sensible/latent flux, evapotranspiration, snow/albedo and breeze coupling
  terrain                   elevation lapse, orographic lift/cloud/rain shadow, blocking/steering and elevation cap (default on, opt-out)
  microphysics              cloud liquid/ice, rain/snow/graupel proxies, autoconversion/accretion/riming/melting/freezing, evaporation, fallout, reflectivity and freezing/snow levels (default on, opt-out)
  hazards                   opt-in observed/current hazard footprints/swaths: tornado, downburst wind, hail, flood index and lightning risk durations/factors/caps
  warnings                  opt-in observed-hazard warning lifecycle: issue/update cooldowns, duration, intensity/confidence thresholds, polygon padding and confidence weights
  verification              opt-in storm-only uncertainty windows and forecast/warning verification intervals/caps/tolerances/perturbations
  lightning                 storm electrification/charge hysteresis, IC/CC/CG weights, flash intervals, in-storm targets, leader/branch geometry, vanilla gameplay/entity/high-ground/conductor targeting
  (M6.3 wires these existing categories into server runtime, v4 world persistence, sirens, /fw commands and client warning/hazard sync; no new M6.3 keys)

debug
  logging, diagnostics, weather lab, seed controls
```

The intended rule is: **one physical concept per category, with a default and a "why" comment**. A pack author should
not have to know that `secondsPerTick` and `maxStepSeconds` are different things without reading code. `weather.size`
currently contains only `Core Fraction`; radius/intensity belong to the profile category because they are per-profile.

---

## 8. How to verify a tuning change

Run the headless lab:

```text
./gradlew weatherLab --args="--minutes=120 --seed=42"
```

Look for:

- storm count and cap behaviour;
- lifecycle timing and dissipation;
- radius/intensity pulses;
- movement distance;
- merge and offscreen events.

Run the unit suite:

```text
./gradlew test --tests 'com.mrfuzzihead.fuzziweatherplus.weather.sim.*'
```

The tests assert defaults, fixed-step invariance, deterministic resume, pause/despawn, truth projection and merge
behaviour. If a tuning default changes, update this guide and the corresponding test constant together.


---

## 8. Advanced tuning schema (not player-facing yet)

The pure core now has a typed `ClimateTuning` schema so the major cogs have one obvious home instead of being
scattered through constructors:

- `storm` — instability spawn/maturity weights, entrainment rate, CAPE/shear mode thresholds, cold-pool coefficients, outflow cutoff rate and collapse threshold/duration;
- `front` — front width, pairing distance, occlusion distance, gust-front width, anomaly/lift fractions and gust wind;
- `pressure` — pressure sampling step, Coriolis parameter, air density, wind cap, jet weight, low-pressure boost;
- `moisture` — grid cell size, integration step, source relaxation.

`ClimateTuning.defaults()` is the reference model. The storm group is already consumed by `StormModeSelector`,
`ConvectiveStormEnvironment`, and the headless `WeatherSimulation` (spawn bias, maturity weight, cold-pool
geometry/thermodynamics). The front group feeds `ColdPoolFrontSource`; `StormClimateRuntime` assembles it with
shared cold pools for headless tests. The pressure and moisture groups are the intended homes for the matching
constructor values; wiring all three into the Minecraft runtime object comes with the Forge config pass.

This is deliberately **not** a flat player-facing wall of numbers. When it is exposed, it belongs in an `advanced`
category with a warning such as:

> These values change the physical model. Leave them at their defaults unless you are deliberately tuning a pack or
> testing a hypothesis. Most players should use the weather and profile categories instead.

Do not promote every internal constant. Micro-values such as the moisture floor, dry-dissipation tail, unit
conversions, and event-log cap should stay code-owned unless a concrete tuning need appears.

---

## 9. Headless weather app (`weatherApp`)

M6.2b adds a Minecraft-agnostic console that drives the same `AtmosphericRuntime`, `WeatherSimulation`,
`ForecastEngine` and `WeatherReport` code as the server, with deterministic observer scenarios and knob overrides.

```text
./gradlew weatherApp
./gradlew weatherApp --args="--preset=synoptic --duration=600 --format=all"
./gradlew weatherApp --args="--preset=seasonal --duration=7200 --timeline=hourly --slot-seconds=1200 --format=all --output=build/reports/weather-app/seasonal"
./gradlew weatherApp --args="--preset=supercell --set jet.peakSpeedMps=50 --set jet.verticalCoupling=0.9"
./gradlew weatherApp --args="--preset=tornado --duration=420 --set tornado.tornadoGenesisForcingThreshold=0.30"
./gradlew weatherApp --args="--preset=grid --duration=300 --format=all --output=build/reports/weather-app/grid"
./gradlew weatherApp --args="--preset=capped --duration=240 --format=all"
./gradlew weatherApp --args="--preset=front --duration=300 --format=all"
./gradlew weatherApp --args="--preset=feedback --duration=240 --format=all"
./gradlew weatherApp --args="--preset=terrain --format=all --output=build/reports/weather-app/terrain"
./gradlew weatherApp --args="--preset=landsea --position=-300,0 --format=all"
./gradlew weatherApp --args="--preset=snow --format=all"
./gradlew weatherApp --args="--preset=radiation --format=all"
./gradlew weatherApp --args="--preset=warmrain --format=all --output=build/reports/weather-app/warmrain"
./gradlew weatherApp --args="--preset=snowice --format=all"
./gradlew weatherApp --args="--preset=graupel --format=all"
./gradlew weatherApp --args="--preset=evaporation --format=all"
./gradlew weatherApp --args="--help"
./gradlew weatherApp --args="--list-presets"
```

Options: `--preset=baseline|synoptic|seasonal|supercell|tornado|smoke|grid|capped|front|feedback|terrain|landsea|snow|radiation|warmrain|snowice|graupel|evaporation|hazards|verify|lightning|baroclinic`, `--seed`, `--position=X,Z` (or `--x`/`--z`),
`--duration`, `--step`, `--horizon`, `--timeline=hourly|daily|none`, `--slot-seconds`, `--pause-at`, `--resume-at`,
`--format=text|json|csv|all`, `--output`, repeatable `--set key=value` (bare `key=value` also accepted), `--help` and
`--list-presets`. Pause timestamps are whole seconds: `0 <= pauseAt < resumeAt <= duration` (resume equal to duration
pauses through the end of the run).

Supported override prefixes (exact keys, ranges, units and defaults are printed by `--help` and tracked in
`WeatherAppKnobOverrides` / `WeatherAppEffectiveConfig`):

- `jet.*` — every `JetStreamConfig` field listed in §5.2, e.g. `jet.peakSpeedMps`, `jet.meanderAmplitudeMeters`,
  `jet.lowPressureCoupling`, `jet.seasonalAmplitude`, `jet.verticalCoupling`, `jet.frontLiftCoupling`, `jet.maxSpeedMps`.
- `grid.*` — every `AtmosphereGridConfig` field listed in §5.3, e.g. `grid.enabled`, `grid.widthCells`,
  `grid.heightCells`, `grid.cellSizeMeters`, `grid.updateIntervalSeconds`, `grid.frontogenesisGain`,
  `grid.jetLiftGain`, `grid.thermalWindCoupling`, `grid.pressureSteering`, `grid.stormCoolingCPerSec`,
  `grid.stormDowndraftMps`, `grid.stormEvapFraction`, `grid.stormFeedbackRadiusFactor`.
- `boundary.*` — every `BoundaryLayerConfig` field listed in §5.4, e.g. `boundary.pblMinMeters`,
  `boundary.pblMaxMeters`, `boundary.minInitiationFactor`, `boundary.cinScaleJPerKg`, `boundary.heatingCPerHour`,
  `boundary.coolingCPerHour`, `boundary.moistureFluxPerHour`, `boundary.frictionPerHour`, `boundary.mixingPerHour`.
- `surface.*` — every `SurfaceConfig` field listed in §5.5, e.g. `surface.enabled`, `surface.latitudeDegrees`,
  `surface.cloudShadingFraction`, `surface.cloudLongwaveReduction`, `surface.waterHeatCapacityFactor`,
  `surface.snowGainMetersPerSecond`, `surface.snowMeltMetersPerSecond`, `surface.snowAlbedoMax`,
  `surface.evapotranspirationRatePerHour`, `surface.windBreezeGainMpsPerK`.
- `terrain.*` — every `TerrainConfig` field listed in §5.6, e.g. `terrain.enabled`, `terrain.orographicLiftGain`,
  `terrain.rainShadowDryingGain`, `terrain.blockingStrength`, `terrain.terrainSteeringWeight`,
  `terrain.elevationLapseKPerMeter`, `terrain.maxElevationMeters`.
- `microphysics.*` — every `MicrophysicsConfig` field listed in §5.7, e.g. `microphysics.enabled`,
  `microphysics.autoconversionPerSecond`, `microphysics.rimingPerSecond`, `microphysics.graupelFraction`,
  `microphysics.evaporationPerSecond`, `microphysics.evaporationRhThreshold`, `microphysics.freezingLevelC`,
  `microphysics.maxReflectivityDbz`.
- `storm.*` — main `SimulationConfig` controls including `storm.maxStorms`, `storm.autoSpawn`,
  `storm.spawnIntervalSeconds`, `storm.maxStepSeconds`, `storm.motionScale`, `storm.supercellDynamicsEnabled`,
  `storm.kinematicsRefreshSeconds`, `storm.bunkersDeviationMps`, `storm.maxSplitGeneration`, `storm.maxSplitsPerStorm`.
- `tornado.*` — all `weather.tornado` controls: `tornado.tornadoesEnabled`, forcing/dwell/cooldown thresholds,
  SRH/shear/rotation/RFD/moisture gates and lifetime/radius/speed/cap limits.
- `hazard.*`, `warning.*`, `verification.*` — all M6.2f knobs matching the Forge defaults/ranges above:
  `hazard.enabled`, `hazard.maxHazards`, hazard durations/thresholds/factors/caps; `warning.enabled`,
  `warning.maxWarnings`, `warning.issueCooldownSeconds`, `warning.updateCooldownSeconds`,
  `warning.warningDurationSeconds`, confidence/intensity/padding/weights; `verification.enabled`,
  `verification.forecastRecordIntervalSeconds`, max records, tolerances and uncertainty perturbations.
- `synoptic.*`, `conservation.*`, `resolved.*` — M6.3b coupled baroclinic, conservative budget and resolved-convection
  knobs matching the Forge categories in §5.10-§5.12 (e.g. `synoptic.enabled`, `synoptic.thermalWindCoupling`,
  `conservation.enabled`, `conservation.maxNormalizedDensity`, `resolved.enabled`, `resolved.minCapeJPerKg`).
- `regimes.*`, `ocean.*`, `hydrology.*` — M6.3d multi-day climate-regime envelopes/spells, ocean SST/current/heat-
  transport/recycling and surface-hydrology runoff/river/flood/spell knobs matching `weather.regimes`/`weather.ocean`/
  `weather.hydrology` (e.g. `regimes.enabled`, `regimes.ensoPeriodDays`, `ocean.enabled`, `ocean.currentSpeedMps`,
  `hydrology.enabled`, `hydrology.runoffFraction`).
- `ensemble.*`, `assimilation.*`, `calibration.*`, `predictive.*` — M6.3e ensemble members/horizon/spread/covariance,
  assimilation weight/innovation/covariance/interval, self-climatology sample/return-period/reliability and predictive
  warning probability/confidence/cooldown/duration/lead/cap knobs matching `weather.ensemble`/`weather.assimilation`/
  `weather.calibration`/`weather.predictive`.
- `gridsync.*`, `domains.*` — M6.3f full grid-cell sync ROI/caps/sparse/delta and chunk-aware climate-domain caps
  matching `weather.gridsync`/`weather.domains`.
- `weather.*` — `weather.mode`, climate fields (`minTemperatureCelsius`, `maxTemperatureCelsius`,
  `referenceElevationMeters`, `lapseRate`, `diurnalAmplitudeCelsius`, `seasonAmplitudeCelsius`, `daysPerSeason`,
  `seasonHumidityAmplitude`, `southernHemisphere`, `seaLevelPressureHpa`, `temperatureUnit`), `initialMoisture`,
  `moistureFrontGain`, headless source parameters (`sourceNormalizedTemperature`, `sourceRelativeHumidity`,
  `sourceElevationMeters`) and `seedSynoptic`.

Precedence is default → preset → CLI override. Unknown keys, malformed values or out-of-range overrides fail with
exit code `2`; successful runs print `FUZZIWEATHERPLUS_WEATHER_APP_OK <output>` and write `report.txt`,
`weather-report.txt` (shared `WeatherReportFormatter` view), `report.json`, `effective-config.csv`, `timeline.csv`,
`wind-profile.csv` and `tracks.csv` according to `--format`. M6.3b bumps the JSON schema version to
`m6.3b-weather-app-1`: M6.2f `hazards`, `warnings`, `uncertainty`, `verification`, M6.3a `lightning`, and M6.3b
`m63b` summary sections/notes add baroclinic wave/cyclone diagnostics, normalized conservation ledger/closure terms
and resolved-convection candidate/trigger/observer diagnostics; observed lightning risk warnings remain sourced from
active electrification/current footprints. M6.3b adds the `baroclinic` preset (coupled lifecycle + conservative grid
ledger + resolved initiation, 14 files with `--format=all`, adding conditional `baroclinic.csv` and
`conservation.csv`) plus `synoptic.*`, `conservation.*` and `resolved.*` overrides; legacy/M6.3a presets keep their
disabled defaults and file counts. M6.3a `lightning` preset remains (full grid/surface/terrain/microphysics +
hazards/warnings/verification, 15 files with `--format=all`) and `lightning.*` overrides. M6.2e fields (`microphysics` summary, hydrometeor/precipitation/reflectivity/freezing/snow-level/
evaporation/efficiency) remain in grid/microphysics/profile/timeline output. M6.2f presets `hazards` and `verify`
demonstrate observed hazard footprints, warning issue/update/expire, storm-only uncertainty windows and
verification/hindcast metrics. Each M6.2f CSV is conditional on its matching backend: `hazards.csv` with `hazard.enabled`, `warnings.csv` with
`warning.enabled` and `verification.csv` with `verification.enabled`. New `hazards`/`verify` presets enable all three
and write 15 files total with M6.2c grid, M6.2d surface/terrain and M6.2e microphysics; M6.2e-only presets keep 12,
M6.2d 11, M6.2c 10 and legacy/grid-disabled 7 with `disabled (legacy path)`. `report.json`
uses finite numbers only and `null` for unavailable data; paused/offscreen storms and tornados carry
`simulated=false` and never receive invented ETAs or invented warnings. Storm-only uncertainty windows and app
outlooks never forecast future tornado genesis/path/EF/ETA. See
`docs/M6.2f_HAZARD_WARNING_VERIFICATION_CHECKLIST.md` for M6.2f presets/manual steps,
`docs/subsystems/hazards-warnings-verification.md` for backend model details,
`docs/M6.2e_MICROPHYSICS_PRECIPITATION_CHECKLIST.md` for M6.2e microphysics presets and manual steps,
`docs/M6.2d_SURFACE_TERRAIN_RADIATION_CHECKLIST.md` for M6.2d surface/terrain/radiation presets and manual steps,
`docs/M6.2c_ATMOSPHERE_GRID_CHECKLIST.md` for the M6.2c knob provenance/presets/manual steps and
`docs/M6.2b_JETSTREAM_WEATHER_APP_CHECKLIST.md` for the base app CLI/outputs,
`docs/M6.3b_SYNOPTIC_BAROCLINIC_CONSERVATION_CHECKLIST.md` for M6.3b presets/manual steps and
`docs/subsystems/baroclinic-conservation.md` for the coupled dynamics/conservation/resolved-convection model.

M6.3c bumps the JSON schema to `m6.3c-weather-app-1`, adding `m63c` text/JSON summary sections for storm
subtype/anvil/outflow/cold-pool/precipitation-efficiency, grid hail/anvil/outflow fidelity and climatology envelopes/
long-run stats, conditional `fidelity.csv` (with `fidelity.enabled` or `microphysics.fidelityEnabled`) and
`climatology.csv` (with `climatology.enabled`). New overrides: `fidelity.*`, `climatology.*`, plus
`microphysics.fidelityEnabled` and the microphysics fidelity/hail/coupling keys in §5.7. The `climatology` preset
enables fidelity + microphysics fidelity + climatology and writes 14 files with `--format=all`; legacy/smoke and
existing presets keep their file counts when the new switches remain off. Climatology output is a deterministic proxy
envelope, not historical storm-track data, NWP or operational forecast skill. See
`docs/M6.3c_CONVECTIVE_MICROPHYSICS_CLIMATOLOGY_CHECKLIST.md` and
`docs/subsystems/convection-microphysics-climatology.md`.

M6.3d bumps the JSON schema to `m6.3d-weather-app-1`, adding `m63d` text/JSON summary/notes for backend seasons,
multi-day regimes, ocean memory/recycling and land hydrology plus conditional `regimes.csv`/`ocean.csv`/
`hydrology.csv` (when `regimes.enabled`/`ocean.enabled`/`hydrology.enabled`). New `regimes`, `ocean` and `hydrology`
preset/overrides are opt-in; legacy smoke (7 files), climatology (14), baroclinic (14), lightning (15) and other
presets keep their existing file counts and disabled diagnostics when new switches stay off. The `regimes` preset
enables grid/surface/microphysics + regimes + ocean + hydrology and writes 15 files with `--format=all`. Backend
seasons are a pure-time core foundation only (no gameplay/crop/HUD/Serene Seasons effect); regime/ocean/hydrology
outputs are deterministic design proxies without observational data/NWP/operational-skill claims. See
`docs/M6.3d_CLIMATE_REGIMES_OCEAN_LAND_MEMORY_CHECKLIST.md` and
`docs/subsystems/climate-regimes-ocean-hydrology.md`.

M6.3e bumps the JSON schema to `m6.3e-weather-app-1`, adding `m63e` text/JSON summary/notes for bounded ensemble
forecasting, assimilation (synthetic provider default), self-climatology/probabilistic verification and predictive
warnings, plus conditional `ensemble.csv`, `assimilation.csv`, `calibration.csv`, `predictive_warnings.csv`. New
`ensemble.*`, `assimilation.*`, `calibration.*`, `predictive.*` overrides and `ensemble` preset write 15 files with
`--format=all`; legacy smoke (7), climatology (14), baroclinic (14), lightning (15) and other presets preserve counts and
disabled diagnostics. Reports explicitly document bounded proxy limits, synthetic/no real observation/NWP data, no
real-world calibration and no future tornado prediction. See
`docs/M6.3e_FORECAST_VERIFICATION_ASSIMILATION_CHECKLIST.md` and
`docs/subsystems/forecast-verification-assimilation.md`.

M6.3f bumps the JSON schema to `m6.3f-weather-app-1`, adding `m63f` text/JSON summary/notes for grid-sync/domain knobs
and grid persistence scale telemetry plus conditional `world_scale.csv` when `gridsync.enabled` or `domains.enabled`.
Legacy smoke (7), regimes (15), climatology (14), baroclinic (14), lightning (15), ensemble (15) counts preserved when
new switches stay off. See `docs/M6.3f_INTEGRATION_SCALE_GAPS_CHECKLIST.md` and
`docs/subsystems/world-scale-grid-sync.md`.

M6.3g bumps the JSON schema to `m6.3g-weather-app-1` and adds opt-in `--spatial-snapshots` (requires a timeline and
`grid.enabled=true`; writes `spatial_timeline.csv` with 5x5 end-of-slot spatial rows plus optional text/JSON sections).
Legacy/default runs without the flag preserve existing report fields and file counts. It also adds deterministic seed/
fuzz/conservation/multi-day/all-systems test coverage and fixes unbounded `Front` lifetime NBT persistence (finite `0`
sentinel, legacy positive infinity accepted). No new Forge knobs. See `docs/M6.3g_TESTING_GAPS_CHECKLIST.md`.

M6.3h is a manual-validation follow-up: HUD warning lines are concise/right-half/ellipsis-fitted with friendly type labels,
`/fw verification` pending records render `resolved=n/a`, and `/fw weather spawn TORNADO MATURE|STRONG` adds an explicit
strong mature debug tornado for manual funnel/fidelity/hazard testing (plain `TORNADO` remains the nascent debug spawn).
No new Forge knobs or WeatherApp schema changes. See `docs/M6.3h_MANUAL_VALIDATION_FIXES_CHECKLIST.md`.

M6.3 does not change the headless app schema, presets, CSV counts or overrides. Its Minecraft integration surface
uses the same `weather.hazards`/`weather.warnings`/`weather.verification` knobs and existing siren/awareness settings;
see `docs/subsystems/minecraft-integration.md`, `docs/M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md` and
`docs/BETA_TESTING.md` for server/client/siren/persistence checks.


### 5.22 Grid-cell sync knobs (`weather.gridsync`)

M6.3f adds bounded versioned ROI/throttled FULL/SPARSE/DELTA full grid-cell client sync. Enabled by default since
in-game profile validation (opt-out; explicit `false` preserves legacy summary-only sync). See
`docs/subsystems/world-scale-grid-sync.md`.

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Grid Sync` | `true` | boolean | Enables bounded grid-cell client sync (opt-out since M6.3f validation; restart required). |
| `Interval Ticks` | `20` | 10..1200 | Sync throttle interval ticks. |
| `Range Blocks` | `512` | 64..8192 | ROI range from observer blocks. |
| `Max Columns` | `256` | 1..1024 | Hard cell/column cap per payload. |
| `Max Payload Bytes` | `32768` | 1024..65536 | Payload byte budget cap. |
| `Sparse Enabled` / `Delta Enabled` | `true` | boolean | Enable sparse initial/full and delta updates. |

### 5.23 Chunk-aware climate domain knobs (`weather.domains`)

M6.3f adds bounded multi-dimension/chunk-aware climate domains with lazy regions, blending, analytic edge fallback
and chunk/border/budget guards; enabled by default since validation (opt-out; explicit `false` preserves legacy local
fixed-grid behavior).

| Forge key | Default | Range | What it does |
|---|---:|---|---|
| `Enable Climate Domains` | `true` | boolean | Enables chunk-aware multi-dimension domains (opt-out since M6.3f validation; restart required). |
| `Max Domains` / `Max Active Regions` | `8 / 16` | 1..64 / 1..128 | Bounded lazy domain/active-region caps. |
| `Blend Distance Meters` | `256` | 0..4096 | Bounded blending distance outside region radii. |
| `Max Chunk Samples Per Step` | `64` | 1..1024 | Bounded chunk-aware sampling budget per step. |
