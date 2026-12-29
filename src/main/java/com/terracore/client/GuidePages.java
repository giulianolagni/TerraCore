package com.terracore.client;

import com.terracore.guide.GuideCategory;
import com.terracore.guide.GuideRecipe;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStackTemplate;
import org.jspecify.annotations.Nullable;

/** Contas da tela de receitas: onde fica cada espaço, quais receitas cabem em uma página e qual alternativa aparece agora. */
final class GuidePages {
    private static final int CYCLE_MILLIS = 1000;
    /** Largura da bancada do jogo, usada para todas as receitas dela. */
    private static final int CRAFTING_COLUMNS = 3;
    private static final int COLUMNS = 4;
    static final int OUTPUT_COLUMNS = 3;

    private GuidePages() {
    }

    /** Colunas em que os ingredientes são desenhados. */
    static int columns(GuideRecipe recipe) {
        return recipe.category() == GuideCategory.CRAFTING ? CRAFTING_COLUMNS : Math.clamp(recipe.inputs().size(), 1, COLUMNS);
    }

    static int rows(GuideRecipe recipe) {
        if (recipe.category() == GuideCategory.CRAFTING) {
            return Math.max(CRAFTING_COLUMNS, recipe.height());
        }
        return Math.max(1, Math.max(Math.ceilDiv(recipe.inputs().size(), COLUMNS), Math.ceilDiv(recipe.outputs().size(), OUTPUT_COLUMNS)));
    }

    /** Célula do ingrediente na grade desenhada. Uma receita com desenho mantém as posições dela. */
    static int cell(GuideRecipe recipe, int input) {
        return recipe.width() > 0 ? input / recipe.width() * columns(recipe) + input % recipe.width() : input;
    }

    /** Divide as alturas em páginas, na ordem. Uma receita mais alta que a página ocupa uma inteira. */
    static List<List<Integer>> paginate(List<Integer> heights, int available) {
        List<List<Integer>> pages = new ArrayList<>();
        List<Integer> page = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < heights.size(); i++) {
            if (!page.isEmpty() && used + heights.get(i) > available) {
                pages.add(List.copyOf(page));
                page.clear();
                used = 0;
            }
            page.add(i);
            used += heights.get(i);
        }
        if (!page.isEmpty()) {
            pages.add(List.copyOf(page));
        }
        return pages;
    }

    /**
     * Alternativa que cada espaço mostra. O item que o jogador consultou fica parado, e as listas do mesmo tamanho andam juntas,
     * para que a armadura mostrada seja a que saiu forrada.
     *
     * @param focus lista em que está o item consultado, ou nulo
     * @param at    posição dele nessa lista
     */
    record Shown(@Nullable List<ItemStackTemplate> focus, int at, long millis) {
        int in(List<ItemStackTemplate> options) {
            return this.focus != null && this.focus.size() == options.size() ? this.at : (int) (this.millis / CYCLE_MILLIS % options.size());
        }
    }
}
