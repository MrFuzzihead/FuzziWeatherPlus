# Weather Mod: Meteorology Source of Truth and Implementation Checklist

Target: localized weather mod for Minecraft 1.7.10 (Forge). Audience: coding agents.
Compiled: 2026-12-08. Scope: convective weather first (storm development, moisture, merging, supercells, hook echoes, tornadoes, hail, outflow). Tropical cyclones, winter weather and synoptic cyclones are out of scope until the owner says otherwise.

---

## 0. Agent protocol (read first)

1. **Cite before you code.** Before implementing any item, open the cited source and write the rule, equation and constants into `docs/meteorology/<topic>.md` with the source URL. Code comments point at that file.
2. **Status tags.** Mark every checklist item `[ ]` todo, `[~]` simplified (say how and why), `[x]` done, or `[-]` skipped (say why).
3. **No unsourced physics.** If a rule cannot be traced to a source in this file or one you found yourself, label it `ASSUMPTION` in code and in the docs file. Do not present it as meteorology.
4. **Dagger rule.** Formulas marked with a dagger (†) were written from general knowledge, not read from a source during compilation. Check them against the named source before relying on them. Formulas without a dagger were seen in the cited source.
5. **Constants live in config.** Every tuning constant gets a physical value (with source) and a game value (with reason for the difference).
6. **Licenses.** Reference repos are for understanding algorithms. Check each repo's license before copying code. CM1 has its own download license; read it.
7. **Separate science from design.** Items tagged `DESIGN` are Minecraft decisions, not meteorology. Keep them in a different docs section.

---

## 1. Source index

| ID | Source | URL | Use it for |
|----|--------|-----|-----------|
| S1 | NWS Louisville scientific training documents (supercell structure, single cell, squall line/bow echo, MCS, tornadogenesis, hail) | https://www.weather.gov/lmk/trainingdoc | Primary structural reference for each storm type |
| S2 | Supercell Thunderstorm Structure and Evolution (NWS Louisville) | https://www.weather.gov/media/lmk/soo/Supercell_Structure.pdf | Mesocyclone, hook echo, WER, FFD/RFD |
| S3 | Penn State METEO 3, supercells and tornadoes | https://courses.ems.psu.edu/meteo3/node/2035 | Supercell anatomy, hook vs. kidney-bean echo |
| S4 | NWS Birmingham basic spotter training (classic, LP, HP, line-embedded) | https://www.weather.gov/media/bmx/skywarn/BasicSpotterGSAT.pdf | Supercell subtypes and what each looks like |
| S5 | NWS JetStream online weather school | https://www.noaa.gov/jetstream | Fundamentals: moisture, instability, lift, life cycle, hazards |
| S6 | WDTD convective storms glossary | https://training.weather.gov/wdtd/courses/rac/documentation/rac19-conv-storms-glossary.pdf | Definitions (cap, cold pool, cell, CIN, LFC, etc.) |
| S7 | Stull, Practical Meteorology (free textbook), Ch. 14 Thunderstorms | https://www.eoas.ubc.ca/books/Practical_Meteorology/mse3/Ch14-Tstorms.pdf | Worked equations: CAPE, updraft velocity, hodographs, storm motion, bulk Richardson number, CIN, triggers |
| S8 | COMET MetEd: storm type as a function of buoyancy and shear | https://www.meted.ucar.edu/convectn/ausstorm/storm.htm | Bulk Richardson number, which process dominates which mode |
| S9 | SPC Supercell Composite Parameter | https://spc.noaa.gov/exper/soundings/help/scp.html | SCP formula and interpretation |
| S10 | RKW theory papers | Bryan/Rotunno/Weisman, "What is RKW Theory?": https://ams.confex.com/ams/26SLS/webprogram/Manuscript/Paper211731/bryan_rotunno_weisman_2012.pdf ; Weisman and Rotunno 2004: https://www.inscc.utah.edu/~krueger/6150/WeismanRotunno2004.pdf ; Coniglio 2012: https://training.weather.gov/wdtd/courses/rac/severe/multicell-motion/story_content/external_files/Coniglio_2012.pdf | Cold pool vs. low-level shear, squall line structure |
| S11 | Storm mergers and boundary interactions | Hastings et al., merger types: https://ams.confex.com/ams/26SLS/webprogram/Manuscript/Paper212519/HastingsSLS2012.pdf ; review of supercell interactions: https://par.nsf.gov/servlets/purl/10386544 ; 27-28 Apr 2011 merger statistics: https://repository.library.noaa.gov/view/noaa/53946 ; merger climatology: https://repository.library.noaa.gov/view/noaa/37581/noaa_37581_DS1.pdf | Merger outcomes and what controls them |
| S12 | Enhanced Fujita scale (NWS) | https://www.weather.gov/oun/efscale | Tornado intensity classes |
| S13 | Kessler warm-rain microphysics | NCEP/DCMIP Fortran: https://ftp.emc.ncep.noaa.gov/gc_wmb/jpeng/DCMIP2016/interface/kessler.f90 ; WRF module: https://www2.mmm.ucar.edu/WG2bench/WRFV2/phys/module_mp_kessler.F ; autoconversion notes: https://www.inscc.utah.edu/~krueger/6150/autoconversion.pdf ; libcloudph++ paper: https://arxiv.org/pdf/1310.1905 | Condensation, rain formation, rain fall speed |
| S14 | Dobashi et al., cloud animation by cellular automaton | https://history.siggraph.org/?p=118250 ; plain-language walkthrough: https://graphics.stanford.edu/courses/cs348b-competition/cs348b-05/clouds/index.html | Cheap cloud growth rules suited to games |
| S15 | NWS WDTD warning-method summary (hail size classes, supercell warning points) | https://training.weather.gov/wdtd/courses/rac/documentation/rac-warn-method.pdf | Hail thresholds, "hook is not a tornado" caveat |

