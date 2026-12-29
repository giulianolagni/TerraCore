package com.terracore.village;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class WinterGuardianTest {
    /** Como o Herói da Vila: arredonda para baixo, mas nunca deixa de descontar. */
    @ParameterizedTest
    @CsvSource({"20,0.2,4", "24,0.2,4", "1,0.2,1", "4,0.2,1", "64,0.9,57", "10,0.01,1"})
    void theDiscountIsAShareOfTheBasePrice(int baseCount, double discount, int reduction) {
        assertEquals(reduction, WinterGuardian.priceReduction(baseCount, discount));
    }
}
