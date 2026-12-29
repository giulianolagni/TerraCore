package com.terracore.season;

import com.terracore.config.ServerConfig;
import net.minecraft.server.MinecraftServer;

/**
 * Pausa sazonal com o servidor vazio.
 *
 * <p>O calendário, a previsão dos desastres e a deterioração derivam do relógio do Overworld, então parar o relógio para
 * os três de uma vez, sem deslocar os dias. O jogo só para o servidor inteiro depois de {@code pause-when-empty-seconds},
 * e nunca com essa opção em zero.
 */
public final class EmptyServer {
    private static boolean paused;

    private EmptyServer() {
    }

    /** Se o tempo das estações está parado por falta de jogadores. O que conta em tempo de jogo deve esperar também. */
    public static boolean isPaused() {
        return paused;
    }

    static void update(MinecraftServer server) {
        paused = ServerConfig.INSTANCE.server.pauseWhenEmpty.getAsBoolean() && server.getPlayerCount() == 0;
        if (!paused) {
            release(server);
        } else if (!Seasons.clockInstance(server).isPaused()) {
            // A marca é salva junto com o mundo. Um relógio parado por /time não a recebe, e por isso continua parado depois.
            Seasons.calendar(server).setHoldsClock(true);
            server.clockManager().setPaused(Seasons.clock(server), true);
        }
    }

    /** Devolve o relógio, se foi o mod que o parou. */
    static void release(MinecraftServer server) {
        CalendarData calendar = Seasons.calendar(server);
        if (calendar.holdsClock()) {
            calendar.setHoldsClock(false);
            server.clockManager().setPaused(Seasons.clock(server), false);
        }
    }

    static void reset() {
        paused = false;
    }
}
