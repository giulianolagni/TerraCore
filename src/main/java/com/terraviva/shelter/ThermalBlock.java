package com.terraviva.shelter;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terraviva.TerraViva;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import org.jspecify.annotations.Nullable;

/**
 * Efeito térmico de um bloco, definido pelo data map {@code terraviva:thermal_block}.
 *
 * @param heat  graus somados ao ambiente; negativo para blocos frios
 * @param smoke fumaça emitida, em que 1 equivale a uma fogueira
 * @param radius alcance do calor ao ar livre, em blocos
 */
public record ThermalBlock(float heat, float smoke, int radius) {
    static final int DEFAULT_RADIUS = 5;
    static final int MAX_RADIUS = 12;

    /** Calor guardado por um bloco que continua quente depois de apagado, de frio (0) a pleno. */
    public static final IntegerProperty WARMTH = IntegerProperty.create("warmth", 0, 4);
    private static final float FULL_WARMTH = 4;

    public static final Codec<ThermalBlock> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.FLOAT.fieldOf("heat").forGetter(ThermalBlock::heat),
            Codec.floatRange(0, 16).optionalFieldOf("smoke", 0F).forGetter(ThermalBlock::smoke),
            Codec.intRange(1, MAX_RADIUS).optionalFieldOf("radius", DEFAULT_RADIUS).forGetter(ThermalBlock::radius)
    ).apply(instance, ThermalBlock::new));

    public static final DataMapType<Block, ThermalBlock> DATA_MAP =
            DataMapType.builder(TerraViva.id("thermal_block"), Registries.BLOCK, CODEC).build();

    public ThermalBlock(float heat, float smoke) {
        this(heat, smoke, DEFAULT_RADIUS);
    }

    /**
     * Devolve o efeito do bloco. Fornalhas e fogueiras apagadas não contam. Um bloco com {@link #WARMTH} aquece conforme
     * o calor que guarda e, apagado, não solta fumaça.
     */
    public static @Nullable ThermalBlock of(BlockState state) {
        if (state.isAir()) {
            return null;
        }
        boolean lit = state.getValueOrElse(BlockStateProperties.LIT, true);
        int warmth = state.getValueOrElse(WARMTH, -1);
        if (warmth == 0 || warmth < 0 && !lit) {
            return null;
        }
        @Nullable ThermalBlock block = state.typeHolder().getData(DATA_MAP);
        return block == null || warmth < 0 ? block
                : new ThermalBlock(block.heat * warmth / FULL_WARMTH, lit ? block.smoke : 0, block.radius);
    }
}
