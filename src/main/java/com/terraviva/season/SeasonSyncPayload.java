package com.terraviva.season;

import com.terraviva.TerraViva;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Servidor → cliente: estação em vigor. Enviado no login e quando o dia, a fase ou a config da estação muda. */
public record SeasonSyncPayload(SeasonState state) implements CustomPacketPayload {
    public static final Type<SeasonSyncPayload> TYPE = new Type<>(TerraViva.id("season_sync"));

    private static final StreamCodec<ByteBuf, SeasonDate> DATE_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, SeasonDate::ticks,
            ByteBufCodecs.VAR_INT, SeasonDate::daysPerSeason,
            SeasonDate::new);

    public static final StreamCodec<ByteBuf, SeasonSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SeasonState::active,
            DATE_CODEC, SeasonState::date,
            ByteBufCodecs.FLOAT, SeasonState::temperatureOffset,
            SeasonState::new).map(SeasonSyncPayload::new, SeasonSyncPayload::state);

    @Override
    public Type<SeasonSyncPayload> type() {
        return TYPE;
    }
}
