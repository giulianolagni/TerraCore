package com.terracore.food;

import org.jspecify.annotations.Nullable;

/** Divide os ingredientes de uma receita entre os espaços, estejam eles juntos em uma pilha ou separados. */
final class Portions {
    private Portions() {
    }

    /**
     * Quantos itens a receita tira de cada espaço, ou nulo se eles não a formam. Todo espaço ocupado precisa ser usado,
     * para que um ingrediente a mais não seja ignorado.
     *
     * @param units     ingredientes da receita, um por unidade
     * @param available itens em cada espaço
     */
    static int @Nullable [] assign(int units, int[] available, Accepts accepts) {
        int[] used = new int[available.length];
        return assign(0, units, available, used, accepts) ? used : null;
    }

    private static boolean assign(int unit, int units, int[] available, int[] used, Accepts accepts) {
        if (unit == units) {
            for (int slot = 0; slot < available.length; slot++) {
                if (available[slot] > 0 && used[slot] == 0) {
                    return false;
                }
            }
            return true;
        }
        for (int slot = 0; slot < available.length; slot++) {
            if (used[slot] < available[slot] && accepts.test(unit, slot)) {
                used[slot]++;
                if (assign(unit + 1, units, available, used, accepts)) {
                    return true;
                }
                used[slot]--;
            }
        }
        return false;
    }

    /** Se o item de um espaço serve como um dos ingredientes. */
    interface Accepts {
        boolean test(int unit, int slot);
    }
}
