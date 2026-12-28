package com.terraviva.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Fogueira reforçada, forno de tijolo, roda d'água, caldeira, tubos e radiadores. */
public final class EngineeringConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue fuelConsumptionMultiplier;
    public final ModConfigSpec.DoubleValue heatRetentionMultiplier;
    public final ModConfigSpec.DoubleValue boilerOutputMultiplier;
    public final ModConfigSpec.DoubleValue pipeHeatLossMultiplier;
    public final ModConfigSpec.IntValue maxNetworkSize;
    public final ModConfigSpec.IntValue maxRadiatorRadius;
    public final ModConfigSpec.DoubleValue radiatorTargetCelsius;
    public final ModConfigSpec.BooleanValue waterWheelFreezes;

    public EngineeringConfig(ModConfigSpec.Builder builder) {
        super(builder, "engineering", "Heating machines: reinforced campfire, brick oven, water wheel, steam boiler, heat pipes and radiators.",
                "Enables this module.");
        this.fuelConsumptionMultiplier = option(builder, "fuelConsumptionMultiplier", "Scales the fuel used by the reinforced campfire, the brick oven and the steam boiler. 1.0 = default.")
                .defineInRange("fuelConsumptionMultiplier", 1.0, 0.0, 10.0);
        this.heatRetentionMultiplier = option(builder, "heatRetentionMultiplier", "Scales how long the brick oven stays warm after the fire goes out. 1.0 = default.")
                .defineInRange("heatRetentionMultiplier", 1.0, 0.1, 10.0);
        this.boilerOutputMultiplier = option(builder, "boilerOutputMultiplier", "Scales the heat produced by the steam boiler. 1.0 = default.")
                .defineInRange("boilerOutputMultiplier", 1.0, 0.1, 10.0);
        this.pipeHeatLossMultiplier = option(builder, "pipeHeatLossMultiplier", "Scales the heat lost along the pipes. 0 disables it. 1.0 = default.")
                .defineInRange("pipeHeatLossMultiplier", 1.0, 0.0, 10.0);
        this.maxNetworkSize = option(builder, "maxNetworkSize", "Largest number of connected blocks in a heat network. A bigger network carries no heat.")
                .defineInRange("maxNetworkSize", 1024, 16, 8192);
        this.maxRadiatorRadius = option(builder, "maxRadiatorRadius", "Radius, in blocks, of the area heated by a radiator on its highest setting.")
                .defineInRange("maxRadiatorRadius", 16, 4, 32);
        this.radiatorTargetCelsius = option(builder, "radiatorTargetCelsius", "Temperature, in degrees Celsius, that radiators keep in their area.")
                .defineInRange("radiatorTargetCelsius", 18.0, 5.0, 30.0);
        this.waterWheelFreezes = option(builder, "waterWheelFreezes", "Whether the water wheel freezes and stops in cold weather.")
                .define("waterWheelFreezes", true);
        builder.pop();
    }
}
