package com.terraviva.gametest;

import com.terraviva.climate.Climate;
import com.terraviva.config.ServerConfig;
import com.terraviva.core.HeatZones;
import com.terraviva.disaster.DisasterType;
import com.terraviva.disaster.Disasters;
import com.terraviva.engineering.BoilerBlock;
import com.terraviva.engineering.BoilerBlockEntity;
import com.terraviva.engineering.BrickOvenBlock;
import com.terraviva.engineering.BrickOvenBlockEntity;
import com.terraviva.engineering.EngineeringContent;
import com.terraviva.engineering.RadiatorBlock;
import com.terraviva.engineering.RadiatorBlockEntity;
import com.terraviva.engineering.ReinforcedCampfireBlock;
import com.terraviva.engineering.WaterWheelBlock;
import com.terraviva.health.VitalsPayload;
import com.terraviva.season.SeasonPhase;
import com.terraviva.season.Seasons;
import com.terraviva.shelter.Shelters;
import com.terraviva.shelter.ThermalBlock;
import com.terraviva.thermal.BodyTemperature;
import com.terraviva.thermal.ClimateSuit;
import com.terraviva.thermal.ClothingContent;
import com.terraviva.thermal.ThermalStage;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/**
 * Máquinas térmicas no servidor em execução. O calor delas passa da área do teste, então cada teste com radiador ou
 * fogueira roda no próprio lote, e a área é limpa ao final.
 */
