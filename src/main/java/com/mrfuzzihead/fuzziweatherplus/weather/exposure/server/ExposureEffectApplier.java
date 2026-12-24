package com.mrfuzzihead.fuzziweatherplus.weather.exposure.server;

import java.util.UUID;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;

/** Applies and removes the single reversible M5 movement modifier. */
public final class ExposureEffectApplier {

    public static final UUID MOVEMENT_MODIFIER_ID = UUID.fromString("7d2b0a4e-3d8a-4f6c-9a0b-6f0e4c7f2d11");
    public static final String MOVEMENT_MODIFIER_NAME = "fuzziweatherplus.exposure.movement";
    private static final double EPSILON = 0.002D;

    private ExposureEffectApplier() {}

    public static void applyMovement(EntityPlayer player, double penalty01) {
        if (player == null) return;
        IAttributeInstance attribute = player.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        if (attribute == null) return;
        double penalty = finiteClamp01(penalty01);
        if (penalty <= 0.001D) {
            removeMovement(player);
            return;
        }
        AttributeModifier existing = attribute.getModifier(MOVEMENT_MODIFIER_ID);
        if (existing != null && Math.abs(existing.getAmount() + penalty) <= EPSILON && existing.getOperation() == 2) {
            return;
        }
        if (existing != null) attribute.removeModifier(existing);
        AttributeModifier modifier = new AttributeModifier(MOVEMENT_MODIFIER_ID, MOVEMENT_MODIFIER_NAME, -penalty, 2);
        modifier.setSaved(false);
        attribute.applyModifier(modifier);
    }

    public static void removeMovement(EntityPlayer player) {
        if (player == null) return;
        IAttributeInstance attribute = player.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        if (attribute == null) return;
        AttributeModifier existing = attribute.getModifier(MOVEMENT_MODIFIER_ID);
        if (existing != null) attribute.removeModifier(existing);
    }

    public static boolean hasMovementModifier(EntityPlayer player) {
        if (player == null) return false;
        IAttributeInstance attribute = player.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        return attribute != null && attribute.getModifier(MOVEMENT_MODIFIER_ID) != null;
    }

    private static double finiteClamp01(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) return 0.0D;
        if (value < 0.0D) return 0.0D;
        if (value > 1.0D) return 1.0D;
        return value;
    }
}
