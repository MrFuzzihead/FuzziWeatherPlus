# Storm electrification, lightning strikes and thunder (M6.3a)

M6.3a replaces the old mature-storm lightning timer with a bounded deterministic electrification and
stroke-type core, then hooks it into Minecraft presentation, targeting and vanilla-like effects. It remains a
design-level storm proxy: no electrostatic field solver, stepped-leader physics or electrical-network model is
claimed.

## Pure-core model (`weather.lightning`)

| Type | Role |
|---|---|
| `LightningConfig` | Immutable bounded tuning for charge build/decay, onset/shutdown hysteresis, updraft/ice/instability weights, IC/CC/CG weights, flash interval bounds, inside-storm ground radius, cloud-to-cloud reach, leader/branch counts and caps. |
| `LightningType` | `INTRA_CLOUD` (IC), `CLOUD_TO_CLOUD` (CC), `CLOUD_TO_GROUND` (CG) with labels and ordinal validation. |
| `ElectrificationState` | Immutable storm state: charge, positive/negative charge centers, separation, last production, flash timer/rate, electrified flag, flash sequence and pending flash sequence. |
| `LightningModel` | Pure update from storm condition inputs (active, lifecycle stage, intensity, moisture, instability, hail/graupel ice proxy, cold pool) with hysteresis and flash scheduling. |
| `LightningFlashRequest` | Deterministic flash signal emitted by a storm for the simulation to turn into one strike event. |
| `LightningPoint` / `LightningBranch` | Bounded channel points (`x,z,altitude01`) and immutable branch polylines. |
| `LightningTarget` / `LightningTargetProvider` | Optional platform refinement hook for a CG target inside the storm; pure default keeps the sampled point. |
| `LightningStrikeFactory` | Deterministic IC/CC/CG selection, inside-storm spatial targeting, leader/branch geometry generation and snapshot-safe strike construction. |
| `LightningAudioDelay` | Distance-to-thunder delay helper (343 m/s, 20 ticks/s, capped at 240 ticks). |

### Electrification and flash cadence

`LightningModel.update` computes an updraft proxy from storm intensity, an ice/graupel proxy from `max(hail,
environment.graupelProxyAt)`, and blends them with instability and moisture using configured weights. Mature storms
meeting `minIntensity01`/`minMoisture01` build charge toward 1; other stages/storms decay charge. Hysteresis starts
electrification at `onsetCharge01` and ends it only when charge falls below `shutdownCharge01`, the storm leaves the
mature stage or the storm is inactive. Positive/negative centers and charge separation are bounded proxies derived
from the current charge, updraft and ice/graupel terms.

Once electrified, a storm's flash interval interpolates between configured max and min intervals by a bounded vigor
proxy (charge, updraft, ice, instability): 1.5–8.0 seconds by default, faster in stronger/icier storms. Each due flash
increments the storm's flash sequence and sets a pending request; `WeatherSimulation` consumes it deterministically.
When electrification is disabled or a storm is inactive, charge, separation and pending flashes are cleared,
electrified becomes false, and the monotonically increasing flash sequence is preserved so re-enabling never reuses
earlier strike geometry; pausing an offscreen storm freezes its state until it resumes.

`Storm` exposes `isElectrified()`, `electrificationCharge01()`, `positiveCharge01()`, `negativeCharge01()`,
`chargeSeparation01()`, `lightningFlashRatePerSecond()`, `lightningFlashSequence()` and
`consumeLightningFlash()`. `StormEnvironment.graupelProxyAt` feeds grid microphysics graupel/hail state into
electrification when the grid is active (zero on legacy environments). `StormSnapshot` stores the full
`ElectrificationState` so snapshot/restore continues deterministically.

### Strike types, targets and geometry

`LightningStrikeFactory.createFlash` derives a per-flash deterministic stream from simulation seed, storm id, flash
sequence and strike id. It selects IC/CC/CG by normalized configured weights (defaults 0.65/0.20/0.15; pure-core selection is
deterministic and reproducible):

