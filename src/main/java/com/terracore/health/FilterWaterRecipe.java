package com.terracore.health;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Filtra a água de um cantil ou garrafa. O filtro volta para a grade com um uso a menos. */
public final class FilterWaterRecipe extends CustomRecipe {
    static final MapCodec<FilterWaterRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC.fieldOf("filter").forGetter(recipe -> recipe.filter)
    ).apply(instance, FilterWaterRecipe::new));

    static final StreamCodec<RegistryFriendlyByteBuf, FilterWaterRecipe> STREAM_CODEC =
            Ingredient.CONTENTS_STREAM_CODEC.map(FilterWaterRecipe::new, recipe -> recipe.filter);

    private final Ingredient filter;

    public FilterWaterRecipe(Ingredient filter) {
        this.filter = filter;
    }

    /** O que serve de filtro, para o guia de receitas. */
    public Ingredient filter() {
        return this.filter;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return input.ingredientCount() == 2 && !findRawWater(input).isEmpty() && input.items().stream().anyMatch(this.filter::test);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack result = findRawWater(input).copyWithCount(1);
        result.set(HealthContent.WATER_CONTENT.get(), WaterContent.of(result).treated());
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (this.filter.test(stack) && stack.getDamageValue() + 1 < stack.getMaxDamage()) {
                ItemStack worn = stack.copyWithCount(1);
                worn.setDamageValue(stack.getDamageValue() + 1);
                remaining.set(slot, worn);
            }
        }
        return remaining;
    }

    private static ItemStack findRawWater(CraftingInput input) {
        return input.items().stream().filter(stack -> WaterContent.of(stack).isRaw()).findFirst().orElse(ItemStack.EMPTY);
    }

    @Override
    public RecipeSerializer<FilterWaterRecipe> getSerializer() {
        return HealthContent.FILTER_WATER.get();
    }
}
