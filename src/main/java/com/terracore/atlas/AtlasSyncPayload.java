package com.terracore.atlas;

import com.terracore.TerraCore;
import com.terracore.core.Landmarks.Landmark;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Servidor → cliente: enviado no login e quando a tenda ou o trenó do jogador muda de lugar.
 *
 * @param worldId   identifica o mundo, para o cliente guardar um mapa para cada um
 * @param landmarks só os do próprio jogador
 */
public record AtlasSyncPayload(UUID worldId, List<Landmark> landmarks) implements CustomPacketPayload {
    public static final Type<AtlasSyncPayload> TYPE = new Type<>(TerraCore.id("atlas_sync"));

    static final StreamCodec<ByteBuf, AtlasSyncPayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, AtlasSyncPayload::worldId,
            Landmark.STREAM_CODEC.apply(ByteBufCodecs.list()), AtlasSyncPayload::landmarks,
            AtlasSyncPayload::new);

    @Override
    public Type<AtlasSyncPayload> type() {
        return TYPE;
    }
}
