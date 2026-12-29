package com.terracore.atlas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.atlas.MapRegion.Column;
import com.terracore.atlas.MapRegion.Vegetation;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MapStorageTest {
    @TempDir
    private Path folder;

    private static MapRegion terrain() {
        MapRegion region = new MapRegion();
        Random random = new Random(7);
        for (int z = 0; z < MapRegion.SIZE; z++) {
            for (int x = 0; x < MapRegion.SIZE / 2; x++) {
                int height = (int) (70 + 20 * Math.sin(x / 20.0) + 10 * Math.cos(z / 15.0));
                region.set(x, z, new Column(0x4A8C3A + random.nextInt(4), 150, height, Vegetation.GRASS, 12, false));
            }
        }
        region.set(200, 200, Column.water(0x2B78CC, -60));
        region.set(201, 200, Column.plain(0xFFFFFF, 2000));
        return region;
    }

    @Test
    void columnsKeepEveryField() {
        MapRegion region = new MapRegion();
        assertFalse(region.isExplored(3, 4));
        assertTrue(region.set(-253, 260, new Column(0x123456, 200, -12, Vegetation.BIRCH, 9, false)), "coordenadas do mundo caem na região");
        assertFalse(region.set(3, 4, new Column(0x123456, 200, -12, Vegetation.BIRCH, 9, false)), "nada mudou");
        assertEquals(0x123456, region.rgb(3, 4));
        assertEquals(200, region.gray(3, 4));
        assertEquals(-12, region.height(3, 4));
        assertEquals(Vegetation.BIRCH, region.vegetation(3, 4));
        assertEquals(9, region.strength(3, 4));
        assertFalse(region.isWater(3, 4));
        region.set(3, 4, Column.water(0, 62));
        assertTrue(region.isWater(3, 4) && region.isExplored(3, 4));
    }

    @Test
    void regionRoundTripsCompressed() throws IOException {
        MapRegion region = terrain();
        byte[] bytes = MapRegionCodec.encode(region);
        assertEquals(region, MapRegionCodec.decode(bytes));
        assertTrue(bytes.length < MapRegion.COLUMNS, "menos de um byte por coluna: " + bytes.length);
    }

    @Test
    void damagedRegionIsRejected() {
        byte[] bytes = MapRegionCodec.encode(terrain());
        assertThrows(IOException.class, () -> MapRegionCodec.decode(Arrays.copyOf(bytes, bytes.length / 2)));
        assertThrows(IOException.class, () -> MapRegionCodec.decode(new byte[] {1, 2, 3, 4, 5, 6}));
        bytes[4] = 99;
        assertThrows(IOException.class, () -> MapRegionCodec.decode(bytes), "versão desconhecida");
    }

    @Test
    void eachDimensionAndLayerHasItsFiles() {
        MapStorage storage = new MapStorage(this.folder);
        ResourceKey<Level> modded = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("other_mod", "sky/high_lands"));
        MapTileKey surface = new MapTileKey(Level.OVERWORLD, MapLayers.SURFACE, -3, 12);
        MapTileKey cave = new MapTileKey(Level.OVERWORLD, -4, -3, 12);
        MapTileKey other = new MapTileKey(modded, MapLayers.SURFACE, 0, 0);
        MapRegion region = terrain();
        storage.write(surface, region);
        storage.write(cave, new MapRegion());
        storage.write(other, region);
        assertEquals(Set.of(surface, cave, other), Set.copyOf(storage.list()));
        assertEquals(Optional.of(region), storage.read(surface));
        assertEquals(Optional.of(new MapRegion()), storage.read(cave));
        assertEquals(Optional.empty(), storage.read(new MapTileKey(Level.NETHER, MapLayers.SURFACE, -3, 12)));
    }

    @Test
    void strangeFilesAreIgnored() throws IOException {
        Path layer = Files.createDirectories(this.folder.resolve("minecraft~overworld").resolve("surface"));
        Files.write(layer.resolve("0.0.tcmap"), new byte[] {1, 2, 3});
        Files.writeString(layer.resolve("notes.txt"), "?");
        Files.createDirectories(this.folder.resolve("somewhere").resolve("surface"));
        MapStorage storage = new MapStorage(this.folder);
        assertEquals(1, storage.list().size());
        assertEquals(Optional.empty(), storage.read(storage.list().getFirst()), "estragado conta como inexplorado");
        assertEquals(0, new MapStorage(this.folder.resolve("missing")).list().size());
    }

    @Test
    void worldsWithTheSameNameAreSeparate() {
        UUID id = new UUID(1, 2);
        assertEquals("Meu_mundo_1_-" + id, MapStorage.folderName("Meu mundo (1)", id));
        assertEquals("server-" + id, MapStorage.folderName(null, id));
        assertFalse(MapStorage.folderName("..", id).contains(".."), "o nome não sai da pasta");
    }

    @Test
    void slicesFollowThePlayerWithoutFlickering() {
        assertEquals(-1, MapLayers.sliceAt(-1));
        assertEquals(-16, MapLayers.bottomOf(-1));
        assertEquals(2, MapLayers.follow(MapLayers.SURFACE, 40));
        assertEquals(2, MapLayers.follow(2, 49), "um pulo na borda não troca a fatia");
        assertEquals(3, MapLayers.follow(2, 50));
        assertEquals(1, MapLayers.follow(2, 29));
        for (int layer : new int[] {MapLayers.SURFACE, -4, 0, 19}) {
            assertEquals(Optional.of(layer), MapLayers.parseFolder(MapLayers.folderName(layer)));
        }
    }

    @Test
    void unknownDimensionsGetAReadableName() {
        assertEquals("Sky High Lands", AtlasDimensions.readable(Identifier.fromNamespaceAndPath("other_mod", "sky/high_lands")));
    }
}
