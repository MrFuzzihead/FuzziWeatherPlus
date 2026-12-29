# FuzziWeatherPlus

[![](https://img.shields.io/badge/Minecraft-1.7.10-62a34a)](https://minecraft.wiki/w/Java_Edition_1.7.10)
[![](https://img.shields.io/badge/Forge-10.13.4.1614-1e2b4f)](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html)
[![](https://img.shields.io/badge/Java-8-orange)](https://adoptium.net/temurin/releases/?version=8)
[![Game tests](https://github.com/MrFuzzihead/FuzziWeatherPlus/actions/workflows/game-test.yml/badge.svg?branch=main)](https://github.com/MrFuzzihead/FuzziWeatherPlus/actions/workflows/game-test.yml)
[![](https://img.shields.io/badge/License-MIT-blue)](LICENSE)

A unified seasons, localized-weather, and wind mod for Minecraft 1.7.10 (GTNH toolchain).

The goal is not to be a drop-in replacement for any single mod, but to build one coherent system from the best ideas
in:

- **DynamicSurroundings-Legacy** — weather rendering, fog composition, renderer ownership, client atmosphere.
- **Weather-Legacy** — server-authoritative storm simulation, storm lifecycle, localized precipitation.
- **FuzziTweaks** — spatial wind simulation and bounded particle advection.
- **SereneSeasons** — the season calendar, climate shifts, crop fertility, and seasonal aesthetics.

The full analysis, architecture, feature design, compatibility strategy, and roadmap live in
**[docs/PLAN.md](docs/PLAN.md)**.

## Status

M1 beta plus the M2/M3/M3.5 slice, with M4.1 merged and M4.2 organized convection in progress: the server drives one deterministic
atmospheric runtime with air masses, fronts, pressure, moisture, layered wind, cold pools and storms. The client
receives bounded storm and atmosphere snapshots and renders localized rain/snow, wind-slanted precipitation, fronts,
gust fronts, fog, hail, lightning, placeholder box-cloud storm bodies and distant precipitation shafts. M4.1 adds
storm track/forecast queries, a barometer HUD, a siren block, structured debug reports and a 12-storm breadth target.
The runtime is persistent and configurable, with a headless unit/game test suite. Box clouds are readability
placeholders, not final art; supercell rotation, tornadoes and full 3D microphysics remain future work. See
`docs/M3_ATMOSPHERE_YOU_CAN_SEE.md`, `docs/M4.1_WEATHER_AWARENESS_CHECKLIST.md`, `docs/M4.2_ORGANIZED_CONVECTION_CHECKLIST.md`,
and the current execution roadmap in `docs/PLAN.md`.

## Weather visual language (M3.5 placeholder)

- **Translucent gray boxes above a storm:** the temporary cloud body. A tall stack is a cell; a wider cluster is
  multicell; a low row is a squall line; a wide thin slab is an anvil.
- **Blue-gray vertical shaft:** rain. **White shaft:** snow. **Pale blue shaft:** hail.
- **Blue or orange ground/leading-edge band:** cold or warm front. **Light-blue ring/band:** cold-pool gust front.
- **White flash/bolt and thunder:** lightning. Small moving tan flecks: wind-driven debris.
- **Haze and darker sky:** local fog/cloud shading.

These are readability placeholders, not final art. The final cloud renderer will keep the same server state but use
textured billboards or meshes.

## Design in one paragraph

Seasons drive a climate model; the climate drives deterministic, localized weather systems; the weather and climate
drive a shared wind field; and the wind drives particles, precipitation, presentation, and an API for gameplay. The
server owns the simulation, the client derives local detail, and a truth bridge keeps vanilla `isRaining`,
`canLightningStrikeAt`, snow/ice, cauldrons, and crop checks coherent for other mods. Everything is configurable, and
the defaults are "interesting but not obnoxious": no block grief, no crop death, no unavoidable damage.

## Requirements

- Minecraft 1.7.10, Forge 10.13.4.1614
- GTNH buildscript / UniMixins (early mixins are used for the positional weather-truth seams)
- Java 8 bytecode (the build uses Jabel)

## License

See `LICENSE`. Reference mods are used as behavioral references only; see the cleanroom and licensing section of the
plan.

## Testing

The test harness is in place before the first gameplay subsystem, so the localized-weather truth bridge can be
developed against a regression net.

```bash
./gradlew test                  # JUnit 4 + Mockito 4 unit tests (Java 8 launcher)
./gradlew check                 # tests, Spotless/Checkstyle, JaCoCo floor, compile game tests
./gradlew jacocoTestReport      # HTML/XML unit-test coverage
./gradlew weatherReport         # deterministic M4/M6 headless weather reports
./gradlew weatherApp            # Minecraft-free weather app/dashboard smoke scenario
./gradlew weatherApp --args="--preset=seasonal --duration=7200 --format=all"
./gradlew weatherApp --args="--preset=grid --format=all"  # M6.2c multi-level grid / feedback preset
./gradlew weatherApp --args="--preset=terrain --format=all"  # M6.2d terrain/rain shadow/orographic preset
./gradlew weatherApp --args="--preset=landsea --format=all"  # M6.2d land-vs-water heat capacity/breeze preset
./gradlew weatherApp --args="--preset=warmrain --format=all"  # M6.2e warm-rain microphysics preset
./gradlew weatherApp --args="--preset=graupel --format=all"  # M6.2e cold riming/graupel preset
./gradlew weatherApp --args="--preset=hazards --format=all"  # M6.2f observed hazards, warnings and verification preset
./gradlew weatherApp --args="--preset=verify --format=all"  # M6.2f uncertainty window and verification hindcast preset
./gradlew weatherApp --args="--preset=lightning --format=all"  # M6.3a electrification/IC/CC/CG lightning preset
./gradlew weatherApp --args="--preset=baroclinic --format=all"  # M6.3b coupled baroclinic/conservation/resolved convection preset
./gradlew weatherApp --args="--preset=climatology --format=all" # M6.3c storm subtype/microphysics fidelity/climatology preset
./gradlew weatherApp --args="--preset=regimes --format=all"    # M6.3d backend seasons/regimes/ocean/hydrology preset
./gradlew weatherApp --args="--preset=ensemble --format=all"   # M6.3e bounded ensemble/assimilation/self-calibration/predictive warnings
./gradlew weatherApp --args="--preset=regimes --duration=7200 --slot-seconds=1200 --spatial-snapshots --format=all" # M6.3g multi-day coupling + per-slot 5x5 spatial field rows
/fw hazards [active]   # M6.3 observed hazard footprints/history
/fw warnings [active]  # M6.3 observed warning history and active alerts
/fw verification       # M6.3 verification metrics and recent records
/fw lightning          # M6.3a storm electrification, strike counters and recent strikes

./gradlew gameTestServer        # non-shipped in-game server assertions, exits with result
./gradlew gameTestClient        # non-shipped in-game client startup assertions, exits with result
./gradlew gameTestClientWorld   # integrated client world sync/render dry run, exits with result

./gradlew runServer -PsmokeTest # production server boot, prints FUZZIWEATHERPLUS_SMOKE_TEST_OK
./gradlew runClient -PsmokeTest # production client boot, prints FUZZIWEATHERPLUS_SMOKE_TEST_OK
```

The `src/gameTest` source set is never shipped. `gameTestServer` creates `run/server/eula.txt` automatically.
Client game tests cover both main-menu startup and an integrated-world sync/render dry run. See `docs/PLAN.md` §3
for the full harness notes and limitations.

### Debug localized-weather probe

Stage 1 + Stage 2, the tick-position context, thunder context, and a temporary client renderer are available in game:

```text
/fw status
/fw climate
/fw forecast [minutes]
/fw track [id]
/fw diagnostics
/fw environment
/fw events [count]
/fw dump [text|csv|json]
/fw snapshot save|load|diff <name>
/fw weather status
/fw weather spawn [SINGLE_CELL|MULTICELL|SQUALL_LINE|SUPERCELL]
/fw weather clear
/fw debug rain start <radius> <intensity> [global] [thunder]
/fw debug rain stop
/fw debug rain status
```

`/fw weather spawn [mode]` creates a mature test storm at the player, `/fw weather clear` removes runtime storms, and
`/fw status` prints separate human-readable runtime/debug/local-field lines. Use `SQUALL_LINE` or `MULTICELL` to
exercise the M3 severe-weather presentation quickly.

It drives the vanilla global rain/thunder flags from a circular local field, patches the main positional consumers
(`canLightningStrikeAt`, `canSnowAtBody`, cauldron fill) through early mixins, and syncs the blob to a temporary
client renderer that shows rain only inside the field plus a boundary ring. A generic tick-position context makes
plain `world.isRaining()` / `isThundering()` calls in tile/entity/block ticks local, so apiaries and IC2 solar panels
behave positionally without per-mod mixins.

Weather writes are bridged: `/weather` and `WorldInfo` writers become a temporary global field (unpositioned) or a
local field (inside a tile/entity/block tick). The bridge has `BRIDGE` and `IGNORE` modes. Vanilla no longer drives
the weather state machine while localized weather is enabled, and sleep no longer clears weather.

### Config and API

The `weather` config category contains:

- `Enable Localized Weather` — master switch; false restores vanilla weather behavior.
- `Enable Simulation Runtime` — starts the multi-storm runtime; default true. Set false for the legacy
debug/vanilla path.
- `Weather Ownership` — `OUR_SYSTEM`, `DEFER`, or `VANILLA`.
- `Global Rain Projection` — `ANY_ACTIVE_NEAR_PLAYER` (default fallback) or `ANY_ACTIVE_SYSTEM`.
- `Weather Writer Mode` — `BRIDGE` (default) or `IGNORE`.
- `Clear Storms on Sleep` — default false.
- Writer radius/duration and global writer radius.

The simulation tuning categories are also live in Forge config:

- `weather.frequency` — cap, spawn cadence, spawn radius/separation.
- `weather.lifecycle` — time scale and fixed integration step.
- `weather.size` — field core fraction.
- `weather.moisture` — moisture relaxation and consumption.
- `weather.movement` — motion scale and speed cap.
- `weather.merging` — merge contact fraction.
- `weather.interest` — simulation radius, despawn radius, offscreen timeout.
- `weather.severe` — lightning and hail.
- `weather.visuals` — placeholder cloud bodies, shafts, wind particles and wind audio.
- `weather.awareness` — barometer range, siren radius/cooldown and forecast horizon.
- `weather.profile.single_cell` — lifetime, radius, intensity and stage envelope.
- `weather.supercell` — vertical kinematics refresh, Bunkers deviation, mesocyclone cap and split limits.
- `weather.tornado` — bounded tornado enable, forcing/gates, dwell/cooldown and caps.
- `weather.jet` — bounded meandering/coupled synoptic jet (axis, direction, peak, width, wave, meander, pressure/season/intensity and vertical/front-lift coupling).
- `weather.grid` — bounded multi-level atmosphere grid (enabled by default since M6.3b opt-out; set `false` for legacy analytic path) with advection/substeps, frontogenesis, jet lift, thermal wind, pressure steering and storm-feedback tuning.
- `weather.boundary` — grid boundary-layer depth, diurnal heat/cooling, moisture flux, friction, mixing, CIN/cap suppression and initiation threshold. M6.2c app presets `grid`, `capped`, `front`, `feedback` exercise these; manual in-game validation is not recorded.
- `weather.surface`, `weather.terrain` — radiation/solar/cloud shading, longwave cooling, land/water/ice heat-capacity factors, sensible/latent flux, evapotranspiration, snow/albedo and breeze tuning, plus terrain elevation lapse, slope/orographic lift/cloud, rain shadow, blocking/steering and elevation cap (M6.2d; enabled by default since validation, set `false` to opt out). M6.2d app presets `terrain`, `landsea`, `snow`, `radiation` demonstrate these.
- `weather.microphysics` — bounded cloud liquid/ice, rain/snow/graupel proxies, autoconversion/accretion/riming/melting/freezing, sub-cloud evaporation, fallout, reflectivity and freezing/snow levels, plus M6.3c hail-size/two-moment-like, precipitation-efficiency, anvil/outflow detrainment and cold-pool feedback fidelity (M6.2e/M6.3c; enabled by default since validation, opt-out). App presets `warmrain`, `snowice`, `graupel`, `evaporation` demonstrate these.
- `weather.lightning` — opt-in tuning for storm electrification/charge separation, IC/CC/CG weights, flash intervals, inside-storm CG targets, leader/branch geometry and vanilla gameplay/entity/high-ground/conductor targeting (M6.3a; existing `Enable Lightning` master). App preset `lightning` demonstrates it.
- `weather.synoptic`, `weather.conservation`, `weather.convection` — M6.3b coupled baroclinic wave/cyclone lifecycle (thermal advection/pressure tendency/frontogenesis/occlusion/thermal wind/jet coupling), conservative flux-form grid transport with an auditable mass/moisture/thermal-energy ledger and dissipation, and resolved-convection storm initiation from CAPE/CIN/convergence/moisture-flux convergence. **Enabled by default (opt-out since M6.3b defaults validation; set each switch false for legacy behavior)**; app preset `baroclinic` demonstrates them and schema `m6.3b-weather-app-1`.
- `weather.fidelity`, `weather.climatology`, plus `weather.microphysics` fidelity keys — M6.3c LP/HP/classic supercell morphology, anvil/outflow/cold-pool/updraft/organization coupling, grid hail-size/two-moment-like proxy, environment-coupled precipitation efficiency, detrainment/cold-pool feedback, deterministic seasonal/regime storm-climatology envelopes and cyclic tornadogenesis with slanted multi-segment funnel/debris-cloud proxy diagnostics. Enabled by default since validation (opt-out via explicit `false`); app preset `climatology` demonstrates them and schema `m6.3c-weather-app-1`. This is a deterministic proxy model, not bin microphysics, historical storm-track data, NWP, damage physics or future tornado prediction.
- `weather.regimes`, `weather.ocean`, `weather.hydrology` — M6.3d bounded multi-day climate regimes (ENSO/NAO-like modes, monsoon wet/dry, blocking, jet-regime persistence, storm-track shifts, wet/dry spells, seasonal storm-frequency envelopes), ocean SST/current/heat-transport/land-ocean moisture-recycling memory, and land-memory/surface hydrology (runoff, lateral soil-water transport, river routing, flood storage/spill, wet/dry spell memory). Enabled by default since M6.3d validation (opt-out: set each switch `false` for legacy/M6.3c behavior); app preset `regimes` demonstrates them and schema `m6.3d-weather-app-1`. A pure-time backend `SeasonTracker` foundation is always available to core APIs without affecting gameplay, crops, blocks, HUD, commands or Serene Seasons integration. No full ocean/PDE/NWP/observational data or Minecraft gameplay effects.
- `weather.ensemble`, `weather.assimilation`, `weather.calibration`, `weather.predictive` — M6.3e bounded deterministic evolving ensemble forecasting, observation-provider seam with EK-like assimilation cycle (synthetic model observations for tests/WeatherApp; no real observational/reanalysis/NWP data bundled), model-output self-climatology/return-period and probabilistic Brier/CRPS/reliability verification, and forecast-derived predictive warnings separate from observed-hazard warnings. Enabled by default since post-fix M6.3e validation (opt-out: set each switch `false` for legacy behavior); app preset `ensemble` demonstrates them and schema `m6.3e-weather-app-1`. Pure backend only: no Minecraft protocol/renderer/HUD/siren/command/gameplay changes and no future tornado prediction.
- `weather.gridsync`, `weather.domains` — M6.3f bounded ROI/throttled FULL/SPARSE/DELTA full grid-cell client sync with hard cell/byte caps/client cleanup, and chunk-aware multi-dimension climate domains with lazy regions/bounded blending/analytic edge fallback and chunk/border/budget guards. Enabled by default since in-game profile validation (opt-out: set either switch `false` for legacy summary-only sync/local fixed-grid behavior). App schema `m6.3f-weather-app-1`.
- M6.3g testing/observability — deterministic seed-corpus/property-fuzz sweeps, conservation-ledger invariants, multi-day regime/storm-climatology/return-period tests, all-systems multi-day coupled run with repeated full NBT save/load cycles, HUD presentation golden strings and opt-in `--spatial-snapshots` (5x5 per-slot end-of-slot field rows in `spatial_timeline.csv`, requires grid + timeline; schema `m6.3g-weather-app-1`). Fixed an unbounded Front lifetime NBT sentinel bug exposed by repeated save/load. Still no real-observation/reanalysis/NWP calibration, global conserving CFD, pixel/visual assertions or manual in-game validation.
- `weather.hazards`, `weather.warnings`, `weather.verification` — observed hazard footprints/swaths (tornado track, downburst/straight-line wind, hail, heavy-rain/flash-flood index, lightning risk), observed-hazard-only warning issue/update/expire lifecycle with polygon/radius geometry and cooldowns, storm-only forecast uncertainty windows and deterministic forecast/warning verification/hindcast metrics (M6.2f/M6.3; enabled by default since manual validation, opt-out via explicit `false`). M6.3 wires them into the Forge server runtime, versioned world NBT persistence (full atmosphere/grid/monitor state), observed-warning siren alerts, `/fw hazards|warnings|verification` commands, client warning/hazard sync and HUD/debug warning banners. App presets `hazards` and `verify` demonstrate the pure-core backend. No block/entity damage, block grief, crop/soil/hunger/fire gameplay or future tornado prediction is added.

The public positional API is `com.mrfuzzihead.fuzziweatherplus.api.WeatherAPI`; see `docs/subsystems/api.md`.

Every current and planned weather knob — what it does, its default, its units and safe range — is catalogued in
**[docs/CONFIGURATION.md](docs/CONFIGURATION.md)**. The simulation settings are live and enabled by default; set `Enable Simulation Runtime=false` to fall back.

`docs/subsystems/debug-weather.md` has the manual checklist, bridge/sleep semantics, expected limitations, and the
Forestry/Botania/IC2 runtime test pack.
