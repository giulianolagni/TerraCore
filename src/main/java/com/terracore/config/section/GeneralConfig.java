package com.terracore.config.section;

import com.terracore.TerraCore;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Regras do servidor que atravessam os módulos. Não é um módulo, então não tem o toggle {@code enabled}. */
public final class GeneralConfig {
    private static final String TRANSLATION_KEY = TerraCore.MOD_ID + ".configuration.server";

    public final ModConfigSpec.BooleanValue pauseWhenEmpty;
    public final ModConfigSpec.BooleanValue recipeGuideCheatMode;

    public GeneralConfig(ModConfigSpec.Builder builder) {
        builder.comment("Rules for the whole server.").translation(TRANSLATION_KEY).push("server");
        this.pauseWhenEmpty = builder.comment("Whether the seasonal clock, disasters and food spoilage stop while no player is online. The time of day stops with them.")
                .translation(TRANSLATION_KEY + ".pauseWhenEmpty")
                .define("pauseWhenEmpty", true);
        this.recipeGuideCheatMode = builder.comment("Whether creative players and operators can take items straight from the recipe guide's item list.")
                .translation(TRANSLATION_KEY + ".recipeGuideCheatMode")
                .define("recipeGuideCheatMode", false);
        builder.pop();
    }
}
