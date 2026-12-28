package com.terracore.food;

import com.terracore.TerraCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Servidor → cliente: instante do {@link SpoilageClock}, para as dicas de validade. Enviado no login e a cada dez segundos. */
public record SpoilageClockPayload(long now) implements CustomPacketPayload {
    public static final Type<SpoilageClockPayload> TYPE = new Type<>(TerraCore.id("spoilage_clock"));

    static final StreamCodec<ByteBuf, SpoilageClockPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_LONG.map(SpoilageClockPayload::new, SpoilageClockPayload::now);

    @Override
    public Type<SpoilageClockPayload> type() {
        return TYPE;
    }
}
