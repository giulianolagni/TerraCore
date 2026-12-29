package com.terracore.food;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ProcessTest {
    @Test
    void remainingTimeCountsEveryBatch() {
        assertEquals(new Process(0, 200), Process.batches(0, 200, 8, 8));
        assertEquals(new Process(0.25, 350), Process.batches(50, 200, 9, 8), "a nona carne pede outra porção");
        assertEquals(new Process(0.5, 50), Process.batches(50, 100, 1, 2));
    }
}
