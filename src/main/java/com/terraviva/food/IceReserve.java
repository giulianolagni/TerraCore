package com.terraviva.food;

/**
 * Resultado do derretimento do gelo durante um intervalo.
 *
 * @param reserve frio que sobra da unidade em uso, em ticks do {@link SpoilageClock}
 * @param used    unidades de gelo consumidas
 * @param exposed parte do intervalo em que já não havia gelo
 */
record IceReserve(long reserve, int used, long exposed) {
    /**
     * Derrete o gelo por {@code elapsed} ticks. Serve tanto para o tick comum quanto para compensar o tempo em que o chunk
     * esteve descarregado.
     *
     * @param reserve  frio que ainda resta da unidade em uso
     * @param supplies duração de cada unidade guardada, na ordem de consumo
     */
    static IceReserve melt(long reserve, long elapsed, long[] supplies) {
        long left = reserve;
        long pending = elapsed;
        int used = 0;
        while (pending > left) {
            pending -= left;
            left = 0;
            if (used == supplies.length) {
                return new IceReserve(0, used, pending);
            }
            left = supplies[used++];
        }
        return new IceReserve(left - pending, used, 0);
    }
}
