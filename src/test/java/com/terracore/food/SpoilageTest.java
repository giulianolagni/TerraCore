package com.terracore.food;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.terracore.core.Humidity;
import com.terracore.season.SeasonDate;
import com.terracore.season.SeasonState;
import java.util.Arrays;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Curva de validade: relógio, ritmos e o componente de frescor. */
class SpoilageTest {
    private static final long DAY = 24000;
    private static final Preservation SALTED = Preservation.NONE.withSalt();
    private static final Preservation SMOKED = Preservation.NONE.withSmoke();

    @ParameterizedTest
    @CsvSource({"1, 1.5", "0, 1", "-1, 0.5"})
    void summerSpoilsFasterThanWinter(double warmth, double factor) {
        assertEquals(factor, SpoilageMath.seasonFactor(warmth), 1e-6);
    }

    @Test
    void coldPlacesPreserveBetterWithinLimits() {
        assertEquals(1, SpoilageMath.climateFactor(20), 1e-6);
        assertEquals(0.5, SpoilageMath.climateFactor(0), 1e-6);
        assertEquals(0.4, SpoilageMath.climateFactor(-60), 1e-6);
        assertEquals(1.75, SpoilageMath.climateFactor(80), 1e-6);
    }

    @Test
    void preservationMethodsStack() {
        double salted = SpoilageMath.preservationFactor(SALTED, false, 1);
        double both = SpoilageMath.preservationFactor(SALTED.withSmoke(), false, 1);
        double cellar = SpoilageMath.preservationFactor(SALTED.withSmoke(), true, 1);
        assertEquals(1, SpoilageMath.preservationFactor(Preservation.NONE, false, 1), 1e-6);
        assertEquals(SpoilageMath.SALTED, salted, 1e-6);
        assertEquals(SpoilageMath.SMOKED, SpoilageMath.preservationFactor(SMOKED, false, 1), 1e-6);
        assertTrue(both < salted && cellar < both);
        assertTrue(1 / SpoilageMath.preservationFactor(Preservation.NONE, true, 1) > 2.5, "o porão conserva muito mais");
    }

    @Test
    void preservationMultiplierScalesTheGain() {
        assertEquals(1, SpoilageMath.preservationFactor(SALTED, true, 0), 1e-6);
        double normalGain = 1 / SpoilageMath.preservationFactor(SMOKED, false, 1) - 1;
        double doubledGain = 1 / SpoilageMath.preservationFactor(SMOKED, false, 2) - 1;
        assertEquals(2 * normalGain, doubledGain, 1e-6);
    }

    @Test
    void rateIsNeverZeroByAccident() {
        assertEquals(1, SpoilageMath.toRate(0.000001));
        assertEquals(1500, SpoilageMath.toRate(1.5));
    }

    @Test
    void foodAgesWithoutChangingTheComponent() {
        Freshness fresh = Freshness.ofAge(0, Freshness.NORMAL_RATE, 5 * DAY);
        assertEquals(0, fresh.ageAt(5 * DAY));
        assertEquals(2 * DAY, fresh.ageAt(7 * DAY));
        assertEquals(1.0 / 3, SpoilageMath.remaining(fresh.ageAt(7 * DAY), 3 * DAY), 1e-6);
        assertEquals(0, SpoilageMath.remaining(fresh.ageAt(20 * DAY), 3 * DAY));
        assertEquals(0, fresh.ageAt(DAY), "o relógio de outro mundo não rejuvenesce nem estraga");
    }

    @Test
    void rateScalesAging() {
        Freshness slow = Freshness.ofAge(0, 350, 0);
        assertEquals(3500, slow.ageAt(10000));
    }

    @Test
    void changingPlaceKeepsTheAge() {
        Freshness food = Freshness.ofAge(0, 1000, 0);
        Freshness cellar = food.withRate(350, DAY);
        assertTrue(cellar.ageAt(DAY) >= DAY && cellar.ageAt(DAY) <= DAY + Freshness.GRID, "idade: " + cellar.ageAt(DAY));
        Freshness frozen = cellar.withRate(0, DAY);
        assertEquals(frozen.ageAt(DAY), frozen.ageAt(100 * DAY));
        assertSame(food, food.withRate(1000, 3 * DAY));
    }

    @Test
    void roundingNeverMakesFoodYounger() {
        for (long now = 100000; now < 103000; now += 137) {
            for (int rate : new int[] {0, 1, 175, 350, 500, 1000, 1750}) {
                for (long age : new long[] {0, 1, 999, 12345}) {
                    assertTrue(Freshness.ofAge(age, rate, now).ageAt(now) >= age, age + " em " + now + " no ritmo " + rate);
                }
            }
        }
    }

    @Test
    void foodObtainedInTheSameHourStacks() {
        assertEquals(Freshness.ofAge(0, 1000, 50001), Freshness.ofAge(0, 1000, 50999));
        assertNotEquals(Freshness.ofAge(0, 1000, 50001), Freshness.ofAge(0, 1000, 51001));
    }

