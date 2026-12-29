package com.terracore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.atlas.MapLayers;
import com.terracore.atlas.MapRegion;
import com.terracore.atlas.MapRegion.Column;
import com.terracore.atlas.MapStorage;
import com.terracore.atlas.MapTileKey;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MapTilesTest {
    private static final MapTileKey KEY = new MapTileKey(Level.OVERWORLD, MapLayers.SURFACE, 0, 0);

    @TempDir
    private Path folder;
    private final Queue<Runnable> files = new ArrayDeque<>();
    private final List<Integer> changes = new ArrayList<>();

    private MapTiles open() {
        return new MapTiles(new MapStorage(this.folder), this.files::add, Runnable::run, (key, chunk) -> this.changes.add(chunk));
    }

    private void runFiles() {
        while (!this.files.isEmpty()) {
            this.files.remove().run();
        }
    }

    private static void draw(MapTiles tiles, MapTileKey key) {
        MapRegion region = tiles.getOrCreate(key);
        assertNotNull(region);
        region.set(1, 1, Column.plain(0x123456, 70));
        tiles.markChanged(key, 0);
    }

    @Test
    void nothingIsDrawnBeforeTheFilesAreKnown() {
        MapTiles tiles = this.open();
        assertNull(tiles.getOrCreate(KEY), "criar agora apagaria um mapa antigo");
        this.runFiles();
        assertNotNull(tiles.getOrCreate(KEY));
    }

    @Test
    void mapSurvivesLeavingTheWorld() {
        MapTiles tiles = this.open();
        this.runFiles();
        draw(tiles, KEY);
        assertEquals(List.of(0), this.changes);
        tiles.close();
        this.runFiles();

        MapTiles reopened = this.open();
        this.runFiles();
        assertNull(reopened.getOrCreate(KEY), "ainda está sendo lido");
        this.runFiles();
        assertEquals(0x123456, reopened.getOrCreate(KEY).rgb(1, 1));
    }

    @Test
    void unusedRegionsAreSavedAndLeaveTheMemory() {
        MapTiles tiles = this.open();
        this.runFiles();
        for (int x = 0; x < 100; x++) {
            draw(tiles, new MapTileKey(Level.OVERWORLD, MapLayers.SURFACE, x, 0));
        }
        for (int tick = 0; tick < 60; tick++) {
            tiles.tick();
        }
        this.runFiles();
        assertEquals(36, new MapStorage(this.folder).list().size(), "as 64 mais recentes ficam na memória");
        assertNull(tiles.get(KEY), "a primeira saiu e volta do arquivo");
        this.runFiles();
        assertTrue(tiles.get(KEY).isExplored(1, 1));
    }

    @Test
    void changesAreSavedWhilePlaying() {
        MapTiles tiles = this.open();
        this.runFiles();
        draw(tiles, KEY);
        for (int tick = 0; tick < 600; tick++) {
            tiles.get(KEY);
            tiles.tick();
        }
        this.runFiles();
        assertEquals(List.of(KEY), new MapStorage(this.folder).list());
    }
}
