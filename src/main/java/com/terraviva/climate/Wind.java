package com.terraviva.climate;

/**
 * Vento de uma dimensão, sem as rajadas.
 *
 * @param angle direção para onde sopra, em radianos: 0 é o leste (+x) e π/2 é o sul (+z)
 * @param speed velocidade média, em blocos por tick
 */
public record Wind(double angle, double speed) {
    public static final Wind CALM = new Wind(0, 0);

    /** Vento mais forte que existe, qualquer que seja a config. São 144 km/h. */
    private static final double MAX_SPEED = 2;

    private static final double GUST = 0.4;
    private static final double GUST_PERIOD = 90;
    private static final double FLUTTER = 0.15;
    private static final double FLUTTER_PERIOD = 23;

    public Wind {
        speed = Math.clamp(speed, 0, MAX_SPEED);
    }

    public double directionX() {
        return Math.cos(this.angle);
    }

    public double directionZ() {
        return Math.sin(this.angle);
    }

    /** O mesmo vento com a força multiplicada, como a de um lugar parcialmente protegido. */
    public Wind scaled(double factor) {
        return new Wind(this.angle, this.speed * factor);
    }

    /**
     * Vento neste instante, com as rajadas. Depende só do tempo de jogo, que é sincronizado: cliente e servidor chegam
     * sempre ao mesmo valor sem trocar pacotes.
     */
    public Wind at(long gameTime) {
        double gust = 1 + GUST * Math.sin(2 * Math.PI * (gameTime % (long) GUST_PERIOD) / GUST_PERIOD)
                + FLUTTER * Math.sin(2 * Math.PI * (gameTime % (long) FLUTTER_PERIOD) / FLUTTER_PERIOD);
        return this.scaled(gust);
    }

    public double kilometersPerHour() {
        return this.speed * 20 * 3.6;
    }
}
