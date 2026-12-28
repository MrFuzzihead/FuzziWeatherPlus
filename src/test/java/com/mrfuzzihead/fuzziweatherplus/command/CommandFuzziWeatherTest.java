package com.mrfuzzihead.fuzziweatherplus.command;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Collections;
import java.util.List;

import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.world.WorldServer;

import org.junit.Test;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.climate.TemperatureUnit;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.ForecastBasis;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.HazardLevel;
import com.mrfuzzihead.fuzziweatherplus.weather.awareness.StormTrack;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardSeverity;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.HazardType;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.ObservedHazard;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationMonitor;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.VerificationSummary;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningAlert;
import com.mrfuzzihead.fuzziweatherplus.weather.hazard.WarningState;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.ConstantStormEnvironment;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.LifecycleStage;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SimulationConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormMode;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Tornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherObserver;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.WeatherSimulation;

public class CommandFuzziWeatherTest {

    @Test
    public void awarenessCommandsAreAvailableToNonOperators() {
        assertEquals(0, new CommandFuzziWeather().getRequiredPermissionLevel());
    }

    @Test
    public void exposureCommandAndTabCompletionAreDiscoverable() {
        CommandFuzziWeather command = new CommandFuzziWeather();
        ICommandSender sender = mock(ICommandSender.class);
        List<String> root = command.addTabCompletionOptions(sender, new String[] { "exp" });
        assertTrue(root != null && root.contains("exposure"));
        List<String> actions = command.addTabCompletionOptions(sender, new String[] { "exposure", "" });
        assertTrue(
            actions != null && actions.contains("status") && actions.contains("sample") && actions.contains("clear"));
        assertTrue(
            command.getCommandUsage(sender)
                .contains("exposure"));
    }

    @Test
    public void weatherTrackAndSupercellSpawnAreDiscoverable() {
        CommandFuzziWeather command = new CommandFuzziWeather();
        ICommandSender sender = mock(ICommandSender.class);
        String usage = command.getCommandUsage(sender);
        assertTrue(usage.contains("weather status|track"));
        assertTrue(usage.contains("TORNADO"));
        List<String> actions = command.addTabCompletionOptions(sender, new String[] { "weather", "" });
        assertTrue(
            actions != null && actions.contains("status") && actions.contains("track") && actions.contains("spawn"));
        List<String> modes = command.addTabCompletionOptions(sender, new String[] { "weather", "spawn", "SUP" });
        assertTrue(modes != null && modes.contains("SUPERCELL"));
        List<String> tornado = command.addTabCompletionOptions(sender, new String[] { "weather", "spawn", "TOR" });
        assertTrue(tornado != null && tornado.contains("TORNADO"));
        List<String> variants = command
            .addTabCompletionOptions(sender, new String[] { "weather", "spawn", "TORNADO", "" });
        assertTrue(variants != null && variants.contains("MATURE"));
        assertTrue(usage.contains("TORNADO [MATURE]"));
    }

    @Test
    public void tornadoStatusAndTrackDiagnosticsReportHonestPauseState() {
        WeatherSimulation simulation = new WeatherSimulation(
            42L,
            SimulationConfig.builder()
                .autoSpawn(false)
                .maxStorms(4)
                .maxStepSeconds(1.0D)
                .build(),
            new ConstantStormEnvironment(8.0D, 0.0D, 0.75D));
        Storm parent = simulation.spawnMatureStorm(StormMode.SUPERCELL, 0.0D, 0.0D);
        assertNotNull(parent);
        Tornado tornado = simulation.forceTornadoGenesis(parent);
        assertNotNull(tornado);

        String status = CommandFuzziWeather.tornadoStatus(simulation.tornados(), simulation.events());
        assertTrue(status.contains("tornadoes: active=1"));
        assertTrue(status.contains("maxStrength="));
        assertTrue(status.contains("peakEF="));
        assertTrue(status.contains("events=1"));

        String active = CommandFuzziWeather.tornadoDiagnostics(parent, simulation.tornados());
        assertTrue(active.contains("\n  tornado[" + tornado.id() + "]=state="));
        assertTrue(active.contains("strength="));
        assertTrue(active.contains("ef="));
        assertFalse(active.contains("simulated=false"));

        simulation.tickSeconds(1.0D, Collections.<WeatherObserver>emptyList());
        assertFalse(parent.simulated());
        String paused = CommandFuzziWeather.tornadoDiagnostics(parent, simulation.tornados());
        assertTrue(paused.contains("tornado[" + tornado.id() + "]=state="));
        assertTrue(paused.contains("simulated=false"));
    }

    @Test
    public void temperatureFormattingFollowsConfiguredUnit() {
        String oldUnit = Config.climateTemperatureUnit;
        try {
            Config.climateTemperatureUnit = TemperatureUnit.FAHRENHEIT.name();
            assertEquals("32.0°F", CommandFuzziWeather.formatTemperature(0.0D));
            Config.climateTemperatureUnit = TemperatureUnit.CELSIUS.name();
            assertEquals("0.0°C", CommandFuzziWeather.formatTemperature(0.0D));
        } finally {
            Config.climateTemperatureUnit = oldUnit;
        }
    }

    @Test
    public void exposureClearIsOperatorGated() {
        CommandFuzziWeather command = new CommandFuzziWeather();
        ICommandSender sender = mock(ICommandSender.class);
        WorldServer world = mock(WorldServer.class);
        when(sender.getEntityWorld()).thenReturn(world);
        when(sender.canCommandSenderUseCommand(2, "fw")).thenReturn(false);
        try {
            command.processCommand(sender, new String[] { "exposure", "clear" });
            fail("expected permission failure");
        } catch (CommandException expected) {
            // expected
        }
    }

