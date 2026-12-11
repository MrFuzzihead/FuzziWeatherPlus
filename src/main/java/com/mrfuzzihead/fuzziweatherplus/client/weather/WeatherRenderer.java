package com.mrfuzzihead.fuzziweatherplus.client.weather;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.world.WorldEvent;

import org.lwjgl.opengl.GL11;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.PrecipitationType;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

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
        if (!ClientWeatherState.isActive(world)) return;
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

        for (int x = playerX - RAIN_RADIUS; x <= playerX + RAIN_RADIUS; x++) {
            for (int z = playerZ - RAIN_RADIUS; z <= playerZ + RAIN_RADIUS; z++) {
                double sampleX = x + 0.5D;
                double sampleZ = z + 0.5D;
                float intensity = ClientWeatherState.intensityAt(world, sampleX, sampleZ);
                if (intensity <= 0.05F) continue;
                if (ClientWeatherState.typeAt(world, sampleX, sampleZ) != wantedType) continue;

                int ground = world.getPrecipitationHeight(x, z);
                float top = Math.max(ground + 8.0F, (float) viewY + 4.0F);
                float alpha = Math.min(0.75F, 0.25F + intensity * 0.5F);
                float cx = x + 0.5F;
                float cz = z + 0.5F;

                tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, alpha);
                if (wantedType == PrecipitationType.SNOW) {
                    // One camera-facing billboard reads much better than two crossed planes for flakes.
                    tessellator.addVertexWithUV(cx - rightX * 0.45F, ground, cz - rightZ * 0.45F, 0.0D, v0);
                    tessellator.addVertexWithUV(cx + rightX * 0.45F, ground, cz + rightZ * 0.45F, 1.0D, v0);
                    tessellator.addVertexWithUV(cx + rightX * 0.45F, top, cz + rightZ * 0.45F, 1.0D, v1);
                    tessellator.addVertexWithUV(cx - rightX * 0.45F, top, cz - rightZ * 0.45F, 0.0D, v1);
                } else {
                    tessellator.addVertexWithUV(cx - 0.4F, ground, cz, 0.0D, v0);
                    tessellator.addVertexWithUV(cx + 0.4F, ground, cz, 1.0D, v0);
                    tessellator.addVertexWithUV(cx + 0.4F, top, cz, 1.0D, v1);
                    tessellator.addVertexWithUV(cx - 0.4F, top, cz, 0.0D, v1);

                    tessellator.addVertexWithUV(cx, ground, cz - 0.4F, 0.0D, v0);
                    tessellator.addVertexWithUV(cx, ground, cz + 0.4F, 1.0D, v0);
                    tessellator.addVertexWithUV(cx, top, cz + 0.4F, 1.0D, v1);
                    tessellator.addVertexWithUV(cx, top, cz - 0.4F, 0.0D, v1);
                }
            }
        }

        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();
    }

    private void renderStormOutlines(WorldClient world, double viewX, double viewY, double viewZ) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glLineWidth(2.0F);
        GL11.glColor4f(0.0F, 1.0F, 0.8F, 0.8F);

        Tessellator tessellator = Tessellator.instance;
        for (SyncedStorm storm : ClientWeatherState.field()
            .storms()) {
            int ground = world.getHeightValue((int) Math.floor(storm.x), (int) Math.floor(storm.z)) + 1;
            tessellator.startDrawing(GL11.GL_LINE_LOOP);
            tessellator.setTranslation(-viewX, -viewY, -viewZ);
            for (int i = 0; i < 48; i++) {
                double angle = i * Math.PI * 2.0D / 48.0D;
                tessellator.addVertex(
                    storm.x + Math.cos(angle) * storm.radius,
                    ground,
                    storm.z + Math.sin(angle) * storm.radius);
            }
            tessellator.draw();
        }
        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        ClientWeatherState.clear();
    }
}
