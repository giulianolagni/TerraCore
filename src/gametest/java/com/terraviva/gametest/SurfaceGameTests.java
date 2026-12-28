package com.terraviva.gametest;

import com.terraviva.config.ServerConfig;
import com.terraviva.season.SeasonDate;
import com.terraviva.season.SeasonPhase;
import com.terraviva.season.SeasonState;
import com.terraviva.season.SurfaceUpdater;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.neoforged.testframework.DynamicTest;
import net.neoforged.testframework.annotation.ForEachTest;
import net.neoforged.testframework.annotation.TestHolder;
import net.neoforged.testframework.gametest.EmptyTemplate;
import net.neoforged.testframework.gametest.ExtendedGameTestHelper;
import net.neoforged.testframework.gametest.GameTest;

/**
 * Efeitos da estação na superfície. Cada teste chama o atualizador diretamente, com uma estação própria e em um único
 * tick, sem depender do calendário do servidor nem interferir nos outros testes.
 */
@ForEachTest(idPrefix = "surface_", groups = "season")
public final class SurfaceGameTests {
    private static final String SIZE = "9x5x9";
    private static final int MAX_LAYERS = 4;
    /** Visitas suficientes para que uma mudança possível aconteça: a chance de falhar é desprezível. */
    private static final int MANY = 400;
    private static final BlockPos CENTER = new BlockPos(4, 1, 4);
    /** Único para todas as visitas: recriá-lo a cada chamada repetiria sempre o mesmo sorteio. */
    private static final RandomSource RANDOM = RandomSource.create(42);

    private SurfaceGameTests() {
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "No inverno a água exposta congela a partir da margem, e o centro cercado de água espera")
    static void winterFreezesWaterFromTheEdge(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.DIRT);
            square(helper, 1, Blocks.WATER);
            BlockPos edge = CENTER.west();

