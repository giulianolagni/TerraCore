package com.terracore.instrument;

import com.terracore.climate.Wind;

/**
 * Movimento da seta do catavento: uma mola amortecida puxada para a direção de onde o vento vem, com um balanço que
 * cresce com a velocidade. Os ângulos são os de {@link Wind}, em radianos.
 */
public final class VaneMotion {
    private static final double STIFFNESS = 0.02;
    private static final double STIFFNESS_PER_SPEED = 0.06;
    private static final double DAMPING = 0.22;

    private static final double CALM_SWAY = Math.toRadians(2);
    private static final double SWAY_PER_SPEED = Math.toRadians(24);

    private double angle;
    private double lastAngle;
    private double velocity;
    /** Direção em que a seta repousa: a do último vento. */
    private double heading;
    private boolean started;

    /** @param heading direção de repouso até o primeiro vento */
    VaneMotion(double heading) {
        this.heading = heading;
        this.angle = heading;
        this.lastAngle = heading;
    }

    /**
     * Avança um tick.
     *
     * @param exposed se há céu aberto; sem ele o vento não chega e a seta para
     * @param phase   deslocamento do balanço, para cataventos vizinhos não se moverem em uníssono
     */
    void tick(Wind wind, boolean exposed, long gameTime, double phase) {
        double speed = exposed ? wind.speed() : 0;
        if (speed > 0) {
            this.heading = wind.angle() + Math.PI;
        }
        this.lastAngle = this.angle;
        if (!this.started) {
            // Um chunk que carrega no meio do vendaval já mostra a seta no lugar, sem girar até ele.
            this.started = true;
            this.angle = this.heading;
            this.lastAngle = this.heading;
            return;
        }
        double target = this.heading + (exposed ? sway(speed, gameTime, phase) : 0);
        this.velocity += difference(target, this.angle) * (STIFFNESS + STIFFNESS_PER_SPEED * Math.min(1, speed));
        this.velocity *= 1 - DAMPING;
        this.angle += this.velocity;
    }

    /** Duas ondas de períodos diferentes parecem rajadas, e não um pêndulo. */
    static double sway(double speed, long gameTime, double phase) {
        double time = gameTime % 72000 + phase;
        return (CALM_SWAY + SWAY_PER_SPEED * speed) * (0.65 * Math.sin(time * 0.17) + 0.35 * Math.sin(time * 0.41));
    }

    /** Menor giro que leva de um ângulo ao outro, de -π a π. */
    public static double difference(double to, double from) {
        return Math.IEEEremainder(to - from, 2 * Math.PI);
    }

    public double angle() {
        return this.angle;
    }

    public double angle(float partialTick) {
        return this.lastAngle + (this.angle - this.lastAngle) * partialTick;
    }
}
