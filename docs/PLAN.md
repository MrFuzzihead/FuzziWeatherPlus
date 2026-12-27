# FuzziWeatherPlus — Analysis & Design Plan

> **Status:** living document, first pass. This is the shared brain for the project: what the four reference mods
> actually do, what we want to keep, and the architecture we intend to build.
>
> **Scope of this document:** analysis, architecture, feature design, compatibility strategy, roadmap, and open
> decisions. It deliberately contains no generated code. Implementation notes should be added per subsystem as they
> land (either below or in `docs/subsystems/`).

## Executive summary

**What we are building:** one mod that connects seasons → climate → localized weather → wind → presentation and
  gameplay, instead of four separate systems that each own a slice.

**The five decisions that matter most:**

1. **Server-authoritative simulation, client-derived detail.** The server owns seasons, weather systems, and wind
   climate; the client reconstructs local turbulence and renders. No client-side state authority (D9, D10).
2. **A truthful vanilla bridge.** Global `isRaining`/`rainingStrength` reflect weather near players; positional
   queries (`canLightningStrikeAt`, the `WorldServer.updateBlocks` weather loop, snow/ice checks) are patched to the
   local field. Never force `isRaining=false` while a player is being rained on (D1).
3. **One global season clock + per-dimension climate policy.** No per-dimension clock drift, no dual calendars if
   SereneSeasons is installed (D2, D17).
4. **A three-level weather model.** Climate grid → moving weather systems with analytic influence → on-demand column
   samples. Smooth edges, cheap server state, testable (D3).
5. **Wind is shared, not cosmetic.** The FuzziTweaks climate + gust + curl model becomes a service used by particles,
   precipitation, clouds, and a gameplay API (D8).

**The default experience:** `IMMERSIVE` — visible seasons, local storms worth sheltering from, wind you can see, a
forecast you can check, and no block grief / crop death / unavoidable damage. `MILD` and `CHALLENGING` presets exist.

**Biggest risks:** the vanilla global-rain contract, hot-path biome temperature hooks, mixin conflicts with renderer
mods, and scope creep into a full Dynamic Surroundings replacement. The mitigation for each is in §13.

**Immediate next actions:**

1. Resolve Q1–Q12 (or accept the recommendations).
2. M0 leftovers: add `core/math`; the config schema, API skeleton, mixins/UniMixins, test harness, and debug probe are in place.
3. M1: implement the season clock, climate profiles, sync, and `/fw status` before touching weather rendering.
4. M3/M3.5 are implemented in the execution track; see the current roadmap in §11.
5. M4 starts with weather awareness/observability, then organized-convection mechanics.

---

## Table of contents

