package com.terracore.disaster;

import com.terracore.climate.ExtremeWeather;
import com.terracore.climate.PrecipitationCycle;
import com.terracore.climate.WeatherAnomaly;
import com.terracore.climate.WindPush;
import com.terracore.config.ServerConfig;
import com.terracore.core.TerraCoreNetwork;
import com.terracore.season.EmptyServer;
import com.terracore.season.Seasons;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.WeatherData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Liga o módulo de desastres ao servidor: planeja, inicia, mantém e encerra os eventos e avisa os clientes. */
public final class DisasterTicker {
    /** Um salto do relógio maior que este é uma noite dormida ou um comando, e não a velocidade do dia. */
    private static final int CLOCK_JUMP = 100;
    /** Dormir e o ciclo do jogo mudam o tempo; o evento o impõe de novo neste intervalo. */
    private static final int SKY_INTERVAL = 20;

    private static final long UNKNOWN = Long.MIN_VALUE;
    private static long lastClock = UNKNOWN;

    private DisasterTicker() {
    }

    public static void register(IEventBus modBus) {
        DisasterContent.register(modBus);
        modBus.addListener(DisasterTicker::registerPayloads);
        NeoForge.EVENT_BUS.addListener(DisasterTicker::onServerTick);
        NeoForge.EVENT_BUS.addListener(DisasterTicker::onLogin);
        NeoForge.EVENT_BUS.addListener(DisasterTicker::onServerStopped);
        NeoForge.EVENT_BUS.addListener(WindPush::onEntityTick);
        NeoForge.EVENT_BUS.addListener(SnowGearItem::onPlayerTick);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(TerraCoreNetwork.PROTOCOL_VERSION).playToClient(DisasterSyncPayload.TYPE, DisasterSyncPayload.STREAM_CODEC);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        // O servidor efêmero do JUnit não tem Overworld.
        if (server.overworld() == null || !server.tickRateManager().runsNormally()) {
            return;
        }
        update(server);
        Optional<ActiveDisaster> active = DisasterData.get(server).active();
        if (active.isPresent() && !EmptyServer.isPaused()) {
            applyEffects(server, active.get());
        }
    }

    /** Avança a fila e o evento em andamento. */
    static void update(MinecraftServer server) {
        long clock = Seasons.clockTicks(server);
        long jump = lastClock == UNKNOWN ? 0 : clock - lastClock;
        lastClock = clock;
        DisasterData data = DisasterData.get(server);
        if (!ServerConfig.INSTANCE.disaster.isEnabled()) {
            stop(server);
            data.setForecast(ForecastQueue.EMPTY);
            publish(server, data);
            return;
        }
        long now = server.overworld().getGameTime();
        if (EmptyServer.isPaused()) {
            // O relógio já está parado; o evento em andamento conta em tempo de jogo, que continua.
            data.setActive(data.active().map(active -> active.postponedBy(1)));
        }
        if (jump > CLOCK_JUMP) {
            data.setActive(data.active().map(active -> active.shortenedBy(jump)));
        }
        if (data.active().filter(active -> active.isOver(now)).isPresent()) {
            stop(server);
        }
        // Sem as estações não há evento da época; os iniciados por comando continuam valendo.
        boolean seasonal = ServerConfig.INSTANCE.season.isEnabled();
        Optional<PlannedDisaster> due = seasonal && data.active().isEmpty() ? data.forecast().due(clock) : Optional.empty();
        if (due.isPresent()) {
            start(server, due.get().type(), due.get().severity(), due.get().windAngle());
        }
        data.setForecast(seasonal
                ? data.forecast().refreshed(clock, rules(), ticks -> Seasons.seasonAt(server, ticks), server.overworld().getRandom())
                : ForecastQueue.EMPTY);
        if (data.active().isPresent() && now % SKY_INTERVAL == 0) {
            imposeSky(server, data, data.active().get(), now);
        }
        publish(server, data);
    }

    private static ForecastQueue.Rules rules() {
        var config = ServerConfig.INSTANCE.disaster;
        return new ForecastQueue.Rules(Disasters::frequency, config.minDaysBetweenDisasters.getAsInt(),
                ServerConfig.INSTANCE.season.daysPerSeason.getAsInt(), Disasters.forecastHorizon(),
                type -> config.event(type).enabled().getAsBoolean(), Disasters::duration);
    }

