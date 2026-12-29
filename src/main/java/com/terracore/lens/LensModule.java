package com.terracore.lens;

import com.terracore.core.TerraCoreNetwork;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jspecify.annotations.Nullable;

/** Responde aos pedidos do inspetor. O servidor não guarda quem olha para o quê. */
public final class LensModule {
    /** Folga sobre o alcance do jogador, para o atraso da rede. */
    private static final double REACH_BUFFER = 2;
    /** Pedidos mais próximos que isto são ignorados. O cliente do mod pede mais devagar. */
    private static final int MIN_INTERVAL_TICKS = 2;

    private static final Map<ServerPlayer, Long> LAST_ANSWER = new WeakHashMap<>();

    private LensModule() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(LensModule::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(TerraCoreNetwork.PROTOCOL_VERSION)
                .playToClient(LensDataPayload.TYPE, LensDataPayload.STREAM_CODEC)
                .playToServer(LensRequestPayload.TYPE, LensRequestPayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        answer(player, payload.target());
                    }
                });
    }

    private static void answer(ServerPlayer player, LensTarget target) {
        long now = player.level().getGameTime();
        @Nullable Long last = LAST_ANSWER.get(player);
        if (last != null && now >= last && now - last < MIN_INTERVAL_TICKS) {
            return;
        }
        LAST_ANSWER.put(player, now);
        PacketDistributor.sendToPlayer(player, new LensDataPayload(target, inspect(player, target)));
    }

    /** O que há para mostrar do alvo. Nada, se ele está fora do alcance ou em um chunk não carregado. */
    public static List<LensLine> inspect(ServerPlayer player, LensTarget target) {
        ServerLevel level = player.level();
        if (target.entity()) {
            @Nullable Entity entity = level.getEntity((int) target.id());
            return entity != null && player.isWithinEntityInteractionRange(entity, REACH_BUFFER) && !entity.isInvisibleTo(player)
                    ? EntityInspector.inspect(level, entity) : List.of();
        }
        return player.isWithinBlockInteractionRange(target.pos(), REACH_BUFFER) && level.isLoaded(target.pos())
                ? BlockInspector.inspect(level, target.pos()) : List.of();
    }
}
