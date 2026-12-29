# Beta hardening and manual test checklist

This is the closed-beta gate for the current localized-weather prototype. Automated coverage is intentionally
broad, but in-game validation still decides whether the weather reads correctly to a player.

## Automated gate

Run from the repository root:

```text
./gradlew check
./gradlew weatherReport
./gradlew weatherApp
./gradlew gameTestServer
```

On a client-capable machine, run the client-world test sequentially (do not run it in parallel with the other
game-test tasks):

```text
./gradlew gameTestClientWorld
```

Expected current baseline:

- unit tests: all passing;
- deterministic weather report artifacts written to `build/reports/weather/`;
- headless weather-app smoke artifacts written to `build/reports/weather-app/smoke/`;
- game tests: all server checks passing;
- performance probe: 100 runtime ticks stay inside the loose headless budget.

The automated suite covers config mapping, climate mode, fronts, pressure, moisture, CAPE/shear mode selection,
storm lifecycle, spawning, merging, persistence, cold-pool feedback, client packet shape/interpolation, truth
projection and runtime smoke checks. It cannot judge whether the result *feels* like weather.

## Manual gate

Use a disposable test world and keep debug logging enabled. Restart after changing any config value marked
"Restart required."

### 1. Climate mode and cold-pool feedback

1. Set `Climate Mode=SIMULATION` in `config/fuzziweatherplus.cfg` and restart. Optionally enable
   `debug.Show Storm Outlines` to track synced storm footprints.
2. Stand in a temperate biome and run `/fw climate`. Record temperature, humidity and pressure.
3. Run `/fw weather spawn` without moving. Run `/fw climate` again.
4. **Expected:** temperature drops, humidity/pressure shift, and the storm is visible. `/fw status` reports
   `climate=SIMULATION`.
5. Set `Climate Mode=SIMPLE`, restart, and repeat steps 2–3.
6. **Expected:** the storm still exists, but `/fw climate` does not show the cold-pool temperature/humidity/pressure
   changes. `/fw status` reports `climate=SIMPLE`.

If `/fw climate` changes in SIMPLE mode, the mode is not being applied consistently. If `/fw climate` does not
change in SIMULATION mode, check that the storm is at the player and that the shared cold-pool field is active.

### 2. Server/client consistency

Run a dedicated server and connect a client. Set the **same** `Climate Mode` on both sides.

1. Spawn a storm with `/fw weather spawn` and stand at its center, then at its edge.
2. Compare the rain/snow particles with `/fw status` and `/fw climate`.
3. Repeat at a cold biome edge and a warm biome edge.
4. **Expected:** storm shape, interpolated movement, surface rain and local rain/snow classification agree well
   enough for beta. Fronts and cold pools are not synced as climate fields; the client uses the synced storm
   precipitation type, so edges inherit the storm type. Record any visible rain/snow disagreement.
5. Repeat with `Climate Mode=SIMPLE`.

### 3. Lifecycle and movement

1. Let an auto-spawned storm form; watch forming, mature, pulsing and dissipating stages. Note that
   `/fw weather spawn` deliberately starts a mature storm for immediate testing.
2. Confirm the storm drifts with the environment rather than jumping every sync packet.
3. Let the auto-spawned storm approach, pass, and leave.
4. Run `/fw weather clear` while rain is active. Confirm rain stops and the global projection clears.
5. Repeat after sleeping and after changing dimensions.

### 4. Persistence and restart safety

1. Spawn a mature storm and wait until `/fw status` shows active rain.
2. Save and quit, then reload the world.
3. Check `/fw status`: storm id, position, radius, intensity, time and stage should survive the NBT round-trip.
4. Check `/fw climate` at the storm center after reload; cold-pool feedback should be rebuilt.
5. Run `/fw weather clear`, save, reload, and confirm no ghost storm or global rain remains.

### 5. Performance and limits

1. Set `Max Storms=8` (or higher for a stress test) and let the field fill.
2. Watch `/fw status` for `last=...ms` and confirm the server does not stutter during spawn, merge and despawn.
3. Teleport far away, wait past the interest/despawn windows, and return.
4. Confirm storms pause/despawn and do not leave permanent global rain.
5. Run `/fw status` and `/fw climate` repeatedly while raining.

### 6. Config edge cases

1. Set an invalid `Climate Mode` value. Restart; confirm it falls back to `SIMULATION` and logs a warning.
2. Set `Climate Mode=SIMPLE` on the server but leave `SIMULATION` on the client. Confirm the documented mismatch
   behavior, then set both sides equal.
3. Change a lifecycle/radius value, restart, and confirm `/fw status` reflects the new storm envelope.

### 7. M6.1 supercell core smoke checks (manual, not yet recorded)

