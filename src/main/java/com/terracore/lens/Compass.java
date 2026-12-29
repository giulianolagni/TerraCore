package com.terracore.lens;

import java.util.Locale;

/** Os oito rumos, na ordem dos ângulos do vento: a partir do leste, girando para o sul. */
enum Compass {
    EAST, SOUTHEAST, SOUTH, SOUTHWEST, WEST, NORTHWEST, NORTH, NORTHEAST;

    /** Rumo mais próximo de um ângulo em radianos. */
    static Compass of(double angle) {
        return values()[Math.floorMod(Math.round(angle / (Math.PI / 4)), values().length)];
    }

    static Compass opposite(double angle) {
        return of(angle + Math.PI);
    }

    String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
