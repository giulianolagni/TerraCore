package com.terraviva.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terraviva.client.HudMath.Position;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class HudMathTest {
    @Test
    void panelFollowsItsCorner() {
        assertEquals(new Position(4, 6), HudMath.place(HudAnchor.TOP_LEFT, 320, 240, 100, 50, 4, 6));
        assertEquals(new Position(216, 6), HudMath.place(HudAnchor.TOP_RIGHT, 320, 240, 100, 50, 4, 6));
        assertEquals(new Position(4, 184), HudMath.place(HudAnchor.BOTTOM_LEFT, 320, 240, 100, 50, 4, 6));
        assertEquals(new Position(216, 184), HudMath.place(HudAnchor.BOTTOM_RIGHT, 320, 240, 100, 50, 4, 6));
    }

    @ParameterizedTest
    @EnumSource(HudAnchor.class)
    void panelNeverLeavesTheScreen(HudAnchor anchor) {
        Position far = HudMath.place(anchor, 320, 240, 100, 50, 1000, 1000);
        assertTrue(far.x() >= 0 && far.x() <= 220 && far.y() >= 0 && far.y() <= 190, far.toString());
        assertEquals(new Position(0, 0), HudMath.place(anchor, 80, 40, 100, 50, 4, 4), "maior que a tela, começa no canto");
    }

    @Test
    void widePanelsRiseAboveTheHotbar() {
        assertEquals(4, HudMath.clearOfHotbar(HudAnchor.BOTTOM_LEFT, 426, 90, 4, 49), "um painel estreito fica no canto");
        assertEquals(49, HudMath.clearOfHotbar(HudAnchor.BOTTOM_LEFT, 426, 120, 4, 49));
        assertEquals(49, HudMath.clearOfHotbar(HudAnchor.BOTTOM_RIGHT, 426, 170, 4, 49));
        assertEquals(80, HudMath.clearOfHotbar(HudAnchor.BOTTOM_RIGHT, 426, 170, 80, 49), "a margem da config já bastava");
        assertEquals(4, HudMath.clearOfHotbar(HudAnchor.TOP_LEFT, 426, 170, 4, 49));
    }

    @Test
    void thermometerRisesWithTheAir() {
        assertEquals("freezing", HudMath.thermometer(-12));
        assertEquals("freezing", HudMath.thermometer(0));
        assertEquals("cold", HudMath.thermometer(8));
        assertEquals("mild", HudMath.thermometer(20));
        assertEquals("warm", HudMath.thermometer(31));
        assertEquals("hot", HudMath.thermometer(40));
    }

    @Test
    void dropletEmptiesGradually() {
        assertEquals(0, HudMath.dropletFill(0));
        assertEquals(HudMath.ICON, HudMath.dropletFill(20));
        for (int hydration = 1; hydration <= 20; hydration++) {
            assertTrue(HudMath.dropletFill(hydration) >= HudMath.dropletFill(hydration - 1), "nível " + hydration);
        }
        assertTrue(HudMath.dropletFill(1) > 1, "o último gole precisa aparecer");
        assertTrue(HudMath.dropletFill(19) < HudMath.ICON, "a gota quase cheia não pode parecer cheia");
        assertEquals(65, HudMath.hydrationPercent(13));
    }

    @Test
    void alertsPulseWithoutVanishing() {
        double min = 1;
        double max = 0;
        for (long millis = 0; millis < 3200; millis += 20) {
            double alpha = HudMath.alertAlpha(millis);
            min = Math.min(min, alpha);
            max = Math.max(max, alpha);
        }
        assertEquals(1, max, 0.01);
        assertTrue(min > 0.4 && min < 0.5, "mínimo: " + min);
    }
}
