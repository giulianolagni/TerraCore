package com.terraviva.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Crescimento das plantações, fertilidade do solo, irrigação e estufas. */
public final class AgricultureConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue growthRateMultiplier;
    public final ModConfigSpec.DoubleValue outOfSeasonGrowthMultiplier;
    public final ModConfigSpec.DoubleValue yieldMultiplier;
    public final ModConfigSpec.DoubleValue soilDepletionMultiplier;
    public final ModConfigSpec.DoubleValue soilRecoveryMultiplier;
    public final ModConfigSpec.IntValue irrigationRadius;
    public final ModConfigSpec.BooleanValue frostDamageEnabled;
    public final ModConfigSpec.BooleanValue greenhousesEnabled;
    public final ModConfigSpec.IntValue maxGreenhouseVolume;

    public AgricultureConfig(ModConfigSpec.Builder builder) {
        super(builder, "agriculture", "Crop growth, soil fertility and irrigation.", "Enables this module.");
        this.growthRateMultiplier = option(builder, "growthRateMultiplier", "Scales crop growth speed. 1.0 = default.")
                .defineInRange("growthRateMultiplier", 1.0, 0.0, 10.0);
        this.outOfSeasonGrowthMultiplier = option(builder, "outOfSeasonGrowthMultiplier", "Growth factor for crops planted out of season. 0 stops growth.")
                .defineInRange("outOfSeasonGrowthMultiplier", 0.25, 0.0, 1.0);
        this.yieldMultiplier = option(builder, "yieldMultiplier", "Scales the amount harvested. 1.0 = default.")
                .defineInRange("yieldMultiplier", 1.0, 0.0, 10.0);
        this.soilDepletionMultiplier = option(builder, "soilDepletionMultiplier", "Scales how fast crops drain soil nutrients. 1.0 = default.")
                .defineInRange("soilDepletionMultiplier", 1.0, 0.0, 10.0);
        this.soilRecoveryMultiplier = option(builder, "soilRecoveryMultiplier", "Scales how fast soil recovers by resting and by crop rotation. 1.0 = default.")
                .defineInRange("soilRecoveryMultiplier", 1.0, 0.0, 10.0);
        this.irrigationRadius = option(builder, "irrigationRadius", "Distance, in blocks, at which water irrigates the soil.")
                .defineInRange("irrigationRadius", 4, 0, 16);
        this.frostDamageEnabled = option(builder, "frostDamageEnabled", "Whether frost damages exposed crops.")
                .define("frostDamageEnabled", true);
        this.greenhousesEnabled = option(builder, "greenhousesEnabled", "Whether closed rooms with a glass roof let crops grow all year and protect them from frost.")
                .define("greenhousesEnabled", true);
        this.maxGreenhouseVolume = option(builder, "maxGreenhouseVolume", "Largest volume, in blocks, still recognized as a greenhouse.")
                .defineInRange("maxGreenhouseVolume", 4096, 16, 32768);
        builder.pop();
    }
}
