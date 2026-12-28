package com.terracore.config.section;

import com.terracore.disaster.DisasterType;
import java.util.EnumMap;
import java.util.Map;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Eventos extremos de cada estação, seus avisos e os equipamentos de clima. */
public final class DisasterConfig extends ConfigSection {
    private static final int MAX_DURATION = 240000;

    public final ModConfigSpec.DoubleValue frequencyMultiplier;
    public final ModConfigSpec.DoubleValue intensityMultiplier;
    public final ModConfigSpec.IntValue minDaysBetweenDisasters;
    public final ModConfigSpec.IntValue warningTicks;
    public final ModConfigSpec.IntValue forecastDays;
    public final ModConfigSpec.BooleanValue blockDamageEnabled;
    public final ModConfigSpec.DoubleValue lightningFrequencyMultiplier;
    public final ModConfigSpec.DoubleValue wildfireRiskMultiplier;
    public final ModConfigSpec.DoubleValue blizzardSnowMultiplier;
    public final ModConfigSpec.IntValue maxBlizzardSnowLayers;
    public final ModConfigSpec.IntValue lightningCondenserRadius;
    public final ModConfigSpec.DoubleValue snowGearSpeedMultiplier;

    private final Map<DisasterType, EventOptions> events = new EnumMap<>(DisasterType.class);

    public DisasterConfig(ModConfigSpec.Builder builder) {
        super(builder, "disaster", "Extreme weather events of each season and their warnings.", "Enables this module.");
        this.frequencyMultiplier = option(builder, "frequencyMultiplier", "Scales how often disasters happen. 0 leaves only the ones started by command. 1.0 = default.")
                .defineInRange("frequencyMultiplier", 1.0, 0.0, 10.0);
        this.intensityMultiplier = option(builder, "intensityMultiplier", "Scales how strong disasters are. 1.0 = default.")
                .defineInRange("intensityMultiplier", 1.0, 0.0, 5.0);
        this.minDaysBetweenDisasters = option(builder, "minDaysBetweenDisasters", "Minecraft days that must pass between two disasters.")
                .defineInRange("minDaysBetweenDisasters", 10, 0, 1000);
        this.warningTicks = option(builder, "warningTicks", "How long before a disaster its warning signs appear.")
                .defineInRange("warningTicks", 1200, 0, 24000);
        this.forecastDays = option(builder, "forecastDays", "Minecraft days in advance that the weather station predicts disasters. The barometer covers half of it.")
                .defineInRange("forecastDays", 2, 1, 10);
        this.blockDamageEnabled = option(builder, "blockDamageEnabled", "Whether disasters can destroy or change blocks. When off, the extra lightning of monsoons is harmless, wildfires never start and blizzards pile up no extra snow.")
                .define("blockDamageEnabled", true);
        this.event(builder, DisasterType.MONSOON, "monsoon", "monsoons with thunderstorms in spring", "A monsoon", 18000);
        this.event(builder, DisasterType.HEAT_WAVE, "heatWave", "heat waves with drought in summer", "A heat wave", 48000);
        this.event(builder, DisasterType.GALE, "gale", "gales with dense night fog in autumn", "A gale", 24000);
        this.event(builder, DisasterType.BLIZZARD, "blizzard", "severe blizzards in winter", "A blizzard", 18000);
        this.lightningFrequencyMultiplier = option(builder, "lightningFrequencyMultiplier", "Scales how often lightning strikes during a monsoon. 0 disables the extra strikes. 1.0 = default.")
                .defineInRange("lightningFrequencyMultiplier", 1.0, 0.0, 10.0);
        this.wildfireRiskMultiplier = option(builder, "wildfireRiskMultiplier", "Scales the risk of dry vegetation catching fire during a heat wave. 0 disables wildfires. 1.0 = default.")
                .defineInRange("wildfireRiskMultiplier", 1.0, 0.0, 10.0);
        this.blizzardSnowMultiplier = option(builder, "blizzardSnowMultiplier", "Scales how fast a blizzard piles up snow. 0 disables the extra snow. 1.0 = default.")
                .defineInRange("blizzardSnowMultiplier", 1.0, 0.0, 5.0);
        this.maxBlizzardSnowLayers = option(builder, "maxBlizzardSnowLayers", "Snow layers that a blizzard can build up. The max_snow_accumulation_height game rule still applies when it is higher, and 0 there disables snow.")
                .defineInRange("maxBlizzardSnowLayers", 7, 1, 8);
        this.lightningCondenserRadius = option(builder, "lightningCondenserRadius", "Distance, in blocks, from which the lightning condenser attracts lightning. A lightning rod reaches 128.")
                .defineInRange("lightningCondenserRadius", 192, 16, 512);
        this.snowGearSpeedMultiplier = option(builder, "snowGearSpeedMultiplier", "Scales the speed that snow boots and skis give on snow and ice. 1.0 = default.")
                .defineInRange("snowGearSpeedMultiplier", 1.0, 0.0, 3.0);
        builder.pop();
    }

    private void event(ModConfigSpec.Builder builder, DisasterType type, String key, String plural, String singular, int duration) {
        var enabled = option(builder, key + "Enabled", "Whether " + plural + " can happen.").define(key + "Enabled", true);
        var ticks = option(builder, key + "DurationTicks", singular + " lasts this many ticks. A Minecraft day has 24000.")
                .defineInRange(key + "DurationTicks", duration, 200, MAX_DURATION);
        this.events.put(type, new EventOptions(enabled, ticks));
    }

    public EventOptions event(DisasterType type) {
        return this.events.get(type);
    }

    /** Opções próprias de cada evento. */
    public record EventOptions(ModConfigSpec.BooleanValue enabled, ModConfigSpec.IntValue durationTicks) {
    }
}
