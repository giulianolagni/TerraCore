package com.terraviva.health;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terraviva.core.ModEffects;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

/** Tabela de ferimentos e curas. */
class InjuryTest {
    private static final double EPSILON = 1e-9;

    @ParameterizedTest
    @CsvSource({"5.9, 1, 0", "6, 1, 0.2", "10, 1, 0.5", "30, 1, 0.8", "10, 0, 0", "10, 0.5, 0.25", "6, 5, 0.8"})
    void onlySevereFallsBreakBones(double damage, double severity, double chance) {
        assertEquals(chance, InjuryMath.fractureChance(damage, severity), EPSILON);
    }

    @ParameterizedTest
    @CsvSource({"4.9, 1, 0", "5, 1, 0.25", "10, 1, 0.4", "40, 1, 0.6", "10, 0, 0", "5, 5, 0.6"})
    void onlyHeavyCutsBleed(double damage, double severity, double chance) {
        assertEquals(chance, InjuryMath.bleedingChance(damage, severity), EPSILON);
    }

    @Test
    void everyInjuryHealsOnItsOwn() {
        assertEquals(InjuryMath.FRACTURE_TICKS, InjuryMath.duration(InjuryMath.FRACTURE_TICKS, 1));
        assertEquals(InjuryMath.FRACTURE_TICKS / 2, InjuryMath.duration(InjuryMath.FRACTURE_TICKS, 2));
        assertEquals(InjuryMath.FRACTURE_TICKS * 10, InjuryMath.duration(InjuryMath.FRACTURE_TICKS, 0), "recuperação em zero não é eterna");
    }

    static Stream<Arguments> cures() {
        return Stream.of(
                Arguments.of(HealthContent.SPLINT.get(), List.of(ModEffects.FRACTURE)),
                Arguments.of(HealthContent.BANDAGE.get(), List.of(ModEffects.BLEEDING)),
                Arguments.of(HealthContent.HERBAL_TEA.get(), List.of(ModEffects.COMMON_COLD, ModEffects.UPSET_STOMACH)),
                Arguments.of(HealthContent.BERRY_TEA.get(), List.of()));
    }

    @ParameterizedTest
    @MethodSource("cures")
    void eachRemedyCuresItsInjury(RemedyItem remedy, List<Holder<MobEffect>> effects) {
        assertEquals(effects, remedy.cures());
    }

    @Test
    void coldNeedsBothWetAndChilly() {
        assertTrue(InjuryMath.exposure(0, 1, 0, 1) > 0);
        assertEquals(0, InjuryMath.exposure(0, 1, 15, 1), EPSILON, "molhado no calor");
        assertEquals(0, InjuryMath.exposure(0, 0.1, -20, 1), EPSILON, "seco no frio");
    }

    @Test
    void coldTakesMinutesToCatchAndLessToShakeOff() {
        double exposure = 0;
        for (int second = 0; second < 179; second++) {
            exposure = InjuryMath.exposure(exposure, 1, 0, 1);
        }
        assertTrue(exposure < 1, "ficou doente antes de três minutos");
        exposure = InjuryMath.exposure(exposure, 1, 0, 2);
        assertEquals(1, exposure, EPSILON);
        for (int second = 0; second < 91; second++) {
            exposure = InjuryMath.exposure(exposure, 0, 0, 1);
        }
        assertEquals(0, exposure, EPSILON);
    }
}
