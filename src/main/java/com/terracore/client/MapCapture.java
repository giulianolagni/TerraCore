package com.terracore.client;

import com.terracore.atlas.MapLayers;
import com.terracore.atlas.MapRegion;
import com.terracore.atlas.MapTileKey;
import com.terracore.config.ClientConfig;
import com.terracore.config.ServerConfig;
import java.util.OptionalLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * Desenha no mapa os chunks que o jogo já carregou, algumas colunas por tick. Um chunk entra na fila ao chegar e a cada vez
 * que o jogo refaz a geometria dele, que é quando algum bloco mudou.
 */
final class MapCapture {
    private static final int CAVE_RADIUS = 4;
    private static final int CAVE_REFRESH_TICKS = 100;
    private static final int CAVE_CHECK_TICKS = 10;
    /** Uma coluna de caverna percorre muitos blocos, então custa mais. */
    private static final int CAVE_COST = 4;
    /** Ronda pelos chunks em volta, para o que mudou sem refazer a geometria. */
    private static final int PATROL_RADIUS = 8;
    private static final int PATROL_INTERVAL_TICKS = 5;

    private final MapTiles tiles;
    private final MapSampler sampler = new MapSampler();
    private final ScanQueue surface = new ScanQueue();
    private final ScanQueue caves = new ScanQueue();
    private final CaveDetector detector = new CaveDetector();
    private @Nullable ClientLevel level;
    private int layer = MapLayers.SURFACE;
    private int patrol;

    private @Nullable Scan scan;

    MapCapture(MapTiles tiles) {
        this.tiles = tiles;
    }

    /** Leitura em andamento de um chunk. */
    private static final class Scan {
        private final long chunk;
        private final int layer;
        private int next;
        private boolean changed;

        private Scan(long chunk, int layer) {
            this.chunk = chunk;
            this.layer = layer;
        }
    }

    /** Camada em que o jogador está. */
    int layer() {
        return this.layer;
    }

    void onChunkChanged(ClientLevel changed, int chunkX, int chunkZ) {
        if (changed == this.level) {
            this.surface.add(chunkX, chunkZ, changed.getGameTime());
            if (this.layer != MapLayers.SURFACE && this.isNear(chunkX, chunkZ)) {
                this.caves.add(chunkX, chunkZ, changed.getGameTime());
            }
        }
    }

    void onChunkUnloaded(ClientLevel changed, int chunkX, int chunkZ) {
        if (changed == this.level) {
            this.surface.forget(chunkX, chunkZ);
            this.caves.forget(chunkX, chunkZ);
        }
    }

    private boolean isNear(int chunkX, int chunkZ) {
        @Nullable LocalPlayer player = Minecraft.getInstance().player;
        return player != null && Math.max(Math.abs(player.chunkPosition().x() - chunkX), Math.abs(player.chunkPosition().z() - chunkZ)) <= CAVE_RADIUS;
    }

    void tick(Minecraft minecraft, ClientLevel current, LocalPlayer player) {
        if (current != this.level) {
            this.enter(minecraft, current, player);
        }
        long now = current.getGameTime();
        this.updateLayer(current, player);
        this.sampler.refresh(minecraft);
        ChunkPos center = player.chunkPosition();
        if (now % PATROL_INTERVAL_TICKS == 0) {
            int side = 2 * PATROL_RADIUS + 1;
            this.patrol = (this.patrol + 1) % (side * side);
            this.surface.add(center.x() + this.patrol % side - PATROL_RADIUS, center.z() + this.patrol / side - PATROL_RADIUS, now);
        }
        if (this.layer != MapLayers.SURFACE && now % CAVE_CHECK_TICKS == 0) {
            for (int x = -CAVE_RADIUS; x <= CAVE_RADIUS; x++) {
                for (int z = -CAVE_RADIUS; z <= CAVE_RADIUS; z++) {
                    this.caves.refresh(center.x() + x, center.z() + z, now, CAVE_REFRESH_TICKS);
                }
            }
        }
        this.spend(current, center, now, ClientConfig.INSTANCE.map.columnsPerTick.getAsInt());
    }

