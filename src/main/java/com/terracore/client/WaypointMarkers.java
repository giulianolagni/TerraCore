package com.terracore.client;

import com.terracore.atlas.Waypoint;
import com.terracore.config.ClientConfig;
import com.terracore.config.section.WaypointConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

/**
 * Marcadores flutuando no mundo. São desenhados com a interface, sobre o ponto da tela em que o lugar aparece: nada entra na
 * geometria do mundo, então funcionam com qualquer renderizador e sombreador.
 */
final class WaypointMarkers {
    private static final int ICON = 14;
    private static final double HEIGHT_ABOVE = 1.6;
    private static final int KILOMETER = 1000;
    /** Distância da mira, em pixels da interface, em que o texto fica nítido. */
    private static final double FOCUS = 48;

    private WaypointMarkers() {
    }

    private record Marker(Waypoint waypoint, ScreenProjection.Point point, double distance, double alpha) {
    }

    static void render(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        WaypointConfig config = ClientConfig.INSTANCE.waypoints;
        @Nullable AtlasSession atlas = AtlasClient.session();
        Camera camera = minecraft.gameRenderer.mainCamera();
        if (atlas == null || minecraft.level == null || !AtlasClient.canUseWaypoints() || !config.showInWorld.getAsBoolean()
                || minecraft.gui.hud.isHidden() || !camera.isInitialized()) {
            return;
        }
        Matrix4f projection = camera.getViewRotationProjectionMatrix(new Matrix4f());
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        List<Marker> markers = new ArrayList<>();
        for (Waypoint waypoint : atlas.enabledWaypoints()) {
            if (!waypoint.visible() || waypoint.dimension() != minecraft.level.dimension()) {
                continue;
            }
            Vec3 target = Vec3.atBottomCenterOf(waypoint.pos()).add(0, HEIGHT_ABOVE, 0);
            double distance = target.distanceTo(camera.position());
            double alpha = ScreenProjection.fade(distance, config.maxDistance.getAsInt());
            Optional<ScreenProjection.Point> point = alpha <= 0.02 ? Optional.empty()
                    : ScreenProjection.project(projection, camera.position(), target, width, height);
            point.filter(shown -> shown.isWithin(width, height, ICON))
                    .ifPresent(shown -> markers.add(new Marker(waypoint, shown, distance, alpha)));
        }
        markers.sort(Comparator.comparingDouble(Marker::distance).reversed());
        markers.forEach(marker -> draw(graphics, minecraft.font, marker, (float) config.markerScale.getAsDouble(),
                marker.point.isNear(width / 2.0, height / 2.0, FOCUS)));
    }

    private static void draw(GuiGraphicsExtractor graphics, Font font, Marker marker, float scale, boolean focused) {
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) marker.point.x(), (float) marker.point.y());
        graphics.pose().scale(scale);
        double alpha = marker.alpha * (focused ? 1 : 0.75);
        MapPainter.waypoint(graphics, marker.waypoint, 0, 0, ICON, alpha);
        graphics.pose().scale(0.75F);
        drawText(graphics, font, marker.waypoint.displayName(), 11, alpha, 0xFFFFFF);
        drawText(graphics, font, distance(marker.distance), 21, alpha, 0xC8D4C4);
        graphics.pose().popMatrix();
    }

    private static void drawText(GuiGraphicsExtractor graphics, Font font, Component text, int y, double alpha, int rgb) {
        int half = font.width(text) / 2;
        graphics.fill(-half - 2, y - 1, half + 2, y + 9, ARGB.color((int) (alpha * 0.35 * 255), 0x000000));
        graphics.text(font, text, -half, y, ARGB.color((int) Math.round(alpha * 255), rgb));
    }

    /** Um bloco vale um metro. */
    static Component distance(double blocks) {
        return blocks < KILOMETER ? Component.translatable("terracore.waypoint.meters", (int) blocks)
                : Component.translatable("terracore.waypoint.kilometers", String.format(Locale.ROOT, "%.1f", blocks / KILOMETER));
    }
}
