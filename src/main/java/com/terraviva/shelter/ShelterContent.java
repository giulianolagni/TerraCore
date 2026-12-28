package com.terraviva.shelter;

import com.terraviva.TerraViva;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocos e itens do módulo de abrigo. */
public final class ShelterContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraViva.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraViva.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TerraViva.MOD_ID);

    /** Conta como sólida para o mapa de altura, que decide onde a chuva e o vento chegam. */
    public static final DeferredBlock<TentBlock> PORTABLE_TENT = BLOCKS.registerBlock("portable_tent", TentBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOL).strength(0.8F).sound(BlockSoundSets.WOOL).noOcclusion().forceSolidOn()
                    .ignitedByLava().pushReaction(PushReaction.IMMOVEABLE));

    public static final Supplier<BlockEntityType<TentBlockEntity>> TENT_ENTITY =
            BLOCK_ENTITIES.register("portable_tent", () -> new BlockEntityType<>(TentBlockEntity::new, Set.of(PORTABLE_TENT.get())));

    public static final DeferredItem<TentItem> PORTABLE_TENT_ITEM = ITEMS.registerItem("portable_tent",
            properties -> new TentItem(PORTABLE_TENT.get(), properties), properties -> properties.stacksTo(1).useBlockDescriptionPrefix());

    private ShelterContent() {
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(ShelterContent::fillCreativeTabs);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(PORTABLE_TENT_ITEM);
        }
    }
}
