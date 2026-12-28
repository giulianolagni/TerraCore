package com.terraviva.datagen;

import com.terraviva.core.Hardship;
import com.terraviva.food.FoodContent;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

/** Registra os geradores. É chamado pelo ponto de entrada do cliente, porque os modelos só existem lá. */
public final class TerraVivaDatagen {
    private TerraVivaDatagen() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(TerraVivaDatagen::gatherRegistries);
        modBus.addListener(TerraVivaDatagen::gatherProviders);
    }

    private static void gatherRegistries(GatherDataRegistryEntriesEvent event) {
        event.recipe(ModRecipes::new)
                .lootTable(new LootTableProvider.SubProviderEntry(ModBlockLoot::new, LootContextParamSets.BLOCK))
                .add(Registries.DAMAGE_TYPE, context -> {
                    for (var key : List.of(Hardship.HYPOTHERMIA, Hardship.HYPERTHERMIA, Hardship.DEHYDRATION, Hardship.SMOKE)) {
                        context.register(key, new DamageType("terraviva." + key.identifier().getPath(), 0));
                    }
                });
    }

    private static void gatherProviders(GatherDataEvent.Client event) {
        event.addProvider(ModTags.BlockTagData::new);
        event.addProvider(ModTags.ItemTagData::new);
        event.addProvider(ModTags.DamageTypeTagData::new);
        event.addProvider(ModDataMaps::new);
        event.addProvider(ModModels::new);
    }

    /** Todos os blocos soltam a si mesmos e mantêm o nome dado na bigorna. */
    private static final class ModBlockLoot extends BlockLootSubProvider {
        ModBlockLoot(LootTableSubProvider.Context context) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), context);
        }

        @Override
        protected void generate() {
            for (Block block : this.getKnownBlocks()) {
                this.add(block, this.createNameableBlockEntityTable(block));
            }
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            return FoodContent.blocks().stream().<Block>map(DeferredBlock::get).toList();
        }
    }
}
