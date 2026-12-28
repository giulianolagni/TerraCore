package com.terraviva.disaster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Um evento previsto.
 *
 * @param startsAt instante do relógio do Overworld. Como a data também deriva dele, dormir aproxima o evento
 */
public record PlannedDisaster(DisasterType type, long startsAt, float severity, float windAngle) {
    static final Codec<PlannedDisaster> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            DisasterType.CODEC.fieldOf("type").forGetter(PlannedDisaster::type),
            Codec.LONG.fieldOf("starts_at").forGetter(PlannedDisaster::startsAt),
            Codec.FLOAT.fieldOf("severity").forGetter(PlannedDisaster::severity),
            Codec.FLOAT.fieldOf("wind_angle").forGetter(PlannedDisaster::windAngle)
    ).apply(instance, PlannedDisaster::new));

    public long ticksUntil(long clock) {
        return this.startsAt - clock;
    }
}
