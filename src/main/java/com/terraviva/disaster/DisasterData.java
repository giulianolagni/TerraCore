package com.terraviva.disaster;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terraviva.TerraViva;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Desastres salvos com o mundo: a fila de previsão, o evento em andamento e o tempo a restaurar quando ele acabar. */
final class DisasterData extends SavedData {
    static final Codec<DisasterData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ForecastQueue.CODEC.optionalFieldOf("forecast", ForecastQueue.EMPTY).forGetter(data -> data.forecast),
            ActiveDisaster.CODEC.optionalFieldOf("active").forGetter(data -> data.active),
            SkyBefore.CODEC.optionalFieldOf("sky_before").forGetter(data -> data.skyBefore)
    ).apply(instance, DisasterData::new));

    private static final SavedDataType<DisasterData> TYPE = new SavedDataType<>(TerraViva.id("disasters"), DisasterData::new, CODEC);

    private ForecastQueue forecast;
    private Optional<ActiveDisaster> active;
    private Optional<SkyBefore> skyBefore;

    DisasterData() {
        this(ForecastQueue.EMPTY, Optional.empty(), Optional.empty());
    }

    private DisasterData(ForecastQueue forecast, Optional<ActiveDisaster> active, Optional<SkyBefore> skyBefore) {
        this.forecast = forecast;
        this.active = active;
        this.skyBefore = skyBefore;
    }

    static DisasterData get(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(TYPE);
    }

    ForecastQueue forecast() {
        return this.forecast;
    }

    void setForecast(ForecastQueue forecast) {
        if (!forecast.equals(this.forecast)) {
            this.forecast = forecast;
            this.setDirty();
        }
    }

    Optional<ActiveDisaster> active() {
        return this.active;
    }

    void setActive(Optional<ActiveDisaster> active) {
        if (!active.equals(this.active)) {
            this.active = active;
            this.setDirty();
        }
    }

    Optional<SkyBefore> skyBefore() {
        return this.skyBefore;
    }

    void setSkyBefore(Optional<SkyBefore> skyBefore) {
        if (!skyBefore.equals(this.skyBefore)) {
            this.skyBefore = skyBefore;
            this.setDirty();
        }
    }

    /** O tempo que fazia antes de o evento impor o dele. */
    record SkyBefore(boolean raining, boolean thundering) {
        private static final Codec<SkyBefore> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.fieldOf("raining").forGetter(SkyBefore::raining),
                Codec.BOOL.fieldOf("thundering").forGetter(SkyBefore::thundering)
        ).apply(instance, SkyBefore::new));
    }
}
