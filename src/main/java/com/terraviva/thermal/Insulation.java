package com.terraviva.thermal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Isolamento térmico de uma peça de roupa, em graus. É também o componente {@code terraviva:insulation}.
 *
 * @param cold graus que a peça protege do frio; negativo se ela rouba calor do corpo
 * @param heat graus que a peça protege do calor; negativo se ela abafa
 */
public record Insulation(float cold, float heat) {
    public static final Insulation NONE = new Insulation(0, 0);

    public static final Codec<Insulation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.optionalFieldOf("cold", 0F).forGetter(Insulation::cold),
            Codec.FLOAT.optionalFieldOf("heat", 0F).forGetter(Insulation::heat)
    ).apply(instance, Insulation::new));

    public static final StreamCodec<ByteBuf, Insulation> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Insulation::cold,
            ByteBufCodecs.FLOAT, Insulation::heat,
            Insulation::new);

    public Insulation plus(Insulation other) {
        return new Insulation(this.cold + other.cold, this.heat + other.heat);
    }

    public Insulation times(double factor) {
        return new Insulation((float) (this.cold * factor), (float) (this.heat * factor));
    }
}
