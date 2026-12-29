package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Aldeões durante os desastres, trocas da estação e a praça aquecida. */
public final class VillageConfig extends ConfigSection {
    public final ModConfigSpec.BooleanValue disasterShelterEnabled;
    public final ModConfigSpec.BooleanValue seasonalTradesEnabled;
    public final ModConfigSpec.DoubleValue winterGuardianDiscount;

    public VillageConfig(ModConfigSpec.Builder builder) {
        super(builder, "village", "Villagers during extreme weather, seasonal trades and heated villages.", "Enables this module.");
        this.disasterShelterEnabled = option(builder, "disasterShelterEnabled",
                "Whether villagers take shelter during blizzards, gales and the daytime of heat waves.")
                .define("disasterShelterEnabled", true);
        this.seasonalTradesEnabled = option(builder, "seasonalTradesEnabled",
                "Whether farmers buy preserved food in winter and sell rare plants in spring, in addition to their usual trades.")
                .define("seasonalTradesEnabled", true);
        this.winterGuardianDiscount = option(builder, "winterGuardianDiscount",
                "Discount given in winter by villagers kept warm by a radiator that also heats the village bell. 0 disables it. 0.2 = one fifth off.")
                .defineInRange("winterGuardianDiscount", 0.2, 0.0, 0.9);
        builder.pop();
    }
}
