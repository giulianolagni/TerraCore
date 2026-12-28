package com.terracore.shelter;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Desenho da tenda: 3 de largura, 3 de fundo e 2 de altura. Cada célula leva só os panos que dão para fora, e o meio do
 * piso fica livre para o jogador usar.
 *
 * <p>{@code side} vai de 0 a 2, da esquerda para a direita de quem olha da porta para fora; {@code depth}, da porta (0) ao
 * fundo (2).
 */
final class TentLayout {
    static final int SIZE = 3;
    static final int HEIGHT = 2;
    private static final int MIDDLE = 1;

    /** Uma célula da tenda, em coordenadas relativas à porta. */
    record Cell(int side, int depth, int layer) {
        /** Posição no mundo. A âncora é a célula de baixo da porta. */
        BlockPos at(BlockPos anchor, Direction facing) {
            return anchor.relative(facing.getClockWise(), this.side - MIDDLE).relative(facing.getOpposite(), this.depth).above(this.layer);
        }

        /** Âncora da tenda que tem esta célula na posição. */
        BlockPos anchor(BlockPos pos, Direction facing) {
            return pos.relative(facing.getClockWise(), MIDDLE - this.side).relative(facing, this.depth).below(this.layer);
        }

        boolean isDoor() {
            return this.side == MIDDLE && this.depth == 0;
        }

        /** Lados fechados por pano. */
        List<Direction> panels(Direction facing, boolean open) {
            List<Direction> panels = new ArrayList<>();
            if (this.side == 0) {
                panels.add(facing.getCounterClockWise());
            } else if (this.side == SIZE - 1) {
                panels.add(facing.getClockWise());
            }
            if (this.depth == 0 && !(this.isDoor() && open)) {
                panels.add(facing);
            } else if (this.depth == SIZE - 1) {
                panels.add(facing.getOpposite());
            }
            if (this.layer == HEIGHT - 1) {
                panels.add(Direction.UP);
            }
            return panels;
        }
    }

    /** Células com pano: todas menos o meio do piso. */
    static final List<Cell> CELLS = cells();

    private TentLayout() {
    }

    private static List<Cell> cells() {
        List<Cell> cells = new ArrayList<>();
        for (int layer = 0; layer < HEIGHT; layer++) {
            for (int depth = 0; depth < SIZE; depth++) {
                for (int side = 0; side < SIZE; side++) {
                    if (layer > 0 || side != MIDDLE || depth != MIDDLE) {
                        cells.add(new Cell(side, depth, layer));
                    }
                }
            }
        }
        return List.copyOf(cells);
    }

    /** O meio do piso, que não tem bloco da tenda mas também precisa estar livre. */
    static BlockPos middle(BlockPos anchor, Direction facing) {
        return anchor.relative(facing.getOpposite());
    }
}