    static ActiveDisaster start(MinecraftServer server, DisasterType type, float severity, float windAngle) {
        stop(server);
        // Um salto do relógio anterior ao começo não pode encurtar o evento.
        lastClock = Seasons.clockTicks(server);
        DisasterData data = DisasterData.get(server);
        long now = server.overworld().getGameTime();
        int duration = Disasters.duration(type);
        ActiveDisaster active = new ActiveDisaster(type, severity, windAngle, now, now + duration);
        data.setActive(Optional.of(active));
        imposeSky(server, data, active, now);
        publish(server, data);
        return active;
    }

    static Optional<ActiveDisaster> stop(MinecraftServer server) {
        DisasterData data = DisasterData.get(server);
        Optional<ActiveDisaster> stopped = data.active();
        if (stopped.isPresent()) {
            data.setActive(Optional.empty());
            // Com os contadores em zero, o ciclo do jogo sorteia de novo quanto dura o tempo restaurado.
            data.skyBefore().ifPresent(sky -> server.setWeatherParameters(0, 0, sky.raining(), sky.thundering()));
            data.setSkyBefore(Optional.empty());
            publish(server, data);
        }
        return stopped;
    }

    private static void imposeSky(MinecraftServer server, DisasterData data, ActiveDisaster active, long now) {
        if (active.type().sky() == DisasterType.Sky.UNCHANGED || Disasters.intensityMultiplier() == 0) {
            return;
        }
        if (data.skyBefore().isEmpty()) {
            WeatherData weather = server.getWeatherData();
            data.setSkyBefore(Optional.of(new DisasterData.SkyBefore(weather.isRaining(), weather.isThundering())));
        }
        // Sem isto, a config de precipitação encurtaria ou esticaria a chuva imposta aqui.
        PrecipitationCycle.hold(server, SKY_INTERVAL);
        int remaining = (int) active.remaining(now);
        switch (active.type().sky()) {
            case THUNDERSTORM -> server.setWeatherParameters(0, remaining, true, true);
            case PRECIPITATION -> server.setWeatherParameters(0, remaining, true, false);
            case CLEAR -> server.setWeatherParameters(remaining, 0, false, false);
            case UNCHANGED -> {
            }
        }
    }

    /** Atualiza a anomalia do clima e avisa os jogadores se algo visível mudou. */
    private static void publish(MinecraftServer server, DisasterData data) {
        long now = server.overworld().getGameTime();
        ExtremeWeather.set(false, data.active().map(active -> active.anomaly(now, Disasters.intensityMultiplier())).orElse(WeatherAnomaly.NONE));
        Optional<DisasterType> warning = data.active().isPresent() ? Optional.empty()
                : data.forecast().within(Seasons.clockTicks(server), ServerConfig.INSTANCE.disaster.warningTicks.getAsInt())
                        .stream().findFirst().map(PlannedDisaster::type);
        DisasterState state = new DisasterState(data.active(), warning);
        if (!state.equals(Disasters.global(false))) {
            Disasters.setServerState(state);
            server.getPlayerList().getPlayers().forEach(player -> send(player, state));
        }
    }

    private static void applyEffects(MinecraftServer server, ActiveDisaster active) {
        double strength = active.strength(server.overworld().getGameTime(), Disasters.intensityMultiplier());
        if (strength <= 0) {
            return;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (!Seasons.hasSeasons(level)) {
                continue;
            }
            List<ServerPlayer> witnesses = Witnesses.of(level);
            switch (active.type()) {
                case MONSOON -> Thunderstorm.tick(level, witnesses, strength);
                case HEAT_WAVE -> Wildfire.tick(level, witnesses, strength);
                case BLIZZARD -> Snowdrift.tick(level, witnesses, strength);
                // O vento e a neblina não mudam o mundo: agem sobre as entidades e a tela.
                case GALE -> {
                }
            }
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        send(event.getEntity(), Disasters.global(false));
    }

    private static void send(ServerPlayer player, DisasterState state) {
        if (player.connection.hasChannel(DisasterSyncPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new DisasterSyncPayload(state));
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        Disasters.setServerState(DisasterState.NONE);
        ExtremeWeather.set(false, WeatherAnomaly.NONE);
        lastClock = UNKNOWN;
    }
}
