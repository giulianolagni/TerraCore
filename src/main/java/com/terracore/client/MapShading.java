package com.terracore.client;

import com.terracore.atlas.MapRegion;
import com.terracore.atlas.MapRegion.Vegetation;

/** Transforma as colunas guardadas nas cores do mapa: aplica o tom da estação e as sombras do relevo. */
public final class MapShading {
    /** Luz perdida ou ganha por bloco de desnível entre uma coluna e a vizinha. */
    private static final double SLOPE_LIGHT = 0.09;
    private static final double MAX_SLOPE_LIGHT = 0.36;
    private static final int OPAQUE = 0xFF000000;

    private final double relief;
    /** Cor e peso da mistura para cada par de paleta e intensidade; nulo quando a vegetação não muda de cor. */
    private final SeasonalTint.Blend[][] blends = new SeasonalTint.Blend[Vegetation.values().length][];

    private MapShading(double relief) {
        this.relief = relief;
    }

    /** Sem estações, ou com elas desligadas no mapa. */
    public static MapShading plain(double relief) {
        return new MapShading(relief);
    }

    /** @param strength intensidade escolhida na config; 0 mantém as cores originais */
    public static MapShading seasonal(double relief, double yearProgress, double strength) {
        MapShading shading = new MapShading(relief);
        for (Vegetation vegetation : Vegetation.values()) {
            if (vegetation != Vegetation.NONE && strength > 0) {
                SeasonalTint palette = paletteOf(vegetation);
                SeasonalTint.Blend[] byBiome = new SeasonalTint.Blend[MapRegion.MAX_STRENGTH + 1];
                for (int i = 0; i < byBiome.length; i++) {
                    byBiome[i] = palette.blend(yearProgress, strength * i / MapRegion.MAX_STRENGTH);
                }
                shading.blends[vegetation.ordinal()] = byBiome;
            }
        }
        return shading;
    }

    private static SeasonalTint paletteOf(Vegetation vegetation) {
        return switch (vegetation) {
            case BIRCH -> SeasonalTint.BIRCH;
            case FOLIAGE -> SeasonalTint.FOLIAGE;
            case NONE, GRASS -> SeasonalTint.GRASS;
        };
    }

    static Vegetation vegetationOf(SeasonalTint palette) {
        return switch (palette) {
            case GRASS -> Vegetation.GRASS;
            case FOLIAGE -> Vegetation.FOLIAGE;
            case BIRCH -> Vegetation.BIRCH;
        };
    }

    /** Cor da coluna em ARGB, ou 0 (transparente) onde o jogador nunca esteve. As coordenadas são dentro da região. */
    public int color(MapRegion region, int x, int z) {
        if (!region.isExplored(x, z)) {
            return 0;
        }
        int color = this.tinted(region, x, z);
        return OPAQUE | (region.isWater(x, z) ? color : scale(color, 1 + this.relief * slopeLight(region, x, z)));
    }

    private int tinted(MapRegion region, int x, int z) {
        int color = region.rgb(x, z);
        SeasonalTint.Blend[] byBiome = this.blends[region.vegetation(x, z).ordinal()];
        if (byBiome == null) {
            return color;
        }
        SeasonalTint.Blend blend = byBiome[region.strength(x, z)];
        double gray = region.gray(x, z) / 255.0;
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double natural = color >> shift & 0xFF;
            double seasonal = (blend.target() >> shift & 0xFF) * gray;
            result |= (int) Math.round(natural + (seasonal - natural) * blend.weight()) << shift;
        }
        return result;
    }

    /**
     * Claridade da encosta, com a luz vindo do noroeste: positiva em quem está acima do vizinho desse lado. Na borda da
     * região o vizinho está em outra, então vale a inclinação medida do lado de dentro.
     */
    static double slopeLight(MapRegion region, int x, int z) {
        int climb = climb(region, x, z, 1, 0) + climb(region, x, z, 0, 1);
        return Math.clamp(climb * SLOPE_LIGHT, -MAX_SLOPE_LIGHT, MAX_SLOPE_LIGHT);
    }

    private static int climb(MapRegion region, int x, int z, int stepX, int stepZ) {
        boolean first = stepX * x + stepZ * z == 0;
        int fromX = first ? x : x - stepX;
        int fromZ = first ? z : z - stepZ;
        int toX = first ? x + stepX : x;
        int toZ = first ? z + stepZ : z;
        return region.isExplored(fromX, fromZ) && region.isExplored(toX, toZ) ? region.height(toX, toZ) - region.height(fromX, fromZ) : 0;
    }

    static int scale(int color, double light) {
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            result |= (int) Math.clamp(Math.round((color >> shift & 0xFF) * light), 0L, 255L) << shift;
        }
        return result;
    }

    /** Cor da água sobre um fundo: rasa deixa ver a areia, funda escurece. */
    static int waterOver(int water, int floor, int depth) {
        double cover = Math.min(0.94, 0.55 + 0.07 * depth);
        double dark = Math.max(0.6, 1 - 0.022 * depth);
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double mixed = (floor >> shift & 0xFF) * (1 - cover) + (water >> shift & 0xFF) * cover;
            result |= (int) Math.round(mixed * dark) << shift;
        }
        return result;
    }
}
