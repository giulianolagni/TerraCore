package com.terraviva.client;

import com.terraviva.TerraViva;
import com.terraviva.almanac.AlmanacItem;
import com.terraviva.datagen.TerraVivaDatagen;
import com.terraviva.disaster.DisasterState;
import com.terraviva.disaster.DisasterSyncPayload;
import com.terraviva.disaster.Disasters;
import com.terraviva.food.SpoilageClock;
import com.terraviva.food.SpoilageClockPayload;
import com.terraviva.health.VitalsPayload;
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

        AlmanacItem.setScreenOpener(AlmanacScreen::open);
        SeasonalColors.register(modBus);
        TerraVivaDatagen.register(modBus);
        modBus.addListener(TerraVivaClient::registerPayloadHandlers);
        modBus.addListener(TerraVivaClient::registerHudLayers);
        NeoForge.EVENT_BUS.addListener(TerraVivaClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(TerraVivaClient::onLogout);
        NeoForge.EVENT_BUS.addListener(ItemTooltips::onTooltip);
        NeoForge.EVENT_BUS.addListener(Shivering::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(DisasterEffects::onRenderFog);
        NeoForge.EVENT_BUS.addListener(DisasterEffects::onFogColor);
        NeoForge.EVENT_BUS.addListener(DisasterEffects::onCameraAngles);
        NeoForge.EVENT_BUS.addListener(HandDrinking::onRightClickEmpty);
        NeoForge.EVENT_BUS.addListener(HandDrinking::onRightClickBlock);
    }

    private static void registerPayloadHandlers(RegisterClientPayloadHandlersEvent event) {
        event.register(SeasonSyncPayload.TYPE, (payload, context) -> Seasons.setClientState(payload.state()));
        event.register(VitalsPayload.TYPE, (payload, context) -> ClientVitals.set(payload));
        event.register(SpoilageClockPayload.TYPE, (payload, context) -> SpoilageClock.setClientNow(payload.now()));
        event.register(DisasterSyncPayload.TYPE, (payload, context) -> Disasters.setClientState(payload.state()));
    }

    private static void registerHudLayers(RegisterHudLayersEvent event) {
        event.registerBelow(VanillaHudLayers.CHAT, TerraViva.id("status"), StatusHud::render);
        event.registerAbove(VanillaHudLayers.FOOD_LEVEL, TerraViva.id("hydration"), HydrationBar::render);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && !minecraft.isPaused()) {
            Disasters.tickClient(minecraft.level);
            SeasonalColors.tick(minecraft.level);
            AutumnLeaves.tick(minecraft.level);
            Footprints.tick(minecraft.level);
            DisasterEffects.tick(minecraft.level);
        }
    }

    private static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        Seasons.setClientState(SeasonState.INACTIVE);
        ClientVitals.set(null);
        SpoilageClock.setClientNow(0);
        SeasonalColors.clear();
        AutumnLeaves.clear();
        Footprints.clear();
        Disasters.setClientState(DisasterState.NONE);
        DisasterEffects.clear();
    }
}
