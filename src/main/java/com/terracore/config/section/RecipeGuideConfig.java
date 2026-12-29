package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Guia de receitas ao lado dos inventários. */
public final class RecipeGuideConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue panelWidth;
    public final ModConfigSpec.BooleanValue showBookmarks;
    public final ModConfigSpec.BooleanValue disableWithJei;

    public RecipeGuideConfig(ModConfigSpec.Builder builder) {
        super(builder, "recipes", "TerraRecipes: the item list and recipe guide beside inventories.", "Enables TerraRecipes. Its key also changes this option.");
        this.panelWidth = option(builder, "panelWidth", "Largest share of the screen width that the item list can use. It never covers the inventory.")
                .defineInRange("panelWidth", 0.35, 0.1, 0.5);
        this.showBookmarks = option(builder, "showBookmarks", "Whether to show pinned items on the left side.")
                .define("showBookmarks", true);
        this.disableWithJei = option(builder, "disableWithJei", "Whether to turn TerraRecipes off when JEI, EMI or REI is installed.")
                .define("disableWithJei", true);
        builder.pop();
    }
}
