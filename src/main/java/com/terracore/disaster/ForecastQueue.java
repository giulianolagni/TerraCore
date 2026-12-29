package com.terracore.disaster;

import com.mojang.serialization.Codec;
import com.terracore.season.Season;
import com.terracore.season.SeasonDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.LongFunction;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;
import net.minecraft.util.RandomSource;

/**
 * Fila dos próximos eventos, em ordem. É imutável e não conhece o mundo: recebe o relógio, as regras e uma função que
 * diz a estação de cada instante.
 *
 * <p>Todo evento entra na fila com uma antecedência mínima, então a previsão nunca é surpreendida. Quando o calendário,
 * o relógio ou a config muda e um evento deixa de fazer sentido, ele e os seguintes são planejados de novo, também com
 * essa antecedência.
 */
public record ForecastQueue(List<PlannedDisaster> events) {
    public static final ForecastQueue EMPTY = new ForecastQueue(List.of());
    static final Codec<ForecastQueue> CODEC = PlannedDisaster.CODEC.listOf().xmap(ForecastQueue::new, ForecastQueue::events);

    static final int LENGTH = 3;
    private static final int DAY = SeasonDate.TICKS_PER_DAY;

    /** Intervalo médio entre eventos, em estações: cerca de quatro eventos a cada três estações. */
    private static final double SEASONS_BETWEEN = 0.75;
    private static final double GAP_VARIATION = 0.25;
    private static final float MIN_SEVERITY = 0.8F;
    private static final float SEVERITY_RANGE = 0.4F;
    /** Se o relógio saltar por cima de um evento, ele ainda acontece até um dia depois. Além disso, passou. */
    static final int MAX_DELAY = DAY;

    public ForecastQueue {
        events = List.copyOf(events);
    }

    /**
     * Regras do planejamento.
     *
     * @param frequency   multiplicador da frequência de cada tipo; em 0 ele não é planejado
     * @param minDays     dias entre o fim de um evento e o começo do próximo
     * @param leadTicks   antecedência mínima
     * @param enabled     tipos permitidos
     * @param duration    duração de cada tipo, em ticks
     */
    record Rules(ToDoubleFunction<DisasterType> frequency, int minDays, int daysPerSeason, long leadTicks, Predicate<DisasterType> enabled,
            ToIntFunction<DisasterType> duration) {
        private boolean allows(DisasterType type) {
            return this.enabled.test(type) && this.frequency.applyAsDouble(type) > 0;
        }

        /** Dias entre o fim do evento anterior e o começo de um deste tipo. */
        private double averageGapDays(DisasterType type) {
            return Math.max(this.minDays, SEASONS_BETWEEN * this.daysPerSeason / this.frequency.applyAsDouble(type));
        }

        /** Maior distância possível entre o fim de um evento e o começo de um deste tipo, com a busca por uma estação válida. */
        private long maxGapTicks(DisasterType type) {
            return (long) (this.averageGapDays(type) * (1 + GAP_VARIATION) * DAY) + this.leadTicks + SeasonDate.ticksPerYear(this.daysPerSeason) + 2L * DAY;
        }
    }

    /** O evento que deve começar agora, se houver. */
    Optional<PlannedDisaster> due(long clock) {
        return this.events.stream().filter(event -> event.startsAt() <= clock && clock - event.startsAt() <= MAX_DELAY).findFirst();
    }

    /** Eventos que começam dentro do prazo informado. */
    public List<PlannedDisaster> within(long clock, long horizon) {
        return this.events.stream().filter(event -> event.startsAt() > clock && event.startsAt() - clock <= horizon).toList();
    }

    /** Descarta o que já passou ou deixou de valer e completa a fila. Devolve a própria fila se nada mudar. */
    ForecastQueue refreshed(long clock, Rules rules, LongFunction<Season> seasons, RandomSource random) {
        List<PlannedDisaster> kept = new ArrayList<>(LENGTH);
        long previousEnd = clock;
        for (PlannedDisaster event : this.events) {
            if (event.startsAt() <= clock) {
                continue;
            }
            if (!rules.allows(event.type()) || seasons.apply(event.startsAt()) != event.type().season()
                    || event.startsAt() - previousEnd > rules.maxGapTicks(event.type())) {
                break;
            }
            kept.add(event);
            previousEnd = event.startsAt() + rules.duration.applyAsInt(event.type());
        }
        if (kept.size() == LENGTH && kept.size() == this.events.size()) {
            return this;
        }
        while (kept.size() < LENGTH) {
            Optional<PlannedDisaster> next = plan(clock, previousEnd, rules, seasons, random);
            if (next.isEmpty()) {
                break;
            }
            kept.add(next.get());
            previousEnd = next.get().startsAt() + rules.duration.applyAsInt(next.get().type());
        }
        return kept.equals(this.events) ? this : new ForecastQueue(kept);
    }

    /** Sorteia o intervalo e avança dia a dia até um evento que já possa acontecer e caiba na própria estação. */
    private static Optional<PlannedDisaster> plan(long clock, long previousEnd, Rules rules, LongFunction<Season> seasons, RandomSource random) {
        double variation = 1 + GAP_VARIATION * (2 * random.nextDouble() - 1);
        ToLongFunction<DisasterType> earliest = type -> Math.max(clock + rules.leadTicks,
                previousEnd + (long) (Math.max(rules.minDays, rules.averageGapDays(type) * variation) * DAY));
        OptionalLong first = Stream.of(DisasterType.values()).filter(rules::allows).mapToLong(earliest).min();
        if (first.isEmpty()) {
            return Optional.empty();
        }
        long firstDay = Math.floorDiv(first.getAsLong(), DAY);
        int seasonTicks = rules.daysPerSeason * DAY;
        for (int offset = 0; offset <= SeasonDate.daysPerYear(rules.daysPerSeason) + 1; offset++) {
            DisasterType type = DisasterType.of(seasons.apply((firstDay + offset) * DAY));
            long start = (firstDay + offset) * DAY + type.startHour();
            int duration = rules.duration.applyAsInt(type);
            boolean fits = seasons.apply(start) == type.season()
                    && (duration >= seasonTicks - DAY || seasons.apply(start + duration - 1) == type.season());
            if (rules.allows(type) && start >= earliest.applyAsLong(type) && fits) {
                return Optional.of(new PlannedDisaster(type, start, MIN_SEVERITY + SEVERITY_RANGE * random.nextFloat(),
                        (float) (2 * Math.PI * random.nextDouble())));
            }
        }
        return Optional.empty();
    }
}
