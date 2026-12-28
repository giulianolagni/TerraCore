package com.terracore.food;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terracore.TerraCore;
import com.terracore.config.ServerConfig;
import com.terracore.season.SeasonState;
import com.terracore.season.Seasons;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Relógio mundial da deterioração. Segue o relógio do Overworld, inclusive ao dormir, mas anda mais rápido no verão e
 * mais devagar no inverno, e nunca volta atrás.
 *
 * <p>Como a estação e a config já estão embutidas nele, os alimentos em chunks descarregados envelhecem corretamente sem
 * que ninguém precise visitá-los.
 */
public final class SpoilageClock extends SavedData {
    static final Codec<SpoilageClock> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("ticks").forGetter(clock -> clock.ticks),
            Codec.LONG.fieldOf("last_world_time").forGetter(clock -> clock.lastWorldTime)
    ).apply(instance, SpoilageClock::new));

    private static final SavedDataType<SpoilageClock> TYPE =
            new SavedDataType<>(TerraCore.id("spoilage_clock"), () -> new SpoilageClock(0, Long.MIN_VALUE), CODEC);

    /** Um salto maior que um dia vem de um comando, e não do jogo. */
    private static final long LONGEST_STEP = 24000;

    private static volatile long serverNow;
    private static volatile long clientNow;

    private double ticks;
    private long lastWorldTime;

    SpoilageClock(double ticks, long lastWorldTime) {
        this.ticks = ticks;
        this.lastWorldTime = lastWorldTime;
    }

    /** Instante atual. No cliente é o último valor recebido do servidor. */
    public static long now(Level level) {
        return level.isClientSide() ? clientNow : serverNow;
    }

    public static void setClientNow(long now) {
        clientNow = now;
    }

    static void tick(MinecraftServer server) {
        SpoilageClock clock = server.getDataStorage().computeIfAbsent(TYPE);
        serverNow = clock.advance(server.overworld().getOverworldClockTime(), speed());
        clock.setDirty();
    }

    static void reset() {
        serverNow = 0;
    }

    /** Velocidade atual: a da estação e a da config, ou zero com o módulo desligado. */
    private static double speed() {
        var config = ServerConfig.INSTANCE.food;
        if (!config.isEnabled()) {
            return 0;
        }
        SeasonState season = Seasons.global(false);
        return SpoilageMath.seasonFactor(season.active() ? season.warmth() : 0) * config.spoilageRateMultiplier.getAsDouble();
    }

    long advance(long worldTime, double speed) {
        if (this.lastWorldTime != Long.MIN_VALUE) {
            this.ticks += Math.clamp(worldTime - this.lastWorldTime, 0, LONGEST_STEP) * speed;
        }
        this.lastWorldTime = worldTime;
        return (long) this.ticks;
    }
}
