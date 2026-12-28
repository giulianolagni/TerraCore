package com.terracore.season;

import com.terracore.config.ServerConfig;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

/**
 * Distribui as atualizações de superfície entre os ticks.
 *
 * <p>Percorre em rodízio os chunks ativos de todas as dimensões, sorteando poucas colunas em cada um. O custo por tick
 * tem teto, definido na config para o servidor inteiro: com mais chunks, o ciclo fica mais longo, não mais pesado.
 */
final class SurfaceScheduler {
    private static final int COLUMNS_PER_CHUNK = 4;
    /** Duração mínima de um ciclo. Mantém o mesmo ritmo por chunk em mundos com poucos chunks ativos. */
    private static final int MIN_CYCLE_TICKS = 20;

    private final List<Target> targets = new ArrayList<>();
    private int next;
    private int ticksInCycle = MIN_CYCLE_TICKS;

    void tick(MinecraftServer server) {
        int budget = ServerConfig.INSTANCE.season.surfaceUpdatesPerTick.getAsInt();
        if (budget == 0 || !Seasons.global(false).active()) {
            return;
        }
        this.ticksInCycle++;
        if (this.next >= this.targets.size()) {
            if (this.ticksInCycle < MIN_CYCLE_TICKS) {
                return;
            }
            this.startCycle(server);
        }
        while (budget > 0 && this.next < this.targets.size()) {
            int columns = Math.min(budget, COLUMNS_PER_CHUNK);
            this.targets.get(this.next++).update(columns);
            budget -= columns;
        }
    }

    private void startCycle(MinecraftServer server) {
        this.targets.clear();
        this.next = 0;
        this.ticksInCycle = 0;
        for (ServerLevel level : server.getAllLevels()) {
            if (Seasons.hasSeasons(level)) {
                level.getChunkSource().chunkMap.forEachBlockTickingChunk(chunk -> this.targets.add(new Target(level, chunk.getPos())));
            }
        }
    }

    private record Target(ServerLevel level, ChunkPos pos) {
        void update(int columns) {
            // O chunk pode ter sido descarregado desde o início do ciclo; nunca o carregamos.
            @Nullable LevelChunk chunk = this.level.getChunkSource().getChunkNow(this.pos.x(), this.pos.z());
            if (chunk == null) {
                return;
            }
            var updater = SurfaceUpdater.forLevel(this.level);
            RandomSource random = this.level.getRandom();
            for (int i = 0; i < columns; i++) {
                updater.update(chunk, this.pos.getBlockX(random.nextInt(16)), this.pos.getBlockZ(random.nextInt(16)));
            }
        }
    }
}
