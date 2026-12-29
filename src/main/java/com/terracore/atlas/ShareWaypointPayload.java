package com.terracore.atlas;

import com.terracore.TerraCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente → servidor: pede para mostrar um marcador no chat de todos. */
public record ShareWaypointPayload(WaypointShare share) implements CustomPacketPayload {
    public static final Type<ShareWaypointPayload> TYPE = new Type<>(TerraCore.id("share_waypoint"));

    static final StreamCodec<ByteBuf, ShareWaypointPayload> STREAM_CODEC =
            WaypointShare.STREAM_CODEC.map(ShareWaypointPayload::new, ShareWaypointPayload::share);

    @Override
    public Type<ShareWaypointPayload> type() {
        return TYPE;
    }
}
