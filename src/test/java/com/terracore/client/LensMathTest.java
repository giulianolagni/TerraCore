package com.terracore.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.client.HudMath.Position;
import com.terracore.client.HudMath.Rect;
import com.terracore.client.LensMath.Hearts;
import java.util.List;
import org.junit.jupiter.api.Test;

class LensMathTest {
    @Test
    void panelFollowsTheConfiguredShareOfTheScreen() {
        assertEquals(new Position(0, 0), LensMath.place(0, 0, 320, 240, 100, 40, 0));
        assertEquals(new Position(110, 2), LensMath.place(0.5, 0.01, 320, 240, 100, 40, 0));
        assertEquals(new Position(220, 200), LensMath.place(1, 1, 320, 240, 100, 40, 0));
    }

    @Test
    void panelBiggerThanTheScreenStartsAtTheCorner() {
        assertEquals(new Position(0, 0), LensMath.place(1, 1, 80, 30, 100, 40, 0));
    }

    @Test
    void onlyACenteredPanelMakesRoomForBossBars() {
        assertEquals(new Position(110, 31), LensMath.place(0.5, 0.01, 320, 240, 100, 40, 31));
        assertEquals(new Position(110, 100), LensMath.place(0.5, 0.5, 320, 240, 100, 40, 31), "já estava abaixo delas");
        assertEquals(new Position(0, 2), LensMath.place(0, 0.01, 320, 240, 100, 40, 31), "no canto não há barra");
    }

    @Test
    void panelMakesRoomForTheMinimap() {
        List<Rect> minimap = List.of(new Rect(226, 6, 88, 110));
        Position centered = new Position(100, 2);
        assertEquals(centered, LensMath.avoid(centered, 120, 40, 320, 240, minimap), "não se tocam");
        assertEquals(new Position(73, 2), LensMath.avoid(new Position(85, 2), 150, 40, 320, 240, minimap), "desliza para o lado");
        List<Rect> both = List.of(new Rect(4, 4, 90, 60), new Rect(226, 6, 88, 110));
        assertEquals(new Position(85, 119), LensMath.avoid(new Position(85, 2), 150, 40, 320, 240, both), "sem lugar entre os dois, desce");
        assertEquals(new Position(0, 0), LensMath.avoid(new Position(0, 0), 320, 200, 320, 240, both), "não cabe em lugar nenhum");
    }

    @Test
    void heartsRoundUpLikeTheHealthBar() {
        assertEquals(new Hearts(10, 10, false), Hearts.of(20, 20));
        assertEquals(new Hearts(10, 3, true), Hearts.of(7, 20));
        assertEquals(new Hearts(10, 0, true), Hearts.of(0.2F, 20), "quem está vivo mostra meio coração");
        assertEquals(new Hearts(10, 0, false), Hearts.of(0, 20));
    }

    @Test
    void creaturesWithTooMuchHealthShowOnlyTheNumber() {
        assertTrue(Hearts.of(40, 40).fits());
        assertFalse(Hearts.of(300, 300).fits());
    }
}
