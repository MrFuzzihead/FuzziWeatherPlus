package com.mrfuzzihead.fuzziweatherplus.gametest;

import net.minecraft.client.Minecraft;

import com.mrfuzzihead.fuzziweatherplus.ClientProxy;
import com.mrfuzzihead.fuzziweatherplus.FuzziWeatherPlus;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;

/**
 * Client-side in-game assertions. These run on the first client tick after a short warm-up, when the
 * client is at the main menu. They cover startup and side/proxy wiring; world and renderer tests will
 * be added once a client test world is part of the harness.
 */
public final class ClientGameTests {

    private static final String FAIL = "[FWP-GAMETEST] FAIL ";
    private static final String PASS = "[FWP-GAMETEST] ok   ";

    private ClientGameTests() {}

    /**
     * Runs every client assertion.
     *
     * @return an array of {failures, checks}; the caller adds them to its totals
     */
    public static int[] runAll() {
        final int[] totals = new int[] { 0, 0 };
        GameTestMod.checkCommon("client", (description, condition) -> check(description, condition, totals));
        check("game-test mod is loaded", Loader.isModLoaded(GameTestMod.MOD_ID), totals);
        check(
            "client side is active",
            FMLCommonHandler.instance()
                .getSide() == Side.CLIENT,
            totals);
        check("client proxy is active", FuzziWeatherPlus.proxy instanceof ClientProxy, totals);

        Minecraft mc = Minecraft.getMinecraft();
        check("Minecraft instance is available", mc != null, totals);
        if (mc != null) {
            check("game settings are available", mc.gameSettings != null, totals);
            check("texture manager is available", mc.getTextureManager() != null, totals);
            check("font renderer is available", mc.fontRenderer != null, totals);
            check("entity renderer is available", mc.entityRenderer != null, totals);
            check("world is absent or remote", mc.theWorld == null || mc.theWorld.isRemote, totals);
        }

        return totals;
    }

    private static void check(String description, boolean condition, int[] totals) {
        totals[1]++;
        if (condition) {
            System.out.println(PASS + description);
        } else {
            totals[0]++;
            System.out.println(FAIL + description);
        }
    }
}
