package com.terraviva.config.section;

import com.terraviva.client.HudAnchor;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Indicadores na tela. */
public final class HudConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue scale;
    public final ModConfigSpec.DoubleValue opacity;
    public final ModConfigSpec.EnumValue<HudAnchor> anchor;
    public final ModConfigSpec.IntValue offsetX;
    public final ModConfigSpec.IntValue offsetY;
    public final ModConfigSpec.BooleanValue showSeason;
    public final ModConfigSpec.BooleanValue showAmbientTemperature;
    public final ModConfigSpec.BooleanValue showBodyStatus;
    public final ModConfigSpec.BooleanValue showNutrition;
    public final ModConfigSpec.BooleanValue showDisasterWarnings;

    public HudConfig(ModConfigSpec.Builder builder) {
        super(builder, "hud", "On-screen indicators.", "Enables the TerraViva HUD.");
        this.scale = option(builder, "scale", "Size of the indicators.")
                .defineInRange("scale", 1.0, 0.5, 3.0);
        this.opacity = option(builder, "opacity", "Opacity of the indicators.")
                .defineInRange("opacity", 1.0, 0.0, 1.0);
        this.anchor = option(builder, "anchor", "Screen corner where the indicators appear.")
                .defineEnum("anchor", HudAnchor.TOP_LEFT);
        this.offsetX = option(builder, "offsetX", "Distance from the side edge of the screen, in GUI pixels.")
                .defineInRange("offsetX", 4, 0, 1000);
        this.offsetY = option(builder, "offsetY", "Distance from the top or bottom edge of the screen, in GUI pixels.")
                .defineInRange("offsetY", 4, 0, 1000);
        this.showSeason = option(builder, "showSeason", "Whether to show the current season and day.")
                .define("showSeason", true);
        this.showAmbientTemperature = option(builder, "showAmbientTemperature", "Whether to show the ambient temperature.")
                .define("showAmbientTemperature", true);
        this.showBodyStatus = option(builder, "showBodyStatus", "Whether to show body temperature, shelter, smoke and thirst.")
                .define("showBodyStatus", true);
        this.showNutrition = option(builder, "showNutrition", "Whether to show the nutrition groups.")
                .define("showNutrition", true);
        this.showDisasterWarnings = option(builder, "showDisasterWarnings", "Whether to show disaster warnings.")
                .define("showDisasterWarnings", true);
        builder.pop();
    }
}
