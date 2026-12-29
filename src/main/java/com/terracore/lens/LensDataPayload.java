package com.terracore.lens;

import com.terracore.TerraCore;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Servidor → cliente: detalhes do que o jogador olha. O alvo volta junto, para uma resposta atrasada não aparecer em outro. */
public record LensDataPayload(LensTarget target, List<LensLine> lines) implements CustomPacketPayload {
    public static final Type<LensDataPayload> TYPE = new Type<>(TerraCore.id("lens_data"));

    static final StreamCodec<RegistryFriendlyByteBuf, LensDataPayload> STREAM_CODEC = StreamCodec.composite(
            LensTarget.STREAM_CODEC, LensDataPayload::target,
            LensLine.STREAM_CODEC.apply(ByteBufCodecs.list()), LensDataPayload::lines,
            LensDataPayload::new);

    @Override
    public Type<LensDataPayload> type() {
        return TYPE;
    }
}
