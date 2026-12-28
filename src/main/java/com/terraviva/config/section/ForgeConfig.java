package com.terraviva.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Aquecimento, forja e têmpera de metais. */
public final class ForgeConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue heatingRateMultiplier;
    public final ModConfigSpec.DoubleValue coolingRateMultiplier;
    public final ModConfigSpec.DoubleValue fuelConsumptionMultiplier;
    public final ModConfigSpec.DoubleValue qualityMultiplier;
    public final ModConfigSpec.BooleanValue hotItemBurnsEnabled;

    public ForgeConfig(ModConfigSpec.Builder builder) {
        super(builder, "forge", "Metal heating, forging and tempering.", "Enables this module.");
        this.heatingRateMultiplier = option(builder, "heatingRateMultiplier", "Scales how fast metal heats up. 1.0 = default.")
                .defineInRange("heatingRateMultiplier", 1.0, 0.0, 10.0);
        this.coolingRateMultiplier = option(builder, "coolingRateMultiplier", "Scales how fast metal cools down. 1.0 = default.")
                .defineInRange("coolingRateMultiplier", 1.0, 0.0, 10.0);
        this.fuelConsumptionMultiplier = option(builder, "fuelConsumptionMultiplier", "Scales the fuel used by the forge. 1.0 = default.")
                .defineInRange("fuelConsumptionMultiplier", 1.0, 0.0, 10.0);
        this.qualityMultiplier = option(builder, "qualityMultiplier", "Scales the quality bonus of forged items. 1.0 = default.")
                .defineInRange("qualityMultiplier", 1.0, 0.0, 5.0);
        this.hotItemBurnsEnabled = option(builder, "hotItemBurnsEnabled", "Whether holding hot metal without protection hurts the player.")
                .define("hotItemBurnsEnabled", true);
        builder.pop();
    }
}
