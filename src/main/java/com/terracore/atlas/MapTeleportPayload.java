package com.terracore.atlas;

import com.terracore.TerraCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Cliente → servidor: pede para ir a um ponto do mapa. Só vale no criativo ou para operadores.
 *
 * @param exactHeight se a altura é a de um marcador. Senão o servidor procura a superfície
 */
public record MapTeleportPayload(GlobalPos target, boolean exactHeight) implements CustomPacketPayload {
    public static final Type<MapTeleportPayload> TYPE = new Type<>(TerraCore.id("map_teleport"));

    static final StreamCodec<ByteBuf, MapTeleportPayload> STREAM_CODEC = StreamCodec.composite(
            GlobalPos.STREAM_CODEC, MapTeleportPayload::target,
            ByteBufCodecs.BOOL, MapTeleportPayload::exactHeight,
            MapTeleportPayload::new);

    @Override
    public Type<MapTeleportPayload> type() {
        return TYPE;
    }
}
