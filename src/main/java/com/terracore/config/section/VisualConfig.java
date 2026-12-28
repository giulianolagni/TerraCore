package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Efeitos visuais e sonoros do cliente. Não alteram a jogabilidade. */
public final class VisualConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue seasonalTintMultiplier;
    public final ModConfigSpec.DoubleValue particleDensityMultiplier;
    public final ModConfigSpec.DoubleValue cameraShakeMultiplier;
    public final ModConfigSpec.DoubleValue ambientSoundMultiplier;
    public final ModConfigSpec.DoubleValue disasterFogMultiplier;
    public final ModConfigSpec.DoubleValue footprintDurationMultiplier;

    public VisualConfig(ModConfigSpec.Builder builder) {
        super(builder, "visual", "Client-side visual and sound effects. They do not change gameplay.", "Enables these effects.");
        this.seasonalTintMultiplier = option(builder, "seasonalTintMultiplier", "Scales how much seasons change grass and leaf colors. 1.0 = default.")
                .defineInRange("seasonalTintMultiplier", 1.0, 0.0, 2.0);
        this.particleDensityMultiplier = option(builder, "particleDensityMultiplier", "Scales the amount of TerraCore particles. 1.0 = default.")
                .defineInRange("particleDensityMultiplier", 1.0, 0.0, 4.0);
        this.cameraShakeMultiplier = option(builder, "cameraShakeMultiplier", "Scales camera shake from shivering and disasters. 0 disables it. 1.0 = default.")
                .defineInRange("cameraShakeMultiplier", 1.0, 0.0, 2.0);
        this.ambientSoundMultiplier = option(builder, "ambientSoundMultiplier", "Scales the volume of TerraCore ambient sounds. 1.0 = default.")
                .defineInRange("ambientSoundMultiplier", 1.0, 0.0, 2.0);
        this.disasterFogMultiplier = option(builder, "disasterFogMultiplier", "Scales how much disasters reduce visibility. 0 disables their fog. 1.0 = default.")
                .defineInRange("disasterFogMultiplier", 1.0, 0.0, 1.0);
        this.footprintDurationMultiplier = option(builder, "footprintDurationMultiplier", "Scales how long footprints last in snow and mud. 0 disables them. 1.0 = default.")
                .defineInRange("footprintDurationMultiplier", 1.0, 0.0, 4.0);
        builder.pop();
    }
}
