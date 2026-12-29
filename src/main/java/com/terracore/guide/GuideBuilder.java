package com.terracore.guide;

import com.mojang.logging.LogUtils;
import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.food.PreparationMethod;
import com.terracore.food.PreparationRecipe;
import com.terracore.health.FilterWaterRecipe;
import com.terracore.health.HealthContent;
import com.terracore.health.WaterContent;
import com.terracore.thermal.Clothing;
import com.terracore.thermal.LineClothingRecipe;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.context.ContextMap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.FurnaceRecipeDisplay;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapedCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import net.minecraft.world.item.crafting.display.SmithingRecipeDisplay;
import net.minecraft.world.item.crafting.display.StonecutterRecipeDisplay;
import org.slf4j.Logger;

/**
 * Monta o índice no servidor, o único lado que conhece as receitas. As do jogo e as de outros mods vêm da forma como elas
 * próprias se mostram; as mecânicas do TerraCore, das tags e dos data maps que o jogo usa. Um módulo desligado não aparece.
 */
public final class GuideBuilder {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final Map<RecipeType<?>, GuideCategory> COOKING = Map.of(RecipeType.SMELTING, GuideCategory.SMELTING, RecipeType.BLASTING,
            GuideCategory.BLASTING, RecipeType.SMOKING, GuideCategory.SMOKING, RecipeType.CAMPFIRE_COOKING, GuideCategory.CAMPFIRE);

    private final ServerLevel level;
    private final ContextMap context;
    private final List<GuideRecipe> recipes = new ArrayList<>();

    private GuideBuilder(ServerLevel level) {
        this.level = level;
        this.context = SlotDisplayContext.fromLevel(level);
    }

    public static List<GuideRecipe> build(ServerLevel level) {
        GuideBuilder builder = new GuideBuilder(level);
        level.recipeAccess().getRecipes().stream().sorted(Comparator.comparing(holder -> holder.id().identifier())).forEach(builder::addSafely);
        if (ServerConfig.INSTANCE.food.isEnabled()) {
            FoodGuide.add(builder, level);
        }
        if (ServerConfig.INSTANCE.forge.isEnabled()) {
            ForgeGuide.add(builder);
        }
        if (ServerConfig.INSTANCE.agriculture.isEnabled()) {
            CropGuide.add(builder, level);
        }
        return builder.recipes;
    }

    /** Uma receita quebrada de outro mod não pode impedir ninguém de entrar no mundo. */
    private void addSafely(RecipeHolder<?> holder) {
        try {
            this.add(holder.id().identifier(), holder.value());
        } catch (RuntimeException exception) {
            LOGGER.warn("Recipe {} was left out of the recipe guide", holder.id().identifier(), exception);
        }
    }

    private void add(Identifier id, Recipe<?> recipe) {
        switch (recipe) {
            case PreparationRecipe preparation -> this.addPreparation(id, preparation);
            case LineClothingRecipe lining -> this.addLining(id, lining);
            case FilterWaterRecipe filter -> this.addFilter(id, filter);
            default -> {
                for (RecipeDisplay display : recipe.display()) {
                    if (display.isEnabled(this.level.enabledFeatures())) {
                        this.addDisplay(id, recipe, display);
                    }
                }
            }
        }
    }

    private void addDisplay(Identifier id, Recipe<?> recipe, RecipeDisplay display) {
        boolean transferable = recipe.getType() == RecipeType.CRAFTING && !recipe.isSpecial() && !recipe.placementInfo().isImpossibleToPlace();
        switch (display) {
            case ShapedCraftingRecipeDisplay shaped -> {
                var page = GuideRecipe.of(id, GuideCategory.CRAFTING).shape(shaped.width(), shaped.height()).transferable(transferable);
                shaped.ingredients().forEach(slot -> page.input(this.resolve(slot)));
                this.add(page.output(this.resolve(shaped.result())));
            }
            case ShapelessCraftingRecipeDisplay shapeless -> {
                var page = GuideRecipe.of(id, GuideCategory.CRAFTING).transferable(transferable);
                shapeless.ingredients().forEach(slot -> page.input(this.resolve(slot)));
                this.add(page.output(this.resolve(shapeless.result())));
            }
            case FurnaceRecipeDisplay furnace when COOKING.containsKey(recipe.getType()) ->
                    this.add(GuideRecipe.of(id, COOKING.get(recipe.getType())).input(this.resolve(furnace.ingredient()))
                            .output(this.resolve(furnace.result())).ticks(furnace.duration()).experience(furnace.experience()));
            case StonecutterRecipeDisplay stonecutter -> this.add(GuideRecipe.of(id, GuideCategory.STONECUTTING)
                    .input(this.resolve(stonecutter.input())).output(this.resolve(stonecutter.result())));
            case SmithingRecipeDisplay smithing -> this.add(GuideRecipe.of(id, GuideCategory.SMITHING).input(this.resolve(smithing.template()))
                    .input(this.resolve(smithing.base())).input(this.resolve(smithing.addition())).output(this.resolve(smithing.result())));
            // Um formato de outro mod, que só a tela dele sabe desenhar.
            default -> {
            }
        }
    }

