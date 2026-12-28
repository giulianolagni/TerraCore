package com.terraviva.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Desastres naturais e seus avisos. */
public final class DisasterConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue frequencyMultiplier;
    public final ModConfigSpec.DoubleValue intensityMultiplier;
    public final ModConfigSpec.IntValue minDaysBetweenDisasters;
    public final ModConfigSpec.IntValue warningTicks;
    public final ModConfigSpec.BooleanValue blockDamageEnabled;

    public DisasterConfig(ModConfigSpec.Builder builder) {
        super(builder, "disaster", "Natural disasters and their warnings.", "Enables this module.");
        this.frequencyMultiplier = option(builder, "frequencyMultiplier", "Scales how often disasters happen. 1.0 = default.")
                .defineInRange("frequencyMultiplier", 1.0, 0.0, 10.0);
        this.intensityMultiplier = option(builder, "intensityMultiplier", "Scales how strong disasters are. 1.0 = default.")
                .defineInRange("intensityMultiplier", 1.0, 0.0, 5.0);
        this.minDaysBetweenDisasters = option(builder, "minDaysBetweenDisasters", "Minecraft days that must pass between two disasters.")
                .defineInRange("minDaysBetweenDisasters", 10, 0, 1000);
        this.warningTicks = option(builder, "warningTicks", "How long before a disaster its warning signs appear.")
                .defineInRange("warningTicks", 1200, 0, 24000);
        this.blockDamageEnabled = option(builder, "blockDamageEnabled", "Whether disasters can destroy or change blocks.")
                .define("blockDamageEnabled", true);
        builder.pop();
    }
}
