package com.mrfuzzihead.fuzziweatherplus.weather.server;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.WorldServer;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningTarget;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningTargetProvider;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.Storm;

/**
 * Server-side cloud-to-ground target refinement. The pure-core factory has already selected a deterministic point
 * inside the storm footprint; this provider optionally redirects to a grounded living entity (bounded chance), a
 * configured conductor/lightning-rod block token, or the highest loaded terrain candidate inside that footprint.
 * It never returns a point outside the storm.
 */
public final class WorldLightningTargetProvider implements LightningTargetProvider {

    private final WorldServer world;

    public WorldLightningTargetProvider(WorldServer world) {
        this.world = world;
    }

    @Override
    public LightningTarget selectGroundTarget(Storm storm, double proposedX, double proposedZ, double stormRadius,
        double power01, double roll) {
        if (world == null || storm == null) return new LightningTarget(proposedX, proposedZ);
        double radius = Math.max(1.0D, stormRadius);
        LightningTarget proposed = new LightningTarget(proposedX, proposedZ);
        if (Config.lightningEntityTargetChance > 0.0D && roll < Config.lightningEntityTargetChance) {
            LightningTarget entityTarget = nearestEntityTarget(storm, proposedX, proposedZ, radius);
            if (entityTarget != null) return entityTarget;
        }
        List<LightningTarget> candidates = terrainCandidates(storm, proposedX, proposedZ, radius);
        if (candidates.isEmpty()) return proposed;
        LightningTarget conductor = firstConductorCandidate(candidates, storm, radius);
        if (conductor != null) return conductor;
        if (!Config.lightningPreferHighGround) return proposed;
        LightningTarget best = proposed;
        int bestHeight = surfaceHeight(proposedX, proposedZ);
        for (LightningTarget candidate : candidates) {
            int height = surfaceHeight(candidate.x, candidate.z);
            if (height > bestHeight) {
                bestHeight = height;
                best = candidate;
            }
        }
        return best;
    }

    private List<LightningTarget> terrainCandidates(Storm storm, double proposedX, double proposedZ, double radius) {
        List<LightningTarget> candidates = new ArrayList<LightningTarget>(5);
        candidates.add(new LightningTarget(proposedX, proposedZ));
        double offset = radius * 0.35D;
        addCandidate(candidates, storm.x() + offset, storm.z(), storm, radius);
        addCandidate(candidates, storm.x() - offset, storm.z(), storm, radius);
        addCandidate(candidates, storm.x(), storm.z() + offset, storm, radius);
        addCandidate(candidates, storm.x(), storm.z() - offset, storm, radius);
        return candidates;
    }

    private void addCandidate(List<LightningTarget> candidates, double x, double z, Storm storm, double radius) {
        if (Math.hypot(x - storm.x(), z - storm.z()) > radius * 0.90D) return;
        if (!world.blockExists(floor(x), 0, floor(z))) return;
        candidates.add(new LightningTarget(x, z));
    }

    private LightningTarget firstConductorCandidate(List<LightningTarget> candidates, Storm storm, double radius) {
        String tokens = Config.lightningConductorBlockTokens;
        if (tokens == null || tokens.trim()
            .isEmpty()) return null;
        String[] split = tokens.split(",");
        for (LightningTarget candidate : candidates) {
            if (Math.hypot(candidate.x - storm.x(), candidate.z - storm.z()) > radius + 1.0E-9D) continue;
            int x = floor(candidate.x);
            int z = floor(candidate.z);
            if (!world.blockExists(x, 0, z)) continue;
            int ground = world.getPrecipitationHeight(x, z);
            for (int y = Math.max(0, ground - 2); y <= ground + 1; y++) {
                Block block = world.getBlock(x, y, z);
                if (block == null || block == net.minecraft.init.Blocks.air) continue;
                if (matchesConductor(block, split)) {
                    LightningTarget target = new LightningTarget(x + 0.5D, z + 0.5D);
                    if (Math.hypot(target.x - storm.x(), target.z - storm.z()) <= radius + 1.0E-9D) {
                        return target;
                    }
                }
            }
        }
        return null;
    }

    private static boolean matchesConductor(Block block, String[] tokens) {
        String name = (block.getUnlocalizedName() + " "
            + block.getClass()
                .getSimpleName()).toLowerCase(Locale.ROOT);
        for (String token : tokens) {
            String trimmed = token == null ? ""
                : token.trim()
                    .toLowerCase(Locale.ROOT);
            if (!trimmed.isEmpty() && name.contains(trimmed)) return true;
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private LightningTarget nearestEntityTarget(Storm storm, double proposedX, double proposedZ, double radius) {
        AxisAlignedBB box = AxisAlignedBB.getBoundingBox(
            storm.x() - radius,
            0.0D,
            storm.z() - radius,
            storm.x() + radius,
            256.0D,
            storm.z() + radius);
        List<Entity> entities = world.getEntitiesWithinAABB(Entity.class, box);
        Entity best = null;
        double bestDistance = Double.POSITIVE_INFINITY;
        for (Entity entity : entities) {
            if (entity == null || !entity.isEntityAlive()) continue;
            if (entity instanceof EntityLightningBolt) continue;
            if (entity instanceof EntityPlayer && ((EntityPlayer) entity).capabilities.isCreativeMode) continue;
            double dx = entity.posX - storm.x();
            double dz = entity.posZ - storm.z();
            if (Math.hypot(dx, dz) > radius) continue;
            int x = floor(entity.posX);
            int z = floor(entity.posZ);
            if (!world.blockExists(x, 0, z)) continue;
            int ground = world.getPrecipitationHeight(x, z);
            if (entity.posY < ground - 2.0D || entity.posY > ground + 12.0D) continue;
            double distance = Math.hypot(entity.posX - proposedX, entity.posZ - proposedZ);
            if (distance < bestDistance
                || (distance == bestDistance && best != null && entity.getEntityId() < best.getEntityId())) {
                bestDistance = distance;
                best = entity;
            }
        }
        if (best == null) return null;
        return new LightningTarget(best.posX, best.posZ);
    }

    private int surfaceHeight(double x, double z) {
        int bx = floor(x);
        int bz = floor(z);
        if (!world.blockExists(bx, 0, bz)) return Integer.MIN_VALUE;
        return world.getPrecipitationHeight(bx, bz);
    }

    private static int floor(double value) {
        return net.minecraft.util.MathHelper.floor_double(value);
    }
}
