package com.terracore.datagen;

import com.terracore.ecology.FloraContent;
import com.terracore.ecology.SeasonalPlantBlock;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.data.worldgen.placement.PlacementUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.blockpredicates.BlockPredicate;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.SimpleBlockFeature;
import net.minecraft.world.level.levelgen.feature.stateproviders.BlockStateProvider;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.BlockPredicateFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.OffsetPlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Moitas das plantas silvestres e os biomas que as recebem. */
final class ModWorldgen {
    /** Quase madura: em poucos minutos a estação decide se ela dá frutos ou se recolhe. */
    private static final int GENERATED_AGE = 2;

    /**
     * @param rarity   uma moita a cada tantos chunks
     * @param attempts posições sorteadas; só parte delas serve
     */
    private record Patch(DeferredBlock<SeasonalPlantBlock> plant, int rarity, int attempts) {
    }

    private static final List<Patch> PATCHES = List.of(
            new Patch(FloraContent.MEDICINAL_HERB, 12, 24),
            new Patch(FloraContent.WILD_RASPBERRY, 16, 32),
            new Patch(FloraContent.GOLDEN_CHANTERELLE, 28, 16));

    private ModWorldgen() {
    }

    static void features(BootstrapContext<Feature> context) {
        for (Patch patch : PATCHES) {
            var state = patch.plant.get().defaultBlockState().setValue(SeasonalPlantBlock.AGE, GENERATED_AGE);
            context.register(FloraContent.featureOf(patch.plant), new SimpleBlockFeature(BlockStateProvider.of(state)));
        }
    }

    static void placedFeatures(BootstrapContext<PlacedFeature> context) {
        var features = context.lookup(Registries.FEATURE);
        for (Patch patch : PATCHES) {
            // O mapa sem folhas põe a moita no chão da floresta, e não sobre as copas.
            context.register(FloraContent.patchOf(patch.plant), new PlacedFeature(features.getOrThrow(FloraContent.featureOf(patch.plant)), List.of(
                    RarityFilter.onAverageOnceEvery(patch.rarity), InSquarePlacement.spread(), PlacementUtils.HEIGHTMAP_NO_LEAVES, BiomeFilter.biome(),
                    CountPlacement.of(patch.attempts), OffsetPlacement.ofTriangle(5, 2),
                    BlockPredicateFilter.forPredicate(BlockPredicate.allOf(BlockPredicate.ONLY_IN_AIR_PREDICATE,
                            BlockPredicate.matchesBlocks(Direction.DOWN, Blocks.GRASS_BLOCK, Blocks.PODZOL, Blocks.COARSE_DIRT))))));
        }
    }

    static void biomeModifiers(BootstrapContext<BiomeModifier> context) {
        var biomes = context.lookup(Registries.BIOME);
        var placed = context.lookup(Registries.PLACED_FEATURE);
        for (Patch patch : PATCHES) {
            var key = ResourceKey.create(NeoForgeRegistries.Keys.BIOME_MODIFIERS, patch.plant.getId().withPrefix("add_"));
            context.register(key, new BiomeModifiers.AddFeaturesBiomeModifier(biomes.getOrThrow(FloraContent.biomesOf(patch.plant)),
                    HolderSet.direct(placed.getOrThrow(FloraContent.patchOf(patch.plant))), GenerationStep.Decoration.VEGETAL_DECORATION));
        }
    }
}
