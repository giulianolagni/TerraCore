package com.terraviva.client;

import com.terraviva.config.ServerConfig;
import com.terraviva.health.DrinkWaterPayload;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Agachado e de mãos vazias, clicar na água pede ao servidor para beber. */
final class HandDrinking {
    private HandDrinking() {
    }

    static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
        if (event.getHand() == InteractionHand.MAIN_HAND) {
            tryDrink(event.getEntity());
        }
    }

    /** A mira do jogo atravessa a água e acerta o fundo; por isso o clique em bloco também conta. */
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide() && event.getHand() == InteractionHand.MAIN_HAND && tryDrink(event.getEntity())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private static boolean tryDrink(Player player) {
        if (!player.isShiftKeyDown() || !player.getMainHandItem().isEmpty() || !ServerConfig.INSTANCE.health.isEnabled()) {
            return false;
        }
        BlockHitResult hit = Item.getPlayerPOVHitResult(player.level(), player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK || !player.level().getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
            return false;
        }
        ClientPacketDistributor.sendToServer(new DrinkWaterPayload());
        return true;
    }
}
