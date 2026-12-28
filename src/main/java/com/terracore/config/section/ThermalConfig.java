package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Temperatura corporal do jogador, roupas e umidade. */
public final class ThermalConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue heatExchangeMultiplier;
    public final ModConfigSpec.DoubleValue clothingInsulationMultiplier;
    public final ModConfigSpec.DoubleValue wetnessMultiplier;
    public final ModConfigSpec.DoubleValue coldDamageMultiplier;
    public final ModConfigSpec.DoubleValue heatDamageMultiplier;
    public final ModConfigSpec.DoubleValue climateSuitConsumptionMultiplier;
    public final ModConfigSpec.IntValue updateIntervalTicks;

    public ThermalConfig(ModConfigSpec.Builder builder) {
        super(builder, "thermal", "Player body temperature, clothing and wetness.", "Enables this module.");
        this.heatExchangeMultiplier = option(builder, "heatExchangeMultiplier", "Scales how fast the body moves toward the ambient temperature. 1.0 = default.")
                .defineInRange("heatExchangeMultiplier", 1.0, 0.0, 5.0);
        this.clothingInsulationMultiplier = option(builder, "clothingInsulationMultiplier", "Scales the insulation given by armor and clothing. 1.0 = default.")
                .defineInRange("clothingInsulationMultiplier", 1.0, 0.0, 5.0);
        this.wetnessMultiplier = option(builder, "wetnessMultiplier", "Scales how much being wet cools the body. 1.0 = default.")
                .defineInRange("wetnessMultiplier", 1.0, 0.0, 5.0);
        this.coldDamageMultiplier = option(builder, "coldDamageMultiplier", "Scales hypothermia damage. 0 disables it. 1.0 = default.")
                .defineInRange("coldDamageMultiplier", 1.0, 0.0, 10.0);
        this.heatDamageMultiplier = option(builder, "heatDamageMultiplier", "Scales heatstroke damage. 0 disables it. 1.0 = default.")
                .defineInRange("heatDamageMultiplier", 1.0, 0.0, 10.0);
        this.climateSuitConsumptionMultiplier = option(builder, "climateSuitConsumptionMultiplier", "Scales the charge used by climatized armor. 0 makes it free. 1.0 = default.")
                .defineInRange("climateSuitConsumptionMultiplier", 1.0, 0.0, 10.0);
        this.updateIntervalTicks = option(builder, "updateIntervalTicks", "Ticks between body temperature updates.")
                .defineInRange("updateIntervalTicks", 20, 1, 200);
        builder.pop();
    }
}
