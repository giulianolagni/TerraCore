package com.terraviva.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Populações de animais e vegetação. */
public final class EcologyConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue reproductionMultiplier;
    public final ModConfigSpec.DoubleValue populationCapMultiplier;
    public final ModConfigSpec.DoubleValue predationMultiplier;
    public final ModConfigSpec.DoubleValue vegetationSpreadMultiplier;
    public final ModConfigSpec.BooleanValue migrationEnabled;
    public final ModConfigSpec.IntValue updateIntervalTicks;

    public EcologyConfig(ModConfigSpec.Builder builder) {
        super(builder, "ecology", "Animal populations and vegetation.", "Enables this module.");
        this.reproductionMultiplier = option(builder, "reproductionMultiplier", "Scales how often wild animals reproduce. 1.0 = default.")
                .defineInRange("reproductionMultiplier", 1.0, 0.0, 10.0);
        this.populationCapMultiplier = option(builder, "populationCapMultiplier", "Scales how many animals a region sustains. 1.0 = default.")
                .defineInRange("populationCapMultiplier", 1.0, 0.0, 5.0);
        this.predationMultiplier = option(builder, "predationMultiplier", "Scales how often predators hunt. 1.0 = default.")
                .defineInRange("predationMultiplier", 1.0, 0.0, 5.0);
        this.vegetationSpreadMultiplier = option(builder, "vegetationSpreadMultiplier", "Scales how fast wild vegetation spreads. 1.0 = default.")
                .defineInRange("vegetationSpreadMultiplier", 1.0, 0.0, 10.0);
        this.migrationEnabled = option(builder, "migrationEnabled", "Whether animals migrate with the seasons.")
                .define("migrationEnabled", true);
        this.updateIntervalTicks = option(builder, "updateIntervalTicks", "Ticks between ecology updates for a region.")
                .defineInRange("updateIntervalTicks", 200, 20, 24000);
        builder.pop();
    }
}
