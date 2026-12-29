package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.instrument.InstrumentContent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

/** Partes móveis dos instrumentos, desenhadas fora do modelo do bloco. */
final class InstrumentRenderers {
    private static final DependentDeferredRegister.BlockEntityRenderers RENDERERS =
            DependentDeferredRegister.createBlockEntityRenderers(TerraCore.MOD_ID);

    static {
        RENDERERS.registerRenderer(InstrumentContent.WEATHERVANE_ENTITY, WeathervaneRenderer::new);
    }

    private InstrumentRenderers() {
    }

    static void register(IEventBus modBus) {
        RENDERERS.register(modBus);
        modBus.addListener(InstrumentRenderers::registerLayers);
    }

    private static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(WeathervaneRenderer.ARROW, WeathervaneRenderer::createArrow);
    }
}
