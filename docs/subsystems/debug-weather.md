# Debug localized-weather probe

> **Status:** Stage 1 (global flag + localized field), Stage 2 (positional truth), the generic thread-local
> tick-position context, and a debug client renderer/client sync are implemented. The renderer is intentionally
> crude and temporary; it exists to make the probe visible and to exercise the client path.
>
> This is a probe, not the production weather system. Its job is to make the compatibility questions visible
> before we commit to a weather architecture.

## Why this exists

The mod's riskiest assumption is:

> We can make it rain in one place without lying to the rest of the game.

This probe answers the first half of that question: what happens when the server says "raining" because a
player is inside a local blob, while the rest of the dimension is dry? It deliberately uses the **global**
vanilla rain flag, so it will expose every consumer that cannot cope with localization.

The remaining half — a custom client renderer, ice/temperature truth, and the real production field — comes after
we have data from this probe.

## What it does

- Adds one or more circular rain blobs on the server.
- Drives `WorldInfo.isRaining`, `World.rainingStrength`, and the thunder fields from the blobs.
- Default mode is **player-local**: the global flag is true only while a player stands inside a blob.
- `global` mode forces the flag from the blob regardless of player position. This exists for headless tests
  and for deliberately probing the "global lie" case.
- Restores the vanilla rain state when stopped (raining flag, rain time, thunder flag/time, strengths).
- **Stage 2 positional truth:** while a probe blob is active, `World.canLightningStrikeAt` and
  `World.func_147478_e`/`canSnowAtBody` return false outside the blob, and `BlockCauldron.fillWithRain` is
  suppressed outside the blob. Inside the blob they fall through to vanilla temperature/light/sky checks.
- **Client sync:** start/stop/login/dimension changes send a small `MessageDebugWeather` blob snapshot to clients.
  `ClientDebugWeather` mirrors it on the client thread.
- **Positional context:** while a tile entity, entity, or block tick runs, its position is pushed onto a
  thread-local stack. `World.isRaining()` / `getRainStrength()` / `isThundering()` / `getWeightedThunderStrength()`
  answer from the local field at that position while the context is active, and fall back to the global policy
  outside it. This is what makes unmodified global-check mods behave locally without per-mod patches.
- **Weather-write bridge:** `WorldInfo.setRaining/setThundering/setRainTime/setThunderTime` are intercepted.
  Positioned writes become local weather; unpositioned writes (for example `/weather`) become a temporary global
  field. `IGNORE` mode cancels writes instead. A global `/weather clear [seconds]` records a clear-until window
  using the requested duration (or `Config.writerDurationTicks`, 6000 ticks by default, when omitted) so new
  localized systems do not immediately re-form; a later explicit weather write overrides that window.
- **Sleep:** when localized weather is enabled, vanilla's sleep weather reset is cancelled; sleep only advances time.
- **Config/API:** `weather.enableLocalizedWeather`, `weather.ownership`, `weather.globalProjection`,
  `weather.writerMode`, and the public `WeatherAPI` exist for packs and other mods.
- **Debug renderer:** while a blob is active, the client cancels vanilla `renderRainSnow` via `EntityRendererMixin`
  and draws crude rain columns only where the client mirror says precipitation exists, plus a cyan boundary ring.
  This is the first end-to-end visual proof of localization; it is not the production renderer.
- **Still global:** `World.isRaining()` for consumers that do not call a positional method, vanilla rain *sound*,
  and `canBlockFreezeBody`/ice formation (temperature-based, not yet tied to the probe).