1. Run `/fw weather spawn SUPERCELL` in a disposable world. Expect the spawn message and weather status including a
   `supercells:` line with active count, max rotation, mesocyclone stage and split event count.
2. Run `/fw track [id]` and `/fw weather track [id]`. Expect the base forecast line plus supercell hand/rotation/SRH/
   mesocyclone radius/stage/occlusion/hook/RFD/wall/overshoot details. Pause the storm by moving far away and confirm
   `simulated=false` and no invented ETA; `/fw forecast` should stay honest (`OUTLOOK`/unknown ETA).
3. Run `/fw events [n]` after a split and look for `SPLIT`. Run `/fw dump text`, `/fw dump csv` and `/fw dump json`
   and confirm supercell text suffix, existing CSV `detail` cell and JSON `supercell` object.
4. Run `/fw snapshot save <name>`, `/fw snapshot diff <name>` and `/fw snapshot load <name>` (snapshot commands;
   sometimes referred to as `/fw snapshots` in shorthand notes) and confirm storm/supercell state survives restore.
5. Confirm cloud proxies show placeholder supercell boxes rather than final art. M6.1 itself adds no tornado
   hazard; M6.2a tornado probes are in section 8. Barometer/siren redesign is out of scope; M4.1 behavior remains.

Manual validation for M6.1 is **not done**; do not claim it complete until observations are recorded in
`docs/M6.1_SUPERCELL_CORE_CHECKLIST.md`.

### 8. M6.2a tornado core smoke checks (manual, not yet recorded)

1. With `Enable Simulation Runtime=true` and `weather.tornado` defaults (`Enable Tornadoes=true`), run
   `/fw weather spawn TORNADO`. Expect a chat line for a mature `SUPERCELL` plus a linked `TORNADO` (id, state,
   radius, EF proxy). Confirm `/fw weather status` includes both the `supercells:` and `tornadoes: active=...`
   summary lines.
2. Run `/fw track [id]` and `/fw weather track [id]` (or omit id near the storm). Expect forecast summary plus
   `tornado[...]=state=... strength=... ... ef=...`. Move far away until the storm pauses or wait for the tornado
   to finish; expect `simulated=false` and no invented ETA. `/fw forecast` should stay honest (`OUTLOOK`/
   unknown ETA) and never predict tornado genesis, path or EF.
3. Let the tornado progress through stages and run `/fw events [n]`. Expect `TORNADO_GENESIS`, `TORNADO_STAGE`
   and `TORNADO_DISSIPATED` events with linked parent/tornado ids.
4. Run `/fw dump text`, `/fw dump csv` and `/fw dump json` while a tornado is active. Expect the deterministic
   `tornadoes (n):` text section, `record_type=tornado` CSV rows using the existing header/columns, and the JSON
   `tornadoes` array. A report with no tornados should keep the legacy text/CSV/JSON bytes (no tornado section or
   array).
5. Run `/fw snapshot save pre`, let the tornado age, run `/fw snapshot diff pre`, then `/fw snapshot load pre`.
   Confirm linked tornado state round-trips and continues deterministically.
6. Confirm no block or entity damage, fire, crop/soil change or hunger effect occurs, and that tornados appear as
   placeholder funnel boxes, not final art. The EF class is a wind-speed proxy, not a damage survey.

Manual M6.2a validation is **not done**; do not claim it complete until observations are recorded.

### 9. M6.2b jet stream and headless weather app smoke checks

1. Run `./gradlew weatherApp` (no Minecraft boot). Confirm `FUZZIWEATHERPLUS_WEATHER_APP_OK build/reports/weather-app/smoke`
   and artifacts `report.txt`, `weather-report.txt`, `report.json`, `effective-config.csv`, `timeline.csv`,
   `wind-profile.csv`, `tracks.csv`.
2. Open `report.txt`; confirm scenario/effective-config provenance, current conditions, jet envelope/wave/streak,
   wind profile, pressure/fronts, storms, timeline, outlook and honesty notes. Confirm `weather-report.txt` matches
   the shared `weather-report` format.
3. Run baseline and synoptic presets for equal duration and compare jet/current sections; confirm synoptic shows the
   stronger coupled meandering jet and vertical profile levels. Run the seasonal multi-hour command in
   `docs/M6.2b_JETSTREAM_WEATHER_APP_CHECKLIST.md` and compare timeline jet/temperature progression across slots.
4. Run a paused scenario (`--pause-at=20 --resume-at=60`): confirm paused slots show `observerPresent=false`,
   `samples=0`, `n/a`, storm/tornado `simulated=false`, outlook `OUTLOOK` with no ETA and never `NOWCAST`.
5. Run the tornado preset and confirm observed tornado rows appear only after natural deterministic genesis; JSON
   outlook contains no tornado fields or tornado forecast/genesis/path/ETA.
