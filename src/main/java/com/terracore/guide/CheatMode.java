package com.terracore.guide;

import com.mojang.logging.LogUtils;
import com.terracore.config.ServerConfig;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

/** Pegar itens direto da lista do guia. Desligado por padrão. */
public final class CheatMode {
    private static final Logger LOGGER = LogUtils.getLogger();

    private CheatMode() {
    }

    /** Se o jogador pode pegar itens da lista. O cliente usa a mesma regra para mostrar o botão, e o servidor sempre a confere. */
    public static boolean isAllowed(Player player) {
        return ServerConfig.SPEC.isLoaded() && ServerConfig.INSTANCE.server.recipeGuideCheatMode.getAsBoolean() && !player.isSpectator()
                && (player.isCreative() || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER));
    }

    /** Devolve se o item foi entregue. */
    public static boolean give(ServerPlayer player, CheatItemPayload request) {
        Item item = request.item().value();
        if (!isAllowed(player) || item == Items.AIR || !item.isEnabled(player.level().enabledFeatures())) {
            return false;
        }
        ItemStack stack = new ItemStack(item);
        if (request.fullStack()) {
            stack.setCount(stack.getMaxStackSize());
        }
        LOGGER.info("{} took {} from the recipe guide", player.getGameProfile().name(), stack);
        player.getInventory().placeItemBackInInventory(stack, Prediction.SERVER_ONLY);
        return true;
    }
}
