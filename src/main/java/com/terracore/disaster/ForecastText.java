package com.terracore.disaster;

import com.terracore.season.SeasonDate;
import net.minecraft.network.chat.Component;

/** Frases da previsão, usadas pela estação meteorológica e pelos comandos. */
public final class ForecastText {
    private static final int TICKS_PER_HOUR = SeasonDate.TICKS_PER_DAY / 24;

    private ForecastText() {
    }

    public static Component planned(PlannedDisaster event, long clock) {
        return Component.translatable("terracore.forecast.planned", event.type().getTranslatedName(), duration(event.ticksUntil(clock)));
    }

    public static Component active(ActiveDisaster event, long gameTime) {
        return Component.translatable("terracore.forecast.active", event.type().getTranslatedName(), duration(event.remaining(gameTime)));
    }

    /** Em dias e horas do jogo, com as horas arredondadas para cima: "0 h" pareceria que já acabou. */
    static Component duration(long ticks) {
        long hours = Math.ceilDiv(ticks, TICKS_PER_HOUR);
        return hours < 24 ? Component.translatable("terracore.forecast.hours", hours)
                : Component.translatable("terracore.forecast.days", hours / 24, hours % 24);
    }
}
