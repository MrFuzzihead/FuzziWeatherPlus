# Compatibility audit — weather reads in common GTNH mods

> **Purpose:** track which mods read rain/thunder, where the read happens, and whether the generic
> tick-position context covers it. This is the working list for the beta compatibility matrix.
>
> **Method:** sources jars where available, `javap -c -p` on dev jars as a cross-check. This is an
> audit, not a promise that every call path is covered.

## Summary

| Mod | Rain/thunder reads | Context coverage | Residual work |
|---|---|---|---|
| Forestry 4.12.2 | Apiary `Bee.getCanWork` → `World.isRaining()` | **Covered** (tile tick) | None; test exists |
| IC2 2.2.828 | Solar generator/destiller, wind mill | **Covered** (tile tick) | Thunder context added; solar test exists |
| Botania 1.14.2-GTNH | Hydroangeas/daybloom, TeruTeruBozu | **Covered** (tile tick) | TeruTeruBozu writer is bridged and tested |
| GT5U 5.09.54.80 | 17 reads, mostly machines/covers | **Covered** for tile ticks | `Pollution` runs from a world-tick manager |
| BuildCraft 7.1/7.2 | Quarry `updateEntity` | Partially (reads head pos) | Needs remote-position adapter/API |
| Railcraft 9.18.x | Water tank `updateEntity` | **Covered** | None known |
| AE2 Unofficial | None | N/A | None |

No audited mod writes `WorldInfo.setRaining/setThundering` except Botania's TeruTeruBozu.

## GT5U

Most GT weather reads funnel through tile ticks:

- `BaseMetaTileEntity.handleRainExposure` (rain exposure, via `updateEntityProfiled`) — all machines.
- `CoverDrain` / `CoverSolarPanel.doCoverThings`.
- `MTEBoilerSolar`, `MTESolarGenerator`, `MTESolarTower`, `MTETeslaTower`, `MTELightningRod`.
- `BlockHellFire.updateTick`.

The exception:

- `Pollution.damageBlock(world, x, y, z)` is called from `tickPollutionInWorld` on a `WorldTickEvent`.
  It has the position, but it is not inside a tile/entity/block tick. A generic world-tick manager cannot
  use the tick-position context without a wrapper. Options: a small GT compat adapter around the
  pollution block operation, or expose `WeatherTruth` for GT to query if it ever gains an API.

## BuildCraft

- `TileQuarry.updateEntity` checks rain at the **quarry head** coordinates (`headPosX/Z`), not at the
  quarry tile. A tile-position context is approximate. Options: a small adapter that pushes the head
  position around that check, or a public `isRainingAt` call in the mod.

## Railcraft

- `TileTankWater.updateEntity` checks rain for the tank/master and a 3x3 sky-exposure flag. Covered by
  tile context.

## AE2

- No weather-state reads. Only `StorageWorldProvider.canSnowAt` returns false (positional override).
  No work needed.

## Botania

- `SubTileHydroangeas.getDelayBetweenPassiveGeneration` and `SubTileDaybloom.canGeneratePassively`
  check `World.isRaining() || World.isThundering()` inside the sub-tile tick. Covered by tile context.
- `TileTeruTeruBozu.updateEntity` reads and writes `WorldInfo` rain. The positioned writer bridge turns
  its clear into a local clear; a real game test forces the random rain roll and verifies the field is removed.
  The unforced random tick path and Botania's rain rituals still need coverage.
- `TileSpecialFlower.updateEntity` can shift coordinates to a bound `TileRedStringRelay` before calling
  the sub-tile. A context captured at the flower tile is not the relay position; edge case.

## Next audit targets

- GregTech covers / pipe coverables (separate tick path from `BaseMetaTileEntity`).
- OpenComputers/ComputerCraft sensors that expose weather state.
- Any mod that calls `world.getWorldInfo().isRaining()` directly.
- Weather writers: TeruTeruBozu, weather-control items/blocks, ritual mods.
