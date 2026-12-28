package com.terraviva.thermal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Estado térmico do corpo de um jogador.
 *
 * @param temperature temperatura corporal, em graus Celsius
 * @param wetness     umidade das roupas, de 0 a 1
 * @param stage       estágio em vigor, que não é salvo por ser derivado da temperatura
 */
public record BodyState(double temperature, double wetness, ThermalStage stage) {
    public static final BodyState NORMAL = new BodyState(BodyMath.NORMAL, 0);

    static final MapCodec<BodyState> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.DOUBLE.fieldOf("temperature").forGetter(BodyState::temperature),
            Codec.DOUBLE.fieldOf("wetness").forGetter(BodyState::wetness)
    ).apply(instance, BodyState::new));

    public BodyState(double temperature, double wetness) {
        this(temperature, wetness, ThermalStage.of(temperature));
    }
}