---

## 2. Reference implementations (code you can read)

| ID | What | Where | Good for | Caveats |
|----|------|-------|----------|---------|
| R1 | **MetPy** (Python) | Docs: https://unidata.github.io/MetPy/dev/examples/calculations/Sounding_Calculations.html ; `supercell_composite`: https://unidata.github.io/MetPy/dev/api/generated/metpy.calc.supercell_composite.html | Reference implementations of CAPE/CIN, LCL, bulk shear, storm-relative helicity, Bunkers storm motion, critical angle, supercell composite, significant tornado parameter. Use as the oracle for golden tests. | Python and pint units. Port the math, not the code structure. |
| R2 | **SHARPpy** (Python) | https://github.com/sharppy/SHARPpy | Second, independent sounding-analysis oracle; developed with SPC involvement. | GUI-oriented project. Use its routines for cross-checks. |
| R3 | **CM1** (Fortran, NCAR) | Home: https://www.mmm.ucar.edu/models/cm1 ; GitHub: https://github.com/NCAR/CM1 ; quick start: https://www2.mmm.ucar.edu/people/bryan/cm1/user_guide_brief.html | Full-physics idealized thunderstorm model (3D, non-hydrostatic). Ships a supercell test configuration. Generate reference storms to compare qualitatively (cold pool shape, hook formation, splitting). | Needs Fortran and HPC-style setup. Far too heavy to port. Use as a "what should happen" oracle, never as a runtime. |
| R4 | **Kessler microphysics** | See S13 | A few hundred lines. Best candidate for a simplified per-storm moisture and rain model: vapor, cloud water, rain water, no ice. | No ice, so no hail physics. Hail is a separate parameterization. |
| R5 | **libcloudph++** (C++) | https://arxiv.org/pdf/1310.1905 | Readable single-moment bulk warm-rain formulation with autoconversion, accretion and sedimentation. | Library is research-grade; read for structure. |
| R6 | **Cellular-automaton clouds** | See S14. A coupled-map-lattice extension with continuous values is described by Kobak and Alda (2017): https://yadda.icm.edu.pl/baztech/element/bwmeta1.element.baztech-7c568d1d-f46f-49bc-a645-5488d8f30c5a/c/CS_Kobak_Alda_2017_3.pdf | Cheap cloud growth, extinction and advection on a grid. Fits a tick budget. | Produces cumulus-like clouds only; no storm dynamics. |
| R7 | **Weather2** (Minecraft Forge, Java) | Fork: https://github.com/Minothor/weather2 (requires CoroUtil: https://github.com/Corosauce/CoroUtil). Feature list: https://www.curseforge.com/minecraft/mc-mods/weather-storms-tornadoes | Prior art for localized storms in Minecraft: rain clouds that gather moisture from water and moist biomes, stormfronts driven by biome temperature differences, particle-based hail and debris for performance. | Compiled from READMEs only; source not reviewed. Check license before reusing anything. |
| R8 | **MCP servers** | rustmet `wx-mcp`: https://github.com/FahrenheitResearch/rustmet ; Open-Meteo MCP: https://github.com/cmer81/open-meteo-mcp ; Tempest MCP: https://github.com/briandconnelly/mcp-server-tempest | `wx-mcp` exposes real model soundings and convective parameters (CAPE, SRH, shear) plus thermodynamic and stability calculations. Use it to pull real soundings as test fixtures. | These serve real observations and forecasts. None simulates storm *formation*. Not tested by the compiler. |

