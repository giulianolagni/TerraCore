package com.terracore.engineering;

import com.terracore.config.ServerConfig;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.ChunkEvent;
import org.jspecify.annotations.Nullable;

/**
 * Redes de calor conhecidas em cada dimensão.
 *
 * <p>A busca é feita uma vez e guardada para todos os blocos da rede. Ela é refeita quando um bloco da rede é posto ou
 * tirado, quando um chunk que ela toca é carregado ou descarregado e, por garantia, a cada dez segundos: comandos podem
 * trocar blocos sem avisar os vizinhos. Nenhum chunk é carregado.
 */
final class HeatNetworks {
    private static final int MAX_AGE_TICKS = 200;
    private static final Map<Level, HeatNetworks> LEVELS = new WeakHashMap<>();

    private final Long2ObjectMap<Entry> byNode = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectMap<Set<Entry>> byChunk = new Long2ObjectOpenHashMap<>();

    /** Uma rede guardada. Compara por identidade, porque duas redes nunca são a mesma. */
    private static final class Entry {
        private final HeatGraph graph;
        private final long exploredAt;

        private Entry(HeatGraph graph, long exploredAt) {
            this.graph = graph;
            this.exploredAt = exploredAt;
        }
    }

    /** Rede que passa pela posição. */
    static HeatGraph at(ServerLevel level, BlockPos pos) {
        return LEVELS.computeIfAbsent(level, key -> new HeatNetworks()).find(level, pos.asLong());
    }

    /** Avisa que um bloco da rede surgiu, sumiu ou mudou na posição. */
    static void invalidate(Level level, BlockPos pos) {
        @Nullable HeatNetworks networks = LEVELS.get(level);
        if (networks != null) {
            networks.forget(networks.byNode.get(pos.asLong()));
            for (Direction direction : Direction.values()) {
                networks.forget(networks.byNode.get(BlockPos.offset(pos.asLong(), direction)));
            }
        }
    }

    static void clear() {
        LEVELS.clear();
    }

    static void onChunkLoad(ChunkEvent.Load event) {
        invalidateChunk(event.getLevel(), event.getChunk().getPos());
    }

    static void onChunkUnload(ChunkEvent.Unload event) {
        invalidateChunk(event.getLevel(), event.getChunk().getPos());
    }

    /** Só esquece as redes: durante o evento o mundo não pode ser consultado. */
    private static void invalidateChunk(@Nullable LevelAccessor level, ChunkPos chunk) {
        @Nullable HeatNetworks networks = level instanceof ServerLevel ? LEVELS.get(level) : null;
        if (networks != null) {
            @Nullable Set<Entry> entries = networks.byChunk.get(key(chunk.x(), chunk.z()));
            if (entries != null) {
                List.copyOf(entries).forEach(networks::forget);
            }
        }
    }

    private HeatGraph find(ServerLevel level, long pos) {
        long now = level.getGameTime();
        @Nullable Entry known = this.byNode.get(pos);
        if (known != null && now >= known.exploredAt && now - known.exploredAt < MAX_AGE_TICKS) {
            return known.graph;
        }
        this.forget(known);
        Entry entry = new Entry(HeatGraph.explore(new LevelHeatGrid(level), pos, ServerConfig.INSTANCE.engineering.maxNetworkSize.getAsInt()), now);
        // Uma busca interrompida pelo limite pode tocar redes já guardadas, que por isso também mudaram.
        List<Entry> replaced = new ArrayList<>();
        entry.graph.nodes().forEach(node -> {
            @Nullable Entry old = this.byNode.get(node);
            if (old != null && !replaced.contains(old)) {
                replaced.add(old);
            }
        });
        replaced.forEach(this::forget);
        entry.graph.nodes().forEach(node -> this.byNode.put(node, entry));
        chunksOf(entry).forEach(chunk -> this.byChunk.computeIfAbsent(chunk, key -> new HashSet<>()).add(entry));
        return entry.graph;
    }

    private void forget(@Nullable Entry entry) {
        if (entry == null) {
            return;
        }
        entry.graph.nodes().forEach(node -> this.byNode.remove(node, entry));
        chunksOf(entry).forEach(chunk -> {
            @Nullable Set<Entry> entries = this.byChunk.get(chunk);
            if (entries != null && entries.remove(entry) && entries.isEmpty()) {
                this.byChunk.remove(chunk);
            }
        });
    }

    /** Chunks que a rede ocupa ou em que esbarrou por não estarem carregados. */
    private static LongOpenHashSet chunksOf(Entry entry) {
        LongOpenHashSet chunks = new LongOpenHashSet();
        entry.graph.nodes().forEach(node -> chunks.add(key(BlockPos.getX(node) >> 4, BlockPos.getZ(node) >> 4)));
        entry.graph.edges().forEach(edge -> chunks.add(key(BlockPos.getX(edge) >> 4, BlockPos.getZ(edge) >> 4)));
        return chunks;
    }

    private static long key(int chunkX, int chunkZ) {
        return (long) chunkX << 32 | chunkZ & 0xFFFFFFFFL;
    }

    /** Lê os blocos só dos chunks carregados e guarda o último, porque os vizinhos quase sempre estão nele. */
    private static final class LevelHeatGrid implements HeatGrid {
        private final ServerLevel level;
        private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        private @Nullable LevelChunk chunk;
        private long chunkKey;

        private LevelHeatGrid(ServerLevel level) {
            this.level = level;
        }

        @Override
        public HeatNode nodeAt(long pos) {
            int chunkX = BlockPos.getX(pos) >> 4;
            int chunkZ = BlockPos.getZ(pos) >> 4;
            long wanted = key(chunkX, chunkZ);
            if (this.chunk == null || this.chunkKey != wanted) {
                this.chunk = this.level.getChunkSource().getChunkNow(chunkX, chunkZ);
                this.chunkKey = wanted;
            }
            return this.chunk == null ? HeatNode.UNLOADED : HeatConductor.of(this.chunk.getBlockState(this.cursor.set(pos)));
        }
    }
}