    @Test
    public void hazardWarningAndVerificationCommandsAreDiscoverable() {
        CommandFuzziWeather command = new CommandFuzziWeather();
        ICommandSender sender = mock(ICommandSender.class);
        String usage = command.getCommandUsage(sender);
        assertTrue(usage.contains("hazards [active]"));
        assertTrue(usage.contains("warnings [active]"));
        assertTrue(usage.contains("verification"));
        assertTrue(usage.contains("lightning"));
        List<String> root = command.addTabCompletionOptions(sender, new String[] { "" });
        assertTrue(
            root != null && root.contains("hazards")
                && root.contains("warnings")
                && root.contains("verification")
                && root.contains("lightning"));
        assertTrue(
            CommandFuzziWeather.lightningStatus(null)
                .contains("n/a"));
        List<String> actions = command.addTabCompletionOptions(sender, new String[] { "warnings", "" });
        assertTrue(actions != null && actions.contains("active") && actions.contains("history"));
    }

    @Test
    public void hazardWarningAndVerificationFormattingIsHonestAndFinite() {
        ObservedHazard hazard = new ObservedHazard(
            3L,
            HazardType.HAIL,
            HazardSeverity.SEVERE,
            0.8D,
            100.0D,
            0.0D,
            0.0D,
            0.0D,
            200.0D,
            0.0D,
            50.0D,
            200.0D,
            90.0D,
            1.0D,
            2.0D,
            62.0D,
            true,
            5L,
            -1L);
        String hazardLine = CommandFuzziWeather.hazardLine(hazard, 10.0D, 0.0D, 0.0D);
        assertTrue(hazardLine.contains("hazard[3]=type=HAIL severity=SEVERE active=true"));
        assertTrue(hazardLine.contains("\n  bearing=90° range=100m radius=50m"));
        assertEquals(2, hazardLine.split("\n").length);
        assertFalse(hazardLine.contains("NaN"));
        assertFalse(hazardLine.contains("Infinity"));

        WarningAlert warning = new WarningAlert(
            4L,
            HazardType.HAIL,
            HazardSeverity.SEVERE,
            WarningState.UPDATED,
            0.75D,
            100.0D,
            0.0D,
            80.0D,
            null,
            null,
            1.0D,
            2.0D,
            60.0D,
            true,
            3L,
            5L,
            -1L,
            2,
            "Observed hail hazard; confidence 0.75; hazard id 3.");
        String warningLine = CommandFuzziWeather.warningLine(warning, 10.0D, 0.0D, 0.0D);
        assertTrue(warningLine.contains("warning[4]=type=HAIL severity=SEVERE state=UPDATED active=true"));
        assertTrue(warningLine.contains("confidence=0.75"));
        assertTrue(warningLine.contains("vertices=4"));
        assertTrue(warningLine.contains("transitions=2"));
        assertEquals(3, warningLine.split("\n").length);
        assertFalse(warningLine.contains("NaN"));

        String emptySummary = CommandFuzziWeather.verificationSummaryLine(VerificationSummary.empty());
        assertTrue(emptySummary.contains("forecasts=0"));
        assertTrue(emptySummary.contains("hitRate=n/a"));
        assertTrue(emptySummary.contains("brier=n/a"));

        VerificationMonitor monitor = new VerificationMonitor(
            VerificationConfig.builder()
                .enabled(true)
                .build());
        StormTrack track = new StormTrack(
            1L,
            -500.0D,
            0.0D,
            3.0D,
            0.0D,
            100.0D,
            0.8F,
            StormMode.SUPERCELL,
            LifecycleStage.MATURE,
            PrecipitationType.RAIN,
            600.0D,
            0.8F,
            true);
        monitor.recordForecast(track, 0.0D, 0.0D, 0.0D, 600.0D);
        monitor.recordWarning(warning, 1.0D);
        String summary = CommandFuzziWeather.verificationSummaryLine(monitor.summary());
        assertTrue(summary.contains("forecasts=1"));
        assertTrue(summary.contains("warnings=1"));
        String forecastLine = CommandFuzziWeather.forecastRecordLine(
            monitor.forecastRecords()
                .get(0));
        assertTrue(forecastLine.contains("forecast[1] storm=1 basis=" + ForecastBasis.NOWCAST));
        assertTrue(forecastLine.contains("hazard=" + HazardLevel.NONE) || forecastLine.contains("hazard="));
        assertTrue("pending forecast must render resolved=n/a: " + forecastLine, forecastLine.contains("resolved=n/a"));
        assertFalse(forecastLine.contains("NaN"));
        assertEquals(2, forecastLine.split("\n").length);
        String warningRecordLine = CommandFuzziWeather.warningRecordLine(
            monitor.warningRecords()
                .get(0));
        assertTrue(warningRecordLine.contains("warningRecord[2] warning=4 type=HAIL severity=SEVERE"));
        assertTrue(
            "pending warning record must render resolved=n/a: " + warningRecordLine,
            warningRecordLine.contains("resolved=n/a"));
        assertFalse(warningRecordLine.contains("NaN"));
        assertEquals(2, warningRecordLine.split("\n").length);
        assertEquals(3, summary.split("\n").length);
        assertFalse(summary.contains("NaN"));
    }

    @Test
    public void debugMutationIsStillOperatorGated() {
        CommandFuzziWeather command = new CommandFuzziWeather();
        ICommandSender sender = mock(ICommandSender.class);
        WorldServer world = mock(WorldServer.class);
        when(sender.getEntityWorld()).thenReturn(world);
        when(sender.canCommandSenderUseCommand(2, "fw")).thenReturn(false);
        try {
            command.processCommand(sender, new String[] { "debug", "rain", "status" });
            fail("expected permission failure");
        } catch (CommandException expected) {
            // expected
        }
    }
}
