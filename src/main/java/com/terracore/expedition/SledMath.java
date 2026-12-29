package com.terracore.expedition;

import net.minecraft.world.phys.Vec3;

/** Fórmulas do trenó, em blocos por tick. Vinte vezes isso dá blocos por segundo. */
public final class SledMath {
    /** Fração da velocidade que resta a cada tick em cada piso. O barco do jogo usa a mesma conta com o atrito do bloco. */
    static final float ON_ICE = 0.975F;
    static final float ON_SNOW = 0.94F;
    static final float ON_GROUND = 0.75F;

    /** Impulso de quem empurra o trenó com os pés. */
    private static final double PUSH = 0.012;
    private static final double BRAKE = 0.008;
    /** Impulso de um lobo. */
    private static final double PULL = 0.008;
    /** Equivale a quatro lobos. Mais animais não puxam mais. */
    static final int MAX_TEAM_STRENGTH = 4;
    private static final double GRAVITY = 0.04;
    private static final double TOP_SPEED = 1.2;

    /** Folga da corda antes de o trenó sem condutor ser arrastado. */
    private static final double SLACK = 3;
    private static final double TOW_PER_BLOCK = 0.03;
    private static final double MAX_TOW = 0.25;

    private SledMath() {
    }

    /** Atrito médio entre os pisos sob o trenó. */
    static float drag(int icy, int snowy, int bare) {
        int total = icy + snowy + bare;
        return total == 0 ? 0 : (icy * ON_ICE + snowy * ON_SNOW + bare * ON_GROUND) / total;
    }

    /**
     * Aceleração para a frente de um trenó conduzido.
     *
     * @param steering     1 para a frente, -1 para frear, 0 para deslizar
     * @param teamStrength força dos animais atrelados, em lobos
     * @param slope        quanto o terreno desce para a frente, em blocos por bloco
     * @param multiplier   a velocidade da config
     */
    static double thrust(int steering, int teamStrength, double slope, double multiplier) {
        double effort = switch (steering) {
            case 1 -> PUSH + PULL * Math.min(teamStrength, MAX_TEAM_STRENGTH);
            case -1 -> -BRAKE;
            default -> 0;
        };
        return (effort + GRAVITY * Math.clamp(slope, -1, 1)) * multiplier;
    }

    /** Aceleração em direção a quem puxa um trenó sem condutor: nenhuma com a corda frouxa, e mais forte quanto mais esticada. */
    static double tow(double distance, double multiplier) {
        return Math.clamp((distance - SLACK) * TOW_PER_BLOCK, 0, MAX_TOW) * multiplier;
    }

    /** Impede que uma ladeira longa acelere sem fim. A velocidade vertical não muda. */
    static Vec3 limit(Vec3 motion, double multiplier) {
        double speed = motion.horizontalDistance();
        double top = TOP_SPEED * multiplier;
        return speed <= top ? motion : new Vec3(motion.x * top / speed, motion.y, motion.z * top / speed);
    }

    /** Velocidade em que a aceleração e o atrito se equilibram. */
    static double cruisingSpeed(double thrust, float drag) {
        return thrust * drag / (1 - drag);
    }
}
