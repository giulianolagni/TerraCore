package com.terracore.gametest;

import com.terracore.climate.Climate;
import com.terracore.climate.ExtremeWeather;
import com.terracore.config.ServerConfig;
import com.terracore.disaster.DisasterType;
import com.terracore.disaster.Disasters;
import com.terracore.instrument.InstrumentContent;
import com.terracore.instrument.ThermometerMath;
import com.terracore.instrument.VaneMotion;
import com.terracore.instrument.WallCalendarBlock;
import com.terracore.instrument.WallThermometerBlock;
import com.terracore.instrument.WeathervaneBlock;
import com.terracore.instrument.WeathervaneBlockEntity;
import com.terracore.season.SeasonPhase;
import com.terracore.season.Seasons;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Catavento, calendário e termômetro de parede medindo um mundo de verdade. */
@ForEachTest(idPrefix = "instrument_", groups = "instrument")
public final class InstrumentGameTests {
    private static final String SIZE = "9x6x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    /** Dentro e fora da parede oeste da cabana de {@link ShelterGameTests#buildCabin}. */
    private static final BlockPos INDOORS = new BlockPos(3, 2, 4);
    private static final BlockPos OUTDOORS = new BlockPos(1, 2, 4);
    private static final BlockPos FIRE = new BlockPos(5, 1, 5);

    private InstrumentGameTests() {
    }

