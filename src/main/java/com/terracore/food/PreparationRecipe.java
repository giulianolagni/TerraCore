package com.terracore.food;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/**
 * Receita da panela de ferro ou do barril de fermentação.
 *
 * @param ingredients um por unidade, em qualquer ordem
 * @param container   onde se serve; gasta um para cada item do resultado
 * @param time        duração em ticks
 */
public record PreparationRecipe(PreparationMethod method, List<Ingredient> ingredients, Ingredient container, int time, ItemStackTemplate result)
        implements Recipe<PreparationRecipe.Input> {
    private static final int MAX_INGREDIENTS = 6;

    static final MapCodec<PreparationRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            PreparationMethod.CODEC.fieldOf("method").forGetter(PreparationRecipe::method),
            Ingredient.CODEC.listOf(1, MAX_INGREDIENTS).fieldOf("ingredients").forGetter(PreparationRecipe::ingredients),
            Ingredient.CODEC.fieldOf("container").forGetter(PreparationRecipe::container),
            ExtraCodecs.POSITIVE_INT.fieldOf("time").forGetter(PreparationRecipe::time),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(PreparationRecipe::result)
    ).apply(instance, PreparationRecipe::new));

    static final StreamCodec<RegistryFriendlyByteBuf, PreparationRecipe> STREAM_CODEC = StreamCodec.composite(
            PreparationMethod.STREAM_CODEC, PreparationRecipe::method,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list(MAX_INGREDIENTS)), PreparationRecipe::ingredients,
            Ingredient.CONTENTS_STREAM_CODEC, PreparationRecipe::container,
            ByteBufCodecs.VAR_INT, PreparationRecipe::time,
            ItemStackTemplate.STREAM_CODEC, PreparationRecipe::result,
            PreparationRecipe::new);

    /** O que está nos espaços de ingredientes, e os métodos que o bloco permite. */
    public record Input(Set<PreparationMethod> methods, List<ItemStack> items) implements RecipeInput {
        @Override
        public ItemStack getItem(int index) {
            return this.items.get(index);
        }

        @Override
        public int size() {
            return this.items.size();
        }
    }

    @Override
    public boolean matches(Input input, Level level) {
        return input.methods.contains(this.method) && this.portions(input) != null;
    }

    /** Itens gastos de cada espaço, ou nulo se os ingredientes não são os desta receita. */
    int @Nullable [] portions(Input input) {
        int[] available = input.items.stream().mapToInt(ItemStack::getCount).toArray();
        return Portions.assign(this.ingredients.size(), available, (unit, slot) -> this.ingredients.get(unit).test(input.items.get(slot)));
    }

    @Override
    public ItemStack assemble(Input input) {
        return this.result.create();
    }

    /** O livro de receitas do jogo só conhece as próprias bancadas; o almanaque lista estas. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CAMPFIRE;
    }

    @Override
    public RecipeSerializer<PreparationRecipe> getSerializer() {
        return KitchenContent.PREPARATION_SERIALIZER.get();
    }

    @Override
    public RecipeType<PreparationRecipe> getType() {
        return KitchenContent.PREPARATION.get();
    }
}
