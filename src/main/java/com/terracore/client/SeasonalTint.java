package com.terracore.client;

/**
 * Cores da vegetação ao longo do ano. Só faz contas com cores, sem depender de classes do cliente.
 *
 * <p>Cada paleta tem uma cor e uma intensidade para o meio de cada fase; entre elas a transição é linear.
 */
public enum SeasonalTint {
    FOLIAGE(
            0x9CCB52, 0.25, 0x86C94F, 0.25, 0x86C94F, 0.10,
            0xB9B040, 0.00, 0xB9B040, 0.00, 0xB9B040, 0.12,
            0xF2B430, 0.50, 0xFF8C28, 0.85, 0xD96A2C, 0.80,
            0x8F6A48, 0.55, 0x7F6E58, 0.50, 0x84785A, 0.40),
    GRASS(
            0x93C850, 0.20, 0x86CB4E, 0.20, 0x86CB4E, 0.08,
            0xBDB65A, 0.00, 0xBDB65A, 0.08, 0xBDB65A, 0.18,
            0xD2B850, 0.40, 0xD8A848, 0.65, 0xC09858, 0.65,
            0x9C8E66, 0.55, 0x968F6C, 0.50, 0x98955F, 0.35),
    BIRCH(
            0xA6CF5A, 0.20, 0x98CC58, 0.20, 0x98CC58, 0.08,
            0xCDBE45, 0.00, 0xCDBE45, 0.00, 0xCDBE45, 0.15,
            0xF5D43C, 0.60, 0xFFD034, 0.85, 0xDDA838, 0.70,
            0x94794C, 0.50, 0x84755A, 0.50, 0x89805A, 0.40);

    private static final int PHASES = 12;

    private final int[] colors = new int[PHASES];
    private final double[] weights = new double[PHASES];

    SeasonalTint(double... frames) {
        for (int i = 0; i < PHASES; i++) {
            this.colors[i] = (int) frames[2 * i];
            this.weights[i] = frames[2 * i + 1];
        }
    }

    /**
     * Mistura a cor da estação à cor original.
     *
     * @param color        cor original; o canal alfa é mantido
     * @param yearProgress fração do ano, em [0, 1)
     * @param strength     intensidade do efeito; 0 devolve a cor original e 1 usa a paleta como definida
     */
    public int apply(int color, double yearProgress, double strength) {
        Blend blend = this.blend(yearProgress, strength);
        return color & 0xFF000000 | mixColor(color, blend.target, blend.weight);
    }

    /** O que {@link #apply} mistura à cor original nesta data. Serve para tingir muitas cores sem refazer a conta. */
    Blend blend(double yearProgress, double strength) {
        double position = yearProgress * PHASES - 0.5;
        int from = Math.floorMod((int) Math.floor(position), PHASES);
        int to = (from + 1) % PHASES;
        double fraction = position - Math.floor(position);
        double weight = Math.clamp(mix(this.weights[from], this.weights[to], fraction) * strength, 0, 1);
        return new Blend(mixColor(this.colors[from], this.colors[to], fraction), weight);
    }

    /**
     * Mistura com a cor da estação.
     *
     * @param target cor da estação, em RGB
     * @param weight fração dela, de 0 a 1
     */
    record Blend(int target, double weight) {
    }

    /**
     * Intensidade em um bioma, pela temperatura base. É total nos temperados e some nos tropicais e áridos, onde não
     * há outono, e nos de neve permanente.
     */
    public static double biomeStrength(double temperature) {
        double cold = Math.clamp((temperature + 0.3) / 0.5, 0, 1);
        double hot = Math.clamp((0.95 - temperature) / 0.1, 0, 1);
        return cold * hot;
    }

    private static int mixColor(int from, int to, double fraction) {
        int result = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            result |= (int) Math.round(mix(from >> shift & 0xFF, to >> shift & 0xFF, fraction)) << shift;
        }
        return result;
    }

    private static double mix(double from, double to, double fraction) {
        return from + (to - from) * fraction;
    }
}
