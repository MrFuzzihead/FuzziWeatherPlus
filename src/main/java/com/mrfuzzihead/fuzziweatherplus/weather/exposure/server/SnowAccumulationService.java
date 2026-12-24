package com.mrfuzzihead.fuzziweatherplus.weather.exposure.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ExposureConfig;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterClass;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.ShelterSample;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.SnowPlacementPlanner;
import com.mrfuzzihead.fuzziweatherplus.weather.exposure.SnowRules;
import com.mrfuzzihead.fuzziweatherplus.weather.server.ServerWeatherRuntime;
import com.mrfuzzihead.fuzziweatherplus.weather.server.WeatherRuntimeManager;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Server-side snow layer accumulation and melt service with deterministic, bounded work per tick. */
public final class SnowAccumulationService {

    public static final SnowAccumulationService INSTANCE = new SnowAccumulationService();

    private static final Map<Integer, LinkedHashSet<TrackedPosition>> TRACKED = new HashMap<Integer, LinkedHashSet<TrackedPosition>>();

    private SnowAccumulationService() {}

    /** True when the localized weather owner suppresses vanilla random snow placement in favor of this service. */
    public static boolean suppressesVanillaSnowPlacement() {
        return Config.isLocalizedWeatherEnabled();
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (event.world == null || event.world.isRemote || !(event.world instanceof WorldServer)) return;
        if (!Config.enableSnowAccumulation && !Config.enableSnowMelt) return;
        WorldServer world = (WorldServer) event.world;
        tickWorld(world, world.getTotalWorldTime(), Config.exposureConfig());
    }

    /**
     * Attempts to place or deepen one snow layer at a real world position.
     *
     * @return 1 when a layer was placed or incremented, 0 when the target was not eligible
     */
    public static int placeSnowAt(World world, int x, int y, int z) {
        if (world == null || world.isRemote) return 0;
        if (y <= 0 || y >= 256) return 0;
        if (!world.blockExists(x, y, z) || !world.blockExists(x, y - 1, z)) return 0;

        Block target = world.getBlock(x, y, z);
        if (target == Blocks.snow_layer) {
            int meta = world.getBlockMetadata(x, y, z);
            boolean supportValid = Blocks.snow_layer.canPlaceBlockAt(world, x, y, z);
            boolean skyExposed = world.canBlockSeeTheSky(x, y, z);
            int blockLight = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z);
            if (SnowRules.placementAction(false, true, supportValid, skyExposed, blockLight, meta)
                != SnowRules.Action.INCREMENT) return 0;
            int nextMeta = SnowRules.nextIncrementedMeta(meta);
            world.setBlockMetadataWithNotify(x, y, z, nextMeta, 3);
            return 1;
        }
        if (target != null && target != Blocks.air && target.getMaterial() != Material.air) {
            return 0;
        }