6. Run `--set jet.peakSpeedMps=500` or `--preset=nope`; confirm exit code 2 and concise error.
7. Optional in-game: keep default `weather.jet` values to preserve previous behavior, then change `Peak Speed Mps`,
   `Vertical Coupling`, `Low Pressure Coupling` or `Front Lift Coupling` after restart and observe changed synoptic
   wind/sounding/storm diagnostics. M6.2b adds no new in-game warnings, damage or block/entity behavior.

Manual M6.2b validation is **not done**.

### 10. M6.2c multi-level atmosphere grid smoke checks (headless, manual in-game not done)

1. Run `./gradlew weatherApp --args="--preset=grid --duration=300 --format=all --output=build/reports/weather-app/grid"`.
   Confirm grid enabled/active, updateCount>0, 8-level grid profile, finite diagnostics, and 10 artifacts including
   `atmosphere.csv`, `grid-profile.csv` and `storm-feedback.csv`. Existing legacy preset smoke (`./gradlew weatherApp`)
   must still write 7 files and report grid `disabled (legacy path)`.
2. Run the `front` preset and confirm non-zero frontogenesis/jet lift and a layered wind profile; re-run with
   `--set grid.frontogenesisGain=0 --set grid.jetLiftGain=0` and confirm those metrics drop.
3. Run `capped` with defaults: confirm suppressed cells > 0 and no automatic storm. Re-run with
   `--set boundary.minInitiationFactor=0 --set weather.sourceNormalizedTemperature=0.85 --set weather.sourceRelativeHumidity=0.85`
   and confirm grid initiation allows a storm.
4. Run `feedback`: confirm feedback storm count/cooling/cold-pool/cloud diagnostics are non-zero. Re-run with
   `--set grid.stormCoolingCPerSec=0 --set grid.stormDowndraftMps=0 --set grid.stormEvapFraction=0` and confirm
the thermal/downdraft-cold-pool/evaporation differences disappear.
5. Pause a grid scenario (`--pause-at=0 --resume-at=60`): confirm storm/tornado `simulated=false`, unavailable grid
   timeline values, `OUTLOOK` with no ETA, no `NOWCAST`, and no tornado forecast/genesis/path fields.
6. Invalid grid/boundary overrides (out of range, pblMax < pblMin) must exit 2; inspect finite JSON/CSV only.
7. Optional in-game: set `weather.grid.Enable Atmosphere Grid=true` in a disposable world and restart; observe
   diagnostics only via `/fw status`/`/fw climate`/`/fw dump` as available. M6.2c adds no warnings, sirens, hazards,
   damage, block/entity or crop/soil gameplay; M6.3 later adds v4 grid NBT persistence and bounded warning/hazard client sync.

Manual M6.2c validation is **not done**.

### 11. M6.2d surface, terrain and radiation smoke checks (headless; profile/visual validation recorded; defaults opt-out)

1. Run `./gradlew weatherApp --args="--preset=terrain --format=all --output=build/reports/weather-app/terrain"`.
   Confirm terrain/surface enabled, finite elevation/slope/orographic lift/rain shadow/blocking/precipitation proxy,
   11 artifacts including `surface.csv`, and deterministic repeated output. Re-run with `terrain.enabled=false` and
   confirm terrain metrics drop to zero.
2. Run `landsea` at `--position=-300,0` and `--position=300,0`; confirm water vs land/vegetation surface type, finite
   radiation/flux diagnostics and different temperature/wind response (land vs water heat capacity/breeze). Override
   `surface.waterHeatCapacityFactor=1` or `surface.enabled=false` to confirm coupling.
3. Run `radiation`; confirm positive absorbed solar/longwave and net/sensible/latent flux summaries and cloud shading/
   cloud longwave effect versus `surface.cloudShadingFraction=0`/`surface.cloudLongwaveReduction=0`.
4. Run `snow`; confirm `maxSnowDepthMeters>0`, elevated snow/surface albedo and lower absorbed solar vs
   `surface.enabled=false`/snow-gain zero; confirm values bounded/finite.
5. Pause a surface/terrain scenario (`--pause-at=0 --resume-at=60`): confirm `simulated=false`, unavailable timeline
   fields, `OUTLOOK` with no ETA/NOWCAST, no tornado forecast/genesis/path fields and no NaN/Infinity. Legacy
   `./gradlew weatherApp` still writes 7 files; M6.2c grid presets still write 10.
6. Invalid `surface.*`/`terrain.*` overrides must exit 2. In-game: grid/surface/terrain are enabled by default
   (set explicit `false` to test legacy); observe diagnostics only; no new warnings,
   hazards, damage, crop/soil or block/entity gameplay; M6.3 later adds v4 grid NBT persistence and bounded warning/hazard client sync.

The M6.2d manual profile/visual pass and WeatherApp/terrain checks are recorded; defaults are opt-out true.

