package com.mrfuzzihead.fuzziweatherplus.mixins;

import javax.annotation.Nonnull;

import com.gtnewhorizon.gtnhmixins.builders.IMixins;
import com.gtnewhorizon.gtnhmixins.builders.MixinBuilder;

/**
 * Declares the early mixins. The weather-truth/context mixins are always applied; they no-op when no local
 * weather is active and otherwise delegate to the local field.
 */
public enum Mixins implements IMixins {

    WEATHER_TRUTH(new MixinBuilder().setPhase(Phase.EARLY)
        .addCommonMixins(
            "WorldMixin",
            "WorldServerMixin",
            "BlockCauldronMixin",
            "WorldInfoMixin",
            "WorldProviderMixin",
            "CommandWeatherMixin",
            "EntityLightningBoltMixin")
        .addClientMixins("EntityRendererMixin", "NetHandlerPlayClientMixin"));

    private final MixinBuilder builder;

    Mixins(MixinBuilder builder) {
        this.builder = builder;
    }

    @Nonnull
    @Override
    public MixinBuilder getBuilder() {
        return builder;
    }
}
