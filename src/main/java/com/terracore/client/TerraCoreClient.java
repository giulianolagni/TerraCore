package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.almanac.AlmanacItem;
import com.terracore.atlas.AtlasSyncPayload;
import com.terracore.atlas.CartographerCompassItem;
import com.terracore.datagen.TerraCoreDatagen;
import com.terracore.disaster.DisasterState;
import com.terracore.disaster.DisasterSyncPayload;
import com.terracore.disaster.Disasters;
import com.terracore.food.SpoilageClock;
import com.terracore.food.SpoilageClockPayload;
import com.terracore.guide.RecipeIndexPayload;
import com.terracore.health.VitalsPayload;
import com.terracore.lens.LensDataPayload;
import com.terracore.season.SeasonState;
import com.terracore.season.SeasonSyncPayload;
import com.terracore.season.Seasons;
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
@Mod(value = TerraCore.MOD_ID, dist = Dist.CLIENT)
public final class TerraCoreClient {
    public TerraCoreClient(IEventBus modBus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        AlmanacItem.setScreenOpener(AlmanacScreen::open);
        CartographerCompassItem.setScreenOpener(AtlasClient::openMap);
        SeasonalColors.register(modBus);
        InstrumentRenderers.register(modBus);
        ContentRenderers.register(modBus);
        TerraCoreDatagen.register(modBus);
        modBus.addListener(TerraCoreClient::registerPayloadHandlers);
        modBus.addListener(TerraCoreClient::registerHudLayers);
        modBus.addListener(TerraCoreKeys::register);
        GuidePanel.register(NeoForge.EVENT_BUS);
        AtlasClient.register(NeoForge.EVENT_BUS);
        NeoForge.EVENT_BUS.addListener(LensHud::onBossBar);
        NeoForge.EVENT_BUS.addListener(ClientGuide::onTagsUpdated);
        NeoForge.EVENT_BUS.addListener(TerraCoreClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(TerraCoreClient::onLogout);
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
        event.register(RecipeIndexPayload.TYPE, (payload, context) -> ClientGuide.receive(payload));
        event.register(LensDataPayload.TYPE, (payload, context) -> LensHud.receive(payload));
        event.register(AtlasSyncPayload.TYPE, (payload, context) -> AtlasClient.receive(payload));
        event.register(DisasterSyncPayload.TYPE, (payload, context) -> Disasters.setClientState(payload.state()));
    }

    private static void registerHudLayers(RegisterHudLayersEvent event) {
        event.registerAbove(VanillaHudLayers.CAMERA_OVERLAYS, TerraCore.id("temperature_vignette"), TemperatureVignette::render);
        event.registerAbove(TerraCore.id("temperature_vignette"), TerraCore.id("waypoints"), WaypointMarkers::render);
        event.registerAbove(VanillaHudLayers.BOSS_OVERLAY, TerraCore.id("minimap"), MinimapHud::render);
        event.registerBelow(VanillaHudLayers.CHAT, TerraCore.id("status"), StatusHud::render);
        event.registerAbove(VanillaHudLayers.BOSS_OVERLAY, TerraCore.id("lens"), LensHud::render);
        event.registerAbove(VanillaHudLayers.FOOD_LEVEL, TerraCore.id("hydration"), HydrationBar::render);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && !minecraft.isPaused()) {
            LensHud.tick(minecraft);
            AtlasClient.tick(minecraft, minecraft.level);
            Disasters.tickClient(minecraft.level);
            SeasonalColors.tick(minecraft.level);
            AutumnLeaves.tick(minecraft.level);
            Footprints.tick(minecraft.level);
            DisasterEffects.tick(minecraft.level);
            Ambience.tick(minecraft.level);
            BreathVapor.tick(minecraft.level);
            Fireflies.tick(minecraft.level);
            TemperatureVignette.tick();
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
        Ambience.clear();
        TemperatureVignette.clear();
        LensHud.clear();
        AtlasClient.clear();
        ClientGuide.clear();
    }
}
