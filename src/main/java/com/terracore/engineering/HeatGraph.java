package com.terracore.engineering;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Blocos ligados entre si por tubos, encontrados com uma busca em largura.
 *
 * @param nodes     todas as posições da rede
 * @param boilers   caldeiras, na ordem em que foram encontradas
 * @param radiators radiadores, na ordem em que foram encontrados
 * @param pipes     quantidade de tubos
 * @param edges     posições vizinhas em chunks não carregados, por onde a rede pode continuar
 * @param oversized se passou do limite. Uma rede assim não conduz nada, para que o resultado não dependa de onde a busca começou
 */
record HeatGraph(LongSet nodes, LongList boilers, LongList radiators, int pipes, LongSet edges, boolean oversized) {
    private static final Direction[] DIRECTIONS = Direction.values();

    /** Explora a rede que contém {@code start}. Fora de uma rede, o resultado é vazio. */
    static HeatGraph explore(HeatGrid grid, long start, int maxSize) {
        LongOpenHashSet nodes = new LongOpenHashSet();
        LongOpenHashSet edges = new LongOpenHashSet();
        LongArrayList boilers = new LongArrayList();
        LongArrayList radiators = new LongArrayList();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        int pipes = 0;
        boolean oversized = false;
        if (isConductor(grid.nodeAt(start))) {
            nodes.add(start);
            queue.enqueue(start);
        }
        while (!queue.isEmpty()) {
            long pos = queue.dequeueLong();
            switch (grid.nodeAt(pos)) {
                case BOILER -> boilers.add(pos);
                case RADIATOR -> radiators.add(pos);
                default -> pipes++;
            }
            for (Direction direction : DIRECTIONS) {
                long next = BlockPos.offset(pos, direction);
                if (nodes.contains(next)) {
                    continue;
                }
                HeatNode node = grid.nodeAt(next);
                if (node == HeatNode.UNLOADED) {
                    edges.add(next);
                } else if (isConductor(node)) {
                    if (nodes.size() >= maxSize) {
                        oversized = true;
                    } else {
                        nodes.add(next);
                        queue.enqueue(next);
                    }
                }
            }
        }
        return new HeatGraph(nodes, boilers, radiators, pipes, edges, oversized);
    }

    private static boolean isConductor(HeatNode node) {
        return node != HeatNode.NONE && node != HeatNode.UNLOADED;
    }
}