    private Stream<ItemStack> resolve(SlotDisplay slot) {
        return slot.resolveForStacks(this.context).stream();
    }

    /** Guarda a página, se as tags dela não estiverem vazias. */
    void add(GuideRecipe.Builder page) {
        if (page.hasInput() && page.hasOutput()) {
            this.recipes.add(page.build());
        }
    }

    /** Uma página que só explica o que se faz com o item, sem resultado. */
    void addUse(GuideRecipe.Builder page) {
        this.recipes.add(page.build());
    }

    static Stream<ItemStack> tagged(TagKey<Item> tag) {
        return StreamSupport.stream(BuiltInRegistries.ITEM.getTagOrEmpty(tag).spliterator(), false).map(ItemStack::new);
    }

    private static Stream<ItemStack> stacks(Ingredient ingredient) {
        return ingredient.items().map(ItemStack::new);
    }

    /** Nome da página de uma mecânica: o que é feito e com qual item. */
    static Identifier pageId(String mechanic, ItemStack stack) {
        Identifier item = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return TerraCore.id(mechanic + "/" + item.getNamespace() + "/" + item.getPath());
    }

    private void addPreparation(Identifier id, PreparationRecipe recipe) {
        var food = ServerConfig.INSTANCE.food;
        if (!food.isEnabled()) {
            return;
        }
        boolean fermenting = recipe.method() == PreparationMethod.FERMENTING;
        double speed = fermenting ? food.fermentationSpeedMultiplier.getAsDouble() : 1;
        var page = GuideRecipe.of(id, fermenting ? GuideCategory.FERMENTATION : GuideCategory.IRON_POT)
                .ticks(speed > 0 ? (int) Math.ceil(recipe.time() / speed) : 0);
        recipe.ingredients().forEach(ingredient -> page.input(stacks(ingredient)));
        page.input(stacks(recipe.container()).map(stack -> stack.copyWithCount(recipe.result().count()))).output(recipe.result().create());
        page.note(Component.translatable(switch (recipe.method()) {
            case HOT -> "terracore.guide.note.needs_fire";
            case COLD -> "terracore.guide.note.away_from_fire";
            case FERMENTING -> "terracore.guide.note.fermentation";
        }));
        this.add(page);
    }

    private void addLining(Identifier id, LineClothingRecipe recipe) {
        this.add(GuideRecipe.of(id, GuideCategory.CRAFTING).input(tagged(Clothing.LINABLE)).input(stacks(recipe.lining()))
                .output(tagged(Clothing.LINABLE).peek(stack -> stack.set(Clothing.LINING.get(), recipe.insulation()))));
    }

    private void addFilter(Identifier id, FilterWaterRecipe recipe) {
        ItemStack canteen = new ItemStack(HealthContent.LEATHER_CANTEEN.get());
        canteen.set(HealthContent.WATER_CONTENT.get(), new WaterContent(1, false));
        List<ItemStack> raw = List.of(canteen, PotionContents.createItemStack(Items.POTION, Potions.WATER));
        this.add(GuideRecipe.of(id, GuideCategory.CRAFTING).input(raw.stream()).input(stacks(recipe.filter())).output(raw.stream().map(ItemStack::copy)
                .peek(stack -> stack.set(HealthContent.WATER_CONTENT.get(), WaterContent.of(stack).treated()))));
    }
}
