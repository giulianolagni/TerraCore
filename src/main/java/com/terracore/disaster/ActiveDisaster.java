package com.terracore.disaster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terracore.climate.WeatherAnomaly;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Um evento em andamento. É contado em tempo de jogo, que cliente e servidor compartilham: os dois calculam a mesma
 * intensidade a cada tick, sem novos pacotes.
 *
 * @param severity  força própria deste evento, em torno de 1, antes da config
 * @param windAngle direção para onde o vento sopra, em radianos
 */
public record ActiveDisaster(DisasterType type, float severity, float windAngle, long startedAt, long endsAt) {
    static final Codec<ActiveDisaster> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            DisasterType.CODEC.fieldOf("type").forGetter(ActiveDisaster::type),
            Codec.FLOAT.fieldOf("severity").forGetter(ActiveDisaster::severity),
            Codec.FLOAT.fieldOf("wind_angle").forGetter(ActiveDisaster::windAngle),
            Codec.LONG.fieldOf("started_at").forGetter(ActiveDisaster::startedAt),
            Codec.LONG.fieldOf("ends_at").forGetter(ActiveDisaster::endsAt)
    ).apply(instance, ActiveDisaster::new));

    static final StreamCodec<ByteBuf, ActiveDisaster> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> DisasterType.values()[index], DisasterType::ordinal), ActiveDisaster::type,
            ByteBufCodecs.FLOAT, ActiveDisaster::severity,
            ByteBufCodecs.FLOAT, ActiveDisaster::windAngle,
            ByteBufCodecs.VAR_LONG, ActiveDisaster::startedAt,
            ByteBufCodecs.VAR_LONG, ActiveDisaster::endsAt,
            ActiveDisaster::new);

    /** O evento cresce e diminui nestes ticks, ou em um quarto da duração se ele for curto. */
    static final int RAMP_TICKS = 600;

    public long remaining(long gameTime) {
        return Math.max(0, this.endsAt - gameTime);
    }

    boolean isOver(long gameTime) {
        return gameTime >= this.endsAt;
    }

    /** O mesmo evento com menos tempo pela frente, como depois de uma noite dormida. */
    ActiveDisaster shortenedBy(long ticks) {
        return new ActiveDisaster(this.type, this.severity, this.windAngle, this.startedAt, this.endsAt - ticks);
    }

    /** O mesmo evento mais tarde, com a mesma intensidade e o mesmo tempo pela frente. */
    ActiveDisaster postponedBy(long ticks) {
        return new ActiveDisaster(this.type, this.severity, this.windAngle, this.startedAt + ticks, this.endsAt + ticks);
    }

    /** Intensidade neste instante: sobe no começo, desce no fim e é multiplicada pela config. */
    public double strength(long gameTime, double multiplier) {
        double ramp = Math.clamp((this.endsAt - this.startedAt) / 4.0, 1, RAMP_TICKS);
        double envelope = Math.clamp(Math.min(gameTime - this.startedAt, this.endsAt - gameTime) / ramp, 0, 1);
        return envelope * this.severity * multiplier;
    }

    public WeatherAnomaly anomaly(long gameTime, double multiplier) {
        return this.type.anomaly(this.strength(gameTime, multiplier), this.windAngle);
    }
}
