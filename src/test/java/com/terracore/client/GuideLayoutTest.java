package com.terracore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GuideLayoutTest {
    /** Um inventário de 176 pixels no centro de telas de vários tamanhos. */
    @ParameterizedTest
    @CsvSource({"427, 240, 0.35", "480, 270, 0.5", "640, 360, 0.35", "960, 540, 0.1"})
    void panelsNeverCoverTheInventory(int width, int height, double share) {
        int left = (width - 176) / 2;
        GuideLayout list = GuideLayout.right(width, height, left + 176, share);
        assertNotNull(list);
        assertTrue(list.x() > left + 176 && list.right() <= width - GuideLayout.MARGIN, list.toString());
        assertTrue(list.width() <= width * share, "mais larga que a config permite");
        assertTrue(list.bottom() + GuideLayout.BAR_HEIGHT < height, "a busca saiu da tela");
        GuideLayout pins = GuideLayout.left(height, left, share, width);
        assertNotNull(pins);
        assertTrue(pins.x() >= 0 && pins.right() < left, pins.toString());
    }

    @Test
    void panelHidesWhenThereIsNoRoom() {
        assertNull(GuideLayout.right(320, 240, 290, 0.35));
        assertNull(GuideLayout.right(427, 60, 300, 0.35), "tela baixa demais");
        assertNull(GuideLayout.left(240, 40, 0.35, 320));
    }

    @Test
    void cellsMatchTheMouse() {
        GuideLayout layout = new GuideLayout(100, 22, 5, 4);
        for (int cell = 0; cell < layout.capacity(); cell++) {
            assertEquals(cell, layout.cellAt(layout.cellX(cell), layout.cellY(cell)));
            assertEquals(cell, layout.cellAt(layout.cellX(cell) + 17.9, layout.cellY(cell) + 17.9));
        }
        assertEquals(-1, layout.cellAt(99, 30));
        assertEquals(-1, layout.cellAt(layout.right(), 30));
        assertEquals(-1, layout.cellAt(120, layout.bottom()));
        assertTrue(layout.contains(120, 5), "a barra de cima é do painel");
        assertFalse(layout.contains(80, 30));
    }

    @Test
    void pagesHoldEveryItem() {
        GuideLayout layout = new GuideLayout(0, 0, 5, 4);
        assertEquals(1, layout.pages(0));
        assertEquals(1, layout.pages(20));
        assertEquals(2, layout.pages(21));
    }
}
