package com.terracore.instrument;

import com.terracore.TerraCore;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocos dos instrumentos. */
public final class InstrumentContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TerraCore.MOD_ID);

    public static final DeferredBlock<WeathervaneBlock> WEATHERVANE = BLOCKS.registerBlock("weathervane", WeathervaneBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1, 6).sound(BlockSoundSets.COPPER)
                    .forceSolidOff().noOcclusion().pushReaction(PushReaction.POPPED));
    public static final DeferredBlock<WallCalendarBlock> WALL_CALENDAR = BLOCKS.registerBlock("wall_calendar", WallCalendarBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5F).sound(BlockSoundSets.WOOD)
                    .noCollision().forceSolidOff().noOcclusion().ignitedByLava().pushReaction(PushReaction.POPPED));
    public static final DeferredBlock<WallThermometerBlock> WALL_THERMOMETER = BLOCKS.registerBlock("wall_thermometer", WallThermometerBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.5F).sound(BlockSoundSets.WOOD)
                    .noCollision().forceSolidOff().noOcclusion().pushReaction(PushReaction.POPPED));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WeathervaneBlockEntity>> WEATHERVANE_ENTITY =
            BLOCK_ENTITIES.register("weathervane", () -> new BlockEntityType<>(WeathervaneBlockEntity::new, Set.of(WEATHERVANE.get())));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WallCalendarBlockEntity>> WALL_CALENDAR_ENTITY =
            BLOCK_ENTITIES.register("wall_calendar", () -> new BlockEntityType<>(WallCalendarBlockEntity::new, Set.of(WALL_CALENDAR.get())));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WallThermometerBlockEntity>> WALL_THERMOMETER_ENTITY =
            BLOCK_ENTITIES.register("wall_thermometer", () -> new BlockEntityType<>(WallThermometerBlockEntity::new, Set.of(WALL_THERMOMETER.get())));

    public static final DeferredItem<BlockItem> WEATHERVANE_ITEM = ITEMS.registerSimpleBlockItem(WEATHERVANE);
    public static final DeferredItem<BlockItem> WALL_CALENDAR_ITEM = ITEMS.registerSimpleBlockItem(WALL_CALENDAR);
    public static final DeferredItem<BlockItem> WALL_THERMOMETER_ITEM = ITEMS.registerSimpleBlockItem(WALL_THERMOMETER);

    private InstrumentContent() {
    }

    public static List<DeferredBlock<? extends Block>> blocks() {
        return List.of(WEATHERVANE, WALL_CALENDAR, WALL_THERMOMETER);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(InstrumentContent::fillCreativeTabs);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            blocks().forEach(event::accept);
        } else if (event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            event.accept(WALL_THERMOMETER);
        }
    }
}
