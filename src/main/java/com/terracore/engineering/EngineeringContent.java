package com.terracore.engineering;

import com.terracore.TerraCore;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocos, itens e tags do módulo de engenharia térmica. */
public final class EngineeringContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCore.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TerraCore.MOD_ID);

    /** O que a fogueira reforçada, o forno e a caldeira queimam. */
    public static final TagKey<Item> HEATING_FUEL = TagKey.create(Registries.ITEM, TerraCore.id("heating_fuel"));

    public static final DeferredBlock<ReinforcedCampfireBlock> REINFORCED_CAMPFIRE = BLOCKS.registerBlock("reinforced_campfire", ReinforcedCampfireBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2).sound(BlockSoundSets.STONE).noOcclusion()
                    .lightLevel(state -> state.getValue(ReinforcedCampfireBlock.LIT) ? 15 : 0));
    public static final DeferredBlock<BrickOvenBlock> BRICK_OVEN = BLOCKS.registerBlock("brick_oven", BrickOvenBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(3, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.STONE)
                    .lightLevel(state -> state.getValue(BrickOvenBlock.LIT) ? 13 : state.getValue(BrickOvenBlock.WARMTH)));
    public static final DeferredBlock<WaterWheelBlock> WATER_WHEEL = BLOCKS.registerBlock("water_wheel", WaterWheelBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2).sound(BlockSoundSets.WOOD).noOcclusion().randomTicks());
    public static final DeferredBlock<BoilerBlock> STEAM_BOILER = BLOCKS.registerBlock("steam_boiler", BoilerBlock::new,
            () -> metal().lightLevel(state -> state.getValue(BoilerBlock.LIT) ? 13 : 0));
    public static final DeferredBlock<HeatPipeBlock> HEAT_PIPE = BLOCKS.registerBlock("heat_pipe", HeatPipeBlock::new, () -> metal().noOcclusion());
    public static final DeferredBlock<RadiatorBlock> RADIATOR = BLOCKS.registerBlock("radiator", RadiatorBlock::new,
            () -> metal().lightLevel(state -> state.getValue(RadiatorBlock.LIT) ? 4 : 0));

    public static final Supplier<BlockEntityType<BrickOvenBlockEntity>> BRICK_OVEN_ENTITY =
            BLOCK_ENTITIES.register("brick_oven", () -> new BlockEntityType<>(BrickOvenBlockEntity::new, Set.of(BRICK_OVEN.get())));
    public static final Supplier<BlockEntityType<BoilerBlockEntity>> BOILER_ENTITY =
            BLOCK_ENTITIES.register("steam_boiler", () -> new BlockEntityType<>(BoilerBlockEntity::new, Set.of(STEAM_BOILER.get())));
    public static final Supplier<BlockEntityType<RadiatorBlockEntity>> RADIATOR_ENTITY =
            BLOCK_ENTITIES.register("radiator", () -> new BlockEntityType<>(RadiatorBlockEntity::new, Set.of(RADIATOR.get())));

    static {
        blocks().forEach(ITEMS::registerSimpleBlockItem);
    }

    private EngineeringContent() {
    }

    /** Blocos do módulo, na ordem em que aparecem no criativo. */
    public static List<DeferredBlock<? extends Block>> blocks() {
        return List.of(REINFORCED_CAMPFIRE, BRICK_OVEN, WATER_WHEEL, STEAM_BOILER, HEAT_PIPE, RADIATOR);
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ReinforcedCampfireBlock.ATTACHMENT_TYPES.register(modBus);
        modBus.addListener(EngineeringContent::extendCampfire);
        modBus.addListener(EngineeringContent::registerCapabilities);
        modBus.addListener(EngineeringContent::fillCreativeTabs);
    }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(3, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.METAL);
    }

    private static void extendCampfire(BlockEntityTypeAddBlocksEvent event) {
        event.modify(BlockEntityTypes.CAMPFIRE, REINFORCED_CAMPFIRE.get());
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, BOILER_ENTITY.get(), (boiler, side) -> boiler.fuelHandler());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, BOILER_ENTITY.get(), (boiler, side) -> boiler.waterHandler());
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            blocks().forEach(event::accept);
        } else if (event.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
            event.accept(WATER_WHEEL);
        }
    }
}
