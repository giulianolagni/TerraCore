package com.terraviva.config.section;

import com.terraviva.season.Season;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Ciclo das estações: calendário, duração do dia e variação sazonal de temperatura. */
public final class SeasonConfig extends ConfigSection {
    public final ModConfigSpec.IntValue daysPerSeason;
    public final ModConfigSpec.EnumValue<Season> startingSeason;
    public final ModConfigSpec.DoubleValue temperatureAmplitudeMultiplier;
    public final ModConfigSpec.DoubleValue dayLengthVariationMultiplier;
    public final ModConfigSpec.IntValue surfaceUpdatesPerTick;
    public final ModConfigSpec.IntValue maxSnowLayers;
    public final ModConfigSpec.BooleanValue giveAlmanacOnFirstJoin;

    public SeasonConfig(ModConfigSpec.Builder builder) {
        super(builder, "season", "Seasonal cycle: calendar, day length and seasonal temperature swing.", "Enables this module.");
        this.daysPerSeason = option(builder, "daysPerSeason", "Length of each season, in Minecraft days.")
                .defineInRange("daysPerSeason", 24, 1, 365);
        this.startingSeason = option(builder, "startingSeason", "Season in which new worlds start.")
                .defineEnum("startingSeason", Season.SPRING);
        this.temperatureAmplitudeMultiplier = option(builder, "temperatureAmplitudeMultiplier", "Scales how much seasons change the temperature. 1.0 = default.")
                .defineInRange("temperatureAmplitudeMultiplier", 1.0, 0.0, 5.0);
        this.dayLengthVariationMultiplier = option(builder, "dayLengthVariationMultiplier", "Scales the difference between summer and winter day length. 1.0 = default.")
                .defineInRange("dayLengthVariationMultiplier", 1.0, 0.0, 3.0);
        this.surfaceUpdatesPerTick = option(builder, "surfaceUpdatesPerTick", "Surface columns checked per tick for freezing, thawing, snow, mud and puddles, shared by the whole server. 0 disables these changes.")
                .defineInRange("surfaceUpdatesPerTick", 64, 0, 1024);
        this.maxSnowLayers = option(builder, "maxSnowLayers", "Snow layers that build up in midwinter. The max_snow_accumulation_height game rule still applies when it is higher, and 0 there disables snow.")
                .defineInRange("maxSnowLayers", 4, 1, 8);
        this.giveAlmanacOnFirstJoin = option(builder, "giveAlmanacOnFirstJoin", "Whether each player receives a Survivor's Almanac the first time they join the world.")
                .define("giveAlmanacOnFirstJoin", true);
        builder.pop();
    }
}
