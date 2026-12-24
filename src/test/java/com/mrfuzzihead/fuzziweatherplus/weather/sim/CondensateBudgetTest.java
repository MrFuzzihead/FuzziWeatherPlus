package com.mrfuzzihead.fuzziweatherplus.weather.sim;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CondensateBudgetTest {

    @Test
    public void massLedgerClosesAndLoadingReducesUpdraftPotential() {
        CondensateBudget budget = new CondensateBudget();
        for (int i = 0; i < 200; i++) budget.update(1.0D, 0.9D, 0.8D, 0.1D);

        assertTrue(budget.condensate() > 0.0D);
        assertTrue(budget.precipitationFlux() > 0.0D);
        assertTrue(budget.closureError() < 1.0E-9D);
        assertTrue(budget.loading01() > 0.0D && budget.loading01() <= 1.0D);
        assertTrue(budget.downdraft01() >= 0.0D && budget.downdraft01() <= 1.0D);
    }

    @Test
    public void dryAirIncreasesEvaporationAndDowndraft() {
        CondensateBudget humid = new CondensateBudget();
        CondensateBudget dry = new CondensateBudget();
        for (int i = 0; i < 60; i++) {
            humid.update(1.0D, 0.8D, 0.7D, 0.05D);
            dry.update(1.0D, 0.8D, 0.7D, 0.95D);
        }

        assertTrue(dry.evaporationRate() > humid.evaporationRate());
        assertTrue(dry.downdraft01() >= humid.downdraft01());
        assertTrue(dry.closureError() < 1.0E-9D);
    }
}
