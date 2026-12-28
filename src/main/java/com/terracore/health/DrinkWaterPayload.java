package com.terracore.health;

import com.terracore.TerraCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Cliente → servidor: pedido para beber com as mãos da água à frente. O servidor refaz todas as verificações. */
public record DrinkWaterPayload() implements CustomPacketPayload {
    public static final Type<DrinkWaterPayload> TYPE = new Type<>(TerraCore.id("drink_water"));

    static final StreamCodec<ByteBuf, DrinkWaterPayload> STREAM_CODEC = StreamCodec.unit(new DrinkWaterPayload());

    @Override
    public Type<DrinkWaterPayload> type() {
        return TYPE;
    }
}
