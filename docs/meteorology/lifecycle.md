# Convective lifecycle (checklist IDs: B1–B7, C1–C2)

## Rule
A convective cell has a developing/towering-cumulus stage, a mature stage with precipitation and downdrafts, and
a dissipating stage as the downdraft/outflow cuts off the inflow. Ordinary single cells are short-lived;
supercells are organized by shear and can persist for hours. Prototype 1 implements ordinary single cells only; the
supercell source range is recorded for the later environment/mode prototype.

## Sources
- https://ww2010.atmos.uiuc.edu/(Gh)/guides/mtr/svr/type/sngl/ovr.rxml — single-cell/pulse storms usually last
  20–30 minutes.
- https://www.weather.gov/spotterguide/life — the thunderstorm cell lifecycle has developing, mature and
  dissipating stages; this page gives a 30–60 minute single-cell lifetime, illustrating that sources differ on the
  exact envelope.
- https://www.weather.gov/media/lmk/soo/Supercell_Structure.pdf — supercells have a long lifecycle; 1–4 hours is
  quite common.
- `docs/WEATHER_METEOROLOGY_CHECKLIST.md` — B2–B7, C1–C2.

## Equations and constants
| Quantity | Equation / value | Units | Source | Verified? |
|----------|------------------|-------|--------|-----------|
| Ordinary-cell lifetime | 20–30 minutes | real seconds | UIUC single-cell guide | yes (range differs from NWS 30–60) |
| Supercell lifetime | 1–4 hours | real seconds | NWS Louisville | yes |
| Lifecycle stages | forming → mature → dissipating | — | NWS Spotter Guide | yes (qualitative) |
| Forming end | 0.20 of lifetime | fraction | DESIGN | no (ASSUMPTION) |
| Mature end | 0.75 of lifetime | fraction | DESIGN | no (ASSUMPTION) |
| Radius envelope | 120–300 m | metres | DESIGN | no (ASSUMPTION) |
| Peak intensity | 0.45–0.80 | normalized | DESIGN | no (ASSUMPTION) |
| Time scale | 0.05 simulated seconds per game tick (1:1 real time) | s/tick | DESIGN | no (ASSUMPTION) |
| Motion | 1.5–3.0 blocks/s (wind × 0.15, capped) | blocks/s | DESIGN | no (ASSUMPTION) |

## Common misconceptions this item must avoid
- A supercell is not just a large ordinary cell; it is organized by shear and has a rotating updraft. The
  prototype therefore gives it a different lifetime/radius envelope but does not claim to simulate rotation.
- A single cell does not persist for hours; the profile range keeps it in the tens of minutes.
- The lifecycle curves are envelopes, not a claim that every storm follows exactly the same timing.
- The prototype is not a supercell simulation; rotation, deviant motion and hooks are absent.

## DESIGN (Minecraft mapping)
- State: `Storm` with `ageSeconds`, `lifetimeSeconds`, `LifecycleStage`, `radiusMeters`, `intensity`, `moisture`,
  position and motion.
- Lifecycle: forming ramps radius/intensity up; mature oscillates radius/intensity slightly; dissipating ramps both
  down to zero at the end of the lifetime.
- Time mapping: `StormProfile` stores real-world seconds. `SimulationConfig.secondsPerTick` converts game ticks to
  simulated seconds at the adapter boundary. Default 0.05 simulated seconds per tick (1:1 real time); a 25-minute
  cell therefore lasts 1,500 real seconds (25 real minutes) and 30,000 game ticks. A pack can set a larger
  `secondsPerTick` to compress storms.
- Motion: environmental wind is multiplied by `SimulationConfig.motionScale` (0.15) and capped at 3.0 blocks per
  second. This is a playability scale, not physical advection; the real cell diameter is 10–15 km, while the
  prototype uses 120–300 blocks so a player can actually leave a storm.
- Simplifications/lost: no CAPE, CIN, shear, parcel lifting, downdraft, cold pool or microphysics. Mode selection
  is a seeded roll, not environmental. These are deferred to the environment/diagnostics prototype.
- Config knobs: `secondsPerTick`, `maxStorms`, `spawnIntervalSeconds`, `spawnRadiusBlocks`, `maxMotionBlocksPerSecond`.
  Physical values (lifetimes) and game values (time scale, motion scale) are separate.
- Performance: storm update is O(storms); field sampling is O(storms). The cap is 8 by default. The unit test
  samples 100k points across 16 storms and enforces a loose wall-clock ceiling.

## Tests
- `StormLifecycleTest`: profile lifetime range, stage sequence, radius pulse, dry termination, determinism.
- `WeatherSimulationTest`: auto-spawn cap, deterministic sequence, finite values, multi-storm sampling.
- `WeatherLab`: prints a trace and ASCII field for manual inspection.
