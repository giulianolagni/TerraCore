package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** O que o servidor permite no mapa dos jogadores. */
public final class AtlasConfig extends ConfigSection {
    public final ModConfigSpec.BooleanValue requireCompass;
    public final ModConfigSpec.DoubleValue entityRadius;
    public final ModConfigSpec.BooleanValue caveMapEnabled;
    public final ModConfigSpec.BooleanValue waypointSharingEnabled;
    public final ModConfigSpec.BooleanValue teleportEnabled;

    public AtlasConfig(ModConfigSpec.Builder builder) {
        super(builder, "atlas", "Minimap, world map and waypoints.", "Enables the minimap, the world map and waypoints for the players.");
        this.requireCompass = option(builder, "requireCompass", "Whether players need a Cartographer's Compass in the inventory to see and draw the map.")
                .define("requireCompass", false);
        this.entityRadius = option(builder, "entityRadius", "How far from the player the minimap may show creatures and other players, in blocks. 0 hides all of them.")
                .defineInRange("entityRadius", 64.0, 0.0, 256.0);
        this.caveMapEnabled = option(builder, "caveMapEnabled", "Whether the map may show the caves around the player.")
                .define("caveMapEnabled", true);
        this.waypointSharingEnabled = option(builder, "waypointSharingEnabled", "Whether players can share waypoints in the chat.")
                .define("waypointSharingEnabled", true);
        this.teleportEnabled = option(builder, "teleportEnabled", "Whether operators and players in creative mode can teleport from the map.")
                .define("teleportEnabled", true);
        builder.pop();
    }
}
