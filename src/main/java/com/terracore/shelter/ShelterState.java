package com.terracore.shelter;

/**
 * O ambiente construído em volta de um ponto.
 *
 * @param enclosed   se está em um cômodo fechado
 * @param ventilated se o cômodo tem alguma abertura, como a chaminé
 * @param insulation isolamento das paredes, de 0 a 1
 * @param heat       graus somados pelas fontes próximas; negativo perto de blocos frios
 * @param smoke      fumaça presa no cômodo, em que 1 equivale a uma fogueira
 * @param volume     blocos de ar do cômodo; zero ao ar livre
 */
public record ShelterState(boolean enclosed, boolean ventilated, double insulation, double heat, double smoke, int volume) {
    /** Resposta neutra, usada também quando o módulo está desligado. */
    public static final ShelterState NONE = outdoors(0);

    static ShelterState outdoors(double heat) {
        return new ShelterState(false, true, 0, heat, 0, 0);
    }
}