            visit(helper, CENTER, SeasonPhase.MID_WINTER, false, MANY);
            helper.assertBlockPresent(Blocks.WATER, CENTER);
            visit(helper, edge, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.WATER, edge);
            visit(helper, edge, SeasonPhase.MID_WINTER, false, MANY);
            helper.assertBlockPresent(Blocks.ICE, edge);
            visit(helper, CENTER, SeasonPhase.MID_WINTER, false, MANY);
            helper.assertBlockPresent(Blocks.ICE, CENTER);
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Na primavera o gelo exposto volta a ser água; no inverno ele permanece")
    static void springThawsExposedIce(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.DIRT);
            helper.setBlock(CENTER, Blocks.ICE);
            visit(helper, CENTER, SeasonPhase.MID_WINTER, false, MANY);
            helper.assertBlockPresent(Blocks.ICE, CENTER);
            visit(helper, CENTER, SeasonPhase.MID_SPRING, false, MANY);
            helper.assertBlockPresent(Blocks.WATER, CENTER);
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "O degelo já começa no primeiro dia da primavera, sem congelar água nem acumular neve")
    static void earlySpringAlreadyThaws(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.COARSE_DIRT);
            BlockPos ice = CENTER.east(2);
            BlockPos dry = CENTER.west(3);
            helper.setBlock(CENTER, Blocks.WATER);
            helper.setBlock(ice, Blocks.ICE);
            visit(helper, CENTER, SeasonPhase.EARLY_SPRING, false, MANY);
            visit(helper, ice, SeasonPhase.EARLY_SPRING, false, MANY);
            visit(helper, dry, SeasonPhase.EARLY_SPRING, true, MANY);
            helper.assertBlockPresent(Blocks.WATER, CENTER);
            helper.assertBlockPresent(Blocks.WATER, ice);
            helper.assertBlockPresent(Blocks.AIR, dry.above());
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Gelo e água sob um teto, como em uma caverna, não mudam")
    static void coveredBlocksAreUntouched(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.DIRT);
            BlockPos water = CENTER.east(2);
            helper.setBlock(CENTER, Blocks.ICE);
            helper.setBlock(water, Blocks.WATER);
            helper.setBlock(CENTER.above(3), Blocks.STONE);
            helper.setBlock(water.above(3), Blocks.STONE);
            visit(helper, CENTER, SeasonPhase.MID_SUMMER, false, MANY);
            visit(helper, water, SeasonPhase.MID_WINTER, false, MANY);
            helper.assertBlockPresent(Blocks.ICE, CENTER);
            helper.assertBlockPresent(Blocks.WATER, water);
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Blocos glaciais permanentes não derretem nem no auge do verão")
    static void glacialBlocksNeverMelt(DynamicTest test) {
        test.onGameTest(helper -> {
            for (Block glacial : new Block[] {Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.BRITTLE_ICE, Blocks.SNOW_BLOCK}) {
                fillGround(helper, Blocks.DIRT);
                helper.setBlock(CENTER, glacial);
                visit(helper, CENTER, SeasonPhase.MID_SUMMER, false, MANY);
                helper.assertBlockPresent(glacial, CENTER);
            }
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Gelo sem contenção em volta é tratado como construção e não vira água")
    static void uncontainedIceIsKept(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.DIRT);
            BlockPos raised = CENTER.above();
            helper.setBlock(raised, Blocks.ICE);
            visit(helper, raised, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.ICE, raised);
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true, batch = "surface_biome")
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Biomas glaciais e cavernas de gelo ficam intactos; planícies nevadas perdem só o excesso do inverno")
    static void coldBiomesKeepTheirCover(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.DIRT);
            BlockPos snow = CENTER.east(2).above();
            for (ResourceKey<Biome> glacial : List.of(Biomes.ICE_SPIKES, Biomes.ICE_CAVES)) {
                TestBiomes.set(helper, glacial);
                helper.setBlock(CENTER, Blocks.ICE);
                helper.setBlock(snow, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3));
                visit(helper, CENTER, SeasonPhase.MID_SUMMER, false, MANY);
                visit(helper, snow, SeasonPhase.MID_SUMMER, false, MANY);
                helper.assertBlockPresent(Blocks.ICE, CENTER);
                helper.assertBlockProperty(snow, SnowLayerBlock.LAYERS, 3);
            }
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            visit(helper, CENTER, SeasonPhase.MID_SUMMER, false, MANY);
            visit(helper, snow, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.ICE, CENTER);
            helper.assertBlockProperty(snow, SnowLayerBlock.LAYERS, 1);
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A neve do inverno sobe uma camada por vez até o limite, só com precipitação")
    static void winterSnowBuildsUpInLayers(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.DIRT);
            BlockPos snow = CENTER.above();
            visit(helper, CENTER, SeasonPhase.MID_WINTER, false, MANY);
            helper.assertBlockPresent(Blocks.AIR, snow);

            int previous = 0;
            for (int i = 0; i < MANY; i++) {
                visit(helper, CENTER, SeasonPhase.MID_WINTER, true, 1);
                int layers = layers(helper, snow);
                helper.assertTrue(layers == previous || layers == previous + 1, "a neve pulou de " + previous + " para " + layers);
                previous = layers;
            }
            helper.assertValueEqual(previous, MAX_LAYERS, "camadas no auge do inverno");
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A neve derrete uma camada por vez na primavera e some no verão")
    static void snowThawsLayerByLayer(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.DIRT);
            BlockPos snow = CENTER.above();
            for (SeasonPhase phase : new SeasonPhase[] {SeasonPhase.MID_SPRING, SeasonPhase.EARLY_SUMMER}) {
                int previous = MAX_LAYERS;
                helper.setBlock(snow, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, previous));
                for (int i = 0; i < MANY; i++) {
                    visit(helper, CENTER, phase, false, 1);
                    int layers = layers(helper, snow);
                    helper.assertTrue(layers == previous || layers == previous - 1, "a neve pulou de " + previous + " para " + layers);
                    previous = layers;
                }
                helper.assertBlockPresent(Blocks.AIR, snow);
            }
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "A chuva da primavera forma lama perto da água, e ela volta a ser o bloco original ao secar")
    static void springMudIsTemporary(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.COARSE_DIRT);
            helper.setBlock(CENTER, Blocks.GRASS_BLOCK);
            visit(helper, CENTER, SeasonPhase.MID_SPRING, true, 10 * MANY);
            helper.assertBlockPresent(Blocks.GRASS_BLOCK, CENTER);

            helper.setBlock(CENTER.east(2), Blocks.WATER);
            visit(helper, CENTER, SeasonPhase.MID_SPRING, false, 10 * MANY);
            helper.assertBlockPresent(Blocks.GRASS_BLOCK, CENTER);
            visit(helper, CENTER, SeasonPhase.MID_SPRING, true, 10 * MANY);
            helper.assertBlockPresent(Blocks.MUD, CENTER);
            visit(helper, CENTER, SeasonPhase.MID_SPRING, false, MANY);
            helper.assertBlockPresent(Blocks.GRASS_BLOCK, CENTER);

            helper.setBlock(CENTER, Blocks.MUD);
            visit(helper, CENTER, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.MUD, CENTER);
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate("11x5x11")
    @TestHolder(description = "No verão poças pequenas evaporam inteiras; reservatórios e irrigação são preservados")
    static void summerDriesPuddles(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.DIRT);
            BlockPos neighbor = CENTER.east();
            helper.setBlock(CENTER, Blocks.WATER);
            helper.setBlock(neighbor, Blocks.WATER);
            helper.setBlock(CENTER.west(3), Blocks.FARMLAND);
            visit(helper, CENTER, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.WATER, CENTER);

            helper.setBlock(CENTER.west(3), Blocks.DIRT);
            visit(helper, CENTER, SeasonPhase.MID_SUMMER, true, MANY);
            visit(helper, CENTER, SeasonPhase.MID_SPRING, false, MANY);
            helper.assertBlockPresent(Blocks.WATER, CENTER);
            visit(helper, CENTER, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.AIR, CENTER);
            helper.assertBlockPresent(Blocks.AIR, neighbor);

            // A vala irriga a plantação só pela ponta oposta à coluna sorteada.
            BlockPos farmland = CENTER.west(2);
            BlockPos farEnd = farmland.east(6);
            BlockPos.betweenClosed(farEnd.west(2), farEnd).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
            helper.setBlock(farmland, Blocks.FARMLAND);
            visit(helper, farEnd, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.WATER, farEnd);
            helper.assertBlockPresent(Blocks.WATER, farEnd.west(2));
            helper.setBlock(farmland, Blocks.DIRT);
            visit(helper, farEnd, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.AIR, farEnd.west(2));

            BlockPos.betweenClosed(CENTER, CENTER.offset(1, 0, 1)).forEach(pos -> helper.setBlock(pos, Blocks.WATER));
            visit(helper, CENTER, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.WATER, CENTER);
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true)
    @EmptyTemplate(SIZE)
    @TestHolder(description = "Com o módulo desligado nada muda na superfície")
    static void inactiveSeasonChangesNothing(DynamicTest test) {
        test.onGameTest(helper -> {
            fillGround(helper, Blocks.DIRT);
            helper.setBlock(CENTER, Blocks.ICE);
            visit(helper, CENTER, SeasonState.INACTIVE, true, MANY);
            helper.assertBlockPresent(Blocks.ICE, CENTER);
            helper.assertBlockPresent(Blocks.AIR, CENTER.above());
            helper.succeed();
        });
    }

    /** Planície com duas camadas de solo: a de baixo sustenta a água, a de cima é a superfície testada. */
    @GameTest(skyAccess = true, batch = "surface_greenhouse_roof")
    @EmptyTemplate("9x5x9")
    @TestHolder(description = "A neve do inverno cobre o chão, mas não o teto de vidro, que escureceria as estufas")
    static void snowSlidesOffGreenhouseRoofs(DynamicTest test) {
        test.onGameTest(helper -> {
            TestBiomes.set(helper, Biomes.SNOWY_PLAINS);
            fillGround(helper, Blocks.DIRT);
            for (Block roof : List.of(Blocks.GLASS, Blocks.STAINED_GLASS.white())) {
                helper.setBlock(CENTER, roof);
                visit(helper, CENTER, SeasonPhase.MID_WINTER, true, MANY);
                helper.assertBlockPresent(Blocks.AIR, CENTER.above());
            }
            visit(helper, CENTER.east(2), SeasonPhase.MID_WINTER, true, MANY);
            helper.assertBlockPresent(Blocks.SNOW, CENTER.east(2).above());
            helper.succeed();
        });
    }

    @GameTest(skyAccess = true, batch = "surface_irrigation")
    @EmptyTemplate("9x5x9")
    @TestHolder(description = "Com a irrigação ampliada na config, a poça que alcança uma horta distante não evapora")
    static void puddlesKeepIrrigatingFartherFields(DynamicTest test) {
        test.onGameTest(helper -> {
            var radius = ServerConfig.INSTANCE.agriculture.irrigationRadius;
            int original = radius.get();
            helper.addEndListener(success -> radius.set(original));
            fillGround(helper, Blocks.DIRT);
            BlockPos water = CENTER.east(2);
            helper.setBlock(water, Blocks.WATER);
            helper.setBlock(water.west(6), Blocks.FARMLAND);
            radius.set(6);
            visit(helper, water, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.WATER, water);
            radius.set(4);
            visit(helper, water, SeasonPhase.MID_SUMMER, false, MANY);
            helper.assertBlockPresent(Blocks.AIR, water);
            helper.succeed();
        });
    }

    private static void fillGround(ExtendedGameTestHelper helper, Block block) {
        TestBiomes.set(helper, Biomes.PLAINS);
        square(helper, 4, block);
        BlockPos.betweenClosed(CENTER.offset(-4, -1, -4), CENTER.offset(4, -1, 4)).forEach(pos -> helper.setBlock(pos, Blocks.DIRT));
    }

    private static void square(ExtendedGameTestHelper helper, int radius, Block block) {
        BlockPos.betweenClosed(CENTER.offset(-radius, 0, -radius), CENTER.offset(radius, 0, radius)).forEach(pos -> helper.setBlock(pos, block));
    }

    private static int layers(ExtendedGameTestHelper helper, BlockPos pos) {
        var state = helper.getBlockState(pos);
        return state.is(Blocks.SNOW) ? state.getValue(SnowLayerBlock.LAYERS) : 0;
    }

    private static void visit(ExtendedGameTestHelper helper, BlockPos column, SeasonPhase phase, boolean raining, int times) {
        visit(helper, column, SeasonState.of(new SeasonDate(0, 24).withPhase(phase, 0), 1), raining, times);
    }

    private static void visit(ExtendedGameTestHelper helper, BlockPos column, SeasonState state, boolean raining, int times) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(column);
        var updater = new SurfaceUpdater(level, state, raining, MAX_LAYERS, RANDOM);
        for (int i = 0; i < times; i++) {
            updater.update(level.getChunkAt(pos), pos.getX(), pos.getZ());
        }
    }
}
