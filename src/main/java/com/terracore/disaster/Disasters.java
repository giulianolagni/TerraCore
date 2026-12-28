package com.terracore.disaster;

import com.terracore.climate.ClimateMath;
import com.terracore.climate.ExtremeWeather;
import com.terracore.climate.PrecipitationCycle;
import com.terracore.climate.WeatherAnomaly;
import com.terracore.config.ServerConfig;
import com.terracore.season.SeasonDate;
import com.terracore.season.Seasons;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/** API dos eventos extremos para os comandos, os equipamentos, o cliente e os testes. */
public final class Disasters {
    private static volatile DisasterState serverState = DisasterState.NONE;
    private static volatile DisasterState clientState = DisasterState.NONE;

    private Disasters() {
    }

    /** Situação em uma dimensão; nada acontece nas que não têm estações, como o Nether. */
    public static DisasterState get(Level level) {
        return Seasons.hasSeasons(level) ? global(level.isClientSide()) : DisasterState.NONE;
    }

    /** Evento em andamento no servidor, em qualquer dimensão. */
    public static Optional<ActiveDisaster> current() {
        return serverState.active();
    }

    static DisasterState global(boolean clientSide) {
        return clientSide ? clientState : serverState;
    }

    /** Intensidade do evento em andamento, com a config. Zero se não for do tipo informado. */
    public static double strength(Level level, DisasterType type) {
        return get(level).active().filter(active -> active.type() == type)
                .map(active -> active.strength(level.getGameTime(), intensityMultiplier())).orElse(0.0);
    }

    /** Eventos que começam dentro do prazo, do mais próximo ao mais distante. */
    public static List<PlannedDisaster> forecast(MinecraftServer server, long horizonTicks) {
        return DisasterData.get(server).forecast().within(Seasons.clockTicks(server), horizonTicks);
    }

    /** Toda a fila de eventos planejados. */
    public static List<PlannedDisaster> planned(MinecraftServer server) {
        return forecast(server, Long.MAX_VALUE);
    }

    /** Antecedência da estação meteorológica, em ticks. */
    public static long forecastHorizon() {
        return (long) ServerConfig.INSTANCE.disaster.forecastDays.getAsInt() * SeasonDate.TICKS_PER_DAY;
    }

    /** Duração do evento, em ticks. A das monções e nevascas também segue a config de precipitação. */
    public static int duration(DisasterType type) {
        int ticks = ServerConfig.INSTANCE.disaster.event(type).durationTicks().getAsInt();
        return type.isPrecipitation() ? (int) Math.round(ticks * ClimateMath.precipitationDuration(PrecipitationCycle.multiplier())) : ticks;
    }

    /** Frequência do evento em relação à normal. Em zero ele nunca é planejado. */
    static double frequency(DisasterType type) {
        double frequency = ServerConfig.INSTANCE.disaster.frequencyMultiplier.getAsDouble();
        return type.isPrecipitation() ? frequency * PrecipitationCycle.multiplier() : frequency;
    }

    /** Começa um evento agora, no lugar do que estiver em andamento, com a duração da config. */
    public static ActiveDisaster trigger(MinecraftServer server, DisasterType type) {
        return DisasterTicker.start(server, type, 1, (float) (2 * Math.PI * server.overworld().getRandom().nextDouble()));
    }

    /** Encerra o evento em andamento e o devolve. */
    public static Optional<ActiveDisaster> stop(MinecraftServer server) {
        return DisasterTicker.stop(server);
    }

    static double intensityMultiplier() {
        return ServerConfig.INSTANCE.disaster.intensityMultiplier.getAsDouble();
    }

    static void setServerState(DisasterState state) {
        serverState = state;
    }

    /** Recalcula a anomalia do cliente. Deve ser chamado a cada tick, porque a intensidade varia ao longo do evento. */
    public static void tickClient(Level level) {
        ExtremeWeather.set(true, clientState.active().map(active -> active.anomaly(level.getGameTime(), intensityMultiplier())).orElse(WeatherAnomaly.NONE));
    }

    /** Chamado pelo cliente ao receber o pacote do servidor ou ao sair do mundo. */
    public static void setClientState(DisasterState state) {
        clientState = state;
        if (state.active().isEmpty()) {
            ExtremeWeather.set(true, WeatherAnomaly.NONE);
        }
    }
}
