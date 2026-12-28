package com.terraviva.food;

import com.terraviva.TerraViva;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.storage.loot.providers.number.ints.ContextIntProviders;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;

/** Blocos e itens do módulo de alimentação. */
public final class FoodContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraViva.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraViva.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TerraViva.MOD_ID);

    public static final DeferredBlock<PreservationBlock> SALTING_BARREL = BLOCKS.registerBlock("salting_barrel",
            properties -> new PreservationBlock(properties, FoodContent.SALTING_BARREL_ENTITY), FoodContent::wooden);
    public static final DeferredBlock<ImprovedSmokerBlock> IMPROVED_SMOKER = BLOCKS.registerBlock("improved_smoker",
            ImprovedSmokerBlock::new, () -> BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.5F).requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(ImprovedSmokerBlock.LIT) ? 13 : 0));
    public static final DeferredBlock<IceboxBlock> ICEBOX = BLOCKS.registerBlock("icebox", IceboxBlock::new, FoodContent::wooden);

    public static final DeferredBlock<PreservationBlock> THERMAL_BARREL = BLOCKS.registerBlock("thermal_barrel",
            properties -> new PreservationBlock(properties, FoodContent.THERMAL_BARREL_ENTITY), FoodContent::wooden);

    public static final Supplier<BlockEntityType<SaltingBarrelBlockEntity>> SALTING_BARREL_ENTITY =
            BLOCK_ENTITIES.register("salting_barrel", () -> new BlockEntityType<>(SaltingBarrelBlockEntity::new, Set.of(SALTING_BARREL.get())));
    public static final Supplier<BlockEntityType<ImprovedSmokerBlockEntity>> IMPROVED_SMOKER_ENTITY =
            BLOCK_ENTITIES.register("improved_smoker", () -> new BlockEntityType<>(ImprovedSmokerBlockEntity::new, Set.of(IMPROVED_SMOKER.get())));
    public static final Supplier<BlockEntityType<IceboxBlockEntity>> ICEBOX_ENTITY =
            BLOCK_ENTITIES.register("icebox", () -> new BlockEntityType<>(IceboxBlockEntity::new, Set.of(ICEBOX.get())));
    public static final Supplier<BlockEntityType<ThermalBarrelBlockEntity>> THERMAL_BARREL_ENTITY =
            BLOCK_ENTITIES.register("thermal_barrel", () -> new BlockEntityType<>(ThermalBarrelBlockEntity::new, Set.of(THERMAL_BARREL.get())));

    public static final DeferredItem<BlockItem> SALTING_BARREL_ITEM = ITEMS.registerSimpleBlockItem(SALTING_BARREL);
    public static final DeferredItem<BlockItem> IMPROVED_SMOKER_ITEM = ITEMS.registerSimpleBlockItem(IMPROVED_SMOKER);
    public static final DeferredItem<BlockItem> ICEBOX_ITEM = ITEMS.registerSimpleBlockItem(ICEBOX);
    public static final DeferredItem<BlockItem> THERMAL_BARREL_ITEM = ITEMS.registerSimpleBlockItem(THERMAL_BARREL);
    public static final DeferredItem<Item> SALT = ITEMS.registerSimpleItem("salt");
    /** O que resta de um alimento vencido: mata pouca fome e vira composto. */
    public static final DeferredItem<Item> SPOILED_FOOD = ITEMS.registerSimpleItem("spoiled_food",
            properties -> properties.food(new FoodProperties.Builder().nutrition(1).build()).compostable(ContextIntProviders.COMPOSTABLE_LOW));

    private FoodContent() {
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(FoodContent::registerCapabilities);
        modBus.addListener(FoodContent::fillCreativeTabs);
    }

    /** Blocos do módulo, na ordem em que aparecem no criativo. */
    public static List<DeferredBlock<? extends Block>> blocks() {
        return List.of(SALTING_BARREL, IMPROVED_SMOKER, ICEBOX, THERMAL_BARREL);
    }

    private static BlockBehaviour.Properties wooden() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.5F).sound(BlockSoundSets.WOOD).ignitedByLava();
    }

    /** A caixa de gelo fica de fora, porque tubos poderiam tirar dela alimentos parados no tempo. */
    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, SALTING_BARREL_ENTITY.get(), (entity, side) -> VanillaContainerWrapper.of(entity));
        event.registerBlockEntity(Capabilities.Item.BLOCK, THERMAL_BARREL_ENTITY.get(), (entity, side) -> VanillaContainerWrapper.of(entity));
        event.registerBlockEntity(Capabilities.Item.BLOCK, IMPROVED_SMOKER_ENTITY.get(), (entity, side) -> VanillaContainerWrapper.of(entity));
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            blocks().forEach(event::accept);
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(SALT);
        } else if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(SPOILED_FOOD);
        }
    }
}
