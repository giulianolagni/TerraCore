package com.terracore.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Collection;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Reserva de cada grupo de alimentos, de 0 a 100. Só traz vantagens: com a reserva vazia o jogador fica como no jogo
 * original.
 */
public record Nutrition(float protein, float vegetable, float grain, float fruit) {
    public static final Nutrition EMPTY = new Nutrition(0, 0, 0, 0);
    public static final float MAX = 100;
    /** Reserva a partir da qual o grupo conta para a variedade. */
    public static final float BALANCED = 30;

    private static final float PER_HUNGER_POINT = 5;
    private static final float LOSS_PER_DAY = 20;
    private static final float SECONDS_PER_DAY = 1200;

    /** Graus de resistência térmica a partir do segundo nível. */
    private static final double THERMAL_TOLERANCE = 4;

    static final MapCodec<Nutrition> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("protein", 0F).forGetter(Nutrition::protein),
            Codec.FLOAT.optionalFieldOf("vegetable", 0F).forGetter(Nutrition::vegetable),
            Codec.FLOAT.optionalFieldOf("grain", 0F).forGetter(Nutrition::grain),
            Codec.FLOAT.optionalFieldOf("fruit", 0F).forGetter(Nutrition::fruit)
    ).apply(instance, Nutrition::new));

    public static final StreamCodec<ByteBuf, Nutrition> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Nutrition::protein,
            ByteBufCodecs.FLOAT, Nutrition::vegetable,
            ByteBufCodecs.FLOAT, Nutrition::grain,
            ByteBufCodecs.FLOAT, Nutrition::fruit,
            Nutrition::new);

    public float get(NutritionGroup group) {
        return switch (group) {
            case PROTEIN -> this.protein;
            case VEGETABLE -> this.vegetable;
            case GRAIN -> this.grain;
            case FRUIT -> this.fruit;
        };
    }

    /** Reserva depois de uma refeição que enche {@code hungerPoints} de fome e pertence aos grupos dados. */
    Nutrition afterMeal(Collection<NutritionGroup> groups, int hungerPoints, double multiplier) {
        float gain = (float) (hungerPoints * PER_HUNGER_POINT * multiplier);
        return this.map((group, value) -> groups.contains(group) ? value + gain : value);
    }

    /** Reserva depois de {@code seconds} segundos sem comer. */
    Nutrition afterTime(double seconds) {
        float loss = (float) (seconds * LOSS_PER_DAY / SECONDS_PER_DAY);
        return this.map((group, value) -> value - loss);
    }

    /**
     * Nível do bônus: 0 com até um grupo equilibrado, 1 com dois (velocidade), 2 com três (resistência térmica) e 3 com
     * os quatro (regeneração leve). Cada nível inclui os anteriores.
     */
    public int tier() {
        int balanced = 0;
        for (NutritionGroup group : NutritionGroup.values()) {
            if (this.get(group) >= BALANCED) {
                balanced++;
            }
        }
        return Math.max(0, balanced - 1);
    }

    /** Os mesmos valores sem casas decimais, para não enviar um pacote a cada fração perdida. */
    public Nutrition rounded() {
        return this.map((group, value) -> Math.round(value));
    }

    static double thermalTolerance(int tier) {
        return tier >= 2 ? THERMAL_TOLERANCE : 0;
    }

    static boolean regenerates(int tier) {
        return tier >= 3;
    }

    private Nutrition map(Change change) {
        return new Nutrition(
                limit(change.apply(NutritionGroup.PROTEIN, this.protein)),
                limit(change.apply(NutritionGroup.VEGETABLE, this.vegetable)),
                limit(change.apply(NutritionGroup.GRAIN, this.grain)),
                limit(change.apply(NutritionGroup.FRUIT, this.fruit)));
    }

    private static float limit(float value) {
        return Math.clamp(value, 0F, MAX);
    }

    @FunctionalInterface
    private interface Change {
        float apply(NutritionGroup group, float value);
    }
}
