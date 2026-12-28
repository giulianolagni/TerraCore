package com.terracore.ecology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.agriculture.CropCalendar;
import com.terracore.agriculture.Soils;
import com.terracore.food.Diet;
import com.terracore.food.FoodStacks;
import com.terracore.food.NutritionGroup;
import com.terracore.health.HealthContent;
import com.terracore.season.Season;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Calendário, dieta, validade e geração das plantas silvestres, com os datapacks carregados por um servidor. */
@ExtendWith(EphemeralTestServerProvider.class)
class SeasonalFloraTest {
    private static final Map<DeferredBlock<SeasonalPlantBlock>, Season> SEASONS = Map.of(
            FloraContent.MEDICINAL_HERB, Season.SPRING,
            FloraContent.WILD_RASPBERRY, Season.SUMMER,
            FloraContent.GOLDEN_CHANTERELLE, Season.AUTUMN);

    @Test
    void eachPlantHasItsOwnSeason(MinecraftServer server) {
        assertEquals(Set.copyOf(FloraContent.plants()), SEASONS.keySet());
        SEASONS.forEach((plant, season) -> {
            var state = plant.get().defaultBlockState();
            assertTrue(CropCalendar.isCrop(state), plant + " fora do calendário agrícola");
            assertEquals(Set.of(season), CropCalendar.seasonsOf(state), plant.toString());
            assertTrue(state.is(CropCalendar.FROST_HARDY), plant + " morreria no inverno");
            assertNotNull(plant.get().builtInRegistryHolder().getData(Soils.DEMAND), plant.toString());
        });
    }

    @Test
    void plantsDoNotCoverTheGround(MinecraftServer server) {
        for (var plant : FloraContent.plants()) {
            assertFalse(plant.get().defaultBlockState().is(BlockTags.BLOCKS_MOTION_NO_LEAVES), plant + " barraria chuva e neve");
        }
    }

    private static void assertFood(Item item, NutritionGroup group, boolean perishable) {
        ItemStack stack = new ItemStack(item);
        assertTrue(Diet.groupsOf(stack).contains(group), item + " fora do grupo " + group);
        assertEquals(perishable, FoodStacks.shelfLife(stack) > 0, "validade de " + item);
    }

    @Test
    void harvestFeedsTheDietAndSpoils(MinecraftServer server) {
        assertFood(FloraContent.MEDICINAL_HERB_ITEM.get(), NutritionGroup.VEGETABLE, true);
        assertFood(FloraContent.WILD_RASPBERRY_ITEM.get(), NutritionGroup.FRUIT, true);
        assertFood(FloraContent.GOLDEN_CHANTERELLE_ITEM.get(), NutritionGroup.VEGETABLE, true);
        assertFood(FloraContent.FOREST_STEW.get(), NutritionGroup.VEGETABLE, true);
        assertFood(HealthContent.BERRY_TEA.get(), NutritionGroup.FRUIT, false);
        assertEquals(0, FoodStacks.shelfLife(new ItemStack(FloraContent.DRIED_HERBS.get())), "as ervas secas não estragam");
        for (Item item : List.of(FloraContent.MEDICINAL_HERB_ITEM.get(), FloraContent.DRIED_HERBS.get())) {
            assertTrue(new ItemStack(item).is(FloraContent.HERBS), item.toString());
        }
        for (Item drink : List.of(HealthContent.HERBAL_TEA.get(), HealthContent.BERRY_TEA.get(), FloraContent.WILD_RASPBERRY_ITEM.get())) {
            assertNotNull(drink.builtInRegistryHolder().getData(HealthContent.HYDRATION), drink + " não hidrata");
        }
    }

    private static boolean grows(Holder<Biome> biome, DeferredBlock<SeasonalPlantBlock> plant) {
        // O bioma já com os modificadores aplicados pelo servidor.
        List<HolderSet<PlacedFeature>> steps = biome.value().getGenerationSettings().features();
        int step = GenerationStep.Decoration.VEGETAL_DECORATION.ordinal();
        return steps.size() > step && steps.get(step).stream().anyMatch(feature -> feature.is(FloraContent.patchOf(plant)));
    }

    @Test
    void biomeModifiersAddThePatches(MinecraftServer server) {
        var biomes = server.registryAccess().lookupOrThrow(Registries.BIOME);
        assertTrue(grows(biomes.getOrThrow(Biomes.PLAINS), FloraContent.MEDICINAL_HERB));
        assertTrue(grows(biomes.getOrThrow(Biomes.TAIGA), FloraContent.WILD_RASPBERRY));
        assertTrue(grows(biomes.getOrThrow(Biomes.DARK_FOREST), FloraContent.GOLDEN_CHANTERELLE));
        assertFalse(grows(biomes.getOrThrow(Biomes.PLAINS), FloraContent.GOLDEN_CHANTERELLE), "o cogumelo é raro e de floresta");
        for (var plant : FloraContent.plants()) {
            assertFalse(grows(biomes.getOrThrow(Biomes.DESERT), plant), plant + " no deserto");
        }
    }
}
