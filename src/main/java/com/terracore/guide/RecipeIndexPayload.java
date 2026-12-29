package com.terracore.guide;

import com.terracore.TerraCore;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Servidor → cliente: um pedaço do índice de receitas, que inteiro poderia passar do limite de um pacote. É enviado ao entrar
 * e a cada {@code /reload}.
 *
 * @param part  posição do pedaço, a partir de zero
 * @param total quantidade de pedaços
 */
public record RecipeIndexPayload(int part, int total, byte[] data) implements CustomPacketPayload {
    public static final Type<RecipeIndexPayload> TYPE = new Type<>(TerraCore.id("recipe_index"));
    static final int MAX_PART_BYTES = 512 * 1024;

    static final StreamCodec<ByteBuf, RecipeIndexPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RecipeIndexPayload::part,
            ByteBufCodecs.VAR_INT, RecipeIndexPayload::total,
            ByteBufCodecs.byteArray(MAX_PART_BYTES), RecipeIndexPayload::data,
            RecipeIndexPayload::new);

    static List<RecipeIndexPayload> split(byte[] bytes, int partSize) {
        int total = Math.max(1, Math.ceilDiv(bytes.length, partSize));
        List<RecipeIndexPayload> parts = new ArrayList<>();
        for (int part = 0; part < total; part++) {
            parts.add(new RecipeIndexPayload(part, total, Arrays.copyOfRange(bytes, part * partSize, Math.min(bytes.length, (part + 1) * partSize))));
        }
        return parts;
    }

    @Override
    public Type<RecipeIndexPayload> type() {
        return TYPE;
    }
}