- **CG:** target sits inside the source storm footprint (`radius * groundStrikeRadiusFraction`, default 0.85 of
  `storm.radiusMeters()`), optionally refined by `LightningTargetProvider` only if the refined point stays inside the
  storm; invalid/out-of-storm/throwing providers fall back to the sampled in-storm point. The channel runs from cloud
  base (`altitude01=0`) to ground (`1`) with bounded deterministic jitter and branches.
- **IC:** start/end points sample inside the storm cloud footprint (default 0.75 of storm radius) at cloud altitudes;
  the channel and branches remain in the cloud footprint.
- **CC:** endpoints sample inside the source storm and the nearest eligible neighboring simulated storm within the
  configured cloud-to-cloud reach `(r1+r2)*(0.5+cloudStrikeSpreadFactor)`; every channel and branch point is
  constrained to the union of the two storm footprints. With no neighbor, a reflected/constrained second lobe inside
  the source storm is used and all geometry stays in that footprint so CC remains distinct and bounded.

Every strike stores bounded finite geometry: id, storm id, type, reference point, power, time, start/end points and
altitudes, up to 32 channel points and up to 12 branches of up to 32 points each. `LightningStrike.Snapshot` preserves
all geometry for persistence. `WeatherSimulation` tracks total, IC, CC and CG counts, assigns monotonically increasing
strike ids (`nextLightningId`) and retains at most `maxResidentStrikes` events (default 64; expired after 3 simulated
seconds). Existing `LightningStrike(stormId,x,z,time,power)` and `SyncedLightning(...)` constructors remain as legacy
CG defaults.

## Observed hazard, warning and thunder-broadcast integration

- **Thunder across the storm radius for the whole electrified period:** `ServerWeatherRuntime.withLightning` and
  `thunderStrengthAt` return thunder truth `1.0F` for any position inside an active, simulated, electrified storm's
  radius, not only during the 3-second strike window; visible strikes within 768 blocks still provide the legacy
  fallback strength. `ClientWeatherState` mirrors the same rule from synced storm electrification fields and returns
  `1.0F` inside an electrified storm radius, or the nearby visible strike's power within 768 blocks (far strikes do not
  invent thunder at the queried position); its dimension-only summary reports whether thunder exists in that dimension. `WorldInfo.isThundering`/`thunderStrength` and `WeatherTruth`/
  `WeatherAPI.isThunderingAt` therefore report thundering throughout the electrified storm, including between flashes.
  No flash is invented by this broadcast; it is current electrification state. Paused/offscreen non-simulated storms
  do not broadcast active thunder.
- **Observed lightning hazard/warning:** `HazardMonitor` now derives the `LIGHTNING_RISK` footprint from active
  simulated electrified storms (`radius = max(lightningRadiusMeters, storm.radiusMeters)`, intensity from charge) and
  refreshes it for the hazard duration; stand-alone/synthetic strikes with no electrified storm still create the
  legacy strike-centered risk circle. The warning text/geometry reflects the current electrified storm footprint
  instead of only a post-strike center; warnings remain observed/current-hazard-only and never forecast future tornado
  or strike outcomes.

## Minecraft gameplay, targets and presentation

- **Config:** existing `Enable Lightning` in `weather.severe` remains the master switch. New category
  `weather.lightning` adds pure-core tuning plus `Enable Lightning Gameplay Effects` (default true), `Entity Target
  Chance` (0..1 default 0.12), `Prefer High Ground` (default true) and `Conductor Block Tokens` (default
  `"lightning_rod,lightningrod"`). `Config.lightningConfig()` maps the pure tuning and follows the master switch.
- **CG vanilla-like effects:** when gameplay effects are enabled, `ServerWeatherRuntime` spawns a vanilla
  `EntityLightningBolt` once for each new visible CG strike at its in-storm target ground position. This deliberately
  reuses vanilla lightning behavior: visual bolt, thunder sound, fire placement governed by `doFireTick` and world
  difficulty, entity damage/strike (`onStruckByLightning`, creepers/villagers/etc. through vanilla/Forge hooks), and
  vanilla broadcasts to players within 512 blocks. M6.3a adds no custom block/entity damage code and does not override
  gamerules or difficulty. IC/CC never spawn ground bolt entities or cause fire/damage. If gameplay effects are
  disabled, CG strikes keep custom synced visual/sound presentation only (no vanilla bolt/fire/damage).
