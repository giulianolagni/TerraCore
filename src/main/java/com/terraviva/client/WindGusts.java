package com.terraviva.client;

import net.minecraft.util.RandomSource;

/** Rajadas de vento do outono: calmaria e rajada se alternam, e quanto mais intenso o outono, menor a calmaria. */
final class WindGusts {
    private static final double PEAK = 0.625;
    private static final double HALF_WIDTH = 0.17;
    private static final double MIN_INTENSITY = 0.2;
    private static final int MIN_CALM = 160;
    private static final int MAX_CALM = 400;
    private static final int MIN_GUST = 60;
    private static final int MAX_GUST = 140;

    private int calmTicks = MIN_CALM;
    private int gustTicks;
    private int gustDuration;
    private double direction;

    /** Intensidade da queda de folhas: começa no fim do verão, é máxima no meio do outono e some no início do inverno. */
    static double autumnIntensity(double yearProgress) {
        return Math.clamp(1.5 * (1 - Math.abs(yearProgress - PEAK) / HALF_WIDTH), 0, 1);
    }

    /** Avança um tick. Retorna se uma rajada começou agora. */
    boolean tick(double intensity, RandomSource random) {
        if (this.gustTicks > 0) {
            this.gustTicks--;
            return false;
        }
        if (this.calmTicks > 0) {
            this.calmTicks--;
            return false;
        }
        this.gustDuration = random.nextIntBetweenInclusive(MIN_GUST, MAX_GUST);
        this.gustTicks = this.gustDuration;
        this.calmTicks = (int) (random.nextIntBetweenInclusive(MIN_CALM, MAX_CALM) / Math.max(intensity, MIN_INTENSITY));
        this.direction = random.nextDouble() * 2 * Math.PI;
        return true;
    }

    /** Força do vento, de 0 a 1. Cresce e diminui suavemente ao longo da rajada. */
    double strength() {
        if (this.gustTicks == 0) {
            return 0;
        }
        // O arredondamento de pi pode deixar o seno um pouco abaixo de zero no início da rajada.
        return Math.max(0, Math.sin(Math.PI * this.gustTicks / this.gustDuration));
    }

    double directionX() {
        return Math.cos(this.direction);
    }

    double directionZ() {
        return Math.sin(this.direction);
    }
}
