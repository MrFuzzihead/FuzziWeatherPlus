# Beta hardening and manual test checklist

This is the closed-beta gate for the current localized-weather prototype. Automated coverage is intentionally
broad, but in-game validation still decides whether the weather reads correctly to a player.

## Automated gate

Run from the repository root:

```text
./gradlew check
./gradlew gameTestServer
```

Expected current baseline:

- unit tests: all passing;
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

## Known beta limitations

- Cold pools affect server climate truth; the client uses the synced storm precipitation type rather than a local per-column climate sample.
- Gust-front rings exist in pure core but are not yet wired into the Minecraft runtime or client sync.
- Fronts, air masses, pressure systems and moisture transport are not synced to the client or fully wired into the
  Minecraft runtime.
- Advanced Forge tuning is not exposed yet; `ClimateTuning` is the pure-core home for those values.
- Supercell mode changes the profile envelope only; there is no rotation/hook/mesocyclone simulation.
