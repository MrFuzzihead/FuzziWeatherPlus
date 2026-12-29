package com.mrfuzzihead.fuzziweatherplus.client.weather;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningBranch;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningPoint;
import com.mrfuzzihead.fuzziweatherplus.weather.lightning.LightningType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.CloudProxyGeometry;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationShaftGeometry;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.StormFootprintGeometry;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedLightning;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedTornado;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoProxyGeometry;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.TornadoStage;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * First production-facing precipitation renderer. It uses the synced smooth field, not the debug blob mirror, and
 * draws cheap crossed rain/snow quads around the player. This is intentionally still a prototype (no splash
 * particles, sound or wind slant yet).
 */
@SideOnly(Side.CLIENT)
public final class WeatherRenderer {

    public static final WeatherRenderer INSTANCE = new WeatherRenderer();

    private static final ResourceLocation RAIN_TEXTURE = new ResourceLocation("textures/environment/rain.png");
    private static final ResourceLocation SNOW_TEXTURE = new ResourceLocation("textures/environment/snow.png");
    private static final int RAIN_RADIUS = 12;

    private WeatherRenderer() {}

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient world = mc.theWorld;
        if (world == null || mc.thePlayer == null || mc.renderViewEntity == null) return;
        if (!ClientWeatherState.isActive(world) && !ClientWeatherState.hasAtmosphere()
            && !ClientTornadoState.isActive(world)) return;
        if (ClientDebugWeather.isActive(world)) return;

        EntityLivingBase view = mc.renderViewEntity;
        double viewX = view.lastTickPosX + (view.posX - view.lastTickPosX) * event.partialTicks;
        double viewY = view.lastTickPosY + (view.posY - view.lastTickPosY) * event.partialTicks;
        double viewZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * event.partialTicks;

