package com.terracore.season;

import com.terracore.config.ServerConfig;
import com.terracore.core.TerraCoreNetwork;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Liga o módulo de estações ao servidor: avança o calendário, ajusta o relógio, sincroniza e atualiza o mundo. */
public final class SeasonTicker {
    private static final float VANILLA_RATE = 1;

    /**
     * Última velocidade aplicada nesta execução, ou NaN se nenhuma foi. Compará-la, em vez de ler o relógio, evita
     * desfazer {@code /time rate} antes do próximo nascer ou pôr do sol.
     */
    private static float appliedRate = Float.NaN;
    private static SurfaceScheduler surface = new SurfaceScheduler();

    private SeasonTicker() {
    }

    public static void register(IEventBus modBus) {
        SeasonalMud.ATTACHMENT_TYPES.register(modBus);
        modBus.addListener(SeasonTicker::registerPayloads);
        NeoForge.EVENT_BUS.addListener(SeasonTicker::onServerTick);
        NeoForge.EVENT_BUS.addListener(SeasonTicker::onLogin);
        NeoForge.EVENT_BUS.addListener(SeasonTicker::onServerStopping);
        NeoForge.EVENT_BUS.addListener(SeasonTicker::onServerStopped);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(TerraCoreNetwork.PROTOCOL_VERSION).playToClient(SeasonSyncPayload.TYPE, SeasonSyncPayload.STREAM_CODEC);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        // O servidor efêmero do JUnit não tem Overworld.
        if (server.overworld() == null || !server.tickRateManager().runsNormally()) {
            return;
        }
        EmptyServer.update(server);
        update(server);
        if (!EmptyServer.isPaused()) {
            surface.tick(server);
        }
    }

    /** Recalcula a estação e avisa os jogadores se ela mudou. */
    static void update(MinecraftServer server) {
        var config = ServerConfig.INSTANCE.season;
        SeasonState state = config.isEnabled()
                ? SeasonState.of(Seasons.date(server), config.temperatureAmplitudeMultiplier.getAsDouble())
                : SeasonState.INACTIVE;
        updateClockRate(server, state, config.dayLengthVariationMultiplier.getAsDouble());
        if (!state.equals(Seasons.global(false))) {
            Seasons.setServerState(state);
            server.getPlayerList().getPlayers().forEach(player -> send(player, state));
        }
    }

    private static void updateClockRate(MinecraftServer server, SeasonState state, double variation) {
        CalendarData calendar = Seasons.calendar(server);
        // Sem variação, o relógio fica livre para /time rate e outros mods.
        if (!state.active() || variation == 0) {
            releaseClockRate(server, calendar);
            return;
        }
        double daylight = SolarCycle.daylightFraction(state.date().yearProgress(), variation);
        float rate = SolarCycle.clockRate(daylight, SolarCycle.isDaytime(Seasons.clockInstance(server).totalTicks()));
        if (rate != appliedRate || !calendar.controlsClockRate()) {
            // A marca é salva junto com o mundo: se o servidor cair, a próxima execução sabe que deve restaurar.
            calendar.setControlsClockRate(true);
            applyClockRate(server, rate);
        }
    }

    private static void releaseClockRate(MinecraftServer server, CalendarData calendar) {
        if (calendar.controlsClockRate()) {
            calendar.setControlsClockRate(false);
            applyClockRate(server, VANILLA_RATE);
        }
    }

    private static void applyClockRate(MinecraftServer server, float rate) {
        appliedRate = rate;
        if (Seasons.clockInstance(server).rate() != rate) {
            server.clockManager().setRate(Seasons.clock(server), rate);
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        send(event.getEntity(), Seasons.global(false));
    }

    private static void send(ServerPlayer player, SeasonState state) {
        if (player.connection.hasChannel(SeasonSyncPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new SeasonSyncPayload(state));
        }
    }

    /** Devolve o relógio ao normal antes do último salvamento, para o mundo continuar íntegro sem o mod. */
    private static void onServerStopping(ServerStoppingEvent event) {
        if (event.getServer().overworld() != null) {
            releaseClockRate(event.getServer(), Seasons.calendar(event.getServer()));
            EmptyServer.release(event.getServer());
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        Seasons.setServerState(SeasonState.INACTIVE);
        appliedRate = Float.NaN;
        EmptyServer.reset();
        surface = new SurfaceScheduler();
    }
}
