package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Rebanho no inverno: estresse do frio e cocho de feno. */
public final class LivestockConfig extends ConfigSection {
    public final ModConfigSpec.BooleanValue coldStressEnabled;
    public final ModConfigSpec.DoubleValue hayConsumptionMultiplier;
    public final ModConfigSpec.IntValue updateIntervalTicks;

    public LivestockConfig(ModConfigSpec.Builder builder) {
        super(builder, "livestock", "Farm animals in winter and the hay trough.", "Enables this module.");
        this.coldStressEnabled = option(builder, "coldStressEnabled",
                "Whether farm animals left outside an enclosed barn in harsh winters stop breeding and giving milk, wool and eggs.")
                .define("coldStressEnabled", true);
        this.hayConsumptionMultiplier = option(builder, "hayConsumptionMultiplier",
                "Scales how much hay animals eat from troughs. 0 = the hay never runs out. 1.0 = one portion per animal per day.")
                .defineInRange("hayConsumptionMultiplier", 1.0, 0.0, 10.0);
        this.updateIntervalTicks = option(builder, "updateIntervalTicks", "Ticks between checks of whether each farm animal is cold.")
                .defineInRange("updateIntervalTicks", 100, 20, 1200);
        builder.pop();
    }
}
