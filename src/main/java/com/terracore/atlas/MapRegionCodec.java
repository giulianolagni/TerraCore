package com.terracore.atlas;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Formato binário de um {@link MapRegion}: assinatura, versão e as colunas comprimidas. Cada canal vai separado, e a altura
 * como a diferença para a coluna anterior, porque valores parecidos lado a lado comprimem muito melhor.
 */
public final class MapRegionCodec {
    private static final int MAGIC = 0x54434D50;
    private static final int VERSION = 1;
    private static final int CHANNELS = 7;

    private MapRegionCodec() {
    }

    public static byte[] encode(MapRegion region) {
        byte[] raw = new byte[MapRegion.COLUMNS * CHANNELS];
        int last = 0;
        for (int i = 0; i < MapRegion.COLUMNS; i++) {
            int color = region.colors[i];
            int height = region.heights[i];
            int delta = height - last;
            last = height;
            raw[i] = (byte) (color >> 24);
            raw[MapRegion.COLUMNS + i] = (byte) (color >> 16);
            raw[2 * MapRegion.COLUMNS + i] = (byte) (color >> 8);
            raw[3 * MapRegion.COLUMNS + i] = (byte) color;
            raw[4 * MapRegion.COLUMNS + i] = (byte) (delta >> 8);
            raw[5 * MapRegion.COLUMNS + i] = (byte) delta;
            raw[6 * MapRegion.COLUMNS + i] = region.flags[i];
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        bytes.writeBytes(ByteBuffer.allocate(5).putInt(MAGIC).put((byte) VERSION).array());
        Deflater deflater = new Deflater(Deflater.BEST_SPEED);
        try (DeflaterOutputStream output = new DeflaterOutputStream(bytes, deflater)) {
            output.write(raw);
        } catch (IOException exception) {
            throw new IllegalStateException("Writing to memory cannot fail", exception);
        } finally {
            deflater.end();
        }
        return bytes.toByteArray();
    }

    /** @throws IOException se o arquivo está truncado, estragado ou é de uma versão desconhecida */
    public static MapRegion decode(byte[] bytes) throws IOException {
        ByteArrayInputStream input = new ByteArrayInputStream(bytes);
        DataInputStream header = new DataInputStream(input);
        if (header.readInt() != MAGIC || header.readByte() != VERSION) {
            throw new IOException("Not a map region of a known version");
        }
        byte[] raw = new byte[MapRegion.COLUMNS * CHANNELS];
        try (DataInputStream data = new DataInputStream(new InflaterInputStream(input))) {
            data.readFully(raw);
        }
        MapRegion region = new MapRegion();
        int height = 0;
        for (int i = 0; i < MapRegion.COLUMNS; i++) {
            region.colors[i] = (raw[i] & 0xFF) << 24 | (raw[MapRegion.COLUMNS + i] & 0xFF) << 16
                    | (raw[2 * MapRegion.COLUMNS + i] & 0xFF) << 8 | raw[3 * MapRegion.COLUMNS + i] & 0xFF;
            height += (short) ((raw[4 * MapRegion.COLUMNS + i] & 0xFF) << 8 | raw[5 * MapRegion.COLUMNS + i] & 0xFF);
            region.heights[i] = (short) height;
            region.flags[i] = raw[6 * MapRegion.COLUMNS + i];
        }
        return region;
    }
}
