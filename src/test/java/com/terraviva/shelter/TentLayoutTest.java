package com.terraviva.shelter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class TentLayoutTest {
    private static final BlockPos ANCHOR = new BlockPos(10, 64, -5);

    @Test
    void cellsFillTheTentExceptTheMiddle() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Set<BlockPos> positions = new HashSet<>();
            for (TentLayout.Cell cell : TentLayout.CELLS) {
                assertTrue(positions.add(cell.at(ANCHOR, facing)), "célula repetida: " + cell);
                assertEquals(ANCHOR, cell.anchor(cell.at(ANCHOR, facing), facing), "âncora de " + cell + " virada para " + facing);
            }
            assertEquals(3 * 3 * 2 - 1, positions.size());
            assertFalse(positions.contains(TentLayout.middle(ANCHOR, facing)));
            assertTrue(positions.contains(ANCHOR));
        }
    }

    /** Toda face que dá para fora, menos o chão, tem pano; e nenhuma de dentro tem. */
    @Test
    void theClothClosesTheTentOnEverySide() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Map<BlockPos, TentLayout.Cell> cells = new HashMap<>();
            TentLayout.CELLS.forEach(cell -> cells.put(cell.at(ANCHOR, facing), cell));
            BlockPos middle = TentLayout.middle(ANCHOR, facing);
            cells.forEach((pos, cell) -> {
                for (Direction side : Direction.values()) {
                    BlockPos next = pos.relative(side);
                    boolean outside = !cells.containsKey(next) && !next.equals(middle) && side != Direction.DOWN;
                    assertEquals(outside, cell.panels(facing, false).contains(side), cell + " virada para " + facing + ", lado " + side);
                }
            });
        }
    }

    @Test
    void openingTheDoorOnlyRemovesTheFrontOfTheDoorCells() {
        for (TentLayout.Cell cell : TentLayout.CELLS) {
            Set<Direction> closed = new HashSet<>(cell.panels(Direction.EAST, false));
            Set<Direction> open = new HashSet<>(cell.panels(Direction.EAST, true));
            if (cell.isDoor()) {
                closed.remove(Direction.EAST);
            }
            assertEquals(closed, open, cell.toString());
        }
    }
}