        boolean supportValid = Blocks.snow_layer.canPlaceBlockAt(world, x, y, z);
        boolean skyExposed = world.canBlockSeeTheSky(x, y, z);
        int blockLight = world.getSavedLightValue(EnumSkyBlock.Block, x, y, z);
        if (!SnowRules.canPlace(true, supportValid, skyExposed, blockLight)) return 0;
        boolean placed = world.setBlock(x, y, z, Blocks.snow_layer, SnowRules.PLACED_META, 3);
        return placed ? 1 : 0;
    }

    /**
     * Attempts to melt one snow layer at a real world position. Non-snow blocks are never modified.
     *
     * @return 1 when a layer was decremented or removed, 0 otherwise
     */
    public static int meltSnowAt(World world, int x, int y, int z) {
        if (world == null || world.isRemote) return 0;
        if (y < 0 || y >= 256) return 0;
        if (!world.blockExists(x, y, z)) return 0;
        Block target = world.getBlock(x, y, z);
        if (target != Blocks.snow_layer) return 0;

        int meta = world.getBlockMetadata(x, y, z);
        int nextMeta = SnowRules.nextMeltedMeta(meta);
        if (nextMeta == SnowRules.DEPLETED_META) {
            world.setBlockToAir(x, y, z);
        } else {
            world.setBlockMetadataWithNotify(x, y, z, nextMeta, 3);
        }
        return 1;
    }

    /** Runs one config-gated, deterministic snow service pass for a server world. */
    public static void tickWorld(WorldServer world, long tick, ExposureConfig config) {
        if (world == null) return;
        ExposureConfig cfg = config == null ? ExposureConfig.defaults() : config;
        if (!cfg.isSnowAccumulationEnabled() && !cfg.isSnowMeltEnabled()) return;
        int interval = Math.max(1, cfg.getSnowTickIntervalTicks());
        if (tick % interval != 0L) return;

        ServerWeatherRuntime runtime = WeatherRuntimeManager.runtime(world);
        if (runtime == null) return;
        ShelterBlockRegistry.refresh(cfg);
        int dimension = world.provider.dimensionId;

        int maxPlaceOps = Math.max(0, cfg.getSnowMaxOpsPerTick());
        if (cfg.isSnowAccumulationEnabled() && maxPlaceOps > 0) {
            accumulate(world, tick, cfg, runtime, dimension, maxPlaceOps);
        }
        if (cfg.isSnowMeltEnabled() && trackedCount(world) > 0) {
            meltTracked(world, cfg, runtime, dimension);
        }
    }

    public static synchronized void clearTracking() {
        TRACKED.clear();
    }

    public static synchronized int trackedCount(World world) {
        if (world == null || world.provider == null) return 0;
        LinkedHashSet<TrackedPosition> positions = TRACKED.get(world.provider.dimensionId);
        return positions == null ? 0 : positions.size();
    }

    public static synchronized int trackedCount() {
        int total = 0;
        for (LinkedHashSet<TrackedPosition> positions : TRACKED.values()) {
            total += positions.size();
        }
        return total;
    }

    private static void accumulate(WorldServer world, long tick, ExposureConfig cfg, ServerWeatherRuntime runtime,
        int dimension, int maxOps) {
        List<EntityPlayer> players = new ArrayList<EntityPlayer>(world.playerEntities);
        Collections.sort(players, new Comparator<EntityPlayer>() {

            @Override
            public int compare(EntityPlayer first, EntityPlayer second) {
                return playerKey(first).compareTo(playerKey(second));
            }
        });

        int radius = Math.max(0, Math.min(SnowPlacementPlanner.MAX_RADIUS, cfg.getSnowRadiusBlocks()));
        int attempts = Math.max(1, Math.min(64, cfg.getSnowAttemptsPerOperation()));
        int operations = 0;

        for (EntityPlayer player : players) {
            if (player == null) continue;
            if (operations >= maxOps) break;
            int remaining = maxOps - operations;
            int count = Math.min(SnowPlacementPlanner.MAX_COUNT, Math.max(1, remaining * attempts));
            String key = playerKey(player);
            long seed = world.getSeed() ^ (0x9E3779B97F4A7C15L * (tick + 1L))
                ^ ((long) dimension * 0xC2B2AE3D27D4EB4FL)
                ^ (((long) key.hashCode()) << 32);
            List<SnowPlacementPlanner.Column> columns = SnowPlacementPlanner
                .candidates(player.posX, player.posZ, radius, seed, count);
            for (SnowPlacementPlanner.Column column : columns) {
                if (operations >= maxOps) break;
                if (tryAccumulateColumn(world, column.x, column.z, cfg, runtime, dimension)) {
                    operations++;
                }
            }
        }
    }

    private static boolean tryAccumulateColumn(WorldServer world, int x, int z, ExposureConfig cfg,
        ServerWeatherRuntime runtime, int dimension) {
        if (!world.blockExists(x, 0, z)) return false;
        double centerX = x + 0.5D;
        double centerZ = z + 0.5D;
        if (runtime.intensityAt(centerX, centerZ) < cfg.getSnowMinIntensity()) return false;
        if (runtime.precipitationTypeAt(centerX, centerZ) != PrecipitationType.SNOW) return false;
        if (runtime.climateAt(centerX, centerZ).temperatureCelsius > cfg.getSnowMaxTemperatureCelsius()) {
            return false;
        }

        int precipitationY = world.getPrecipitationHeight(x, z);
        int startY = Math.max(1, precipitationY);
        int endY = Math.min(254, precipitationY + 2);
        if (startY > endY) return false;

        for (int y = startY; y <= endY; y++) {
            if (!world.blockExists(x, y, z)) continue;
            Block target = world.getBlock(x, y, z);
            if (target != Blocks.air && target != Blocks.snow_layer) continue;
            if (!world.canBlockSeeTheSky(x, y, z)) continue;
            ShelterSample sample = WorldShelterSampler.sample(world, centerX, y, centerZ, cfg);
            if (sample.hasRoof() || sample.getShelterClass() != ShelterClass.OPEN) continue;
            if (placeSnowAt(world, x, y, z) > 0) {
                track(dimension, new TrackedPosition(x, y, z));
                return true;
            }
        }
        return false;
    }

    private static void meltTracked(WorldServer world, ExposureConfig cfg, ServerWeatherRuntime runtime,
        int dimension) {
        int budget = Math.max(0, cfg.getSnowMeltMaxOpsPerTick());
        if (budget <= 0) return;
        List<TrackedPosition> snapshot = snapshotTracking(dimension);
        int operations = 0;
        for (TrackedPosition position : snapshot) {
            if (operations >= budget) break;
            if (!world.blockExists(position.x, position.y, position.z)) continue;
            if (world.getBlock(position.x, position.y, position.z) != Blocks.snow_layer) {
                untrack(dimension, position);
                continue;
            }
            double centerX = position.x + 0.5D;
            double centerZ = position.z + 0.5D;
            double temperature = runtime.climateAt(centerX, centerZ).temperatureCelsius;
            PrecipitationType precipitation = runtime.precipitationTypeAt(centerX, centerZ);
            boolean warmEnough = temperature >= cfg.getSnowMeltMinTemperatureCelsius();
            boolean precipitationChanged = precipitation != PrecipitationType.SNOW;
            if (!warmEnough && !precipitationChanged) continue;

            if (meltSnowAt(world, position.x, position.y, position.z) > 0) {
                operations++;
                if (world.getBlock(position.x, position.y, position.z) != Blocks.snow_layer) {
                    untrack(dimension, position);
                }
            }
        }
    }

    private static String playerKey(EntityPlayer player) {
        if (player == null) return "";
        UUID uuid = player.getUniqueID();
        if (uuid != null) return uuid.toString();
        String name = player.getCommandSenderName();
        return name == null ? "" : name;
    }

    private static synchronized void track(int dimension, TrackedPosition position) {
        LinkedHashSet<TrackedPosition> positions = TRACKED.get(dimension);
        if (positions == null) {
            positions = new LinkedHashSet<TrackedPosition>();
            TRACKED.put(dimension, positions);
        }
        positions.add(position);
    }

    private static synchronized void untrack(int dimension, TrackedPosition position) {
        LinkedHashSet<TrackedPosition> positions = TRACKED.get(dimension);
        if (positions != null) {
            positions.remove(position);
            if (positions.isEmpty()) TRACKED.remove(dimension);
        }
    }

    private static synchronized List<TrackedPosition> snapshotTracking(int dimension) {
        LinkedHashSet<TrackedPosition> positions = TRACKED.get(dimension);
        if (positions == null || positions.isEmpty()) return Collections.emptyList();
        return new ArrayList<TrackedPosition>(positions);
    }

    private static final class TrackedPosition {

        private final int x;
        private final int y;
        private final int z;

        private TrackedPosition(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof TrackedPosition)) return false;
            TrackedPosition position = (TrackedPosition) other;
            return x == position.x && y == position.y && z == position.z;
        }

        @Override
        public int hashCode() {
            int result = x;
            result = 31 * result + y;
            result = 31 * result + z;
            return result;
        }
    }
}
