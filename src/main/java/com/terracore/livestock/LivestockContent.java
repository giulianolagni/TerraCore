package com.terracore.livestock;

import com.terracore.TerraCore;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/** O cocho de feno. */
public final class LivestockContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);
    private static final DeferredRegister<PoiType> POI_TYPES = DeferredRegister.create(Registries.POINT_OF_INTEREST_TYPE, TerraCore.MOD_ID);

    /** Porções que cada item põe no cocho, no data map {@code terracore:trough_feed}. */
    public static final DataMapType<Item, Integer> FEED = DataMapType.builder(TerraCore.id("trough_feed"), Registries.ITEM,
            ExtraCodecs.POSITIVE_INT).synced(ExtraCodecs.POSITIVE_INT, true).build();

    public static final DeferredBlock<HayTroughBlock> HAY_TROUGH = BLOCKS.registerBlock("hay_trough", HayTroughBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2, 3).sound(BlockSoundSets.WOOD).noOcclusion().ignitedByLava());
    public static final DeferredItem<BlockItem> HAY_TROUGH_ITEM = ITEMS.registerSimpleBlockItem(HAY_TROUGH);

    /** Permite aos animais achar um cocho sem varrer blocos. */
    static final ResourceKey<PoiType> HAY_TROUGH_POI = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, TerraCore.id("hay_trough"));

    static {
        POI_TYPES.register(HAY_TROUGH_POI.identifier().getPath(),
                () -> new PoiType(Set.copyOf(HAY_TROUGH.get().getStateDefinition().getPossibleStates()), 0, 1));
    }

    private LivestockContent() {
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        POI_TYPES.register(modBus);
        modBus.addListener(LivestockContent::registerDataMaps);
        modBus.addListener(LivestockContent::fillCreativeTabs);
    }

    private static void registerDataMaps(RegisterDataMapTypesEvent event) {
        event.register(FEED);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(HAY_TROUGH);
        }
    }
}
