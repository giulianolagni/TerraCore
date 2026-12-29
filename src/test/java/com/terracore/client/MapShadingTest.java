package com.terracore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.atlas.MapRegion;
import com.terracore.atlas.MapRegion.Column;
import com.terracore.atlas.MapRegion.Vegetation;
import org.junit.jupiter.api.Test;

class MapShadingTest {
    private static final int GREEN = 0x4A8C3A;
    private static final double MID_AUTUMN = 7.5 / 12;

    private static MapRegion slope(int step) {
        MapRegion region = new MapRegion();
        for (int z = 0; z < 8; z++) {
            for (int x = 0; x < 8; x++) {
                region.set(x, z, Column.plain(0x808080, 64 + step * (x + z)));
            }
        }
        return region;
    }

    private static int red(int color) {
        return color >> 16 & 0xFF;
    }

    @Test
    void slopesFacingTheLightAreBrighter() {
        MapShading shading = MapShading.plain(1);
        int flat = shading.color(slope(0), 3, 3);
        assertEquals(0xFF808080, flat);
        assertTrue(red(shading.color(slope(1), 3, 3)) > red(flat), "sobe para longe do noroeste");
        assertTrue(red(shading.color(slope(-1), 3, 3)) < red(flat), "desce");
        assertEquals(shading.color(slope(40), 3, 3), shading.color(slope(80), 3, 3), "um precipício não estoura a cor");
        assertEquals(flat, MapShading.plain(0).color(slope(3), 3, 3), "sem relevo");
    }

    @Test
    void borderColumnsUseTheSlopeInside() {
        MapShading shading = MapShading.plain(1);
        MapRegion region = slope(1);
        assertEquals(shading.color(region, 3, 3), shading.color(region, 0, 0));
    }

    @Test
    void unexploredIsTransparentAndWaterIsFlat() {
        MapRegion region = slope(3);
        assertEquals(0, MapShading.plain(1).color(region, 100, 100));
        region.set(4, 4, Column.water(0x2B78CC, 20));
        assertEquals(0xFF2B78CC, MapShading.plain(1).color(region, 4, 4));
    }

    @Test
    void autumnTurnsTheLeavesAndNotTheStones() {
        MapRegion region = new MapRegion();
        region.set(0, 0, new Column(GREEN, 180, 64, Vegetation.FOLIAGE, MapRegion.MAX_STRENGTH, false));
        region.set(1, 0, new Column(GREEN, 180, 64, Vegetation.FOLIAGE, 0, false));
        region.set(2, 0, Column.plain(GREEN, 64));
        MapShading autumn = MapShading.seasonal(0, MID_AUTUMN, 1);
        assertTrue(red(autumn.color(region, 0, 0)) > red(GREEN) + 40, "as folhas ficam alaranjadas");
        assertEquals(0xFF000000 | GREEN, autumn.color(region, 1, 0), "a selva não tem outono");
        assertEquals(0xFF000000 | GREEN, autumn.color(region, 2, 0));
        assertEquals(0xFF000000 | GREEN, MapShading.seasonal(0, MID_AUTUMN, 0).color(region, 0, 0), "desligado na config");
        assertNotEquals(autumn.color(region, 0, 0), MapShading.seasonal(0, 1.5 / 12, 1).color(region, 0, 0), "a primavera é outra");
    }

    @Test
    void mapMatchesTheTintOfTheWorld() {
        MapRegion region = new MapRegion();
        // Textura branca: a cor no mapa é a própria cor do bioma, como nas folhas do mundo.
        region.set(0, 0, new Column(GREEN, 255, 64, Vegetation.BIRCH, MapRegion.MAX_STRENGTH, false));
        assertEquals(SeasonalTint.BIRCH.apply(0xFF000000 | GREEN, MID_AUTUMN, 0.8), MapShading.seasonal(0, MID_AUTUMN, 0.8).color(region, 0, 0));
    }

    @Test
    void deepWaterHidesTheFloor() {
        int shallow = MapShading.waterOver(0x2B78CC, 0xE0D0A0, 1);
        int deep = MapShading.waterOver(0x2B78CC, 0xE0D0A0, 20);
        assertTrue(red(shallow) > red(deep) && (shallow & 0xFF) > (deep & 0xFF), Integer.toHexString(shallow) + " " + Integer.toHexString(deep));
    }
}
