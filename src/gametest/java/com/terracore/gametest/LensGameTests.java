package com.terracore.gametest;

import com.terracore.config.ServerConfig;
import com.terracore.core.ModEffects;
import com.terracore.disaster.DisasterContent;
import com.terracore.engineering.EngineeringContent;
import com.terracore.food.FoodContent;
import com.terracore.food.IceboxBlock;
import com.terracore.food.KitchenContent;
import com.terracore.food.PreparationBlockEntity;
import com.terracore.instrument.InstrumentContent;
import com.terracore.instrument.WallThermometerBlock;
import com.terracore.lens.LensDataPayload;
import com.terracore.lens.LensLine;
import com.terracore.lens.LensModule;
import com.terracore.lens.LensRequestPayload;
import com.terracore.lens.LensTarget;
import com.terracore.lens.RedstoneReading;
import com.terracore.livestock.HayTroughBlock;
import com.terracore.livestock.LivestockContent;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** O que o servidor responde a quem olha para um bloco ou uma criatura. */
@ForEachTest(idPrefix = "lens_", groups = "lens")
public final class LensGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    private static final BlockPos BESIDE = new BlockPos(4, 1, 2);

    private LensGameTests() {
    }

    private static String key(Component text) {
        return text.getContents() instanceof TranslatableContents contents ? contents.getKey() : text.getString();
    }

    private static List<LensLine> look(ExtendedGameTestHelper helper, GameTestPlayer player, BlockPos pos) {
        return LensModule.inspect(player, LensTarget.of(helper.absolutePos(pos)));
    }

    private static Set<String> keys(List<LensLine> lines) {
        return lines.stream().map(line -> key(line.text())).collect(Collectors.toSet());
    }

    private static LensLine line(ExtendedGameTestHelper helper, List<LensLine> lines, String key) {
        helper.assertTrue(keys(lines).contains(key), "falta " + key + " em " + keys(lines));
        return lines.stream().filter(line -> key(line.text()).equals(key)).findFirst().orElseThrow();
    }

    private static void assertKeys(ExtendedGameTestHelper helper, List<LensLine> lines, String... expected) {
        helper.assertValueEqual(keys(lines), Set.of(expected), "linhas");
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O pedido do cliente é respondido com o mesmo alvo, e o que está longe não revela nada")
    static void requestIsAnswered(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.setBlock(CENTER, LivestockContent.HAY_TROUGH.get().defaultBlockState().setValue(HayTroughBlock.HAY, 3));
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            LensTarget target = LensTarget.of(helper.absolutePos(CENTER));
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> player.connection.handleCustomPayload(new ServerboundCustomPayloadPacket(new LensRequestPayload(target))))
                    .thenIdle(2)
                    .thenExecute(() -> {
                        LensDataPayload answer = player.requireOutboundPayload(LensDataPayload.class);
                        helper.assertValueEqual(answer.target(), target, "alvo");
                        LensLine hay = line(helper, answer.lines(), "terracore.hay_trough.contents");
                        helper.assertTrue(Math.abs(hay.fraction() - 3.0 / HayTroughBlock.CAPACITY) < 0.001, "feno: " + hay.fraction());
                        player.setPos(player.getX() + 30, player.getY(), player.getZ());
                        assertKeys(helper, look(helper, player, CENTER));
                    })
                    .thenSucceed();
        });
    }

    @GameTest(batch = "lens_farm")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Plantação e terra arada mostram crescimento, época e fertilidade; com o módulo desligado, nada")
    static void farmland(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            BlockPos crop = CENTER.above();
            helper.setBlock(CENTER, Blocks.FARMLAND);
            helper.setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 3));
            List<LensLine> growing = look(helper, player, crop);
            helper.assertTrue(Math.abs(line(helper, growing, "terracore.lens.growth").fraction() - 3 / 7.0) < 0.001, "crescimento");
            line(helper, growing, "terracore.tooltip.crop.seasons");
            line(helper, growing, "terracore.soil.report");
            helper.setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, CropBlock.MAX_AGE));
            line(helper, look(helper, player, crop), "terracore.lens.mature");
            assertKeys(helper, look(helper, player, CENTER), "terracore.soil.report");
            ServerConfig.INSTANCE.agriculture.enabled.set(false);
            try {
                assertKeys(helper, look(helper, player, crop));
            } finally {
                ServerConfig.INSTANCE.agriculture.enabled.set(true);
            }
            helper.succeed();
        });
    }

    @GameTest(timeoutTicks = 1200, batch = "lens_heat")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Caldeira, tubo e radiador mostram a mesma pressão e rede, e o redstone aparece como radiador fechado")
    static void heatNetwork(DynamicTest test) {
        test.onGameTest(helper -> {
            EngineeringGameTests.clearAtEnd(helper);
            BlockPos pipe = CENTER.east();
            BlockPos radiator = pipe.east();
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            helper.setBlock(pipe, EngineeringContent.HEAT_PIPE.get());
            helper.setBlock(radiator, EngineeringContent.RADIATOR.get());
            assertKeys(helper, look(helper, player, pipe), "terracore.lens.no_boiler", "terracore.lens.network");
            EngineeringGameTests.placeFueledBoiler(helper, player, CENTER);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(line(helper, look(helper, player, radiator), "terracore.radiator.report").fraction() > 0, "sem calor"))
                    .thenExecute(() -> {
                        List<LensLine> boiler = look(helper, player, CENTER);
                        assertKeys(helper, boiler, "terracore.lens.pressure", "terracore.lens.water", "terracore.lens.fuel", "terracore.lens.network");
                        double pressure = line(helper, boiler, "terracore.lens.pressure").fraction();
                        helper.assertTrue(pressure > 0, "caldeira sem pressão");
                        List<LensLine> network = look(helper, player, pipe);
                        helper.assertTrue(line(helper, network, "terracore.lens.pressure").fraction() == pressure, "o tubo mostra outra pressão");
                        helper.assertValueEqual(line(helper, network, "terracore.lens.network").text(), line(helper, boiler, "terracore.lens.network").text(), "rede");
                        helper.setBlock(radiator.above(), Blocks.REDSTONE_BLOCK);
                        assertKeys(helper, look(helper, player, radiator), "terracore.radiator.closed");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 1000, batch = "lens_kitchen")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Salga, defumação, panela e fermentação mostram o andamento e o tempo que falta, e a caixa de gelo, o frio que resta")
    static void kitchen(DynamicTest test) {
        test.onGameTest(helper -> {
            EngineeringGameTests.clearAtEnd(helper);
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            BlockPos salting = new BlockPos(2, 1, 4);
            BlockPos smoking = new BlockPos(3, 1, 4);
            BlockPos fermenting = new BlockPos(5, 1, 4);
            BlockPos icebox = new BlockPos(6, 1, 4);
            BlockPos pot = CENTER.above();

            helper.setBlock(salting, FoodContent.SALTING_BARREL.get());
            assertKeys(helper, look(helper, player, salting));
            var barrel = helper.getBlockEntity(salting, BaseContainerBlockEntity.class);
            barrel.setItem(0, new ItemStack(Items.BEEF, 64));
            barrel.setItem(1, new ItemStack(FoodContent.SALT.get(), 8));
            assertKeys(helper, look(helper, player, salting), "terracore.lens.progress", "terracore.lens.remaining", "terracore.lens.freshness");

            helper.setBlock(smoking, FoodContent.IMPROVED_SMOKER.get());
            var smoker = helper.getBlockEntity(smoking, BaseContainerBlockEntity.class);
            smoker.setItem(0, new ItemStack(Items.PORKCHOP, 16));
            smoker.setItem(1, new ItemStack(Items.OAK_LOG, 8));

            helper.setBlock(CENTER, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
            helper.setBlock(pot, KitchenContent.IRON_POT.get());
            var stew = helper.getBlockEntity(pot, PreparationBlockEntity.class);
            stew.setItem(0, new ItemStack(Items.WHEAT));
            stew.setItem(1, new ItemStack(Items.BEEF));
            stew.setItem(2, new ItemStack(Items.CARROT));

            helper.setBlock(fermenting, KitchenContent.FERMENTATION_BARREL.get());
            line(helper, look(helper, player, fermenting), "terracore.preparation.empty");
            var cider = helper.getBlockEntity(fermenting, PreparationBlockEntity.class);
            for (int slot = 0; slot < 3; slot++) {
                cider.setItem(slot, new ItemStack(Items.APPLE));
            }

            helper.setBlock(icebox, FoodContent.ICEBOX.get());
            assertKeys(helper, look(helper, player, icebox), "terracore.lens.no_ice");
            helper.getBlockEntity(icebox, BaseContainerBlockEntity.class).setItem(0, new ItemStack(Items.ICE, 4));
            assertKeys(helper, look(helper, player, icebox), "terracore.lens.ice");
            helper.setBlock(icebox, FoodContent.ICEBOX.get().defaultBlockState().setValue(IceboxBlock.CRYOGENIC, true));
            assertKeys(helper, look(helper, player, icebox), "terracore.lens.cryogenic");

            helper.startSequence()
                    .thenWaitUntil(() -> line(helper, look(helper, player, smoking), "terracore.lens.progress"))
                    .thenWaitUntil(() -> line(helper, look(helper, player, pot), "terracore.preparation.needs_container"))
                    .thenExecute(() -> stew.setItem(PreparationBlockEntity.CONTAINER_SLOT, new ItemStack(Items.BOWL, 8)))
                    .thenWaitUntil(() -> {
                        LensLine progress = line(helper, look(helper, player, pot), "terracore.lens.progress");
                        helper.assertTrue(progress.fraction() > 0 && progress.fraction() < 1, "andamento: " + progress.fraction());
                        line(helper, look(helper, player, pot), "terracore.lens.remaining");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 400, batch = "lens_instruments")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O termômetro mostra a medida exata, o catavento, o vento, e a estação, a previsão ou por que não funciona")
    static void instruments(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.restoreWorldAtEnd(helper);
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            BlockPos thermometer = new BlockPos(3, 2, 4);
            BlockPos vane = new BlockPos(5, 2, 4);
            BlockPos station = new BlockPos(6, 1, 4);
            helper.setBlock(new BlockPos(3, 2, 5), Blocks.STONE);
            helper.setBlock(thermometer, InstrumentContent.WALL_THERMOMETER.get().defaultBlockState().setValue(WallThermometerBlock.FACING, Direction.NORTH));
            helper.setBlock(vane.below(), Blocks.STONE);
            helper.setBlock(vane, InstrumentContent.WEATHERVANE.get());
            helper.setBlock(station, DisasterContent.WEATHER_STATION.get());
            helper.startSequence()
                    .thenWaitUntil(() -> assertKeys(helper, look(helper, player, thermometer), "terracore.lens.temperature"))
                    .thenExecute(() -> {
                        Set<String> wind = keys(look(helper, player, vane));
                        helper.assertTrue(wind.equals(Set.of("terracore.lens.wind")) || wind.equals(Set.of("terracore.lens.wind_calm")), "catavento: " + wind);
                        helper.assertFalse(look(helper, player, station).isEmpty(), "estação sem previsão");
                        helper.assertFalse(keys(look(helper, player, station)).contains("terracore.station.blocked"), "a estação está a céu aberto");
                        helper.setBlock(station.above(2), Blocks.STONE);
                        helper.setBlock(vane.above(2), Blocks.STONE);
                    })
                    .thenWaitUntil(() -> {
                        assertKeys(helper, look(helper, player, station), "terracore.station.blocked");
                        assertKeys(helper, look(helper, player, vane), "terracore.lens.wind_sheltered");
                    })
                    .thenSucceed();
        });
    }

    private static Set<String> look(GameTestPlayer player, Entity entity) {
        return keys(LensModule.inspect(player, LensTarget.of(entity)));
    }

    @GameTest(batch = "lens_creatures")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Um lobo manso mostra o dono, um ferimento aparece, outro jogador mostra a temperatura do corpo e o invisível não é revelado")
    static void creatures(DynamicTest test) {
        test.onGameTest(helper -> {
            GameTestPlayer player = TestPlayers.survivalAt(helper, BESIDE);
            GameTestPlayer other = TestPlayers.survivalAt(helper, new BlockPos(5, 1, 3));
            Wolf wolf = EcologyGameTests.spawn(helper, EntityTypes.WOLF, CENTER, EntitySpawnReason.COMMAND);
            helper.assertValueEqual(look(player, wolf), Set.of(), "lobo selvagem");
            wolf.tame(player);
            helper.assertValueEqual(look(player, wolf), Set.of("terracore.lens.owner"), "lobo manso");
            wolf.addEffect(new MobEffectInstance(ModEffects.BLEEDING, 200));
            helper.assertValueEqual(look(player, wolf), Set.of("terracore.lens.owner", "effect.terracore.bleeding"), "lobo ferido");
            helper.assertTrue(look(player, other).contains("terracore.hud.body"), "sem a temperatura do outro jogador: " + look(player, other));
            other.setInvisible(true);
            helper.assertValueEqual(look(player, other), Set.of(), "jogador invisível");
            helper.succeed();
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O estado de redstone sai do próprio bloco ou, em quem não emite sinal, do que ele recebe")
    static void redstone(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.setBlock(CENTER, Blocks.STONE);
            helper.assertValueEqual(redstone(helper, CENTER), List.of(), "pedra sem sinal");
            helper.setBlock(CENTER.east(), Blocks.REDSTONE_BLOCK);
            helper.assertValueEqual(redstone(helper, CENTER), List.of("terracore.lens.redstone.received"), "pedra ao lado de um bloco de redstone");
            helper.assertValueEqual(redstone(helper, CENTER.east()), List.of(), "a própria fonte");
            BlockState hopper = Blocks.HOPPER.defaultBlockState();
            helper.setBlock(CENTER.above(), hopper.setValue(BlockStateProperties.ENABLED, false));
            helper.assertValueEqual(RedstoneReading.describe(helper.getLevel(), helper.absolutePos(CENTER.above()), hopper.setValue(BlockStateProperties.ENABLED, false))
                    .stream().map(LensGameTests::key).toList(), List.of("terracore.lens.redstone.locked"), "funil travado");
            helper.setBlock(BESIDE.below(), Blocks.STONE);
            helper.setBlock(BESIDE, Blocks.REPEATER);
            helper.assertValueEqual(redstone(helper, BESIDE), List.of("terracore.lens.redstone.off", "terracore.lens.redstone.delay"), "repetidor");
            helper.succeed();
        });
    }

    private static List<String> redstone(ExtendedGameTestHelper helper, BlockPos pos) {
        return RedstoneReading.describe(helper.getLevel(), helper.absolutePos(pos), helper.getBlockState(pos)).stream().map(LensGameTests::key).toList();
    }
}
