package com.terracore.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

class ZoneIndexTest {
    private static final BlockPos CENTER = new BlockPos(-3, 64, 15);
    private static final long NOW = 100;

    private final ZoneIndex index = new ZoneIndex();

    private void put(long source, int radius, double strength, double target) {
        this.index.put(source, new ZoneIndex.Zone(CENTER, radius, strength, target, NOW + 40));
    }

    @Test
    void coversASphereAcrossChunkBorders() {
        this.put(1, 8, 1, 18);
        assertEquals(18, this.index.warm(CENTER, -30, NOW));
        assertEquals(18, this.index.warm(CENTER.east(8), -30, NOW));
        assertEquals(18, this.index.warm(CENTER.south(8), -30, NOW));
        assertEquals(18, this.index.warm(CENTER.below(8), -30, NOW));
        assertEquals(-30, this.index.warm(CENTER.east(9), -30, NOW));
        assertEquals(-30, this.index.warm(CENTER.offset(6, 0, 6), -30, NOW));
        assertEquals(-30, this.index.warm(CENTER.above(9), -30, NOW));
    }

    @Test
    void neverCoolsAndPartialStrengthWarmsPartially() {
        this.put(1, 8, 0.5, 18);
        assertEquals(-6, this.index.warm(CENTER, -30, NOW));
        assertEquals(35, this.index.warm(CENTER, 35, NOW));
    }

    @Test
    void theStrongestZoneWinsInsteadOfAdding() {
        this.put(1, 8, 0.25, 18);
        this.put(2, 8, 0.75, 18);
        assertEquals(6, this.index.warm(CENTER, -30, NOW));
        this.index.remove(2);
        assertEquals(-18, this.index.warm(CENTER, -30, NOW));
    }

    @Test
    void weakZonesDoNotStopIce() {
        this.put(1, 8, 0.49, 18);
        assertFalse(this.index.preventsFreezing(CENTER, NOW));
        this.put(1, 8, 0.5, 18);
        assertTrue(this.index.preventsFreezing(CENTER, NOW));
        assertFalse(this.index.preventsFreezing(CENTER.east(9), NOW));
    }

    @Test
    void onlyActiveStrongZonesCountAsWarmingAreas() {
        this.put(1, 8, 0.49, 18);
        this.put(2, 6, 0.5, 18);
        assertEquals(List.of(new HeatZones.Area(CENTER, 6)), this.index.warmingAreas(CENTER, NOW));
        assertEquals(List.of(), this.index.warmingAreas(CENTER.east(7), NOW));
        assertEquals(List.of(), this.index.warmingAreas(CENTER, NOW + 41));
    }

    @Test
    void zonesExpireUnlessRenewed() {
        this.put(1, 8, 1, 18);
        assertEquals(18, this.index.warm(CENTER, -30, NOW + 40));
        assertEquals(-30, this.index.warm(CENTER, -30, NOW + 41));
        assertFalse(this.index.preventsFreezing(CENTER, NOW + 41));
    }

    @Test
    void shrinkingAZoneForgetsTheOldReach() {
        this.put(1, 32, 1, 18);
        this.put(1, 4, 1, 18);
        assertEquals(-30, this.index.warm(CENTER.east(20), -30, NOW));
        this.index.remove(1);
        assertEquals(-30, this.index.warm(CENTER, -30, NOW));
    }
}
