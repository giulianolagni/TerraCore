package com.terraviva.shelter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terraviva.TerraViva;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import org.jspecify.annotations.Nullable;

/**
 * Efeito térmico de um bloco, definido pelo data map {@code terraviva:thermal_block}.
 *
 * @param heat  graus somados ao ambiente; negativo para blocos frios
 * @param smoke fumaça emitida, em que 1 equivale a uma fogueira
 */
public record ThermalBlock(float heat, float smoke) {
    public static final Codec<ThermalBlock> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.fieldOf("heat").forGetter(ThermalBlock::heat),
            Codec.floatRange(0, 16).optionalFieldOf("smoke", 0F).forGetter(ThermalBlock::smoke)
    ).apply(instance, ThermalBlock::new));

    public static final DataMapType<Block, ThermalBlock> DATA_MAP =
            DataMapType.builder(TerraViva.id("thermal_block"), Registries.BLOCK, CODEC).build();

    /** Devolve o efeito do bloco. Fornalhas e fogueiras apagadas não contam. */
    public static @Nullable ThermalBlock of(BlockState state) {
        if (state.isAir() || !state.getValueOrElse(BlockStateProperties.LIT, true)) {
            return null;
        }
        return state.typeHolder().getData(DATA_MAP);
    }
}