### 12. M6.2e microphysics and precipitation smoke checks (headless; profile/visual validation recorded; defaults opt-out)

1. Run `./gradlew weatherApp --args="--preset=warmrain --format=all --output=build/reports/weather-app/warmrain"`.
   Confirm microphysics enabled, rain/cloud liquid/reflectivity/surface rain and precipitation efficiency present,
   12 artifacts including `microphysics.csv`, deterministic repeated output, and legacy `./gradlew weatherApp` still
   writes 7 files; M6.2c grid presets write 10, M6.2d presets 11.
2. Run `snowice --format=all` and confirm snow/cloud ice/surface snow/snow depth/reflectivity and snow level <=
   freezing level; hydrometeors stay bounded/finite.
3. Run `graupel --format=all` and confirm graupel/hail proxy >0 with snow/cloud ice and reflectivity; compare
   `--set microphysics.rimingPerSecond=0` to confirm riming response.
4. Run `evaporation --format=all` vs `--set microphysics.evaporationPerSecond=0`; confirm sub-cloud evaporation >0
   and cooled/moistened air or reduced reflectivity; check finite bounds.
5. Pause a microphysics scenario (`--pause-at=0 --resume-at=60`): confirm `simulated=false`, unavailable timeline
   fields, `OUTLOOK` with no ETA/NOWCAST, no tornado forecast/genesis/path fields and no NaN/Infinity. Invalid
   `microphysics.*` overrides exit 2.
6. In-game: grid/surface/microphysics are enabled by default (set explicit `false` to test legacy); observe diagnostics
   only; no damage, crop/soil or block/entity gameplay. M6.3 later adds full v4 grid persistence, observed-warning
   sirens/commands and bounded client warning/hazard sync (see section 14); destructive gameplay remains deferred.

The M6.2e manual profile/visual pass and WeatherApp/microphysics checks are recorded; defaults are opt-out true. Destructive M6.3+ gameplay/damage remains deferred.

### 13. M6.2f observed hazards, warnings and verification smoke checks (headless; in-game lifecycle recorded in M6.3h)

1. Run `./gradlew weatherApp --args="--preset=hazards --format=all --output=build/reports/weather-app/hazards"`;
   confirm observed hazard rows/swaths, warning issue/update/expire states with polygon vertices and cooldowns,
   bounded uncertainty windows, verification summaries/records and 15 files including `hazards.csv`, `warnings.csv`
   and `verification.csv`; confirm schema `m6.2f-weather-app-1` and no NaN/Infinity.
2. Run `./gradlew weatherApp --args="--preset=hazards --duration=3 --timeline=none"`; confirm an `ISSUED` warning
   before update cooldown. Run `--preset=verify --format=all`; confirm deterministic forecast verification records,
   ordered uncertainty windows (`min<=nominal<=max`) and populated verification/hindcast metrics across repeated runs.
3. Run `./gradlew weatherApp --args="--preset=hazards --pause-at=0 --resume-at=60 --format=all"`; confirm zero
   observed hazards/warnings, `simulated=false`, `hasEtaWindow=false`/unknown ETA, no hits/false alarms, no invented
   warnings and no NaN/Infinity.
4. Override `hazard.enabled=false`, `warning.enabled=false`, `verification.enabled=false` on `hazards`; confirm 12
   files and no new CSVs. Confirm legacy smoke writes 7, M6.2c grid 10, M6.2d surface/terrain 11 and M6.2e
   microphysics 12. Confirm invalid out-of-range `hazard.*`/`warning.*`/`verification.*` overrides exit 2.
5. Confirm no Minecraft sirens/damage/block/entity hazards/gameplay were added and no future tornado
   genesis/path/EF/ETA is predicted; manual M6.2f in-game validation is **not done** and not claimed.
Barometer/siren redesign, crop/soil, hunger/damage/fire/block grief, full 3D CFD and final art are out of scope.
Barometer/siren redesign, crop/soil, hunger/damage/fire/block grief, full 3D CFD and final art are out of scope.
Barometer/siren redesign, crop/soil, hunger/damage/fire/block grief, full 3D CFD and final art are out of scope.

## Known beta limitations

- Cold pools affect server climate truth; the client uses the synced storm precipitation type rather than a local per-column climate sample.
- Gust-front rings exist in pure core but are not yet wired into the Minecraft runtime or client sync.
- Fronts, air masses, pressure systems and moisture transport are not synced to the client or fully wired into the
  Minecraft runtime.
