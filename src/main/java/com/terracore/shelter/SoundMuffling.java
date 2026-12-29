package com.terracore.shelter;

/** Quanto do som de fora ainda se ouve, de 0 a 1. */
public final class SoundMuffling {
    /** Portas e janelas fechadas. */
    static final double SEALED = 0.15;
    /** Uma chaminé ou porta aberta deixa passar mais. */
    static final double VENTILATED = 0.4;
    /** Debaixo de um teto sem paredes, como uma varanda funda. */
    private static final double COVERED = 0.5;

    /** Luz do céu, de 0 a 15, a partir da qual o lugar conta como aberto. Alcança a sombra de uma floresta. */
    private static final double OPEN_SKY_LIGHT = 8;
    private static final double SILENT_DEPTH = 16;

    private SoundMuffling() {
    }

    /** Fração do som que atravessa as paredes de um cômodo; ao ar livre, tudo. */
    public static double throughWalls(boolean enclosed, boolean ventilated) {
        if (!enclosed) {
            return 1;
        }
        return ventilated ? VENTILATED : SEALED;
    }

    /**
     * Fração do som de fora que chega a um ponto: as paredes, a cobertura e a terra por cima abafam.
     *
     * @param skyLight luz do céu no ponto, de 0 a 15
     * @param depth    blocos abaixo do terreno vizinho; negativo acima dele
     * @param strength força do abafamento, de 0 (nenhum) a 1
     */
    public static double audible(boolean enclosed, boolean ventilated, int skyLight, int depth, double strength) {
        double open = Math.clamp(skyLight / OPEN_SKY_LIGHT, 0, 1);
        double walls = enclosed ? throughWalls(true, ventilated) : COVERED + (1 - COVERED) * open;
        // No fundo de um desfiladeiro ainda se vê o céu, e o som desce por ele.
        double ground = 1 - Math.clamp(depth / SILENT_DEPTH, 0, 1) * (1 - open);
        return 1 - (1 - walls * ground) * Math.clamp(strength, 0, 1);
    }
}
