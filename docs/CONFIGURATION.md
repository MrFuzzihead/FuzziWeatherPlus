# FuzziWeatherPlus configuration and tuning guide

This is the human-readable catalogue of every weather knob. It exists so a future pack author or developer can answer
"which number do I turn?" without reading the simulation classes.

There are currently **two layers of configuration**:

1. **Forge config** in `Config.java` — real user-facing settings written to `config/fuzziweatherplus.cfg`. This now
   includes the simulation categories (`weather.frequency`, `weather.lifecycle`, `weather.size`,
   `weather.moisture`, `weather.movement`, `weather.merging`, `weather.interest`, `weather.severe`,
   `weather.visuals`, `weather.awareness`, and `weather.profile.single_cell`).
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

---

## 1. Live Forge config knobs

These are in the `weather` / `debug` categories today, including the nested `weather.frequency`, `weather.lifecycle`, `weather.size`, `weather.moisture`, `weather.movement`, `weather.merging`, `weather.interest`, `weather.severe`, `weather.visuals`, `weather.awareness` and `weather.profile.single_cell` sections.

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
falls back to `SINGLE_CELL`. Rotation, hook echoes and mesocyclone visuals remain pending.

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
