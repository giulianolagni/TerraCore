package com.terracore.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.terracore.TerraCore;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;

/** Teclas do mod. As do guia só valem com uma tela aberta, então não disputam com as de andar. */
final class TerraCoreKeys {
    private static final KeyMapping.Category CATEGORY = new KeyMapping.Category(TerraCore.id("main"));

    static final KeyMapping TOGGLE_LENS = key("toggle_lens", KeyConflictContext.IN_GAME, InputConstants.KEY_J);
    static final KeyMapping TOGGLE_GUIDE = key("toggle_guide", KeyConflictContext.GUI, InputConstants.KEY_O);
    static final KeyMapping BOOKMARK = key("bookmark", KeyConflictContext.GUI, InputConstants.KEY_A);
    static final KeyMapping SHOW_RECIPES = key("show_recipes", KeyConflictContext.GUI, InputConstants.KEY_R);
    static final KeyMapping SHOW_USES = key("show_uses", KeyConflictContext.GUI, InputConstants.KEY_U);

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
    }
}
