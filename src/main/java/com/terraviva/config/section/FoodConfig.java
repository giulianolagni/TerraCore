package com.terraviva.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Deterioração, conservação e nutrição. */
public final class FoodConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue spoilageRateMultiplier;
    public final ModConfigSpec.DoubleValue preservationMultiplier;
    public final ModConfigSpec.DoubleValue nutritionMultiplier;
    public final ModConfigSpec.BooleanValue spoiledFoodEffectsEnabled;
    public final ModConfigSpec.BooleanValue dietVarietyEnabled;

    public FoodConfig(ModConfigSpec.Builder builder) {
        super(builder, "food", "Spoilage, preservation and nutrition.", "Enables this module.");
        this.spoilageRateMultiplier = option(builder, "spoilageRateMultiplier", "Scales how fast food spoils. 0 disables spoilage. 1.0 = default.")
                .defineInRange("spoilageRateMultiplier", 1.0, 0.0, 10.0);
        this.preservationMultiplier = option(builder, "preservationMultiplier", "Scales the benefit of cold storage, salting, smoking and drying. 1.0 = default.")
                .defineInRange("preservationMultiplier", 1.0, 0.0, 10.0);
        this.nutritionMultiplier = option(builder, "nutritionMultiplier", "Scales the nutrition given by food. 1.0 = default.")
                .defineInRange("nutritionMultiplier", 1.0, 0.0, 5.0);
        this.spoiledFoodEffectsEnabled = option(builder, "spoiledFoodEffectsEnabled", "Whether eating spoiled food causes harmful effects.")
                .define("spoiledFoodEffectsEnabled", true);
        this.dietVarietyEnabled = option(builder, "dietVarietyEnabled", "Whether a varied diet is rewarded and a repetitive one is penalized.")
                .define("dietVarietyEnabled", true);
        builder.pop();
    }
}
