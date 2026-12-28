package com.terracore.disaster;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import com.terracore.climate.WeatherAnomaly;
import com.terracore.season.Season;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Intensidade, anomalia e serialização dos eventos em andamento. */
class ActiveDisasterTest {
    private static final long START = 1000;
    private static final int DURATION = 18000;

    private static ActiveDisaster event(DisasterType type, float severity) {
        return new ActiveDisaster(type, severity, 1.25F, START, START + DURATION);
    }

    @Test
    void strengthRisesHoldsAndFalls() {
        ActiveDisaster event = event(DisasterType.MONSOON, 1);
        assertEquals(0, event.strength(START, 1));
        assertEquals(0.5, event.strength(START + ActiveDisaster.RAMP_TICKS / 2, 1), 1e-9);
        assertEquals(1, event.strength(START + ActiveDisaster.RAMP_TICKS, 1), 1e-9);
        assertEquals(1, event.strength(START + DURATION / 2, 1), 1e-9);
        assertEquals(0.5, event.strength(START + DURATION - ActiveDisaster.RAMP_TICKS / 2, 1), 1e-9);
        assertEquals(0, event.strength(START + DURATION, 1));
        assertEquals(0, event.strength(START + DURATION + 500, 1), "depois do fim não há força negativa");
        assertEquals(0, event.strength(START - 500, 1));
    }

    @Test
    void severityAndConfigMultiplyTheStrength() {
        long peak = START + DURATION / 2;
        assertEquals(2.4, event(DisasterType.GALE, 1.2F).strength(peak, 2), 1e-6);
        assertEquals(0, event(DisasterType.GALE, 1.2F).strength(peak, 0));
        assertSame(WeatherAnomaly.NONE, event(DisasterType.GALE, 1).anomaly(peak, 0));
    }

    @Test
    void shortEventsStillReachFullStrength() {
        ActiveDisaster brief = new ActiveDisaster(DisasterType.GALE, 1, 0, 0, 200);
        assertEquals(1, brief.strength(100, 1), 1e-9);
    }

    @Test
    void sleepingShortensTheEvent() {
        ActiveDisaster event = event(DisasterType.BLIZZARD, 1);
        assertEquals(DURATION - 5000, event.shortenedBy(5000).remaining(START));
        ActiveDisaster over = event.shortenedBy(100_000);
        assertTrue(over.isOver(START));
        assertEquals(0, over.remaining(START));
        assertEquals(0, over.strength(START, 1));
        assertFalse(event.isOver(START));
    }

    @Test
    void eachDisasterHasItsOwnEffect() {
        WeatherAnomaly monsoon = DisasterType.MONSOON.anomaly(1, 0);
        WeatherAnomaly heat = DisasterType.HEAT_WAVE.anomaly(1, 0);
        WeatherAnomaly gale = DisasterType.GALE.anomaly(1, 0);
        WeatherAnomaly blizzard = DisasterType.BLIZZARD.anomaly(1, 0);
        assertTrue(heat.celsius() > 8 && heat.dryness() > 0 && heat.wind().speed() == 0);
        assertTrue(blizzard.celsius() < -8 && blizzard.snowstorm());
        assertTrue(gale.wind().speed() > blizzard.wind().speed() && blizzard.wind().speed() > monsoon.wind().speed());
        assertFalse(monsoon.snowstorm() || gale.snowstorm() || heat.snowstorm());
        for (Season season : Season.values()) {
            assertEquals(season, DisasterType.of(season).season());
        }
    }

    @ParameterizedTest
    @EnumSource(DisasterType.class)
    void survivesSavingAndTheNetwork(DisasterType type) {
        ActiveDisaster event = event(type, 0.9F);
        var json = ActiveDisaster.CODEC.encodeStart(JsonOps.INSTANCE, event).getOrThrow();
        assertEquals(event, ActiveDisaster.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow());

        DisasterState state = new DisasterState(Optional.of(event), Optional.of(type));
        var buffer = Unpooled.buffer();
        DisasterState.STREAM_CODEC.encode(buffer, state);
        assertEquals(state, DisasterState.STREAM_CODEC.decode(buffer));
        assertEquals(0, buffer.readableBytes());
    }

    @Test
    void savedDataKeepsEverything() {
        DisasterData data = new DisasterData();
        data.setActive(Optional.of(event(DisasterType.MONSOON, 1)));
        data.setSkyBefore(Optional.of(new DisasterData.SkyBefore(true, false)));
        data.setForecast(new ForecastQueue(List.of(new PlannedDisaster(DisasterType.GALE, 5000, 1, 2))));
        assertTrue(data.isDirty());
        var json = DisasterData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        DisasterData loaded = DisasterData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(data.active(), loaded.active());
        assertEquals(data.skyBefore(), loaded.skyBefore());
        assertEquals(data.forecast(), loaded.forecast());
    }

    @Test
    void postponingKeepsTheStrengthAndTheTimeLeft() {
        ActiveDisaster event = event(DisasterType.BLIZZARD, 1);
        ActiveDisaster later = event.postponedBy(5000);
        long now = START + ActiveDisaster.RAMP_TICKS / 3;
        assertEquals(event.strength(now, 1), later.strength(now + 5000, 1), 1e-9);
        assertEquals(event.remaining(now), later.remaining(now + 5000));
    }
}
