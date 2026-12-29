package com.mrfuzzihead.fuzziweatherplus.weather.server;

import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.world.World;

/**
 * Marker subclass for vanilla lightning bolts spawned by the localized weather runtime. Gameplay effects and visual
 * rendering stay vanilla; the early mixin suppresses only the bolt's built-in thunder sound so the client's
 * distance/power-scaled, delayed thunder path is the single audio source.
 */
public final class LocalizedLightningBolt extends EntityLightningBolt {

    public LocalizedLightningBolt(World world, double x, double y, double z) {
        super(world, x, y, z);
    }
}
