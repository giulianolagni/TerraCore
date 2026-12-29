package com.terracore.client;

import it.unimi.dsi.fastutil.longs.Long2LongMap;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.OptionalLong;
import net.minecraft.world.level.ChunkPos;

/**
 * Chunks à espera de entrar no mapa. Um chunk que muda sem parar, como o de uma máquina ligada, é lido de tempos em tempos
 * e não a cada mudança.
 */
final class ScanQueue {
    /** Intervalo mínimo entre duas leituras do mesmo chunk. */
    static final int COOLDOWN_TICKS = 20;
    private static final int MAX_REMEMBERED = 8192;

    /** Chunk → instante a partir do qual pode ser lido. */
    private final Long2LongMap waiting = new Long2LongOpenHashMap();
    private final Long2LongMap lastScan = new Long2LongOpenHashMap();

    ScanQueue() {
        this.lastScan.defaultReturnValue(Long.MIN_VALUE / 2);
    }

    void add(int chunkX, int chunkZ, long now) {
        long key = ChunkPos.pack(chunkX, chunkZ);
        this.waiting.putIfAbsent(key, Math.max(now, this.lastScan.get(key) + COOLDOWN_TICKS));
    }

    /** Põe na fila só se a última leitura já tem {@code age} ticks. */
    void refresh(int chunkX, int chunkZ, long now, int age) {
        if (now - this.lastScan.get(ChunkPos.pack(chunkX, chunkZ)) >= age) {
            this.add(chunkX, chunkZ, now);
        }
    }

    /** Devolve à fila um chunk que ainda não pode ser lido, porque falta um vizinho. */
    void postpone(long chunk, long now) {
        this.waiting.put(chunk, now + COOLDOWN_TICKS);
    }

    /** Tira da fila o chunk mais próximo que já pode ser lido. */
    OptionalLong poll(int centerX, int centerZ, long now) {
        long nearest = 0;
        long nearestDistance = Long.MAX_VALUE;
        for (Long2LongMap.Entry entry : this.waiting.long2LongEntrySet()) {
            if (entry.getLongValue() <= now) {
                long x = ChunkPos.getX(entry.getLongKey()) - centerX;
                long z = ChunkPos.getZ(entry.getLongKey()) - centerZ;
                if (x * x + z * z < nearestDistance) {
                    nearestDistance = x * x + z * z;
                    nearest = entry.getLongKey();
                }
            }
        }
        if (nearestDistance == Long.MAX_VALUE) {
            return OptionalLong.empty();
        }
        this.waiting.remove(nearest);
        return OptionalLong.of(nearest);
    }

    void markScanned(long chunk, long now) {
        if (this.lastScan.size() >= MAX_REMEMBERED) {
            this.lastScan.clear();
        }
        this.lastScan.put(chunk, now);
    }

    void forget(int chunkX, int chunkZ) {
        this.waiting.remove(ChunkPos.pack(chunkX, chunkZ));
        this.lastScan.remove(ChunkPos.pack(chunkX, chunkZ));
    }

    int size() {
        return this.waiting.size();
    }

    void clear() {
        this.waiting.clear();
        this.lastScan.clear();
    }
}
