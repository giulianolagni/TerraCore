package com.terracore.client;

import com.terracore.TerraCore;
import com.terracore.atlas.ShareWaypointPayload;
import com.terracore.atlas.Waypoint;
import com.terracore.atlas.WaypointShare;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** O que as telas do atlas fazem com um marcador. */
final class WaypointActions {
    private WaypointActions() {
    }

    static void share(Waypoint waypoint) {
        ClientPacketDistributor.sendToServer(new ShareWaypointPayload(WaypointShare.of(waypoint)));
    }

    /** Pergunta antes de apagar, porque não há como desfazer. */
    static void delete(AtlasSession atlas, Waypoint waypoint, Runnable afterwards) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gui.pushScreenLayer(new ConfirmScreen(confirmed -> {
            minecraft.gui.popScreenLayer();
            if (confirmed) {
                atlas.waypoints().remove(waypoint.id());
                afterwards.run();
            }
        }, Component.translatable("terracore.waypoint.delete.confirm"), waypoint.displayName()));
    }

    static PickButton.Face icon(String name) {
        return (graphics, x, y) -> MapPainter.sprite(graphics, TerraCore.id("map/action_" + name), x + 9, y + 9, 16, 0, 0xFFFFFFFF);
    }
}
