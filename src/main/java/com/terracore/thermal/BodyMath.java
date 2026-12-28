package com.terracore.thermal;

import com.terracore.core.Humidity;
import com.terracore.shelter.ShelterState;

/**
 * Fórmulas da temperatura corporal, em graus Celsius.
 *
 * <p>O corpo caminha devagar até um ponto de equilíbrio que depende do ambiente. Com roupa ou abrigo adequados, o
 * equilíbrio é a temperatura normal, e por isso quem se prepara nunca sofre efeitos.
 */
public final class BodyMath {
    public static final double NORMAL = 37;
    static final double MIN = 30;
    static final double MAX = 43;

    /** Faixa em que uma pessoa sem roupas próprias não sente frio nem calor. */
    static final double COMFORT_LOW = 10;
    static final double COMFORT_HIGH = 30;
    private static final double DEGREES_PER_DEGREE = 0.2;

    /** Temperatura a que um cômodo isolado tende. */
    private static final double INDOOR_CELSIUS = 18;
    /** O fogo aquece plenamente só até aqui. Acima disso a maior parte do calor se perde, e a lareira nunca sufoca. */
    private static final double COZY_CELSIUS = 24;
    private static final double EXCESS_HEAT = 0.25;

    /** A partir daqui o ar úmido atrapalha o suor. */
    private static final double HUMID_HEAT_START = 25;
    private static final double HUMID_HEAT = 0.6;

    /** Tempo, em segundos, para percorrer cerca de dois terços do caminho até o equilíbrio. */
    private static final double SECONDS_TO_CHANGE = 240;
    private static final double SECONDS_TO_RECOVER = 80;

    /** Graus que cada nível de uma refeição quente ou bebida gelada protege, como uma peça de roupa por dentro. */
    static final float DEGREES_PER_MEAL_LEVEL = 5;

    private static final double WET_CHILL = 10;
    private static final double RAIN_WETNESS_PER_SECOND = 0.04;
    private static final double SWIM_WETNESS_PER_SECOND = 0.5;
    private static final double DRYING_PER_SECOND = 0.015;

    private BodyMath() {
    }

    /** Temperatura do ar em volta do corpo: a de fora, amortecida pelas paredes, mais as fontes de calor. */
    public static double surroundings(double outdoors, ShelterState shelter) {
        double base = outdoors + (INDOOR_CELSIUS - outdoors) * Math.clamp(shelter.insulation(), 0, 1);
        double heat = shelter.heat();
        if (heat <= 0) {
            return base + heat;
        }
        double useful = Math.clamp(COZY_CELSIUS - base, 0, heat);
        return base + useful + (heat - useful) * EXCESS_HEAT;
    }

    /**
     * Calor sentido no ar úmido. Com o ar saturado, cada grau acima de 25 °C pesa 60% a mais; no ar da planície ou mais
     * seco, e no frio, nada muda.
     */
    public static double humidHeat(double celsius, double humidity) {
        return celsius + Math.max(0, celsius - HUMID_HEAT_START) * HUMID_HEAT * Math.max(0, Humidity.deviation(humidity));
    }

    /** Proteção de quem comeu algo quente ou bebeu algo gelado, conforme o nível de cada efeito. */
    static Insulation mealInsulation(int warmth, int cooling) {
        return new Insulation(DEGREES_PER_MEAL_LEVEL * warmth, DEGREES_PER_MEAL_LEVEL * cooling);
    }

    /**
     * Temperatura que o corpo sente. A roupa aproxima o ambiente da faixa de conforto sem nunca ultrapassá-la, e estar
     * molhado sempre esfria.
     *
     * @param tolerance graus que ampliam a faixa de conforto dos dois lados, como a resistência da dieta variada
     */
    static double felt(double surroundings, Insulation clothing, double wetness, double wetnessMultiplier, double tolerance) {
        double low = COMFORT_LOW - tolerance;
        double high = COMFORT_HIGH + tolerance;
        double felt = surroundings;
        if (surroundings < low) {
            felt = Math.min(low, surroundings + clothing.cold());
        } else if (surroundings > high) {
            felt = Math.max(high, surroundings - clothing.heat());
        }
        return felt - wetness * WET_CHILL * wetnessMultiplier;
    }

    /** Temperatura corporal em que o corpo estabiliza. */
    static double equilibrium(double felt, double tolerance) {
        double low = COMFORT_LOW - tolerance;
        double high = COMFORT_HIGH + tolerance;
        double strain = felt < low ? felt - low : Math.max(felt - high, 0);
        return Math.clamp(NORMAL + strain * DEGREES_PER_DEGREE, MIN, MAX);
    }

    /** Aproxima a temperatura do equilíbrio. Voltar ao normal é três vezes mais rápido que se afastar dele. */
    static double approach(double current, double target, double seconds, double multiplier) {
        boolean recovering = Math.abs(target - NORMAL) < Math.abs(current - NORMAL);
        double timeConstant = recovering ? SECONDS_TO_RECOVER : SECONDS_TO_CHANGE;
        return target + (current - target) * Math.exp(-seconds * multiplier / timeConstant);
    }

    /** Umidade das roupas, de 0 a 1. Elas secam mais depressa no calor. */
    static double wetness(double current, boolean swimming, boolean inRain, double surroundings, double seconds) {
        if (swimming) {
            return Math.min(1, current + SWIM_WETNESS_PER_SECOND * seconds);
        }
        if (inRain) {
            return Math.min(1, current + RAIN_WETNESS_PER_SECOND * seconds);
        }
        double warmth = Math.clamp(surroundings / 20, 0.5, 2.5);
        return Math.max(0, current - DRYING_PER_SECOND * warmth * seconds);
    }
}
