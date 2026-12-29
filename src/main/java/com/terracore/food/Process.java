package com.terracore.food;

/**
 * Andamento do trabalho de um bloco da cozinha.
 *
 * @param progress  parte pronta da porção atual, de 0 a 1
 * @param remaining ticks até terminar tudo o que está guardado, ou {@link #STOPPED}
 */
public record Process(double progress, long remaining) {
    /** A config parou o relógio deste trabalho. */
    public static final long STOPPED = -1;

    /** Trabalho feito em porções de tempo fixo. */
    static Process batches(long elapsed, int interval, int items, int portion) {
        return new Process((double) elapsed / interval, (long) Math.ceilDiv(items, portion) * interval - elapsed);
    }
}
