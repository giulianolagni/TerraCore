package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Efeitos visuais e sonoros do cliente. Não alteram a jogabilidade. */
public final class VisualConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue seasonalTintMultiplier;
    public final ModConfigSpec.DoubleValue particleDensityMultiplier;
    public final ModConfigSpec.DoubleValue cameraShakeMultiplier;
    public final ModConfigSpec.DoubleValue ambientSoundMultiplier;
    public final ModConfigSpec.BooleanValue ambientSounds;
    public final ModConfigSpec.IntValue seasonalVolume;
    public final ModConfigSpec.IntValue windVolume;
    public final ModConfigSpec.IntValue shelterMuffling;
    public final ModConfigSpec.BooleanValue breathVapor;
    public final ModConfigSpec.BooleanValue fireflies;
    public final ModConfigSpec.DoubleValue temperatureVignetteMultiplier;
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
        this.ambientSounds = option(builder, "ambientSounds", "Plays seasonal wildlife, ice and wind sounds around you.")
                .define("ambientSounds", true);
        this.seasonalVolume = option(builder, "seasonalVolume", "Volume of cicadas, crickets, birds and cracking ice, in percent.")
                .defineInRange("seasonalVolume", 100, 0, 100);
        this.windVolume = option(builder, "windVolume", "Volume of the howling wind in gales, blizzards and monsoons, in percent.")
                .defineInRange("windVolume", 100, 0, 100);
        this.shelterMuffling = option(builder, "shelterMuffling", "How much closed rooms and caves muffle outdoor sounds, in percent. 0 disables it.")
                .defineInRange("shelterMuffling", 100, 0, 100);
        this.breathVapor = option(builder, "breathVapor", "Shows the breath of players and animals in air colder than 2 °C.")
                .define("breathVapor", true);
        this.fireflies = option(builder, "fireflies", "Shows fireflies on warm summer nights in forests and swamps.")
                .define("fireflies", true);
        this.temperatureVignetteMultiplier = option(builder, "temperatureVignetteMultiplier", "Scales the frost or heat at the screen edges when your body gets too cold or too hot. 0 disables it. 1.0 = default.")
                .defineInRange("temperatureVignetteMultiplier", 1.0, 0.0, 2.0);
        this.disasterFogMultiplier = option(builder, "disasterFogMultiplier", "Scales how much disasters reduce visibility. 0 disables their fog. 1.0 = default.")
                .defineInRange("disasterFogMultiplier", 1.0, 0.0, 1.0);
        this.footprintDurationMultiplier = option(builder, "footprintDurationMultiplier", "Scales how long footprints last in snow and mud. 0 disables them. 1.0 = default.")
                .defineInRange("footprintDurationMultiplier", 1.0, 0.0, 4.0);
        builder.pop();
    }
}
