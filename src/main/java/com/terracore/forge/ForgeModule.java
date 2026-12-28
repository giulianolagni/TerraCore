package com.terracore.forge;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

/** Liga o módulo de forja ao jogo: registros, caldeirões e efeitos sobre as ferramentas. */
public final class ForgeModule {
    private ForgeModule() {
    }

    public static void register(IEventBus modBus) {
        ForgeContent.register(modBus);
        modBus.addListener(Quenching::registerDispatcher);
        modBus.addListener(Quenching::registerInteractions);
        NeoForge.EVENT_BUS.addListener(ToolCare::onAttributes);
        NeoForge.EVENT_BUS.addListener(ToolCare::onBreakSpeed);
        NeoForge.EVENT_BUS.addListener(HotMetal::onPlayerTick);
    }
}
