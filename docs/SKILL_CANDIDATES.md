# SKILL.md candidate inventory (observed M6.3b–M6.3h)

This file is the foundation for a future project `SKILL.md`: recurring trouble spots, review/CI/game-test findings and
frequently referenced commands/patterns observed while implementing M6.3b through M6.3h. Counts below are
**observed occurrences** in this repository/branch history and driving session work; they start from the M6.3b work and
are deliberately conservative (earlier occurrences may exist). Do not invent additional counts—each future hit should
increment the table and append a dated hit-log row with evidence.

## Candidate table (observed counts as of M6.3h)

| ID | Candidate / pattern | Observed count | Evidence / source | Guidance to capture in SKILL.md |
|---|---|---:|---|---|
| SK-01 | WeatherApp schema bump requires updating tests hardcoded to previous `m6.3x-weather-app-1` | 5 transitions | M6.3b→c, c→d, d→e, e→f, f→g test schema updates (`WeatherApp*Test`) | Bump `SCHEMA_VERSION` and replace stale schema strings in all tests before running `check`; update docs/schema/CSV counts together. |
| SK-02 | WeatherApp preset/report/config constructor overload chains | 6 milestones | `WeatherAppPreset`, `WeatherAppReport`, `WeatherAppEffectiveConfig`, `AtmosphericSnapshot`, `AtmosphereGrid.Snapshot` touched M6.3b–g | Add new final constructor overload delegating old signatures to defaults; never reorder existing params; update all delegating chains. |
| SK-03 | Forge config final-field assignment during clamp breaks compile | 2 | M6.3d `HydrologyConfig` (`dryThreshold01`), M6.3e `AssimilationConfig` (`covarianceFloor01`) | Compute clamped values into locals before assigning `final` fields; keep cross-field clamps explicit. |
| SK-04 | Formatter JSON section placement breaks outlook/honesty substring tests | 1 | M6.3c `m63c` containing `tornadoPropensity` inserted before `notes` made `outlookJson.contains("tornado")` fail; moved after notes | Add new JSON summary sections after `notes` (or keep outlook block free of new `tornado`-named fields); run paused/honesty WeatherApp tests. |
| SK-05 | Dedicated weatherApp output directories needed for file counts | 1 | M6.3c root `build/reports/weather-app` overwritten by presets; switched to `--output=...` per preset | Always pass unique `--output` per preset when collecting file-count/summary evidence. |
| SK-06 | `spotlessApply` leaves the working tree dirty/formatting churn | 5 recorded gate runs | `spotlessApply check` runs M6.3c/M6.3d/M6.3e/M6.3g/M6.3h | Run `spotlessApply` before `check`; expect working-tree changes after `check`; commit formatted tree. |
| SK-07 | Test assertion overload ambiguity (`assertEquals(int, double, double)`) | 2 | M6.3d `SeasonTrackerTest`, M6.3e `WeatherAppM63eTest`/JUnit compile failures | Use `assertEquals(expectedDouble, actual, delta)` or `assertTrue` for doubles; avoid three-arg int/double mix. |
| SK-08 | Optional NBT/snapshot backward compatibility needs explicit legacy tests | 6 | M6.3b/c/d/e persistence tests (missing keys → zero/disabled/neutral defaults) | Every new optional NBT compound/array needs a read path that tolerates absence and a legacy-decode test; keep version 4 optional. |
| SK-09 | Independent Reviewer catches production-path/boundary bugs | 46 findings across 17 reviews | M6.3c: production renderer not using fidelity boxes, split-child not copying fidelity, zero cap resurrected; M6.3d: ocean current hypot exceeded cap | Before review: check production call sites (not only tests), boundary vector magnitudes, inherited child state, zero/disable edge cases, and add regression tests at exact cap/edge. |
| SK-10 | Game-test counts change when new status checks are added | 6 increments observed | M6.3b 182, M6.3c 184, M6.3d 185, M6.3e 186, M6.3f 187, M6.3h 188 | Record exact `passed/total` counts from logs; run `gameTestServer` before sequential `gameTestClientWorld`. |
| SK-11 | New opt-in preset/domain geometry matters for approaching-storm forecasts | 1 | M6.3e `ensemble` preset at `+450` produced `impactProbability=0`; flipping to `-450` produced predictive warnings | For forecast/warning WeatherApp presets verify storm is approaching observer (position/wind sign) and set horizon/thresholds together; assert nonzero impact/probability. |
| SK-12 | Current vector caps must be enforced on magnitude, not separately per component | 1 | M6.3d Reviewer finding in `AtmosphereGrid.applyOceanMemory`; fixed with `hypot` normalization + test | Whenever two components share `max*Mps`, clamp `hypot` after component clamps and test saturation case. |
| SK-13 | Config knob key names must match effective-config extraction/builder keys | 1 | M6.3e `calibration.recordIntervalSeconds` vs `calibration.calibrationRecordIntervalSeconds` caused unhandled key failure | Generate knob registry, `extractPresetValue`, builder and CSV column names from one shared spec; run effective-config tests for every new key. |
| SK-14 | Docs/checklist need manual-validation "not done" and PR/CI evidence | 7 | M6.3b/c/d/e/f/g/h checklists; manual Phase 1 recorded, focused tornado pass pending | Keep manual validation explicitly not done; record final test/app/game counts and PR/CI run numbers in checklist; don't claim in-game validation. |
| SK-15 | Unbounded sentinel values in snapshots must be explicitly encoded for strict finite NBT/JSON persistence | 1 | M6.3g long-horizon cycle exposed `Front.lifetimeSeconds=POSITIVE_INFINITY` written raw then rejected by `WeatherNbtCodec.readFront`, discarding the full atmosphere/grid snapshot | Encode unbounded sentinels as bounded finite markers (e.g., `0` for Front lifetime) on write, accept both marker and legacy non-finite tags on read, reject invalid negatives/NaN, and add a multi-day save/load cycle plus dedicated sentinel round-trip regression. |
| SK-16 | Disabled optional subsystems intentionally leave some report fields `NaN`, so finite tests must gate on enabled/gridActive flags | 1 | M6.3g randomized fuzz test asserted finite `GridSummary`/`TimelineSlot.maxCloud01` even in grid-disabled iterations | In tests check `grid.enabled`/`slot.gridActive` before finite/bounds assertions on optional subsystem fields; test disabled-path semantics separately from enabled-path finite checks. |
| SK-17 | CI jobs can fail before tests when Gradle/GTNH convention Blowdryer remote script download gets transient HTTP 503 | 2 | GitHub Actions run 52187373982 `In-game server assertions` (main 2f7c450) failed fetching `gtnhShared/spotless.gradle` with `503 Backend.max_conn reached`; PR #26 run 52220104228 `build-and-test` failed fetching `gtnhShared/spotless.eclipseformat.xml` HTTP 503, then passed on failed-job rerun | Check whether failure occurs during Gradle configuration before tests; classify remote/CDN 503 as transient infra, rerun; avoid treating as code regression and note no server-log artifact exists. |
| SK-18 | HUD overlays (barometer/exposure/warning banners) can collide and long raw enum summaries clip mid-word | 1 | M6.3h manual Phase 1 screenshots showed warning line over barometer text, clipped at right edge, raw `lightning_risk` summary; fixed with right-half reserved width, measured ellipsis fitting, concise friendly type labels | Reserve a bounded horizontal column for each HUD group, measure/truncate with ellipsis, omit redundant raw summaries from compact overlays, keep full summaries in commands. |
| SK-19 | Debug forced tornado spawn starts weak because parent seeded rotation barely clears forcing threshold | 1 | M6.3h manual run `/fw weather spawn TORNADO` produced NASCENT strength 0.00-0.02/peakWind 11m/s (forcing ~0.02), funnel effectively invisible and below 18 m/s hazard threshold | Provide an explicit mature/strong test-spawn variant for manual visual/hazard validation while preserving default command/tests; inspect `/fw weather track <id>` condensation/strength before judging rendering. |
| SK-20 | Long single-line debug command output becomes word-vomit in chat; group into indented multiline sections while preserving machine-friendly tokens | 1 | M6.3h focused pass `/fw weather status` ~700 chars and `/fw track` ~450 chars wrapped into unreadable blocks; split status/track/hazards/warnings/verification into grouped lines with two-line storm rows | For command diagnostics, emit multiple short labeled lines/sections with `key=value` tokens preserved; test substring contracts and multiline line counts; keep JSON dump for machine use. |
| SK-21 | Custom client sounds must bypass vanilla positional attenuation when representing global/long-range weather (thunder) | 1 | M6.3h manual lightning pass: `world.playSound(... "ambient.weather.thunder", 1.0F ...)` was inaudible at 50-300m storm ranges except one close strike; vanilla client `WorldClient.playSoundEffect` is a no-op (empty RenderGlobal); fixed by playing at listener via `WorldClient.playSound` with explicit `0.06 + 0.94*exp(-distance/500)` × power-scaled volume and keeping distance delay; mock verification added | For long-range weather sounds, either set listener position/volume explicitly or verify the actual client sound API; do not rely on positional `playSoundEffect`, and test `playSound` arguments with a mock. |
| SK-22 | Vanilla `EntityLightningBolt` renders only ~64 blocks by default; suppressing custom CG channels for nearby vanilla bolts leaves distant CG strikes as sky flashes only | 1 | M6.3h CG tuning run recorded 15–17 CG/0–1 IC and audible thunder but no visible ground bolts; vanilla bolt `renderDistanceWeight=1` (~64 blocks) while CG targets were ~100–284m and custom sync suppresses vanilla-bolt strikes within 512 blocks; added client `NetHandlerPlayClientMixin` setting lightning renderDistanceWeight=8 (512 blocks) | Know vanilla render/simulation ranges before suppressing custom visuals: vanilla lightning bolts render only ~64 blocks, so any storm-scale CG spawn >64m needs extended renderDistanceWeight or custom channel rendering. |

