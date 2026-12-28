package com.terracore.livestock;

/** Regras do estresse do frio. */
final class ColdStress {
    private static final int TICKS_PER_DAY = 24000;

    private ColdStress() {
    }

    /**
     * Se o animal fica estressado. O celeiro sozinho evita o estresse, mas quem já passou frio só se recupera depois de comer.
     *
     * @param stressed como o animal está agora
     * @param harsh se o inverno está rigoroso onde ele está
     * @param sheltered se ele está em um ambiente fechado
     * @param fed se ele comeu em um cocho há pouco tempo
     */
    static boolean next(boolean stressed, boolean harsh, boolean sheltered, boolean fed) {
        if (!harsh) {
            return false;
        }
        return !sheltered || stressed && !fed;
    }

    /** Por quanto tempo uma porção alimenta. Sem consumo, as refeições seguem o ritmo normal. */
    static long mealTicks(double consumption) {
        return consumption > 0 ? Math.round(TICKS_PER_DAY / consumption) : TICKS_PER_DAY;
    }
}
