package com.terracore.gametest;

import com.terracore.climate.Climate;
import com.terracore.climate.ExtremeWeather;
import com.terracore.climate.Wind;
import com.terracore.config.ServerConfig;
import com.terracore.disaster.ActiveDisaster;
import com.terracore.disaster.BarometerItem;
import com.terracore.disaster.DisasterContent;
import com.terracore.disaster.DisasterType;
import com.terracore.disaster.Disasters;
import com.terracore.disaster.LightningCondenserBlock;
import com.terracore.disaster.PlannedDisaster;
import com.terracore.disaster.WeatherStationBlock;
import com.terracore.disaster.Wildfire;
import com.terracore.mixin.ServerLevelInvoker;
import com.terracore.season.SeasonDate;
import com.terracore.season.SeasonPhase;
import com.terracore.season.Seasons;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/**
 * Desastres e equipamentos de clima no servidor em execução. Um desastre vale para o mundo inteiro, então cada teste que
 * começa um roda no próprio lote e devolve o tempo, a data e a config ao terminar.
 */
@ForEachTest(idPrefix = "disaster_", groups = "disaster")
public final class DisasterGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    /** Os eventos chegam à força total em 600 ticks. */
    static final int FULL_STRENGTH = 610;

    private DisasterGameTests() {
    }

    static MinecraftServer server(ExtendedGameTestHelper helper) {
        return helper.getLevel().getServer();
    }

    private static void run(ExtendedGameTestHelper helper, String command) {
        server(helper).getCommands().performPrefixedCommand(server(helper).createCommandSourceStack(), command);
    }

    static <T> void setUntilEnd(ExtendedGameTestHelper helper, ModConfigSpec.ConfigValue<T> option, T value) {
        T original = option.get();
        option.set(value);
        helper.addEndListener(success -> option.set(original));
    }

    static void restoreWorldAtEnd(ExtendedGameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        SeasonDate date = Seasons.date(server);
        long clock = Seasons.clockTicks(server);
        helper.addEndListener(success -> {
            Disasters.stop(server);
            server.setWeatherParameters(0, 0, false, false);
            level.setRainLevel(0);
            level.setThunderLevel(0);
            setClock(server, clock);
            Seasons.setDayOfYear(server, date.dayOfYear());
        });
    }

    static void setClock(MinecraftServer server, long ticks) {
        var overworld = server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
        server.clockManager().setTotalTicks(overworld, ticks);
    }

    private static Optional<DisasterType> active(ExtendedGameTestHelper helper) {
        return Disasters.get(helper.getLevel()).active().map(ActiveDisaster::type);
    }

    static void floor(ExtendedGameTestHelper helper, Block block) {
        BlockPos.betweenClosed(0, 0, 0, 8, 0, 8).forEach(pos -> helper.setBlock(pos, block));
    }

    private static LightningBolt strike(ExtendedGameTestHelper helper, BlockPos absoluteTarget) {
        LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(helper.getLevel(), EntitySpawnReason.EVENT);
        bolt.snapTo(Vec3.atBottomCenterOf(absoluteTarget));
        bolt.setVisualOnly(true);
        helper.getLevel().addFreshEntity(bolt);
        return bolt;
    }

    /** Ele atrai raios de longe, então não pode sobrar para os testes seguintes. */
    private static void placeCondenser(ExtendedGameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, DisasterContent.LIGHTNING_CONDENSER.get());
        helper.addEndListener(success -> helper.setBlock(pos, Blocks.AIR));
    }

    static int comparator(ExtendedGameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos), Direction.NORTH);
    }

    @GameTest(batch = "disaster_commands")
    @EmptyTemplate
    @TestHolder(description = "Os comandos iniciam e encerram cada desastre, impõem o tempo dele e devolvem o anterior")
    static void commands(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            var weather = server(helper).getWeatherData();
            for (DisasterType type : DisasterType.values()) {
                run(helper, "terracore disaster trigger " + type.getSerializedName());
                helper.assertValueEqual(active(helper), Optional.of(type), "desastre em andamento");
                helper.assertValueEqual(weather.isThundering(), type == DisasterType.MONSOON, "tempestade em " + type);
                helper.assertValueEqual(weather.isRaining(), type == DisasterType.MONSOON || type == DisasterType.BLIZZARD, "chuva em " + type);
                run(helper, "terracore disaster list");
                run(helper, "terracore forecast");
                run(helper, "terracore disaster stop");
                helper.assertValueEqual(active(helper), Optional.empty(), "desastre depois de encerrado");
                helper.assertFalse(weather.isRaining() || weather.isThundering(), "o tempo anterior não voltou depois de " + type);
            }
            server(helper).setWeatherParameters(0, 6000, true, false);
            run(helper, "terracore disaster trigger heat_wave");
            helper.assertFalse(weather.isRaining(), "a onda de calor deve abrir o céu");
            run(helper, "terracore disaster stop");
            helper.assertTrue(weather.isRaining(), "a chuva de antes deve voltar");
            helper.succeed();
        });
    }

    @GameTest(timeoutTicks = 400, batch = "disaster_config")
    @EmptyTemplate
    @TestHolder(description = "Um tipo desligado não começa por comando, a duração segue a config e desligar o módulo encerra o evento")
    static void config(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            var config = ServerConfig.INSTANCE.disaster;
            setUntilEnd(helper, config.event(DisasterType.GALE).enabled(), false);
            setUntilEnd(helper, config.event(DisasterType.MONSOON).durationTicks(), 200);
            setUntilEnd(helper, config.enabled, true);
            run(helper, "terracore disaster trigger gale");
            helper.assertValueEqual(active(helper), Optional.empty(), "desastre de tipo desligado");
            run(helper, "terracore disaster trigger monsoon");
            helper.startSequence()
                    .thenIdle(190)
                    .thenExecute(() -> helper.assertValueEqual(active(helper), Optional.of(DisasterType.MONSOON), "antes do fim"))
                    .thenIdle(12)
                    .thenExecute(() -> {
                        helper.assertValueEqual(active(helper), Optional.empty(), "depois da duração");
                        helper.assertFalse(server(helper).getWeatherData().isRaining(), "a chuva não parou com a monção");
                        run(helper, "terracore disaster trigger heat_wave");
                        config.enabled.set(false);
                    })
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertValueEqual(active(helper), Optional.empty(), "com o módulo desligado");
                        helper.assertValueEqual(ExtremeWeather.get(helper.getLevel()).celsius(), 0.0, "anomalia com o módulo desligado");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 400, batch = "disaster_forecast")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Um evento natural é previsto com dois dias, a estação e o barômetro o anunciam, e ele começa na hora marcada")
    static void forecast(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            setUntilEnd(helper, ServerConfig.INSTANCE.disaster.frequencyMultiplier, 1.0);
            MinecraftServer server = server(helper);
            BlockPos covered = new BlockPos(1, 1, 1);
            helper.setBlock(CENTER, DisasterContent.WEATHER_STATION.get());
            helper.setBlock(covered, DisasterContent.WEATHER_STATION.get());
            helper.setBlock(covered.above(2), Blocks.GLASS);
            PlannedDisaster[] next = new PlannedDisaster[1];
            helper.startSequence()
                    .thenIdle(25)
                    .thenExecute(() -> {
                        List<PlannedDisaster> planned = Disasters.planned(server);
                        helper.assertValueEqual(planned.size(), 3, "eventos na fila");
                        next[0] = planned.getFirst();
                        helper.assertTrue(next[0].startsAt() - Seasons.clockTicks(server) >= 47000, "previsão sem antecedência");
                        setClock(server, next[0].startsAt() - 49000);
                    })
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertValueEqual(helper.getBlockState(CENTER).getValue(WeatherStationBlock.POWER), 0, "sinal antes do prazo");
                        setClock(server, next[0].startsAt() - 47500);
                    })
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertValueEqual(Disasters.forecast(server, Disasters.forecastHorizon()), List.of(next[0]), "previsão");
                        helper.assertValueEqual(helper.getBlockState(CENTER).getValue(WeatherStationBlock.POWER), 1, "sinal a dois dias");
                        helper.assertValueEqual(comparator(helper, CENTER), next[0].type().ordinal() + 1, "comparador");
                        helper.assertValueEqual(BarometerItem.read(helper.getLevel()).trend(), BarometerItem.Trend.STEADY, "barômetro a dois dias");
                        setClock(server, next[0].startsAt() - 2000);
                    })
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertTrue(helper.getBlockState(CENTER).getValue(WeatherStationBlock.POWER) >= 13, "o sinal deve crescer");
                        helper.assertValueEqual(helper.getBlockState(covered).getValue(WeatherStationBlock.POWER), 0, "sinal debaixo de um teto");
                        helper.assertValueEqual(BarometerItem.read(helper.getLevel()).trend(),
                                next[0].type() == DisasterType.HEAT_WAVE ? BarometerItem.Trend.RISING : BarometerItem.Trend.FALLING, "barômetro a duas horas");
                        helper.assertValueEqual(Disasters.get(helper.getLevel()).warning(), Optional.empty(), "aviso cedo demais");
                        setClock(server, next[0].startsAt() - 60);
                    })
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertValueEqual(active(helper), Optional.empty(), "o evento começou cedo demais");
                        helper.assertValueEqual(Disasters.get(helper.getLevel()).warning(), Optional.of(next[0].type()), "aviso aos jogadores");
                    })
                    .thenWaitUntil(() -> helper.assertValueEqual(active(helper), Optional.of(next[0].type()), "evento na hora marcada"))
                    .thenIdle(25)
                    .thenExecute(() -> {
                        helper.assertValueEqual(helper.getBlockState(CENTER).getValue(WeatherStationBlock.POWER), 15, "sinal durante o evento");
                        helper.assertFalse(Disasters.planned(server).contains(next[0]), "o evento iniciado deve sair da fila");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(batch = "disaster_sleep")
    @EmptyTemplate
    @TestHolder(description = "Uma noite dormida encurta o evento e o tempo do evento continua imposto")
    static void sleepingShortensTheEvent(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            MinecraftServer server = server(helper);
            long[] before = new long[1];
            setClock(server, Seasons.clockTicks(server) + 5000);
            ActiveDisaster started = Disasters.trigger(server, DisasterType.MONSOON);
            helper.startSequence()
                    .thenIdle(2)
                    .thenExecute(() -> {
                        helper.assertValueEqual(Disasters.current().orElseThrow(), started, "evento iniciado logo depois de um salto do relógio");
                        before[0] = Disasters.current().orElseThrow().endsAt();
                        setClock(server, Seasons.clockTicks(server) + 9000);
                        // Acordar limpa o tempo no jogo.
                        server.setWeatherParameters(0, 0, false, false);
                    })
                    .thenIdle(22)
                    .thenExecute(() -> {
                        long shortened = before[0] - Disasters.current().orElseThrow().endsAt();
                        helper.assertTrue(shortened >= 9000 && shortened < 9100, "o evento encurtou " + shortened + " ticks");
                        helper.assertTrue(server.getWeatherData().isThundering(), "a tempestade deve voltar");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 47000, batch = "disaster_monsoon")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Durante a monção caem raios perto dos jogadores, e o condensador os recebe e guarda a carga")
    static void monsoonChargesTheCondenser(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            setUntilEnd(helper, ServerConfig.INSTANCE.disaster.lightningFrequencyMultiplier, 10.0);
            // Só valem os raios sorteados em chunks ativos, que são poucos aqui: a monção precisa durar o teste inteiro.
            setUntilEnd(helper, ServerConfig.INSTANCE.disaster.event(DisasterType.MONSOON).durationTicks(), 48000);
            TestBiomes.set(helper, Biomes.PLAINS);
            Seasons.setPhase(server(helper), SeasonPhase.MID_SPRING);
            placeCondenser(helper, CENTER);
            // No modo de sobrevivência ele morreria de frio na chuva, e sem testemunhas não caem raios.
            TestPlayers.survivalAt(helper, new BlockPos(1, 1, 1)).setGameMode(GameType.CREATIVE);
            Disasters.trigger(server(helper), DisasterType.MONSOON);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(CENTER).getValue(LightningCondenserBlock.CHARGE) >= 2, "sem carga"))
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, batch = "disaster_condenser_range")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O condensador vence um para-raios mais próximo e alcança mais longe; com o módulo desligado, é um para-raios comum")
    static void condenserRange(DynamicTest test) {
        test.onGameTest(helper -> {
            var config = ServerConfig.INSTANCE.disaster;
            setUntilEnd(helper, config.enabled, true);
            setUntilEnd(helper, config.lightningCondenserRadius, 192);
            BlockPos rod = new BlockPos(0, 1, 0);
            BlockPos condenser = new BlockPos(8, 1, 8);
            helper.setBlock(rod, Blocks.LIGHTNING_ROD.weathering().unaffected());
            placeCondenser(helper, condenser);
            BlockPos strike = helper.absolutePos(rod);
            helper.assertValueEqual(target(helper, strike), helper.absolutePos(condenser.above()), "alvo com o condensador");
            helper.assertValueEqual(target(helper, helper.absolutePos(condenser).east(150)), helper.absolutePos(condenser.above()), "alvo a 150 blocos");
            config.lightningCondenserRadius.set(100);
            helper.assertFalse(target(helper, helper.absolutePos(condenser).east(150)).equals(helper.absolutePos(condenser.above())), "alvo fora do alcance da config");
            config.enabled.set(false);
            helper.assertValueEqual(target(helper, strike), helper.absolutePos(rod.above()), "alvo com o módulo desligado");
            helper.succeed();
        });
    }

    private static BlockPos target(ExtendedGameTestHelper helper, BlockPos strike) {
        return ((ServerLevelInvoker) helper.getLevel()).terracore$findLightningTargetAround(strike);
    }

    @GameTest(skyAccess = true, timeoutTicks = 400)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Cada raio vale uma carga, até cinco; o comparador a lê e um clique a troca por drops")
    static void condenserHarvest(DynamicTest test) {
        test.onGameTest(helper -> {
            floor(helper, Blocks.STONE);
            placeCondenser(helper, CENTER);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(1, 1, 1));
            helper.startSequence()
                    .thenExecute(() -> strike(helper, helper.absolutePos(CENTER.above())))
                    .thenIdle(3)
                    .thenExecute(() -> {
                        BlockState state = helper.getBlockState(CENTER);
                        helper.assertValueEqual(state.getValue(LightningCondenserBlock.CHARGE), 1, "carga de um raio");
                        helper.assertTrue(state.getValue(LightningRodBlock.POWERED), "deve emitir sinal como um para-raios");
                    })
                    .thenIdle(12)
                    .thenExecute(() -> {
                        BlockState state = helper.getBlockState(CENTER);
                        helper.assertFalse(state.getValue(LightningRodBlock.POWERED), "o sinal deve acabar");
                        helper.assertValueEqual(state.getValue(LightningCondenserBlock.CHARGE), 1, "a carga deve ficar");
                        for (int i = 0; i < 6; i++) {
                            BlockState current = helper.getBlockState(CENTER);
                            ((LightningRodBlock) current.getBlock()).onLightningStrike(current, helper.getLevel(), helper.absolutePos(CENTER));
                        }
                        helper.assertValueEqual(comparator(helper, CENTER), 15, "comparador com carga cheia");
                        helper.useBlock(CENTER, player);
                        helper.assertValueEqual(helper.getBlockState(CENTER).getValue(LightningCondenserBlock.CHARGE), 0, "carga depois da colheita");
                        List<ItemEntity> drops = helper.getEntities(EntityTypes.ITEM, CENTER, 3);
                        int count = drops.stream().mapToInt(drop -> drop.getItem().getCount()).sum();
                        helper.assertTrue(count >= 5, "cinco cargas renderam " + count + " itens");
                        helper.useBlock(CENTER, player);
                        int after = helper.getEntities(EntityTypes.ITEM, CENTER, 3).stream().mapToInt(drop -> drop.getItem().getCount()).sum();
                        helper.assertValueEqual(after, count, "itens ao clicar sem carga");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 1000, batch = "disaster_heat_wave")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A onda de calor esquenta o ar, resseca o solo exposto e pode incendiar a vegetação seca, mas poupa a estufa")
    static void heatWave(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            setUntilEnd(helper, ServerConfig.INSTANCE.disaster.blockDamageEnabled, false);
            setUntilEnd(helper, ServerConfig.INSTANCE.agriculture.irrigationRadius, 4);
            TestBiomes.set(helper, Biomes.PLAINS);
            Seasons.setPhase(server(helper), SeasonPhase.MID_SUMMER);
            ServerLevel level = helper.getLevel();
            BlockPos dry = new BlockPos(1, 1, 1);
            BlockPos covered = new BlockPos(7, 1, 1);
            BlockPos irrigated = new BlockPos(1, 1, 7);
            BlockPos grass = new BlockPos(7, 2, 7);
            floor(helper, Blocks.DIRT);
            helper.setBlock(covered.above(2), Blocks.GLASS);
            helper.setBlock(grass.below(), Blocks.GRASS_BLOCK);
            helper.setBlock(grass, Blocks.SHORT_GRASS);
            BlockPos air = helper.absolutePos(new BlockPos(4, 2, 4));
            double normal = Climate.airTemperature(level, air);
            helper.assertFalse(Wildfire.ignite(level, helper.absolutePos(grass)), "não há incêndio sem seca");
            // A regra de jogo do fogo só o deixa se espalhar perto de jogadores.
            TestPlayers.survivalAt(helper, new BlockPos(4, 1, 1));
            Disasters.trigger(server(helper), DisasterType.HEAT_WAVE);
            helper.startSequence()
                    .thenIdle(FULL_STRENGTH)
                    .thenExecute(() -> {
                        double warming = Climate.airTemperature(level, air) - normal;
                        helper.assertTrue(warming > 8 && warming < 18, "o ar esquentou " + warming + " °C");
                        // Posta só agora, porque durante a espera ela escorreria por todo o cenário.
                        helper.setBlock(irrigated.east(3), Blocks.WATER);
                        BlockState moist = Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7);
                        for (BlockPos pos : List.of(dry, covered, irrigated)) {
                            helper.setBlock(pos, moist);
                            helper.getBlockState(pos).randomTick(level, helper.absolutePos(pos), level.getRandom());
                        }
                        helper.assertValueEqual(moisture(helper, dry), 4, "umidade do solo exposto");
                        helper.assertValueEqual(moisture(helper, covered), 6, "umidade sob o vidro");
                        helper.assertTrue(moisture(helper, irrigated) < 7, "a água distante não deve bastar na seca");
                        helper.setBlock(irrigated.east(3), Blocks.AIR);
                    })
                    .thenExecute(() -> {
                        helper.assertFalse(Wildfire.ignite(level, helper.absolutePos(grass)), "danos a blocos desligados");
                        ServerConfig.INSTANCE.disaster.blockDamageEnabled.set(true);
                        helper.assertTrue(Wildfire.ignite(level, helper.absolutePos(grass)), "a grama seca não pegou fogo");
                        helper.assertBlockPresent(Blocks.FIRE, grass);
                        helper.setBlock(grass, Blocks.AIR);
                        helper.assertFalse(Wildfire.ignite(level, helper.absolutePos(new BlockPos(4, 1, 4))), "terra nua não pega fogo");
                    })
                    .thenSucceed();
        });
    }

    private static int moisture(ExtendedGameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(FarmlandBlock.MOISTURE);
    }

    @GameTest(skyAccess = true, timeoutTicks = 1000, batch = "disaster_gale")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O vendaval empurra na direção do vento o que está exposto, e não o que está debaixo de um teto")
    static void galePushesExposedEntities(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            floor(helper, Blocks.STONE);
            BlockPos.betweenClosed(0, 4, 0, 8, 4, 3).forEach(pos -> helper.setBlock(pos, Blocks.GLASS));
            Disasters.trigger(server(helper), DisasterType.GALE);
            Entity[] entities = new Entity[6];
            helper.startSequence()
                    .thenIdle(FULL_STRENGTH)
                    .thenExecute(() -> {
                        // Só no centro as paredes invisíveis do teste ficam longe demais para servir de quebra-vento.
                        entities[0] = drop(helper, new Vec3(4.5, 1, 4.5));
                        entities[1] = drop(helper, new Vec3(4.5, 1, 1.5));
                        entities[2] = shootUp(helper, new Vec3(4.5, 3, 4.5));
                        entities[3] = helper.spawnWithNoFreeWill(EntityTypes.PIG, CENTER);
                        entities[4] = drop(helper, new Vec3(1, 1, 4.5));
                        entities[5] = drop(helper, new Vec3(8, 1, 4.5));
                    })
                    .thenIdle(6)
                    .thenExecute(() -> {
                        Wind wind = ExtremeWeather.get(helper.getLevel()).wind();
                        helper.assertTrue(wind.speed() > 0.7, "vento fraco: " + wind.speed());
                        helper.assertTrue(along(entities[0], wind) > 0.02, "o item exposto não foi empurrado: " + along(entities[0], wind));
                        helper.assertTrue(along(entities[2], wind) > 0.02, "a flecha não foi desviada: " + along(entities[2], wind));
                        helper.assertTrue(along(entities[3], wind) > 0.005, "o porco não foi empurrado: " + along(entities[3], wind));
                        helper.assertTrue(Math.abs(along(entities[1], wind)) < 1e-6, "o item abrigado foi empurrado: " + along(entities[1], wind));
                        double behindWall = Math.min(along(entities[4], wind), along(entities[5], wind));
                        if (Math.abs(wind.directionX()) > 0.5) {
                            helper.assertTrue(behindWall < along(entities[0], wind) / 2, "a parede não protegeu do vento: " + behindWall);
                        }
                    })
                    .thenSucceed();
        });
    }

    private static ItemEntity drop(ExtendedGameTestHelper helper, Vec3 relative) {
        Vec3 pos = helper.absoluteVec(relative);
        ItemEntity item = new ItemEntity(helper.getLevel(), pos.x, pos.y, pos.z, new ItemStack(Items.FEATHER), 0, 0, 0);
        helper.getLevel().addFreshEntity(item);
        return item;
    }

    private static Arrow shootUp(ExtendedGameTestHelper helper, Vec3 relative) {
        Vec3 pos = helper.absoluteVec(relative);
        Arrow arrow = new Arrow(helper.getLevel(), pos.x, pos.y, pos.z, new ItemStack(Items.ARROW), null);
        arrow.setDeltaMovement(0, 1.5, 0);
        helper.getLevel().addFreshEntity(arrow);
        return arrow;
    }

    /** Velocidade na direção do vento. */
    private static double along(Entity entity, Wind wind) {
        return entity.getDeltaMovement().x * wind.directionX() + entity.getDeltaMovement().z * wind.directionZ();
    }

    @GameTest(skyAccess = true, timeoutTicks = 12000, batch = "disaster_blizzard")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A nevasca esfria o ar e acumula várias camadas de neve em volta do jogador, mas não debaixo de um teto")
    static void blizzardPilesUpSnow(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            TestBiomes.set(helper, Biomes.PLAINS);
            Seasons.setPhase(server(helper), SeasonPhase.MID_WINTER);
            floor(helper, Blocks.STONE);
            BlockPos covered = new BlockPos(1, 1, 1);
            helper.setBlock(covered.above(2), Blocks.STONE);
            TestPlayers.survivalAt(helper, new BlockPos(8, 1, 8));
            ServerLevel level = helper.getLevel();
            BlockPos air = helper.absolutePos(CENTER.above(3));
            double normal = Climate.airTemperature(level, air);
            Disasters.trigger(server(helper), DisasterType.BLIZZARD);
            helper.startSequence()
                    .thenIdle(FULL_STRENGTH)
                    .thenExecute(() -> {
                        double cooling = normal - Climate.airTemperature(level, air);
                        helper.assertTrue(cooling > 10, "o ar só esfriou " + cooling + " °C");
                        helper.assertValueEqual(level.precipitationAt(air), Biome.Precipitation.SNOW, "precipitação");
                    })
                    .thenWaitUntil(() -> helper.assertTrue(layers(helper, CENTER) >= 4, "camadas de neve: " + layers(helper, CENTER)))
                    .thenExecute(() -> helper.assertValueEqual(layers(helper, covered), 0, "neve debaixo do teto"))
                    .thenSucceed();
        });
    }

    static int layers(ExtendedGameTestHelper helper, BlockPos pos) {
        BlockState state = helper.getBlockState(pos);
        return state.is(Blocks.SNOW) ? state.getValue(SnowLayerBlock.LAYERS) : 0;
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Esquis e botas aceleram em neve e gelo, os esquis atrapalham fora deles, e nenhum afunda na neve fofa")
    static void snowGear(DynamicTest test) {
        test.onGameTest(helper -> {
            floor(helper, Blocks.STONE);
            BlockPos.betweenClosed(0, 0, 0, 3, 0, 8).forEach(pos -> helper.setBlock(pos, Blocks.SNOW_BLOCK));
            BlockPos snow = new BlockPos(1, 1, 4);
            BlockPos stone = new BlockPos(7, 1, 4);
            GameTestPlayer player = TestPlayers.survivalAt(helper, snow);
            player.setOnGround(true);
            double normal = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
            helper.startSequence()
                    .thenExecute(() -> player.setItemSlot(EquipmentSlot.FEET, new ItemStack(DisasterContent.SKIS.get())))
                    .thenIdle(5)
                    .thenExecute(() -> assertSpeed(helper, player, normal * 1.6, "esquis na neve"))
                    .thenExecute(() -> moveTo(helper, player, stone))
                    .thenIdle(5)
                    .thenExecute(() -> assertSpeed(helper, player, normal * 0.7, "esquis na pedra"))
                    .thenExecute(() -> player.setItemSlot(EquipmentSlot.FEET, new ItemStack(DisasterContent.SNOW_BOOTS.get())))
                    .thenIdle(5)
                    .thenExecute(() -> assertSpeed(helper, player, normal, "botas na pedra"))
                    .thenExecute(() -> moveTo(helper, player, snow))
                    .thenIdle(5)
                    .thenExecute(() -> {
                        assertSpeed(helper, player, normal * 1.25, "botas na neve");
                        helper.assertTrue(player.getItemBySlot(EquipmentSlot.FEET).canWalkOnPowderedSnow(player), "as botas afundam na neve fofa");
                        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
                    })
                    .thenIdle(5)
                    .thenExecute(() -> assertSpeed(helper, player, normal, "descalço"))
                    .thenSucceed();
        });
    }

    private static void moveTo(ExtendedGameTestHelper helper, GameTestPlayer player, BlockPos pos) {
        Vec3 feet = Vec3.atBottomCenterOf(helper.absolutePos(pos));
        player.setPos(feet.x, feet.y, feet.z);
        player.setOnGround(true);
    }

    private static void assertSpeed(ExtendedGameTestHelper helper, GameTestPlayer player, double expected, String what) {
        double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(Math.abs(speed - expected) < 1e-4, what + ": esperado " + expected + ", obtido " + speed);
    }

    @GameTest
    @EmptyTemplate
    @TestHolder(description = "O condensador está registrado como ponto de interesse em todos os estados")
    static void condenserIsAPointOfInterest(DynamicTest test) {
        test.onGameTest(helper -> {
            var type = helper.getLevel().registryAccess().lookupOrThrow(Registries.POINT_OF_INTEREST_TYPE).getOrThrow(DisasterContent.CONDENSER_POI);
            for (BlockState state : DisasterContent.LIGHTNING_CONDENSER.get().getStateDefinition().getPossibleStates()) {
                helper.assertTrue(type.value().is(state), "estado sem ponto de interesse: " + state);
            }
            helper.succeed();
        });
    }
}
