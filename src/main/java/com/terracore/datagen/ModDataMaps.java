package com.terracore.datagen;

import com.terracore.agriculture.Soils;
import com.terracore.core.ModEffects;
import com.terracore.ecology.FloraContent;
import com.terracore.engineering.EngineeringContent;
import com.terracore.food.FoodContent;
import com.terracore.food.FoodStacks;
import com.terracore.food.IceboxBlockEntity;
import com.terracore.food.KitchenContent;
import com.terracore.food.MealEffect;
import com.terracore.forge.ForgeContent;
import com.terracore.health.HealthContent;
import com.terracore.livestock.LivestockContent;
import com.terracore.shelter.ShelterContent;
import com.terracore.shelter.Shelters;
import com.terracore.shelter.ThermalBlock;
import com.terracore.thermal.ClimateSuit;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * Valores por bloco e item. As tags usadas em um mesmo data map não se sobrepõem, porque a ordem entre elas não é
 * garantida.
 */
final class ModDataMaps extends DataMapProvider {
    ModDataMaps(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void gather(HolderLookup.Provider registries) {
        this.gatherShelfLife();
        this.gatherHydration();
        this.gatherMealEffects();
        this.gatherCoolants();
        this.gatherThermalBlocks();
        this.gatherInsulation();
        this.gatherSoilDemand();
        this.gatherSuitFuel();
        this.gatherTroughFeed();
    }

    /** Em dias. Alimentos dourados, mel, alga seca e baiacu, um ingrediente de poção, não estragam. */
    private void gatherShelfLife() {
        this.items(FoodStacks.SHELF_LIFE, 3, Tags.Items.FOODS_RAW_MEAT);
        this.items(FoodStacks.SHELF_LIFE, 2, Items.COD, Items.SALMON, Items.TROPICAL_FISH);
        this.items(FoodStacks.SHELF_LIFE, 6, Tags.Items.FOODS_COOKED_MEAT);
        this.items(FoodStacks.SHELF_LIFE, 5, Tags.Items.FOODS_COOKED_FISH);
        this.items(FoodStacks.SHELF_LIFE, 4, Tags.Items.FOODS_SOUP);
        this.items(FoodStacks.SHELF_LIFE, 5, Tags.Items.FOODS_BERRY);
        this.items(FoodStacks.SHELF_LIFE, 5, Tags.Items.FOODS_PIE);
        this.items(FoodStacks.SHELF_LIFE, 8, Tags.Items.FOODS_BREAD);
        this.items(FoodStacks.SHELF_LIFE, 16, Tags.Items.FOODS_COOKIE);
        this.items(FoodStacks.SHELF_LIFE, 4, Items.MELON_SLICE, FloraContent.GOLDEN_CHANTERELLE_ITEM.get());
        this.items(FoodStacks.SHELF_LIFE, 6, FloraContent.MEDICINAL_HERB_ITEM.get());
        this.items(FoodStacks.SHELF_LIFE, 5, Items.BAKED_POTATO);
        this.items(FoodStacks.SHELF_LIFE, 5, KitchenContent.ICED_BERRY_JUICE.get(), KitchenContent.ICED_HERBAL_TEA.get());
        this.items(FoodStacks.SHELF_LIFE, 10, Items.APPLE, Items.CHORUS_FRUIT);
        this.items(FoodStacks.SHELF_LIFE, 12, Items.CARROT, Items.BEETROOT);
        this.items(FoodStacks.SHELF_LIFE, 16, Items.POTATO);
    }

    private void gatherHydration() {
        this.items(HealthContent.HYDRATION, 6, Items.POTION, Items.MILK_BUCKET, HealthContent.HERBAL_TEA.get(), HealthContent.BERRY_TEA.get(),
                KitchenContent.ICED_BERRY_JUICE.get(), KitchenContent.ICED_HERBAL_TEA.get());
        this.items(HealthContent.HYDRATION, 3, Tags.Items.FOODS_SOUP);
        this.items(HealthContent.HYDRATION, 3, KitchenContent.CIDER.get(), KitchenContent.MEAD.get());
        this.items(HealthContent.HYDRATION, 2, Items.MELON_SLICE);
        this.items(HealthContent.HYDRATION, 1, Items.APPLE, Items.HONEY_BOTTLE);
        this.items(HealthContent.HYDRATION, 1, Tags.Items.FOODS_BERRY);
    }

    /** O ensopado aquece mais; o caldo, por mais tempo. */
    private void gatherMealEffects() {
        this.meal(KitchenContent.HEARTY_STEW.get(), ModEffects.INTERNAL_WARMTH, 2, 480);
        this.meal(KitchenContent.VEGETABLE_SOUP.get(), ModEffects.INTERNAL_WARMTH, 1, 360);
        this.meal(KitchenContent.BONE_BROTH.get(), ModEffects.INTERNAL_WARMTH, 1, 600);
        this.meal(KitchenContent.MEAD.get(), ModEffects.INTERNAL_WARMTH, 1, 180);
        this.meal(KitchenContent.ICED_BERRY_JUICE.get(), ModEffects.INTERNAL_COOLING, 2, 300);
        this.meal(KitchenContent.ICED_HERBAL_TEA.get(), ModEffects.INTERNAL_COOLING, 1, 480);
    }

    private void meal(Item food, Holder<MobEffect> effect, int level, int seconds) {
        this.builder(MealEffect.DATA_MAP).add(ModTags.key(food), new MealEffect(effect, level, seconds), false);
    }

    /** Em dias de frio. A proporção segue as receitas: nove gelos fazem um compactado. */
    private void gatherCoolants() {
        this.items(IceboxBlockEntity.COOLANT, 1, Items.ICE);
        this.items(IceboxBlockEntity.COOLANT, 9, Items.PACKED_ICE);
        this.items(IceboxBlockEntity.COOLANT, 81, Items.BLUE_ICE);
        this.items(IceboxBlockEntity.COOLANT, 1, Items.BRITTLE_ICE);
        this.items(IceboxBlockEntity.COOLANT, 0.5F, Items.ICICLE);
        this.items(IceboxBlockEntity.COOLANT, 0.25F, Items.SNOW_BLOCK, Items.ICE_BALL);
    }

    private void gatherThermalBlocks() {
        this.thermal(Blocks.CAMPFIRE, 12, 1);
        this.thermal(Blocks.SOUL_CAMPFIRE, 8, 1);
        this.thermal(Blocks.FIRE, 12, 1);
        this.thermal(Blocks.SOUL_FIRE, 8, 1);
        this.thermal(Blocks.FURNACE, 8, 0.35F);
        this.thermal(Blocks.SMOKER, 8, 0.35F);
        this.thermal(Blocks.BLAST_FURNACE, 10, 0.35F);
        this.thermal(FoodContent.IMPROVED_SMOKER.get(), 8, 0.6F);
        this.thermal(ForgeContent.FORGE.get(), 12, 0.5F);
        this.builder(ThermalBlock.DATA_MAP).add(ModTags.key(EngineeringContent.REINFORCED_CAMPFIRE.get()), new ThermalBlock(18, 1, 10), false);
        this.thermal(EngineeringContent.BRICK_OVEN.get(), 14, 0.35F);
        this.thermal(EngineeringContent.STEAM_BOILER.get(), 10, 0.5F);
        this.thermal(Blocks.LAVA, 15, 0);
        this.thermal(Blocks.LAVA_CAULDRON, 12, 0);
        this.thermal(Blocks.MAGMA_BLOCK, 5, 0);
        this.thermal(Blocks.ICE, -0.3F, 0);
        this.thermal(Blocks.PACKED_ICE, -0.5F, 0);
        this.thermal(Blocks.BLUE_ICE, -0.8F, 0);
    }

    /** De 0 a 1. O que não está aqui isola como pedra. */
    private void gatherInsulation() {
        this.blocks(Shelters.INSULATION, 0.9F, BlockTags.WOOL);
        this.blocks(Shelters.INSULATION, 0.85F, Blocks.HAY_BLOCK);
        this.blocks(Shelters.INSULATION, 0.75F, ShelterContent.PORTABLE_TENT.get());
        this.blocks(Shelters.INSULATION, 0.65F, BlockTags.LOGS);
        this.blocks(Shelters.INSULATION, 0.55F, BlockTags.PLANKS);
        this.blocks(Shelters.INSULATION, 0.5F, BlockTags.WOODEN_STAIRS);
        this.blocks(Shelters.INSULATION, 0.5F, BlockTags.WOODEN_SLABS);
        this.blocks(Shelters.INSULATION, 0.45F, BlockTags.WOODEN_DOORS);
        this.blocks(Shelters.INSULATION, 0.45F, BlockTags.WOODEN_TRAPDOORS);
        this.blocks(Shelters.INSULATION, 0.6F, BlockTags.DIRT);
        this.blocks(Shelters.INSULATION, 0.6F, Blocks.GRASS_BLOCK, Blocks.PACKED_MUD, Blocks.MUD_BRICKS, Blocks.BOOKSHELF, Blocks.SNOW_BLOCK, Blocks.SNOW_BRICKS);
        this.blocks(Shelters.INSULATION, 0.45F, BlockTags.TERRACOTTA);
        this.blocks(Shelters.INSULATION, 0.2F, Tags.BlockItems.GLASS_BLOCKS.block());
        this.blocks(Shelters.INSULATION, 0.15F, Tags.BlockItems.GLASS_PANES.block());
        this.blocks(Shelters.INSULATION, 0.1F, BlockTags.COPPER);
        this.blocks(Shelters.INSULATION, 0.1F, Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK, Blocks.IRON_DOOR, Blocks.IRON_TRAPDOOR);
    }

    /** Pontos de fertilidade por colheita. Raízes, plantas de fruto pequeno e a rara planta-jarro cobram quantias diferentes. */
    private void gatherSoilDemand() {
        this.blocks(Soils.DEMAND, 6, Blocks.WHEAT, Blocks.POTATOES, Blocks.TORCHFLOWER_CROP);
        this.blocks(Soils.DEMAND, 5, Blocks.CARROTS);
        this.blocks(Soils.DEMAND, 4, Blocks.BEETROOTS, Blocks.MELON_STEM, Blocks.PUMPKIN_STEM);
        this.blocks(Soils.DEMAND, 8, Blocks.PITCHER_CROP);
        FloraContent.plants().forEach(plant -> this.blocks(Soils.DEMAND, 3, plant.get()));
    }

    /** Em graus vezes segundos: um carvão aquece por cerca de cinco minutos em uma nevasca. */
    private void gatherSuitFuel() {
        this.suitFuel(8000, Items.COAL, Items.CHARCOAL);
        this.suitFuel(12000, Items.BLAZE_POWDER);
        this.suitFuel(16000, Items.MAGMA_CREAM);
        this.suitFuel(24000, Items.BLAZE_ROD);
        this.suitFuel(ClimateSuit.CAPACITY, Items.COAL_BLOCK);
    }

    /** Em porções. Um fardo vale os nove trigos da receita. */
    private void gatherTroughFeed() {
        this.builder(LivestockContent.FEED).add(ModTags.key(Items.WHEAT), 1, false).add(ModTags.key(Items.HAY_BLOCK), 9, false);
    }

    private void suitFuel(int charge, Item... items) {
        for (Item item : items) {
            this.builder(ClimateSuit.FUEL).add(ModTags.key(item), charge, false);
        }
    }

    private void thermal(Block block, float heat, float smoke) {
        this.builder(ThermalBlock.DATA_MAP).add(ModTags.key(block), new ThermalBlock(heat, smoke), false);
    }

    private void items(DataMapType<Item, Float> type, float value, TagKey<Item> tag) {
        this.builder(type).add(tag, value, false);
    }

    private void items(DataMapType<Item, Float> type, float value, Item... items) {
        for (Item item : items) {
            this.builder(type).add(ModTags.key(item), value, false);
        }
    }

    private void blocks(DataMapType<Block, Float> type, float value, TagKey<Block> tag) {
        this.builder(type).add(tag, value, false);
    }

    private void blocks(DataMapType<Block, Float> type, float value, Block... blocks) {
        for (Block block : blocks) {
            this.builder(type).add(ModTags.key(block), value, false);
        }
    }
}
