package com.terracore.lens;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.Entity;

/**
 * Para onde o jogador olha.
 *
 * @param entity se é uma criatura, e não um bloco
 * @param id     a posição do bloco ou o número de rede da criatura
 */
public record LensTarget(boolean entity, long id) {
    static final StreamCodec<ByteBuf, LensTarget> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, LensTarget::entity,
            ByteBufCodecs.LONG, LensTarget::id,
            LensTarget::new);

    public static LensTarget of(BlockPos pos) {
        return new LensTarget(false, pos.asLong());
    }

    public static LensTarget of(Entity entity) {
        return new LensTarget(true, entity.getId());
    }

    BlockPos pos() {
        return BlockPos.of(this.id);
    }
}
