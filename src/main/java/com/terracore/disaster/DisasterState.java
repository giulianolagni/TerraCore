package com.terracore.disaster;

import io.netty.buffer.ByteBuf;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * O que os clientes sabem: o evento em andamento e os sinais do que está para começar.
 *
 * @param warning tipo do evento prestes a começar, dentro do prazo de aviso da config
 */
public record DisasterState(Optional<ActiveDisaster> active, Optional<DisasterType> warning) {
    public static final DisasterState NONE = new DisasterState(Optional.empty(), Optional.empty());

    static final StreamCodec<ByteBuf, DisasterState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ActiveDisaster.STREAM_CODEC), DisasterState::active,
            ByteBufCodecs.optional(ByteBufCodecs.idMapper(index -> DisasterType.values()[index], DisasterType::ordinal)), DisasterState::warning,
            DisasterState::new);
}
