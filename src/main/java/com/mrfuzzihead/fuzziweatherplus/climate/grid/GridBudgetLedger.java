package com.mrfuzzihead.fuzziweatherplus.climate.grid;

/**
 * Immutable auditable mass, moisture and thermal-energy ledger for the bounded atmosphere grid.
 *
 * <p>
 * Inventories are normalized model units derived from the grid's normalized cell density and layer thickness. They
 * are intentionally documented as grid-model inventory units rather than calibrated SI joules/kilograms. Every term
 * in the closure equation is explicit: signed boundary flux (positive imports into the domain), surface exchange,
 * microphysics/condensate exchange, storm handoff, synoptic/resolved-convection exchange, and signed numerical
 * dissipation (clamping/flux-limiter losses). Closure error is the remaining inventory residual against those terms.
 * </p>
 */
public final class GridBudgetLedger {

    public final boolean enabled;
    public final boolean initialized;
    public final double dryAirMass;
    public final double moisture;
    public final double thermalEnergy;
    public final double initialDryAirMass;
    public final double initialMoisture;
    public final double initialThermalEnergy;
    public final double boundaryMassFlux;
    public final double boundaryMoistureFlux;
    public final double boundaryThermalEnergyFlux;
    public final double surfaceMoistureFlux;
    public final double surfaceThermalEnergyFlux;
    public final double microphysicsMoistureSource;
    public final double microphysicsThermalEnergySource;
    public final double stormHandoffMoisture;
    public final double stormHandoffThermalEnergy;
    public final double synopticExchangeMoisture;
    public final double synopticExchangeThermalEnergy;
    public final double resolvedConvectionMoisture;
    public final double resolvedConvectionThermalEnergy;
    public final double numericalDissipationMass;
    public final double numericalDissipationMoisture;
    public final double numericalDissipationThermalEnergy;
    public final double massClosureError;
    public final double moistureClosureError;
    public final double thermalEnergyClosureError;

    private GridBudgetLedger(Accumulator a) {
        this.enabled = a.enabled;
        this.initialized = a.initialized;
        this.dryAirMass = finite(a.dryAirMass);
        this.moisture = finite(a.moisture);
        this.thermalEnergy = finite(a.thermalEnergy);
        this.initialDryAirMass = finite(a.initialDryAirMass);
        this.initialMoisture = finite(a.initialMoisture);
        this.initialThermalEnergy = finite(a.initialThermalEnergy);
        this.boundaryMassFlux = finite(a.boundaryMassFlux);
        this.boundaryMoistureFlux = finite(a.boundaryMoistureFlux);
        this.boundaryThermalEnergyFlux = finite(a.boundaryThermalEnergyFlux);
        this.surfaceMoistureFlux = finite(a.surfaceMoistureFlux);
        this.surfaceThermalEnergyFlux = finite(a.surfaceThermalEnergyFlux);
        this.microphysicsMoistureSource = finite(a.microphysicsMoistureSource);
        this.microphysicsThermalEnergySource = finite(a.microphysicsThermalEnergySource);
        this.stormHandoffMoisture = finite(a.stormHandoffMoisture);
        this.stormHandoffThermalEnergy = finite(a.stormHandoffThermalEnergy);
        this.synopticExchangeMoisture = finite(a.synopticExchangeMoisture);
        this.synopticExchangeThermalEnergy = finite(a.synopticExchangeThermalEnergy);
        this.resolvedConvectionMoisture = finite(a.resolvedConvectionMoisture);
        this.resolvedConvectionThermalEnergy = finite(a.resolvedConvectionThermalEnergy);
        this.numericalDissipationMass = finite(a.numericalDissipationMass);
        this.numericalDissipationMoisture = finite(a.numericalDissipationMoisture);
        this.numericalDissipationThermalEnergy = finite(a.numericalDissipationThermalEnergy);
        if (enabled && initialized) {
            this.massClosureError = dryAirMass - (initialDryAirMass + boundaryMassFlux - numericalDissipationMass);
            this.moistureClosureError = moisture - (initialMoisture + boundaryMoistureFlux
                + surfaceMoistureFlux
                + microphysicsMoistureSource
                + stormHandoffMoisture
                + synopticExchangeMoisture
                + resolvedConvectionMoisture
                - numericalDissipationMoisture);
            this.thermalEnergyClosureError = thermalEnergy - (initialThermalEnergy + boundaryThermalEnergyFlux
                + surfaceThermalEnergyFlux
                + microphysicsThermalEnergySource
                + stormHandoffThermalEnergy
                + synopticExchangeThermalEnergy
                + resolvedConvectionThermalEnergy
                - numericalDissipationThermalEnergy);
        } else {
            this.massClosureError = 0.0D;
            this.moistureClosureError = 0.0D;
            this.thermalEnergyClosureError = 0.0D;
        }
    }