    private static WeathervaneBlockEntity placeVane(ExtendedGameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos, InstrumentContent.WEATHERVANE.get().defaultBlockState().setValue(WeathervaneBlock.FACING, Direction.EAST));
        return helper.getBlockEntity(pos, WeathervaneBlockEntity.class);
    }

    /** No jogo quem move a seta é o cliente; o vento é o mesmo nos dois lados. */
    private static void tickVane(ExtendedGameTestHelper helper, WeathervaneBlockEntity vane) {
        WeathervaneBlockEntity.tick(helper.getLevel(), vane.getBlockPos(), vane.getBlockState(), vane);
    }

    @GameTest(skyAccess = true, timeoutTicks = 1200, batch = "instrument_vane")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "No vendaval a seta exposta aponta para o lado de onde o vento vem e balança; na calmaria e debaixo de um teto, não")
    static void vaneFollowsTheWind(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.restoreWorldAtEnd(helper);
            BlockPos covered = new BlockPos(1, 1, 1);
            WeathervaneBlockEntity vane = placeVane(helper, CENTER);
            WeathervaneBlockEntity sheltered = placeVane(helper, covered);
            helper.setBlock(covered.above(2), Blocks.GLASS);
            double[] calmSway = new double[1];
            double[] galeSway = new double[1];
            double[] last = new double[1];
            helper.startSequence()
                    .thenExecuteFor(60, () -> {
                        tickVane(helper, vane);
                        calmSway[0] = Math.max(calmSway[0], Math.abs(vane.motion().angle()));
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(calmSway[0] < Math.toRadians(5), "a seta girou sem vento: " + Math.toDegrees(calmSway[0]) + "°");
                        Disasters.trigger(helper.getLevel().getServer(), DisasterType.GALE);
                    })
                    .thenIdle(DisasterGameTests.FULL_STRENGTH)
                    .thenExecuteFor(120, () -> {
                        tickVane(helper, vane);
                        tickVane(helper, sheltered);
                    })
                    .thenExecute(() -> last[0] = vane.motion().angle())
                    .thenExecuteFor(120, () -> {
                        tickVane(helper, vane);
                        tickVane(helper, sheltered);
                        double turn = Math.abs(vane.motion().angle() - last[0]);
                        last[0] = vane.motion().angle();
                        helper.assertTrue(turn < Math.toRadians(15), "a seta saltou " + Math.toDegrees(turn) + "°");
                        double error = Math.abs(VaneMotion.difference(last[0], ExtremeWeather.wind(helper.getLevel()).angle() + Math.PI));
                        helper.assertTrue(error < Math.toRadians(45), "a seta está a " + Math.toDegrees(error) + "° do vento");
                        galeSway[0] = Math.max(galeSway[0], error);
                    })
                    .thenExecute(() -> {
                        helper.assertTrue(galeSway[0] > 2 * calmSway[0], "o vendaval balançou só " + Math.toDegrees(galeSway[0]) + "°");
                        helper.assertTrue(Math.abs(sheltered.motion().angle()) < 1e-6, "o vento chegou debaixo do teto");
                    })
                    .thenSucceed();
        });
    }

    private static int reading(ExtendedGameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(WallThermometerBlock.READING);
    }

    private static void hang(ExtendedGameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, InstrumentContent.WALL_THERMOMETER.get().defaultBlockState().setValue(WallThermometerBlock.FACING, facing));
    }

    @GameTest(skyAccess = true, timeoutTicks = 1200)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O termômetro mede o ar lá fora e o cômodo aquecido lá dentro, e o comparador lê a mesma altura da coluna")
    static void thermometerReadsThePlace(DynamicTest test) {
        test.onGameTest(helper -> {
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            ShelterGameTests.buildCabin(helper, Blocks.OAK_PLANKS);
            helper.setBlock(FIRE, Blocks.CAMPFIRE);
            hang(helper, INDOORS, Direction.EAST);
            hang(helper, OUTDOORS, Direction.WEST);
            int[] warm = new int[1];
            helper.startSequence()
                    .thenIdle(5)
                    .thenExecute(() -> {
                        double air = Climate.localTemperature(helper.getLevel(), helper.absolutePos(OUTDOORS));
                        int expected = ThermometerMath.reading(air);
                        helper.assertTrue(Math.abs(reading(helper, OUTDOORS) - expected) <= 1, "leitura fora: " + reading(helper, OUTDOORS) + " a " + air + " °C");
                        helper.assertTrue(expected < 9, "o bioma do teste não é frio: " + air + " °C");
                        warm[0] = reading(helper, INDOORS);
                        helper.assertTrue(warm[0] >= reading(helper, OUTDOORS) + 2, "a fogueira não subiu a coluna: " + warm[0]);
                        for (BlockPos pos : List.of(INDOORS, OUTDOORS)) {
                            helper.assertValueEqual(DisasterGameTests.comparator(helper, pos), reading(helper, pos), "comparador");
                        }
                        helper.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
                    })
                    .thenWaitUntil(() -> helper.assertTrue(DisasterGameTests.comparator(helper, INDOORS) < warm[0], "a coluna não desceu com o fogo apagado"))
                    .thenExecute(() -> helper.setBlock(new BlockPos(2, 2, 4), Blocks.AIR))
                    .thenExecute(() -> {
                        helper.assertBlockPresent(Blocks.AIR, INDOORS);
                        helper.assertBlockPresent(Blocks.AIR, OUTDOORS);
                    })
                    .thenSucceed();
        });
    }

    private static int page(ExtendedGameTestHelper helper) {
        return helper.getBlockState(CENTER).getValue(WallCalendarBlock.PAGE);
    }

    /** Um pacote só aparece aqui no tick seguinte ao envio. */
    private static List<String> messages(GameTestPlayer player) {
        return player.getOutboundPackets(ClientboundSystemChatPacket.class)
                .map(packet -> packet.content().getContents() instanceof TranslatableContents text ? text.getKey() : "").toList();
    }

    @GameTest(timeoutTicks = 800, batch = "instrument_calendar")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A folha acompanha as doze fases, um clique informa a data e a previsão, e sem estações ela fica em branco")
    static void calendarTurnsItsPages(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.restoreWorldAtEnd(helper);
            DisasterGameTests.setUntilEnd(helper, ServerConfig.INSTANCE.season.enabled, true);
            DisasterGameTests.setUntilEnd(helper, ServerConfig.INSTANCE.disaster.enabled, true);
            MinecraftServer server = helper.getLevel().getServer();
            BlockState calendar = InstrumentContent.WALL_CALENDAR.get().defaultBlockState().setValue(WallCalendarBlock.FACING, Direction.NORTH);
            helper.setBlock(CENTER.south(), Blocks.STONE);
            helper.setBlock(CENTER, calendar);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(4, 1, 2));
            var sequence = helper.startSequence();
            for (SeasonPhase phase : SeasonPhase.values()) {
                sequence.thenExecute(() -> Seasons.setPhase(server, phase)).thenIdle(22)
                        .thenExecute(() -> helper.assertValueEqual(page(helper), phase.ordinal() + 1, "folha em " + phase));
            }
            sequence.thenExecute(() -> {
                player.clearOutboundPackets();
                helper.useBlock(CENTER, player);
            }).thenIdle(2).thenExecute(() -> {
                helper.assertValueEqual(messages(player), List.of("terracore.calendar.date", "terracore.calendar.next_season", "terracore.station.clear"), "resposta ao clique");
                ServerConfig.INSTANCE.disaster.enabled.set(false);
                player.clearOutboundPackets();
                helper.useBlock(CENTER, player);
            }).thenIdle(2).thenExecute(() -> {
                helper.assertValueEqual(messages(player), List.of("terracore.calendar.date", "terracore.calendar.next_season"), "sem o módulo de desastres");
                ServerConfig.INSTANCE.season.enabled.set(false);
            }).thenIdle(45).thenExecute(() -> {
                helper.assertValueEqual(page(helper), 0, "folha com o módulo de estações desligado");
                helper.setBlock(CENTER.south(), Blocks.AIR);
                helper.assertBlockPresent(Blocks.AIR, CENTER);
            }).thenSucceed();
        });
    }
}
