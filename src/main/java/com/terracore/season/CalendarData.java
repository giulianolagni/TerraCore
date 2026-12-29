package com.terracore.season;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.terracore.TerraCore;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jspecify.annotations.Nullable;

/**
 * Calendário salvo com o mundo: a diferença entre ele e o relógio do Overworld.
 *
 * <p>A data é sempre derivada do relógio, então dormir e {@code /time} avançam a estação. Os comandos do mod mexem só
 * na diferença, sem afetar a fase da Lua nem a dificuldade regional.
 */
public final class CalendarData extends SavedData {
    static final Codec<CalendarData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("clock_offset").forGetter(data -> data.clockOffset),
            ExtraCodecs.POSITIVE_INT.fieldOf("days_per_season").forGetter(data -> data.daysPerSeason),
            Codec.BOOL.optionalFieldOf("controls_clock_rate", false).forGetter(data -> data.controlsClockRate),
            Codec.BOOL.optionalFieldOf("holds_clock", false).forGetter(data -> data.holdsClock)
    ).apply(instance, CalendarData::new));

    private static final SavedDataType<CalendarData> TYPE = new SavedDataType<>(TerraCore.id("calendar"),
            () -> {
                throw new IllegalStateException("o calendário é criado por CalendarData.get");
            }, CODEC);

    private long clockOffset;
    private int daysPerSeason;
    private boolean controlsClockRate;
    private boolean holdsClock;

    private CalendarData(long clockOffset, int daysPerSeason, boolean controlsClockRate, boolean holdsClock) {
        this.clockOffset = clockOffset;
        this.daysPerSeason = daysPerSeason;
        this.controlsClockRate = controlsClockRate;
        this.holdsClock = holdsClock;
    }

    /** Calendário novo: o dia atual do relógio passa a ser o primeiro dia da estação inicial. */
    static CalendarData startingAt(Season season, int daysPerSeason, long clockTicks) {
        long firstDay = (long) season.ordinal() * daysPerSeason * SeasonDate.TICKS_PER_DAY;
        long today = Math.floorDiv(clockTicks, SeasonDate.TICKS_PER_DAY) * SeasonDate.TICKS_PER_DAY;
        return new CalendarData(firstDay - today, daysPerSeason, false, false);
    }

    /** Devolve o calendário do mundo e o cria no primeiro uso, com a estação inicial da config. */
    static CalendarData get(MinecraftServer server, Season startingSeason, int daysPerSeason, long clockTicks) {
        @Nullable CalendarData data = server.getDataStorage().get(TYPE);
        if (data == null) {
            data = startingAt(startingSeason, daysPerSeason, clockTicks);
            server.getDataStorage().set(TYPE, data);
        }
        return data;
    }

    /**
     * Data correspondente ao relógio. Se a duração da estação mudou na config, o calendário é convertido para manter
     * a posição no ano. Se o relógio voltou para antes do ano 1, o calendário avança anos inteiros.
     */
    SeasonDate dateAt(long clockTicks, int configuredDaysPerSeason) {
        long ticks = clockTicks + this.clockOffset;
        if (ticks < 0) {
            ticks = Math.floorMod(ticks, SeasonDate.ticksPerYear(this.daysPerSeason));
        }
        SeasonDate date = new SeasonDate(ticks, this.daysPerSeason).withDaysPerSeason(configuredDaysPerSeason);
        this.setDate(date, clockTicks);
        return date;
    }

    void setDate(SeasonDate date, long clockTicks) {
        long newOffset = date.ticks() - clockTicks;
        if (newOffset != this.clockOffset || date.daysPerSeason() != this.daysPerSeason) {
            this.clockOffset = newOffset;
            this.daysPerSeason = date.daysPerSeason();
            this.setDirty();
        }
    }

    /** Se o mod alterou a velocidade do relógio e ainda precisa devolvê-la ao normal. */
    boolean controlsClockRate() {
        return this.controlsClockRate;
    }

    void setControlsClockRate(boolean controlsClockRate) {
        if (this.controlsClockRate != controlsClockRate) {
            this.controlsClockRate = controlsClockRate;
            this.setDirty();
        }
    }

    /** Se o mod parou o relógio com o servidor vazio e ainda precisa soltá-lo. */
    boolean holdsClock() {
        return this.holdsClock;
    }

    void setHoldsClock(boolean holdsClock) {
        if (this.holdsClock != holdsClock) {
            this.holdsClock = holdsClock;
            this.setDirty();
        }
    }
}
