package com.terraviva.datagen;

import com.terraviva.TerraViva;
import com.terraviva.agriculture.AgricultureModule;
import com.terraviva.disaster.DisasterContent;
import com.terraviva.disaster.LightningCondenserBlock;
import com.terraviva.disaster.WeatherStationBlock;
import com.terraviva.food.FoodContent;
import com.terraviva.food.IceboxBlock;
import com.terraviva.forge.ForgeBlock;
import com.terraviva.forge.ForgeContent;
import com.terraviva.health.HealthContent;
import java.util.Optional;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LayeredCauldronBlock;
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
        createForge(blocks, ForgeContent.FORGE.get());
        createSharpeningWheel(blocks, ForgeContent.SHARPENING_WHEEL.get());
        createOilCauldron(blocks, ForgeContent.OIL_CAULDRON.get());
        flat(items, ForgeContent.QUENCHING_OIL);
        flat(items, AgricultureModule.COMPOST);
        createWeatherStation(blocks, DisasterContent.WEATHER_STATION.get());
        createLightningCondenser(blocks, DisasterContent.LIGHTNING_CONDENSER.get());
        flat(items, DisasterContent.BAROMETER);
        flat(items, DisasterContent.SNOW_BOOTS);
        flat(items, DisasterContent.SKIS);
    }

    /** A luz do painel acende quando há algo na previsão. */
    private static void createWeatherStation(BlockModelGenerators blocks, Block station) {
        TextureSlot top = TextureSlot.TOP;
        ModelTemplate template = new ModelTemplate(Optional.of(TerraViva.id("block/template_weather_station")), Optional.empty(), top, TextureSlot.SIDE);
        TextureMapping calm = new TextureMapping().put(top, TextureMapping.getBlockTexture(station, "_top"))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(station, "_side"));
        TextureMapping warning = new TextureMapping().put(top, TextureMapping.getBlockTexture(station, "_top"))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(station, "_side_on"));
        var off = BlockModelGenerators.plainVariant(template.create(station, calm, blocks.modelOutput));
        var on = BlockModelGenerators.plainVariant(template.createWithSuffix(station, "_on", warning, blocks.modelOutput));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(station)
                .with(PropertyDispatch.initial(WeatherStationBlock.POWER).generate(power -> power == 0 ? off : on)));
    }

    /** Aproveita a forma do para-raios do jogo. A textura muda conforme a carga. */
    private static void createLightningCondenser(BlockModelGenerators blocks, Block condenser) {
        var empty = BlockModelGenerators.plainVariant(ModelTemplates.LIGHTNING_ROD.create(condenser, TextureMapping.defaultTexture(condenser), blocks.modelOutput));
        var charged = BlockModelGenerators.plainVariant(ModelTemplates.LIGHTNING_ROD.createWithSuffix(condenser, "_charged",
                TextureMapping.defaultTexture(TextureMapping.getBlockTexture(condenser, "_charged")), blocks.modelOutput));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(condenser)
                .with(PropertyDispatch.initial(LightningCondenserBlock.CHARGE).generate(charge -> charge == 0 ? empty : charged))
                .with(BlockModelGenerators.ROTATIONS_COLUMN_WITH_FACING));
    }

    /** Acesa, mostra as brasas na frente e no topo. */
    private static void createForge(BlockModelGenerators blocks, Block forge) {
        var unlit = BlockModelGenerators.plainVariant(TexturedModel.ORIENTABLE.create(forge, blocks.modelOutput));
        var lit = BlockModelGenerators.plainVariant(TexturedModel.ORIENTABLE.get(forge)
                .updateTextures(textures -> textures.put(TextureSlot.FRONT, TextureMapping.getBlockTexture(forge, "_front_on"))
                        .put(TextureSlot.TOP, TextureMapping.getBlockTexture(forge, "_top_on")))
                .createWithSuffix(forge, "_on", blocks.modelOutput));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(forge)
                .with(BlockModelGenerators.createBooleanModelDispatch(ForgeBlock.LIT, lit, unlit))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    /** Aproveita a forma da pedra de amolar do jogo, com texturas próprias. */
    private static void createSharpeningWheel(BlockModelGenerators blocks, Block wheel) {
        TextureSlot pivot = TextureSlot.create("pivot");
        TextureSlot round = TextureSlot.create("round");
        TextureSlot leg = TextureSlot.create("leg");
        ModelTemplate template = new ModelTemplate(Optional.of(Identifier.withDefaultNamespace("block/grindstone")), Optional.empty(),
                pivot, round, TextureSlot.SIDE, leg, TextureSlot.PARTICLE);
        var model = BlockModelGenerators.plainVariant(template.create(wheel, new TextureMapping()
                .put(pivot, TextureMapping.getBlockTexture(wheel, "_pivot"))
                .put(round, TextureMapping.getBlockTexture(wheel, "_round"))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(wheel, "_side"))
                .put(leg, TextureMapping.getBlockTexture(wheel, "_leg"))
                .put(TextureSlot.PARTICLE, TextureMapping.getBlockTexture(wheel, "_side")), blocks.modelOutput));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(wheel, model).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    private static void createOilCauldron(BlockModelGenerators blocks, Block cauldron) {
        TextureMapping textures = TextureMapping.cauldron(TextureMapping.getBlockTexture(cauldron, "_content"));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(cauldron).with(PropertyDispatch.initial(LayeredCauldronBlock.LEVEL)
                .select(1, BlockModelGenerators.plainVariant(ModelTemplates.CAULDRON_LEVEL1.createWithSuffix(cauldron, "_level1", textures, blocks.modelOutput)))
                .select(2, BlockModelGenerators.plainVariant(ModelTemplates.CAULDRON_LEVEL2.createWithSuffix(cauldron, "_level2", textures, blocks.modelOutput)))
                .select(3, BlockModelGenerators.plainVariant(ModelTemplates.CAULDRON_FULL.createWithSuffix(cauldron, "_full", textures, blocks.modelOutput)))));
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
