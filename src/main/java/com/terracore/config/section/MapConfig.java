package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Como o mapa é desenhado neste computador. */
public final class MapConfig extends ConfigSection {
    public final ModConfigSpec.IntValue columnsPerTick;
    public final ModConfigSpec.DoubleValue reliefStrength;
    public final ModConfigSpec.BooleanValue seasonalColors;
    public final ModConfigSpec.BooleanValue caveMode;
    public final ModConfigSpec.BooleanValue requireCompass;

    public MapConfig(ModConfigSpec.Builder builder) {
        super(builder, "map", "World map and terrain capture.", "Enables the world map and the recording of explored terrain. The minimap depends on it.");
        this.columnsPerTick = option(builder, "columnsPerTick", "How many columns of blocks are recorded per tick. Higher values fill the map faster and use more processing.")
                .defineInRange("columnsPerTick", 1024, 64, 16384);
        this.reliefStrength = option(builder, "reliefStrength", "Strength of the shadows that show slopes. 0 turns them off.")
                .defineInRange("reliefStrength", 1.0, 0.0, 2.0);
        this.seasonalColors = option(builder, "seasonalColors", "Whether the vegetation on the map follows the colors of the season.")
                .define("seasonalColors", true);
        this.caveMode = option(builder, "caveMode", "Whether the map changes to a slice of the caves while you are underground.")
                .define("caveMode", true);
        this.requireCompass = option(builder, "requireCompass", "Immersive mode: hides the map while you do not carry a Cartographer's Compass, even if the server does not require it.")
                .define("requireCompass", false);
        builder.pop();
    }
}