- Advanced Forge tuning is not exposed yet; `ClimateTuning` is the pure-core home for those values.
- M6.1 adds a bounded supercell core (Bunkers motion, mesocyclone rotation/morphology proxies, deterministic splits
  and placeholder supercell boxes), but it is not a full 3D fluid/cloud solver or final art. M6.2a adds a bounded
  deterministic tornado core (lifecycle/kinematics, EF wind-speed proxy, placeholder funnel boxes, persistence/sync
  and awareness/report/commands), but not calibrated physics, a damage survey, or block/entity damage. M6.2b adds a bounded jet-stream/synoptic backend and a Minecraft-free headless weather app; M6.2c adds an opt-in
  bounded multi-level atmosphere grid with boundary-layer/CIN initiation, frontogenesis/jet lift/thermal wind/pressure
  steering and storm-environment feedback plus app presets/diagnostics; M6.2d adds opt-in terrain/surface/radiation
  coupling, moisture/snow/albedo and orographic lift/rain shadow/blocking with app presets/diagnostics; M6.2e adds
  bounded hydrometeor microphysics/precipitation coupling and reflectivity/freezing-level diagnostics. M6.3 integrates
  observed hazards/warnings/verification into the server runtime, v4 world persistence, observed-warning sirens,
  `/fw` commands and bounded client warning/hazard sync/HUD; block/entity damage, block grief, crop/soil,
  hunger/fire gameplay, barometer/siren redesign, full 3D CFD and final art remain out of scope. Full grid client sync
  (all grid cells) is not sent; the grid snapshot is persisted in v4 NBT and summaries/warnings/hazards are synced.
- Supercell forecast/report output is diagnostic only: `ForecastEngine` does not forecast splitting or occlusion and
  paused/offscreen storms never produce an ETA.
- Manual M6.1/M6.2a/M6.2b/M6.2c/M6.2d/M6.2e/M6.2f/M6.3 in-game validation is not yet recorded; do not claim it complete until observations are
  recorded in the milestone checklists.

### 14. M6.3 Minecraft integration smoke checks (server/client/sirens/commands/persistence; in-game profile PASS recorded in M6.3h; defaults opt-out)

1. With `weather.hazards`, `weather.warnings` and `weather.verification` enabled by default (set explicit `false` to test legacy/off), spawn a storm and tick
   the server runtime; run `/fw hazards`, `/fw warnings`, `/fw verification`, `/fw status` and `/fw weather status`.
   Confirm finite observed hazard/warning polygons/radii, verification summary/records, monitor counts in status and
   no future tornado prediction.
2. Save/stop/reload a world with active weather; confirm v4 NBT restores synoptic fields/fronts/pressure, moisture,
   simulation storms/tornadoes and (when grid/microphysics enabled) grid arrays plus hazard/warning/verification
   snapshots. Confirm a v1/v2/v3 legacy save still loads and a corrupt optional v4 section logs a warning and falls
   back without crashing.
3. Activate a siren block while an observed warning reaches its range; confirm the observed-warning chat alert/sound
   and per-block cooldown. Disable `weather.warnings`; confirm legacy storm siren behavior is unchanged.
4. Join a client near an active observed warning; confirm the HUD warning banner/list appears independently of
   barometer pinning or storm activity, debug warning lines render/are available, and banners clear on expiry,
   dimension change, weather clear or disconnect. Confirm no warning appears when the server sends no data.
5. Run `./gradlew check`, `weatherReport`, `weatherApp` (legacy smoke + existing presets), `gameTestServer` and
   sequential `gameTestClientWorld`. No block/entity damage, block grief, crop/soil/hunger/fire gameplay or
   barometer/siren redesign is part of M6.3. Manual M6.3 in-game validation is **not done** and must not be claimed.

### 15. M6.3a lightning backend & gameplay smoke checks (headless/server/client; manual in-game not done)

1. Start a disposable world/server (creative flat world recommended) with `Enable Lightning=true` and
   `weather.lightning.Enable Lightning Gameplay Effects=true`; run `/fw weather spawn SUPERCELL` near spawn and stay in
   its radius. Confirm `/fw lightning` shows charge rising, `electrified=true`, charge/separation/flash rate/flash
   sequence; `/fw weather status` shows lightning counters; `/fw hazards` and `/fw warnings` show the lightning-risk
   footprint over the storm (thunder/risk remains across the storm radius between flashes).
2. Observe IC/CC cloud-altitude flashes/channels with branches and CG ground strikes inside the storm radius; confirm
   custom thunder sound is delayed by distance (~1 s per 343 blocks). Confirm thunder truth remains positive across the
   storm footprint while electrified, stops on dissipation/pause/clear, and no strikes occur while paused/offscreen.
3. With gameplay effects enabled, confirm CG strikes spawn vanilla lightning bolts and vanilla-like effects according to
   world difficulty and `doFireTick` (test with `doFireTick=false` and passive difficulty first; use a separate
   disposable world when testing fire/damage/entity strikes). Confirm IC/CC do not cause ground fire/damage. Set
   `Enable Lightning Gameplay Effects=false` and confirm CG visuals/sound remain but no vanilla bolt/fire/damage appears.
