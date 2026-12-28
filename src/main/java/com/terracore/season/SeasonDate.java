package com.terracore.season;

/**
 * Um instante do calendário, contado em ticks desde o início da primavera do ano 1.
 *
 * <p>A conta é feita em ticks, e não em dias inteiros, para que as doze fases existam mesmo com estações de um dia.
 */
public record SeasonDate(long ticks, int daysPerSeason) {
    public static final int TICKS_PER_DAY = 24000;

    private static final int SEASONS_PER_YEAR = Season.values().length;

    public SeasonDate {
        if (ticks < 0) {
            throw new IllegalArgumentException("data anterior ao ano 1: " + ticks);
        }
        if (daysPerSeason < 1) {
            throw new IllegalArgumentException("estação sem dias: " + daysPerSeason);
        }
    }

    public static int daysPerYear(int daysPerSeason) {
        return daysPerSeason * SEASONS_PER_YEAR;
    }

    public static long ticksPerYear(int daysPerSeason) {
        return (long) daysPerYear(daysPerSeason) * TICKS_PER_DAY;
    }

    public int daysPerYear() {
        return daysPerYear(this.daysPerSeason);
    }

    public long ticksPerYear() {
        return ticksPerYear(this.daysPerSeason);
    }

    /** Ano atual, a partir de 1. */
    public long year() {
        return this.ticks / this.ticksPerYear() + 1;
    }

    /** Dia do ano, a partir de 1. */
    public int dayOfYear() {
        return (int) (this.yearTicks() / TICKS_PER_DAY) + 1;
    }

    /** Dias até a estação seguinte começar, de 1 ao tamanho da estação. */
    public int daysUntilNextSeason() {
        return this.daysPerSeason - (this.dayOfYear() - 1) % this.daysPerSeason;
    }

    /** Fração do ano já decorrida, em [0, 1). Zero é o início da primavera. */
    public double yearProgress() {
        return (double) this.yearTicks() / this.ticksPerYear();
    }

    public SeasonPhase phase() {
        return SeasonPhase.byIndex((int) (this.yearTicks() * SeasonPhase.COUNT / this.ticksPerYear()));
    }

    /**
     * Leva a data ao início de uma fase do mesmo ano, no primeiro dia em que o horário informado cai dentro dela.
     * Se a fase for mais curta que um dia e não contiver esse horário, o resultado é o primeiro instante da fase.
     */
    public SeasonDate withPhase(SeasonPhase phase, int timeOfDay) {
        long start = phaseStart(phase.ordinal());
        long candidate = start / TICKS_PER_DAY * TICKS_PER_DAY + timeOfDay;
        if (candidate < start) {
            candidate += TICKS_PER_DAY;
        }
        if (candidate >= phaseStart(phase.ordinal() + 1)) {
            candidate = start;
        }
        return new SeasonDate(this.yearStart() + candidate, this.daysPerSeason);
    }

    /** Leva a data a um dia do mesmo ano, de 1 a {@link #daysPerYear()}, no horário informado. */
    public SeasonDate withDayOfYear(int dayOfYear, int timeOfDay) {
        if (dayOfYear < 1 || dayOfYear > this.daysPerYear()) {
            throw new IllegalArgumentException("dia fora do ano: " + dayOfYear);
        }
        return new SeasonDate(this.yearStart() + (dayOfYear - 1L) * TICKS_PER_DAY + timeOfDay, this.daysPerSeason);
    }

    /** Converte a data para outra duração de estação, mantendo o ano, a posição no ano e o horário. */
    public SeasonDate withDaysPerSeason(int newDaysPerSeason) {
        if (newDaysPerSeason == this.daysPerSeason) {
            return this;
        }
        int day = (int) (this.yearProgress() * daysPerYear(newDaysPerSeason));
        long newTicks = (this.year() - 1) * ticksPerYear(newDaysPerSeason) + (long) day * TICKS_PER_DAY + this.ticks % TICKS_PER_DAY;
        return new SeasonDate(newTicks, newDaysPerSeason);
    }

    /**
     * Início do dia atual, ou da fase atual quando ela começou no meio do dia. Só muda quando o dia ou a fase muda,
     * por isso serve de chave para sincronizar clientes sem enviar pacotes a cada tick.
     */
    public SeasonDate startOfDayOrPhase() {
        long dayStart = this.yearTicks() / TICKS_PER_DAY * TICKS_PER_DAY;
        return new SeasonDate(this.yearStart() + Math.max(dayStart, phaseStart(this.phase().ordinal())), this.daysPerSeason);
    }

    private long yearTicks() {
        return this.ticks % this.ticksPerYear();
    }

    private long yearStart() {
        return this.ticks - this.yearTicks();
    }

    /** Primeiro tick do ano que pertence à fase. */
    private long phaseStart(int index) {
        return Math.ceilDiv(index * this.ticksPerYear(), (long) SeasonPhase.COUNT);
    }
}
