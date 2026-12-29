package com.terracore.lens;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Uma linha do inspetor.
 *
 * @param permille parte cheia da barra atrás do texto, em milésimos, ou {@link #NO_BAR}
 */
public record LensLine(Component text, int permille) {
    public static final int NO_BAR = -1;
    private static final int FULL = 1000;
    private static final StreamCodec<ByteBuf, Integer> SHIFTED = ByteBufCodecs.VAR_INT.map(value -> value - 1, value -> value + 1);

    static final StreamCodec<RegistryFriendlyByteBuf, LensLine> STREAM_CODEC = StreamCodec.composite(
            ComponentSerialization.STREAM_CODEC, LensLine::text,
            SHIFTED, LensLine::permille,
            LensLine::new);

    public static LensLine text(Component text) {
        return new LensLine(text, NO_BAR);
    }

    /** Linha com barra. A fração é limitada de 0 a 1. */
    public static LensLine bar(Component text, double fraction) {
        return new LensLine(text, (int) Math.round(Math.clamp(fraction, 0, 1) * FULL));
    }

    public boolean hasBar() {
        return this.permille != NO_BAR;
    }

    public double fraction() {
        return (double) this.permille / FULL;
    }
}
