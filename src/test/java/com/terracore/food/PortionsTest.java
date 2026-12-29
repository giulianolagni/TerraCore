package com.terracore.food;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** A divisão dos ingredientes entre os espaços. Cada letra é um item; cada ingrediente lista as letras que aceita. */
class PortionsTest {
    private static int @Nullable [] assign(List<String> recipe, String slots, int... counts) {
        return Portions.assign(recipe.size(), counts, (unit, slot) -> recipe.get(unit).indexOf(slots.charAt(slot)) >= 0);
    }

    @Test
    void orderDoesNotMatter() {
        List<String> stew = List.of("m", "v", "g");
        assertArrayEquals(new int[] {1, 1, 1}, assign(stew, "mvg", 1, 1, 1));
        assertArrayEquals(new int[] {1, 1, 1}, assign(stew, "gmv", 5, 1, 9));
    }

    @Test
    void repeatedIngredientsComeFromOneStackOrSeveral() {
        List<String> jam = List.of("b", "b", "b", "s");
        assertArrayEquals(new int[] {3, 1}, assign(jam, "bs", 8, 8));
        assertArrayEquals(new int[] {2, 1, 1}, assign(jam, "bbs", 2, 1, 1));
        assertNull(assign(jam, "bs", 2, 8), "faltam frutas");
    }

    /** O primeiro ingrediente aceita as duas letras e, se ficasse com a errada, o segundo sobraria sem par. */
    @Test
    void sharedIngredientsAreRearranged() {
        assertArrayEquals(new int[] {1, 1}, assign(List.of("ab", "a"), "ab", 1, 1));
    }

    @Test
    void strayItemsAreNotIgnored() {
        List<String> soup = List.of("v", "g");
        assertNull(assign(soup, "vgx", 1, 1, 1));
        assertNull(assign(soup, "v", 4));
        assertArrayEquals(new int[] {1, 0, 1}, assign(soup, "vxg", 1, 0, 1), "um espaço vazio não atrapalha");
    }
}
