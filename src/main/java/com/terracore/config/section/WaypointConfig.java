package com.terracore.config.section;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Marcadores do atlas. */
public final class WaypointConfig extends ConfigSection {
    public final ModConfigSpec.BooleanValue showInWorld;
    public final ModConfigSpec.DoubleValue markerScale;
    public final ModConfigSpec.IntValue maxDistance;
    public final ModConfigSpec.BooleanValue showOnMinimap;
    public final ModConfigSpec.BooleanValue deathMarker;
    public final ModConfigSpec.BooleanValue removeDeathOnArrival;
    public final ModConfigSpec.IntValue arrivalDistance;
    public final ModConfigSpec.BooleanValue campMarker;
    public final ModConfigSpec.BooleanValue sledMarker;

    public WaypointConfig(ModConfigSpec.Builder builder) {
        super(builder, "waypoints", "Places marked by you or by the mod.", "Enables waypoints.");
        this.showInWorld = option(builder, "showInWorld", "Whether to show waypoints in the world, with the name and the distance. Its key also changes this option.")
                .define("showInWorld", true);
        this.markerScale = option(builder, "markerScale", "Size of the waypoints shown in the world.")
                .defineInRange("markerScale", 1.0, 0.5, 3.0);
        this.maxDistance = option(builder, "maxDistance", "Distance from which waypoints are no longer shown in the world, in blocks. They fade out before that.")
                .defineInRange("maxDistance", 2000, 16, 100000);
        this.showOnMinimap = option(builder, "showOnMinimap", "Whether to show waypoints on the minimap. The distant ones stay on the frame.")
                .define("showOnMinimap", true);
        this.deathMarker = option(builder, "deathMarker", "Whether to mark the place where you last died.")
                .define("deathMarker", true);
        this.removeDeathOnArrival = option(builder, "removeDeathOnArrival", "Whether to remove the death waypoint when you get back to it.")
                .define("removeDeathOnArrival", true);
        this.arrivalDistance = option(builder, "arrivalDistance", "How close you have to get for the death waypoint to be removed, in blocks.")
                .defineInRange("arrivalDistance", 6, 1, 64);
        this.campMarker = option(builder, "campMarker", "Whether to mark your tent while it is pitched.")
                .define("campMarker", true);
        this.sledMarker = option(builder, "sledMarker", "Whether to mark where you parked your Cargo Sled.")
                .define("sledMarker", true);
        builder.pop();
    }
}
