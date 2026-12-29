package com.terracore.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.terracore.TerraCore;
import com.terracore.atlas.MapRegion;
import com.terracore.atlas.MapTileKey;
import com.terracore.atlas.Waypoint;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ARGB;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

/** Desenhos comuns ao minimapa, ao mapa e aos marcadores no mundo. */
final class MapPainter {
    static final int UNEXPLORED = 0x14181C;
    private static final Identifier BADGE = TerraCore.id("map/badge");
    private static final Identifier PLAYER_ARROW = TerraCore.id("map/player_arrow");
    private static final int SPRITE = 16;
    /** Lado do ícone dentro da placa, em relação ao dela. */
    private static final double ICON_SCALE = 0.75;

    private MapPainter() {
    }

    /** As regiões exploradas, recortadas pela forma dada, que é relativa a {@code (x, y)}. */
    static void terrain(GuiGraphicsExtractor graphics, AtlasSession atlas, ResourceKey<Level> dimension, int layer, MapView view,
            MapPolygon shape, double x, double y, double opacity) {
        MapPolygon area = shape.toWorld(view);
        double[] bounds = area.bounds();
        // De perto cada bloco é um quadrado nítido; de longe vários dividem um pixel e precisam ser misturados.
        boolean sharp = view.zoom() * Minecraft.getInstance().getWindow().getGuiScale() >= 1;
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(sharp ? FilterMode.NEAREST : FilterMode.LINEAR);
        MapTileKey first = MapTileKey.ofBlock(dimension, layer, (int) Math.floor(bounds[0]), (int) Math.floor(bounds[1]));
        MapTileKey last = MapTileKey.ofBlock(dimension, layer, (int) Math.floor(bounds[2]), (int) Math.floor(bounds[3]));
        for (int tileX = first.x(); tileX <= last.x(); tileX++) {
            for (int tileZ = first.z(); tileZ <= last.z(); tileZ++) {
                MapTileKey key = new MapTileKey(dimension, layer, tileX, tileZ);
                @Nullable GpuTextureView texture = atlas.textures().get(atlas.tiles(), key);
                if (texture != null) {
                    region(graphics, key, view, area, x, y, TextureSetup.singleTexture(texture, sampler), ARGB.white((float) opacity));
                }
            }
        }
    }

    private static void region(GuiGraphicsExtractor graphics, MapTileKey key, MapView view, MapPolygon area, double x, double y,
            TextureSetup texture, int color) {
        MapPolygon visible = area.clip(key.minBlockX(), key.minBlockZ(), key.minBlockX() + MapRegion.SIZE, key.minBlockZ() + MapRegion.SIZE);
        MapQuads.Builder quads = new MapQuads.Builder();
        for (int i = 1; i + 1 < visible.size(); i += 2) {
            int last = Math.min(i + 2, visible.size() - 1);
            for (int vertex : new int[] {0, i, i + 1, last}) {
                double worldX = visible.x(vertex);
                double worldZ = visible.y(vertex);
                quads.vertex(x + view.screenX(worldX, worldZ), y + view.screenY(worldX, worldZ),
                        (worldX - key.minBlockX()) / MapRegion.SIZE, (worldZ - key.minBlockZ()) / MapRegion.SIZE);
            }
        }
        quads.submit(graphics, GuiPipeline.TEXTURED, texture, color);
    }

    /**
     * Um ícone centrado em um ponto qualquer da tela.
     *
     * @param rotation giro em radianos, no sentido horário
     */
    static void sprite(GuiGraphicsExtractor graphics, Identifier sprite, double x, double y, double size, double rotation, int color) {
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) x, (float) y);
        graphics.pose().rotate((float) rotation);
        graphics.pose().scale((float) (size / SPRITE));
        graphics.blitSprite(GuiPipeline.TEXTURED, sprite, -SPRITE / 2, -SPRITE / 2, SPRITE, SPRITE, color);
        graphics.pose().popMatrix();
    }

    /** Placa com a cor do marcador e o ícone por cima. */
    static void waypoint(GuiGraphicsExtractor graphics, Waypoint waypoint, double x, double y, double size, double opacity) {
        int alpha = (int) Math.round(255 * opacity);
        sprite(graphics, BADGE, x, y, size, 0, ARGB.color(alpha, waypoint.color()));
        sprite(graphics, waypoint.icon().sprite(), x, y, size * ICON_SCALE, 0, ARGB.white(alpha));
    }

    /** Seta do jogador, com a ponta para onde ele olha. */
    static void player(GuiGraphicsExtractor graphics, double x, double y, float yRot, double mapRotation, double size, double opacity) {
        sprite(graphics, PLAYER_ARROW, x, y, size, Math.toRadians(yRot - 180) + mapRotation, ARGB.white((float) opacity));
    }
}
