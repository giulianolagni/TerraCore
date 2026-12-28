package com.terracore.expedition;

import com.terracore.TerraCore;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Saco de dormir e trenó de carga. */
public final class ExpeditionContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);
    private static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(TerraCore.MOD_ID);

    public static final DeferredBlock<SleepingBagBlock> SLEEPING_BAG = BLOCKS.registerBlock("sleeping_bag", SleepingBagBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.2F).sound(BlockSoundSets.WOOL).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> SLEEPING_BAG_ITEM = ITEMS.registerSimpleBlockItem(SLEEPING_BAG, properties -> properties.stacksTo(1));

    /** Os itens do trenó caem com ele; não há tabela de saque. */
    public static final DeferredHolder<EntityType<?>, EntityType<CargoSled>> CARGO_SLED = ENTITIES.registerEntityType("cargo_sled",
            CargoSled::new, MobCategory.MISC, builder -> builder.noLootTable().sized(1.25F, 0.75F).eyeHeight(0.75F).clientTrackingRange(10));
    public static final DeferredItem<BoatItem> CARGO_SLED_ITEM = ITEMS.registerItem("cargo_sled", BoatItem::new,
            properties -> properties.stacksTo(1).spawns(CARGO_SLED.get()));

    private ExpeditionContent() {
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        modBus.addListener(ExpeditionContent::fillCreativeTabs);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(SLEEPING_BAG_ITEM);
            event.accept(CARGO_SLED_ITEM);
        }
    }
}
