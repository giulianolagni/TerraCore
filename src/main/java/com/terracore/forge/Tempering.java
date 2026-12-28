package com.terracore.forge;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Têmpera permanente de uma peça, conforme o líquido em que foi resfriada. A água endurece mais e favorece o corte; o
 * óleo esfria devagar e deixa o metal mais resistente. Temperar de novo troca uma pela outra.
 */
public enum Tempering implements StringRepresentable {
    WATER(0.15, 0.10),
    OIL(0.35, 0.05);

    public static final Codec<Tempering> CODEC = StringRepresentable.fromEnum(Tempering::values);
    public static final StreamCodec<ByteBuf, Tempering> STREAM_CODEC = ByteBufCodecs.idMapper(id -> values()[Math.floorMod(id, values().length)], Tempering::ordinal);

    private final double durability;
    private final double performance;

    Tempering(double durability, double performance) {
        this.durability = durability;
        this.performance = performance;
    }

    /** Quanto a peça dura a mais. */
    public double durability() {
        return this.durability;
    }

    /** Aumento do dano e da velocidade de mineração. */
    public double performance() {
        return this.performance;
    }

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public Component getTranslatedName() {
        return Component.translatable("terracore.tempering." + this.getSerializedName());
    }
}
