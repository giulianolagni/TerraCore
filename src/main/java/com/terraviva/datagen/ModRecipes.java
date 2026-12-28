package com.terraviva.datagen;

import com.terraviva.TerraViva;
import com.terraviva.agriculture.AgricultureModule;
import com.terraviva.disaster.DisasterContent;
import com.terraviva.food.FoodContent;
import com.terraviva.forge.ForgeContent;
import com.terraviva.health.CanteenItem;
import com.terraviva.health.FilterWaterRecipe;
import com.terraviva.health.HealthContent;
import com.terraviva.health.WaterContent;
import com.terraviva.thermal.Insulation;
import com.terraviva.thermal.LineClothingRecipe;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.recipes.SpecialRecipeBuilder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

/** Receitas de fabricação, compostagem, fervura, filtragem e costura. */
final class ModRecipes extends RecipeProvider {
    private static final Insulation WOOL_LINING = new Insulation(3, -1);
    private static final Insulation REED_LINING = new Insulation(0, 2.5F);

    ModRecipes(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
        super(recipes, advancements, TerraViva.MOD_ID);
    }

    @Override
    protected void buildRecipes() {
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(Items.DRIED_KELP), RecipeCategory.MISC, CookingBookCategory.MISC, FoodContent.SALT, 0.1F, 200)
                .unlockedBy("has_dried_kelp", this.has(Items.DRIED_KELP)).save(this.output, id("salt_from_dried_kelp"));
        this.shaped(RecipeCategory.DECORATIONS, FoodContent.SALTING_BARREL)
                .pattern(" S ").pattern("SBS").pattern(" S ")
                .define('S', FoodContent.SALT).define('B', Items.BARREL)
                .unlockedBy("has_salt", this.has(FoodContent.SALT.get())).save(this.output, id("salting_barrel"));
        this.shaped(RecipeCategory.DECORATIONS, FoodContent.IMPROVED_SMOKER)
                .pattern("CCC").pattern("LSL").pattern("LFL")
                .define('C', Items.COPPER_INGOT).define('L', ItemTags.LOGS).define('S', Items.SMOKER).define('F', Items.CAMPFIRE)
                .unlockedBy("has_smoker", this.has(Items.SMOKER)).save(this.output, id("improved_smoker"));
        this.shaped(RecipeCategory.DECORATIONS, FoodContent.ICEBOX)
                .pattern("WIW").pattern("WBW").pattern("WIW")
                .define('W', ItemTags.WOOL).define('I', Items.IRON_INGOT).define('B', Items.BARREL)
                .unlockedBy("has_barrel", this.has(Items.BARREL)).save(this.output, id("icebox"));
        this.shaped(RecipeCategory.TOOLS, HealthContent.LEATHER_CANTEEN)
                .pattern(" S ").pattern("L L").pattern(" L ")
                .define('S', Items.STRING).define('L', Items.LEATHER)
                .unlockedBy("has_leather", this.has(Items.LEATHER)).save(this.output, id("leather_canteen"));
        this.shapeless(RecipeCategory.TOOLS, HealthContent.CHARCOAL_FILTER)
                .requires(Items.CHARCOAL, 2).requires(Items.SAND).requires(Items.GRAVEL).requires(this.tag(ItemTags.WOOL))
                .unlockedBy("has_charcoal", this.has(Items.CHARCOAL)).save(this.output, id("charcoal_filter"));