    @Test
    void mixingAveragesByAmount() {
        long now = 10 * DAY;
        Freshness old = Freshness.ofAge(8000, 1000, now);
        Freshness fresh = Freshness.ofAge(0, 1000, now);
        assertEquals(6000, Freshness.blend(old, 3, fresh, 1, now).ageAt(now), Freshness.GRID);
        assertSame(old, Freshness.blend(old, 3, Freshness.ofAge(8000, 1000, now), 60, now));
    }

    @Test
    void clockFollowsTheWorldAndNeverGoesBack() {
        SpoilageClock clock = new SpoilageClock(0, Long.MIN_VALUE);
        assertEquals(0, clock.advance(100000, 1), "o primeiro tick só marca o início");
        assertEquals(1000, clock.advance(101000, 1));
        assertEquals(2500, clock.advance(102000, 1.5));
        assertEquals(2500, clock.advance(50, 1), "voltar o relógio do mundo não rejuvenesce");
        assertEquals(2500, clock.advance(1050, 0), "ritmo zero para a deterioração");
        assertEquals(2500 + DAY, clock.advance(1050 + 50 * DAY, 1), "um salto de comando vale no máximo um dia");
    }

    @Test
    void clockSurvivesSaving() {
        SpoilageClock clock = new SpoilageClock(1234.5, 9000);
        var tag = SpoilageClock.CODEC.encodeStart(NbtOps.INSTANCE, clock).getOrThrow();
        SpoilageClock loaded = SpoilageClock.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
        assertEquals(1244, loaded.advance(9010, 1));
    }

    /** O verão apressa e o inverno atrasa: feita em qualquer dia, a conserva dura perto de um ano. */
    @ParameterizedTest
    @CsvSource({"8", "20"})
    void preservesLastAboutAYearWheneverTheyAreMade(int daysPerSeason) {
        int year = SeasonDate.daysPerYear(daysPerSeason);
        long shelfLife = SeasonDate.ticksPerYear(daysPerSeason);
        for (int made = 0; made < year; made++) {
            double age = 0;
            int days = 0;
            while (SpoilageMath.remaining((long) age, shelfLife) > 0) {
                age += DAY * SpoilageMath.seasonFactor(SeasonState.of(new SeasonDate((made + days) * DAY, daysPerSeason), 1).warmth());
                days++;
                if (days == year / 2) {
                    double left = SpoilageMath.remaining((long) age, shelfLife);
                    assertTrue(left > 0.3 && left < 0.7, "meio ano depois do dia " + made + " resta " + left);
                }
            }
            assertEquals(year, days, year * 0.05 + 1, "feita no dia " + made);
        }
    }

    @Test
    void iceLastsItsTime() {
        assertEquals(new IceReserve(600, 0, 0), IceReserve.melt(1000, 400, new long[] {}));
        assertEquals(new IceReserve(0, 0, 0), IceReserve.melt(1000, 1000, new long[] {500}), "a unidade seguinte só começa quando é preciso");
        assertEquals(new IceReserve(400, 1, 0), IceReserve.melt(100, 200, new long[] {500, 500}));
        assertEquals(new IceReserve(0, 0, 0), IceReserve.melt(0, 0, new long[] {500}));
    }

    @Test
    void iceCatchUpMatchesTickingAndReportsExposure() {
        long[] supplies = {500, 500, 500};
        assertEquals(new IceReserve(0, 3, 700), IceReserve.melt(200, 2400, supplies));

        long reserve = 200;
        int used = 0;
        long exposed = 0;
        for (int i = 0; i < 120; i++) {
            IceReserve step = IceReserve.melt(reserve, 20, Arrays.copyOfRange(supplies, used, supplies.length));
            reserve = step.reserve();
            used += step.used();
            exposed += step.exposed();
        }
        assertEquals(new IceReserve(0, 3, 700), new IceReserve(reserve, used, exposed));
    }

    @Test
    void theThermalBarrelBeatsAChestInAnyClimate() {
        for (double celsius : new double[] {-40, -10, 0, 12, 20, 35, 60}) {
            double chest = SpoilageMath.climateFactor(celsius);
            double barrel = SpoilageMath.insulatedClimate(celsius, 1);
            assertTrue(barrel < chest, celsius + " °C: baú " + chest + ", barril " + barrel);
            assertEquals(chest, SpoilageMath.insulatedClimate(celsius, 0), 1e-6, "sem o benefício na config");
            assertTrue(SpoilageMath.insulatedClimate(celsius, 2) < barrel);
        }
        assertEquals(SpoilageMath.insulatedClimate(20, 1), SpoilageMath.insulatedClimate(60, 1), 1e-6, "o calor de fora não entra");
    }

    @Test
    void humidAirSpoilsFoodSooner() {
        assertEquals(1.3, SpoilageMath.humidityFactor(1), 1e-9);
        assertEquals(1, SpoilageMath.humidityFactor(Humidity.NEUTRAL), 1e-9);
        assertEquals(0.8, SpoilageMath.humidityFactor(0), 1e-9);
    }
}