    public static GridBudgetLedger disabled() {
        return new Accumulator().build();
    }

    public boolean isClosed(ConservationConfig config) {
        if (!enabled || !initialized) return true;
        double tolerance = config == null ? 1.0E-6D : config.closureTolerance;
        return Math.abs(massClosureError) <= tolerance && Math.abs(moistureClosureError) <= tolerance
            && Math.abs(thermalEnergyClosureError) <= tolerance;
    }

    public double maxAbsoluteClosureError() {
        return Math.max(
            Math.abs(massClosureError),
            Math.max(Math.abs(moistureClosureError), Math.abs(thermalEnergyClosureError)));
    }

    /** Rebuilds a persisted ledger snapshot without exposing the mutable accumulator. */
    public static GridBudgetLedger restoreFromSnapshot(boolean enabled, boolean initialized, double dryAirMass,
        double moisture, double thermalEnergy, double initialDryAirMass, double initialMoisture,
        double initialThermalEnergy, double boundaryMassFlux, double boundaryMoistureFlux,
        double boundaryThermalEnergyFlux, double surfaceMoistureFlux, double surfaceThermalEnergyFlux,
        double microphysicsMoistureSource, double microphysicsThermalEnergySource, double stormHandoffMoisture,
        double stormHandoffThermalEnergy, double synopticExchangeMoisture, double synopticExchangeThermalEnergy,
        double resolvedConvectionMoisture, double resolvedConvectionThermalEnergy, double dissipationMass,
        double dissipationMoisture, double dissipationThermal) {
        Accumulator a = new Accumulator();
        a.enabled = enabled;
        a.initialized = initialized;
        a.dryAirMass = dryAirMass;
        a.moisture = moisture;
        a.thermalEnergy = thermalEnergy;
        a.initialDryAirMass = initialDryAirMass;
        a.initialMoisture = initialMoisture;
        a.initialThermalEnergy = initialThermalEnergy;
        a.boundaryMassFlux = boundaryMassFlux;
        a.boundaryMoistureFlux = boundaryMoistureFlux;
        a.boundaryThermalEnergyFlux = boundaryThermalEnergyFlux;
        a.surfaceMoistureFlux = surfaceMoistureFlux;
        a.surfaceThermalEnergyFlux = surfaceThermalEnergyFlux;
        a.microphysicsMoistureSource = microphysicsMoistureSource;
        a.microphysicsThermalEnergySource = microphysicsThermalEnergySource;
        a.stormHandoffMoisture = stormHandoffMoisture;
        a.stormHandoffThermalEnergy = stormHandoffThermalEnergy;
        a.synopticExchangeMoisture = synopticExchangeMoisture;
        a.synopticExchangeThermalEnergy = synopticExchangeThermalEnergy;
        a.resolvedConvectionMoisture = resolvedConvectionMoisture;
        a.resolvedConvectionThermalEnergy = resolvedConvectionThermalEnergy;
        a.numericalDissipationMass = dissipationMass;
        a.numericalDissipationMoisture = dissipationMoisture;
        a.numericalDissipationThermalEnergy = dissipationThermal;
        return a.build();
    }

    private static double finite(double value) {
        return Double.isFinite(value) ? value : 0.0D;
    }

    /** Mutable accumulator owned by the grid; snapshots expose only the immutable ledger view. */
    static final class Accumulator {

        private boolean enabled;
        private boolean initialized;
        private double dryAirMass;
        private double moisture;
        private double thermalEnergy;
        private double initialDryAirMass;
        private double initialMoisture;
        private double initialThermalEnergy;
        private double boundaryMassFlux;
        private double boundaryMoistureFlux;
        private double boundaryThermalEnergyFlux;
        private double surfaceMoistureFlux;
        private double surfaceThermalEnergyFlux;
        private double microphysicsMoistureSource;
        private double microphysicsThermalEnergySource;
        private double stormHandoffMoisture;
        private double stormHandoffThermalEnergy;
        private double synopticExchangeMoisture;
        private double synopticExchangeThermalEnergy;
        private double resolvedConvectionMoisture;
        private double resolvedConvectionThermalEnergy;
        private double numericalDissipationMass;
        private double numericalDissipationMoisture;
        private double numericalDissipationThermalEnergy;

