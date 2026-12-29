package com.terracore.guide;

import com.terracore.TerraCore;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.Item;

/**
 * Cliente → servidor: pede um item da lista. Só vale com {@code server.recipeGuideCheatMode} ligado, no criativo ou para
 * operadores.
 *
 * @param fullStack uma pilha inteira, em vez de uma unidade
 */
public record CheatItemPayload(Holder<Item> item, boolean fullStack) implements CustomPacketPayload {
    public static final Type<CheatItemPayload> TYPE = new Type<>(TerraCore.id("cheat_item"));

    static final StreamCodec<RegistryFriendlyByteBuf, CheatItemPayload> STREAM_CODEC = StreamCodec.composite(
            Item.STREAM_CODEC, CheatItemPayload::item,
            ByteBufCodecs.BOOL, CheatItemPayload::fullStack,
            CheatItemPayload::new);

    @Override
    public Type<CheatItemPayload> type() {
        return TYPE;
    }
}
