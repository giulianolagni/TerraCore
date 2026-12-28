package com.terracore.food;

import com.terracore.config.ServerConfig;
import com.terracore.core.TerraCoreNetwork;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** Liga o módulo de alimentação ao jogo: registros, relógio da deterioração e os momentos em que a comida é atualizada. */
public final class FoodModule {
    private static final int INVENTORY_INTERVAL_TICKS = 100;
    private static final int SYNC_INTERVAL_TICKS = 200;

    private FoodModule() {
    }

    public static void register(IEventBus modBus) {
        FoodStacks.COMPONENTS.register(modBus);
        FoodContent.register(modBus);
        KitchenContent.register(modBus);
        Diet.ATTACHMENT_TYPES.register(modBus);
        modBus.addListener(FoodModule::registerDataMaps);
        modBus.addListener(FoodModule::registerPayloads);
        NeoForge.EVENT_BUS.addListener(FoodModule::onServerTick);
        NeoForge.EVENT_BUS.addListener(FoodModule::onServerStopped);
        NeoForge.EVENT_BUS.addListener(FoodModule::onLogin);
        NeoForge.EVENT_BUS.addListener(FoodModule::onContainerOpen);
        NeoForge.EVENT_BUS.addListener(FoodModule::onContainerClose);
        NeoForge.EVENT_BUS.addListener(FoodModule::onPickup);
        NeoForge.EVENT_BUS.addListener(FoodModule::onStacked);
        NeoForge.EVENT_BUS.addListener(FoodModule::onFinishUsing);
    }

    private static boolean isEnabled() {
        return ServerConfig.INSTANCE.food.isEnabled();
    }

    private static void registerDataMaps(RegisterDataMapTypesEvent event) {
        event.register(FoodStacks.SHELF_LIFE);
        event.register(IceboxBlockEntity.COOLANT);
        event.register(MealEffect.DATA_MAP);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar(TerraCoreNetwork.PROTOCOL_VERSION).playToClient(SpoilageClockPayload.TYPE, SpoilageClockPayload.STREAM_CODEC);
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        // O servidor efêmero do JUnit não tem Overworld.
        if (server.overworld() == null) {
            return;
        }
        SpoilageClock.tick(server);
        boolean sync = server.getTickCount() % SYNC_INTERVAL_TICKS == 0;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (isEnabled() && !player.isCreative() && (player.tickCount + player.getId()) % INVENTORY_INTERVAL_TICKS == 0) {
                FoodStorage.refreshInventory(player);
            }
            if (sync) {
                sendClock(player);
            }
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        SpoilageClock.reset();
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        sendClock(event.getEntity());
    }

    private static void sendClock(ServerPlayer player) {
        if (player.connection.hasChannel(SpoilageClockPayload.TYPE)) {
            PacketDistributor.sendToPlayer(player, new SpoilageClockPayload(SpoilageClock.now(player.level())));
        }
    }

    private static void onContainerOpen(PlayerContainerEvent.Open event) {
        if (isEnabled()) {
            FoodStorage.refreshMenu(event.getContainer());
        }
    }

    private static void onContainerClose(PlayerContainerEvent.Close event) {
        if (isEnabled()) {
            FoodStorage.refreshMenu(event.getContainer());
        }
    }

    /** Iguala a comida do chão à que o jogador já tem, para que o jogo as junte. */
    private static void onPickup(ItemEntityPickupEvent.Pre event) {
        Player player = event.getPlayer();
        ItemStack found = event.getItemEntity().getItem();
        if (player.level().isClientSide() || player.isCreative() || event.getItemEntity().hasPickUpDelay() || !isEnabled()
                || !FoodStacks.isPerishable(found)) {
            return;
        }
        long now = SpoilageClock.now(player.level());
        FoodStacks.setRate(found, FoodStorage.Place.carried().rateOf(found), now);
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack carried = inventory.getItem(slot);
            if (carried.getCount() < carried.getMaxStackSize() && FoodStacks.isSameFood(found, carried)) {
                FoodStacks.equalizeSimilar(List.of(carried, found), now);
            }
        }
    }

    /** Ao clicar com uma pilha sobre outra do mesmo alimento, junta as duas com a idade média. */
    private static void onStacked(ItemStackedOnOtherEvent event) {
        ItemStack carried = event.getCarriedItem();
        ItemStack target = event.getStackedOnItem();
        if (isEnabled() && target.getCount() < target.getMaxStackSize() && FoodStacks.isSameFood(carried, target)
                && event.getSlot().mayPlace(carried)) {
            FoodStacks.equalize(target, carried, SpoilageClock.now(event.getPlayer().level()));
        }
    }

    private static void onFinishUsing(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Diet.onMeal(player, event.getItem());
        }
    }
}
