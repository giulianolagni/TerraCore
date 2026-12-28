package com.terraviva.thermal;

import com.terraviva.core.ModEffects;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import org.jspecify.annotations.Nullable;

/** Estágios da temperatura corporal, do mais frio ao mais quente. */
public enum ThermalStage {
    HYPOTHERMIA(33.5, ModEffects.HYPOTHERMIA),
    NUMB(35, ModEffects.NUMBNESS),
    SHIVERING(36, ModEffects.SHIVERING),
    COMFORTABLE(38, null),
    FATIGUED(39, ModEffects.HEAT_FATIGUE),
    EXHAUSTED(40.5, ModEffects.HEAT_EXHAUSTION),
    HYPERTHERMIA(Double.POSITIVE_INFINITY, ModEffects.HYPERTHERMIA);

    /** Folga para sair de um estágio, para que ele não oscile em cima do limite. */
    static final double HYSTERESIS = 0.2;

    private static final ThermalStage[] VALUES = values();

    /** Temperatura em que o estágio seguinte começa. */
    private final double upperBound;
    private final @Nullable Holder<MobEffect> effect;

    ThermalStage(double upperBound, @Nullable Holder<MobEffect> effect) {
        this.upperBound = upperBound;
        this.effect = effect;
    }

    public @Nullable Holder<MobEffect> effect() {
        return this.effect;
    }

    /** Estágio da temperatura, sem considerar o anterior. */
    public static ThermalStage of(double temperature) {
        for (ThermalStage stage : VALUES) {
            if (temperature < stage.upperBound) {
                return stage;
            }
        }
        return HYPERTHERMIA;
    }

    /** Estágio da temperatura. A melhora só conta depois de passar do limite pela folga; a piora vale na hora. */
    public static ThermalStage of(double temperature, ThermalStage previous) {
        ThermalStage stage = of(temperature);
        if (stage.severity() >= previous.severity() && stage.isCold() == previous.isCold()) {
            return stage;
        }
        ThermalStage lenient = of(previous.isCold() ? temperature - HYSTERESIS : temperature + HYSTERESIS);
        return previous != COMFORTABLE && lenient == previous ? previous : stage;
    }

    public boolean isCold() {
        return this.ordinal() < COMFORTABLE.ordinal();
    }

    public boolean isHot() {
        return this.ordinal() > COMFORTABLE.ordinal();
    }

    /** Zero no conforto e três no estágio que causa dano. */
    public int severity() {
        return Math.abs(this.ordinal() - COMFORTABLE.ordinal());
    }
}
