package com.terracore.disaster;

import com.terracore.TerraCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Servidor → cliente: enviado no login e quando um evento é anunciado, começa, encurta ou termina. */
public record DisasterSyncPayload(DisasterState state) implements CustomPacketPayload {
    public static final Type<DisasterSyncPayload> TYPE = new Type<>(TerraCore.id("disaster_sync"));

    static final StreamCodec<ByteBuf, DisasterSyncPayload> STREAM_CODEC =
            DisasterState.STREAM_CODEC.map(DisasterSyncPayload::new, DisasterSyncPayload::state);

    @Override
    public Type<DisasterSyncPayload> type() {
        return TYPE;
    }
}
