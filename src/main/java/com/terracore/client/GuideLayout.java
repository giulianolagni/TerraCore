package com.terracore.client;

import org.jspecify.annotations.Nullable;

/**
 * Lugar da lista de itens ou dos favoritos ao lado de um inventário.
 *
 * @param x       canto esquerdo da grade
 * @param y       alto da grade
 * @param columns colunas de itens
 * @param rows    fileiras de itens
 */
record GuideLayout(int x, int y, int columns, int rows) {
    static final int CELL = 18;
    static final int MARGIN = 4;
    /** Altura da linha dos botões de página, e da busca. */
    static final int BAR_HEIGHT = 16;
    private static final int GAP = 2;
    private static final int MIN_COLUMNS = 3;
    private static final int MIN_ROWS = 2;
    /** Largura dos efeitos de poção no modo compacto, à direita do inventário. */
    static final int EFFECTS_WIDTH = 36;

    /** Entre o fim do inventário e a borda da tela, encostado nela. Nulo se não couber. */
    static @Nullable GuideLayout right(int screenWidth, int screenHeight, int inventoryRight, double share) {
        int space = Math.min(screenWidth - MARGIN - (inventoryRight + MARGIN), (int) (screenWidth * share));
        int columns = space / CELL;
        return of(screenWidth - MARGIN - columns * CELL, screenHeight, columns);
    }

    /** Entre a borda esquerda da tela e o inventário. */
    static @Nullable GuideLayout left(int screenHeight, int inventoryLeft, double share, int screenWidth) {
        return of(MARGIN, screenHeight, Math.min(inventoryLeft - 2 * MARGIN, (int) (screenWidth * share)) / CELL);
    }

    private static @Nullable GuideLayout of(int x, int screenHeight, int columns) {
        int rows = (screenHeight - 2 * (MARGIN + BAR_HEIGHT + GAP)) / CELL;
        return columns < MIN_COLUMNS || rows < MIN_ROWS ? null : new GuideLayout(x, MARGIN + BAR_HEIGHT + GAP, columns, rows);
    }

    int width() {
        return this.columns * CELL;
    }

    int right() {
        return this.x + this.width();
    }

    int bottom() {
        return this.y + this.rows * CELL;
    }

    /** Itens por página. */
    int capacity() {
        return this.columns * this.rows;
    }

    /** Quantas páginas a lista ocupa. Uma lista vazia ainda tem uma, em branco. */
    int pages(int items) {
        return Math.max(1, Math.ceilDiv(items, this.capacity()));
    }

    int cellX(int cell) {
        return this.x + cell % this.columns * CELL;
    }

    int cellY(int cell) {
        return this.y + cell / this.columns * CELL;
    }

    /** Posição do item sob o mouse dentro da página, ou -1. */
    int cellAt(double mouseX, double mouseY) {
        if (mouseX < this.x || mouseX >= this.right() || mouseY < this.y || mouseY >= this.bottom()) {
            return -1;
        }
        return (int) ((mouseY - this.y) / CELL) * this.columns + (int) ((mouseX - this.x) / CELL);
    }

    /** Se o mouse está no painel inteiro, com as barras de cima e de baixo e as margens. */
    boolean contains(double mouseX, double mouseY) {
        return mouseX >= this.x - MARGIN && mouseX < this.right() + MARGIN && mouseY >= 0 && mouseY < this.bottom() + BAR_HEIGHT + GAP + MARGIN;
    }
}
