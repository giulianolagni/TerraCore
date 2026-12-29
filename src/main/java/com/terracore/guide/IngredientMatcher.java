package com.terracore.guide;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Distribui os itens que o jogador tem entre os ingredientes de uma receita. Um item pode servir a vários ingredientes, então
 * a escolha é feita como um emparelhamento, e não na ordem em que aparecem.
 */
public final class IngredientMatcher {
    private static final int NOBODY = -1;

    private IngredientMatcher() {
    }

    /**
     * Ingredientes que ficam sem item, na melhor distribuição possível.
     *
     * @param ingredients alternativas de cada ingrediente, que gasta uma unidade
     * @param available   quantos o jogador tem de cada item
     */
    public static <T> BitSet missing(List<Set<T>> ingredients, Map<T, Integer> available) {
        // Mais unidades que ingredientes não fazem diferença.
        List<T> units = new ArrayList<>();
        available.forEach((item, count) -> {
            for (int i = Math.min(count, ingredients.size()); i > 0; i--) {
                units.add(item);
            }
        });
        int[] owner = new int[units.size()];
        Arrays.fill(owner, NOBODY);
        BitSet missing = new BitSet();
        for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
            if (!assign(ingredient, ingredients, units, owner, new BitSet())) {
                missing.set(ingredient);
            }
        }
        return missing;
    }

    /** Acha uma unidade para o ingrediente, passando os donos atuais para outras se for preciso. */
    private static <T> boolean assign(int ingredient, List<Set<T>> ingredients, List<T> units, int[] owner, BitSet visited) {
        for (int unit = 0; unit < owner.length; unit++) {
            if (!visited.get(unit) && ingredients.get(ingredient).contains(units.get(unit))) {
                visited.set(unit);
                if (owner[unit] == NOBODY || assign(owner[unit], ingredients, units, owner, visited)) {
                    owner[unit] = ingredient;
                    return true;
                }
            }
        }
        return false;
    }
}
