package com.mrfuzzihead.fuzziweatherplus.client.weather;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.MovingSound;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

import com.mrfuzzihead.fuzziweatherplus.Config;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedAtmosphere;
import com.mrfuzzihead.fuzziweatherplus.weather.sim.SyncedStorm;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Looping wind/weather ambience. It uses the generated local wind loop, starts only when an active storm is near the
 * player and stops when it leaves. This avoids the short, random rain clips from the first placeholder implementation.
 */
@SideOnly(Side.CLIENT)
public final class ClientWindAudio {

    public static final ClientWindAudio INSTANCE = new ClientWindAudio();
    private static final double STORM_AUDIO_RADIUS = 600.0D;

    private WindLoopSound activeSound;

    private ClientWindAudio() {}

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) {
            stop();
            return;
        }
        if (!Config.enableWindAudio || !hasAudibleStorm(mc.thePlayer)) {
            stop();
            return;
        }
        if (activeSound == null || activeSound.isDonePlaying()) {
            activeSound = new WindLoopSound();
            mc.getSoundHandler()
                .playSound(activeSound);
        }
    }

    private boolean hasAudibleStorm(EntityPlayer player) {
        if (!ClientWeatherState.isActive(player.worldObj)) return false;
        SyncedAtmosphere.Wind wind = ClientWeatherState.nearestWind(player.posX, player.posZ);
        if (wind == null || Math.hypot(wind.windXMps, wind.windZMps) < 4.0D) return false;
        for (SyncedStorm storm : ClientWeatherState.field()
            .storms()) {
            double dx = storm.x - player.posX;
            double dz = storm.z - player.posZ;
            if (dx * dx + dz * dz <= STORM_AUDIO_RADIUS * STORM_AUDIO_RADIUS) return true;
        }
        return false;
    }

    private void stop() {
        if (activeSound != null) activeSound.stopNow();
        activeSound = null;
    }

    /** Continuous low-volume placeholder loop; position and volume follow the player and synced wind. */
    private static final class WindLoopSound extends MovingSound {

        private void stopNow() {
            this.donePlaying = true;
        }

        private WindLoopSound() {
            super(new ResourceLocation("fuzziweatherplus:ambient.wind"));
            this.repeat = true;
            this.volume = 0.0F;
            this.field_147663_c = 0.65F;
            this.field_147666_i = ISound.AttenuationType.NONE;
        }

        @Override
        public void update() {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc == null || mc.thePlayer == null || mc.theWorld == null || !Config.enableWindAudio) {
                this.donePlaying = true;
                return;
            }
            EntityPlayer player = mc.thePlayer;
            SyncedAtmosphere.Wind wind = ClientWeatherState.nearestWind(player.posX, player.posZ);
            double speed = wind == null ? 0.0D : Math.hypot(wind.windXMps, wind.windZMps);
            if (speed < 4.0D || !ClientWeatherState.isActive(player.worldObj)) {
                this.donePlaying = true;
                return;
            }
            this.xPosF = (float) player.posX;
            this.yPosF = (float) player.posY;
            this.zPosF = (float) player.posZ;
            double targetVolume = Math.min(0.12D, 0.03D + speed * 0.006D);
            targetVolume *= ClientExposureState.windAudioFactor();
            this.volume = (float) Math.max(0.004D, targetVolume);
        }
    }
}