4. In a disposable test world set `Entity Target Chance=1` near a grounded mob to exercise entity targeting; test
   `Prefer High Ground` on elevated blocks; test a modded/renamed block containing a configured `Conductor Block
   Tokens` value (vanilla 1.7.10 has no lightning rod block) to confirm conductor targeting. Confirm targets stay
   inside the storm footprint.
5. Test `/fw lightning` and `/fw weather status` diagnostics, save/reload with active electrified storm/strikes and
   confirm charge/counters/recent strikes restore; confirm legacy saves without M6.3a lightning keys load defaults.
6. Run `./gradlew weatherApp --args="--preset=lightning --format=all"`; confirm `lightning` summary/notes, IC/CC/CG
   counters, deterministic repeated output, 15 files and schema `m6.3a-weather-app-1`; test
   `--set lightning.enabled=false` (zero strikes) and pause window (zero fabricated strikes/electrified storms).
7. Run all automated gates (`check`, `weatherReport`, `weatherApp` legacy + `lightning`, `gameTestServer`, sequential
   `gameTestClientWorld`). Manual M6.3a in-game validation is **not done** and must not be claimed until recorded.

### 16. M6.3b coupled synoptic/baroclinic dynamics, conservation and resolved convection (headless/server/client; manual in-game not done)

1. Since M6.3b opt-out defaults, synoptic/conservation/resolved and grid are enabled by default; verify `/fw weather status` reports `synoptic=on`/`conservation=on`/`resolved=on`, then set each switch `false` to verify opt-out restores legacy behavior. With `weather.synoptic.Enable Synoptic Dynamics=true` in a disposable world/server, seed an interacting
   low/high/front system and confirm `/fw weather status` reports synoptic on, wave/occluded counts and evolving
   pressure change; verify lifecycle progression/occlusion over time and no NaN/unbounded pressure/front values.
2. Enable `weather.grid.Enable Atmosphere Grid=true` and `weather.conservation.Enable Conservative Transport=true`;
   confirm `/fw weather status` reports conservation on and closure near zero, and inspect WeatherApp
   `baroclinic.csv`/`conservation.csv` summaries against observed diagnostics; pause/clear/reload and confirm no
   invented handoffs and ledger/snapshot restoration.
3. Enable `weather.convection.Enable Resolved Convection=true`; confirm storms initiate from resolved grid cells with
   candidate/trigger diagnostics, consume grid moisture/thermal energy with ledger handoff, remain deterministic and
   bounded, and legacy timer behavior returns when disabled.
4. Run `./gradlew weatherApp --args="--preset=baroclinic --format=all"`; confirm schema `m6.3b-weather-app-1`,
   `m63b` text/JSON summary, 14 files including conditional `baroclinic.csv` and `conservation.csv`, deterministic
   repeat output, knob overrides (`synoptic.*`, `conservation.*`, `resolved.*`) and preserved legacy/M6.3a presets.
5. Run all automated gates (`check`, `weatherReport`, `weatherApp` legacy + relevant presets, `gameTestServer`,
   sequential `gameTestClientWorld`). Manual M6.3b in-game validation is **not done** and must not be claimed until
   recorded.

### 17. M6.3c convective/microphysics fidelity and storm climatology (headless/server/client; profile validation PASS; defaults opt-out)

1. With `weather.fidelity.Enable Storm Fidelity=true` (default/opt-out) spawn LP/classic/HP
   supercells (`/fw weather spawn SUPERCELL`) in different moisture regimes; confirm `/fw weather status` shows
   distinct subtype + anvil/outflow/cold-pool/precip-efficiency/hail-size diagnostics within bounds, MCS/bow
   organization coupling is stronger than single-cell coupling, and legacy behavior returns when disabled.
2. With `weather.grid.Enable Atmosphere Grid=true`, `weather.microphysics.Enable Microphysics=true` and
   `weather.microphysics.Enable Microphysics Fidelity=true` (defaults/opt-out) confirm grid hail mass/number/diameter, anvil/outflow
   detrainment and cold-pool downdraft feedback evolve deterministically/boundedly and restore after save/reload with
   legacy saves without new keys loading zero/disabled defaults.
3. With `weather.climatology.Enable Storm Climatology=true` (default/opt-out) confirm auto-spawn/boundary initiation follows
   seasonal/regime storm-type and LP/classic/HP mixes, preferred track motion is bounded, `/fw weather status` shows
   climatology on/spawns/tornadoes/season/regime, and save/reload restores long-run stats. Confirm reports contain no
   claims of historical storm-track data, NWP or operational forecast skill.
4. With storm fidelity and cyclic tornadogenesis enabled, observe a mature supercell tornado occlude/finish and a
   new cycle hand off after scaled cooldown up to the cycle cap; confirm richer slanted multi-segment funnel/debris
   proxy diagnostics sync and persist; verify no damage physics/block grief or future tornado prediction is present.
