package com.mrfuzzihead.fuzziweatherplus.block;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

import com.mrfuzzihead.fuzziweatherplus.weather.awareness.SirenWarningService;

/** Placeable local warning siren. The block is intentionally simple; the warning logic lives in one service. */
public final class BlockSiren extends Block {

    public BlockSiren() {
        super(Material.iron);
        setBlockName("fuzziweatherplus.siren");
        setBlockTextureName("fuzziweatherplus:siren");
        setHardness(2.5F);
        setResistance(8.0F);
        setStepSound(Block.soundTypeMetal);
        setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (!world.isRemote) {
            SirenWarningService.trigger(world, x, y, z);
        }
        return true;
    }

    @Override
    public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
        if (!world.isRemote && world.isBlockIndirectlyGettingPowered(x, y, z)) {
            SirenWarningService.trigger(world, x, y, z);
        }
    }
}
