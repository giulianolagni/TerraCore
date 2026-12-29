package com.terracore.climate;

import com.terracore.config.ServerConfig;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Aplica {@code climate.precipitationFrequencyMultiplier} ao ciclo de chuva e neve do jogo.
 *
 * <p>O jogo sorteia quanto falta para a chuva começar ou parar e conta um tick de cada vez. Aqui essa contagem é
 * acelerada ou freada, e os sorteios continuam sendo os do jogo.
 */
public final class PrecipitationCycle {
    private static final long NEVER = Long.MIN_VALUE;

    /** Fração de tick ainda não aplicada à contagem. */
    private static double pending;
    private static long heldUntil = NEVER;

    private PrecipitationCycle() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PrecipitationCycle::onServerTick);
        NeoForge.EVENT_BUS.addListener(PrecipitationCycle::onServerStopped);
    }

    /** Multiplicador em vigor, ou 1 com o módulo de clima desligado. */
    public static double multiplier() {
        var config = ServerConfig.INSTANCE.climate;
        return config.isEnabled() ? config.precipitationFrequencyMultiplier.getAsDouble() : 1;
    }

    /** Deixa a contagem em paz pelos próximos ticks. Quem impõe o próprio tempo, como um desastre, renova o pedido. */
    public static void hold(MinecraftServer server, int ticks) {
        heldUntil = server.overworld().getGameTime() + ticks;
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        // O servidor efêmero do JUnit não tem Overworld.
        if (server.overworld() == null || !server.tickRateManager().runsNormally()
                || !server.getGlobalGameRules().get(GameRules.ADVANCE_WEATHER)
                || server.overworld().getGameTime() <= heldUntil) {
            return;
        }
        advance(server.getWeatherData(), multiplier());
    }

    /** Corrige a contagem depois de o jogo já ter descontado um tick dela. */
    static void advance(WeatherData weather, double multiplier) {
        if (multiplier == 1 || weather.getClearWeatherTime() > 0) {
            return;
        }
        if (multiplier == 0 && weather.isRaining()) {
            weather.setRaining(false);
            weather.setRainTime(0);
            return;
        }
        pending += ClimateMath.precipitationCountdownSpeed(weather.isRaining(), multiplier) - 1;
        int whole = (int) pending;
        pending -= whole;
        // Em zero o jogo sorteia a próxima duração; a contagem só chega lá pelas mãos dele.
        if (whole != 0 && weather.getRainTime() > 0) {
            weather.setRainTime(Math.max(1, weather.getRainTime() - whole));
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        pending = 0;
        heldUntil = NEVER;
    }
}
