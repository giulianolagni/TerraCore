package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Temperatura ambiente, umidade, vento e precipitação. */
public final class ClimateConfig extends ConfigSection {
    public final ModConfigSpec.DoubleValue ambientTemperatureOffset;
    public final ModConfigSpec.DoubleValue altitudeCoolingMultiplier;
    public final ModConfigSpec.DoubleValue humidityMultiplier;
    public final ModConfigSpec.DoubleValue windStrengthMultiplier;
    public final ModConfigSpec.DoubleValue precipitationFrequencyMultiplier;
    public final ModConfigSpec.BooleanValue netherClimateEnabled;
    public final ModConfigSpec.DoubleValue netherTemperature;
    public final ModConfigSpec.BooleanValue endClimateEnabled;
    public final ModConfigSpec.DoubleValue endTemperature;
    public final ModConfigSpec.IntValue updateIntervalTicks;

    public ClimateConfig(ModConfigSpec.Builder builder) {
        super(builder, "climate", "Ambient temperature, humidity, wind and precipitation.", "Enables this module.");
        this.ambientTemperatureOffset = option(builder, "ambientTemperatureOffset", "Degrees Celsius added to the ambient temperature everywhere.")
                .defineInRange("ambientTemperatureOffset", 0.0, -50.0, 50.0);
        this.altitudeCoolingMultiplier = option(builder, "altitudeCoolingMultiplier", "Scales how much temperature drops with altitude. 1.0 = default.")
                .defineInRange("altitudeCoolingMultiplier", 1.0, 0.0, 5.0);
        this.humidityMultiplier = option(builder, "humidityMultiplier", "Scales air humidity. Humid air makes heat feel hotter, spoils food sooner and keeps mud and puddles wet longer; dry air increases thirst. 1.0 = default.")
                .defineInRange("humidityMultiplier", 1.0, 0.0, 5.0);
        this.windStrengthMultiplier = option(builder, "windStrengthMultiplier", "Scales wind strength. 1.0 = default.")
                .defineInRange("windStrengthMultiplier", 1.0, 0.0, 5.0);
        this.precipitationFrequencyMultiplier = option(builder, "precipitationFrequencyMultiplier", "Scales how often it rains or snows and how long it lasts, including monsoons and blizzards. 0 leaves only the monsoons and blizzards started by command. 1.0 = default.")
                .defineInRange("precipitationFrequencyMultiplier", 1.0, 0.0, 5.0);
        this.netherClimateEnabled = option(builder, "netherClimateEnabled", "Whether the Nether has constant extreme heat. If off, it keeps the milder heat of its biomes.")
                .define("netherClimateEnabled", true);
        this.netherTemperature = option(builder, "netherTemperature", "Air temperature everywhere in the Nether, in degrees Celsius. Used while its extreme climate is on.")
                .defineInRange("netherTemperature", 50.0, -100.0, 100.0);
        this.endClimateEnabled = option(builder, "endClimateEnabled", "Whether the End has constant extreme cold. If off, it keeps the mild temperature of its biomes.")
                .define("endClimateEnabled", true);
        this.endTemperature = option(builder, "endTemperature", "Air temperature everywhere in the End, in degrees Celsius. Used while its extreme climate is on.")
                .defineInRange("endTemperature", -25.0, -100.0, 100.0);
        this.updateIntervalTicks = option(builder, "updateIntervalTicks", "Ticks between climate updates. Higher values cost less performance.")
                .defineInRange("updateIntervalTicks", 100, 20, 24000);
        builder.pop();
    }
}
