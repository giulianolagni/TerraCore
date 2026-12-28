package com.terraviva.gametest;

import com.terraviva.agriculture.AgricultureModule;
import com.terraviva.agriculture.CropGrowth;
import com.terraviva.agriculture.FarmingMath;
import com.terraviva.agriculture.Greenhouses;
import com.terraviva.agriculture.Soils;
import com.terraviva.climate.Climate;
import com.terraviva.config.ServerConfig;
import com.terraviva.food.FoodContent;
import com.terraviva.health.VitalsPayload;
import com.terraviva.season.SeasonDate;
import com.terraviva.season.SeasonPhase;
import com.terraviva.season.Seasons;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.PitcherCropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/**
 * Plantações, estufa, geada e solo com blocos de verdade. Em vez de esperar os ticks aleatórios, os testes os disparam
 * milhares de vezes. Quase todos mudam a estação ou a config, e por isso rodam em lotes próprios.
 */
@ForEachTest(idPrefix = "agriculture_", groups = "agriculture")
public final class AgricultureGameTests {
    private static final String SIZE = "9x6x9";
    private static final BlockPos SOIL = new BlockPos(4, 1, 4);
    private static final BlockPos PLANT = SOIL.above();
    private static final int NIGHT = 18000;
    private static final int TRIES = 6000;

    private AgricultureGameTests() {
    }

    /** Guarda a data, o relógio e a config, e os devolve no fim do teste. */
    private static void restoreAtEnd(ExtendedGameTestHelper helper, ModConfigSpec.ConfigValue<?>... values) {
        MinecraftServer server = helper.getLevel().getServer();
        SeasonDate date = Seasons.date(server);
        var clock = server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
        long time = helper.getLevel().getOverworldClockTime();
        List<Runnable> restore = List.of(values).stream().map(AgricultureGameTests::restorer).toList();
        helper.addEndListener(success -> {
            restore.forEach(Runnable::run);
            server.clockManager().setTotalTicks(clock, time);
            Seasons.setDayOfYear(server, date.dayOfYear());
        });
    }

    private static <T> Runnable restorer(ModConfigSpec.ConfigValue<T> value) {
        T original = value.get();
        return () -> value.set(original);
    }

    private static void setPhase(ExtendedGameTestHelper helper, SeasonPhase phase) {
        Seasons.setPhase(helper.getLevel().getServer(), phase);
    }

    private static void setNight(ExtendedGameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        server.clockManager().setTotalTicks(server.registryAccess().getOrThrow(WorldClocks.OVERWORLD), NIGHT);
    }

