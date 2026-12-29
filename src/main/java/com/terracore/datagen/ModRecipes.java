package com.terracore.datagen;

import com.terracore.TerraCore;
import com.terracore.agriculture.AgricultureModule;
import com.terracore.almanac.AlmanacModule;
import com.terracore.atlas.AtlasModule;
import com.terracore.core.CryogenicCore;
import com.terracore.disaster.DisasterContent;
import com.terracore.ecology.FloraContent;
import com.terracore.engineering.EngineeringContent;
import com.terracore.expedition.ExpeditionContent;
import com.terracore.food.FoodContent;
import com.terracore.food.FoodTags;
import com.terracore.food.KitchenContent;
import com.terracore.food.PreparationMethod;
import com.terracore.food.PreparationRecipe;
import com.terracore.forge.ForgeContent;
import com.terracore.health.CanteenItem;
import com.terracore.health.FilterWaterRecipe;
import com.terracore.health.HealthContent;
import com.terracore.health.WaterContent;
import com.terracore.instrument.InstrumentContent;
import com.terracore.livestock.LivestockContent;
import com.terracore.shelter.ShelterContent;
import com.terracore.thermal.ClimateSuit;
import com.terracore.thermal.ClothingContent;
import com.terracore.thermal.Insulation;
import com.terracore.thermal.LineClothingRecipe;
import java.util.List;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.recipes.SpecialRecipeBuilder;
import net.minecraft.data.recipes.TransmuteRecipeBuilder;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockItemTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Unit;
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
import net.neoforged.neoforge.registries.DeferredItem;

/** Receitas de fabricação, compostagem, fervura, filtragem, costura, panela e fermentação. */
final class ModRecipes extends RecipeProvider {
    private static final Insulation WOOL_LINING = new Insulation(3, -1);
    private static final Insulation REED_LINING = new Insulation(0, 2.5F);

    ModRecipes(BootstrapContext<Recipe<?>> recipes, BootstrapContext<Advancement> advancements) {
        super(recipes, advancements, TerraCore.MOD_ID);
    }

