package com.terraviva.shelter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class RoomScanTest {
    private static final int LIMIT = 500;
    private static final long CENTER = BlockPos.asLong(2, 1, 2);

    private static final String FLOOR = "#####/#####/#####/#####/#####";
    private static final String ROOM = "#####/#...#/#...#/#...#/#####";
    private static final String ROOM_WITH_FIRE = "#####/#F..#/#...#/#...#/#####";
    private static final String ROOF = FLOOR;
    private static final String ROOF_WITH_HOLE = "#####/#.###/#####/#####/#####";
    private static final String ROOM_WITH_DOORWAY = "##.##/#...#/#...#/#...#/#####";
    private static final String ROOM_WITH_FIRE_AND_DOORWAY = "##.##/#F..#/#...#/#...#/#####";

    private static RoomScan scan(String... layers) {
        return RoomScan.scan(new AsciiGrid(layers), CENTER, LIMIT);
    }

    @Test
    void sealedRoomIsEnclosed() {
        RoomScan room = scan(FLOOR, ROOM, ROOM, ROOF);
        assertTrue(room.enclosed());
        assertEquals(18, room.volume());
        assertEquals(0, room.shafts() + room.gaps());
        assertEquals(AsciiGrid.WALL_INSULATION, room.insulation(), 1e-6);
        assertEquals(0, room.heat());
        assertEquals(0, room.smoke());
    }

    @Test
    void openFieldIsNotEnclosed() {
        assertFalse(scan(FLOOR).enclosed());
    }

    @Test
    void wallsWithoutRoofAreNotEnclosed() {
        assertFalse(scan(FLOOR, ROOM, ROOM).enclosed());
    }

    @Test
    void openPitIsOutdoors() {
        String pit = "#####/#####/##.##/#####/#####";
        assertFalse(scan(FLOOR, pit, pit, pit).enclosed());
    }

    @Test
    void openTrenchIsOutdoors() {
        String trench = "##.##/##.##/##.##/##.##/##.##";
        assertFalse(scan(FLOOR, trench, trench, trench).enclosed());
    }

    @Test
    void standingUnderTheChimneyIsStillIndoors() {
        AsciiGrid grid = new AsciiGrid(FLOOR, ROOM, ROOM, ROOF_WITH_HOLE);
        RoomScan room = RoomScan.scan(grid, BlockPos.asLong(1, 1, 1), LIMIT);
        assertTrue(room.enclosed());
        assertEquals(1, room.shafts());
    }

    @Test
    void fireInASealedRoomTrapsAllSmoke() {
        RoomScan room = scan(FLOOR, ROOM_WITH_FIRE, ROOM, ROOF);
        assertEquals(1, room.smoke(), 1e-6);
        assertEquals(AsciiGrid.CAMPFIRE.heat(), room.heat(), 1e-6);
    }

    @Test
    void roofHoleWorksAsChimney() {
        RoomScan room = scan(FLOOR, ROOM_WITH_FIRE, ROOM, ROOF_WITH_HOLE);
        assertTrue(room.enclosed(), "um furo no teto não deixa a casa ao ar livre");
        assertEquals(1, room.shafts());
        assertEquals(0, room.gaps());
        assertEquals(0, room.smoke());
        assertTrue(room.heat() > 0.9 * AsciiGrid.CAMPFIRE.heat(), "a chaminé rouba pouco calor");
    }

    @Test
    void tallChimneyWorks() {
        RoomScan room = scan(FLOOR, ROOM_WITH_FIRE, ROOM, ROOF_WITH_HOLE, ROOF_WITH_HOLE, ROOF_WITH_HOLE, ROOF_WITH_HOLE);
        assertTrue(room.enclosed());
        assertEquals(1, room.shafts());
        assertEquals(0, room.smoke());
    }

    @Test
    void cappedChimneyTrapsSmokeAgain() {
        RoomScan room = scan(FLOOR, ROOM_WITH_FIRE, ROOM, ROOF_WITH_HOLE, ROOF_WITH_HOLE, ROOF);
        assertTrue(room.enclosed());
        assertEquals(1, room.smoke(), 1e-6);
    }

    @Test
    void doorwayLeaksHeatAndPartOfTheSmoke() {
        RoomScan closed = scan(FLOOR, ROOM_WITH_FIRE, ROOM, ROOF);
        RoomScan open = scan(FLOOR, ROOM_WITH_FIRE_AND_DOORWAY, ROOM, ROOF);
        assertTrue(open.enclosed());
        assertEquals(1, open.gaps());
        assertTrue(open.heat() < closed.heat());
        assertTrue(open.insulation() < closed.insulation());
        assertTrue(open.smoke() > 0 && open.smoke() < closed.smoke());
    }

    @Test
    void highWindowDrawsTheSmokeOut() {
        RoomScan room = scan(FLOOR, ROOM_WITH_FIRE, ROOM, ROOM_WITH_DOORWAY, ROOF);
        assertTrue(room.enclosed());
        assertEquals(0, room.smoke());
    }

    @Test
    void missingWallIsOutdoors() {
        String open = "#...#/#...#/#...#/#...#/#####";
        assertFalse(scan(FLOOR, open, open, ROOF).enclosed());
    }

    @Test
    void furnaceInTheWallHeatsTheRoom() {
        RoomScan room = scan(FLOOR, "#####/f...#/#...#/#...#/#####", ROOM, ROOF);
        assertEquals(AsciiGrid.FURNACE.heat(), room.heat(), 1e-6);
        assertEquals(AsciiGrid.FURNACE.smoke(), room.smoke(), 1e-6);
    }

    @Test
    void sourceIsCountedOnce() {
        RoomScan room = scan(FLOOR, "#####/#...#/#.f.#/#...#/#####", ROOM, ROOF);
        assertFalse(room.enclosed() && room.heat() > AsciiGrid.FURNACE.heat());
        RoomScan beside = RoomScan.scan(new AsciiGrid(FLOOR, "#####/#...#/#.f.#/#...#/#####", ROOM, ROOF), BlockPos.asLong(1, 1, 1), LIMIT);
        assertEquals(AsciiGrid.FURNACE.heat(), beside.heat(), 1e-6);
    }

    @Test
    void volumeLimitStopsTheSearch() {
        AsciiGrid grid = new AsciiGrid(FLOOR, ROOM, ROOM, ROOF);
        assertTrue(RoomScan.scan(grid, CENTER, 18).enclosed());
        assertFalse(RoomScan.scan(grid, CENTER, 17).enclosed());
    }

    @Test
    void unloadedChunkCountsAsOpen() {
        assertFalse(scan(FLOOR, "#####/#...#/#...?/#...#/#####", ROOM, ROOF).enclosed());
    }

    @Test
    void largeHallsDiluteHeat() {
        String wall = "#".repeat(14);
        String inner = "#" + ".".repeat(12) + "#";
        String hall = wall + ("/" + inner).repeat(12) + "/" + wall;
        String hallWithFire = hall.replaceFirst("#\\.", "#F");
        String cover = wall + ("/" + wall).repeat(13);
        RoomScan room = RoomScan.scan(new AsciiGrid(cover, hallWithFire, hall, hall, cover), CENTER, LIMIT);
        assertTrue(room.enclosed());
        assertEquals(432, room.volume());
        assertTrue(room.heat() < AsciiGrid.CAMPFIRE.heat() / 2);
    }
}
