package com.terracore.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.jspecify.annotations.Nullable;

/**
 * Quadriláteros da interface com cantos em qualquer posição, inclusive entre dois pixels. O jogo só desenha retângulos
 * alinhados; o mapa precisa girar, deslizar suavemente e ser recortado em círculo.
 *
 * @param vertices {@code x, y, u, v} de cada canto, quatro por quadrilátero
 */
record MapQuads(GuiPipeline pipeline, TextureSetup textureSetup, Matrix3x2fc pose, float[] vertices, int color,
                @Nullable ScreenRectangle scissorArea, @Nullable ScreenRectangle bounds) implements GuiElementRenderState {
    private static final int VERTEX = 4;

    @Override
    public void buildVertices(VertexConsumer consumer) {
        for (int i = 0; i < this.vertices.length; i += VERTEX) {
            VertexConsumer vertex = consumer.addVertexWith2DPose(this.pose, this.vertices[i], this.vertices[i + 1]);
            if (this.pipeline == GuiPipeline.TEXTURED) {
                vertex.setUv(this.vertices[i + 2], this.vertices[i + 3]);
            }
            vertex.setColor(this.color);
        }
    }

    /** Junta quadriláteros de mesma cor e textura, para irem à placa de vídeo de uma vez. */
    static final class Builder {
        private float[] vertices = new float[16 * VERTEX];
        private int length;

        Builder vertex(double x, double y, double u, double v) {
            if (this.length + VERTEX > this.vertices.length) {
                this.vertices = Arrays.copyOf(this.vertices, 2 * this.vertices.length);
            }
            this.vertices[this.length++] = (float) x;
            this.vertices[this.length++] = (float) y;
            this.vertices[this.length++] = (float) u;
            this.vertices[this.length++] = (float) v;
            return this;
        }

        Builder vertex(double x, double y) {
            return this.vertex(x, y, 0, 0);
        }

        /** Um polígono convexo sem textura, deslocado. */
        Builder polygon(MapPolygon polygon, double offsetX, double offsetY) {
            for (int i = 1; i + 1 < polygon.size(); i += 2) {
                int last = Math.min(i + 2, polygon.size() - 1);
                for (int vertex : new int[] {0, i, i + 1, last}) {
                    this.vertex(polygon.x(vertex) + offsetX, polygon.y(vertex) + offsetY);
                }
            }
            return this;
        }

        /** A faixa entre dois polígonos com o mesmo número de lados. */
        Builder ring(MapPolygon outer, MapPolygon inner, double offsetX, double offsetY) {
            for (int i = 0; i < outer.size(); i++) {
                int next = (i + 1) % outer.size();
                this.vertex(outer.x(i) + offsetX, outer.y(i) + offsetY).vertex(outer.x(next) + offsetX, outer.y(next) + offsetY)
                        .vertex(inner.x(next) + offsetX, inner.y(next) + offsetY).vertex(inner.x(i) + offsetX, inner.y(i) + offsetY);
            }
            return this;
        }

        void submit(GuiGraphicsExtractor graphics, int color) {
            this.submit(graphics, GuiPipeline.DEFAULT, TextureSetup.noTexture(), color);
        }

        void submit(GuiGraphicsExtractor graphics, GuiPipeline pipeline, TextureSetup texture, int color) {
            if (this.length == 0) {
                return;
            }
            float minX = Float.MAX_VALUE;
            float minY = Float.MAX_VALUE;
            float maxX = -Float.MAX_VALUE;
            float maxY = -Float.MAX_VALUE;
            for (int i = 0; i < this.length; i += VERTEX) {
                minX = Math.min(minX, this.vertices[i]);
                minY = Math.min(minY, this.vertices[i + 1]);
                maxX = Math.max(maxX, this.vertices[i]);
                maxY = Math.max(maxY, this.vertices[i + 1]);
            }
            Matrix3x2f pose = new Matrix3x2f(graphics.pose());
            int left = (int) Math.floor(minX);
            int top = (int) Math.floor(minY);
            ScreenRectangle area = new ScreenRectangle(left, top, (int) Math.ceil(maxX) - left, (int) Math.ceil(maxY) - top).transformMaxBounds(pose);
            @Nullable ScreenRectangle scissor = graphics.peekScissorStack();
            graphics.submitGuiElementRenderState(new MapQuads(pipeline, texture, pose, Arrays.copyOf(this.vertices, this.length), color,
                    scissor, scissor == null ? area : scissor.intersection(area)));
        }
    }
}
