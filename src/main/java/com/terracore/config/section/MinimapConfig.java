package com.terracore.config.section;

import com.terracore.client.HudAnchor;
import com.terracore.client.HudChatBehavior;
import com.terracore.client.MinimapShape;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Minimapa no canto da tela. */
public final class MinimapConfig extends ConfigSection {
    public static final double MIN_ZOOM = 0.25;
    public static final double MAX_ZOOM = 8;

    public final ModConfigSpec.EnumValue<MinimapShape> shape;
    public final ModConfigSpec.EnumValue<HudAnchor> anchor;
    public final ModConfigSpec.IntValue offsetX;
    public final ModConfigSpec.IntValue offsetY;
    public final ModConfigSpec.EnumValue<HudChatBehavior> chatBehavior;
    public final ModConfigSpec.IntValue size;
    public final ModConfigSpec.DoubleValue opacity;
    public final ModConfigSpec.DoubleValue zoom;
    public final ModConfigSpec.BooleanValue rotate;
    public final ModConfigSpec.BooleanValue showWind;
    public final ModConfigSpec.BooleanValue showSeason;
    public final ModConfigSpec.BooleanValue showWeather;
    public final ModConfigSpec.BooleanValue showCoordinates;
    public final ModConfigSpec.BooleanValue showBiome;
    public final ModConfigSpec.BooleanValue showPlayers;
    public final ModConfigSpec.BooleanValue showPets;
    public final ModConfigSpec.BooleanValue showHostile;
    public final ModConfigSpec.BooleanValue showPassive;
    public final ModConfigSpec.BooleanValue showSled;
    public final ModConfigSpec.BooleanValue showTent;

    public MinimapConfig(ModConfigSpec.Builder builder) {
        super(builder, "minimap", "Minimap in a corner of the screen.", "Enables the minimap. Its key also changes this option.");
        this.shape = option(builder, "shape", "Shape of the minimap.")
                .defineEnum("shape", MinimapShape.ROUND);
        this.anchor = option(builder, "anchor", "Screen corner where the minimap appears.")
                .defineEnum("anchor", HudAnchor.TOP_RIGHT);
        this.offsetX = option(builder, "offsetX", "Distance from the side edge of the screen, in GUI pixels.")
                .defineInRange("offsetX", 6, 0, 1000);
        this.offsetY = option(builder, "offsetY", "Distance from the top or bottom edge of the screen, in GUI pixels.")
                .defineInRange("offsetY", 6, 0, 1000);
        this.chatBehavior = option(builder, "chatBehavior", "What a minimap in a bottom corner does while the chat is open: HIDE fades it out, RAISE moves it above the chat, or fades it out if it does not fit there, and KEEP leaves it in place.")
                .defineEnum("chatBehavior", HudChatBehavior.HIDE);
        this.size = option(builder, "size", "Diameter of the minimap, in GUI pixels.")
                .defineInRange("size", 80, 48, 240);
        this.opacity = option(builder, "opacity", "Opacity of the minimap.")
                .defineInRange("opacity", 1.0, 0.1, 1.0);
        this.zoom = option(builder, "zoom", "GUI pixels per block. The zoom keys also change this option.")
                .defineInRange("zoom", 1.0, MIN_ZOOM, MAX_ZOOM);
        this.rotate = option(builder, "rotate", "Whether the minimap turns with you. When off, north is always at the top.")
                .define("rotate", false);
        this.showWind = option(builder, "showWind", "Whether an arrow on the frame shows where the wind blows to.")
                .define("showWind", true);
        this.showSeason = option(builder, "showSeason", "Whether to show the season on the frame.")
                .define("showSeason", true);
        this.showWeather = option(builder, "showWeather", "Whether to show the weather on the frame.")
                .define("showWeather", true);
        this.showCoordinates = option(builder, "showCoordinates", "Whether to show your coordinates below the minimap.")
                .define("showCoordinates", true);
        this.showBiome = option(builder, "showBiome", "Whether to show the biome below the minimap.")
                .define("showBiome", true);
        this.showPlayers = option(builder, "showPlayers", "Whether to show other players nearby. Invisible and sneaking players never appear.")
                .define("showPlayers", true);
        this.showPets = option(builder, "showPets", "Whether to show your tamed animals nearby.")
                .define("showPets", true);
        this.showHostile = option(builder, "showHostile", "Whether to show hostile creatures nearby.")
                .define("showHostile", true);
        this.showPassive = option(builder, "showPassive", "Whether to show peaceful creatures nearby.")
                .define("showPassive", true);
        this.showSled = option(builder, "showSled", "Whether to show your parked Cargo Sled.")
                .define("showSled", true);
        this.showTent = option(builder, "showTent", "Whether to show your pitched tent.")
                .define("showTent", true);
        builder.pop();
    }
}