@ForEachTest(idPrefix = "engineering_", groups = "engineering")
public final class EngineeringGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos BOILER = new BlockPos(1, 2, 1);
    private static final BlockPos FIRST_PIPE = new BlockPos(2, 2, 1);
    private static final BlockPos SECOND_PIPE = new BlockPos(3, 2, 1);
    private static final BlockPos RADIATOR = new BlockPos(4, 2, 1);
    private static final BlockPos WHEEL = new BlockPos(4, 1, 4);
    private static final long NIGHT = 18000;
    private static final int MANY = 400;

    private EngineeringGameTests() {
    }

    private static void clearAtEnd(ExtendedGameTestHelper helper) {
        helper.addEndListener(success -> BlockPos.betweenClosed(0, 1, 0, 8, 4, 8).forEach(pos -> helper.setBlock(pos, Blocks.AIR)));
    }

    private static void use(ExtendedGameTestHelper helper, GameTestPlayer player, BlockPos pos, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        helper.useBlock(pos, player);
    }

    private static BoilerBlockEntity boiler(ExtendedGameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, BoilerBlockEntity.class);
    }

    private static RadiatorBlockEntity radiator(ExtendedGameTestHelper helper, BlockPos pos) {
        return helper.getBlockEntity(pos, RadiatorBlockEntity.class);
    }

    /** Caldeira abastecida à mão, como faria um jogador. */
    private static void placeFueledBoiler(ExtendedGameTestHelper helper, GameTestPlayer player, BlockPos pos) {
        helper.setBlock(pos, EngineeringContent.STEAM_BOILER.get());
        use(helper, player, pos, new ItemStack(Items.WATER_BUCKET));
        helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "o balde não esvaziou na caldeira: " + player.getMainHandItem());
        use(helper, player, pos, new ItemStack(Items.COAL, 16));
        helper.assertTrue(player.getMainHandItem().isEmpty(), "a caldeira não aceitou o carvão: " + player.getMainHandItem());
        helper.assertValueEqual(boiler(helper, pos).waterAmount(), 1000, "água");
    }

    private static void assertHeating(ExtendedGameTestHelper helper, BlockPos radiator, boolean heating) {
        helper.assertValueEqual(helper.getBlockState(radiator).getValue(RadiatorBlock.LIT), heating, "radiador aquecendo");
    }

    private static boolean isWarm(ExtendedGameTestHelper helper, BlockPos pos) {
        return HeatZones.preventsFreezing(helper.getLevel(), helper.absolutePos(pos));
    }

    @GameTest(skyAccess = true, timeoutTicks = 2400, batch = "engineering_thaw")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Caldeira, tubos e radiador degelam o lago e a neve no inverno; cortar um tubo devolve o frio e refazê-lo devolve o calor")
    static void networkThawsArea(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.restoreWorldAtEnd(helper);
            clearAtEnd(helper);
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            Seasons.setPhase(DisasterGameTests.server(helper), SeasonPhase.MID_WINTER);
            ServerLevel level = helper.getLevel();
            DisasterGameTests.floor(helper, Blocks.STONE);
            BlockPos.betweenClosed(0, 1, 0, 8, 1, 8).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
            List<BlockPos> pond = BlockPos.betweenClosedStream(4, 1, 5, 6, 1, 7).map(BlockPos::immutable).toList();
            pond.forEach(pos -> helper.setBlock(pos, Blocks.ICE));
            BlockPos edge = new BlockPos(4, 1, 6);
            BlockPos snow = new BlockPos(1, 2, 6);
            helper.setBlock(snow, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
            helper.setBlock(FIRST_PIPE, EngineeringContent.HEAT_PIPE.get());
            helper.setBlock(SECOND_PIPE, EngineeringContent.HEAT_PIPE.get());
            helper.setBlock(RADIATOR, EngineeringContent.RADIATOR.get());
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(1, 2, 3));
            helper.startSequence()
                    .thenIdle(60)
                    .thenExecute(() -> {
                        assertHeating(helper, RADIATOR, false);
                        pond.forEach(pos -> helper.assertBlockPresent(Blocks.ICE, pos));
                        placeFueledBoiler(helper, player, BOILER);
                    })
                    .thenWaitUntil(() -> {
                        assertHeating(helper, RADIATOR, true);
                        pond.forEach(pos -> helper.assertBlockPresent(Blocks.WATER, pos));
                        helper.assertBlockPresent(Blocks.AIR, snow);
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(helper.getBlockState(BOILER).getValue(BoilerBlock.LIT), "a caldeira não está acesa");
                        double air = Climate.airTemperature(level, helper.absolutePos(edge.above()));
                        double local = Climate.localTemperature(level, helper.absolutePos(edge.above()));
                        helper.assertTrue(air < 0 && local > 10, "ar " + air + " °C, com o radiador " + local + " °C");
                        // As duas formas de congelar: a do mod, por estação, e a do jogo, nos biomas frios.
                        TestBiomes.set(helper, Biomes.PLAINS);
                        SurfaceGameTests.visit(helper, edge, SeasonPhase.MID_WINTER, true, MANY);
                        TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
                        SurfaceGameTests.visit(helper, snow, SeasonPhase.MID_WINTER, true, MANY);
                        precipitate(helper, edge);
                        helper.assertBlockPresent(Blocks.WATER, edge);
                        helper.assertBlockPresent(Blocks.AIR, snow);
                        helper.setBlock(FIRST_PIPE, Blocks.AIR);
                    })
                    .thenIdle(60)
                    .thenExecute(() -> {
                        assertHeating(helper, RADIATOR, false);
                        helper.assertFalse(isWarm(helper, edge), "a zona sobreviveu ao corte do tubo");
                        precipitate(helper, edge);
                        helper.assertBlockPresent(Blocks.ICE, edge);
                        helper.setBlock(FIRST_PIPE, EngineeringContent.HEAT_PIPE.get());
                    })
                    .thenWaitUntil(() -> helper.assertBlockPresent(Blocks.WATER, edge))
                    .thenSucceed();
        });
    }

    /** O congelamento do próprio jogo, na coluna. */
    private static void precipitate(ExtendedGameTestHelper helper, BlockPos pos) {
        for (int i = 0; i < 20; i++) {
            helper.getLevel().tickPrecipitation(helper.absolutePos(pos));
        }
    }

    @GameTest(skyAccess = true, timeoutTicks = 12000, batch = "engineering_blizzard")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Em uma nevasca abaixo de -30 °C o jogador fica confortável dentro da bolha, congela fora dela, e a neve não se acumula no calor")
    static void bubbleInABlizzard(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.restoreWorldAtEnd(helper);
            clearAtEnd(helper);
            DisasterGameTests.setUntilEnd(helper, ServerConfig.INSTANCE.climate.ambientTemperatureOffset, 0.0);
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            Seasons.setPhase(DisasterGameTests.server(helper), SeasonPhase.MID_WINTER);
            ServerLevel level = helper.getLevel();
            DisasterGameTests.floor(helper, Blocks.STONE);
            BlockPos radiator = new BlockPos(1, 1, 1);
            BlockPos inside = new BlockPos(3, 1, 1);
            BlockPos outside = new BlockPos(7, 1, 7);
            BlockPos warmGround = new BlockPos(2, 1, 3);
            BlockPos coldGround = new BlockPos(4, 1, 7);
            GameTestPlayer warm = TestPlayers.survivalAt(helper, inside);
            GameTestPlayer cold = TestPlayers.survivalAt(helper, outside);
            helper.setBlock(radiator, EngineeringContent.RADIATOR.get());
            placeFueledBoiler(helper, warm, new BlockPos(0, 1, 1));
            for (int i = 0; i < 3; i++) {
                radiator(helper, radiator).cycleRadius();
            }
            helper.assertValueEqual(radiator(helper, radiator).radius(), 4, "raio mínimo");
            Disasters.trigger(DisasterGameTests.server(helper), DisasterType.BLIZZARD);
            helper.startSequence()
                    .thenIdle(DisasterGameTests.FULL_STRENGTH)
                    .thenExecute(() -> {
                        double air = Climate.airTemperature(level, helper.absolutePos(outside));
                        // Completa só o que falta para os 30 graus negativos.
                        ServerConfig.INSTANCE.climate.ambientTemperatureOffset.set(Math.min(0, -31 - air));
                    })
                    .thenIdle(600)
                    .thenExecute(() -> {
                        double air = Climate.airTemperature(level, helper.absolutePos(inside));
                        helper.assertTrue(air <= -30, "o ar está a " + air + " °C");
                        int bubble = lastAmbient(warm);
                        int open = lastAmbient(cold);
                        helper.assertTrue(bubble >= 10, "ambiente dentro da bolha: " + bubble + " °C");
                        helper.assertTrue(open <= -30, "ambiente fora da bolha: " + open + " °C");
                        helper.assertValueEqual(BodyTemperature.of(warm).stage(), ThermalStage.COMFORTABLE, "corpo dentro da bolha");
                        helper.assertTrue(BodyTemperature.of(cold).stage() != ThermalStage.COMFORTABLE, "corpo fora da bolha: " + BodyTemperature.of(cold));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(DisasterGameTests.layers(helper, coldGround) >= 2, "a neve não se acumulou fora"))
                    .thenExecute(() -> helper.assertValueEqual(DisasterGameTests.layers(helper, warmGround), 0, "neve dentro da bolha"))
                    .thenSucceed();
        });
    }

    /** Só há pacote novo quando algo muda, então o último vale até agora. */
    private static int lastAmbient(GameTestPlayer player) {
        return player.getOutboundPayloads(VitalsPayload.class).reduce((first, last) -> last).map(VitalsPayload::ambient).orElse(Integer.MIN_VALUE);
    }

    @GameTest(skyAccess = true, timeoutTicks = 1200, batch = "engineering_frost")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A geada mata o trigo exposto fora da bolha do radiador e poupa o de dentro")
    static void radiatorProtectsCrops(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.restoreWorldAtEnd(helper);
            clearAtEnd(helper);
            TestBiomes.set(helper, Biomes.PLAINS);
            Seasons.setPhase(DisasterGameTests.server(helper), SeasonPhase.MID_WINTER);
            DisasterGameTests.setClock(DisasterGameTests.server(helper), NIGHT);
            DisasterGameTests.floor(helper, Blocks.STONE);
            BlockPos radiator = new BlockPos(1, 1, 1);
            BlockPos protectedSoil = new BlockPos(3, 0, 2);
            BlockPos exposedSoil = new BlockPos(7, 0, 7);
            helper.setBlock(radiator, EngineeringContent.RADIATOR.get());
            for (int i = 0; i < 3; i++) {
                radiator(helper, radiator).cycleRadius();
            }
            placeFueledBoiler(helper, TestPlayers.survivalAt(helper, new BlockPos(1, 1, 4)), new BlockPos(0, 1, 1));
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        assertHeating(helper, radiator, true);
                        helper.assertTrue(helper.getLevel().canSeeSky(helper.absolutePos(protectedSoil.above())), "sem céu sobre a planta de dentro");
                        helper.assertTrue(helper.getLevel().canSeeSky(helper.absolutePos(exposedSoil.above())), "sem céu sobre a planta de fora");
                    })
                    .thenExecute(() -> {
                        helper.assertFalse(survivesFrost(helper, exposedSoil), "o trigo exposto sobreviveu à geada");
                        helper.assertTrue(survivesFrost(helper, protectedSoil), "a geada matou o trigo dentro da bolha");
                    })
                    .thenSucceed();
        });
    }

    private static boolean survivesFrost(ExtendedGameTestHelper helper, BlockPos soil) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(soil);
        helper.setBlock(soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
        helper.setBlock(soil.above(), Blocks.WHEAT);
        for (int i = 0; i < 1000 && level.getBlockState(pos.above()).is(Blocks.WHEAT); i++) {
            level.getBlockState(pos).randomTick(level, pos, level.getRandom());
        }
        return level.getBlockState(pos.above()).is(Blocks.WHEAT);
    }

    /** Calha coberta com uma fonte de água que corre até a roda. A lanterna impede a fonte de congelar no meio do teste. */
    private static void buildMill(ExtendedGameTestHelper helper) {
        DisasterGameTests.floor(helper, Blocks.STONE);
        BlockPos source = WHEEL.north(2);
        BlockPos.betweenClosed(source.offset(-1, 0, -1), source.offset(1, 0, 1)).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        helper.setBlock(source.below(), Blocks.SEA_LANTERN);
        helper.setBlock(source, Blocks.WATER);
        helper.setBlock(source.south(), Blocks.AIR);
        helper.setBlock(WHEEL, EngineeringContent.WATER_WHEEL.get());
    }

    private static void assertWheel(ExtendedGameTestHelper helper, int flow, boolean frozen, int signal) {
        var state = helper.getBlockState(WHEEL);
        helper.assertValueEqual(state.getValue(WaterWheelBlock.FLOW), flow, "correnteza");
        helper.assertValueEqual(state.getValue(WaterWheelBlock.FROZEN), frozen, "roda congelada");
        helper.assertValueEqual(helper.getLevel().getSignal(helper.absolutePos(WHEEL), Direction.EAST), signal, "sinal de redstone");
        helper.assertValueEqual(DisasterGameTests.comparator(helper, WHEEL), signal, "comparador");
    }

    @GameTest(skyAccess = true, timeoutTicks = 1200, batch = "engineering_wheel")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A roda d'água gira no verão, congela e para no inverno, volta a girar com um radiador ao lado e respeita a config")
    static void wheelFreezesAndThaws(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.restoreWorldAtEnd(helper);
            clearAtEnd(helper);
            var freezes = ServerConfig.INSTANCE.engineering.waterWheelFreezes;
            DisasterGameTests.setUntilEnd(helper, freezes, true);
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            var server = DisasterGameTests.server(helper);
            Seasons.setPhase(server, SeasonPhase.MID_SUMMER);
            BlockPos radiator = new BlockPos(6, 1, 6);
            BlockPos boiler = new BlockPos(7, 1, 6);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(2, 1, 7));
            TestBiomes.set(helper, Biomes.PLAINS);
            buildMill(helper);
            helper.startSequence()
                    .thenWaitUntil(() -> assertWheel(helper, 1, false, 5))
                    .thenExecute(() -> {
                        TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
                        Seasons.setPhase(server, SeasonPhase.MID_WINTER);
                    })
                    .thenWaitUntil(() -> assertWheel(helper, 1, true, 0))
                    .thenExecute(() -> {
                        helper.setBlock(radiator, EngineeringContent.RADIATOR.get());
                        placeFueledBoiler(helper, player, boiler);
                    })
                    .thenWaitUntil(() -> assertWheel(helper, 1, false, 5))
                    .thenExecute(() -> helper.setBlock(boiler, Blocks.AIR))
                    .thenWaitUntil(() -> assertWheel(helper, 1, true, 0))
                    .thenExecute(() -> freezes.set(false))
                    .thenWaitUntil(() -> assertWheel(helper, 1, false, 5))
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 400, batch = "engineering_pump")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A roda d'água enche a caldeira encostada nela")
    static void wheelFeedsBoiler(DynamicTest test) {
        test.onGameTest(helper -> {
            clearAtEnd(helper);
            buildMill(helper);
            BlockPos boiler = WHEEL.south();
            helper.setBlock(boiler, EngineeringContent.STEAM_BOILER.get());
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(boiler(helper, boiler).waterAmount() >= 150, "água: " + boiler(helper, boiler).waterAmount()))
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 1200, batch = "engineering_boiler")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A caldeira só queima com água e combustível, recebe carvão de funis, carrega o traje, devolve o carvão ao quebrar e o redstone fecha o radiador")
    static void boilerOperation(DynamicTest test) {
        test.onGameTest(helper -> {
            clearAtEnd(helper);
            DisasterGameTests.floor(helper, Blocks.STONE);
            BlockPos hopper = BOILER.above();
            helper.setBlock(BOILER, EngineeringContent.STEAM_BOILER.get());
            helper.setBlock(FIRST_PIPE, EngineeringContent.RADIATOR.get());
            helper.setBlock(hopper, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
            Container feed = helper.getBlockEntity(hopper, HopperBlockEntity.class);
            feed.setItem(0, new ItemStack(Items.COAL, 5));
            feed.setItem(1, new ItemStack(Items.STICK, 5));
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 4));
            helper.startSequence()
                    .thenIdle(100)
                    .thenExecute(() -> {
                        helper.assertTrue(feed.getItem(0).isEmpty(), "o funil não entregou o carvão");
                        helper.assertValueEqual(feed.getItem(1).getCount(), 5, "gravetos no funil");
                        helper.assertFalse(helper.getBlockState(BOILER).getValue(BoilerBlock.LIT), "queimou sem água");
                        helper.assertTrue(boiler(helper, BOILER).pressure() == 0, "pressão sem água");
                        use(helper, player, BOILER, new ItemStack(Items.WATER_BUCKET));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(boiler(helper, BOILER).pressure() > 0.1, "a pressão não subiu"))
                    .thenExecute(() -> {
                        helper.assertTrue(helper.getBlockState(BOILER).getValue(BoilerBlock.LIT), "a caldeira não acendeu");
                        helper.assertTrue(boiler(helper, BOILER).waterAmount() < 1000, "não gastou água");
                        helper.assertTrue(DisasterGameTests.comparator(helper, BOILER) >= 2, "comparador");
                        assertHeating(helper, FIRST_PIPE, true);
                        ItemStack suit = new ItemStack(ClothingContent.CLIMATE_CHESTPLATE.get());
                        use(helper, player, BOILER, suit);
                        helper.assertTrue(ClimateSuit.charge(suit) >= 1200, "carga: " + ClimateSuit.charge(suit));
                        helper.assertTrue(boiler(helper, BOILER).pressure() < 0.01, "o traje não gastou a pressão");
                        helper.setBlock(FIRST_PIPE.above(), Blocks.REDSTONE_BLOCK);
                    })
                    .thenWaitUntil(() -> assertHeating(helper, FIRST_PIPE, false))
                    .thenExecute(() -> helper.setBlock(FIRST_PIPE.above(), Blocks.AIR))
                    .thenWaitUntil(() -> assertHeating(helper, FIRST_PIPE, true))
                    .thenExecute(() -> {
                        helper.getLevel().destroyBlock(helper.absolutePos(BOILER), true);
                        helper.assertItemEntityPresent(Items.COAL, BOILER, 3);
                        helper.assertItemEntityPresent(EngineeringContent.STEAM_BOILER.asItem(), BOILER, 3);
                    })
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 1200, batch = "engineering_campfire")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A fogueira reforçada aquece mais longe que a comum, dura oito vezes o tempo da fornalha e se apaga sem lenha")
    static void reinforcedCampfire(DynamicTest test) {
        test.onGameTest(helper -> {
            clearAtEnd(helper);
            DisasterGameTests.setUntilEnd(helper, ServerConfig.INSTANCE.engineering.fuelConsumptionMultiplier, 1.0);
            DisasterGameTests.floor(helper, Blocks.STONE);
            ServerLevel level = helper.getLevel();
            BlockPos fire = new BlockPos(1, 1, 4);
            BlockPos near = helper.absolutePos(fire.east(2));
            BlockPos far = helper.absolutePos(fire.east(7));
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 1));
            helper.setBlock(fire, Blocks.CAMPFIRE);
            double commonNear = Shelters.radiantHeat(level, near);
            helper.assertTrue(Shelters.radiantHeat(level, far) == 0, "a fogueira comum aqueceu a 7 blocos");
            helper.setBlock(fire, EngineeringContent.REINFORCED_CAMPFIRE.get());
            helper.assertTrue(Shelters.radiantHeat(level, near) == 0, "a fogueira apagada aqueceu");
            use(helper, player, fire, new ItemStack(Items.OAK_LOG, 2));
            helper.assertValueEqual(player.getMainHandItem().getCount(), 1, "toras depois de abastecer");
            helper.assertTrue(helper.getBlockState(fire).getValue(ReinforcedCampfireBlock.LIT), "a tora não acendeu a fogueira");
            helper.assertValueEqual(ReinforcedCampfireBlock.fuelTicks(level, helper.absolutePos(fire)), 2400.0, "ticks de fogo de uma tora");
            helper.assertTrue(Shelters.radiantHeat(level, near) > commonNear, "não aqueceu mais que a comum");
            helper.assertTrue(Shelters.radiantHeat(level, far) > 0, "não aqueceu a 7 blocos");
            ServerConfig.INSTANCE.engineering.fuelConsumptionMultiplier.set(10.0);
            helper.startSequence()
                    .thenIdle(200)
                    .thenExecute(() -> helper.assertTrue(helper.getBlockState(fire).getValue(ReinforcedCampfireBlock.LIT), "apagou cedo demais"))
                    .thenIdle(60)
                    .thenExecute(() -> {
                        helper.assertFalse(helper.getBlockState(fire).getValue(ReinforcedCampfireBlock.LIT), "queimou sem lenha");
                        helper.assertTrue(Shelters.radiantHeat(level, near) == 0, "calor depois de apagada");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 1200, batch = "engineering_oven")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Depois que o fogo apaga, o forno de tijolo ainda aquece e assa por horas, e só então esfria")
    static void brickOvenHoldsHeat(DynamicTest test) {
        test.onGameTest(helper -> {
            clearAtEnd(helper);
            DisasterGameTests.floor(helper, Blocks.STONE);
            BlockPos pos = new BlockPos(4, 1, 4);
            BlockPos beside = helper.absolutePos(pos.east(2));
            ServerLevel level = helper.getLevel();
            helper.setBlock(pos, EngineeringContent.BRICK_OVEN.get());
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(1, 1, 1));
            BrickOvenBlockEntity oven = helper.getBlockEntity(pos, BrickOvenBlockEntity.class);
            helper.assertTrue(Shelters.radiantHeat(level, beside) == 0, "o forno frio aqueceu");
            use(helper, player, pos, new ItemStack(Items.COAL));
            helper.assertTrue(helper.getBlockState(pos).getValue(BrickOvenBlock.LIT), "o carvão não acendeu o forno");
            oven.advance(1600);
            helper.startSequence()
                    .thenIdle(20)
                    .thenExecute(() -> {
                        helper.assertFalse(helper.getBlockState(pos).getValue(BrickOvenBlock.LIT), "o fogo não apagou");
                        helper.assertTrue(oven.heat() > 0.95, "calor logo depois do fogo: " + oven.heat());
                        oven.advance(2000);
                        use(helper, player, pos, new ItemStack(Items.BEEF));
                        helper.assertTrue(player.getMainHandItem().isEmpty(), "o forno não aceitou a carne");
                    })
                    .thenWaitUntil(() -> helper.assertItemEntityPresent(Items.COOKED_BEEF, pos.above(), 3))
                    .thenExecute(() -> {
                        helper.assertTrue(Shelters.radiantHeat(level, beside) > 0, "o forno quente e apagado não aqueceu");
                        helper.assertTrue(ThermalBlock.of(helper.getBlockState(pos)).smoke() == 0, "o forno apagado soltou fumaça");
                        oven.advance(10000);
                    })
                    .thenIdle(20)
                    .thenExecute(() -> {
                        helper.assertValueEqual(helper.getBlockState(pos).getValue(BrickOvenBlock.WARMTH), 0, "calor depois de dez horas");
                        helper.assertTrue(Shelters.radiantHeat(level, beside) == 0, "o forno frio aqueceu");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 1200, batch = "engineering_toggle")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Com o módulo desligado as máquinas param, e religá-lo as traz de volta; uma rede acima do limite não aquece")
    static void moduleToggle(DynamicTest test) {
        test.onGameTest(helper -> {
            clearAtEnd(helper);
            var config = ServerConfig.INSTANCE.engineering;
            DisasterGameTests.setUntilEnd(helper, config.enabled, true);
            DisasterGameTests.setUntilEnd(helper, config.maxNetworkSize, 1024);
            buildMill(helper);
            BlockPos start = new BlockPos(0, 1, 7);
            BlockPos end = new BlockPos(8, 1, 7);
            BlockPos.betweenClosed(start, end).forEach(pos -> helper.setBlock(pos, EngineeringContent.HEAT_PIPE.get()));
            BlockPos.betweenClosed(0, 2, 7, 8, 2, 7).forEach(pos -> helper.setBlock(pos, EngineeringContent.HEAT_PIPE.get()));
            helper.setBlock(end, EngineeringContent.RADIATOR.get());
            placeFueledBoiler(helper, TestPlayers.survivalAt(helper, new BlockPos(1, 1, 1)), start);
            helper.startSequence()
                    .thenWaitUntil(() -> {
                        assertHeating(helper, end, true);
                        assertWheel(helper, 1, false, 5);
                    })
                    .thenExecute(() -> config.enabled.set(false))
                    .thenWaitUntil(() -> {
                        assertHeating(helper, end, false);
                        assertWheel(helper, 0, false, 0);
                        helper.assertFalse(helper.getBlockState(start).getValue(BoilerBlock.LIT), "a caldeira queimou com o módulo desligado");
                        helper.assertFalse(isWarm(helper, end.above()), "a zona sobreviveu ao desligamento");
                    })
                    .thenExecute(() -> config.enabled.set(true))
                    .thenWaitUntil(() -> assertHeating(helper, end, true))
                    .thenExecute(() -> {
                        config.maxNetworkSize.set(16);
                        // Trocar um tubo refaz a rede na hora, sem esperar a revisão periódica.
                        helper.setBlock(start.east(), Blocks.AIR);
                        helper.setBlock(start.east(), EngineeringContent.HEAT_PIPE.get());
                    })
                    .thenWaitUntil(() -> assertHeating(helper, end, false))
                    .thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Cada máquina solta a si mesma ao ser quebrada")
    static void machinesDropThemselves(DynamicTest test) {
        test.onGameTest(helper -> {
            BlockPos pos = new BlockPos(4, 1, 4);
            for (var machine : EngineeringContent.blocks()) {
                Block block = machine.get();
                helper.setBlock(pos, block);
                List<ItemStack> drops = Block.getDrops(helper.getBlockState(pos), helper.getLevel(), helper.absolutePos(pos), helper.getLevel().getBlockEntity(helper.absolutePos(pos)),
                        null, new ItemStack(Items.DIAMOND_PICKAXE));
                Item item = block.asItem();
                helper.assertTrue(drops.size() == 1 && drops.getFirst().is(item), machine.getId() + " soltou " + drops);
                helper.setBlock(pos, Blocks.AIR);
            }
            helper.getEntities(EntityTypes.ITEM, pos, 4).forEach(Entity::discard);
            helper.succeed();
        });
    }
}