    @Override
    protected void buildRecipes() {
        this.shapeless(RecipeCategory.TOOLS, AlmanacModule.ALMANAC)
                .requires(Items.BOOK).requires(this.tag(ItemTags.COALS)).requires(this.tag(Tags.Items.SEEDS))
                .unlockedBy("has_book", this.has(Items.BOOK)).save(this.output, id("almanac"));
        this.shapeless(RecipeCategory.TOOLS, AtlasModule.CARTOGRAPHER_COMPASS)
                .requires(Items.PAPER).requires(this.tag(Tags.Items.INGOTS_COPPER)).requires(Items.IRON_NUGGET)
                .unlockedBy("has_paper", this.has(Items.PAPER)).save(this.output, id("cartographer_compass"));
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
        this.shaped(RecipeCategory.DECORATIONS, InstrumentContent.WEATHERVANE)
                .pattern("CCF").pattern(" S ").pattern(" C ")
                .define('C', Items.COPPER_INGOT).define('F', Items.FEATHER).define('S', Items.STICK)
                .unlockedBy("has_copper", this.has(Items.COPPER_INGOT)).save(this.output, id("weathervane"));
        this.shaped(RecipeCategory.DECORATIONS, InstrumentContent.WALL_CALENDAR)
                .pattern("SRS").pattern("PIP").pattern("PPP")
                .define('S', Items.STICK).define('R', Items.STRING).define('P', Items.PAPER).define('I', Items.INK_SAC)
                .unlockedBy("has_paper", this.has(Items.PAPER)).save(this.output, id("wall_calendar"));
        this.shaped(RecipeCategory.REDSTONE, InstrumentContent.WALL_THERMOMETER)
                .pattern("PGP").pattern("PRP").pattern("PCP")
                .define('P', ItemTags.PLANKS).define('G', Items.GLASS_PANE).define('R', Items.REDSTONE).define('C', Items.COPPER_INGOT)
                .unlockedBy("has_redstone", this.has(Items.REDSTONE)).save(this.output, id("wall_thermometer"));
        this.shaped(RecipeCategory.REDSTONE, DisasterContent.LIGHTNING_CONDENSER)
                .pattern(" L ").pattern("AGA").pattern("CDC")
                .define('L', BlockItemTags.LIGHTNING_RODS.item()).define('A', Items.AMETHYST_SHARD).define('G', Items.GLASS)
                .define('C', Items.COPPER_INGOT).define('D', Items.DIAMOND)
                .unlockedBy("has_lightning_rod", this.has(BlockItemTags.LIGHTNING_RODS.item())).save(this.output, id("lightning_condenser"));
        this.shaped(RecipeCategory.DECORATIONS, LivestockContent.HAY_TROUGH)
                .pattern("S S").pattern("SWS").pattern("L L")
                .define('S', ItemTags.WOODEN_SLABS).define('W', Items.WHEAT).define('L', Items.STICK)
                .unlockedBy("has_wheat", this.has(Items.WHEAT)).save(this.output, id("hay_trough"));
        this.shaped(RecipeCategory.COMBAT, DisasterContent.SNOW_BOOTS)
                .pattern("W W").pattern("LBL").pattern("SSS")
                .define('W', ItemTags.WOOL).define('L', Items.LEATHER).define('B', Items.LEATHER_BOOTS).define('S', Items.STRING)
                .unlockedBy("has_leather", this.has(Items.LEATHER)).save(this.output, id("snow_boots"));
        this.shaped(RecipeCategory.COMBAT, DisasterContent.SKIS)
                .pattern(" B ").pattern("I I").pattern("P P")
                .define('B', DisasterContent.SNOW_BOOTS).define('I', Items.IRON_INGOT).define('P', ItemTags.PLANKS)
                .unlockedBy("has_snow_boots", this.has(DisasterContent.SNOW_BOOTS.get())).save(this.output, id("skis"));

        this.shapeless(RecipeCategory.MISC, ClothingContent.FUR_PELT, 2)
                .requires(Ingredient.of(Items.LEATHER, Items.RABBIT_HIDE)).requires(this.tag(ItemTags.WOOL))
                .unlockedBy("has_leather", this.has(Items.LEATHER)).save(this.output, id("fur_pelt"));
        this.shapeless(RecipeCategory.MISC, ClothingContent.LINEN_CLOTH, 3)
                .requires(Items.WHEAT, 3).requires(Items.STRING)
                .unlockedBy("has_wheat", this.has(Items.WHEAT)).save(this.output, id("linen_cloth"));
        this.armorSet(ClothingContent.FUR_SET, ClothingContent.FUR_PELT.get());
        this.armorSet(ClothingContent.LINEN_SET, ClothingContent.LINEN_CLOTH.get());
        this.climatePiece(ClothingContent.CLIMATE_HELMET, Items.IRON_HELMET, Items.GLASS_PANE);
        this.climatePiece(ClothingContent.CLIMATE_CHESTPLATE, Items.IRON_CHESTPLATE, Items.BLAZE_ROD);
        this.climatePiece(ClothingContent.CLIMATE_LEGGINGS, Items.IRON_LEGGINGS, Items.REDSTONE);
        this.climatePiece(ClothingContent.CLIMATE_BOOTS, Items.IRON_BOOTS, Items.REDSTONE);
        this.shaped(RecipeCategory.TOOLS, ShelterContent.PORTABLE_TENT_ITEM)
                .pattern("CCC").pattern("CSC").pattern("T T")
                .define('C', ClothingContent.LINEN_CLOTH).define('S', Items.STRING).define('T', Items.STICK)
                .unlockedBy("has_linen_cloth", this.has(ClothingContent.LINEN_CLOTH.get())).save(this.output, id("portable_tent"));
        this.shaped(RecipeCategory.DECORATIONS, EngineeringContent.REINFORCED_CAMPFIRE)
                .pattern(" I ").pattern("SCS").pattern("SSS")
                .define('I', Items.IRON_INGOT).define('S', Items.COBBLESTONE).define('C', Items.CAMPFIRE)
                .unlockedBy("has_campfire", this.has(Items.CAMPFIRE)).save(this.output, id("reinforced_campfire"));
        this.shaped(RecipeCategory.DECORATIONS, EngineeringContent.BRICK_OVEN)
                .pattern("BBB").pattern("BFB").pattern("BBB")
                .define('B', Items.BRICK).define('F', Items.FURNACE)
                .unlockedBy("has_brick", this.has(Items.BRICK)).save(this.output, id("brick_oven"));
        this.shaped(RecipeCategory.DECORATIONS, FoodContent.THERMAL_BARREL)
                .pattern("WCW").pattern("CBC").pattern("WCW")
                .define('W', ItemTags.WOOL).define('C', Items.COPPER_INGOT).define('B', Items.BARREL)
                .unlockedBy("has_barrel", this.has(Items.BARREL)).save(this.output, id("thermal_barrel"));
        this.shaped(RecipeCategory.REDSTONE, EngineeringContent.WATER_WHEEL)
                .pattern("PSP").pattern("SIS").pattern("PSP")
                .define('P', ItemTags.PLANKS).define('S', Items.STICK).define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron_ingot", this.has(Items.IRON_INGOT)).save(this.output, id("water_wheel"));
        this.shaped(RecipeCategory.DECORATIONS, EngineeringContent.STEAM_BOILER)
                .pattern("ICI").pattern("CKC").pattern("IFI")
                .define('I', Items.IRON_INGOT).define('C', Items.COPPER_INGOT).define('K', Items.CAULDRON).define('F', Items.FURNACE)
                .unlockedBy("has_cauldron", this.has(Items.CAULDRON)).save(this.output, id("steam_boiler"));
        this.shaped(RecipeCategory.DECORATIONS, EngineeringContent.HEAT_PIPE, 8)
                .pattern("CCC").pattern(" I ").pattern("CCC")
                .define('C', Items.COPPER_INGOT).define('I', Items.IRON_INGOT)
                .unlockedBy("has_boiler", this.has(EngineeringContent.STEAM_BOILER.get())).save(this.output, id("heat_pipe"));
        this.shaped(RecipeCategory.DECORATIONS, EngineeringContent.RADIATOR)
                .pattern("PPP").pattern("IRI").pattern("PPP")
                .define('P', EngineeringContent.HEAT_PIPE).define('I', Items.IRON_INGOT).define('R', Items.REDSTONE)
                .unlockedBy("has_heat_pipe", this.has(EngineeringContent.HEAT_PIPE.get())).save(this.output, id("radiator"));

        this.cryogenics();
        this.kitchen();
        this.expedition();

        this.shaped(RecipeCategory.TOOLS, HealthContent.SPLINT)
                .pattern("SRS").pattern("S S")
                .define('S', Items.STICK).define('R', Items.STRING)
                .unlockedBy("has_string", this.has(Items.STRING)).save(this.output, id("splint"));
        this.shapeless(RecipeCategory.TOOLS, HealthContent.BANDAGE, 2)
                .requires(ClothingContent.LINEN_CLOTH).requires(this.tag(FloraContent.HERBS))
                .unlockedBy("has_linen_cloth", this.has(ClothingContent.LINEN_CLOTH.get())).save(this.output, id("bandage"));
        this.shapeless(RecipeCategory.TOOLS, HealthContent.BANDAGE)
                .requires(ClothingContent.LINEN_CLOTH, 2)
                .unlockedBy("has_linen_cloth", this.has(ClothingContent.LINEN_CLOTH.get())).save(this.output, id("bandage_from_linen"));
        // Só água tratada: ferver é o que torna o chá quente e seguro.
        Ingredient boiledWater = DataComponentIngredient.of(boiledBottle(), Items.POTION);
        this.shapeless(RecipeCategory.FOOD, HealthContent.HERBAL_TEA)
                .requires(boiledWater).requires(this.tag(FloraContent.HERBS))
                .unlockedBy("has_herbs", this.has(FloraContent.HERBS)).save(this.output, id("herbal_tea"));
        this.shapeless(RecipeCategory.FOOD, HealthContent.BERRY_TEA)
                .requires(boiledWater).requires(this.tag(Tags.Items.FOODS_BERRY)).requires(this.tag(Tags.Items.FOODS_BERRY))
                .unlockedBy("has_berries", this.has(Tags.Items.FOODS_BERRY)).save(this.output, id("berry_tea"));
        this.shapeless(RecipeCategory.FOOD, FloraContent.FOREST_STEW)
                .requires(Items.BOWL).requires(FloraContent.GOLDEN_CHANTERELLE_ITEM).requires(Items.BAKED_POTATO).requires(this.tag(FloraContent.HERBS))
                .unlockedBy("has_chanterelle", this.has(FloraContent.GOLDEN_CHANTERELLE_ITEM.get())).save(this.output, id("forest_stew"));
        Ingredient freshHerbs = Ingredient.of(FloraContent.MEDICINAL_HERB_ITEM.get());
        SimpleCookingRecipeBuilder.smelting(freshHerbs, RecipeCategory.MISC, CookingBookCategory.MISC, FloraContent.DRIED_HERBS, 0.1F, 200)
                .unlockedBy("has_herbs", this.has(FloraContent.HERBS)).save(this.output, id("dried_herbs"));
        SimpleCookingRecipeBuilder.campfireCooking(freshHerbs, RecipeCategory.MISC, FloraContent.DRIED_HERBS, 0.1F, 600)
                .unlockedBy("has_herbs", this.has(FloraContent.HERBS)).save(this.output, id("dried_herbs_on_campfire"));

        SpecialRecipeBuilder.special(() -> new FilterWaterRecipe(Ingredient.of(HealthContent.CHARCOAL_FILTER.get())))
                .save(this.output, id("filter_water"));
        SpecialRecipeBuilder.special(() -> new LineClothingRecipe(this.tag(ItemTags.WOOL), WOOL_LINING)).save(this.output, id("wool_lining"));
        SpecialRecipeBuilder.special(() -> new LineClothingRecipe(Ingredient.of(Items.SUGAR_CANE), REED_LINING)).save(this.output, id("reed_lining"));

        for (int sips = 1; sips <= CanteenItem.CAPACITY; sips++) {
            this.boil("canteen_" + sips, HealthContent.LEATHER_CANTEEN.get(),
                    water(sips, false), water(sips, true));
        }
        DataComponentPatch bottle = DataComponentPatch.builder().set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER)).build();
        this.boil("water_bottle", Items.POTION, bottle, boiledBottle());
    }

    /** A bola de gelo só vem do Frostbite, e o pingente e o gelo formam as cavernas de gelo. */
    private void cryogenics() {
        this.shaped(RecipeCategory.MISC, CryogenicCore.ITEM)
                .pattern("BIB").pattern("GDG").pattern("BIB")
                .define('B', Items.ICE_BALL).define('I', Items.ICICLE).define('G', Items.BLUE_ICE).define('D', Items.DIAMOND)
                .unlockedBy("has_ice_ball", this.has(Items.ICE_BALL)).save(this.output, id("cryogenic_core"));
        Item chestplate = ClothingContent.CLIMATE_CHESTPLATE.get();
        TransmuteRecipeBuilder.transmute(RecipeCategory.COMBAT, Ingredient.of(chestplate), Ingredient.of(CryogenicCore.ITEM.get()),
                        new ItemStackTemplate(chestplate.builtInRegistryHolder(), 1,
                                DataComponentPatch.builder().set(ClimateSuit.CRYOGENIC.get(), Unit.INSTANCE).build()))
                .unlockedBy("has_cryogenic_core", this.has(CryogenicCore.ITEM.get())).save(this.output, id("cryogenic_chestplate"));
        Item canteen = HealthContent.LEATHER_CANTEEN.get();
        for (int sips = 1; sips <= CanteenItem.CAPACITY; sips++) {
            DataComponentPatch chilled = DataComponentPatch.builder().set(HealthContent.WATER_CONTENT.get(), new WaterContent(sips, true, true)).build();
            TransmuteRecipeBuilder.transmute(RecipeCategory.FOOD, DataComponentIngredient.of(water(sips, true), canteen), this.tag(FoodTags.DRINK_ICE),
                            new ItemStackTemplate(canteen.builtInRegistryHolder(), 1, chilled))
                    .group("chill_water").unlockedBy("has_canteen", this.has(canteen)).save(this.output, id("chill_canteen_" + sips));
        }
    }

    private void kitchen() {
        this.shaped(RecipeCategory.DECORATIONS, KitchenContent.IRON_POT)
                .pattern("N N").pattern("I I").pattern("III")
                .define('N', Items.IRON_NUGGET).define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron_ingot", this.has(Items.IRON_INGOT)).save(this.output, id("iron_pot"));
        this.shaped(RecipeCategory.DECORATIONS, KitchenContent.FERMENTATION_BARREL)
                .pattern("SCS").pattern("SBS").pattern("SCS")
                .define('S', ItemTags.WOODEN_SLABS).define('C', Items.COPPER_INGOT).define('B', Items.BARREL)
                .unlockedBy("has_barrel", this.has(Items.BARREL)).save(this.output, id("fermentation_barrel"));
        this.shaped(RecipeCategory.MISC, KitchenContent.PRESERVE_JAR, 4)
                .pattern(" S ").pattern("G G").pattern("GGG")
                .define('S', ItemTags.WOODEN_SLABS).define('G', Items.GLASS)
                .unlockedBy("has_glass", this.has(Items.GLASS)).save(this.output, id("preserve_jar"));

        Ingredient bowl = Ingredient.of(Items.BOWL);
        Ingredient bottle = Ingredient.of(Items.GLASS_BOTTLE);
        Ingredient jar = Ingredient.of(KitchenContent.PRESERVE_JAR.get());
        Ingredient meat = this.tag(FoodTags.COOKING_MEAT);
        Ingredient vegetable = this.tag(FoodTags.COOKING_VEGETABLES);
        Ingredient grain = this.tag(FoodTags.COOKING_GRAINS);
        Ingredient herbs = this.tag(FloraContent.HERBS);
        Ingredient berry = this.tag(Tags.Items.FOODS_BERRY);
        Ingredient apple = Ingredient.of(Items.APPLE);
        Ingredient sugar = Ingredient.of(Items.SUGAR);
        Ingredient cold = this.tag(FoodTags.DRINK_ICE);
        Ingredient honey = Ingredient.of(Items.HONEY_BOTTLE);

        this.prepare(PreparationMethod.HOT, 400, KitchenContent.HEARTY_STEW, 2, bowl, meat, vegetable, grain);
        this.prepare(PreparationMethod.HOT, 300, KitchenContent.VEGETABLE_SOUP, 2, bowl, vegetable, vegetable, grain);
        this.prepare(PreparationMethod.HOT, 600, KitchenContent.BONE_BROTH, 2, bowl, Ingredient.of(Items.BONE), vegetable, herbs);
        this.prepare(PreparationMethod.HOT, 400, KitchenContent.BERRY_JAM, 1, jar, berry, berry, berry, sugar);
        this.prepare(PreparationMethod.HOT, 400, KitchenContent.APPLE_JAM, 1, jar, apple, apple, apple, sugar);
        this.prepare(PreparationMethod.COLD, 200, KitchenContent.ICED_BERRY_JUICE, 2, bottle, berry, berry, cold);
        this.prepare(PreparationMethod.COLD, 200, KitchenContent.ICED_HERBAL_TEA, 2, bottle, herbs, sugar, cold);
        // Um, dois e três dias.
        this.prepare(PreparationMethod.FERMENTING, 24000, KitchenContent.PICKLED_VEGETABLES, 2, jar, vegetable, vegetable, vegetable, this.tag(FoodTags.SALT));
        this.prepare(PreparationMethod.FERMENTING, 48000, KitchenContent.CIDER, 2, bottle, apple, apple, apple, sugar);
        this.prepare(PreparationMethod.FERMENTING, 72000, KitchenContent.MEAD, 2, bottle, honey, honey);
    }

    private void prepare(PreparationMethod method, int ticks, DeferredItem<Item> result, int count, Ingredient container, Ingredient... ingredients) {
        SpecialRecipeBuilder.special(() -> new PreparationRecipe(method, List.of(ingredients), container, ticks, new ItemStackTemplate(result.get(), count)))
                .save(this.output, id(result.getId().getPath()));
    }

    private void expedition() {
        this.shaped(RecipeCategory.TOOLS, ExpeditionContent.SLEEPING_BAG_ITEM)
                .pattern("LLL").pattern("FFF")
                .define('L', ClothingContent.LINEN_CLOTH).define('F', ClothingContent.FUR_PELT)
                .unlockedBy("has_fur_pelt", this.has(ClothingContent.FUR_PELT.get())).save(this.output, id("sleeping_bag"));
        this.shaped(RecipeCategory.TRANSPORTATION, ExpeditionContent.CARGO_SLED_ITEM)
                .pattern("S C").pattern("PPP").pattern("I I")
                .define('S', Items.STICK).define('C', Items.CHEST).define('P', ItemTags.PLANKS).define('I', Items.IRON_INGOT)
                .unlockedBy("has_iron_ingot", this.has(Items.IRON_INGOT)).save(this.output, id("cargo_sled"));
    }

    private static DataComponentPatch boiledBottle() {
        return DataComponentPatch.builder().set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER))
                .set(HealthContent.WATER_CONTENT.get(), new WaterContent(1, true)).build();
    }

    /** As quatro peças, com os desenhos usuais das armaduras. */
    private void armorSet(List<DeferredItem<? extends Item>> set, Item material) {
        List<List<String>> patterns = List.of(List.of("MMM", "M M"), List.of("M M", "MMM", "MMM"), List.of("MMM", "M M", "M M"), List.of("M M", "M M"));
        for (int slot = 0; slot < patterns.size(); slot++) {
            var recipe = this.shaped(RecipeCategory.COMBAT, set.get(slot));
            patterns.get(slot).forEach(recipe::pattern);
            recipe.define('M', material).unlockedBy("has_material", this.has(material)).save(this.output, id(set.get(slot).getId().getPath()));
        }
    }

    /** Uma peça de ferro forrada de pele, com tubos de calor e um mecanismo. */
    private void climatePiece(DeferredItem<? extends Item> result, Item armor, Item mechanism) {
        this.shaped(RecipeCategory.COMBAT, result)
                .pattern("FMF").pattern("PAP").pattern("FPF")
                .define('F', ClothingContent.FUR_PELT).define('M', mechanism).define('P', EngineeringContent.HEAT_PIPE).define('A', armor)
                .unlockedBy("has_heat_pipe", this.has(EngineeringContent.HEAT_PIPE.get())).save(this.output, id(result.getId().getPath()));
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
        return ResourceKey.create(Registries.RECIPE, TerraCore.id(name));
    }
}
