package com.terracore.disaster;

import com.mojang.serialization.Codec;
import com.terracore.climate.WeatherAnomaly;
import com.terracore.climate.Wind;
import com.terracore.season.Season;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.neoforged.neoforge.common.TranslatableEnum;

/** O evento extremo de cada estação. Os valores valem para a intensidade 1. */
public enum DisasterType implements TranslatableEnum, StringRepresentable {
    /** Tempestade elétrica: chuva forte, raios e pouca visibilidade. */
    MONSOON(Season.SPRING, 8000, Sky.THUNDERSTORM, -3, 0, 0.35, -26),
    /** Onda de calor e seca, sob céu limpo. */
    HEAT_WAVE(Season.SUMMER, 1000, Sky.CLEAR, 12, 1, 0, 22),
    /** Vendaval que começa ao entardecer, com neblina durante a noite. */
    GALE(Season.AUTUMN, 11000, Sky.UNCHANGED, -2, 0, 0.9, -38),
    /** Nevasca: neve acumulada depressa, frio intenso e quase nenhuma visibilidade. */
    BLIZZARD(Season.WINTER, 5000, Sky.PRECIPITATION, -14, 0, 0.55, -32);

    public static final Codec<DisasterType> CODEC = StringRepresentable.fromEnum(DisasterType::values);

    private final Season season;
    private final int startHour;
    private final Sky sky;
    private final double celsius;
    private final double dryness;
    private final double windSpeed;
    private final int pressureChange;

    DisasterType(Season season, int startHour, Sky sky, double celsius, double dryness, double windSpeed, int pressureChange) {
        this.season = season;
        this.startHour = startHour;
        this.sky = sky;
        this.celsius = celsius;
        this.dryness = dryness;
        this.windSpeed = windSpeed;
        this.pressureChange = pressureChange;
    }

    public static DisasterType of(Season season) {
        return values()[season.ordinal()];
    }

    public Season season() {
        return this.season;
    }

    /** Horário do relógio em que o evento natural começa. */
    int startHour() {
        return this.startHour;
    }

    Sky sky() {
        return this.sky;
    }

    /** Se o evento é uma chuva ou neve extrema, e por isso segue a config de precipitação. */
    boolean isPrecipitation() {
        return this.sky == Sky.THUNDERSTORM || this.sky == Sky.PRECIPITATION;
    }

    /** Variação da pressão no auge, em hPa. As ondas de calor são zonas de alta pressão. */
    int pressureChange() {
        return this.pressureChange;
    }

    WeatherAnomaly anomaly(double strength, double windAngle) {
        return strength <= 0 ? WeatherAnomaly.NONE
                : new WeatherAnomaly(this.celsius * strength, this.dryness * strength, this == BLIZZARD, new Wind(windAngle, this.windSpeed * strength));
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terracore.disaster." + this.getSerializedName());
    }

    /** Tempo que o evento impõe à dimensão. */
    enum Sky {
        UNCHANGED, CLEAR, PRECIPITATION, THUNDERSTORM
    }
}
