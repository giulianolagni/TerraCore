package com.terracore.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.terracore.atlas.MapRegion;
import com.terracore.atlas.MapTileKey;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Uma textura na placa de vídeo por região visível, usada pelo minimapa e pelo mapa. Quando um chunk muda só o pedaço dele é
 * enviado; quando a estação muda, as regiões são refeitas aos poucos e a imagem antiga fica na tela até lá.
 */
final class MapTextures {
    /** Regiões que o mapa pode mostrar de uma vez. Cada textura ocupa 256 KB. */
    static final int MAX_VISIBLE = 160;
    private static final int MAX_TEXTURES = 224;
    private static final int FULL_DRAWS_PER_TICK = 4;
    private static final int PATCHES_PER_TICK = 48;
    /** Uma textura usada há menos tempo que isto pode estar em um quadro que ainda não terminou. */
    private static final int KEEP_TICKS = 60;
    private static final int CHUNK = 16;

    private final Map<MapTileKey, Entry> entries = new HashMap<>();
    private Look look = new Look(0, 0, 0);
    private MapShading shading = MapShading.plain(0);
    private int fullDraws;
    private int patches;
    private long now;

    /**
     * O que muda a aparência de todas as regiões.
     *
     * @param step passo da cor da vegetação no ano
     */
    record Look(double relief, int step, double strength) {
    }

    private static final class Entry {
        private final GpuTexture texture;
        private final GpuTextureView view;
        private final BitSet changedChunks = new BitSet(MapRegion.CHUNKS * MapRegion.CHUNKS);
        private @Nullable Look drawn;
        private long lastUse;

        private Entry(MapTileKey key) {
            GpuDevice device = RenderSystem.getDevice();
            this.texture = device.createTexture(() -> "TerraCore map " + key.x() + ", " + key.z(),
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, MapRegion.SIZE, MapRegion.SIZE, 1, 1);
            this.view = device.createTextureView(this.texture);
        }

        private void close() {
            this.view.close();
            this.texture.close();
        }
    }

    void setLook(Look wanted, int stepsPerYear) {
        if (!wanted.equals(this.look)) {
            this.look = wanted;
            this.shading = wanted.strength == 0 ? MapShading.plain(wanted.relief)
                    : MapShading.seasonal(wanted.relief, (double) wanted.step / stepsPerYear, wanted.strength);
        }
    }

    /** A sombra de uma coluna depende dos vizinhos a oeste e ao norte, então os chunks a leste e ao sul também mudam. */
    void onChunkChanged(MapTileKey key, int chunkIndex) {
        @Nullable Entry entry = this.entries.get(key);
        if (entry != null) {
            entry.changedChunks.set(chunkIndex);
            if (chunkIndex % MapRegion.CHUNKS < MapRegion.CHUNKS - 1) {
                entry.changedChunks.set(chunkIndex + 1);
            }
            if (chunkIndex + MapRegion.CHUNKS < MapRegion.CHUNKS * MapRegion.CHUNKS) {
                entry.changedChunks.set(chunkIndex + MapRegion.CHUNKS);
            }
        }
    }

    /** Renova o orçamento e libera as texturas que saíram da tela. */
    void tick() {
        this.now++;
        this.fullDraws = FULL_DRAWS_PER_TICK;
        this.patches = PATCHES_PER_TICK;
        if (this.entries.size() > MAX_TEXTURES) {
            Iterator<Entry> entries = this.entries.values().iterator();
            while (entries.hasNext() && this.entries.size() > MAX_TEXTURES) {
                Entry entry = entries.next();
                if (this.now - entry.lastUse > KEEP_TICKS) {
                    entries.remove();
                    entry.close();
                }
            }
        }
    }

    /** Textura da região para este quadro, ou nulo se ela é inexplorada ou ainda está sendo lida. */
    @Nullable GpuTextureView get(MapTiles tiles, MapTileKey key) {
        if (!tiles.explored().contains(key)) {
            return null;
        }
        @Nullable Entry entry = this.entries.get(key);
        boolean current = entry != null && this.look.equals(entry.drawn);
        if (!current && this.fullDraws > 0 || current && !entry.changedChunks.isEmpty() && this.patches > 0) {
            @Nullable MapRegion region = tiles.get(key);
            if (region != null) {
                if (entry == null) {
                    entry = new Entry(key);
                    this.entries.put(key, entry);
                }
                if (current) {
                    this.patch(entry, region);
                } else {
                    this.fullDraws--;
                    this.upload(entry, region, 0, 0, MapRegion.SIZE);
                    entry.changedChunks.clear();
                    entry.drawn = this.look;
                }
            }
        }
        if (entry == null) {
            return null;
        }
        entry.lastUse = this.now;
        return entry.view;
    }

    private void patch(Entry entry, MapRegion region) {
        for (int chunk = entry.changedChunks.nextSetBit(0); chunk >= 0 && this.patches > 0; chunk = entry.changedChunks.nextSetBit(chunk + 1)) {
            this.patches--;
            entry.changedChunks.clear(chunk);
            this.upload(entry, region, chunk % MapRegion.CHUNKS * CHUNK, chunk / MapRegion.CHUNKS * CHUNK, CHUNK);
        }
    }

    private void upload(Entry entry, MapRegion region, int minX, int minZ, int size) {
        try (NativeImage image = new NativeImage(size, size, false)) {
            for (int z = 0; z < size; z++) {
                for (int x = 0; x < size; x++) {
                    image.setPixel(x, z, this.shading.color(region, minX + x, minZ + z));
                }
            }
            image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), entry.texture, 0, 0, minX, minZ);
        }
    }

    void close() {
        this.entries.values().forEach(Entry::close);
        this.entries.clear();
    }
}
