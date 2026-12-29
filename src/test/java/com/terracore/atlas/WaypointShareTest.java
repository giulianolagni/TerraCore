package com.terracore.atlas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class WaypointShareTest {
    private static final GlobalPos PLACE = GlobalPos.of(Level.NETHER, new BlockPos(-120, 70, 3000));

    @Test
    void tokenRoundTrips() {
        WaypointShare named = new WaypointShare("Forja do João 2", WaypointIcon.FORGE, 0x00AB0C, PLACE);
        assertEquals("forge 00ab0c minecraft:the_nether -120 70 3000 Forja do João 2", named.token());
        assertEquals(Optional.of(named), WaypointShare.parse(named.token()));
        WaypointShare unnamed = new WaypointShare("", WaypointIcon.ICE_CAVE, 0xFFFFFF, PLACE);
        assertEquals(Optional.of(unnamed), WaypointShare.parse(unnamed.token()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "home", "castle ffffff minecraft:overworld 0 0 0", "home red minecraft:overworld 0 0 0", "home ffffff Bad:Id! 0 0 0",
            "home ffffff minecraft:overworld x 0 0", "home ffffff minecraft:overworld 30000001 0 0", "home ffffff minecraft:overworld 0 5000 0",
            "home ffffff minecraft:overworld 99999999999 0 0", "home ffffff minecraft:overworld 0 0"})
    void malformedTokensAreRejected(String token) {
        assertEquals(Optional.empty(), WaypointShare.parse(token));
    }

    @Test
    void namesAreCleaned() {
        assertEquals("Casa", WaypointShare.cleanName("  §Casa\n "));
        assertEquals(WaypointShare.MAX_NAME_LENGTH, WaypointShare.cleanName("a".repeat(80)).length());
        String cut = WaypointShare.cleanName("a".repeat(31) + "🏔");
        assertEquals("a".repeat(31), cut, "não corta um caractere ao meio");
    }

    @Test
    void messageIsTranslatableAndItsButtonSavesTheWaypoint() {
        WaypointShare share = new WaypointShare("Mina", WaypointIcon.MINE, 0x9098A8, PLACE);
        TranslatableContents message = assertInstanceOf(TranslatableContents.class, WaypointSharing.message(Component.literal("Ana"), share).getContents());
        assertEquals("terracore.waypoint.share.message", message.getKey());
        Component button = assertInstanceOf(Component.class, message.getArgs()[message.getArgs().length - 1]);
        String command = assertInstanceOf(ClickEvent.RunCommand.class, button.getStyle().getClickEvent()).command();
        String prefix = "/" + WaypointShare.COMMAND + " ";
        assertTrue(command.startsWith(prefix), command);
        assertEquals(Optional.of(share), WaypointShare.parse(command.substring(prefix.length())));
    }
}
