package com.terracore.gametest;

import com.terracore.config.ServerConfig;
import com.terracore.disaster.DisasterType;
import com.terracore.disaster.Disasters;
import com.terracore.food.SpoilageClock;
import com.terracore.season.SeasonDate;
import com.terracore.season.SeasonPhase;
import com.terracore.season.SeasonState;
import com.terracore.season.Seasons;
import java.util.Locale;
import java.util.function.LongSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;

/**
 * Calendário, relógio e comandos no servidor em execução. Como mudam o estado global, cada teste roda no próprio lote e
 * restaura a data ao terminar.
 */
@ForEachTest(idPrefix = "season_", groups = "season")
public final class SeasonGameTests {
    private static final int DAYTIME = 6000;
    private static final int NIGHTTIME = 18000;

    private SeasonGameTests() {
    }

    @GameTest(batch = "season_commands")
    @EmptyTemplate
    @TestHolder(description = "Os comandos mudam a estação e o dia sem mexer no relógio")
    static void commands(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreDateAtEnd(helper);
            MinecraftServer server = helper.getLevel().getServer();
            long clock = helper.getLevel().getOverworldClockTime();

            for (SeasonPhase phase : SeasonPhase.values()) {
                run(server, "terracore season set " + phase.season().name().toLowerCase(Locale.ROOT)
                        + " " + phase.subSeason().name().toLowerCase(Locale.ROOT));
                helper.assertValueEqual(Seasons.date(server).phase(), phase, "fase");
                helper.assertValueEqual(Seasons.get(helper.getLevel()).phase(), phase, "fase em vigor");
            }
            run(server, "terracore day set 50");
            helper.assertValueEqual(Seasons.date(server).dayOfYear(), 50, "dia do ano");
            run(server, "terracore day set 97");
            helper.assertValueEqual(Seasons.date(server).dayOfYear(), 50, "dia após um comando inválido");
            helper.assertValueEqual(helper.getLevel().getOverworldClockTime(), clock, "relógio");
            helper.succeed();
        });
    }

    @GameTest(batch = "season_clock")
    @EmptyTemplate
    @TestHolder(description = "O relógio anda devagar no dia de verão e na noite de inverno, e volta ao normal com o módulo desligado")
    static void dayLength(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreDateAtEnd(helper);
            MinecraftServer server = helper.getLevel().getServer();
            var clock = server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
            long originalTime = helper.getLevel().getOverworldClockTime();
            helper.addEndListener(success -> {
                ServerConfig.INSTANCE.season.enabled.set(true);
                server.clockManager().setTotalTicks(clock, originalTime);
            });

            server.clockManager().setTotalTicks(clock, DAYTIME);
            Seasons.setPhase(server, SeasonPhase.MID_SUMMER);
            helper.assertTrue(rate(server) < 0.85, "dia de verão curto demais: " + rate(server));
            Seasons.setPhase(server, SeasonPhase.MID_WINTER);
            helper.assertTrue(rate(server) > 1.25, "dia de inverno longo demais: " + rate(server));

            helper.startSequence()
                    .thenExecute(() -> server.clockManager().setTotalTicks(clock, NIGHTTIME))
                    .thenIdle(2)
                    .thenExecute(() -> helper.assertTrue(rate(server) < 0.85, "noite de inverno curta demais: " + rate(server)))
                    .thenExecute(() -> ServerConfig.INSTANCE.season.enabled.set(false))
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertValueEqual(rate(server), 1F, "velocidade com o módulo desligado");
                        helper.assertValueEqual(Seasons.get(helper.getLevel()), SeasonState.INACTIVE, "estação com o módulo desligado");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, batch = "season_precipitation")
    @EmptyTemplate
    @TestHolder(description = "Nas planícies a precipitação é chuva no verão e neve no inverno")
    static void precipitationFollowsTheSeason(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreDateAtEnd(helper);
            TestBiomes.set(helper, Biomes.PLAINS);
            var level = helper.getLevel();
            BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, helper.absolutePos(BlockPos.ZERO));
            level.setRainLevel(1);
            try {
                Seasons.setPhase(level.getServer(), SeasonPhase.MID_SUMMER);
                helper.assertValueEqual(level.precipitationAt(pos), Biome.Precipitation.RAIN, "precipitação no verão");
                Seasons.setPhase(level.getServer(), SeasonPhase.MID_WINTER);
                helper.assertValueEqual(level.precipitationAt(pos), Biome.Precipitation.SNOW, "precipitação no inverno");
                helper.assertFalse(level.isRainingAt(pos), "neve não deve contar como chuva");
                Seasons.setPhase(level.getServer(), SeasonPhase.EARLY_SPRING);
                helper.assertValueEqual(level.precipitationAt(pos), Biome.Precipitation.RAIN, "precipitação no início da primavera");
            } finally {
                level.setRainLevel(0);
            }
            helper.succeed();
        });
    }

    /**
     * As colunas são sorteadas: cada uma é visitada em média a cada 1280 ticks, e degelar o lago leva uns 6000. O limite
     * folgado evita falhas por azar, e o servidor de testes roda sem esperar o tempo real.
     */
    @GameTest(skyAccess = true, timeoutTicks = 40000, batch = "season_live")
    @EmptyTemplate("9x5x9")
    @TestHolder(description = "Com o servidor rodando, um lago congela no inverno e degela na primavera seguinte")
    static void lakeFreezesAndThawsInTheRunningServer(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreDateAtEnd(helper);
            TestBiomes.set(helper, Biomes.PLAINS);
            MinecraftServer server = helper.getLevel().getServer();
            BlockPos.betweenClosed(0, 0, 0, 8, 1, 8).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
            BlockPos.betweenClosed(1, 1, 1, 7, 1, 7).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
            Seasons.setPhase(server, SeasonPhase.MID_WINTER);

            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(countIce(helper) >= 5, "o lago não congelou: " + countIce(helper) + " blocos de gelo, " + Seasons.get(helper.getLevel())))
                    .thenExecute(() -> Seasons.setPhase(server, SeasonPhase.LATE_SPRING))
                    .thenWaitUntil(() -> helper.assertTrue(countIce(helper) == 0, "o lago não degelou"))
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 600, batch = "season_empty_server")
    @EmptyTemplate
    @TestHolder(description = "Sem jogadores, o calendário, a deterioração e o desastre em andamento param; quando alguém entra, voltam a andar")
    static void emptyServerPausesTheSeasons(DynamicTest test) {
        test.onGameTest(helper -> {
            DisasterGameTests.restoreWorldAtEnd(helper);
            var level = helper.getLevel();
            MinecraftServer server = level.getServer();
            LongSupplier disasterTicksLeft = () -> Disasters.current().orElseThrow().remaining(level.getGameTime());
            long[] before = new long[3];
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertValueEqual(server.getPlayerCount(), 0, "jogadores de outros testes"))
                    .thenExecute(() -> {
                        DisasterGameTests.setUntilEnd(helper, ServerConfig.INSTANCE.server.pauseWhenEmpty, true);
                        Disasters.trigger(server, DisasterType.MONSOON);
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        before[0] = Seasons.clockTicks(server);
                        before[1] = SpoilageClock.now(level);
                        before[2] = disasterTicksLeft.getAsLong();
                    })
                    .thenIdle(60)
                    .thenExecute(() -> {
                        helper.assertValueEqual(Seasons.clockTicks(server), before[0], "relógio com o servidor vazio");
                        helper.assertValueEqual(SpoilageClock.now(level), before[1], "deterioração com o servidor vazio");
                        helper.assertValueEqual(disasterTicksLeft.getAsLong(), before[2], "tempo restante do desastre com o servidor vazio");
                        helper.makeTickingMockServerPlayerInLevel(GameType.CREATIVE);
                    })
                    .thenIdle(60)
                    .thenExecute(() -> {
                        helper.assertTrue(Seasons.clockTicks(server) > before[0] + 20, "o relógio não voltou a andar");
                        helper.assertTrue(SpoilageClock.now(level) > before[1], "a deterioração não voltou a andar");
                        helper.assertTrue(disasterTicksLeft.getAsLong() < before[2] - 50, "o desastre não voltou a andar");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(timeoutTicks = 200, batch = "season_paused_clock")
    @EmptyTemplate
    @TestHolder(description = "Desligar a pausa solta o relógio que ela parou, mas não o que um comando parou")
    static void onlyTheHeldClockIsReleased(DynamicTest test) {
        test.onGameTest(helper -> {
            MinecraftServer server = helper.getLevel().getServer();
            var overworld = server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
            var clock = server.clockManager().getInstance(overworld);
            var pause = ServerConfig.INSTANCE.server.pauseWhenEmpty;
            helper.addEndListener(success -> {
                pause.set(false);
                server.clockManager().setPaused(overworld, false);
            });
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertValueEqual(server.getPlayerCount(), 0, "jogadores de outros testes"))
                    .thenExecute(() -> pause.set(true))
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertTrue(clock.isPaused(), "o relógio não parou");
                        pause.set(false);
                    })
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertFalse(clock.isPaused(), "o relógio continuou parado");
                        server.clockManager().setPaused(overworld, true);
                        pause.set(true);
                    })
                    .thenIdle(2)
                    .thenExecute(() -> pause.set(false))
                    .thenIdle(2)
                    .thenExecute(() -> helper.assertTrue(clock.isPaused(), "soltou um relógio parado por comando"))
                    .thenSucceed();
        });
    }

    private static long countIce(ExtendedGameTestHelper helper) {
        return BlockPos.betweenClosedStream(1, 1, 1, 7, 1, 7).filter(pos -> helper.getBlockState(pos).is(Blocks.ICE)).count();
    }

    private static void restoreDateAtEnd(ExtendedGameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        SeasonDate original = Seasons.date(server);
        helper.addEndListener(success -> Seasons.setDayOfYear(server, original.dayOfYear()));
    }

    private static float rate(MinecraftServer server) {
        return server.clockManager().getInstance(server.registryAccess().getOrThrow(WorldClocks.OVERWORLD)).rate();
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
    }
}
