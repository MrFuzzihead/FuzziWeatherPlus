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

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Development renderer for the localized-weather probe.
 *
 * <p>
 * When a debug blob is active, {@code EntityRenderer.renderRainSnow} is cancelled by the mixin and this renderer
 * draws rain only in columns where the client mirror says precipitation exists. It also draws a boundary ring so
 * the edge of the blob can be found without guessing.
 * </p>
 *
 * <p>
 * This is intentionally crude. It is here to make the probe visible and to exercise the client sync path, not to
 * be the production storm renderer.
 * </p>
 */
@SideOnly(Side.CLIENT)
public final class DebugWeatherRenderer {

    public static final DebugWeatherRenderer INSTANCE = new DebugWeatherRenderer();

    private static final ResourceLocation RAIN_TEXTURE = new ResourceLocation("textures/environment/rain.png");
    private static final int RAIN_RADIUS = 12;
    private static final int RING_SEGMENTS = 96;

    private DebugWeatherRenderer() {}

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        WorldClient world = mc.theWorld;
        if (world == null || mc.thePlayer == null || mc.renderViewEntity == null) return;
        if (!ClientDebugWeather.isActive(world)) return;
        if (ClientWeatherState.isActive(world)) return;

        EntityLivingBase view = mc.renderViewEntity;
        double viewX = view.lastTickPosX + (view.posX - view.lastTickPosX) * event.partialTicks;
        double viewY = view.lastTickPosY + (view.posY - view.lastTickPosY) * event.partialTicks;
        double viewZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * event.partialTicks;

        renderRain(mc, world, viewX, viewY, viewZ);
        renderRings(world, viewX, viewY, viewZ);
    }

    private void renderRain(Minecraft mc, WorldClient world, double viewX, double viewY, double viewZ) {
        int playerX = MathHelper.floor_double(viewX);
        int playerZ = MathHelper.floor_double(viewZ);

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        mc.getTextureManager()
            .bindTexture(RAIN_TEXTURE);

        Tessellator tessellator = Tessellator.instance;
        tessellator.startDrawingQuads();
        tessellator.setTranslation(-viewX, -viewY, -viewZ);
        tessellator.setBrightness(15728880);

        float scroll = (world.getTotalWorldTime() % 40L) / 40.0F;
        float v0 = scroll;
        float v1 = scroll + 1.0F;

        for (int x = playerX - RAIN_RADIUS; x <= playerX + RAIN_RADIUS; x++) {
            for (int z = playerZ - RAIN_RADIUS; z <= playerZ + RAIN_RADIUS; z++) {
                float intensity = ClientDebugWeather.intensityAt(world, x + 0.5D, z + 0.5D);
                if (intensity <= 0.05F) continue;

                int ground = world.getPrecipitationHeight(x, z);
                float top = Math.max(ground + 8.0F, (float) viewY + 4.0F);
                float alpha = Math.min(0.75F, 0.25F + intensity * 0.5F);
                float cx = x + 0.5F;
                float cz = z + 0.5F;

                tessellator.setColorRGBA_F(1.0F, 1.0F, 1.0F, alpha);

                // Two crossed vertical planes per column; cheap, readable from any angle.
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

        tessellator.setTranslation(0.0D, 0.0D, 0.0D);
        tessellator.draw();

        GL11.glDepthMask(true);
        GL11.glPopAttrib();
    }

    private void renderRings(WorldClient world, double viewX, double viewY, double viewZ) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_FOG);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        GL11.glLineWidth(2.0F);
        GL11.glColor4f(0.2F, 0.85F, 1.0F, 0.8F);

        int dimension = world.provider.dimensionId;
        for (ClientDebugWeather.Blob blob : ClientDebugWeather.blobs()) {
            if (blob.dimension != dimension) continue;

            GL11.glBegin(GL11.GL_LINE_LOOP);
            for (int i = 0; i < RING_SEGMENTS; i++) {
                double angle = (Math.PI * 2.0D * i) / RING_SEGMENTS;
                double x = blob.x + Math.cos(angle) * blob.radius;
                double z = blob.z + Math.sin(angle) * blob.radius;
                int ground = world.getPrecipitationHeight(MathHelper.floor_double(x), MathHelper.floor_double(z));
                GL11.glVertex3d(x - viewX, ground + 0.15D - viewY, z - viewZ);
            }
            GL11.glEnd();
        }

        GL11.glLineWidth(1.0F);
        GL11.glDepthMask(true);
        GL11.glPopAttrib();
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        ClientDebugWeather.clear();
    }
}
