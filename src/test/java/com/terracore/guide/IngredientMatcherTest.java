package com.terracore.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class IngredientMatcherTest {
    private static BitSet slots(int... slots) {
        BitSet set = new BitSet();
        for (int slot : slots) {
            set.set(slot);
        }
        return set;
    }

    @Test
    void enoughItemsMissNothing() {
        List<Set<String>> pickaxe = List.of(Set.of("oak", "birch"), Set.of("oak", "birch"), Set.of("oak", "birch"), Set.of("stick"), Set.of("stick"));
        assertEquals(slots(), IngredientMatcher.missing(pickaxe, Map.of("oak", 2, "birch", 1, "stick", 64)));
    }

    @Test
    void lackingIngredientsAreMarked() {
        List<Set<String>> torch = List.of(Set.of("coal"), Set.of("stick"));
        assertEquals(slots(0), IngredientMatcher.missing(torch, Map.of("stick", 5)));
        assertEquals(slots(0, 1), IngredientMatcher.missing(torch, Map.of()));
        assertEquals(slots(2), IngredientMatcher.missing(List.of(Set.of("a"), Set.of("a"), Set.of("a")), Map.of("a", 2)));
    }

    /** O primeiro aceita os dois itens e, se ficasse com o único "a", o segundo sobraria sem nada. */
    @Test
    void sharedItemsAreRearranged() {
        List<Set<String>> recipe = List.of(Set.of("a", "b"), Set.of("a"));
        assertEquals(slots(), IngredientMatcher.missing(recipe, Map.of("a", 1, "b", 1)));
        assertEquals(1, IngredientMatcher.missing(recipe, Map.of("a", 1)).cardinality());
    }
}