No open-source "storm formation for games" engine other than Weather2-style mods was found during compilation, and no MCP server that models formation physics.

---

## 3. Checklist

Format: `ID  item. Sources. Formulas (Appendix A).`

### A. Environment ("ingredients")
- [ ] A1 Low-level moisture field (dewpoint or mixing ratio) with sources (water, moist biomes, rain evaporation) and sinks (condensation, dry air mixing). S5, S7. F1-F3.
- [ ] A2 Temperature and stability profile, simplified to a few layers (surface, low, mid, upper). Parcel lifting uses dry then moist adiabatic rates. S7. F5-F7.
- [ ] A3 Instability metric (CAPE-like) computed from A1 and A2, plus a most-unstable or mixed-layer choice documented. S7, R1. F8.
- [ ] A4 Capping inversion and CIN: a strong cap suppresses initiation until the cap is eroded or lift is strong enough. S6, S7. F8.
- [ ] A5 Lift mechanisms as discrete objects: fronts, drylines, outflow boundaries, terrain. S5, S7.
- [ ] A6 Vertical wind profile (speed and direction change with height) as a first-class field, not an afterthought. Needed for bulk shear, helicity and storm motion. S7, S8. F10-F13.
- [ ] A7 Diurnal cycle: daytime mixed-layer growth capped by stable air, stronger heating in the afternoon. S6.
- [ ] A8 Air masses and boundary movement (warm/cold, dry/moist contrasts). S5.
- [ ] A9 DESIGN: grid resolution, how many vertical layers, and where wind profile data lives per chunk or region.

### B. Initiation and the single-cell life cycle
- [ ] B1 Initiation requires moisture + instability + lift together (and cap breached). S5. F8.
- [ ] B2 Towering cumulus stage: updraft only, growing cloud. S5.
- [ ] B3 Mature stage: updraft and downdraft coexist; rain, lightning, anvil. S5.
- [ ] B4 Dissipating stage: downdraft dominates and cuts off the updraft. S5.
- [ ] B5 Precipitation loading and evaporative cooling produce the downdraft and surface outflow (cold pool). S6, S7. F9.
- [ ] B6 Realistic durations: ordinary cells roughly 20-30 minutes; cells inside supercells are steadier and last far longer. S6.
- [ ] B7 DESIGN: time-compression factor between real minutes and game ticks; document it once and reuse it for every duration.

### C. Storm modes
- [ ] C1 Mode is chosen by the environment, not by a random roll. S8.
  - Ordinary cell: buoyancy dominates, weak shear.
  - Multicell: cold-pool and shear interaction dominates.
  - Supercell: updraft and shear interaction dominates.
  - A given CAPE and shear can support more than one mode, so use indices as guidance with some spread, not hard thresholds. S8. F11.
- [ ] C2 Single cell and pulse storms. S1.
- [ ] C3 Multicell clusters with new cells forming along the gust front. S1, S10.
- [ ] C4 Squall line / QLCS and bow echo, including rear-inflow notch. S1, S10.
- [ ] C5 Supercell subtypes: classic, low-precipitation (LP), high-precipitation (HP), line-embedded. S4.
- [ ] C6 Mesoscale convective system (MCS) as an organized cluster. S1.
- [ ] C7 Sanity score using SCP / STP style composites for "is this a supercell environment". S9, R1. F14, F15.

### D. Supercell internals
- [ ] D1 Sustained rotating updraft (mesocyclone). Supercells commonly live 1-4 hours. S2.
- [ ] D2 Forward-flank and rear-flank downdrafts (FFD/RFD) and storm-relative inflow into the updraft. S2, S3.
- [ ] D3 Weak echo region (WER) and bounded WER where the updraft holds precipitation aloft. S2.
- [ ] D4 Hook echo emerges from precipitation wrapping around the mesocyclone via the RFD. It must come out of the simulated precipitation field, not a painted shape. S2, S3.
- [ ] D5 A hook means "supercell processes," not "tornado guaranteed." Model tornado probability separately. S2, S15.
- [ ] D6 Some supercells show no hook (kidney-bean echo) and can still produce tornadoes. S3.
- [ ] D7 HP storms can rain-wrap a tornado (hard to see), LP storms are visible and sculpted. S4.
- [ ] D8 Storm motion deviates from the mean wind (right-mover in typical Northern Hemisphere hodographs; left-mover possible). S7, R1. F13.
- [ ] D9 Storm splitting in strong shear and cyclic mesocyclone behavior (optional but listed so it is a conscious skip). S1.

