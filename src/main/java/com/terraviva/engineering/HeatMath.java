package com.terraviva.engineering;

/** Contas da rede de calor. O calor é medido em unidades; os fluxos, em unidades por segundo. */
final class HeatMath {
    /** Calor que a caldeira acesa produz a cada tick. */
    static final double BOILER_OUTPUT_PER_TICK = 10;
    /** Calor que cabe na caldeira: um minuto de fogo. */
    static final double BOILER_CAPACITY = 12000;
    /** Com a pressão abaixo disto, a caldeira cheia volta a queimar. */
    static final double RELIGHT_PRESSURE = 0.75;
    /** Unidades de calor levadas por cada milibalde de água. */
    static final double HEAT_PER_WATER = 100;
    /** Perda de cada tubo enquanto a rede entrega calor. */
    static final double PIPE_LOSS = 0.4;

    private static final double REFERENCE_RADIUS = 8;
    private static final double REFERENCE_RISE = 48;
    /** Gasto de um radiador de raio 8 que leva o ar de -30 °C a 18 °C: uma caldeira alimenta dois e meio deles. */
    private static final double REFERENCE_DEMAND = 80;

    private HeatMath() {
    }

    /** Calor por segundo que um radiador pede. Cresce com a área e com a diferença de temperatura. */
    static double radiatorDemand(int radius, double air, double target) {
        double area = radius * radius / (REFERENCE_RADIUS * REFERENCE_RADIUS);
        return REFERENCE_DEMAND * area * Math.max(0, target - air) / REFERENCE_RISE;
    }

    /**
     * Divide o calor de um segundo.
     *
     * @param satisfaction fração do pedido que chega a cada radiador, igual para todos
     * @param drained      quanto sai de cada caldeira
     */
    record Flow(double satisfaction, double[] drained) {
    }

    /**
     * Resolve a rede inteira de uma vez. A perda dos tubos sai primeiro, então uma rede longa demais para a caldeira não
     * aquece nada. Sem pedido, o vapor fica parado e nada se perde.
     */
    static Flow solve(double[] stored, double[] demands, int pipes, double lossPerPipe) {
        double supply = 0;
        for (double heat : stored) {
            supply += heat;
        }
        double demand = 0;
        for (double wanted : demands) {
            demand += wanted;
        }
        double[] drained = new double[stored.length];
        if (supply <= 0) {
            return new Flow(0, drained);
        }
        if (demand <= 0) {
            return new Flow(1, drained);
        }
        double loss = Math.min(supply, pipes * lossPerPipe);
        double satisfaction = Math.min(1, (supply - loss) / demand);
        double total = loss + demand * satisfaction;
        for (int i = 0; i < stored.length; i++) {
            drained[i] = total * stored[i] / supply;
        }
        return new Flow(satisfaction, drained);
    }

    /** Raio de cada um dos passos do radiador, até o máximo da config. */
    static int radiatorRadius(int step, int steps, int maxRadius) {
        return Math.max(1, Math.ceilDiv(maxRadius * (step + 1), steps));
    }

    /** Se a caldeira deve queimar. Cheia, ela espera a pressão cair bastante, para não acender e apagar sem parar. */
    static boolean shouldFire(boolean firing, double heat) {
        return heat < BOILER_CAPACITY * (firing ? 1 : RELIGHT_PRESSURE);
    }

    /** Sinal de um medidor, de 0 a 15, que só é zero quando não há nada. */
    static int signal(double fraction) {
        return fraction <= 0 ? 0 : Math.clamp((int) (fraction * 14) + 1, 1, 15);
    }
}
