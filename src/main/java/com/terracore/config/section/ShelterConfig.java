package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Detecção de ambientes fechados, isolamento e fontes de calor. */
public final class ShelterConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue insulationMultiplier;
    public final ModConfigSpec.DoubleValue heatSourceMultiplier;
    public final ModConfigSpec.DoubleValue smokeMultiplier;
    public final ModConfigSpec.IntValue maxRoomVolume;
    public final ModConfigSpec.IntValue scanIntervalTicks;
    public final ModConfigSpec.IntValue maxScansPerTick;

    public ShelterConfig(ModConfigSpec.Builder builder) {
        super(builder, "shelter", "Detection of enclosed rooms, insulation and heat sources.", "Enables this module.");
        this.insulationMultiplier = option(builder, "insulationMultiplier", "Scales how well building materials insulate. 1.0 = default.")
                .defineInRange("insulationMultiplier", 1.0, 0.0, 5.0);
        this.heatSourceMultiplier = option(builder, "heatSourceMultiplier", "Scales the heat given off by fires, furnaces and similar blocks. 1.0 = default.")
                .defineInRange("heatSourceMultiplier", 1.0, 0.0, 5.0);
        this.smokeMultiplier = option(builder, "smokeMultiplier", "Scales how fast smoke builds up in rooms without a chimney. 0 disables it. 1.0 = default.")
                .defineInRange("smokeMultiplier", 1.0, 0.0, 5.0);
        this.maxRoomVolume = option(builder, "maxRoomVolume", "Largest volume, in blocks, still recognized as a closed room.")
                .defineInRange("maxRoomVolume", 2048, 16, 32768);
        this.scanIntervalTicks = option(builder, "scanIntervalTicks", "Minimum ticks between two scans for the same player.")
                .defineInRange("scanIntervalTicks", 40, 10, 1200);
        this.maxScansPerTick = option(builder, "maxScansPerTick", "Limit of room scans the server runs in a single tick.")
                .defineInRange("maxScansPerTick", 4, 1, 64);
        builder.pop();
    }
}