5. Run `./gradlew weatherApp --args="--preset=climatology --format=all"`; confirm schema `m6.3c-weather-app-1`,
   `m63c` text/JSON summary, 14 files including `fidelity.csv`/`climatology.csv`, deterministic repeat output,
   `fidelity.*`/`climatology.*`/`microphysics.*` overrides and unchanged legacy/smoke file counts (7 files).
6. Run all automated gates (`check`, `weatherReport`, `weatherApp` legacy + relevant new/existing presets,
   `gameTestServer`, sequential `gameTestClientWorld`). The M6.3c in-game profile and WeatherApp/headless validation
   are recorded; defaults are opt-out true.

### 18. M6.3d multi-day climate regimes, ocean/land memory and backend seasons (headless/server/client; manual M6.3d profile PASS; defaults opt-out)

1. With default configs confirm surface physics, regimes, ocean memory and hydrology are on (opt-out), WeatherApp
   preset file counts and gameplay are unchanged, and explicit `false` restores legacy/M6.3c behavior; confirm core
   `SeasonTracker` values follow world time/hemisphere in diagnostics without affecting crops, blocks, HUD, commands
   or Serene Seasons.
2. With `weather.regimes.Enable Climate Regimes=true` (default; set `false` to opt out); confirm `/fw weather status` reports seasons/regimes
   indices (ENSO/NAO/monsoon/blocking/jet/wet-dry/storm-frequency), save/reload restores regime memory, and legacy
   saves without optional keys decode to neutral/off defaults.
3. With grid+surface+`weather.ocean.Enable Ocean Memory=true` (default; opt-out) in a disposable coastal world; confirm bounded
   SST/current/heat-transport/land-ocean recycling diagnostics, coastal land moisture effects, persistence and no
   full-ocean/block/gameplay claims.
4. With grid+surface+`weather.hydrology.Enable Hydrology=true` (default; opt-out); confirm bounded runoff/lateral/river/flood and
   local wet/dry spell diagnostics, deterministic repeats, persistence, and no Minecraft block/fluid/damage/crop/soil
   gameplay effects.
5. Run `./gradlew weatherApp --args="--preset=regimes --format=all"`; confirm schema `m6.3d-weather-app-1`, `m63d`
   text/JSON summary/notes, 15 files including `regimes.csv`/`ocean.csv`/`hydrology.csv`, deterministic repeat
   output, overrides and preserved legacy/other preset file counts.
6. Run all automated gates (`check`, `weatherReport`, `weatherApp` legacy + relevant presets, `gameTestServer`,
   sequential `gameTestClientWorld`). The M6.3d manual profile pass is recorded in
   `docs/M6.3d_CLIMATE_REGIMES_OCEAN_LAND_MEMORY_CHECKLIST.md`; surface physics, regimes, ocean memory and hydrology
   are enabled by default (opt-out) since that validation.

### 19. M6.3e ensemble forecasting, assimilation, self-calibration and predictive warnings (pure backend/server; post-fix retest PASS; defaults opt-out)

1. With default configs confirm ensemble/assimilation/calibration/predictive report `on` (opt-out defaults), WeatherApp
   file counts and gameplay are unchanged; with explicit `false` values confirm neutral/off M6.3e diagnostics and
   legacy/M6.3d behavior.
2. With `weather.ensemble.Enable Ensemble Forecast=true` (default; set `false` to opt out) observe ensemble
   members/spread/covariance and arrival/hazard/impact/severe probabilities in `/fw weather status` and WeatherApp
   (`ensemble.csv`); confirm deterministic repeats and no future tornado prediction fields.
3. With `weather.assimilation.Enable Assimilation=true` (default; opt-out); confirm synthetic provider source is
   explicit, bounded updates/accepts/rejects/covariance/innovation diagnostics evolve and persist, and legacy saves
   without `m63e` load neutral defaults; note no real observational/reanalysis/NWP data is bundled.
4. With `weather.calibration.Enable Self Calibration=true` and `weather.predictive.Enable Predictive Warnings=true`
   (defaults; opt-out), confirm self-climatology sample counts/return levels and Brier/CRPS/reliability entries stay
   bounded and documented as model-output self-consistency, not real-world calibration; confirm separate predictive
   warning issue/update/expire/cooldown diagnostics with no tornado prediction and no Minecraft siren/HUD wiring.
5. Run `./gradlew weatherApp --args="--preset=ensemble --format=all"`; confirm schema `m6.3e-weather-app-1`, `m63e`
   text/JSON summary/notes, 15 files including `ensemble.csv`/`assimilation.csv`/`calibration.csv`/
   `predictive_warnings.csv`, deterministic repeat, overrides and preserved legacy/other preset file counts.
