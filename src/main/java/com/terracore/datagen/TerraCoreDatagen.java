package com.terracore.datagen;

import com.terracore.TerraCore;
import com.terracore.core.CryogenicCore;
import com.terracore.core.Hardship;
import com.terracore.core.ModSounds;
import com.terracore.disaster.DisasterContent;
import com.terracore.disaster.LightningCondenserBlock;
import com.terracore.ecology.FloraContent;
import com.terracore.ecology.SeasonalPlantBlock;
import com.terracore.engineering.EngineeringContent;
import com.terracore.expedition.ExpeditionContent;
import com.terracore.food.FoodContent;
import com.terracore.food.IceboxBlock;
import com.terracore.food.KitchenContent;
import com.terracore.forge.ForgeContent;
import com.terracore.instrument.InstrumentContent;
import com.terracore.livestock.LivestockContent;
import com.terracore.shelter.ShelterContent;
import com.terracore.thermal.ClothingContent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import net.minecraft.advancements.predicates.StatePropertiesPredicate;
import net.minecraft.client.data.models.EquipmentAssetProvider;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.functions.ApplyBonusCount;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.predicates.MatchBlock;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.data.SoundDefinition;
import net.neoforged.neoforge.common.data.SoundDefinitionsProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.data.event.GatherDataRegistryEntriesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Registra os geradores. É chamado pelo ponto de entrada do cliente, porque os modelos só existem lá. */
public final class TerraCoreDatagen {
    private TerraCoreDatagen() {
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(TerraCoreDatagen::gatherRegistries);
        modBus.addListener(TerraCoreDatagen::gatherProviders);
    }

