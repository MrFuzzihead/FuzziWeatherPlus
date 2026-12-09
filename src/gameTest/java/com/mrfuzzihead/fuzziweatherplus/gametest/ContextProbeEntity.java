package com.mrfuzzihead.fuzziweatherplus.gametest;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/**
 * Game-test-only entity that records the result of global weather queries during its tick.
 * This verifies the entity-tick side of the weather context.
 */
public final class ContextProbeEntity extends Entity {

    public volatile boolean lastRaining;
    public volatile boolean lastThundering;
    public volatile int ticks;

    public ContextProbeEntity(World world) {
        super(world);
        setSize(0.5F, 0.5F);
    }

    @Override
    protected void entityInit() {}

    @Override
    public void onUpdate() {
        super.onUpdate();
        lastRaining = worldObj.isRaining();
        lastThundering = worldObj.isThundering();
        ticks++;
    }

    @Override
    protected void readEntityFromNBT(NBTTagCompound tag) {}

    @Override
    protected void writeEntityToNBT(NBTTagCompound tag) {}
}
