package com.terracore.livestock;

import com.terracore.config.ServerConfig;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Liga o módulo de rebanho ao jogo. O estresse para a procriação, o leite, os ovos e a lã, esta em {@code SheepMixin}. */
public final class LivestockModule {
    /** Depois de fugir, acasalar e seguir comida, e antes de seguir os pais e se abrigar. */
    private static final int FEED_PRIORITY = 4;

    private LivestockModule() {
    }

    public static void register(IEventBus modBus) {
        LivestockContent.register(modBus);
        Livestock.ATTACHMENT_TYPES.register(modBus);
        NeoForge.EVENT_BUS.addListener(LivestockModule::onJoinLevel);
        NeoForge.EVENT_BUS.addListener(LivestockModule::onEntityTick);
        NeoForge.EVENT_BUS.addListener(LivestockModule::onInteract);
        NeoForge.EVENT_BUS.addListener(LivestockModule::onBreed);
    }

    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Animal animal && animal.is(Livestock.LIVESTOCK)) {
            animal.goalSelector.addGoal(FEED_PRIORITY, new FeedAtTroughGoal(animal));
        }
    }

    /** Cada animal é avaliado no próprio intervalo, defasado dos demais. Desligar o módulo também passa por aqui e o recupera. */
    private static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof Animal animal) || !(animal.level() instanceof ServerLevel level)) {
            return;
        }
        if (animal instanceof Chicken chicken && Livestock.isStressed(chicken)) {
            // Devolve o tick que o jogo descontou da espera pelo próximo ovo.
            chicken.eggTime++;
        }
        int interval = ServerConfig.INSTANCE.livestock.updateIntervalTicks.getAsInt();
        if ((level.getGameTime() + animal.getId()) % interval != 0 || !animal.is(Livestock.LIVESTOCK)) {
            return;
        }
        Livestock.update(level, animal);
        if (Livestock.isStressed(animal)) {
            animal.resetLove();
            level.sendParticles(ParticleTypes.SNOWFLAKE, animal.getX(), animal.getY(0.7), animal.getZ(), 6,
                    animal.getBbWidth() / 2, animal.getBbHeight() / 4, animal.getBbWidth() / 2, 0.01);
        }
    }

    /** Roda nos dois lados, para o cliente não trocar o balde ou a comida por conta própria. */
    private static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Entity target = event.getTarget();
        if (!(target instanceof Animal animal) || !Livestock.isStressed(animal)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        String message;
        if (givesMilk(animal, stack)) {
            message = "terracore.livestock.no_milk";
        } else if (animal.getAge() == 0 && animal.isFood(stack)) {
            message = "terracore.livestock.no_breeding";
        } else {
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        if (!event.getLevel().isClientSide()) {
            event.getEntity().sendOverlayMessage(Component.translatable(message, animal.getDisplayName()));
        }
    }

    private static boolean givesMilk(Animal animal, ItemStack stack) {
        if (animal.isBaby()) {
            return false;
        }
        return stack.is(Items.BUCKET) && (animal instanceof AbstractCow || animal instanceof Goat)
                || stack.is(Items.BOWL) && animal instanceof MushroomCow;
    }

    /** Cobre os casais formados antes do frio e os que outros mods juntam. */
    private static void onBreed(BabyEntitySpawnEvent event) {
        if (Livestock.isStressed(event.getParentA()) || Livestock.isStressed(event.getParentB())) {
            event.setCanceled(true);
        }
    }
}
