package com.terraviva.config;

import com.terraviva.config.section.ConfigSection;
import com.terraviva.config.section.HudConfig;
import com.terraviva.config.section.VisualConfig;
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

    private final List<ConfigSection> sections;

    private ClientConfig(ModConfigSpec.Builder builder) {
        this.hud = new HudConfig(builder);
        this.visual = new VisualConfig(builder);
        this.sections = List.of(this.hud, this.visual);
    }

    public List<ConfigSection> sections() {
        return this.sections;
    }
}
