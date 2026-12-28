package com.terracore.client;

/** Medidas das pegadas a partir do tamanho de quem anda. */
final class FootprintMath {
    static final int LIFETIME_TICKS = 30 * 20;
    /** Fração da vida em que a pegada começa a sumir. */
    private static final double FADE_START = 0.6;
    /** Quem é bem mais alto que largo anda ereto e deixa marca de bota; os outros, de pata. */
    private static final double UPRIGHT_RATIO = 2;
    private static final double MIN_STRIDE = 0.4;
    /** Acima disso não foi um passo: a entidade se teleportou ou foi arremessada. */
    private static final double MAX_STEP = 4;

    private FootprintMath() {
    }

    /** Distância entre duas pegadas. */
    static double stride(double width) {
        return Math.max(MIN_STRIDE, width * 1.2);
    }

    /** Distância de cada pé até a linha do corpo. */
    static double sideOffset(double width) {
        return width * 0.2;
    }

    /** Metade do lado da pegada. */
    static float halfSize(double width) {
        return (float) Math.clamp(width * 0.25, 0.06, 0.3);
    }

    static boolean isUpright(double width, double height) {
        return height > width * UPRIGHT_RATIO;
    }

    /** Opacidade ao longo da vida, de 1 a 0: firme no começo e sumindo aos poucos no fim. */
    static float opacity(double age, double lifetime) {
        return (float) Math.clamp((1 - age / lifetime) / (1 - FADE_START), 0, 1);
    }

    /** Passos de uma entidade: alterna os pés a cada passada. */
    static final class Walk {
        private double lastX;
        private double lastZ;
        private boolean left;

        Walk(double x, double z) {
            this.lastX = x;
            this.lastZ = z;
        }

        /** Se a entidade completou uma passada até aqui. */
        boolean advanceTo(double x, double z, double stride) {
            double distance = Math.hypot(x - this.lastX, z - this.lastZ);
            if (distance < stride) {
                return false;
            }
            this.lastX = x;
            this.lastZ = z;
            this.left = !this.left;
            return distance <= MAX_STEP;
        }

        boolean isLeft() {
            return this.left;
        }
    }
}
