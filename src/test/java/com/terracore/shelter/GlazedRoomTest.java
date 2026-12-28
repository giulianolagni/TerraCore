package com.terracore.shelter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class GlazedRoomTest {
    /** Cômodo de 4x2x4 sob um teto em y = 3. */
    private static LongSet room() {
        LongSet cells = new LongOpenHashSet();
        BlockPos.betweenClosed(0, 1, 0, 3, 2, 3).forEach(pos -> cells.add(pos.asLong()));
        return cells;
    }

    @Test
    void openAirHasNoRoof() {
        assertEquals(0, GlazedRoom.glazing(LongSet.of(), pos -> true));
    }

    @Test
    void countsOnlyTheCeilingOverEachColumn() {
        assertEquals(1, GlazedRoom.glazing(room(), pos -> BlockPos.getY(pos) == 3));
        assertEquals(0.25, GlazedRoom.glazing(room(), pos -> BlockPos.getY(pos) == 3 && BlockPos.getX(pos) == 0));
        assertEquals(0, GlazedRoom.glazing(room(), pos -> BlockPos.getY(pos) != 3), "vidro na parede ou no chão contou como teto");
    }

    @Test
    void followsSlopedCeilings() {
        LongSet cells = room();
        cells.add(BlockPos.asLong(0, 3, 0));
        assertEquals(1.0 / 16, GlazedRoom.glazing(cells, pos -> BlockPos.getY(pos) == 4));
    }
}
