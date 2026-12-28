package com.terracore.food;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** Como um preparo é feito, o que também define o bloco que o aceita. */
public enum PreparationMethod implements StringRepresentable {
    /** Na panela, com fogo aceso embaixo. */
    HOT("hot"),
    /** Na panela, longe do fogo. */
    COLD("cold"),
    /** No barril de fermentação, com o tempo. */
    FERMENTING("fermenting");

    public static final Codec<PreparationMethod> CODEC = StringRepresentable.fromEnum(PreparationMethod::values);
    public static final StreamCodec<ByteBuf, PreparationMethod> STREAM_CODEC =
            ByteBufCodecs.idMapper(id -> values()[id], PreparationMethod::ordinal);

    private final String name;

    PreparationMethod(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }
}