1. [How to use this document](#1-how-to-use-this-document)
2. [Vision, pillars, and non-goals](#2-vision-pillars-and-non-goals)
3. [Current repository state](#3-current-repository-state)
4. [Cleanroom and licensing posture](#4-cleanroom-and-licensing-posture)
5. [Reference dossiers](#5-reference-dossiers)
   - [5.1 DynamicSurroundings-Legacy](#51-dynamic-surroundings-legacy)
   - [5.2 Weather-Legacy (Weather2 lineage)](#52-weather-legacy-weather2-lineage)
   - [5.3 FuzziTweaks (wind subsystem)](#53-fuzzitweaks-wind-subsystem)
   - [5.4 SereneSeasons](#54-serene-seasons)
6. [Cross-mod synthesis](#6-cross-mod-synthesis)
7. [The hard problems](#7-the-hard-problems)
8. [Target architecture](#8-target-architecture)
9. [Feature design](#9-feature-design)
   - [9.1 Seasons](#91-seasons)
   - [9.2 Localized weather](#92-localized-weather)
   - [9.3 Wind](#93-wind)
   - [9.4 Atmosphere, sound, and presentation](#94-atmosphere-sound-and-presentation)
   - [9.5 Gameplay and "not obnoxious" rules](#95-gameplay-and-not-obnoxious-rules)
   - [9.6 Data, config, and discovery](#96-data-config-and-discovery)
10. [Compatibility plan](#10-compatibility-plan)
11. [Roadmap and milestones](#11-roadmap-and-milestones)
12. [Test and performance plan](#12-test-and-performance-plan)
13. [Risks and open questions](#13-risks-and-open-questions)
14. [Appendix A — reference file map](#appendix-a--reference-file-map)
15. [Appendix B — capability matrix](#appendix-b--capability-matrix)
16. [Appendix C — decision register](#appendix-c--decision-register)

---

## 1. How to use this document

The document distinguishes three kinds of content:

- **Analysis** — what a reference mod does, with file pointers. Facts only; no commitment to copy.
- **Decisions (D#)** — things we have chosen for FuzziWeatherPlus. These are the source of truth for implementation.
  They live in [Appendix C](#appendix-c--decision-register) and are referenced from the relevant sections.
- **Open questions (Q#)** — things that need an answer before or during implementation.

Verdict tags used in the dossiers:

| Tag | Meaning |
|---|---|
| **KEEP** | The idea or contract is good and should exist in FuzziWeatherPlus. |
| **ADAPT** | The idea is good but the implementation is wrong for us; rebuild it differently. |
| **REJECT** | The approach has a cost we do not want to pay. |

Reference paths use these prefixes:

- `DS:` → `../DynamicSurroundings-Legacy/src/main/java/com/mrfuzzihead/dynamicsurroundings`
- `WX:` → `../Weather-Legacy/src/main/java/com/mrfuzzihead/weather`
- `FT:` → `../FuzziTweaks/src/main/java/com/mrfuzzihead/fuzzitweaks`
- `SS:` → `migrate/SereneSeasons/main/java/sereneseasons`

Minecraft/Forge version is 1.7.10, Forge 10.13.4.1614, GTNH buildscript. The mod should be Java 8 bytecode
(`enableModernJavaSyntax = jabel`) and run on both sides. Mixins/UniMixins are available and will be needed.

> The `migrate/` directory is git-ignored and is a **local reference only**. Paths in this document that point into
> `migrate/` (the SereneSeasons source) will not exist in a fresh clone; that is intentional, both for licensing and
> for keeping the repository free of third-party source.

### 1.1 Analysis coverage and confidence

This first pass is an **architecture-level survey**, not a line-by-line audit. It was built to answer "what are the
contracts, failure modes, and reusable ideas?" — not to certify every code path. The table below is deliberately
blunt about what was actually read.

| Reference | Read in full / near-full | Sampled or excerpted | Not read (yet) | Confidence |
|---|---|---|---|---|
| **DS-Legacy** | `FogResult`, `FogEffectHandler`, `WeatherBackend`, `Weather`, `StormRenderer`, `WeatherColumnCache`, `WorldHandler`, `AngelicaWeatherProvider(+Factory)`, weather/biome fog calculators | `docs/CODEBASE-ANALYSIS.md` (first 50 KB), `ModOptions`, `EnvironStateHandler`, `DimensionEffectData`, `StormSplashRenderer` (first 100 lines) | Sound manager, footsteps engine, aurora, block effects, config GUI, full `BiomeRegistry`/`DimensionRegistry`, every mixin | **High** for weather/fog/ownership; **low** for sound/footsteps/aurora |
| **Weather-Legacy** | `WindManager`, `WeatherTypes`, `WeatherManagerBase`, `StormObject` (state, tick, progression, weather events), `WeatherManagerServer` (first half), `WeatherManagerClient`, `SceneEnhancer` weather section, `EventHandlerFML` | `ConfigMisc` (grep), `TornadoHelper` (method map + skim), snow accumulation tail | Full `TornadoHelper` body, `EntityMovingBlock`, volcano, packet classes, `RenderCubeCloud`/lightning, full `StormObject` tail, all config | **Medium-high** for weather core/sync; **low** for tornado/volcano detail |
| **FuzziTweaks** | All `common/util/wind/*`, `client/wind/WindRuntime`, `EffectRendererMixin`, wind config block, `CommandWind` | Rest of FuzziTweaks is unrelated to this mod | — | **High** for the wind subsystem |
| **SereneSeasons** | `SeasonTime`, `Season`, `SeasonSavedData`, `SeasonHandler`, `RandomUpdateHandler`, `SeasonASMHelper`, `BiomeMixin`, `WeatherTransformer`, `BiomeConfig`, `SeasonsConfig`, `ModFertility` (partial), `SeasonalCropGrowthHandler`, `SeasonColourUtil`, `ColorTransformer`, `PlantGrowthTransformer` (first 180 lines) | `ModBlocks`/`ModItems`, `BlockSeasonSensor`, `SeasonHelper`/`ISeasonState`, `SeasonSleepHandler` | `ASMHelper` (897 lines), `FertilityConfig` (full), commands/network, `ItemSeasonClock`, `WorldMixin`/`BlockMixin`, AppleCore API, all crop hook methods | **High** for season/crop core; **medium** for ASM/network |

**Claims to re-verify before coding** (these are the places where the plan is design-valid but implementation detail
is not yet pinned down):

1. Exact 1.7.10 target methods and SRG names for the truth bridge: `WorldServer.updateBlocks`, `World.canSnowAtBody`,
   `World.canBlockFreezeBody`, `World.canLightningStrikeAt`, `BiomeGenBase.getEnableSnow`,
   `BiomeGenBase.canSpawnLightningBolt`.
2. Whether `BiomeGenBase.getFloatTemperature` being `final` forces a caller-side patch in practice, and whether any
   hot caller can be intercepted without touching world generation (see §9.1.3).
3. The actual GTNH mod set for the compatibility matrix: which mods check `isRaining()` without a position, and
   which use `canLightningStrikeAt` (the latter are the ones our bridge fixes cleanly).
4. SereneSeasons' crop ASM fallback class list and AppleCore event semantics (we will not copy it, but we need to
   know what behavior packs expect).
5. Weather-Legacy's tornado/block-grab implementation if we ever consider destructive weather; the plan
   deliberately does not depend on it. Client sync is now understood (command-enveloped NBT).
6. DS's sound/footstep/aurora internals — out of 1.0 scope, so not audited. Do not cite them as if they were read.

If a claim in this document matters for a decision, it should be upgraded from "sampled" to "read in full" before
implementation. The dossiers are a map, not a proof.

---

## 2. Vision, pillars, and non-goals

### 2.1 One sentence

> **FuzziWeatherPlus makes the world feel like it has a climate: seasons that slowly change the rules, local weather
> that is worth watching and sheltering from, and wind that visibly moves the world — all without breaking the
> expectations of vanilla and modded machines.**

### 2.2 Design pillars

1. **Plausible, not punitive.**
   Weather is atmosphere and opportunity first, hazard second. A player should be able to ignore most of it and still
   play; a player who engages with it should get better information, better preparation, and better stories. Defaults
   never destroy builds, never wipe crops, and never make a base uninhabitable.

2. **Compatible by construction.**
   Vanilla state must stay truthful enough for other mods. Weather rendering and ownership is negotiable, never a
   fight. Every feature has a documented contract and an off switch.

3. **Deterministic and cheap.**
   The server simulates a small amount of state; the client derives the rest. All procedural fields are seeded and
   reproducible. Fixed tick budgets, no per-frame biome scans, no unbounded entity/particle growth.

4. **One coherent model.**
   Seasons drive climate → climate drives weather → weather drives wind → wind drives particles, precipitation, and
   presentation. No subsystem gets to invent its own weather state.

5. **Data over code.**
   Biomes, crops, weather types, colours, sounds, and dimension policies are data (JSON + config) with sensible
   defaults, not hardcoded switch statements.

6. **Sharp seams.**
   A small public API and a clean server/client boundary. Pack authors extend rather than fork; other mods can query
   conditions without depending on rendering code.

### 2.3 Non-goals for 1.0

- **Block-griefing tornadoes by default.** Destructive weather can exist behind a config flag, but it is not the
  baseline experience.
- **Changing day length or solar output per season.** GTNH machines and solar power assume a fixed day; seasonal
  daylight is an obvious "realism" feature that is not worth the compatibility pain.
- **A full volumetric cloud renderer.** We will do wind-driven clouds/precipitation and leave shader-grade volumetrics
  to renderer mods. A lightweight cloud layer is in scope; rewriting the sky is not.
- **Replacing the whole Dynamic Surroundings feature set.** Biome soundscapes, footsteps, aurora, and block-effect
  jets are excellent but separate. We selectively implement atmosphere pieces that serve weather/seasons.
- **Client-only weather authority.** The server owns simulation. A client-only install may get ambient wind and
  visuals, but never decides that it is raining on the server.
- **Copying SereneSeasons code.** See §4.

---

## 3. Current repository state

FuzziWeatherPlus is no longer the example-mod skeleton. The M1/M2/M3 execution track is implemented on the M3
integration branch; the M3.5 readability placeholder is merged into it and the branch is awaiting PR/CI to `main`.

| Item | State |
|---|---|
| Mod id | `fuzziweatherplus` |
| Mod name | `FuzziWeatherPlus` |
| Root package | `com.mrfuzzihead.fuzziweatherplus` |
| Java | Jabel syntax, Java 8 bytecode |
| Mixins | enabled; early positional-truth and client presentation seams |
| Simulation | deterministic `AtmosphericRuntime` with air masses, fronts, pressure, moisture, layered wind, cold pools, storms and snapshots |
| Server adapter | one `ServerWeatherRuntime` per dimension, persistence and bounded truth projection |
| Client | storm/atmosphere/lightning sync, local rain/snow, fronts, gust fronts, fog, hail, wind particles, placeholder cloud bodies and shafts |
| Gameplay safety | no block grief, crop death or unavoidable damage by default; lightning/hail presentation is non-destructive |
| API | public `WeatherAPI` positional query surface |
| Testing | JUnit 4 + Mockito 4 + JaCoCo; non-shipped `gameTest` server/client/client-world suites |
| Visual validation | M3.5 manual visual/audio pass explicitly deferred; box clouds are temporary art |

### Current milestone state

- **M1** localized-weather beta is merged and tagged `0.0.1`.
- **M2** coherent pure-core atmosphere is merged to `main` (PR #2).
- **M3** atmosphere sync, storm modes, severe weather and client presentation are implemented on
  `feature-M3-atmosphere-you-can-see`.
- **M3.5** weather readability is merged into that branch as `6b95dbc`. It is experimental and has no final visual
  claim.
- **M4** is planned as two sub-milestones: weather awareness/observability, then organized convection. See
  [`docs/M4_WEATHER_AWARENESS_AND_ORGANIZED_CONVECTION.md`](M4_WEATHER_AWARENESS_AND_ORGANIZED_CONVECTION.md).

### Test harness

| Command | What it does |
|---|---|
| `./gradlew test` | Unit tests on a Java 8 launcher. |
| `./gradlew check` | Unit tests, Spotless/Checkstyle, JaCoCo floor and game-test compilation. |
| `./gradlew weatherReport` | Deterministic M4/M6 headless weather reports without booting Minecraft. |
| `./gradlew weatherApp` | Minecraft-free weather app/dashboard smoke scenario and artifacts. |
| `./gradlew gameTestServer` | Dedicated-server in-game assertions and truth/context checks. |
| `./gradlew gameTestClient` | Main-menu client startup and proxy assertions. |
| `./gradlew gameTestClientWorld` | Integrated client-world sync/render dry run. Run sequentially, not in parallel with another game test. |
| `./gradlew runServer -PsmokeTest` | Production server boot and smoke marker. |
| `./gradlew runClient -PsmokeTest` | Production client boot and smoke marker. |

The `src/gameTest` source set is never shipped. Current suites include the atmospheric runtime, storm lifecycle,
merging, outflow, severe-weather sync, client mirror, server adapter, truth bridge and M3.5 cloud/shaft geometry.
Test coverage and the current milestone gates are recorded in `docs/M1_RELEASE_CHECKLIST.md`,
`docs/M2_PURE_CORE_CHECKLIST.md` and `docs/M3_ATMOSPHERE_YOU_CAN_SEE.md`.

---
---

## 4. Cleanroom and licensing posture

The project is **pseudo-cleanroom**: we study behavior, interfaces, data flow, and failure modes, then write our own
implementation that fits our architecture. We do not file-for-file port code, and we do not copy comments or assets
from reference mods unless the license clearly allows it and attribution is recorded.

| Reference | License | What it means for us |
|---|---|---|
| DynamicSurroundings-Legacy | MIT (OreCruncher / MrFuzzihead fork) | Reuse is legally possible with attribution, but we still prefer reimplementation for coherence. |
| Weather-Legacy | `LICENSE-template` is an unfilled MIT template. The code is a Weather2/CoroUtil lineage port. | Do **not** assume MIT applies until the upstream obligations are clarified. Treat as reference-only; reimplement. |
| FuzziTweaks | MIT (Duncan Campbell) | The wind math is a clean, well-documented reference. We may reimplement it in a shared core; attribution is easy. |
| SereneSeasons | **CC BY-NC-ND 4.0** (Biomes O' Plenty Team) | **No copying, no adaptation, no derivative code.** Use it only to understand behavior and API shape. Rebuild the season model, crop data, and colour tables independently. The reference source is git-ignored for good reason. |

Practical rules:

1. **Behavioral notes, not code snippets.** When a dossier says "the water-budget idea", that means the concept, not
   the constants or implementation.
2. **Keep provenance.** Any subsystem that was materially informed by a reference gets a short "informed by" note in
   its package docs or in this file.
3. **Assets and data.** Seasonal colour tables, crop lists, and sound registries must be authored for this project or
   sourced from permissively licensed/public data. Do not copy SereneSeasons' enum colour values or crop JSON.
4. **API compatibility is not code copying.** Matching a method name or event shape so pack authors can migrate is
   fine; keep the implementation original.
5. **If in doubt, reimplement from first principles.** The target architecture is different enough that a port would
   be more work than a clean design anyway.

---

## 5. Reference dossiers

### 5.1 Dynamic Surroundings Legacy

#### What it is

A client-side atmosphere mod: biome soundscapes, footsteps, weather visuals, fog, auroras, block effects, and a HUD.
The 1.7.10 fork has been heavily hardened for GTNH, with explicit compatibility for Angelica, NotFine, and Iris.

#### Architecture worth knowing

- **Single per-tick environment snapshot.**
  `DS:client/EnvironStateHandler.java` builds an immutable `EnvironmentSnapshot` once per client tick, and every
  consumer (fog, weather, sound, block effects, footsteps) reads from it. This removed a static mutable god-object and
  made the consumers testable.
- **Weather ownership matrix.**
  `DS:client/weather/WeatherBackend.java` resolves a single owner per frame:
  `EXTERNAL_PROVIDER`, `ANGELICA_INSTANCED`, `EXTERNAL_WEATHER_MOD`, `DYNAMIC_SURROUNDINGS`, or `VANILLA`. The DS
  mixin only cancels `renderRainSnow` when DS is the owner. This is the cleanest answer to "two mods both cancel
  vanilla rain".
- **Per-column weather cache.**
  `DS:client/weather/WeatherColumnCache.java` caches biome, precipitation height, temperature, dust flag, and light
  per column, invalidated on dimension change or a 20-tick bucket. `StormRenderer` uses 441 columns per frame without
  re-querying the world.
- **Weather intensity state machine.**
  `DS:client/weather/Weather.java` maps a `0..1` intensity to `NONE/CALM/LIGHT/NORMAL/HEAVY`, swaps rain/snow/dust
  textures, and exposes a single `getIntensityLevel()` for renderers and sound.
- **Relative fog composition.**
  `DS:client/fog/FogResult.java` is explicitly a **relative scale** pair (`startScale`, `endScale`), not an absolute
  distance. `FogEffectHandler` multiplies those scales against the fog range already produced by vanilla/NotFine
  (and optionally reads `GL_FOG_START`/`GL_FOG_END` when `respectExternalFog` is on). That is how DS layers weather
  fog, biome fog, morning fog, and haze without stomping NotFine or the dimension's own fog.
  `DS:compat/notfine/NotFineBridge.java` owns the effective downfall distance and near-fog percentage.
- **Server-side per-dimension rain intensity.**
  `DS:server/WorldHandler.java` replaces `World.updateWeatherBody` with a per-dimension `DimensionEffectData` that
  ramps `rainingStrength` toward a configured intensity, and `DS:data/DimensionEffectDataFile.java` persists it. This
  is a small, comprehensible alternative to letting vanilla dictate a single global rain value.
- **Data-driven registries.**
  `DS:data/BiomeRegistry.java`, `DS:data/BlockRegistry.java`, `DS:data/DimensionRegistry.java` load JSON, resolve
  aliases, weighted picks, and per-dimension flags. The config GUI is generated from annotated fields
  (`DS:ModOptions.java`, `DS:util/ConfigProcessor.java`).
- **Diagnostics and tests.**
  The `docs/CODEBASE-ANALYSIS.md` is an extensive register of bugs, performance work, and compatibility contracts.
  The codebase has unit tests, game tests, and a client smoke harness (rain/fog ownership, GL errors, 200+ frames).
  This is a model for how to keep a complex client mod honest.

#### Good ideas to keep

| Tag | Idea | Why |
|---|---|---|
| **KEEP** | `WeatherBackend` owner resolution | Prevents renderer wars; gives users and pack authors a clear answer. |
| **KEEP** | `EnvironmentSnapshot` per tick | One source of truth for client consumers; cheap and testable. |
| **KEEP** | Column cache with 20-tick buckets | 441 columns × 1 biome lookup is the difference between smooth and stuttering. |
| **KEEP** | Relative/scale fog results | Fog must compose, not overwrite. |
| **KEEP** | Per-dimension rain intensity data | Vanilla's single radius is not enough; a small persisted state is. |
| **KEEP** | Config schema + diagnostics + tests | The reference repo proves this is not optional at this scale. |
| **ADAPT** | Storm renderer | Reuse the column-quad approach and splash particles, but drive it from a real weather field and wind slant. |
| **ADAPT** | Weather intensity enum | Keep the smoothed `0..1` contract; drop the client-as-authority part. |
| **ADAPT** | Biome/block/dimension JSON registries | Keep the data model; simplify the number of files and aliasing rules. |
| **REJECT** | Client-side weather state as the only truth | DS is intentionally client-only; FuzziWeatherPlus needs a server-authoritative sim for gameplay and sync. |
| **REJECT** | Per-frame world lookups | The reference already fixed most of these; do not reintroduce them. |
| **REJECT** | Silent provider conflicts | Every owner decision should be visible in `/fw status` and logs. |

#### Limitations relevant to us

- No seasons and no climate model; rain intensity is independent of biome/time.
- No wind; particles are static apart from vanilla motion.
- Weather is a client-side visual layer, not a gameplay simulation. Server installs see nothing.
- The fog/sound/aurora scope is huge. We should not try to match all of it in 1.0.

---

### 5.2 Weather-Legacy (Weather2 lineage)

#### What it is

A server-authoritative weather simulation: cloud layers and storm objects, tornadoes/waterspouts, hail, snow
accumulation, lightning, wind, volcanoes, fog residue, and a client scene enhancer. It is the closest reference for
"localized weather with real gameplay consequences".

#### Architecture worth knowing

- **Storm objects with a lifecycle.**
  `WX:weathersystem/storm/StormObject.java` (≈2,670 lines) carries position, ground position, motion, size, water
  budget (`levelWater`), temperature, intensity stage (`STATE_NORMAL`…`STATE_STAGE7`), precipitation flag, tornado
  configuration, snow accumulation, client particle lists, and sync NBT. Stage progression is probabilistic and
  Fujita-calibrated (`TORNADO_STAGE_PROGRESSION_ODDS`), with separate land/water types.
- **Storm moisture budget.**
  `tickProgression()` builds water from oceans/humid biomes or at random, spends it while precipitating, and starts
  rain when `levelWater >= levelWaterStartRaining`. Temperature is advected toward the biome temperature; the sign
  decides rain vs snow. Storms can collide/merge when warm and cold fronts meet.
- **Manager layers.**
  `WX:weathersystem/WeatherManagerBase.java` owns storms, volcanoes, wind, fog residue, and save/load.
  `WeatherManagerServer` adds vanilla rain checks, sync rates per severity, sim-box culling, and spawn logic.
  `WeatherManagerClient` receives storm NBT.
- **Client sync is command-enveloped NBT.**
  `WeatherManagerClient.nbtSyncFromServer` dispatches on a `command` string (`syncStormNew`, `syncStormUpdate`,
  `syncStormRemove`, `syncVolcanoNew/Update/Remove`, `syncWindUpdate`, `syncLightningNew`, `syncWeatherUpdate`,
  `syncFogResidueDebug`) and stores whole storm/volcano compounds. It is simple and debuggable, but it re-sends full
  state and has no protocol version or delta compression. Our design uses typed snapshots with versioning and a
  per-severity send budget instead.
- **Tornado interaction is a separate, expensive subsystem.**
  `WX:weathersystem/storm/TornadoHelper.java` handles `tryRip`/`canGrab` block destruction, `forceRotate` for
  entities, and `soundUpdates` for the siren/near-far audio. It confirms that block-griefing weather is a large,
  separate feature; we keep it off by default and out of the 1.0 simulation.
- **Wind priority model.**
  `WX:weathersystem/wind/WindManager.java` defines three layers: event wind (storm inflow), gusts, and global wind.
  Getters choose the highest-priority active source. Global wind random-walks in speed/angle; gusts are server-side;
  storm event wind is client-side based on the nearest storm. This is the right *shape*: a base climate plus
  transient overrides.
- **Simulation budget.**
  Storms only exist near players; harmless storms are culled beyond `simBoxRadiusCutoff`, while dangerous storms decay
  naturally. Sync rates are configurable per class (high-wind storms sync every 2 ticks, low-wind every 40).
- **Vanilla compatibility guard rail.**
  `ConfigMisc.overcastMode` is documented as "storms only form while vanilla rain is active… keeps
  `world.isRaining()` truthful server-side, so other mods that check rain state (cauldrons, crop growth, etc.) work
  correctly". The opposite mode forces `isRaining()=false` every tick and is explicitly documented as breaking most
  mods. This is a hard-won lesson: **do not fight the vanilla rain flag without a bridge.**
- **Client presentation.**
  `WX:client/SceneEnhancer.java` spawns rain/snow particles around the player, uses negative strength for snow,
  controls overcast/sky strength, and fades precipitation with distance. `WX:client/entity/particle/*` includes
  custom rain, snow, and waterfall particles; `WX:client/entity/RenderCubeCloud.java` and the tornado renderer handle
  the big visuals. `WX:block/*` adds anemometer, wind vane, weather deflector, forecast, siren, and weather machine
  blocks.
- **Persistence.**
  `WeatherManagerBase.writeToFile/readFromFile` writes compressed NBT per dimension, keeps two rotating backups, and
  takes `max()` of static IDs across dimensions on load to avoid collisions.
- **Inter-mod communication.**
  `nbtStormsForIMC()` broadcasts storm positions/types/intensity every 60 ticks, and wind data is synced separately.
  The `ANALYSIS.md` in the reference repo suggests expanding this into a proper weather backbone.

#### Good ideas to keep

| Tag | Idea | Why |
|---|---|---|
| **KEEP** | Server-authoritative weather with client visuals | This is the correct authority model. |
| **KEEP** | Moisture/temperature budget for storms | It produces plausible rain/snow and makes storms feel earned. |
| **KEEP** | Storm lifecycle + intensity stages | Gives warnings, escalation, and a natural end. |
| **KEEP** | Priority wind model (climate + gust + event) | Matches how wind actually feels and is easy to reason about. |
| **KEEP** | Sim-box culling and severity-based sync rates | Essential for server performance. |
| **KEEP** | Vanilla-truth bridge as a first-class concern | See `overcastMode`; make it explicit and configurable. |
| **KEEP** | Per-dimension persistence with backups | Saves are cheap; losing a storm is not. |
| **KEEP** | IMC/API for other mods | A weather backbone is more useful than a closed experience. |
| **ADAPT** | Storm object | Split into `WeatherSystem` (state, lifecycle) + `WeatherCell` (spatial influence) + renderer. No 2.6k-line god class. |
| **ADAPT** | Hail as entities | Use particles plus sparse impact events; entities are expensive and interact badly with other mods. |
| **ADAPT** | Snow accumulation | Event-driven and budgeted, not a per-storm chunk scan. |
| **ADAPT** | Volcanoes | Out of scope for 1.0; perhaps a generic "emitter" API later. |
| **REJECT** | Client-side decisions about storm event wind | Keep all authoritative state on the server; the client may add local turbulence only. |
| **REJECT** | Forcing `isRaining=false` every tick | Explicitly documented as breaking mods. |
| **REJECT** | Monolithic tick methods with config reads in the hot path | Cache config into a runtime snapshot; split systems. |
| **REJECT** | Entity-per-hailstone / block-grabbing defaults | Too expensive and too destructive for a general-purpose mod. |

#### Limitations relevant to us

- The simulation is object-heavy and state is spread across NBT, fields, and client mirrors; hard to test.
- Storms are giant and discrete, not a smooth local weather field. A player at the edge sees an abrupt transition.
- Wind is mostly a scalar/angle used by storms and particles; it does not drive a spatial field or gameplay API.
- Seasonality is absent; biome temperature only nudges storm type.
- The config surface is enormous and developer-facing. We need fewer, better-named knobs with sane presets.

---

### 5.3 FuzziTweaks (wind subsystem)

#### What it is

A client-side tweak mod; the relevant part is a small, self-contained simulated wind that advects every `EntityFX`
particle. It is the best reference for "particles move with wind" without turning into a physics engine.

#### Architecture worth knowing

- **`FT:common/util/wind/WindNoise.java`** — deterministic 2D value noise with an analytic gradient (quintic fade),
  plus a 1D variant. No allocation in the sample loop; gradients written into a caller array.
- **`FT:common/util/wind/WindClimate.java`** — slow prevailing direction, base speed, and a gust envelope, all driven
  by 1D noise over a monotonically advancing wind clock. Average speed is biased low so calm is common; gusts are
  squared noise so peaks stand out. Weather (`rainStrength`, `thundering`) multiplies the base.
- **`FT:common/util/wind/WindField.java`** — adds divergence-free-ish curl turbulence from an fBm scalar potential:
  `windX = baseX + turbulence * dpsi/dz`, `windZ = baseZ - turbulence * dpsi/dx`, plus a weak vertical noise. The
  turbulence pattern drifts downwind (`DRIFT_FACTOR`) so particles do not see a frozen field.
- **`FT:common/util/wind/WindAdvection.java`** — the key behavioral rule: if a particle is already faster than the
  local wind, leave it alone; otherwise ease it toward the wind, never past it. This preserves explosion/firework
  momentum while letting smoke and rain drift.
- **`FT:client/wind/WindRuntime.java`** — client glue. Refreshes climate once per client tick, uses a wind clock that
  advances by at most 200 ticks per update (sleep/`/time` cannot snap the field), seeds per dimension, and applies to
  each particle before `onUpdate()`.
- **`FT:mixins/early/EffectRendererMixin.java`** — wraps `EffectRenderer.updateEffects()`'s call to
  `EntityFX.onUpdate()` rather than mixing into `EntityFX` itself, so modded particles that override `onUpdate` are
  covered. This is a small but important design choice.
- **`FT:common/util/wind/WindDimensionFilter.java`** — allowlist/denylist semantics matching Distant Horizons.
- **`FT:client/command/CommandWind.java`** — debug command reporting climate, local wind, gust, and dimension state.

#### Good ideas to keep

| Tag | Idea | Why |
|---|---|---|
| **KEEP** | Bounded advection rule | It is the difference between "wind" and "everything gets sucked into a jet". |
| **KEEP** | Climate + gust + curl turbulence separation | Each timescale has a clear job. |
| **KEEP** | Deterministic noise with analytic gradient | Cheap, smooth trails, no visible lattice kinks. |
| **KEEP** | Drifting turbulence pattern | Essential; a frozen field looks like a conveyor belt. |
| **KEEP** | Wind-clock clamping | Sleep and `/time` must not teleport the field. |
| **KEEP** | Wrap the call site, not the base method | Covers modded particles. |
| **KEEP** | Dimension filter + debug command | Operational sanity. |
| **ADAPT** | Client-only runtime | Promote the model to a shared core used by server and client, with server sampling at coarse points. |
| **ADAPT** | Per-particle application | Keep the behavior but add class filters, distance/importance LOD, and a global budget. |
| **ADAPT** | Weather coupling | Use our weather field (local precipitation/storm inflow), not just `world.getRainStrength()`. |
| **REJECT** | Wind as purely visual | Wind should also drive precipitation slant, cloud motion, and an API for gameplay. |

#### Limitations relevant to us

- No server presence; no gameplay or network contract.
- No spatial LOD; every particle samples the same field at full rate. Fine for a tweak mod, worth budgeting here.
- No wind-driven weather or block/entity interactions.
- The climate is seeded per dimension and has no seasonal component. We will add one.

---

### 5.4 SereneSeasons

#### What it is

A seasons mod: a per-world season clock, sub-seasons, biome temperature shifts, snow/ice generation and melting, crop
fertility (with greenhouse glass), grass/foliage colour changes, season sensor/clock items, and weather-frequency
tweaks. It is the reference for "seasons as a gameplay layer".

#### Architecture worth knowing

- **Calendar.**
  `SS:season/SeasonTime.java` wraps a `seasonCycleTicks` integer. `getSubSeasonDuration() = dayDuration *
  subSeasonDays`; the cycle is 12 sub-seasons (3 per season). `getDay()`, `getSubSeason()`, `getSeason()`, and
  `getTropicalSeason()` are all derived. `Season`/`SubSeason` carry colour overlays and saturation multipliers.
- **Persistence and ticking.**
  `SS:season/SeasonSavedData.java` is a `WorldSavedData` with `seasonCycleTicks`, stored per world.
  `SS:handler/season/SeasonHandler.java` increments it every world tick (unless offline progress is disabled and no
  players are online), sends a sync packet every 20 ticks, and seeds a new world with a configurable or random
  starting sub-season. The client ticks its own mirror (`clientSeasonCycleTicks`) between syncs. Sleeping advances
  the clock by the remaining day (`SeasonSleepHandler`).
- **Temperature and precipitation.**
  `SS:season/SeasonASMHelper.java` computes a seasonal `getFloatTemperature` by subtracting a per-sub-season offset
  from the biome's original temperature (winter −0.8, spring/autumn −0.1…−0.4), with tropical biomes excluded. It also
  provides `canSnowAtInSeason`, `canBlockFreezeInSeason`, `isRainingAtInSeason`, `shouldRenderRainSnow`, and
  `shouldAddRainParticles`. `SS:asm/transformer/WeatherTransformer.java` renames the original
  `getFloatTemperature`/`getEnableSnow`/`canSpawnLightningBolt` methods on every biome class, and
  `SS:mixins/BiomeMixin.java` overwrites the public methods to delegate to the seasonal helper. This is how it
  changes vanilla behavior without patching each caller.
- **Snow and ice.**
  `SS:handler/season/RandomUpdateHandler.java` runs a per-chunk random scan outside winter: it picks a chunk, a random
  column, walks down from the precipitation height, and melts snow/ice if the seasonal temperature is ≥ 0.15. In
  winter it tweaks vanilla rain/thunder timers. `SeasonHandler.onPopulateChunk` generates snow/ice during chunk
  population, denying vanilla ice.
- **Crops and greenhouse.**
  `SS:init/ModFertility.java` parses four crop-name lists (spring/summer/autumn/winter) and builds a seed→season mask.
  `SeasonalCropGrowthHandler` listens to AppleCore's `PlantGrowthEvent.AllowGrowthTick` and `BonemealEvent`, denies
  growth (or optionally breaks the crop) when out of season, and checks for greenhouse glass above the block
  (`isGreenhouseGlassAboveBlock`). The default is "don't break, just don't grow"; the config can change that.
  When AppleCore is absent, `SS:asm/crops/PlantGrowthTransformer.java` patches `updateTick` on a **fixed class list**
  (vanilla crops/reeds/cactus/cocoa/mushroom/nether wart/sapling/stem plus Pam's HarvestCraft and Natura) to fire the
  same growth decision. That fixed list is a compatibility limitation: it will miss most GTNH crops.
- **Aesthetics.**
  `SS:util/SeasonColourUtil.java` applies an overlay blend and saturation multiplier to grass/foliage colours, with a
  `MID_SUMMER` fallback when colour changes are disabled. `ColorTransformer` renames `Block.colorMultiplier` on every
  block so the seasonal colour can be injected. The client calls `renderGlobal.loadRenderers()` when the sub-season
  changes, forcing chunk meshes to re-bake.
- **Blocks/items.**
  `BlockSeasonSensor` (four metadata variants, redstone output), `ItemSeasonClock` (shows the current sub-season),
  `BlockGreenhouseGlass`. The API (`SS:api/season/SeasonHelper.java`) exposes `getSeasonState(World)` on both sides.
- **Config.**
  `SS:config/SeasonsConfig.java` includes day duration, sub-season days, starting sub-season, offline progress,
  generate snow/ice, change weather frequency, client-only grass/foliage colour toggles, dimension whitelist, and crop
  fertility settings.

#### Good ideas to keep

| Tag | Idea | Why |
|---|---|---|
| **KEEP** | Sub-season granularity (12 per year) | Gives gradual transitions without 365-day bookkeeping. |
| **KEEP** | Tropical vs temperate season models | One global calendar is not plausible for deserts/jungles. |
| **KEEP** | Seasonal temperature offsets driving snow/ice | The right causal chain; no need for separate snow rules. |
| **KEEP** | Data-driven crop fertility + greenhouse glass | Understandable, pack-friendly, and not punishing. |
| **KEEP** | Colour overlay/saturation model | Cheap and visually effective. |
| **KEEP** | Sleep advances the calendar | Matches player expectations. |
| **KEEP** | Per-dimension whitelist/policy | GTNH has many dimensions; seasons should be opt-in. |
| **KEEP** | Public season API | Other mods (crops, bees, HUDs) want to query it. |
| **ADAPT** | One per-world clock | Make it a single global `SeasonClock` with per-dimension policy, not a separate tick loop per dimension. |
| **ADAPT** | Biome temperature mixin | Use a mixin/event seam with a cached climate sampler, not class renaming ASM. Avoid hot-path allocation. |
| **ADAPT** | Snow/ice melt scan | Replace the chunk scan with random-tick/event-driven updates and a per-tick budget. |
| **ADAPT** | Renderer reload on sub-season change | Re-bake lazily or use a per-frame colour provider; a full renderer reload is a visible hitch. |
| **REJECT** | Crop destruction as a first-class mechanic | Even opt-in, it is a griefy default for packs. SereneSeasons already defaults `crops_break=false`; we go further and default to "no growth" with a growth-rate penalty, not death. |
| **REJECT** | Hardcoded crop/crop-name lists | GTNH packs have hundreds of mods. Use tags/ore dictionary/registry names + a generated default list. |
| **REJECT** | Copying colour tables or code | CC BY-NC-ND; rebuild from our own palette. |
| **REJECT** | Weather control through vanilla rain timers alone | Incompatible with localized weather; use the climate/weather model instead. |

#### Limitations relevant to us

- No humidity, wind, pressure, or local weather. Seasons change temperature and rain frequency, not weather systems.
- The ASM approach is fragile across biome subclasses and modded biomes.
- The chunk scan for snow/ice is O(loaded chunks) and runs every tick; it is a known performance hazard.
- Client and server clocks can drift; the client ramps its own counter and only resyncs every second. The client
  state is also effectively keyed to dimension 0 (`getClientSeasonState()` reads `clientSeasonCycleTicks.get(0)`),
  so a multi-dimension client can show the wrong season.
- Dimension handling is a whitelist, not a climate policy. The Nether/space dimensions need different rules.

---

## 6. Cross-mod synthesis

### 6.1 Capability matrix (summary)

| Capability | DS-Legacy | Weather-Legacy | FuzziTweaks | SereneSeasons | FuzziWeatherPlus target |
|---|---|---|---|---|---|
| Season clock | — | — | — | ✅ | ✅ single global clock + per-dim policy |
| Seasonal temperature | — | biome nudge only | — | ✅ | ✅ climate model, cached |
| Seasonal precipitation type | — | storm temperature | — | ✅ tropical wet/dry | ✅ rain/snow/dust/blizzard |
| Localized weather | client intensity only | ✅ storm objects | — | — | ✅ field of systems + cells |
| Server-authoritative weather | — | ✅ | — | ✅ (clock only) | ✅ |
| Vanilla truth bridge | per-dim intensity | overcast mode | — | temperature/rain ASM | ✅ explicit `WeatherTruthBridge` |
| Wind simulation | — | scalar/angle priority | ✅ spatial field | — | ✅ shared spatial field |
| Wind-driven particles | — | custom rain/snow | ✅ all `EntityFX` | — | ✅ with LOD + class filters |
| Wind-driven precipitation | — | yes (custom renderer) | — | — | ✅ slant/speed/spawn drift |
| Weather rendering ownership | ✅ matrix | custom renderer | — | — | ✅ matrix, defer by default |
| Column cache | ✅ 20-tick | — | — | — | ✅ 20-tick + distance LOD |
| Fog composition | ✅ relative | fog residue | — | — | ✅ weather/biome/morning fog |
| Soundscapes | ✅ full | storm sounds | — | — | ⚠️ weather/wind only |
| Crop fertility | — | — | — | ✅ | ✅ no-break default |
| Greenhouse | — | — | — | ✅ glass | ✅ glass/tag/roof check |
| Seasonal colours | — | — | — | ✅ | ✅ interpolated, lazy |
| Weather forecast | — | — | — | — | ✅ deterministic almanac |
| Gameplay hazards | — | tornado/hail | — | crop growth | ✅ opt-in, warning-first |
| API for other mods | partial (WAILA) | IMC | — | ✅ season API | ✅ first-class API |

### 6.2 What none of them do well (our opportunity)

1. **A single causal chain.** None of the four connects season → climate → weather → wind → presentation as one model.
   SereneSeasons changes temperature; Weather2 changes storms; FuzziTweaks changes particles; DS changes visuals. We
   can make the chain explicit and debuggable.
2. **Truthful localization.** Weather2 localizes storms but compromises the vanilla rain flag; DS localizes the
   *visual* but not the *state*; SereneSeasons changes the *rules* but not the *weather*. A per-position truth bridge
   plus a conservative global flag is the missing piece.
3. **Forecastability.** Weather2's storms are emergent; SereneSeasons' calendar is predictable; neither gives the
   player a useful forecast. A deterministic climate+weather seed makes "tomorrow will be cold and windy" a real,
   checkable statement.
4. **Wind as a shared language.** FuzziTweaks' wind is beautiful but cosmetic; Weather2's wind is a scalar for
   storms. A shared `WindSample` lets particles, precipitation, clouds, sails, turbines, and sound all agree.
5. **Non-obnoxious defaults.** The reference mods tend toward either "pure visuals" or "base-destroying tornado".
   There is a large middle ground: shelter, wetness, cold, wind chill, crop slowdowns, travel difficulty, and
   information — all of which are interesting without being punitive.
6. **Boring reliability.** The DS-Legacy analysis shows how much work compatibility and tests are. We should design
   for testability from day one, not bolt it on.

---

## 7. The hard problems

These are the decisions that will make or break the mod. They are called out separately because every subsystem
depends on them.

### 7.1 Localized weather vs the global vanilla contract

**The problem.** Vanilla 1.7.10 has one global `WorldInfo.isRaining()` and one `World.rainingStrength` per dimension.
Many mods check these without a position. A truly local rainstorm means "it is raining here, not there", which the
global flag cannot express.

**Options:**

| Option | Behavior | Compatibility | Verdict |
|---|---|---|---|
| **A. Global only** | One rain state per dimension, localized visuals only | High | Rejected: not actually localized for gameplay |
| **B. Force global off** | Local rain visuals, `isRaining=false` always | Low (breaks crops/cauldrons/bees) | Rejected: Weather2 documents this as a bug factory |
| **C. Global "any weather" + positional truth** | `isRaining` true while any system is active in the dimension; positional queries sample the field | Medium-high | **Recommended default** |
| **D. Global weighted average** | `rainingStrength` = average intensity over loaded area | Medium | Useful for sky/ambience, but can make a distant storm invisible |
| **E. Defer to other weather mod** | Detect Better Rain/Weather2/Angelica and hand over | High for those packs | Required compatibility mode |

**Decision (D1):** Implement **C** as the default `WeatherTruthBridge` policy, with `D` used for sky/ambience values
and `E` as an explicit defer mode. Concretely:

- `WorldInfo.isRaining()` / `isThundering()` = `true` if any active weather system in the dimension has
  `intensity > threshold` and is within a configurable "truth radius" of any player (default: simulation radius).
  Vanilla derives `isRaining()` from `getRainStrength(1.0F) > 0.2`, so the bridge must drive `rainingStrength` above
  that threshold whenever it wants vanilla-style rain behavior; a visually light drizzle can legitimately leave the
  global flag false.
- `World.rainingStrength` / `thunderingStrength` = a smoothed **maximum** of the local intensities near players
  (not the global average), so sky darkening and rain sound match the worst weather a player can see.
- **Positional queries are patched** to consult the local field. The important 1.7.10 seams are:
  - `World.canLightningStrikeAt(x, y, z)` — vanilla's positional rain test (used by farmland hydration, fire
    suppression, leaf decay, and several mods),
  - `World.func_147478_e` / `WorldProvider.canSnowAt` → `World.canSnowAtBody` — snow placement,
  - `WorldServer.updateBlocks`'s weather block loop — the per-chunk random tick that places snow/ice and fills
    cauldrons (`Block.fillWithRain`),
  - `BiomeGenBase.getEnableSnow` / `canSpawnLightningBolt` (not final, safe to intercept),
  - the temperature sampler feeding snow/ice checks (note: `BiomeGenBase.getFloatTemperature` is `final` in 1.7.10;
    prefer patching its callers over overwriting the final method — see §9.1.3).
  This is where the real compatibility win is: cauldrons, snow layers, crop hydration, and fire checks are
  position-aware in vanilla.
- `WeatherTruthBridge` exposes a `TruthMode` enum (`AREA_MAX`, `REGION_AVERAGE`, `VANILLA`, `DEFERRED`) and logs the
  active mode at startup and in `/fw status`.
- The mod never writes `isRaining=false` while a player is being rained on. It may write `false` when no system is
  active near any player, which is the truthful answer.

**Production ownership (D29):** the vanilla weather state machine is suppressed as an initiator. `World.updateWeatherBody`
must no longer randomly toggle `WorldInfo` rain/thunder; the localized weather systems are the only source. The
global flags remain as a **compatibility projection** written by our ticker. The same policy question (near players
vs any system) still applies to that projection.

**Open question (Q1):** Should the global flag be true for *any* system in the dimension, or only systems within the
simulation radius of a player? Recommendation: only systems that are actually near a player, because a storm on the
other side of the map should not keep everyone's bees indoors. The `AREA_MAX` policy already implies "near players".

**Open question (Q2):** How do we handle the sky/ambience value when multiple players are in different weather?
Vanilla 1.7.10 has `World.getRainStrength(partialTicks)` and derives `isRaining()` from it (`> 0.2`); there is no
`getWeightedRainStrength`. Recommendation: keep the world value as the near-player maximum so vanilla's threshold
behaves, and compute a per-player value in the client renderer for sky/rain-audio. Vanilla's sky is global; a
per-player sky tint is a client-side overlay we can add later.

### 7.2 Season clock authority and dimension policy

**Decision (D2):** One global `SeasonClock` per save, stored in the Overworld's `MapStorage` (or a global
`WorldSavedData`), advanced by the server's world time. Every dimension maps to a `DimensionClimate` policy:

- `SEASONAL` — full seasonal temperature/rainfall curves (Overworld by default).
- `TROPICAL` — wet/dry cycle instead of spring/summer/autumn/winter (jungles, deserts, if configured).
- `STATIC` — no seasonal change; use the biome baseline (space dimensions, custom worlds).
- `NONE` — no seasons or weather from this mod (Nether, End, dimensions with their own weather).

This avoids SereneSeasons' per-dimension clock drift and gives pack authors a single knob per dimension. The client
receives the clock plus the policy table; it does not tick its own authoritative clock. Client-side interpolation is
allowed for smooth HUD/colour transitions, but it resyncs on every server update (default every 20 ticks, plus on
join and dimension change).

**Open question (Q3):** Should the clock pause when no players are online? Recommendation: configurable, default
**pause** for single-player friendliness; "progress while offline" is a server option.

### 7.3 Simulation resolution and LOD

**The problem.** Weather2 simulates discrete storms with a radius; DS renders per-column; SereneSeasons scans chunks.
We need a model that is cheap on the server, smooth on the client, and testable.

**Decision (D3):** Use a three-level model:

1. **Climate grid (coarse, 512 blocks).** A static-ish field of baseline temperature, humidity, and season phase,
   derived from biome data + elevation + dimension policy. Recomputed only when the season bucket changes or a chunk
   is loaded. This is the "what is normal here" layer.
2. **Weather systems (dynamic, 64–512 block influence).** A small list of `WeatherSystem` objects (cloud clusters,
   fronts, storms). Each has a position, radius, intensity, type, motion, moisture, temperature, and lifecycle. The
   server ticks them at a fixed rate (default every 20 ticks, with cheap motion every tick). Their influence is
   analytic (smooth falloff), so a client can evaluate precipitation/wind at any position without a grid.
3. **Column sample (on demand).** For a block position, combine the climate grid and the weather systems to answer:
   is it precipitating, what type, how hard, what is the temperature, what is the wind, what is the cloud cover. Cache
   per column for 20 ticks (DS pattern) and per render frame at the renderer level.

This gives smooth edges (unlike Weather2's hard radius), cheap server state (tens of systems, not thousands of cells),
and a natural API (`sampleColumn(x, y, z)`).

**Open question (Q4):** What is the right system radius and count? Starting point: 3–8 systems per dimension near
players, radius 96–384 blocks, max 16 per dimension. These are config/preset values, not constants.

### 7.4 Determinism and randomness

**Decision (D4):** All procedural content is seeded from:

```
worldSeed ^ dimensionSeedConstant ^ subsystemSalt ^ floor(dayIndex / period)
```

- **Weather system formation** uses a deterministic per-day/per-region hash, so a forecast can be computed without
  simulating ahead. Storms still have stochastic evolution, but the *opportunity* is predictable.
- **Wind** uses the FuzziTweaks split: climate from a slow 1D noise, turbulence from a 2D noise field, both seeded per
  dimension and sampled against a clamped wind clock.
- **Season** is a pure function of `seasonClockTicks` and config; no RNG.
- **Client-only ambience** (particle jitter, sound variation) may use the client RNG; it must never affect gameplay.
- **Server gameplay** uses a per-system RNG stream (`SplitMix64`/XorShift) so a system's evolution is reproducible
  and testable. No shared `Random` in a hot loop.

**Benefit:** tests can assert exact sequences; `/fw debug seed` can reproduce a bug; forecasts are honest.

### 7.5 Ownership and deferral

**Decision (D5):** Implement DS-Legacy's `WeatherBackend` concept as `WeatherOwnership`:

```
OWNER = resolve(
  ourWeatherEnabled,
  dimensionHasWeather,
  angelicaInstanced,
  externalProvider,
  downfallDistance,
  externalWeatherDeferred
)
```

Owners: `EXTERNAL_PROVIDER`, `ANGELICA_INSTANCED`, `EXTERNAL_WEATHER_MOD`, `FUZZI_WEATHER`, `VANILLA`.

Rules:

- If another renderer owns the frame, our client does not cancel `renderRainSnow`; it may still drive particles that
  are additive and non-conflicting (e.g. wind-blown leaves), but it must not double-render rain.
- If Better Rain or Weather2 is present, default to **defer state ownership** (they simulate; we render atmosphere) or
  **defer entirely** (config). Never run two storm simulators in the same dimension by default.
- The ownership decision is logged once, shown in `/fw status`, and exposed to the API.
- The server-side simulation is independent of the renderer owner: it can still provide API/season data even when
  another mod renders.

**Open question (Q5):** Should we integrate with Angelica's instanced weather provider (as DS does) or simply defer?
Recommendation: implement the provider bridge in a later milestone; defer in 1.0.

---

## 8. Target architecture

### 8.1 Module map

```
com.mrfuzzihead.fuzziweatherplus
├── api/                 Public, stable-ish surface. No rendering internals.
│   ├── FuzziWeatherAPI
│   ├── season/          ISeasonState, SeasonPhase, SeasonEvents
│   ├── climate/         ClimateSample, ClimateQuery
│   ├── weather/         WeatherQuery, WeatherSample, WeatherType, Forecast
│   └── wind/            WindSample, WindQuery
├── core/                Pure Java, no Minecraft imports where practical.
│   ├── math/            noise, interpolation, easing, hashing, SplitMix64
│   ├── clock/           TickClock, WindClock, SeasonClock (pure state)
│   ├── config/          schema, validation, presets
│   ├── data/            JSON models, loaders, registries (biomes, crops, types)
│   └── util/            allocation-free buffers, ring buffers, value types
├── climate/             Season + biome + elevation + dimension → ClimateSample
│   ├── SeasonService
│   ├── ClimateProfile
│   ├── ClimateSampler
│   └── temperature/     seasonal curves, lapse rate, water moderation
├── weather/             Server-authoritative simulation.
│   ├── WeatherField     list of systems, spatial queries
│   ├── WeatherSystem    state + lifecycle + motion + moisture
│   ├── WeatherCell      spatial influence / sampling helper
│   ├── WeatherTypes     rain, snow, thunder, hail, dust, fog, blizzard
│   ├── WeatherRuntime   tick orchestration, budgets, spawn/despawn
│   ├── WeatherTruth     vanilla bridge (world flags + positional queries)
│   ├── Forecast         deterministic outlook
│   └── persistence/     NBT, versioning, migration
├── wind/                Shared wind model.
│   ├── WindModel        climate + gusts + curl turbulence + weather forcing
│   ├── WindClimate
│   ├── WindField
│   ├── WindAdvection
│   └── WindRuntime      server snapshots, client reconstruction
├── world/               Server integration.
│   ├── ServerTickHandler
│   ├── WorldClimatePolicy
│   ├── SeasonSavedData
│   ├── WeatherSavedData
│   └── commands/        /fw status, /fw season, /fw weather, /fw wind, /fw forecast
├── client/              Rendering and local presentation.
│   ├── ClientTickHandler
│   ├── AtmosphereSnapshot
│   ├── weather/         renderer, splash, column cache, ownership
│   ├── wind/            particle hook, budget, class filters
│   ├── fog/             weather/biome/morning/haze calculators
│   ├── sky/             cloud tint, lightning flash, aurora (optional)
│   ├── hud/             season/weather/forecast HUD
│   ├── gui/             config GUI, almanac
│   └── sound/           rain/wind/thunder
├── compat/              Optional integrations, all guarded by Loader.isModLoaded.
│   ├── angelica/
│   ├── notfine/
│   ├── betterrain/
│   ├── weather2/
│   ├── biomesoplenty/
│   ├── forestry/
│   ├── agricraft/
│   ├── applecore/
│   └── waila/
└── mixins/              Early mixins: tick context, positional truth, debug render seams.
```

**Boundary rules:**

- `core` and `api` may not import `net.minecraft.client.*` or GL.
- `climate` may read `World`/`BiomeGenBase`, but must not render or send packets.
- `weather` is server-side logic; its classes may be loaded on the client for prediction, but must not touch GL.
- `client` may read server snapshots and local samples; it must not mutate authoritative weather.
- `compat` classes are only loaded when the target mod is present; use a `CompatLoader` with class probes, not
  `Loader.isModLoaded` in a static initializer that can boot FML in tests.

### 8.2 Tick and data flow

```
SERVER (20 TPS)
  ├─ SeasonService.tick()            every 20 ticks (or every tick, cheap)
  │    └─ SeasonClock.advance(worldTime)
  ├─ ClimateSampler.invalidate()      on season bucket / chunk load / config reload
  ├─ WeatherRuntime.tick()
  │    ├─ spawn/despawn systems      every N ticks, deterministic opportunity
  │    ├─ advance systems            motion, moisture, temperature, lifecycle
  │    ├─ resolve interactions       merge fronts, lightning, precipitation events
  │    └─ update WeatherField        spatial index / bounds
  ├─ WindRuntime.tickServer()
  │    ├─ sample climate + gusts + storm forcing at system positions
  │    └─ build per-player WindSnapshot
  ├─ WeatherTruth.apply()            world flags + positional query cache
  └─ Network.sendDeltas()            1–20 Hz by severity/distance

CLIENT (20 TPS + render)
  ├─ Network.applySnapshots()        interpolate systems, clock, wind
  ├─ ClientTickHandler.tick()
  │    ├─ AtmosphereSnapshot.build()  player/world/biome/weather/wind/fog
  │    ├─ WindRuntime.tickClient()    reconstruct local field from seed + snapshot
  │    └─ update particle/render caches
  ├─ RenderWorldLast / RenderWeather  owner check → our renderer or defer
  └─ Particles                        wind advection, splashes, dust, snow
```

The important shape: **server owns state, client derives local detail**. The client never needs a full grid; it needs
the system list, the season clock, and a wind seed/snapshot.

### 8.3 Value types and allocation discipline

Hot-path types should be mutable/reusable or primitives, not records/boxed values:

- `ColumnSample` (mutable, reused per render column): precipitation type/intensity, temperature, wind x/y/z, cloud
  cover, light.
- `WindSample` (mutable, reused per particle tick) — FuzziTweaks' `double[3]` pattern is good.
- `ClimateSample` (immutable, small; safe to allocate at low frequency).
- `WeatherSystem` (mutable, long-lived; fields updated in place).
- `Forecast` (immutable snapshot; low frequency).

Avoid `Vec3` in hot loops: it allocates, it is mutable, and the Weather-Legacy code itself carries comments about a
shared pool causing aliasing surprises. Use primitive doubles.

### 8.4 Networking

- **S2C only for authoritative state.** Packets:
  - `SeasonSync` (clock, policy table, config hash) — on join, change, 20-tick keepalive.
  - `WeatherSnapshot` (systems: id, type, pos, radius, intensity, motion, temperature, flags) — 1 Hz base, 5–10 Hz
    for severe nearby systems; delta-compressed, quantized.
  - `WindSnapshot` (climate angle/speed, gust, seed, storm forcing) — 2–5 Hz; the client derives turbulence locally.
  - `ForecastSync` (optional, on request/almanac open) — small.
  - `AtmosphereEvent` (lightning flash, siren, hail burst) — event-driven.
- **C2S only for requests/commands.** No client authority.
- **Versioning.** Packet version + capability bits; a server with a newer protocol can degrade to "season only".
- **Bandwidth budget.** ~1–4 KB/s per player in normal weather, <10 KB/s during a severe event. Cap systems per
  packet; prioritize by distance/severity.
- **Threading.** Decode on Netty, apply on the client thread (`Minecraft.func_152344_a` or a scheduled queue). Never
  touch `EffectRenderer`/`AuroraEffectHandler`-style client state on the Netty thread (DS had bugs here).

### 8.5 Persistence

- `SeasonSavedData` (global): clock ticks, year index, start config, schema version.
- `WeatherSavedData` (per dimension): systems, next IDs, last formation times, regional state, schema version.
- Use `MapStorage`/`WorldSavedData`, not hand-rolled files. Let Forge save it with the world.
- `markDirty()` only on actual mutation; cache the data object per world (DS's `DimensionEffectDataFile` pattern).
- Migration: version each NBT compound; unknown fields preserved where safe; never crash on a bad system — log, drop
  it, continue.
- Backups: one `.bak` rotation on load failure, not Weather2's two-file manual dance. If the NBT is corrupt, start
  fresh and tell the player.

### 8.6 Data and config model

- **Forge `Configuration`** for user-facing settings (GTNH convention, config GUI integration). Categories:
  `general`, `seasons`, `weather`, `wind`, `atmosphere`, `compatibility`, `debug`.
- **JSON** for large/porous data:
  - `config/fuzziweatherplus/biomes.json` — per-biome overrides: seasonal enable, tropical, temperature amplitude,
    humidity, rain shadow, colour palette.
  - `config/fuzziweatherplus/crops.json` — crop registry names/ore tags per season, growth multipliers, break policy.
  - `config/fuzziweatherplus/weather_types.json` — type definitions (rain, snow, thunder, hail, dust, fog, blizzard)
    with particle/sound/fog references and gameplay flags.
  - `config/fuzziweatherplus/dimensions.json` — climate policy per dimension.
- **Defaults are code-generated** from `BiomeDictionary`/`BiomeGenBase`/`GameRegistry`, then written out with comments
  on first run. This avoids shipping a giant stale list and lets packs customize.
- **Presets:** `MILD`, `IMMERSIVE`, `CHALLENGING`, `CUSTOM` (default `IMMERSIVE`? See Q6). Each preset sets a coherent
  bundle of severity/frequency/destructive flags.
- **Validation:** config errors are logged with the property name and fallback value; never crash on a bad value.
  `/fw reload` reloads JSON and safe config values; a restart-required flag is shown for the rest.

---

## 9. Feature design

### 9.1 Seasons

#### 9.1.1 Calendar

- One `SeasonClock` per save. Default year = 12 sub-seasons × 7 days × 24,000 ticks = 2,016,000 ticks (≈28 real hours
  at 20 TPS). That is long enough to feel like a season, short enough to see a full cycle in a long play session.
- Config: `daysPerSubSeason` (default 7), `subSeasonsPerYear` fixed at 12 for the base model, `startSubSeason`
  (random or 1–12), `progressWhileOffline` (default false), `sleepAdvancesClock` (default true).
- API: `ISeasonState` with `getSeasonCycleTicks`, `getDay`, `getSubSeason`, `getSeason`, `getTropicalSeason`, plus
  `getYear`. Keep the shape familiar to SereneSeasons users without copying its code.
- HUD: a compact line (season icon + sub-season name + day) shown on demand; the `Season Clock` item shows a full
  tooltip. No permanent HUD clutter by default.

#### 9.1.2 Climate profiles

- A `ClimateProfile` per biome, resolved in this order:
  1. Explicit JSON override.
  2. `BiomeDictionary` tags (`HOT`, `COLD`, `WET`, `DRY`, `SANDY`, `JUNGLE`, `SWAMP`, `OCEAN`, `MOUNTAIN`, `FOREST`,
     `PLAINS`, `MUSHROOM`, `NETHER`, `END`, `SPOOKY`, `MAGICAL`, `WASTELAND`, `DEAD`).
  3. Vanilla `BiomeGenBase.temperature`/`rainfall`/`enableRain`/`heightVariation`.
- Fields:
  - `baseTemperature` (from biome), `seasonalAmplitude` (how much the season shifts it).
  - `baseHumidity` (rainfall + water proximity + humidity tags).
  - `seasonPhaseOffset` (hemisphere/regional variety; default 0).
  - `tropical` (wet/dry cycle instead of four seasons).
  - `rainShadow` (reduced humidity downwind of mountains; optional, simple height check).
  - `elevationLapseRate` (temperature drop per block above sea level; default vanilla-like).
- **Tropical model:** `EARLY_DRY`, `MID_DRY`, `LATE_DRY`, `EARLY_WET`, `MID_WET`, `LATE_WET`, mapped from the same
  clock. Dry = reduced rain, hotter days; wet = frequent rain, lush growth. No snow.
- **Dimension policy:** `SEASONAL` (Overworld), `TROPICAL` (if a dimension opts in), `STATIC`, `NONE`.
- **Nether/End:** default `NONE` (no seasons, no weather) to avoid breaking mods; config can opt in.

#### 9.1.3 Temperature effects

- Replace direct `BiomeGenBase.getFloatTemperature` reads in our code with `ClimateSampler.temperatureAt(world, x, y, z)`.
  The sampler applies:
  - biome base temperature,
  - seasonal offset (interpolated between sub-season keys, not a step function),
  - elevation lapse rate (above sea level),
  - time-of-day swing (optional, small; default off because it can break crop/ice expectations),
  - weather modifiers (rain cools, clear sky warms, storm cools).
- **Mixin seam:** the ideal hook is a small set of mixins into the `World` callers (`canSnowAtBody`,
  `canBlockFreezeBody`, the `WorldServer.updateBlocks` weather loop, `World.canLightningStrikeAt`) plus
  `BiomeGenBase.getEnableSnow` / `canSpawnLightningBolt`, all delegating to a **single cached sampler**. Avoid
  overwriting `BiomeGenBase.getFloatTemperature` directly: it is `final` in 1.7.10, it feeds world generation, and
  an `@Overwrite` there risks breaking modded biomes and worldgen. Do not rename methods across all biome classes
  with ASM; mixins + events are more maintainable and testable.
- **Hot path:** `getFloatTemperature` is called by world gen, mob spawning, snow checks, and renderers. The sampler must
  be cheap:
  - cache per (x>>2, z>>2, y>>2, seasonBucket) for 20–100 ticks,
  - avoid `BiomeGenBase` lookups when the column cache already has the biome,
  - no allocations; mutable sample object.
- **Snow/ice:**
  - Rain that falls when the local temperature is below freezing becomes snow (visual + snow layer placement if
    enabled).
  - Ice forms on still water in cold sub-seasons (random tick / event-driven, not a chunk scan).
  - Melting: when the seasonal temperature rises above freezing, snow/ice melt gradually via random ticks with a
    per-chunk seed; no full-world scan.
  - **Biome-specific:** deserts never snow; oceans freeze later; rivers freeze first (shallower); modded hot biomes
    are excluded via tags.
- **Non-obnoxious:** snow layers are cosmetic by default; they do not suffocate crops or block paths. Ice is walkable
  and melts; no permanent terrain change.

#### 9.1.4 Crops and fertility

- Data model: `CropRule` with `registryName`/`oreTag`, `seasons` bitmask, `growthMultiplier` per season, `breakPolicy`
  (`NEVER`, `WITHER`, `DROP`), `greenhouseAllowed`.
- Defaults:
  - `seasonalCrops = true`, `breakPolicy = NEVER`, `unlistedCrops = GROW_ALL_EXCEPT_WINTER`.
  - Growth multipliers: in-season 1.0, off-season 0.25 (slow, not stopped), winter 0.0 for cold-sensitive crops.
- Integration:
  - **AppleCore** `PlantGrowthEvent.AllowGrowthTick` (if present) — return `DENY`/`DEFAULT`.
  - **`BonemealEvent`** — cancel or reduce off-season.
  - **Random tick** — a mixin/event on `BlockCrops`/`IGrowable` is too broad; prefer AppleCore + a generic
    `IGrowthRule` API for mods that want to opt in.
  - **`IGrowthRule` API** — other mods can register a rule for their crops without AppleCore.
- Greenhouse:
  - Glass blocks tagged `fw:greenhouse_glass` (default: vanilla glass, stained glass, panes, and a configurable tag).
  - Check a vertical column above the crop up to `greenhouseMaxHeight` (default 5). Cache the result per column per
    tick bucket.
  - Greenhouse negates the season penalty but not the temperature requirement (a greenhouse in winter is warm, but
    unlit/unheated is not magic). Optional `greenhouseHeatSource` block tag for a future heat mechanic.
- **No crop death by default.** Wither/drop is opt-in and clearly labelled.

#### 9.1.5 Aesthetics

- Grass/foliage colour:
  - Use a seasonal colour curve (HSV overlay + saturation multiplier) interpolated between sub-season keys.
  - Hook `BiomeGenBase.getBiomeGrassColor`/`getBiomeFoliageColor` (or the `Block.colorMultiplier` path) via mixin.
  - **No full renderer reload.** In 1.7.10, biome colours are baked into chunk meshes; changing them requires a
    re-bake. Options:
    - Re-bake only loaded chunks near the player on sub-season change, budgeted over several ticks.
    - Or use a per-frame colour provider if the render path supports it (it does not for vanilla chunk meshes).
    - Recommended: re-bake nearby chunks gradually (`Chunk.updateRenderBlocks`/`markBlockRangeForRenderUpdate`) with a
      budget, and expose a "smooth colours" option that accepts a visible transition.
  - Provide a client config to disable colour changes entirely.
- Sky/water tint: subtle season-aware tint on sunrise/sunset and water; optional, low priority.
- Foliage particles: seasonal leaf/dust particles in wind; cheap and atmospheric (see 9.3).

#### 9.1.6 Season blocks and items

- `Season Clock` — right-click shows the current sub-season, day, and forecast.
- `Season Sensor` — redstone signal based on the current season (four variants or one configurable block).
- `Almanac` — GUI with the calendar, forecast, and climate notes. This is the "information" pillar.
- `Greenhouse Glass` — craftable glass that counts as greenhouse; optional if tags suffice.
- `Barometer` / `Wind Vane` / `Anemometer` — later, tied to wind/weather; redstone output for contraptions.

### 9.2 Localized weather

#### 9.2.1 Model

A `WeatherSystem` is a soft-edged, moving influence:

```
id
type            RAIN, SNOW, THUNDER, HAIL, DUST, FOG, BLIZZARD, (future: ASH, SPORE)
position        x, z (y is cloud base; ground y from terrain)
radius          core radius in blocks
intensity       0..1 (smoothed)
moisture        0..1 budget (rain/snow)
temperature     °C-ish, advected from climate
motion          wind-driven
age/lifecycle   FORMING, MATURE, DISSIPATING
flags           precipitating, thundering, destructive, seeded
seed            deterministic per-system RNG
```

Influence at a position:

```
falloff = smoothstep(1 - dist / radius)       // 1 at center, 0 at edge
localIntensity = intensity * falloff
```

Multiple systems combine by **max** (not sum) for precipitation intensity, and by vector sum for wind. This avoids
overlapping storms producing intensity 2.0 and keeps the field bounded.

#### 9.2.2 Formation and lifecycle

- **Opportunity:** every `formationInterval` ticks, for each player/region, compute a deterministic "weather
  opportunity" from:
  - season/climate (humidity, temperature, pressure proxy),
  - terrain (ocean moisture, mountain lift, rain shadow),
  - a slow noise field (fronts),
  - a per-day seed.
- **Spawn:** if opportunity > threshold and the system cap is not reached, create a system upwind of the player
  (so it arrives rather than appearing on top of them). Type is chosen by temperature/humidity/season:
  - cold + wet → snow/blizzard,
  - hot + dry → dust,
  - warm + wet → rain/thunder,
  - cool + humid + calm → fog,
  - unstable + strong shear → thunder/hail.
- **Motion:** wind-driven, with a slight steering toward lower pressure (optional). Cap speed; storms should not
  outrun a player on foot.
- **Moisture:** builds over water/humid biomes, decays over dry land and while precipitating. This is Weather2's best
  mechanic; keep it, but make it a normalized `0..1` budget with clear rates.
- **Lifecycle:** forming (intensity ramps, light rain), mature (peak, hazards), dissipating (intensity falls, residual
  fog/rain). Total lifetime 10–40 minutes; configurable.
- **Merging:** two systems within `mergeDistance` with compatible types can merge into a stronger one. Keep it rare
  and deterministic. This is a nice source of "a big storm is coming" stories.
- **Despawn:** no players within `simulationRadius` and not severe → fade out; severe systems decay naturally. Never
  pop out of existence in view.

#### 9.2.3 Precipitation field

- `samplePrecipitation(x, z)` returns:
  - `type` (NONE, RAIN, SNOW, DUST, HAIL, ASH),
  - `intensity` 0..1,
  - `temperature`,
  - `wind` (from the wind model),
  - `cloudCover`,
  - `lightningChance`.
- Vertical: precipitation starts at `cloudBaseY` (default 192 for Overworld; configurable per dimension) and falls to
  `world.getPrecipitationHeight(y)`. A column is "raining" if the local intensity > threshold and the column can see
  the sky.
- **Rain vs snow:** local temperature < 0.15 → snow; otherwise rain. Dust requires a dry/hot biome and no moisture.
- **Hail:** a thunderstorm subtype; particles + occasional impact events (see gameplay).
- **Fog:** a low-intensity, low-wind system; reduces visibility via the fog calculators, no precipitation particles.
- **Blizzard:** snow + strong wind + low temperature; reduced visibility, wind chill, snow accumulation. This is the
  cold-climate "deadly" weather that Weather2 lacks.

#### 9.2.4 Server gameplay effects (opt-in, warning-first)

- **Lightning:** per-system chance scaled by intensity; target selection avoids players under cover; uses a custom
  `EntityLightningBolt` only if needed, otherwise vanilla. Fire chance configurable (default off in `MILD`).
- **Hail impacts:** sparse, particle-driven; optional minor damage to exposed entities; never destroys blocks.
- **Snow accumulation:** if `snowAccumulation` is on, place snow layers at a budgeted rate in cold precipitation
  columns; melt via the season system. Default: on for aesthetics, off for "no terrain change" packs.
- **Wetness/chill (new):** a lightweight player state:
  - `wetness` rises in rain/snow, falls near fire/shelter/sun.
  - `chill` rises in cold + wet + wind, falls near heat.
  - Effects are mild: slightly slower movement, slower food drain? No — **do not touch hunger**; use a small
    movement/mining penalty and a visible HUD icon, with a config to disable. No damage by default.
  - Shelter detection uses `world.canBlockSeeTheSky` and a roof check; greenhouses count as shelter.
- **Wind chill:** effective temperature = temperature − windSpeed factor; affects wetness/chill, not crop death.
- **Crop/soil moisture (optional):** rain boosts growth; drought slows it. This risks double-dipping with seasons and
  other mods; default off, expose via API.
- **Fire spread:** rain suppresses fire in the local column (vanilla already checks `isRaining`; our positional bridge
  makes it local). No extra system needed.
- **Mob behavior:** no AI changes in 1.0. Rain already affects some vanilla mobs; let it be.

#### 9.2.5 Client presentation

- **Rain/snow quads:** DS-style per-column quads around the player, with:
  - wind slant (velocity-aligned quads or offset UVs),
  - intensity-based alpha and count,
  - distance fade,
  - per-column biome/temperature (snow vs rain),
  - dust texture/colour in dry biomes.
- **Splash particles:** on surfaces where precipitation lands; DS's `StormSplashRenderer` is a good reference, but
  budget and spawn only near the player.
- **Precipitation particles:** optional Weather2-style falling particles for close range; quads handle distance.
- **Fog:** weather fog scales with local intensity, composes with biome/morning fog (DS `FogResult` pattern).
- **Sky:** darken with cloud cover/intensity; lightning flash; no global sky rewrite.
- **Sound:** rain on roof/water/leaves, wind, distant thunder; use category volumes and fade. Do not replace vanilla
  rain sound unless the owner says so (DS pattern).
- **Column cache:** cache biome, precipitation height, temperature, dust flag, and light per column for 20 ticks;
  invalidate on dimension/time bucket change. Use a compact map (long key → column) and a bounded size.
- **Budget:** render radius = `downfallDistance` (default 10 blocks fancy/5 fast; NotFine override), max columns
  `(2r+1)^2`; no per-frame biome queries.

#### 9.2.6 Forecast (new idea)

- Because weather opportunity is deterministic per day/region, the server can compute an **outlook** without
  simulating:
  - next 1–3 in-game days: expected temperature range, precipitation chance, wind, dominant type.
  - confidence decreases with lead time (use the noise amplitude as a proxy).
- Sources for the player:
  - `Almanac` GUI (detailed),
  - `Season Clock` tooltip (short),
  - `Barometer`/`Weather Forecast` block (redstone/comparator or right-click),
  - `/fw forecast` command.
- No HUD spam; no exact "rain at 3:47 PM" unless the system is already formed (then it's a nowcast).
- **Why it matters:** it gives players agency (plant before the rain, shelter before the storm) without turning
  weather into a nuisance.

#### 9.2.7 Warnings and sirens

- When a severe system (thunder/hail/blizzard/dust) is approaching a player, send:
  - a chat message (configurable, throttled),
  - a sound cue (distant thunder/siren),
  - an optional HUD banner (icon + direction + ETA).
- `Siren` block (optional) can be powered/triggered by the weather API; useful for villages/bases.
- No warning spam: one per system per player per stage, with an "all clear" message.

### 9.3 Wind

#### 9.3.1 Shared model

Reuse the FuzziTweaks decomposition, promoted to a shared service:

```
WindModel = WindClimate (slow direction/speed/gusts)
          + WindField   (curl turbulence from fBm potential, drifting)
          + WeatherForcing (storm inflow/outflow, funnel, front shear)
```

- **Climate:** prevailing direction wanders slowly; base speed is biased low (calm common); gusts are a separate
  faster envelope; rain/thunder raise the base. Add a **seasonal** modulation: winter is windier, summer calmer,
  spring variable; tropical wet season gustier.
- **Turbulence:** the same divergence-free-ish curl construction; scale 40 blocks, amplitude configurable. The
  pattern drifts downwind.
- **Weather forcing:** near a storm, add a tangential/radial component (inflow at the base, outflow aloft); in a
  blizzard, a strong constant push; in fog, near-zero. This is where wind stops being decorative.
- **Server/client split:**
  - Server computes the coarse climate/gust/forcing and syncs a `WindSnapshot` (angle, speed, gust, seed, system
    forcing list).
  - Client reconstructs the full spatial field from the snapshot + seed and samples per particle/column.
  - This keeps bandwidth tiny and gives smooth local detail.
- **Determinism:** wind clock is clamped (200 ticks max advance) exactly as FuzziTweaks does; sleeping/`/time` cannot
  snap the field.

#### 9.3.2 Particles

- Hook `EffectRenderer.updateEffects()`'s `EntityFX.onUpdate()` call (wrap operation), not `EntityFX` itself.
- Apply the bounded advection rule; never accelerate a particle past the wind; preserve explosion/firework momentum.
- Class filters: exclude particles that should not move (e.g. static markers, some modded FX); allowlist/denylist by
  class name and/or `EntityFX` subtype.
- Budget:
  - max particles processed per tick (e.g. 2,000),
  - LOD by distance (skip far particles or update every N ticks),
  - disable in dimensions not configured,
  - config to disable entirely.
- **Wind-driven rain/snow:** precipitation particles get an initial velocity from the wind and a slant; quads are
  oriented accordingly. This is the visible payoff of the shared model.

#### 9.3.3 Clouds

- Do not replace the cloud renderer in 1.0. Instead:
  - expose `WindSample` to a lightweight cloud layer (optional) or let other mods query it,
  - if we add a cloud layer, use a small set of wind-driven billboards/planes with intensity-based coverage; keep it
    optional.
- Vanilla clouds can be nudged via a render offset if it can be done without fighting OptiFine/Angelica; otherwise
  leave them alone.

#### 9.3.4 Gameplay API

- `WindSample` at a position: `x`, `y`, `z` (blocks/tick), `speed`, `direction`, `gust`.
- `IWindConsumer` / `WindEvents` for mods that want to react.
- **Wind power:** a `IWindTurbine` capability/interface (or a simple block tag) that reads `WindSample` and produces
  rotational energy/redstone. Do not hardcode a power system; expose the sample and let mods integrate.
- **Sails/boats/airships:** expose the sample; optional gentle push for entities/items in high wind (default off for
  players, on for loose items? See Q7).
- **Fire/smoke:** wind can influence particle drift and (optionally) fire spread direction; keep it subtle.
- **Sound:** wind ambience scales with speed and exposure (sheltered = quieter).

#### 9.3.5 Non-obnoxious rules

- No player knockback by default. If enabled, cap it and require a strong gust + exposed position.
- No permanent item loss; wind can nudge dropped items, not teleport them into lava.
- No screen shake; visual motion comes from particles and precipitation.
- Vertical wind is subtle (≤0.15 blocks/s default) and never lifts the player.

### 9.4 Atmosphere, sound, and presentation

Selective DS-inspired pieces that directly support weather/seasons:

- **Fog composition:** weather fog (intensity), biome fog (humidity/temperature), morning fog (dawn + humidity + calm),
  elevation haze. Use a `FogResult` with absolute/scale modes; respect NotFine. This is high-value and cheap.
- **Rain/snow sounds:** surface-aware (roof, water, leaves, stone), distance-aware, fade with intensity; no full
  biome soundscape system in 1.0.
- **Thunder:** distance-delayed, directional if possible; one sound per strike, not per tick.
- **Wind audio:** low-passed ambience, louder when exposed/high; optional.
- **Sky:** cloud cover tint, lightning flash, subtle seasonal sunrise/sunset tint. No aurora in 1.0 (DS's aurora is
  excellent but a separate feature).
- **Particles:** waterfall mist and campfire smoke are out of scope; wind-driven leaves/dust/snow are in scope.
- **HUD:** compact season + weather + wind indicator (toggleable); almanac GUI; F3 diagnostic lines.
- **Diagnostics:** `/fw status` shows season, clock, dimension policy, weather systems, truth mode, ownership, wind,
  and performance counters.

### 9.5 Gameplay and "not obnoxious" rules

A concrete checklist for every feature:

1. **Default safe.** No block destruction, no crop death, no unavoidable damage, no permanent terrain change.
2. **Telegraph.** The player can see/forecast/hear a hazard before it matters.
3. **Counterplay.** Shelter, greenhouse, clothing/heat source, timing, or route choice.
4. **Reversible.** Snow melts, ice melts, wetness dries, crops regrow, storms end.
5. **Scalable.** Presets from `MILD` (visual only) to `CHALLENGING` (hazards on) with clear labels.
6. **Cheap.** A player who ignores the system pays no tick cost beyond the ambient simulation.
7. **Readable.** One HUD line, one almanac, one command. No pop-up spam.
8. **Compatible.** If another mod owns a behavior, defer or integrate; never double-apply.

**Hazard defaults (proposed):**

| Hazard | MILD | IMMERSIVE (default) | CHALLENGING |
|---|---|---|---|
| Rain/snow visuals | ✅ | ✅ | ✅ |
| Wetness/chill | off | mild (movement) | moderate (movement + mining) |
| Lightning fire | off | off | low chance |
| Hail damage | off | cosmetic only | minor exposed damage |
| Snow accumulation | cosmetic | cosmetic | accumulates, melts |
| Crop off-season | slow | slow | slow/no growth |
| Crop death | off | off | off (opt-in) |
| Tornado/block damage | off | off | off (opt-in) |
| Wind player push | off | off | gentle, exposed only |
| Fog/visibility | light | moderate | strong in storms |

**Open question (Q6):** Which preset is the default? Recommendation: `IMMERSIVE`, because the mod's identity is
"interesting but not obnoxious"; `MILD` is one config click away.

### 9.6 Data, config, and discovery

- **First-run experience:** generate JSON defaults, log a one-line summary, and show a "Getting started" page in the
  almanac. No chat spam.
- **Config GUI:** Forge config GUI for booleans/numbers; a custom page for presets and data reload.
- **Commands:**
  - `/fw status` — full diagnostic.
  - `/fw season get|set <subseason>|advance <days>` — op only.
  - `/fw weather status|spawn <type>|clear` — op only, for testing.
  - `/fw forecast [days]` — player.
  - `/fw wind` — player/debug.
  - `/fw reload` — op, reloads JSON and safe config.
- **Logging:** one logger, categories (`season`, `weather`, `wind`, `compat`, `render`), debug flag. Log ownership,
  truth mode, and any compat deferral once at startup.
- **Metrics:** optional `/fw perf` showing tick time, system count, particle count, packet bytes. Useful for bug
  reports.

---

## 10. Compatibility plan

### 10.1 Renderer and weather ownership

- Implement the `WeatherOwnership` matrix (D5). Default: if Better Rain, Weather2, or an Angelica instanced weather
  provider is active, **do not render rain/snow**; optionally still run the simulation if the other mod only renders.
- Detect via class probes/Loader, with a config override. Never assume load order.
- If we own the frame, cancel `renderRainSnow` at `HEAD` (or the appropriate event) and render our own; if not, let
  vanilla/other run.
- Respect `NotFine` downfall distance/near fog; expose the effective values in `/fw status`.
- If Iris/shaders are active, prefer the least invasive path; test with a shader pack.

### 10.2 Weather-state consumers

| Consumer | Contract | Our approach |
|---|---|---|
| Cauldrons | `WorldServer.updateBlocks` weather loop + `Block.fillWithRain` | Positional truth bridge gates the loop and the local intensity drives fill rate |
| Crops/Agricraft | rain + light + random tick | Positional truth + crop rules; no global lie |
| Forestry bees | `isRaining`/`isThundering` | Coarse truth says "weather active" near players; bees stay in during storms (plausible) |
| Botania | rain rituals, hydroangeas | `isRaining` + positional; document any mismatch |
| Railcraft | rain on rails? | `isRaining` coarse; no special handling |
| Sleeping | `isRaining` prevents sleep | Storms should not permanently block sleep; allow sleep with a warning or clear local rain (config) |
| `/weather` command | `WorldInfo` | Our bridge respects explicit server commands; add `/fw weather clear` |
| Other weather mods | their own state | Defer by default; never two simulators |

**Sleep decision (D6):** Do not let localized weather make beds unusable. If a player sleeps during a storm, allow it
and advance the season clock; optionally clear the storm after sleeping (config, default true for single-player
friendliness). This is a deliberate departure from vanilla's "can't sleep during thunder".

### 10.3 Seasons compatibility

- **SereneSeasons installed:** we are a replacement, not a supplement. Detect and:
  - default to **disable our season simulation** and expose a compat mode that reads its season state if its API is
    present (no code copying; reflection/API only), or
  - require the user to remove one. Do not run two calendars.
- **CalendarAPI / HUD mods:** expose our `ISeasonState` through the API; if a common calendar API exists, bridge it.
- **Biomes O' Plenty:** use `BiomeDictionary` + JSON overrides; do not hardcode BoP biome names.
- **AppleCore:** crop growth event.
- **AgriCraft:** its own growth logic; hook via `IGrowthRule` or a compat module; default to not interfering beyond
  temperature.
- **Forestry:** bees/butterflies; only the weather truth contract; no direct API dependency in 1.0.
- **Galacticraft/space dimensions:** default `NONE`; no rain/snow; allow a `SPACE` policy later (solar weather? no).
- **The Nether/End:** default `NONE`; no weather; no seasons. Config can add dust/ash later.

### 10.4 Client-only and server-only installs

- **Server + modded clients:** full experience.
- **Server only:** seasons + weather simulation + vanilla rain (coarse truth). Clients see vanilla rain; no local
  rendering, wind, or HUD. Server logs a warning that client visuals are unavailable.
- **Client only:** ambient wind (local seed, like FuzziTweaks) and seasonal visuals if a single-player world; on a
  server without the mod, disable authoritative features and show a message. No fake rain.
- **Version mismatch:** protocol version in the handshake; degrade gracefully to season/weather snapshots or vanilla.

### 10.5 Mixin and ASM policy

- Prefer **mixins + Forge events** over class-renaming ASM. SereneSeasons' transformer approach is fragile and hard to
  debug; DS-Legacy's mixin/ownership approach is better.
- Every mixin has:
  - a narrow target and `require = 1` where appropriate,
  - a comment explaining the contract,
  - a unit/game test or a smoke assertion,
  - a fallback if the target is absent (compat classes loaded only when present).
- Hot-path mixins (temperature, rain rendering) must be allocation-free and branch-light.
- Keep a `mixins` package audit test (DS has one) to catch missing `@Unique`/`@Shadow` and accidental package leaks.

---

## 11. Roadmap and milestones

This section is the **current execution roadmap**. Earlier versions of this document used M1–M8 as capability phases
(season clock, seasonal gameplay, wind, localized weather, severe weather, forecast, compatibility, stretch). Those
phases have been superseded by the shipped and planned execution milestones below. Keep detailed subsystem notes in
`docs/subsystems/` and milestone checklists at the repository root `docs/`.

Each milestone must be shippable or testable on its own, and each PR must leave the existing gates green.

| Milestone | Status | Scope |
|---|---|---|
| M0 — Foundation | complete | Proxies, mixins, test harness, debug probe, API skeleton. |
| M1 — Localized weather beta | complete / `0.0.1` | Server-authoritative local rain/snow, truth bridge, storm shape sync, persistence, basic renderer. |
| M2 — Coherent Atmosphere | complete / merged PR #2 | `AtmosphericRuntime`, fronts, pressure, layered wind, moisture, cold pools, convection, snapshots. |
| M3 — Atmosphere You Can See | implemented / experimental | Bounded atmosphere sync, storm modes, lightning/hail, client presentation, production integration. |
| M3.5 — Weather Readability | merged into M3 / experimental | Placeholder cloud bodies, distant shafts, leading-edge bands, visible lightning, wind cues. Manual validation deferred. |
| M4 — Weather Awareness & Organized Convection | M4.1 complete; M4.2 in progress | M4.1 tracking/forecast/observability; M4.2 environment-driven organized convection. |
| M5 — Living Weather Interaction | implemented / experimental; manual validation remaining | Deterministic wetness/chill and wind chill/effective temperature, real-world shelter (solid/glass/leaves), per-player server state with reversible mild movement/mining effects, client sync/HUD/wind audio, optional budgeted snow accumulation/melt (default off), WeatherAPI wind/shelter/exposure queries, `/fw exposure` commands, tests and docs. |
| M6 — Supercells, Rotation and Tornadoes | M6.1 supercell core implemented; M6.2a tornado core implemented; M6.2b jet stream + headless weather app implemented; M6.2c multi-level atmosphere grid + storm feedback implemented; M6.2d land surface, terrain & radiation implemented; M6.2e bounded microphysics/precipitation implemented; M6.2f observed hazards/warnings/verification implemented; M6.3 Minecraft integration implemented (non-destructive); M6.3a lightning backend implemented; M6.3b coupled synoptic/baroclinic dynamics and conservation implemented; M6.3c convective/microphysics fidelity and storm climatology implemented; M6.3d multi-day climate regimes, ocean/land memory and backend season tracker implemented; M6.3e forecasting, verification and assimilation implemented | M6.1 adds vertical wind-profile kinematics, Bunkers motion, bounded mesocyclone rotation/morphology proxies, deterministic splitting, placeholder supercell geometry and awareness/report/commands. M6.2a adds a bounded deterministic tornado core, lifecycle/kinematics, placeholder funnel proxy geometry, persistence/sync and tornado awareness/report/commands. M6.2b adds a bounded configurable meandering/coupled jet stream, synoptic/storm profile integration, `weather.jet` config and the Minecraft-free headless `weatherApp` console/report suite. M6.2c adds an opt-in bounded multi-level grid with boundary-layer/CIN initiation, frontogenesis/jet-streak/thermal-wind/pressure steering and storm-environment feedback plus app presets/diagnostics, with legacy fallback. M6.2d adds opt-in terrain/land-cover/surface-state coupling, solar/cloud radiation, heat-capacity/energy balance, evapotranspiration, snow/albedo and orographic lift/rain-shadow/blocking with app presets/diagnostics. M6.2e adds opt-in bounded hydrometeor microphysics/precipitation coupling, reflectivity/freezing/snow-level diagnostics and app presets. M6.2f adds pure-core observed hazard footprints/swaths, observed-hazard warning lifecycle, storm-only forecast uncertainty windows and forecast/warning verification/hindcast metrics with app presets/diagnostics. M6.3 wires those monitors into the Forge server runtime, version-4 full atmospheric/grid/monitor NBT persistence, observed-warning sirens and `/fw` commands, versioned warning/hazard client sync and HUD/debug presentation; M6.3a adds deterministic storm electrification/charge separation, IC/CC/CG strike targeting/geometry, storm-radius thunder truth during electrification, distance-delayed thunder, vanilla-like CG `EntityLightningBolt` effects and electrified lightning-risk warnings; M6.3b adds opt-in coupled baroclinic wave/cyclone dynamics, conservative flux-form grid transport with an auditable mass/moisture/thermal-energy ledger, and resolved-convection initiation from grid CAPE/CIN/convergence/moisture-flux convergence; M6.3c adds opt-in LP/HP/classic supercell morphology and anvil/outflow/cold-pool/organization coupling, bounded grid hail-size/two-moment-like proxy with environment-coupled precipitation efficiency and storm↔grid↔cold-pool feedback, deterministic seasonal/regime storm-track climatology envelopes with long-run diagnostics, and cyclic tornadogenesis with slanted multi-segment funnel/debris-cloud proxies; M6.3d adds a pure-time backend season tracker foundation (no gameplay/crop/block/HUD/commands/Serene Seasons effect), opt-in deterministic multi-day climate regimes (ENSO/NAO-like, monsoon wet/dry, blocking, jet-regime persistence, storm-track shifts, wet/dry spell memory and seasonal storm-frequency envelopes), opt-in bounded ocean SST/current/heat-transport/land-ocean recycling memory, and opt-in bounded land-memory/surface hydrology (runoff, lateral soil-water, river routing, flood storage/spill, wet/dry spell memory) with optional NBT persistence, WeatherApp preset/schema `m6.3d-weather-app-1` and diagnostics; M6.3e adds opt-in bounded deterministic evolving ensemble forecasts, an observation/analysis-source seam with bounded EK-like assimilation and synthetic model-observation provider, model-output return-period/self-climatology and Brier/CRPS/reliability verification, and forecast-derived predictive probabilistic warnings separate from observed-hazard warnings with optional NBT, WeatherApp `ensemble` preset/schema `m6.3e-weather-app-1`; damage/block/entity gameplay beyond vanilla bolt effects, crop/soil/hunger/fire/block grief and future tornado prediction remain deferred. Out of scope: barometer/siren redesign, crop/soil, hunger/damage/fire/block grief, full 3D CFD/final art. |
| M7 — Stretch | deferred | Advanced clouds, shaders, aurora, wind power, historical weather, deeper gameplay hooks. |

Current M4 planning detail lives in
[`docs/M4_WEATHER_AWARENESS_AND_ORGANIZED_CONVECTION.md`](M4_WEATHER_AWARENESS_AND_ORGANIZED_CONVECTION.md).
M4.1's implementation gate is tracked in
[`docs/M4.1_WEATHER_AWARENESS_CHECKLIST.md`](M4.1_WEATHER_AWARENESS_CHECKLIST.md). M4.2's active gate is
[`docs/M4.2_ORGANIZED_CONVECTION_CHECKLIST.md`](M4.2_ORGANIZED_CONVECTION_CHECKLIST.md). M5's implementation and
manual validation gate is tracked in
[`docs/M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md`](M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md); architecture,
formulas, API and simplifications are in
[`docs/subsystems/exposure.md`](subsystems/exposure.md). M6.1's supercell core gate is tracked in
[`docs/M6.1_SUPERCELL_CORE_CHECKLIST.md`](M6.1_SUPERCELL_CORE_CHECKLIST.md). M6.2a's tornado core gate is tracked in
[`docs/M6.2a_TORNADO_CORE_CHECKLIST.md`](M6.2a_TORNADO_CORE_CHECKLIST.md). M6.2b's jet-stream and headless weather-app
gate is tracked in [`docs/M6.2b_JETSTREAM_WEATHER_APP_CHECKLIST.md`](M6.2b_JETSTREAM_WEATHER_APP_CHECKLIST.md).
M6.2c's multi-level atmosphere grid and storm-feedback gate is tracked in
[`docs/M6.2c_ATMOSPHERE_GRID_CHECKLIST.md`](M6.2c_ATMOSPHERE_GRID_CHECKLIST.md). M6.2d's surface, terrain and radiation
gate is tracked in [`docs/M6.2d_SURFACE_TERRAIN_RADIATION_CHECKLIST.md`](M6.2d_SURFACE_TERRAIN_RADIATION_CHECKLIST.md).
M6.2e's microphysics/precipitation gate is tracked in
[`docs/M6.2e_MICROPHYSICS_PRECIPITATION_CHECKLIST.md`](M6.2e_MICROPHYSICS_PRECIPITATION_CHECKLIST.md).
M6.2f's hazard/warning/verification gate is tracked in
[`docs/M6.2f_HAZARD_WARNING_VERIFICATION_CHECKLIST.md`](M6.2f_HAZARD_WARNING_VERIFICATION_CHECKLIST.md). M6.3's
Minecraft integration gate is tracked in
[`docs/M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md`](M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md) with model details in
[`docs/subsystems/minecraft-integration.md`](subsystems/minecraft-integration.md). Remaining candidate M6.2 backend
milestones (optional M6.2g climate regimes) and backend completion estimates are tracked in
[`docs/M6.2_BACKEND_ROADMAP.md`](M6.2_BACKEND_ROADMAP.md).

### M4.1 — Weather Awareness & Observability

- Track/forecast/query data in `SyncedStorm` and versioned packets.
- Pure `ForecastEngine`, `StormTrack`, `WeatherForecast`, `HazardLevel`.
- Barometer/HUD/warnings for non-opped players; coarse permission-0 tracking.
- Structured `/fw` diagnostics, trace, snapshot inspection.
- Scenario/golden runner with text/CSV/JSON reports in CI.
- **Gate:** forecast honesty under interest management, bounded packets, no-op access, deterministic reports.

### M4.2 — Organized Convection

- Bulk condensate/precipitation budget, loading, evaporation and downdraft.
- Dynamic cold pools and density-current propagation.
- Environment-driven mode evolution with dwell/hysteresis.
- Bow-echo/MCS footprints, line motion and wind-swath tracking.
- **Gate:** deterministic mode sequences, mass closure, bow/MCS goldens, persistence and performance.

Tornadoes and supercell rotation moved beyond M5 and are deferred to M6. Visual art is not an M4 gate; the M3.5
placeholder presentation remains explicitly temporary.

### M5 — Living Weather Interaction

M5 is implemented/experimental as living weather interaction rather than severe storm morphology. Scope:

- deterministic wetness/chill with wind chill and effective temperature;
- real-world shelter classification for solid roofs, glass/greenhouse roofs and leaves, plus nearby heat and
  sunlight drying;
- per-player server-authoritative state with reversible mild movement/mining effects, creative/effects-disabled
  exemptions and `/fw exposure clear`;
- server packet sync, client exposure HUD and shelter-scaled wind audio;
- opt-in, budgeted, config-gated snow accumulation/melt (default off), placing only thin layers in exposed cold
  snow columns and never replacing non-air blocks;
- `WeatherAPI` wind/shelter/exposure queries and `/fw exposure status|sample|clear` commands;
- unit tests and server game tests, plus `docs/CONFIGURATION.md` and `docs/subsystems/exposure.md`.

Explicitly out of scope for M5: barometer/siren warning redesign, supercells/mesocyclone/rotation/hook echoes and
tornadoes (moved/deferred to M6), hunger/direct damage/fire/block grief, crop/soil double-dipping, and full NBT
persistence of player exposure state.

- **Gate:** `./gradlew check`, `./gradlew gameTestServer`, and sequential `./gradlew gameTestClientWorld` on a
  client-capable machine, plus manual in-game validation per
  [`docs/M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md`](M5_LIVING_WEATHER_INTERACTION_CHECKLIST.md#manual-validation).
  Manual validation is the only remaining gate and is not yet recorded as complete.

### M6.1 — Supercell Core

M6.1 is implemented/experimental as a bounded supercell core rather than full severe-weather physics. Scope:

- vertical wind-profile diagnostics, 0-6 km bulk shear/directional turning and Bunkers right/left mover motion;
- `StormRotation` mesocyclone lifecycle with bounded morphology proxies (occlusion, hook echo, RFD notch, wall
  cloud, inflow/outflow and overshooting top);
- deterministic opposite-hand supercell splitting governed by generation, per-storm, cooldown and field-room caps;
- placeholder `SupercellProxyGeometry` boxes layered over existing cloud proxy boxes;
- supercell fields in awareness tracks/reports/commands: `/fw weather status` supercell counts/rotation/stage/splits,
  `/fw track` and `/fw weather track` supercell suffixes, deterministic report text/CSV/JSON and honest paused
  `simulated=false` reporting;
- `weather.supercell` config keys with defaults/ranges documented in `docs/CONFIGURATION.md`.

Assumptions and simplifications: `StormRotation` is a bounded state machine, not a 3D fluid solver; morphology
scalars are proxies and do not alter precipitation; Bunkers motion is scaled and capped like existing drift; split
children inherit lifecycle/environment budget deterministically; geometry is placeholder only, not final art.
`ForecastEngine` keeps straight-line ETA/hazard math and does not forecast splitting or occlusion.

Explicitly out of scope for M6.1: tornadoes, funnels, tornado lifecycle/hazards/damage, barometer/siren warning
redesign, full 3D solver, calibrated microphysics, radar/reflectivity view and final cloud art. These remain
deferred. M6.2a later adds a bounded deterministic tornado core; M6.3 tornado warnings/hazards/damage/gameplay
remain deferred.

- **Gate:** `./gradlew check`, `./gradlew weatherReport`, `./gradlew gameTestServer`, and sequential
  `./gradlew gameTestClientWorld` on a client-capable machine, plus manual/debug checks with
  `/fw weather spawn SUPERCELL`, `/fw weather status`, `/fw track`, `/fw forecast`, `/fw events` and
  `/fw snapshot save|load|diff <name>` (`/fw snapshots` in shorthand notes). Manual validation is **not done** and
  is not claimed complete.

### M6.2a — Tornado Core

M6.2a is implemented/experimental as a bounded, deterministic tornado core rather than full severe-weather physics.
Scope:

- pure tornado state, lifecycle stages, wind-speed EF presentation proxy, bounded motion and placeholder funnel
  proxy geometry (`Tornado`, `TornadoStage`, `TornadoIntensity`, `TornadoMotion`, `TornadoProxyGeometry`);
- deterministic tornadogenesis surrogate (`TornadoForcing`, `Tornadogenesis`, `WeatherSimulation` caps/dwell/
  cooldown/events) with no random stream consumed;
- `SyncedTornado`, snapshot/restore and client tornado mirror/presentation;
- awareness/report/commands: `TornadoTrack`, `TornadoTrackFactory`, `WeatherReport.TornadoRow`, deterministic
  text/CSV/JSON tornado output, `/fw weather status` tornado summary, `/fw track` and `/fw weather track` linked
  tornado diagnostics with honest `simulated=false`, `/fw weather spawn TORNADO` debug helper and `/fw dump`
  tornado rows;
- `weather.tornado` config keys documented in `docs/CONFIGURATION.md`.

Assumptions and simplifications: tornadogenesis is a bounded deterministic surrogate (forcing gates, dwell/
cooldown hysteresis and caps), not calibrated climatology or a 3D vortex solver; tornado lifecycle and motion are
bounded first-order/kinematic proxies; the EF proxy is derived from peak wind speed and is not a damage survey; no
block or entity damage, fire, crop/soil or hunger effects are modeled. There is no future tornadogenesis, path,
ETA or EF prediction, and paused/offscreen tornados or paused parents report `simulated=false` without inventing
an ETA/hazard. Existing `ForecastEngine` storm math is unchanged.

Explicitly deferred in M6.2a: **M6.3** tornado warnings, sirens, hazards,
damage and gameplay. Excluded scope: barometer/siren redesign, crop/soil, hunger/damage/fire/block grief, full 3D
CFD/cloud solver and final art. Manual in-game validation is **not done** and is not claimed complete.

- **Gate:** `./gradlew check`, `./gradlew weatherReport`, `./gradlew gameTestServer`, and sequential
  `./gradlew gameTestClientWorld` on a client-capable machine, plus manual/debug checks with
  `/fw weather spawn TORNADO`, `/fw weather status`, `/fw track [id]`, `/fw weather track [id]`, `/fw forecast`,
  `/fw events`, `/fw dump [text|csv|json]` and `/fw snapshot save|load|diff <name>`. See
  [`docs/M6.2a_TORNADO_CORE_CHECKLIST.md`](M6.2a_TORNADO_CORE_CHECKLIST.md).

### M6.2b — Jet Stream, Synoptic Backend & Weather App

M6.2b is implemented/experimental as a bounded synoptic backend and headless weather-app milestone rather than
full 3D CFD, calibrated forecasting or Minecraft gameplay integration. Scope:

- bounded configurable synoptic jet (`JetStreamConfig`, `JetStreamSample`, `SynopticJetWindSource`) with meandering
  axis, Gaussian envelope, flow direction, wavelength/wave amplitude/phase speed, pressure/low-pressure coupling,
  seasonal/southern/intensity modulation, safe clamps/caps and vertical core weighting;
- `AtmosphericRuntime` integration with time-aware air-mass/front advection, layered wind, `JetAwareAtmosphericProfileFactory`
  vertical coupling, `JetCoupledFrontSource` lift coupling and existing storm kinematics/SRH/Bunkers/supercell/
  tornado/convective pipelines; legacy-equivalent defaults preserve prior behavior;
- `weather.jet` Forge config category mapped into `Config.jetStreamConfig()` and `ServerWeatherRuntime`;
- Minecraft-agnostic `weather.app` package/console using the same `AtmosphericRuntime`, `WeatherSimulation`,
  `ForecastEngine` and `WeatherReport` code: deterministic presets, observer scenario, seed/position/duration/
  horizon/timeline/pause options, key=value knob overrides, effective-config provenance, dashboard text/JSON/CSV
  outputs, honest paused/offscreen/outlook semantics and no future tornado prediction;
- Gradle `weatherApp` smoke task and unit/golden/integration tests covering jet geometry/modulation/coupling, config
  mapping, app determinism/presets/overrides/output validity/honesty, direct-runtime integration and multi-hour
  seasonal progression.

Assumptions and simplifications: the jet is a Gaussian band with sine meander/wave and linear pressure/seasonal
modulation, not a primitive-equation solver; vertical coupling changes wind/shear/SRH/storm response through the
existing diagnostic sounding while temperature/CAPE stay thermodynamic; jet-front coupling scales existing lift
without solving frontogenesis; the app uses a fixed 1 s headless runtime, coarse bounded moisture lattice and
constant `ClimateSource`. No Minecraft boot, block/entity damage, warnings/hazards/gameplay, barometer/siren redesign,
crop/soil, hunger/fire/block grief, final GUI/web frontend, future tornado genesis/path/ETA/EF prediction, full 3D
CFD or final art is added.

Explicitly deferred: **M6.3** warnings, sirens, hazards, damage and gameplay. Manual in-game validation is **not
done** and is not claimed complete.

- **Gate:** `./gradlew check` (575 unit tests, 0 failures), `./gradlew weatherReport`,
  `./gradlew weatherApp` smoke, `./gradlew gameTestServer` (168/168 checks), and sequential
  `./gradlew gameTestClientWorld` (23/23 checks) passed on this branch; plus the checklist's headless CLI/manual
  inspection steps. See [`docs/M6.2b_JETSTREAM_WEATHER_APP_CHECKLIST.md`](M6.2b_JETSTREAM_WEATHER_APP_CHECKLIST.md).
### M6.2c — Multi-Level Atmosphere & Storm–Environment Feedback

M6.2c is implemented/experimental as the bounded backend layer before M6.3 gameplay integration, not a full 3D CFD
solver or calibrated forecast system. Scope:

- opt-in bounded multi-level atmosphere grid (`climate.grid`): `AtmosphereGridConfig`, `BoundaryLayerConfig`,
  `AtmosphereGrid`, `GridBackground`, `GridStormInput`, `GridColumnSample`, `GridDiagnostics`; default 32x32 columns
  x 8 fixed AGL levels (0..9000 m) with hard 64x64x8 cap, temperature/humidity/pressure-perturbation/horizontal and
  vertical wind/cloud-condensate/cold-pool/PBL state, semi-Lagrangian horizontal advection with bounded substeps,
  vertical scalar transport, diffusion, clamps, interpolation/diagnostics and full snapshot/restore;
- boundary-layer and initiation model: diurnal surface heating/cooling, background moisture exchange, PBL-depth mixing,
  friction, capping inversion + CIN + shallow-PBL suppression, configurable `boundary.minInitiationFactor` gating
  automatic/outflow-collision spawning (explicit spawns bypass), gradual cold-pool/moisture/temperature recovery;
- synoptic/frontal refinement: thermal-gradient/deformation frontogenesis with bounded sharpening, jet-streak proxy +
  upper-level divergence feeding vertical motion/front lift, clamped thermal-wind shear coupling into upper wind, and
  pressure-system steering by the shared wind field with speed cap;
- storm–environment feedback: `ClimateConvectiveEnvironment` reads grid wind/moisture/temperature/front lift and
  8-level profile CAPE/CIN/shear inside domain with legacy fallback outside; storm moisture consumption sinks into the
  grid surface; active storms feed cooling, cloud loading, downdraft/vertical motion, radial outflow/downburst wind
  proxy, cold-pool depth/strength, evaporation return and bounded pressure tendency back into grid columns;
- config/legacy: new `weather.grid` and `weather.boundary` Forge categories mapped through `Config.gridConfig()` /
  `Config.boundaryConfig()` into `ServerWeatherRuntime` centered on spawn; `weather.grid.enabled=false` default and
  `ClimateMode.SIMPLE` bypass keep M2–M6.2b behavior/tests unchanged; old snapshot constructors still work and
  nullable `AtmosphereGrid.Snapshot` round-trips when enabled;
- weather app: new `grid`, `capped`, `front`, `feedback` presets (original six remain grid-disabled), `grid.*` and
  `boundary.*` overrides/provenance, report text/JSON `grid`, `boundary`, `gridProfile`, `stormFeedback` sections,
  timeline grid/front/boundary metrics and `atmosphere.csv`/`grid-profile.csv`/`storm-feedback.csv` when enabled,
  schema `m6.2c-weather-app-1`, deterministic outputs and unchanged paused/offscreen/no-tornado-forecast honesty.

Assumptions/simplifications: semi-Lagrangian transport is non-conservative and edge/domain seams exist; boundary
layer is single-column with bounded flux/mixing/friction, not turbulence closure; frontogenesis/thermal wind/jet lift
use simplified Petterssen/centered-gradient/clamped-shear proxies with fixed Coriolis parameter; storm feedback uses
smooth radial influence and bounded relaxations rather than microphysics; grid is authoritative inside domain and
background terms are not double-counted. Out of scope/deferred: **M6.3** Minecraft warnings/sirens/hazards/damage/
gameplay, barometer/siren redesign, crop/soil, hunger/damage/fire/block grief, final GUI/web frontend, full 3D CFD/
cloud microphysics, calibrated climatology/forecasting, future tornado genesis/path/ETA/EF prediction and more
tornado/supercell parameter depth. Manual in-game validation is **not done** and is not claimed complete.

- **Gate:** `./gradlew check` (609 unit tests, 0 failures), `./gradlew weatherReport`, `./gradlew weatherApp`
  smoke + grid preset (10 files), `./gradlew gameTestServer` (168/168), and sequential `./gradlew gameTestClientWorld`
  (23/23) passed on this branch, plus headless app inspection steps. Independent Reviewer APPROVE after fixes. See
  [`docs/M6.2c_ATMOSPHERE_GRID_CHECKLIST.md`](M6.2c_ATMOSPHERE_GRID_CHECKLIST.md) and
  [`docs/subsystems/atmosphere-grid.md`](subsystems/atmosphere-grid.md).

### M6.2d — Land Surface, Terrain & Radiation Coupling

M6.2d is implemented/experimental as a bounded opt-in surface/terrain layer on the M6.2c multi-level grid, not a full
land-surface model, radiative-transfer solver or crop/soil gameplay. Scope:

- `SurfaceType`, `GridSurfaceProperties`, `GridSurfaceProvider` pure seam; `SurfaceConfig` and `TerrainConfig` bounded
  immutable tuning with disabled defaults; `AtmosphereGrid` per-column terrain elevation/slope/land-cover,
  surface/root moisture, snow depth/albedo, radiation/flux diagnostics, orographic lift, rain shadow, blocking and
  precipitation proxy state with finite clamps and snapshot/restore validation;
- surface radiation/energy balance: latitude/season/day solar altitude, cloud shading of shortwave, cloud longwave
  reduction, longwave cooling, land/water/ice heat-capacity factors, sensible/latent flux, evapotranspiration and
  low-level breeze response; legacy boundary-layer heat/moisture flux path remains when surface physics is disabled;
- moisture/snow coupling: warm precipitation wetting, cold snow accumulation, melt/freeze, field-capacity runoff,
  root-zone exchange/recovery and snow-albedo feedback; storm precipitation feedback feeds snow/moisture;
- terrain effects: elevation lapse/pressure/profile-height adjustment, slope classification, upslope orographic
  lift/cloud, downslope rain shadow/drying, low-level blocking/contour steering using the 1 km steering flow for
  orographic forcing, and cloud/precipitation-proxy response;
- config/diagnostics/snapshots: `weather.surface`/`weather.terrain` Forge categories mapped through
  `Config.surfaceConfig()`/`terrainConfig()` into runtime/server; read-only `WorldSurfaceProvider` supplies world
  height and coarse land-cover classification; `GridDiagnostics`, `GridColumnSample`, grid/atmospheric snapshots
  extended with old snapshot compatibility and malformed-state rejection;
- weather app: new `terrain`, `landsea`, `snow`, `radiation` presets, all `surface.*`/`terrain.*` overrides/provenance,
  extended grid/surface/terrain/radiation/snow report/JSON/profile/timeline fields, conditional `surface.csv`
  (11 files for new presets; M6.2c 10; legacy 7), schema `m6.2d-weather-app-1`, deterministic outputs and preserved
  paused/offscreen/no-tornado-forecast honesty.

Assumptions/simplifications: simple sine-altitude solar geometry, single-column thermal response with heat-capacity
factors, bounded linear moisture/snow/runoff/root exchange and albedo proxy, centered-gradient terrain/orographic/
blocking/steering formulas; no terrain shadow/gravity-wave solver, full hydrology, crops/soil gameplay or grid NBT/
client sync. Out of scope/deferred: **M6.3** Minecraft warnings/sirens/hazards/damage/gameplay, barometer/siren
redesign, crop/soil, hunger/damage/fire/block grief, final GUI/web frontend, full 3D CFD/full microphysics, calibrated
climatology/forecasting, future tornado genesis/path/ETA/EF prediction and more tornado/supercell parameter depth.
Manual in-game validation is **not done** and is not claimed complete.

- **Gate:** `./gradlew check` (637 unit tests, 0 failures), `./gradlew weatherReport`, `./gradlew weatherApp`
  (legacy smoke + `terrain`/`landsea`/`snow`/`radiation` presets), `./gradlew gameTestServer` (168/168), and sequential
  `./gradlew gameTestClientWorld` (23/23) passed on this branch, plus headless app inspection steps. See
  [`docs/M6.2d_SURFACE_TERRAIN_RADIATION_CHECKLIST.md`](M6.2d_SURFACE_TERRAIN_RADIATION_CHECKLIST.md) and
  [`docs/subsystems/surface-terrain.md`](subsystems/surface-terrain.md).

### M6.2e — Bounded Cloud/Moisture Microphysics & Precipitation Coupling

M6.2e is implemented/experimental as a bounded opt-in bulk microphysics/precipitation layer on the M6.2c/M6.2d grid,
not a bin microphysics/cloud-resolving solver or operational radar model. Scope:

- `MicrophysicsConfig` disabled-by-default pure tuning (weather.microphysics Forge category/app overrides); grid
  hydrometeor state for cloud liquid/ice, rain, snow and graupel/hail proxies plus column precipitation flux, surface
  rain/snow rate, reflectivity dBZ proxy, freezing/snow level, sub-cloud evaporation and precipitation-efficiency
  proxies; snapshot/restore validation with old constructors preserved;
- deterministic dt-bounded processes: phase partition, autoconversion, accretion/collection, riming/graupel-hail,
  warm melting/cold freezing, sub-cloud evaporation/sublimation (cooling/moistening), one-level-per-update fallout and
  surface routing, freezing/snow-level and reflectivity/precipitation-efficiency diagnostics;
- storm/surface coupling: storm feedback seeds rain/snow hydrometeors instead of direct surface accumulation when
  microphysics is enabled; cloud01 remains total cloud proxy consumed by microphysics; surface rain/snow accumulation
  respects surface/terrain state and SurfaceConfig gain rates; no double counting on disabled defaults;
- weather app: new `warmrain`, `snowice`, `graupel`, `evaporation` presets, microphysics.* overrides/provenance,
  extended grid/microphysics/profile/timeline text/JSON/CSV, schema `m6.2e-weather-app-1`, conditional
  `microphysics.csv` (12 files for new presets; legacy 7/M6.2c 10/M6.2d 11 preserved), deterministic outputs and
  preserved paused/offscreen/no-tornado-forecast honesty.

Assumptions/simplifications: bulk normalized hydrometeor proxies, linear liquid/ice partition, first-order bounded
rates and cumulative/one-level fallout; no bin/multi-moment distributions, aerosols, full ice nucleation, horizontal
hydrometeor advection, operational radar physics or calibrated NWP. Out of scope/deferred: **M6.3** Minecraft
warnings/sirens/hazards/damage/gameplay, barometer/siren redesign, crop/soil, hunger/damage/fire/block grief, final
GUI/web frontend/art, full 3D CFD/full bin microphysics, calibrated forecasting and future tornado genesis/path/ETA/EF
prediction. Manual in-game validation is **not done** and not claimed complete.

- **Gate:** `./gradlew check` (663 unit tests, 0 failures), `./gradlew weatherReport`, `./gradlew weatherApp`
  (legacy smoke + `warmrain`/`snowice`/`graupel`/`evaporation` presets), `./gradlew gameTestServer` (168/168), and
  sequential `./gradlew gameTestClientWorld` (23/23) passed on this branch, plus headless app inspection steps. See
  [`docs/M6.2e_MICROPHYSICS_PRECIPITATION_CHECKLIST.md`](M6.2e_MICROPHYSICS_PRECIPITATION_CHECKLIST.md) and
  [`docs/subsystems/microphysics-precipitation.md`](subsystems/microphysics-precipitation.md).

---

### M6.2f — Hazard, Warning & Forecast Verification Backend

M6.2f is implemented/experimental as pure-core M6.3 preparation under `weather.hazard`, with all backends disabled by
default:

- `HazardConfig`/`HazardMonitor`/`ObservedHazard`: deterministic observed/current footprints/swaths derived from
  existing storm/tornado/lightning/grid state without duplicate physics for tornado track, downburst/straight-line wind,
  hail, heavy-rain/flash-flood index and lightning risk; bounded finite geometry/severity/duration/expiry, paused/
  offscreen rejection, deterministic caps/expiry and snapshot/restore validation;
- `WarningConfig`/`WarningMonitor`/`WarningAlert`: observed-hazard-only warning lifecycle with types matching hazard
  types, severity/confidence, polygon/radius geometry, issue/update/expire, per-source cooldowns/transitions and
  bounded retention; never forecasts future tornado genesis/path/intensity/EF/ETA and never invents paused warnings;
- `VerificationConfig`/`ForecastUncertaintyEngine`/`VerificationMonitor`/`VerificationSummary`: deterministic
  storm-only arrival/range/ETA/bearing uncertainty windows/cones around the unchanged `ForecastEngine`, ordered
  `min<=nominal<=max`, unknown ETA preserved for paused/offscreen/receding tracks, and forecast/warning verification/
  hindcast metrics (lead time, ETA/range error, false-alarm/miss, Brier/MAE summaries) with deterministic replay;
- Forge categories `weather.hazards`/`weather.warnings`/`weather.verification` mapped to pure configs with safe
  clamps/defaults and disabled legacy fallback; additive snapshots with old constructors preserved;
- weather app: new `hazards` and `verify` presets plus `hazard.*`/`warning.*`/`verification.*` overrides, extended
  text/JSON (`hazards`/`warnings`/`uncertainty`/`verification`) and conditional `hazards.csv`/`warnings.csv`/
  `verification.csv`, schema `m6.2f-weather-app-1`; new presets write 15 files while legacy 7/M6.2c 10/M6.2d 11/
  M6.2e 12 counts are preserved; paused/offscreen `simulated=false`, no invented ETA and no future tornado prediction
  remain enforced.

Assumptions/simplifications: hazard footprints are bounded proxies, warning polygons are padded hazard capsules/boxes,
uncertainty uses a fixed small deterministic perturbation set, and verification metrics are simple deterministic event/
MAE/Brier summaries without calibrated skill scores. Out of scope/deferred: **M6.3** Minecraft
warnings/sirens/hazards/damage/gameplay, barometer/siren redesign, crop/soil, hunger/damage/fire/block grief, final
GUI/web frontend/art, full 3D CFD/full bin microphysics, calibrated NWP/operational radar and future tornado
genesis/path/ETA/EF prediction. Manual in-game validation is **not done** and not claimed complete.

- **Gate:** `./gradlew check` (697 unit tests, 139 test classes, 0 failures; Spotless/Checkstyle/JaCoCo pass),
  `./gradlew weatherReport`, `./gradlew weatherApp` (legacy smoke + `hazards`/`verify` presets), `./gradlew
  gameTestServer` (168/168 checks), sequential `./gradlew gameTestClientWorld` (23/23 checks), independent Reviewer
  APPROVE and PR CI checks. See
  [`docs/M6.2f_HAZARD_WARNING_VERIFICATION_CHECKLIST.md`](M6.2f_HAZARD_WARNING_VERIFICATION_CHECKLIST.md) and
  [`docs/subsystems/hazards-warnings-verification.md`](subsystems/hazards-warnings-verification.md).

---

### M6.3 — Minecraft Integration (non-destructive runtime, persistence, alerts, sync and HUD)

M6.3 is implemented/experimental as the first Minecraft-integration milestone after M6.2f, keeping all M6.2f switches
disabled by default and avoiding block/entity damage, block grief, crop/soil/hunger/fire gameplay and barometer/siren
redesign. Scope:

- server runtime: `WeatherMonitorRuntime` (Minecraft-free owner) wired into `ServerWeatherRuntime` from existing
  `Config.hazardConfig()`/`warningConfig()`/`verificationConfig()`, ticked deterministically after atmosphere advance
  from current storms/tornadoes/lightning and first-observer grid proxies; no-observer/offscreen ticks pass no
  storms/strikes and never invent hazards/warnings; exposes active/retained hazards/warnings, verification
  summary/records/snapshots and status counts;
- persistence: `WeatherSavedData` version-4 NBT preserves v1-v3 compatibility and stores full `AtmosphericSnapshot`
  (air masses, explicit/derived fronts, pressure systems, moisture grid, full simulation and optional M6.2c/d/e grid
  snapshot arrays) plus M6.2f hazard/warning/verification snapshots through compact bounded `WeatherNbtCodec`; malformed
  optional sections fall back independently with warnings and `ServerWeatherRuntime` restores full state or falls back
  safely;
- sirens/commands: `SirenWarningService`/`BlockSiren` consume active observed warnings when `weather.warnings` is enabled
  (bounded range/message/cooldown) while legacy storm siren behavior is unchanged when disabled; `/fw hazards`,
  `/fw warnings`, `/fw verification` and improved status/tab-completion expose observed hazards, warning history,
  verification metrics/records and monitor state with server-side read-only diagnostics and existing operator-gating
  for mutations;
- client sync/HUD: versioned `MessageWarningSync` (id 4) sends bounded dimension-scoped active warnings/hazards
  (polygon/radius/severity/state/confidence/expiry/source/summary) via `CommonProxy`/`ClientProxy` into
  `ClientWeatherState`; local expiry clock prunes stale entries, dimension mismatch/CLEAR/disconnect/weather-clear
  cleanup prevents invented warnings, `WeatherHudRenderer` renders warning banners/lists independently of barometer
  pinning/storm activity, and `ClientWeatherState.debugWarningLines` exposes debug visibility.

Assumptions/simplifications: server monitor tick uses first observer for grid proxies/verification coordinates;
siren warning selection uses center/radius coverage against `sirenRadiusBlocks + warning.radiusMeters` plus the
existing per-siren WarningThrottle; client expiry is a presentation clock until the next 10-tick snapshot; NBT grid
arrays use compact bounded int-array double-bit encoding and optional sections fall back independently. Out of
scope/deferred: block/entity damage, block grief, crop/soil, hunger/fire/block grief, barometer/siren redesign, final
GUI/web/art, full 3D CFD/full bin microphysics, calibrated NWP/operational radar, future tornado
genesis/path/ETA/EF prediction and M6.2g climate regimes. Manual in-game validation remains unrecorded and not claimed.

- **Gate:** `./gradlew check` (727 unit tests, 143 test classes/files, 0 failures; Spotless/Checkstyle/JaCoCo pass),
  `./gradlew weatherReport`, `./gradlew weatherApp` legacy smoke + relevant presets, `./gradlew gameTestServer`
  (177/177 checks), sequential `./gradlew gameTestClientWorld` (26/26 checks), independent Reviewer APPROVE and PR
  CI checks. See
  [`docs/M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md`](M6.3_MINECRAFT_INTEGRATION_CHECKLIST.md) and
  [`docs/subsystems/minecraft-integration.md`](subsystems/minecraft-integration.md).

---

### M6.3a — Lightning Backend & Electrification

M6.3a is implemented/experimental as the lightning-focused follow-up on branch
`feature-M6.3a-lightning-backend` (cut from M6.3 integration). It replaces the old mature-storm timer/center-strike
placeholder with a pure-core deterministic electrification and strike core plus Minecraft presentation/gameplay hookup:

- `weather.lightning`: `LightningConfig` bounded tuning, `LightningType` (IC/CC/CG), `ElectrificationState` charge/
  dipole/separation/flash state, `LightningModel` hysteresis/onset/shutdown/flash cadence driven by updraft, hail/
  grid-graupel microphysics proxy, instability and moisture, `LightningFlashRequest`, bounded channel/branch geometry
  (`LightningPoint`/`LightningBranch`), optional `LightningTargetProvider`, deterministic `LightningStrikeFactory`
  with inside-storm spatial targeting and `LightningAudioDelay`;
- `Storm`/`WeatherSimulation` integration: electrification state and getters, flash consumption, typed counters/ids,
  resident cap, microphysics graupel coupling (`StormEnvironment.graupelProxyAt`), snapshot/restore including
  electrification and active strike geometry, persisted in `WeatherSavedData` v4/legacy optional keys;
- thunder/hazard honesty: active simulated electrified storms broadcast thundering truth (`thunderStrength=1`) across
  their radius for the entire electrified period (not only around strikes), with client mirror; `HazardMonitor`
  derives `LIGHTNING_RISK` from current electrified storm footprints (legacy standalone-strike circles retained);
  paused/offscreen storms do not invent strikes/thunder; warnings remain observed/current-hazard-only;
- Minecraft integration: `weather.lightning` Forge category + `Config.lightningConfig()`, `WorldLightningTargetProvider`
  (entity/high-ground/configurable conductor tokens, never out-of-storm), vanilla `EntityLightningBolt` spawn for CG
  when `Enable Lightning Gameplay Effects` is true (vanilla fire/damage/entity effects under world rules/difficulty;
  IC/CC cloud-only), extended client sync/codec with storm electrification and bounded channel/branch geometry,
  geometry renderer and distance-delayed custom thunder, `/fw lightning` and weather-status diagnostics;
- WeatherApp: `lightning` preset, all `lightning.*` knobs/provenance, `lightning` summary/notes in text/JSON, schema
  `m6.3a-weather-app-1`, new preset 15-file output, deterministic/zero-strike pause/override checks.

Assumptions/simplifications: bounded deterministic electrification proxy (no electrostatic/leader-step solver),
uniform in-storm target sampling before optional entity/terrain/conductor refinement, fixed IC/CC/CG weights,
vanilla bolt behavior governed by world gamerules/difficulty, custom thunder delay capped at 12 s. Out of
scope/deferred: calibrated lightning climatology, custom lightning-rod block, pre-strike prediction, additional
destructive/gameplay systems beyond vanilla bolt effects, full CFD/bin microphysics/NWP and future tornado prediction.
Manual in-game validation remains unrecorded and unclaimed.

- **Gate:** `./gradlew check`, `./gradlew weatherReport`, `./gradlew weatherApp` legacy + `lightning` and existing
  presets, `./gradlew gameTestServer`, sequential `./gradlew gameTestClientWorld`, independent Reviewer APPROVE and PR
  CI checks. See [`docs/M6.3a_LIGHTNING_BACKEND_CHECKLIST.md`](M6.3a_LIGHTNING_BACKEND_CHECKLIST.md) and
  [`docs/subsystems/lightning.md`](subsystems/lightning.md).

### M6.3b — Coupled Synoptic/Baroclinic Dynamics and Conservation

M6.3b is implemented/experimental on branch `feature-M6.3b-synoptic-baroclinic-conservation` (cut from main
`39c0013`, which includes M6.3/M6.3a). It addresses the realism/model debt notes: analytic/kinematic synoptic
features without a baroclinic lifecycle, non-conservative grid transport without a budget ledger, and timer-based
storm initiation rather than resolved instability/convergence/moisture-driven convection.

- Coupled dynamics: opt-in `SynopticDynamicsConfig`/`BaroclinicModel`/`SynopticCoupledWindSource` couple jet,
  thermal wind, fronts, air masses and pressure systems through bounded thermal advection, pressure tendencies,
  frontogenesis/occlusion/dissipating/dissipated lifecycle, bounded air-mass exchange and wind feedback; finite
  per-wave diagnostics, deterministic snapshot/NBT (`baroclinic` optional compound) and disabled legacy defaults.
- Conservative transport/ledger: opt-in `ConservationConfig`/`GridBudgetLedger` with normalized dry-air density and
  flux-form finite-volume transport of temperature/humidity/cloud/hydrometeor proxies, explicit boundary flux and
  signed numerical dissipation; normalized mean-column mass/moisture/thermal-energy ledger spanning surface,
  microphysics/condensate, storm handoff, synoptic exchange and resolved-convection handoff; closed/open-boundary
  closure diagnostics/tests and optional grid snapshot persistence.
- Resolved convection: opt-in `ResolvedConvectionConfig` computes grid CAPE/CIN, low-level convergence, moisture-flux
  convergence, moisture, lift and bounded score; deterministic sorted/throttled/cooldown candidates spawn bounded
  mode/intensity storms in `WeatherSimulation`, debit grid moisture/thermal energy with ledger handoff and expose
  diagnostics; disabled configs preserve legacy timer spawning.
- Config/WeatherApp/docs/tests: Forge categories `weather.synoptic`/`weather.conservation`/`weather.convection`;
  WeatherApp `baroclinic` preset, `synoptic.*`/`conservation.*`/`resolved.*` knobs/provenance, `m63b` text/JSON
  summary, conditional `baroclinic.csv`/`conservation.csv`, schema `m6.3b-weather-app-1`; unit/integration/
  persistence/performance tests and subsystem/checklist docs.

Assumptions: all three features are bounded deterministic proxies disabled by default; baroclinic lifecycle is not a
primitive-equation/QG solver, transport uses normalized density/fixed layer weights and donor-cell fluxes, resolved
convection is column-diagnostic/scoring rather than cloud-resolving; ledger units are normalized model inventories,
not calibrated SI mass/joules. Out of scope/deferred: full primitive-equation/CFD/NWP solver, full radiative
transfer, bin/multi-moment microphysics, data assimilation, Minecraft gameplay/damage/block changes beyond existing
hooks, UI redesign, calibrated operational forecasts and future tornado prediction. Manual in-game validation remains
unrecorded and unclaimed.

- **Gate:** `./gradlew check`, `./gradlew weatherReport`, `./gradlew weatherApp` legacy + `baroclinic` and existing
  presets, `./gradlew gameTestServer`, sequential `./gradlew gameTestClientWorld`, independent Reviewer APPROVE and
  PR/CI. See [`docs/M6.3b_SYNOPTIC_BAROCLINIC_CONSERVATION_CHECKLIST.md`](M6.3b_SYNOPTIC_BAROCLINIC_CONSERVATION_CHECKLIST.md)
  and [`docs/subsystems/baroclinic-conservation.md`](subsystems/baroclinic-conservation.md).

### M6.3c — Convective/Microphysics Fidelity and Storm Climatology

M6.3c is implemented/experimental on branch `feature-M6.3c-convective-microphysics-climatology` (cut from main
`fa292b6`, which includes M6.3/M6.3a/M6.3b). It advances the bounded deterministic storm/microphysics/tornado layers
while keeping all new behavior opt-in and preserving legacy/M6.3b defaults.

- Storm morphology/subtypes: opt-in `StormFidelityConfig` supplies LP/classic/HP supercell subtype behavior with
  distinct anvil/outflow/overshooting-top/cold-pool/updraft/rotation/precipitation diagnostics, MCS/bow/squall
  cold-pool/outflow/updraft organization coupling, sync/snapshot/NBT persistence and status/WeatherApp reporting.
- Microphysics fidelity: opt-in `MicrophysicsConfig` fidelity adds deterministic bounded hail mass/number/mean+max
  diameter proxy (not bin microphysics), precipitation efficiency coupled to cloud/updraft/humidity/downdraft/CAPE,
  anvil/outflow detrainment and storm↔grid↔cold-pool feedback (graupel/hail seeding and downdraft/cold-pool response),
  all finite/bounded/persisted.
- Storm-track climatology: opt-in `StormClimatologyConfig`/`StormClimatologyModel` exposes reproducible deterministic
  seasonal/regime envelopes for storm-type mix (incl. LP/HP/classic shares), initiation frequency, intensity/hail/
  tornado propensities, preferred motion/track statistics and long-run diagnostics through simulation, persistence,
  `/fw weather status` and WeatherApp text/JSON/CSV. Design-level proxy only — no observational data, NWP or
  operational skill.
- Tornado fidelity: opt-in cyclic tornadogenesis occlusion→new-cycle handoff with scaled cooldown/cycle cap,
  LP/HP/classic forcing scales and bounded occlusion/vortex-core/debris-cloud/tilted multi-segment funnel proxy
  diagnostics; snapshot/sync v2/report compatibility; no damage physics or CFD solver.
- Config/persistence/app/docs/tests: `weather.fidelity`, `weather.climatology` and microphysics fidelity knobs
  disabled by default; optional backward-compatible NBT fields; WeatherApp `climatology` preset, `fidelity.*`/
  `climatology.*`/`microphysics.*` overrides, `m63c` summary, conditional `fidelity.csv`/`climatology.csv` and schema
  `m6.3c-weather-app-1` preserving prior preset file counts when off.
- Explicitly out of scope/deferred: full multi-moment/bin microphysics, CFD/vortex/cloud-resolving solver, operational
  NWP/radar/data assimilation, real historical storm-track datasets, calibrated operational climatology/forecast
  skill, damage physics, Minecraft block/entity damage or block grief, UI redesign and future tornado prediction.
  Manual in-game validation remains unrecorded and unclaimed.
- **Gate:** `./gradlew check`, `./gradlew weatherReport`, `./gradlew weatherApp` legacy + relevant new/existing
  presets, `./gradlew gameTestServer`, sequential `./gradlew gameTestClientWorld`, independent Reviewer APPROVE and
  PR/CI. See [`docs/M6.3c_CONVECTIVE_MICROPHYSICS_CLIMATOLOGY_CHECKLIST.md`](M6.3c_CONVECTIVE_MICROPHYSICS_CLIMATOLOGY_CHECKLIST.md)
  and [`docs/subsystems/convection-microphysics-climatology.md`](subsystems/convection-microphysics-climatology.md).

### M6.3d — Multi-day Climate Regimes, Ocean/Land Memory and Backend Seasons

M6.3d is implemented/experimental on branch `feature-M6.3d-climate-regimes-ocean-land-memory` (cut from main
`5acc584`, which includes M6.3/M6.3a/M6.3b/M6.3c). It advances the bounded deterministic climate/land/ocean backend
while keeping every new physics switch opt-in and preserving legacy/M6.3c defaults.

- Backend seasons: pure deterministic `SeasonTracker`/`Season`/`SeasonState`/`Snapshot` mapping time and hemisphere to
  season index/name/progress, year, smooth seasonal phase and temperature/humidity factors; exposed through
  `ClimateProvider` and `AtmosphericRuntime` APIs/status and WeatherApp as a core foundation only — no gameplay, crop,
  block, HUD, command or Serene Seasons integration.
- Multi-day climate regimes: opt-in `ClimateRegimeConfig`/`ClimateRegimeModel` deterministic seed/config/time/season
  envelopes for ENSO/NAO-like modes, monsoon-like wet/dry seasonal regime, blocking, jet-regime persistence,
  storm-track shifts, wet/dry spell memory and seasonal storm-frequency envelopes, with bounded stateful relaxation,
  grid forcing, storm frequency/motion coupling, diagnostics and optional snapshot/NBT persistence.
- Ocean memory/coupling: opt-in `OceanMemoryConfig` + `AtmosphereGrid` per-column bounded SST anomalies, ocean
  current/heat-transport proxies and land-ocean moisture recycling coupled into surface/grid humidity/temperature/
  moisture processes, finite/bounded/persisted.
- Land memory/hydrology: opt-in `HydrologyConfig` + `AtmosphereGrid` bounded runoff, lateral soil-water transport,
  deterministic river routing, flood storage/spill and local wet/dry spell memory; finite/bounded/persisted; no
  Minecraft block/fluid/damage/crop/soil gameplay.
- Config/persistence/app/docs/tests: `weather.regimes`/`weather.ocean`/`weather.hydrology` disabled by default;
  backward-compatible optional NBT; WeatherApp `regimes` preset, overrides/provenance, `m63d` summary/notes,
  conditional `regimes.csv`/`ocean.csv`/`hydrology.csv`, schema `m6.3d-weather-app-1` preserving existing preset file
  counts; unit/integration/persistence/performance/game-test coverage and docs updates.
- Explicitly out of scope/deferred: full Serene Seasons cleanroom/features and season gameplay/crop/block/GUI/command
  integration, full ocean/CFD/PDE/NWP solver, observational data assimilation, calibrated operational forecasts, real
  bathymetry/current/reanalysis datasets, Minecraft block/fluid/damage/crop/soil gameplay, UI redesign and future
  tornado prediction. Manual in-game validation remains unrecorded and unclaimed.
- **Gate:** `./gradlew check`, `./gradlew weatherReport`, `./gradlew weatherApp` legacy + `regimes` and existing
  presets, `./gradlew gameTestServer`, sequential `./gradlew gameTestClientWorld`, independent Reviewer APPROVE and
  PR/CI. See [`docs/M6.3d_CLIMATE_REGIMES_OCEAN_LAND_MEMORY_CHECKLIST.md`](M6.3d_CLIMATE_REGIMES_OCEAN_LAND_MEMORY_CHECKLIST.md)
  and [`docs/subsystems/climate-regimes-ocean-hydrology.md`](subsystems/climate-regimes-ocean-hydrology.md).

### M6.3e — Forecasting, Verification and Assimilation

M6.3e is implemented/experimental on branch `feature-M6.3e-forecast-verification-assimilation` (cut from main
`f09ec80`, which includes M6.3d). Pure backend/core only with all new behavior opt-in and disabled defaults preserving
legacy/M6.3d outputs.

- Ensemble forecasting: opt-in `EnsembleForecastConfig`/`EnsembleForecastModel` bounded deterministic evolving member
  perturbations, spread/covariance/probability diagnostics and snapshot; no NWP/PDE or future tornado prediction.
- Assimilation seam/cycle: `ObservationProvider` seam, deterministic `SyntheticModelObservationProvider`, bounded
  EK-like `AssimilationCycle` with innovation/covariance/spread gating, diagnostics and optional NBT persistence; no
  real observational/reanalysis/NWP data bundled.
- Verification/self-climatology: `ReturnPeriodClimatology` (model-output-only return levels), `ProbabilisticForecastVerifier`
  (Brier/CRPS/reliability/calibration error) and `ForecastAssimilationRuntime` orchestration; self-consistency honesty.
- Predictive warnings: opt-in `PredictiveWarningConfig`/`PredictiveWarning`/`PredictiveWarningMonitor` forecast-derived
  probabilistic lifecycle separate from observed-hazard warnings; pure backend only, no Minecraft siren/HUD/commands,
  never Tornado hazard type or future tornado prediction.
- Config/persistence/app/docs/tests: `weather.ensemble`/`assimilation`/`calibration`/`predictive` (disabled defaults),
  optional `m63e` NBT, status/status diagnostics, WeatherApp `ensemble` preset/knobs/provenance/`m63e` summary/CSV/schema
  `m6.3e-weather-app-1` preserving existing preset counts; tests/docs/gates/Reviewer/PR.
- Out of scope: real observational/reanalysis datasets, real-world calibrated operational NWP/EnKF, full PDE/CFD
  solver, Minecraft protocol/renderer/HUD/siren/command/gameplay integration, damage/block/crop/soil gameplay, UI
  redesign and future tornado prediction. Manual in-game validation remains unrecorded.
- **Gate:** `./gradlew check`, `./gradlew weatherReport`, `./gradlew weatherApp` legacy + `ensemble` and existing
  presets, `./gradlew gameTestServer`, sequential `./gradlew gameTestClientWorld`, independent Reviewer APPROVE and
  PR/CI. See [`docs/M6.3e_FORECAST_VERIFICATION_ASSIMILATION_CHECKLIST.md`](M6.3e_FORECAST_VERIFICATION_ASSIMILATION_CHECKLIST.md)
  and [`docs/subsystems/forecast-verification-assimilation.md`](subsystems/forecast-verification-assimilation.md).

### M6.3f — Integration/Scale Gaps around the Weather Itself

M6.3f is implemented/experimental on branch `feature-M6.3f-integration-scale-gaps` (cut from main `e81f0f3`; subagent config commit `c351436` included). It adds opt-in bounded full grid-cell client sync (ROI/throttled FULL/SPARSE/DELTA, hard caps, client per-dimension cache/cleanup), chunk-aware multi-dimension climate domains (lazy regions, bounded blending, analytic edge fallback, chunk/border/budget guards, server adapter) and 64x64 grid NBT persistence scale validation with optional sparse v4-compatible encoding and telemetry. Disabled defaults preserve legacy/M6.3e behavior and preset counts. Deferred: full renderer/UI redesign, destructive gameplay, CFD/PDE/NWP solver, unbounded cell sync every tick. Manual in-game validation not done. See checklist/subsystem docs.

### M6.3g — Testing Gaps, Long-Horizon Stress and Spatial Observability

M6.3g is implemented/experimental on branch `feature-M6.3g-testing-gaps`. It adds seed-corpus/property-fuzz sweeps, conservation-ledger invariants, multi-day regime/climatology/return-period tests, a 3-Minecraft-day all-systems coupled run with repeated full v4 NBT save/load cycles, HUD presentation goldens and opt-in per-slot 5x5 spatial snapshots (`--spatial-snapshots`, `spatial_timeline.csv`, schema `m6.3g-weather-app-1`). It fixed unbounded `Front` lifetime NBT persistence exposed by long-horizon cycles. Deferred/non-claims: real-observation/reanalysis/NWP calibration, global conserving CFD/PDE, pixel/visual assertions, manual in-game validation (not done). See `docs/M6.3g_TESTING_GAPS_CHECKLIST.md`.

---

## 12. Test and performance plan

> This section preserves the original capability-phase test plan. Some planned class names below were superseded by
> the execution-track packages. Current implemented suites and milestone gates are listed in the milestone checklists;
> use this section for coverage intent and future test targets, not as a current class inventory.

### 12.1 Unit tests (no Minecraft)

- `core/math`: noise determinism/range/continuity; gradient correctness; hash distribution; interpolation.
- `WindAdvection`: never overshoots, preserves faster momentum, zero response is identity.
- `WindClimate`: calm bias, gust envelope, weather multiplier, monotonic clock.
- `SeasonTime`: sub-season/season/tropical mapping at boundaries; cycle wrap; day math.
- `ClimateSampler`: seasonal offset, lapse rate, tropical override, cache invalidation (with a fake world).
- `WeatherField`: falloff, max-combine, wind vector sum, sampling at edges, empty field.
- `WeatherSystem`: moisture budget, lifecycle transitions, deterministic evolution with a fixed seed.
- `WeatherTruth`: truth table for AREA_MAX/REGION_AVERAGE/VANILLA/DEFERRED; positional query results.
- `Forecast`: determinism, confidence decay, type/temperature ranges.
- Config parsing: defaults, invalid values, unknown keys, presets, migration.
- NBT: round trip, version migration, corrupt data fallback.

### 12.2 Game/server tests

- Season persistence across save/reload; sleep; offline progress.
- Weather system spawn/move/despawn; persistence; merge; no duplicate IDs.
- Vanilla truth: `isRaining` transitions, cauldron fill, snow placement, crop growth event.
- Dimension policy: Nether/End `NONE`; custom dimension `STATIC`.
- Commands: console and player variants; permissions.
- Network: packet round trip, version mismatch, off-thread apply.

### 12.3 Client smoke tests

- Launch a flat world, force rain/snow, run 200+ frames: no GL errors, no exceptions, owner is correct.
- Fog: verify NotFine interaction (near fog percentage, terrain fog off).
- Particles: wind on/off, class filters, no runaway counts.
- Colour transition: sub-season change re-bakes without a freeze.
- Shader pack (Iris) smoke: no crash, no double rain.

### 12.4 Performance budgets

| Area | Budget | Measurement |
|---|---|---|
| Server season tick | <0.02 ms/tick | `/fw perf` timer |
| Server weather tick | <0.2 ms/tick typical, <1 ms peak | system count + tick timer |
| Server wind | <0.05 ms/tick | snapshot sampling |
| Client wind particles | <0.15 ms/tick for 2,000 particles | timer |
| Client column cache | <0.1 ms/frame for 441 columns | cache hit ratio |
| Client weather render | <0.5 ms/frame | GPU/CPU timer |
| Network | <4 KB/s normal, <10 KB/s severe | packet counters |
| Memory | <8 MB for systems/caches | heap snapshot |

Rules:

- No per-frame `getBiomeGenForCoords` outside the column cache.
- No allocation in per-particle/per-column loops (use reusable samples).
- No unbounded lists: systems, particles, columns, and pending events all have caps.
- Adaptive quality: if the particle budget is exceeded, skip far particles first; if the server tick exceeds budget,
  reduce system count/rate.

### 12.5 Test harness references

DS-Legacy's `docs/CODEBASE-ANALYSIS.md` and its test/game-test/smoke harness are a good model. We do not need to copy
it, but we should adopt the same categories: pure unit tests for logic, game tests for persistence/behavior, client
smoke for rendering/ownership, and a performance gate for the tick budget.

---

## 13. Risks and open questions

### Risks

| Risk | Impact | Mitigation |
|---|---|---|
| Vanilla global rain contract cannot be made fully local | Medium | AREA_MAX + positional patches + document limits; defer mode |
| Mixin conflicts with biome/renderer mods | High | Narrow mixins, compat classes, ownership matrix, test matrix |
| Season temperature hook is hot and causes lag | High | Cache aggressively; measure; avoid allocations; fallback to vanilla if over budget |
| GTNH pack has hundreds of biomes/crops | Medium | Tag/registry-driven defaults; JSON overrides; don't ship stale lists |
| Localized weather feels random/unfair | Medium | Forecast, warnings, upwind spawn, deterministic opportunity, shelter |
| Two weather simulators fight | High | Detect and defer; never run both by default |
| Client without server mod sees wrong weather | Medium | Coarse truth / vanilla fallback; clear messaging |
| Save corruption or lost storms | Medium | `MapStorage`, versioned NBT, single backup rotation, corrupt-system drop |
| Scope creep (sounds, aurora, footsteps) | High | Strict 1.0 scope; atmosphere only where it serves weather/seasons |
| CC BY-NC-ND contamination | Legal | No code/data copying; provenance notes; independent implementation |

### Open questions

- **Q1:** Global rain flag near players vs any system in the dimension? (Recommendation: near players.)
- **Q2:** Per-player sky tint vs global sky value? (Recommendation: global max + client overlay later.)
- **Q3:** Pause the season clock when no players are online? (Recommendation: configurable, default pause.)
- **Q4:** Weather system radius/count defaults? (Recommendation: 96–384 radius, 3–8 near players, max 16.)
- **Q5:** Angelica instanced weather provider in 1.0 or later? (Recommendation: later; defer in 1.0.)
- **Q6:** Default preset `IMMERSIVE` vs `MILD`? (Recommendation: `IMMERSIVE`.)
- **Q7:** Should wind push dropped items/boats by default? (Recommendation: items yes, players/boats no.)
- **Q8:** Snow accumulation default on? (Recommendation: cosmetic on, terrain change off.)
- **Q9:** Do we integrate SereneSeasons' API when installed, or require removal? (Recommendation: detect and disable
  our seasons; no dual calendars.)
- **Q10:** Season length default (7 days/sub-season) for GTNH pacing? (Recommendation: 7, configurable; a 12-day
  option for long packs.)
- **Q11:** Should seasons affect mob spawning? (Recommendation: no in 1.0; API hook later.)
- **Q12:** Should weather be able to start while all players are indoors? (Recommendation: yes, but no effects until
  exposed; warnings only if configured.)

---

## Appendix A — reference file map

### A.1 DynamicSurroundings-Legacy (`DS:`)

| File | Role |
|---|---|
| `client/EnvironStateHandler.java` | Per-tick immutable environment snapshot; conditions string |
| `client/EnvironmentSnapshot.java` | Immutable client state (biome, dimension, conditions) |
| `client/weather/WeatherBackend.java` | Renderer ownership matrix |
| `client/weather/Weather.java` | Intensity enum, textures, sound levels |
| `client/weather/StormRenderer.java` | Rain/snow/dust quads, column loop |
| `client/weather/StormSplashRenderer.java` | Splash particles |
| `client/weather/WeatherColumnCache.java` | 20-tick column cache |
| `client/fog/FogEffectHandler.java` | Fog composition entry point |
| `client/fog/*Calculator.java` | Biome/weather/morning/haze fog |
| `compat/notfine/NotFineBridge.java` | Downfall distance / near fog |
| `compat/angelica/*` | Instanced weather provider bridge |
| `server/WorldHandler.java` | Per-dimension rain intensity replacement |
| `data/DimensionEffectData.java` | Persisted rain intensity, aurora data |
| `data/DimensionEffectDataFile.java` | `MapStorage` wrapper |
| `data/BiomeRegistry.java`, `data/BlockRegistry.java`, `data/DimensionRegistry.java` | JSON registries |
| `ModOptions.java`, `util/ConfigProcessor.java` | Config schema/GUI |
| `docs/CODEBASE-ANALYSIS.md` | Bug/perf/compat register; test strategy |

### A.2 Weather-Legacy (`WX:`)

| File | Role |
|---|---|
| `weathersystem/storm/StormObject.java` | Storm state, lifecycle, moisture, snow, sync |
| `weathersystem/storm/WeatherTypes.java` | Fujita-calibrated storm configs |
| `weathersystem/storm/TornadoHelper.java` | Tornado entity/block interaction |
| `weathersystem/WeatherManagerBase.java` | Storm list, wind, fog residue, persistence |
| `weathersystem/WeatherManagerServer.java` | Sync rates, sim-box culling, spawn logic |
| `weathersystem/WeatherManagerClient.java` | Client storm mirror |
| `weathersystem/wind/WindManager.java` | Priority wind (event/gust/global) |
| `weathersystem/fog/WeatherFogResidue.java` | Lingering fog volumes |
| `client/SceneEnhancer.java` | Rain/snow particles, overcast, sky control |
| `client/entity/particle/*` | Custom rain/snow/waterfall particles |
| `EventHandlerFML.java` | Client rain strength override, dimension sync |
| `config/ConfigMisc.java` | Full config surface incl. `overcastMode` |
| `ServerTickHandler.java` | Per-dimension managers, player sync |
| `block/*` | Anemometer, vane, deflector, forecast, siren, weather machine |
| `ANALYSIS.md` | Feature suggestions and known gaps |

### A.3 FuzziTweaks (`FT:`)

| File | Role |
|---|---|
| `common/util/wind/WindNoise.java` | Deterministic value noise + analytic gradient |
| `common/util/wind/WindClimate.java` | Prevailing direction, speed, gust envelope |
| `common/util/wind/WindField.java` | Curl turbulence from fBm potential, drift |
| `common/util/wind/WindAdvection.java` | Bounded wind push |
| `common/util/wind/WindDimensionFilter.java` | Allow/deny dimension list |
| `client/wind/WindRuntime.java` | Client glue, wind clock, seed, debug |
| `mixins/early/EffectRendererMixin.java` | Wrap `updateEffects` → `onUpdate` |
| `client/command/CommandWind.java` | `/fuzzitweaks wind` diagnostics |
| `Config.java` | Wind config defaults |

### A.4 SereneSeasons (`SS:`)

| File | Role |
|---|---|
| `season/SeasonTime.java` | Calendar math (sub-season, season, tropical) |
| `season/SeasonSavedData.java` | `WorldSavedData` clock |
| `handler/season/SeasonHandler.java` | Tick, sync, login, chunk populate, API provider |
| `handler/season/SeasonSleepHandler.java` | Sleep advances the clock |
| `handler/season/RandomUpdateHandler.java` | Snow/ice melt scan, vanilla rain frequency |
| `season/SeasonASMHelper.java` | Seasonal temperature, snow/ice/rain predicates |
| `asm/transformer/WeatherTransformer.java` | Rename biome methods for seasonal overrides |
| `asm/transformer/ColorTransformer.java` | Rename `Block.colorMultiplier` |
| `mixins/BiomeMixin.java` | Overwrite biome getters to seasonal helpers |
| `init/ModFertility.java` | Crop season lists, greenhouse checks |
| `handler/season/SeasonalCropGrowthHandler.java` | AppleCore/bonemeal growth rules |
| `util/SeasonColourUtil.java` | Grass/foliage overlay + saturation |
| `config/SeasonsConfig.java` | Season/weather/crop/dimension config |
| `config/BiomeConfig.java` | Seasonal/tropical/crop biome rules |
| `block/BlockSeasonSensor.java`, `item/ItemSeasonClock.java` | Season blocks/items |
| `api/season/*` | Public season API |

---

## Appendix B — capability matrix (detailed)

| Subsystem | DS-Legacy | Weather-Legacy | FuzziTweaks | SereneSeasons | FuzziWeatherPlus |
|---|---|---|---|---|---|
| Authority | client | server | client | server (clock) | server |
| Season clock | — | — | — | ✅ | ✅ |
| Sub-seasons | — | — | — | ✅ 12 | ✅ 12 |
| Tropical seasons | — | — | — | ✅ dry/wet | ✅ dry/wet |
| Biome temperature shift | — | storm-only | — | ✅ ASM | ✅ cached sampler |
| Elevation lapse | — | — | — | ✅ vanilla | ✅ |
| Humidity | dry flag | water budget | — | rainfall | ✅ |
| Rain/snow type | client temp | storm temp | — | temperature | ✅ |
| Local rain | visual only | ✅ storms | — | — | ✅ field |
| Storm lifecycle | — | ✅ | — | — | ✅ |
| Lightning | client flash | ✅ | — | — | ✅ |
| Hail | — | ✅ entities | — | — | ✅ particles/events |
| Blizzard | — | — | — | snow | ✅ |
| Dust storm | desert dust | — | — | — | ✅ |
| Fog systems | ✅ | residues | — | — | ✅ |
| Forecast | — | — | — | — | ✅ |
| Wind climate | — | ✅ scalar | ✅ | — | ✅ |
| Wind turbulence | — | — | ✅ | — | ✅ |
| Wind particles | — | custom | ✅ all | — | ✅ budgeted |
| Wind precipitation | — | ✅ | — | — | ✅ |
| Wind gameplay API | — | storm | — | — | ✅ |
| Crop fertility | — | — | — | ✅ | ✅ |
| Greenhouse | — | — | — | ✅ | ✅ |
| Seasonal colours | — | — | — | ✅ | ✅ |
| Snow/ice accumulation | — | ✅ | — | ✅ | ✅ budgeted |
| Weather ownership | ✅ | custom | — | — | ✅ |
| Defer to other mods | ✅ | partial | — | — | ✅ |
| Public API | WAILA | IMC | — | season | ✅ broad |
| Tests | extensive | — | — | — | ✅ planned |

---

## Appendix C — decision register

| ID | Decision | Status |
|---|---|---|
| D0.1 | Fix proxy package path | FIXED (working tree) |
| D0.2 | Enable mixins/UniMixins | DONE |
| D0.3 | Config schema + feature flags | DONE (initial) |
| D0.4 | Test harness early | DONE |
| D1 | Weather truth: `AREA_MAX` global flags + positional queries; defer mode | Accepted |
| D2 | One global `SeasonClock` + per-dimension `ClimatePolicy` | Accepted |
| D3 | Three-level model: climate grid, weather systems, column sample | Accepted |
| D4 | Deterministic seeds per dimension/day/subsystem; per-system RNG | Accepted |
| D5 | `WeatherOwnership` matrix; defer to other weather mods | Accepted |
| D6 | Sleep allowed during local storms; optional clear after sleep | Accepted |
| D7 | No block grief / crop death / player knockback by default | Accepted |
| D8 | Wind = climate + gusts + curl turbulence + weather forcing | Accepted |
| D9 | Client derives local detail from server snapshots + seed | Accepted |
| D10 | Server-authoritative simulation; client never mutates weather | Accepted |
| D11 | Data-driven biome/crop/weather-type JSON + generated defaults | Accepted |
| D12 | Forecast is deterministic from opportunity, with confidence decay | Accepted |
| D13 | No seasonal day length / solar changes | Accepted |
| D14 | Prefer mixins/events over class-renaming ASM | Accepted |
| D15 | Default preset `IMMERSIVE`; `MILD` and `CHALLENGING` available | Proposed (Q6) |
| D16 | SereneSeasons is reference-only (CC BY-NC-ND); no code/data copying | Accepted |
| D17 | If SereneSeasons is installed, disable our season sim (no dual calendars) | Proposed (Q9) |
| D18 | First target is a throwaway truth/ownership spike, not a feature | Accepted |
| D19 | First real feature is the season clock + climate sampler; first player-facing slice is one local rain system + wind | Accepted |
| D20 | Stage 1 debug probe: global vanilla flag only; positional truth and rendering were deferred until the compatibility checklist | Implemented |
| D21 | Stage 2 positional truth: `canLightningStrikeAt`, `canSnowAtBody`, `BlockCauldron.fillWithRain` consult the local field; ice remains global for now | Implemented |
| D22 | Debug client sync + temporary localized renderer: `MessageDebugWeather`, `ClientDebugWeather`, `EntityRendererMixin` cancellation, rain columns and boundary ring | Implemented |
| D23 | Forestry apiary rain is global, not positional; the generic tick-position context makes its tile-tick `world.isRaining()` local. Confirmed by in-game test (`64/64`) | Implemented |
| D24 | Generic tick-position context is the primary compatibility mechanism: tile/entity/block ticks push their position; `World.isRaining`/`getRainStrength` are local while positioned, global otherwise | Prototype implemented |
| D25 | Per-mod mixins/adapters are reserved for code that checks rain outside a positioned tick (global managers, item/GUI/network handlers, weather writers) | Accepted |
| D26 | Thunder context: `isThundering` / `getWeightedThunderStrength` are local during positioned ticks; debug blob has a thunder flag | Implemented |
| D27 | Generic tile/block/entity probes are covered by game tests (entity chunks force-loaded); tile, entity, and block context paths are all directly tested | Implemented |
| D28 | Compatibility audit for Forestry, IC2, Botania, GT5U, BuildCraft, Railcraft, AE2 recorded in `docs/subsystems/compat-audit.md` | Documented |
| D29 | The vanilla weather state machine becomes a *projection*, not an initiator: suppress its random rain/thunder toggling; localized systems are the only source. The global `isRaining`/`isThundering` flags are derived from the local field with a policy. `/weather` and weather-writing mods need explicit handling | Implemented |
| D30 | `WorldInfo` writes are bridged by mode: `BRIDGE` (positioned → local field, unpositioned → temporary global field) or `IGNORE` | Implemented |
| D31 | Sleep no longer clears weather; vanilla `resetRainAndThunder` is cancelled while localized weather is enabled (`clearStormsOnSleep` opt-in) | Implemented |
| D32 | Public `WeatherAPI` + `apiPackage = api`; master enable/ownership/projection/writer config added | Implemented |
| D33 | Global `/weather clear <seconds>` records the requested clear-until window (default `writerDurationTicks`) so localized systems do not instantly re-form; an explicit later write overrides it | Implemented |
| D34 | Botania TeruTeruBozu is covered as a real positioned weather writer through the bridge, alongside `IGNORE` mode | Implemented |
| D35 | Performance automation: 96-entity server-tick stress in `gameTestServer` with p50/p95/max budget, plus a pure context push/pop smoke test | Implemented |
| D36 | Prototype 1: pure-Java multi-storm field/lifecycle lab with smooth falloff, max-combine precipitation, deterministic SplitMix64, 1:1 real-time single-cell lifecycle, playable motion scale and merge-on-contact | Implemented (prototype) |
| D37 | Prototype 1 defers CAPE/CIN/shear, environment-selected modes, merger weakening outcomes, interest management, persistence, networking and rendering to later prototypes | Accepted |
| D38 | Prototype 2 adds observer interest management (pause/far despawn), pure `ANY_ACTIVE_NEAR_OBSERVER`/`ANY_ACTIVE_SYSTEM` truth projection and deterministic snapshot/restore | Implemented (headless) |
| D39 | Prototype 2 is not yet wired to `WorldServer`, `WorldSavedData` or the `WeatherTruth` facade; thunder is represented but disabled | Accepted |
| D40 | Simulation runtime is wired to `WorldServer` through `ServerWeatherRuntime`/`WeatherRuntimeManager`, gated by `Enable Simulation Runtime`; `WeatherTruth` prefers it when active | Implemented (prototype) |
| D41 | Frequency/lifecycle/size/moisture/movement/merging/interest/profile knobs are live Forge config categories; persistence and client sync remain open | Implemented (config) |
| D42 | Per-dimension `WeatherSavedData` persists versioned `WeatherSnapshot` NBT; runtime saves every 200 ticks and on shutdown; corrupted/unknown saves fall back dry | Implemented (prototype) |
| D43 | Compact 2 Hz `MessageWeatherSync` shape packet + `ClientWeatherState`/`WeatherRenderer` provide the first production-facing client view; interpolation/types/polish remain | Implemented (prototype) |
| D44 | Prototype storms use a 120–300 block radius and spawn upwind at least `max(512, profile max radius + 128)` from the player, so teleporting out of a storm is possible and new storms do not appear on top of the player | Implemented (prototype) |
| D45 | Simulation runtime is the default weather path (`Enable Simulation Runtime=true`); debug probe remains available as a diagnostic fallback; `/fw weather status|spawn|clear` and readable `/fw status` added | Implemented (prototype) |
| D46 | Client shape sync interpolates current/target position, radius and intensity over the 10-tick sync window; new storms fade in and removed storms fade out | Implemented (prototype) |
| D47 | Storms select RAIN/SNOW from normalised biome temperature (threshold 0.25), reclassify as they move, and carry type through snapshots, sync, truth and rendering | Implemented (prototype) |
| D48 | Phase 1 `ClimateProvider`: pure biome/elevation baseline + diurnal + season hook in Celsius, with `WorldClimateSource`/`ClimateStormEnvironment` adapter and live `weather.climate` config | Implemented (prototype) |
| D49 | Climate samples carry dew point, barometric pressure and wind; Fahrenheit is the default display/query unit while Celsius remains the internal unit; `/fw climate` exposes the sample | Implemented (prototype) |
| D50 | Pure climate core adds vapour pressure/mixing ratio and a moving `Front`/`FrontField` anomaly source; fronts are not yet wired into Minecraft | Implemented (prototype) |
| D51 | Pure climate core adds moving circular `AirMass` regions, additive high/low `PressureSystem` fields and a prototype `JetStreamWindSource`; none is wired into Minecraft yet | Implemented (prototype) |
| D52 | Pure `PressureWindSource` converts pressure gradients into a capped geostrophic wind, optionally over a base/jet-stream wind; not yet wired into Minecraft | Implemented (prototype) |
| D53 | Pure `MoistureGrid` adds semi-Lagrangian humidity advection and an optional `HumiditySource` in `ClimateProvider`; not yet wired into Minecraft | Implemented (prototype) |
| D54 | Pure `AirMassFrontField` derives straight fronts from nearby cold/warm air masses; `LayeredWindSource` blends surface and jet wind; neither is wired into Minecraft | Implemented (prototype) |
| D55 | Pure fronts gain distance-based strength; `ColdPool`/`ColdPoolField` add storm-scale cold-pool anomalies and can cool a temperate column; not wired into Minecraft | Implemented (prototype) |
| D56 | Pure fronts gain age/decay/expiry; `Instability` exposes a normalized warmth/humidity/pressure proxy and CAPE-like display value; not wired into Minecraft | Implemented (prototype) |
| D57 | Pure `ClimateMode.SIMPLE` restores the baseline Phase 1 climate while `SIMULATION` enables fronts/air masses/pressure/moisture; Forge `Climate Mode` toggle is live | Implemented (prototype) |
| D58 | Pure `PressureJetWindSource` couples low-pressure anomalies to jet strength over a surface wind; not yet wired into Minecraft | Implemented (prototype) |
| D59 | `StormEnvironment.instabilityAt` feeds spawn-time storm lifetime/peak-intensity/radius bias, bounded by `StormProfile`; no environment-driven lifecycle yet | Implemented (prototype) |
| D60 | Ongoing storm instability scales mature radius/intensity; each storm owns a derived cold pool exposed via `WeatherSimulation.coldPools()`; `ServerWeatherRuntime` now shares that field with `ClimateProvider` | Implemented (prototype) |
| D61 | Pure `SeasonService` wraps `SeasonClock` with temperature/humidity amplitudes and Southern Hemisphere phase; climate config exposes both | Implemented (prototype) |
| D62 | Pure fronts gain `COLD`/`WARM`/`OCCLUDED` kinds; nearby cold/warm collisions merge into a geometric occluded front | Implemented (prototype) |
| D63 | Pure `AtmosphericProfile` and simplified `ConvectiveDiagnostics` add LCL, CAPE/CIN, bulk shear and bulk Richardson diagnostics; `StormModeSelector` consumes CAPE/shear | Implemented (prototype) |
| D64 | `StormModeSelector` maps CAPE/shear to single/multicell/supercell; `ConvectiveStormEnvironment` feeds the mode into `WeatherSimulation`; SIMPLE forces single-cell | Implemented (prototype) |
| D65 | `ConvectiveDiagnostics` uses virtual-temperature buoyancy, moist parcel mixing above the LCL and configurable entrainment; exposed through `ClimateTuning.Storm` | Implemented (prototype) |
| D66 | `ColdPoolFrontSource` derives a narrow gust-front ring from each storm cold pool; `CompositeFrontSource` composes independent front sources; tuning is in `ClimateTuning.Front` | Implemented (prototype) |
| D67 | `FrontSample` carries normalized lift; gust fronts contribute lift and `Instability` includes a bounded convergence term | Implemented (prototype) |
| D68 | `StormClimateRuntime` shares one cold-pool field across provider, gust-front source and simulation; tests show edge lift raises instability and biases spawn | Implemented (prototype) |
| D69 | `WeatherSimulation` applies non-owning cold-pool outflow as a moisture inflow cutoff; rate is in `ClimateTuning.Storm` | Implemented (prototype) |
| D70 | Strong non-owning outflow also caps the affected storm's remaining lifetime; threshold/duration are in `ClimateTuning.Storm` | Implemented (prototype) |
| D71 | Outflow cutoff is directional: upwind pools have full weight, downwind pools zero, side-on pools half | Implemented (prototype) |
| D72 | `StormEnvironment.frontLiftAt` exposes frontal/outflow lift; automatic spawning selects the highest-lift roomy candidate instead of the first candidate | Implemented (prototype) |
| D73 | `Front` supports finite half-lengths; `PolylineFrontSource` builds finite-segment chains and circular arcs for curved front geometry | Implemented (prototype) |
| D74 | `AirMassFrontField` clips derived fronts to the overlapping-circle chord, with a finite fallback for separated masses | Implemented (prototype) |
| D75 | Optional `BoundaryLayer` applies day/night surface heating, friction, humidity mixing and elevation exposure after climate composition | Implemented (prototype) |
| D76 | Gust fronts contribute outward radial wind; `ClimateProvider` and `ClimateStormEnvironment` expose it to samples and storm steering | Implemented (prototype) |
| D77 | M6.1 adds bounded supercell kinematics/Bunkers motion, mesocyclone rotation/morphology proxies, deterministic splitting, placeholder supercell geometry and supercell awareness/report output; tornadoes/funnels/hazards and final art remain deferred | Implemented (prototype) |
| D78 | M6.2a adds bounded deterministic tornado genesis lifecycle/motion, EF wind-speed proxy, placeholder funnel geometry, sync/persistence and tornado awareness/report/commands (`/fw weather spawn TORNADO`, status/track/dump); no future prediction/offscreen ETA, no block/entity damage, no barometer/siren redesign, crop/soil, hunger/fire/block grief or full 3D CFD/final art | Implemented (prototype, W5) |
| D79 | M6.2b adds a bounded configurable meandering/coupled jet stream feeding layered wind, vertical profiles, front lift, storm kinematics/SRH/Bunkers/evolution/tornado forcing and `weather.jet` config; adds the Minecraft-agnostic headless `weatherApp` console/report suite using the same runtime/simulation/forecast/report classes with deterministic presets, knob overrides, timelines, honest outlooks and no future tornado prediction; M6.3 warnings/hazards/damage/gameplay remains deferred | Implemented (prototype, W1-W6) |
| D80 | M6.2c adds an opt-in bounded multi-level atmosphere grid with boundary-layer/CIN initiation, frontogenesis/jet-streak/thermal-wind/pressure steering and storm-environment feedback (cooling/loading/downdraft/outflow/cold-pool/moisture), configurable `weather.grid`/`weather.boundary` knobs, snapshots, weatherApp presets/diagnostics/CSV/JSON and full legacy fallback; M6.3 warnings/hazards/damage/gameplay and full 3D CFD/microphysics remain deferred | Implemented (prototype, W1-W4) |
| D81 | M6.2d adds opt-in land-surface/terrain/radiation coupling on the multi-level grid: terrain elevation/slope/land-cover, solar/cloud radiation and longwave cooling, land/water/ice heat capacity, sensible/latent flux/evapotranspiration, bounded moisture/snow/albedo feedback, orographic lift/rain shadow/blocking/steering, `weather.surface`/`weather.terrain` config, read-only world surface seam, snapshots and weatherApp presets/diagnostics/surface.csv; legacy/M6.2c defaults and paused/no-tornado-forecast honesty preserved; M6.3 gameplay and full CFD/microphysics remain deferred | Implemented (prototype, W1-W3) |
| D82 | M6.2e adds opt-in bounded cloud/moisture microphysics and precipitation coupling on the multi-level grid: cloud liquid/ice, rain, snow, graupel/hail proxies, autoconversion/accretion/riming/melting/freezing/evaporation/fallout, freezing/snow levels, reflectivity and precipitation-efficiency proxies, storm-feedback seeding/surface routing, `weather.microphysics` config, snapshots and weatherApp presets/diagnostics/microphysics.csv; legacy/M6.2d defaults and paused/no-tornado-forecast honesty preserved; M6.3 gameplay and full bin microphysics remain deferred | Implemented (prototype, W1-W3) |
| D83 | M6.2f adds pure-core observed hazard footprints/swaths (tornado/downburst/hail/flood/lightning), honest observed-hazard warning issue/update/expire lifecycle with cooldowns and polygon/radius geometry, storm-only forecast uncertainty windows, forecast/warning verification and hindcast metrics, `weather.hazards`/`weather.warnings`/`weather.verification` config, snapshots, weatherApp `hazards`/`verify` presets/overrides and conditional hazards/warnings/verification CSVs; legacy counts and paused/no-tornado-forecast/no-ETA honesty preserved; M6.3 Minecraft sirens/damage/hazards/gameplay remain deferred | Implemented (prototype, W1-W3) |
| D84 | M6.3 integrates M6.2f hazards/warnings/verification into Minecraft: `WeatherMonitorRuntime` + `ServerWeatherRuntime` tick/status/APIs, version-4 `WeatherSavedData`/`WeatherNbtCodec` full atmospheric/grid/monitor persistence with v1-v3 compatibility and per-section fallback, observed-warning siren branch preserving legacy, `/fw hazards|warnings|verification` + status, versioned bounded `MessageWarningSync` id 4 + `ClientWeatherState` expiry/cleanup + HUD warning banner/list/debug, server/client game checks; non-destructive only (no block/entity damage, block grief, crop/soil/hunger/fire gameplay, barometer/siren redesign or future tornado prediction) | Implemented (prototype, W1-W3) |
| D85 | M6.3a adds a deterministic storm electrification/lightning core: charge build/decay/hysteresis from updraft/ice-graupel-microphysics/instability/moisture, IC/CC/CG strike types, inside-storm CG targets with entity/terrain/conductor-token refinement, bounded leader/branch geometry, storm-radius thunder truth for the whole electrified period, distance-delayed custom thunder, observed electrified lightning-risk warnings, vanilla `EntityLightningBolt` CG gameplay effects (world-rules governed), `/fw lightning`, extended sync/client renderer, WeatherApp `lightning` preset/schema `m6.3a-weather-app-1`, and persistence | Implemented (prototype, W1-W2; W3 review/PR pending) |
| D86 | M6.3b adds opt-in coupled synoptic/baroclinic wave/cyclone lifecycle, conservative flux-form grid transport with normalized mass/moisture/thermal-energy ledger and explicit boundary/dissipation accounting, resolved-convection grid-cell initiation with ledger handoff, Forge `weather.synoptic`/`weather.conservation`/`weather.convection` knobs, optional NBT persistence and WeatherApp `baroclinic` preset/schema `m6.3b-weather-app-1` | Implemented (prototype, W1-W2; W3 review/PR pending) |
| D87 | M6.3c adds opt-in bounded LP/HP/classic supercell morphology/anvil/outflow/cold-pool/updraft/organization coupling, grid hail-size/two-moment-like proxy with environment-coupled precipitation efficiency/detrainment/cold-pool feedback, deterministic seasonal/regime storm-climatology envelopes with long-run stats, cyclic tornadogenesis with slanted multi-segment funnel/debris-cloud proxies, Forge `weather.fidelity`/`weather.climatology`/microphysics fidelity knobs, optional NBT/sync extensions and WeatherApp `climatology` preset/schema `m6.3c-weather-app-1` | Implemented (prototype, W1-W2; W3 review/PR pending) |
| D88 | M6.3d adds pure-time backend `SeasonTracker` foundation, opt-in deterministic multi-day climate regimes (ENSO/NAO-like, monsoon, blocking, jet-regime persistence, storm-track shifts, wet/dry spell memory, seasonal storm-frequency envelopes), opt-in bounded ocean SST/current/heat-transport/land-ocean recycling memory and land-memory/surface hydrology (runoff/lateral/river/flood/wet-dry spells), Forge `weather.regimes`/`weather.ocean`/`weather.hydrology` knobs, optional NBT persistence and WeatherApp `regimes` preset/schema `m6.3d-weather-app-1` | Implemented (prototype, W1-W2; W3 review/PR pending) |
| D89 | M6.3e adds opt-in bounded deterministic evolving ensemble forecasting, observation-provider seam + bounded EK-like assimilation cycle, model-output return-period/self-climatology and Brier/CRPS/reliability verification, forecast-derived predictive warning backend, Forge `weather.ensemble`/`assimilation`/`calibration`/`predictive` knobs, optional `m63e` NBT and WeatherApp `ensemble` preset/schema `m6.3e-weather-app-1` | Implemented (prototype, W1-W2; W3 review/PR pending) |

---

*End of first pass. Next steps: resolve Q1–Q12, then start M0/M1. Add per-subsystem docs under `docs/subsystems/` as
each milestone lands.*