6. Run all automated gates (`check`, `weatherReport`, `weatherApp` legacy + relevant presets, `gameTestServer`,
   sequential `gameTestClientWorld`). The M63E-1 observer-position fix, post-fix retest and default flip are recorded
   in `docs/M6.3e_FORECAST_VERIFICATION_ASSIMILATION_CHECKLIST.md`.

### 20. M6.3f grid-cell sync, chunk-aware climate domains and grid persistence scale (server/client; in-game profile PASS; defaults opt-out)

1. Defaults: confirm `/fw weather status` shows `gridSync=on` and `domains=on`; with explicit `false` values confirm
   legacy behavior, no grid packets and unchanged WeatherApp preset counts.
2. With `weather.gridsync.Enable Grid Sync=true` (default; set `false` to opt out) verify bounded ROI grid-cell sync
   counters/cells, FULL/SPARSE/DELTA updates under caps, stale-sequence/dimension/clear/disconnect cleanup and no
   unbounded payloads. Client cache internals are covered by automated tests; no client HUD/renderer overlay is added.
3. With `weather.domains.Enable Climate Domains=true` (default; opt-out) verify status `domains=on` summary, lazy
   activation/blending/edge fallback with loaded chunks/world border/budget and legacy fixed-grid behavior when false.
4. Save/reload large grids; verify `gridPersist=` byte/timing telemetry bounded, dense v4 saves remain readable and sparse
   round-trips have no data loss.
5. Run WeatherApp with `--set gridsync.enabled=true --set domains.enabled=true`; verify schema `m6.3f-weather-app-1`,
   `m63f` summary/notes, `world_scale.csv` and preserved legacy preset counts. Run all gates. In-game profile validation
   PASS and the opt-out default flip are recorded in `docs/M6.3f_INTEGRATION_SCALE_GAPS_CHECKLIST.md`.

### 21. M6.3g testing gaps, long-horizon stress and spatial snapshots (headless/server; manual in-game not done)

1. Defaults: confirm legacy WeatherApp commands/preset file counts and schema-independent behaviors are unchanged except
   the documented `m6.3g-weather-app-1` schema; confirm `--spatial-snapshots` without `grid.enabled=true` or with
   `--timeline=none` fails fast.
2. Run `./gradlew weatherApp --args="--preset=regimes --duration=7200 --slot-seconds=1200 --spatial-snapshots --format=all"`;
   inspect `spatial_timeline.csv` for 5x5 per-slot finite rows and evolving fields; repeat to confirm deterministic
   output. Also run an all-systems 180s command with `--set grid.enabled=true --set surface.enabled=true --set
   terrain.enabled=true --set microphysics.enabled=true --set regimes.enabled=true --set ocean.enabled=true --set
   hydrology.enabled=true --set hazard.enabled=true --set warning.enabled=true --set verification.enabled=true --set
   ensemble.enabled=true --set calibration.enabled=true --set predictive.enabled=true --set synoptic.enabled=true --set
   conservation.enabled=true --set resolved.enabled=true --spatial-snapshots` and confirm all conditional diagnostics.
3. Save/reload a world with seeded/baroclinic fronts over repeated cycles; verify atmosphere/grid/monitor state restores
   (including unbounded-lifetime fronts now encoded with the finite sentinel) and conservation ledger closure remains
   within tolerance.
4. Automated coverage: run `check` (includes M6.3g seed/fuzz/conservation/climatology/long-horizon/HUD/all-systems tests),
   `weatherReport`, WeatherApp legacy/ensemble/gridsync+domains/spatial runs, `gameTestServer` and sequential
   `gameTestClientWorld`. Manual M6.3g in-game validation remains **not done** and must not be claimed until recorded.

### 22. M6.3h manual validation fixes (HUD/verification/debug tornado; manual Phase 1 recorded)

Phase 1 manual observations are recorded in `docs/M6.3h_MANUAL_VALIDATION_FIXES_CHECKLIST.md`: baseline/off flags,
hazards/warnings/verification lifecycle and records, siren sound/chat/cooldown, and reload persistence (including
lightning counters) passed in `FWP Manual 1`; no NBT restore errors. Findings fixed here: warning HUD collision/clipping/raw
summary (now concise right-half warning lines with ellipsis and friendly type labels; full summary remains in `/fw warnings`),
`/fw verification` pending records now print `resolved=n/a`, and `/fw weather spawn TORNADO MATURE` (alias `STRONG`) adds a
strong mature debug tornado for focused funnel/fidelity/hazard testing while plain `TORNADO` is unchanged. The transient CI
failure on run 52187373982 (Blowdryer spotless URL HTTP 503) is logged as an external infrastructure failure. Manual
Phase 2/later tornado and opt-in manual passes remain **not done** until recorded.