### E. Hazards
- [ ] E1 Tornadogenesis as a probabilistic outcome tied to the low-level mesocyclone and RFD, not a coin flip each tick. S1 ("Tornadogenesis in Supercells: The Three Main Ingredients"), S2. F17.
- [ ] E2 Tornado life cycle (forming, mature, dissipating) with a vortex profile and pressure deficit. F18.
- [ ] E3 Tornado intensity classes (EF scale), damage-based, not just wind speed. S12. F19.
- [ ] E4 Hail: size depends on updraft strength; falls only when updraft cannot hold it; severity classes (severe 1 in, significant 2 in, giant 4 in). S15. F20.
- [ ] E5 Straight-line wind and downbursts from the downdraft and cold pool. S1.
- [ ] E6 Lightning. S5.
- [ ] E7 Flash flooding from slow or repeatedly passing storms. S1.

### F. Interactions (merging, boundaries, competition)
- [ ] F1 Cell mergers can strengthen or weaken a storm. Outcome depends on where the merging cell hits (forward flank vs. mesocyclone region), its intensity, its size, and timing. S11.
- [ ] F2 One merger type: outflow from the new cell cuts off warm, moist inflow to the older cell and the older cell dissipates. S11.
- [ ] F3 New updrafts often develop in a "bridge" between merging cells. S11.
- [ ] F4 Merger duration matters (longer merger sequences were more often followed by a strengthening low-level mesocyclone in one climatology). S11.
- [ ] F5 Outflow boundary collisions trigger new cells. S10, S11.
- [ ] F6 Supercell crossing a boundary can intensify, or dissipate if CIN on the cool side is too strong. Angle of approach matters. S11.
- [ ] F7 Competition for inflow: a nearby storm that steals moist inflow weakens its neighbor. S11.
- [ ] F8 Cold pool and shear balance (RKW): optimal lifting when cold-pool strength is about equal to low-level line-normal shear; imbalance tilts the updraft. S10. F16.
- [ ] F9 Merger result is not tightly tied to the background environment in the literature, so keep outcomes probabilistic with documented spread. S11.

### G. Decay and recovery
- [ ] G1 Cold pool undercuts inflow, or storm moves into stable or capped air. S6, S10.
- [ ] G2 Storm consumes moisture and energy; the environment recovers slowly afterward (no instant re-fire). S7.
- [ ] G3 Precipitation-driven stabilization: rain-cooled air near the surface stabilizes the area behind the storm. S7.

### H. Visualization (radar, forecast block, sky)
- [ ] H1 Reflectivity field derived from the simulated precipitation content; hook, BWER and bow shapes should emerge from the state. S2, S3.
- [ ] H2 Optional velocity or rotation view for mesocyclones.
- [ ] H3 Sky and cloud look driven by state (anvil, wall cloud, shelf cloud), using cheap cloud growth rules where full simulation is too expensive. S14.
- [ ] H4 DESIGN: particle budget for rain, hail and debris (Weather2 moves hail and flying blocks to particles for performance, R7).

### I. Engine constraints (DESIGN)
- [ ] I1 Tick budget per storm; hard cap on simultaneous storms.
- [ ] I2 Spatial resolution and what is simulated per chunk vs. per storm object.
- [ ] I3 Deterministic seeding for reproducible bug reports.
- [ ] I4 Multiplayer: what the server simulates, what is synced to clients, bandwidth.
- [ ] I5 Chunk unload behavior for storms that move.
- [ ] I6 Config knobs: time scale, intensity, frequency, tornado damage on/off.
- [ ] I7 1.7.10 / Forge API limits (document any that force physics simplification).

### J. Verification
- [ ] J1 Every physical rule in code cites a source in `docs/meteorology/`.
- [ ] J2 Golden tests (Section 4) pass within tolerance.
- [ ] J3 Scenario tests (Section 4) pass.
- [ ] J4 Final review: list every `[~]` and `[-]` item with its reason.

