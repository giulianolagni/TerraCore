package com.terracore.atlas;

import java.util.Optional;

/** Camadas do mapa: a superfície e, debaixo da terra, uma fatia a cada 16 blocos de altura. */
public final class MapLayers {
    /** Fora do alcance de qualquer fatia. */
    public static final int SURFACE = Integer.MIN_VALUE;
    public static final int SLICE_HEIGHT = 16;

    private static final String SURFACE_FOLDER = "surface";
    private static final String CAVE_PREFIX = "cave_";
    /** Quanto o jogador precisa passar da borda para o mapa trocar de fatia. Evita alternar a cada pulo. */
    private static final int MARGIN = 2;

    private MapLayers() {
    }

    public static int sliceAt(int y) {
        return Math.floorDiv(y, SLICE_HEIGHT);
    }

    public static int bottomOf(int slice) {
        return slice * SLICE_HEIGHT;
    }

    public static int topOf(int slice) {
        return bottomOf(slice) + SLICE_HEIGHT - 1;
    }

    /** Fatia de quem está na altura {@code y} e via a fatia {@code current}. */
    public static int follow(int current, int y) {
        boolean near = current != SURFACE && y >= bottomOf(current) - MARGIN && y <= topOf(current) + MARGIN;
        return near ? current : sliceAt(y);
    }

    static String folderName(int layer) {
        return layer == SURFACE ? SURFACE_FOLDER : CAVE_PREFIX + layer;
    }

    static Optional<Integer> parseFolder(String name) {
        if (name.equals(SURFACE_FOLDER)) {
            return Optional.of(SURFACE);
        }
        return name.matches(CAVE_PREFIX + "-?\\d{1,4}") ? Optional.of(Integer.parseInt(name.substring(CAVE_PREFIX.length()))) : Optional.empty();
    }
}
