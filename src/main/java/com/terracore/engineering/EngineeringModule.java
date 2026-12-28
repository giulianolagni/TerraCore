package com.terracore.engineering;

import com.terracore.core.HeatZones;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Liga o módulo de engenharia térmica ao jogo. */
public final class EngineeringModule {
    private EngineeringModule() {
    }

    public static void register(IEventBus modBus) {
        EngineeringContent.register(modBus);
        NeoForge.EVENT_BUS.addListener(HeatNetworks::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(HeatNetworks::onChunkUnload);
        NeoForge.EVENT_BUS.addListener(EngineeringModule::onServerStopped);
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        HeatNetworks.clear();
        HeatZones.clear();
    }
}
