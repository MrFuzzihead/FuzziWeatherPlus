# FuzziWeatherPlus configuration and tuning guide

This is the human-readable catalogue of every weather knob. It exists so a future pack author or developer can answer
"which number do I turn?" without reading the simulation classes.

There are currently **two different kinds of configuration**, and they are not the same thing:

1. **Forge config** in `Config.java` — real user-facing settings written to `config/fuzziweatherplus.cfg`.
2. **Prototype simulation config** in `SimulationConfig.java` — code-only builder values used by the headless lab and
   tests. Most of the weather simulation is **not exposed in Forge config yet**.

Do not assume a number in this guide is already editable in a pack. The tables mark which ones are live.

Source files:

- `src/main/java/com/mrfuzzihead/fuzziweatherplus/Config.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/sim/SimulationConfig.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/sim/StormProfile.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/sim/Storm.java`
- `src/main/java/com/mrfuzzihead/fuzziweatherplus/weather/sim/WeatherField.java`

---

## 1. Live Forge config knobs

These are in the `weather` / `debug` categories today.

| Config name | Default | What it actually does | Safe range / notes |
|---|---:|---|---|
| `Enable Localized Weather` | `true` | Master switch. `false` leaves vanilla weather in charge. | Boolean; restart required. |
| `Weather Ownership` | `OUR_SYSTEM` | `OUR_SYSTEM` runs our weather; `DEFER` and `VANILLA` disable the localized simulation and leave other systems alone. | `OUR_SYSTEM`, `DEFER`, `VANILLA`; restart required. |
| `Global Rain Projection` | `ANY_ACTIVE_NEAR_PLAYER` | Compatibility fallback for mods that read the global rain flag without a position. `ANY_ACTIVE_SYSTEM` keeps the global flag on while any system exists. | `ANY_ACTIVE_NEAR_PLAYER`, `ANY_ACTIVE_SYSTEM`. |
| `Weather Writer Mode` | `BRIDGE` | How `WorldInfo` rain/thunder writes are handled. `BRIDGE` turns them into local/global weather; `IGNORE` cancels them. | `BRIDGE`, `IGNORE`. |
| `Clear Storms on Sleep` | `false` | If true, active storms fade when all players sleep. If false, sleep only advances time. | Boolean. |
| `Writer Radius` | `64` | Radius of local weather created by a positioned writer such as a weather totem. | 8–1024 blocks. |
| `Writer Duration` | `6000` | Default duration in ticks for a writer that does not provide its own rain/thunder time. Also the default `/weather clear` suppression window when no duration is given. | 20–24,000 ticks. |
| `Global Writer Radius` | `8192` | Radius used for an unpositioned writer such as `/weather`; intentionally large so the projection covers the loaded area. | 512–30,000 blocks. |
| `Debug Logging` | `false` | Logs bridge/projection/compatibility decisions. | Boolean; diagnostic only. |

### What is *not* exposed yet

The following simulation knobs are currently only available through `SimulationConfig.builder()` in code. They are
used by tests and `weatherLab`, not by the production server runtime. This is a known gap before the Minecraft
wiring slice.

---

## 2. Quick tuning recipes

These are for the prototype / future config mapping. They show which numbers create which behaviour.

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

Code-only, `SimulationConfig.Builder`:

| Knob | Default | Units | What it does | Practical range |
|---|---:|---|---|---|
| `autoSpawn` | `true` | boolean | Enables automatic formation. Turn off for scripted/test scenarios. | — |
| `maxStorms` | `8` | count | Hard cap on active storms per simulation/dimension. | 1–16 prototype; server load decides. |
| `spawnIntervalSeconds` | `300` | simulated seconds | Time between automatic spawn attempts. At 1:1 this is 5 real minutes (6 in-game hours); lower means more storms. | 60–1200. |
| `initialSpawnDelaySeconds` | `0` | simulated seconds | Quiet period before the first spawn attempt. | 0–3600. |
| `spawnRadiusBlocks` | `2048` | blocks | Horizontal spawn search radius around the selected observer (or origin in the headless lab). | 256–8192. |
| `spawnSeparationFactor` | `0.8` | multiplier | Additional clearance beyond merge contact when choosing a spawn point. Higher = fewer close spawns. | 0–4. |
| `simulationRadiusBlocks` | `2048` | blocks | Storms within this distance of any observer tick; outside they pause. | 256–8192. |
| `despawnRadiusBlocks` | `4096` | blocks | Offscreen storms beyond this distance become eligible for removal. | ≥ simulation radius. |
| `offscreenDespawnSeconds` | `3600` | simulated seconds | Time an eligible offscreen storm is retained before removal. | 0–24,000. |