    /** Horta de 5x5 irrigada, com a planta no centro. */
    private static void buildField(ExtendedGameTestHelper helper) {
        BlockPos.betweenClosed(0, 0, 0, 8, 0, 8).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
        BlockPos.betweenClosed(1, 1, 1, 7, 1, 7).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
        BlockPos.betweenClosed(3, 1, 3, 5, 1, 5).forEach(pos -> helper.setBlock(pos, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7)));
        helper.setBlock(new BlockPos(2, 1, 4), Blocks.WATER);
    }

    /** A luz é calculada em outra thread. Espera a planta ficar sob o sol, depois de montar o cenário. */
    private static void assertSunlit(ExtendedGameTestHelper helper) {
        helper.assertTrue(helper.getLevel().canSeeSky(helper.absolutePos(PLANT)), "a luz do sol não chegou à planta");
    }

    /** Espera a sombra de um telhado recém-posto. */
    private static void assertShaded(ExtendedGameTestHelper helper) {
        helper.assertFalse(helper.getLevel().canSeeSky(helper.absolutePos(PLANT)), "o telhado não fez sombra");
    }

    private static void tick(ExtendedGameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        BlockPos absolute = helper.absolutePos(pos);
        level.getBlockState(absolute).randomTick(level, absolute, level.getRandom());
    }

    /** Estágios que a planta ganha em muitas tentativas, sempre recomeçando do início. */
    private static int growth(ExtendedGameTestHelper helper, CropBlock crop) {
        int grown = 0;
        for (int i = 0; i < TRIES; i++) {
            helper.setBlock(PLANT, crop.defaultBlockState());
            tick(helper, PLANT);
            grown += crop.getAge(helper.getBlockState(PLANT));
        }
        return grown;
    }

    private static int growth(ExtendedGameTestHelper helper) {
        return growth(helper, (CropBlock) Blocks.WHEAT);
    }

    private static void assertRatio(ExtendedGameTestHelper helper, double value, double base, double expected, String what) {
        double ratio = value / base;
        helper.assertTrue(Math.abs(ratio - expected) < 0.15 * Math.max(1, expected), what + ": esperado " + expected + ", obtido " + ratio);
    }

    private static BlockState mature(Block crop) {
        return ((CropBlock) crop).getStateForAge(((CropBlock) crop).getMaxAge());
    }

    private static float fertility(ExtendedGameTestHelper helper) {
        return Soils.fertility(helper.getLevel(), helper.absolutePos(SOIL));
    }

    /** Planta e colhe como um jogador, sem ferramenta. */
    private static void harvest(ExtendedGameTestHelper helper, Block crop) {
        helper.setBlock(PLANT, mature(crop));
        helper.getLevel().destroyBlock(helper.absolutePos(PLANT), true);
    }

    @GameTest(skyAccess = true, timeoutTicks = 400, batch = "agriculture_season")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O trigo cresce normalmente na primavera e a um quarto da velocidade no outono, quando a cenoura vai bem")
    static void growthFollowsTheSeason(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.agriculture;
            restoreAtEnd(helper, config.enabled, config.growthRateMultiplier, config.outOfSeasonGrowthMultiplier);
            TestBiomes.set(helper, Biomes.PLAINS);
            buildField(helper);
            helper.startSequence().thenWaitUntil(() -> assertSunlit(helper)).thenExecute(() -> {
                setPhase(helper, SeasonPhase.MID_SPRING);
                int spring = growth(helper);
                helper.assertTrue(spring > TRIES / 20, "o trigo quase não cresceu na primavera: " + spring);
                config.growthRateMultiplier.set(3.0);
                assertRatio(helper, growth(helper), spring, 3, "crescimento com o multiplicador em 3");
                config.growthRateMultiplier.set(1.0);

                setPhase(helper, SeasonPhase.MID_AUTUMN);
                assertRatio(helper, growth(helper), spring, 0.25, "trigo no outono");
                assertRatio(helper, growth(helper, (CropBlock) Blocks.CARROTS), spring, 1, "cenoura no outono");
                config.outOfSeasonGrowthMultiplier.set(0.0);
                helper.assertValueEqual(growth(helper), 0, "crescimento com o multiplicador fora de época em 0");
                config.enabled.set(false);
                assertRatio(helper, growth(helper), spring, 1, "trigo no outono com o módulo desligado");
            }).thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 400, batch = "agriculture_pitcher")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A planta-jarro, que não tem evento no NeoForge, também segue o calendário")
    static void pitcherCropFollowsTheSeason(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.agriculture;
            restoreAtEnd(helper, config.outOfSeasonGrowthMultiplier);
            config.outOfSeasonGrowthMultiplier.set(0.0);
            TestBiomes.set(helper, Biomes.PLAINS);
            buildField(helper);
            helper.startSequence().thenWaitUntil(() -> assertSunlit(helper)).thenExecute(() -> {
                setPhase(helper, SeasonPhase.MID_AUTUMN);
                helper.setBlock(PLANT, Blocks.PITCHER_CROP);
                for (int i = 0; i < 500; i++) {
                    tick(helper, PLANT);
                }
                helper.assertValueEqual(helper.getBlockState(PLANT).getValue(PitcherCropBlock.AGE), 0, "idade fora de época");
                setPhase(helper, SeasonPhase.MID_SPRING);
                for (int i = 0; i < 500; i++) {
                    tick(helper, PLANT);
                }
                helper.assertTrue(helper.getBlockState(PLANT).getValue(PitcherCropBlock.AGE) > 0, "não cresceu na época certa");
            }).thenSucceed();
        });
    }

    /** Estufa com interior de 5x2x5 sobre a horta. */
    private static void buildGreenhouse(ExtendedGameTestHelper helper, Block roof) {
        for (int y = 2; y <= 3; y++) {
            for (int i = 1; i <= 7; i++) {
                for (BlockPos pos : List.of(new BlockPos(i, y, 1), new BlockPos(i, y, 7), new BlockPos(1, y, i), new BlockPos(7, y, i))) {
                    helper.setBlock(pos, Blocks.OAK_PLANKS);
                }
            }
        }
        BlockPos.betweenClosed(1, 4, 1, 7, 4, 7).forEach(pos -> helper.setBlock(pos, roof));
    }

    private static boolean isGreenhouse(ExtendedGameTestHelper helper) {
        return Greenhouses.scan(helper.getLevel(), helper.absolutePos(PLANT));
    }

    @GameTest(skyAccess = true, timeoutTicks = 600, batch = "agriculture_greenhouse")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Só um cômodo fechado com teto de vidro é estufa; nele o trigo cresce no inverno e escapa da geada")
    static void greenhouse(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.agriculture;
            restoreAtEnd(helper, config.greenhousesEnabled);
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            setPhase(helper, SeasonPhase.MID_WINTER);
            buildField(helper);
            helper.assertFalse(isGreenhouse(helper), "o campo aberto contou como estufa");
            buildGreenhouse(helper, Blocks.GLASS);
            helper.startSequence()
                    .thenWaitUntil(() -> assertSunlit(helper))
                    .thenExecute(() -> {
                        helper.assertTrue(isGreenhouse(helper), "a estufa não foi reconhecida");
                        helper.setBlock(PLANT, Blocks.WHEAT);
                        helper.assertValueEqual(CropGrowth.factor(helper.getLevel(), helper.absolutePos(PLANT), helper.getBlockState(PLANT)), 1.0, "fator de crescimento");
                        helper.assertTrue(growth(helper) > TRIES / 20, "o trigo não cresceu na estufa");
                        helper.setBlock(PLANT, mature(Blocks.WHEAT));
                        for (int i = 0; i < 500; i++) {
                            tick(helper, SOIL);
                        }
                        helper.assertBlockPresent(Blocks.WHEAT, PLANT);

                        config.greenhousesEnabled.set(false);
                        helper.assertFalse(isGreenhouse(helper), "a opção desligada não teve efeito");
                        config.greenhousesEnabled.set(true);

                        BlockPos.betweenClosed(1, 2, 2, 1, 3, 6).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                        BlockPos.betweenClosed(7, 2, 2, 7, 3, 6).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                        helper.assertFalse(isGreenhouse(helper), "um telhado sem paredes contou como estufa");
                        buildGreenhouse(helper, Blocks.TINTED_GLASS);
                    })
                    .thenWaitUntil(() -> assertShaded(helper))
                    .thenExecute(() -> {
                        helper.assertFalse(isGreenhouse(helper), "vidro fumê contou como teto de estufa");
                        buildGreenhouse(helper, Blocks.OAK_PLANKS);
                        helper.setBlock(new BlockPos(4, 4, 4), Blocks.GLASS);
                    })
                    .thenWaitUntil(() -> assertSunlit(helper))
                    .thenExecute(() -> helper.assertFalse(isGreenhouse(helper), "uma claraboia só contou como estufa"))
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 400, batch = "agriculture_greenhouse_indicator")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Quem entra em uma estufa recebe o indicador dela, que some quando o vidro é trocado por madeira")
    static void greenhouseReachesTheClient(DynamicTest test) {
        test.onGameTest(helper -> {
            buildField(helper);
            buildGreenhouse(helper, Blocks.GLASS);
            helper.startSequence()
                    .thenWaitUntil(() -> assertSunlit(helper))
                    .thenExecute(() -> {
                        GameTestPlayer player = TestPlayers.survivalAt(helper, PLANT);
                        helper.startSequence()
                                .thenWaitUntil(() -> helper.assertTrue(seesGreenhouse(player), "nenhum pacote com a estufa"))
                                .thenExecute(() -> buildGreenhouse(helper, Blocks.OAK_PLANKS))
                                .thenWaitUntil(() -> helper.assertFalse(seesGreenhouse(player), "o indicador continuou aceso"))
                                .thenSucceed();
                    });
        });
    }

    /** O pacote só é enviado quando algo muda: vale o último. */
    private static boolean seesGreenhouse(GameTestPlayer player) {
        return player.getOutboundPayloads(VitalsPayload.class).reduce((first, last) -> last).filter(VitalsPayload::greenhouse).isPresent();
    }

    private static boolean survivesFrost(ExtendedGameTestHelper helper, BlockState crop) {
        helper.setBlock(SOIL, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));
        helper.setBlock(PLANT, crop);
        for (int i = 0; i < 1000 && helper.getBlockState(PLANT).is(crop.getBlock()); i++) {
            tick(helper, SOIL);
        }
        return helper.getBlockState(PLANT).is(crop.getBlock());
    }

    @GameTest(skyAccess = true, timeoutTicks = 400, batch = "agriculture_frost")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A geada de uma noite de inverno mata o trigo exposto, mesmo maduro, mas não a cenoura nem o que está coberto")
    static void frostKillsExposedCrops(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.agriculture;
            restoreAtEnd(helper, config.frostDamageEnabled, config.enabled);
            TestBiomes.set(helper, Biomes.PLAINS);
            buildField(helper);
            setNight(helper);
            helper.startSequence().thenWaitUntil(() -> assertSunlit(helper)).thenExecute(() -> {
                setPhase(helper, SeasonPhase.MID_SPRING);
                helper.assertTrue(survivesFrost(helper, mature(Blocks.WHEAT)), "geou na primavera");

                setPhase(helper, SeasonPhase.MID_WINTER);
                double celsius = Climate.airTemperature(helper.getLevel(), helper.absolutePos(PLANT));
                helper.assertTrue(celsius < -3, "a noite de inverno nas planícies não é fria o bastante: " + celsius);
                helper.assertFalse(survivesFrost(helper, Blocks.WHEAT.defaultBlockState()), "a muda de trigo sobreviveu");
                helper.assertFalse(survivesFrost(helper, mature(Blocks.WHEAT)), "o trigo maduro sobreviveu");
                helper.assertTrue(survivesFrost(helper, mature(Blocks.CARROTS)), "a cenoura morreu");
                config.frostDamageEnabled.set(false);
                helper.assertTrue(survivesFrost(helper, mature(Blocks.WHEAT)), "geou com a geada desligada");
                config.frostDamageEnabled.set(true);
                config.enabled.set(false);
                helper.assertTrue(survivesFrost(helper, mature(Blocks.WHEAT)), "geou com o módulo desligado");
                config.enabled.set(true);

                helper.setBlock(PLANT.above(), Blocks.GLASS);
                helper.assertFalse(survivesFrost(helper, mature(Blocks.WHEAT)), "um vidro solto protegeu da geada");
                helper.setBlock(PLANT.above(), Blocks.AIR);
                BlockPos.betweenClosed(0, 4, 0, 8, 4, 8).forEach(pos -> helper.setBlock(pos, Blocks.STONE));
            }).thenWaitUntil(() -> {
                assertShaded(helper);
                helper.assertTrue(helper.getLevel().getRawBrightness(helper.absolutePos(PLANT), 0) >= 9, "a luz lateral ainda não chegou à planta");
            }).thenExecute(() ->
                    helper.assertTrue(survivesFrost(helper, mature(Blocks.WHEAT)), "geou embaixo de um telhado")
            ).thenSucceed();
        });
    }

    @GameTest(batch = "agriculture_soil")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Repetir o trigo gasta a terra, alternar com cenoura a poupa e o pousio a recupera")
    static void soilFertility(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.agriculture;
            restoreAtEnd(helper, config.enabled, config.soilDepletionMultiplier, config.soilRecoveryMultiplier);
            config.soilRecoveryMultiplier.set(0.0);
            buildField(helper);
            helper.assertValueEqual(fertility(helper), FarmingMath.NATURAL_FERTILITY, "terra nova");
            harvest(helper, Blocks.WHEAT);
            harvest(helper, Blocks.WHEAT);
            helper.assertValueEqual(fertility(helper), 38F, "depois de dois trigos");
            helper.setBlock(PLANT, Blocks.WHEAT);
            helper.getLevel().destroyBlock(helper.absolutePos(PLANT), true);
            helper.assertValueEqual(fertility(helper), 38F, "depois de arrancar uma muda");
            helper.assertTrue(CropGrowth.factor(helper.getLevel(), helper.absolutePos(PLANT), Blocks.NETHER_WART.defaultBlockState()) < 1, "a terra gasta não atrasou a planta");
            config.soilDepletionMultiplier.set(0.0);
            harvest(helper, Blocks.WHEAT);
            helper.assertValueEqual(fertility(helper), 38F, "com o esgotamento em 0");
            config.enabled.set(false);
            config.soilDepletionMultiplier.set(1.0);
            harvest(helper, Blocks.WHEAT);
            config.enabled.set(true);
            helper.assertValueEqual(fertility(helper), 38F, "com o módulo desligado");

            config.soilRecoveryMultiplier.set(1.0);
            harvest(helper, Blocks.CARROTS);
            float rotated = fertility(helper);
            helper.assertTrue(rotated >= 41 && rotated < 41.1, "depois de alternar para cenoura: " + rotated);

            config.soilRecoveryMultiplier.set(10.0);
            helper.startSequence()
                    .thenIdle(40)
                    .thenExecute(() -> {
                        float rested = fertility(helper);
                        helper.assertTrue(rested > rotated + 0.1, "o pousio não recuperou a terra: " + rested);
                        helper.setBlock(PLANT, Blocks.CARROTS);
                        tick(helper, PLANT);
                    })
                    .thenExecute(() -> {
                        float planted = fertility(helper);
                        helper.runAfterDelay(20, () -> {
                            helper.assertValueEqual(fertility(helper), planted, "fertilidade com a terra ocupada");
                            helper.succeed();
                        });
                    });
        });
    }

    @GameTest(batch = "agriculture_yield")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A colheita segue o multiplicador de rendimento e sempre devolve ao menos uma muda")
    static void harvestYield(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.agriculture;
            restoreAtEnd(helper, config.yieldMultiplier, config.soilDepletionMultiplier);
            config.soilDepletionMultiplier.set(0.0);
            buildField(helper);
            config.yieldMultiplier.set(3.0);
            harvest(helper, Blocks.WHEAT);
            helper.assertItemEntityCountIs(Items.WHEAT, SOIL, 3, 3);
            helper.killAllEntities();
            config.yieldMultiplier.set(0.0);
            for (int i = 0; i < 5; i++) {
                harvest(helper, Blocks.CARROTS);
            }
            helper.assertItemEntityCountIs(Items.CARROT, SOIL, 3, 5);
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 400, batch = "agriculture_stem")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O caule de abóbora cobra do solo quando dá o fruto")
    static void fruitDrainsTheSoil(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreAtEnd(helper);
            TestBiomes.set(helper, Biomes.PLAINS);
            setPhase(helper, SeasonPhase.MID_SUMMER);
            buildField(helper);
            helper.setBlock(PLANT, Blocks.PUMPKIN_STEM.defaultBlockState().setValue(StemBlock.AGE, 7));
            helper.startSequence().thenWaitUntil(() -> assertSunlit(helper)).thenExecute(() -> {
                for (int i = 0; i < TRIES && !helper.getBlockState(PLANT).is(Blocks.ATTACHED_PUMPKIN_STEM); i++) {
                    tick(helper, PLANT);
                }
                helper.assertBlockPresent(Blocks.ATTACHED_PUMPKIN_STEM, PLANT);
                helper.assertValueEqual(fertility(helper), 46F, "fertilidade depois do fruto");
            }).thenSucceed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O composto, feito de comida estragada, enriquece a terra até o máximo e não é gasto à toa")
    static void compost(DynamicTest test) {
        test.onGameTest(helper -> {
            Item spoiled = FoodContent.SPOILED_FOOD.get();
            CraftingInput input = CraftingInput.of(2, 2, List.of(new ItemStack(spoiled), new ItemStack(spoiled), new ItemStack(spoiled), new ItemStack(Items.DIRT)));
            ItemStack crafted = helper.getLevel().recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel()).orElseThrow().value().assemble(input);
            helper.assertTrue(crafted.is(AgricultureModule.COMPOST) && crafted.getCount() == 2, "a receita não rendeu dois compostos: " + crafted);

            buildField(helper);
            GameTestPlayer player = TestPlayers.survivalAt(helper, PLANT.east());
            ItemStack stack = new ItemStack(AgricultureModule.COMPOST.get(), 5);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            helper.useBlock(SOIL, player);
            helper.assertValueEqual(fertility(helper), 75F, "fertilidade depois de um composto");
            helper.setBlock(PLANT, Blocks.WHEAT);
            helper.useBlock(PLANT, player);
            helper.assertValueEqual(fertility(helper), 100F, "fertilidade ao adubar pela planta");
            helper.useBlock(SOIL, player);
            helper.assertValueEqual(stack.getCount(), 3, "compostos restantes");
            helper.useBlock(new BlockPos(1, 1, 1), player);
            helper.assertValueEqual(stack.getCount(), 3, "compostos depois de usar na terra comum");
            helper.assertTrue(CropGrowth.factor(helper.getLevel(), helper.absolutePos(PLANT), Blocks.NETHER_WART.defaultBlockState()) > 1.2, "a terra fértil não acelerou a planta");
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true, batch = "agriculture_bonemeal")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A farinha de osso não força plantas fora de época nem é gasta; na época certa funciona")
    static void bonemealRespectsTheSeason(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreAtEnd(helper);
            buildField(helper);
            GameTestPlayer player = TestPlayers.survivalAt(helper, PLANT.east());
            ItemStack stack = new ItemStack(Items.BONE_MEAL, 5);
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            helper.setBlock(PLANT, Blocks.WHEAT);
            setPhase(helper, SeasonPhase.MID_AUTUMN);
            helper.useBlock(PLANT, player);
            helper.assertValueEqual(helper.getBlockState(PLANT).getValue(CropBlock.AGE), 0, "idade fora de época");
            helper.assertValueEqual(stack.getCount(), 5, "farinha gasta fora de época");
            setPhase(helper, SeasonPhase.MID_SPRING);
            helper.useBlock(PLANT, player);
            helper.assertTrue(helper.getBlockState(PLANT).getValue(CropBlock.AGE) > 0, "a farinha não funcionou na época certa");
            helper.assertValueEqual(stack.getCount(), 4, "farinha restante");
            helper.succeed();
        });
    }

    @GameTest(batch = "agriculture_irrigation")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O alcance da água sobre a terra arada segue a config")
    static void irrigationRadius(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.agriculture;
            restoreAtEnd(helper, config.irrigationRadius);
            BlockPos soil = new BlockPos(7, 1, 4);
            BlockPos.betweenClosed(0, 0, 0, 8, 1, 8).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
            helper.setBlock(new BlockPos(1, 1, 4), Blocks.WATER);
            helper.setBlock(soil, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 3));
            config.irrigationRadius.set(4);
            tick(helper, soil);
            helper.assertValueEqual(helper.getBlockState(soil).getValue(FarmlandBlock.MOISTURE), 2, "umidade a seis blocos da água, com alcance 4");
            config.irrigationRadius.set(6);
            tick(helper, soil);
            helper.assertValueEqual(helper.getBlockState(soil).getValue(FarmlandBlock.MOISTURE), 7, "umidade a seis blocos da água, com alcance 6");
            helper.succeed();
        });
    }
}
