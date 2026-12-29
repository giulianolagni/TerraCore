package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Inspetor do que está na mira. */
public final class LensConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue scale;
    public final ModConfigSpec.DoubleValue positionX;
    public final ModConfigSpec.DoubleValue positionY;
    public final ModConfigSpec.DoubleValue backgroundOpacity;
    public final ModConfigSpec.BooleanValue showTool;
    public final ModConfigSpec.BooleanValue showEntities;
    public final ModConfigSpec.BooleanValue showTelemetry;
    public final ModConfigSpec.BooleanValue disableWithJade;

    public LensConfig(ModConfigSpec.Builder builder) {
        super(builder, "lens", "TerraLens: details about the block or creature you look at.", "Enables TerraLens. Its key also changes this option.");
        this.scale = option(builder, "scale", "Size of the panel.")
                .defineInRange("scale", 1.0, 0.5, 3.0);
        this.positionX = option(builder, "positionX", "Horizontal position of the panel: 0 is the left edge of the screen, 0.5 is the center and 1 is the right edge.")
                .defineInRange("positionX", 0.5, 0.0, 1.0);
        this.positionY = option(builder, "positionY", "Vertical position of the panel: 0 is the top of the screen and 1 is the bottom.")
                .defineInRange("positionY", 0.01, 0.0, 1.0);
        this.backgroundOpacity = option(builder, "backgroundOpacity", "Opacity of the panel background.")
                .defineInRange("backgroundOpacity", 0.7, 0.0, 1.0);
        this.showTool = option(builder, "showTool", "Whether to show the right tool for the block and whether yours harvests it.")
                .define("showTool", true);
        this.showEntities = option(builder, "showEntities", "Whether to show the panel for creatures and other entities.")
                .define("showEntities", true);
        this.showTelemetry = option(builder, "showTelemetry", "Whether to ask the server for details, such as growth, fertility, pressure, progress and freshness.")
                .define("showTelemetry", true);
        this.disableWithJade = option(builder, "disableWithJade", "Whether to turn TerraLens off when Jade, WTHIT or The One Probe is installed.")
                .define("disableWithJade", true);
        builder.pop();
    }
}
