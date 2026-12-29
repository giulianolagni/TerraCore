package com.terracore.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.terracore.TerraCore;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** Teclas do mod. As do guia só valem com uma tela aberta e as do mapa só sem ela, então não disputam entre si. */
final class TerraCoreKeys {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(TerraCore.id("main"));

    static final KeyMapping TOGGLE_LENS = key("toggle_lens", KeyConflictContext.IN_GAME, InputConstants.KEY_J);
    static final KeyMapping TOGGLE_GUIDE = key("toggle_guide", KeyConflictContext.GUI, InputConstants.KEY_O);
    static final KeyMapping BOOKMARK = key("bookmark", KeyConflictContext.GUI, InputConstants.KEY_A);
    static final KeyMapping SHOW_RECIPES = key("show_recipes", KeyConflictContext.GUI, InputConstants.KEY_R);
    static final KeyMapping SHOW_USES = key("show_uses", KeyConflictContext.GUI, InputConstants.KEY_U);

    static final KeyMapping OPEN_MAP = key("open_map", KeyConflictContext.IN_GAME, InputConstants.KEY_M);
    static final KeyMapping NEW_WAYPOINT = key("new_waypoint", KeyConflictContext.IN_GAME, InputConstants.KEY_B);
    static final KeyMapping TOGGLE_MINIMAP = key("toggle_minimap", KeyConflictContext.IN_GAME, InputConstants.KEY_N);
    static final KeyMapping TOGGLE_MARKERS = key("toggle_markers", KeyConflictContext.IN_GAME, InputConstants.KEY_V);
    static final KeyMapping ZOOM_IN = key("zoom_in", KeyConflictContext.IN_GAME, InputConstants.KEY_EQUALS);
    static final KeyMapping ZOOM_OUT = key("zoom_out", KeyConflictContext.IN_GAME, InputConstants.KEY_MINUS);
    static final KeyMapping CYCLE_ZOOM = key("cycle_zoom", KeyConflictContext.IN_GAME, InputConstants.KEY_Z);

    private TerraCoreKeys() {
    }

    private static KeyMapping key(String name, KeyConflictContext context, int code) {
        return new KeyMapping("key.terracore." + name, context, InputConstants.Type.KEYBOARD, code, CATEGORY);
    }

    static void register(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(TOGGLE_LENS);
        event.register(TOGGLE_GUIDE);
        event.register(BOOKMARK);
        event.register(SHOW_RECIPES);
        event.register(SHOW_USES);
        event.register(OPEN_MAP);
        event.register(NEW_WAYPOINT);
        event.register(TOGGLE_MINIMAP);
        event.register(TOGGLE_MARKERS);
        event.register(ZOOM_IN);
        event.register(ZOOM_OUT);
        event.register(CYCLE_ZOOM);
    }
}
