package com.terracore.thermal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.core.Humidity;
import com.terracore.shelter.ShelterState;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class BodyMathTest {
    private static final double WINTER_NIGHT = -10;
    private static final Insulation LEATHER = new Insulation(12, -4);
    private static final Insulation LINED_LEATHER = new Insulation(24, -8);

    private static ShelterState room(double insulation, double heat) {
        return new ShelterState(true, true, insulation, heat, 0, 40);
    }

    private static double equilibrium(double surroundings, Insulation clothing, double wetness) {
        return BodyMath.equilibrium(BodyMath.felt(surroundings, clothing, wetness, 1, 0), 0);
    }

    /** Segundos até o estágio, partindo da temperatura normal, ou -1 se ele nunca chega. */
    private static int secondsTo(ThermalStage stage, double equilibrium) {
        double temperature = BodyMath.NORMAL;
        for (int second = 1; second <= 7200; second++) {
            temperature = BodyMath.approach(temperature, equilibrium, 1, 1);
            if (ThermalStage.of(temperature) == stage) {
                return second;
            }
        }
        return -1;
    }

    @ParameterizedTest
    @ValueSource(doubles = {10, 15, 20, 25, 30})
    void mildWeatherIsAlwaysComfortable(double celsius) {
        assertEquals(BodyMath.NORMAL, equilibrium(celsius, Insulation.NONE, 0), 1e-6);
    }

    @Test
    void winterNightWarnsLongBeforeHurting() {
        double equilibrium = equilibrium(WINTER_NIGHT, Insulation.NONE, 0);
        int shivering = secondsTo(ThermalStage.SHIVERING, equilibrium);
        int hypothermia = secondsTo(ThermalStage.HYPOTHERMIA, equilibrium);
        assertTrue(shivering >= 45, "tremor em " + shivering);
        assertTrue(hypothermia - shivering >= 240, "do aviso ao dano: " + (hypothermia - shivering));
    }

    /** Um ensopado segura quem está mal agasalhado; não substitui a roupa em uma noite de inverno. */
    @Test
    void hotMealsAndIcedDrinksHelpWithoutReplacingClothes() {
        Insulation stew = BodyMath.mealInsulation(2, 0);
        Insulation juice = BodyMath.mealInsulation(0, 2);
        assertEquals(new Insulation(2 * BodyMath.DEGREES_PER_MEAL_LEVEL, 0), stew);
        assertEquals(Insulation.NONE, BodyMath.mealInsulation(0, 0));
        double bare = equilibrium(WINTER_NIGHT, Insulation.NONE, 0);
        double fed = equilibrium(WINTER_NIGHT, stew, 0);
        assertTrue(fed > bare && fed < BodyMath.NORMAL, "sem comer " + bare + ", com ensopado " + fed);
        assertEquals(BodyMath.NORMAL, equilibrium(WINTER_NIGHT, LEATHER.plus(stew), 0), 0.5, "couro e ensopado");
        assertTrue(equilibrium(45, juice, 0) < equilibrium(45, Insulation.NONE, 0), "o suco não refrescou");
        assertEquals(equilibrium(45, Insulation.NONE, 0), equilibrium(45, stew, 0), 1e-6, "a sopa não piora o calor");
    }

    @Test
    void clothingSolvesTheCold() {
        assertEquals(-1, secondsTo(ThermalStage.NUMB, equilibrium(WINTER_NIGHT, LEATHER, 0)));
        assertEquals(BodyMath.NORMAL, equilibrium(WINTER_NIGHT, LINED_LEATHER, 0), 1e-6);
    }

    @Test
    void clothingNeverOvershootsComfort() {
        assertEquals(BodyMath.COMFORT_LOW, BodyMath.felt(5, new Insulation(100, 0), 0, 1, 0), 1e-6);
        assertEquals(BodyMath.COMFORT_HIGH, BodyMath.felt(35, new Insulation(0, 100), 0, 1, 0), 1e-6);
    }

    @Test
    void winterClothesHurtInTheHeat() {
        assertTrue(equilibrium(38, LEATHER, 0) > equilibrium(38, Insulation.NONE, 0));
    }

    @Test
    void wetClothesChill() {
        assertTrue(equilibrium(5, Insulation.NONE, 1) < equilibrium(5, Insulation.NONE, 0));
        assertEquals(BodyMath.felt(5, Insulation.NONE, 0, 1, 0), BodyMath.felt(5, Insulation.NONE, 1, 0, 0), 1e-6);
        assertTrue(equilibrium(40, Insulation.NONE, 1) < equilibrium(40, Insulation.NONE, 0), "molhar-se alivia o calor");
    }

    @Test
    void insulatedRoomWithFireIsSafeInAnySeason() {
        for (double outdoors = -25; outdoors <= 30; outdoors++) {
            double indoors = BodyMath.surroundings(outdoors, room(0.5, 12));
            assertTrue(indoors >= 8 && indoors <= BodyMath.COMFORT_HIGH, outdoors + " fora, " + indoors + " dentro");
        }
    }

    @Test
    void wallsAloneSoftenBothExtremes() {
        assertTrue(BodyMath.surroundings(-20, room(0.6, 0)) > -20);
        assertTrue(BodyMath.surroundings(40, room(0.6, 0)) < 40);
        assertEquals(-20, BodyMath.surroundings(-20, ShelterState.NONE), 1e-6);
    }

    @Test
    void manyFiresDoNotRoastTheRoom() {
        assertTrue(BodyMath.surroundings(18, room(0.5, 25)) < 32);
    }

    @Test
    void recoveryIsFasterThanDecline() {
        double cooled = BodyMath.approach(37, 33, 60, 1);
        double warmed = BodyMath.approach(33, 37, 60, 1);
        assertTrue(warmed - 33 > 37 - cooled);
        assertEquals(35, BodyMath.approach(35, 30, 60, 0), 1e-6, "multiplicador zero congela a temperatura corporal");
    }

    @Test
    void approachDoesNotDependOnTheInterval() {
        double step = 37;
        for (int i = 0; i < 60; i++) {
            step = BodyMath.approach(step, 33, 1, 1);
        }
        assertEquals(BodyMath.approach(37, 33, 60, 1), step, 1e-6);
    }

    @Test
    void toleranceWidensTheComfortRange() {
        assertEquals(BodyMath.NORMAL, BodyMath.equilibrium(BodyMath.felt(6, Insulation.NONE, 0, 1, 4), 4), 1e-6);
        assertEquals(BodyMath.NORMAL, BodyMath.equilibrium(BodyMath.felt(34, Insulation.NONE, 0, 1, 4), 4), 1e-6);
    }

    @Test
    void clothesGetWetAndDry() {
        assertEquals(1, BodyMath.wetness(0, true, true, 20, 5));
        assertTrue(BodyMath.wetness(0, false, true, 20, 5) < 0.5);
        assertTrue(BodyMath.wetness(1, false, false, 40, 10) < BodyMath.wetness(1, false, false, 0, 10));
        assertEquals(0, BodyMath.wetness(0.01, false, false, 20, 60));
    }

    @Test
    void stagesAreOrderedFromColdToHot() {
        assertEquals(ThermalStage.HYPOTHERMIA, ThermalStage.of(31));
        assertEquals(ThermalStage.NUMB, ThermalStage.of(34));
        assertEquals(ThermalStage.SHIVERING, ThermalStage.of(35.5));
        assertEquals(ThermalStage.COMFORTABLE, ThermalStage.of(37));
        assertEquals(ThermalStage.FATIGUED, ThermalStage.of(38.5));
        assertEquals(ThermalStage.EXHAUSTED, ThermalStage.of(40));
        assertEquals(ThermalStage.HYPERTHERMIA, ThermalStage.of(41));
        assertEquals(3, ThermalStage.HYPOTHERMIA.severity());
        assertEquals(3, ThermalStage.HYPERTHERMIA.severity());
        assertFalse(ThermalStage.COMFORTABLE.isCold() || ThermalStage.COMFORTABLE.isHot());
    }

    @Test
    void stagesDoNotFlickerAtTheLimit() {
        assertEquals(ThermalStage.SHIVERING, ThermalStage.of(35.99, ThermalStage.COMFORTABLE));
        assertEquals(ThermalStage.SHIVERING, ThermalStage.of(36.1, ThermalStage.SHIVERING));
        assertEquals(ThermalStage.COMFORTABLE, ThermalStage.of(36.3, ThermalStage.SHIVERING));
        assertEquals(ThermalStage.FATIGUED, ThermalStage.of(37.9, ThermalStage.FATIGUED));
        assertEquals(ThermalStage.COMFORTABLE, ThermalStage.of(37.7, ThermalStage.FATIGUED));
        assertEquals(ThermalStage.HYPERTHERMIA, ThermalStage.of(42, ThermalStage.HYPOTHERMIA));
    }

    @Test
    void bodyStateSurvivesSaving() {
        BodyState state = new BodyState(34.2, 0.6);
        var tag = BodyState.CODEC.codec().encodeStart(NbtOps.INSTANCE, state).getOrThrow();
        assertEquals(state, BodyState.CODEC.codec().parse(NbtOps.INSTANCE, tag).getOrThrow());
    }

    @Test
    void humidHeatFeelsHotter() {
        assertEquals(41, BodyMath.humidHeat(35, 1), 1e-6);
        assertEquals(35, BodyMath.humidHeat(35, Humidity.NEUTRAL), 1e-6);
        assertEquals(35, BodyMath.humidHeat(35, 0), 1e-6, "o ar seco não refresca");
        assertEquals(10, BodyMath.humidHeat(10, 1), 1e-6, "no frio a umidade do ar não pesa");
    }
}
