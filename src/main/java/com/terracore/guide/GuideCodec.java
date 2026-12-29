package com.terracore.guide;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStackTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

/**
 * O índice em bytes. As listas de alternativas, como "qualquer tábua", se repetem em centenas de receitas: cada uma é escrita
 * uma vez, e as receitas só citam o número dela.
 */
final class GuideCodec {
    private static final StreamCodec<RegistryFriendlyByteBuf, List<ItemStackTemplate>> OPTIONS =
            ItemStackTemplate.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> NOTES = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list());

    private GuideCodec() {
    }

    static byte[] encode(RegistryAccess registries, List<GuideRecipe> recipes) {
        Map<List<ItemStackTemplate>, Integer> palette = new LinkedHashMap<>();
        for (GuideRecipe recipe : recipes) {
            recipe.inputs().forEach(options -> palette.putIfAbsent(options, palette.size()));
            recipe.outputs().forEach(options -> palette.putIfAbsent(options, palette.size()));
        }
        RegistryFriendlyByteBuf buffer = wrap(Unpooled.buffer(), registries);
        try {
            buffer.writeVarInt(palette.size());
            palette.keySet().forEach(options -> OPTIONS.encode(buffer, options));
            buffer.writeVarInt(recipes.size());
            for (GuideRecipe recipe : recipes) {
                buffer.writeIdentifier(recipe.id());
                GuideCategory.STREAM_CODEC.encode(buffer, recipe.category());
                buffer.writeVarInt(recipe.width());
                buffer.writeVarInt(recipe.height());
                writeSlots(buffer, recipe.inputs(), palette);
                writeSlots(buffer, recipe.outputs(), palette);
                buffer.writeVarInt(recipe.ticks());
                buffer.writeFloat(recipe.experience());
                buffer.writeBoolean(recipe.transferable());
                NOTES.encode(buffer, recipe.notes());
            }
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            return bytes;
        } finally {
            buffer.release();
        }
    }

    static List<GuideRecipe> decode(RegistryAccess registries, byte[] bytes) {
        RegistryFriendlyByteBuf buffer = wrap(Unpooled.wrappedBuffer(bytes), registries);
        List<List<ItemStackTemplate>> palette = new ArrayList<>();
        for (int left = buffer.readVarInt(); left > 0; left--) {
            palette.add(List.copyOf(OPTIONS.decode(buffer)));
        }
        List<GuideRecipe> recipes = new ArrayList<>();
        for (int left = buffer.readVarInt(); left > 0; left--) {
            recipes.add(new GuideRecipe(buffer.readIdentifier(), GuideCategory.STREAM_CODEC.decode(buffer), buffer.readVarInt(), buffer.readVarInt(),
                    readSlots(buffer, palette), readSlots(buffer, palette), buffer.readVarInt(), buffer.readFloat(), buffer.readBoolean(),
                    List.copyOf(NOTES.decode(buffer))));
        }
        return recipes;
    }

    private static RegistryFriendlyByteBuf wrap(ByteBuf bytes, RegistryAccess registries) {
        return new RegistryFriendlyByteBuf(bytes, registries, ConnectionType.NEOFORGE);
    }

    private static void writeSlots(RegistryFriendlyByteBuf buffer, List<List<ItemStackTemplate>> slots, Map<List<ItemStackTemplate>, Integer> palette) {
        buffer.writeVarInt(slots.size());
        slots.forEach(options -> buffer.writeVarInt(palette.get(options)));
    }

    private static List<List<ItemStackTemplate>> readSlots(RegistryFriendlyByteBuf buffer, List<List<ItemStackTemplate>> palette) {
        List<List<ItemStackTemplate>> slots = new ArrayList<>();
        for (int left = buffer.readVarInt(); left > 0; left--) {
            slots.add(palette.get(buffer.readVarInt()));
        }
        return List.copyOf(slots);
    }
}
