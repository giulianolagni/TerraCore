package com.terracore.forge;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.item.ItemStack;

/**
 * Fio dado no rebolo.
 *
 * @param edge usos restantes até a lâmina voltar a ficar comum
 */
public record Sharpness(int edge) {
    public static final Sharpness NONE = new Sharpness(0);

    public static final Codec<Sharpness> CODEC = ExtraCodecs.NON_NEGATIVE_INT.xmap(Sharpness::new, Sharpness::edge);
    public static final StreamCodec<ByteBuf, Sharpness> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(Sharpness::new, Sharpness::edge);

    public static Sharpness of(ItemStack stack) {
        return stack.getOrDefault(ForgeContent.SHARPNESS.get(), NONE);
    }

    /** O fio máximo que o rebolo dá à peça. */
    public static Sharpness full(ItemStack stack) {
        return new Sharpness(ForgeMath.edgeCapacity(stack.getMaxDamage()));
    }

    /** Fio restante, de 0 a 1. */
    public static double remaining(ItemStack stack) {
        return Math.clamp((double) of(stack).edge / ForgeMath.edgeCapacity(stack.getMaxDamage()), 0, 1);
    }

    /** Parte do bônus em vigor, de 0 a 1. */
    static double keenness(ItemStack stack) {
        return ForgeMath.keenness(of(stack).edge, ForgeMath.edgeCapacity(stack.getMaxDamage()));
    }

    static void set(ItemStack stack, int edge) {
        if (edge > 0) {
            stack.set(ForgeContent.SHARPNESS.get(), new Sharpness(edge));
        } else {
            stack.remove(ForgeContent.SHARPNESS.get());
        }
    }
}
