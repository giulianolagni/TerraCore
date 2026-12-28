package com.terracore.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;

/**
 * Envelhecimento de uma pilha de alimento; é o componente {@code terracore:freshness}.
 *
 * <p>A idade nunca é gravada a cada tick: ela é derivada do {@link SpoilageClock} ao ser lida. O componente só muda
 * quando a comida troca de lugar e passa a envelhecer em outro ritmo. O instante é arredondado para uma grade, sempre
 * para mais velho, para que alimentos parecidos fiquem idênticos e se empilhem.
 *
 * @param origin instante em que a idade valia {@code age}
 * @param age    idade acumulada até {@code origin}; só é diferente de zero quando o envelhecimento está parado
 * @param rate   ritmo de envelhecimento em milésimos; 1000 é o normal e 0 é parado
 */
public record Freshness(long origin, long age, int rate) {
    public static final int NORMAL_RATE = 1000;
    /** Uma hora do jogo. */
    static final int GRID = 1000;

    public static final Codec<Freshness> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("origin").forGetter(Freshness::origin),
            Codec.LONG.optionalFieldOf("age", 0L).forGetter(Freshness::age),
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("rate", NORMAL_RATE).forGetter(Freshness::rate)
    ).apply(instance, Freshness::new));

    public static final StreamCodec<ByteBuf, Freshness> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, Freshness::origin,
            ByteBufCodecs.VAR_LONG, Freshness::age,
            ByteBufCodecs.VAR_INT, Freshness::rate,
            Freshness::new);

    /** Alimento com a idade informada neste instante, que passa a envelhecer no ritmo dado. */
    public static Freshness ofAge(long age, int rate, long now) {
        if (rate == 0) {
            return new Freshness(0, Math.ceilDiv(age, (long) GRID) * GRID, 0);
        }
        return new Freshness(Math.floorDiv(now - Math.ceilDiv(age * NORMAL_RATE, (long) rate), (long) GRID) * GRID, 0, rate);
    }

    /** Idade em ticks de envelhecimento normal. */
    public long ageAt(long now) {
        return this.age + Math.max(0, now - this.origin) * this.rate / NORMAL_RATE;
    }

    /** O mesmo alimento em outro ritmo. */
    public Freshness withRate(int newRate, long now) {
        return newRate == this.rate ? this : ofAge(this.ageAt(now), newRate, now);
    }

    /** Junta duas porções; a idade resultante é a média ponderada pelas quantidades. */
    public static Freshness blend(Freshness a, int countA, Freshness b, int countB, long now) {
        if (a.equals(b)) {
            return a;
        }
        long age = Math.ceilDiv(a.ageAt(now) * countA + b.ageAt(now) * countB, (long) (countA + countB));
        return ofAge(age, a.rate, now);
    }
}
