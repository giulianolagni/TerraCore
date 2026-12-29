package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.expedition.ExpeditionContent;
import com.terracore.food.KitchenContent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

/** Telas dos menus e aparência das entidades do mod. */
final class ContentRenderers {
    private static final DependentDeferredRegister.MenuScreen SCREENS = DependentDeferredRegister.createMenuScreens(TerraCore.MOD_ID);
    private static final DependentDeferredRegister.EntityRenderers ENTITIES = DependentDeferredRegister.createEntityRenderers(TerraCore.MOD_ID);

    static {
        SCREENS.registerScreen(KitchenContent.PREPARATION_MENU, PreparationScreen::new);
        ENTITIES.registerRenderer(ExpeditionContent.CARGO_SLED, CargoSledRenderer::new);
    }

    private ContentRenderers() {
    }

    static void register(IEventBus modBus) {
        SCREENS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(ContentRenderers::registerLayers);
    }

    private static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(CargoSledRenderer.LAYER, CargoSledRenderer::createModel);
    }
}
