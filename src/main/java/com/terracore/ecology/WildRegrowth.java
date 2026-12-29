package com.terracore.ecology;

import com.terracore.agriculture.CropCalendar;
import com.terracore.config.ServerConfig;
import com.terracore.season.EmptyServer;
import com.terracore.season.SeasonState;
import com.terracore.season.Seasons;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import org.jspecify.annotations.Nullable;

/**
 * Faz as plantas silvestres brotarem aos poucos na sua estação, também em chunks gerados antes do mod.
 *
 * <p>Percorre em rodízio os chunks ativos, com um teto por tick. A semente do mundo decide quais chunks servem a cada
 * planta, na mesma proporção da geração de mundo, e cada um para de brotar quando já tem uma. Assim a densidade nunca
 * passa da natural e nada precisa ser salvo.
 */
public final class WildRegrowth {
    /** Duração mínima de um ciclo. Mantém o mesmo ritmo por chunk em mundos com poucos chunks ativos. */
    private static final int MIN_CYCLE_TICKS = 200;
    /** Chance por visita. Em uma coluna que serve, a muda leva em média uns 4000 ticks. */
    private static final float SPROUT_CHANCE = 0.05F;

    private static final List<Target> TARGETS = new ArrayList<>();
    private static int next;
    private static int ticksInCycle = MIN_CYCLE_TICKS;

    private WildRegrowth() {
    }

    private record Target(ServerLevel level, ChunkPos pos) {
    }

    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        var config = ServerConfig.INSTANCE.ecology;
        // O servidor efêmero do JUnit não tem Overworld.
        if (server.overworld() == null || !server.tickRateManager().runsNormally() || !config.isEnabled()
                || config.wildRegrowthMultiplier.getAsDouble() == 0 || !Seasons.global(false).active() || EmptyServer.isPaused()) {
            return;
        }
        ticksInCycle++;
        if (next >= TARGETS.size()) {
            if (ticksInCycle < MIN_CYCLE_TICKS) {
                return;
            }
            startCycle(server);
        }
        int end = Math.min(TARGETS.size(), next + config.wildRegrowthChecksPerTick.getAsInt());
        while (next < end) {
            visit(TARGETS.get(next++));
        }
    }

    static void onServerStopped(ServerStoppedEvent event) {
        TARGETS.clear();
        next = 0;
        ticksInCycle = MIN_CYCLE_TICKS;
    }

    private static void startCycle(MinecraftServer server) {
        TARGETS.clear();
        next = 0;
        ticksInCycle = 0;
        for (ServerLevel level : server.getAllLevels()) {
            if (Seasons.hasSeasons(level)) {
                level.getChunkSource().chunkMap.forEachBlockTickingChunk(chunk -> TARGETS.add(new Target(level, chunk.getPos())));
            }
        }
    }

    private static void visit(Target target) {
        ServerLevel level = target.level;
        RandomSource random = level.getRandom();
        if (random.nextFloat() >= SPROUT_CHANCE) {
            return;
        }
        // O chunk pode ter sido descarregado desde o início do ciclo; nunca o carregamos.
        @Nullable LevelChunk chunk = level.getChunkSource().getChunkNow(target.pos.x(), target.pos.z());
        if (chunk == null) {
            return;
        }
        double multiplier = ServerConfig.INSTANCE.ecology.wildRegrowthMultiplier.getAsDouble();
        int x = target.pos.getBlockX(random.nextInt(16));
        int z = target.pos.getBlockZ(random.nextInt(16));
        for (var plant : FloraContent.plants()) {
            if (isFertile(level.getSeed(), target.pos, plant, multiplier) && sprout(level, chunk, plant, x, z)) {
                return;
            }
        }
    }

    /** Se a planta pode brotar neste chunk. A resposta é sempre a mesma para um mundo e uma config. */
    static boolean isFertile(long seed, ChunkPos pos, DeferredBlock<SeasonalPlantBlock> plant, double multiplier) {
        long place = seed + pos.x() * 341873128712L + pos.z() * 132897987541L + plant.getId().hashCode();
        // Um RandomSource comum daria sorteios parecidos a sementes próximas, e as plantas dividiriam os mesmos chunks.
        double roll = (RandomSupport.mixStafford13(place) >>> 11) * 0x1.0p-53;
        return roll < multiplier / FloraContent.rarityOf(plant);
    }

    /**
     * Tenta fazer uma muda nascer no chão da coluna. Exige a estação e o bioma da planta, grama ou podzol com ar em cima e
     * nenhuma outra igual no chunk.
     */
    public static boolean sprout(ServerLevel level, LevelChunk chunk, DeferredBlock<SeasonalPlantBlock> plant, int x, int z) {
        SeasonState season = Seasons.get(level);
        BlockState seedling = plant.get().defaultBlockState();
        if (!season.active() || !CropCalendar.isInSeason(seedling, season)) {
            return false;
        }
        BlockPos pos = aboveGround(chunk, x, z);
        BlockState ground = chunk.getBlockState(pos.below());
        if (!ground.is(Blocks.GRASS_BLOCK) && !ground.is(Blocks.PODZOL)
                || !level.isInsideBuildHeight(pos.getY())
                || !chunk.getBlockState(pos).isAir()
                || !level.getBiome(pos).is(FloraContent.biomesOf(plant))
                || !seedling.canSurvive(level, pos)
                || hasPlant(chunk, plant)) {
            return false;
        }
        return level.setBlockAndUpdate(pos, seedling);
    }

    /** O mapa sem folhas acha o chão da floresta, e não as copas. As plantas não entram nele. */
    private static BlockPos aboveGround(LevelChunk chunk, int x, int z) {
        return new BlockPos(x, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) + 1, z);
    }

    private static boolean hasPlant(LevelChunk chunk, DeferredBlock<SeasonalPlantBlock> plant) {
        ChunkPos pos = chunk.getPos();
        for (int x = pos.getMinBlockX(); x <= pos.getMaxBlockX(); x++) {
            for (int z = pos.getMinBlockZ(); z <= pos.getMaxBlockZ(); z++) {
                if (chunk.getBlockState(aboveGround(chunk, x, z)).is(plant)) {
                    return true;
                }
            }
        }
        return false;
    }
}
