# World-scale climate domains, grid-cell sync and persistence scale (M6.3f)

M6.3f closes integration/scale gaps around the weather itself with bounded features enabled by default after in-game
validation (opt-out; explicit `false` preserves legacy/M6.3e behavior and WeatherApp preset counts). No rendering/UI
redesign, destructive gameplay, CFD/PDE/NWP solver or unbounded world-scale per-cell sync is added.

## 1. Grid persistence scale validation

- `WeatherNbtCodec` always retains dense v4 `TAG_INT_ARRAY` grid keys for legacy v4 reader compatibility and
  writes an optional `m63fSparse` sidecar compound containing index/value arrays when sparse is smaller. Non-finite
  arrays (for example `-Infinity` cooldown sentinels) are never placed in the sidecar. Readers validate any sidecar
  against the dense v4 values (count, index bounds/uniqueness, exact values, no omitted non-zero entries) and fall back
  to dense keys when the sidecar is absent or not written; mismatches throw corruption errors instead of silently
  losing state. `WeatherNbtCodec.setGridSparseEncodingEnabledForTests` toggles sidecar writes for round-trip tests.
- `GridPersistenceTelemetry` records bounded last/max write/read timing, encoded byte estimates using actual
  double/int packing (8 bytes per dense double, 8 bytes per sparse value plus 4-byte index plus sidecar overhead),
  array counts, sidecar sparse counts, columns/points and totals; `/fw weather status` reports
  `gridPersist=...ms/...B/sparse=...`.
- `GridPersistenceScaleTest` exercises 64x64 dense/sparse v4 round-trips with explicit encoded-byte (including
  sidecar contribution) and write/read timing bounds, legacy dense-key checks, sidecar validation and non-finite
  round-trip regression coverage.

## 2. Multi-dimensional/world-scale chunk-aware climate domains

- Pure `ClimateDomainId` (dimensionId + domainKey), `ClimateDomainConfig` and `ClimateDomainManager` support lazy
  domain/region activation, bounded inverse-distance blending (up to 4 regions / configured active cap), analytic edge
  fallback outside active regions, bounded LRU domain eviction, multi-dimension routing and deterministic snapshot/restore.
- `ChunkAwareClimateDomainAdapter` applies a bounded chunk-aware sampling budget, world-border and loaded-chunk checks
  over a `ChunkQuery` seam. Server `WorldChunkQuery` binds to a world's dimension and `chunkExists`, with reflective
  world-border support when available (vanilla 1.7.10 has no world border; legacy worlds remain open). `ServerWeatherRuntime`
  registers per-dimension domains/regions and exposes status `domains=on/<summary>`; disabled configs keep the existing
  local fixed-grid/analytic-edge path untouched.

## 3. Full grid-cell client sync

- `GridSyncConfig` (enabled default, opt-out): interval ticks (20, 10..1200), ROI range (512 blocks, 64..8192), max
  columns (256, 1..1024), payload byte budget (32768, 1024..65536), sparse/delta toggles.
- `SyncedGrid`/`GridSyncPayloadBuilder` build deterministic bounded ROI payloads with FULL/SPARSE/DELTA modes, hard cell
  cap 1024, removed-index cap 1024, payload cap 65536 and truncation flags. Delta payloads contain changed cells and
  removed indices; sparse omits default cells; caps truncate deterministically without unbounded payloads.
- `MessageGridSync` version 1 (CLEAR/SNAPSHOT, fixed cell fields, hard cap validation) rides FML message id 5; disabled
  configs send no grid packets and retain summary-only sync. `ClientGridState` keeps a bounded per-dimension cache,
  applies FULL/SPARSE/DELTA, rejects stale/invalid sequences, caps cells, clears on dimension change/clear/disconnect/
  world unload, and exposes bounded debug summary/cell lookup. No renderer redesign; practical debug/HUD consumption uses
  bounded summaries.

## 4. Config/WeatherApp/tests/docs

- Forge categories `weather.gridsync` and `weather.domains`, enabled by default/opt-out; WeatherApp knobs/provenance, `m63f`
  text/JSON summary/notes, conditional `world_scale.csv`, schema `m6.3f-weather-app-1`; legacy smoke 7, regimes 15,
  climatology 14, baroclinic 14, lightning 15, ensemble 15 counts preserved when new switches are off.
- Tests: `GridPersistenceScaleTest`, `ClimateDomainManagerTest`, `GridSyncPayloadBuilderTest`, `MessageGridSyncTest`,
  `ClientGridStateTest`, `ConfigM63fMappingTest`, `WeatherAppM63fTest`, server game-test status check; the in-game
  profile validation is recorded in `docs/M6.3f_INTEGRATION_SCALE_GAPS_CHECKLIST.md` (client cache internals covered by
  automated tests; no renderer/HUD overlay is added).
