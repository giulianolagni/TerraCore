package com.terracore.datagen;

import com.terracore.TerraCore;
import com.terracore.agriculture.CropCalendar;
import com.terracore.agriculture.Greenhouses;
import com.terracore.almanac.AlmanacModule;
import com.terracore.climate.WindPush;
import com.terracore.core.Hardship;
import com.terracore.disaster.DisasterContent;
import com.terracore.disaster.SnowGearItem;
import com.terracore.disaster.Wildfire;
import com.terracore.ecology.EcologyModule;
import com.terracore.ecology.FloraContent;
import com.terracore.engineering.EngineeringContent;
import com.terracore.expedition.CargoSled;
import com.terracore.expedition.ExpeditionContent;
import com.terracore.food.FoodContent;
import com.terracore.food.FoodStorage;
import com.terracore.food.FoodTags;
import com.terracore.food.IronPotBlock;
import com.terracore.food.KitchenContent;
import com.terracore.food.NutritionGroup;
import com.terracore.forge.ForgeContent;
import com.terracore.health.HealthContent;
import com.terracore.health.Injuries;
import com.terracore.instrument.InstrumentContent;
import com.terracore.livestock.Livestock;
import com.terracore.livestock.LivestockContent;
import com.terracore.season.Season;
import com.terracore.shelter.Shelters;
import com.terracore.thermal.ClimateSuit;
import com.terracore.thermal.Clothing;
import com.terracore.thermal.ClothingContent;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.BiomeTagsProvider;
import net.minecraft.data.tags.DamageTypeTagsProvider;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityTypeIds;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ItemTagsProvider;
import net.neoforged.neoforge.registries.DeferredItem;

