package com.terraviva.forge;

import com.terraviva.TerraViva;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Blocos, itens, componentes e tags do módulo de forja. */
public final class ForgeContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraViva.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraViva.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TerraViva.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TerraViva.MOD_ID);

    /** O que o rebolo afia. */
    public static final TagKey<Item> SHARPENABLE = tag("sharpenable");
    /** Peças de metal que a forja aquece e que podem ser temperadas. */
    public static final TagKey<Item> TEMPERABLE = tag("temperable");
    public static final TagKey<Item> FORGE_FUEL = tag("forge_fuel");
    /** Itens que, em uma das mãos, protegem do metal quente na outra. */
    public static final TagKey<Item> HAND_PROTECTION = tag("hand_protection");

    // Os componentes que mudam com o uso não repetem a animação de trocar de item, como o dano do jogo.
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Sharpness>> SHARPNESS = COMPONENTS.registerComponentType(
            "sharpness", builder -> builder.persistent(Sharpness.CODEC).networkSynchronized(Sharpness.STREAM_CODEC).ignoreSwapAnimation());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<MetalHeat>> METAL_HEAT = COMPONENTS.registerComponentType(
            "metal_heat", builder -> builder.persistent(MetalHeat.CODEC).networkSynchronized(MetalHeat.STREAM_CODEC).ignoreSwapAnimation());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Tempering>> TEMPERING = COMPONENTS.registerComponentType(
            "tempering", builder -> builder.persistent(Tempering.CODEC).networkSynchronized(Tempering.STREAM_CODEC));

    public static final DeferredBlock<ForgeBlock> FORGE = BLOCKS.registerBlock("forge", ForgeBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(3.5F).requiresCorrectToolForDrops().sound(BlockSoundSets.STONE)
                    .lightLevel(state -> state.getValue(ForgeBlock.LIT) ? 14 : 0));
    public static final DeferredBlock<SharpeningWheelBlock> SHARPENING_WHEEL = BLOCKS.registerBlock("sharpening_wheel", SharpeningWheelBlock::new,
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2, 6).requiresCorrectToolForDrops().sound(BlockSoundSets.STONE).noOcclusion());
    /** Existe só no mundo: é um caldeirão comum que recebeu óleo. */
    public static final DeferredBlock<OilCauldronBlock> OIL_CAULDRON = BLOCKS.registerBlock("oil_cauldron", OilCauldronBlock::new,
            () -> BlockBehaviour.Properties.ofFullCopy(Blocks.CAULDRON));

    public static final Supplier<BlockEntityType<ForgeBlockEntity>> FORGE_ENTITY =
            BLOCK_ENTITIES.register("forge", () -> new BlockEntityType<>(ForgeBlockEntity::new, Set.of(FORGE.get())));

    public static final DeferredItem<BlockItem> FORGE_ITEM = ITEMS.registerSimpleBlockItem(FORGE);
    public static final DeferredItem<BlockItem> SHARPENING_WHEEL_ITEM = ITEMS.registerSimpleBlockItem(SHARPENING_WHEEL);
    public static final DeferredItem<Item> QUENCHING_OIL = ITEMS.registerSimpleItem("quenching_oil",
            properties -> properties.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE));

    private ForgeContent() {
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, TerraViva.id(path));
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(ForgeContent::fillCreativeTabs);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(FORGE);
            event.accept(SHARPENING_WHEEL);
        } else if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(QUENCHING_OIL);
        }
    }
}
