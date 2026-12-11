package com.mrfuzzihead.fuzziweatherplus.mixins.early;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandWeather;
import net.minecraft.command.ICommandSender;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.WeatherWriteBridge;

/**
 * Preserves the optional duration from {@code /weather clear <seconds>}.
 *
 * <p>
 * Vanilla computes the duration but then discards it for the clear branch, calling only
 * {@code setRainTime(0)}. The bridge therefore cannot see it. This mixin records the requested clear window on
 * the command thread for the {@code WorldInfo} writes that follow.
 * </p>
 */
@Mixin(CommandWeather.class)
public abstract class CommandWeatherMixin {

    @Inject(method = "processCommand", at = @At("HEAD"))
    private void fuzziWeatherPlus$beginWeatherCommand(ICommandSender sender, String[] args, CallbackInfo ci) {
        WeatherWriteBridge.clearCommandClearTicks();
        if (args.length == 0 || !"clear".equalsIgnoreCase(args[0])) return;

        int ticks = Config.writerDurationTicks;
        if (args.length >= 2) {
            try {
                int seconds = CommandBase.parseIntBounded(sender, args[1], 1, 1000000);
                ticks = seconds * 20;
            } catch (Throwable ignored) {
                // The command itself will report the bad argument; do not pre-empt it here.
                return;
            }
        }
        WeatherWriteBridge.setCommandClearTicks(ticks);
    }

    @Inject(method = "processCommand", at = @At("RETURN"))
    private void fuzziWeatherPlus$endWeatherCommand(ICommandSender sender, String[] args, CallbackInfo ci) {
        WeatherWriteBridge.clearCommandClearTicks();
    }
}
