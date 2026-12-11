# M2 pure-core checklist

M2 is the coherent-atmosphere backend milestone. It is deliberately limited to pure Java: no Minecraft adapter,
packets, rendering, commands or gameplay hooks.

The goal is one deterministic runtime that composes the atmospheric fields and gives the storm model a single live
environment.

## Gate

Run:

```text
./gradlew check
```

Required:

- all unit tests green;
- no `net.minecraft` imports in new or changed core classes;
- the composed sample remains finite and bounded;
- a multi-hour run is deterministic;
- the meteorology status log records every simplified deviation.

## Workstreams

### 1. Runtime assembly

- [x] One runtime owns air masses, fronts, pressure, moisture, wind, cold pools and convection.
- [x] One clock and one fixed step advance every field.
- [x] One composed sample feeds the storm environment.
- [x] `SIMPLE` keeps the baseline wind and skips advanced anomalies.
- [x] Runtime snapshot/restore for synoptic fields.

### 2. Front lifecycle

- [x] Straight, finite and polyline/arc fronts exist.
- [x] Explicit fronts move, decay and expire.
- [x] Cold/warm occlusion merge exists.
- [x] Derived fronts rebuild from nearby air masses.
- [x] Frontal lift is localized to the transition width.
- [x] Derived fronts have stable tracked pair identity, age, formation and decay.
- [ ] A full frontogenesis/convergence solver replaces the geometric pairing model.

### 3. Pressure and wind

- [x] Pressure systems produce a geostrophic wind anomaly with a cap.
- [x] Surface wind and upper jet are layered.
- [x] Air masses and explicit fronts advect with the wind.
- [x] Runtime tests cover pressure/wind coupling and `SIMPLE` fallback.
- [ ] Pressure systems are advected and mass-balanced with the wind.
- [ ] A vertical wind profile is exposed as a shared field, not only at profile build time.

### 4. Moisture

- [x] Moisture grid advects with the wind.
- [x] Source relaxation works.
- [x] Frontal lift contributes to the moisture target.
- [x] Bounds and NaN safety are tested.
- [ ] Convergence/divergence mass balance.
- [x] Explicit storm moisture consumption writes back to the environmental grid.

### 5. Convective environment

- [x] Surface sample builds a sounding.
- [x] LCL, CAPE, CIN, bulk shear and Richardson number are available.
- [x] Storm mode selection uses the live profile.
- [x] Frontal lift stays in the same environment contract.
- [ ] Profile includes ice phase, condensate loading and momentum entrainment.
- [ ] Vertical velocity/updraft coupling.

### 6. Storm and outflow feedback

- [x] Cold pools feed gust fronts.
- [x] Gust fronts add radial wind and lift.
- [x] Outflow cuts inflow and can collapse a neighboring cell.
- [x] Runtime tests cover the shared cold-pool/gust-front path.
- [x] Boundary collisions deterministically initiate new cells on the outflow bridge.
- [x] Outflow boundary collision and separation scenarios are golden-tested.

### 7. Scenario and performance validation

- [x] Multi-hour two-run determinism check.
- [x] Front passage, pressure wind, moisture and gust-front unit coverage.
- [x] Golden cold-front passage scenario.
- [x] Golden air-mass collision/frontogenesis scenario.
- [x] Golden outflow-boundary collision scenario.
- [x] Capped 8-storm full-field performance scenario with a loose timing guard.
- [x] Snapshot/restore determinism for synoptic fields, including derived fronts and moisture.

## Current status

The M2 runtime is in place:

- `AtmosphericRuntime`, `AtmosphericSnapshot`;
- `AtmosphericProfileFactory`, `StandardAtmosphericProfileFactory`;
- `ClimateConvectiveEnvironment`;
- localized front lift and tracked derived-front lifecycle;
- storm moisture write-back and outflow-boundary initiation;
- `AtmosphericRuntimeTest`, `BoundaryCollisionTest`, `StormMoistureFeedbackTest`.

Remaining unchecked items are deeper physics (full frontogenesis, convergence mass balance, pressure advection and
vertical velocity), documented in the workstreams above. The M2 gate itself is covered by the checked items and the
unit suite.
