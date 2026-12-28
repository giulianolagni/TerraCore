package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Deterioração, conservação e nutrição. */
public final class FoodConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue spoilageRateMultiplier;
    public final ModConfigSpec.DoubleValue preservationMultiplier;
    public final ModConfigSpec.IntValue cellarMinDepth;
    public final ModConfigSpec.DoubleValue nutritionMultiplier;
    public final ModConfigSpec.DoubleValue mealEffectDurationMultiplier;
    public final ModConfigSpec.DoubleValue fermentationSpeedMultiplier;
    public final ModConfigSpec.BooleanValue spoiledFoodEffectsEnabled;
    public final ModConfigSpec.BooleanValue dietVarietyEnabled;

    public FoodConfig(ModConfigSpec.Builder builder) {
        super(builder, "food", "Spoilage, preservation and nutrition.", "Enables this module.");
        this.spoilageRateMultiplier = option(builder, "spoilageRateMultiplier", "Scales how fast food spoils. 0 disables spoilage. 1.0 = default.")
                .defineInRange("spoilageRateMultiplier", 1.0, 0.0, 10.0);
        this.preservationMultiplier = option(builder, "preservationMultiplier", "Scales the benefit of cold storage, salting, smoking and cellars. 1.0 = default.")
                .defineInRange("preservationMultiplier", 1.0, 0.0, 10.0);
        this.cellarMinDepth = option(builder, "cellarMinDepth", "Blocks below the surrounding ground at which dark storage counts as a cellar.")
                .defineInRange("cellarMinDepth", 6, 1, 256);
        this.nutritionMultiplier = option(builder, "nutritionMultiplier", "Scales how much food fills the nutrition groups. Hunger is not affected. 1.0 = default.")
                .defineInRange("nutritionMultiplier", 1.0, 0.0, 5.0);
        this.mealEffectDurationMultiplier = option(builder, "mealEffectDurationMultiplier", "Scales how long hot meals keep players warm and iced drinks keep them cool. 0 disables both. 1.0 = default.")
                .defineInRange("mealEffectDurationMultiplier", 1.0, 0.0, 10.0);
        this.fermentationSpeedMultiplier = option(builder, "fermentationSpeedMultiplier", "Scales how fast the fermentation barrel works. 1.0 = one to three days per batch.")
                .defineInRange("fermentationSpeedMultiplier", 1.0, 0.1, 100.0);
        this.spoiledFoodEffectsEnabled = option(builder, "spoiledFoodEffectsEnabled", "Whether eating spoiled food causes harmful effects.")
                .define("spoiledFoodEffectsEnabled", true);
        this.dietVarietyEnabled = option(builder, "dietVarietyEnabled", "Whether a varied diet grants bonuses. A repetitive diet is never penalized.")
                .define("dietVarietyEnabled", true);
        builder.pop();
    }
}
