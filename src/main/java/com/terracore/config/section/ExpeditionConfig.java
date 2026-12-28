package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Viagens de inverno: saco de dormir e trenó de carga. */
public final class ExpeditionConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue sledSpeedMultiplier;

    public ExpeditionConfig(ModConfigSpec.Builder builder) {
        super(builder, "expedition", "Winter travel: sleeping bag and cargo sled.",
                "Enables this module. When off, sleeping bags cannot be used and sleds only move when towed by hand.");
        this.sledSpeedMultiplier = option(builder, "sledSpeedMultiplier", "Scales the speed of cargo sleds when pushed, pulled by animals or sliding downhill. 1.0 = default.")
                .defineInRange("sledSpeedMultiplier", 1.0, 0.1, 3.0);
        builder.pop();
    }
}
