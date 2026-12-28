package com.terraviva.datagen;

import com.terraviva.food.FoodContent;
import com.terraviva.food.IceboxBlock;
import com.terraviva.health.HealthContent;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredItem;

/** Modelos de blocos e itens. */
final class ModModels extends ModelProvider {
    ModModels(PackOutput output) {
        super(output);
    }

    @Override
    protected void registerModels(BlockModelGenerators blocks, ItemModelGenerators items) {
        blocks.createTrivialBlock(FoodContent.SALTING_BARREL.get(), TexturedModel.CUBE_BOTTOM_TOP);
        blocks.createFurnace(FoodContent.IMPROVED_SMOKER.get(), TexturedModel.ORIENTABLE);
        createIcebox(blocks, FoodContent.ICEBOX.get());
        flat(items, FoodContent.SALT);
        flat(items, FoodContent.SPOILED_FOOD);
        flat(items, HealthContent.LEATHER_CANTEEN);
        flat(items, HealthContent.CHARCOAL_FILTER);
    }

    /** Com gelo, a tampa mostra o frio. */
    private static void createIcebox(BlockModelGenerators blocks, Block icebox) {
        var warm = BlockModelGenerators.plainVariant(TexturedModel.CUBE_BOTTOM_TOP.create(icebox, blocks.modelOutput));
        var cold = BlockModelGenerators.plainVariant(TexturedModel.CUBE_BOTTOM_TOP.get(icebox)
                .updateTextures(textures -> textures.put(TextureSlot.TOP, TextureMapping.getBlockTexture(icebox, "_top_cold")))
                .createWithSuffix(icebox, "_cold", blocks.modelOutput));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(icebox)
                .with(BlockModelGenerators.createBooleanModelDispatch(IceboxBlock.COLD, cold, warm)));
    }

    private static void flat(ItemModelGenerators items, DeferredItem<? extends Item> item) {
        items.generateFlatItem(item.get(), ModelTemplates.FLAT_ITEM);
    }
}
