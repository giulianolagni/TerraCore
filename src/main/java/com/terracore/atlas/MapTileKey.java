package com.terracore.atlas;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Endereço de um {@link MapRegion}. As coordenadas são as do bloco divididas por {@link MapRegion#SIZE}. */
public record MapTileKey(ResourceKey<Level> dimension, int layer, int x, int z) {
    public static MapTileKey ofBlock(ResourceKey<Level> dimension, int layer, int blockX, int blockZ) {
        return new MapTileKey(dimension, layer, Math.floorDiv(blockX, MapRegion.SIZE), Math.floorDiv(blockZ, MapRegion.SIZE));
    }

    public int minBlockX() {
        return this.x * MapRegion.SIZE;
    }

    public int minBlockZ() {
        return this.z * MapRegion.SIZE;
    }
}