---

## 4. Verification and golden tests

**Golden numeric tests (use MetPy / SHARPpy as the oracle)**
- G1 `supercell_composite(2500 J/kg, 125 m^2/s^2, 50 kt)` returns 6.25 in MetPy's documentation example (R1). Your implementation should match.
- G2 MetPy's sounding example (KOUN, 22 May 2011, 12 UTC) reports roughly: CAPE in the 3100-3300 J/kg range, 0-1 km SRH near 279 m^2/s^2, significant tornado parameter near 4.6-4.7, supercell composite near 9.1-9.3. Values drift by MetPy version, so use a tolerance of about 10 percent and record which version you compared against (R1).
- G3 EF scale mapping: EF0 65-85 mph, EF1 86-110, EF2 111-135, EF3 136-165, EF4 166-200, EF5 over 200 (S12).

**Scenario tests (qualitative)**
- T1 Moist, capped, strongly sheared environment with a trigger: supercell (with hook-capable structure) forms.
- T2 Weak-shear, moderate-CAPE environment: ordinary cells only, short lived.
- T3 Strong shear, low CAPE: no supercell from CAPE alone; check against S8 guidance that CAPE and shear are both required.
- T4 Dry mid-levels or strong cap: no storm, or storm decays quickly.
- T5 Outflow collision spawns a new cell between two storms.
- T6 Merger where the new cell's outflow cuts off inflow: older cell dissipates (S11).
- T7 Hook echo appears only when precipitation wraps the mesocyclone; no hook is hard-coded.
- T8 Tornado probability rises with low-level rotation and RFD strength, and stays below 1 for a hook-echo storm (S15).
- T9 Water budget closes: moisture removed by condensation equals rain produced plus cloud water held, within tolerance.
- T10 Performance: N concurrent storms stay inside the tick budget (I1).

---

## 5. Status log template

```
| ID | Status | Real-world rule (source) | Minecraft implementation | Deviation and reason |
|----|--------|--------------------------|--------------------------|----------------------|
```

---

## Appendix A. Formula sheet

Dagger (†) = from general knowledge, verify against the named source before use. No dagger = seen in the cited source.

**F1 Saturation vapor pressure (Bolton 1980)†.** `es = 6.112 * exp(17.67*T / (T + 243.5))` hPa, T in degrees C. Check: S7.

**F2 Mixing ratio and relative humidity†.** `w = 0.622 * e / (p - e)`; `RH = e / es`. Check: S7. MetPy implements these (R1).

**F3 Dewpoint†.** Invert F1: `Td = 243.5 * ln(e/6.112) / (17.67 - ln(e/6.112))`. Check: S7.

**F4 LCL height (approximate)†.** `z_LCL ~ 125 m * (T - Td)` with T, Td in degrees C. Check: S7.

**F5 Potential temperature†.** `theta = T * (1000/p)^0.286`, T in K, p in hPa.

**F6 Lapse rates†.** Dry: `g/cp ~ 9.8 K/km`. Moist rate is state dependent (commonly about 4-7 K/km in the lower troposphere); use the full moist-adiabatic expression from S7 rather than a constant.

**F7 Virtual temperature†.** `Tv ~ T * (1 + 0.61 q)`.

**F8 Buoyancy, CAPE, CIN†.** `B = g * (Tv_parcel - Tv_env) / Tv_env`. `CAPE = integral of B dz from LFC to EL`. `CIN = integral of B dz from surface to LFC` (negative). An upper bound for updraft speed is `w_max ~ sqrt(2*CAPE)`; real updrafts are weaker because of entrainment and pressure effects. Check: S7, S6.

**F9 Parcel vertical momentum†.** `dw/dt = B - (1/rho) * dp'/dz - g * q_liquid` (buoyancy, pressure perturbation force, precipitation loading).

**F10 Bulk shear.** Vector difference of wind between two heights, e.g. 0-6 km. MetPy: `bulk_shear` (R1).

**F11 Bulk Richardson number (S8).** `BRN = CAPE / (0.5 * U^2)`, where `U` is the vector difference between the 0-6 km mean wind and the 0-500 m mean wind. S8's supercell row lists BRN of roughly 10-50 together with helicity and inflow conditions. S8 stresses that one set of values can support several storm types, so use it as guidance.

