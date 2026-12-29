package com.terracore.client;

import com.terracore.atlas.MapRegion;
import com.terracore.atlas.MapStorage;
import com.terracore.atlas.MapTileKey;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.BiConsumer;
import org.jspecify.annotations.Nullable;

/**
 * Regiões do mapa em memória. Ler e gravar acontece em ordem numa thread de arquivos; tudo o mais, na thread do jogo.
 * As que ninguém usa há um tempo saem da memória, já gravadas.
 */
final class MapTiles {
    /** Cada região ocupa cerca de meio megabyte. */
    private static final int MAX_LOADED = 64;
    /** Uma região usada há menos tempo que isto não sai da memória. */
    private static final int KEEP_TICKS = 40;
    private static final int SAVE_INTERVAL_TICKS = 600;

    private final MapStorage storage;
    private final Executor files;
    private final Executor game;
    /** Avisado de cada chunk que mudou: a região e o índice do chunk dentro dela. */
    private final BiConsumer<MapTileKey, Integer> onChange;

    private final Map<MapTileKey, Tile> loaded = new LinkedHashMap<>(16, 0.75F, true);
    private final Set<MapTileKey> loading = new HashSet<>();
    /** As que existem, em arquivo ou só na memória. */
    private final Set<MapTileKey> explored = new HashSet<>();
    private boolean listed;
    private long now;

    MapTiles(MapStorage storage, Executor files, Executor game, BiConsumer<MapTileKey, Integer> onChange) {
        this.storage = storage;
        this.files = files;
        this.game = game;
        this.onChange = onChange;
        files.execute(() -> {
            List<MapTileKey> found = storage.list();
            game.execute(() -> {
                this.explored.addAll(found);
                this.listed = true;
            });
        });
    }

    private static final class Tile {
        private final MapRegion region;
        private boolean unsaved;
        private long lastSave;
        private long lastUse;

        private Tile(MapRegion region, long now) {
            this.region = region;
            this.lastSave = now;
        }
    }

    /** Regiões exploradas, para saber quais dimensões e camadas mostrar. */
    Set<MapTileKey> explored() {
        return this.explored;
    }

    /** A região, se já está em memória. Senão começa a lê-la; nulo também se ela nunca foi explorada. */
    @Nullable MapRegion get(MapTileKey key) {
        @Nullable Tile tile = this.loaded.get(key);
        if (tile != null) {
            tile.lastUse = this.now;
            return tile.region;
        }
        if (this.explored.contains(key) && this.loading.add(key)) {
            this.files.execute(() -> {
                Optional<MapRegion> region = this.storage.read(key);
                this.game.execute(() -> {
                    this.loading.remove(key);
                    this.loaded.put(key, this.use(new Tile(region.orElseGet(MapRegion::new), this.now)));
                });
            });
        }
        return null;
    }

    /** A região para desenhar nela. Uma inexplorada é criada; nulo enquanto uma antiga ainda está sendo lida. */
    @Nullable MapRegion getOrCreate(MapTileKey key) {
        if (this.listed && !this.explored.contains(key)) {
            this.explored.add(key);
            this.loaded.put(key, this.use(new Tile(new MapRegion(), this.now)));
        }
        return this.get(key);
    }

    private Tile use(Tile tile) {
        tile.lastUse = this.now;
        return tile;
    }

    /** Chamado depois de mudar colunas de um chunk. */
    void markChanged(MapTileKey key, int chunkIndex) {
        @Nullable Tile tile = this.loaded.get(key);
        if (tile != null) {
            tile.unsaved = true;
            this.onChange.accept(key, chunkIndex);
        }
    }

    /** Grava aos poucos o que mudou e libera o que não está em uso. */
    void tick() {
        this.now++;
        Iterator<Map.Entry<MapTileKey, Tile>> tiles = this.loaded.entrySet().iterator();
        boolean saved = false;
        int excess = this.loaded.size() - MAX_LOADED;
        while (tiles.hasNext() && (excess > 0 || !saved)) {
            Map.Entry<MapTileKey, Tile> entry = tiles.next();
            Tile tile = entry.getValue();
            if (excess > 0 && this.now - tile.lastUse > KEEP_TICKS) {
                tiles.remove();
                excess--;
                if (tile.unsaved) {
                    this.save(entry.getKey(), tile.region);
                }
            } else if (!saved && tile.unsaved && this.now - tile.lastSave >= SAVE_INTERVAL_TICKS) {
                tile.unsaved = false;
                tile.lastSave = this.now;
                this.save(entry.getKey(), tile.region.copy());
                saved = true;
            } else if (excess > 0 && this.now - tile.lastUse <= KEEP_TICKS) {
                // Em ordem de uso: daqui em diante todas são mais recentes.
                excess = 0;
            }
        }
    }

    private void save(MapTileKey key, MapRegion region) {
        this.files.execute(() -> this.storage.write(key, region));
    }

    /** Grava tudo ao sair do mundo. */
    void close() {
        this.loaded.forEach((key, tile) -> {
            if (tile.unsaved) {
                this.save(key, tile.region);
            }
        });
        this.loaded.clear();
    }
}
