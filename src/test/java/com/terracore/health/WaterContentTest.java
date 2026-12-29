package com.terracore.health;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class WaterContentTest {
    private static final WaterContent CHILLED = new WaterContent(3, true, true);

    @Test
    void canteensSavedBeforeTheChillStillLoad() {
        var saved = JsonParser.parseString("{\"sips\": 2, \"purified\": true}");
        assertEquals(new WaterContent(2, true, false), WaterContent.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
    }

    @Test
    void theChillSurvivesSavingAndTheNetwork() {
        var saved = WaterContent.CODEC.encodeStart(JsonOps.INSTANCE, CHILLED).getOrThrow();
        assertEquals(CHILLED, WaterContent.CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow());
        var buffer = Unpooled.buffer();
        WaterContent.STREAM_CODEC.encode(buffer, CHILLED);
        assertEquals(CHILLED, WaterContent.STREAM_CODEC.decode(buffer));
    }

    @Test
    void everySipIsColdUntilTheCanteenIsEmpty() {
        WaterContent second = CHILLED.afterSip();
        assertEquals(new WaterContent(2, true, true), second);
        assertTrue(second.afterSip().chilled());
        assertFalse(second.afterSip().afterSip().chilled(), "vazio");
    }
}