    private void enter(Minecraft minecraft, ClientLevel current, LocalPlayer player) {
        this.level = current;
        this.surface.clear();
        this.caves.clear();
        this.detector.reset();
        this.layer = MapLayers.SURFACE;
        this.scan = null;
        // Os chunks que chegaram antes do atlas estar pronto não avisaram ninguém.
        int radius = minecraft.options.getEffectiveRenderDistance();
        ChunkPos center = player.chunkPosition();
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                this.surface.add(center.x() + x, center.z() + z, current.getGameTime());
            }
        }
    }

    private void updateLayer(ClientLevel current, LocalPlayer player) {
        BlockPos head = BlockPos.containing(player.getEyePosition());
        int depth = current.getHeight(Heightmap.Types.WORLD_SURFACE, head.getX(), head.getZ()) - 1 - head.getY();
        boolean underground = this.detector.tick(depth, current.getBrightness(LightLayer.SKY, head)) || current.dimensionType().hasCeiling();
        boolean allowed = ClientConfig.INSTANCE.map.caveMode.getAsBoolean() && ServerConfig.INSTANCE.atlas.caveMapEnabled.getAsBoolean();
        int next = underground && allowed ? MapLayers.follow(this.layer, player.getBlockY()) : MapLayers.SURFACE;
        if (next != this.layer) {
            this.layer = next;
            this.caves.clear();
        }
    }

    private void spend(ClientLevel current, ChunkPos center, long now, int budget) {
        int left = budget;
        while (left > 0) {
            if (this.scan == null) {
                this.scan = this.nextScan(center, now);
                if (this.scan == null) {
                    return;
                }
            }
            left -= this.advance(current, this.scan, left, now);
        }
    }

    /** As cavernas primeiro: é o que está na tela de quem está nelas. Sob um teto de rocha não há superfície para ver. */
    private @Nullable Scan nextScan(ChunkPos center, long now) {
        if (this.layer != MapLayers.SURFACE) {
            OptionalLong cave = this.caves.poll(center.x(), center.z(), now);
            if (cave.isPresent()) {
                return new Scan(cave.getAsLong(), this.layer);
            }
        }
        if (this.level == null || this.level.dimensionType().hasCeiling()) {
            return null;
        }
        OptionalLong next = this.surface.poll(center.x(), center.z(), now);
        return next.isPresent() ? new Scan(next.getAsLong(), MapLayers.SURFACE) : null;
    }

    /** Lê colunas até o fim do chunk ou do orçamento. Devolve quanto gastou. */
    private int advance(ClientLevel current, Scan job, int budget, long now) {
        int chunkX = ChunkPos.getX(job.chunk);
        int chunkZ = ChunkPos.getZ(job.chunk);
        ScanQueue queue = job.layer == MapLayers.SURFACE ? this.surface : this.caves;
        @Nullable LevelChunk chunk = loadedChunk(current, chunkX, chunkZ);
        int minX = SectionPos.sectionToBlockCoord(chunkX);
        int minZ = SectionPos.sectionToBlockCoord(chunkZ);
        MapTileKey key = MapTileKey.ofBlock(current.dimension(), job.layer, minX, minZ);
        if (chunk == null) {
            // O chunk saiu no meio da leitura; o que já foi lido vale.
            if (job.changed) {
                this.tiles.markChanged(key, chunkIndex(chunkX, chunkZ));
            }
            this.scan = null;
            return 1;
        }
        @Nullable MapRegion region = this.tiles.getOrCreate(key);
        if (region == null || job.next == 0 && !hasNeighbors(current, chunkX, chunkZ)) {
            queue.postpone(job.chunk, now);
            this.scan = null;
            return 1;
        }
        int cost = job.layer == MapLayers.SURFACE ? 1 : CAVE_COST;
        int spent = 0;
        while (job.next < 256 && spent < budget) {
            int x = minX + (job.next & 15);
            int z = minZ + (job.next >> 4);
            MapRegion.@Nullable Column column = job.layer == MapLayers.SURFACE ? this.sampler.surface(current, chunk, x, z)
                    : this.sampler.cave(current, chunk, x, z, job.layer);
            if (column != null) {
                job.changed |= region.set(x, z, column);
            }
            job.next++;
            spent += cost;
        }
        if (job.next == 256) {
            queue.markScanned(job.chunk, now);
            if (job.changed) {
                this.tiles.markChanged(key, chunkIndex(chunkX, chunkZ));
            }
            this.scan = null;
        }
        return spent;
    }

    static int chunkIndex(int chunkX, int chunkZ) {
        return Math.floorMod(chunkZ, MapRegion.CHUNKS) * MapRegion.CHUNKS + Math.floorMod(chunkX, MapRegion.CHUNKS);
    }

    /** A cor do bioma é a média dos vizinhos. Sem eles, a borda do chunk ficaria com a cor errada. */
    private static boolean hasNeighbors(ClientLevel level, int chunkX, int chunkZ) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (loadedChunk(level, chunkX + x, chunkZ + z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static @Nullable LevelChunk loadedChunk(ClientLevel level, int chunkX, int chunkZ) {
        return level.getChunkSource().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
    }
}
