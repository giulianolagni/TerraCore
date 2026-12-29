package com.terracore.config;

import com.terracore.config.section.ConfigSection;
import com.terracore.config.section.HudConfig;
import com.terracore.config.section.LensConfig;
import com.terracore.config.section.MapConfig;
import com.terracore.config.section.MinimapConfig;
import com.terracore.config.section.RecipeGuideConfig;
import com.terracore.config.section.VisualConfig;
import com.terracore.config.section.WaypointConfig;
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
    public final MapConfig map;
    public final MinimapConfig minimap;
    public final WaypointConfig waypoints;

    private final List<ConfigSection> sections;

    private ClientConfig(ModConfigSpec.Builder builder) {
        this.hud = new HudConfig(builder);
        this.visual = new VisualConfig(builder);
        this.lens = new LensConfig(builder);
        this.recipes = new RecipeGuideConfig(builder);
        this.map = new MapConfig(builder);
        this.minimap = new MinimapConfig(builder);
        this.waypoints = new WaypointConfig(builder);
        this.sections = List.of(this.hud, this.visual, this.lens, this.recipes, this.map, this.minimap, this.waypoints);
    }

    public List<ConfigSection> sections() {
        return this.sections;
    }
}
