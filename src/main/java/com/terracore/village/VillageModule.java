package com.terracore.village;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

/** Liga o módulo de vilas ao jogo. O abrigo e o desconto entram no aldeão pelo {@code VillagerMixin}. */
public final class VillageModule {
    private VillageModule() {
    }

    public static void register(IEventBus modBus) {
        WeatherShelter.ACTIVITIES.register(modBus);
        SeasonalTrades.ATTACHMENT_TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener(SeasonalTrades::onInteract);
        NeoForge.EVENT_BUS.addListener(WinterGuardian::onPlayerTick);
    }
}