        int playerX = MathHelper.floor_double(viewX);
        int playerZ = MathHelper.floor_double(viewZ);

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);

        renderPass(mc, world, viewX, viewY, viewZ, playerX, playerZ, PrecipitationType.RAIN);
        renderPass(mc, world, viewX, viewY, viewZ, playerX, playerZ, PrecipitationType.SNOW);
        if (Config.enableHail) renderHail(world, viewX, viewY, viewZ, playerX, playerZ);
        if (Config.enableCloudProxies) renderCloudProxies(world, viewX, viewY, viewZ);
        if (Config.simTornadoesEnabled && Config.enableCloudProxies) renderTornadoes(world, viewX, viewY, viewZ);
        if (Config.enableDistantPrecipitation) renderShafts(world, viewX, viewY, viewZ);
        renderAtmosphere(world, viewX, viewY, viewZ);
        renderLightning(world, viewX, viewY, viewZ);
        if (Config.enableWindParticles) renderWindParticles(world, viewX, viewY, viewZ);

        if (Config.debugStormOutlines) renderStormOutlines(world, viewX, viewY, viewZ);

        GL11.glDepthMask(true);
        GL11.glPopAttrib();
    }

    private void renderPass(Minecraft mc, WorldClient world, double viewX, double viewY, double viewZ, int playerX,
        int playerZ, PrecipitationType wantedType) {
        mc.getTextureManager()
            .bindTexture(wantedType == PrecipitationType.SNOW ? SNOW_TEXTURE : RAIN_TEXTURE);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setTranslation(-viewX, -viewY, -viewZ);
        tessellator.setBrightness(15728880);

        float scroll = (world.getTotalWorldTime() % 40L) / 40.0F;
        float v0 = scroll;
        float v1 = scroll + 1.0F;
        float yaw = mc.thePlayer.rotationYaw * (float) Math.PI / 180.0F;
        float rightX = -MathHelper.cos(yaw);
        float rightZ = -MathHelper.sin(yaw);
        SyncedAtmosphere.Wind wind = ClientWeatherState.nearestWind(viewX, viewZ);
        float slantX = wind == null ? 0.0F : (float) wind.windXMps * 0.55F;
        float slantZ = wind == null ? 0.0F : (float) wind.windZMps * 0.55F;

        for (int x = playerX - RAIN_RADIUS; x <= playerX + RAIN_RADIUS; x++) {
            for (int z = playerZ - RAIN_RADIUS; z <= playerZ + RAIN_RADIUS; z++) {
                double sampleX = x + 0.5D;
                double sampleZ = z + 0.5D;
                float intensity = ClientWeatherState.intensityAt(world, sampleX, sampleZ);
                if (intensity <= 0.05F) continue;
                if (ClientWeatherState.typeAt(world, sampleX, sampleZ) != wantedType) continue;

                int ground = world.getPrecipitationHeight(x, z);
                float cloudBase = (float) Config.cloudBaseY;
                float top = Math.max(ground + 8.0F, Math.min(cloudBase, (float) viewY + 4.0F));
                float alpha = wantedType == PrecipitationType.SNOW ? Math.min(0.48F, 0.14F + intensity * 0.32F)
                    : Math.min(0.75F, 0.25F + intensity * 0.5F);
                float cx = x + 0.5F;
                float cz = z + 0.5F;

                tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, alpha);
                if (wantedType == PrecipitationType.SNOW) {
                    // Small camera-facing flakes, not a full-height column. A stretched snow texture reads as a
                    // white bar and is indistinguishable from the old shaft artifact.
                    float span = Math.max(1.0F, top - ground);
                    float phase = (float) (((world.getTotalWorldTime() * 0.17D + x * 0.31D + z * 0.47D) % 1.0D + 1.0D)
                        % 1.0D);
                    float flakeY = ground + 0.4F + phase * span;
                    float size = 0.07F + 0.06F * intensity;
                    tessellator.addVertexWithUV(cx - rightX * size, flakeY, cz - rightZ * size, 0.0D, v0);
                    tessellator.addVertexWithUV(cx + rightX * size, flakeY, cz + rightZ * size, 1.0D, v0);
                    tessellator.addVertexWithUV(cx + rightX * size, flakeY + size * 2.0F, cz + rightZ * size, 1.0D, v1);
                    tessellator.addVertexWithUV(cx - rightX * size, flakeY + size * 2.0F, cz - rightZ * size, 0.0D, v1);
                } else {
                    tessellator.addVertexWithUV(cx - 0.4F, ground, cz, 0.0D, v0);
                    tessellator.addVertexWithUV(cx + 0.4F, ground, cz, 1.0D, v0);
                    tessellator.addVertexWithUV(cx + 0.4F + slantX, top, cz + slantZ, 1.0D, v1);
                    tessellator.addVertexWithUV(cx - 0.4F + slantX, top, cz + slantZ, 0.0D, v1);

                    tessellator.addVertexWithUV(cx, ground, cz - 0.4F, 0.0D, v0);
                    tessellator.addVertexWithUV(cx, ground, cz + 0.4F, 1.0D, v0);
                    tessellator.addVertexWithUV(cx + slantX, top, cz + 0.4F + slantZ, 1.0D, v1);
                    tessellator.addVertexWithUV(cx + slantX, top, cz - 0.4F + slantZ, 0.0D, v1);
                }
            }
        }

        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();
    }

    private void renderHail(WorldClient world, double viewX, double viewY, double viewZ, int playerX, int playerZ) {
        Tessellator tessellator = Tessellator.instance;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        tessellator.startDrawingQuads();
        tessellator.setTranslation(-viewX, -viewY, -viewZ);
        for (int x = playerX - RAIN_RADIUS; x <= playerX + RAIN_RADIUS; x++) {
            for (int z = playerZ - RAIN_RADIUS; z <= playerZ + RAIN_RADIUS; z++) {
                double hail = ClientWeatherState.field()
                    .hailAt(x + 0.5D, z + 0.5D);
                if (hail <= 0.12D) continue;
                // Sparse the pellets so close-range hail reads as small ice stones, not a wall of white squares.
                if (((x * 31 + z * 17) & 3) != 0) continue;
                int ground = world.getPrecipitationHeight(x, z);
                float cloudBase = (float) Config.cloudBaseY;
                float top = Math.max(ground + 6.0F, Math.min(cloudBase, (float) viewY + 3.0F));
                float cx = x + 0.5F;
                float cz = z + 0.5F;
                float span = Math.max(1.0F, top - ground);
                float phase = (float) (((world.getTotalWorldTime() * 0.19D + x * 0.43D + z * 0.57D) % 1.0D + 1.0D)
                    % 1.0D);
                float pelletY = ground + 0.5F + phase * span;
                float pelletSize = 0.045F + 0.055F * (float) hail;
                tessellator.setColorRGBA_F(0.92F, 0.96F, 1.0F, Math.min(0.48F, 0.18F + (float) hail * 0.30F));
                tessellator.addVertex(cx - pelletSize, pelletY, cz);
                tessellator.addVertex(cx + pelletSize, pelletY, cz);
                tessellator.addVertex(cx + pelletSize, pelletY + pelletSize * 2.0F, cz);
                tessellator.addVertex(cx - pelletSize, pelletY + pelletSize * 2.0F, cz);
            }
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private void renderAtmosphere(WorldClient world, double viewX, double viewY, double viewZ) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glLineWidth(2.0F);
        Tessellator tessellator = Tessellator.instance;
        renderBoundaryBands(tessellator, world, viewX, viewY, viewZ);
        for (SyncedAtmosphere.Front front : ClientWeatherState.atmosphere().fronts) {
            int ground = world.getHeightValue((int) Math.floor(front.x), (int) Math.floor(front.z)) + 2;
            if (front.cold) {
                GL11.glColor4f(0.35F, 0.55F, 1.0F, Math.min(0.75F, (float) front.strength));
            } else {
                GL11.glColor4f(1.0F, 0.65F, 0.25F, Math.min(0.75F, (float) front.strength));
            }
            tessellator.startDrawing(GL11.GL_LINES);
            tessellator.setTranslation(-viewX, -viewY, -viewZ);
            tessellator.addVertex(
                front.x - front.directionX * front.halfLengthMeters,
                ground,
                front.z - front.directionZ * front.halfLengthMeters);
            tessellator.addVertex(
                front.x + front.directionX * front.halfLengthMeters,
                ground,
                front.z + front.directionZ * front.halfLengthMeters);
            tessellator.draw();
        }
        for (SyncedAtmosphere.ColdPool pool : ClientWeatherState.atmosphere().coldPools) {
            int ground = world.getHeightValue((int) Math.floor(pool.x), (int) Math.floor(pool.z)) + 2;
            GL11.glColor4f(0.45F, 0.8F, 1.0F, 0.22F);
            tessellator.startDrawing(GL11.GL_LINE_LOOP);
            tessellator.setTranslation(-viewX, -viewY, -viewZ);
            for (int i = 0; i < 32; i++) {
                double angle = i * Math.PI * 2.0D / 32.0D;
                tessellator.addVertex(
                    pool.x + Math.cos(angle) * pool.radiusMeters,
                    ground,
                    pool.z + Math.sin(angle) * pool.radiusMeters);
            }
            tessellator.draw();
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private void renderBoundaryBands(Tessellator tessellator, WorldClient world, double viewX, double viewY,
        double viewZ) {
        tessellator.startDrawingQuads();
        tessellator.setTranslation(-viewX, -viewY, -viewZ);
        for (SyncedAtmosphere.Front front : ClientWeatherState.atmosphere().fronts) {
            int ground = world.getHeightValue((int) Math.floor(front.x), (int) Math.floor(front.z)) + 1;
            double half = front.halfLengthMeters;
            double tangentX = front.directionX;
            double tangentZ = front.directionZ;
            double thickness = Math.max(2.0D, Math.min(12.0D, front.widthMeters * 0.25D));
            double normalX = -tangentZ * thickness;
            double normalZ = tangentX * thickness;
            float alpha = Math.min(0.16F, Math.max(0.03F, (float) front.strength * 0.10F));
            if (front.cold) {
                tessellator.setColorRGBA_F(0.25F, 0.48F, 0.95F, alpha);
            } else {
                tessellator.setColorRGBA_F(0.95F, 0.55F, 0.18F, alpha);
            }
            double x0 = front.x - tangentX * half;
            double z0 = front.z - tangentZ * half;
            double x1 = front.x + tangentX * half;
            double z1 = front.z + tangentZ * half;
            double top = ground + 11.0D;
            // Two faces keep the ribbon visible from either side without sorting the translucent plane.
            addVerticalRibbon(tessellator, x0, z0, x1, z1, ground, top, normalX, normalZ);
            addVerticalRibbon(tessellator, x0, z0, x1, z1, ground, top, -normalX, -normalZ);
        }
        for (SyncedAtmosphere.ColdPool pool : ClientWeatherState.atmosphere().coldPools) {
            if (pool.strength < 0.18D) continue;
            int ground = world.getHeightValue((int) Math.floor(pool.x), (int) Math.floor(pool.z)) + 1;
            float alpha = Math.min(0.20F, (float) pool.strength * 0.16F);
            tessellator.setColorRGBA_F(0.35F, 0.65F, 0.85F, alpha);
            double inner = pool.radiusMeters;
            double outer = inner + Math.max(4.0D, Math.min(18.0D, pool.radiusMeters * 0.08D));
            for (int i = 0; i < 32; i++) {
                double angle0 = i * Math.PI * 2.0D / 32.0D;
                double angle1 = (i + 1) * Math.PI * 2.0D / 32.0D;
                addRingWall(
                    tessellator,
                    pool.x,
                    pool.z,
                    Math.cos(angle0) * inner,
                    Math.sin(angle0) * inner,
                    Math.cos(angle1) * inner,
                    Math.sin(angle1) * inner,
                    Math.cos(angle0) * outer,
                    Math.sin(angle0) * outer,
                    Math.cos(angle1) * outer,
                    Math.sin(angle1) * outer,
                    ground,
                    ground + 7.0D);
            }
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();
    }

    private static void addVerticalRibbon(Tessellator tessellator, double x0, double z0, double x1, double z1,
        double bottom, double top, double offsetX, double offsetZ) {
        tessellator.addVertex(x0 + offsetX, bottom, z0 + offsetZ);
        tessellator.addVertex(x1 + offsetX, bottom, z1 + offsetZ);
        tessellator.addVertex(x1 + offsetX, top, z1 + offsetZ);
        tessellator.addVertex(x0 + offsetX, top, z0 + offsetZ);
    }

    private static void addRingWall(Tessellator tessellator, double centerX, double centerZ, double innerX0,
        double innerZ0, double innerX1, double innerZ1, double outerX0, double outerZ0, double outerX1, double outerZ1,
        double bottom, double top) {
        tessellator.addVertex(centerX + innerX0, bottom, centerZ + innerZ0);
        tessellator.addVertex(centerX + innerX1, bottom, centerZ + innerZ1);
        tessellator.addVertex(centerX + outerX1, top, centerZ + outerZ1);
        tessellator.addVertex(centerX + outerX0, top, centerZ + outerZ0);
    }

    private void renderCloudProxies(WorldClient world, double viewX, double viewY, double viewZ) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_DEPTH_TEST);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setTranslation(-viewX, -viewY, -viewZ);
        tessellator.setBrightness(15728880);
        for (SyncedStorm storm : ClientWeatherState.field()
            .storms()) {
            double dx = storm.x - viewX;
            double dz = storm.z - viewZ;
            double distanceSq = dx * dx + dz * dz;
            double visible = 700.0D + storm.radius;
            if (distanceSq > visible * visible) continue;
            List<CloudProxyGeometry.Box> boxes = CloudProxyGeometry.boxesFor(storm, Config.cloudBaseY - 72.0D);
            float distanceFade = (float) Math.max(0.30D, 1.0D - Math.sqrt(distanceSq) / visible);
            for (CloudProxyGeometry.Box box : boxes) {
                addBoxFaces(tessellator, storm, box, box.alpha * distanceFade);
            }
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();

        // Bright edges make the crude boxes readable through alpha and against the sky.
        tessellator.startDrawing(GL11.GL_LINES);
        tessellator.setTranslation(-viewX, -viewY, -viewZ);
        for (SyncedStorm storm : ClientWeatherState.field()
            .storms()) {
            double dx = storm.x - viewX;
            double dz = storm.z - viewZ;
            double visible = 700.0D + storm.radius;
            if (dx * dx + dz * dz > visible * visible) continue;
            for (CloudProxyGeometry.Box box : CloudProxyGeometry.boxesFor(storm, Config.cloudBaseY - 72.0D)) {
                addBoxEdges(tessellator, box, Math.min(0.55F, box.alpha * 2.4F));
            }
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static void addBoxFaces(Tessellator tessellator, SyncedStorm storm, CloudProxyGeometry.Box box,
        float alpha) {
        double x0 = box.x - box.sizeX * 0.5D;
        double x1 = box.x + box.sizeX * 0.5D;
        double z0 = box.z - box.sizeZ * 0.5D;
        double z1 = box.z + box.sizeZ * 0.5D;
        double y0 = box.y;
        double y1 = box.y + box.sizeY;
        float red = 0.22F;
        float green = 0.25F;
        float blue = 0.32F;
        if (box.part == CloudProxyGeometry.Part.ANVIL) {
            red = 0.36F;
            green = 0.39F;
            blue = 0.46F;
        } else if (box.part == CloudProxyGeometry.Part.TOWER) {
            red = 0.27F;
            green = 0.30F;
            blue = 0.38F;
        } else if (box.part == CloudProxyGeometry.Part.MESOCYCLONE) {
            // Mesocyclone core reads as a darker tower column.
            red = 0.20F;
            green = 0.22F;
            blue = 0.30F;
        } else if (box.part == CloudProxyGeometry.Part.WALL_CLOUD) {
            // Wall cloud: dark blue-gray scud beneath the base.
            red = 0.16F;
            green = 0.19F;
            blue = 0.26F;
        } else if (box.part == CloudProxyGeometry.Part.HOOK) {
            // Hook echo: precipitation gray appendage.
            red = 0.34F;
            green = 0.36F;
            blue = 0.40F;
        } else if (box.part == CloudProxyGeometry.Part.RFD_NOTCH) {
            // Rear-flank downdraft notch: charcoal.
            red = 0.10F;
            green = 0.11F;
            blue = 0.14F;
        } else if (box.part == CloudProxyGeometry.Part.OVERSHOOT) {
            // Overshooting top: pale, sunlit dome above the anvil.
            red = 0.62F;
            green = 0.66F;
            blue = 0.74F;
        }
        if (storm.precipitationType == PrecipitationType.SNOW) {
            red += 0.20F;
            green += 0.20F;
            blue += 0.16F;
        }
        if (storm.hail > 0.20F) blue += 0.08F;
        tessellator.setColorRGBA_F(red, green, blue, alpha);
        // bottom and top
        tessellator.addVertex(x0, y0, z0);
        tessellator.addVertex(x1, y0, z0);
        tessellator.addVertex(x1, y0, z1);
        tessellator.addVertex(x0, y0, z1);
        tessellator.addVertex(x0, y1, z0);
        tessellator.addVertex(x0, y1, z1);
        tessellator.addVertex(x1, y1, z1);
        tessellator.addVertex(x1, y1, z0);
        // four sides
        tessellator.addVertex(x0, y0, z0);
        tessellator.addVertex(x0, y1, z0);
        tessellator.addVertex(x1, y1, z0);
        tessellator.addVertex(x1, y0, z0);
        tessellator.addVertex(x1, y0, z0);
        tessellator.addVertex(x1, y1, z0);
        tessellator.addVertex(x1, y1, z1);
        tessellator.addVertex(x1, y0, z1);
        tessellator.addVertex(x1, y0, z1);
        tessellator.addVertex(x1, y1, z1);
        tessellator.addVertex(x0, y1, z1);
        tessellator.addVertex(x0, y0, z1);
        tessellator.addVertex(x0, y0, z1);
        tessellator.addVertex(x0, y1, z1);
        tessellator.addVertex(x0, y1, z0);
        tessellator.addVertex(x0, y0, z0);
    }

    private void renderTornadoes(WorldClient world, double viewX, double viewY, double viewZ) {
        List<SyncedTornado> tornadoes = ClientTornadoState.tornados();
        if (tornadoes == null || tornadoes.isEmpty()) return;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        GL11.glEnable(GL11.GL_DEPTH_TEST);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setTranslation(-viewX, -viewY, -viewZ);
        tessellator.setBrightness(15728880);
        for (SyncedTornado tornado : tornadoes) {
            if (tornado == null) continue;
            double dx = tornado.x - viewX;
            double dz = tornado.z - viewZ;
            double distanceSq = dx * dx + dz * dz;
            double visible = 700.0D + tornado.radiusMeters;
            if (distanceSq > visible * visible) continue;
            int ground = world.getHeightValue((int) Math.floor(tornado.x), (int) Math.floor(tornado.z));
            List<CloudProxyGeometry.Box> boxes = tornadoBoxesFor(
                tornado,
                ground,
                Config.cloudBaseY,
                Config.stormFidelityEnabled,
                Config.stormFidelityTornadoFunnelSegments,
                Config.stormFidelityVortexTiltGain,
                Config.stormFidelityDebrisCloudGain);
            if (boxes.isEmpty()) continue;
            float distanceFade = (float) Math.max(0.30D, 1.0D - Math.sqrt(distanceSq) / visible);
            for (CloudProxyGeometry.Box box : boxes) {
                addTornadoBoxFaces(tessellator, box, box.alpha * distanceFade, tornado.stage);
            }
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    /**
     * Selects legacy placeholder funnel boxes or opt-in M6.3c tilted multi-segment/debris funnel boxes. Kept as a
     * pure static selector so the production renderer path can be tested without OpenGL.
     */
    public static List<CloudProxyGeometry.Box> tornadoBoxesFor(SyncedTornado tornado, double groundY, double cloudBaseY,
        boolean fidelityEnabled, int segments, double tiltGain, double debrisGain) {
        if (fidelityEnabled) {
            return TornadoProxyGeometry.boxesForFidelity(tornado, groundY, cloudBaseY, segments, tiltGain, debrisGain);
        }
        return TornadoProxyGeometry.boxesFor(tornado, groundY, cloudBaseY);
    }

    private static void addTornadoBoxFaces(Tessellator tessellator, CloudProxyGeometry.Box box, float alpha,
        TornadoStage stage) {
        double x0 = box.x - box.sizeX * 0.5D;
        double x1 = box.x + box.sizeX * 0.5D;
        double z0 = box.z - box.sizeZ * 0.5D;
        double z1 = box.z + box.sizeZ * 0.5D;
        double y0 = box.y;
        double y1 = box.y + box.sizeY;
        float red = 0.16F;
        float green = 0.17F;
        float blue = 0.20F;
        switch (box.part) {
            case FUNNEL_TOP:
                red = 0.20F;
                green = 0.21F;
                blue = 0.24F;
                break;
            case FUNNEL_MID:
                red = 0.16F;
                green = 0.17F;
                blue = 0.20F;
                break;
            case FUNNEL_BASE:
                red = 0.12F;
                green = 0.13F;
                blue = 0.16F;
                break;
            case GROUND_SWIRL:
                red = 0.36F;
                green = 0.32F;
                blue = 0.27F;
                break;
            case DEBRIS_CLOUD:
                red = 0.32F;
                green = 0.28F;
                blue = 0.24F;
                break;
            default:
                break;
        }
        if (stage == TornadoStage.ROPE_OUT) alpha *= 0.75F;
        tessellator.setColorRGBA_F(red, green, blue, alpha);
        // bottom and top
        tessellator.addVertex(x0, y0, z0);
        tessellator.addVertex(x1, y0, z0);
        tessellator.addVertex(x1, y0, z1);
        tessellator.addVertex(x0, y0, z1);
        tessellator.addVertex(x0, y1, z0);
        tessellator.addVertex(x0, y1, z1);
        tessellator.addVertex(x1, y1, z1);
        tessellator.addVertex(x1, y1, z0);
        // four sides
        tessellator.addVertex(x0, y0, z0);
        tessellator.addVertex(x0, y1, z0);
        tessellator.addVertex(x1, y1, z0);
        tessellator.addVertex(x1, y0, z0);
        tessellator.addVertex(x1, y0, z0);
        tessellator.addVertex(x1, y1, z0);
        tessellator.addVertex(x1, y1, z1);
        tessellator.addVertex(x1, y0, z1);
        tessellator.addVertex(x1, y0, z1);
        tessellator.addVertex(x1, y1, z1);
        tessellator.addVertex(x0, y1, z1);
        tessellator.addVertex(x0, y0, z1);
        tessellator.addVertex(x0, y0, z1);
        tessellator.addVertex(x0, y1, z1);
        tessellator.addVertex(x0, y1, z0);
        tessellator.addVertex(x0, y0, z0);
    }

    private static void addBoxEdges(Tessellator tessellator, CloudProxyGeometry.Box box, float alpha) {
        double x0 = box.x - box.sizeX * 0.5D;
        double x1 = box.x + box.sizeX * 0.5D;
        double z0 = box.z - box.sizeZ * 0.5D;
        double z1 = box.z + box.sizeZ * 0.5D;
        double y0 = box.y;
        double y1 = box.y + box.sizeY;
        tessellator.setColorRGBA_F(0.55F, 0.62F, 0.72F, alpha);
        addLine(tessellator, x0, y0, z0, x1, y0, z0);
        addLine(tessellator, x1, y0, z0, x1, y0, z1);
        addLine(tessellator, x1, y0, z1, x0, y0, z1);
        addLine(tessellator, x0, y0, z1, x0, y0, z0);
        addLine(tessellator, x0, y1, z0, x1, y1, z0);
        addLine(tessellator, x1, y1, z0, x1, y1, z1);
        addLine(tessellator, x1, y1, z1, x0, y1, z1);
        addLine(tessellator, x0, y1, z1, x0, y1, z0);
        addLine(tessellator, x0, y0, z0, x0, y1, z0);
        addLine(tessellator, x1, y0, z0, x1, y1, z0);
        addLine(tessellator, x1, y0, z1, x1, y1, z1);
        addLine(tessellator, x0, y0, z1, x0, y1, z1);
    }

    private static void addLine(Tessellator tessellator, double x0, double y0, double z0, double x1, double y1,
        double z1) {
        tessellator.addVertex(x0, y0, z0);
        tessellator.addVertex(x1, y1, z1);
    }

    private void renderShafts(WorldClient world, double viewX, double viewY, double viewZ) {
        // Local rain/snow owns the view. Suppress remote shafts as soon as the player is inside any precipitation;
        // otherwise mixed rain/snow storms produce white curtain artifacts over the local rain pass.
        if (ClientWeatherState.intensityAt(world, viewX, viewZ) > 0.05F) return;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setTranslation(-viewX, -viewY, -viewZ);
        for (SyncedStorm storm : ClientWeatherState.field()
            .storms()) {
            if (storm.intensity <= 0.10F) continue;
            double dx = storm.x - viewX;
            double dz = storm.z - viewZ;
            if (dx * dx + dz * dz > 700.0D * 700.0D) continue;
            double visible = 700.0D;
            for (PrecipitationShaftGeometry.Shaft shaft : PrecipitationShaftGeometry.shaftsFor(storm)) {
                double sdx = shaft.x - viewX;
                double sdz = shaft.z - viewZ;
                double distanceSq = sdx * sdx + sdz * sdz;
                if (distanceSq > visible * visible) continue;
                int ground = world.getHeightValue((int) Math.floor(shaft.x), (int) Math.floor(shaft.z));
                double base = PrecipitationShaftGeometry.cloudBaseY(ground);
                if (base <= ground + 4.0D) continue;
                float distanceFade = (float) Math.max(0.20D, 1.0D - Math.sqrt(distanceSq) / visible);
                float alpha = Math.min(0.20F, (0.04F + storm.intensity * 0.16F) * distanceFade);
                if (storm.hail > 0.20F) {
                    tessellator.setColorRGBA_F(0.62F, 0.76F, 0.90F, alpha);
                } else if (storm.precipitationType == PrecipitationType.SNOW) {
                    tessellator.setColorRGBA_F(0.72F, 0.80F, 0.90F, alpha);
                } else {
                    tessellator.setColorRGBA_F(0.30F, 0.40F, 0.55F, alpha);
                }
                addShaft(tessellator, shaft.x, shaft.z, shaft.width, ground + 1.0D, base);
            }
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static void addShaft(Tessellator tessellator, double x, double z, double width, double bottom, double top) {
        double half = width * 0.5D;
        tessellator.addVertex(x - half, bottom, z - half);
        tessellator.addVertex(x + half, bottom, z - half);
        tessellator.addVertex(x + half, top, z - half);
        tessellator.addVertex(x - half, top, z - half);
        tessellator.addVertex(x + half, bottom, z + half);
        tessellator.addVertex(x - half, bottom, z + half);
        tessellator.addVertex(x - half, top, z + half);
        tessellator.addVertex(x + half, top, z + half);
        tessellator.addVertex(x - half, bottom, z - half);
        tessellator.addVertex(x - half, bottom, z + half);
        tessellator.addVertex(x - half, top, z + half);
        tessellator.addVertex(x - half, top, z - half);
        tessellator.addVertex(x + half, bottom, z + half);
        tessellator.addVertex(x + half, bottom, z - half);
        tessellator.addVertex(x + half, top, z - half);
        tessellator.addVertex(x + half, top, z + half);
    }

    private static boolean hasVanillaBoltNear(WorldClient world, double x, double z) {
        if (world == null || world.weatherEffects == null) return false;
        for (Object candidate : world.weatherEffects) {
            if (!(candidate instanceof net.minecraft.entity.effect.EntityLightningBolt)) continue;
            net.minecraft.entity.Entity bolt = (net.minecraft.entity.Entity) candidate;
            double dx = bolt.posX - x;
            double dz = bolt.posZ - z;
            if (dx * dx + dz * dz <= 4.0D) return true;
        }
        return false;
    }

    private void renderLightning(WorldClient world, double viewX, double viewY, double viewZ) {
        List<SyncedLightning> strikes = ClientWeatherState.lightning();
        float flash = ClientWeatherState.lightningFlash();
        if (strikes.isEmpty() || flash <= 0.01F) return;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        GL11.glLineWidth(2.5F);
        Tessellator tessellator = Tessellator.instance;
        for (SyncedLightning strike : strikes) {
            double dx = strike.x - viewX;
            double dz = strike.z - viewZ;
            if (dx * dx + dz * dz > 700.0D * 700.0D) continue;
            if (strike.isCloudToGround() && hasVanillaBoltNear(world, strike.endX, strike.endZ)) continue;
            double cloudBase = Config.cloudBaseY;
            double ground = world.getHeightValue((int) Math.floor(strike.endX), (int) Math.floor(strike.endZ)) + 1.0D;
            float alpha = Math.min(0.85F, flash * 1.2F);
            tessellator.startDrawing(GL11.GL_LINES);
            tessellator.setTranslation(-viewX, -viewY, -viewZ);
            if (strike.channel.size() >= 2) {
                float red = strike.type == LightningType.CLOUD_TO_GROUND ? 0.92F : 0.90F;
                float green = strike.type == LightningType.CLOUD_TO_GROUND ? 0.96F : 0.94F;
                tessellator.setColorRGBA_F(red, green, 1.0F, alpha);
                addLightningPolyline(tessellator, strike, strike.channel, cloudBase, ground);
                GL11.glLineWidth(1.4F);
                for (LightningBranch branch : strike.branches) {
                    addLightningPolyline(tessellator, strike, branch.points, cloudBase, ground);
                }
            } else {
                tessellator.setColorRGBA_F(0.92F, 0.96F, 1.0F, alpha);
                double previousX = strike.x;
                double previousZ = strike.z;
                for (int segment = 1; segment <= 7; segment++) {
                    double fraction = segment / 7.0D;
                    double y = cloudBase + (ground - cloudBase) * fraction;
                    double wobble = Math.sin(strike.stormId * 0.73D + segment * 1.91D) * (1.0D - fraction) * 5.0D;
                    double nextX = strike.x + wobble;
                    double nextZ = strike.z
                        + Math.cos(strike.stormId * 0.51D + segment * 2.17D) * (1.0D - fraction) * 5.0D;
                    tessellator.addVertex(previousX, y, previousZ);
                    tessellator.addVertex(nextX, y - (ground - cloudBase) / 7.0D, nextZ);
                    previousX = nextX;
                    previousZ = nextZ;
                }
            }
            tessellator.draw();
            GL11.glLineWidth(2.5F);
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static void addLightningPolyline(Tessellator tessellator, SyncedLightning strike,
        List<LightningPoint> points, double cloudBase, double ground) {
        if (points == null || points.size() < 2) return;
        for (int i = 1; i < points.size(); i++) {
            LightningPoint from = points.get(i - 1);
            LightningPoint to = points.get(i);
            tessellator.addVertex(from.x, lightningHeight(strike, from, cloudBase, ground), from.z);
            tessellator.addVertex(to.x, lightningHeight(strike, to, cloudBase, ground), to.z);
        }
    }

    private static double lightningHeight(SyncedLightning strike, LightningPoint point, double cloudBase,
        double ground) {
        if (strike.type == LightningType.CLOUD_TO_GROUND) {
            return cloudBase + (ground - cloudBase) * point.altitude01;
        }
        return cloudBase + 12.0D + point.altitude01 * 90.0D;
    }

    private void renderWindParticles(WorldClient world, double viewX, double viewY, double viewZ) {
        int ground = world.getHeightValue((int) Math.floor(viewX), (int) Math.floor(viewZ));
        if (viewY > ground + 60.0D) return;
        SyncedAtmosphere.Wind wind = ClientWeatherState.nearestWind(viewX, viewZ);
        if (wind == null) return;
        double speed = Math.hypot(wind.windXMps, wind.windZMps);
        if (speed < 3.0D) return;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setTranslation(-viewX, -viewY, -viewZ);
        tessellator.setColorRGBA_F(0.72F, 0.68F, 0.54F, 0.16F);
        double stepX = wind.windXMps / speed;
        double stepZ = wind.windZMps / speed;
        long time = world.getTotalWorldTime();
        for (int i = 0; i < 32; i++) {
            double phase = ((time % 100L) / 100.0D + i * 0.173D) % 1.0D;
            double x = viewX + Math.sin(i * 1.31D) * 9.0D + stepX * (phase - 0.5D) * 8.0D;
            double z = viewZ + Math.cos(i * 1.77D) * 9.0D + stepZ * (phase - 0.5D) * 8.0D;
            double y = viewY + 0.8D + (i % 5) * 0.55D;
            double half = 0.035D;
            tessellator.addVertex(x - stepZ * half, y, z + stepX * half);
            tessellator.addVertex(x + stepZ * half, y, z - stepX * half);
            tessellator.addVertex(x + stepZ * half + stepX * 0.35D, y + 0.04D, z - stepX * half + stepZ * 0.35D);
            tessellator.addVertex(x - stepZ * half + stepX * 0.35D, y + 0.04D, z + stepX * half + stepZ * 0.35D);
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    @SubscribeEvent
    public void onFogDensity(EntityViewRenderEvent.FogDensity event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) return;
        float intensity = ClientWeatherState.intensityAt(mc.theWorld, mc.thePlayer.posX, mc.thePlayer.posZ);
        if (intensity <= 0.05F) return;
        event.density = Math.min(0.18F, 0.02F + intensity * 0.12F);
    }

    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL) return;
        float flash = ClientWeatherState.lightningFlash();
        if (flash <= 0.0F) return;
        Minecraft mc = Minecraft.getMinecraft();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, Math.min(0.55F, flash * 0.55F));
        tessellator.addVertex(0.0D, 0.0D, 0.0D);
        tessellator.addVertex(mc.displayWidth, 0.0D, 0.0D);
        tessellator.addVertex(mc.displayWidth, mc.displayHeight, 0.0D);
        tessellator.addVertex(0.0D, mc.displayHeight, 0.0D);
        tessellator.draw();
        GL11.glPopAttrib();
    }

    private void renderStormOutlines(WorldClient world, double viewX, double viewY, double viewZ) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glLineWidth(2.0F);
        GL11.glColor4f(0.0F, 1.0F, 0.8F, 0.8F);

        Tessellator tessellator = Tessellator.instance;
        int ground = (int) Math.round(Config.cloudBaseY - 8.0D);
        tessellator.setTranslation(-viewX, -viewY, -viewZ);
        for (SyncedStorm storm : ClientWeatherState.field()
            .storms()) {
            List<StormFootprintGeometry.Point> outline = StormFootprintGeometry.outline(storm);
            if (outline.size() < 3) continue;
            tessellator.startDrawing(GL11.GL_LINE_LOOP);
            for (StormFootprintGeometry.Point point : outline) {
                tessellator.addVertex(point.x, ground, point.z);
            }
            tessellator.draw();
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    @SubscribeEvent
    public void onClientDisconnect(
        cpw.mods.fml.common.network.FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        ClientGridState.clearAll();
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        ClientWeatherState.clear();
        ClientTornadoState.clear();
        ClientExposureState.clear();
        ClientGridState.clearAll();
        ClientExposureEffectHandler.clearLocalPlayer();
    }
}
