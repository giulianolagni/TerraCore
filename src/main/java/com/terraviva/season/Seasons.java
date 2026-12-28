package com.terraviva.season;

import com.terraviva.config.ServerConfig;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;

/** API do módulo de estações para os demais módulos, comandos e testes. */
public final class Seasons {
    /** Escrito nas threads principais e lido também pelas threads que montam os chunks. */
    private static volatile SeasonState serverState = SeasonState.INACTIVE;
    private static volatile SeasonState clientState = SeasonState.INACTIVE;

    private Seasons() {
    }

    /** Estação em vigor na dimensão. É {@link SeasonState#INACTIVE} se o módulo está desligado ou não há estações ali. */
    public static SeasonState get(Level level) {
        return hasSeasons(level) ? global(level.isClientSide()) : SeasonState.INACTIVE;
    }

    /** Estação do calendário, sem considerar a dimensão. */
    public static SeasonState global(boolean clientSide) {
        return clientSide ? clientState : serverState;
    }

    /** As estações valem nas dimensões com céu aberto e clima que seguem o relógio do Overworld. */
    public static boolean hasSeasons(Level level) {
        return level.canHaveWeather()
                && level.dimensionType().defaultClock().filter(clock -> clock.is(WorldClocks.OVERWORLD)).isPresent();
    }

    /** Data exata do calendário neste instante, mesmo com o módulo desligado. */
    public static SeasonDate date(MinecraftServer server) {
        var config = ServerConfig.INSTANCE.season;
        long clockTicks = clockTicks(server);
        int daysPerSeason = config.daysPerSeason.getAsInt();
        return CalendarData.get(server, config.startingSeason.get(), daysPerSeason, clockTicks).dateAt(clockTicks, daysPerSeason);
    }

    /** Leva o calendário ao início de uma fase do ano atual, sem mudar o horário do relógio. */
    public static SeasonDate setPhase(MinecraftServer server, SeasonPhase phase) {
        return setDate(server, date(server).withPhase(phase, timeOfDay(server)));
    }

    /** Leva o calendário a um dia do ano atual, sem mudar o horário do relógio. */
    public static SeasonDate setDayOfYear(MinecraftServer server, int dayOfYear) {
        return setDate(server, date(server).withDayOfYear(dayOfYear, timeOfDay(server)));
    }

    private static SeasonDate setDate(MinecraftServer server, SeasonDate date) {
        calendar(server).setDate(date, clockTicks(server));
        SeasonTicker.update(server);
        return date;
    }

    static CalendarData calendar(MinecraftServer server) {
        var config = ServerConfig.INSTANCE.season;
        return CalendarData.get(server, config.startingSeason.get(), config.daysPerSeason.getAsInt(), clockTicks(server));
    }

    static Holder<WorldClock> clock(MinecraftServer server) {
        return server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
    }

    static ServerClockManager.ServerClockInstance clockInstance(MinecraftServer server) {
        return server.clockManager().getInstance(clock(server));
    }

    /** Estação do calendário em outro instante do relógio, passado ou futuro. */
    public static Season seasonAt(MinecraftServer server, long clockTicks) {
        SeasonDate today = date(server);
        long ticks = Math.floorMod(today.ticks() + clockTicks - clockTicks(server), today.ticksPerYear());
        return new SeasonDate(ticks, today.daysPerSeason()).phase().season();
    }

    /** Relógio do Overworld, de onde a data é derivada. */
    public static long clockTicks(MinecraftServer server) {
        return clockInstance(server).totalTicks();
    }

    private static int timeOfDay(MinecraftServer server) {
        return Math.floorMod(clockTicks(server), SeasonDate.TICKS_PER_DAY);
    }

    static void setServerState(SeasonState state) {
        serverState = state;
    }

    /** Chamado pelo cliente ao receber a estação do servidor ou ao sair do mundo. */
    public static void setClientState(SeasonState state) {
        clientState = state;
    }
}
