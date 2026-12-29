package com.terracore.atlas;

import java.util.Arrays;

/**
 * Pedaço de 256 por 256 blocos do mapa, em uma camada. Cada coluna guarda a cor sem o tom da estação, que é aplicado ao
 * desenhar: assim o mapa inteiro acompanha o ano, inclusive onde o jogador não voltou.
 */
public final class MapRegion {
    public static final int SIZE = 256;
    public static final int CHUNKS = SIZE / 16;
    static final int COLUMNS = SIZE * SIZE;

    private static final int KIND_MASK = 0b11;
    private static final int STRENGTH_SHIFT = 2;
    private static final int STRENGTH_MASK = 0b1111;
    private static final int WATER = 1 << 6;
    private static final int EXPLORED = 1 << 7;
    /** Maior valor da intensidade do tom da estação em um bioma. */
    public static final int MAX_STRENGTH = STRENGTH_MASK;

    final int[] colors;
    final short[] heights;
    final byte[] flags;

    public MapRegion() {
        this(new int[COLUMNS], new short[COLUMNS], new byte[COLUMNS]);
    }

    MapRegion(int[] colors, short[] heights, byte[] flags) {
        this.colors = colors;
        this.heights = heights;
        this.flags = flags;
    }

    public MapRegion copy() {
        return new MapRegion(this.colors.clone(), this.heights.clone(), this.flags.clone());
    }

    public static int index(int x, int z) {
        return (z & SIZE - 1) << 8 | x & SIZE - 1;
    }

    /** Guarda uma coluna. Devolve se algo mudou. */
    public boolean set(int x, int z, Column column) {
        int index = index(x, z);
        int color = column.gray << 24 | column.rgb & 0xFFFFFF;
        byte flag = (byte) (EXPLORED | column.vegetation.ordinal() | column.strength << STRENGTH_SHIFT | (column.water ? WATER : 0));
        short height = (short) column.height;
        if (this.colors[index] == color && this.heights[index] == height && this.flags[index] == flag) {
            return false;
        }
        this.colors[index] = color;
        this.heights[index] = height;
        this.flags[index] = flag;
        return true;
    }

    public boolean isExplored(int x, int z) {
        return (this.flags[index(x, z)] & EXPLORED) != 0;
    }

    public int height(int x, int z) {
        return this.heights[index(x, z)];
    }

    public boolean isWater(int x, int z) {
        return (this.flags[index(x, z)] & WATER) != 0;
    }

    public Vegetation vegetation(int x, int z) {
        return Vegetation.VALUES[this.flags[index(x, z)] & KIND_MASK];
    }

    public int strength(int x, int z) {
        return this.flags[index(x, z)] >> STRENGTH_SHIFT & STRENGTH_MASK;
    }

    /** Cor fora do outono e do inverno, em RGB. */
    public int rgb(int x, int z) {
        return this.colors[index(x, z)] & 0xFFFFFF;
    }

    /** Brilho da textura antes de receber a cor do bioma, de 0 a 255. */
    public int gray(int x, int z) {
        return this.colors[index(x, z)] >>> 24;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof MapRegion region && Arrays.equals(this.colors, region.colors) && Arrays.equals(this.heights, region.heights)
                && Arrays.equals(this.flags, region.flags);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * Arrays.hashCode(this.colors) + Arrays.hashCode(this.heights)) + Arrays.hashCode(this.flags);
    }

    /** Que paleta da estação a coluna segue. O ordinal vai para o arquivo: não mude a ordem. */
    public enum Vegetation {
        NONE,
        GRASS,
        FOLIAGE,
        BIRCH;

        private static final Vegetation[] VALUES = values();
    }

    /**
     * O que se vê de cima em uma coluna.
     *
     * @param gray     brilho da textura, para refazer a mistura com a cor da estação
     * @param strength quanto a estação muda a cor neste bioma, de 0 a {@link #MAX_STRENGTH}
     * @param height   altura do chão, da qual sai o relevo
     */
    public record Column(int rgb, int gray, int height, Vegetation vegetation, int strength, boolean water) {
        public static Column plain(int rgb, int height) {
            return new Column(rgb, 0, height, Vegetation.NONE, 0, false);
        }

        public static Column water(int rgb, int height) {
            return new Column(rgb, 0, height, Vegetation.NONE, 0, true);
        }
    }
}
