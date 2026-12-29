package com.terracore.datagen;

import com.terracore.TerraCore;
import com.terracore.agriculture.AgricultureModule;
import com.terracore.almanac.AlmanacModule;
import com.terracore.atlas.AtlasModule;
import com.terracore.core.CryogenicCore;
import com.terracore.disaster.DisasterContent;
import com.terracore.disaster.LightningCondenserBlock;
import com.terracore.disaster.WeatherStationBlock;
import com.terracore.ecology.FloraContent;
import com.terracore.ecology.SeasonalPlantBlock;
import com.terracore.engineering.BrickOvenBlock;
import com.terracore.engineering.EngineeringContent;
import com.terracore.engineering.HeatPipeBlock;
import com.terracore.engineering.RadiatorBlock;
import com.terracore.engineering.ReinforcedCampfireBlock;
import com.terracore.engineering.WaterWheelBlock;
import com.terracore.expedition.ExpeditionContent;
import com.terracore.food.FoodContent;
import com.terracore.food.IceboxBlock;
import com.terracore.food.IronPotBlock;
import com.terracore.food.KitchenContent;
import com.terracore.forge.ForgeBlock;
import com.terracore.forge.ForgeContent;
import com.terracore.health.HealthContent;
import com.terracore.instrument.InstrumentContent;
import com.terracore.instrument.ThermometerMath;
import com.terracore.instrument.WallCalendarBlock;
import com.terracore.instrument.WallThermometerBlock;
import com.terracore.livestock.HayTroughBlock;
import com.terracore.livestock.LivestockContent;
import com.terracore.shelter.ShelterContent;
import com.terracore.shelter.TentBlock;
import com.terracore.thermal.ClothingContent;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.MultiVariant;
import net.minecraft.client.data.models.blockstates.ConditionBuilder;
import net.minecraft.client.data.models.blockstates.MultiPartGenerator;
import net.minecraft.client.data.models.blockstates.MultiVariantGenerator;
import net.minecraft.client.data.models.blockstates.PropertyDispatch;
import net.minecraft.client.data.models.model.ModelLocationUtils;
import net.minecraft.client.data.models.model.ModelTemplate;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.client.data.models.model.TexturedModel;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.neoforged.neoforge.client.model.generators.template.ExtendedModelTemplateBuilder;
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
        flat(items, AlmanacModule.ALMANAC);
        flat(items, AtlasModule.CARTOGRAPHER_COMPASS);
        flat(items, CryogenicCore.ITEM);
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
        createWeathervane(blocks, InstrumentContent.WEATHERVANE.get());
        createWallCalendar(blocks, InstrumentContent.WALL_CALENDAR.get());
        createWallThermometer(blocks, InstrumentContent.WALL_THERMOMETER.get());
        createReinforcedCampfire(blocks, EngineeringContent.REINFORCED_CAMPFIRE.get());
        createBrickOven(blocks, EngineeringContent.BRICK_OVEN.get());
        createWaterWheel(blocks, EngineeringContent.WATER_WHEEL.get());
        blocks.createFurnace(EngineeringContent.STEAM_BOILER.get(), TexturedModel.ORIENTABLE);
        createHeatPipe(blocks, EngineeringContent.HEAT_PIPE.get());
        createRadiator(blocks, EngineeringContent.RADIATOR.get());
        blocks.createTrivialBlock(FoodContent.THERMAL_BARREL.get(), TexturedModel.CUBE_BOTTOM_TOP);
        createTent(blocks, ShelterContent.PORTABLE_TENT.get());
        createHayTrough(blocks, LivestockContent.HAY_TROUGH.get());
        createIronPot(blocks, KitchenContent.IRON_POT.get());
        blocks.createTrivialBlock(KitchenContent.FERMENTATION_BARREL.get(), TexturedModel.CUBE_BOTTOM_TOP);
        flat(items, KitchenContent.PRESERVE_JAR);
        Stream.of(KitchenContent.hotDishes(), KitchenContent.icedDrinks(), KitchenContent.preserves()).flatMap(List::stream).forEach(food -> flat(items, food));
        createSleepingBag(blocks, ExpeditionContent.SLEEPING_BAG.get());
        flat(items, ExpeditionContent.CARGO_SLED_ITEM);
        flat(items, ClothingContent.FUR_PELT);
        flat(items, ClothingContent.LINEN_CLOTH);
        flat(items, HealthContent.SPLINT);
        flat(items, HealthContent.BANDAGE);
        flat(items, HealthContent.HERBAL_TEA);
        flat(items, HealthContent.BERRY_TEA);
        flat(items, FloraContent.DRIED_HERBS);
        flat(items, FloraContent.FOREST_STEW);
        FloraContent.plants().forEach(plant -> blocks.createCrossBlock(plant.get(), BlockModelGenerators.PlantType.NOT_TINTED,
                SeasonalPlantBlock.AGE, 0, 1, 2, 3));
        Stream.of(ClothingContent.FUR_SET, ClothingContent.LINEN_SET, ClothingContent.CLIMATE_SET).flatMap(List::stream).forEach(piece -> flat(items, piece));
    }

    /** A luz do painel acende quando há algo na previsão. */
    private static void createWeatherStation(BlockModelGenerators blocks, Block station) {
        TextureSlot top = TextureSlot.TOP;
        ModelTemplate template = new ModelTemplate(Optional.of(TerraCore.id("block/template_weather_station")), Optional.empty(), top, TextureSlot.SIDE);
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

    /** Só o mastro: a seta gira e é desenhada pelo renderizador da entidade de bloco. O norte do mastro não depende de como ele foi posto. */
    private static void createWeathervane(BlockModelGenerators blocks, Block vane) {
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(vane, model("weathervane")));
        blocks.registerSimpleFlatItemModel(vane.asItem());
    }

    /** Uma folha por fase do ano, mais a em branco. */
    private static void createWallCalendar(BlockModelGenerators blocks, Block calendar) {
        ModelTemplate template = new ModelTemplate(Optional.of(TerraCore.id("block/template_wall_calendar")), Optional.empty(), TextureSlot.FRONT, TextureSlot.SIDE);
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(calendar)
                .with(PropertyDispatch.initial(WallCalendarBlock.PAGE).generate(page -> BlockModelGenerators.plainVariant(
                        template.createWithSuffix(calendar, "_page_" + page, new TextureMapping()
                                .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(calendar, "_page_" + page))
                                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(calendar, "_side")), blocks.modelOutput))))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleFlatItemModel(calendar.asItem());
    }

    /** A coluna cresce com a leitura e muda de cor do frio para o calor. */
    private static void createWallThermometer(BlockModelGenerators blocks, Block thermometer) {
        TextureSlot fluid = TextureSlot.create("fluid");
        TextureMapping textures = new TextureMapping().put(TextureSlot.FRONT, TextureMapping.getBlockTexture(thermometer))
                .put(fluid, TextureMapping.getBlockTexture(thermometer, "_fluid"))
                .put(TextureSlot.PARTICLE, TextureMapping.getBlockTexture(thermometer));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(thermometer)
                .with(PropertyDispatch.initial(WallThermometerBlock.READING).generate(reading -> BlockModelGenerators.plainVariant(
                        thermometerModel(fluid, reading).createWithSuffix(thermometer, "_" + reading, textures, blocks.modelOutput))))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleFlatItemModel(thermometer.asItem());
    }

    private static ModelTemplate thermometerModel(TextureSlot fluid, int reading) {
        float top = 4.5F + 9.5F * reading / ThermometerMath.MAX_READING;
        // A textura do líquido tem cinco faixas de cor, uma ao lado da outra.
        int strip = 3 * thermometerColor(reading);
        return ExtendedModelTemplateBuilder.builder().parent(Identifier.withDefaultNamespace("block/block"))
                .requiredTextureSlot(TextureSlot.FRONT).requiredTextureSlot(fluid).requiredTextureSlot(TextureSlot.PARTICLE)
                .element(board -> board.from(5, 1, 15).to(11, 15, 16).textureAll(TextureSlot.FRONT)
                        .face(Direction.NORTH, face -> face.uvs(5, 1, 11, 15)))
                .element(column -> column.from(7, 2, 14.9F).to(9, top, 15)
                        .face(Direction.NORTH, face -> face.uvs(strip, 16 - top, strip + 2, 14).texture(fluid)))
                .build();
    }

    /** Congelante até -4 °C, frio até 8 °C, ameno até 24 °C, morno até 32 °C e quente acima disso. */
    private static int thermometerColor(int reading) {
        int color = 0;
        for (int last : new int[]{4, 7, 11, 13}) {
            color += reading > last ? 1 : 0;
        }
        return color;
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

    private static MultiVariant model(String name) {
        return BlockModelGenerators.plainVariant(TerraCore.id("block/" + name));
    }

    /** Gira um modelo desenhado para o norte. */
    private static MultiVariant facing(MultiVariant north, Direction direction) {
        return switch (direction) {
            case EAST -> north.with(BlockModelGenerators.Y_ROT_90);
            case SOUTH -> north.with(BlockModelGenerators.Y_ROT_180);
            case WEST -> north.with(BlockModelGenerators.Y_ROT_270);
            case UP -> north.with(BlockModelGenerators.X_ROT_270);
            case DOWN -> north.with(BlockModelGenerators.X_ROT_90);
            case NORTH -> north;
        };
    }

    /** A fogueira do jogo dentro de um anel de pedra. */
    private static void createReinforcedCampfire(BlockModelGenerators blocks, Block campfire) {
        var lit = BlockModelGenerators.plainVariant(ModelLocationUtils.decorateBlockModelLocation("campfire"));
        var unlit = BlockModelGenerators.plainVariant(ModelLocationUtils.decorateBlockModelLocation("campfire_off"));
        MultiPartGenerator parts = MultiPartGenerator.multiPart(campfire).with(model("reinforced_campfire_ring"));
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            // Os modelos do jogo são desenhados para o sul.
            parts.with(new ConditionBuilder().term(ReinforcedCampfireBlock.FACING, direction).term(ReinforcedCampfireBlock.LIT, true), facing(lit, direction.getOpposite()));
            parts.with(new ConditionBuilder().term(ReinforcedCampfireBlock.FACING, direction).term(ReinforcedCampfireBlock.LIT, false), facing(unlit, direction.getOpposite()));
        }
        blocks.blockStateOutput.accept(parts);
        blocks.registerSimpleFlatItemModel(campfire.asItem());
    }

    /** Apagado mas ainda quente, os tijolos da boca ficam em brasa. */
    private static void createBrickOven(BlockModelGenerators blocks, Block oven) {
        var cold = BlockModelGenerators.plainVariant(TexturedModel.ORIENTABLE.create(oven, blocks.modelOutput));
        var warm = ovenFront(blocks, oven, "_warm");
        var lit = ovenFront(blocks, oven, "_on");
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(oven)
                .with(PropertyDispatch.initial(BrickOvenBlock.LIT, BrickOvenBlock.WARMTH).generate((burning, warmth) -> burning ? lit : warmth > 0 ? warm : cold))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    private static MultiVariant ovenFront(BlockModelGenerators blocks, Block oven, String suffix) {
        return BlockModelGenerators.plainVariant(TexturedModel.ORIENTABLE.get(oven)
                .updateTextures(textures -> textures.put(TextureSlot.FRONT, TextureMapping.getBlockTexture(oven, "_front" + suffix)))
                .createWithSuffix(oven, suffix, blocks.modelOutput));
    }

    /** Girando, as texturas são animadas. */
    private static void createWaterWheel(BlockModelGenerators blocks, Block wheel) {
        TextureSlot face = TextureSlot.create("face");
        TextureSlot rim = TextureSlot.create("rim");
        TextureSlot axle = TextureSlot.create("axle");
        ModelTemplate template = new ModelTemplate(Optional.of(TerraCore.id("block/template_water_wheel")), Optional.empty(), face, rim, axle);
        Function<String, MultiVariant> variant = suffix -> BlockModelGenerators.plainVariant(template.createWithSuffix(wheel, suffix, new TextureMapping()
                .put(face, TextureMapping.getBlockTexture(wheel, "_face" + suffix)).put(rim, TextureMapping.getBlockTexture(wheel, "_rim" + suffix))
                .put(axle, TextureMapping.getBlockTexture(wheel, "_axle")), blocks.modelOutput));
        var still = variant.apply("");
        var turning = variant.apply("_turning");
        var frozen = variant.apply("_frozen");
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(wheel)
                .with(PropertyDispatch.initial(WaterWheelBlock.FROZEN, WaterWheelBlock.FLOW).generate((ice, flow) -> ice ? frozen : flow > 0 ? turning : still))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
    }

    /** A caixa de madeira com uma camada de feno por estágio, desenhadas ao longo do eixo X. */
    private static void createHayTrough(BlockModelGenerators blocks, Block trough) {
        MultiPartGenerator parts = MultiPartGenerator.multiPart(trough);
        for (Direction.Axis axis : HayTroughBlock.AXIS.getPossibleValues()) {
            Direction front = axis == Direction.Axis.X ? Direction.NORTH : Direction.EAST;
            parts.with(new ConditionBuilder().term(HayTroughBlock.AXIS, axis), facing(model("hay_trough"), front));
            for (int hay = 1; hay <= HayTroughBlock.CAPACITY; hay++) {
                parts.with(new ConditionBuilder().term(HayTroughBlock.AXIS, axis).term(HayTroughBlock.HAY, hay),
                        facing(model("hay_trough_hay_" + HayTroughBlock.fillStage(hay)), front));
            }
        }
        blocks.blockStateOutput.accept(parts);
        blocks.registerSimpleItemModel(trough, TerraCore.id("block/hay_trough"));
    }

    /** A trempe desce até o chão ao redor da fogueira. */
    private static void createIronPot(BlockModelGenerators blocks, Block pot) {
        blocks.blockStateOutput.accept(MultiPartGenerator.multiPart(pot).with(model("iron_pot"))
                .with(new ConditionBuilder().term(IronPotBlock.TRIVET, true), model("iron_pot_trivet")));
        blocks.registerSimpleItemModel(pot, TerraCore.id("block/iron_pot"));
    }

    private static void createSleepingBag(BlockModelGenerators blocks, Block bag) {
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(bag, model("sleeping_bag")).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
        blocks.registerSimpleFlatItemModel(bag.asItem());
    }

    private static void createHeatPipe(BlockModelGenerators blocks, Block pipe) {
        MultiPartGenerator parts = MultiPartGenerator.multiPart(pipe).with(model("heat_pipe_core"));
        for (Direction direction : Direction.values()) {
            parts.with(new ConditionBuilder().term(HeatPipeBlock.PROPERTY_BY_DIRECTION.get(direction), true), facing(model("heat_pipe_arm"), direction));
        }
        blocks.blockStateOutput.accept(parts);
        blocks.registerSimpleItemModel(pipe, TerraCore.id("block/heat_pipe_inventory"));
    }

    private static void createRadiator(BlockModelGenerators blocks, Block radiator) {
        var cold = BlockModelGenerators.plainVariant(TexturedModel.CUBE_BOTTOM_TOP.create(radiator, blocks.modelOutput));
        var hot = BlockModelGenerators.plainVariant(TexturedModel.CUBE_BOTTOM_TOP.get(radiator)
                .updateTextures(textures -> textures.put(TextureSlot.SIDE, TextureMapping.getBlockTexture(radiator, "_side_on")))
                .createWithSuffix(radiator, "_on", blocks.modelOutput));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(radiator)
                .with(BlockModelGenerators.createBooleanModelDispatch(RadiatorBlock.LIT, hot, cold)));
    }

    /** Cada célula mostra só os panos que dão para fora, como na forma de colisão. */
    private static void createTent(BlockModelGenerators blocks, Block tent) {
        var wall = model("portable_tent_wall");
        MultiPartGenerator parts = MultiPartGenerator.multiPart(tent).with(new ConditionBuilder().term(TentBlock.LAYER, 1), model("portable_tent_roof"));
        for (Direction front : Direction.Plane.HORIZONTAL) {
            parts.with(new ConditionBuilder().term(TentBlock.FACING, front).term(TentBlock.DEPTH, 0).term(TentBlock.SIDE, 0, 2), facing(wall, front));
            parts.with(new ConditionBuilder().term(TentBlock.FACING, front).term(TentBlock.DEPTH, 0).term(TentBlock.SIDE, 1).term(TentBlock.OPEN, false),
                    facing(model("portable_tent_door"), front));
            parts.with(new ConditionBuilder().term(TentBlock.FACING, front).term(TentBlock.DEPTH, 0).term(TentBlock.SIDE, 1).term(TentBlock.OPEN, true),
                    facing(model("portable_tent_door_open"), front));
            parts.with(new ConditionBuilder().term(TentBlock.FACING, front).term(TentBlock.DEPTH, 2), facing(wall, front.getOpposite()));
            parts.with(new ConditionBuilder().term(TentBlock.FACING, front).term(TentBlock.SIDE, 0), facing(wall, front.getCounterClockWise()));
            parts.with(new ConditionBuilder().term(TentBlock.FACING, front).term(TentBlock.SIDE, 2), facing(wall, front.getClockWise()));
        }
        blocks.blockStateOutput.accept(parts);
        blocks.registerSimpleFlatItemModel(tent.asItem());
    }

    /** Com gelo, a tampa mostra o frio. */
    private static void createIcebox(BlockModelGenerators blocks, Block icebox) {
        var warm = BlockModelGenerators.plainVariant(TexturedModel.CUBE_BOTTOM_TOP.create(icebox, blocks.modelOutput));
        var cold = BlockModelGenerators.plainVariant(TexturedModel.CUBE_BOTTOM_TOP.get(icebox)
                .updateTextures(textures -> textures.put(TextureSlot.TOP, TextureMapping.getBlockTexture(icebox, "_top_cold")))
                .createWithSuffix(icebox, "_cold", blocks.modelOutput));
        var cryogenic = BlockModelGenerators.plainVariant(TexturedModel.CUBE_BOTTOM_TOP.get(icebox)
                .updateTextures(textures -> textures.put(TextureSlot.TOP, TextureMapping.getBlockTexture(icebox, "_top_cold"))
                        .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(icebox, "_side_cryogenic")))
                .createWithSuffix(icebox, "_cryogenic", blocks.modelOutput));
        blocks.blockStateOutput.accept(MultiVariantGenerator.dispatch(icebox)
                .with(PropertyDispatch.initial(IceboxBlock.CRYOGENIC, IceboxBlock.COLD).generate((core, ice) -> core ? cryogenic : ice ? cold : warm)));
    }

    private static void flat(ItemModelGenerators items, DeferredItem<? extends Item> item) {
        items.generateFlatItem(item.get(), ModelTemplates.FLAT_ITEM);
    }
}
