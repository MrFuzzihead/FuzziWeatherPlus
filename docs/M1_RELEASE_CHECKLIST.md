# M1 release checklist

M1 is the first user-facing milestone: **localized storms that are coherent enough to ship as an initial beta**.
It is not the complete weather model. The target is believable local storm shape, movement, lifecycle, rain/snow,
server truth, client sync, persistence and performance under the normal config.

## Scope

Included:

- deterministic localized storm runtime;
- storm lifecycle, movement, merging and dissipation;
- server-authoritative rain/snow type replicated to the client per storm;
- local/global rain projection;
- client shape sync with interpolation;
- per-dimension NBT persistence;
- climate mode (`SIMPLE` / `SIMULATION`);
- existing compatibility bridge and `/fw` diagnostics;
- documented config and known limitations.

Deferred:

- synced fronts, air masses, pressure systems and cold pools;
- lightning, thunder rendering and hazards;
- cloud/precipitation microphysics;
- supercell rotation/hooks/mesocyclones;
- SereneSeasons integration;
- advanced tuning exposed in Forge config.

## Automated gate

Run:

```text
./gradlew check
./gradlew gameTestServer
```

Optional where the environment supports a client:

```text
./gradlew gameTestClient
./gradlew gameTestClientWorld
./gradlew runServer -PsmokeTest
./gradlew runClient -PsmokeTest
```

The merge gate is:

- unit suite green;
- server game tests green;
- dedicated server smoke boot green;
- no new warnings/errors in the latest log;
- Spotless/Checkstyle and JaCoCo gate green.

## Manual gate

Use a disposable world and default config first. Restart after config changes marked "Restart required".

### 1. First boot and diagnostics

1. Create a new singleplayer world.
2. Run `/fw status`, `/fw climate`, and `/fw weather status`.
3. Confirm the runtime exists, `climate=SIMULATION` is shown, and there are no exceptions.
4. Confirm vanilla rain behavior is not stuck on before a storm starts.

### 2. Storm lifecycle and controls

1. Let an automatic storm form and watch forming, mature, pulsing and dissipating stages.
2. Run `/fw weather spawn`; confirm an immediately visible mature storm appears near the player.
3. Run `/fw weather clear`; confirm the field, local rain and global projection clear.
4. Repeat after sleeping and after changing dimensions.

### 3. Rain and snow

1. Spawn a storm in a warm biome; confirm rain visuals and local truth agree.
2. Spawn a storm in a cold biome or cold biome edge; confirm snow visuals and local truth agree.
3. Check a storm that crosses a biome boundary; record any obvious rain/snow mismatch.
4. Confirm `/fw climate` and `/fw status` agree with what is visible.

### 4. Client sync

1. Watch a moving storm from outside and close-up; confirm shape, radius and intensity interpolate rather than jump.
2. Watch a new storm fade in and a removed storm fade out.
3. Run `/fw weather clear` while a client is connected; confirm the client clears.
4. Run a dedicated server + client with matching `Climate Mode`.

### 5. Persistence

1. Spawn a storm and record its id, position, radius, intensity and `/fw status` time.
2. Save and quit, then reload.
3. Confirm the storm and runtime time survive.
4. Clear, save, reload, and confirm no ghost storm or stuck global rain.

### 6. Performance and limits

1. Set `Max Storms=8` and let the field fill.
2. Watch `/fw status` for the runtime tick cost and check for spawn/merge/despawn stutter.
3. Teleport far away, wait past the interest/despawn windows, and return.
4. Confirm offscreen storms pause/despawn and do not leave global rain stuck.

### 7. Config modes

1. Set `Climate Mode=SIMPLE`; restart; confirm the runtime and storms still work.
2. Set it back to `SIMULATION`; restart; confirm advanced climate sampling is active.
3. Set an invalid value; confirm fallback to `SIMULATION` and a warning.
4. Toggle `Enable Simulation Runtime=false`; confirm the legacy/debug/vanilla path is restored.

## Known M1 limitations

- Client-side fronts/cold pools are not synced; the client uses the synced storm type, so a storm edge inherits the storm type instead of doing independent per-column climate classification.
- Gust fronts and advanced wind are pure-core only; the normal runtime provider has no front source.
- No lightning/thunder, cloud microphysics, rotation or hazards.
- The client renderer is intentionally simple.
- Advanced tuning remains code-facing until a later milestone.

## Merge criteria

Merge only when:

- all automated gates pass;
- singleplayer storm lifecycle, rain/snow and clear/persistence pass;
- no obvious client desync or stuck global rain is reproducible;
- known limitations are accepted rather than hidden.
