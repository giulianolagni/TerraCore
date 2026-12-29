package com.terracore.gametest;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Conteúdo de um mod que não conhece o TerraCore. Só os arquivos em {@code src/gametest/resources/data/terracore}, no
 * formato do DATAPACKS.md, ligam os dois.
 */
final class OtherModContent {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerraCoreGameTests.MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerraCoreGameTests.MOD_ID);

    static final DeferredItem<Item> RATION = ITEMS.registerSimpleItem("ration",
            properties -> properties.food(new FoodProperties.Builder().nutrition(8).saturationModifier(0.5F).build()));
    static final DeferredItem<Item> SCARF = ITEMS.registerSimpleItem("scarf", properties -> properties.equippable(EquipmentSlot.HEAD));
    static final DeferredItem<Item> PARKA = ITEMS.registerSimpleItem("parka", properties -> properties.equippable(EquipmentSlot.CHEST));

    static final DeferredBlock<Block> CABBAGE = BLOCKS.registerSimpleBlock("cabbage", BlockBehaviour.Properties::of);
    static final DeferredBlock<Block> HEATER = BLOCKS.registerSimpleBlock("heater", BlockBehaviour.Properties::of);
    static final DeferredBlock<Block> COOLER = BLOCKS.registerSimpleBlock("cooler", BlockBehaviour.Properties::of);
    static final DeferredBlock<Block> FOAM = BLOCKS.registerSimpleBlock("foam", BlockBehaviour.Properties::of);

    private OtherModContent() {
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
    }
}
