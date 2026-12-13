package com.mrfuzzihead.fuzziweatherplus.weather.awareness;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import com.mrfuzzihead.fuzziweatherplus.block.BlockSiren;
import com.mrfuzzihead.fuzziweatherplus.item.ItemBarometer;

import cpw.mods.fml.common.registry.GameRegistry;

/** Registration for the small M4.1 player-facing content set. */
public final class WeatherContent {

    public static final ItemBarometer BAROMETER = new ItemBarometer();
    public static final BlockSiren SIREN = new BlockSiren();

    private WeatherContent() {}

    public static void register() {
        GameRegistry.registerItem(BAROMETER, "barometer");
        GameRegistry.registerBlock(SIREN, "siren");
        GameRegistry
            .addRecipe(new ItemStack(BAROMETER), " I ", "IRI", " I ", 'I', Items.iron_ingot, 'R', Items.redstone);
        GameRegistry.addRecipe(
            new ItemStack(SIREN),
            "IRI",
            "INI",
            "IRI",
            'I',
            Items.iron_ingot,
            'R',
            Items.redstone,
            'N',
            Blocks.noteblock);
    }
}
