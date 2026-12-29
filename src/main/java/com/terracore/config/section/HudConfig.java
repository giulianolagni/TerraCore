package com.terracore.config.section;

import com.terracore.client.HudAnchor;
import com.terracore.client.HudChatBehavior;
import com.terracore.client.HydrationStyle;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Indicadores na tela. */
public final class HudConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue scale;
    public final ModConfigSpec.DoubleValue opacity;
    public final ModConfigSpec.EnumValue<HudAnchor> anchor;
    public final ModConfigSpec.IntValue offsetX;
    public final ModConfigSpec.IntValue offsetY;
    public final ModConfigSpec.EnumValue<HudChatBehavior> chatBehavior;
    public final ModConfigSpec.BooleanValue showBackground;
    public final ModConfigSpec.BooleanValue showSeason;
    public final ModConfigSpec.BooleanValue showAmbientTemperature;
    public final ModConfigSpec.BooleanValue showBodyStatus;
    public final ModConfigSpec.EnumValue<HydrationStyle> hydrationStyle;
    public final ModConfigSpec.BooleanValue showInjuries;
    public final ModConfigSpec.BooleanValue showNutrition;
    public final ModConfigSpec.BooleanValue showDisasterWarnings;

    public HudConfig(ModConfigSpec.Builder builder) {
        super(builder, "hud", "On-screen indicators.", "Enables the TerraCore HUD.");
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
        this.chatBehavior = option(builder, "chatBehavior", "What the indicators in a bottom corner do while the chat is open: HIDE fades them out, RAISE moves them above the chat, or fades them out if they do not fit there, and KEEP leaves them in place.")
                .defineEnum("chatBehavior", HudChatBehavior.HIDE);
        this.showBackground = option(builder, "showBackground", "Whether to draw a translucent background behind the indicators.")
                .define("showBackground", true);
        this.showSeason = option(builder, "showSeason", "Whether to show the current season and day.")
                .define("showSeason", true);
        this.showAmbientTemperature = option(builder, "showAmbientTemperature", "Whether to show the ambient temperature.")
                .define("showAmbientTemperature", true);
        this.showBodyStatus = option(builder, "showBodyStatus", "Whether to show body temperature, shelter, smoke and thirst.")
                .define("showBodyStatus", true);
        this.hydrationStyle = option(builder, "hydrationStyle", "How thirst is shown: PANEL is one droplet next to the other indicators, BAR is ten droplets above the hunger bar.")
                .defineEnum("hydrationStyle", HydrationStyle.PANEL);
        this.showInjuries = option(builder, "showInjuries", "Whether to show fractures, bleeding and colds.")
                .define("showInjuries", true);
        this.showNutrition = option(builder, "showNutrition", "Whether to show the nutrition groups.")
                .define("showNutrition", false);
        this.showDisasterWarnings = option(builder, "showDisasterWarnings", "Whether to show disaster warnings.")
                .define("showDisasterWarnings", true);
        builder.pop();
    }
}
