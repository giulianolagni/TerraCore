package com.terracore.engineering;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class HeatMathTest {
    private static final double EPSILON = 1e-9;

    private static HeatMath.Flow solve(double[] stored, double[] demands, int pipes) {
        return HeatMath.solve(stored, demands, pipes, HeatMath.PIPE_LOSS);
    }

    private static double[] of(double... values) {
        return values;
    }

    @Test
    void anAmpleBoilerSatisfiesEveryone() {
        HeatMath.Flow flow = solve(of(1000), of(80, 20), 10);
        assertEquals(1, flow.satisfaction());
        assertArrayEquals(of(104), flow.drained(), EPSILON);
    }

    @Test
    void shortageIsSharedEqually() {
        HeatMath.Flow flow = solve(of(54), of(80, 20), 10);
        assertEquals(0.5, flow.satisfaction(), EPSILON);
        assertArrayEquals(of(54), flow.drained(), EPSILON);
    }

    @Test
    void boilersContributeInProportionToTheirPressure() {
        HeatMath.Flow flow = solve(of(300, 100, 0), of(100), 0);
        assertArrayEquals(of(75, 25, 0), flow.drained(), EPSILON);
    }

    @Test
    void distanceCostsHeat() {
        double last = 2;
        for (int pipes : new int[] {0, 50, 100, 200, 400}) {
            double satisfaction = solve(of(200), of(200), pipes).satisfaction();
            assertTrue(satisfaction < last, pipes + " tubos: " + satisfaction);
            last = satisfaction;
        }
        assertEquals(1, solve(of(200), of(200), 0).satisfaction());
        assertEquals(1, HeatMath.solve(of(200), of(200), 400, 0).satisfaction(), "sem perda na config");
    }

    @Test
    void aNetworkTooLongForItsBoilerHeatsNothing() {
        HeatMath.Flow flow = solve(of(200), of(80), 600);
        assertEquals(0, flow.satisfaction());
        assertArrayEquals(of(200), flow.drained(), EPSILON);
    }

    @Test
    void withoutDemandTheSteamStaysPut() {
        assertArrayEquals(of(0), solve(of(500), of(), 100).drained());
        assertArrayEquals(of(0), solve(of(500), of(0, 0), 100).drained());
    }

    @Test
    void emptyNetworksAreHarmless() {
        assertEquals(0, solve(of(), of(80), 5).satisfaction());
        assertEquals(0, solve(of(0, 0), of(80), 5).satisfaction());
        assertArrayEquals(of(0, 0), solve(of(0, 0), of(80), 5).drained());
    }

    @Test
    void heatIsConserved() {
        for (int seed = 0; seed < 200; seed++) {
            var random = new java.util.Random(seed);
            double[] stored = random.doubles(1 + random.nextInt(4), 0, 500).toArray();
            double[] demands = random.doubles(1 + random.nextInt(6), 0, 200).toArray();
            int pipes = random.nextInt(800);
            HeatMath.Flow flow = solve(stored, demands, pipes);
            double supply = Arrays.stream(stored).sum();
            double delivered = Arrays.stream(demands).sum() * flow.satisfaction();
            assertEquals(delivered + Math.min(supply, pipes * HeatMath.PIPE_LOSS), Arrays.stream(flow.drained()).sum(), 1e-6, "semente " + seed);
            assertTrue(flow.satisfaction() >= 0 && flow.satisfaction() <= 1);
            for (int i = 0; i < stored.length; i++) {
                assertTrue(flow.drained()[i] <= stored[i] + 1e-6, "a caldeira " + i + " deu mais do que tinha, semente " + seed);
            }
        }
    }

    @Test
    void oneBoilerFeedsTwoRadiatorsInTheHarshestCold() {
        double produced = HeatMath.BOILER_OUTPUT_PER_TICK * 20;
        double demand = HeatMath.radiatorDemand(8, -30, 18);
        assertEquals(1, solve(of(produced), of(demand, demand), 50).satisfaction());
        assertTrue(solve(of(produced), of(demand, demand, demand), 50).satisfaction() < 1);
    }

    @Test
    void demandFollowsAreaAndCold() {
        assertEquals(4 * HeatMath.radiatorDemand(4, 0, 18), HeatMath.radiatorDemand(8, 0, 18), EPSILON);
        assertTrue(HeatMath.radiatorDemand(8, -30, 18) > HeatMath.radiatorDemand(8, 0, 18));
        assertEquals(0, HeatMath.radiatorDemand(8, 18, 18));
        assertEquals(0, HeatMath.radiatorDemand(8, 35, 18));
    }

    @Test
    void radiatorStepsReachTheConfiguredMaximum() {
        assertArrayEquals(new int[] {4, 8, 12, 16}, radii(16));
        assertArrayEquals(new int[] {1, 2, 3, 4}, radii(4));
        assertArrayEquals(new int[] {8, 16, 24, 32}, radii(32));
    }

    private static int[] radii(int max) {
        return IntStream.range(0, 4).map(step -> HeatMath.radiatorRadius(step, 4, max)).toArray();
    }

    @Test
    void theBoilerWaitsForThePressureToDropBeforeRelighting() {
        double almostFull = HeatMath.BOILER_CAPACITY * 0.9;
        assertTrue(HeatMath.shouldFire(true, almostFull));
        assertFalse(HeatMath.shouldFire(false, almostFull));
        assertFalse(HeatMath.shouldFire(true, HeatMath.BOILER_CAPACITY));
        assertTrue(HeatMath.shouldFire(false, HeatMath.BOILER_CAPACITY * 0.7));
    }

    @Test
    void signalIsZeroOnlyWhenEmpty() {
        assertEquals(0, HeatMath.signal(0));
        assertEquals(1, HeatMath.signal(0.001));
        assertEquals(8, HeatMath.signal(0.5));
        assertEquals(15, HeatMath.signal(1));
    }
}
