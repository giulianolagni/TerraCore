package com.terracore.engineering;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** Busca da rede de calor em mapas desenhados: B é caldeira, R radiador, + tubo, ? chunk não carregado e . vazio. */
class HeatGraphTest {
    private static final int NO_LIMIT = 10000;

    /** Mapa em camadas, de baixo para cima. A primeira linha de cada camada fica em z = 0. */
    private static final class Drawing implements HeatGrid {
        private final Map<Long, HeatNode> nodes = new HashMap<>();
        private int lookups;

        private Drawing(String... layers) {
            for (int y = 0; y < layers.length; y++) {
                String[] rows = layers[y].split("\n");
                for (int z = 0; z < rows.length; z++) {
                    for (int x = 0; x < rows[z].length(); x++) {
                        this.nodes.put(BlockPos.asLong(x, y, z), switch (rows[z].charAt(x)) {
                            case 'B' -> HeatNode.BOILER;
                            case 'R' -> HeatNode.RADIATOR;
                            case '+' -> HeatNode.PIPE;
                            case '?' -> HeatNode.UNLOADED;
                            default -> HeatNode.NONE;
                        });
                    }
                }
            }
        }

        @Override
        public HeatNode nodeAt(long pos) {
            this.lookups++;
            return this.nodes.getOrDefault(pos, HeatNode.NONE);
        }

        private HeatGraph from(int x, int y, int z, int maxSize) {
            return HeatGraph.explore(this, BlockPos.asLong(x, y, z), maxSize);
        }

        private HeatGraph from(int x, int z) {
            return this.from(x, 0, z, NO_LIMIT);
        }
    }

    private static void assertNetwork(HeatGraph graph, int boilers, int pipes, int radiators) {
        assertEquals(boilers, graph.boilers().size(), "caldeiras");
        assertEquals(pipes, graph.pipes(), "tubos");
        assertEquals(radiators, graph.radiators().size(), "radiadores");
        assertEquals(boilers + pipes + radiators, graph.nodes().size(), "total");
    }

    @Test
    void lineConnectsBoilerToRadiator() {
        HeatGraph graph = new Drawing("B+++R").from(0, 0);
        assertNetwork(graph, 1, 3, 1);
        assertEquals(BlockPos.asLong(4, 0, 0), graph.radiators().getLong(0));
        assertFalse(graph.oversized());
        assertTrue(graph.edges().isEmpty());
    }

    @Test
    void outsideANetworkThereIsNothing() {
        Drawing drawing = new Drawing("B+.+R");
        assertNetwork(drawing.from(2, 0), 0, 0, 0);
        assertNetwork(drawing.from(50, 50), 0, 0, 0);
    }

    @Test
    void theResultIsTheSameFromAnyNode() {
        Drawing drawing = new Drawing("""
                B++.R
                .+.++
                R++++
                .+..B""");
        Set<Long> expected = Set.copyOf(drawing.from(0, 0).nodes());
        assertEquals(14, expected.size());
        for (long node : expected) {
            HeatGraph graph = HeatGraph.explore(drawing, node, NO_LIMIT);
            assertEquals(expected, Set.copyOf(graph.nodes()), "a partir de " + BlockPos.of(node));
            assertNetwork(graph, 2, 10, 2);
        }
    }

    @Test
    void loopsAreCountedOnce() {
        HeatGraph graph = new Drawing("""
                B++++
                .+..+
                .++++
                .+..+
                .+++R""").from(0, 0);
        assertNetwork(graph, 1, 15, 1);
    }

    @Test
    void diagonalsDoNotConnect() {
        assertNetwork(new Drawing("""
                B+.
                ..R""").from(0, 0), 1, 1, 0);
    }

    @Test
    void networksClimbBetweenFloors() {
        HeatGraph graph = new Drawing("B+", ".+", "R+").from(0, 0);
        assertNetwork(graph, 1, 3, 1);
    }

    @Test
    void machinesTouchingEachOtherConductToo() {
        assertNetwork(new Drawing("BRR").from(2, 0), 1, 0, 2);
    }

    @Test
    void cuttingAPipeSplitsTheNetworkAndRepairingItMergesAgain() {
        Drawing drawing = new Drawing("B++++R");
        long cut = BlockPos.asLong(3, 0, 0);
        drawing.nodes.put(cut, HeatNode.NONE);
        assertNetwork(drawing.from(0, 0), 1, 2, 0);
        assertNetwork(drawing.from(5, 0), 0, 1, 1);
        drawing.nodes.put(cut, HeatNode.PIPE);
        assertNetwork(drawing.from(5, 0), 1, 4, 1);
    }

    @Test
    void cuttingALoopKeepsTheOtherPath() {
        Drawing drawing = new Drawing("""
                B+++R
                .+.+.
                .+++.""");
        drawing.nodes.put(BlockPos.asLong(2, 0, 0), HeatNode.NONE);
        assertNetwork(drawing.from(0, 0), 1, 7, 1);
    }

    @Test
    void theSearchStopsAtUnloadedChunks() {
        HeatGraph graph = new Drawing("""
                B++?+R
                .+....
                .?....""").from(0, 0);
        assertNetwork(graph, 1, 3, 0);
        assertEquals(Set.of(BlockPos.asLong(3, 0, 0), BlockPos.asLong(1, 0, 2)), Set.copyOf(graph.edges()));
        assertNetwork(new Drawing("?").from(0, 0), 0, 0, 0);
    }

    @Test
    void theSizeLimitIsInclusiveAndDoesNotDependOnTheStart() {
        Drawing drawing = new Drawing("B++++++++R");
        for (int x = 0; x < 10; x++) {
            assertFalse(drawing.from(x, 0, 0, 10).oversized(), "limite exato, a partir de " + x);
            HeatGraph cropped = drawing.from(x, 0, 0, 9);
            assertTrue(cropped.oversized(), "acima do limite, a partir de " + x);
            assertEquals(9, cropped.nodes().size());
        }
    }

    @Test
    void theSearchIsLinear() {
        Drawing drawing = new Drawing();
        int side = 20;
        for (BlockPos pos : BlockPos.betweenClosed(0, 0, 0, side - 1, side - 1, side - 1)) {
            drawing.nodes.put(pos.asLong(), HeatNode.PIPE);
        }
        assertEquals(side * side * side, drawing.from(0, 0).pipes());
        assertTrue(drawing.lookups <= 8 * side * side * side, "consultas: " + drawing.lookups);
    }
}