### Formation caveat

Prototype 1 has **one storm mode** (ordinary single cell). There is no CAPE/shear/mode selection yet. The spawner uses
a seeded cadence around an observer; it is not yet an environmental opportunity model.

---

## 4. Simulation knobs: lifecycle and movement

| Knob | Default | Units | What it does | Practical range |
|---|---:|---|---|---|
| `secondsPerTick` | `0.05` | simulated seconds per game tick | Converts game ticks to simulated weather time. `0.05` = 1:1 real time. `0.1` = 2× compression. | 0.05–1.0; above 1 is very fast. |
| `maxStepSeconds` | `0.05` | seconds | Internal integration step. Keep at one game tick for fixed-step invariance. | 0.01–1.0. |
| `motionScale` | `0.15` | blocks per simulated second per m/s | Converts environment wind (m/s) into storm drift. 10 m/s → 1.5 blocks/s. | 0.01–1.0. |
| `maxMotionBlocksPerSecond` | `3.0` | blocks/s | Hard cap on storm drift; prevents storms outrunning players. | 0.5–10. |
| `coreFraction` | `0.55` | fraction of radius | Inner fraction with full intensity; outside it a smoothstep fades to zero at the radius. | 0.05–0.95. |
| `moistureRelaxationSeconds` | `600` | simulated seconds | Time scale for moisture source/sink changes. Larger = slower wetting/drying. | 60–3600. |
| `moistureConsumptionFactor` | `0.8` | multiplier | How strongly storm intensity consumes moisture. Higher = faster drying/weakening. | 0–10. |
| `mergeContactFraction` | `0.5` | multiplier | Merge when centre distance < fraction × (r₁ + r₂). Higher = more merging. | 0.05–1.0. |

### Time-scale warning

`secondsPerTick` is **not** the real-time length of a storm. A 20–30 minute storm is stored in real-world seconds in
`StormProfile`; `secondsPerTick` decides how many simulated seconds one game tick advances. At `0.05` a 25-minute
storm lasts 25 real minutes. At `0.1` it lasts 12.5 real minutes.

---

## 5. Storm profile knobs

`StormProfile.SINGLE_CELL` is currently a static profile, not a Forge config entry. A pack would eventually edit a
profile or a JSON/preset that produces it.

| Knob | Default | Units | What it does |
|---|---:|---|---|
| `minLifetimeSeconds` | `1200` | seconds | Lower bound of the random storm lifetime (20 min). |
| `maxLifetimeSeconds` | `1800` | seconds | Upper bound (30 min). |
| `formingEndFraction` | `0.20` | fraction of lifetime | Forming stage ends here; intensity ramps up before this. |
| `matureEndFraction` | `0.75` | fraction of lifetime | Mature stage ends here; dissipating stage follows. |
| `minRadiusMeters` | `400` | blocks/meters | Lower bound of the random target radius. |
| `maxRadiusMeters` | `800` | blocks/meters | Upper bound. |
| `minPeakIntensity` | `0.45` | normalized 0–1 | Lower bound of the random peak intensity. |
| `maxPeakIntensity` | `0.80` | normalized 0–1 | Upper bound. |

Per-storm random values are drawn deterministically from the world seed + storm id:

- lifetime uniform in `[minLifetime, maxLifetime]`;
- target radius uniform in `[minRadius, maxRadius]`;
- peak intensity uniform in `[minPeak, maxPeak]`;
- initial moisture uniform in `[0.55, 0.95]`;
- a phase offset for the mature radius/intensity pulses.

### Profile caveats

- The radius and intensity ranges are DESIGN values, not observations.
- Supercells are deliberately not implemented in prototype 1; the 1–4 hour envelope is recorded for the later
  environment/mode prototype.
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

---

## 7. Planned modular config schema

When the server runtime is wired, expose the prototype knobs in coherent Forge categories rather than one flat list:

```text
weather
  general          enable, ownership, projection, writer mode, sleep
  frequency        maxStorms, spawnInterval, initialDelay, spawnRadius, separation
  lifecycle        secondsPerTick, lifetime min/max, forming/mature fractions
  size             radius min/max, peak intensity min/max
  moisture         relaxation, consumption factor
  movement         motionScale, max speed
  merging          contact fraction, strength boost, outcome policy
  interest         simulation radius, despawn radius, offscreen timeout
  profiles         single-cell / future multicell / future supercell
  compatibility    writer radius/duration/global radius
debug
  logging, diagnostics, weather lab, seed controls
```

The intended rule is: **one physical concept per category, with a default and a "why" comment**. A pack author should
not have to know that `secondsPerTick` and `maxStepSeconds` are different things without reading code.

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