/** Tags de blocos, itens, entidades e tipos de dano. */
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
            this.tag(BlockTags.MINEABLE_WITH_AXE).addAll(keys(FoodContent.SALTING_BARREL.get(), FoodContent.ICEBOX.get(),
                    FoodContent.THERMAL_BARREL.get(), EngineeringContent.WATER_WHEEL.get(), InstrumentContent.WALL_CALENDAR.get(), InstrumentContent.WALL_THERMOMETER.get(),
                    LivestockContent.HAY_TROUGH.get(), KitchenContent.FERMENTATION_BARREL.get()));
            this.tag(BlockTags.MINEABLE_WITH_PICKAXE).addAll(keys(FoodContent.IMPROVED_SMOKER.get(),
                    ForgeContent.FORGE.get(), ForgeContent.SHARPENING_WHEEL.get(), ForgeContent.OIL_CAULDRON.get(),
                    DisasterContent.WEATHER_STATION.get(), DisasterContent.LIGHTNING_CONDENSER.get(),
                    EngineeringContent.REINFORCED_CAMPFIRE.get(), EngineeringContent.BRICK_OVEN.get(), EngineeringContent.STEAM_BOILER.get(),
                    EngineeringContent.HEAT_PIPE.get(), EngineeringContent.RADIATOR.get(), InstrumentContent.WEATHERVANE.get(),
                    KitchenContent.IRON_POT.get()));
            // Permite acendê-la com pederneira e flechas em chamas.
            this.tag(BlockTags.CAMPFIRES).addAll(keys(EngineeringContent.REINFORCED_CAMPFIRE.get()));
            this.tag(IronPotBlock.HEATS_POTS).addTag(BlockTags.CAMPFIRES).addAll(keys(EngineeringContent.BRICK_OVEN.get()));
            // O mapa de altura, que decide onde chove, venta e neva, segue esta tag e não a forma do bloco. As plantas e os
            // instrumentos não tapam nada.
            this.tag(BlockTags.BLOCKS_MOTION_NO_LEAVES).addAll(BuiltInRegistries.BLOCK.listElements().map(Holder.Reference::key)
                    .filter(block -> block.identifier().getNamespace().equals(TerraCore.MOD_ID) && !plants().toList().contains(block)
                            && InstrumentContent.blocks().stream().noneMatch(instrument -> instrument.is(block))));
            this.tag(BlockTags.CAULDRONS).addAll(keys(ForgeContent.OIL_CAULDRON.get()));
            this.tag(FoodStorage.STORAGE).addTag(Tags.BlockItems.CHESTS.block()).addTag(Tags.BlockItems.BARRELS.block()).addTag(BlockTags.SHULKER_BOXES)
                    .addAll(keys(FoodContent.SALTING_BARREL.get(), FoodContent.IMPROVED_SMOKER.get(), KitchenContent.IRON_POT.get(),
                            KitchenContent.FERMENTATION_BARREL.get()));
            this.tag(Shelters.AIRTIGHT).addTag(Tags.BlockItems.GLASS_PANES.block()).addTag(Tags.BlockItems.CHESTS.block())
                    .addAll(keys(Blocks.FARMLAND, Blocks.DIRT_PATH, Blocks.SOUL_SAND, Blocks.MUD, Blocks.HONEY_BLOCK));
            this.addCrops();
            // O vidro fumê bloqueia a luz, e por isso fica de fora.
            this.tag(Greenhouses.GLAZING).addTag(Tags.BlockItems.GLASS_BLOCKS_CHEAP.block()).addTag(Tags.BlockItems.GLASS_BLOCKS_COLORLESS.block())
                    .addTag(Tags.BlockItems.GLASS_PANES.block());
            // A neve tapa a luz: acumulada no teto, faria a estufa falhar justamente no inverno.
            this.tag(BlockTags.CANNOT_SUPPORT_SNOW_LAYER).addTag(Greenhouses.GLAZING);
            this.tag(BlockTags.LIGHTNING_RODS).addAll(keys(DisasterContent.LIGHTNING_CONDENSER.get()));
            this.tag(SnowGearItem.SNOWY_GROUND).addTag(BlockTags.SNOW).addTag(BlockTags.ICE);
            this.tag(EcologyModule.SNOWY_PRINTS).addTag(BlockTags.SNOW);
            this.tag(EcologyModule.MUDDY_PRINTS).addTag(BlockTags.MUD).addAll(keys(Blocks.SOUL_SAND));
            this.tag(Wildfire.DRY_VEGETATION).addTag(BlockTags.LEAVES).addAll(keys(Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.LARGE_FERN,
                    Blocks.BUSH, Blocks.DEAD_BUSH, Blocks.SHORT_DRY_GRASS, Blocks.TALL_DRY_GRASS, Blocks.LEAF_LITTER));
        }

        /** Cacau e fungo do Nether não estão em nenhuma estação, e por isso crescem o ano todo. */
        private void addCrops() {
            this.tag(CropCalendar.CROPS).addTag(BlockTags.CROPS).addAll(keys(Blocks.ATTACHED_MELON_STEM, Blocks.ATTACHED_PUMPKIN_STEM,
                    Blocks.SWEET_BERRY_BUSH, Blocks.SUGAR_CANE, Blocks.COCOA, Blocks.NETHER_WART)).addAll(plants());
            // Pôr uma planta em uma estação basta para o módulo cuidar dela, mesmo que não seja um CropBlock.
            for (Season season : Season.values()) {
                this.tag(CropCalendar.CROPS).addTag(CropCalendar.fertileIn(season));
            }
            this.tag(CropCalendar.fertileIn(Season.SPRING)).addAll(keys(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS,
                    Blocks.PITCHER_CROP, Blocks.SUGAR_CANE, FloraContent.MEDICINAL_HERB.get()));
            this.tag(CropCalendar.fertileIn(Season.SUMMER)).addAll(keys(Blocks.WHEAT, Blocks.MELON_STEM, Blocks.ATTACHED_MELON_STEM,
                    Blocks.PUMPKIN_STEM, Blocks.ATTACHED_PUMPKIN_STEM, Blocks.TORCHFLOWER_CROP, Blocks.PITCHER_CROP, Blocks.SWEET_BERRY_BUSH, Blocks.SUGAR_CANE,
                    FloraContent.WILD_RASPBERRY.get()));
            this.tag(CropCalendar.fertileIn(Season.AUTUMN)).addAll(keys(Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS,
                    Blocks.PUMPKIN_STEM, Blocks.ATTACHED_PUMPKIN_STEM, Blocks.SWEET_BERRY_BUSH, FloraContent.GOLDEN_CHANTERELLE.get()));
            // Nenhuma planta do jogo prefere o inverno. A tag existe para datapacks e outros mods.
            this.tag(CropCalendar.fertileIn(Season.WINTER));
            // As plantas silvestres passam o inverno como raiz.
            this.tag(CropCalendar.FROST_HARDY).addAll(keys(Blocks.CARROTS, Blocks.BEETROOTS, Blocks.SWEET_BERRY_BUSH)).addAll(plants());
        }

        private static Stream<ResourceKey<Block>> plants() {
            return FloraContent.plants().stream().map(plant -> key(plant.get()));
        }
    }

    static final class ItemTagData extends ItemTagsProvider {
        ItemTagData(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected void addTags(HolderLookup.Provider registries) {
            this.tag(ItemTags.BOOKSHELF_BOOKS).addAll(keys(AlmanacModule.ALMANAC.get()));
            this.tag(FoodTags.SALT).addAll(keys(FoodContent.SALT.get()));
            this.tag(FoodTags.SALTABLE).addTag(Tags.Items.FOODS_RAW_MEAT).addTag(Tags.Items.FOODS_RAW_FISH)
                    .addTag(Tags.Items.FOODS_COOKED_MEAT).addTag(Tags.Items.FOODS_COOKED_FISH);
            this.tag(FoodTags.SMOKABLE).addTag(Tags.Items.FOODS_RAW_MEAT).addTag(Tags.Items.FOODS_RAW_FISH)
                    .addTag(Tags.Items.FOODS_COOKED_MEAT).addTag(Tags.Items.FOODS_COOKED_FISH);
            this.tag(FoodTags.SMOKING_FUEL).addTag(ItemTags.COALS).addTag(ItemTags.LOGS_THAT_BURN).addTag(ItemTags.PLANKS);

            this.tag(FoodTags.SERVING_CONTAINERS).addAll(keys(Items.BOWL, Items.GLASS_BOTTLE, KitchenContent.PRESERVE_JAR.get()));
            this.tag(FoodTags.PRESERVES).addAll(foods(KitchenContent.preserves()));
            this.tag(FoodTags.COOKING_MEAT).addTag(Tags.Items.FOODS_RAW_MEAT).addTag(Tags.Items.FOODS_COOKED_MEAT)
                    .addTag(Tags.Items.FOODS_RAW_FISH).addTag(Tags.Items.FOODS_COOKED_FISH);
            this.tag(FoodTags.COOKING_VEGETABLES).addTag(Tags.Items.FOODS_VEGETABLE).addAll(keys(Items.BROWN_MUSHROOM, Items.RED_MUSHROOM,
                    Items.DRIED_KELP, FloraContent.GOLDEN_CHANTERELLE_ITEM.get()));
            this.tag(FoodTags.DRINK_ICE).addAll(keys(Items.ICE, Items.SNOWBALL, Items.BRITTLE_ICE, Items.ICICLE, Items.ICE_BALL));
            this.tag(FoodTags.COOKING_GRAINS).addTag(Tags.Items.FOODS_BREAD).addAll(keys(Items.WHEAT));

            // As tags comuns de frutinhas e sopas já trazem validade, hidratação e grupo da dieta.
            this.tag(Tags.Items.FOODS_BERRY).addAll(keys(FloraContent.WILD_RASPBERRY_ITEM.get()));
            this.tag(Tags.Items.FOODS_SOUP).addAll(keys(FloraContent.FOREST_STEW.get())).addAll(foods(KitchenContent.hotDishes()));
            this.tag(FloraContent.HERBS).addAll(keys(FloraContent.MEDICINAL_HERB_ITEM.get(), FloraContent.DRIED_HERBS.get()));

            this.tag(NutritionGroup.PROTEIN.tag()).addTag(Tags.Items.FOODS_RAW_MEAT).addTag(Tags.Items.FOODS_COOKED_MEAT)
                    .addTag(Tags.Items.FOODS_RAW_FISH).addTag(Tags.Items.FOODS_COOKED_FISH).addAll(keys(Items.RABBIT_STEW,
                            KitchenContent.HEARTY_STEW.get(), KitchenContent.BONE_BROTH.get()));
            this.tag(NutritionGroup.VEGETABLE.tag()).addTag(Tags.Items.FOODS_VEGETABLE).addTag(Tags.Items.FOODS_SOUP)
                    .addAll(keys(Items.BAKED_POTATO, Items.DRIED_KELP, FloraContent.MEDICINAL_HERB_ITEM.get(), FloraContent.GOLDEN_CHANTERELLE_ITEM.get(),
                            KitchenContent.PICKLED_VEGETABLES.get()));
            this.tag(NutritionGroup.GRAIN.tag()).addTag(Tags.Items.FOODS_BREAD).addTag(Tags.Items.FOODS_COOKIE).addTag(Tags.Items.FOODS_PIE)
                    .addAll(keys(KitchenContent.HEARTY_STEW.get(), KitchenContent.VEGETABLE_SOUP.get()));
            this.tag(NutritionGroup.FRUIT.tag()).addTag(Tags.Items.FOODS_FRUIT).addTag(Tags.Items.FOODS_BERRY).addTag(Tags.Items.FOODS_CANDY)
                    .addTag(Tags.Items.FOODS_PIE).addAll(keys(Items.HONEY_BOTTLE, HealthContent.BERRY_TEA.get(), KitchenContent.ICED_BERRY_JUICE.get(),
                            KitchenContent.BERRY_JAM.get(), KitchenContent.APPLE_JAM.get(), KitchenContent.CIDER.get(), KitchenContent.MEAD.get()));

            this.tag(Clothing.WARM).addAll(keys(Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS,
                    DisasterContent.SNOW_BOOTS.get(), DisasterContent.SKIS.get()));
            this.tag(ItemTags.FOOT_ARMOR).addAll(keys(DisasterContent.SNOW_BOOTS.get(), DisasterContent.SKIS.get()));
            this.addClothes();
            this.tag(Clothing.METAL).addAll(keys(
                    Items.COPPER_HELMET, Items.COPPER_CHESTPLATE, Items.COPPER_LEGGINGS, Items.COPPER_BOOTS,
                    Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS,
                    Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS,
                    Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS,
                    Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS));
            this.tag(Clothing.BREATHABLE).addAll(keys(Items.TURTLE_HELMET,
                    Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS));
            this.tag(Clothing.LINABLE).addTag(ItemTags.HEAD_ARMOR).addTag(ItemTags.CHEST_ARMOR).addTag(ItemTags.LEG_ARMOR).addTag(ItemTags.FOOT_ARMOR);

            this.tag(Injuries.CUTTING_WEAPONS).addTag(ItemTags.SWORDS).addTag(ItemTags.AXES).addTag(ItemTags.SPEARS).addAll(keys(Items.TRIDENT));
            this.tag(ForgeContent.SHARPENABLE).addTag(ItemTags.SWORDS).addTag(ItemTags.AXES).addTag(ItemTags.PICKAXES).addTag(ItemTags.SHOVELS)
                    .addTag(ItemTags.HOES).addTag(ItemTags.SPEARS).addAll(keys(Items.SHEARS, Items.TRIDENT));
            this.tag(ForgeContent.TEMPERABLE).addAll(keys(
                    Items.COPPER_SWORD, Items.COPPER_AXE, Items.COPPER_PICKAXE, Items.COPPER_SHOVEL, Items.COPPER_HOE, Items.COPPER_SPEAR,
                    Items.IRON_SWORD, Items.IRON_AXE, Items.IRON_PICKAXE, Items.IRON_SHOVEL, Items.IRON_HOE, Items.IRON_SPEAR,
                    Items.GOLDEN_SWORD, Items.GOLDEN_AXE, Items.GOLDEN_PICKAXE, Items.GOLDEN_SHOVEL, Items.GOLDEN_HOE, Items.GOLDEN_SPEAR,
                    Items.NETHERITE_SWORD, Items.NETHERITE_AXE, Items.NETHERITE_PICKAXE, Items.NETHERITE_SHOVEL, Items.NETHERITE_HOE, Items.NETHERITE_SPEAR,
                    Items.SHEARS, Items.MACE));
            this.tag(ForgeContent.FORGE_FUEL).addTag(ItemTags.COALS).addAll(keys(Items.COAL_BLOCK));
            this.tag(ForgeContent.HAND_PROTECTION).addAll(keys(Items.LEATHER, Items.RABBIT_HIDE));
            this.tag(EngineeringContent.HEATING_FUEL).addTag(ItemTags.COALS).addTag(ItemTags.LOGS_THAT_BURN)
                    .addAll(keys(Items.COAL_BLOCK, Items.DRIED_KELP_BLOCK, Items.BLAZE_ROD));
        }

        private void addClothes() {
            this.tag(Clothing.FUR).addAll(pieces(ClothingContent.FUR_SET));
            this.tag(Clothing.LINEN).addAll(pieces(ClothingContent.LINEN_SET));
            this.tag(ClimateSuit.PIECES).addAll(pieces(ClothingContent.CLIMATE_SET));
            // Como o couro, as peles e o traje impedem o congelamento na neve fofa.
            this.tag(ItemTags.FREEZE_IMMUNE_WEARABLES).addAll(pieces(ClothingContent.FUR_SET)).addAll(pieces(ClothingContent.CLIMATE_SET));
            this.tag(ClothingContent.REPAIRS_FUR).addAll(keys(ClothingContent.FUR_PELT.get()));
            this.tag(ClothingContent.REPAIRS_LINEN).addAll(keys(ClothingContent.LINEN_CLOTH.get()));
            var slots = List.of(ItemTags.HEAD_ARMOR, ItemTags.CHEST_ARMOR, ItemTags.LEG_ARMOR, ItemTags.FOOT_ARMOR);
            for (int slot = 0; slot < slots.size(); slot++) {
                this.tag(slots.get(slot)).addAll(keys(ClothingContent.FUR_SET.get(slot).get(), ClothingContent.LINEN_SET.get(slot).get(),
                        ClothingContent.CLIMATE_SET.get(slot).get()));
            }
        }

        private static Stream<ResourceKey<Item>> foods(List<DeferredItem<Item>> foods) {
            return foods.stream().map(food -> key(food.get()));
        }

        private static Stream<ResourceKey<Item>> pieces(List<DeferredItem<? extends Item>> set) {
            return set.stream().map(piece -> key(piece.get()));
        }
    }

    static final class EntityTypeTagData extends EntityTypeTagsProvider {
        EntityTypeTagData(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected void addTags(HolderLookup.Provider registries) {
            // Seres enormes, os que voam por magia e os que são feitos de vento.
            this.tag(WindPush.IMMUNE).addAll(List.of(EntityTypeIds.ENDER_DRAGON, EntityTypeIds.WITHER, EntityTypeIds.WARDEN, EntityTypeIds.GHAST,
                    EntityTypeIds.HAPPY_GHAST, EntityTypeIds.RAVAGER, EntityTypeIds.IRON_GOLEM, EntityTypeIds.BREEZE, EntityTypeIds.VEX,
                    EntityTypeIds.SHULKER, EntityTypeIds.ARMOR_STAND, EntityTypeIds.WIND_CHARGE, EntityTypeIds.BREEZE_WIND_CHARGE,
                    EntityTypeIds.FISHING_BOBBER));
            this.tag(EcologyModule.SEEKS_SHELTER).addAll(List.of(EntityTypeIds.COW, EntityTypeIds.MOOSHROOM, EntityTypeIds.PIG, EntityTypeIds.SHEEP,
                    EntityTypeIds.CHICKEN, EntityTypeIds.RABBIT, EntityTypeIds.HORSE, EntityTypeIds.DONKEY, EntityTypeIds.MULE, EntityTypeIds.LLAMA));
            this.tag(EcologyModule.NO_BREATH_VAPOR).addAll(List.of(EntityTypeIds.TURTLE, EntityTypeIds.FROG, EntityTypeIds.AXOLOTL, EntityTypeIds.BEE,
                    EntityTypeIds.STRIDER, EntityTypeIds.HAPPY_GHAST, EntityTypeIds.NAUTILUS, EntityTypeIds.ZOMBIE_NAUTILUS, EntityTypeIds.SKELETON_HORSE,
                    EntityTypeIds.ZOMBIE_HORSE, EntityTypeIds.CAMEL_HUSK));
            this.tag(Livestock.LIVESTOCK).addAll(List.of(EntityTypeIds.COW, EntityTypeIds.MOOSHROOM, EntityTypeIds.SHEEP, EntityTypeIds.PIG,
                    EntityTypeIds.CHICKEN, EntityTypeIds.GOAT));
            this.tag(EcologyModule.WINTER_PREY).addAll(List.of(EntityTypeIds.COW, EntityTypeIds.PIG));
            this.tag(Injuries.CUTTING_ATTACKERS).addAll(List.of(EntityTypeIds.WOLF, EntityTypeIds.POLAR_BEAR, EntityTypeIds.HOGLIN, EntityTypeIds.ZOGLIN,
                    EntityTypeIds.RAVAGER, EntityTypeIds.PHANTOM));
            this.tag(CargoSled.PULLERS).addAll(List.of(EntityTypeIds.WOLF, EntityTypeIds.HORSE, EntityTypeIds.DONKEY, EntityTypeIds.MULE));
            // Os esquis não afundam na neve fofa.
            this.tag(EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS).add(ExpeditionContent.CARGO_SLED.key());
        }
    }

    /** Onde cada planta silvestre nasce com o terreno, e onde cantam e voam os bichos que só se ouvem ou se veem de longe. */
    static final class BiomeTagData extends BiomeTagsProvider {
        BiomeTagData(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected void addTags(HolderLookup.Provider registries) {
            this.tag(FloraContent.biomesOf(FloraContent.MEDICINAL_HERB)).addTag(Tags.Biomes.IS_PLAINS).addAll(List.of(Biomes.MEADOW, Biomes.FOREST,
                    Biomes.FLOWER_FOREST, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.CHERRY_GROVE));
            this.tag(FloraContent.biomesOf(FloraContent.WILD_RASPBERRY)).addTag(BiomeTags.IS_TAIGA).addAll(List.of(Biomes.FOREST,
                    Biomes.FLOWER_FOREST, Biomes.BIRCH_FOREST, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.WINDSWEPT_FOREST));
            this.tag(FloraContent.biomesOf(FloraContent.GOLDEN_CHANTERELLE)).addAll(List.of(Biomes.DARK_FOREST, Biomes.PALE_GARDEN,
                    Biomes.OLD_GROWTH_PINE_TAIGA, Biomes.OLD_GROWTH_SPRUCE_TAIGA, Biomes.OLD_GROWTH_BIRCH_FOREST, Biomes.FOREST));
            this.tag(EcologyModule.CHIRPING_INSECTS).addTag(BiomeTags.IS_FOREST).addTag(BiomeTags.IS_JUNGLE).addTag(BiomeTags.IS_SAVANNA)
                    .addTag(BiomeTags.IS_RIVER).addTag(Tags.Biomes.IS_PLAINS).addTag(Tags.Biomes.IS_SWAMP);
            this.tag(EcologyModule.SONGBIRDS).addTag(BiomeTags.IS_FOREST).addTag(BiomeTags.IS_TAIGA).addTag(BiomeTags.IS_JUNGLE)
                    .addTag(BiomeTags.IS_RIVER).addTag(Tags.Biomes.IS_PLAINS).addTag(Tags.Biomes.IS_SWAMP).addAll(List.of(Biomes.MEADOW, Biomes.CHERRY_GROVE));
            this.tag(EcologyModule.FIREFLIES).addTag(BiomeTags.IS_FOREST).addTag(Tags.Biomes.IS_SWAMP);
        }
    }

    static final class DamageTypeTagData extends DamageTypeTagsProvider {
        DamageTypeTagData(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
            super(output, registries);
        }

        @Override
        protected void addTags(HolderLookup.Provider registries) {
            for (var tag : List.of(DamageTypeTags.BYPASSES_ARMOR, DamageTypeTags.NO_KNOCKBACK)) {
                this.tag(tag).addAll(Hardship.DAMAGE_TYPES);
            }
        }
    }
}
