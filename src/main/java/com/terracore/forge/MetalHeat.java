package com.terracore.forge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terracore.config.ServerConfig;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * Calor de uma peça. Guarda a última medição e deriva a temperatura atual ao ler, para não alterar o item a cada tick.
 *
 * @param celsius    temperatura medida
 * @param measuredAt tempo de jogo da medição
 */
public record MetalHeat(float celsius, long measuredAt) {
    public static final Codec<MetalHeat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.fieldOf("celsius").forGetter(MetalHeat::celsius),
            Codec.LONG.fieldOf("measured_at").forGetter(MetalHeat::measuredAt)
    ).apply(instance, MetalHeat::new));

    public static final StreamCodec<ByteBuf, MetalHeat> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, MetalHeat::celsius,
            ByteBufCodecs.VAR_LONG, MetalHeat::measuredAt,
            MetalHeat::new);

    /** Temperatura da peça neste instante. Sem o componente, está à temperatura ambiente. */
    public static float celsius(ItemStack stack, long now) {
        @Nullable MetalHeat heat = stack.get(ForgeContent.METAL_HEAT.get());
        return heat == null ? ForgeMath.ROOM_CELSIUS
                : ForgeMath.cooled(heat.celsius, now - heat.measuredAt, ServerConfig.INSTANCE.forge.coolingRateMultiplier.getAsDouble());
    }

    static void set(ItemStack stack, float celsius, long now) {
        stack.set(ForgeContent.METAL_HEAT.get(), new MetalHeat(celsius, now));
    }

    static void clear(ItemStack stack) {
        stack.remove(ForgeContent.METAL_HEAT.get());
    }
}
