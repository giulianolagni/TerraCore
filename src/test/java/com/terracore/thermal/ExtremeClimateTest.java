package com.terracore.thermal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import com.terracore.config.ServerConfig;
import org.junit.jupiter.api.Test;

/** O que as temperaturas padrão do Nether e do End fazem com o corpo, depois de tempo bastante para ele estabilizar. */
class ExtremeClimateTest {
    private static final double NETHER = ServerConfig.INSTANCE.climate.netherTemperature.getDefault();
    private static final double END = ServerConfig.INSTANCE.climate.endTemperature.getDefault();

    private static ThermalStage settle(double air, Insulation protection) {
        return ThermalStage.of(BodyMath.equilibrium(BodyMath.felt(air, protection, 0, 1, 0), 0));
    }

    @Test
    void theUnprotectedReachTheLastStage() {
        assertEquals(ThermalStage.HYPERTHERMIA, settle(NETHER, Insulation.NONE));
        assertEquals(ThermalStage.HYPOTHERMIA, settle(END, Insulation.NONE));
    }

    @Test
    void theWeakestIcedDrinkAlreadyPreventsHyperthermia() {
        assertNotEquals(ThermalStage.HYPERTHERMIA, settle(NETHER, BodyMath.mealInsulation(0, 1)));
    }

    @Test
    void aHotMealAloneIsNotEnoughForTheEnd() {
        assertEquals(ThermalStage.HYPOTHERMIA, settle(END, BodyMath.mealInsulation(2, 0)));
    }

    @Test
    void theClimateSuitReachesComfortInBoth() {
        ClimateControl hot = ClimateControl.regulate(NETHER, Insulation.NONE, 0, 4, false, ClimateSuit.CAPACITY, 1, 1);
        assertEquals(ThermalStage.COMFORTABLE, settle(NETHER, new Insulation(0, hot.heat())));
        ClimateControl cold = ClimateControl.regulate(END, Insulation.NONE, 0, 4, false, ClimateSuit.CAPACITY, 1, 1);
        assertEquals(ThermalStage.COMFORTABLE, settle(END, new Insulation(cold.cold(), 0)));
    }
}
