package com.terracore.guide;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.StackedItemContents;
import net.minecraft.world.inventory.AbstractCraftingMenu;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.gamerules.GameRules;
import org.jspecify.annotations.Nullable;

/** Preenche a bancada aberta com os itens do jogador, pelo mesmo caminho do livro de receitas do jogo. */
public final class RecipeTransfer {
    private RecipeTransfer() {
    }

    /** Devolve se a bancada foi preenchida. Um pedido inválido ou sem os ingredientes não mexe em nada. */
    public static boolean fill(ServerPlayer player, TransferRecipePayload request) {
        if (player.isSpectator() || player.containerMenu.containerId != request.containerId()
                || !(player.containerMenu instanceof AbstractCraftingMenu menu) || !menu.stillValid(player)) {
            return false;
        }
        ServerLevel level = player.level();
        @Nullable RecipeHolder<?> holder = level.recipeAccess().byKey(ResourceKey.create(Registries.RECIPE, request.recipe())).orElse(null);
        if (holder == null || !isPlaceable(holder.value(), menu.getGridWidth(), menu.getGridHeight()) || !isUnlocked(player, holder)) {
            return false;
        }
        // Sem os ingredientes o jogo esvaziaria a bancada, o que ele só faz para mostrar a receita em transparência.
        StackedItemContents available = new StackedItemContents();
        player.getInventory().fillStackedContents(available);
        menu.fillCraftSlotsStackedContents(available);
        if (!available.canCraft(holder.value(), null)) {
            return false;
        }
        player.resetLastActionTime();
        menu.handlePlacement(request.max(), player.isCreative(), holder, level, player.getInventory());
        return true;
    }

    private static boolean isPlaceable(Recipe<?> recipe, int gridWidth, int gridHeight) {
        if (!(recipe instanceof CraftingRecipe) || recipe.isSpecial() || recipe.placementInfo().isImpossibleToPlace()) {
            return false;
        }
        return recipe instanceof ShapedRecipe shaped ? shaped.getWidth() <= gridWidth && shaped.getHeight() <= gridHeight
                : recipe.placementInfo().ingredients().size() <= gridWidth * gridHeight;
    }

    private static boolean isUnlocked(ServerPlayer player, RecipeHolder<?> recipe) {
        return !player.level().getGameRules().get(GameRules.LIMITED_CRAFTING) || player.getRecipeBook().contains(recipe.id());
    }
}
