package com.terracore.thermal;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terracore.TerraCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Costura um forro em uma peça de armadura, que mantém encantamentos, dano e nome. Cada peça aceita um só forro. */
public final class LineClothingRecipe extends CustomRecipe {
    static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, TerraCore.MOD_ID);

    private static final MapCodec<LineClothingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Ingredient.CODEC.fieldOf("lining").forGetter(recipe -> recipe.lining),
            Insulation.CODEC.fieldOf("insulation").forGetter(recipe -> recipe.insulation)
    ).apply(instance, LineClothingRecipe::new));

    private static final StreamCodec<RegistryFriendlyByteBuf, LineClothingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.lining,
            Insulation.STREAM_CODEC, recipe -> recipe.insulation,
            LineClothingRecipe::new);

    private static final Supplier<RecipeSerializer<LineClothingRecipe>> SERIALIZER =
            SERIALIZERS.register("line_clothing", () -> new RecipeSerializer<>(CODEC, STREAM_CODEC));

    private final Ingredient lining;
    private final Insulation insulation;

    public LineClothingRecipe(Ingredient lining, Insulation insulation) {
        this.lining = lining;
        this.insulation = insulation;
    }

    /** O que serve de forro, para o guia de receitas. */
    public Ingredient lining() {
        return this.lining;
    }

    public Insulation insulation() {
        return this.insulation;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return input.ingredientCount() == 2 && !findClothing(input).isEmpty()
                && input.items().stream().anyMatch(this.lining::test);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        ItemStack result = findClothing(input).copyWithCount(1);
        result.set(Clothing.LINING.get(), this.insulation);
        return result;
    }

    private static ItemStack findClothing(CraftingInput input) {
        return input.items().stream()
                .filter(stack -> stack.is(Clothing.LINABLE) && !stack.has(Clothing.LINING.get()))
                .findFirst().orElse(ItemStack.EMPTY);
    }

    @Override
    public RecipeSerializer<LineClothingRecipe> getSerializer() {
        return SERIALIZER.get();
    }
}
