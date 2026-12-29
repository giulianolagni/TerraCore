package com.terracore.config;

import com.terracore.config.section.ConfigSection;
import com.terracore.config.section.HudConfig;
import com.terracore.config.section.LensConfig;
import com.terracore.config.section.RecipeGuideConfig;
import com.terracore.config.section.VisualConfig;
import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Preferências locais do jogador ({@code ModConfig.Type.CLIENT}). Nunca são enviadas ao servidor. */
public final class ClientConfig {
    public static final ClientConfig INSTANCE;
    public static final ModConfigSpec SPEC;

    static {
        var pair = new ModConfigSpec.Builder().configure(ClientConfig::new);
        INSTANCE = pair.getLeft();
        SPEC = pair.getRight();
    }

    public final HudConfig hud;
    public final VisualConfig visual;
    public final LensConfig lens;
    public final RecipeGuideConfig recipes;

    private final List<ConfigSection> sections;

    private ClientConfig(ModConfigSpec.Builder builder) {
        this.hud = new HudConfig(builder);
        this.visual = new VisualConfig(builder);
        this.lens = new LensConfig(builder);
        this.recipes = new RecipeGuideConfig(builder);
        this.sections = List.of(this.hud, this.visual, this.lens, this.recipes);
    }

    public List<ConfigSection> sections() {
        return this.sections;
    }
}
