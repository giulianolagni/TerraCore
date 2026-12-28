package com.terraviva.datagen;

import com.terraviva.core.Hardship;
import com.terraviva.food.FoodContent;
import com.terraviva.forge.ForgeContent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Items;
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
                    for (var key : Hardship.DAMAGE_TYPES) {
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

    /** Os blocos soltam a si mesmos, e os que têm inventário ou estado mantêm o nome dado na bigorna. */
    private static final class ModBlockLoot extends BlockLootSubProvider {
        ModBlockLoot(LootTableSubProvider.Context context) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), context);
        }

        @Override
        protected void generate() {
            nameable().forEach(block -> this.add(block, this.createNameableBlockEntityTable(block)));
            this.dropSelf(ForgeContent.SHARPENING_WHEEL.get());
            this.dropOther(ForgeContent.OIL_CAULDRON.get(), Items.CAULDRON);
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            List<Block> blocks = new ArrayList<>(nameable());
            blocks.add(ForgeContent.SHARPENING_WHEEL.get());
            blocks.add(ForgeContent.OIL_CAULDRON.get());
            return blocks;
        }

        private static List<Block> nameable() {
            return Stream.concat(FoodContent.blocks().stream().<Block>map(DeferredBlock::get), Stream.of(ForgeContent.FORGE.get())).toList();
        }
    }
}