- **Server target provider:** `WorldLightningTargetProvider` refines an already in-storm CG target. It can redirect to
  a nearby grounded living entity inside the storm footprint with the configured chance (creative players and
  lightning bolts ignored), prefer the highest loaded terrain candidate inside the footprint, and detect configured
  conductor/rod block tokens near candidate surfaces. Vanilla 1.7.10 has no lightning rod block; modded conductors
  are supported through `Conductor Block Tokens`. Out-of-storm/invalid results are never used.
- **Client sync:** `MessageWeatherSync` carries storm electrification fields (`electrified`, charge, separation,
  flash rate) and extended `SyncedLightning` payloads (id, type, start/end points and altitudes, channel points and
  branches, bounded by protocol constants). `ClientWeatherState` dedupes by strike id (legacy fallback key for old
  packets), updates flash strength, schedules delayed thunder based on player distance via `LightningAudioDelay` (max
  12 s), and prunes due sounds on ticks; `WeatherRenderer` draws CG/IC/CC channels and branches using cloud-base/
  ground-relative altitudes (fallback legacy 7-segment visual for old geometry). For a vanilla-spawned CG strike the custom
  lightning entry is omitted for players within 512 blocks (vanilla entity packet already provides bolt/sound), while
  players beyond 512 blocks still receive the bounded custom geometry/delayed-thunder presentation; custom IC/CC and
  fallback CG always use the delayed custom thunder queue.
- **Commands/status:** `/fw lightning` prints total/IC/CC/CG counters, active gameplay setting, per-storm
  electrification/charge/separation/flash rate/flash sequence and recent strike geometry summaries; `/fw weather status`
  adds a lightning summary line; existing `/fw hazards`/`warnings` expose the electrified risk footprint.

## WeatherApp and persistence

- New `lightning` preset (severe mature supercell, 300 s default, full grid/surface/terrain/microphysics + M6.2f
  hazards/warnings/verification) demonstrates electrification, IC/CC/CG counts, thunder-radius notes and observed
  lightning risk warnings. It writes 15 files with `--format=all` (same conditional M6.2f CSV set).
- All `lightning.*` app knobs have validated ranges and default/preset/override provenance in
  `WeatherAppKnobOverrides`/`WeatherAppEffectiveConfig`; `AtmosphericRuntime.Builder.lightningConfig(...)` passes the
  effective tuning into the shared simulation. App text/JSON add a `lightning` summary section and notes; schema is
  `m6.3a-weather-app-1`. `WeatherReport`/`weather-report.txt` already exposes total `lightningCount`.
- `WeatherSavedData`/`WeatherNbtCodec` persist storm electrification compounds and top-level `nextLightningId`,
  total/IC/CC/CG counters and detailed active strike geometry (channel/branches) while remaining backward-compatible
  with older saves lacking those optional keys. Malformed values are rejected by the v4 codec and fall back with
  warnings like other optional sections.

## Assumptions, simplifications and out of scope

- `ASSUMPTION` — electrification is a bounded deterministic proxy driven by updraft/intensity, hail/grid graupel,
  instability and moisture; there is no electrostatic field solver, charge transport, leader stepping or lightning
  attachment physics.
- `ASSUMPTION` — strike type weights are global deterministic probabilities; spatial CG targets are uniform inside the
  configured storm footprint fraction before optional terrain/entity/conductor refinement. IC/CC are cloud-only and
  never cause ground effects.
- `ASSUMPTION` — vanilla `EntityLightningBolt` owns vanilla fire/damage/entity effects when gameplay effects are on;
  fires/damage therefore follow world `doFireTick`, difficulty and vanilla/Forge hooks. Thunder for custom strikes is
  distance-delayed presentation; vanilla bolts use vanilla sound behavior.
- **Deferred / out of scope:** full electrostatic/fluid lightning physics, calibrated IC/CC/CG climatology, custom
  lightning-rod blocks (1.7.10 has none; token hook only), pre-strike probabilistic ground-risk prediction, M6.3b+
  destructive hazard/gameplay systems beyond vanilla bolt effects, barometer/siren redesign, full CFD/bin
  microphysics/NWP, future tornado prediction. Manual in-game validation remains unrecorded.
