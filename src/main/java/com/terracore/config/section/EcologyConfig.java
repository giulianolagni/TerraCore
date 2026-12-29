package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Populações de animais selvagens, comportamento da fauna e plantas silvestres. */
public final class EcologyConfig extends ConfigSection {
    /** Maior valor de {@link #predationMultiplier}. */
    public static final double MAX_PREDATION = 5;

    public final ModConfigSpec.BooleanValue huntingPressureEnabled;
    public final ModConfigSpec.DoubleValue populationCapMultiplier;
    public final ModConfigSpec.DoubleValue reproductionMultiplier;
    public final ModConfigSpec.DoubleValue predationMultiplier;
    public final ModConfigSpec.BooleanValue stormShelterEnabled;
    public final ModConfigSpec.DoubleValue vegetationSpreadMultiplier;
    public final ModConfigSpec.DoubleValue wildRegrowthMultiplier;
    public final ModConfigSpec.IntValue wildRegrowthChecksPerTick;
    public final ModConfigSpec.IntValue updateIntervalTicks;

    public EcologyConfig(ModConfigSpec.Builder builder) {
        super(builder, "ecology", "Wild animal populations, animal behavior and wild plants.", "Enables this module.");
        this.huntingPressureEnabled = option(builder, "huntingPressureEnabled",
                "Whether overhunting a region reduces its natural animal spawns until the next spring.")
                .define("huntingPressureEnabled", true);
        this.populationCapMultiplier = option(builder, "populationCapMultiplier",
                "Scales how many wild animals can be hunted in a region before they become scarce. 1.0 = default.")
                .defineInRange("populationCapMultiplier", 1.0, 0.1, 10.0);
        this.reproductionMultiplier = option(builder, "reproductionMultiplier",
                "Scales how fast wild populations recover in spring. 0 = they never recover. 1.0 = default.")
                .defineInRange("reproductionMultiplier", 1.0, 0.0, 10.0);
        this.predationMultiplier = option(builder, "predationMultiplier",
                "Scales how often wolf packs hunt and defend their territory in harsh winters. 0 disables it. 1.0 = default.")
                .defineInRange("predationMultiplier", 1.0, 0.0, MAX_PREDATION);
        this.stormShelterEnabled = option(builder, "stormShelterEnabled",
                "Whether passive animals look for cover during thunderstorms and blizzards.")
                .define("stormShelterEnabled", true);
        this.vegetationSpreadMultiplier = option(builder, "vegetationSpreadMultiplier",
                "Scales how fast wild herbs, berries and mushrooms spread in their season. 0 stops them. 1.0 = default.")
                .defineInRange("vegetationSpreadMultiplier", 1.0, 0.0, 10.0);
        this.wildRegrowthMultiplier = option(builder, "wildRegrowthMultiplier",
                "Scales in how many chunks wild herbs, berries and mushrooms sprout on their own in their season, including chunks generated before the mod was installed. 0 disables it. 1.0 = as many as in new chunks.")
                .defineInRange("wildRegrowthMultiplier", 1.0, 0.0, 50.0);
        this.wildRegrowthChecksPerTick = option(builder, "wildRegrowthChecksPerTick",
                "Chunks checked per tick for new wild plants, shared by the whole server.")
                .defineInRange("wildRegrowthChecksPerTick", 4, 1, 64);
        this.updateIntervalTicks = option(builder, "updateIntervalTicks", "Ticks between recovery updates of the wild populations.")
                .defineInRange("updateIntervalTicks", 200, 20, 24000);
        builder.pop();
    }
}
