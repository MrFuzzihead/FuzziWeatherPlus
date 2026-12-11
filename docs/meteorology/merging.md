# Storm merging (checklist IDs: F1–F3, F9)

## Rule
Storm mergers are interactions, not a simple "combine two circles" operation. A new cell can reinforce a storm, or its
outflow can cut off the older storm's warm/moist inflow and cause the older storm to dissipate. Outcomes depend on
where the merging cell strikes, its size/intensity, and timing. The prototype deliberately implements only the
geometric/object merge first.

## Sources
- https://ams.confex.com/ams/26SLS/webprogram/Manuscript/Paper212519/HastingsSLS2012.pdf — conceptual merger types;
  Type II describes a forward-flank collision where the new cell's outflow cuts off the original cell's inflow and
  the older cell dissipates; other types can strengthen or reorganize the system.
- `docs/WEATHER_METEOROLOGY_CHECKLIST.md` — F1–F9.

## Equations and constants
| Quantity | Equation / value | Units | Source | Verified? |
|----------|------------------|-------|--------|-----------|
| Contact criterion | distance < 0.5 × (r₁ + r₂); spawn points keep an 8 m margin outside it | metres | DESIGN | no (ASSUMPTION) |
| Mass proxy | r² × intensity | arbitrary | DESIGN | no (ASSUMPTION) |
| Position/velocity after merge | mass-weighted average | — | DESIGN | no (ASSUMPTION) |
| Radius after merge | √(r₁² + r₂²), capped by profile | metres | DESIGN | no (ASSUMPTION) |
| Intensity after merge | max(i₁,i₂) + 0.05 × min(i₁,i₂) | normalized | DESIGN | no (ASSUMPTION) |
| Phase after merge | max(phase₁, phase₂); lifetime = age / merged phase | fraction | DESIGN | no (ASSUMPTION) |
| Merger outcome | always strengthening in prototype 1 | — | DESIGN | no; F1/F9 deferred |

## Common misconceptions this item must avoid
- A merger is not guaranteed to strengthen a storm; Type II can dissipate the older cell.
- Two overlapping fields are not "merged" just because they overlap; the prototype uses a contact threshold and
  reduces the field to one object.
- Merger timing and impact location matter in the literature; the prototype does not claim to model them yet.

## DESIGN (Minecraft mapping)
- `WeatherSimulation.mergeOverlappingStorms` finds active pairs within the contact threshold, chooses the more
  massive storm, and calls `Storm.absorb`.
- The survivor takes mass-weighted position/velocity/wind, an area-like radius, a slightly boosted intensity and a
  small lifetime extension. The absorbed storm is inactive and removed from the field.
- The event log records survivor, absorbed storm, time, position and the before/after intensity/radius.
- The merged phase is the more advanced of the two, so a dissipating storm cannot absorb a young cell and jump
  back to a mature stage. Moisture is mass-weighted, not simply added.
- Simplifications/lost: no geometry, inflow direction, cold pool, outflow, merger type or weakening outcome. These
  are deferred until the field and lifecycle contract is proven.
- Config knob: `mergeContactFraction` (0.5 default).

## Tests
- `StormMergeTest`: contacting storms merge; separated storms do not; combined storm radius/intensity/moisture.
- `WeatherSimulationTest`: merge events do not produce duplicate IDs or non-finite values.
- `WeatherLab`: trace shows the merge event when it happens.
