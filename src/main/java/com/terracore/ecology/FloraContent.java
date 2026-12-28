package com.terracore.ecology;

import com.terracore.TerraCore;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Plantas silvestres, o que se faz com elas e as chaves da sua geração no mundo. */
public final class FloraContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);

    private static final int SUNLIGHT = 9;
    private static final int ANY_LIGHT = 0;

    /** Nasce na primavera. */
    public static final DeferredBlock<SeasonalPlantBlock> MEDICINAL_HERB = plant("medicinal_herb", SUNLIGHT);
    /** Dá frutos no verão. */
    public static final DeferredBlock<SeasonalPlantBlock> WILD_RASPBERRY = plant("wild_raspberry", SUNLIGHT);
    /** Cogumelo raro do outono, que cresce mesmo na sombra. */
    public static final DeferredBlock<SeasonalPlantBlock> GOLDEN_CHANTERELLE = plant("golden_chanterelle", ANY_LIGHT);

    public static final DeferredItem<BlockItem> MEDICINAL_HERB_ITEM = plantItem(MEDICINAL_HERB, 1, 0.1F);
    public static final DeferredItem<BlockItem> WILD_RASPBERRY_ITEM = plantItem(WILD_RASPBERRY, 2, 0.2F);
    public static final DeferredItem<BlockItem> GOLDEN_CHANTERELLE_ITEM = plantItem(GOLDEN_CHANTERELLE, 2, 0.3F);
    /** Não estragam: guardam a primavera para o resto do ano. */
    public static final DeferredItem<Item> DRIED_HERBS = ITEMS.registerSimpleItem("dried_herbs",
            properties -> properties.compostable(ContextIntProviders.COMPOSTABLE_LOW));
    public static final DeferredItem<Item> FOREST_STEW = ITEMS.registerSimpleItem("forest_stew", properties -> properties.stacksTo(1)
            .food(new FoodProperties.Builder().nutrition(9).saturationModifier(0.8F).build()).usingConvertsTo(Items.BOWL));

    /** Ervas frescas ou secas, que servem igualmente para chás e bandagens. */
    public static final TagKey<Item> HERBS = TagKey.create(Registries.ITEM, TerraCore.id("medicinal_herbs"));

    private FloraContent() {
    }

    private static DeferredBlock<SeasonalPlantBlock> plant(String name, int minLight) {
        return BLOCKS.registerBlock(name, properties -> new SeasonalPlantBlock(properties, name, minLight),
                () -> BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).randomTicks().noCollision().instabreak()
                        .sound(BlockSoundSets.SWEET_BERRY_BUSH).pushReaction(PushReaction.POPPED));
    }

    /** O item tem nome próprio, porque o que se colhe não é a planta inteira. */
    private static DeferredItem<BlockItem> plantItem(DeferredBlock<SeasonalPlantBlock> plant, int nutrition, float saturation) {
        return ITEMS.registerItem(plant.getId().getPath(), properties -> new BlockItem(plant.get(), properties), properties -> properties
                .food(new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build())
                .compostable(ContextIntProviders.COMPOSTABLE_LOW));
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(FloraContent::fillCreativeTabs);
    }

    public static List<DeferredBlock<SeasonalPlantBlock>> plants() {
        return List.of(MEDICINAL_HERB, WILD_RASPBERRY, GOLDEN_CHANTERELLE);
    }

    /** Biomas em que a planta nasce com o terreno. */
    public static TagKey<Biome> biomesOf(DeferredBlock<SeasonalPlantBlock> plant) {
        return TagKey.create(Registries.BIOME, TerraCore.id("grows/" + plant.getId().getPath()));
    }

    /** A planta nasce em um a cada tantos chunks dos seus biomas. */
    public static int rarityOf(DeferredBlock<SeasonalPlantBlock> plant) {
        if (plant == MEDICINAL_HERB) {
            return 12;
        }
        return plant == WILD_RASPBERRY ? 16 : 28;
    }

    public static ResourceKey<Feature> featureOf(DeferredBlock<SeasonalPlantBlock> plant) {
        return ResourceKey.create(Registries.FEATURE, plant.getId());
    }

    /** Uma moita da planta. */
    public static ResourceKey<PlacedFeature> patchOf(DeferredBlock<SeasonalPlantBlock> plant) {
        return ResourceKey.create(Registries.PLACED_FEATURE, plant.getId().withSuffix("_patch"));
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(MEDICINAL_HERB_ITEM);
            event.accept(WILD_RASPBERRY_ITEM);
            event.accept(GOLDEN_CHANTERELLE_ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(FOREST_STEW);
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(DRIED_HERBS);
        }
    }
}