        void reset(boolean enabled, double mass, double moist, double energy) {
            this.enabled = enabled;
            this.initialized = enabled;
            this.dryAirMass = finite(mass);
            this.moisture = finite(moist);
            this.thermalEnergy = finite(energy);
            this.initialDryAirMass = finite(mass);
            this.initialMoisture = finite(moist);
            this.initialThermalEnergy = finite(energy);
            this.boundaryMassFlux = 0.0D;
            this.boundaryMoistureFlux = 0.0D;
            this.boundaryThermalEnergyFlux = 0.0D;
            this.surfaceMoistureFlux = 0.0D;
            this.surfaceThermalEnergyFlux = 0.0D;
            this.microphysicsMoistureSource = 0.0D;
            this.microphysicsThermalEnergySource = 0.0D;
            this.stormHandoffMoisture = 0.0D;
            this.stormHandoffThermalEnergy = 0.0D;
            this.synopticExchangeMoisture = 0.0D;
            this.synopticExchangeThermalEnergy = 0.0D;
            this.resolvedConvectionMoisture = 0.0D;
            this.resolvedConvectionThermalEnergy = 0.0D;
            this.numericalDissipationMass = 0.0D;
            this.numericalDissipationMoisture = 0.0D;
            this.numericalDissipationThermalEnergy = 0.0D;
        }

        void restore(GridBudgetLedger ledger) {
            if (ledger == null) return;
            this.enabled = ledger.enabled;
            this.initialized = ledger.initialized;
            this.dryAirMass = finite(ledger.dryAirMass);
            this.moisture = finite(ledger.moisture);
            this.thermalEnergy = finite(ledger.thermalEnergy);
            this.initialDryAirMass = finite(ledger.initialDryAirMass);
            this.initialMoisture = finite(ledger.initialMoisture);
            this.initialThermalEnergy = finite(ledger.initialThermalEnergy);
            this.boundaryMassFlux = finite(ledger.boundaryMassFlux);
            this.boundaryMoistureFlux = finite(ledger.boundaryMoistureFlux);
            this.boundaryThermalEnergyFlux = finite(ledger.boundaryThermalEnergyFlux);
            this.surfaceMoistureFlux = finite(ledger.surfaceMoistureFlux);
            this.surfaceThermalEnergyFlux = finite(ledger.surfaceThermalEnergyFlux);
            this.microphysicsMoistureSource = finite(ledger.microphysicsMoistureSource);
            this.microphysicsThermalEnergySource = finite(ledger.microphysicsThermalEnergySource);
            this.stormHandoffMoisture = finite(ledger.stormHandoffMoisture);
            this.stormHandoffThermalEnergy = finite(ledger.stormHandoffThermalEnergy);
            this.synopticExchangeMoisture = finite(ledger.synopticExchangeMoisture);
            this.synopticExchangeThermalEnergy = finite(ledger.synopticExchangeThermalEnergy);
            this.resolvedConvectionMoisture = finite(ledger.resolvedConvectionMoisture);
            this.resolvedConvectionThermalEnergy = finite(ledger.resolvedConvectionThermalEnergy);
            this.numericalDissipationMass = finite(ledger.numericalDissipationMass);
            this.numericalDissipationMoisture = finite(ledger.numericalDissipationMoisture);
            this.numericalDissipationThermalEnergy = finite(ledger.numericalDissipationThermalEnergy);
        }

        void setCurrent(double mass, double moist, double energy) {
            this.dryAirMass = finite(mass);
            this.moisture = finite(moist);
            this.thermalEnergy = finite(energy);
        }

        void addBoundaryFlux(double mass, double moist, double thermal) {
            this.boundaryMassFlux += finite(mass);
            this.boundaryMoistureFlux += finite(moist);
            this.boundaryThermalEnergyFlux += finite(thermal);
        }

        void addSurfaceFlux(double moist, double thermal) {
            this.surfaceMoistureFlux += finite(moist);
            this.surfaceThermalEnergyFlux += finite(thermal);
        }

        void addMicrophysicsSource(double moist, double thermal) {
            this.microphysicsMoistureSource += finite(moist);
            this.microphysicsThermalEnergySource += finite(thermal);
        }

        void addStormHandoff(double moist, double thermal) {
            this.stormHandoffMoisture += finite(moist);
            this.stormHandoffThermalEnergy += finite(thermal);
        }

        void addSynopticExchange(double moist, double thermal) {
            this.synopticExchangeMoisture += finite(moist);
            this.synopticExchangeThermalEnergy += finite(thermal);
        }

        void addResolvedConvection(double moist, double thermal) {
            this.resolvedConvectionMoisture += finite(moist);
            this.resolvedConvectionThermalEnergy += finite(thermal);
        }

        void addDissipation(double mass, double moist, double thermal) {
            this.numericalDissipationMass += finite(mass);
            this.numericalDissipationMoisture += finite(moist);
            this.numericalDissipationThermalEnergy += finite(thermal);
        }

        GridBudgetLedger build() {
            return new GridBudgetLedger(this);
        }
    }
}
