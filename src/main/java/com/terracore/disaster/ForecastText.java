package com.terracore.disaster;

import com.terracore.config.ServerConfig;
import com.terracore.season.SeasonDate;
import com.terracore.season.Seasons;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/** Frases da previsão, usadas pela estação meteorológica, pelo calendário de parede e pelos comandos. */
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

    /** O evento em andamento e os previstos dentro da antecedência da config, ou a frase que diz que não há nenhum. */
    public static List<Component> upcoming(ServerLevel level) {
        List<Component> lines = new ArrayList<>();
        Disasters.get(level).active().ifPresent(event -> lines.add(active(event, level.getGameTime())));
        long clock = Seasons.clockTicks(level.getServer());
        List<PlannedDisaster> forecast = Disasters.forecast(level.getServer(), Disasters.forecastHorizon());
        forecast.forEach(event -> lines.add(planned(event, clock)));
        if (forecast.isEmpty()) {
            lines.add(Component.translatable("terracore.station.clear", ServerConfig.INSTANCE.disaster.forecastDays.getAsInt()));
        }
        return lines;
    }

    /** Em dias e horas do jogo, com as horas arredondadas para cima: "0 h" pareceria que já acabou. */
    static Component duration(long ticks) {
        long hours = Math.ceilDiv(ticks, TICKS_PER_HOUR);
        return hours < 24 ? Component.translatable("terracore.forecast.hours", hours)
                : Component.translatable("terracore.forecast.days", hours / 24, hours % 24);
    }
}
