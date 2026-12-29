package com.terracore.guide;

import com.terracore.core.TerraCoreNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registros do guia de receitas. A tela é só do cliente; aqui ficam o índice e os pedidos que o servidor atende. */
public final class GuideModule {
    private GuideModule() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(GuideModule::registerPayloads);
        modBus.addListener(GuideSync::onConfigReload);
        NeoForge.EVENT_BUS.addListener(GuideSync::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(GuideSync::onServerStopped);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(TerraCoreNetwork.PROTOCOL_VERSION)
                .playToClient(RecipeIndexPayload.TYPE, RecipeIndexPayload.STREAM_CODEC)
                .playToServer(TransferRecipePayload.TYPE, TransferRecipePayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        RecipeTransfer.fill(player, payload);
                    }
                })
                .playToServer(CheatItemPayload.TYPE, CheatItemPayload.STREAM_CODEC, (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        CheatMode.give(player, payload);
                    }
                });
    }
}
