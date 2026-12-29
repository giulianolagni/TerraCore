package com.terracore.gametest;

import static com.terracore.gametest.DisasterGameTests.restoreWorldAtEnd;
import static com.terracore.gametest.DisasterGameTests.server;
import static com.terracore.gametest.DisasterGameTests.setUntilEnd;

import com.terracore.config.ServerConfig;
import com.terracore.disaster.ActiveDisaster;
import com.terracore.disaster.DisasterType;
import com.terracore.disaster.Disasters;
import com.terracore.disaster.PlannedDisaster;
import com.terracore.food.FoodStorage;
import com.terracore.health.Thirst;
import com.terracore.season.SeasonPhase;
import com.terracore.season.Seasons;
import com.terracore.shelter.ShelterState;
import com.terracore.thermal.BodyState;
import com.terracore.thermal.BodyTemperature;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.WeatherData;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Efeitos dos multiplicadores de umidade e de precipitação. Mudam a config e o tempo, então cada teste tem o próprio lote. */
@ForEachTest(idPrefix = "humidity_rain_", groups = "climate")
public final class HumidityAndRainGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    private static final int VISITS = 400;
    private static final int PUDDLES = 40;
    private static final int RAIN_TIME = 6000;

    private HumidityAndRainGameTests() {
    }

    private static double bodyAt(ExtendedGameTestHelper helper, GameTestPlayer player, ResourceKey<Biome> biome, double celsius) {
        TestBiomes.set(helper, biome);
        BodyTemperature.set(player, BodyState.NORMAL);
        return BodyTemperature.update(player, celsius, ShelterState.NONE, 0, 3600).temperature();
    }

    @GameTest(batch = "climate_humid_heat")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O mesmo calor pesa mais na selva do que na planície, o frio não, e a config controla a diferença")
    static void humidHeat(DynamicTest test) {
        test.onGameTest(helper -> {
            var humidity = ServerConfig.INSTANCE.climate.humidityMultiplier;
            setUntilEnd(helper, humidity, 1.0);
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            double plains = bodyAt(helper, player, Biomes.PLAINS, 36);
            helper.assertTrue(bodyAt(helper, player, Biomes.JUNGLE, 36) > plains + 0.5, "a selva deveria parecer mais quente");
            helper.assertValueEqual(bodyAt(helper, player, Biomes.JUNGLE, 0), bodyAt(helper, player, Biomes.PLAINS, 0), "corpo no frio");
            humidity.set(0.0);
            helper.assertValueEqual(bodyAt(helper, player, Biomes.JUNGLE, 36), plains, "corpo na selva sem umidade");
            humidity.set(2.0);
            helper.assertTrue(bodyAt(helper, player, Biomes.PLAINS, 36) > plains + 0.5, "a planície úmida deveria parecer mais quente");
            helper.succeed();
        });
    }

    /** Hidratação perdida em cinco segundos. */
    private static void measureThirst(GameTestPlayer player, float[] lost, int index) {
        lost[index] = 15 - Thirst.of(player);
        Thirst.set(player, 15);
    }

    @GameTest(timeoutTicks = 400, batch = "climate_arid_thirst")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O ar seco dá mais sede")
    static void aridAirCausesThirst(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            Seasons.setPhase(server(helper), SeasonPhase.MID_SPRING);
            var humidity = ServerConfig.INSTANCE.climate.humidityMultiplier;
            setUntilEnd(helper, humidity, 1.0);
            TestBiomes.set(helper, Biomes.PLAINS);
            helper.setBlock(CENTER.below(), Blocks.STONE);
            GameTestPlayer player = TestPlayers.survivalAt(helper, CENTER);
            Thirst.set(player, 15);
            float[] lost = new float[2];
            helper.startSequence()
                    .thenIdle(100)
                    .thenExecute(() -> {
                        measureThirst(player, lost, 0);
                        humidity.set(0.0);
                    })
                    .thenIdle(100)
                    .thenExecute(() -> {
                        measureThirst(player, lost, 1);
                        helper.assertTrue(lost[0] > 0, "a sede não avançou");
                        helper.assertTrue(Math.abs(lost[1] / lost[0] - 1.25) < 0.05, "sede de " + lost[0] + " para " + lost[1]);
                    })
                    .thenSucceed();
        });
    }

    @GameTest(batch = "climate_humid_storage")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A comida guardada estraga mais depressa no ar úmido e mais devagar no seco")
    static void humidityChangesSpoilage(DynamicTest test) {
        test.onGameTest(helper -> {
            var humidity = ServerConfig.INSTANCE.climate.humidityMultiplier;
            setUntilEnd(helper, humidity, 1.0);
            TestBiomes.set(helper, Biomes.PLAINS);
            BlockPos chest = helper.absolutePos(CENTER);
            double normal = FoodStorage.placeAt(helper.getLevel(), chest).climate();
            humidity.set(5.0);
            helper.assertTrue(Math.abs(FoodStorage.placeAt(helper.getLevel(), chest).climate() / normal - 1.3) < 1e-6, "ritmo no ar saturado");
            humidity.set(0.0);
            helper.assertTrue(Math.abs(FoodStorage.placeAt(helper.getLevel(), chest).climate() / normal - 0.8) < 1e-6, "ritmo no ar seco");
            helper.succeed();
        });
    }

    /** Visitas até várias poças secarem, uma de cada vez. */
    private static int visitsToDry(ExtendedGameTestHelper helper) {
        int visits = 0;
        for (int i = 0; i < PUDDLES; i++) {
            helper.setBlock(CENTER, Blocks.WATER);
            for (int visit = 0; visit < VISITS && helper.getBlockState(CENTER).is(Blocks.WATER); visit++) {
                SurfaceGameTests.visit(helper, CENTER, SeasonPhase.MID_SUMMER, false, 1);
                visits++;
            }
        }
        return visits;
    }

    @GameTest(skyAccess = true, batch = "climate_humid_puddles")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "As poças secam mais devagar no ar úmido do que no seco")
    static void humidityChangesDrying(DynamicTest test) {
        test.onGameTest(helper -> {
            var humidity = ServerConfig.INSTANCE.climate.humidityMultiplier;
            setUntilEnd(helper, humidity, 0.0);
            TestBiomes.set(helper, Biomes.PLAINS);
            BlockPos.betweenClosed(0, 0, 0, 8, 1, 8).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
            int dry = visitsToDry(helper);
            humidity.set(5.0);
            int humid = visitsToDry(helper);
            helper.assertTrue(humid > 2 * dry, dry + " visitas no ar seco e " + humid + " no úmido");
            helper.succeed();
        });
    }

    @GameTest(timeoutTicks = 400, batch = "climate_rain_cycle")
    @EmptyTemplate
    @TestHolder(description = "A config de precipitação adianta a chuva, a prolonga ou a impede, sem encurtar a de um desastre")
    static void precipitationFrequency(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            MinecraftServer server = server(helper);
            GameRules rules = helper.getLevel().getGameRules();
            boolean advances = rules.get(GameRules.ADVANCE_WEATHER);
            rules.set(GameRules.ADVANCE_WEATHER, true, server);
            helper.addEndListener(success -> rules.set(GameRules.ADVANCE_WEATHER, advances, server));
            var frequency = ServerConfig.INSTANCE.climate.precipitationFrequencyMultiplier;
            setUntilEnd(helper, frequency, 4.0);
            WeatherData weather = server.getWeatherData();
            helper.startSequence()
                    // Um desastre de outro teste ainda segura a contagem por até um segundo depois de acabar.
                    .thenIdle(25)
                    .thenExecute(() -> server.setWeatherParameters(0, RAIN_TIME, false, false))
                    .thenIdle(100)
                    .thenExecute(() -> {
                        assertClose(helper, RAIN_TIME - weather.getRainTime(), 400, "ticks descontados até a chuva");
                        server.setWeatherParameters(0, RAIN_TIME, true, false);
                    })
                    .thenIdle(100)
                    .thenExecute(() -> {
                        assertClose(helper, RAIN_TIME - weather.getRainTime(), 50, "ticks descontados durante a chuva");
                        frequency.set(0.0);
                    })
                    .thenIdle(3)
                    .thenExecute(() -> {
                        helper.assertFalse(weather.isRaining(), "ainda chove com o multiplicador em zero");
                        Disasters.trigger(server, DisasterType.MONSOON);
                    })
                    .thenIdle(50)
                    .thenExecute(() -> helper.assertTrue(weather.isRaining(), "a monção iniciada por comando ficou sem chuva"))
                    .thenSucceed();
        });
    }

    private static void assertClose(ExtendedGameTestHelper helper, int actual, int expected, String name) {
        helper.assertTrue(Math.abs(actual - expected) <= expected / 10, name + ": " + actual + " em vez de " + expected);
    }

    private static Set<DisasterType> planned(MinecraftServer server) {
        return Disasters.planned(server).stream().map(PlannedDisaster::type).collect(Collectors.toSet());
    }

    @GameTest(timeoutTicks = 200, batch = "climate_rain_disasters")
    @EmptyTemplate
    @TestHolder(description = "A config de precipitação muda a duração e a previsão das monções e nevascas, e não a dos outros eventos")
    static void precipitationChangesDisasters(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            MinecraftServer server = server(helper);
            var disaster = ServerConfig.INSTANCE.disaster;
            var frequency = ServerConfig.INSTANCE.climate.precipitationFrequencyMultiplier;
            setUntilEnd(helper, frequency, 4.0);
            for (DisasterType type : List.of(DisasterType.MONSOON, DisasterType.BLIZZARD)) {
                ActiveDisaster active = Disasters.trigger(server, type);
                helper.assertValueEqual(active.endsAt() - active.startedAt(), 2L * disaster.event(type).durationTicks().getAsInt(), "duração de " + type);
            }
            for (DisasterType type : List.of(DisasterType.HEAT_WAVE, DisasterType.GALE)) {
                helper.assertValueEqual(Disasters.duration(type), disaster.event(type).durationTicks().getAsInt(), "duração de " + type);
            }
            Disasters.stop(server);
            frequency.set(0.0);
            setUntilEnd(helper, disaster.frequencyMultiplier, 1.0);
            helper.startSequence()
                    .thenIdle(3)
                    .thenExecute(() -> helper.assertValueEqual(planned(server), Set.of(DisasterType.HEAT_WAVE, DisasterType.GALE), "eventos previstos"))
                    .thenSucceed();
        });
    }
}
