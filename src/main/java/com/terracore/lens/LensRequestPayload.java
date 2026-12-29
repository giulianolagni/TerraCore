package com.terracore.lens;

import com.terracore.TerraCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente → servidor: o jogador olha para isto e quer os detalhes. Repetido devagar enquanto ele continua olhando. */
public record LensRequestPayload(LensTarget target) implements CustomPacketPayload {
    public static final Type<LensRequestPayload> TYPE = new Type<>(TerraCore.id("lens_request"));

    static final StreamCodec<ByteBuf, LensRequestPayload> STREAM_CODEC = LensTarget.STREAM_CODEC.map(LensRequestPayload::new, LensRequestPayload::target);

    @Override
    public Type<LensRequestPayload> type() {
        return TYPE;
    }
}
