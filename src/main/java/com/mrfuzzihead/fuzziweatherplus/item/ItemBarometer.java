package com.mrfuzzihead.fuzziweatherplus.item;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Player-facing barometer: toggles the local storm tracking HUD on the client. */
public final class ItemBarometer extends Item {

    public ItemBarometer() {
        setUnlocalizedName("fuzziweatherplus.barometer");
        setTextureName("fuzziweatherplus:barometer");
        setMaxStackSize(1);
        setCreativeTab(net.minecraft.creativetab.CreativeTabs.tabTools);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (world.isRemote) {
            FuzziWeatherPlus.proxy.toggleBarometerHud();
        }
        return stack;
    }

    @SideOnly(Side.CLIENT)
    public boolean isFull3D() {
        return false;
    }
}