    private static void gatherRegistries(GatherDataRegistryEntriesEvent event) {
        event.recipe(ModRecipes::new)
                .advancement(ModAdvancements::new)
                .lootTable(new LootTableProvider.SubProviderEntry(ModBlockLoot::new, LootContextParamSets.BLOCK),
                        new LootTableProvider.SubProviderEntry(HarvestLoot::new, LootContextParamSets.BLOCK_INTERACT))
                .add(Registries.DAMAGE_TYPE, context -> {
                    for (var key : Hardship.DAMAGE_TYPES) {
                        context.register(key, new DamageType("terracore." + key.identifier().getPath(), 0));
                    }
                })
                .add(Registries.VILLAGER_TRADE, ModTrades::trades)
                .add(Registries.TRADE_SET, ModTrades::tradeSets)
                .add(Registries.FEATURE, ModWorldgen::features)
                .add(Registries.PLACED_FEATURE, ModWorldgen::placedFeatures)
                .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, ModWorldgen::biomeModifiers);
    }

    private static void gatherProviders(GatherDataEvent.Client event) {
        event.addProvider(ModTags.BlockTagData::new);
        event.addProvider(ModTags.ItemTagData::new);
        event.addProvider(ModTags.EntityTypeTagData::new);
        event.addProvider(ModTags.DamageTypeTagData::new);
        event.addProvider(ModTags.BiomeTagData::new);
        event.addProvider(ModDataMaps::new);
        event.addProvider(ModModels::new);
        event.addProvider(WearableAssets::new);
        event.addProvider(AmbientSounds::new);
    }

    /** O que cada carga do condensador e cada planta silvestre rendem com um clique. */
    private record HarvestLoot(LootTableSubProvider.Context output) implements LootTableSubProvider {
        @Override
        public void run() {
            this.output.accept(LightningCondenserBlock.HARVEST, LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                    .add(drop(Items.REDSTONE, 4, 2, 4))
                    .add(drop(Items.GLOWSTONE_DUST, 3, 1, 3))
                    .add(drop(Items.QUARTZ, 3, 1, 2))
                    .add(drop(Items.AMETHYST_SHARD, 2, 1, 2))
                    .add(drop(Items.EXPERIENCE_BOTTLE, 2, 1, 1))));
            this.plant(FloraContent.MEDICINAL_HERB, 1, 2);
            this.plant(FloraContent.WILD_RASPBERRY, 2, 3);
            this.plant(FloraContent.GOLDEN_CHANTERELLE, 1, 2);
        }

        private void plant(DeferredBlock<SeasonalPlantBlock> plant, int min, int max) {
            this.output.accept(plant.get().harvestTable(), LootTable.lootTable().withPool(LootPool.lootPool().setRolls(ContextIntProviders.exactly(1))
                    .add(drop(plant.asItem(), 1, min, max))));
        }

        private static LootPoolEntryContainer.Builder<?> drop(Item item, int weight, int min, int max) {
            return LootItem.lootTableItem(item).setWeight(weight).apply(SetItemCountFunction.setCount(ContextIntProviders.between(min, max)));
        }
    }

    /** Aparência das roupas no corpo. */
    private static final class WearableAssets extends EquipmentAssetProvider {
        WearableAssets(PackOutput output) {
            super(output);
        }

        @Override
        protected void registerModels(BiConsumer<ResourceKey<EquipmentAsset>, EquipmentClientInfo> output) {
            for (var asset : List.of(DisasterContent.SNOW_BOOTS_ASSET, DisasterContent.SKIS_ASSET)) {
                output.accept(asset, EquipmentClientInfo.builder().addMainHumanoidLayer(asset.identifier(), false).build());
            }
            for (var asset : List.of(ClothingContent.FUR_ASSET, ClothingContent.LINEN_ASSET, ClothingContent.CLIMATE_ASSET)) {
                output.accept(asset, EquipmentClientInfo.builder().addHumanoidLayers(asset.identifier()).build());
            }
        }
    }

    /** Cada som do ambiente é um arquivo só, com a própria legenda. */
    private static final class AmbientSounds extends SoundDefinitionsProvider {
        AmbientSounds(PackOutput output) {
            super(output);
        }

        @Override
        public void registerSounds() {
            ModSounds.all().forEach(sound -> {
                String name = sound.getId().getPath();
                this.add(sound.get(), SoundDefinition.definition().subtitle("subtitles.terracore." + name)
                        .with(SoundDefinition.Sound.sound(TerraCore.id(name.replace('.', '/')), SoundDefinition.SoundType.SOUND)));
            });
        }
    }

    /** Os blocos soltam a si mesmos, e os que têm inventário ou estado mantêm o nome dado na bigorna. */
    private static final class ModBlockLoot extends BlockLootSubProvider {
        ModBlockLoot(LootTableSubProvider.Context context) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), context);
        }

        @Override
        protected void generate() {
            nameable().stream().filter(block -> block != FoodContent.ICEBOX.get()).forEach(block -> this.add(block, this.createNameableBlockEntityTable(block)));
            this.add(FoodContent.ICEBOX.get(), this::createIceboxTable);
            this.dropSelf(ForgeContent.SHARPENING_WHEEL.get());
            this.dropSelf(DisasterContent.LIGHTNING_CONDENSER.get());
            this.dropSelf(DisasterContent.WEATHER_STATION.get());
            // O feno que sobrou é somado pelo próprio bloco.
            this.dropSelf(LivestockContent.HAY_TROUGH.get());
            this.dropSelf(ExpeditionContent.SLEEPING_BAG.get());
            EngineeringContent.blocks().forEach(block -> this.dropSelf(block.get()));
            InstrumentContent.blocks().forEach(block -> this.dropSelf(block.get()));
            // A tenda guarda o próprio item e o solta uma só vez, seja qual for o pedaço quebrado.
            this.add(ShelterContent.PORTABLE_TENT.get(), noDrop());
            this.dropOther(ForgeContent.OIL_CAULDRON.get(), Items.CAULDRON);
            FloraContent.plants().forEach(plant -> this.add(plant.get(), this::createPlantTable));
        }

        /** O núcleo criogênico instalado cai junto com a caixa. */
        private LootTable.Builder createIceboxTable(Block icebox) {
            var upgraded = MatchBlock.blockMatches(this.blocks, icebox,
                    StatePropertiesPredicate.Builder.properties().hasProperty(IceboxBlock.CRYOGENIC, true));
            return this.createNameableBlockEntityTable(icebox).withPool(this.applyExplosionCondition(CryogenicCore.ITEM,
                    LootPool.lootPool().when(upgraded).add(LootItem.lootTableItem(CryogenicCore.ITEM))));
        }

        /** Uma muda sempre volta; a planta madura rende mais, e a Fortuna aumenta. */
        private LootTable.Builder createPlantTable(Block plant) {
            var ripe = MatchBlock.blockMatches(this.blocks, plant,
                    StatePropertiesPredicate.Builder.properties().hasProperty(SeasonalPlantBlock.AGE, SeasonalPlantBlock.RIPE));
            return this.applyExplosionDecay(plant, LootTable.lootTable()
                    .withPool(LootPool.lootPool().add(LootItem.lootTableItem(plant)))
                    .withPool(LootPool.lootPool().when(ripe).add(LootItem.lootTableItem(plant))
                            .apply(SetItemCountFunction.setCount(ContextIntProviders.between(1, 2)))
                            .apply(ApplyBonusCount.addUniformBonusCount(this.enchantments.getOrThrow(Enchantments.FORTUNE)))));
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            List<Block> blocks = new ArrayList<>(nameable());
            blocks.add(ForgeContent.SHARPENING_WHEEL.get());
            blocks.add(ForgeContent.OIL_CAULDRON.get());
            blocks.add(DisasterContent.LIGHTNING_CONDENSER.get());
            blocks.add(DisasterContent.WEATHER_STATION.get());
            blocks.add(LivestockContent.HAY_TROUGH.get());
            blocks.add(ExpeditionContent.SLEEPING_BAG.get());
            blocks.add(ShelterContent.PORTABLE_TENT.get());
            EngineeringContent.blocks().forEach(block -> blocks.add(block.get()));
            InstrumentContent.blocks().forEach(block -> blocks.add(block.get()));
            FloraContent.plants().forEach(plant -> blocks.add(plant.get()));
            return blocks;
        }

        private static List<Block> nameable() {
            return Stream.concat(Stream.of(FoodContent.blocks(), KitchenContent.blocks()).flatMap(List::stream).<Block>map(DeferredBlock::get),
                    Stream.of(ForgeContent.FORGE.get())).toList();
        }
    }
}
