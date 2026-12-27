package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.mrfuzzihead.fuzziweatherplus.climate.AirMass;
import com.mrfuzzihead.fuzziweatherplus.climate.AirMassFrontField;
import com.mrfuzzihead.fuzziweatherplus.climate.BaroclinicModel;
import com.mrfuzzihead.fuzziweatherplus.climate.ClimateRegimeModel;
import com.mrfuzzihead.fuzziweatherplus.climate.Front;
import com.mrfuzzihead.fuzziweatherplus.climate.MoistureGrid;
import com.mrfuzzihead.fuzziweatherplus.climate.PressureSystem;
import com.mrfuzzihead.fuzziweatherplus.climate.grid.AtmosphereGrid;

/** Portable snapshot for the pure-core atmosphere and its storm field. */
public final class AtmosphericSnapshot {

    public final double timeSeconds;
    public final long worldTimeTicks;
    public final List<AirMass.Snapshot> airMasses;
    public final List<Front.Snapshot> fronts;
    public final List<AirMassFrontField.Snapshot> derivedFronts;
    public final List<PressureSystem.Snapshot> pressureSystems;
    public final MoistureGrid.Snapshot moisture;
    public final WeatherSnapshot simulation;
    /** Optional M6.2c multi-level grid snapshot; null for the legacy/disabled path or old snapshots. */
    public final AtmosphereGrid.Snapshot grid;
    /** Optional M6.3b baroclinic coupling snapshot; null for disabled/legacy paths or old snapshots. */
    public final BaroclinicModel.Snapshot baroclinic;
    /** Optional M6.3d multi-day climate-regime memory snapshot; null for disabled/legacy paths or old snapshots. */
    public final ClimateRegimeModel.Snapshot climateRegime;

    public AtmosphericSnapshot(double timeSeconds, long worldTimeTicks, List<AirMass.Snapshot> airMasses,
        List<Front.Snapshot> fronts, List<AirMassFrontField.Snapshot> derivedFronts,
        List<PressureSystem.Snapshot> pressureSystems, MoistureGrid.Snapshot moisture, WeatherSnapshot simulation) {
        this(
            timeSeconds,
            worldTimeTicks,
            airMasses,
            fronts,
            derivedFronts,
            pressureSystems,
            moisture,
            simulation,
            null,
            null,
            null);
    }

    public AtmosphericSnapshot(double timeSeconds, long worldTimeTicks, List<AirMass.Snapshot> airMasses,
        List<Front.Snapshot> fronts, List<AirMassFrontField.Snapshot> derivedFronts,
        List<PressureSystem.Snapshot> pressureSystems, MoistureGrid.Snapshot moisture, WeatherSnapshot simulation,
        AtmosphereGrid.Snapshot grid) {
        this(
            timeSeconds,
            worldTimeTicks,
            airMasses,
            fronts,
            derivedFronts,
            pressureSystems,
            moisture,
            simulation,
            grid,
            null,
            null);
    }

    public AtmosphericSnapshot(double timeSeconds, long worldTimeTicks, List<AirMass.Snapshot> airMasses,
        List<Front.Snapshot> fronts, List<AirMassFrontField.Snapshot> derivedFronts,
        List<PressureSystem.Snapshot> pressureSystems, MoistureGrid.Snapshot moisture, WeatherSnapshot simulation,
        AtmosphereGrid.Snapshot grid, BaroclinicModel.Snapshot baroclinic) {
        this(
            timeSeconds,
            worldTimeTicks,
            airMasses,
            fronts,
            derivedFronts,
            pressureSystems,
            moisture,
            simulation,
            grid,
            baroclinic,
            null);
    }

    public AtmosphericSnapshot(double timeSeconds, long worldTimeTicks, List<AirMass.Snapshot> airMasses,
        List<Front.Snapshot> fronts, List<AirMassFrontField.Snapshot> derivedFronts,
        List<PressureSystem.Snapshot> pressureSystems, MoistureGrid.Snapshot moisture, WeatherSnapshot simulation,
        AtmosphereGrid.Snapshot grid, BaroclinicModel.Snapshot baroclinic, ClimateRegimeModel.Snapshot climateRegime) {
        if (moisture == null) throw new IllegalArgumentException("moisture");
        if (simulation == null) throw new IllegalArgumentException("simulation");
        this.timeSeconds = timeSeconds;
        this.worldTimeTicks = worldTimeTicks;
        this.airMasses = Collections.unmodifiableList(new ArrayList<AirMass.Snapshot>(airMasses));
        this.fronts = Collections.unmodifiableList(new ArrayList<Front.Snapshot>(fronts));
        this.derivedFronts = Collections.unmodifiableList(new ArrayList<AirMassFrontField.Snapshot>(derivedFronts));
        this.pressureSystems = Collections.unmodifiableList(new ArrayList<PressureSystem.Snapshot>(pressureSystems));
        this.moisture = moisture;
        this.simulation = simulation;
        this.grid = grid;
        this.baroclinic = baroclinic;
        this.climateRegime = climateRegime;
    }
}
