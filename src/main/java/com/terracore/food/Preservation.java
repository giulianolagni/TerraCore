package com.terracore.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Métodos de conservação já aplicados ao alimento; é o componente {@code terracore:preservation}. */
public record Preservation(boolean salted, boolean smoked) {
    public static final Preservation NONE = new Preservation(false, false);

    public static final Codec<Preservation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("salted", false).forGetter(Preservation::salted),
            Codec.BOOL.optionalFieldOf("smoked", false).forGetter(Preservation::smoked)
    ).apply(instance, Preservation::new));

    public static final StreamCodec<ByteBuf, Preservation> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, Preservation::salted,
            ByteBufCodecs.BOOL, Preservation::smoked,
            Preservation::new);

    public Preservation withSalt() {
        return new Preservation(true, this.smoked);
    }

    public Preservation withSmoke() {
        return new Preservation(this.salted, true);
    }
}