**F12 Storm-relative helicity†.** `SRH = - integral of k . [(V - C) x dV/dz] dz` over a layer (commonly 0-1 km and 0-3 km), where `C` is storm motion. Discrete form: `SRH = sum over layers of [(u_{i+1} - cx)(v_i - cy) - (u_i - cx)(v_{i+1} - cy)]`. Check: S7, R1 (`storm_relative_helicity`).

**F13 Storm motion (Bunkers internal-dynamics method)†.** Built from the 0-6 km mean wind and the 0-6 km shear vector, with a fixed perpendicular deviation for right- and left-movers. Check: S7, R1 (`bunkers_storm_motion`).

**F14 Supercell Composite Parameter (S9).** `SCP = (muCAPE / 1000 J/kg) * (ESRH / 50 m^2/s^2) * (EBWD / 20 m/s)`. ESRH is storm-relative helicity in the effective inflow layer; EBWD is effective bulk wind difference. MetPy's version sets the shear term to 0 below 10 m/s and caps it at 1 above 20 m/s (R1). SCP above 1 favors right-moving supercells; below -1 favors left-moving.

**F15 Significant Tornado Parameter†.** Fixed-layer form combines surface-based CAPE, LCL height, 0-1 km SRH and 0-6 km bulk shear, each normalized: `(sbCAPE/1500) * ((2000 - LCL)/1000) * (SRH_0-1km/150) * (BWD_0-6km/20)` with limits on individual terms. Check against MetPy `significant_tornado(sbcape, lcl_height, srh_1km, shear_6km)` (R1) and SPC documentation before coding the limits.

**F16 Cold pool strength and RKW balance.** `C^2 = 2 * integral of (-B) dz` over the cold-pool depth† (RKW definition; check S10). Squall lines are most intense and long-lived when `C / delta_u` is near 1, where `delta_u` is low-level line-normal shear (S10, Coniglio 2012). Which shear depth to use matters (shear over roughly the cold-pool depth); see S10.

**F17 Vertical vorticity†.** `D(zeta)/Dt = (xi * dw/dx + eta * dw/dy) + (zeta + f) * dw/dz`: tilting of horizontal vorticity plus stretching. `f = 2 * Omega * sin(latitude)`. Check: S1 (tornadogenesis document), S7.

**F18 Rankine vortex†.** Inside radius R: `v = Gamma * r / (2*pi*R^2)`. Outside: `v = Gamma / (2*pi*r)`. Cyclostrophic balance: `dp/dr = rho * v^2 / r`, giving a central pressure deficit of about `rho * V_max^2`.

**F19 EF scale (S12).** EF0 65-85 mph, EF1 86-110, EF2 111-135, EF3 136-165, EF4 166-200, EF5 over 200. The scale is damage-based; wind speeds are estimates, not measurements.

**F20 Hail†.** Drag balance gives terminal speed `v_t = sqrt(4 * rho_hail * g * D / (3 * rho_air * C_d))`. A stone stays aloft or grows only where updraft speed is at least `v_t`. Severity classes from S15: severe at least 1 in, significant at least 2 in, giant at least 4 in.

**F21 Kessler warm-rain scheme (S13).**
- Species: water vapor, cloud water, rain water. No ice.
- Condensation by saturation adjustment: move vapor to cloud water until vapor equals saturation, releasing latent heat†.
- Autoconversion: `d(qr)/dt = A * max(qc - q0, 0)` with `A = 1e-3 per second`; literature thresholds `q0` range from about 1e-4 to 1e-3 kg/kg (S13).
- Accretion of cloud water by rain: power-law in `qc` and `qr`; take the exact constants from `kessler.f90` (S13).
- Rain fall speed is a power law in air density times rain mixing ratio (exponent 0.1364 with a density correction in the NCEP code); read the units in `kessler.f90` before using it.

**F22 Dobashi cellular automaton clouds (S14).** Each cell holds three booleans: humidity `hum`, activation `act`, cloud `cld`. Cloud growth: activation spreads to neighbors that hold vapor (the cell two above is excluded in one write-up because clouds grow upward), vapor turns into cloud when activation occurs, then probabilistic extinction, vapor creation and activation rules plus wind advection complete the step. Transition equations in compact boolean form (`hum' = hum AND NOT act`, `cld' = cld OR act`, `act' = NOT act AND hum AND f_act(neighbors)`)† should be checked against the paper.

**F23 Transport of moisture and heat†.** `d(phi)/dt + V . grad(phi) = S`. A semi-Lagrangian advection step is unconditionally stable, which suits a fixed game tick; verify the scheme choice against a fluid-simulation reference before use.
