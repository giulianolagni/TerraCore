package com.terracore.gametest;

import static com.terracore.gametest.DisasterGameTests.floor;
import static com.terracore.gametest.DisasterGameTests.restoreWorldAtEnd;
import static com.terracore.gametest.DisasterGameTests.server;
import static com.terracore.gametest.DisasterGameTests.setUntilEnd;

import com.terracore.agriculture.Soils;
import com.terracore.climate.Climate;
import com.terracore.config.ServerConfig;
import com.terracore.ecology.FloraContent;
import com.terracore.ecology.SeasonalPlantBlock;
import com.terracore.ecology.WildRegrowth;
import com.terracore.ecology.Wildlife;
import com.terracore.ecology.WildlifeMath;
import com.terracore.season.SeasonPhase;
import com.terracore.season.Seasons;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;
import net.neoforged.testframework.gametest.GameTestPlayer;

/** Caça, comportamento da fauna e plantas silvestres. Quase todos mudam a estação ou o tempo e rodam em lotes próprios. */
@ForEachTest(idPrefix = "ecology_", groups = "ecology")
public final class EcologyGameTests {
    private static final String SIZE = "9x5x9";
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    private static final int RANDOM_TICKS = 4000;

    private EcologyGameTests() {
    }

    private static <T extends Mob> T spawn(ExtendedGameTestHelper helper, EntityType<T> type, BlockPos pos, EntitySpawnReason reason) {
        ServerLevel level = helper.getLevel();
        T mob = type.create(level, reason);
        mob.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(pos)));
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, null);
        level.addFreshEntity(mob);
        helper.addEndListener(success -> mob.discard());
        return mob;
    }

    private static double pressure(ExtendedGameTestHelper helper) {
        return Wildlife.pressure(helper.getLevel(), helper.absolutePos(CENTER));
    }

    private static void setPressure(ExtendedGameTestHelper helper, double pressure) {
        Wildlife.setPressure(helper.getLevel(), helper.absolutePos(CENTER), pressure);
    }

    @GameTest(batch = "ecology_hunting")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Só o abate de animais selvagens por um jogador pesa na região; rebanho, animal domado e outras mortes não")
    static void hunting(DynamicTest test) {
        test.onGameTest(helper -> {
            helper.addEndListener(success -> setPressure(helper, 0));
            setPressure(helper, 0);
            ServerLevel level = helper.getLevel();
            GameTestPlayer hunter = TestPlayers.survivalAt(helper, new BlockPos(1, 1, 1));
            var arrow = level.damageSources().playerAttack(hunter);

            spawn(helper, EntityTypes.COW, CENTER, EntitySpawnReason.NATURAL).hurtServer(level, arrow, 1000);
            helper.assertValueEqual(pressure(helper), 1.0, "pressão depois de um animal selvagem");
            spawn(helper, EntityTypes.SHEEP, CENTER, EntitySpawnReason.CHUNK_GENERATION).hurtServer(level, arrow, 1000);
            helper.assertValueEqual(pressure(helper), 2.0, "pressão depois de um animal nascido com o terreno");

            spawn(helper, EntityTypes.COW, CENTER, EntitySpawnReason.BREEDING).hurtServer(level, arrow, 1000);
            spawn(helper, EntityTypes.ZOMBIE, CENTER, EntitySpawnReason.NATURAL).hurtServer(level, arrow, 1000);
            spawn(helper, EntityTypes.PIG, CENTER, EntitySpawnReason.NATURAL).hurtServer(level, level.damageSources().generic(), 1000);
            Wolf pet = spawn(helper, EntityTypes.WOLF, CENTER, EntitySpawnReason.NATURAL);
            pet.tame(hunter);
            pet.hurtServer(level, arrow, 1000);
            helper.assertValueEqual(pressure(helper), 2.0, "pressão depois do que não é caça");

            setUntilEnd(helper, ServerConfig.INSTANCE.ecology.huntingPressureEnabled, true);
            ServerConfig.INSTANCE.ecology.huntingPressureEnabled.set(false);
            helper.assertValueEqual(pressure(helper), 0.0, "pressão com a opção desligada");
            helper.succeed();
        });
    }

    private static long spawnsAllowed(ExtendedGameTestHelper helper, EntitySpawnReason reason, int tries) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(CENTER);
        return IntStream.range(0, tries).filter(i -> SpawnPlacements.checkSpawnRules(EntityTypes.COW, level, reason, pos, level.getRandom())).count();
    }

    @GameTest(batch = "ecology_recovery")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A região esgotada para de gerar animais, continua assim no inverno e se recupera na primavera")
    static void recovery(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            helper.addEndListener(success -> setPressure(helper, 0));
            var server = server(helper);
            floor(helper, Blocks.GRASS_BLOCK);
            helper.setBlock(new BlockPos(4, 3, 4), Blocks.GLOWSTONE);
            Seasons.setPhase(server, SeasonPhase.EARLY_SUMMER);
            setPressure(helper, 0);
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertValueEqual(spawnsAllowed(helper, EntitySpawnReason.NATURAL, 100), 100L, "surgimentos sem caça"))
                    .thenExecute(() -> {
                        setPressure(helper, 10);
                        long half = spawnsAllowed(helper, EntitySpawnReason.NATURAL, 1000);
                        helper.assertTrue(half > 400 && half < 600, "surgimentos com metade da população: " + half);
                        setPressure(helper, WildlifeMath.MAX_PRESSURE);
                        helper.assertValueEqual(spawnsAllowed(helper, EntitySpawnReason.NATURAL, 200), 0L, "surgimentos na região esgotada");
                        helper.assertValueEqual(spawnsAllowed(helper, EntitySpawnReason.SPAWNER, 100), 100L, "outras origens não mudam");

                        Seasons.setPhase(server, SeasonPhase.LATE_WINTER);
                        helper.assertValueEqual(pressure(helper), WildlifeMath.MAX_PRESSURE, "pressão no fim do inverno");
                        Seasons.setPhase(server, SeasonPhase.EARLY_SPRING);
                        helper.assertValueEqual(pressure(helper), WildlifeMath.MAX_PRESSURE, "pressão ao voltar o calendário");
                        Seasons.setPhase(server, SeasonPhase.LATE_SPRING);
                        double late = pressure(helper);
                        helper.assertTrue(late > 0 && late < WildlifeMath.MAX_PRESSURE / 2, "pressão no fim da primavera: " + late);
                        Seasons.setPhase(server, SeasonPhase.EARLY_SUMMER);
                        // O calendário entrou na primavera algumas horas depois do começo, então pode sobrar um resto sem efeito.
                        helper.assertTrue(pressure(helper) < 1, "pressão depois da primavera: " + pressure(helper));
                        helper.assertValueEqual(spawnsAllowed(helper, EntitySpawnReason.NATURAL, 100), 100L, "surgimentos depois da primavera");
                    })
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 900, batch = "ecology_storm")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Na tempestade a vaca vai para debaixo do telhado e fica lá até o tempo abrir")
    static void stormShelter(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            TestBiomes.set(helper, Biomes.PLAINS);
            floor(helper, Blocks.GRASS_BLOCK);
            BlockPos.betweenClosed(6, 4, 0, 8, 4, 8).forEach(pos -> helper.setBlock(pos, Blocks.OAK_PLANKS));
            Cow cow = spawn(helper, EntityTypes.COW, new BlockPos(1, 1, 4), EntitySpawnReason.NATURAL);
            ServerLevel level = helper.getLevel();
            Runnable covered = () -> helper.assertFalse(Climate.isUnderOpenSky(level, cow.blockPosition()), "a vaca está na chuva");
            server(helper).setWeatherParameters(0, 6000, true, true);
            level.setRainLevel(1);
            level.setThunderLevel(1);
            var sequence = helper.startSequence().thenWaitUntil(covered);
            for (int check = 0; check < 10; check++) {
                sequence.thenIdle(20).thenExecute(covered);
            }
            sequence.thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 1200, batch = "ecology_wolves")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "No inverno rigoroso a matilha avisa antes de atacar o intruso; no verão, ou com um osso na mão, ela o ignora")
    static void winterWolves(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            helper.requireDifficulty(Difficulty.NORMAL);
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            floor(helper, Blocks.GRASS_BLOCK);
            var server = server(helper);
            Seasons.setPhase(server, SeasonPhase.MID_SUMMER);
            GameTestPlayer intruder = TestPlayers.survivalAt(helper, new BlockPos(1, 1, 1));
            List<Wolf> pack = List.of(spawn(helper, EntityTypes.WOLF, new BlockPos(6, 1, 6), EntitySpawnReason.NATURAL),
                    spawn(helper, EntityTypes.WOLF, new BlockPos(7, 1, 5), EntitySpawnReason.NATURAL));
            Runnable calm = () -> pack.forEach(wolf -> helper.assertTrue(wolf.getTarget() == null && !wolf.isAngry(), "lobo hostil sem motivo"));
            boolean[] warned = {false};
            helper.startSequence()
                    .thenIdle(200)
                    .thenExecute(calm)
                    .thenExecute(() -> {
                        intruder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE));
                        Seasons.setPhase(server, SeasonPhase.MID_WINTER);
                    })
                    .thenIdle(200)
                    .thenExecute(calm)
                    .thenExecute(() -> intruder.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY))
                    .thenWaitUntil(() -> helper.assertTrue(pack.stream().anyMatch(Wolf::isAngry), "nenhum lobo rosnou"))
                    .thenExecute(() -> warned[0] = pack.stream().allMatch(wolf -> wolf.getTarget() == null))
                    .thenWaitUntil(() -> helper.assertTrue(pack.stream().anyMatch(wolf -> wolf.getTarget() == intruder), "a matilha não atacou"))
                    .thenExecute(() -> {
                        helper.assertTrue(warned[0], "atacou sem avisar");
                        intruder.setPos(intruder.getX() + 40, intruder.getY(), intruder.getZ());
                    })
                    .thenWaitUntil(() -> calm.run())
                    .thenSucceed();
        });
    }

    @GameTest(skyAccess = true, timeoutTicks = 500, batch = "ecology_lone_wolf")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Um lobo sozinho não defende território, nem no inverno rigoroso")
    static void loneWolf(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            helper.requireDifficulty(Difficulty.NORMAL);
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            floor(helper, Blocks.GRASS_BLOCK);
            Seasons.setPhase(server(helper), SeasonPhase.MID_WINTER);
            TestPlayers.survivalAt(helper, new BlockPos(1, 1, 1));
            Wolf wolf = spawn(helper, EntityTypes.WOLF, new BlockPos(6, 1, 6), EntitySpawnReason.NATURAL);
            helper.startSequence()
                    .thenIdle(300)
                    .thenExecute(() -> helper.assertTrue(wolf.getTarget() == null && !wolf.isAngry(), "lobo solitário hostil"))
                    .thenSucceed();
        });
    }

    private static int age(ExtendedGameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getValue(SeasonalPlantBlock.AGE);
    }

    private static void randomTicks(ExtendedGameTestHelper helper, BlockPos pos, int times) {
        ServerLevel level = helper.getLevel();
        BlockPos absolute = helper.absolutePos(pos);
        for (int i = 0; i < times; i++) {
            level.getBlockState(absolute).randomTick(level, absolute, level.getRandom());
        }
    }

    private static BlockState plant(DeferredBlock<SeasonalPlantBlock> plant, int age) {
        return plant.get().defaultBlockState().setValue(SeasonalPlantBlock.AGE, age);
    }

    @GameTest(batch = "ecology_flora")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Cada planta amadurece só na sua estação, rende a colheita com um clique e no resto do ano recolhe à raiz sem morrer")
    static void seasonalFlora(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            setUntilEnd(helper, ServerConfig.INSTANCE.ecology.vegetationSpreadMultiplier, 0.0);
            floor(helper, Blocks.GRASS_BLOCK);
            BlockPos.betweenClosed(0, 3, 0, 8, 3, 8).forEach(pos -> helper.setBlock(pos, Blocks.GLOWSTONE));
            var seasons = List.of(SeasonPhase.MID_SPRING, SeasonPhase.MID_SUMMER, SeasonPhase.MID_AUTUMN);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(1, 1, 1));
            helper.startSequence()
                    .thenWaitUntil(() -> helper.assertTrue(helper.getLevel().getRawBrightness(helper.absolutePos(CENTER), 0) >= 9, "escuro"))
                    .thenExecute(() -> {
                        for (int index = 0; index < seasons.size(); index++) {
                            var plant = FloraContent.plants().get(index);
                            helper.setBlock(CENTER, plant(plant, SeasonalPlantBlock.DORMANT));
                            Seasons.setPhase(server(helper), seasons.get((index + 1) % seasons.size()));
                            randomTicks(helper, CENTER, RANDOM_TICKS);
                            helper.assertValueEqual(age(helper, CENTER), SeasonalPlantBlock.DORMANT, plant.getId() + " fora de época");

                            Seasons.setPhase(server(helper), seasons.get(index));
                            randomTicks(helper, CENTER, RANDOM_TICKS);
                            helper.assertValueEqual(age(helper, CENTER), SeasonalPlantBlock.RIPE, plant.getId() + " na estação");
                            helper.useBlock(CENTER, player);
                            helper.assertValueEqual(age(helper, CENTER), 1, plant.getId() + " depois da colheita");
                            helper.assertItemEntityPresent(plant.asItem(), CENTER, 3);

                            helper.setBlock(CENTER, plant(plant, SeasonalPlantBlock.RIPE));
                            Seasons.setPhase(server(helper), SeasonPhase.MID_WINTER);
                            randomTicks(helper, CENTER, RANDOM_TICKS);
                            helper.assertValueEqual(helper.getBlockState(CENTER), plant(plant, SeasonalPlantBlock.DORMANT), "no inverno");
                        }
                    })
                    .thenSucceed();
        });
    }

    @GameTest(batch = "ecology_picking")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Colher com a mão em terra arada gasta a fertilidade; na grama ou com a agricultura desligada, não")
    static void pickingDrainsSoil(DynamicTest test) {
        test.onGameTest(helper -> {
            var agriculture = ServerConfig.INSTANCE.agriculture;
            setUntilEnd(helper, agriculture.enabled, true);
            GameTestPlayer player = TestPlayers.survivalAt(helper, new BlockPos(1, 1, 1));
            BlockPos soil = CENTER.below();
            var ripe = plant(FloraContent.WILD_RASPBERRY, SeasonalPlantBlock.RIPE);
            Supplier<Float> fertility = () -> Soils.fertility(helper.getLevel(), helper.absolutePos(soil));

            helper.setBlock(soil, Blocks.GRASS_BLOCK);
            helper.setBlock(CENTER, ripe);
            helper.useBlock(CENTER, player);
            helper.assertValueEqual(fertility.get(), 50F, "fertilidade da grama");

            helper.setBlock(soil, Blocks.FARMLAND);
            helper.setBlock(CENTER, ripe);
            helper.useBlock(CENTER, player);
            helper.assertValueEqual(age(helper, CENTER), 1, "idade depois da colheita");
            helper.assertValueEqual(fertility.get(), 47F, "fertilidade depois da colheita");

            agriculture.enabled.set(false);
            helper.setBlock(CENTER, ripe);
            helper.useBlock(CENTER, player);
            helper.assertValueEqual(fertility.get(), 47F, "fertilidade com a agricultura desligada");
            helper.succeed();
        });
    }

    @GameTest(batch = "ecology_spread")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Uma planta madura forma uma pequena moita na estação, sem invadir a terra arada nem passar do limite")
    static void floraSpreads(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            setUntilEnd(helper, ServerConfig.INSTANCE.ecology.vegetationSpreadMultiplier, 0.0);
            floor(helper, Blocks.GRASS_BLOCK);
            BlockPos.betweenClosed(0, 0, 5, 8, 0, 8).forEach(pos -> helper.setBlock(pos, Blocks.FARMLAND));
            Seasons.setPhase(server(helper), SeasonPhase.MID_AUTUMN);
            var mushroom = FloraContent.GOLDEN_CHANTERELLE;
            helper.setBlock(CENTER, plant(mushroom, SeasonalPlantBlock.RIPE));
            randomTicks(helper, CENTER, RANDOM_TICKS);
            helper.assertValueEqual(count(helper), 1L, "plantas com a expansão desligada");
            ServerConfig.INSTANCE.ecology.vegetationSpreadMultiplier.set(5.0);
            randomTicks(helper, CENTER, RANDOM_TICKS);
            helper.assertValueEqual(count(helper), 5L, "plantas na moita");
            BlockPos.betweenClosed(0, 1, 5, 8, 1, 8).forEach(pos -> helper.assertBlockNotPresent(mushroom.get(), pos));
            helper.succeed();
        });
    }

    private static long count(ExtendedGameTestHelper helper) {
        return BlockPos.betweenClosedStream(0, 1, 0, 8, 2, 8).filter(pos -> helper.getBlockState(pos).is(FloraContent.GOLDEN_CHANTERELLE)).count();
    }

    private static boolean sprout(ExtendedGameTestHelper helper, DeferredBlock<SeasonalPlantBlock> plant, BlockPos column) {
        BlockPos pos = helper.absolutePos(column);
        return WildRegrowth.sprout(helper.getLevel(), helper.getLevel().getChunkAt(pos), plant, pos.getX(), pos.getZ());
    }

    @GameTest(skyAccess = true, batch = "ecology_sprouting")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Mudas silvestres brotam só na sua estação e no seu bioma, em grama ou podzol, uma de cada por chunk")
    static void wildPlantsSprout(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            floor(helper, Blocks.GRASS_BLOCK);
            BlockPos soil = CENTER.below();
            var herb = FloraContent.MEDICINAL_HERB;
            var mushroom = FloraContent.GOLDEN_CHANTERELLE;
            TestBiomes.set(helper, Biomes.PLAINS);
            Seasons.setPhase(server(helper), SeasonPhase.MID_SUMMER);
            helper.assertFalse(sprout(helper, herb, CENTER), "erva no verão");
            helper.assertFalse(sprout(helper, FloraContent.WILD_RASPBERRY, CENTER), "framboesa fora da floresta");
            Seasons.setPhase(server(helper), SeasonPhase.MID_SPRING);
            helper.setBlock(soil, Blocks.STONE);
            helper.assertFalse(sprout(helper, herb, CENTER), "erva na pedra");
            helper.setBlock(soil, Blocks.FARMLAND);
            helper.assertFalse(sprout(helper, herb, CENTER), "erva na terra arada");
            helper.setBlock(soil, Blocks.GRASS_BLOCK);
            helper.assertTrue(sprout(helper, herb, CENTER), "erva na grama, na primavera");
            helper.assertValueEqual(helper.getBlockState(CENTER), plant(herb, SeasonalPlantBlock.DORMANT), "muda");
            BlockPos absolute = helper.absolutePos(CENTER);
            BlockPos beside = (absolute.getX() & 15) == 15 ? CENTER.west() : CENTER.east();
            helper.assertFalse(sprout(helper, herb, beside), "segunda erva no mesmo chunk");

            TestBiomes.set(helper, Biomes.TAIGA);
            Seasons.setPhase(server(helper), SeasonPhase.MID_SUMMER);
            helper.assertTrue(sprout(helper, FloraContent.WILD_RASPBERRY, beside), "framboesa na taiga, no verão");
            TestBiomes.set(helper, Biomes.DARK_FOREST);
            helper.setBlock(CENTER, Blocks.AIR);
            helper.setBlock(soil, Blocks.PODZOL);
            helper.setBlock(CENTER.above(2), Blocks.DARK_OAK_LEAVES);
            Seasons.setPhase(server(helper), SeasonPhase.MID_AUTUMN);
            helper.assertTrue(sprout(helper, mushroom, CENTER), "cogumelo no podzol, debaixo das folhas, no outono");
            helper.assertBlockPresent(mushroom.get(), CENTER);
            helper.succeed();
        });
    }

    /** As colunas são sorteadas: a espera média é de uns 4000 ticks, e o limite folgado evita falhas por azar. */
    @GameTest(skyAccess = true, timeoutTicks = 60000, batch = "ecology_regrowth")
    @EmptyTemplate("16x5x16")
    @TestHolder(description = "Com o servidor rodando, um campo que nunca teve ervas ganha uma na primavera")
    static void oldChunksRegainFlora(DynamicTest test) {
        test.onGameTest(helper -> {
            restoreWorldAtEnd(helper);
            setUntilEnd(helper, ServerConfig.INSTANCE.ecology.wildRegrowthMultiplier, 50.0);
            setUntilEnd(helper, ServerConfig.INSTANCE.ecology.wildRegrowthChecksPerTick, 64);
            TestBiomes.set(helper, Biomes.PLAINS);
            BlockPos.betweenClosed(0, 0, 0, 15, 0, 15).forEach(pos -> helper.setBlock(pos, Blocks.GRASS_BLOCK));
            Seasons.setPhase(server(helper), SeasonPhase.EARLY_SPRING);
            helper.succeedWhen(() -> helper.assertTrue(BlockPos.betweenClosedStream(0, 1, 0, 15, 1, 15)
                    .anyMatch(pos -> helper.getBlockState(pos).is(FloraContent.MEDICINAL_HERB)), "nenhuma erva brotou"));
        });
    }

    @GameTest
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A geração de mundo põe cada planta sobre a grama e a recusa sobre a pedra")
    static void worldgen(DynamicTest test) {
        test.onGameTest(helper -> {
            ServerLevel level = helper.getLevel();
            var features = level.registryAccess().lookupOrThrow(Registries.FEATURE);
            for (var plant : FloraContent.plants()) {
                var feature = features.getOrThrow(FloraContent.featureOf(plant)).value();
                helper.setBlock(CENTER, Blocks.AIR);
                helper.setBlock(CENTER.below(), Blocks.STONE);
                helper.assertFalse(feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), helper.absolutePos(CENTER)),
                        plant.getId() + " nasceu na pedra");
                helper.setBlock(CENTER.below(), Blocks.GRASS_BLOCK);
                helper.assertTrue(feature.place(level, level.getChunkSource().getGenerator(), level.getRandom(), helper.absolutePos(CENTER)),
                        plant.getId() + " não nasceu na grama");
                helper.assertBlockPresent(plant.get(), CENTER);
            }
            helper.succeed();
        });
    }
}
