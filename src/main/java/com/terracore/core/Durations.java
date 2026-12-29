package com.terracore.core;

import net.minecraft.network.chat.Component;

/** Durações por extenso: em tempo real até um dia do jogo, e em dias e horas do jogo a partir daí. */
public final class Durations {
    private static final int TICKS_PER_SECOND = 20;
    private static final int TICKS_PER_DAY = 24000;
    private static final int TICKS_PER_HOUR = 1000;

    private Durations() {
    }

    /** O tempo que falta, arredondado para cima: "0 s" pareceria que já acabou. */
    public static Component describe(long ticks) {
        if (ticks >= TICKS_PER_DAY) {
            long hours = Math.ceilDiv(ticks, TICKS_PER_HOUR);
            return Component.translatable("terracore.duration.days", hours / 24, hours % 24);
        }
        long seconds = Math.ceilDiv(ticks, TICKS_PER_SECOND);
        return seconds < 60 ? Component.translatable("terracore.duration.seconds", seconds)
                : Component.translatable("terracore.duration.minutes", seconds / 60, seconds % 60);
    }
}
