package com.terraviva.client;

import com.terraviva.TerraViva;
import com.terraviva.season.SeasonState;
import com.terraviva.season.SeasonSyncPayload;
import com.terraviva.season.Seasons;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaHudLayers;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Ponto de entrada exclusivo do cliente. Não é carregado em servidores dedicados. */
@Mod(value = TerraViva.MOD_ID, dist = Dist.CLIENT)
public final class TerraVivaClient {
    public TerraVivaClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        SeasonalColors.register(modBus);
        modBus.addListener(TerraVivaClient::registerPayloadHandlers);
        modBus.addListener(TerraVivaClient::registerHudLayers);
        NeoForge.EVENT_BUS.addListener(TerraVivaClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(TerraVivaClient::onLogout);
    }

    private static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(SeasonSyncPayload.TYPE, (payload, context) -> Seasons.setClientState(payload.state()));
    }

    private static void registerHudLayers(RegisterHudLayersEvent event) {
        event.registerBelow(VanillaHudLayers.CHAT, TerraViva.id("season"), SeasonHud::render);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && !minecraft.isPaused()) {
            SeasonalColors.tick(minecraft.level);
            AutumnLeaves.tick(minecraft.level);
        }
    }

    private static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        Seasons.setClientState(SeasonState.INACTIVE);
        SeasonalColors.clear();
        AutumnLeaves.clear();
    }
}