## Commands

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
/fw weather status|spawn [MODE]|clear
/fw debug rain start <radius> <intensity> [global] [thunder]
/fw debug rain stop
/fw debug rain status
```

M4.1 read-only awareness commands (`forecast`, `track`, `diagnostics`, `environment`) are available at permission level
0; mutation/debug/snapshot commands require operator permission. `dump` renders the pure `WeatherReport` formatter in
text, CSV or JSON. Forecasts intentionally return `OUTLOOK`/`UNKNOWN` for paused or offscreen storms.

- `radius`: horizontal radius in blocks.
- `intensity`: `0.0`–`1.0`; the global strength ramps toward it at `0.01`/tick.
- `global`: optional; use the blob intensity even with no player inside (test mode).
- `thunder`: optional; mark the blob as thundering. The global thunder flag and the local thunder context are driven together.
- Permission level: 2 (op / cheats enabled).

Example:

```text
/fw debug rain start 64 1.0
/fw debug rain status
/fw debug rain stop
```

## How to run it with other mods

The game-test harness runs whatever is on the dev runtime classpath. The easiest way to add a candidate mod is:

1. Put its jar in `run/client/mods/` and `run/server/mods/` (both directories are git-ignored).
2. Run `./gradlew gameTestServer` / `./gradlew gameTestClient` or `./gradlew runClient` / `runServer`.
3. Check `run/*/logs/latest.log` for the loaded mod list; the game test prints its checks and the server
   suite prints `FWP_GAMETEST_OK` only if every assertion passed.

Forestry 4.12.2, Botania 1.14.2-GTNH, and IC2 2.2.828 are enabled in `dependencies.gradle` as the current
compatibility test pack. They are runtime (and, for Botania, compileOnly for the writer test) and never published. AppleCore and Railcraft remain ready as
commented candidates; each can pull a large transitive pack, so keep only the ones you need enabled.

> The debug probe currently exercises the **server** state plus the positional vanilla consumers. To inspect client
> rendering with mods, use `runClient` and the `/fw` command. Vanilla rain still renders globally in Stage 2; the
> custom renderer is the next step.

## Compatibility checklist

Run each scenario twice when possible: **inside** the blob and **outside** the blob.

| System | What to check | Inside | Outside | Notes |
|---|---|---|---|---|
| Vanilla cauldron | Fills only in the rain | | | Patched via `BlockCauldronMixin`; tested by the game test |
| Vanilla farmland | Hydration / `canLightningStrikeAt` | | | Patched; `BlockFarmland` calls the positional query |
| Vanilla fire | Rain suppression / extinguishing | | | `BlockFire` uses `isRaining` + `canLightningStrikeAt`; positional part patched |
| Vanilla snow/ice | Snow layer / ice formation | | | Snow uses patched `canSnowAtBody`; ice/`canBlockFreezeBody` remains vanilla temperature-based |
| Vanilla beds | Sleeping during rain/thunder | | | The probe sets thunder false |
| Forestry | Bees / butterflies / rain checks | | | Global `isRaining` consumer |
| AgriCraft | Crop growth / hydration | | | Global and positional checks |
| Botania | Rain rituals / hydroangeas / weather-sensitive flowers | | | Global `isRaining` consumer |
| Railcraft | Rain on rails / locomotives | | | Global consumer |
| Biomes O' Plenty | Biome temperature / precipitation | | | Biome-specific behavior |
| Weather2 / Better Rain | Two weather owners | | | Should be deferred, not run together |
| Angelica / NotFine | Renderer/fog ownership | | | Not exercised until the client renderer exists |

Record findings as a short table in this file or in the PR/issue:

```text
Mod: <name> <version>
Scenario: inside/outside
Observed: ...
Expected: ...
Action: patch / defer / document / accept
```

## Baseline verification

The harness has been run in these configurations so far:

| Configuration | Result |
|---|---|
| Vanilla dev world (no other mods) | `79/79 server checks passed`, `14/14 client checks passed` |
| Forestry 4.12.2 + Botania 1.14.2-GTNH + IC2 2.2.828 loaded in the dev run | Mods load; server `79/79` and client `14/14` checks pass; context mixins inject into `World`, `WorldServer`, `BlockCauldron`, and `EntityRenderer` |
| `gameTestClientWorld` integrated-world dry run | `6/6 client-world checks` pass: blob sync, local field, client rain strength, clear-on-stop; the debug renderer runs for the warm-up window |
| Production classpath, `-PsmokeTest` | Server and client both print `FUZZIWEATHERPLUS_SMOKE_TEST_OK` and exit 0 |

The Forestry/Botania/IC2 run is a **load + probe smoke**, not a behavioural bee/crop/rain-ritual test. The
compatibility checklist below is still the manual part.

## Game-test coverage

`ServerGameTests.runDebugRainAsync` (in the `gameTest` source set) verifies the probe itself:

- the field reports full intensity at its center and is dry outside;
- `isPrecipitatingAt` is true inside and false outside;
- the global rain flag rises while the blob is active;
- `rainingStrength` crosses vanilla's `0.2` threshold;
- a cauldron inside the blob fills, while a cauldron outside stays dry despite the global flag (this exercises
  the `BlockCauldronMixin`);
- `canLightningStrikeAt` is true at a warm, sky-visible column inside the blob and false at a dry column outside
  (this exercises the `WorldMixin`);
- a Forestry apiary with a Meadows queen **inside** the blob reports `IS_RAINING`, while the same apiary
  **outside** the blob does not — the tile-position context makes Forestry's plain `world.isRaining()` local
  without a Forestry-specific mixin (the outside apiary in the test world also reports `TOO_HUMID`; that is a
  biome/climate issue, not rain);
- an IC2 solar panel **inside** the blob sees no sun, while the panel **outside** sees sun despite the global
  flag and global thunder being on for the storm elsewhere — the same context path, this time through
  `TileEntity.updateEntity`;
- farmland **inside** hydrates via `canLightningStrikeAt`, while farmland **outside** stays dry;
- a probe **block** scheduled inside/outside sees local rain/thunder; the block-tick context covers all three
  `WorldServer` block-tick paths;
- probe **entities** spawned inside/outside (with their chunks force-loaded) see local rain/thunder; the
  entity-tick context is covered;
- `/weather rain|thunder|clear` bridges to a temporary global field and updates the global flags;
- `/weather clear <seconds>` suppresses new localized weather for the requested window, then expires;
- `IGNORE` mode cancels a real `/weather rain` write and leaves the field and global flags dry;
- a simulated positioned `WorldInfo.setRaining` creates only a local field;
- a real Botania `TileTeruTeruBozu` clears the local field through the positioned writer bridge;
- sleep calls `resetRainAndThunder` but does not clear localized weather;
- `stop` restores a dry global state;
- the field is empty after stop;
- a dedicated 5-second stress window keeps a global blob active while 96 context-probe entities tick, then
  reports server-tick percentiles. `PerfProbe` prints `[FWP-PERF] serverTicks=... p50=... p95=... max=...` and
  fails the suite only on a pathological regression (defaults: p95 200 ms, max 1000 ms; override with
  `-Dfuzziweatherplus.perf.maxP95Ms` and `-Dfuzziweatherplus.perf.maxMs`).

It runs on a worker thread while the server keeps ticking, so it also proves the tick handler is wired up.

`ClientWorldGameTests` (enabled by `gameTestClientWorld`) launches an integrated server world on the client and
verifies:

- the client world and player are available;
- the server-to-client debug blob packet arrives (`ClientDebugWeather.isActive`);
- the local field is precipitating at the player;
- the client world receives a rain strength from the server;
- the stop packet clears the client mirror.

The warm-up window also runs the debug renderer and the vanilla-rain cancellation mixin. A renderer exception
would fail the client run before the test can exit.

The mixin seams are always applied but are no-ops when no probe blob is active, so normal gameplay keeps vanilla
behaviour. The injected call sites are visible in `run/*/.mixin.out/java/net/minecraft/world/World.java` and
`run/*/.mixin.out/java/net/minecraft/block/BlockCauldron.java` when `usesMixinDebug = true`.

## Forestry / apiary compatibility note

Forestry's apiary is a **global-rain consumer**, not a positional one. Its check is effectively:

```java
world.isRaining() && BiomeHelper.canRainOrSnow(biome) && !canFlyInRain(beeModifier)
```

It never asks whether it is raining at the apiary's coordinates. The GUI is also not independently deciding:
the server evaluates the error states and `PacketErrorUpdate` syncs them to the open container.

The generic context layer fixes this without a Forestry-specific patch: the apiary evaluates that check inside
`TileEntity.updateEntity`, so `world.isRaining()` resolves at the apiary position. The game test demonstrates
inside `[IS_RAINING, TOO_HUMID]` and outside `[TOO_HUMID]`. The outside apiary's `TOO_HUMID` is a climate mismatch
for Meadows in that test biome; the rain error is what the test asserts. In a suitable biome, the outside apiary
works normally.

The earlier optional late `BeeMixin` was removed after this test passed with the context layer alone.

## Known limitations (expected at this stage)

- The debug renderer is crude: two crossed quads per column, a fixed texture scroll, and a line ring. It is a
  probe, not the production rain/snow/fog/sound layer.
- Vanilla rain *sound* is still global while the flag is on; only the render path is localized.
- The context layer covers code that runs inside tile/entity/block ticks. It does **not** cover global managers,
  item/GUI/network handlers, or direct `WorldInfo.isRaining()` calls; those still see the global policy.
- Clear suppression is a debug/bridge-level window. The production weather field will need to consult it at the
  system-formation layer (the current debug field has no spontaneous formation to suppress).
- Conflict detection for Weather2/Better Rain/SereneSeasons is not implemented yet; ownership currently disables
  localized weather cleanly but does not mediate between two installed systems.
- Global managers can still see the global policy. GT5U `Pollution` is the known example: it has x/y/z in hand but
  runs from a `WorldTickEvent`, not a tile/block tick.
- BuildCraft's quarry checks weather at its **head** position, not the tile position. A tile-position context is
  approximate for that remote query; a small compat adapter or API query is the correct fix.
- `WorldInfo.isRaining()` direct calls are still global; the audited mods use `World.isRaining()`, but this should
  be revisited for packs that use `WorldInfo`.
- `TileSpecialFlower.updateEntity` can temporarily overwrite its coordinates to a bound RedStringRelay before
  calling the sub-tile; a context captured at `updateEntity` head would be the flower's actual position, not the
  relay. This is an edge case to revisit.
- Botania's TeruTeruBozu writes `world.getWorldInfo().setRaining(...)`; it is a weather *writer*. The positioned
  writer bridge is covered by a real Botania game test (force a successful rain roll in the tile and verify the
  local field clears). The unforced random tick path and other Botania writers (rituals) still need coverage.
- `World.isRaining()` remains global; mods that check it without a position (bees, rain rituals, some crop
  code) still see "weather is happening" even outside the blob. That is the next compatibility question.
- Ice formation (`canBlockFreezeBody`) remains vanilla temperature-based; the probe does not drive temperature.
- No custom rain/snow quads, splash particles, fog, or sound.
- No season/climate input yet; the blob is just a radius and an intensity.
- No persistence; the probe is a command-driven debug tool.
- The debug mixins are intentionally always applied for now. The production sampler will replace the
  `DebugWeather` calls, and the debug seam can then be removed or kept behind a config.

## Next steps after the probe

1. Run the manual checklist with Forestry/Botania/IC2 (and any other pack candidates) inside and outside the
   blob. Record which consumers follow `isRaining()` globally and which follow the positional methods.
2. Decide whether the global-flag policy needs refinement (e.g. per-region truth, or a configurable
   "weather is happening" window) based on those observations.
3. Replace the debug renderer with the production renderer: wind-slanted rain/snow quads, splashes, surface
   sounds, fog, and the side-aware ownership matrix.
4. Decide whether the production simulation should be blob-based, cell-based, or a smooth analytic field.
   The probe's field interface is intentionally small so the answer can change without rewriting consumers.
5. Replace `DebugWeather` with the real sampler, preserving the `isActive`/`isPrecipitatingAt` shape.