## Hit-count tracking convention (start now)

1. When a candidate above blocks work, causes a review/CI/game-test failure, or requires a repeated lookup:
   - Increment the `Observed count` for its ID by one.
   - Add a row to the hit log below with UTC date, candidate ID, branch/milestone, and concrete evidence path/command
     or finding summary. Never add a count without a corresponding log row.
2. If a new recurring item is found, add a new `SK-xx` row with observed count 1 and a hit-log row. Use `TBD` only when
   historical evidence is genuinely unavailable, not as a guess.
3. At milestone completion, summarize total counts and top candidates in the milestone checklist/PR body; do not
   backfill or inflate counts without evidence.
4. Future SKILL.md should include each candidate's guidance plus the observed hit count/source references so repeated
   trouble spots are prioritized.

## Hit log

| UTC date | Candidate | Milestone/branch | Evidence (observed occurrence) |
|---|---|---|---|
| 2026-12-27 | SK-01 | M6.3c | Schema `m6.3b`→`m6.3c` test string replacements across WeatherApp tests |
| 2026-12-27 | SK-01 | M6.3d | Schema `m6.3c`→`m6.3d` test string replacements |
| 2026-12-27 | SK-01 | M6.3e | Schema `m6.3d`→`m6.3e` test string replacements |
| 2026-12-27 | SK-01 | M6.3f | Schema `m6.3e`→`m6.3f` test string replacements |
| 2026-12-27 | SK-04 | M6.3c | WeatherAppGrid/Microphysics/SurfaceTerrain/Test paused outlook JSON assertions failed until m63c moved after notes |
| 2026-12-27 | SK-05 | M6.3c | Root weatherApp output overwritten by baroclinic/lightning/climatology sequential runs |
| 2026-12-27 | SK-09 | M6.3c | Reviewer findings: renderer path, split-child fidelity, zero tornado cap (3 findings) |
| 2026-12-27 | SK-09 | M6.3d | Reviewer finding: ocean current vector magnitude exceeded `maxCurrentMps` (1 finding) |
| 2026-12-27 | SK-12 | M6.3d | Same reviewer finding, fixed with hypot normalization + `OceanMemoryTest` regression |
| 2026-12-27 | SK-03 | M6.3d | `HydrologyConfig.java` compile error: final `dryThreshold01` reassigned |
| 2026-12-27 | SK-03 | M6.3e | `AssimilationConfig.java` compile error: final `covarianceFloor01` reassigned |
| 2026-12-27 | SK-07 | M6.3d | `SeasonTrackerTest` overloaded `assertEquals(int,double,double,double)` compile errors |
| 2026-12-27 | SK-07 | M6.3e | JUnit assertion overload error during new test compile |
| 2026-12-27 | SK-11 | M6.3e | `WeatherAppM63eTest` `impact=0.0` with `+450` preset plan; fixed `-450` + horizon/threshold tuning |
| 2026-12-27 | SK-13 | M6.3e | `WeatherAppM63eTest` unhandled override key `calibration.recordIntervalSeconds` |
| 2026-12-27 | SK-08 | M6.3b–e | Optional NBT/legacy snapshot tests added in each milestone persistence test |
| 2026-12-27 | SK-06 | M6.3c–e | `spotlessApply check` runs left working tree formatted/dirty |
| 2026-12-27 | SK-10 | M6.3b–d | Game-test counts 182→184→185 as new status checks were added |
| 2026-12-27 | SK-14 | M6.3b–d | Checklists record final counts, Reviewer APPROVE and PR/CI evidence |
| 2026-12-27 | SK-10 | M6.3e | `gameTestServer` increased to 186/186 after adding M6.3e status check |
| 2026-12-27 | SK-10 | M6.3f | `gameTestServer` increased to 187/187 after adding M6.3f status check |
| 2026-12-27 | SK-09 | M6.3f | Reviewer rounds found 10 issues (5 initial + 4 follow-up + 1 doc follow-up: per-player sync, v4 dense sidecar, payload header cap, domain budget, client delta recovery; sidecar nonfinite/bytes, raw edge, pruned maps, FML disconnect; subsystem sparse format wording) |
| 2026-12-27 | SK-02 | M6.3b–e | Constructor overload/final-delegation updates across WeatherApp/report/snapshot classes |
| 2026-12-27 | SK-02 | M6.3f | WeatherAppPreset/Report/EffectiveConfig constructor overload extensions |
| 2026-12-27 | SK-09 | M6.3f | Game-test duplicate local variable collisions (`oldGrid`) after status-check blocks compressed/renamed; fixed with unique M6.3d/f names |
| 2026-12-27 | SK-09 | M6.3e | Reviewer find: verifier NBT cap 512 < maxSamples 5000; unused ensemble knobs; legacy NBT test not invoking readFromNBT (3 findings) |
| 2026-12-27 | SK-08 | M6.3e | Optional m63e NBT verifier record cap mismatch caused valid >512-record saves to be discarded; fixed + 600-record test |
| 2026-12-27 | SK-08 | M6.3f | Sparse v4 grid encoding added with explicit dense legacy read compatibility test |
| 2026-12-27 | SK-14 | M6.3e | New M6.3e checklist created with manual-validation NOT DONE and gate evidence |
| 2026-12-27 | SK-14 | M6.3e | Checklist updated with PR #23 and CI passing run numbers 52150218305/52150218665 |
| 2026-12-27 | SK-01 | M6.3g | Schema `m6.3f`→`m6.3g` test string replacements across WeatherApp tests |
| 2026-12-27 | SK-02 | M6.3g | `WeatherAppReport` spatial timeline constructor overload added with delegating default |
| 2026-12-27 | SK-06 | M6.3g | `spotlessApply` formatting churn during new M63g test runs (HUD/test line wraps) |
| 2026-12-27 | SK-15 | M6.3g | Long-horizon cycle test exposed Front unbounded lifetime NBT read failure; fixed finite `0` sentinel + legacy infinity acceptance + dedicated regression |
| 2026-12-27 | SK-16 | M6.3g | Fuzz sweep asserted finite grid/timeline fields when grid disabled (NaN semantics); gated assertions on enabled/gridActive |
| 2026-12-27 | SK-14 | M6.3g | M6.3g checklist records manual-validation not done and gate/reviewer/PR/CI evidence |
| 2026-12-27 | SK-09 | M6.3g | 6 review rounds found 16 issues (flush-before-spatial-sample, optional-field NaN/flags, verification-rate denominators, seed-independent digest/overrides, paused slots, fuzz/sentinel/tautology/doc accuracy); fixed all |
| 2026-12-27 | SK-06 | M6.3g | Final gate sequence `spotlessApply check` passed with 871 tests/200 classes; standalone client-world game test passed 28/28 after clearing stale local fixture |
| 2026-12-27 | SK-14 | M6.3g | Checklist records 871 tests, app file counts/spatial rows, 187/187 server + 28/28 client checks and Reviewer APPROVE; PR/CI evidence to append after CI |
| 2026-12-27 | SK-14 | M6.3g | PR #25 CI PASS: Tests 871 passed, build-and-test, Dedicated server boot, In-game server assertions |
| 2026-12-27 | SK-17 | M6.3h | Actions run 52187373982 `In-game server assertions` failed before tests: GTNH convention Blowdryer fetch of `gtnhShared/spotless.gradle` returned HTTP 503 Backend.max_conn reached |
| 2026-12-27 | SK-18 | M6.3h | Manual Phase 1 screenshots showed warning HUD overlapping pinned barometer, clipped mid-word, with raw `lightning_risk` summary; fixed HUD line formatting/layout + goldens |
| 2026-12-27 | SK-10 | M6.3h | Added `fw weather spawn TORNADO MATURE` server game check; expected server checks 188/188 after gate |
| 2026-12-27 | SK-14 | M6.3h | New M6.3h checklist records Phase 1 manual observations, CI 503 failure, and pending focused tornado pass; manual validation not claimed complete |
| 2026-12-27 | SK-19 | M6.3h | Manual Phase 1 `/fw weather spawn TORNADO` spawned weak NASCENT EFU tornado (peakWind 11 m/s, forcing ~0.02); added mature debug spawn variant for focused testing |
| 2026-12-27 | SK-06 | M6.3h | `spotlessApply check` gate run passed 872 tests/200 classes with formatting churn |
| 2026-12-27 | SK-10 | M6.3h | `gameTestServer` passed 188/188 after adding `fw weather spawn TORNADO MATURE` check |
| 2026-12-27 | SK-09 | M6.3h | 4 finding review rounds found 9 issues (debug forcing persistence, HUD tiny-width, radius cap clamp, game-test event correlation/result semantics x2, snapshot test coverage, docs wording/claims); all fixed, Reviewer APPROVE |
| 2026-12-27 | SK-14 | M6.3h | Checklist records 872 tests/200 classes, 188/188 server, 28/28 client (after local tick-skip flake), Phase 1 manual log and CI failure 52187373982; focused tornado pass pending |
| 2026-12-28 | SK-14 | M6.3h | PR #26 CI PASS: Tests 872 passed, build-and-test, Dedicated server boot, In-game server assertions |
| 2026-12-27 | SK-20 | M6.3h | First focused mature-tornado pass chat output still single-line word-vomit (~700-char status, ~450-char track, long hazard/warning/verification rows); converted to grouped multiline chat sections with preserved tokens |
| 2026-12-27 | SK-17 | M6.3h | Second occurrence: PR #26 build-and-test run 52220104228 failed Gradle config fetching `gtnhShared/spotless.eclipseformat.xml` HTTP 503; failed-job rerun passed tests 872 + build-and-test |
| 2026-12-27 | SK-14 | M6.3h | CHAT-1 follow-up (`0a70353`) CI passed tests 872 + server jobs; build-and-test passed on rerun after transient 503 |
| 2026-12-28 | SK-21 | M6.3h | Manual M6.3a pass: thunder quiet/absent for distant IC/CC strikes; `playThunder` used volume 1.0F; fixed to listener-position `World.playSound` with distance/power-scaled volume + mock verification test |
| 2026-12-28 | SK-22 | M6.3h | Manual CG-heavy pass (`CG Chance=0.9`): 15–17 CG strikes, thunder heard but no visible ground bolts at 100-284m; vanilla EntityLightningBolt 64-block renderDistanceWeight too short; added NetHandlerPlayClientMixin to raise client lightning render range to 512 blocks |
| 2026-12-27 | SK-09 | M6.3h | CHAT-1 follow-up review: 4 findings across 2 rounds (M6.3d/e status token contract, duplicate loaded= prefix, docs verification/pending wording, stale focused-pass text); fixed and APPROVED |
| 2026-12-27 | SK-14 | M6.3h | CHAT-1 follow-up local gates recorded: check 872 tests/200 classes, apps 3/7 files, server 188/188 (after one local fixture flake retry), client 28/28; PR CI appended after push |
| 2026-12-27 | SK-19 | M6.3h | Focused mature pass verified `/fw weather spawn TORNADO MATURE` produced MATURE strength .85-.81, peakWind 79 m/s, TORNADO SEVERE hazard/warning, clean HUD warnings, and resolved=n/a; funnel boxes visible but placeholder/floating |

Counts in the candidate table are initialized from these observed log families; future additions must increment the
table and add a dated log row.