        this.shapeless(RecipeCategory.MISC, AgricultureModule.COMPOST, 2)
                .requires(Ingredient.of(FoodContent.SPOILED_FOOD.get(), Items.ROTTEN_FLESH), 3).requires(Items.DIRT)
                .group("compost").unlockedBy("has_spoiled_food", this.has(FoodContent.SPOILED_FOOD.get())).save(this.output, id("compost_from_spoiled_food"));
        this.shapeless(RecipeCategory.MISC, AgricultureModule.COMPOST)
                .requires(this.tag(Tags.Items.SEEDS), 2).requires(Items.BONE_MEAL).requires(Items.DIRT)
                .group("compost").unlockedBy("has_bone_meal", this.has(Items.BONE_MEAL)).save(this.output, id("compost_from_bone_meal"));
        this.shaped(RecipeCategory.DECORATIONS, ForgeContent.FORGE)
                .pattern("I I").pattern("BFB").pattern("BBB")
                .define('I', Items.IRON_INGOT).define('B', Items.BRICK).define('F', Items.FURNACE)
                .unlockedBy("has_brick", this.has(Items.BRICK)).save(this.output, id("forge"));
        this.shaped(RecipeCategory.DECORATIONS, ForgeContent.SHARPENING_WHEEL)
                .pattern(" O ").pattern("SOS").pattern("P P")
                .define('O', Items.STONE).define('S', Items.STICK).define('P', ItemTags.PLANKS)
                .unlockedBy("has_stone", this.has(Items.STONE)).save(this.output, id("sharpening_wheel"));
        this.shapeless(RecipeCategory.MISC, ForgeContent.QUENCHING_OIL)
                .requires(Items.GLASS_BOTTLE).requires(this.tag(Tags.Items.SEEDS), 4)
                .unlockedBy("has_forge", this.has(ForgeContent.FORGE.get())).save(this.output, id("quenching_oil"));
        this.shaped(RecipeCategory.TOOLS, DisasterContent.BAROMETER)
                .pattern(" C ").pattern("GWG").pattern(" C ")
                .define('C', Items.COPPER_INGOT).define('G', Items.GLASS_PANE).define('W', Items.WATER_BUCKET)
                .unlockedBy("has_copper", this.has(Items.COPPER_INGOT)).save(this.output, id("barometer"));
        this.shaped(RecipeCategory.REDSTONE, DisasterContent.WEATHER_STATION)
                .pattern(" F ").pattern("RBR").pattern("CCC")
                .define('F', Items.FEATHER).define('R', Items.REDSTONE).define('B', DisasterContent.BAROMETER).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_barometer", this.has(DisasterContent.BAROMETER.get())).save(this.output, id("weather_station"));
        this.shaped(RecipeCategory.REDSTONE, DisasterContent.LIGHTNING_CONDENSER)
                .pattern(" L ").pattern("AGA").pattern("CDC")
                .define('L', BlockItemTags.LIGHTNING_RODS.item()).define('A', Items.AMETHYST_SHARD).define('G', Items.GLASS)
                .define('C', Items.COPPER_INGOT).define('D', Items.DIAMOND)
                .unlockedBy("has_lightning_rod", this.has(BlockItemTags.LIGHTNING_RODS.item())).save(this.output, id("lightning_condenser"));
        this.shaped(RecipeCategory.COMBAT, DisasterContent.SNOW_BOOTS)
                .pattern("W W").pattern("LBL").pattern("SSS")
                .define('W', ItemTags.WOOL).define('L', Items.LEATHER).define('B', Items.LEATHER_BOOTS).define('S', Items.STRING)
                .unlockedBy("has_leather", this.has(Items.LEATHER)).save(this.output, id("snow_boots"));
        this.shaped(RecipeCategory.COMBAT, DisasterContent.SKIS)
                .pattern(" B ").pattern("I I").pattern("P P")
                .define('B', DisasterContent.SNOW_BOOTS).define('I', Items.IRON_INGOT).define('P', ItemTags.PLANKS)
                .unlockedBy("has_snow_boots", this.has(DisasterContent.SNOW_BOOTS.get())).save(this.output, id("skis"));

        SpecialRecipeBuilder.special(() -> new FilterWaterRecipe(Ingredient.of(HealthContent.CHARCOAL_FILTER.get())))
                .save(this.output, id("filter_water"));
        SpecialRecipeBuilder.special(() -> new LineClothingRecipe(this.tag(ItemTags.WOOL), WOOL_LINING)).save(this.output, id("wool_lining"));
        SpecialRecipeBuilder.special(() -> new LineClothingRecipe(Ingredient.of(Items.SUGAR_CANE), REED_LINING)).save(this.output, id("reed_lining"));

        for (int sips = 1; sips <= CanteenItem.CAPACITY; sips++) {
            this.boil("canteen_" + sips, HealthContent.LEATHER_CANTEEN.get(),
                    water(sips, false), water(sips, true));
        }
        DataComponentPatch bottle = DataComponentPatch.builder().set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER)).build();
        this.boil("water_bottle", Items.POTION, bottle, DataComponentPatch.builder()
                .set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER))
                .set(HealthContent.WATER_CONTENT.get(), new WaterContent(1, true)).build());
    }

    private static DataComponentPatch water(int sips, boolean purified) {
        return DataComponentPatch.builder().set(HealthContent.WATER_CONTENT.get(), new WaterContent(sips, purified)).build();
    }

    /** Ferve em fogueira, fornalha ou defumador, nos tempos usuais de cada um. */
    private void boil(String name, Item item, DataComponentPatch raw, DataComponentPatch boiled) {
        Ingredient ingredient = DataComponentIngredient.of(raw, item);
        ItemStackTemplate result = new ItemStackTemplate(item.builtInRegistryHolder(), 1, boiled);
        SimpleCookingRecipeBuilder.campfireCooking(ingredient, RecipeCategory.FOOD, result, 0, 600)
                .group("boil_water").unlockedBy("has_container", this.has(item)).save(this.output, id("boil_" + name + "_on_campfire"));
        SimpleCookingRecipeBuilder.smelting(ingredient, RecipeCategory.FOOD, CookingBookCategory.FOOD, result, 0, 200)
                .group("boil_water").unlockedBy("has_container", this.has(item)).save(this.output, id("boil_" + name + "_in_furnace"));
        SimpleCookingRecipeBuilder.smoking(ingredient, RecipeCategory.FOOD, result, 0, 100)
                .group("boil_water").unlockedBy("has_container", this.has(item)).save(this.output, id("boil_" + name + "_in_smoker"));
    }

    private static ResourceKey<Recipe<?>> id(String name) {
        return ResourceKey.create(Registries.RECIPE, TerraViva.id(name));
    }
}
