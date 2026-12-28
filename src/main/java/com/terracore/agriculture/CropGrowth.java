package com.terracore.agriculture;

import com.terracore.config.ServerConfig;
import com.terracore.season.Seasons;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;
import org.jspecify.annotations.Nullable;

/**
 * Ritmo de crescimento das plantas: estação ou estufa, fertilidade do solo e config.
 *
 * <p>O jogo decide se a planta cresce a cada tick aleatório. Um fator menor que 1 anula parte desses sorteios; um fator
 * maior repete o sorteio. Assim o efeito é o mesmo para qualquer planta, sem conhecer a regra de crescimento de cada uma.
 */
public final class CropGrowth {
    /** Algumas plantas, como a beterraba, ignoram parte dos ticks antes de sortear. */
    private static final int MAX_TRIES = 12;

    /** Verdadeiro enquanto os sorteios extras rodam, para que não gerem outros. Só a thread do servidor os executa. */
    private static boolean repeating;
    private static boolean attempted;

    private CropGrowth() {
    }

    /** Multiplicador do crescimento da planta neste lugar e momento. */
    public static double factor(ServerLevel level, BlockPos plant, BlockState state) {
        var config = ServerConfig.INSTANCE.agriculture;
        double factor = config.growthRateMultiplier.getAsDouble();
        if (!thrives(level, plant, state)) {
            factor *= config.outOfSeasonGrowthMultiplier.getAsDouble();
        }
        BlockPos soil = plant.below();
        return Soils.isFarmland(level.getBlockState(soil)) ? factor * FarmingMath.growthFactor(Soils.fertility(level, soil)) : factor;
    }

    /** Se é época da planta ou se uma estufa a protege. */
    public static boolean thrives(ServerLevel level, BlockPos plant, BlockState state) {
        return CropCalendar.isInSeason(state, Seasons.get(level)) || Greenhouses.covers(level, plant);
    }

    static void onGrow(CropGrowEvent.Pre event) {
        if (repeating) {
            attempted = true;
            return;
        }
        BlockState state = event.getState();
        if (!(event.getLevel() instanceof ServerLevel level) || !ServerConfig.INSTANCE.agriculture.isEnabled() || !CropCalendar.isCrop(state)) {
            return;
        }
        @Nullable BlockPos plant = findPlant(level, event.getPos(), state);
        if (plant == null) {
            return;
        }
        if (Soils.isFarmland(level.getBlockState(plant.below()))) {
            Soils.onPlanted(level, plant.below());
        }
        RandomSource random = level.getRandom();
        int attempts = FarmingMath.roundRandomly(factor(level, plant, state), random.nextDouble());
        if (attempts == 1) {
            return;
        }
        // O jogo gravaria a planta a partir do estado antigo, desfazendo os sorteios extras. Por isso todos rodam aqui.
        event.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
        if (attempts > 1) {
            repeat(level, plant, state, attempts, random);
        }
    }

    /** O cacto e as trepadeiras informam a posição para onde vão crescer, e não a própria. */
    private static @Nullable BlockPos findPlant(ServerLevel level, BlockPos pos, BlockState state) {
        for (BlockPos candidate : new BlockPos[] {pos, pos.below(), pos.above()}) {
            if (level.getBlockState(candidate) == state) {
                return candidate;
            }
        }
        return null;
    }

    private static void repeat(ServerLevel level, BlockPos plant, BlockState original, int attempts, RandomSource random) {
        repeating = true;
        try {
            for (int i = 0; i < attempts; i++) {
                attempted = false;
                for (int tries = 0; tries < MAX_TRIES && !attempted; tries++) {
                    BlockState current = level.getBlockState(plant);
                    if (!current.is(original.getBlock()) || !current.isRandomlyTicking()) {
                        return;
                    }
                    current.randomTick(level, plant, random);
                }
            }
        } finally {
            repeating = false;
        }
    }
}
