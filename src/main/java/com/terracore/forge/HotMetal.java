package com.terracore.forge;

import com.terracore.config.ServerConfig;
import com.terracore.core.Hardship;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Metal quente nas mãos: queima quem o segura sem proteção e perde o componente ao esfriar. */
public final class HotMetal {
    private static final int INTERVAL_TICKS = 40;
    private static final double BURN_DAMAGE = 1;

    private HotMetal() {
    }

    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && (player.tickCount + player.getId()) % INTERVAL_TICKS == 0) {
            update(player);
        }
    }

    /** Esquece o calor das peças que esfriaram e queima as mãos do jogador. */
    public static void update(ServerPlayer player) {
        long now = player.level().getGameTime();
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.has(ForgeContent.METAL_HEAT.get()) && MetalHeat.celsius(stack, now) < ForgeMath.COLD_CELSIUS) {
                MetalHeat.clear(stack);
            }
        }
        var config = ServerConfig.INSTANCE.forge;
        if (config.isEnabled() && config.hotItemBurnsEnabled.getAsBoolean() && Hardship.appliesTo(player)
                && (burns(player.getMainHandItem(), player.getOffhandItem(), now) || burns(player.getOffhandItem(), player.getMainHandItem(), now))
                && !player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            Hardship.hurt(player, Hardship.HOT_METAL, BURN_DAMAGE);
        }
    }

    /** Couro na outra mão protege. */
    private static boolean burns(ItemStack held, ItemStack otherHand, long now) {
        return held.has(ForgeContent.METAL_HEAT.get()) && MetalHeat.celsius(held, now) >= ForgeMath.BURN_CELSIUS
                && !otherHand.is(ForgeContent.HAND_PROTECTION);
    }

    /** Temperatura com a cor do metal e, no ponto certo, o aviso de que já pode ser temperado. */
    public static Component describe(float celsius) {
        boolean ready = celsius >= ForgeMath.QUENCH_CELSIUS;
        ChatFormatting color = ready ? ChatFormatting.GOLD : celsius >= ForgeMath.BURN_CELSIUS ? ChatFormatting.RED : ChatFormatting.DARK_RED;
        MutableComponent text = Component.translatable("terracore.metal.heat", Math.round(celsius)).withStyle(color);
        return ready ? text.append(" ").append(Component.translatable("terracore.metal.ready")) : text;
    }
}
