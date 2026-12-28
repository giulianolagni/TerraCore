package com.terraviva.health;

/**
 * Chances e durações dos ferimentos e do resfriado.
 *
 * <p>O dano considerado é o que chegou à vida: armadura, Queda Suave e absorção já reduzem o risco. Todo mal passa
 * sozinho com o tempo; o remédio só poupa a espera.
 */
public final class InjuryMath {
    /** Três corações de queda, ou nove blocos sem proteção. */
    static final double MIN_FALL_DAMAGE = 6;
    /** Dois corações e meio em um só golpe. */
    static final double MIN_CUT_DAMAGE = 5;

    static final int FRACTURE_TICKS = 5 * 60 * 20;
    static final int BLEEDING_TICKS = 30 * 20;
    static final int COLD_TICKS = 10 * 60 * 20;

    private static final double FRACTURE_CHANCE = 0.2;
    private static final double FRACTURE_CHANCE_PER_POINT = 0.075;
    private static final double MAX_FRACTURE_CHANCE = 0.8;
    private static final double BLEEDING_CHANCE = 0.25;
    private static final double BLEEDING_CHANCE_PER_POINT = 0.03;
    private static final double MAX_BLEEDING_CHANCE = 0.6;
    private static final double SLOWEST_RECOVERY = 0.1;

    /** Chance de adoecer cada vez que a exposição se completa. */
    static final double COLD_CHANCE = 0.6;
    static final double CHILLY_CELSIUS = 10;
    static final double SOAKED = 0.3;
    private static final double SECONDS_TO_CATCH_COLD = 180;
    private static final double SECONDS_TO_SHAKE_OFF = 90;

    private InjuryMath() {
    }

    /** Chance de uma queda causar fratura. */
    static double fractureChance(double damage, double severity) {
        return chance(damage, MIN_FALL_DAMAGE, FRACTURE_CHANCE, FRACTURE_CHANCE_PER_POINT, MAX_FRACTURE_CHANCE, severity);
    }

    /** Chance de um corte causar sangramento. */
    static double bleedingChance(double damage, double severity) {
        return chance(damage, MIN_CUT_DAMAGE, BLEEDING_CHANCE, BLEEDING_CHANCE_PER_POINT, MAX_BLEEDING_CHANCE, severity);
    }

    /** O teto vale mesmo com o multiplicador alto, para que nenhum ferimento seja certo. */
    private static double chance(double damage, double threshold, double base, double perPoint, double max, double severity) {
        return damage < threshold ? 0 : Math.clamp((base + (damage - threshold) * perPoint) * severity, 0, max);
    }

    /** Duração do mal com a velocidade de recuperação da config, que nunca chega a torná-lo permanente. */
    static int duration(int ticks, double recoveryRate) {
        return (int) (ticks / Math.max(SLOWEST_RECOVERY, recoveryRate));
    }

    /**
     * Avança a exposição ao frio úmido, de 0 a 1. Ela só cresce com a roupa molhada <em>e</em> frio, e some duas vezes mais
     * depressa do que cresce.
     *
     * @param felt temperatura em volta, já com a proteção da roupa
     */
    static double exposure(double current, double wetness, double felt, double seconds) {
        boolean exposed = wetness >= SOAKED && felt < CHILLY_CELSIUS;
        return Math.clamp(current + (exposed ? seconds / SECONDS_TO_CATCH_COLD : -seconds / SECONDS_TO_SHAKE_OFF), 0, 1);
    }
}
