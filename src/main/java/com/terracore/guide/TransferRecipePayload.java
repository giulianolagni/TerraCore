package com.terracore.guide;

import com.terracore.TerraCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * Cliente → servidor: pede para preencher a bancada aberta com uma receita. O servidor confere tudo de novo e só move itens
 * que o jogador tem.
 *
 * @param containerId bancada que o cliente estava vendo
 * @param max         se deve pôr o máximo de cada ingrediente
 */
public record TransferRecipePayload(int containerId, Identifier recipe, boolean max) implements CustomPacketPayload {
    public static final Type<TransferRecipePayload> TYPE = new Type<>(TerraCore.id("transfer_recipe"));

    static final StreamCodec<ByteBuf, TransferRecipePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TransferRecipePayload::containerId,
            Identifier.STREAM_CODEC, TransferRecipePayload::recipe,
            ByteBufCodecs.BOOL, TransferRecipePayload::max,
            TransferRecipePayload::new);

    @Override
    public Type<TransferRecipePayload> type() {
        return TYPE;
    }
}
