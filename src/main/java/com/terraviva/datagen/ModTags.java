package com.terraviva.datagen;

import com.terraviva.core.Hardship;
import com.terraviva.food.FoodContent;
import com.terraviva.food.FoodStorage;
import com.terraviva.food.FoodTags;
import com.terraviva.food.NutritionGroup;
import com.terraviva.shelter.Shelters;
import com.terraviva.thermal.Clothing;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.DamageTypeTagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ItemTagsProvider;

/** Tags de blocos, itens e tipos de dano. */
final class ModTags {
    private ModTags() {
    }

    static ResourceKey<Item> key(Item item) {
        return item.builtInRegistryHolder().key();
    }

    static ResourceKey<Block> key(Block block) {
        return block.builtInRegistryHolder().key();
    }

    private static Stream<ResourceKey<Item>> keys(Item... items) {
        return Stream.of(items).map(ModTags::key);
    }

    private static Stream<ResourceKey<Block>> keys(Block... blocks) {
        return Stream.of(blocks).map(ModTags::key);
    }

    static final class BlockTagData extends BlockTagsProvider {
        BlockTagData(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected void addTags(HolderLookup.Provider registries) {
            this.tag(BlockTags.MINEABLE_WITH_AXE).addAll(keys(FoodContent.SALTING_BARREL.get(), FoodContent.ICEBOX.get()));
            this.tag(BlockTags.MINEABLE_WITH_PICKAXE).addAll(keys(FoodContent.IMPROVED_SMOKER.get()));
            this.tag(FoodStorage.STORAGE).addTag(Tags.BlockItems.CHESTS.block()).addTag(Tags.BlockItems.BARRELS.block()).addTag(BlockTags.SHULKER_BOXES)
                    .addAll(keys(FoodContent.SALTING_BARREL.get(), FoodContent.IMPROVED_SMOKER.get()));
            this.tag(Shelters.AIRTIGHT).addTag(Tags.BlockItems.GLASS_PANES.block()).addTag(Tags.BlockItems.CHESTS.block())
                    .addAll(keys(Blocks.FARMLAND, Blocks.DIRT_PATH, Blocks.SOUL_SAND, Blocks.MUD, Blocks.HONEY_BLOCK));
        }
    }

    static final class ItemTagData extends ItemTagsProvider {
        ItemTagData(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected void addTags(HolderLookup.Provider registries) {
            this.tag(FoodTags.SALT).addAll(keys(FoodContent.SALT.get()));
            this.tag(FoodTags.SALTABLE).addTag(Tags.Items.FOODS_RAW_MEAT).addTag(Tags.Items.FOODS_RAW_FISH)
                    .addTag(Tags.Items.FOODS_COOKED_MEAT).addTag(Tags.Items.FOODS_COOKED_FISH);
            this.tag(FoodTags.SMOKABLE).addTag(Tags.Items.FOODS_RAW_MEAT).addTag(Tags.Items.FOODS_RAW_FISH)
                    .addTag(Tags.Items.FOODS_COOKED_MEAT).addTag(Tags.Items.FOODS_COOKED_FISH);
            this.tag(FoodTags.SMOKING_FUEL).addTag(ItemTags.COALS).addTag(ItemTags.LOGS_THAT_BURN).addTag(ItemTags.PLANKS);

            this.tag(NutritionGroup.PROTEIN.tag()).addTag(Tags.Items.FOODS_RAW_MEAT).addTag(Tags.Items.FOODS_COOKED_MEAT)
                    .addTag(Tags.Items.FOODS_RAW_FISH).addTag(Tags.Items.FOODS_COOKED_FISH).addAll(keys(Items.RABBIT_STEW));
            this.tag(NutritionGroup.VEGETABLE.tag()).addTag(Tags.Items.FOODS_VEGETABLE).addTag(Tags.Items.FOODS_SOUP)
                    .addAll(keys(Items.BAKED_POTATO, Items.DRIED_KELP));
            this.tag(NutritionGroup.GRAIN.tag()).addTag(Tags.Items.FOODS_BREAD).addTag(Tags.Items.FOODS_COOKIE).addTag(Tags.Items.FOODS_PIE);
            this.tag(NutritionGroup.FRUIT.tag()).addTag(Tags.Items.FOODS_FRUIT).addTag(Tags.Items.FOODS_BERRY).addTag(Tags.Items.FOODS_CANDY)
                    .addTag(Tags.Items.FOODS_PIE).addAll(keys(Items.HONEY_BOTTLE));

            this.tag(Clothing.WARM).addAll(keys(Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS));
            this.tag(Clothing.METAL).addAll(keys(
                    Items.COPPER_HELMET, Items.COPPER_CHESTPLATE, Items.COPPER_LEGGINGS, Items.COPPER_BOOTS,
                    Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS,
                    Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS,
                    Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS,
                    Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS));
            this.tag(Clothing.BREATHABLE).addAll(keys(Items.TURTLE_HELMET,
                    Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS));
            this.tag(Clothing.LINABLE).addTag(ItemTags.HEAD_ARMOR).addTag(ItemTags.CHEST_ARMOR).addTag(ItemTags.LEG_ARMOR).addTag(ItemTags.FOOT_ARMOR);
        }
    }

    static final class DamageTypeTagData extends DamageTypeTagsProvider {
        DamageTypeTagData(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected void addTags(HolderLookup.Provider registries) {
            for (var tag : List.of(DamageTypeTags.BYPASSES_ARMOR, DamageTypeTags.NO_KNOCKBACK)) {
                this.tag(tag).addAll(List.of(Hardship.HYPOTHERMIA, Hardship.HYPERTHERMIA, Hardship.DEHYDRATION, Hardship.SMOKE));
            }
        }
    }
}
