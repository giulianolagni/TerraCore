package com.terraviva.season;

/**
 * Estação em vigor, já com os efeitos derivados. É imutável porque o cliente a lê nas threads que montam os chunks.
 *
 * @param active            se o módulo está ligado; desligado, nenhum sistema deve aplicar efeitos sazonais
 * @param date              início do dia ou da fase atual
 * @param temperatureOffset quanto a estação soma à temperatura do bioma, na escala do Minecraft
 */
public record SeasonState(boolean active, SeasonDate date, float temperatureOffset) {
    public static final SeasonState INACTIVE = new SeasonState(false, new SeasonDate(0, 1), 0);

    private static final double SUMMER_WARMING = 0.3;
    private static final double WINTER_COOLING = 0.95;

    public static SeasonState of(SeasonDate date, double temperatureMultiplier) {
        SeasonDate start = date.startOfDayOrPhase();
        return new SeasonState(true, start, temperatureOffset(start.yearProgress(), temperatureMultiplier));
    }

    /**
     * Variação da temperatura ao longo do ano. No meio do inverno, com o multiplicador padrão, a planície (0,8) cai
     * abaixo do ponto de neve (0,15). Biomas frios congelam antes e degelam depois.
     */
    static float temperatureOffset(double yearProgress, double multiplier) {
        double declination = SolarCycle.declination(yearProgress);
        return (float) (declination * multiplier * (declination > 0 ? SUMMER_WARMING : WINTER_COOLING));
    }

    public SeasonPhase phase() {
        return this.date.phase();
    }

    /** Posição no ciclo de calor do ano, de -1 (meio do inverno) a 1 (meio do verão). */
    public double warmth() {
        return SolarCycle.declination(this.date.yearProgress());
    }

    /** Se o módulo está ligado e a estação atual é a informada. */
    public boolean is(Season season) {
        return this.active && this.phase().season() == season;
    }
}
