package com.terraviva.season;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

/** As doze fases do ano: cada estação dividida em início, meio e fim. */
public enum SeasonPhase implements TranslatableEnum {
    EARLY_SPRING,
    MID_SPRING,
    LATE_SPRING,
    EARLY_SUMMER,
    MID_SUMMER,
    LATE_SUMMER,
    EARLY_AUTUMN,
    MID_AUTUMN,
    LATE_AUTUMN,
    EARLY_WINTER,
    MID_WINTER,
    LATE_WINTER;

    /** Quantidade de fases em um ano. */
    public static final int COUNT = 12;

    private static final SeasonPhase[] VALUES = values();
    private static final int PER_SEASON = SubSeason.values().length;

    public static SeasonPhase of(Season season, SubSeason subSeason) {
        return VALUES[season.ordinal() * PER_SEASON + subSeason.ordinal()];
    }

    public static SeasonPhase byIndex(int index) {
        return VALUES[index];
    }

    public Season season() {
        return Season.values()[this.ordinal() / PER_SEASON];
    }

    public SubSeason subSeason() {
        return SubSeason.values()[this.ordinal() % PER_SEASON];
    }

    @Override
    public Component getTranslatedName() {
        return Component.translatable("terraviva.season_phase." + this.name().toLowerCase(Locale.ROOT));
    }
}
