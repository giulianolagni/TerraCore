package com.terracore.expedition;

import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Liga o módulo de expedições ao jogo. */
public final class ExpeditionModule {
    /** Antes de seguir o dono e de brigar, depois de nadar e de sentar. */
    private static final int PULL_PRIORITY = 3;

    private ExpeditionModule() {
    }

    public static void register(IEventBus modBus) {
        ExpeditionContent.register(modBus);
        NeoForge.EVENT_BUS.addListener(ExpeditionModule::onJoinLevel);
    }

    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof PathfinderMob animal && animal.is(CargoSled.PULLERS)) {
            animal.goalSelector.addGoal(PULL_PRIORITY, new PullSledGoal(animal));
        }
    }
}
