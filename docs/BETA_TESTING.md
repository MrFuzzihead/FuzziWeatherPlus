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

Manual M6.2b validation is **not done**; M6.3 warnings/sirens/hazards/damage/gameplay are deferred.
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
  and awareness/report/commands), but not calibrated physics, a damage survey, or block/entity damage. M6.2b adds a bounded jet-stream/synoptic backend and a Minecraft-free headless weather app; M6.3 warnings/sirens/
  hazards/damage/gameplay are deferred; barometer/siren redesign, crop/soil, hunger/damage/fire/block grief, full
  3D CFD and final art remain out of scope.
- Supercell forecast/report output is diagnostic only: `ForecastEngine` does not forecast splitting or occlusion and
  paused/offscreen storms never produce an ETA.
- Manual M6.1/M6.2a/M6.2b in-game validation is not yet recorded; do not claim it complete until observations are
  recorded in the milestone checklists.
